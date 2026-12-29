package tz.wifi.billing;

import java.sql.Timestamp;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moyo wa mfumo (heartbeat). Kila dakika tunaandika "nipo" kwenye system_status.
 * Server ikizimika (umeme, hitilafu) na kuwaka tena, tunaona pengo kati ya "last_seen"
 * ya zamani na sasa. Pengo likiwa dakika 10 au zaidi, tunaliandika kama outage na
 * kuongeza urefu wake kwa kila session iliyokuwa hai wakati huo. Yote kwa amri moja,
 * kwa hiyo fidia haiwezi kutolewa mara mbili.
 */
@Service
public class OutageService {

    private final JdbcTemplate jdbc;
    private final int minMinutes;

    public OutageService(JdbcTemplate jdbc,
                         @Value("${app.outage-min-minutes:10}") int minMinutes) {
        this.jdbc = jdbc;
        this.minMinutes = minMinutes;
    }

    @Transactional
    public void tick() {
        jdbc.update(
            "INSERT INTO system_status (id, last_seen) VALUES (1, now()) ON CONFLICT (id) DO NOTHING");

        Map<String, Object> r = jdbc.queryForMap(
            "SELECT last_seen, now() AS cur FROM system_status WHERE id = 1 FOR UPDATE");
        Timestamp last = (Timestamp) r.get("last_seen");
        Timestamp cur = (Timestamp) r.get("cur");
        long gapSeconds = (cur.getTime() - last.getTime()) / 1000;

        if (gapSeconds >= minMinutes * 60L) {
            int n = jdbc.update(
                "WITH o AS ( "
              + "  INSERT INTO outages (starts_at, ends_at, note, applied) "
              + "  VALUES (?, ?, ?, TRUE) RETURNING starts_at, ends_at "
              + ") "
              + "UPDATE sessions s SET ends_at = s.ends_at + (o.ends_at - o.starts_at) "
              + "FROM o WHERE s.starts_at < o.ends_at AND s.ends_at > o.starts_at",
                last, cur, "Pengo la server (heartbeat)");

            jdbc.update(
                "INSERT INTO events (order_id, hatua, matokeo, ujumbe) "
              + "VALUES (NULL, 'outage_compensated', 'ok', ?)",
                "Pengo la dakika " + (gapSeconds / 60) + ", sessions zilizofidiwa: " + n);
        }

        jdbc.update("UPDATE system_status SET last_seen = ? WHERE id = 1", cur);
    }
}
