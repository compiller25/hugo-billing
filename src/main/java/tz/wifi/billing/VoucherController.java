package tz.wifi.billing;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class VoucherController {

    private static final Pattern SIMU = Pattern.compile("^0[67]\\d{8}$");
    private static final Pattern MAC = Pattern.compile("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$");
    private static final Pattern CODE = Pattern.compile("^[A-Z0-9]{6,12}$");

    private static final int MAX_FAILS = 8;
    private static final long LOCK_SECONDS = 600;

    private final JdbcTemplate jdbc;
    private final PaymentService payments;
    private final RateLimiter limiter;

    public VoucherController(JdbcTemplate jdbc, PaymentService payments, RateLimiter limiter) {
        this.jdbc = jdbc;
        this.payments = payments;
        this.limiter = limiter;
    }

    public record RedeemRequest(String code, String simu, String mac) {}

    @PostMapping("/api/vouchers/redeem")
    @Transactional
    public ResponseEntity<Map<String, Object>> redeem(@RequestBody RedeemRequest req,
                                                      HttpServletRequest http) {
        String key = http.getRemoteAddr() + "|vocha";
        if (limiter.blocked(key)) {
            return ResponseEntity.status(429)
                .body(Map.of("kosa", "Majaribio mengi. Subiri dakika chache."));
        }

        // Clean the code: remove spaces and dashes, make it uppercase
        String code = req.code() == null ? "" : req.code().replaceAll("[\\s-]", "").toUpperCase();

        if (!CODE.matcher(code).matches()) {
            limiter.fail(key, MAX_FAILS, LOCK_SECONDS);
            return kosa("Vocha si sahihi au imeshatumika.");
        }
        if (req.simu() == null || !SIMU.matcher(req.simu()).matches()) {
            return kosa("Namba ya simu si sahihi.");
        }
        if (req.mac() == null || !MAC.matcher(req.mac()).matches()) {
            return kosa("Kifaa hakijatambulika.");
        }

        // FOR UPDATE locks this voucher row until the transaction ends
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT v.id AS voucher_id, p.id AS package_id, v.bei, v.duration_minutes "
          + "FROM vouchers v JOIN packages p ON p.id = v.package_id "
          + "WHERE v.code = ? AND v.hali = 'unused' "
          + "FOR UPDATE OF v", code);

        if (rows.isEmpty()) {
            limiter.fail(key, MAX_FAILS, LOCK_SECONDS);
            return kosa("Vocha si sahihi au imeshatumika.");
        }
        Map<String, Object> v = rows.get(0);

        Integer orderId = jdbc.queryForObject(
            "INSERT INTO orders (package_id, simu, mac, bei, duration_minutes, njia) "
          + "VALUES (?, ?, ?, ?, ?, 'vocha') RETURNING id",
            Integer.class,
            v.get("package_id"), req.simu(), req.mac().toUpperCase(), v.get("bei"), v.get("duration_minutes"));

        jdbc.update(
            "UPDATE vouchers SET hali = 'used', used_at = now(), used_by_order_id = ? WHERE id = ?",
            orderId, v.get("voucher_id"));

        jdbc.update(
            "INSERT INTO events (order_id, hatua, matokeo, ujumbe) "
          + "VALUES (?, 'voucher_redeemed', 'ok', 'Vocha imetumika')", orderId);

        // Creates or extends the session (no Selcom reference for vouchers)
        payments.markPaid(orderId, null);

        limiter.success(key);
        return ResponseEntity.ok(Map.of("orderId", orderId, "hali", "paid"));
    }

    private ResponseEntity<Map<String, Object>> kosa(String ujumbe) {
        return ResponseEntity.badRequest().body(Map.of("kosa", ujumbe));
    }
}
