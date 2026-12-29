package tz.wifi.billing;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Kikomo rahisi cha majaribio mabaya (kwenye kumbukumbu ya server).
 * Ufunguo ni kitu kama "anwani-ya-ip|vocha". Kikomo kikifika, ufunguo unafungwa kwa muda.
 */
@Component
public class RateLimiter {

    // ufunguo -> [idadi ya makosa, imefungwa hadi (epoch seconds)]
    private final Map<String, long[]> state = new ConcurrentHashMap<>();

    public boolean blocked(String key) {
        long[] s = state.get(key);
        return s != null && s[1] > Instant.now().getEpochSecond();
    }

    public void fail(String key, int max, long lockSeconds) {
        long now = Instant.now().getEpochSecond();
        if (state.size() > 10_000) {
            state.entrySet().removeIf(e -> e.getValue()[1] < now && e.getValue()[0] == 0);
        }
        long[] s = state.computeIfAbsent(key, k -> new long[2]);
        synchronized (s) {
            s[0]++;
            if (s[0] >= max) {
                s[1] = now + lockSeconds;
                s[0] = 0;
            }
        }
    }

    public void success(String key) {
        state.remove(key);
    }
}
