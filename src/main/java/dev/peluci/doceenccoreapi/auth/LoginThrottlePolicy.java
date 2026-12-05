package dev.peluci.doceenccoreapi.auth;

import java.time.Duration;

final class LoginThrottlePolicy {

    static final Duration FAILURE_MEMORY = Duration.ofHours(1);

    static final Duration PURGE_AFTER = Duration.ofDays(1);

    private static final int SHORT_LOCK_FROM = 5;
    private static final int MEDIUM_LOCK_FROM = 8;
    private static final int LONG_LOCK_FROM = 10;

    private static final int IP_SHORT_LOCK_FROM = 20;
    private static final int IP_MEDIUM_LOCK_FROM = 35;
    private static final int IP_LONG_LOCK_FROM = 50;

    private LoginThrottlePolicy() {
    }

    static Duration lockDuration(int consecutiveFailures) {
        return lockFor(consecutiveFailures, SHORT_LOCK_FROM, MEDIUM_LOCK_FROM, LONG_LOCK_FROM);
    }

    static Duration ipLockDuration(int consecutiveFailures) {
        return lockFor(consecutiveFailures, IP_SHORT_LOCK_FROM, IP_MEDIUM_LOCK_FROM, IP_LONG_LOCK_FROM);
    }

    private static Duration lockFor(int consecutiveFailures, int shortFrom, int mediumFrom, int longFrom) {
        if (consecutiveFailures >= longFrom) {
            return Duration.ofMinutes(15);
        }
        if (consecutiveFailures >= mediumFrom) {
            return Duration.ofMinutes(5);
        }
        if (consecutiveFailures >= shortFrom) {
            return Duration.ofMinutes(1);
        }
        return Duration.ZERO;
    }

}
