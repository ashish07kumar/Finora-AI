package com.moneyhad.service;

import com.moneyhad.entity.OtpVerification;
import com.moneyhad.repository.OtpVerificationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Manages PostgreSQL-persisted OTPs with:
 *  - SecureRandom 6-digit generation
 *  - Server-side HMAC-SHA256 keyed hashing (never stores plaintext OTPs or reset tokens)
 *  - 5-minute OTP expiration and max 5 verification attempts
 *  - Automatic invalidation of prior active OTPs when a new OTP is issued
 *  - Strict separation between REGISTRATION and PASSWORD_RESET purposes
 */
@Service
public class OtpService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Duration OTP_TTL = Duration.ofMinutes(5);
    private static final Duration RESET_TOKEN_TTL = Duration.ofMinutes(10);
    private static final int MAX_ATTEMPTS = 5;

    private final OtpVerificationRepository otpRepository;
    private final byte[] hmacKey;

    public OtpService(
            OtpVerificationRepository otpRepository,
            @Value("${app.jwt.secret}") String serverSecret) {
        this.otpRepository = otpRepository;
        this.hmacKey = (serverSecret != null ? serverSecret : "fallback-dev-hmac-key")
                .getBytes(StandardCharsets.UTF_8);
    }

    @Transactional
    public String issueOtp(String email, OtpVerification.Purpose purpose) {
        String normalizedEmail = email.trim().toLowerCase();
        otpRepository.invalidateActiveOtps(normalizedEmail, purpose);

        String otp = String.valueOf(100000 + SECURE_RANDOM.nextInt(900000));
        OtpVerification record = new OtpVerification();
        record.setEmail(normalizedEmail);
        record.setPurpose(purpose);
        record.setOtpHash(hmacHash(normalizedEmail + ":" + purpose.name() + ":" + otp));
        record.setExpiresAt(Instant.now().plus(OTP_TTL));
        record.setAttempts(0);
        record.setUsed(false);
        record.setInvalidated(false);
        record.setResetTokenUsed(false);
        record.setDeliveryStatus("PENDING");

        otpRepository.save(record);
        return otp;
    }

    @Transactional
    public void markDeliveryStatus(String email, OtpVerification.Purpose purpose, String status) {
        if (email == null || email.isBlank()) return;
        String normalizedEmail = email.trim().toLowerCase();
        otpRepository
                .findTopByEmailAndPurposeAndUsedFalseAndInvalidatedFalseOrderByCreatedAtDesc(normalizedEmail, purpose)
                .ifPresent(record -> {
                    record.setDeliveryStatus(status);
                    otpRepository.save(record);
                });
    }

    @Transactional
    public OtpCheckResult verifyOtp(String email, String otp, OtpVerification.Purpose purpose, boolean issueResetToken) {
        if (email == null || email.isBlank() || otp == null || otp.isBlank()) {
            return OtpCheckResult.fail("Email and 6-digit OTP are required.");
        }

        String normalizedEmail = email.trim().toLowerCase();
        OtpVerification record = otpRepository
                .findTopByEmailAndPurposeAndUsedFalseAndInvalidatedFalseOrderByCreatedAtDesc(normalizedEmail, purpose)
                .orElse(null);

        if (record == null) {
            return OtpCheckResult.fail("No active OTP found. Please request a new code.");
        }

        Instant now = Instant.now();
        if (now.isAfter(record.getExpiresAt())) {
            record.setInvalidated(true);
            otpRepository.save(record);
            return OtpCheckResult.fail("OTP has expired (5-minute limit). Please request a new code.");
        }

        if (record.getAttempts() >= MAX_ATTEMPTS) {
            record.setInvalidated(true);
            otpRepository.save(record);
            return OtpCheckResult.fail("Too many incorrect OTP attempts. Please request a new code.");
        }

        String expectedHash = record.getOtpHash();
        String providedHash = hmacHash(normalizedEmail + ":" + purpose.name() + ":" + otp.trim());
        boolean matches = MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.UTF_8),
                providedHash.getBytes(StandardCharsets.UTF_8)
        );

        if (!matches) {
            int nextAttempts = record.getAttempts() + 1;
            record.setAttempts(nextAttempts);
            if (nextAttempts >= MAX_ATTEMPTS) {
                record.setInvalidated(true);
            }
            otpRepository.save(record);
            int remaining = Math.max(0, MAX_ATTEMPTS - nextAttempts);
            return OtpCheckResult.fail(
                    remaining > 0
                            ? "Invalid OTP. " + remaining + " attempt(s) remaining."
                            : "Too many incorrect OTP attempts. Please request a new code."
            );
        }

        record.setUsed(true);
        String rawResetToken = null;
        if (issueResetToken && purpose == OtpVerification.Purpose.PASSWORD_RESET) {
            byte[] randomBytes = new byte[32];
            SECURE_RANDOM.nextBytes(randomBytes);
            rawResetToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
            record.setResetTokenHash(hmacHash(normalizedEmail + ":RESET:" + rawResetToken));
            record.setResetTokenExpiresAt(now.plus(RESET_TOKEN_TTL));
            record.setResetTokenUsed(false);
        }

        otpRepository.save(record);
        return OtpCheckResult.ok(rawResetToken);
    }

    @Transactional
    public boolean consumeResetToken(String email, String resetToken) {
        if (email == null || email.isBlank() || resetToken == null || resetToken.isBlank()) {
            return false;
        }
        String normalizedEmail = email.trim().toLowerCase();
        String tokenHash = hmacHash(normalizedEmail + ":RESET:" + resetToken.trim());

        OtpVerification record = otpRepository
                .findTopByEmailAndPurposeAndResetTokenHashAndResetTokenUsedFalseOrderByCreatedAtDesc(
                        normalizedEmail,
                        OtpVerification.Purpose.PASSWORD_RESET,
                        tokenHash
                )
                .orElse(null);

        if (record == null || record.getResetTokenExpiresAt() == null) {
            return false;
        }
        if (Instant.now().isAfter(record.getResetTokenExpiresAt())) {
            record.setResetTokenUsed(true);
            otpRepository.save(record);
            return false;
        }

        record.setResetTokenUsed(true);
        otpRepository.save(record);
        return true;
    }

    private String hmacHash(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacKey, "HmacSHA256"));
            byte[] digest = mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute OTP hash", e);
        }
    }

    public record OtpCheckResult(boolean valid, String message, String resetToken) {
        public static OtpCheckResult ok(String resetToken) {
            return new OtpCheckResult(true, "Verified", resetToken);
        }

        public static OtpCheckResult fail(String message) {
            return new OtpCheckResult(false, message, null);
        }
    }
}
