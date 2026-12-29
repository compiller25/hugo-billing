package tz.wifi.billing;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AdminAuthController {

    private static final int MAX_FAILS = 5;
    private static final long LOCK_SECONDS = 600;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);
    // Hash ya kuigiza, ili jina lisilopo litumie muda sawa na jina halisi
    private final String dummyHash = encoder.encode("dummy-password-not-real");

    // ufunguo = ip + jina -> [idadi ya makosa, imefungwa hadi (epoch seconds)]
    private final Map<String, long[]> fails = new ConcurrentHashMap<>();

    private final JdbcTemplate jdbc;

    public AdminAuthController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record LoginRequest(String jina, String password) {
    }

    @PostMapping("/api/admin/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody LoginRequest req,
            HttpServletRequest http) {
        String jina = req.jina() == null ? "" : req.jina().trim().toLowerCase();
        String password = req.password() == null ? "" : req.password();
        String key = http.getRemoteAddr() + "|" + jina;
        long now = Instant.now().getEpochSecond();

        // 1. Je, amefungwa?
        long[] state = fails.get(key);
        if (state != null && state[1] > now) {
            return ResponseEntity.status(429)
                    .body(Map.of("kosa", "Majaribio mengi. Subiri dakika chache."));
        }

        // 2. Kagua password
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, password_hash FROM admins WHERE lower(jina) = ? AND active = TRUE", jina);

        String hash = rows.isEmpty() ? dummyHash : (String) rows.get(0).get("password_hash");
        boolean ok = encoder.matches(password, hash) && !rows.isEmpty();

        // 3. Ikishindwa: hesabu kosa, funga ikifika 5
        if (!ok) {
            long[] s = fails.computeIfAbsent(key, k -> new long[2]);
            synchronized (s) {
                s[0]++;
                if (s[0] >= MAX_FAILS) {
                    s[1] = now + LOCK_SECONDS;
                    s[0] = 0;
                }
            }
            return ResponseEntity.status(401)
                    .body(Map.of("kosa", "Jina au password si sahihi."));
        }

        // 4. Imefanikiwa: futa makosa, anza session mpya
        fails.remove(key);

        HttpSession old = http.getSession(false);
        if (old != null) {
            old.invalidate();
        }
        HttpSession session = http.getSession(true);
        session.setAttribute("adminId", rows.get(0).get("id"));

        return ResponseEntity.ok(Map.of("jina", jina));
    }

    @PostMapping("/api/admin/logout")
    public ResponseEntity<Map<String, Object>> logout(HttpServletRequest http) {
        HttpSession session = http.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.ok(Map.of("ameatoka", true));
    }

    @GetMapping("/api/admin/me")
    public ResponseEntity<Map<String, Object>> me(HttpServletRequest http) {
        HttpSession session = http.getSession(false);
        if (session == null || session.getAttribute("adminId") == null) {
            return ResponseEntity.status(401).body(Map.of("kosa", "Hujaingia."));
        }
        return ResponseEntity.ok(Map.of("ameingia", true));
    }
}