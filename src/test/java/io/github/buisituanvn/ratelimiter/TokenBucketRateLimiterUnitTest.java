package io.github.buisituanvn.ratelimiter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class TokenBucketRateLimiterUnitTest {

    private static final long ONE_SECOND_NANOS = 1_000_000_000L;

    @Test
    void givenFullBucket_whenBurstWithinCapacity_thenRequestsSucceedUntilEmpty() {
        AtomicLong fakeClock = new AtomicLong(0L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(3, 1.0, fakeClock::get);

        assertTrue(limiter.tryConsume());
        assertTrue(limiter.tryConsume());
        assertTrue(limiter.tryConsume());
        assertFalse(limiter.tryConsume());
    }

    @Test
    void givenEmptyBucket_whenTimeAdvances_thenTokensRefillUpToCapacity() {
        AtomicLong fakeClock = new AtomicLong(0L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(2, 2.0, fakeClock::get);

        assertTrue(limiter.tryConsume(2));
        assertFalse(limiter.tryConsume());

        fakeClock.addAndGet(ONE_SECOND_NANOS / 2);
        assertTrue(limiter.tryConsume());
        assertFalse(limiter.tryConsume());

        // Advancing 10 seconds should never exceed the bucket capacity of 2
        fakeClock.addAndGet(10 * ONE_SECOND_NANOS);
        assertTrue(limiter.tryConsume(2));
        assertFalse(limiter.tryConsume());
    }

    @Test
    void givenPartialRefill_whenNotEnoughTokens_thenMultiTokenRequestIsRejected() {
        AtomicLong fakeClock = new AtomicLong(0L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(5, 1.0, fakeClock::get);

        assertTrue(limiter.tryConsume(5));
        fakeClock.addAndGet(ONE_SECOND_NANOS * 2);

        assertFalse(limiter.tryConsume(3));
        assertTrue(limiter.tryConsume(2));
    }

    @Test
    void givenClockGoingBackwards_whenConsuming_thenNoTokensAreAdded() {
        AtomicLong fakeClock = new AtomicLong(10 * ONE_SECOND_NANOS);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(1, 1.0, fakeClock::get);

        assertTrue(limiter.tryConsume());
        fakeClock.set(0L);
        assertFalse(limiter.tryConsume());
    }

    @Test
    void givenInvalidArguments_whenCreatingOrConsuming_thenIllegalArgumentExceptionIsThrown() {
        assertThrows(IllegalArgumentException.class, () -> new TokenBucketRateLimiter(0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new TokenBucketRateLimiter(1, 0.0));

        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(1, 1.0);
        assertThrows(IllegalArgumentException.class, () -> limiter.tryConsume(0));
    }

    @Test
    void givenManyThreads_whenClockIsFrozen_thenExactlyCapacityRequestsSucceed() throws Exception {
        AtomicLong fakeClock = new AtomicLong(0L);
        int capacity = 100;
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(capacity, 1.0, fakeClock::get);

        int threads = 8;
        int attemptsPerThread = 1_000;
        AtomicInteger granted = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            for (int t = 0; t < threads; t++) {
                pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < attemptsPerThread; i++) {
                        if (limiter.tryConsume()) {
                            granted.incrementAndGet();
                        }
                    }
                    return null;
                });
            }
            start.countDown();
        } finally {
            pool.shutdown();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
        }

        assertEquals(capacity, granted.get());
    }
}
