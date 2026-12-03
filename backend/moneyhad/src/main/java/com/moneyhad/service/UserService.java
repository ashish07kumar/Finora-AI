package com.moneyhad.service;

import com.moneyhad.dto.BudgetResponse;
import com.moneyhad.dto.LoginRequest;
import com.moneyhad.dto.LoginResponse;
import com.moneyhad.dto.ProfileResponse;
import com.moneyhad.dto.ProfileUpdateRequest;
import com.moneyhad.dto.RegisterRequest;
import com.moneyhad.dto.ResetPasswordRequest;
import com.moneyhad.dto.SuggestionResponse;
import com.moneyhad.entity.Expense;
import com.moneyhad.entity.OtpVerification;
import com.moneyhad.entity.User;
import com.moneyhad.exception.EmailDeliveryException;
import com.moneyhad.repository.ExpenseRepository;
import com.moneyhad.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final ExpenseRepository expenseRepository;
    private final JwtService jwtService;
    private final AiInsightsService aiInsightsService;
    private final OtpService otpService;
    private final RateLimiterService rateLimiterService;

    public UserService(
            UserRepository userRepository,
            EmailService emailService,
            PasswordEncoder passwordEncoder,
            ExpenseRepository expenseRepository,
            JwtService jwtService,
            AiInsightsService aiInsightsService,
            OtpService otpService,
            RateLimiterService rateLimiterService) {
        this.userRepository = userRepository;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
        this.expenseRepository = expenseRepository;
        this.jwtService = jwtService;
        this.aiInsightsService = aiInsightsService;
        this.otpService = otpService;
        this.rateLimiterService = rateLimiterService;
    }

    /**
     * Intentionally NOT @Transactional at the method level so Neon PostgreSQL
     * connections are released before calling external email providers
     * (Brevo/SMTP).
     */
    public String registerUser(RegisterRequest request, String clientIp) {
        long t0 = System.nanoTime();
        if (request.getEmail() == null || request.getEmail().isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }
        String email = request.getEmail().trim().toLowerCase();
        validatePasswordStrength(request.getPassword());

        long tLookup0 = System.nanoTime();
        User existing = userRepository.findByEmail(email).orElse(null);
        long dbLookupMs = (System.nanoTime() - tLookup0) / 1_000_000;

        if (existing != null && existing.isVerified()) {
            return "Email already registered";
        }

        rateLimiterService.checkAndRecordOtpRequest("REG:" + email, clientIp);

        long tHash0 = System.nanoTime();
        String encodedPassword = passwordEncoder.encode(request.getPassword());
        long hashMs = (System.nanoTime() - tHash0) / 1_000_000;

        // Recover existing unverified account without creating duplicate user rows
        User user = existing != null ? existing : new User();
        user.setName(request.getName());
        user.setEmail(email);
        user.setPassword(encodedPassword);
        user.setMonthlyIncome(request.getMonthlyIncome());
        user.setRiskAppetite(request.getRiskAppetite());
        user.setFinancialGoal(request.getFinancialGoal());
        user.setVerified(false);
        user.setOtp(null);
        if (user.getTokenVersion() == null) {
            user.setTokenVersion(0);
        }

        long tSave0 = System.nanoTime();
        userRepository.save(user);
        String otp = otpService.issueOtp(email, OtpVerification.Purpose.REGISTRATION);
        long dbSaveMs = (System.nanoTime() - tSave0) / 1_000_000;

        long tEmail0 = System.nanoTime();
        try {
            emailService.sendVerificationOtp(email, otp);
            otpService.markDeliveryStatus(email, OtpVerification.Purpose.REGISTRATION, "DELIVERED");
        } catch (EmailDeliveryException ex) {
            otpService.markDeliveryStatus(email, OtpVerification.Purpose.REGISTRATION, "FAILED");
            long emailMs = (System.nanoTime() - tEmail0) / 1_000_000;
            log.warn(
                    "Registration saved (dbLookup={}ms, hash={}ms, dbSave={}ms) but email delivery failed (email={}ms)",
                    dbLookupMs, hashMs, dbSaveMs, emailMs);
            return "Account created, but email delivery failed: " + ex.getMessage() + " Please use Resend OTP.";
        }
        long emailMs = (System.nanoTime() - tEmail0) / 1_000_000;
        long totalMs = (System.nanoTime() - t0) / 1_000_000;
        log.info("Registration timing: dbLookup={}ms, hash={}ms, dbSave={}ms, email={}ms, total={}ms",
                dbLookupMs, hashMs, dbSaveMs, emailMs, totalMs);

        return existing != null
                ? "Unverified account found. A new verification OTP has been sent to your email."
                : "OTP Sent Successfully";
    }

    @Transactional
    public String verifyOtp(String email, String otp) {
        if (email == null || email.isBlank()) {
            return "Email is required";
        }
        String normalizedEmail = email.trim().toLowerCase();
        User user = userRepository.findByEmail(normalizedEmail).orElse(null);
        if (user == null) {
            return "User not found";
        }
        if (user.isVerified()) {
            return "Account Already Verified";
        }

        OtpService.OtpCheckResult check = otpService.verifyOtp(
                normalizedEmail, otp, OtpVerification.Purpose.REGISTRATION, false);
        if (!check.valid()) {
            return check.message();
        }

        user.setVerified(true);
        user.setOtp(null);
        userRepository.save(user);

        return "Account Verified Successfully";
    }

    public String resendOtp(String email, String clientIp) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }
        String normalizedEmail = email.trim().toLowerCase();
        User user = userRepository.findByEmail(normalizedEmail).orElse(null);
        if (user == null) {
            return "User not found";
        }
        if (user.isVerified()) {
            return "Account Already Verified";
        }

        rateLimiterService.checkAndRecordOtpRequest("REG:" + normalizedEmail, clientIp);
        String otp = otpService.issueOtp(normalizedEmail, OtpVerification.Purpose.REGISTRATION);
        try {
            emailService.sendVerificationOtp(normalizedEmail, otp);
            otpService.markDeliveryStatus(normalizedEmail, OtpVerification.Purpose.REGISTRATION, "DELIVERED");
        } catch (EmailDeliveryException ex) {
            otpService.markDeliveryStatus(normalizedEmail, OtpVerification.Purpose.REGISTRATION, "FAILED");
            throw ex;
        }

        return "OTP Resent Successfully";
    }

    public LoginResponse loginUser(LoginRequest request) {
        if (request.getEmail() == null || request.getPassword() == null) {
            return new LoginResponse("Email and password are required", null);
        }
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        User user = userRepository.findByEmail(normalizedEmail).orElse(null);
        if (user == null) {
            return new LoginResponse("User not found", null);
        }
        if (!user.isVerified()) {
            return new LoginResponse("Please verify your email first", null);
        }

        boolean passwordMatches = passwordEncoder.matches(request.getPassword(), user.getPassword());
        if (!passwordMatches) {
            return new LoginResponse("Invalid Password", null);
        }

        String token = jwtService.generateToken(user.getEmail(), user.getSafeTokenVersion());
        return new LoginResponse("Login Successful", token);
    }

    /* ─── Forgot Password Flow ─────────────────────────────────────── */

    public Map<String, Object> requestPasswordReset(String rawEmail, String clientIp) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }
        String email = rawEmail.trim().toLowerCase();
        rateLimiterService.checkAndRecordOtpRequest("RST:" + email, clientIp);

        User user = userRepository.findByEmail(email).orElse(null);
        if (user != null && user.isVerified()) {
            String otp = otpService.issueOtp(email, OtpVerification.Purpose.PASSWORD_RESET);
            try {
                emailService.sendPasswordResetOtp(email, otp);
                otpService.markDeliveryStatus(email, OtpVerification.Purpose.PASSWORD_RESET, "DELIVERED");
            } catch (EmailDeliveryException ex) {
                otpService.markDeliveryStatus(email, OtpVerification.Purpose.PASSWORD_RESET, "FAILED");
                throw ex;
            }
        }

        // Generic response prevents account enumeration
        return Map.of(
                "message", "If an account with that email exists, a 6-digit password reset code has been sent.");
    }

    @Transactional
    public Map<String, Object> verifyPasswordResetOtp(String rawEmail, String otp) {
        if (rawEmail == null || rawEmail.isBlank() || otp == null || otp.isBlank()) {
            throw new IllegalArgumentException("Email and 6-digit OTP are required");
        }
        String email = rawEmail.trim().toLowerCase();
        OtpService.OtpCheckResult check = otpService.verifyOtp(
                email, otp, OtpVerification.Purpose.PASSWORD_RESET, true);
        if (!check.valid()) {
            throw new IllegalArgumentException(check.message());
        }
        return Map.of(
                "valid", true,
                "resetToken", check.resetToken(),
                "message", "OTP verified. You may now set a new password.");
    }

    @Transactional
    public Map<String, Object> resetPassword(ResetPasswordRequest request) {
        if (request == null || request.getEmail() == null || request.getEmail().isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }
        if (request.getNewPassword() == null || !request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("Passwords do not match");
        }
        validatePasswordStrength(request.getNewPassword());

        String email = request.getEmail().trim().toLowerCase();
        boolean tokenValid = otpService.consumeResetToken(email, request.getResetToken());
        if (!tokenValid) {
            throw new IllegalArgumentException("Reset session is invalid or expired. Please request a new OTP.");
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Account not found"));

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        // Increment tokenVersion so all existing JWTs for this user are immediately
        // invalidated
        user.setTokenVersion(user.getSafeTokenVersion() + 1);
        userRepository.save(user);

        return Map.of("message", "Password reset successfully. Please sign in with your new password.");
    }

    private void validatePasswordStrength(String password) {
        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters long.");
        }
        boolean hasUpper = password.chars().anyMatch(Character::isUpperCase);
        boolean hasLower = password.chars().anyMatch(Character::isLowerCase);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasUpper || !hasLower || !hasDigit) {
            throw new IllegalArgumentException("Password must include uppercase, lowercase, and at least one number.");
        }
    }

    /* ─── Dashboard & Profile ──────────────────────────────────────── */

    public BudgetResponse getDashboard(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return new BudgetResponse(0.0, 0.0, 0.0, "User not found");
        }

        double incomeVal = user.getMonthlyIncome() != null ? Math.max(0.0, user.getMonthlyIncome()) : 0.0;
        YearMonth currentMonth = YearMonth.now();
        List<Expense> expenses = expenseRepository.findByUser(user);

        BigDecimal totalSpentBd = expenses.stream()
                .filter(e -> e.getAmount() != null && e.getAmount() > 0 && e.getDate() != null)
                .filter(e -> YearMonth.from(e.getDate()).equals(currentMonth))
                .map(e -> BigDecimal.valueOf(e.getAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal incomeBd = BigDecimal.valueOf(incomeVal).setScale(2, RoundingMode.HALF_UP);
        BigDecimal remainingBd = incomeBd.subtract(totalSpentBd).setScale(2, RoundingMode.HALF_UP);

        double totalSpent = totalSpentBd.doubleValue();
        double remainingBalance = remainingBd.doubleValue();

        String warning;
        if (incomeVal <= 0) {
            warning = "Set monthly income to track budget";
        } else if (totalSpent > incomeVal) {
            warning = "Warning! Monthly spending exceeded income";
        } else if (totalSpent >= incomeVal * 0.8) {
            warning = "Warning! Spending exceeded 80% of income";
        } else {
            warning = "Within budget";
        }

        return new BudgetResponse(incomeVal, totalSpent, remainingBalance, warning);
    }

    public SuggestionResponse getSuggestion(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return new SuggestionResponse("User not found");
        }
        String summary = aiInsightsService.getInsightsForUser(email, false, true).getSummary();
        return new SuggestionResponse(summary);
    }

    public ProfileResponse getProfile(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return new ProfileResponse("", "", 0, "", "");
        }
        return new ProfileResponse(
                user.getName(),
                user.getEmail(),
                user.getMonthlyIncome() != null ? user.getMonthlyIncome() : 0.0,
                user.getFinancialGoal(),
                user.getRiskAppetite());
    }

    public ProfileResponse updateProfile(String email, ProfileUpdateRequest request) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            throw new IllegalArgumentException("User not found");
        }
        if (request.getName() != null && !request.getName().isBlank()) {
            user.setName(request.getName().trim());
        }
        if (request.getMonthlyIncome() != null) {
            if (request.getMonthlyIncome() < 0) {
                throw new IllegalArgumentException("Monthly income cannot be negative");
            }
            user.setMonthlyIncome(request.getMonthlyIncome());
        }
        if (request.getFinancialGoal() != null) {
            user.setFinancialGoal(request.getFinancialGoal().trim());
        }
        if (request.getRiskAppetite() != null) {
            user.setRiskAppetite(request.getRiskAppetite().trim());
        }

        userRepository.save(user);
        aiInsightsService.evictCache(email);

        return new ProfileResponse(
                user.getName(),
                user.getEmail(),
                user.getMonthlyIncome() != null ? user.getMonthlyIncome() : 0.0,
                user.getFinancialGoal(),
                user.getRiskAppetite());
    }
}
