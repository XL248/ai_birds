package com.eco.bird.auth.application;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AuthChallengeStore {
    private final Map<String, CaptchaEntry> captchas = new ConcurrentHashMap<>();
    private final Map<String, EmailCodeEntry> emailCodes = new ConcurrentHashMap<>();
    private final Map<String, Instant> emailCooldowns = new ConcurrentHashMap<>();
    private final Map<String, CounterEntry> counters = new ConcurrentHashMap<>();

    public void saveCaptcha(
            String challengeId,
            String clientKey,
            String purpose,
            String answerHash,
            Duration ttl) {
        captchas.put(challengeId, new CaptchaEntry(
                clientKey, purpose, answerHash, Instant.now().plus(ttl)));
    }

    public boolean consumeCaptcha(
            String challengeId,
            String clientKey,
            String purpose,
            String answerHash) {
        CaptchaEntry entry = captchas.remove(challengeId);
        return entry != null
                && entry.expiresAt().isAfter(Instant.now())
                && entry.clientKey().equals(clientKey)
                && entry.purpose().equals(purpose)
                && entry.answerHash().equals(answerHash);
    }

    public boolean reserveEmailSend(String key, Duration retryAfter) {
        Instant now = Instant.now();
        boolean[] reserved = {false};
        emailCooldowns.compute(key, (ignored, nextAllowed) -> {
            if (nextAllowed == null || !nextAllowed.isAfter(now)) {
                reserved[0] = true;
                return now.plus(retryAfter);
            }
            return nextAllowed;
        });
        return reserved[0];
    }

    public void releaseEmailSend(String key) {
        emailCooldowns.remove(key);
    }

    public void saveEmailCode(String key, String codeHash, Duration ttl) {
        emailCodes.put(key, new EmailCodeEntry(codeHash, Instant.now().plus(ttl)));
    }

    public boolean consumeEmailCode(String key, String codeHash) {
        EmailCodeEntry entry = emailCodes.remove(key);
        return entry != null
                && entry.expiresAt().isAfter(Instant.now())
                && entry.codeHash().equals(codeHash);
    }

    public long increment(String key, Duration window) {
        Instant now = Instant.now();
        CounterEntry entry = counters.compute(key, (ignored, current) -> {
            if (current == null || current.expiresAt().isBefore(now)) {
                return new CounterEntry(1, now.plus(window));
            }
            return new CounterEntry(current.value() + 1, current.expiresAt());
        });
        return entry.value();
    }

    public long current(String key) {
        CounterEntry entry = counters.get(key);
        if (entry == null || entry.expiresAt().isBefore(Instant.now())) {
            counters.remove(key);
            return 0;
        }
        return entry.value();
    }

    public void reset(String key) {
        counters.remove(key);
    }

    public boolean checkRate(String key, int limit, Duration window) {
        return limit <= 0 || increment(key, window) <= limit;
    }

    private record CaptchaEntry(
            String clientKey,
            String purpose,
            String answerHash,
            Instant expiresAt) {
    }

    private record EmailCodeEntry(String codeHash, Instant expiresAt) {
    }

    private record CounterEntry(long value, Instant expiresAt) {
    }
}
