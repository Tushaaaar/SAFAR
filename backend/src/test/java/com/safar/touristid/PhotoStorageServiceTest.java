package com.safar.touristid;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PhotoStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void storesValidJpegAndPngMagicBytesAndBlocksSpoofedOrTraversalRequests() {
        PhotoStorageService storage = new PhotoStorageService(tempDir.toString());

        byte[] jpegBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 'J', 'F', 'I', 'F'};
        MockMultipartFile validJpeg = new MockMultipartFile("photo", "visitor.jpg", "image/jpeg", jpegBytes);

        String photoUrl = storage.storePhoto(validJpeg);
        assertThat(photoUrl).startsWith("/api/files/photos/").endsWith(".jpg");

        String storedName = photoUrl.substring("/api/files/photos/".length());
        PhotoStorageService.StoredPhoto loaded = storage.loadPhoto(storedName);
        assertThat(loaded.contentType()).isEqualTo("image/jpeg");
        assertThat(loaded.bytes()).isEqualTo(jpegBytes);

        MockMultipartFile spoofedScript = new MockMultipartFile(
                "photo", "evil.jpg", "image/jpeg", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8)
        );
        assertThatThrownBy(() -> storage.storePhoto(spoofedScript))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("JPEG or PNG");

        byte[] oversized = new byte[2 * 1024 * 1024 + 1];
        oversized[0] = (byte) 0xFF;
        oversized[1] = (byte) 0xD8;
        oversized[2] = (byte) 0xFF;
        MockMultipartFile tooBig = new MockMultipartFile("photo", "huge.jpg", "image/jpeg", oversized);
        assertThatThrownBy(() -> storage.storePhoto(tooBig))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("2MB");

        assertThatThrownBy(() -> storage.loadPhoto("../application.yml"))
                .isInstanceOf(ResponseStatusException.class);
    }
}
