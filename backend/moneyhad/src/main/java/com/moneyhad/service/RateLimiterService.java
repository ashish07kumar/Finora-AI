package com.moneyhad.service;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory per-account and per-IP rate limiter for OTP issuance & auth endpoints.
 */
@Service
public class RateLimiterService {

    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int MAX_PER_ACCOUNT_WINDOW = 5;
    private static final int MAX_PER_IP_WINDOW = 10;

    private final ConcurrentHashMap<String, Deque<Instant>> accountHits = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Deque<Instant>> ipHits = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimiterService() {
        this(Clock.systemUTC());
    }

    RateLimiterService(Clock clock) {
        this.clock = clock;
    }

    /**
     * Checks both per-account cooldown/window and per-IP window.
     * Throws IllegalStateException with a user-friendly message if rate-limited.
     */
    public void checkAndRecordOtpRequest(String accountKey, String clientIp) {
        Instant now = Instant.now(clock);

        if (accountKey != null && !accountKey.isBlank()) {
            Deque<Instant> hits = accountHits.computeIfAbsent(accountKey.toLowerCase(), k -> new ArrayDeque<>());
            synchronized (hits) {
                prune(hits, now);
                Instant latest = hits.peekLast();
                if (latest != null && Duration.between(latest, now).compareTo(RESEND_COOLDOWN) < 0) {
                    long wait = RESEND_COOLDOWN.minus(Duration.between(latest, now)).toSeconds();
                    throw new IllegalStateException("Please wait " + Math.max(1, wait) + " seconds before requesting another OTP.");
                }
                if (hits.size() >= MAX_PER_ACCOUNT_WINDOW) {
                    throw new IllegalStateException("Too many OTP requests for this account. Please try again in 15 minutes.");
                }
                hits.addLast(now);
            }
        }

        if (clientIp != null && !clientIp.isBlank()) {
            Deque<Instant> hits = ipHits.computeIfAbsent(clientIp, k -> new ArrayDeque<>());
            synchronized (hits) {
                prune(hits, now);
                if (hits.size() >= MAX_PER_IP_WINDOW) {
                    throw new IllegalStateException("Too many requests from your network. Please try again later.");
                }
                hits.addLast(now);
            }
        }
    }

    private void prune(Deque<Instant> hits, Instant now) {
        Instant cutoff = now.minus(WINDOW);
        while (!hits.isEmpty() && hits.peekFirst().isBefore(cutoff)) {
            hits.pollFirst();
        }
    }
}
