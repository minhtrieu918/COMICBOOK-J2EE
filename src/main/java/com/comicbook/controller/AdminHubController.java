package com.comicbook.controller;

import com.comicbook.model.User;
import com.comicbook.model.enums.CatalogCategory;
import com.comicbook.model.enums.OrderStatus;
import com.comicbook.model.enums.UserRole;
import com.comicbook.security.CustomUserDetails;
import com.comicbook.service.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;

@Controller
@RequestMapping("/admin")
public class AdminHubController {

    private final AdminService adminService;
    private final ComicService comicService;
    private final OrderService orderService;
    private final AuctionService auctionService;
    private final WalletService walletService;
    private final SellerService sellerService;
    private final AuthService authService;

    public AdminHubController(AdminService adminService,
                              ComicService comicService,
                              OrderService orderService,
                              AuctionService auctionService,
                              WalletService walletService,
                              SellerService sellerService,
                              AuthService authService) {
        this.adminService = adminService;
        this.comicService = comicService;
        this.orderService = orderService;
        this.auctionService = auctionService;
        this.walletService = walletService;
        this.sellerService = sellerService;
        this.authService = authService;
    }

    @GetMapping
    public String dashboard(Model model) {
        model.addAttribute("metrics", adminService.getDashboardMetrics());
        model.addAttribute("recentOrders", orderService.getAllOrders().stream().limit(8).toList());
        model.addAttribute("auditLogs", adminService.getRecentAuditLogs().stream().limit(10).toList());
        return "admin/dashboard";
    }

    @GetMapping("/sell-requests")
    public String sellRequests(Model model) {
        model.addAttribute("requests", comicService.getAllSellRequests());
        return "admin/sell-requests";
    }

    @PostMapping("/sell-requests/{id}/approve")
    public String approveSellRequest(@PathVariable String id, RedirectAttributes ra) {
        try {
            comicService.approveSellRequest(id);
            ra.addFlashAttribute("successMessage", "Đã duyệt yêu cầu và tự động đăng truyện lên sàn giao dịch!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/sell-requests";
    }

    @PostMapping("/sell-requests/{id}/reject")
    public String rejectSellRequest(@PathVariable String id, RedirectAttributes ra) {
        try {
            comicService.rejectSellRequest(id);
            ra.addFlashAttribute("successMessage", "Đã từ chối yêu cầu đăng bán.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/sell-requests";
    }

    @GetMapping("/orders")
    public String orders(Model model) {
        model.addAttribute("orders", orderService.getAllOrders());
        model.addAttribute("statuses", OrderStatus.values());
        return "admin/orders";
    }

    @PostMapping("/orders/{id}/status")
    public String updateOrderStatus(@PathVariable String id,
                                    @RequestParam OrderStatus status,
                                    @AuthenticationPrincipal CustomUserDetails principal,
                                    RedirectAttributes ra) {
        try {
            orderService.updateOrderStatus(id, status, principal.getUserId(), true);
            ra.addFlashAttribute("successMessage", "Đã cập nhật trạng thái đơn hàng.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/orders";
    }

    @GetMapping("/auctions")
    public String auctions(Model model) {
        model.addAttribute("auctionRequests", auctionService.getAllAuctionRequests());
        model.addAttribute("auctions", auctionService.getAllAuctions());
        model.addAttribute("config", auctionService.getConfig());
        return "admin/auctions";
    }

    @PostMapping("/auctions/requests/{id}/review")
    public String reviewAuctionRequest(@PathVariable String id,
                                       @RequestParam boolean approved,
                                       @RequestParam(required = false) String rejectionReason,
                                       @AuthenticationPrincipal CustomUserDetails principal,
                                       RedirectAttributes ra) {
        try {
            auctionService.reviewAuctionRequest(id, principal.getUserId(), approved, LocalDateTime.now(), rejectionReason);
            ra.addFlashAttribute("successMessage", approved ? "Đã duyệt và mở phiên đấu giá!" : "Đã từ chối yêu cầu đấu giá.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/auctions";
    }

    @PostMapping("/auctions/config")
    public String updateAuctionConfig(@RequestParam int bidIncrementPercent,
                                      @RequestParam int depositPercent,
                                      @RequestParam int buyNowMultiplier,
                                      @RequestParam int paymentDays,
                                      RedirectAttributes ra) {
        try {
            auctionService.updateConfig(bidIncrementPercent, depositPercent, buyNowMultiplier, paymentDays);
            ra.addFlashAttribute("successMessage", "Đã cập nhật cấu hình đấu giá.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/auctions";
    }

    @GetMapping("/moderation")
    public String moderation(Model model) {
        model.addAttribute("walletRequests", walletService.getAllRequests());
        model.addAttribute("sellerRegistrations", adminService.getAllSellerRegistrations());
        model.addAttribute("feedbackList", sellerService.getAllFeedbackForModeration());
        return "admin/moderation";
    }

    @PostMapping("/moderation/wallet/{id}")
    public String reviewWallet(@PathVariable String id,
                               @RequestParam boolean approved,
                               @AuthenticationPrincipal CustomUserDetails principal,
                               RedirectAttributes ra) {
        try {
            walletService.reviewWalletRequest(id, principal.getUserId(), approved);
            ra.addFlashAttribute("successMessage", approved ? "Đã duyệt giao dịch ví!" : "Đã từ chối giao dịch ví.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/moderation";
    }

    @PostMapping("/moderation/seller/{uid}")
    public String reviewSellerReg(@PathVariable String uid,
                                  @RequestParam boolean approved,
                                  @RequestParam(required = false) String rejectionReason,
                                  @AuthenticationPrincipal CustomUserDetails principal,
                                  RedirectAttributes ra) {
        try {
            User reviewer = authService.getById(principal.getUserId());
            adminService.reviewSellerRegistration(uid, reviewer, approved, rejectionReason);
            ra.addFlashAttribute("successMessage", approved ? "Đã duyệt hồ sơ Seller!" : "Đã từ chối hồ sơ Seller.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/moderation";
    }

    @PostMapping("/moderation/feedback/{id}")
    public String reviewFeedback(@PathVariable String id,
                                 @RequestParam boolean approved,
                                 RedirectAttributes ra) {
        try {
            sellerService.reviewFeedback(id, approved);
            ra.addFlashAttribute("successMessage", approved ? "Đã duyệt đánh giá Seller." : "Đã từ chối đánh giá.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/moderation";
    }

    @GetMapping("/users")
    public String users(Model model) {
        model.addAttribute("users", adminService.getAllUsers());
        model.addAttribute("roles", UserRole.values());
        model.addAttribute("auditLogs", adminService.getRecentAuditLogs());
        return "admin/users";
    }

    @PostMapping("/users/{id}/role")
    public String updateUserRole(@PathVariable String id,
                                 @RequestParam UserRole role,
                                 @AuthenticationPrincipal CustomUserDetails principal,
                                 RedirectAttributes ra) {
        try {
            User admin = authService.getById(principal.getUserId());
            adminService.updateUserRole(id, role, admin);
            ra.addFlashAttribute("successMessage", "Đã cập nhật vai trò người dùng thành " + role.getLabel());
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/reset-password")
    public String resetUserPassword(@PathVariable String id,
                                    @RequestParam String newPassword,
                                    @AuthenticationPrincipal CustomUserDetails principal,
                                    RedirectAttributes ra) {
        try {
            User admin = authService.getById(principal.getUserId());
            adminService.adminResetUserPassword(id, newPassword, admin);
            ra.addFlashAttribute("successMessage", "Đã đặt lại mật khẩu thành công và ghi nhận vào Audit Log.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @GetMapping("/catalog")
    public String catalogOptions(@RequestParam(defaultValue = "GENRE") CatalogCategory category, Model model) {
        model.addAttribute("categories", CatalogCategory.values());
        model.addAttribute("selectedCategory", category);
        model.addAttribute("options", adminService.getCatalogOptions(category));
        return "admin/catalog";
    }

    @PostMapping("/catalog/create")
    public String createCatalogOption(@RequestParam CatalogCategory category,
                                      @RequestParam String name,
                                      @RequestParam(required = false) String description,
                                      RedirectAttributes ra) {
        try {
            adminService.createCatalogOption(category, name, description);
            ra.addFlashAttribute("successMessage", "Đã thêm danh mục mới: " + name);
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/catalog?category=" + category.name();
    }

    @PostMapping("/catalog/{id}/toggle-delete")
    public String toggleCatalogOption(@PathVariable String id,
                                      @RequestParam CatalogCategory category,
                                      RedirectAttributes ra) {
        try {
            adminService.toggleCatalogOptionDeleted(id);
            ra.addFlashAttribute("successMessage", "Đã cập nhật trạng thái hiển thị của mục danh mục.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/catalog?category=" + category.name();
    }
}
