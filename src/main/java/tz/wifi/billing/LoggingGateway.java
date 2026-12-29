package tz.wifi.billing;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Gateway ya kuigiza: inaandika tu kwenye log kwamba kifaa kimeruhusiwa. */
@Component
public class LoggingGateway implements GatewayService {

    private static final Logger log = LoggerFactory.getLogger(LoggingGateway.class);

    @Override
    public boolean authorize(String mac, Instant until, int speedMbps) {
        log.info("GATEWAY (kuigiza): ruhusu {} hadi {} kwa {} Mbps", mac, until, speedMbps);
        return true;
    }
}
