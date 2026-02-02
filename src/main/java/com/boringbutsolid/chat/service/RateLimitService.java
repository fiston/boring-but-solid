package com.boringbutsolid.chat.service;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimitService {

    private final Map<UUID, Bucket> buckets = new ConcurrentHashMap<>();
    private final int messagesPerMinute;

    public RateLimitService(@Value("${app.rate-limit.messages-per-minute:30}") int messagesPerMinute) {
        this.messagesPerMinute = messagesPerMinute;
    }

    public boolean tryConsume(UUID userId) {
        Bucket bucket = buckets.computeIfAbsent(userId, this::createBucket);
        return bucket.tryConsume(1);
    }

    private Bucket createBucket(UUID userId) {
        Bandwidth limit = Bandwidth.classic(messagesPerMinute,
                Refill.greedy(messagesPerMinute, Duration.ofMinutes(1)));

        return Bucket.builder()
                .addLimit(limit)
                .build();
    }

    public void clearBucket(UUID userId) {
        buckets.remove(userId);
    }
}
