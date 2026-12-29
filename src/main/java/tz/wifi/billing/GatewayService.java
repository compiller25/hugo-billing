package tz.wifi.billing;

import java.time.Instant;

/**
 * Mlango wa kuongea na gateway (Omada controller).
 * Toleo la sasa (LoggingGateway) linaigiza tu. Siku ya Omada halisi, tunaandika
 * darasa jipya linalotekeleza interface hii, na hakuna kingine kinachobadilika.
 */
public interface GatewayService {

    /** Rudisha true kama gateway imekubali kumruhusu kifaa hadi muda huo. */
    boolean authorize(String mac, Instant until, int speedMbps);
}
