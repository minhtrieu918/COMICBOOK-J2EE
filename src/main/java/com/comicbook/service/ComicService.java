package com.comicbook.service;

import com.comicbook.model.*;
import com.comicbook.model.enums.CatalogCategory;
import com.comicbook.model.enums.UserRole;
import com.comicbook.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ComicService {

    private final ComicRepository comicRepository;
    private final SellRequestRepository sellRequestRepository;
    private final SavedComicRepository savedComicRepository;
    private final CatalogOptionRepository catalogOptionRepository;
    private final UserRepository userRepository;
    private final SellerProfileRepository sellerProfileRepository;
    private final NotificationService notificationService;

    public ComicService(ComicRepository comicRepository,
                        SellRequestRepository sellRequestRepository,
                        SavedComicRepository savedComicRepository,
                        CatalogOptionRepository catalogOptionRepository,
                        UserRepository userRepository,
                        SellerProfileRepository sellerProfileRepository,
                        NotificationService notificationService) {
        this.comicRepository = comicRepository;
        this.sellRequestRepository = sellRequestRepository;
        this.savedComicRepository = savedComicRepository;
        this.catalogOptionRepository = catalogOptionRepository;
        this.userRepository = userRepository;
        this.sellerProfileRepository = sellerProfileRepository;
        this.notificationService = notificationService;
    }

    public List<Comic> searchActiveComics(String keyword, String genre, String condition, String sort) {
        List<Comic> all = comicRepository.findByStatusAndDeletedFalseOrderByCreatedAtDesc("active");
        String q = keyword == null ? "" : keyword.trim().toLowerCase();
        String g = genre == null ? "" : genre.trim().toLowerCase();
        String c = condition == null ? "" : condition.trim().toLowerCase();

        List<Comic> filtered = all.stream()
                .filter(item -> q.isEmpty()
                        || containsIgnoreCase(item.getTitle(), q)
                        || containsIgnoreCase(item.getAuthor(), q)
                        || containsIgnoreCase(item.getPublisher(), q)
                        || containsIgnoreCase(item.getGenre(), q))
                .filter(item -> g.isEmpty() || containsIgnoreCase(item.getGenre(), g))
                .filter(item -> c.isEmpty() || containsIgnoreCase(item.getConditionName(), c))
                .collect(Collectors.toList());

        if ("price_asc".equals(sort)) {
            filtered.sort(Comparator.comparing(Comic::getPrice));
        } else if ("price_desc".equals(sort)) {
            filtered.sort(Comparator.comparing(Comic::getPrice).reversed());
        } else if ("title".equals(sort)) {
            filtered.sort(Comparator.comparing(Comic::getTitle, String.CASE_INSENSITIVE_ORDER));
        } else if ("stock".equals(sort)) {
            filtered.sort(Comparator.comparingInt(Comic::getStock).reversed());
        }
        return filtered;
    }

    private boolean containsIgnoreCase(String value, String needle) {
        return value != null && value.toLowerCase().contains(needle);
    }

    public Comic getComicById(String id) {
        return comicRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy truyện tranh."));
    }

    public List<Comic> getSellerComics(String sellerUid) {
        return comicRepository.findBySellerUidAndDeletedFalseOrderByCreatedAtDesc(sellerUid);
    }

    public List<CatalogOption> getActiveOptions(CatalogCategory category) {
        return catalogOptionRepository.findByCategoryAndDeletedFalseOrderByNameAsc(category);
    }

    public boolean isSaved(String userId, String comicId) {
        return userId != null && savedComicRepository.existsByUserIdAndComicId(userId, comicId);
    }

    @Transactional
    public boolean toggleSaved(String userId, String comicId) {
        if (savedComicRepository.existsByUserIdAndComicId(userId, comicId)) {
            savedComicRepository.deleteByUserIdAndComicId(userId, comicId);
            return false;
        }
        savedComicRepository.save(new SavedComic(userId, comicId));
        return true;
    }

    public List<Comic> getSavedComics(String userId) {
        List<SavedComic> saved = savedComicRepository.findByUserIdOrderByCreatedAtDesc(userId);
        List<Comic> result = new ArrayList<>();
        for (SavedComic sc : saved) {
            comicRepository.findById(sc.getComicId()).ifPresent(result::add);
        }
        return result;
    }

    @Transactional
    public SellRequest createSellRequest(String userId, String title, String author, BigDecimal price,
                                         String description, String genre, String conditionName,
                                         String edition, String publisher, int stock, String image) {
        if (title == null || title.isBlank()) throw new IllegalArgumentException("Vui lòng nhập tên truyện.");
        if (price == null || price.compareTo(BigDecimal.valueOf(1000)) < 0) {
            throw new IllegalArgumentException("Giá bán tối thiểu là 1.000đ.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Người dùng không tồn tại."));

        SellRequest req = new SellRequest();
        req.setUserId(userId);
        req.setSellerName(user.getFullName());
        req.setTitle(title.trim());
        req.setAuthor(author == null || author.isBlank() ? "Đang cập nhật" : author.trim());
        req.setPrice(price);
        req.setDescription(description == null ? "" : description.trim());
        req.setGenre(genre == null || genre.isBlank() ? "Hành động" : genre.trim());
        req.setConditionName(conditionName == null || conditionName.isBlank() ? "Tốt" : conditionName.trim());
        req.setEdition(edition == null || edition.isBlank() ? "Bản tiêu chuẩn" : edition.trim());
        req.setPublisher(publisher == null || publisher.isBlank() ? "NXB Kim Đồng" : publisher.trim());
        req.setStock(Math.max(1, stock));
        req.setImage(image == null || image.isBlank() ? "/assets/create-comics/comic-1.jpg" : image.trim());
        req.setStatus("Chờ duyệt");
        return sellRequestRepository.save(req);
    }

    public List<SellRequest> getUserSellRequests(String userId) {
        return sellRequestRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<SellRequest> getAllSellRequests() {
        return sellRequestRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public Comic approveSellRequest(String requestId) {
        SellRequest req = sellRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Yêu cầu đăng bán không còn tồn tại."));
        if (!"Chờ duyệt".equals(req.getStatus())) {
            throw new IllegalStateException("Yêu cầu này đã được kiểm duyệt.");
        }
        User seller = userRepository.findById(req.getUserId())
                .orElseThrow(() -> new IllegalStateException("Tài khoản người gửi không tồn tại."));
        if (seller.getRole() != UserRole.SELLER && seller.getRole() != UserRole.ADMIN) {
            throw new IllegalStateException("Tài khoản chưa được duyệt quyền Seller.");
        }

        SellerProfile profile = sellerProfileRepository.findById(seller.getId()).orElse(null);

        Comic comic = new Comic();
        comic.setId(req.getId());
        comic.setTitle(req.getTitle());
        comic.setAuthor(req.getAuthor());
        comic.setPrice(req.getPrice());
        comic.setDescription(req.getDescription());
        comic.setGenre(req.getGenre());
        comic.setConditionName(req.getConditionName());
        comic.setEdition(req.getEdition());
        comic.setPublisher(req.getPublisher());
        comic.setStock(Math.max(1, req.getStock()));
        comic.setImage(req.getImage());
        comic.setSellerUid(seller.getId());
        comic.setSellerName(profile != null ? profile.getDisplayName() : seller.getFullName());
        comic.setSourceRequestId(req.getId());
        comic.setStatus("active");
        comic.setNew(true);
        comic = comicRepository.save(comic);

        req.setStatus("Đã duyệt");
        req.setComicId(comic.getId());
        req.setReviewedAt(LocalDateTime.now());
        sellRequestRepository.save(req);

        notificationService.notify(
                seller.getId(),
                "SELL_REQUEST_APPROVED",
                "Truyện của bạn đã được duyệt!",
                "Truyện \"" + comic.getTitle() + "\" đã xuất hiện trên sàn giao dịch.",
                "/comics/" + comic.getId()
        );
        return comic;
    }

    @Transactional
    public void rejectSellRequest(String requestId) {
        SellRequest req = sellRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Yêu cầu không tồn tại."));
        if (!"Chờ duyệt".equals(req.getStatus())) {
            throw new IllegalStateException("Yêu cầu đã được xử lý.");
        }
        req.setStatus("Từ chối");
        req.setReviewedAt(LocalDateTime.now());
        sellRequestRepository.save(req);

        notificationService.notify(
                req.getUserId(),
                "SELL_REQUEST_REJECTED",
                "Yêu cầu đăng bán bị từ chối",
                "Truyện \"" + req.getTitle() + "\" chưa đạt tiêu chuẩn kiểm duyệt.",
                "/seller"
        );
    }

    @Transactional
    public void updateSellerListing(String comicId, String sellerUid, boolean isAdmin,
                                    BigDecimal price, int stock, String status) {
        Comic comic = comicRepository.findById(comicId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy truyện."));
        if (!isAdmin && !sellerUid.equals(comic.getSellerUid())) {
            throw new SecurityException("Bạn không có quyền chỉnh sửa truyện này.");
        }
        if (price == null || price.compareTo(BigDecimal.valueOf(1000)) < 0) {
            throw new IllegalArgumentException("Giá bán tối thiểu là 1.000đ.");
        }
        comic.setPrice(price);
        comic.setStock(Math.max(0, stock));
        if (status != null && List.of("active", "hidden", "unavailable").contains(status)) {
            comic.setStatus(status);
        }
        comicRepository.save(comic);
    }
}
