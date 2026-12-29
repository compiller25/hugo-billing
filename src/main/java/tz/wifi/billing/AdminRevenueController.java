package tz.wifi.billing;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AdminRevenueController {
    private final JdbcTemplate jdbc;

    public AdminRevenueController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/admin/revenue")
    public List<Map<String, Object>> revenue() {
        return jdbc.queryForList(
            "WITH local_time AS (SELECT now() AT TIME ZONE 'Africa/Dar_es_Salaam' AS t), "
          + "periods AS ("
          + " SELECT 'today' AS period, date_trunc('day', t) AS start FROM local_time UNION ALL "
          + " SELECT 'week', date_trunc('week', t) FROM local_time UNION ALL "
          + " SELECT 'month', date_trunc('month', t) FROM local_time) "
          + "SELECT p.period, "
          + "COALESCE(sum(o.bei) FILTER (WHERE o.njia = 'selcom' AND COALESCE(o.selcom_ref, '') NOT LIKE 'SIM-%'), 0) AS revenue, "
          + "count(o.id) FILTER (WHERE o.njia = 'selcom' AND COALESCE(o.selcom_ref, '') NOT LIKE 'SIM-%') AS payments, "
          + "COALESCE(sum(o.bei) FILTER (WHERE o.njia = 'selcom' AND o.selcom_ref LIKE 'SIM-%'), 0) AS simulated, "
          + "count(o.id) FILTER (WHERE o.njia = 'vocha') AS voucher_uses "
          + "FROM periods p LEFT JOIN orders o ON o.hali = 'paid' "
          + "AND o.paid_at >= (p.start AT TIME ZONE 'Africa/Dar_es_Salaam') AND o.paid_at <= now() "
          + "GROUP BY p.period");
    }
}
