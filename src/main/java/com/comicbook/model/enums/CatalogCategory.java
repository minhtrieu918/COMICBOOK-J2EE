package com.comicbook.model.enums;

public enum CatalogCategory {
    GENRE("Thể loại"),
    CONDITION("Tình trạng"),
    EDITION("Phiên bản"),
    MERCHANDISE("Quà tặng / Phụ kiện");

    private final String label;

    CatalogCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
