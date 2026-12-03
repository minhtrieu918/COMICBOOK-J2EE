package com.comicbook.model.enums;

public enum UserRole {
    CUSTOMER("Khách hàng"),
    SELLER("Người bán"),
    MODERATOR("Kiểm duyệt viên"),
    ADMIN("Quản trị viên");

    private final String label;

    UserRole(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isStaff() {
        return this == ADMIN || this == MODERATOR;
    }

    public static UserRole fromString(String value) {
        if (value == null) return CUSTOMER;
        return switch (value.trim().toLowerCase()) {
            case "seller" -> SELLER;
            case "moderator" -> MODERATOR;
            case "admin" -> ADMIN;
            default -> CUSTOMER;
        };
    }
}
