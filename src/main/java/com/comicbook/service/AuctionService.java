package com.comicbook.service;

import com.comicbook.model.*;
import com.comicbook.model.enums.AuctionStatus;
import com.comicbook.model.enums.OrderStatus;
import com.comicbook.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class AuctionService {

    private final AuctionRepository auctionRepository;
    private final AuctionRequestRepository auctionRequestRepository;
    private final AuctionDepositRepository depositRepository;
    private final AuctionBidRepository bidRepository;
    private final AuctionConfigRepository configRepository;
    private final ComicRepository comicRepository;
    private final WalletRepository walletRepository;
    private final ComicOrderRepository orderRepository;
    private final UserRepository userRepository;
    private final SellerProfileRepository sellerProfileRepository;
    private final WalletService walletService;
    private final NotificationService notificationService;

    @Value("${comicbook.platform-fee-percent:15}")
    private int platformFeePercent;

    public AuctionService(AuctionRepository auctionRepository,
                          AuctionRequestRepository auctionRequestRepository,
                          AuctionDepositRepository depositRepository,
                          AuctionBidRepository bidRepository,
                          AuctionConfigRepository configRepository,
                          ComicRepository comicRepository,
                          WalletRepository walletRepository,
                          ComicOrderRepository orderRepository,
                          UserRepository userRepository,
                          SellerProfileRepository sellerProfileRepository,
                          WalletService walletService,
                          NotificationService notificationService) {
        this.auctionRepository = auctionRepository;
        this.auctionRequestRepository = auctionRequestRepository;
        this.depositRepository = depositRepository;
        this.bidRepository = bidRepository;
        this.configRepository = configRepository;
        this.comicRepository = comicRepository;
        this.walletRepository = walletRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.sellerProfileRepository = sellerProfileRepository;
        this.walletService = walletService;
        this.notificationService = notificationService;
    }

    public AuctionConfig getConfig() {
        return configRepository.findFirstByDeletedFalse().orElseGet(() -> configRepository.save(new AuctionConfig()));
    }

    @Transactional
    public void updateConfig(int bidIncrementPercent, int depositPercent, int buyNowMultiplier, int paymentDays) {
        AuctionConfig cfg = getConfig();
        cfg.setBidIncrementPercent(Math.max(1, bidIncrementPercent));
        cfg.setDepositPercent(Math.max(10, depositPercent));
        cfg.setBuyNowMultiplier(Math.max(2, buyNowMultiplier));
        cfg.setPaymentDays(Math.max(1, paymentDays));
        configRepository.save(cfg);
    }

    public List<Auction> getAllAuctions() {
        return auctionRepository.findAllByOrderByEndAtAsc();
    }

    public Auction getAuctionById(String id) {
        return auctionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Phiên đấu giá không tồn tại."));
    }

    public List<AuctionBid> getBidsOfAuction(String auctionId) {
        return bidRepository.findByAuctionIdOrderByCreatedAtDesc(auctionId);
    }

    public List<AuctionBid> getUserBids(String userId) {
        return bidRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<AuctionDeposit> getUserDeposits(String userId) {
        return depositRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public Optional<AuctionDeposit> getDeposit(String auctionId, String userId) {
        return depositRepository.findByAuctionIdAndUserId(auctionId, userId);
    }

    public List<AuctionRequest> getAllAuctionRequests() {
        return auctionRequestRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<AuctionRequest> getSellerAuctionRequests(String sellerUid) {
        return auctionRequestRepository.findBySellerUidOrderByCreatedAtDesc(sellerUid);
    }

    public List<Auction> getSellerAuctions(String sellerUid) {
        return auctionRepository.findBySellerUidOrderByCreatedAtDesc(sellerUid);
    }

    @Transactional
    public AuctionRequest createAuctionRequest(String sellerUid, String comicId, int durationDays, BigDecimal buyNowPrice) {
        if (durationDays < 1 || durationDays > 7) {
            throw new IllegalArgumentException("Thời lượng đấu giá phải từ 1 đến 7 ngày.");
        }
        if (auctionRequestRepository.existsByComicIdAndStatus(comicId, "pending")
                || auctionRepository.existsByComicIdAndStatusIn(comicId,
                List.of(AuctionStatus.UPCOMING, AuctionStatus.ACTIVE, AuctionStatus.SUCCESSFUL))) {
            throw new IllegalStateException("Truyện này đã có yêu cầu hoặc phiên đấu giá đang diễn ra.");
        }
        Comic comic = comicRepository.findByIdForUpdate(comicId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy truyện."));
        if (!sellerUid.equals(comic.getSellerUid()) || !"active".equals(comic.getStatus()) || comic.getStock() < 1) {
            throw new IllegalStateException("Truyện không đủ điều kiện đưa lên đấu giá.");
        }

        AuctionConfig cfg = getConfig();
        BigDecimal startingBid = comic.getPrice();
        BigDecimal maxBuyNow = cfg.maxBuyNowFor(startingBid);
        if (buyNowPrice != null && (buyNowPrice.compareTo(startingBid) <= 0 || buyNowPrice.compareTo(maxBuyNow) > 0)) {
            throw new IllegalArgumentException("Giá mua ngay phải lớn hơn giá khởi điểm và không vượt quá " + maxBuyNow + "đ.");
        }

        User seller = userRepository.findById(sellerUid).orElse(null);
        AuctionRequest req = new AuctionRequest();
        req.setSellerUid(sellerUid);
        req.setSellerName(seller != null ? seller.getFullName() : comic.getSellerName());
        req.setComicId(comicId);
        req.setTitle(comic.getTitle());
        req.setCoverImage(comic.getResolvedImage());
        req.setStartingBid(startingBid);
        req.setBidIncrement(cfg.bidIncrementFor(startingBid));
        req.setDepositAmount(cfg.depositFor(startingBid));
        req.setBuyNowPrice(buyNowPrice);
        req.setDurationDays(durationDays);
        req.setStatus("pending");
        req = auctionRequestRepository.save(req);

        comic.setStatus("unavailable");
        comicRepository.save(comic);
        return req;
    }

    @Transactional
    public void reviewAuctionRequest(String requestId, String reviewerId, boolean approved,
                                     LocalDateTime startAt, String rejectionReason) {
        AuctionRequest req = auctionRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy yêu cầu đấu giá."));
        if (!"pending".equals(req.getStatus())) {
            throw new IllegalStateException("Yêu cầu này đã được kiểm duyệt.");
        }
        Comic comic = comicRepository.findById(req.getComicId()).orElse(null);

        if (!approved) {
            req.setStatus("rejected");
            req.setRejectionReason(rejectionReason == null || rejectionReason.isBlank() ? "Không đạt yêu cầu" : rejectionReason.trim());
            req.setReviewedBy(reviewerId);
            req.setReviewedAt(LocalDateTime.now());
            auctionRequestRepository.save(req);
            if (comic != null) {
                comic.setStatus("active");
                comicRepository.save(comic);
            }
            notificationService.notify(req.getSellerUid(), "AUCTION_REJECTED",
                    "Yêu cầu đấu giá bị từ chối", req.getTitle() + ": " + req.getRejectionReason(), "/seller/auctions");
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveStart = (startAt == null || startAt.isBefore(now)) ? now : startAt;
        LocalDateTime effectiveEnd = effectiveStart.plusDays(req.getDurationDays());

        Auction auction = new Auction();
        auction.setSellerUid(req.getSellerUid());
        auction.setSellerName(req.getSellerName());
        auction.setComicId(req.getComicId());
        auction.setRequestId(req.getId());
        auction.setTitle(req.getTitle());
        auction.setCoverImage(req.getCoverImage());
        auction.setStartingBid(req.getStartingBid());
        auction.setCurrentBid(req.getStartingBid());
        auction.setBidIncrement(req.getBidIncrement());
        auction.setDepositAmount(req.getDepositAmount());
        auction.setBuyNowPrice(req.getBuyNowPrice());
        auction.setStartAt(effectiveStart);
        auction.setEndAt(effectiveEnd);
        auction.setStatus(effectiveStart.isAfter(now) ? AuctionStatus.UPCOMING : AuctionStatus.ACTIVE);
        auction = auctionRepository.save(auction);

        req.setStatus("approved");
        req.setAuctionId(auction.getId());
        req.setReviewedBy(reviewerId);
        req.setReviewedAt(now);
        auctionRequestRepository.save(req);

        if (comic != null) {
            comic.setStatus("unavailable");
            comic.setAuctionId(auction.getId());
            comicRepository.save(comic);
        }

        notificationService.notify(req.getSellerUid(), "AUCTION_APPROVED",
                "Phiên đấu giá đã được duyệt", "Phiên \"" + auction.getTitle() + "\" đã sẵn sàng.", "/auctions/" + auction.getId());
    }

    @Transactional
    public void placeDeposit(String auctionId, String userId) {
        Auction auction = auctionRepository.findByIdForUpdate(auctionId)
                .orElseThrow(() -> new IllegalArgumentException("Phiên đấu giá không tồn tại."));
        LocalDateTime now = LocalDateTime.now();
        if (auction.getStatus() != AuctionStatus.ACTIVE || (auction.getEndAt() != null && !auction.getEndAt().isAfter(now))) {
            throw new IllegalStateException("Phiên đấu giá chưa hoạt động hoặc đã kết thúc.");
        }
        if (userId.equals(auction.getSellerUid())) {
            throw new IllegalStateException("Người bán không thể tham gia phiên đấu giá của chính mình.");
        }
        Optional<AuctionDeposit> existing = depositRepository.findByAuctionIdAndUserId(auctionId, userId);
        if (existing.isPresent() && "holding".equals(existing.get().getStatus())) {
            return;
        }
        Wallet wallet = walletRepository.findByUserIdForUpdate(userId)
                .orElseGet(() -> walletRepository.save(new Wallet(userId)));
        BigDecimal amount = auction.getDepositAmount();
        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new IllegalStateException("Số dư ví không đủ để đặt cọc (" + amount + "đ). Vui lòng nạp thêm tiền.");
        }
        wallet.setBalance(wallet.getBalance().subtract(amount));
        wallet.setHeldBalance(wallet.getHeldBalance().add(amount));
        walletRepository.save(wallet);

        AuctionDeposit dep = existing.orElse(new AuctionDeposit());
        dep.setId(auctionId + "_" + userId);
        dep.setAuctionId(auctionId);
        dep.setUserId(userId);
        dep.setAmount(amount);
        dep.setStatus("holding");
        depositRepository.save(dep);

        walletService.recordTransaction(userId, "HOLD", amount,
                "Đặt cọc phiên đấu giá: " + auction.getTitle(), null, auctionId);
    }

    @Transactional
    public void placeBid(String auctionId, User bidder, BigDecimal amount) {
        Auction auction = auctionRepository.findByIdForUpdate(auctionId)
                .orElseThrow(() -> new IllegalArgumentException("Phiên đấu giá không tồn tại."));
        LocalDateTime now = LocalDateTime.now();
        if (auction.getStatus() != AuctionStatus.ACTIVE || (auction.getEndAt() != null && !auction.getEndAt().isAfter(now))) {
            throw new IllegalStateException("Phiên đấu giá đã kết thúc.");
        }
        if (bidder.getId().equals(auction.getSellerUid())) {
            throw new IllegalStateException("Người bán không thể tự đặt giá.");
        }
        AuctionDeposit dep = depositRepository.findByAuctionIdAndUserId(auctionId, bidder.getId()).orElse(null);
        if (dep == null || !"holding".equals(dep.getStatus())) {
            throw new IllegalStateException("Bạn cần đặt cọc qua ví trước khi ra giá.");
        }
        BigDecimal minBid = auction.getMinimumNextBid();
        if (amount == null || amount.compareTo(minBid) < 0) {
            throw new IllegalArgumentException("Giá đặt tối thiểu tiếp theo là " + minBid + "đ.");
        }
        if (auction.getBuyNowPrice() != null && amount.compareTo(auction.getBuyNowPrice()) >= 0) {
            throw new IllegalArgumentException("Mức giá này đạt giá Mua ngay. Hãy bấm nút Mua ngay!");
        }

        String previousLeader = auction.getHighestBidderUid();

        AuctionBid bid = new AuctionBid();
        bid.setAuctionId(auctionId);
        bid.setAuctionTitle(auction.getTitle());
        bid.setUserId(bidder.getId());
        bid.setBidderName(bidder.getFullName());
        bid.setAmount(amount);
        bidRepository.save(bid);

        auction.setCurrentBid(amount);
        auction.setBidCount(auction.getBidCount() + 1);
        auction.setHighestBidderUid(bidder.getId());
        auction.setHighestBidderName(bidder.getFullName());
        auctionRepository.save(auction);

        if (previousLeader != null && !previousLeader.isBlank() && !previousLeader.equals(bidder.getId())) {
            notificationService.notify(previousLeader, "AUCTION_OUTBID",
                    "Bạn đã bị vượt giá!",
                    "Phiên \"" + auction.getTitle() + "\" vừa có mức giá mới: " + amount + "đ.",
                    "/auctions/" + auctionId);
        }
    }

    @Transactional
    public void buyNow(String auctionId, User buyer) {
        Auction auction = auctionRepository.findByIdForUpdate(auctionId)
                .orElseThrow(() -> new IllegalArgumentException("Phiên đấu giá không tồn tại."));
        LocalDateTime now = LocalDateTime.now();
        if (auction.getStatus() != AuctionStatus.ACTIVE || auction.getBuyNowPrice() == null
                || (auction.getEndAt() != null && !auction.getEndAt().isAfter(now))) {
            throw new IllegalStateException("Không thể mua ngay phiên này.");
        }
        if (buyer.getId().equals(auction.getSellerUid())) {
            throw new IllegalStateException("Người bán không thể tự mua phiên của mình.");
        }
        AuctionDeposit dep = depositRepository.findByAuctionIdAndUserId(auctionId, buyer.getId()).orElse(null);
        if (dep == null || !"holding".equals(dep.getStatus())) {
            throw new IllegalStateException("Bạn cần đặt cọc trước khi sử dụng chức năng Mua ngay.");
        }

        refundOtherDeposits(auctionId, buyer.getId(), auction.getTitle());

        AuctionConfig cfg = getConfig();
        auction.setCurrentBid(auction.getBuyNowPrice());
        auction.setWinningPrice(auction.getBuyNowPrice());
        auction.setWinnerUid(buyer.getId());
        auction.setHighestBidderUid(buyer.getId());
        auction.setHighestBidderName(buyer.getFullName());
        auction.setStatus(AuctionStatus.SUCCESSFUL);
        auction.setOutcome("buy_now");
        auction.setPaymentDeadline(now.plusDays(cfg.getPaymentDays()));
        auctionRepository.save(auction);

        notificationService.notify(buyer.getId(), "AUCTION_WON",
                "Mua ngay thành công!",
                "Vui lòng thanh toán phiên \"" + auction.getTitle() + "\" trước hạn.",
                "/auctions/" + auctionId);
    }

    @Transactional
    public ComicOrder payAuction(String auctionId, User winner, String shippingAddress) {
        Auction auction = auctionRepository.findByIdForUpdate(auctionId)
                .orElseThrow(() -> new IllegalArgumentException("Phiên đấu giá không tồn tại."));
        if (auction.getStatus() != AuctionStatus.SUCCESSFUL || !winner.getId().equals(auction.getWinnerUid())) {
            throw new IllegalStateException("Bạn không phải người thắng cần thanh toán phiên này.");
        }
        if (auction.getPaymentDeadline() != null && !auction.getPaymentDeadline().isAfter(LocalDateTime.now())) {
            throw new IllegalStateException("Đã quá hạn thanh toán đấu giá.");
        }
        AuctionDeposit dep = depositRepository.findByAuctionIdAndUserId(auctionId, winner.getId())
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy khoản cọc hợp lệ."));
        if (!"holding".equals(dep.getStatus())) {
            throw new IllegalStateException("Khoản cọc không ở trạng thái tạm giữ.");
        }

        BigDecimal price = auction.getWinningPrice() != null ? auction.getWinningPrice() : auction.getCurrentBid();
        BigDecimal depositAmount = dep.getAmount();
        BigDecimal appliedDeposit = price.min(depositAmount);
        BigDecimal refund = depositAmount.subtract(price).max(BigDecimal.ZERO);
        BigDecimal due = price.subtract(appliedDeposit);

        Wallet buyerWallet = walletRepository.findByUserIdForUpdate(winner.getId())
                .orElseGet(() -> walletRepository.save(new Wallet(winner.getId())));
        if (buyerWallet.getBalance().compareTo(due) < 0) {
            throw new IllegalStateException("Số dư ví không đủ để thanh toán phần còn lại (" + due + "đ).");
        }
        buyerWallet.setBalance(buyerWallet.getBalance().subtract(due).add(refund));
        buyerWallet.setHeldBalance(buyerWallet.getHeldBalance().subtract(depositAmount).max(BigDecimal.ZERO));
        walletRepository.save(buyerWallet);

        BigDecimal fee = price.multiply(BigDecimal.valueOf(platformFeePercent))
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
        BigDecimal netAmount = price.subtract(fee);

        Wallet sellerWallet = walletRepository.findByUserIdForUpdate(auction.getSellerUid())
                .orElseGet(() -> walletRepository.save(new Wallet(auction.getSellerUid())));
        sellerWallet.setBalance(sellerWallet.getBalance().add(netAmount));
        sellerWallet.setWithdrawableBalance(sellerWallet.getWithdrawableBalance().add(netAmount));
        walletRepository.save(sellerWallet);

        dep.setStatus("used");
        dep.setUsedAmount(appliedDeposit);
        dep.setRefundAmount(refund);
        depositRepository.save(dep);

        ComicOrder order = new ComicOrder();
        order.setBuyerId(winner.getId());
        order.setBuyerEmail(winner.getEmail());
        order.setBuyerName(winner.getFullName());
        order.setBuyerPhone(winner.getPhone());
        order.setShippingAddress(shippingAddress == null || shippingAddress.isBlank() ? "Địa chỉ mặc định của người thắng đấu giá" : shippingAddress.trim());
        order.setSellerUid(auction.getSellerUid());
        order.setComicId(auction.getComicId());
        order.setComicTitle(auction.getTitle());
        order.setComicImage(auction.getResolvedCoverImage());
        order.setUnitPrice(price);
        order.setQuantity(1);
        order.setTotalPrice(price);
        order.setPlatformFee(fee);
        order.setDepositAmount(appliedDeposit);
        order.setPaymentMethod("Ví ComicBook (Đấu giá)");
        order.setClassification("Đấu giá");
        order.setStatus(OrderStatus.PENDING);
        order.setAuctionId(auctionId);
        order = orderRepository.save(order);

        auction.setStatus(AuctionStatus.COMPLETED);
        auction.setPaid(true);
        auction.setOrderId(order.getId());
        auctionRepository.save(auction);

        comicRepository.findByIdForUpdate(auction.getComicId()).ifPresent(comic -> {
            int nextStock = Math.max(0, comic.getStock() - 1);
            comic.setStock(nextStock);
            comic.setAuctionId(null);
            comic.setStatus(nextStock > 0 ? "active" : "unavailable");
            comicRepository.save(comic);
        });

        sellerProfileRepository.findById(auction.getSellerUid()).ifPresent(sp -> {
            sp.setSoldCount(sp.getSoldCount() + 1);
            sellerProfileRepository.save(sp);
        });

        if (due.compareTo(BigDecimal.ZERO) > 0) {
            walletService.recordTransaction(winner.getId(), "SUBTRACT", due,
                    "Thanh toán phần còn lại đấu giá: " + auction.getTitle(), order.getId(), auctionId);
        }
        if (refund.compareTo(BigDecimal.ZERO) > 0) {
            walletService.recordTransaction(winner.getId(), "ADD", refund,
                    "Hoàn cọc dư sau thanh toán đấu giá: " + auction.getTitle(), order.getId(), auctionId);
        }
        walletService.recordTransaction(auction.getSellerUid(), "ADD", netAmount,
                "Doanh thu đấu giá: " + auction.getTitle() + " (đã trừ phí sàn " + platformFeePercent + "%)", order.getId(), auctionId);

        notificationService.notify(auction.getSellerUid(), "AUCTION_PAID",
                "Người thắng đã thanh toán đấu giá", auction.getTitle(), "/seller/orders");
        return order;
    }

    @Transactional
    public void cancelAuction(String auctionId, String actorId, boolean isStaff) {
        Auction auction = auctionRepository.findByIdForUpdate(auctionId)
                .orElseThrow(() -> new IllegalArgumentException("Phiên đấu giá không tồn tại."));
        if (!isStaff && !actorId.equals(auction.getSellerUid())) {
            throw new SecurityException("Bạn không có quyền dừng phiên đấu giá này.");
        }
        if (auction.getStatus() != AuctionStatus.UPCOMING && auction.getStatus() != AuctionStatus.ACTIVE) {
            throw new IllegalStateException("Phiên đấu giá không thể hủy ở trạng thái hiện tại.");
        }
        refundOtherDeposits(auctionId, "", auction.getTitle());
        auction.setStatus(auction.getBidCount() > 0 ? AuctionStatus.STOPPED : AuctionStatus.CANCELLED);
        auctionRepository.save(auction);

        comicRepository.findById(auction.getComicId()).ifPresent(comic -> {
            comic.setStatus("active");
            comic.setAuctionId(null);
            comicRepository.save(comic);
        });
    }

    private void refundOtherDeposits(String auctionId, String exceptUid, String auctionTitle) {
        List<AuctionDeposit> holding = depositRepository.findByAuctionIdAndStatus(auctionId, "holding");
        for (AuctionDeposit dep : holding) {
            if (dep.getUserId().equals(exceptUid)) continue;
            Wallet wallet = walletRepository.findByUserIdForUpdate(dep.getUserId()).orElse(null);
            if (wallet != null) {
                wallet.setBalance(wallet.getBalance().add(dep.getAmount()));
                wallet.setHeldBalance(wallet.getHeldBalance().subtract(dep.getAmount()).max(BigDecimal.ZERO));
                walletRepository.save(wallet);
            }
            dep.setStatus("refunded");
            dep.setRefundAmount(dep.getAmount());
            depositRepository.save(dep);
            walletService.recordTransaction(dep.getUserId(), "ADD", dep.getAmount(),
                    "Hoàn tiền cọc đấu giá: " + auctionTitle, null, auctionId);
            notificationService.notify(dep.getUserId(), "AUCTION_REFUND",
                    "Hoàn tiền cọc đấu giá",
                    "Khoản cọc " + dep.getAmount() + "đ cho phiên \"" + auctionTitle + "\" đã được hoàn về ví.",
                    "/wallet");
        }
    }

    @Scheduled(fixedRate = 60000, initialDelay = 15000)
    @Transactional
    public void processAuctionLifecycle() {
        LocalDateTime now = LocalDateTime.now();
        // 1. Kích hoạt phiên upcoming đã đến giờ
        List<Auction> upcoming = auctionRepository.findByStatusAndStartAtLessThanEqual(AuctionStatus.UPCOMING, now);
        for (Auction a : upcoming) {
            a.setStatus(AuctionStatus.ACTIVE);
            auctionRepository.save(a);
        }

        // 2. Kết thúc phiên active đã hết giờ
        AuctionConfig cfg = getConfig();
        List<Auction> ended = auctionRepository.findByStatusAndEndAtLessThanEqual(AuctionStatus.ACTIVE, now);
        for (Auction candidate : ended) {
            Auction a = auctionRepository.findByIdForUpdate(candidate.getId()).orElse(null);
            if (a == null || a.getStatus() != AuctionStatus.ACTIVE) continue;
            if (a.getHighestBidderUid() == null || a.getHighestBidderUid().isBlank()) {
                refundOtherDeposits(a.getId(), "", a.getTitle());
                a.setStatus(AuctionStatus.CANCELLED);
                a.setOutcome("no_bids");
                auctionRepository.save(a);
                comicRepository.findById(a.getComicId()).ifPresent(c -> {
                    c.setStatus("active");
                    c.setAuctionId(null);
                    comicRepository.save(c);
                });
            } else {
                refundOtherDeposits(a.getId(), a.getHighestBidderUid(), a.getTitle());
                a.setStatus(AuctionStatus.SUCCESSFUL);
                a.setWinnerUid(a.getHighestBidderUid());
                a.setWinningPrice(a.getCurrentBid());
                a.setPaymentDeadline(now.plusDays(cfg.getPaymentDays()));
                auctionRepository.save(a);
                notificationService.notify(a.getWinnerUid(), "AUCTION_WON",
                        "Chúc mừng! Bạn đã thắng đấu giá",
                        "Hãy thanh toán phiên \"" + a.getTitle() + "\" trước hạn.",
                        "/auctions/" + a.getId());
            }
        }

        // 3. Quá hạn thanh toán -> tịch thu cọc về cho Seller
        List<Auction> overdue = auctionRepository.findByStatusAndPaymentDeadlineLessThanEqual(AuctionStatus.SUCCESSFUL, now);
        for (Auction candidate : overdue) {
            Auction a = auctionRepository.findByIdForUpdate(candidate.getId()).orElse(null);
            if (a == null || a.getStatus() != AuctionStatus.SUCCESSFUL) continue;
            if (a.getWinnerUid() != null) {
                depositRepository.findByAuctionIdAndUserId(a.getId(), a.getWinnerUid()).ifPresent(dep -> {
                    if ("holding".equals(dep.getStatus())) {
                        Wallet winnerWallet = walletRepository.findByUserIdForUpdate(a.getWinnerUid()).orElse(null);
                        if (winnerWallet != null) {
                            winnerWallet.setHeldBalance(winnerWallet.getHeldBalance().subtract(dep.getAmount()).max(BigDecimal.ZERO));
                            walletRepository.save(winnerWallet);
                        }
                        Wallet sellerWallet = walletRepository.findByUserIdForUpdate(a.getSellerUid())
                                .orElseGet(() -> walletRepository.save(new Wallet(a.getSellerUid())));
                        sellerWallet.setBalance(sellerWallet.getBalance().add(dep.getAmount()));
                        sellerWallet.setWithdrawableBalance(sellerWallet.getWithdrawableBalance().add(dep.getAmount()));
                        walletRepository.save(sellerWallet);
                        dep.setStatus("seized");
                        depositRepository.save(dep);
                        walletService.recordTransaction(a.getSellerUid(), "ADD", dep.getAmount(),
                                "Nhận tiền cọc do người thắng quá hạn thanh toán: " + a.getTitle(), null, a.getId());
                    }
                });
            }
            a.setStatus(AuctionStatus.FAILED);
            a.setOutcome("payment_overdue");
            auctionRepository.save(a);
            comicRepository.findById(a.getComicId()).ifPresent(c -> {
                c.setStatus("active");
                c.setAuctionId(null);
                comicRepository.save(c);
            });
        }
    }
}
