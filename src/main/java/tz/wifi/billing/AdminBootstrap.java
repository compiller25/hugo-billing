package tz.wifi.billing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final JdbcTemplate jdbc;
    private final String user;
    private final String password;

    public AdminBootstrap(JdbcTemplate jdbc,
            @Value("${ADMIN_USER:}") String user,
            @Value("${ADMIN_PASSWORD:}") String password) {
        this.jdbc = jdbc;
        this.user = user;
        this.password = password;
    }

    // Runs once, right after the server starts
    @Override
    public void run(String... args) {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM admins", Integer.class);
        if (n != null && n > 0) {
            return; // an admin already exists, do nothing
        }
        if (user.isBlank() || password.isBlank()) {
            log.warn("Hakuna admin. Weka ADMIN_USER na ADMIN_PASSWORD, kisha uwashe server.");
            return;
        }
        if (user.length() < 3 || password.length() < 10) {
            log.warn("Jina liwe herufi 3+ na password herufi 10+. Admin hajaundwa.");
            return;
        }

        String hash = new BCryptPasswordEncoder(12).encode(password);
        jdbc.update("INSERT INTO admins (jina, password_hash) VALUES (?, ?)", user, hash);
        log.info("Admin wa kwanza ameundwa: {}", user);
    }
}