package com.comicbook.controller;

import com.comicbook.model.User;
import com.comicbook.repository.UserRepository;
import com.comicbook.security.CustomUserDetails;
import com.comicbook.service.CartService;
import com.comicbook.service.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAdvice {

    private final UserRepository userRepository;
    private final CartService cartService;
    private final NotificationService notificationService;

    public GlobalModelAdvice(UserRepository userRepository,
                             CartService cartService,
                             NotificationService notificationService) {
        this.userRepository = userRepository;
        this.cartService = cartService;
        this.notificationService = notificationService;
    }

    @ModelAttribute("currentUser")
    public User currentUser(@AuthenticationPrincipal CustomUserDetails principal) {
        if (principal == null) return null;
        return userRepository.findById(principal.getUserId()).orElse(null);
    }

    @ModelAttribute("cartCount")
    public int cartCount(HttpSession session) {
        return cartService.getTotalQuantity(session);
    }

    @ModelAttribute("unreadNotifications")
    public long unreadNotifications(@AuthenticationPrincipal CustomUserDetails principal) {
        if (principal == null) return 0;
        return notificationService.countUnread(principal.getUserId());
    }

    @ModelAttribute("currentPath")
    public String currentPath(HttpServletRequest request) {
        String uri = request != null ? request.getRequestURI() : "";
        return uri != null ? uri : "";
    }
}
