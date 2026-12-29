package tz.wifi.billing;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PackageController {

    private final JdbcTemplate jdbc;

    public PackageController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/packages")
    public List<Map<String, Object>> packages() {
        return jdbc.queryForList(
                "SELECT id, jina, bei, duration_minutes, kasi_mbps "
              + "FROM packages WHERE active = TRUE ORDER BY bei, duration_minutes");
    }
}
