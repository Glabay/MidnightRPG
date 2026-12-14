package dev.midnightcoder.server.account;

import dev.midnightcoder.server.item.StoredItem;
import dev.midnightcoder.server.skill.StoredSkill;
import dev.midnightcoder.server.tutorial.StoredTutorial;
import dev.midnightcoder.server.world.StoredPlace;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * Registers, logs in and saves on a thread of its own: hashing a password takes long enough on purpose that doing it
 * on the game thread would stall every player. Each call returns at once with a future the game thread checks.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class Accounts implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(Accounts.class);
    private static final String FAILED = "Something went wrong on the server. Please try again.";
    /** How large a save may be once uncompressed; a real one is tens of kilobytes. */
    private static final int MAX_SAVE_INFLATED_BYTES = 8 * 1024 * 1024;
    private static final byte[] SQLITE_HEADER = "SQLite format 3\0".getBytes(StandardCharsets.US_ASCII);

    private final AccountStore store;
    private final int iterations;
    /** Hashed against when a name has no account, so a missing account takes as long to refuse as a wrong password. */
    private final byte[] decoySalt = Passwords.newSalt();
    private final ExecutorService thread = Executors.newSingleThreadExecutor(task -> Thread.ofPlatform()
        .name("accounts")
        .unstarted(task));

    public Accounts(AccountStore store, int iterations) {
        if (iterations < 1) {
            throw new IllegalArgumentException("Password hashing needs at least one iteration");
        }
        this.store = store;
        this.iterations = iterations;
    }

    public CompletableFuture<LoginOutcome> register(String username, String password) {
        return CompletableFuture.supplyAsync(
            () -> {
                var problem = Usernames.problemWith(username);
                if (problem == null) {
                    problem = Passwords.problemWith(password);
                }
                if (problem != null) {
                    return new LoginOutcome.Refused(problem);
                }
                try {
                    var salt = Passwords.newSalt();
                    return store.create(username, Passwords.hash(password, salt, iterations), salt, iterations)
                        .<LoginOutcome>map(account -> {
                            log.info("Registered {}", account);
                            return new LoginOutcome.LoggedIn(
                                account.id(), account.username(), true, new byte[0], List.of(), List.of(),
                                OptionalInt.empty(), Optional.empty(), Optional.empty(), false, List.of()
                            );
                        })
                        .orElseGet(() -> new LoginOutcome.Refused("That username is taken."));
                }
                catch (SQLException e) {
                    log.error("Couldn't register an account", e);
                    return new LoginOutcome.Refused(FAILED);
                }
            }, thread
        );
    }

    public CompletableFuture<LoginOutcome> login(String username, String password) {
        return CompletableFuture.supplyAsync(
            () -> {
                try {
                    var found = store.find(username);
                    if (found.isEmpty()) {
                        Passwords.hash(password, decoySalt, iterations);
                        return new LoginOutcome.WrongDetails(Usernames.key(username));
                    }
                    var account = found.get();
                    if (! Passwords.matches(password, account.salt(), account.iterations(), account.passwordHash())) {
                        return new LoginOutcome.WrongDetails(Usernames.key(username));
                    }
                    return enter(account);
                }
                catch (SQLException e) {
                    log.error("Couldn't check a login", e);
                    return new LoginOutcome.Refused(FAILED);
                }
            }, thread
        );
    }

    /**
     * Logs back in to the account of a player who has proved who they are another way, as when they take back their
     * character after the connection dropped. Runs after any save already handed to the accounts thread, so it loads
     * what was just kept.
     */
    public CompletableFuture<LoginOutcome> resume(String username) {
        return CompletableFuture.supplyAsync(
            () -> {
                try {
                    var found = store.find(username);
                    return found.isPresent()
                        ? enter(found.get())
                        : new LoginOutcome.Refused(FAILED);
                }
                catch (SQLException e) {
                    log.error("Couldn't resume a login", e);
                    return new LoginOutcome.Refused(FAILED);
                }
            }, thread
        );
    }

    private LoginOutcome enter(Account account) throws SQLException {
        if (account.banned()) {
            return new LoginOutcome.Refused("This account has been banned.");
        }
        store.recordLogin(account.id());
        var save = store.loadSave(account.id());
        var kept = kept(account.id(), save);
        return new LoginOutcome.LoggedIn(
            account.id(), account.username(), false, save, store.loadItems(account.id()), store.loadSkills(account.id()),
            store.loadHealth(account.id()), kept.tutorial(), kept.place(), account.muted(), store.loadFriends(account.id())
        );
    }

    /** Keeps the account's saved game, if it is one: compressed, of a sane size, and a SQLite file. */
    public CompletableFuture<Void> save(long accountId, byte[] data) {
        return CompletableFuture.runAsync(
            () -> {
                if (! looksLikeSave(data)) {
                    log.warn("Account {} sent a save that isn't one ({} bytes); kept the last one", accountId, data.length);
                    return;
                }
                try {
                    store.storeSave(accountId, data);
                }
                catch (SQLException e) {
                    log.error("Couldn't store the save of account {}", accountId, e);
                }
            }, thread
        );
    }

    /** Keeps what the account carries, wears and banks, replacing what was kept before. */
    public CompletableFuture<Void> saveItems(long accountId, List<StoredItem> items) {
        var copy = List.copyOf(items);
        return CompletableFuture.runAsync(
            () -> {
                try {
                    store.storeItems(accountId, copy);
                }
                catch (SQLException e) {
                    log.error("Couldn't store the items of account {}", accountId, e);
                }
            }, thread
        );
    }

    /** Keeps the account's experience in every skill, replacing what was kept before. */
    public CompletableFuture<Void> saveSkills(long accountId, List<StoredSkill> skills) {
        var copy = List.copyOf(skills);
        return CompletableFuture.runAsync(
            () -> {
                try {
                    store.storeSkills(accountId, copy);
                }
                catch (SQLException e) {
                    log.error("Couldn't store the skills of account {}", accountId, e);
                }
            }, thread
        );
    }

    /**
     * @return the tutorial progress and place the server keeps, or else, for an account from before it kept them,
     * the ones in the account's save, kept from now on
     */
    private OldSave.Contents kept(long accountId, byte[] save) throws SQLException {
        var tutorial = store.loadTutorial(accountId);
        var place = store.loadPlace(accountId);
        if ((tutorial.isPresent() && place.isPresent()) || save.length == 0) {
            return new OldSave.Contents(tutorial, place);
        }
        var old = OldSave.read(accountId, save);
        if (tutorial.isEmpty() && old.tutorial()
            .isPresent()) {
            tutorial = old.tutorial();
            store.storeTutorial(accountId, tutorial.get());
            log.info("Took the tutorial progress of account {} from its save", accountId);
        }
        if (place.isEmpty() && old.place()
            .isPresent()) {
            place = old.place();
            store.storePlace(accountId, place.get());
            log.info("Took the place of account {} from its save", accountId);
        }
        return new OldSave.Contents(tutorial, place);
    }

    /**
     * Puts the account of that username on the account's friends list.
     *
     * @return the friend added; empty when no account has that name
     */
    public CompletableFuture<Optional<Friend>> addFriend(long accountId, String username) {
        return CompletableFuture.supplyAsync(
            () -> {
                try {
                    var found = store.find(username);
                    if (found.isPresent()) {
                        store.addFriend(
                            accountId, found.get()
                                .id()
                        );
                    }
                    return found.map(friend -> new Friend(friend.id(), friend.username()));
                }
                catch (SQLException e) {
                    throw new IllegalStateException("Couldn't add a friend for account " + accountId, e);
                }
            }, thread
        );
    }

    public CompletableFuture<Void> removeFriend(long accountId, long friendId) {
        return CompletableFuture.runAsync(
            () -> {
                try {
                    store.removeFriend(accountId, friendId);
                }
                catch (SQLException e) {
                    log.error("Couldn't remove a friend of account {}", accountId, e);
                }
            }, thread
        );
    }

    /** Keeps where the account's player stands. */
    public CompletableFuture<Void> savePlace(long accountId, StoredPlace place) {
        return CompletableFuture.runAsync(
            () -> {
                try {
                    store.storePlace(accountId, place);
                }
                catch (SQLException e) {
                    log.error("Couldn't store the place of account {}", accountId, e);
                }
            }, thread
        );
    }

    /** Keeps the account's tutorial progress. */
    public CompletableFuture<Void> saveTutorial(long accountId, StoredTutorial tutorial) {
        return CompletableFuture.runAsync(
            () -> {
                try {
                    store.storeTutorial(accountId, tutorial);
                }
                catch (SQLException e) {
                    log.error("Couldn't store the tutorial of account {}", accountId, e);
                }
            }, thread
        );
    }

    /** Keeps the account's health, as it was when the player left the game. */
    public CompletableFuture<Void> saveHealth(long accountId, int health) {
        return CompletableFuture.runAsync(
            () -> {
                try {
                    store.storeHealth(accountId, health);
                }
                catch (SQLException e) {
                    log.error("Couldn't store the health of account {}", accountId, e);
                }
            }, thread
        );
    }

    static boolean looksLikeSave(byte[] data) {
        return inflate(data).filter(
                bytes -> bytes.length >= SQLITE_HEADER.length && Arrays.equals(bytes, 0, SQLITE_HEADER.length, SQLITE_HEADER, 0, SQLITE_HEADER.length))
            .isPresent();
    }

    /** @return the save unpacked; nothing when it isn't compressed whole or unpacks too large */
    static Optional<byte[]> inflate(byte[] data) {
        var inflater = new Inflater();
        try {
            inflater.setInput(data);
            var out = new ByteArrayOutputStream();
            var buffer = new byte[8192];
            while (! inflater.finished()) {
                var read = inflater.inflate(buffer);
                if (read == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
                    return Optional.empty();
                }
                out.write(buffer, 0, read);
                if (out.size() > MAX_SAVE_INFLATED_BYTES) {
                    return Optional.empty();
                }
            }
            return Optional.of(out.toByteArray());
        }
        catch (DataFormatException e) {
            return Optional.empty();
        }
        finally {
            inflater.end();
        }
    }

    /** Finishes the saves already asked for, then closes the database. */
    @Override
    public void close() {
        thread.shutdown();
        try {
            if (! thread.awaitTermination(10, TimeUnit.SECONDS)) {
                log.warn("Gave up waiting for the accounts thread; the last saves may be lost");
                thread.shutdownNow();
            }
        }
        catch (InterruptedException e) {
            Thread.currentThread()
                .interrupt();
            thread.shutdownNow();
        }
        try {
            store.close();
        }
        catch (SQLException e) {
            log.error("Couldn't close the accounts database", e);
        }
    }
}
