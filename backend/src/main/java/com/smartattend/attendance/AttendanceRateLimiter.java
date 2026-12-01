package com.smartattend.attendance;

import com.smartattend.common.exception.ApiException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AttendanceRateLimiter {

    private static final int MAX_REQUESTS_PER_MINUTE = 10;
    private static final long WINDOW_MILLIS = 60_000L;

    private final ConcurrentHashMap<Long, Deque<Long>> buckets = new ConcurrentHashMap<>();

    public void checkAllowed(Long userId) {
        long now = Instant.now().toEpochMilli();
        Deque<Long> timestamps = buckets.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            long cutoff = now - WINDOW_MILLIS;
            while (!timestamps.isEmpty() && timestamps.peekFirst() < cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= MAX_REQUESTS_PER_MINUTE) {
                throw ApiException.tooManyRequests(
                        "RATE_LIMIT_EXCEEDED",
                        "Too many attendance mark attempts; limit is 10 requests per minute"
                );
            }
            timestamps.addLast(now);
        }
    }
}
