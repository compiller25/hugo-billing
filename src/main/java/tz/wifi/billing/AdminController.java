package tz.wifi.billing;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// Kila anwani ya /api/admin/** iko nyuma ya geti (AdminGate + WebConfig).
@RestController
public class AdminController {

    // Hakuna 0/O wala 1/I, ili code ziwe rahisi kusoma na kuandika
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RNG = new SecureRandom();
    private static final Pattern SIMU = Pattern.compile("^0[67]\\d{8}$");

    private final JdbcTemplate jdbc;

    public AdminController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/admin/orders")
    public List<Map<String, Object>> orders() {
        return jdbc.queryForList(
            "SELECT o.id, o.simu, p.jina AS kifurushi, o.bei, o.njia, o.hali, o.created_at "
          + "FROM orders o JOIN packages p ON p.id = o.package_id "
          + "ORDER BY o.id DESC LIMIT 50");
    }

    @GetMapping("/api/admin/vouchers")
    public List<Map<String, Object>> vouchers() {
        return jdbc.queryForList(
            "SELECT v.code, p.jina AS kifurushi, v.hali, v.created_at, v.used_at "
          + "FROM vouchers v JOIN packages p ON p.id = v.package_id "
          + "ORDER BY v.id DESC LIMIT 100");
    }

    // Ondoa rekodi za vocha zilizotumika pekee; oda na matukio ya malipo hubaki.
    @DeleteMapping("/api/admin/vouchers/used")
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteUsedVouchers() {
        int deleted = jdbc.update("DELETE FROM vouchers WHERE hali = 'used'");
        return ResponseEntity.ok(Map.of("deleted", deleted));
    }

    // Nani ana internet hadi lini, na je gateway imeshaambiwa
    @GetMapping("/api/admin/sessions")
    public List<Map<String, Object>> sessions() {
        return jdbc.queryForList(
            "SELECT simu, mac, kasi_mbps, starts_at, ends_at, gateway_until "
          + "FROM sessions ORDER BY ends_at DESC LIMIT 100");
    }

    @GetMapping("/api/admin/outages")
    public List<Map<String, Object>> outages() {
        return jdbc.queryForList(
            "SELECT starts_at, ends_at, note, applied FROM outages ORDER BY id DESC LIMIT 50");
    }

    // "Nimelipa lakini sipati internet": hadithi ya malipo ya namba ya simu
    @GetMapping("/api/admin/events")
    public ResponseEntity<?> events(@RequestParam("simu") String simu) {
        if (simu == null || !SIMU.matcher(simu.trim()).matches()) {
            return ResponseEntity.badRequest().body(Map.of("kosa", "Namba ya simu si sahihi."));
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT e.created_at, e.order_id, e.hatua, e.matokeo, e.ujumbe "
          + "FROM events e JOIN orders o ON o.id = e.order_id "
          + "WHERE o.simu = ? ORDER BY e.id DESC LIMIT 100",
            simu.trim());
        return ResponseEntity.ok(rows);
    }

    public record VoucherBatch(Integer packageId, Integer count) {}

    // Tengeneza vocha nyingi kwa mkupuo (zote au hakuna)
    @PostMapping("/api/admin/vouchers")
    @Transactional
    public ResponseEntity<Map<String, Object>> makeVouchers(@RequestBody VoucherBatch req) {
        if (req.packageId() == null || req.count() == null
                || req.count() < 1 || req.count() > 200) {
            return ResponseEntity.badRequest()
                .body(Map.of("kosa", "Chagua kifurushi na idadi kati ya 1 na 200."));
        }
        List<Map<String, Object>> packages = jdbc.queryForList(
            "SELECT id, bei, duration_minutes FROM packages "
          + "WHERE id = ? AND active = TRUE AND bei > 0", req.packageId());
        if (packages.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("kosa", "Vocha zinahitaji kifurushi chenye bei."));
        }
        Map<String, Object> selectedPackage = packages.get(0);

        List<String> codes = new ArrayList<>();
        while (codes.size() < req.count()) {
            String c = randomCode(10);
            int n = jdbc.update(
                "INSERT INTO vouchers (code, package_id, bei, duration_minutes) "
              + "VALUES (?, ?, ?, ?) ON CONFLICT (code) DO NOTHING",
                c, req.packageId(), selectedPackage.get("bei"), selectedPackage.get("duration_minutes"));
            if (n == 1) {
                codes.add(c);
            }
        }
        return ResponseEntity.ok(Map.of("codes", codes));
    }

    private static String randomCode(int length) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(RNG.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
