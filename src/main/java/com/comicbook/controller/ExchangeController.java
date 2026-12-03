package com.comicbook.controller;

import com.comicbook.model.User;
import com.comicbook.security.CustomUserDetails;
import com.comicbook.service.AuthService;
import com.comicbook.service.ExchangeService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/exchange")
public class ExchangeController {

    private final ExchangeService exchangeService;
    private final AuthService authService;

    public ExchangeController(ExchangeService exchangeService, AuthService authService) {
        this.exchangeService = exchangeService;
        this.authService = authService;
    }

    @GetMapping
    public String listPosts(Model model) {
        model.addAttribute("posts", exchangeService.getAllPosts());
        return "exchange/list";
    }

    @GetMapping("/new")
    public String newPostPage() {
        return "exchange/create";
    }

    @PostMapping("/new")
    public String createPost(@AuthenticationPrincipal CustomUserDetails principal,
                             @RequestParam String title,
                             @RequestParam String offeredComic,
                             @RequestParam(required = false) String wantedComic,
                             @RequestParam(required = false) String comicAuthor,
                             @RequestParam(required = false) String conditionName,
                             @RequestParam(required = false) String content,
                             @RequestParam(required = false) String contactDetails,
                             RedirectAttributes ra) {
        try {
            User user = authService.getById(principal.getUserId());
            exchangeService.createPost(user, title, offeredComic, wantedComic, comicAuthor, conditionName, content, contactDetails);
            ra.addFlashAttribute("successMessage", "Đăng bài trao đổi truyện thành công!");
            return "redirect:/exchange";
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/exchange/new";
        }
    }

    @GetMapping("/requests")
    public String myRequests(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        model.addAttribute("requests", exchangeService.getUserRequests(principal.getUserId()));
        return "exchange/requests";
    }

    @GetMapping("/{id}")
    public String postDetail(@PathVariable String id, Model model) {
        model.addAttribute("post", exchangeService.getPostById(id));
        return "exchange/detail";
    }

    @PostMapping("/{id}/request")
    public String sendRequest(@PathVariable String id,
                              @RequestParam String offeredComic,
                              @RequestParam(required = false) String message,
                              @AuthenticationPrincipal CustomUserDetails principal,
                              RedirectAttributes ra) {
        try {
            User user = authService.getById(principal.getUserId());
            exchangeService.createExchangeRequest(id, user, offeredComic, message);
            ra.addFlashAttribute("successMessage", "Đã gửi đề nghị trao đổi tới chủ bài đăng!");
            return "redirect:/exchange/requests";
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/exchange/" + id;
        }
    }

    @PostMapping("/requests/{id}/respond")
    public String respondRequest(@PathVariable String id,
                                 @RequestParam boolean accepted,
                                 @AuthenticationPrincipal CustomUserDetails principal,
                                 RedirectAttributes ra) {
        try {
            exchangeService.respondRequest(id, principal.getUserId(), accepted);
            ra.addFlashAttribute("successMessage", accepted ? "Đã chấp nhận trao đổi!" : "Đã từ chối đề nghị trao đổi.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/exchange/requests";
    }
}
