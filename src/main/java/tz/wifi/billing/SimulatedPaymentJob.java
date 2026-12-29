package tz.wifi.billing;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * TEST ONLY: inaigiza Selcom. Haifanyi kitu isipokuwa app.dev-mode=true.
 * Order ya selcom iliyokaa sekunde 6 inalipwa. Namba ya simu inayoisha na 0 inashindwa.
 */
@Component
public class SimulatedPaymentJob {

    private static final Logger log = LoggerFactory.getLogger(SimulatedPaymentJob.class);

    private final JdbcTemplate jdbc;
    private final PaymentService payments;
    private final boolean devMode;
    private final int delaySeconds;

    public SimulatedPaymentJob(JdbcTemplate jdbc,
                               PaymentService payments,
                               @Value("${app.dev-mode:false}") boolean devMode,
                               @Value("${app.sim-delay-seconds:6}") int delaySeconds) {
        this.jdbc = jdbc;
        this.payments = payments;
        this.devMode = devMode;
        this.delaySeconds = delaySeconds;
    }

    @Scheduled(fixedDelay = 2000)
    public void simulate() {
        if (!devMode) {
            return;
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT id, simu FROM orders "
          + "WHERE hali = 'pending' AND njia = 'selcom' "
          + "AND created_at < now() - make_interval(secs => ?)",
            delaySeconds);

        for (Map<String, Object> row : rows) {
            int id = ((Number) row.get("id")).intValue();
            String simu = (String) row.get("simu");

            if (simu.endsWith("0")) {
                int n = jdbc.update(
                    "UPDATE orders SET hali = 'failed' WHERE id = ? AND hali = 'pending'", id);
                if (n == 1) {
                    jdbc.update(
                        "INSERT INTO events (order_id, hatua, matokeo, ujumbe) "
                      + "VALUES (?, 'payment_failed', 'error', 'Simulation: PIN haikuwekwa')", id);
                    log.info("SIM: order {} imeshindwa", id);
                }
            } else if (payments.markPaid(id, "SIM-" + id)) {
                log.info("SIM: order {} imelipwa", id);
            }
        }
    }
}
