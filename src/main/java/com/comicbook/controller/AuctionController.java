package com.comicbook.controller;

import com.comicbook.model.Auction;
import com.comicbook.model.AuctionDeposit;
import com.comicbook.model.User;
import com.comicbook.model.enums.AuctionStatus;
import com.comicbook.security.CustomUserDetails;
import com.comicbook.service.AuctionService;
import com.comicbook.service.AuthService;
import com.comicbook.service.WalletService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

@Controller
@RequestMapping("/auctions")
public class AuctionController {

    private final AuctionService auctionService;
    private final AuthService authService;
    private final WalletService walletService;

    public AuctionController(AuctionService auctionService,
                             AuthService authService,
                             WalletService walletService) {
        this.auctionService = auctionService;
        this.authService = authService;
        this.walletService = walletService;
    }

    @GetMapping
    public String listAuctions(@RequestParam(required = false, defaultValue = "ALL") String status, Model model) {
        List<Auction> all = auctionService.getAllAuctions();
        List<Auction> filtered = all.stream()
                .filter(a -> "ALL".equalsIgnoreCase(status) || a.getStatus().name().equalsIgnoreCase(status))
                .toList();
        model.addAttribute("auctions", filtered);
        model.addAttribute("selectedStatus", status);
        return "auctions/list";
    }

    @GetMapping("/history")
    public String myAuctionHistory(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        model.addAttribute("bids", auctionService.getUserBids(principal.getUserId()));
        model.addAttribute("deposits", auctionService.getUserDeposits(principal.getUserId()));
        return "auctions/history";
    }

    @GetMapping("/{id}")
    public String auctionDetail(@PathVariable String id,
                                @AuthenticationPrincipal CustomUserDetails principal,
                                Model model) {
        Auction auction = auctionService.getAuctionById(id);
        model.addAttribute("auction", auction);
        model.addAttribute("bids", auctionService.getBidsOfAuction(id));
        if (principal != null) {
            AuctionDeposit dep = auctionService.getDeposit(id, principal.getUserId()).orElse(null);
            model.addAttribute("myDeposit", dep);
            model.addAttribute("wallet", walletService.getOrCreateWallet(principal.getUserId()));
        }
        return "auctions/detail";
    }

    @PostMapping("/{id}/deposit")
    public String deposit(@PathVariable String id,
                          @AuthenticationPrincipal CustomUserDetails principal,
                          RedirectAttributes ra) {
        try {
            auctionService.placeDeposit(id, principal.getUserId());
            ra.addFlashAttribute("successMessage", "Đặt cọc thành công! Bạn đã có thể ra giá cho phiên đấu giá này.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/auctions/" + id;
    }

    @PostMapping("/{id}/bid")
    public String bid(@PathVariable String id,
                      @RequestParam BigDecimal amount,
                      @AuthenticationPrincipal CustomUserDetails principal,
                      RedirectAttributes ra) {
        try {
            User user = authService.getById(principal.getUserId());
            auctionService.placeBid(id, user, amount);
            ra.addFlashAttribute("successMessage", "Đặt giá thành công: " + amount + "đ!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/auctions/" + id;
    }

    @PostMapping("/{id}/buy-now")
    public String buyNow(@PathVariable String id,
                         @AuthenticationPrincipal CustomUserDetails principal,
                         RedirectAttributes ra) {
        try {
            User user = authService.getById(principal.getUserId());
            auctionService.buyNow(id, user);
            ra.addFlashAttribute("successMessage", "Mua ngay thành công! Vui lòng bấm Thanh toán để hoàn tất đơn hàng.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/auctions/" + id;
    }

    @PostMapping("/{id}/pay")
    public String pay(@PathVariable String id,
                      @RequestParam(required = false) String shippingAddress,
                      @AuthenticationPrincipal CustomUserDetails principal,
                      RedirectAttributes ra) {
        try {
            User user = authService.getById(principal.getUserId());
            auctionService.payAuction(id, user, shippingAddress);
            ra.addFlashAttribute("successMessage", "Thanh toán đấu giá thành công! Đơn hàng đã được tạo.");
            return "redirect:/orders";
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/auctions/" + id;
        }
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable String id,
                         @AuthenticationPrincipal CustomUserDetails principal,
                         RedirectAttributes ra) {
        try {
            auctionService.cancelAuction(id, principal.getUserId(), principal.getRole().isStaff());
            ra.addFlashAttribute("successMessage", "Đã dừng phiên đấu giá và hoàn cọc cho người tham gia.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/auctions/" + id;
    }
}
