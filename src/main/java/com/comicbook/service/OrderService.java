package com.comicbook.service;

import com.comicbook.model.*;
import com.comicbook.model.enums.OrderStatus;
import com.comicbook.repository.ComicOrderRepository;
import com.comicbook.repository.ComicRepository;
import com.comicbook.repository.SellerProfileRepository;
import com.comicbook.repository.WalletRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class OrderService {

    private final ComicOrderRepository orderRepository;
    private final ComicRepository comicRepository;
    private final WalletRepository walletRepository;
    private final SellerProfileRepository sellerProfileRepository;
    private final WalletService walletService;
    private final NotificationService notificationService;

    @Value("${comicbook.platform-fee-percent:15}")
    private int platformFeePercent;

    public OrderService(ComicOrderRepository orderRepository,
                        ComicRepository comicRepository,
                        WalletRepository walletRepository,
                        SellerProfileRepository sellerProfileRepository,
                        WalletService walletService,
                        NotificationService notificationService) {
        this.orderRepository = orderRepository;
        this.comicRepository = comicRepository;
        this.walletRepository = walletRepository;
        this.sellerProfileRepository = sellerProfileRepository;
        this.walletService = walletService;
        this.notificationService = notificationService;
    }

    public static String classifyOrder(String genre, String condition, BigDecimal price) {
        String g = genre == null ? "" : genre.trim().toLowerCase();
        String c = condition == null ? "" : condition.trim().toLowerCase();
        if (c.contains("hiếm") || c.contains("cực hiếm")) {
            return "Hiếm";
        }
        if ((price != null && price.compareTo(BigDecimal.valueOf(200000)) >= 0)
                || g.contains("dark fantasy") || g.contains("fantasy")
                || g.contains("shounen") || g.contains("hành động") || g.contains("action")) {
            return "Bán chạy";
        }
        return "Bình thường";
    }

    @Transactional
    public List<ComicOrder> checkoutCart(User buyer, List<CartService.CartItem> items,
                                         String shippingAddress, String buyerPhone, String paymentMethod) {
        if (items == null || items.isEmpty()) {
            throw new IllegalStateException("Giỏ hàng đang trống.");
        }
        if (shippingAddress == null || shippingAddress.trim().length() < 5) {
            throw new IllegalArgumentException("Vui lòng nhập địa chỉ giao hàng đầy đủ.");
        }

        BigDecimal grandTotal = BigDecimal.ZERO;
        List<Comic> lockedComics = new ArrayList<>();
        for (CartService.CartItem item : items) {
            Comic comic = comicRepository.findByIdForUpdate(item.getComicId())
                    .orElseThrow(() -> new IllegalStateException("Truyện không còn tồn tại: " + item.getTitle()));
            if (!"active".equals(comic.getStatus()) || comic.getStock() < item.getQuantity()) {
                throw new IllegalStateException("Truyện \"" + comic.getTitle() + "\" không đủ tồn kho (còn " + comic.getStock() + ").");
            }
            lockedComics.add(comic);
            grandTotal = grandTotal.add(comic.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }

        boolean payByWallet = "WALLET".equalsIgnoreCase(paymentMethod) || "Ví ComicBook".equalsIgnoreCase(paymentMethod);
        if (payByWallet) {
            Wallet wallet = walletRepository.findByUserIdForUpdate(buyer.getId())
                    .orElseGet(() -> walletRepository.save(new Wallet(buyer.getId())));
            if (wallet.getBalance().compareTo(grandTotal) < 0) {
                throw new IllegalStateException("Số dư Ví ComicBook không đủ để thanh toán (" + grandTotal + "đ).");
            }
            wallet.setBalance(wallet.getBalance().subtract(grandTotal));
            walletRepository.save(wallet);
        }

        List<ComicOrder> createdOrders = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            CartService.CartItem item = items.get(i);
            Comic comic = lockedComics.get(i);
            comic.setStock(comic.getStock() - item.getQuantity());
            comicRepository.save(comic);

            BigDecimal total = comic.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            BigDecimal fee = total.multiply(BigDecimal.valueOf(platformFeePercent))
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);

            ComicOrder order = new ComicOrder();
            order.setBuyerId(buyer.getId());
            order.setBuyerEmail(buyer.getEmail());
            order.setBuyerName(buyer.getFullName());
            order.setBuyerPhone(buyerPhone != null && !buyerPhone.isBlank() ? buyerPhone.trim() : buyer.getPhone());
            order.setShippingAddress(shippingAddress.trim());
            order.setSellerUid(comic.getSellerUid());
            order.setComicId(comic.getId());
            order.setComicTitle(comic.getTitle());
            order.setComicImage(comic.getResolvedImage());
            order.setGenre(comic.getGenre());
            order.setConditionName(comic.getConditionName());
            order.setUnitPrice(comic.getPrice());
            order.setQuantity(item.getQuantity());
            order.setTotalPrice(total);
            order.setPlatformFee(fee);
            order.setPaymentMethod(payByWallet ? "Ví ComicBook" : paymentMethod);
            order.setClassification(classifyOrder(comic.getGenre(), comic.getConditionName(), comic.getPrice()));
            order.setStatus(OrderStatus.PENDING);
            order = orderRepository.save(order);
            createdOrders.add(order);

            if (payByWallet) {
                walletService.recordTransaction(buyer.getId(), "SUBTRACT", total,
                        "Thanh toán đơn hàng #" + order.getShortId() + " - " + comic.getTitle(), order.getId(), null);
            }
            if (comic.getSellerUid() != null && !comic.getSellerUid().isBlank()) {
                notificationService.notify(
                        comic.getSellerUid(),
                        "NEW_ORDER",
                        "Bạn có đơn hàng mới #" + order.getShortId(),
                        buyer.getFullName() + " vừa đặt mua " + comic.getTitle() + " (SL: " + item.getQuantity() + ")",
                        "/seller/orders"
                );
            }
        }
        return createdOrders;
    }

    public List<ComicOrder> getBuyerOrders(String buyerId) {
        return orderRepository.findByBuyerIdOrderByCreatedAtDesc(buyerId);
    }

    public List<ComicOrder> getSellerOrders(String sellerUid) {
        return orderRepository.findBySellerUidOrderByCreatedAtDesc(sellerUid);
    }

    public List<ComicOrder> getAllOrders() {
        return orderRepository.findAllByOrderByCreatedAtDesc();
    }

    public ComicOrder getOrderById(String id) {
        return orderRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng."));
    }

    @Transactional
    public void updateOrderStatus(String orderId, OrderStatus newStatus, String actorId, boolean isStaff) {
        ComicOrder order = getOrderById(orderId);
        if (!isStaff && !actorId.equals(order.getSellerUid())) {
            throw new SecurityException("Bạn không có quyền cập nhật trạng thái đơn hàng này.");
        }
        OrderStatus oldStatus = order.getStatus();
        if (oldStatus == newStatus) {
            return;
        }
        if (oldStatus == OrderStatus.DELIVERED || oldStatus == OrderStatus.CANCELLED) {
            throw new IllegalStateException("Đơn hàng đã ở trạng thái cuối (" + oldStatus.getLabel() + "), không thể cập nhật thêm.");
        }
        order.setStatus(newStatus);
        orderRepository.save(order);

        if (newStatus == OrderStatus.CANCELLED) {
            if (order.getAuctionId() == null && order.getComicId() != null) {
                comicRepository.findByIdForUpdate(order.getComicId()).ifPresent(comic -> {
                    comic.setStock(comic.getStock() + order.getQuantity());
                    if ("unavailable".equals(comic.getStatus()) && comic.getAuctionId() == null && comic.getStock() > 0) {
                        comic.setStatus("active");
                    }
                    comicRepository.save(comic);
                });
            }
            if ("Ví ComicBook".equalsIgnoreCase(order.getPaymentMethod())
                    && order.getAuctionId() == null
                    && order.getTotalPrice() != null
                    && order.getTotalPrice().compareTo(BigDecimal.ZERO) > 0) {
                Wallet buyerWallet = walletRepository.findByUserIdForUpdate(order.getBuyerId())
                        .orElseGet(() -> walletRepository.save(new Wallet(order.getBuyerId())));
                buyerWallet.setBalance(buyerWallet.getBalance().add(order.getTotalPrice()));
                walletRepository.save(buyerWallet);
                walletService.recordTransaction(order.getBuyerId(), "ADD", order.getTotalPrice(),
                        "Hoàn tiền do hủy đơn hàng #" + order.getShortId(), order.getId(), null);
            }
        }

        // Khi đơn hàng chuyển sang Đã giao lần đầu -> cộng doanh thu sau phí sàn 15% cho Seller (nếu chưa cộng)
        if (newStatus == OrderStatus.DELIVERED && oldStatus != OrderStatus.DELIVERED
                && order.getSellerUid() != null && !order.getSellerUid().isBlank()
                && order.getAuctionId() == null) {
            BigDecimal netAmount = order.getTotalPrice().subtract(
                    order.getPlatformFee() != null ? order.getPlatformFee() : BigDecimal.ZERO);
            Wallet sellerWallet = walletRepository.findByUserIdForUpdate(order.getSellerUid())
                    .orElseGet(() -> walletRepository.save(new Wallet(order.getSellerUid())));
            sellerWallet.setBalance(sellerWallet.getBalance().add(netAmount));
            sellerWallet.setWithdrawableBalance(sellerWallet.getWithdrawableBalance().add(netAmount));
            walletRepository.save(sellerWallet);
            walletService.recordTransaction(order.getSellerUid(), "ADD", netAmount,
                    "Doanh thu đơn hàng #" + order.getShortId() + " (đã trừ phí sàn " + platformFeePercent + "%)",
                    order.getId(), null);

            sellerProfileRepository.findById(order.getSellerUid()).ifPresent(sp -> {
                sp.setSoldCount(sp.getSoldCount() + order.getQuantity());
                sellerProfileRepository.save(sp);
            });
        }

        notificationService.notify(
                order.getBuyerId(),
                "ORDER_STATUS",
                "Đơn hàng #" + order.getShortId() + " cập nhật trạng thái",
                "Truyện \"" + order.getComicTitle() + "\" hiện đang ở trạng thái: " + newStatus.getLabel(),
                "/orders/" + order.getId()
        );
    }

    public Map<String, BigDecimal> calculateSellerRevenue(String sellerUid) {
        List<ComicOrder> delivered = orderRepository.findBySellerUidAndStatus(sellerUid, OrderStatus.DELIVERED);
        BigDecimal gross = delivered.stream().map(ComicOrder::getTotalPrice).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal fee = gross.multiply(BigDecimal.valueOf(platformFeePercent))
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
        BigDecimal net = gross.subtract(fee);

        Map<String, BigDecimal> map = new LinkedHashMap<>();
        map.put("gross", gross);
        map.put("fee", fee);
        map.put("net", net);
        map.put("deliveredCount", BigDecimal.valueOf(delivered.size()));
        return map;
    }
}
