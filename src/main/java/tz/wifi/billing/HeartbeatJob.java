package tz.wifi.billing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class HeartbeatJob {

    private static final Logger log = LoggerFactory.getLogger(HeartbeatJob.class);

    private final OutageService outages;

    public HeartbeatJob(OutageService outages) {
        this.outages = outages;
    }

    // Inakimbia mara moja server ikiwaka, kisha kila dakika
    @Scheduled(fixedDelay = 60_000)
    public void beat() {
        try {
            outages.tick();
        } catch (Exception e) {
            log.warn("Heartbeat imeshindwa: {}", e.getMessage());
        }
    }
}
