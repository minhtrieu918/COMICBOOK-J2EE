package com.comicbook.service;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private final Path comicsUploadRoot = Paths.get("uploads", "comics").toAbsolutePath().normalize();

    public String storeComicImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("Kích thước ảnh tối đa là 5MB.");
        }
        String original = file.getOriginalFilename();
        String ext = extractExtension(original);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("Chỉ hỗ trợ định dạng ảnh JPG, JPEG, PNG hoặc WEBP.");
        }
        try {
            Files.createDirectories(comicsUploadRoot);
            String filename = UUID.randomUUID().toString().replace("-", "") + "." + ext;
            Path target = comicsUploadRoot.resolve(filename).normalize();
            if (!target.startsWith(comicsUploadRoot)) {
                throw new IllegalArgumentException("Tên tệp không hợp lệ.");
            }
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return "/uploads/comics/" + filename;
        } catch (IOException e) {
            throw new IllegalStateException("Không thể lưu tệp ảnh tải lên: " + e.getMessage(), e);
        }
    }

    private String extractExtension(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) return "";
        return filename.substring(dot + 1).trim().toLowerCase();
    }
}
