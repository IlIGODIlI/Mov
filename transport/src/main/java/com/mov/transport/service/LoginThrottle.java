package com.mov.transport.service;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Blocks an email and address pair after too many wrong passwords.
 * Counts live in memory: each server has its own, and a restart clears them.
 */
@Component
public class LoginThrottle {

    static final int LIMIT = 10;
    static final Duration WINDOW = Duration.ofMinutes(5);

    private record Failures(int count, Instant since) {
        boolean expired(Instant now) {
            return since.plus(WINDOW).isBefore(now);
        }
    }

    private final Map<String, Failures> failures = new ConcurrentHashMap<>();

    private static String key(String email, String address) {
        return UserService.normalise(email) + "|" + address;
    }

    public boolean blocked(String email, String address, Instant now) {
        failures.values().removeIf(f -> f.expired(now));
        Failures found = failures.get(key(email, address));
        return found != null && found.count() >= LIMIT;
    }

    public void failed(String email, String address, Instant now) {
        failures.merge(key(email, address), new Failures(1, now), (old, one) -> new Failures(old.count() + 1, old.since()));
    }

    public void clear(String email, String address) {
        failures.remove(key(email, address));
    }
}
