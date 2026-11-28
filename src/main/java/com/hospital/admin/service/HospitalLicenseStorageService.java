package com.hospital.admin.service;

import com.hospital.admin.exception.InvalidFileException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Service responsible for persisting uploaded hospital license documents.
 *
 * <p>It validates size, content type and prevents path-traversal attacks. Files are stored
 * under a configurable base directory (default: {@code uploads/hospital-licenses}) using a
 * generated UUID filename with the original file extension.</p>
 */
@Service
@Slf4j
public class HospitalLicenseStorageService {

    private static final long MAX_FILE_SIZE = 10L * 1024L * 1024L; // 10 MB
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/jpeg",
            "image/png"
    );
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "jpg", "jpeg", "png");

    private final Path baseDir;

    public HospitalLicenseStorageService(@Value("${hospital.license.upload-dir:uploads/hospital-licenses}") String uploadDir) {
        this.baseDir = Path.of(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.baseDir);
        } catch (IOException e) {
            throw new InvalidFileException("Could not create upload directory: " + baseDir);
        }
    }

    /**
     * Stores the provided {@link MultipartFile} after validation.
     *
     * @param file the uploaded file
     * @return the absolute path to the stored document
     */
    public String storeLicense(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("License file is empty");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new InvalidFileException("License file exceeds maximum allowed size of 10 MB");
        }
        String contentType = Objects.requireNonNullElse(file.getContentType(), "");
        if (!ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new InvalidFileException("Unsupported license file type: " + contentType);
        }
        String originalFilename = Objects.requireNonNull(file.getOriginalFilename());
        String extension = extractExtension(originalFilename).toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new InvalidFileException("Unsupported file extension: " + extension);
        }
        String filename = UUID.randomUUID() + "." + extension;
        Path targetLocation = this.baseDir.resolve(filename).normalize();
        if (!targetLocation.startsWith(this.baseDir)) {
            throw new InvalidFileException("Invalid file path after resolution");
        }
        try {
            Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new InvalidFileException("Failed to store license file: " + ex.getMessage());
        }
        return targetLocation.toString();
    }

    /**
     * Deletes a previously stored license document. Used to clean up when registration fails.
     *
     * @param storedPath the absolute path returned by {@link #storeLicense}
     */
    public void deleteLicense(String storedPath) {
        if (storedPath == null || storedPath.isBlank()) {
            return;
        }
        Path path = Path.of(storedPath).toAbsolutePath().normalize();
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("Failed to delete orphan license file {}: {}", storedPath, e.getMessage());
        }
    }

    private String extractExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        if (lastDot == -1 || lastDot == filename.length() - 1) {
            return "";
        }
        return filename.substring(lastDot + 1);
    }
}
