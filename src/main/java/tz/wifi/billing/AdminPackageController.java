package tz.wifi.billing;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AdminPackageController {

    private final JdbcTemplate jdbc;

    public AdminPackageController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record PackageRequest(String jina, Integer bei, Integer durationMinutes,
                                 Integer kasiMbps, Boolean active) {}

    @GetMapping("/api/admin/packages")
    public List<Map<String, Object>> allPackages() {
        return jdbc.queryForList(
                "SELECT id, jina, bei, duration_minutes, kasi_mbps, active "
              + "FROM packages ORDER BY active DESC, bei, duration_minutes");
    }

    @PostMapping("/api/admin/packages")
    public ResponseEntity<?> create(@RequestBody PackageRequest req) {
        ResponseEntity<Map<String, String>> invalid = validate(req);
        if (invalid != null) return invalid;

        Integer id = jdbc.queryForObject(
                "INSERT INTO packages (jina, bei, duration_minutes, kasi_mbps, active) "
              + "VALUES (?, ?, ?, ?, ?) RETURNING id",
                Integer.class, req.jina().trim(), req.bei(), req.durationMinutes(),
                req.kasiMbps(), Boolean.TRUE.equals(req.active()));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id));
    }

    @PutMapping("/api/admin/packages/{id}")
    public ResponseEntity<?> update(@PathVariable int id, @RequestBody PackageRequest req) {
        ResponseEntity<Map<String, String>> invalid = validate(req);
        if (invalid != null) return invalid;

        int updated = jdbc.update(
                "UPDATE packages SET jina = ?, bei = ?, duration_minutes = ?, kasi_mbps = ?, active = ? "
              + "WHERE id = ?",
                req.jina().trim(), req.bei(), req.durationMinutes(), req.kasiMbps(),
                Boolean.TRUE.equals(req.active()), id);
        if (updated == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("kosa", "Kifurushi hakipatikani."));
        }
        return ResponseEntity.ok(Map.of("imehifadhiwa", true));
    }

    private static ResponseEntity<Map<String, String>> validate(PackageRequest req) {
        if (req == null || req.jina() == null || req.jina().trim().isEmpty()
                || req.jina().trim().length() > 50) {
            return bad("Weka jina la kifurushi lisilozidi herufi 50.");
        }
        if (req.bei() == null || req.bei() < 0 || req.bei() > 1_000_000_000) {
            return bad("Bei lazima iwe kati ya Tsh 0 na 1,000,000,000.");
        }
        if (req.durationMinutes() == null || req.durationMinutes() < 1 || req.durationMinutes() > 525_600) {
            return bad("Muda lazima uwe kati ya dakika 1 na mwaka mmoja.");
        }
        if (req.kasiMbps() == null || req.kasiMbps() < 1 || req.kasiMbps() > 10_000) {
            return bad("Kasi lazima iwe kati ya 1 na 10,000 Mbps.");
        }
        return null;
    }

    private static ResponseEntity<Map<String, String>> bad(String message) {
        return ResponseEntity.badRequest().body(Map.of("kosa", message));
    }
}
