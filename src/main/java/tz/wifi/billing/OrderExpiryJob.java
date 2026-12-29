package tz.wifi.billing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
public class OrderExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(OrderExpiryJob.class);

    private final JdbcTemplate jdbc;
    private final int expiryMinutes;

    public OrderExpiryJob(JdbcTemplate jdbc,
            @Value("${app.order-expiry-minutes:15}") int expiryMinutes) {
        this.jdbc = jdbc;
        this.expiryMinutes = expiryMinutes;
    }

    // Runs 60 seconds after the previous run finished
    @Scheduled(fixedDelay = 60_000)
    public void expireOldOrders() {
        int n = jdbc.update(
                "WITH e AS ( "
                        + "  UPDATE orders SET hali = 'expired' "
                        + "  WHERE hali = 'pending' AND created_at < now() - make_interval(mins => ?) "
                        + "  RETURNING id "
                        + ") "
                        + "INSERT INTO events (order_id, hatua, matokeo, ujumbe) "
                        + "SELECT id, 'order_expired', 'ok', 'Agizo limeisha muda bila malipo' FROM e",
                expiryMinutes);

        if (n > 0) {
            log.info("Orders zilizoisha muda: {}", n);
        }
    }
}