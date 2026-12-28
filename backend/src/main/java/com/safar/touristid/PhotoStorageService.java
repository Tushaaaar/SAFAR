package com.safar.touristid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class PhotoStorageService {

    public static final long MAX_PHOTO_BYTES = 2L * 1024L * 1024L;
    private static final Pattern SAFE_NAME = Pattern.compile("^[a-zA-Z0-9._-]+\\.(jpg|jpeg|png)$");

    public record StoredPhoto(String fileName, String contentType, byte[] bytes) {
    }

    private final Path uploadsRoot;

    public PhotoStorageService(@Value("${safar.uploads.dir:./uploads}") String uploadsDir) {
        this.uploadsRoot = Paths.get(uploadsDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.uploadsRoot);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to initialize uploads directory: " + this.uploadsRoot, ex);
        }
    }

    public String storePhoto(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Photo file must not be empty");
        }
        if (file.getSize() > MAX_PHOTO_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Photo exceeds maximum allowed size of 2MB");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unable to read uploaded photo");
        }
        if (bytes.length > MAX_PHOTO_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Photo exceeds maximum allowed size of 2MB");
        }

        String ext = detectMagicExtension(bytes);
        String fileName = UUID.randomUUID() + ext;
        Path dest = uploadsRoot.resolve(fileName).normalize();
        if (!dest.startsWith(uploadsRoot)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid upload path");
        }
        try {
            Files.write(dest, bytes);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to persist uploaded photo");
        }
        return "/api/files/photos/" + fileName;
    }

    public StoredPhoto loadPhoto(String fileName) {
        if (fileName == null || !SAFE_NAME.matcher(fileName).matches() || fileName.contains("..")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid photo filename");
        }
        Path target = uploadsRoot.resolve(fileName).normalize();
        if (!target.startsWith(uploadsRoot) || !Files.isRegularFile(target)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Photo not found");
        }
        try {
            byte[] bytes = Files.readAllBytes(target);
            String ext = detectMagicExtension(bytes);
            String contentType = ".png".equals(ext) ? "image/png" : "image/jpeg";
            return new StoredPhoto(fileName, contentType, bytes);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read photo");
        }
    }

    private static String detectMagicExtension(byte[] bytes) {
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return ".jpg";
        }
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A) {
            return ".png";
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only genuine JPEG or PNG images are permitted");
    }
}
