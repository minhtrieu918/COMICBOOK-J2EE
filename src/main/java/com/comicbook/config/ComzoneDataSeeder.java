package com.comicbook.config;

import com.comicbook.model.*;
import com.comicbook.model.enums.AuctionStatus;
import com.comicbook.model.enums.CatalogCategory;
import com.comicbook.model.enums.UserRole;
import com.comicbook.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Component
public class ComzoneDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(ComzoneDataSeeder.class);

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final SellerProfileRepository sellerProfileRepository;
    private final CatalogOptionRepository catalogOptionRepository;
    private final ComicRepository comicRepository;
    private final AuctionConfigRepository auctionConfigRepository;
    private final AuctionRepository auctionRepository;
    private final ExchangePostRepository exchangePostRepository;
    private final NotificationRepository notificationRepository;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    @Value("${comicbook.seed-on-startup:true}")
    private boolean seedOnStartup;

    public ComzoneDataSeeder(UserRepository userRepository,
                             WalletRepository walletRepository,
                             SellerProfileRepository sellerProfileRepository,
                             CatalogOptionRepository catalogOptionRepository,
                             ComicRepository comicRepository,
                             AuctionConfigRepository auctionConfigRepository,
                             AuctionRepository auctionRepository,
                             ExchangePostRepository exchangePostRepository,
                             NotificationRepository notificationRepository,
                             PasswordEncoder passwordEncoder,
                             ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.sellerProfileRepository = sellerProfileRepository;
        this.catalogOptionRepository = catalogOptionRepository;
        this.comicRepository = comicRepository;
        this.auctionConfigRepository = auctionConfigRepository;
        this.auctionRepository = auctionRepository;
        this.exchangePostRepository = exchangePostRepository;
        this.notificationRepository = notificationRepository;
        this.passwordEncoder = passwordEncoder;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!seedOnStartup) return;
        seedAuctionConfig();
        String primarySellerId = seedFromJsonIfEmpty();
        seedDemoAccounts(primarySellerId);
        seedSampleExchangePosts();
    }

    private void seedAuctionConfig() {
        if (!auctionConfigRepository.existsById("default")) {
            AuctionConfig cfg = new AuctionConfig();
            cfg.setId("default");
            cfg.setBidIncrementPercent(5);
            cfg.setDepositPercent(120);
            cfg.setBuyNowMultiplier(20);
            cfg.setPaymentDays(7);
            auctionConfigRepository.saveAndFlush(cfg);
        }
    }

    private String seedFromJsonIfEmpty() {
        String firstSellerId = null;
        if (comicRepository.count() > 0) {
            List<SellerProfile> profiles = sellerProfileRepository.findAll();
            return profiles.isEmpty() ? null : profiles.get(0).getUserId();
        }
        try {
            ClassPathResource resource = new ClassPathResource("data/comzone_public_seed.json");
            if (!resource.exists()) {
                log.warn("Seed file data/comzone_public_seed.json not found.");
                return null;
            }
            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);
                JsonNode collections = root.path("collections");

                seedCatalogOptions(collections.path("comic_genres"), CatalogCategory.GENRE);
                seedCatalogOptions(collections.path("comic_conditions"), CatalogCategory.CONDITION);
                seedCatalogOptions(collections.path("comic_editions"), CatalogCategory.EDITION);
                seedCatalogOptions(collections.path("comic_merchandises"), CatalogCategory.MERCHANDISE);

                Map<String, String> sellerNameMap = new HashMap<>();
                JsonNode sellers = collections.path("seller_profiles");
                if (sellers.isArray()) {
                    for (JsonNode entry : sellers) {
                        String id = entry.path("id").asText();
                        JsonNode data = entry.path("data");
                        if (firstSellerId == null) firstSellerId = id;

                        SellerProfile sp = new SellerProfile();
                        sp.setUserId(id);
                        sp.setFullName(data.path("fullName").asText("Seller ComicBook"));
                        sp.setBusinessName(data.path("businessName").asText(sp.getFullName()));
                        sp.setAvatar(data.path("avatar").asText(""));
                        sp.setBio(data.path("bio").asText("Cửa hàng truyện tranh uy tín trên ComicBook."));
                        sp.setSoldCount(data.path("soldCount").asInt(12));
                        sp.setFollowerCount(data.path("followerCount").asInt(25));
                        sp.setRating(data.path("rating").asDouble(4.8) > 0 ? data.path("rating").asDouble(4.8) : 4.8);
                        sp.setFeedbackCount(data.path("feedbackCount").asInt(5));
                        sp.setApprovalStatus("approved");
                        sp.setStatus("active");
                        sellerProfileRepository.save(sp);
                        sellerNameMap.put(id, sp.getDisplayName());
                    }
                }

                JsonNode comics = collections.path("comics");
                if (comics.isArray()) {
                    int idx = 0;
                    for (JsonNode entry : comics) {
                        String id = entry.path("id").asText();
                        JsonNode d = entry.path("data");
                        if (d.path("isDeleted").asBoolean(false)) continue;

                        Comic comic = new Comic();
                        comic.setId(id);
                        comic.setTitle(d.path("title").asText("Truyện tranh #" + (idx + 1)));
                        comic.setAuthor(d.path("author").asText("Đang cập nhật"));
                        comic.setDescription(d.path("description").asText(""));
                        long priceVal = d.path("price").asLong(35000);
                        if (priceVal <= 0) priceVal = 35000;
                        comic.setPrice(BigDecimal.valueOf(priceVal));
                        if (idx % 4 == 0) {
                            comic.setOriginalPrice(BigDecimal.valueOf(Math.round(priceVal * 1.25 / 1000.0) * 1000));
                            comic.setSale(true);
                        }
                        if (idx <= 12) comic.setNew(true);

                        int stockVal = d.path("stock").asInt(1);
                        comic.setStock(Math.max(1, stockVal));
                        comic.setImage(d.path("image").asText(""));
                        comic.setGenre(d.path("genre").asText("Hành động"));
                        comic.setConditionName(d.path("condition").asText("Tốt"));
                        comic.setEdition(d.path("edition").asText("Bản tiêu chuẩn"));
                        comic.setPublisher(d.path("publisher").asText("NXB Kim Đồng"));
                        if (d.has("publicationYear") && d.path("publicationYear").isInt()) {
                            comic.setPublicationYear(d.path("publicationYear").asInt());
                        }
                        if (d.has("pageCount") && d.path("pageCount").isInt()) {
                            comic.setPageCount(d.path("pageCount").asInt());
                        }
                        comic.setCoverType(d.path("cover").asText("soft"));
                        comic.setColorType(d.path("colorType").asText("grayscale"));
                        comic.setStatus("active");

                        String sellerUid = d.path("sellerUid").asText(firstSellerId != null ? firstSellerId : "seller-demo-01");
                        comic.setSellerUid(sellerUid);
                        comic.setSellerName(sellerNameMap.getOrDefault(sellerUid, "Shop Truyện Tranh"));
                        comic.setRating(4.6 + (idx % 5) * 0.1);
                        comic.setReviewCount(3 + (idx % 14));
                        comicRepository.save(comic);
                        idx++;
                    }
                    log.info("Seeded {} comics from ComZone dataset.", idx);
                }

                JsonNode auctions = collections.path("auctions");
                if (auctions.isArray()) {
                    LocalDateTime now = LocalDateTime.now();
                    int idx = 0;
                    for (JsonNode entry : auctions) {
                        String id = entry.path("id").asText();
                        JsonNode d = entry.path("data");
                        if (d.path("isDeleted").asBoolean(false)) continue;

                        Auction auction = new Auction();
                        auction.setId(id);
                        auction.setComicId(d.path("comicId").asText(""));
                        auction.setTitle(d.path("title").asText("Phiên đấu giá #" + (idx + 1)));
                        String sellerUid = d.path("sellerUid").asText(firstSellerId != null ? firstSellerId : "seller-demo-01");
                        auction.setSellerUid(sellerUid);
                        auction.setSellerName(sellerNameMap.getOrDefault(sellerUid, "Shop Truyện Tranh"));
                        auction.setCoverImage(d.path("coverImage").asText(""));

                        long startBid = Math.max(10000, d.path("startingBid").asLong(50000));
                        long curBid = Math.max(startBid, d.path("currentBid").asLong(startBid));
                        long inc = Math.max(2000, d.path("bidIncrement").asLong(5000));
                        long dep = Math.max(10000, d.path("depositAmount").asLong(Math.round(startBid * 1.2 / 1000.0) * 1000));
                        long buyNow = d.path("buyNowPrice").asLong(0);

                        auction.setStartingBid(BigDecimal.valueOf(startBid));
                        auction.setCurrentBid(BigDecimal.valueOf(curBid));
                        auction.setBidIncrement(BigDecimal.valueOf(inc));
                        auction.setDepositAmount(BigDecimal.valueOf(dep));
                        if (buyNow > startBid) {
                            auction.setBuyNowPrice(BigDecimal.valueOf(buyNow));
                        }
                        auction.setBidCount(d.path("bidCount").asInt(0));

                        // Giữ phần lớn phiên đang hoạt động (ACTIVE) để demo đặt cọc & đấu giá ngay
                        if (idx < 14) {
                            auction.setStatus(AuctionStatus.ACTIVE);
                            auction.setStartAt(now.minusHours(idx + 2L));
                            auction.setEndAt(now.plusDays(2 + (idx % 5)).plusHours(idx));
                        } else if (idx < 17) {
                            auction.setStatus(AuctionStatus.UPCOMING);
                            auction.setStartAt(now.plusDays(1));
                            auction.setEndAt(now.plusDays(4));
                        } else {
                            auction.setStatus(AuctionStatus.COMPLETED);
                            auction.setStartAt(now.minusDays(5));
                            auction.setEndAt(now.minusDays(1));
                            auction.setPaid(true);
                        }
                        auctionRepository.save(auction);
                        idx++;
                    }
                    log.info("Seeded {} auctions from ComZone dataset.", idx);
                }
            }
        } catch (Exception e) {
            log.error("Failed to seed ComZone dataset: {}", e.getMessage(), e);
        }
        return firstSellerId;
    }

    private void seedCatalogOptions(JsonNode arrayNode, CatalogCategory category) {
        if (!arrayNode.isArray()) return;
        for (JsonNode entry : arrayNode) {
            String id = entry.path("id").asText();
            JsonNode d = entry.path("data");
            CatalogOption opt = new CatalogOption();
            opt.setId(category.name().toLowerCase() + "_" + id);
            opt.setCategory(category);
            opt.setName(d.path("name").asText(""));
            opt.setSubName(d.path("subName").asText(""));
            opt.setDescription(d.path("description").asText(""));
            opt.setCaution(d.path("caution").asText(""));
            opt.setUsageLevel(d.path("usageLevel").asText(""));
            if (d.has("value") && d.path("value").isInt()) opt.setSortValue(d.path("value").asInt());
            opt.setAuctionDisabled(d.path("auctionDisabled").asBoolean(false));
            opt.setSpecialEdition(d.path("isSpecial").asBoolean(false));
            opt.setRemarkable(d.path("isRemarkable").asBoolean(false));
            opt.setDeleted(d.path("isDeleted").asBoolean(false));
            catalogOptionRepository.save(opt);
        }
    }

    private void seedDemoAccounts(String primarySellerId) {
        createAccountIfMissing("admin-demo-01", "Quản trị viên ComicBook", "admin@comicbook.vn",
                "0901000001", "Admin@123", UserRole.ADMIN, BigDecimal.valueOf(5_000_000));

        createAccountIfMissing("mod-demo-01", "Kiểm duyệt viên Minh Anh", "mod@comicbook.vn",
                "0901000002", "Mod@1234", UserRole.MODERATOR, BigDecimal.valueOf(2_000_000));

        String sellerId = primarySellerId != null ? primarySellerId : "seller-demo-01";
        User seller = createAccountIfMissing(sellerId, "Shop Manga Sài Gòn", "seller@comicbook.vn",
                "0901000003", "Seller@123", UserRole.SELLER, BigDecimal.valueOf(3_000_000));
        if (!sellerProfileRepository.existsById(seller.getId())) {
            SellerProfile sp = new SellerProfile();
            sp.setUserId(seller.getId());
            sp.setFullName(seller.getFullName());
            sp.setBusinessName("Shop Manga Sài Gòn");
            sp.setPhone(seller.getPhone());
            sp.setAddress("Quận 1, TP. Hồ Chí Minh");
            sp.setBio("Chuyên truyện tranh Nhật Bản, bản giới hạn và sưu tầm chính hãng.");
            sp.setRating(4.9);
            sp.setFeedbackCount(18);
            sp.setSoldCount(42);
            sp.setFollowerCount(120);
            sellerProfileRepository.save(sp);
        }

        User buyer = createAccountIfMissing("buyer-demo-01", "Nguyễn Văn Độc Giả", "buyer@comicbook.vn",
                "0901000004", "Buyer@123", UserRole.CUSTOMER, BigDecimal.valueOf(5_000_000));

        if (notificationRepository.countByUserIdAndReadFlagFalse(buyer.getId()) == 0) {
            Notification n = new Notification();
            n.setUserId(buyer.getId());
            n.setType("WELCOME");
            n.setTitle("Chào mừng bạn đến với ComicBook J2EE!");
            n.setContent("Ví của bạn đã được cấp sẵn 5.000.000đ demo để trải nghiệm đặt mua truyện và đấu giá.");
            n.setLinkUrl("/auctions");
            notificationRepository.save(n);
        }
    }

    private User createAccountIfMissing(String id, String fullName, String email, String phone,
                                        String rawPassword, UserRole role, BigDecimal initialBalance) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User u = new User();
            u.setId(id);
            u.setFullName(fullName);
            u.setEmail(email);
            u.setPhone(phone);
            u.setPasswordHash(passwordEncoder.encode(rawPassword));
            u.setRole(role);
            u.setActive(true);
            u = userRepository.save(u);

            Wallet w = new Wallet(u.getId());
            w.setBalance(initialBalance);
            w.setWithdrawableBalance(initialBalance);
            walletRepository.save(w);
            return u;
        });
    }

    private void seedSampleExchangePosts() {
        if (exchangePostRepository.count() > 0) return;
        User buyer = userRepository.findByEmailIgnoreCase("buyer@comicbook.vn").orElse(null);
        User seller = userRepository.findByEmailIgnoreCase("seller@comicbook.vn").orElse(null);
        if (buyer != null) {
            ExchangePost p1 = new ExchangePost();
            p1.setUserId(buyer.getId());
            p1.setUserName(buyer.getFullName());
            p1.setTitle("Trao đổi One Piece Tập 100 bản đặc biệt lấy Conan Tập 103");
            p1.setOfferedComic("One Piece - Tập 100 (Bản đặc biệt có postcard)");
            p1.setWantedComic("Thám Tử Lừng Danh Conan - Tập 103 hoặc Naruto 70-72");
            p1.setAuthor("Eiichiro Oda");
            p1.setConditionName("Như mới");
            p1.setContent("Sách mình đọc 1 lần, giữ bọc nilon cực kỹ, không gãy gáy. Muốn giao lưu trực tiếp tại TP.HCM hoặc ship COD.");
            p1.setContactDetails("0901000004 - TP.HCM");
            p1.setStatus("active");
            exchangePostRepository.save(p1);
        }
        if (seller != null) {
            ExchangePost p2 = new ExchangePost();
            p2.setUserId(seller.getId());
            p2.setUserName(seller.getFullName());
            p2.setTitle("Đổi bộ Jujutsu Kaisen 1-5 lấy Chainsaw Man hoặc Spy x Family");
            p2.setOfferedComic("Jujutsu Kaisen (Chú Thuật Hồi Chiến) - Tập 1 đến 5");
            p2.setWantedComic("Chainsaw Man hoặc Spy x Family bản đặc biệt");
            p2.setAuthor("Gege Akutami");
            p2.setConditionName("Tốt");
            p2.setContent("Bản NXB Trẻ, đầy đủ obi và bookmark, giấy còn trắng đẹp.");
            p2.setContactDetails("0901000003 - Quận 1, TP.HCM");
            p2.setStatus("active");
            exchangePostRepository.save(p2);
        }
    }
}
