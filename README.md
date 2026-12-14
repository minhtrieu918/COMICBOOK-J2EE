# ComicBook J2EE — Sàn Mua Bán, Đấu Giá & Trao Đổi Truyện Tranh

**ComicBook J2EE** là ứng dụng web thương mại điện tử chuyên biệt cho cộng đồng sưu tầm truyện tranh, được xây dựng trên nền tảng **Java 21 + Spring Boot 3.4 + Thymeleaf + Spring Data JPA + Spring Security 6**. Hệ thống hỗ trợ đầy đủ 3 mô hình giao dịch (**Mua bán trực tiếp**, **Đấu giá theo thời gian thực**, **Trao đổi ngang hàng**), tích hợp **Ví điện tử nội bộ 3 tầng số dư**, **Chat 1-1**, **Seller Hub** và **Admin/Moderator Hub**.

---

## Mục lục
1. [Giao diện hệ thống](#1-giao-diện-hệ-thống)
2. [Kiến trúc & Công nghệ](#2-kiến-trúc--công-nghệ)
3. [Luồng nghiệp vụ & Thiết kế kỹ thuật](#3-luồng-nghiệp-vụ--thiết-kế-kỹ-thuật)
4. [Tổng hợp Endpoint (MVC & REST API)](#4-tổng-hợp-endpoint-mvc--rest-api)
5. [Mô hình dữ liệu (JPA Entities)](#5-mô-hình-dữ-liệu-jpa-entities)
6. [Tài khoản Demo, Cài đặt & Kiểm thử](#6-tài-khoản-demo-cài-đặt--kiểm-thử)

---

## 1. Giao diện hệ thống

### Mua sắm & Kho truyện
| Trang chủ & Danh mục truyện (`01_Trang_chu.png`) | Chi tiết truyện & Thêm giỏ hàng (`02_Chi_tiet_truyen.png`) |
| :---: | :---: |
| ![Trang chủ ComicBook J2EE](image/01_Trang_chu.png) | ![Chi tiết truyện](image/02_Chi_tiet_truyen.png) |
| *Hero banner, phiên đấu giá nổi bật, bộ lọc thể loại/tình trạng/sắp xếp và lưới truyện phân trang.* | *Thông tin chi tiết ấn bản, tồn kho, shop người bán, nút lưu yêu thích & chat trực tiếp.* |

### Đấu giá trực tuyến & Đặt cọc
| Sàn đấu giá trực tiếp (`03_Dau_gia_truc_tiep.png`) | Chi tiết phiên đấu giá & Đặt cọc (`04_Chi_tiet_dau_gia_dat_coc.png`) |
| :---: | :---: |
| ![Sàn đấu giá trực tiếp](image/03_Dau_gia_truc_tiep.png) | ![Chi tiết đấu giá và đặt cọc](image/04_Chi_tiet_dau_gia_dat_coc.png) |
| *Danh sách các phiên đấu giá đang diễn ra, giá hiện tại và số lượt đặt giá.* | *Đặt cọc qua Ví ComicBook (`heldBalance`), đồng hồ đếm ngược, ra giá theo bước giá & lịch sử bid.* |

### Giỏ hàng & Ví điện tử ComicBook
| Giỏ hàng (`05_Gio_hang.png`) | Ví ComicBook & Lịch sử giao dịch (`06_Vi_ComicBook.png`) |
| :---: | :---: |
| ![Giỏ hàng ComicBook](image/05_Gio_hang.png) | ![Ví ComicBook](image/06_Vi_ComicBook.png) |
| *Đồng bộ giá/tồn kho từ CSDL, cập nhật số lượng và tiến tới thanh toán nguyên tử.* | *Quản lý 3 loại số dư (`Khả dụng`, `Tạm giữ`, `Có thể rút`), nạp/rút và nhật ký biến động.* |

### Seller Hub & Admin Dashboard
| Seller Hub (`07_Seller_Dashboard.png`) | Admin & Moderator Dashboard (`08_Admin_Dashboard.png`) |
| :---: | :---: |
| ![Seller Dashboard](image/07_Seller_Dashboard.png) | ![Admin Dashboard](image/08_Admin_Dashboard.png) |
| *Thống kê doanh thu ròng sau phí sàn 15%, quản lý kho truyện, đơn hàng và phiên đấu giá.* | *Tổng quan KPI toàn sàn, duyệt yêu cầu bán/đấu giá/ví, quản lý người dùng & Audit Log.* |

---

## 2. Kiến trúc & Công nghệ

```mermaid
flowchart LR
    Client["Trình duyệt (Thymeleaf + manga-mart.css + app.js)"] --> Security["Spring Security 6 (RBAC + CSRF)"]
    Security --> MVC["MVC Controllers & ApiController (/api/**)"]
    MVC --> Service["Service Layer (@Transactional, @Scheduled)"]
    Service --> Repo["Spring Data JPA (PESSIMISTIC_WRITE)"]
    Repo --> DB[("H2 Embedded / MySQL 8")]
    MVC --> Storage["FileStorageService (./uploads/comics)"]
```

### Stack công nghệ
| Thành phần | Công nghệ / Chi tiết |
| --- | --- |
| **Ngôn ngữ & Runtime** | Java 21 (JDK 21 LTS) |
| **Core Framework** | Spring Boot 3.4.3 (`spring-boot-starter-web`, `data-jpa`, `security`, `validation`, `thymeleaf`) |
| **Giao diện & Tương tác** | Thymeleaf + `thymeleaf-extras-springsecurity6` + Vanilla CSS (`manga-mart.css` Responsive) + Vanilla JS (`app.js` AJAX polling, Toast, Countdown, Image Preview) |
| **Cơ sở dữ liệu** | **H2 Embedded** mặc định (`./data/comicbook_db`, `MODE=MySQL`, Hibernate `ddl-auto: update`) hoặc **MySQL 8** (`spring.profiles.active=mysql`) |
| **Bảo mật** | Spring Security 6 (`BCryptPasswordEncoder`, CSRF meta header cho `fetch`, RBAC 4 vai trò) |
| **Build & CI** | Apache Maven (`pom.xml`) + GitHub Actions (`.github/workflows/maven-ci.yml` chạy JDK 21 Temurin trên Node 24 actions) |

### Cấu trúc mã nguồn
```text
src/main/java/com/comicbook/
├── config/          # ComzoneDataSeeder (nạp 116 truyện + 20 đấu giá), WebMvcConfig (/uploads/**)
├── controller/      # MVC Controllers, GlobalModelAdvice, ApiController (/api/**)
├── model/           # JPA Entities (Comic, ComicOrder, Auction, Wallet, ChatRoom, ...)
│   └── enums/       # AuctionStatus, CatalogCategory, OrderStatus, UserRole
├── repository/      # Spring Data JPA Repositories (hỗ trợ @Lock(PESSIMISTIC_WRITE))
├── security/        # SecurityConfig, CustomUserDetails, CustomUserDetailsService, PasswordValidator
└── service/         # Business Logic, @Transactional, @Scheduled, FileStorageService

src/main/resources/
├── data/            # comzone_public_seed.json (dataset 116 truyện, 20 đấu giá, 4 shop, danh mục)
├── static/
│   ├── assets/      # 142+ ảnh bìa ComZone & create-comics
│   ├── css/         # manga-mart.css (Responsive breakpoints 960/768/480px, Dropdown, Toast, Pagination)
│   └── js/          # app.js (AJAX cart, auction countdown/polling, chat polling, upload preview, toast)
├── templates/       # Thymeleaf views (catalog, auctions, exchange, orders, wallet, chat, seller, admin, fragments)
├── db/mysql_init.sql
├── application.yml
└── application-mysql.yml
```

---

## 3. Luồng nghiệp vụ & Thiết kế kỹ thuật

### 3.1. Xác thực, Phân quyền & Khôi phục mật khẩu (`SecurityConfig`, `AuthService`)
- **RBAC 4 vai trò:** `CUSTOMER`, `SELLER`, `MODERATOR`, `ADMIN` (phân quyền cả ở tầng URL `SecurityFilterChain` và method `@EnableMethodSecurity`).
- **Chính sách mật khẩu:** Băm bằng `BCryptPasswordEncoder`; kiểm tra độ mạnh qua `PasswordValidator` (tối thiểu 8 ký tự, gồm chữ hoa, chữ thường, chữ số và ký tự đặc biệt). Hỗ trợ đăng nhập bằng **Email** hoặc **Số điện thoại**.
- **Quên mật khẩu OTP:** Sinh mã OTP 6 chữ số bằng `SecureRandom` lưu trong `PasswordResetToken` với thời hạn hiệu lực **120 giây**.

### 3.2. Danh mục, Giỏ hàng & Thanh toán nguyên tử (`CatalogController`, `CartService`, `OrderService`)
- **Phân trang & Tìm kiếm:** Lọc đa điều kiện (từ khóa, thể loại, tình trạng, sắp xếp) và phân trang `/comics?page=0&size=16`.
- **Đồng bộ giỏ hàng (`CartService.syncCart`):** Giỏ hàng lưu trên `HttpSession` nhưng tự động đối chiếu lại giá và tồn kho mới nhất từ DB khi vào `/cart`, `/checkout` hoặc cập nhật số lượng. Chặn open redirect (`//...`) tại `/cart/add`.
- **Khóa bi quan (`PESSIMISTIC_WRITE`):** `OrderService.checkoutCart` chạy trong `@Transactional`, khóa dòng `Comic` (`findByIdForUpdate`) và `Wallet` (`findByUserIdForUpdate`) để đảm bảo trừ tồn kho và số dư nguyên tử khi nhiều người mua cùng lúc.
- **Vòng đời đơn hàng (`OrderService.updateOrderStatus`):**
  ```mermaid
  stateDiagram-v2
      [*] --> PENDING: Đặt hàng thành công
      PENDING --> CONFIRMED: Seller xác nhận
      CONFIRMED --> SHIPPING: Giao vận chuyển
      SHIPPING --> DELIVERED: Hoàn tất (Cộng doanh thu ròng 85% cho Seller)
      PENDING --> CANCELLED: Hủy (Hoàn stock + Hoàn tiền ví)
      CONFIRMED --> CANCELLED: Hủy (Hoàn stock + Hoàn tiền ví)
      SHIPPING --> CANCELLED: Hủy (Hoàn stock + Hoàn tiền ví)
  ```
  - Chặn chuyển ngược trạng thái khi đơn đã ở `DELIVERED` hoặc `CANCELLED` để ngăn cộng trùng doanh thu.

### 3.3. Đấu giá trực tuyến & Cron tự động (`AuctionService`, `ApiController`)
- **Đặt cọc & Ra giá:** Người mua đặt cọc qua Ví ComicBook (chuyển từ `balance` sang `heldBalance`). Mỗi lượt ra giá khóa phiên bằng `findByIdForUpdate`, kiểm tra bước giá tối thiểu (`bidIncrement`), hỗ trợ `buyNowPrice` và gửi thông báo `AUCTION_OUTBID` cho người dẫn đầu trước đó.
- **Thanh toán sau thắng phiên (`payAuction`):** Khấu trừ tiền cọc (hoàn phần dư nếu cọc lớn hơn giá thắng), tính phí sàn `15%`, cộng doanh thu ròng cho Seller, tăng `soldCount` và trừ `1` cuốn tồn kho.
- **Tác vụ nền (`@Scheduled(fixedRate = 60000, initialDelay = 15000)`):** Tự động kích hoạt phiên `UPCOMING` đến giờ, lock từng phiên `ACTIVE` hết hạn để chốt người thắng & hoàn cọc người thua, và tịch thu cọc về Seller nếu quá hạn `paymentDeadline`.
- **Cập nhật real-time nhẹ:** Đồng hồ đếm ngược JS (`data-countdown-end`) kết hợp polling `GET /api/auctions/{id}/state` mỗi **5 giây** để cập nhật giá hiện tại, người dẫn đầu và 20 lượt bid gần nhất không cần F5.

### 3.4. Ví điện tử 3 tầng số dư (`WalletService`)
- Quản lý 3 trạng thái số dư trên entity `Wallet`:
  - `balance`: Số dư khả dụng dùng để mua hàng hoặc đặt cọc.
  - `heldBalance`: Số dư đang tạm giữ (cọc đấu giá hoặc lệnh rút tiền đang chờ duyệt).
  - `withdrawableBalance`: Doanh thu bán hàng có thể rút về ngân hàng.
- **Chống double-spend khi rút tiền:** Khi tạo yêu cầu `withdraw`, hệ thống trừ đồng thời `balance` và `withdrawableBalance`, chuyển sang `heldBalance`. Nếu Admin duyệt sẽ trừ `heldBalance`; nếu từ chối sẽ hoàn lại đủ cả `balance` và `withdrawableBalance`.

### 3.5. Upload ảnh, Chat 1-1 & Tối ưu UI/UX (`FileStorageService`, `app.js`, `manga-mart.css`)
- **Upload ảnh bìa (`SellerHubController`):** Hỗ trợ upload tệp `JPG`, `JPEG`, `PNG`, `WEBP` (tối đa 5MB) vào `./uploads/comics/` (phục vụ qua `WebMvcConfig` `/uploads/**`) kèm xem trước ảnh tức thì trên form, hoặc nhập URL ảnh.
- **Trải nghiệm không reload:** Thêm vào giỏ hàng qua `POST /api/cart/add` kèm Toast thông báo; polling badge thông báo chưa đọc (`/api/notifications/unread-count`, 20s); gửi/nhận tin nhắn 1-1 qua `/api/chat/{roomId}/messages` (4s).
- **Responsive Design:** Breakpoint đầy đủ (`960px`, `768px`, `480px`), User Dropdown Menu và Mobile Hamburger Drawer.

---

## 4. Tổng hợp Endpoint (MVC & REST API)

| Phân hệ | Controller | Đường dẫn tiêu biểu | Quyền truy cập |
| --- | --- | --- | --- |
| **Xác thực** | `AuthController` | `/auth/login`, `/auth/register`, `/auth/forgot-password` | Public |
| **Kho truyện & Yêu thích** | `CatalogController` | `/`, `/comics`, `/comics/{id}`, `/comics/{id}/save`, `/saved` | Public (`/saved` cần đăng nhập) |
| **Giỏ hàng & Đơn hàng** | `CartOrderController` | `/cart`, `/checkout`, `/orders`, `/orders/{id}` | Đã đăng nhập |
| **Đấu giá** | `AuctionController` | `/auctions`, `/auctions/{id}`, `/auctions/{id}/deposit`, `/bid`, `/buy-now`, `/pay` | Xem Public, thao tác cần đăng nhập |
| **Trao đổi** | `ExchangeController` | `/exchange`, `/exchange/create`, `/exchange/{id}`, `/exchange/requests` | Xem Public, tạo/đề nghị cần đăng nhập |
| **Ví, Chat, Thông báo, Hồ sơ** | `WalletChatProfileController` | `/wallet`, `/chat`, `/chat/{roomId}`, `/notifications`, `/profile`, `/sellers/{uid}` | Đã đăng nhập (`/sellers/{uid}` Public) |
| **Seller Hub** | `SellerHubController` | `/seller`, `/seller/listings`, `/seller/sell-requests/new`, `/seller/orders`, `/seller/auctions` | `SELLER`, `ADMIN` |
| **Admin & Moderator Hub** | `AdminHubController` | `/admin`, `/admin/sell-requests`, `/admin/orders`, `/admin/auctions`, `/admin/moderation`, `/admin/users`, `/admin/catalog` | `MODERATOR`, `ADMIN` (`users/catalog/audit-logs` chỉ `ADMIN`) |
| **REST / AJAX API** | `ApiController` | `POST /api/cart/add`, `GET /api/notifications/unread-count`, `GET /api/auctions/{id}/state`, `GET/POST /api/chat/{roomId}/messages` | `/api/auctions/*` Public, còn lại cần đăng nhập |

---

## 5. Mô hình dữ liệu (JPA Entities)

- **Người dùng & Shop:** `User` (`users`), `PasswordResetToken`, `SellerProfile`, `SellerRegistrationRequest`, `SellerFollow`, `SellerFeedback`
- **Sản phẩm & Danh mục:** `Comic`, `SellRequest`, `SavedComic`, `CatalogOption` (`GENRE`, `CONDITION`, `EDITION`, `MERCHANDISE`)
- **Giao dịch & Ví:** `ComicOrder`, `Wallet`, `WalletRequest`, `WalletTransaction`
- **Đấu giá:** `Auction`, `AuctionConfig`, `AuctionDeposit`, `AuctionBid`, `AuctionRequest`
- **Cộng đồng & Hệ thống:** `ExchangePost`, `ExchangeRequest`, `ChatRoom`, `ChatMessage`, `Notification`, `AdminAuditLog`

---

## 6. Tài khoản Demo, Cài đặt & Kiểm thử

### Tài khoản Demo (tự động khởi tạo bởi `ComzoneDataSeeder`)
| Vai trò | Email | Mật khẩu | Ghi chú |
| --- | --- | --- | --- |
| **Admin** | `admin@comicbook.vn` | `Admin@123` | Toàn quyền hệ thống, cấu hình & Audit Log |
| **Moderator** | `mod@comicbook.vn` | `Mod@1234` | Duyệt tin bán, đấu giá, ví, đánh giá shop |
| **Seller** | `seller@comicbook.vn` | `Seller@123` | Chủ Shop Manga Sài Gòn, có sẵn kho truyện |
| **Customer** | `buyer@comicbook.vn` | `Buyer@123` | Ví có sẵn **5.000.000đ** để test mua & đấu giá |

### Yêu cầu môi trường
- **JDK 21** (`JAVA_HOME`)
- **Apache Maven 3.9+** (`mvn` trong `PATH` hoặc `%USERPROFILE%\.j2ee-tools\` khi chạy `run-j2ee.cmd`)
- *(Tùy chọn)* **MySQL 8** khi chạy với profile `mysql`

### Chạy với H2 Database (Zero-config)
```cmd
.\run-j2ee.cmd
```
Hoặc:
```bash
mvn spring-boot:run
```
- Web App: `http://localhost:8080`
- H2 Console: `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:file:./data/comicbook_db`, User: `sa`, Password để trống)

### Chạy với MySQL 8
1. Khởi tạo schema (tùy chọn) bằng [`src/main/resources/db/mysql_init.sql`](src/main/resources/db/mysql_init.sql).
2. Cấu hình `MYSQL_USER`, `MYSQL_PASSWORD`, `MYSQL_DB` hoặc chỉnh [`src/main/resources/application-mysql.yml`](src/main/resources/application-mysql.yml).
3. Chạy ứng dụng:
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

### Kiểm thử tự động (JUnit 5 + MockMvc)
```bash
mvn test
```
Bộ test tại [`ComicBookApplicationTests.java`](src/test/java/com/comicbook/ComicBookApplicationTests.java) kiểm tra: nạp seed 116 truyện & 20 phiên đấu giá từ `comzone_public_seed.json`, chính sách mật khẩu, render toàn bộ trang Public/Seller/Admin, transaction đặt hàng & đấu giá, giữ tiền rút ví/hủy đơn hoàn tồn kho, phân trang và các endpoint `/api/**`.
