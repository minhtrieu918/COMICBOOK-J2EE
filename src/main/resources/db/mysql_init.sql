-- =====================================================================
-- ComicBook J2EE - MySQL 8 Database Initialization Script
-- Chạy script này trong MySQL Workbench / phpMyAdmin (hoặc dùng
-- createDatabaseIfNotExist=true trong application-mysql.yml).
-- Khi khởi động Spring Boot với profile "mysql", Hibernate JPA sẽ tự động
-- tạo đầy đủ 23 bảng và ComzoneDataSeeder sẽ tự động nạp 116 truyện tranh,
-- 20 phiên đấu giá, danh mục và 4 tài khoản demo.
-- =====================================================================

CREATE DATABASE IF NOT EXISTS comicbook_j2ee
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE comicbook_j2ee;
