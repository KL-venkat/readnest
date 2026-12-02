package com.readnest.book.service;

import com.readnest.common.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.UUID;

@Service
@Profile("dev")
public class CoverImageStorageService {
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private final Path uploadDirectory;
    private final String publicBaseUrl;

    public CoverImageStorageService(
            @Value("${readnest.upload-dir:uploads}") String uploadDirectory,
            @Value("${readnest.upload-public-base-url:http://localhost:8080/uploads}") String publicBaseUrl
    ) {
        this.uploadDirectory = Path.of(uploadDirectory).toAbsolutePath().normalize();
        this.publicBaseUrl = publicBaseUrl.replaceAll("/+$", "");
    }

    public String store(MultipartFile file) {
        if (file.isEmpty()) {
            throw invalidUpload();
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new ApiException("ADMIN_UPLOAD_TOO_LARGE", "admin.upload.too_large", HttpStatus.BAD_REQUEST);
        }

        String extension = switch (String.valueOf(file.getContentType()).toLowerCase(Locale.ROOT)) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> throw invalidUpload();
        };
        String fileName = UUID.randomUUID() + extension;
        Path target = uploadDirectory.resolve(fileName).normalize();
        if (!target.startsWith(uploadDirectory)) {
            throw invalidUpload();
        }
        try {
            Files.createDirectories(uploadDirectory);
            try (var input = file.getInputStream()) {
                Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            throw new ApiException("ADMIN_UPLOAD_FAILED", "admin.upload.failed", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return publicBaseUrl + "/" + fileName;
    }

    public Path findImage(String fileName) {
        if (fileName == null || !fileName.matches("[0-9a-fA-F-]{36}\\.(jpg|png|webp)")) {
            throw new ApiException("ADMIN_UPLOAD_NOT_FOUND", "error.not_found", HttpStatus.NOT_FOUND);
        }
        Path image = uploadDirectory.resolve(fileName).normalize();
        if (!image.startsWith(uploadDirectory) || !Files.isRegularFile(image)) {
            throw new ApiException("ADMIN_UPLOAD_NOT_FOUND", "error.not_found", HttpStatus.NOT_FOUND);
        }
        return image;
    }

    private ApiException invalidUpload() {
        return new ApiException("ADMIN_UPLOAD_INVALID", "admin.upload.invalid", HttpStatus.BAD_REQUEST);
    }
}
