package com.comicbook.service;

import com.comicbook.model.PasswordResetToken;
import com.comicbook.model.SellerRegistrationRequest;
import com.comicbook.model.User;
import com.comicbook.model.Wallet;
import com.comicbook.model.enums.UserRole;
import com.comicbook.repository.PasswordResetTokenRepository;
import com.comicbook.repository.SellerRegistrationRequestRepository;
import com.comicbook.repository.UserRepository;
import com.comicbook.repository.WalletRepository;
import com.comicbook.security.PasswordValidator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final SellerRegistrationRequestRepository sellerRegRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;
    private final SecureRandom random = new SecureRandom();

    public AuthService(UserRepository userRepository,
                       WalletRepository walletRepository,
                       PasswordResetTokenRepository tokenRepository,
                       SellerRegistrationRequestRepository sellerRegRepository,
                       PasswordEncoder passwordEncoder,
                       NotificationService notificationService) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.tokenRepository = tokenRepository;
        this.sellerRegRepository = sellerRegRepository;
        this.passwordEncoder = passwordEncoder;
        this.notificationService = notificationService;
    }

    @Transactional
    public User register(String fullName, String email, String phone, String password, String confirmPassword) {
        if (fullName == null || fullName.trim().length() < 2) {
            throw new IllegalArgumentException("Vui lòng nhập họ tên hợp lệ (ít nhất 2 ký tự).");
        }
        if (!PasswordValidator.isValidEmail(email)) {
            throw new IllegalArgumentException("Email chưa đúng định dạng.");
        }
        if (!PasswordValidator.isValidPhone(phone)) {
            throw new IllegalArgumentException("Số điện thoại chưa đúng định dạng Việt Nam (10 số bắt đầu bằng 0 hoặc +84).");
        }
        String pwError = PasswordValidator.validateStrongPassword(password);
        if (pwError != null) {
            throw new IllegalArgumentException(pwError);
        }
        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Mật khẩu xác nhận không khớp.");
        }
        String cleanEmail = email.trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            throw new IllegalArgumentException("Email này đã được sử dụng.");
        }

        User user = new User();
        user.setFullName(fullName.trim());
        user.setEmail(cleanEmail);
        user.setPhone(phone.trim());
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole(UserRole.CUSTOMER);
        user.setActive(true);
        user = userRepository.save(user);

        Wallet wallet = new Wallet(user.getId());
        walletRepository.save(wallet);

        notificationService.notify(
                user.getId(),
                "WELCOME",
                "Chào mừng đến với ComicBook!",
                "Tài khoản và Ví ComicBook của bạn đã sẵn sàng. Hãy khám phá kho truyện tranh và phiên đấu giá ngay.",
                "/"
        );
        return user;
    }

    @Transactional
    public String requestPasswordResetOtp(String identifier) {
        String trimmed = identifier == null ? "" : identifier.trim();
        User user = userRepository.findByEmailIgnoreCase(trimmed)
                .or(() -> userRepository.findByPhone(trimmed))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản với email hoặc số điện thoại này."));

        String otp = String.format("%06d", random.nextInt(1_000_000));
        PasswordResetToken token = new PasswordResetToken();
        token.setUserId(user.getId());
        token.setIdentifier(trimmed);
        token.setOtpCode(otp);
        token.setExpiresAt(LocalDateTime.now().plusSeconds(120));
        token.setUsed(false);
        tokenRepository.save(token);
        return otp;
    }

    @Transactional
    public void resetPasswordWithOtp(String identifier, String otpCode, String newPassword, String confirmPassword) {
        String pwError = PasswordValidator.validateStrongPassword(newPassword);
        if (pwError != null) throw new IllegalArgumentException(pwError);
        if (!newPassword.equals(confirmPassword)) {
            throw new IllegalArgumentException("Mật khẩu xác nhận không khớp.");
        }
        PasswordResetToken token = tokenRepository
                .findTopByIdentifierIgnoreCaseAndOtpCodeAndUsedFalseOrderByCreatedAtDesc(identifier.trim(), otpCode.trim())
                .orElseThrow(() -> new IllegalArgumentException("Mã OTP không hợp lệ hoặc đã được sử dụng."));
        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Mã OTP đã hết hạn (quá 120 giây). Vui lòng gửi lại mã mới.");
        }
        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản không tồn tại."));
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        token.setUsed(true);
        tokenRepository.save(token);
    }

    @Transactional
    public void updateProfile(String userId, String fullName, String phone) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng."));
        if (fullName == null || fullName.trim().length() < 2) {
            throw new IllegalArgumentException("Họ tên không hợp lệ.");
        }
        if (phone != null && !phone.isBlank() && !PasswordValidator.isValidPhone(phone)) {
            throw new IllegalArgumentException("Số điện thoại chưa đúng định dạng.");
        }
        user.setFullName(fullName.trim());
        user.setPhone(phone != null ? phone.trim() : "");
        userRepository.save(user);
    }

    @Transactional
    public void submitSellerRegistration(String userId, String fullName, String businessName,
                                         String phone, String address, String bankAccount, String verificationDocument) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
        if (user.getRole() == UserRole.SELLER || user.getRole() == UserRole.ADMIN) {
            throw new IllegalStateException("Tài khoản của bạn đã có quyền người bán.");
        }
        Optional<SellerRegistrationRequest> existing = sellerRegRepository.findById(userId);
        if (existing.isPresent() && "pending".equals(existing.get().getStatus())) {
            throw new IllegalStateException("Yêu cầu đăng ký Seller của bạn đang chờ Admin duyệt.");
        }
        SellerRegistrationRequest req = existing.orElse(new SellerRegistrationRequest());
        req.setUserId(userId);
        req.setFullName(fullName.trim());
        req.setBusinessName(businessName == null || businessName.isBlank() ? fullName.trim() : businessName.trim());
        req.setPhone(phone.trim());
        req.setAddress(address.trim());
        req.setBankAccount(bankAccount.trim());
        req.setVerificationDocument(verificationDocument.trim());
        req.setStatus("pending");
        req.setRejectionReason(null);
        sellerRegRepository.save(req);
    }

    public Optional<SellerRegistrationRequest> getSellerRegistration(String userId) {
        return sellerRegRepository.findById(userId);
    }

    public User getById(String userId) {
        return userRepository.findById(userId).orElseThrow(() -> new IllegalArgumentException("Người dùng không tồn tại."));
    }
}
