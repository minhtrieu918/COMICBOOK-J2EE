package com.comicbook.security;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class PasswordValidator {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^(?:0[0-9]{9}|\\+84[0-9]{9})$");

    private PasswordValidator() {}

    public static boolean isValidEmail(String email) {
        return email != null && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static boolean isValidPhone(String phone) {
        if (phone == null) return false;
        String compact = phone.trim().replaceAll("[\\s.\\-()]", "");
        return PHONE_PATTERN.matcher(compact).matches();
    }

    public static String validateStrongPassword(String password) {
        if (password == null || password.isEmpty()) {
            return "Vui lòng nhập mật khẩu.";
        }
        List<String> errors = new ArrayList<>();
        if (password.length() < 8) errors.add("ít nhất 8 ký tự");
        if (!password.matches(".*[A-Z].*")) errors.add("1 chữ hoa");
        if (!password.matches(".*[a-z].*")) errors.add("1 chữ thường");
        if (!password.matches(".*[0-9].*")) errors.add("1 chữ số");
        if (!password.matches(".*[^A-Za-z0-9\\s].*")) errors.add("1 ký tự đặc biệt");
        if (errors.isEmpty()) return null;
        return "Mật khẩu cần có " + String.join(", ", errors) + ".";
    }
}
