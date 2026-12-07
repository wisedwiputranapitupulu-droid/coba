package com.eventcraft.service;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.Map;

@Service
public class GenerationRateLimiter {

    private static final int MAX_REQUESTS_PER_MINUTE = 5;
    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final Duration DUPLICATE_WINDOW = Duration.ofSeconds(3);
    private static final Duration UNUSED_BUCKET_AGE = Duration.ofMinutes(5);
    private final int maxRequestsPerMinute;
    private final Duration requestWindow;
    private final Duration duplicateWindow;
    private final Map<Long, Usage> usageByUser = new java.util.HashMap<>();

    public GenerationRateLimiter() {
        this(MAX_REQUESTS_PER_MINUTE, WINDOW, DUPLICATE_WINDOW);
    }

    GenerationRateLimiter(int maxRequestsPerMinute, Duration requestWindow, Duration duplicateWindow) {
        this.maxRequestsPerMinute = maxRequestsPerMinute;
        this.requestWindow = requestWindow;
        this.duplicateWindow = duplicateWindow;
    }

    public synchronized void check(long userId, Operation operation) {
        Instant now = Instant.now();
        removeExpiredBuckets(now);
        Usage usage = usageByUser.computeIfAbsent(userId, ignored -> new Usage());
        Instant lastOperation = usage.lastByOperation.get(operation);
        if (lastOperation != null && Duration.between(lastOperation, now).compareTo(duplicateWindow) < 0) {
            throw new GenerationRateLimitException("Permintaan generator yang sama baru saja dikirim. Tunggu beberapa detik.");
        }
        while (!usage.requests.isEmpty()
                && Duration.between(usage.requests.peekFirst(), now).compareTo(requestWindow) >= 0) {
            usage.requests.removeFirst();
        }
        if (usage.requests.size() >= maxRequestsPerMinute) {
            throw new GenerationRateLimitException("Batas lima permintaan generator per menit telah tercapai.");
        }
        usage.requests.addLast(now);
        usage.lastByOperation.put(operation, now);
        usage.lastUsed = now;
    }

    private void removeExpiredBuckets(Instant now) {
        Iterator<Map.Entry<Long, Usage>> iterator = usageByUser.entrySet().iterator();
        while (iterator.hasNext()) {
            if (Duration.between(iterator.next().getValue().lastUsed, now).compareTo(UNUSED_BUCKET_AGE) >= 0) {
                iterator.remove();
            }
        }
    }

    public enum Operation {
        RUNDOWN,
        CHECKLIST,
        PROMO
    }

    private static final class Usage {
        private final ArrayDeque<Instant> requests = new ArrayDeque<>();
        private final EnumMap<Operation, Instant> lastByOperation = new EnumMap<>(Operation.class);
        private Instant lastUsed = Instant.now();
    }
}
