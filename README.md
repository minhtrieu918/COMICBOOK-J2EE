# ComicBook J2EE — Sàn Mua Bán, Đấu Giá & Trao Đổi Truyện Tranh

Dự án Web Application Java **J2EE / Spring Boot 3** được chuyển đổi toàn diện từ ứng dụng ComicBook/ComZone (Flutter + Firebase) sang kiến trúc phân tầng chuẩn Java Enterprise: **Spring Boot 3.4 + Thymeleaf + Spring Data JPA (Hibernate) + Spring Security 6 + MySQL / H2**.

## Công nghệ sử dụng

- **Ngôn ngữ & Runtime:** Java 21 (JDK 21 LTS)
- **Framework:** Spring Boot 3.4.3 (Spring Web MVC, Spring Data JPA, Spring Security 6, Bean Validation, Scheduling)
- **Giao diện (View):** Thymeleaf + Spring Security Extras + CSS Manga Mart Responsive (tái sử dụng toàn bộ 142+ ảnh bìa truyện từ dataset ComZone)
- **Cơ sở dữ liệu:**
  - **Mặc định (Zero-config Demo):** H2 Embedded (`./data/comicbook_db`, có sẵn H2 Console tại `/h2-console`)
  - **MySQL 8 (Profile `mysql`):** Kết nối MySQL qua `application-mysql.yml` + script khởi tạo tại `src/main/resources/db/mysql_init.sql`
- **Build tool:** Apache Maven (`pom.xml`)

## Các phân hệ chức năng đã triển khai (11 Module)

1. **Xác thực & Phân quyền (Spring Security 6 + BCrypt):**
   - Đăng ký tài khoản với mật khẩu mạnh (≥ 8 ký tự, chữ hoa, chữ thường, số, ký tự đặc biệt), tự động tạo Ví ComicBook.
   - Đăng nhập bằng Email hoặc Số điện thoại.
   - Quên mật khẩu qua mã OTP 6 số có thời hạn 120 giây.
   - 4 vai trò phân quyền: `CUSTOMER`, `SELLER`, `MODERATOR`, `ADMIN`.
2. **Danh mục truyện & Yêu thích (`CatalogController`):**
   - Tự động nạp 116 đầu truyện thật từ `comzone_public_seed.json`, lọc theo từ khóa, thể loại, tình trạng, sắp xếp theo giá/tên/tồn kho.
   - Chi tiết truyện, lưu danh sách yêu thích (`saved_comics`).
3. **Giỏ hàng & Thanh toán (`CartOrderController`, `OrderService`):**
   - Giỏ hàng đa sản phẩm lưu theo `HttpSession`.
   - Thanh toán bằng **Ví ComicBook**, COD hoặc Chuyển khoản; sử dụng `@Transactional` + `PESSIMISTIC_WRITE` lock trừ tồn kho nguyên tử.
   - Phân loại đơn tự động (`Hiếm`, `Bán chạy`, `Bình thường`, `Đấu giá`) và theo dõi tiến trình 4 bước trạng thái đơn hàng.
4. **Đấu giá truyện tranh (`AuctionController`, `AuctionService`):**
   - Đặt cọc qua Ví ComicBook (chuyển từ số dư khả dụng sang số dư tạm giữ `heldBalance`).
   - Ra giá có kiểm tra bước giá, Mua ngay (`buyNowPrice`), thông báo khi bị vượt giá (`AUCTION_OUTBID`).
   - Người thắng thanh toán khấu trừ tiền cọc, tự động tạo đơn hàng và cộng tiền cho Seller.
   - Cron `@Scheduled` mỗi 60 giây tự động mở phiên `UPCOMING`, kết thúc phiên hết giờ, hoàn cọc người thua hoặc tịch thu cọc nếu quá hạn thanh toán.
5. **Trao đổi truyện tranh (`ExchangeController`):**
   - Đăng bài trao đổi, gửi đề nghị trao đổi, chủ bài đăng chấp nhận/từ chối.
6. **Ví điện tử & Lịch sử giao dịch (`WalletService`):**
   - Quản lý 3 loại số dư (`balance`, `heldBalance`, `withdrawableBalance`), gửi yêu cầu nạp/rút và xem lịch sử biến động số dư.
7. **Chat 1-1 (`ChatService`):**
   - Khởi tạo hội thoại trực tiếp từ trang chi tiết truyện hoặc trang Shop Seller, gửi/nhận tin nhắn.
8. **Thông báo (`NotificationService`):**
   - Badge số thông báo chưa đọc trên thanh điều hướng, đánh dấu đã đọc từng mục hoặc toàn bộ.
9. **Hồ sơ cá nhân & Trang Shop Seller (`WalletChatProfileController`):**
   - Cập nhật hồ sơ, nộp hồ sơ đăng ký mở Shop Seller, xem trang shop công khai, theo dõi (`follow`) và gửi đánh giá (`seller_feedback`).
10. **Seller Hub (`/seller/**`):**
    - Dashboard doanh thu các đơn `Đã giao` (tự động tính phí sàn **15%** và thực nhận).
    - Quản lý kho truyện (sửa giá, tồn kho, ẩn/hiện), gửi yêu cầu bán truyện mới (`Chờ duyệt`), cập nhật trạng thái đơn hàng của shop, tạo yêu cầu mở phiên đấu giá.
11. **Admin & Moderator Hub (`/admin/**`):**
    - Dashboard thống kê KPI & Audit Log.
    - Duyệt yêu cầu bán truyện (atomically tạo `Comic` mới), duyệt yêu cầu mở phiên đấu giá & chỉnh cấu hình đấu giá, duyệt nạp/rút ví, duyệt đăng ký Seller, duyệt đánh giá shop.
    - Quản lý toàn bộ đơn hàng, quản lý người dùng (đổi quyền, đặt lại mật khẩu mạnh có ghi `admin_audit_logs`), quản lý danh mục cấu hình (Thể loại, Tình trạng, Phiên bản, Phụ kiện — hỗ trợ soft delete).

## Tài khoản Demo (tự động tạo khi khởi chạy)

| Vai trò | Email | Mật khẩu | Ghi chú |
| --- | --- | --- | --- |
| **Admin** | `admin@comicbook.vn` | `Admin@123` | Toàn quyền hệ thống, cấu hình & Audit Log |
| **Moderator** | `mod@comicbook.vn` | `Mod@1234` | Duyệt tin, đấu giá, ví, đánh giá |
| **Seller** | `seller@comicbook.vn` | `Seller@123` | Chủ Shop Manga Sài Gòn, có sẵn kho truyện |
| **Customer** | `buyer@comicbook.vn` | `Buyer@123` | Ví có sẵn **5.000.000đ** để test mua & đấu giá |

## Hướng dẫn chạy dự án

### Cách 1: Chạy nhanh với H2 Database (không cần cài MySQL)

Trên Windows, chỉ cần chạy script có sẵn trong thư mục gốc:

```cmd
.\run-j2ee.cmd
```

Hoặc bằng Maven trực tiếp (khi đã có JDK 21 & Maven trong PATH):

```bash
mvn spring-boot:run
```

Truy cập ứng dụng tại: **http://localhost:8080**  
Truy cập H2 Database Console tại: **http://localhost:8080/h2-console** (JDBC URL: `jdbc:h2:file:./data/comicbook_db`, User: `sa`, Password để trống).

### Cách 2: Chạy với MySQL 8

1. Khởi động MySQL Server và (tùy chọn) chạy file [`src/main/resources/db/mysql_init.sql`](src/main/resources/db/mysql_init.sql).
2. Cấu hình thông tin đăng nhập MySQL qua biến môi trường (`MYSQL_USER`, `MYSQL_PASSWORD`, `MYSQL_DB`) hoặc chỉnh trực tiếp tại [`src/main/resources/application-mysql.yml`](src/main/resources/application-mysql.yml).
3. Chạy ứng dụng với profile `mysql`:

```cmd
.\run-j2ee.cmd mysql
```

hoặc:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

## Chạy kiểm thử tự động (JUnit 5 + Spring Boot Test)

```bash
mvn test
```
