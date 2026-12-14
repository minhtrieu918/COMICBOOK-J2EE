package com.comicbook.controller;

import com.comicbook.model.Comic;
import com.comicbook.model.enums.CatalogCategory;
import com.comicbook.model.enums.OrderStatus;
import com.comicbook.security.CustomUserDetails;
import com.comicbook.service.AuctionService;
import com.comicbook.service.ComicService;
import com.comicbook.service.FileStorageService;
import com.comicbook.service.OrderService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

@Controller
@RequestMapping("/seller")
public class SellerHubController {

    private final ComicService comicService;
    private final OrderService orderService;
    private final AuctionService auctionService;
    private final FileStorageService fileStorageService;

    public SellerHubController(ComicService comicService,
                               OrderService orderService,
                               AuctionService auctionService,
                               FileStorageService fileStorageService) {
        this.comicService = comicService;
        this.orderService = orderService;
        this.auctionService = auctionService;
        this.fileStorageService = fileStorageService;
    }

    @GetMapping
    public String dashboard(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        String uid = principal.getUserId();
        model.addAttribute("revenue", orderService.calculateSellerRevenue(uid));
        model.addAttribute("listings", comicService.getSellerComics(uid));
        model.addAttribute("sellRequests", comicService.getUserSellRequests(uid));
        model.addAttribute("orders", orderService.getSellerOrders(uid));
        model.addAttribute("auctions", auctionService.getSellerAuctions(uid));
        return "seller/dashboard";
    }

    @GetMapping("/listings")
    public String listings(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        model.addAttribute("listings", comicService.getSellerComics(principal.getUserId()));
        model.addAttribute("sellRequests", comicService.getUserSellRequests(principal.getUserId()));
        return "seller/listings";
    }

    @PostMapping("/listings/{id}/update")
    public String updateListing(@PathVariable String id,
                                @RequestParam BigDecimal price,
                                @RequestParam int stock,
                                @RequestParam String status,
                                @AuthenticationPrincipal CustomUserDetails principal,
                                RedirectAttributes ra) {
        try {
            comicService.updateSellerListing(id, principal.getUserId(), principal.getRole().isStaff(), price, stock, status);
            ra.addFlashAttribute("successMessage", "Cập nhật thông tin truyện thành công!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/seller/listings";
    }

    @GetMapping("/sell-requests/new")
    public String newSellRequestPage(Model model) {
        model.addAttribute("genres", comicService.getActiveOptions(CatalogCategory.GENRE));
        model.addAttribute("conditions", comicService.getActiveOptions(CatalogCategory.CONDITION));
        model.addAttribute("editions", comicService.getActiveOptions(CatalogCategory.EDITION));
        return "seller/create-listing";
    }

    @PostMapping("/sell-requests/new")
    public String submitSellRequest(@AuthenticationPrincipal CustomUserDetails principal,
                                    @RequestParam String title,
                                    @RequestParam String author,
                                    @RequestParam BigDecimal price,
                                    @RequestParam(defaultValue = "1") int stock,
                                    @RequestParam String genre,
                                    @RequestParam String conditionName,
                                    @RequestParam(required = false) String edition,
                                    @RequestParam(required = false) String publisher,
                                    @RequestParam(required = false) String image,
                                    @RequestParam(required = false) MultipartFile imageFile,
                                    @RequestParam(required = false) String description,
                                    RedirectAttributes ra) {
        try {
            String resolvedImage = image;
            if (imageFile != null && !imageFile.isEmpty()) {
                resolvedImage = fileStorageService.storeComicImage(imageFile);
            }
            comicService.createSellRequest(principal.getUserId(), title, author, price, description,
                    genre, conditionName, edition, publisher, stock, resolvedImage);
            ra.addFlashAttribute("successMessage", "Đã gửi yêu cầu đăng bán truyện! Trạng thái mặc định: Chờ duyệt.");
            return "redirect:/seller/listings";
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/seller/sell-requests/new";
        }
    }

    @GetMapping("/orders")
    public String sellerOrders(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        model.addAttribute("orders", orderService.getSellerOrders(principal.getUserId()));
        model.addAttribute("statuses", OrderStatus.values());
        return "seller/orders";
    }

    @PostMapping("/orders/{id}/status")
    public String updateSellerOrderStatus(@PathVariable String id,
                                          @RequestParam OrderStatus status,
                                          @AuthenticationPrincipal CustomUserDetails principal,
                                          RedirectAttributes ra) {
        try {
            orderService.updateOrderStatus(id, status, principal.getUserId(), principal.getRole().isStaff());
            ra.addFlashAttribute("successMessage", "Đã cập nhật trạng thái đơn hàng sang: " + status.getLabel());
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/seller/orders";
    }

    @GetMapping("/auctions")
    public String sellerAuctions(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        String uid = principal.getUserId();
        List<Comic> eligibleComics = comicService.getSellerComics(uid).stream()
                .filter(c -> "active".equals(c.getStatus()) && c.getStock() > 0)
                .toList();
        model.addAttribute("eligibleComics", eligibleComics);
        model.addAttribute("auctionRequests", auctionService.getSellerAuctionRequests(uid));
        model.addAttribute("auctions", auctionService.getSellerAuctions(uid));
        model.addAttribute("config", auctionService.getConfig());
        return "seller/auctions";
    }

    @PostMapping("/auctions/request")
    public String createAuctionRequest(@AuthenticationPrincipal CustomUserDetails principal,
                                       @RequestParam String comicId,
                                       @RequestParam(defaultValue = "3") int durationDays,
                                       @RequestParam(required = false) BigDecimal buyNowPrice,
                                       RedirectAttributes ra) {
        try {
            auctionService.createAuctionRequest(principal.getUserId(), comicId, durationDays, buyNowPrice);
            ra.addFlashAttribute("successMessage", "Đã gửi yêu cầu tạo phiên đấu giá! Chờ Admin/Moderator phê duyệt.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/seller/auctions";
    }
}
