package dev.midnightcoder.server.account;

import java.net.InetAddress;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Limits logging in: so many attempts a minute from one address, a pause on an account after repeated wrong
 * passwords, and one session per account. Used only on the game thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class LoginGuard {
    static final Duration ATTEMPT_WINDOW = Duration.ofMinutes(1);
    static final int WRONG_PASSWORDS_BEFORE_LOCK = 5;
    static final Duration LOCK_TIME = Duration.ofMinutes(5);
    public static final String TOO_MANY_ATTEMPTS = "Too many login attempts. Please wait a minute and try again.";
    public static final String LOCKED = "Too many wrong passwords for this account. Please try again in a few minutes.";
    public static final String ALREADY_ONLINE = "That account is already logged in.";

    private final int attemptsPerAddress;
    private final Map<InetAddress, Deque<Long>> attempts = new HashMap<>();
    private final Map<String, Failures> failures = new HashMap<>();
    private final Set<Long> online = new HashSet<>();

    private record Failures(int count, long lockedUntilNanos) {
    }

    /** @param attemptsPerAddress the most logins one address may try in {@link #ATTEMPT_WINDOW} */
    public LoginGuard(int attemptsPerAddress) {
        this.attemptsPerAddress = attemptsPerAddress;
    }

    /** Counts an attempt from the address. @return why it's refused, or {@code null} when it may go ahead */
    public String attempt(InetAddress address, String usernameKey, long nowNanos) {
        var recent = attempts.computeIfAbsent(address, _ -> new ArrayDeque<>());
        while (!recent.isEmpty() && nowNanos - recent.peekFirst() > ATTEMPT_WINDOW.toNanos()) {
            recent.removeFirst();
        }
        if (recent.size() >= attemptsPerAddress) {
            return TOO_MANY_ATTEMPTS;
        }
        recent.addLast(nowNanos);
        var failed = failures.get(usernameKey);
        if (failed != null && failed.lockedUntilNanos() - nowNanos > 0) {
            return LOCKED;
        }
        return null;
    }

    public void wrongPassword(String usernameKey, long nowNanos) {
        var count = failures.getOrDefault(usernameKey, new Failures(0, nowNanos)).count() + 1;
        if (count >= WRONG_PASSWORDS_BEFORE_LOCK) {
            failures.put(usernameKey, new Failures(0, nowNanos + LOCK_TIME.toNanos()));
        } else {
            failures.put(usernameKey, new Failures(count, nowNanos));
        }
    }

    /** @return whether the account was free to log in to, and is now taken by this login */
    public boolean loggedIn(long accountId, String usernameKey) {
        failures.remove(usernameKey);
        return online.add(accountId);
    }

    public void loggedOut(long accountId) {
        online.remove(accountId);
    }

    public boolean isOnline(long accountId) {
        return online.contains(accountId);
    }
}
