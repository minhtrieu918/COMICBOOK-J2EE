package com.comicbook.controller;

import com.comicbook.service.AuthService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/login")
    public String loginPage() {
        return "auth/login";
    }

    @GetMapping("/register")
    public String registerPage() {
        return "auth/register";
    }

    @PostMapping("/register")
    public String registerSubmit(@RequestParam String fullName,
                                 @RequestParam String email,
                                 @RequestParam String phone,
                                 @RequestParam String password,
                                 @RequestParam String confirmPassword,
                                 RedirectAttributes ra) {
        try {
            authService.register(fullName, email, phone, password, confirmPassword);
            ra.addFlashAttribute("successMessage", "Đăng ký thành công! Vui lòng đăng nhập.");
            return "redirect:/auth/login";
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            ra.addFlashAttribute("fullName", fullName);
            ra.addFlashAttribute("email", email);
            ra.addFlashAttribute("phone", phone);
            return "redirect:/auth/register";
        }
    }

    @GetMapping("/forgot-password")
    public String forgotPasswordPage() {
        return "auth/forgot-password";
    }

    @PostMapping("/forgot-password/send-otp")
    public String sendOtp(@RequestParam String identifier, Model model, RedirectAttributes ra) {
        try {
            String otp = authService.requestPasswordResetOtp(identifier);
            model.addAttribute("identifier", identifier);
            model.addAttribute("demoOtp", otp);
            model.addAttribute("otpSent", true);
            model.addAttribute("successMessage", "Mã OTP 6 số đã được tạo (hiệu lực 120 giây). [Demo J2EE OTP: " + otp + "]");
            return "auth/forgot-password";
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/auth/forgot-password";
        }
    }

    @PostMapping("/forgot-password/reset")
    public String resetPassword(@RequestParam String identifier,
                                @RequestParam String otpCode,
                                @RequestParam String newPassword,
                                @RequestParam String confirmPassword,
                                RedirectAttributes ra) {
        try {
            authService.resetPasswordWithOtp(identifier, otpCode, newPassword, confirmPassword);
            ra.addFlashAttribute("successMessage", "Đặt lại mật khẩu thành công! Bạn có thể đăng nhập bằng mật khẩu mới.");
            return "redirect:/auth/login";
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/auth/forgot-password";
        }
    }
}
