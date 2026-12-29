package tz.wifi.billing;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private final JdbcTemplate jdbc;

    public PaymentService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Returns true if this call marked the order as paid, false if it was already handled
    @Transactional
    public boolean markPaid(int orderId, String reference) {

        // 1. pending (or expired, a late payment) -> paid, only once
        List<Map<String, Object>> rows = jdbc.queryForList(
            "UPDATE orders SET hali = 'paid', paid_at = now(), selcom_ref = ? "
          + "WHERE id = ? AND hali IN ('pending', 'expired') "
          + "RETURNING simu, mac, duration_minutes, package_id, njia",
            reference, orderId);

        if (rows.isEmpty()) {
            return false;
        }
        Map<String, Object> o = rows.get(0);
        boolean freeTrial = "bure".equals(o.get("njia"));

        // 2. create the session, or extend it. gateway_until = NULL tells GatewaySyncJob
        //    to (re)authorize this device, also when the MAC changed.
        jdbc.update(
            "INSERT INTO sessions (order_id, simu, mac, ends_at, kasi_mbps) "
          + "SELECT ?, ?, ?, now() + make_interval(mins => ?), kasi_mbps "
          + "FROM packages WHERE id = ? "
          + "ON CONFLICT (simu) DO UPDATE SET "
          + "  order_id  = EXCLUDED.order_id, "
          + "  mac       = EXCLUDED.mac, "
          + "  starts_at = CASE WHEN sessions.ends_at <= now() THEN now() ELSE sessions.starts_at END, "
          + "  ends_at   = GREATEST(now(), sessions.ends_at) + make_interval(mins => ?), "
          + "  kasi_mbps = EXCLUDED.kasi_mbps, "
          + "  gateway_until = NULL",
            orderId, o.get("simu"), o.get("mac"), o.get("duration_minutes"), o.get("package_id"), o.get("duration_minutes"));

        // 3. write the story in events
        jdbc.update(
            "INSERT INTO events (order_id, hatua, matokeo, ujumbe) "
          + "VALUES (?, ?, 'ok', ?)", orderId,
            freeTrial ? "free_trial_activated" : "order_paid",
            freeTrial ? "Kifurushi cha bure kimewashwa" : "Malipo yamepokelewa");
        jdbc.update(
            "INSERT INTO events (order_id, hatua, matokeo, ujumbe) "
          + "VALUES (?, 'session_created', 'ok', 'Muda umeongezwa')", orderId);

        return true;
    }
}
