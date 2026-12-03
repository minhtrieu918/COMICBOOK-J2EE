package com.comicbook.service;

import com.comicbook.model.Comic;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CartService {

    private static final String SESSION_CART_KEY = "COMICBOOK_CART";

    public static class CartItem implements Serializable {
        private String comicId;
        private String title;
        private String image;
        private String sellerUid;
        private String sellerName;
        private BigDecimal unitPrice;
        private int quantity;
        private int maxStock;

        public CartItem(Comic comic, int quantity) {
            this.comicId = comic.getId();
            this.title = comic.getTitle();
            this.image = comic.getResolvedImage();
            this.sellerUid = comic.getSellerUid();
            this.sellerName = comic.getSellerName();
            this.unitPrice = comic.getPrice();
            this.quantity = quantity;
            this.maxStock = comic.getStock();
        }

        public BigDecimal getSubtotal() {
            return unitPrice.multiply(BigDecimal.valueOf(quantity));
        }

        public String getComicId() { return comicId; }
        public String getTitle() { return title; }
        public String getImage() { return image; }
        public String getSellerUid() { return sellerUid; }
        public String getSellerName() { return sellerName; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public int getQuantity() { return quantity; }
        public void setQuantity(int quantity) { this.quantity = quantity; }
        public int getMaxStock() { return maxStock; }
        public void setMaxStock(int maxStock) { this.maxStock = maxStock; }
    }

    @SuppressWarnings("unchecked")
    private Map<String, CartItem> getCartMap(HttpSession session) {
        Map<String, CartItem> cart = (Map<String, CartItem>) session.getAttribute(SESSION_CART_KEY);
        if (cart == null) {
            cart = new LinkedHashMap<>();
            session.setAttribute(SESSION_CART_KEY, cart);
        }
        return cart;
    }

    public List<CartItem> getItems(HttpSession session) {
        return new ArrayList<>(getCartMap(session).values());
    }

    public int getTotalQuantity(HttpSession session) {
        return getCartMap(session).values().stream().mapToInt(CartItem::getQuantity).sum();
    }

    public BigDecimal getTotalAmount(HttpSession session) {
        return getCartMap(session).values().stream()
                .map(CartItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public void addToCart(HttpSession session, Comic comic, int qty) {
        if (comic == null || comic.getStock() <= 0 || !"active".equals(comic.getStatus())) {
            throw new IllegalStateException("Truyện hiện không còn hàng để thêm vào giỏ.");
        }
        int safeQty = Math.max(1, qty);
        Map<String, CartItem> cart = getCartMap(session);
        CartItem existing = cart.get(comic.getId());
        if (existing == null) {
            cart.put(comic.getId(), new CartItem(comic, Math.min(safeQty, comic.getStock())));
        } else {
            int next = Math.min(existing.getQuantity() + safeQty, comic.getStock());
            existing.setQuantity(next);
            existing.setMaxStock(comic.getStock());
        }
    }

    public void updateQuantity(HttpSession session, String comicId, int qty) {
        Map<String, CartItem> cart = getCartMap(session);
        if (qty <= 0) {
            cart.remove(comicId);
        } else {
            CartItem item = cart.get(comicId);
            if (item != null) {
                item.setQuantity(Math.min(qty, Math.max(1, item.getMaxStock())));
            }
        }
    }

    public void remove(HttpSession session, String comicId) {
        getCartMap(session).remove(comicId);
    }

    public void clear(HttpSession session) {
        getCartMap(session).clear();
    }
}
