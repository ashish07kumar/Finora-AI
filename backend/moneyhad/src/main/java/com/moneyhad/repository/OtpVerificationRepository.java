package com.moneyhad.repository;

import com.moneyhad.entity.OtpVerification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface OtpVerificationRepository extends JpaRepository<OtpVerification, Long> {

    Optional<OtpVerification> findTopByEmailAndPurposeAndUsedFalseAndInvalidatedFalseOrderByCreatedAtDesc(
            String email,
            OtpVerification.Purpose purpose
    );

    Optional<OtpVerification> findTopByEmailAndPurposeAndResetTokenHashAndResetTokenUsedFalseOrderByCreatedAtDesc(
            String email,
            OtpVerification.Purpose purpose,
            String resetTokenHash
    );

    @Modifying
    @Query("UPDATE OtpVerification o SET o.invalidated = true WHERE o.email = :email AND o.purpose = :purpose AND o.used = false AND o.invalidated = false")
    int invalidateActiveOtps(@Param("email") String email, @Param("purpose") OtpVerification.Purpose purpose);
}
