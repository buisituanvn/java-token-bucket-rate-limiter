# Java Token Bucket Rate Limiter

[![CI](https://github.com/buisituanvn/java-token-bucket-rate-limiter/actions/workflows/ci.yml/badge.svg)](https://github.com/buisituanvn/java-token-bucket-rate-limiter/actions/workflows/ci.yml)

A lazy, thread-safe **token bucket** rate limiter in pure Java (no runtime dependencies), with deterministic **JUnit 5** tests that never call `Thread.sleep()`.

This repository is the runnable companion to my sample article *"Implementing a Thread-Safe Token Bucket Rate Limiter in Pure Java"*.

## Design

- **Lazy refill:** no background scheduler thread. Each call computes the tokens accumulated since the last refill from elapsed monotonic time.
- **Monotonic clock:** uses `System.nanoTime()`, which is not affected by wall-clock (NTP) adjustments. A clock moving backwards adds no tokens.
- **Thread safety:** a short critical section guarded by `ReentrantLock`.
- **Testable time:** a package-private constructor accepts a `LongSupplier` clock, so tests advance a fake clock instead of sleeping.

## Usage

```java
// Burst of up to 10 requests, refilling at 5 tokens per second
TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(10, 5.0);

if (limiter.tryConsume()) {
    callDownstreamService();
} else {
    rejectWith429();
}
```

## Tests

`TokenBucketRateLimiterUnitTest` covers:

| Scenario | What it proves |
|---|---|
| Burst within capacity | Requests succeed until the bucket is empty |
| Refill over time | Tokens come back at the configured rate and never exceed capacity |
| Partial refill | A multi-token request is rejected when not enough tokens have accumulated |
| Clock going backwards | No tokens are added on a negative time delta |
| Invalid arguments | Non-positive capacity, rate or token count throw `IllegalArgumentException` |
| 8 threads x 1,000 attempts | With a frozen clock, exactly `capacity` requests are granted (no over-admission under contention) |

Run them locally:

```bash
mvn test
```

CI runs the suite on Java 17 and 21 for every push (see the badge above).

## Requirements

- Java 17+
- Maven 3.8+

## When to use a library instead

This in-memory limiter fits single-instance services, CLI tools and outbound client throttling. For rate limits shared across several replicas, use a distributed solution such as Bucket4j with Redis/JCache or your API gateway's limiter.

## License

MIT
