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
public class AdminPaymentReportController {
    private static final ZoneId TANZANIA = ZoneId.of("Africa/Dar_es_Salaam");
    private final JdbcTemplate jdbc;

    public AdminPaymentReportController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/admin/payment-report")
    public ResponseEntity<?> report(@RequestParam("from") String from, @RequestParam("to") String to) {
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
        String period = " FROM orders o WHERE o.njia = 'selcom' "
            + "AND COALESCE(o.paid_at, o.created_at) >= ? AND COALESCE(o.paid_at, o.created_at) < ? ";
        Map<String, Object> totals = jdbc.queryForMap(
            "SELECT count(*) FILTER (WHERE hali = 'paid' AND COALESCE(selcom_ref, '') NOT LIKE 'SIM-%') AS paid, "
          + "COALESCE(sum(bei) FILTER (WHERE hali = 'paid' AND COALESCE(selcom_ref, '') NOT LIKE 'SIM-%'), 0) AS amount, "
          + "count(*) FILTER (WHERE hali = 'pending') AS pending, "
          + "count(*) FILTER (WHERE hali = 'failed') AS failed, "
          + "count(*) FILTER (WHERE hali = 'expired') AS expired, "
          + "count(*) FILTER (WHERE hali = 'paid' AND selcom_ref LIKE 'SIM-%') AS simulated" + period, start, end);
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT o.id, o.simu, o.bei, o.hali, COALESCE(o.paid_at, o.created_at) AS report_at, "
          + "COALESCE(o.selcom_ref LIKE 'SIM-%', false) AS simulated" + period
          + "ORDER BY COALESCE(o.paid_at, o.created_at) DESC, o.id DESC LIMIT 100", start, end);
        return ResponseEntity.ok(Map.of("totals", totals, "rows", rows));
    }
}
