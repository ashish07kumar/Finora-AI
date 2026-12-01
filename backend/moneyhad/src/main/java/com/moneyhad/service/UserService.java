package com.moneyhad.service;

import com.moneyhad.dto.BudgetResponse;
import com.moneyhad.dto.LoginRequest;
import com.moneyhad.dto.LoginResponse;
import com.moneyhad.dto.ProfileResponse;
import com.moneyhad.dto.ProfileUpdateRequest;
import com.moneyhad.dto.RegisterRequest;
import com.moneyhad.dto.SuggestionResponse;
import com.moneyhad.entity.Expense;
import com.moneyhad.entity.User;
import com.moneyhad.repository.ExpenseRepository;
import com.moneyhad.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class UserService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Duration OTP_EXPIRY = Duration.ofMinutes(10);
    private static final Duration OTP_RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_OTP_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final ExpenseRepository expenseRepository;
    private final JwtService jwtService;
    private final AiInsightsService aiInsightsService;

    private final ConcurrentHashMap<String, OtpMeta> otpMetaMap = new ConcurrentHashMap<>();

    public UserService(
            UserRepository userRepository,
            EmailService emailService,
            PasswordEncoder passwordEncoder,
            ExpenseRepository expenseRepository,
            JwtService jwtService,
            AiInsightsService aiInsightsService) {
        this.userRepository = userRepository;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
        this.expenseRepository = expenseRepository;
        this.jwtService = jwtService;
        this.aiInsightsService = aiInsightsService;
    }

    public String registerUser(RegisterRequest request) {
        if (request.getEmail() == null || request.getEmail().isBlank()) {
            return "Email is required";
        }
        if (userRepository.existsByEmail(request.getEmail().trim())) {
            return "Email already registered";
        }

        String otp = generateSecureOtp();

        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail().trim());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setMonthlyIncome(request.getMonthlyIncome());
        user.setRiskAppetite(request.getRiskAppetite());
        user.setFinancialGoal(request.getFinancialGoal());
        user.setOtp(otp);
        user.setVerified(false);

        userRepository.save(user);
        otpMetaMap.put(user.getEmail(), new OtpMeta(Instant.now(), 0));
        emailService.sendOtpEmail(user.getEmail(), otp);

        return "OTP Sent Successfully";
    }

    public String verifyOtp(String email, String otp) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return "User not found";
        }
        if (user.isVerified()) {
            return "Account Already Verified";
        }
        if (user.getOtp() == null || otp == null) {
            return "Invalid OTP";
        }

        OtpMeta meta = otpMetaMap.get(email);
        if (meta != null) {
            if (Duration.between(meta.issuedAt, Instant.now()).compareTo(OTP_EXPIRY) > 0) {
                return "OTP expired. Please request a new OTP";
            }
            if (meta.attempts >= MAX_OTP_ATTEMPTS) {
                return "Too many failed attempts. Please request a new OTP";
            }
        }

        if (!user.getOtp().equals(otp.trim())) {
            otpMetaMap.compute(email, (k, existing) -> existing == null ? new OtpMeta(Instant.now(), 1)
                    : new OtpMeta(existing.issuedAt, existing.attempts + 1));
            return "Invalid OTP";
        }

        user.setVerified(true);
        user.setOtp(null);
        userRepository.save(user);
        otpMetaMap.remove(email);

        return "Account Verified Successfully";
    }

    public String resendOtp(String email) {
        if (email == null || email.isBlank()) {
            return "Email is required";
        }
        User user = userRepository.findByEmail(email.trim()).orElse(null);
        if (user == null) {
            return "User not found";
        }
        if (user.isVerified()) {
            return "Account Already Verified";
        }

        OtpMeta meta = otpMetaMap.get(user.getEmail());
        if (meta != null && Duration.between(meta.issuedAt, Instant.now()).compareTo(OTP_RESEND_COOLDOWN) < 0) {
            return "Please wait 60 seconds before requesting a new OTP";
        }

        String otp = generateSecureOtp();
        user.setOtp(otp);
        userRepository.save(user);
        otpMetaMap.put(user.getEmail(), new OtpMeta(Instant.now(), 0));
        emailService.sendOtpEmail(user.getEmail(), otp);

        return "OTP Resent Successfully";
    }

    public LoginResponse loginUser(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail()).orElse(null);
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

        String token = jwtService.generateToken(user.getEmail());
        return new LoginResponse("Login Successful", token);
    }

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

    private String generateSecureOtp() {
        int code = 100000 + SECURE_RANDOM.nextInt(900000);
        return String.valueOf(code);
    }

    private record OtpMeta(Instant issuedAt, int attempts) {
    }
}
