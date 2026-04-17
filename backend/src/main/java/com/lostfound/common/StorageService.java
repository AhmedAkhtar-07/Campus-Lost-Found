package com.lostfound.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

@Service
public class StorageService {

    private static final Logger log = LoggerFactory.getLogger(StorageService.class);

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
        "image/jpeg", "image/png", "image/webp"
    );
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");

    private final Path storageRoot;

    public StorageService(@Value("${app.storage.root}") String storageRoot) {
        this.storageRoot = Paths.get(storageRoot).toAbsolutePath().normalize();
    }

    @PostConstruct
    void ensureRoot() throws IOException {
        Files.createDirectories(storageRoot);
        log.info("Storage root: {}", storageRoot);
    }

    public Path getAbsoluteRoot() {
        return storageRoot;
    }

    /** Save a single image under reports/{reportId}/{uuid}.{ext} and return the generated filename. */
    public String saveReportPhoto(Long reportId, MultipartFile file) {
        validateImage(file);
        String ext = extensionOf(file.getOriginalFilename());
        String filename = UUID.randomUUID() + "." + ext;
        try {
            Path dir = storageRoot.resolve("reports").resolve(String.valueOf(reportId));
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store file: " + e.getMessage());
        }
        return filename;
    }

    public void deleteReportPhoto(Long reportId, String filename) {
        Path file = storageRoot.resolve("reports").resolve(String.valueOf(reportId)).resolve(safeFilename(filename));
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Could not delete {}: {}", file, e.getMessage());
        }
    }

    public String saveBarterListingPhoto(Long listingId, MultipartFile file) {
        return saveImageUnder("barter-listings", listingId, file);
    }

    public void deleteBarterListingPhoto(Long listingId, String filename) {
        deleteImageUnder("barter-listings", listingId, filename);
    }

    public String saveBarterOfferPhoto(Long offerId, MultipartFile file) {
        return saveImageUnder("barter-offers", offerId, file);
    }

    public void deleteBarterOfferPhoto(Long offerId, String filename) {
        deleteImageUnder("barter-offers", offerId, filename);
    }

    private String saveImageUnder(String folder, Long id, MultipartFile file) {
        validateImage(file);
        String ext = extensionOf(file.getOriginalFilename());
        String filename = UUID.randomUUID() + "." + ext;
        try {
            Path dir = storageRoot.resolve(folder).resolve(String.valueOf(id));
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store file: " + e.getMessage());
        }
        return filename;
    }

    private void deleteImageUnder(String folder, Long id, String filename) {
        Path file = storageRoot.resolve(folder).resolve(String.valueOf(id)).resolve(safeFilename(filename));
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Could not delete {}: {}", file, e.getMessage());
        }
    }

    private void validateImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded file is empty.");
        }
        String ct = file.getContentType();
        if (ct == null || !ALLOWED_CONTENT_TYPES.contains(ct.toLowerCase())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "Only JPG, PNG and WEBP images are allowed.");
        }
        String ext = extensionOf(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "File extension must be one of: jpg, jpeg, png, webp.");
        }
    }

    private String extensionOf(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) return "";
        return filename.substring(dot + 1).toLowerCase();
    }

    /** Strip any path traversal attempts — only accept a bare filename. */
    private String safeFilename(String filename) {
        if (filename == null) return "";
        String base = Paths.get(filename).getFileName().toString();
        if (base.contains("..") || base.contains("/") || base.contains("\\")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid filename.");
        }
        return base;
    }
}
