package tz.wifi.billing;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PortalSettingsController {

    private static final Pattern COLOR = Pattern.compile("^#[0-9A-Fa-f]{6}$");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final List<String> THEMES = List.of("classic", "aurora", "ticket", "vibrant");
    private static final Set<String> VIDEO_HOSTS = Set.of(
            "youtube.com", "www.youtube.com", "m.youtube.com",
            "youtu.be", "www.youtu.be", "youtube-nocookie.com", "www.youtube-nocookie.com");

    private final JdbcTemplate jdbc;

    public PortalSettingsController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record SettingsRequest(
            String businessName,
            String headline,
            String tagline,
            String welcomeMessage,
            String supportPhone,
            String supportEmail,
            String primaryColor,
            String portalTheme,
            String heroImageUrl,
            String instructionVideoTitle,
            String instructionVideoUrl) {}

    public record PromotionRequest(
            Boolean active,
            String title,
            String message,
            String buttonText,
            String imageUrl,
            String linkUrl) {}

    // Public settings displayed on the customer portal. No private data is returned.
    @GetMapping("/api/portal-settings")
    public Map<String, Object> publicSettings() {
        return jdbc.queryForMap(
                "SELECT business_name, headline, tagline, welcome_message, support_phone, "
              + "support_email, primary_color, portal_theme, hero_image_url, "
              + "instruction_video_title, instruction_video_url, promotion_active, "
              + "promotion_title, promotion_message, promotion_button_text, "
              + "promotion_image_url, promotion_link_url "
              + "FROM portal_settings WHERE id = 1");
    }

    @GetMapping("/api/admin/portal-settings")
    public Map<String, Object> adminSettings() {
        return publicSettings();
    }

    @PutMapping("/api/admin/portal-settings")
    public ResponseEntity<?> saveSettings(@RequestBody SettingsRequest req) {
        String businessName = clean(req.businessName());
        String headline = clean(req.headline());
        String tagline = clean(req.tagline());
        String welcome = clean(req.welcomeMessage());
        String phone = clean(req.supportPhone());
        String email = clean(req.supportEmail());
        String color = clean(req.primaryColor());
        String theme = clean(req.portalTheme());
        String heroUrl = clean(req.heroImageUrl());
        String videoTitle = clean(req.instructionVideoTitle());
        String videoUrl = clean(req.instructionVideoUrl());

        if (businessName.isEmpty() || businessName.length() > 80
                || headline.length() > 120 || tagline.length() > 180 || welcome.length() > 300
                || phone.length() > 30 || email.length() > 254 || heroUrl.length() > 500
                || videoTitle.length() > 120 || videoUrl.length() > 1000) {
            return bad("Jina linahitajika. Hakikisha maandishi hayazidi urefu unaoruhusiwa.");
        }
        if (!COLOR.matcher(color).matches()) {
            return bad("Rangi lazima iwe katika muundo wa #RRGGBB.");
        }
        if (!email.isEmpty() && !EMAIL.matcher(email).matches()) {
            return bad("Barua pepe si sahihi.");
        }
        if (!THEMES.contains(theme)) {
            return bad("Chagua theme iliyopo kwenye orodha.");
        }
        if (!heroUrl.isEmpty() && !heroUrl.matches("(?i)^https://[^\\s]+$")) {
            return bad("Picha ya juu lazima iwe na kiungo cha HTTPS.");
        }
        if (!videoUrl.isEmpty() && !validVideoUrl(videoUrl)) {
            return bad("Video lazima iwe kiungo cha YouTube au faili la MP4, WebM au OGG kupitia HTTPS.");
        }

        int updated = jdbc.update(
                "UPDATE portal_settings SET business_name = ?, headline = ?, tagline = ?, "
              + "welcome_message = ?, support_phone = ?, support_email = ?, primary_color = ?, "
              + "portal_theme = ?, hero_image_url = ?, instruction_video_title = ?, "
              + "instruction_video_url = ?, updated_at = now() WHERE id = 1",
                businessName, headline, tagline, welcome, phone, email,
                color.toLowerCase(), theme, heroUrl, videoTitle, videoUrl);
        if (updated == 0) {
            return ResponseEntity.status(503)
                    .body(Map.of("kosa", "Mipangilio ya portal haipo. Tekeleza migration-002 na migration-003."));
        }
        return ResponseEntity.ok(Map.of("imehifadhiwa", true));
    }

    @PutMapping("/api/admin/portal-promotion")
    public ResponseEntity<?> savePromotion(@RequestBody PromotionRequest req) {
        boolean active = Boolean.TRUE.equals(req.active());
        String title = clean(req.title());
        String message = clean(req.message());
        String buttonText = clean(req.buttonText());
        String imageUrl = clean(req.imageUrl());
        String linkUrl = clean(req.linkUrl());

        if (title.length() > 120 || message.length() > 300 || buttonText.length() > 40
                || imageUrl.length() > 1000 || linkUrl.length() > 1000) {
            return bad("Maandishi au viungo vimezidi urefu unaoruhusiwa.");
        }
        if (active && (title.isEmpty() || message.isEmpty())) {
            return bad("Tangazo linaloonekana lazima liwe na kichwa na maelezo.");
        }
        if (!imageUrl.isEmpty() && !validImageUrl(imageUrl)) {
            return bad("Picha iwe kiungo cha HTTPS au picha iliyopakiwa kwenye admin.");
        }
        if (!linkUrl.isEmpty() && !linkUrl.matches("(?i)^https://[^\\s]+$")) {
            return bad("Kiungo cha tangazo lazima kiwe HTTPS.");
        }

        int updated = jdbc.update(
                "UPDATE portal_settings SET promotion_active = ?, promotion_title = ?, "
              + "promotion_message = ?, promotion_button_text = ?, promotion_image_url = ?, "
              + "promotion_link_url = ?, updated_at = now() WHERE id = 1",
                active, title, message, buttonText, imageUrl, linkUrl);
        if (updated == 0) {
            return ResponseEntity.status(503)
                    .body(Map.of("kosa", "Mipangilio ya portal haipo. Tekeleza migrations za portal."));
        }
        return ResponseEntity.ok(Map.of("imehifadhiwa", true));
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean validVideoUrl(String value) {
        if (value.matches("^/media/[A-Za-z0-9-]+\\.(?i:mp4|webm|ogg)$")) {
            return true;
        }
        try {
            URI uri = URI.create(value);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
                return false;
            }
            String host = uri.getHost().toLowerCase();
            if (VIDEO_HOSTS.contains(host)) {
                return true;
            }
            String path = uri.getPath();
            return path != null && path.matches("(?i)^.+\\.(mp4|webm|ogg)$");
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean validImageUrl(String value) {
        if (value.matches("^/media/[A-Za-z0-9-]+\\.(?i:png|jpg|jpeg|webp)$")) {
            return true;
        }
        return value.matches("(?i)^https://[^\\s]+\\.(png|jpe?g|webp)(\\?[^\\s]*)?$");
    }

    private static ResponseEntity<Map<String, String>> bad(String message) {
        return ResponseEntity.badRequest().body(Map.of("kosa", message));
    }
}
