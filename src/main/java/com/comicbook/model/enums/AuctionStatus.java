package com.comicbook.model.enums;

public enum AuctionStatus {
    UPCOMING("Sắp diễn ra"),
    ACTIVE("Đang diễn ra"),
    SUCCESSFUL("Chờ người thắng thanh toán"),
    COMPLETED("Đã hoàn tất"),
    FAILED("Không thành công"),
    CANCELLED("Đã hủy"),
    STOPPED("Đã dừng");

    private final String label;

    AuctionStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == CANCELLED || this == STOPPED;
    }
}
