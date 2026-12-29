package tz.wifi.billing;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DevController {

    private final PaymentService payments;
    private final boolean devMode;

    public DevController(PaymentService payments,
                         @Value("${app.dev-mode:false}") boolean devMode) {
        this.payments = payments;
        this.devMode = devMode;
    }

    // TEST ONLY: inaigiza Selcom kuthibitisha malipo. Itaondolewa kabla ya server halisi.
    @PostMapping("/dev/pay/{id}")
    public ResponseEntity<Map<String, Object>> pay(@PathVariable int id) {
        if (!devMode) {
            return ResponseEntity.notFound().build();
        }
        boolean done = payments.markPaid(id, "DEV-" + id);
        return ResponseEntity.ok(Map.of("imelipwa", done));
    }
}
