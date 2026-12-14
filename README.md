# ComicBook J2EE — Sàn Mua Bán, Đấu Giá & Trao Đổi Truyện Tranh

Ứng dụng Web **Java J2EE / Spring Boot 3** xây dựng sàn giao dịch truyện tranh sưu tầm với các phân hệ mua bán trực tiếp, đấu giá theo thời gian thực, trao đổi ngang hàng, ví điện tử nội bộ, chat 1-1 và hệ thống quản trị đa vai trò.

---

## Kiến trúc & Công nghệ

| Thành phần | Công nghệ / Chi tiết |
| --- | --- |
| **Ngôn ngữ & Runtime** | Java 21 (JDK 21 LTS) |
| **Core Framework** | Spring Boot 3.4.3 (`spring-boot-starter-web`, `data-jpa`, `security`, `validation`, `thymeleaf`) |
| **Giao diện (View & Client)** | Thymeleaf + `thymeleaf-extras-springsecurity6` + Vanilla CSS (`manga-mart.css` Responsive) + Vanilla JS (`app.js` AJAX polling, Toast, Countdown, Image Preview) |
| **Cơ sở dữ liệu** | **H2 Embedded** mặc định (`./data/comicbook_db`, `MODE=MySQL`, Hibernate `ddl-auto: update`) hoặc **MySQL 8** (`spring.profiles.active=mysql`) |
| **Bảo mật** | Spring Security 6 (`BCryptPasswordEncoder`, CSRF protection với meta header cho `fetch`, RBAC 4 vai trò) |
| **Build & CI** | Apache Maven (`pom.xml`) + GitHub Actions (`.github/workflows/maven-ci.yml` chạy JDK 21 Temurin trên Node 24 actions) |

---

## Cấu trúc mã nguồn

```text
src/main/java/com/comicbook/
├── config/          # ComzoneDataSeeder (nạp 116+ truyện mẫu), WebMvcConfig (/uploads/**)
├── controller/      # MVC Controllers + GlobalModelAdvice + ApiController (/api/**)
├── model/           # JPA Entities (Comic, ComicOrder, Auction, Wallet, ChatRoom, ...)
│   └── enums/       # AuctionStatus, CatalogCategory, OrderStatus, UserRole
├── repository/      # Spring Data JPA Repositories (hỗ trợ @Lock(PESSIMISTIC_WRITE))
├── security/        # SecurityConfig, CustomUserDetails, CustomUserDetailsService, PasswordValidator
└── service/         # Business Logic, @Transactional, @Scheduled & FileStorageService

src/main/resources/
├── static/
│   ├── assets/      # 142+ ảnh bìa truyện ComZone & create-comics
│   ├── css/         # manga-mart.css (Manga Mart theme + responsive breakpoints)
│   └── js/          # app.js (AJAX cart, auction countdown/polling, chat polling, upload preview, toast)
├── templates/       # Thymeleaf views (catalog, auctions, exchange, orders, wallet, chat, seller, admin, fragments)
├── db/mysql_init.sql
├── application.yml
└── application-mysql.yml
```

---

## Chi tiết kỹ thuật các phân hệ

### 1. Xác thực & Phân quyền (`SecurityConfig`, `AuthService`)
- **4 vai trò:** `CUSTOMER`, `SELLER`, `MODERATOR`, `ADMIN` (phân quyền URL tại `SecurityConfig` và `@EnableMethodSecurity`).
- **Mật khẩu & Đăng nhập:** Mã hóa BCrypt; chính sách mật khẩu mạnh (`PasswordValidator`: tối thiểu 8 ký tự, gồm chữ hoa, chữ thường, chữ số, ký tự đặc biệt); đăng nhập bằng Email hoặc Số điện thoại.
- **Khôi phục mật khẩu:** Sinh mã OTP 6 chữ số (`SecureRandom`), thời hạn 120 giây (`PasswordResetToken`).

### 2. Danh mục truyện, Phân trang & Giỏ hàng (`CatalogController`, `CartService`, `OrderService`)
- **Catalog & Pagination:** `ComzoneDataSeeder` tự động nạp dữ liệu mẫu khi khởi động (`comicbook.seed-on-startup: true`). Hỗ trợ lọc từ khóa, thể loại, tình trạng, sắp xếp và phân trang (`/comics?page=0&size=16`).
- **Giỏ hàng & Đồng bộ DB:** Lưu theo `HttpSession` nhưng tự động đồng bộ lại giá bán mới nhất và `stock` từ DB (`CartService.syncCart`) khi mở `/cart`, `/checkout` hoặc cập nhật số lượng; chặn open redirect tại `/cart/add`.
- **Thanh toán nguyên tử (`OrderService.checkoutCart`):** Sử dụng `@Transactional` kết hợp khóa bi quan `PESSIMISTIC_WRITE` (`findByIdForUpdate`) trên từng `Comic` và `Wallet` để tránh race condition khi trừ tồn kho và trừ số dư ví.
- **Quản lý trạng thái đơn (`OrderService.updateOrderStatus`):**
  - Chặn chuyển trạng thái khi đơn đã ở trạng thái cuối (`DELIVERED` hoặc `CANCELLED`) để tránh cộng trùng doanh thu.
  - Khi hủy đơn (`CANCELLED`), tự động hoàn lại `Comic.stock` và hoàn tiền về Ví ComicBook nếu thanh toán qua ví.
  - Khi đơn chuyển sang `DELIVERED`, tự động khấu trừ phí sàn (`comicbook.platform-fee-percent: 15`) và cộng doanh thu ròng vào `balance` + `withdrawableBalance` của Seller.

### 3. Đấu giá & Đồng bộ thời gian thực (`AuctionService`, `ApiController`)
- **Đặt cọc & Ra giá:** Người tham gia phải đặt cọc qua Ví ComicBook (chuyển từ `balance` sang `heldBalance`), khóa dòng phiên đấu giá bằng `PESSIMISTIC_WRITE` khi đặt giá, kiểm tra bước giá tối thiểu và hỗ trợ `buyNowPrice`.
- **Thanh toán sau thắng phiên (`payAuction`):** Khấu trừ tiền cọc (hoàn phần dư nếu cọc > giá thắng), tính phí sàn `15%`, cộng doanh thu ròng cho Seller, tăng `soldCount` và trừ 1 cuốn tồn kho.
- **Cron tự động (`@Scheduled(fixedRate = 60000, initialDelay = 15000)`):** Kích hoạt phiên `UPCOMING`, chốt phiên `ACTIVE` hết hạn (lock `findByIdForUpdate` từng phiên, hoàn cọc người thua), và tịch thu cọc về Seller nếu quá `paymentDeadline`.
- **Client Real-time:** Đồng hồ đếm ngược JS (`data-countdown-end`) kết hợp polling `GET /api/auctions/{id}/state` mỗi 5 giây để cập nhật giá hiện tại, người dẫn đầu và lịch sử đặt giá không cần tải lại trang.

### 4. Ví điện tử (`WalletService`)
- Quản lý 3 trạng thái số dư trên entity `Wallet`: `balance` (khả dụng), `heldBalance` (đang tạm giữ cho đấu giá / lệnh rút chờ duyệt), và `withdrawableBalance` (doanh thu có thể rút).
- **Lệnh rút tiền (`withdraw`):** Trừ đồng thời `balance` + `withdrawableBalance` và chuyển sang `heldBalance` ngay khi tạo yêu cầu để ngăn double-spend; hoàn lại đủ số dư nếu Admin từ chối.

### 5. Upload ảnh, Chat 1-1 & Thông báo (`FileStorageService`, `WebMvcConfig`, `ApiController`)
- **Upload ảnh bìa (`SellerHubController`):** Hỗ trợ upload trực tiếp tệp `JPG`, `JPEG`, `PNG`, `WEBP` (tối đa 5MB) lưu vào `./uploads/comics/` (phục vụ qua `/uploads/**`) kèm xem trước ảnh trực tiếp trên trình duyệt, hoặc nhập URL ảnh.
- **API AJAX nhẹ (`ApiController`):**
  - `POST /api/cart/add` — Thêm vào giỏ hàng không reload trang, cập nhật badge và hiện Toast.
  - `GET /api/notifications/unread-count` — Polling cập nhật badge thông báo chưa đọc mỗi 20 giây.
  - `GET/POST /api/chat/{roomId}/messages` — Gửi và nhận tin nhắn 1-1 mượt mà trong phòng chat.
  - `GET /api/auctions/{id}/state` — Trả JSON trạng thái phiên đấu giá và 20 lượt đặt giá gần nhất.

---

## Tài khoản Demo (tự động tạo khi khởi chạy)

| Vai trò | Email | Mật khẩu | Ghi chú |
| --- | --- | --- | --- |
| **Admin** | `admin@comicbook.vn` | `Admin@123` | Toàn quyền hệ thống, cấu hình & Audit Log |
| **Moderator** | `mod@comicbook.vn` | `Mod@1234` | Duyệt tin bán, đấu giá, ví, đánh giá shop |
| **Seller** | `seller@comicbook.vn` | `Seller@123` | Chủ Shop Manga Sài Gòn, có sẵn kho truyện |
| **Customer** | `buyer@comicbook.vn` | `Buyer@123` | Ví có sẵn **5.000.000đ** để test mua & đấu giá |

---

## Hướng dẫn cài đặt & chạy dự án

### Yêu cầu môi trường
- **JDK 21** (đặt biến môi trường `JAVA_HOME`)
- **Apache Maven 3.9+** (`mvn` trong `PATH`, hoặc đặt trong `%USERPROFILE%\.j2ee-tools\` khi dùng `run-j2ee.cmd`)
- *(Tùy chọn)* **MySQL 8** nếu chạy profile `mysql`

### Cách 1: Chạy nhanh với H2 Database (Zero-config)

Trên Windows:
```cmd
.\run-j2ee.cmd
```
Hoặc dùng Maven trực tiếp:
```bash
mvn spring-boot:run
```
- Ứng dụng: `http://localhost:8080`
- H2 Console: `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:file:./data/comicbook_db`, User: `sa`, Password để trống)

### Cách 2: Chạy với MySQL 8
1. Khởi động MySQL Server và chạy script khởi tạo (tùy chọn) tại [`src/main/resources/db/mysql_init.sql`](src/main/resources/db/mysql_init.sql).
2. Cấu hình biến môi trường `MYSQL_USER`, `MYSQL_PASSWORD`, `MYSQL_DB` hoặc chỉnh tại [`src/main/resources/application-mysql.yml`](src/main/resources/application-mysql.yml).
3. Chạy ứng dụng với profile `mysql`:
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

### Chạy kiểm thử tự động (JUnit 5 + MockMvc)
```bash
mvn test
```
Bộ test tại [`ComicBookApplicationTests.java`](src/test/java/com/comicbook/ComicBookApplicationTests.java) kiểm tra: nạp seed ComZone, chính sách mật khẩu, render các trang Public/Admin/Seller, transaction đặt hàng & đấu giá, giữ tiền rút ví/hủy đơn hoàn tồn kho, phân trang và các REST API `/api/**`.
