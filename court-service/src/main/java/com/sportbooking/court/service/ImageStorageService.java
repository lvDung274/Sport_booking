package com.sportbooking.court.service;

import com.sportbooking.court.exception.ApiException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** Stores court images on disk. The file type is decided by its content, not by its name. */
@Service
public class ImageStorageService {

    public static final String PUBLIC_PREFIX = "/uploads/courts/";

    private static final Logger log = LoggerFactory.getLogger(ImageStorageService.class);
    private static final Set<String> MIME_TYPES = Set.of("image/jpeg", "image/jpg", "image/pjpeg", "image/png",
            "image/webp", "image/gif", "application/octet-stream");
    private static final Set<String> EXTENSIONS = Set.of(".jpg", ".jpeg", ".jfif", ".pjpeg", ".pjp", ".png",
            ".webp", ".gif", "");

    private final Path directory;

    public ImageStorageService(@Value("${app.upload-dir}") String directory) throws IOException {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        Files.createDirectories(this.directory);
    }

    /** Saves the file and returns its public URL. */
    public String store(MultipartFile file) {
        if (!MIME_TYPES.contains(String.valueOf(file.getContentType())) && !EXTENSIONS.contains(extensionOf(file))) {
            throw ApiException.badRequest("Chỉ cho phép upload ảnh JPG, JPEG, JFIF, PNG, WebP hoặc GIF");
        }
        try {
            String extension = detectExtension(file);
            if (extension == null) {
                throw ApiException.badRequest("File tải lên không phải ảnh hợp lệ");
            }
            String name = System.currentTimeMillis() + "-" + UUID.randomUUID() + extension;
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, directory.resolve(name));
            }
            return PUBLIC_PREFIX + name;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** Deletes a previously stored image. Other URLs are ignored. */
    public void delete(String url) {
        if (url == null || !url.startsWith(PUBLIC_PREFIX)) {
            return;
        }
        Path target = directory.resolve(url.substring(url.lastIndexOf('/') + 1)).normalize();
        if (!target.startsWith(directory) || target.equals(directory)) {
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            log.warn("Cannot delete court image {}: {}", target, ex.getMessage());
        }
    }

    private static String extensionOf(MultipartFile file) {
        String name = String.valueOf(file.getOriginalFilename());
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot).toLowerCase(Locale.ROOT);
    }

    private static String detectExtension(MultipartFile file) throws IOException {
        byte[] head;
        try (InputStream in = file.getInputStream()) {
            head = in.readNBytes(12);
        }
        if (matches(head, 0, 0xFF, 0xD8, 0xFF)) {
            return ".jpg";
        }
        if (matches(head, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return ".png";
        }
        if (matches(head, 0, 'R', 'I', 'F', 'F') && matches(head, 8, 'W', 'E', 'B', 'P')) {
            return ".webp";
        }
        if (matches(head, 0, 'G', 'I', 'F', '8', '7', 'a') || matches(head, 0, 'G', 'I', 'F', '8', '9', 'a')) {
            return ".gif";
        }
        return null;
    }

    private static boolean matches(byte[] data, int offset, int... signature) {
        if (data.length < offset + signature.length) {
            return false;
        }
        byte[] expected = new byte[signature.length];
        for (int i = 0; i < signature.length; i++) {
            expected[i] = (byte) signature[i];
        }
        return Arrays.equals(data, offset, offset + signature.length, expected, 0, signature.length);
    }
}
