package tz.wifi.billing;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AdminPackageAnalyticsController {
    private static final ZoneId TANZANIA = ZoneId.of("Africa/Dar_es_Salaam");
    private final JdbcTemplate jdbc;

    public AdminPackageAnalyticsController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/admin/package-analytics")
    public ResponseEntity<?> analytics(@RequestParam("from") String from, @RequestParam("to") String to) {
        LocalDate first;
        LocalDate last;
        try {
            first = LocalDate.parse(from);
            last = LocalDate.parse(to);
            if (last.isBefore(first) || first.getYear() < 1 || last.getYear() > 9999) {
                return ResponseEntity.badRequest().body(Map.of("kosa", "Chagua kipindi sahihi."));
            }
        } catch (DateTimeParseException e) {
            return ResponseEntity.badRequest().body(Map.of("kosa", "Tarehe si sahihi."));
        }
        var start = java.sql.Timestamp.from(first.atStartOfDay(TANZANIA).toInstant());
        var end = java.sql.Timestamp.from(last.plusDays(1).atStartOfDay(TANZANIA).toInstant());
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT p.id, p.jina, "
          + "count(o.id) FILTER (WHERE o.njia = 'selcom' AND COALESCE(o.selcom_ref, '') NOT LIKE 'SIM-%') AS sales, "
          + "COALESCE(sum(o.bei) FILTER (WHERE o.njia = 'selcom' AND COALESCE(o.selcom_ref, '') NOT LIKE 'SIM-%'), 0) AS revenue, "
          + "count(o.id) FILTER (WHERE o.njia = 'vocha') AS voucher_uses, "
          + "count(o.id) FILTER (WHERE o.njia = 'bure') AS trials "
          + "FROM packages p LEFT JOIN orders o ON o.package_id = p.id AND o.hali = 'paid' "
          + "AND o.paid_at >= ? AND o.paid_at < ? GROUP BY p.id, p.jina ORDER BY p.id", start, end);
        return ResponseEntity.ok(rows);
    }
}
