package tz.wifi.billing;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class PortalPromotionImageController {

    private static final long MAX_BYTES = 10L * 1024 * 1024;

    private final JdbcTemplate jdbc;
    private final Path mediaDirectory;

    public PortalPromotionImageController(
            JdbcTemplate jdbc,
            @Value("${app.media-dir:uploads}") String mediaDir) {
        this.jdbc = jdbc;
        this.mediaDirectory = Path.of(mediaDir).toAbsolutePath().normalize();
    }

    @PostMapping("/api/admin/portal-promotion-image")
    public ResponseEntity<Map<String, Object>> upload(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return bad("Chagua picha kwanza.");
        }
        if (file.getSize() > MAX_BYTES) {
            return bad("Picha imezidi ukubwa wa juu wa 10 MB.");
        }

        String originalName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int dot = originalName.lastIndexOf('.');
        String extension = dot < 0 ? "" : originalName.substring(dot).toLowerCase(Locale.ROOT);
        if (!extension.matches("\\.(png|jpe?g|webp)")) {
            return bad("Tumia picha ya PNG, JPG au WebP.");
        }
        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank()
                && !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            return bad("Faili lililochaguliwa halijatambuliwa kama picha.");
        }

        String fileName = UUID.randomUUID() + extension;
        Path destination = mediaDirectory.resolve(fileName).normalize();
        if (!destination.startsWith(mediaDirectory)) {
            return bad("Jina la faili si sahihi.");
        }

        try {
            Files.createDirectories(mediaDirectory);
            try (var input = file.getInputStream()) {
                Files.copy(input, destination, StandardCopyOption.REPLACE_EXISTING);
            }
            String url = "/media/" + fileName;
            int updated = jdbc.update(
                    "UPDATE portal_settings SET promotion_image_url = ?, updated_at = now() WHERE id = 1",
                    url);
            if (updated == 0) {
                Files.deleteIfExists(destination);
                return ResponseEntity.status(503)
                        .body(Map.of("kosa", "Mipangilio ya portal haipo. Tekeleza migrations za portal."));
            }
            return ResponseEntity.ok(Map.of("url", url));
        } catch (IOException e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("kosa", "Picha haikuweza kuhifadhiwa kwenye server."));
        }
    }

    private static ResponseEntity<Map<String, Object>> bad(String message) {
        return ResponseEntity.badRequest().body(Map.of("kosa", message));
    }
}
