package com.comicbook.repository;

import com.comicbook.model.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, String> {
    Optional<PasswordResetToken> findTopByIdentifierIgnoreCaseAndOtpCodeAndUsedFalseOrderByCreatedAtDesc(
            String identifier, String otpCode);
}
