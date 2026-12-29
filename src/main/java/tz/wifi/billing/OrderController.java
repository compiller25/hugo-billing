package tz.wifi.billing;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OrderController {

    private static final Pattern SIMU = Pattern.compile("^0[67]\\d{8}$");
    private static final Pattern MAC = Pattern.compile("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$");

    private final JdbcTemplate jdbc;
    private final PaymentService payments;

    public OrderController(JdbcTemplate jdbc, PaymentService payments) {
        this.jdbc = jdbc;
        this.payments = payments;
    }

    // Data the browser is allowed to send. No price here, on purpose.
    public record OrderRequest(Integer packageId, String simu, String mac) {
    }

    @PostMapping("/api/orders")
    @Transactional
    public ResponseEntity<Map<String, Object>> createOrder(@RequestBody OrderRequest req) {

        if (req.packageId() == null) {
            return kosa("Chagua kifurushi kwanza.");
        }
        if (req.simu() == null || !SIMU.matcher(req.simu()).matches()) {
            return kosa("Namba ya simu si sahihi.");
        }
        if (req.mac() == null || !MAC.matcher(req.mac()).matches()) {
            return kosa("Kifaa hakijatambulika.");
        }

        // The SERVER reads the real price and duration from the database
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, bei, duration_minutes FROM packages WHERE id = ? AND active = TRUE",
                req.packageId());
        if (rows.isEmpty()) {
            return kosa("Kifurushi hakipatikani.");
        }
        Map<String, Object> p = rows.get(0);
        String mac = req.mac().toUpperCase();
        int price = ((Number) p.get("bei")).intValue();
        boolean freeTrial = price == 0;

        if (freeTrial) {
            // Lock both identifiers in a fixed order so concurrent claims cannot bypass the limit.
            jdbc.query("SELECT pg_advisory_xact_lock(1, hashtext(?))",
                    ps -> ps.setString(1, req.simu()), rs -> null);
            jdbc.query("SELECT pg_advisory_xact_lock(2, hashtext(?))",
                    ps -> ps.setString(1, mac), rs -> null);
            Integer used = jdbc.queryForObject(
                    "SELECT count(*) FROM orders WHERE njia = 'bure' AND hali = 'paid' "
                  + "AND (upper(mac) = ? OR simu = ?)",
                    Integer.class, mac, req.simu());
            if (used != null && used > 0) {
                return kosa("Kifurushi cha bure tayari kimetumika kwa kifaa au namba hii.");
            }
        }

        Integer orderId = jdbc.queryForObject(
                "INSERT INTO orders (package_id, simu, mac, bei, duration_minutes, njia) "
                        + "VALUES (?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class,
                p.get("id"), req.simu(), mac, p.get("bei"), p.get("duration_minutes"),
                freeTrial ? "bure" : "selcom");

        jdbc.update(
                "INSERT INTO events (order_id, hatua, matokeo, ujumbe) "
                        + "VALUES (?, 'order_created', 'ok', 'Agizo limeundwa')",
                orderId);

        if (freeTrial) {
            payments.markPaid(orderId, null);
            return ResponseEntity.ok(Map.of("orderId", orderId, "hali", "paid"));
        }

        return ResponseEntity.ok(Map.of("orderId", orderId, "hali", "pending"));
    }

    @GetMapping("/api/orders/{id}")
    public ResponseEntity<Map<String, Object>> orderStatus(@PathVariable int id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT hali FROM orders WHERE id = ?", id);
        if (rows.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("kosa", "Agizo halipatikani."));
        }
        return ResponseEntity.ok(Map.of("hali", rows.get(0).get("hali")));
    }

    private ResponseEntity<Map<String, Object>> kosa(String ujumbe) {
        return ResponseEntity.badRequest().body(Map.of("kosa", ujumbe));
    }
}
