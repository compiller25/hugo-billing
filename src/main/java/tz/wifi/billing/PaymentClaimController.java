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

/**
 * "Umeshalipa lakini hujaunganishwa?": mteja anaandika namba yake ya simu na namba ya muamala.
 * Zikilingana na order iliyolipwa, kifaa anachotumia sasa kinahamishiwa kwenye session yake
 * na gateway inaambiwa tena. Simu na muamala lazima zilingane PAMOJA, ili mtu asiweze
 * kubahatisha namba za watu wengine.
 */
@RestController
public class PaymentClaimController {

    private static final Pattern SIMU = Pattern.compile("^0[67]\\d{8}$");
    private static final Pattern MAC = Pattern.compile("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$");

    private static final int MAX_FAILS = 8;
    private static final long LOCK_SECONDS = 600;

    private final JdbcTemplate jdbc;
    private final RateLimiter limiter;

    public PaymentClaimController(JdbcTemplate jdbc, RateLimiter limiter) {
        this.jdbc = jdbc;
        this.limiter = limiter;
    }

    public record ClaimRequest(String simu, String ref, String mac) {}

    @PostMapping("/api/payments/claim")
    @Transactional
    public ResponseEntity<Map<String, Object>> claim(@RequestBody ClaimRequest req,
                                                     HttpServletRequest http) {
        String key = http.getRemoteAddr() + "|claim";
        if (limiter.blocked(key)) {
            return ResponseEntity.status(429)
                .body(Map.of("kosa", "Majaribio mengi. Subiri dakika chache."));
        }

        String ref = req.ref() == null ? "" : req.ref().trim();
        if (req.simu() == null || !SIMU.matcher(req.simu()).matches()) {
            return kosa("Namba ya simu si sahihi.");
        }
        if (req.mac() == null || !MAC.matcher(req.mac()).matches()) {
            return kosa("Kifaa hakijatambulika.");
        }
        if (ref.isEmpty() || ref.length() > 50) {
            return kosa("Namba ya muamala si sahihi.");
        }

        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT id FROM orders WHERE simu = ? AND upper(selcom_ref) = upper(?) AND hali = 'paid'",
            req.simu(), ref);
        if (rows.isEmpty()) {
            limiter.fail(key, MAX_FAILS, LOCK_SECONDS);
            return kosa("Hakuna malipo yanayolingana.");
        }
        Integer orderId = ((Number) rows.get(0).get("id")).intValue();

        // Hamisha kifaa, na uiambie gateway upya (gateway_until = NULL)
        int n = jdbc.update(
            "UPDATE sessions SET mac = ?, gateway_until = NULL WHERE simu = ? AND ends_at > now()",
            req.mac().toUpperCase(), req.simu());
        if (n == 0) {
            return kosa("Muda wa kifurushi hiki umeisha.");
        }

        jdbc.update(
            "INSERT INTO events (order_id, hatua, matokeo, ujumbe) "
          + "VALUES (?, 'claim_device', 'ok', 'Kifaa kimehamishiwa kwenye session')", orderId);

        limiter.success(key);
        return ResponseEntity.ok(Map.of("hali", "paid"));
    }

    private ResponseEntity<Map<String, Object>> kosa(String ujumbe) {
        return ResponseEntity.badRequest().body(Map.of("kosa", ujumbe));
    }
}
