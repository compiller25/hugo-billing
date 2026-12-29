package tz.wifi.billing;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Kila sekunde 10: kila session inayoendelea ambayo gateway haijaambiwa muda wake kamili
 * inatumwa kwa gateway. Gateway ikishindwa (umeme, fiber), tunarudia mpaka ifanikiwe.
 * Pia inabeba nyongeza za muda (fidia ya pengo, vifurushi vya ziada) kwa sababu
 * ends_at ikiongezeka, gateway_until inabaki nyuma.
 */
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "app.dev-mode", havingValue = "true")
@Component
public class GatewaySyncJob {

    private static final Logger log = LoggerFactory.getLogger(GatewaySyncJob.class);

    private final JdbcTemplate jdbc;
    private final GatewayService gateway;

    public GatewaySyncJob(JdbcTemplate jdbc, GatewayService gateway) {
        this.jdbc = jdbc;
        this.gateway = gateway;
    }

    @Scheduled(fixedDelay = 10_000)
    public void sync() {
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT id, order_id, mac, ends_at, kasi_mbps FROM sessions "
          + "WHERE ends_at > now() AND (gateway_until IS NULL OR gateway_until < ends_at)");

        for (Map<String, Object> row : rows) {
            int id = ((Number) row.get("id")).intValue();
            int orderId = ((Number) row.get("order_id")).intValue();
            String mac = (String) row.get("mac");
            Timestamp ends = (Timestamp) row.get("ends_at");
            int speed = ((Number) row.get("kasi_mbps")).intValue();

            boolean ok;
            String maelezo;
            try {
                ok = gateway.authorize(mac, ends.toInstant(), speed);
                maelezo = ok ? "Gateway imeruhusu " + mac : "Gateway imekataa";
            } catch (Exception e) {
                ok = false;
                maelezo = "Gateway haipatikani: " + e.getMessage();
                log.warn("Gateway kosa kwa {}: {}", mac, e.getMessage());
            }

            if (ok) {
                // "AND ends_at = ?" : kama muda uliongezwa wakati tunaongea na gateway,
                // hatuuandiki kuwa umetumwa, na raundi inayofuata inarudia.
                jdbc.update(
                    "UPDATE sessions SET gateway_until = ? WHERE id = ? AND ends_at = ?",
                    ends, id, ends);
                jdbc.update(
                    "INSERT INTO events (order_id, hatua, matokeo, ujumbe) "
                  + "VALUES (?, 'omada_authorized', 'ok', ?)",
                    orderId, maelezo);
            } else {
                // Andika kosa mara moja kila dakika 10 tu, ili tusijaze events
                jdbc.update(
                    "INSERT INTO events (order_id, hatua, matokeo, ujumbe) "
                  + "SELECT ?::integer, 'omada_authorized', 'error', ?::text "
                  + "WHERE NOT EXISTS (SELECT 1 FROM events WHERE order_id = ?::integer "
                  + "AND hatua = 'omada_authorized' AND matokeo = 'error' "
                  + "AND created_at > now() - interval '10 minutes')",
                    orderId, maelezo, orderId);
            }
        }
    }
}
