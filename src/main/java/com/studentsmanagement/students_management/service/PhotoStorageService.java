package com.studentsmanagement.students_management.service;

import com.studentsmanagement.students_management.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.*;
import java.util.UUID;

/**
 * Hardened photo storage:
 * - Verifies magic bytes (JPEG, PNG, WebP) instead of trusting client MIME type
 * - Rejects oversized files
 * - Generates random UUID filenames to eliminate path traversal
 * - Stores files outside the web root
 */
@Service
public class PhotoStorageService {

    private final Path rootDir;
    private final long maxPhotoBytes;

    public PhotoStorageService(
            @Value("${app.upload.photo-dir:./uploads/photos}") String photoDir,
            @Value("${app.upload.max-photo-bytes:2097152}") long maxPhotoBytes) {
        this.rootDir = Paths.get(photoDir).toAbsolutePath().normalize();
        this.maxPhotoBytes = maxPhotoBytes;
        try {
            Files.createDirectories(this.rootDir);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not initialize photo upload directory.", ex);
        }
    }

    public String store(MultipartFile file, String previousFilename) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please select an image file.");
        }
        if (file.getSize() > maxPhotoBytes) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "Photo must be 2 MB or smaller.");
        }

        byte[] header = new byte[12];
        try (InputStream in = file.getInputStream()) {
            int read = in.read(header);
            if (read < 12) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid image file.");
            }
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Could not read uploaded file.");
        }

        String ext = detectExtensionByMagicBytes(header);
        if (ext == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only JPEG, PNG, and WebP images are allowed.");
        }

        String filename = UUID.randomUUID().toString().replace("-", "") + ext;
        Path target = rootDir.resolve(filename).normalize();
        if (!target.startsWith(rootDir)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid file path.");
        }

        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not store photo.");
        }

        deleteQuietly(previousFilename);
        return filename;
    }

    public Resource loadAsResource(String filename) {
        if (filename == null || filename.isBlank() || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Photo not found.");
        }
        Path file = rootDir.resolve(filename).normalize();
        if (!file.startsWith(rootDir) || !Files.exists(file)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Photo not found.");
        }
        try {
            return new UrlResource(file.toUri());
        } catch (MalformedURLException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Photo not found.");
        }
    }

    public String contentTypeFor(String filename) {
        if (filename == null) return "application/octet-stream";
        String lower = filename.toLowerCase();
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".webp")) return "image/webp";
        return "application/octet-stream";
    }

    public void deleteQuietly(String filename) {
        if (filename == null || filename.isBlank() || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            return;
        }
        try {
            Files.deleteIfExists(rootDir.resolve(filename).normalize());
        } catch (IOException ignored) {
        }
    }

    private String detectExtensionByMagicBytes(byte[] h) {
        // JPEG: FF D8 FF
        if ((h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) {
            return ".jpg";
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if ((h[0] & 0xFF) == 0x89 && h[1] == 0x50 && h[2] == 0x4E && h[3] == 0x47
                && h[4] == 0x0D && h[5] == 0x0A && h[6] == 0x1A && h[7] == 0x0A) {
            return ".png";
        }
        // WebP: RIFF....WEBP
        if (h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') {
            return ".webp";
        }
        return null;
    }
}
