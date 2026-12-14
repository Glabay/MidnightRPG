package dev.midnightcoder.server.session;

import dev.midnightcoder.server.account.Accounts;
import dev.midnightcoder.server.account.LoginGuard;
import dev.midnightcoder.server.account.LoginOutcome;
import dev.midnightcoder.server.account.Usernames;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;

/**
 * Logging in, registering, saving and logging out, on the game thread. The slow work happens on the accounts
 * thread; this starts it, and acts on the outcome once it's ready.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
final class LoginRules {
    private static final Logger log = LoggerFactory.getLogger(LoginRules.class);
    static final int REFUSALS_PER_CONNECTION = 5;
    static final String TOO_MANY_REFUSALS = "Too many failed attempts to log in.";

    private final Accounts accounts;
    private final TakeBack takeBack;
    private final LoginGuard guard;

    /** Gives a player who logs in the character a dropped connection of theirs left waiting in the world. */
    @FunctionalInterface
    interface TakeBack {
        /**
         * @return whether the account's character was waiting and is being taken back, or the player was told why
         * not; false when the account is in the game on a live connection
         */
        boolean takeBack(Session session, LoginOutcome.LoggedIn account, long nowNanos);
    }

    LoginRules(Accounts accounts, TakeBack takeBack, int attemptsPerMinute) {
        this.accounts = accounts;
        this.takeBack = takeBack;
        this.guard = new LoginGuard(attemptsPerMinute);
    }

    void register(Session session, ClientPacket.Register register, long nowNanos) {
        start(session, register.username(), nowNanos, () -> accounts.register(register.username(), register.password()));
    }

    void login(Session session, ClientPacket.Login login, long nowNanos) {
        start(session, login.username(), nowNanos, () -> accounts.login(login.username(), login.password()));
    }

    /**
     * Logs the session in to the account of the character it has just taken back. It isn't counted as an attempt: the
     * player already proved who they are, with their password or their token.
     */
    void resume(Session session, String username, long nowNanos) {
        session.moveTo(SessionState.AUTHENTICATING, nowNanos);
        session.startLogin(accounts.resume(username));
    }

    /** Turns down a session's attempt to take back a character, counting it as a refused login. */
    void refuseResume(Session session, String reason) {
        refuse(session, reason);
    }

    private void start(Session session, String username, long nowNanos, Supplier<CompletableFuture<LoginOutcome>> attempt) {
        var refusal = guard.attempt(session.address(), Usernames.key(username), nowNanos);
        if (refusal != null) {
            refuse(session, refusal);
            return;
        }
        session.moveTo(SessionState.AUTHENTICATING, nowNanos);
        session.startLogin(attempt.get());
    }

    /** Acts on a login or registration once the accounts thread has finished with it. */
    void collect(Session session, long nowNanos) {
        session.login()
            .filter(CompletableFuture::isDone)
            .ifPresent(future -> {
                session.endLogin();
                session.moveTo(SessionState.LOGIN, nowNanos);
                switch (outcome(future)) {
                    case LoginOutcome.LoggedIn loggedIn -> enter(session, loggedIn, nowNanos);
                    case LoginOutcome.WrongDetails(var usernameKey) -> {
                        guard.wrongPassword(usernameKey, nowNanos);
                        refuse(session, LoginOutcome.WRONG_DETAILS);
                    }
                    case LoginOutcome.Refused(var reason) -> refuse(session, reason);
                }
            });
    }

    private static LoginOutcome outcome(CompletableFuture<LoginOutcome> future) {
        try {
            return future.join();
        }
        catch (CompletionException e) {
            log.error("A login failed", e.getCause());
            return new LoginOutcome.Refused("Something went wrong on the server. Please try again.");
        }
    }

    private void enter(Session session, LoginOutcome.LoggedIn loggedIn, long nowNanos) {
        if (guard.isOnline(loggedIn.accountId())) {
            if (! takeBack.takeBack(session, loggedIn, nowNanos)) {
                refuse(session, LoginGuard.ALREADY_ONLINE);
            }
            return;
        }
        guard.loggedIn(loggedIn.accountId(), Usernames.key(loggedIn.username()));
        session.setAccount(loggedIn);
        session.moveTo(SessionState.IN_GAME, nowNanos);
        session.send(new ServerPacket.LoginAccepted(loggedIn.username(), loggedIn.newAccount(), loggedIn.save()));
        log.info("{} logged in", session);
    }

    private static void refuse(Session session, String reason) {
        if (session.refuseLogin() >= REFUSALS_PER_CONNECTION) {
            session.disconnect(TOO_MANY_REFUSALS);
            return;
        }
        session.send(new ServerPacket.LoginRefused(reason));
    }

    void save(Session session, ClientPacket.SaveGame save) {
        session.account()
            .ifPresent(account -> accounts.save(account.accountId(), save.data()));
    }

    void logout(Session session, long nowNanos) {
        session.account()
            .ifPresent(account -> {
                log.info("{} logged out", session);
                guard.loggedOut(account.accountId());
                session.setAccount(null);
            });
        session.moveTo(SessionState.LOGIN, nowNanos);
    }

    /** Frees the session's account once its connection has gone. */
    void forget(Session session) {
        session.account()
            .ifPresent(account -> {
                log.info("{} left", session);
                guard.loggedOut(account.accountId());
            });
    }
}
