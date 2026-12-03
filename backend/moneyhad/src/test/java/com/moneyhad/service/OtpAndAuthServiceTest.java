package com.moneyhad.service;

import com.moneyhad.dto.LoginRequest;
import com.moneyhad.dto.LoginResponse;
import com.moneyhad.dto.RegisterRequest;
import com.moneyhad.dto.ResetPasswordRequest;
import com.moneyhad.entity.OtpVerification;
import com.moneyhad.entity.User;
import com.moneyhad.exception.EmailDeliveryException;
import com.moneyhad.repository.ExpenseRepository;
import com.moneyhad.repository.OtpVerificationRepository;
import com.moneyhad.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OtpAndAuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private EmailService emailService;
    @Mock private ExpenseRepository expenseRepository;
    @Mock private AiInsightsService aiInsightsService;
    @Mock private OtpVerificationRepository otpRepository;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private OtpService otpService;
    private RateLimiterService rateLimiterService;
    private UserService userService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService("56c67c663ac13cf91c9485171de41d4048072b7f028eeb4397657048d3c9b940");
        otpService = new OtpService(otpRepository, "56c67c663ac13cf91c9485171de41d4048072b7f028eeb4397657048d3c9b940");
        rateLimiterService = new RateLimiterService(Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC));
        userService = new UserService(
                userRepository, emailService, passwordEncoder, expenseRepository,
                jwtService, aiInsightsService, otpService, rateLimiterService
        );
    }

    @Test
    void otpService_hashesOtpAndRejectsExpiredOrWrongOrReusedOtp() {
        AtomicReference<OtpVerification> saved = new AtomicReference<>();
        when(otpRepository.save(any(OtpVerification.class))).thenAnswer(inv -> {
            OtpVerification o = inv.getArgument(0);
            saved.set(o);
            return o;
        });

        String otp = otpService.issueOtp("alice@example.com", OtpVerification.Purpose.REGISTRATION);
        assertEquals(6, otp.length());
        assertNotEquals(otp, saved.get().getOtpHash()); // Never plaintext
        verify(otpRepository).invalidateActiveOtps("alice@example.com", OtpVerification.Purpose.REGISTRATION);

        when(otpRepository.findTopByEmailAndPurposeAndUsedFalseAndInvalidatedFalseOrderByCreatedAtDesc(
                "alice@example.com", OtpVerification.Purpose.REGISTRATION))
                .thenAnswer(inv -> Optional.ofNullable(saved.get()).filter(o -> !o.isUsed() && !o.isInvalidated()));

        // Wrong OTP decrements attempts
        OtpService.OtpCheckResult wrong = otpService.verifyOtp("alice@example.com", "000000", OtpVerification.Purpose.REGISTRATION, false);
        assertFalse(wrong.valid());
        assertEquals(1, saved.get().getAttempts());

        // Correct OTP succeeds and marks used
        OtpService.OtpCheckResult ok = otpService.verifyOtp("alice@example.com", otp, OtpVerification.Purpose.REGISTRATION, false);
        assertTrue(ok.valid());
        assertTrue(saved.get().isUsed());

        // Reuse rejected
        OtpService.OtpCheckResult reuse = otpService.verifyOtp("alice@example.com", otp, OtpVerification.Purpose.REGISTRATION, false);
        assertFalse(reuse.valid());

        // Expired OTP rejected
        saved.get().setUsed(false);
        saved.get().setInvalidated(false);
        saved.get().setExpiresAt(Instant.now().minusSeconds(10));
        OtpService.OtpCheckResult expired = otpService.verifyOtp("alice@example.com", otp, OtpVerification.Purpose.REGISTRATION, false);
        assertFalse(expired.valid());
        assertTrue(expired.message().toLowerCase().contains("expired"));
    }

    @Test
    void unverifiedExistingAccount_recoversWithoutDuplicateAndRespectsRateLimit() {
        User existing = new User();
        existing.setId(10L);
        existing.setEmail("alice@example.com");
        existing.setVerified(false);

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(existing));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(otpRepository.save(any(OtpVerification.class))).thenAnswer(inv -> inv.getArgument(0));

        RegisterRequest req = new RegisterRequest();
        req.setName("Alice");
        req.setEmail("alice@example.com");
        req.setPassword("StrongPass1");

        String msg = userService.registerUser(req, "127.0.0.1");
        assertTrue(msg.contains("Unverified account found"));
        verify(emailService, times(1)).sendVerificationOtp(eq("alice@example.com"), anyString());

        // Immediate resend within 60s triggers rate limit
        assertThrows(IllegalStateException.class, () -> userService.resendOtp("alice@example.com", "127.0.0.1"));
    }

    @Test
    void forgotPasswordFlow_resetsPasswordAndInvalidatesOldTokens() {
        User alice = new User();
        alice.setId(1L);
        alice.setEmail("alice@example.com");
        alice.setPassword(passwordEncoder.encode("OldPass123"));
        alice.setVerified(true);
        alice.setTokenVersion(0);

        AtomicReference<OtpVerification> otpRecord = new AtomicReference<>();
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(otpRepository.save(any(OtpVerification.class))).thenAnswer(inv -> {
            OtpVerification o = inv.getArgument(0);
            otpRecord.set(o);
            return o;
        });

        // 1. Request reset OTP
        AtomicReference<String> sentOtp = new AtomicReference<>();
        doAnswer(inv -> {
            sentOtp.set(inv.getArgument(1));
            return null;
        }).when(emailService).sendPasswordResetOtp(eq("alice@example.com"), anyString());

        Map<String, Object> reqRes = userService.requestPasswordReset("alice@example.com", "127.0.0.1");
        assertTrue(reqRes.get("message").toString().contains("If an account"));
        assertNotNull(sentOtp.get());

        // 2. Verify reset OTP
        when(otpRepository.findTopByEmailAndPurposeAndUsedFalseAndInvalidatedFalseOrderByCreatedAtDesc(
                "alice@example.com", OtpVerification.Purpose.PASSWORD_RESET))
                .thenAnswer(inv -> Optional.of(otpRecord.get()));

        Map<String, Object> verRes = userService.verifyPasswordResetOtp("alice@example.com", sentOtp.get());
        assertEquals(true, verRes.get("valid"));
        String resetToken = (String) verRes.get("resetToken");
        assertNotNull(resetToken);

        // 3. Reset password
        when(otpRepository.findTopByEmailAndPurposeAndResetTokenHashAndResetTokenUsedFalseOrderByCreatedAtDesc(
                eq("alice@example.com"), eq(OtpVerification.Purpose.PASSWORD_RESET), anyString()))
                .thenAnswer(inv -> Optional.of(otpRecord.get()).filter(o -> !o.isResetTokenUsed()));

        ResetPasswordRequest resetReq = new ResetPasswordRequest();
        resetReq.setEmail("alice@example.com");
        resetReq.setResetToken(resetToken);
        resetReq.setNewPassword("NewStrong1");
        resetReq.setConfirmPassword("NewStrong1");

        userService.resetPassword(resetReq);
        assertEquals(1, alice.getSafeTokenVersion()); // Invalidates prior JWTs

        // 4. Old password fails, new password succeeds
        LoginRequest oldLogin = new LoginRequest();
        oldLogin.setEmail("alice@example.com");
        oldLogin.setPassword("OldPass123");
        LoginResponse oldResp = userService.loginUser(oldLogin);
        assertNull(oldResp.getToken());

        LoginRequest newLogin = new LoginRequest();
        newLogin.setEmail("alice@example.com");
        newLogin.setPassword("NewStrong1");
        LoginResponse newResp = userService.loginUser(newLogin);
        assertNotNull(newResp.getToken());
        assertEquals(1, jwtService.extractTokenVersion(newResp.getToken()));

        // 5. Reusing reset token fails
        assertThrows(IllegalArgumentException.class, () -> userService.resetPassword(resetReq));
    }

    @Test
    void registrationEmailFailure_savesAccountAndMarksDeliveryFailed() {
        when(userRepository.findByEmail("bob@example.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(otpRepository.save(any(OtpVerification.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new EmailDeliveryException("Brevo timed out"))
                .when(emailService).sendVerificationOtp(eq("bob@example.com"), anyString());

        RegisterRequest req = new RegisterRequest();
        req.setName("Bob");
        req.setEmail("bob@example.com");
        req.setPassword("StrongPass1");

        String msg = userService.registerUser(req, "127.0.0.1");

        assertTrue(msg.contains("Account created, but email delivery failed"));
        assertFalse(msg.contains("OTP Sent Successfully"));
        verify(userRepository, times(1)).save(any(User.class));
    }
}
