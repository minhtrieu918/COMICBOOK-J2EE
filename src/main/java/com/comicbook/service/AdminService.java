package com.comicbook.service;

import com.comicbook.model.*;
import com.comicbook.model.enums.AuctionStatus;
import com.comicbook.model.enums.CatalogCategory;
import com.comicbook.model.enums.OrderStatus;
import com.comicbook.model.enums.UserRole;
import com.comicbook.repository.*;
import com.comicbook.security.PasswordValidator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final ComicRepository comicRepository;
    private final ComicOrderRepository orderRepository;
    private final SellRequestRepository sellRequestRepository;
    private final AuctionRepository auctionRepository;
    private final AuctionRequestRepository auctionRequestRepository;
    private final WalletRequestRepository walletRequestRepository;
    private final SellerRegistrationRequestRepository sellerRegRepository;
    private final SellerProfileRepository sellerProfileRepository;
    private final SellerFeedbackRepository feedbackRepository;
    private final CatalogOptionRepository catalogOptionRepository;
    private final AdminAuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;

    public AdminService(UserRepository userRepository,
                        ComicRepository comicRepository,
                        ComicOrderRepository orderRepository,
                        SellRequestRepository sellRequestRepository,
                        AuctionRepository auctionRepository,
                        AuctionRequestRepository auctionRequestRepository,
                        WalletRequestRepository walletRequestRepository,
                        SellerRegistrationRequestRepository sellerRegRepository,
                        SellerProfileRepository sellerProfileRepository,
                        SellerFeedbackRepository feedbackRepository,
                        CatalogOptionRepository catalogOptionRepository,
                        AdminAuditLogRepository auditLogRepository,
                        PasswordEncoder passwordEncoder,
                        NotificationService notificationService) {
        this.userRepository = userRepository;
        this.comicRepository = comicRepository;
        this.orderRepository = orderRepository;
        this.sellRequestRepository = sellRequestRepository;
        this.auctionRepository = auctionRepository;
        this.auctionRequestRepository = auctionRequestRepository;
        this.walletRequestRepository = walletRequestRepository;
        this.sellerRegRepository = sellerRegRepository;
        this.sellerProfileRepository = sellerProfileRepository;
        this.feedbackRepository = feedbackRepository;
        this.catalogOptionRepository = catalogOptionRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.notificationService = notificationService;
    }

    public Map<String, Long> getDashboardMetrics() {
        Map<String, Long> m = new LinkedHashMap<>();
        m.put("users", userRepository.count());
        m.put("activeComics", comicRepository.countByStatusAndDeletedFalse("active"));
        m.put("orders", orderRepository.count());
        m.put("pendingOrders", orderRepository.countByStatus(OrderStatus.PENDING));
        m.put("pendingSellRequests", sellRequestRepository.countByStatus("Chờ duyệt"));
        m.put("pendingAuctionRequests", auctionRequestRepository.countByStatus("pending"));
        m.put("activeAuctions", auctionRepository.countByStatus(AuctionStatus.ACTIVE));
        m.put("pendingWalletRequests", walletRequestRepository.countByStatus("pending"));
        m.put("pendingSellerRegs", sellerRegRepository.countByStatus("pending"));
        m.put("pendingFeedback", feedbackRepository.countByStatus("pending"));
        return m;
    }

    public List<User> getAllUsers() {
        return userRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<SellerRegistrationRequest> getAllSellerRegistrations() {
        return sellerRegRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<AdminAuditLog> getRecentAuditLogs() {
        return auditLogRepository.findTop50ByOrderByCreatedAtDesc();
    }

    @Transactional
    public void reviewSellerRegistration(String targetUid, User reviewer, boolean approved, String rejectionReason) {
        SellerRegistrationRequest req = sellerRegRepository.findById(targetUid)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hồ sơ đăng ký Seller."));
        if (!"pending".equals(req.getStatus())) {
            throw new IllegalStateException("Hồ sơ này đã được xử lý.");
        }
        User target = userRepository.findById(targetUid)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản người dùng."));

        LocalDateTime now = LocalDateTime.now();
        req.setReviewedBy(reviewer.getId());
        req.setReviewedAt(now);

        if (!approved) {
            req.setStatus("rejected");
            req.setRejectionReason(rejectionReason == null || rejectionReason.isBlank() ? "Hồ sơ chưa đầy đủ" : rejectionReason.trim());
            sellerRegRepository.save(req);
            notificationService.notify(targetUid, "SELLER_REGISTRATION_REJECTED",
                    "Yêu cầu đăng ký Seller bị từ chối", req.getRejectionReason(), "/profile");
            return;
        }

        req.setStatus("approved");
        sellerRegRepository.save(req);

        target.setRole(UserRole.SELLER);
        target.setFullName(req.getFullName());
        target.setPhone(req.getPhone());
        userRepository.save(target);

        SellerProfile profile = sellerProfileRepository.findById(targetUid).orElse(new SellerProfile());
        profile.setUserId(targetUid);
        profile.setFullName(req.getFullName());
        profile.setBusinessName(req.getBusinessName());
        profile.setPhone(req.getPhone());
        profile.setAddress(req.getAddress());
        profile.setApprovalStatus("approved");
        profile.setStatus("active");
        sellerProfileRepository.save(profile);

        logAudit(reviewer, target, "APPROVE_SELLER", "Duyệt hồ sơ Seller: " + req.getBusinessName());
        notificationService.notify(targetUid, "SELLER_REGISTRATION_APPROVED",
                "Đăng ký Seller đã được duyệt!",
                "Chúc mừng! Bạn đã có thể đăng bán truyện và tạo phiên đấu giá trong Seller Hub.",
                "/seller");
    }

    @Transactional
    public void updateUserRole(String targetUid, UserRole newRole, User admin) {
        User target = userRepository.findById(targetUid)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng."));
        if (target.getId().equals(admin.getId()) && newRole != UserRole.ADMIN) {
            throw new IllegalStateException("Bạn không thể tự hạ quyền Admin của chính mình.");
        }
        UserRole oldRole = target.getRole();
        target.setRole(newRole);
        userRepository.save(target);

        if (newRole == UserRole.SELLER && !sellerProfileRepository.existsById(targetUid)) {
            SellerProfile sp = new SellerProfile();
            sp.setUserId(targetUid);
            sp.setFullName(target.getFullName());
            sp.setBusinessName(target.getFullName());
            sp.setPhone(target.getPhone());
            sp.setApprovalStatus("approved");
            sellerProfileRepository.save(sp);
        }
        logAudit(admin, target, "CHANGE_ROLE", "Đổi vai trò từ " + oldRole + " sang " + newRole);
    }

    @Transactional
    public void adminResetUserPassword(String targetUid, String newPassword, User admin) {
        String pwError = PasswordValidator.validateStrongPassword(newPassword);
        if (pwError != null) throw new IllegalArgumentException(pwError);
        User target = userRepository.findById(targetUid)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng."));
        target.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(target);
        logAudit(admin, target, "SET_USER_PASSWORD", "Admin đặt lại mật khẩu cho tài khoản " + target.getEmail());
    }

    public List<CatalogOption> getCatalogOptions(CatalogCategory category) {
        return catalogOptionRepository.findByCategoryOrderByNameAsc(category);
    }

    @Transactional
    public void createCatalogOption(CatalogCategory category, String name, String description) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Tên danh mục không được để trống.");
        CatalogOption opt = new CatalogOption();
        opt.setCategory(category);
        opt.setName(name.trim());
        opt.setDescription(description == null ? "" : description.trim());
        opt.setDeleted(false);
        catalogOptionRepository.save(opt);
    }

    @Transactional
    public void toggleCatalogOptionDeleted(String id) {
        CatalogOption opt = catalogOptionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy danh mục."));
        opt.setDeleted(!opt.isDeleted());
        catalogOptionRepository.save(opt);
    }

    private void logAudit(User actor, User target, String action, String detail) {
        AdminAuditLog log = new AdminAuditLog();
        log.setActorId(actor.getId());
        log.setActorEmail(actor.getEmail());
        log.setTargetUserId(target != null ? target.getId() : null);
        log.setTargetEmail(target != null ? target.getEmail() : null);
        log.setAction(action);
        log.setDetail(detail);
        auditLogRepository.save(log);
    }
}
