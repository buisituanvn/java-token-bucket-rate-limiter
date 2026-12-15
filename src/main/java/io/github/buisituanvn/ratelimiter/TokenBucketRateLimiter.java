package io.github.buisituanvn.ratelimiter;

import java.util.concurrent.locks.ReentrantLock;
import java.util.function.LongSupplier;

public class TokenBucketRateLimiter {

    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    private final long capacity;
    private final double refillTokensPerSecond;
    private final LongSupplier nanoTimeSupplier;
    private final ReentrantLock lock = new ReentrantLock();

    private double availableTokens;
    private long lastRefillNanos;

    public TokenBucketRateLimiter(long capacity, double refillTokensPerSecond) {
        this(capacity, refillTokensPerSecond, System::nanoTime);
    }

    TokenBucketRateLimiter(
        long capacity,
        double refillTokensPerSecond,
        LongSupplier nanoTimeSupplier
    ) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        if (refillTokensPerSecond <= 0.0) {
            throw new IllegalArgumentException("Refill rate must be positive");
        }
        this.capacity = capacity;
        this.refillTokensPerSecond = refillTokensPerSecond;
        this.nanoTimeSupplier = nanoTimeSupplier;
        this.availableTokens = capacity;
        this.lastRefillNanos = nanoTimeSupplier.getAsLong();
    }

    public boolean tryConsume() {
        return tryConsume(1);
    }

    public boolean tryConsume(long tokens) {
        if (tokens <= 0) {
            throw new IllegalArgumentException("Tokens to consume must be positive");
        }

        lock.lock();
        try {
            refill();
            if (availableTokens >= tokens) {
                availableTokens -= tokens;
                return true;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }

    private void refill() {
        long now = nanoTimeSupplier.getAsLong();
        long elapsedNanos = now - lastRefillNanos;
        if (elapsedNanos <= 0) {
            return;
        }

        double tokensToAdd = (elapsedNanos / NANOS_PER_SECOND) * refillTokensPerSecond;
        availableTokens = Math.min(capacity, availableTokens + tokensToAdd);
        lastRefillNanos = now;
    }
}
