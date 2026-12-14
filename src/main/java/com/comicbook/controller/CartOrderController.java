package com.comicbook.controller;

import com.comicbook.model.Comic;
import com.comicbook.model.ComicOrder;
import com.comicbook.model.User;
import com.comicbook.model.Wallet;
import com.comicbook.security.CustomUserDetails;
import com.comicbook.service.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class CartOrderController {

    private final CartService cartService;
    private final ComicService comicService;
    private final OrderService orderService;
    private final AuthService authService;
    private final WalletService walletService;

    public CartOrderController(CartService cartService,
                               ComicService comicService,
                               OrderService orderService,
                               AuthService authService,
                               WalletService walletService) {
        this.cartService = cartService;
        this.comicService = comicService;
        this.orderService = orderService;
        this.authService = authService;
        this.walletService = walletService;
    }

    @GetMapping("/cart")
    public String cartPage(HttpSession session, Model model) {
        List<String> notices = cartService.syncCart(session, id -> comicService.getComicById(id));
        if (!notices.isEmpty()) {
            model.addAttribute("errorMessage", String.join(" ", notices));
        }
        model.addAttribute("items", cartService.getItems(session));
        model.addAttribute("totalAmount", cartService.getTotalAmount(session));
        return "orders/cart";
    }

    @PostMapping("/cart/add")
    public String addToCart(@RequestParam String comicId,
                            @RequestParam(defaultValue = "1") int quantity,
                            @RequestParam(required = false) String redirectTo,
                            HttpSession session,
                            RedirectAttributes ra) {
        try {
            Comic comic = comicService.getComicById(comicId);
            cartService.addToCart(session, comic, quantity);
            ra.addFlashAttribute("successMessage", "Đã thêm \"" + comic.getTitle() + "\" vào giỏ hàng.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        boolean safeRedirect = redirectTo != null && redirectTo.startsWith("/") && !redirectTo.startsWith("//");
        return "redirect:" + (safeRedirect ? redirectTo : "/cart");
    }

    @PostMapping("/cart/update")
    public String updateCart(@RequestParam String comicId,
                             @RequestParam int quantity,
                             HttpSession session) {
        cartService.syncCart(session, id -> comicService.getComicById(id));
        cartService.updateQuantity(session, comicId, quantity);
        return "redirect:/cart";
    }

    @PostMapping("/cart/remove")
    public String removeFromCart(@RequestParam String comicId, HttpSession session) {
        cartService.remove(session, comicId);
        return "redirect:/cart";
    }

    @GetMapping("/checkout")
    public String checkoutPage(@AuthenticationPrincipal CustomUserDetails principal,
                               HttpSession session,
                               Model model,
                               RedirectAttributes ra) {
        List<String> notices = cartService.syncCart(session, id -> comicService.getComicById(id));
        if (!notices.isEmpty()) {
            ra.addFlashAttribute("errorMessage", String.join(" ", notices));
            return "redirect:/cart";
        }
        List<CartService.CartItem> items = cartService.getItems(session);
        if (items.isEmpty()) {
            ra.addFlashAttribute("errorMessage", "Giỏ hàng của bạn đang trống.");
            return "redirect:/cart";
        }
        Wallet wallet = walletService.getOrCreateWallet(principal.getUserId());
        model.addAttribute("items", items);
        model.addAttribute("totalAmount", cartService.getTotalAmount(session));
        model.addAttribute("wallet", wallet);
        return "orders/checkout";
    }

    @PostMapping("/checkout")
    public String placeOrder(@AuthenticationPrincipal CustomUserDetails principal,
                             @RequestParam String shippingAddress,
                             @RequestParam String buyerPhone,
                             @RequestParam String paymentMethod,
                             HttpSession session,
                             RedirectAttributes ra) {
        try {
            User buyer = authService.getById(principal.getUserId());
            List<CartService.CartItem> items = cartService.getItems(session);
            List<ComicOrder> orders = orderService.checkoutCart(buyer, items, shippingAddress, buyerPhone, paymentMethod);
            cartService.clear(session);
            ra.addFlashAttribute("successMessage", "Đặt hàng thành công " + orders.size() + " đơn hàng! Tồn kho đã được cập nhật.");
            return "redirect:/orders";
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/checkout";
        }
    }

    @GetMapping("/orders")
    public String myOrders(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        model.addAttribute("orders", orderService.getBuyerOrders(principal.getUserId()));
        return "orders/list";
    }

    @GetMapping("/orders/{id}")
    public String orderDetail(@PathVariable String id,
                              @AuthenticationPrincipal CustomUserDetails principal,
                              Model model,
                              RedirectAttributes ra) {
        ComicOrder order = orderService.getOrderById(id);
        boolean isOwner = principal.getUserId().equals(order.getBuyerId())
                || principal.getUserId().equals(order.getSellerUid())
                || principal.getRole().isStaff();
        if (!isOwner) {
            ra.addFlashAttribute("errorMessage", "Bạn không có quyền xem đơn hàng này.");
            return "redirect:/orders";
        }
        model.addAttribute("order", order);
        return "orders/detail";
    }
}
