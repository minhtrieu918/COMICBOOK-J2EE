package com.comicbook.service;

import com.comicbook.model.User;
import com.comicbook.model.Wallet;
import com.comicbook.model.WalletRequest;
import com.comicbook.model.WalletTransaction;
import com.comicbook.repository.UserRepository;
import com.comicbook.repository.WalletRepository;
import com.comicbook.repository.WalletRequestRepository;
import com.comicbook.repository.WalletTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final WalletRequestRepository requestRepository;
    private final WalletTransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public WalletService(WalletRepository walletRepository,
                         WalletRequestRepository requestRepository,
                         WalletTransactionRepository transactionRepository,
                         UserRepository userRepository,
                         NotificationService notificationService) {
        this.walletRepository = walletRepository;
        this.requestRepository = requestRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public Wallet getOrCreateWallet(String userId) {
        return walletRepository.findById(userId).orElseGet(() -> walletRepository.save(new Wallet(userId)));
    }

    public List<WalletTransaction> getTransactions(String userId) {
        return transactionRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<WalletRequest> getUserRequests(String userId) {
        return requestRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<WalletRequest> getAllRequests() {
        return requestRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public void createWalletRequest(String userId, String type, BigDecimal amount, String paymentMethod, String bankInfo) {
        if (amount == null || amount.compareTo(BigDecimal.valueOf(10000)) < 0) {
            throw new IllegalArgumentException("Số tiền tối thiểu cho giao dịch ví là 10.000đ.");
        }
        String normalizedType = "withdraw".equalsIgnoreCase(type) ? "withdraw" : "deposit";
        Wallet wallet = walletRepository.findByUserIdForUpdate(userId)
                .orElseGet(() -> walletRepository.save(new Wallet(userId)));

        if ("withdraw".equals(normalizedType)) {
            if (wallet.getWithdrawableBalance().compareTo(amount) < 0 || wallet.getBalance().compareTo(amount) < 0) {
                throw new IllegalStateException("Số dư có thể rút không đủ.");
            }
            wallet.setBalance(wallet.getBalance().subtract(amount));
            wallet.setWithdrawableBalance(wallet.getWithdrawableBalance().subtract(amount));
            wallet.setHeldBalance(wallet.getHeldBalance().add(amount));
            walletRepository.save(wallet);
        }

        User user = userRepository.findById(userId).orElse(null);
        WalletRequest req = new WalletRequest();
        req.setUserId(userId);
        req.setUserName(user != null ? user.getFullName() : userId);
        req.setType(normalizedType);
        req.setAmount(amount);
        req.setPaymentMethod(paymentMethod == null || paymentMethod.isBlank() ? "Chuyển khoản ngân hàng" : paymentMethod);
        req.setBankInfo(bankInfo);
        req.setStatus("pending");
        requestRepository.save(req);
    }

    @Transactional
    public void reviewWalletRequest(String requestId, String reviewerId, boolean approved) {
        WalletRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy yêu cầu ví."));
        if (!"pending".equals(req.getStatus())) {
            throw new IllegalStateException("Yêu cầu này đã được xử lý trước đó.");
        }
        Wallet wallet = walletRepository.findByUserIdForUpdate(req.getUserId())
                .orElseGet(() -> walletRepository.save(new Wallet(req.getUserId())));

        if (approved && "deposit".equals(req.getType())) {
            wallet.setBalance(wallet.getBalance().add(req.getAmount()));
            walletRepository.save(wallet);
        } else if (approved && "withdraw".equals(req.getType())) {
            wallet.setHeldBalance(wallet.getHeldBalance().subtract(req.getAmount()).max(BigDecimal.ZERO));
            walletRepository.save(wallet);
        } else if (!approved && "withdraw".equals(req.getType())) {
            wallet.setHeldBalance(wallet.getHeldBalance().subtract(req.getAmount()).max(BigDecimal.ZERO));
            wallet.setBalance(wallet.getBalance().add(req.getAmount()));
            wallet.setWithdrawableBalance(wallet.getWithdrawableBalance().add(req.getAmount()));
            walletRepository.save(wallet);
        }

        if (approved) {
            WalletTransaction tx = new WalletTransaction();
            tx.setUserId(req.getUserId());
            tx.setRequestId(req.getId());
            tx.setAmount(req.getAmount());
            tx.setType("deposit".equals(req.getType()) ? "ADD" : "SUBTRACT");
            tx.setStatus("SUCCESSFUL");
            tx.setNote("deposit".equals(req.getType()) ? "Nạp tiền vào ví ComicBook" : "Rút tiền về tài khoản ngân hàng");
            tx = transactionRepository.save(tx);
            req.setTransactionId(tx.getId());
        }

        req.setStatus(approved ? "successful" : "failed");
        req.setReviewedBy(reviewerId);
        req.setReviewedAt(LocalDateTime.now());
        requestRepository.save(req);

        notificationService.notify(
                req.getUserId(),
                "WALLET_REVIEW",
                approved ? "Yêu cầu ví đã được duyệt" : "Yêu cầu ví bị từ chối",
                ("deposit".equals(req.getType()) ? "Nạp " : "Rút ") + req.getAmount().toPlainString() + "đ - Trạng thái: " + req.getStatus(),
                "/wallet"
        );
    }

    public void recordTransaction(String userId, String type, BigDecimal amount, String note, String orderId, String auctionId) {
        WalletTransaction tx = new WalletTransaction();
        tx.setUserId(userId);
        tx.setType(type);
        tx.setAmount(amount);
        tx.setNote(note);
        tx.setOrderId(orderId);
        tx.setAuctionId(auctionId);
        tx.setStatus("SUCCESSFUL");
        transactionRepository.save(tx);
    }
}
