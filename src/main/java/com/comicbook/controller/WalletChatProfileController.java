package com.comicbook.controller;

import com.comicbook.model.ChatRoom;
import com.comicbook.model.SellerProfile;
import com.comicbook.model.User;
import com.comicbook.security.CustomUserDetails;
import com.comicbook.service.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

@Controller
public class WalletChatProfileController {

    private final WalletService walletService;
    private final NotificationService notificationService;
    private final ChatService chatService;
    private final AuthService authService;
    private final SellerService sellerService;
    private final ComicService comicService;

    public WalletChatProfileController(WalletService walletService,
                                       NotificationService notificationService,
                                       ChatService chatService,
                                       AuthService authService,
                                       SellerService sellerService,
                                       ComicService comicService) {
        this.walletService = walletService;
        this.notificationService = notificationService;
        this.chatService = chatService;
        this.authService = authService;
        this.sellerService = sellerService;
        this.comicService = comicService;
    }

    // --- WALLET ---
    @GetMapping("/wallet")
    public String walletPage(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        model.addAttribute("wallet", walletService.getOrCreateWallet(principal.getUserId()));
        model.addAttribute("transactions", walletService.getTransactions(principal.getUserId()));
        model.addAttribute("requests", walletService.getUserRequests(principal.getUserId()));
        return "wallet/index";
    }

    @PostMapping("/wallet/request")
    public String createWalletRequest(@AuthenticationPrincipal CustomUserDetails principal,
                                      @RequestParam String type,
                                      @RequestParam BigDecimal amount,
                                      @RequestParam(required = false) String paymentMethod,
                                      @RequestParam(required = false) String bankInfo,
                                      RedirectAttributes ra) {
        try {
            walletService.createWalletRequest(principal.getUserId(), type, amount, paymentMethod, bankInfo);
            ra.addFlashAttribute("successMessage", "Đã gửi yêu cầu " + ("withdraw".equals(type) ? "rút tiền" : "nạp tiền") + ". Đang chờ Admin/Moderator xác nhận.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/wallet";
    }

    // --- NOTIFICATIONS ---
    @GetMapping("/notifications")
    public String notificationsPage(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        model.addAttribute("notifications", notificationService.getUserNotifications(principal.getUserId()));
        return "notifications/index";
    }

    @PostMapping("/notifications/{id}/read")
    public String markRead(@PathVariable String id,
                           @RequestParam(required = false) String linkUrl,
                           @AuthenticationPrincipal CustomUserDetails principal) {
        notificationService.markAsRead(id, principal.getUserId());
        if (linkUrl != null && linkUrl.startsWith("/")) {
            return "redirect:" + linkUrl;
        }
        return "redirect:/notifications";
    }

    @PostMapping("/notifications/read-all")
    public String markAllRead(@AuthenticationPrincipal CustomUserDetails principal, RedirectAttributes ra) {
        notificationService.markAllAsRead(principal.getUserId());
        ra.addFlashAttribute("successMessage", "Đã đánh dấu tất cả thông báo là đã đọc.");
        return "redirect:/notifications";
    }

    // --- CHAT ---
    @GetMapping("/chat")
    public String chatList(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        model.addAttribute("rooms", chatService.getUserRooms(principal.getUserId()));
        return "chat/list";
    }

    @PostMapping("/chat/start")
    public String startChat(@RequestParam String partnerUid,
                            @RequestParam(required = false) String title,
                            @AuthenticationPrincipal CustomUserDetails principal,
                            RedirectAttributes ra) {
        try {
            User user = authService.getById(principal.getUserId());
            ChatRoom room = chatService.getOrCreateRoom(user, partnerUid, title);
            return "redirect:/chat/" + room.getId();
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/chat";
        }
    }

    @GetMapping("/chat/{roomId}")
    public String chatRoom(@PathVariable String roomId,
                           @AuthenticationPrincipal CustomUserDetails principal,
                           Model model,
                           RedirectAttributes ra) {
        try {
            ChatRoom room = chatService.getRoomForUser(roomId, principal.getUserId());
            model.addAttribute("rooms", chatService.getUserRooms(principal.getUserId()));
            model.addAttribute("activeRoom", room);
            model.addAttribute("messages", chatService.getMessages(roomId));
            return "chat/room";
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/chat";
        }
    }

    @PostMapping("/chat/{roomId}/send")
    public String sendMessage(@PathVariable String roomId,
                              @RequestParam String content,
                              @AuthenticationPrincipal CustomUserDetails principal,
                              RedirectAttributes ra) {
        try {
            User sender = authService.getById(principal.getUserId());
            chatService.sendMessage(roomId, sender, content);
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/chat/" + roomId;
    }

    // --- PROFILE & SELLER REGISTRATION ---
    @GetMapping("/profile")
    public String profilePage(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        model.addAttribute("user", authService.getById(principal.getUserId()));
        model.addAttribute("wallet", walletService.getOrCreateWallet(principal.getUserId()));
        model.addAttribute("sellerRequest", authService.getSellerRegistration(principal.getUserId()).orElse(null));
        return "profile/index";
    }

    @PostMapping("/profile/update")
    public String updateProfile(@AuthenticationPrincipal CustomUserDetails principal,
                                @RequestParam String fullName,
                                @RequestParam String phone,
                                RedirectAttributes ra) {
        try {
            authService.updateProfile(principal.getUserId(), fullName, phone);
            ra.addFlashAttribute("successMessage", "Cập nhật hồ sơ cá nhân thành công!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/profile";
    }

    @GetMapping("/profile/seller-register")
    public String sellerRegisterPage(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        model.addAttribute("user", authService.getById(principal.getUserId()));
        model.addAttribute("existingRequest", authService.getSellerRegistration(principal.getUserId()).orElse(null));
        return "profile/seller-register";
    }

    @PostMapping("/profile/seller-register")
    public String submitSellerRegistration(@AuthenticationPrincipal CustomUserDetails principal,
                                           @RequestParam String fullName,
                                           @RequestParam String businessName,
                                           @RequestParam String phone,
                                           @RequestParam String address,
                                           @RequestParam String bankAccount,
                                           @RequestParam String verificationDocument,
                                           RedirectAttributes ra) {
        try {
            authService.submitSellerRegistration(principal.getUserId(), fullName, businessName,
                    phone, address, bankAccount, verificationDocument);
            ra.addFlashAttribute("successMessage", "Đã gửi hồ sơ đăng ký Seller! Vui lòng chờ Admin phê duyệt.");
            return "redirect:/profile";
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/profile/seller-register";
        }
    }

    // --- PUBLIC SELLER SHOP ---
    @GetMapping("/sellers/{sellerUid}")
    public String sellerPublicProfile(@PathVariable String sellerUid,
                                      @AuthenticationPrincipal CustomUserDetails principal,
                                      Model model) {
        SellerProfile seller = sellerService.getOrCreateProfile(sellerUid);
        model.addAttribute("seller", seller);
        model.addAttribute("comics", comicService.getSellerComics(sellerUid));
        model.addAttribute("feedbackList", sellerService.getApprovedFeedback(sellerUid));
        model.addAttribute("following", principal != null && sellerService.isFollowing(principal.getUserId(), sellerUid));
        return "profile/seller-public";
    }

    @PostMapping("/sellers/{sellerUid}/follow")
    public String toggleFollow(@PathVariable String sellerUid,
                               @AuthenticationPrincipal CustomUserDetails principal,
                               RedirectAttributes ra) {
        try {
            boolean following = sellerService.toggleFollow(principal.getUserId(), sellerUid);
            ra.addFlashAttribute("successMessage", following ? "Đã theo dõi shop!" : "Đã hủy theo dõi shop.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/sellers/" + sellerUid;
    }

    @PostMapping("/sellers/{sellerUid}/feedback")
    public String submitFeedback(@PathVariable String sellerUid,
                                 @RequestParam int rating,
                                 @RequestParam String content,
                                 @RequestParam(defaultValue = "false") boolean isReport,
                                 @AuthenticationPrincipal CustomUserDetails principal,
                                 RedirectAttributes ra) {
        try {
            User author = authService.getById(principal.getUserId());
            sellerService.submitFeedback(sellerUid, author, rating, content, isReport);
            ra.addFlashAttribute("successMessage", "Đã gửi đánh giá! Đánh giá sẽ hiển thị sau khi Moderator kiểm duyệt.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/sellers/" + sellerUid;
    }
}
