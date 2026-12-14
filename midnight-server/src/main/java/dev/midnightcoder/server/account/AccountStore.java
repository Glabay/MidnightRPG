package dev.midnightcoder.server.account;

import dev.midnightcoder.server.item.StoredItem;
import dev.midnightcoder.server.skill.StoredSkill;
import dev.midnightcoder.server.tutorial.StoredTutorial;
import dev.midnightcoder.server.world.StoredPlace;
import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.tutorial.TutorialStep;
import dev.midnightcoder.shared.world.TilePoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.*;

/**
 * The accounts database: each account's name, password hash and saved game. One connection, used only by the
 * accounts thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class AccountStore implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(AccountStore.class);
    private static final String SQLITE_UNIQUE_CONSTRAINT = "SQLITE_CONSTRAINT_UNIQUE";
    private final Connection connection;

    private AccountStore(Connection connection) {
        this.connection = connection;
    }

    public static AccountStore open(Path file) throws IOException, SQLException {
        var folder = file.toAbsolutePath()
            .getParent();
        if (folder != null) {
            Files.createDirectories(folder);
        }
        var connection = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
        try (var statement = connection.createStatement()) {
            statement.execute("""
                              CREATE TABLE IF NOT EXISTS accounts (
                                  id INTEGER PRIMARY KEY AUTOINCREMENT,
                                  username TEXT NOT NULL,
                                  username_key TEXT NOT NULL UNIQUE,
                                  password_hash BLOB NOT NULL,
                                  salt BLOB NOT NULL,
                                  iterations INTEGER NOT NULL,
                                  created_at INTEGER NOT NULL,
                                  last_login INTEGER,
                                  banned INTEGER NOT NULL DEFAULT 0,
                                  muted INTEGER NOT NULL DEFAULT 0
                              )""");
            statement.execute("""
                              CREATE TABLE IF NOT EXISTS saves (
                                  account_id INTEGER PRIMARY KEY REFERENCES accounts(id),
                                  data BLOB NOT NULL,
                                  saved_at INTEGER NOT NULL
                              )""");
            statement.execute("""
                              CREATE TABLE IF NOT EXISTS items (
                                  account_id INTEGER NOT NULL REFERENCES accounts(id),
                                  container TEXT NOT NULL,
                                  slot INTEGER NOT NULL,
                                  item_id INTEGER NOT NULL,
                                  amount INTEGER NOT NULL,
                                  PRIMARY KEY (account_id, container, slot)
                              )""");
            statement.execute("""
                              CREATE TABLE IF NOT EXISTS skills (
                                  account_id INTEGER NOT NULL REFERENCES accounts(id),
                                  skill TEXT NOT NULL,
                                  experience INTEGER NOT NULL,
                                  PRIMARY KEY (account_id, skill)
                              )""");
            statement.execute("""
                              CREATE TABLE IF NOT EXISTS health (
                                  account_id INTEGER PRIMARY KEY REFERENCES accounts(id),
                                  current INTEGER NOT NULL
                              )""");
            statement.execute("""
                              CREATE TABLE IF NOT EXISTS friends (
                                  account_id INTEGER NOT NULL REFERENCES accounts(id),
                                  friend_id INTEGER NOT NULL REFERENCES accounts(id),
                                  PRIMARY KEY (account_id, friend_id)
                              )""");
            statement.execute("""
                              CREATE TABLE IF NOT EXISTS places (
                                  account_id INTEGER PRIMARY KEY REFERENCES accounts(id),
                                  region INTEGER NOT NULL,
                                  x INTEGER NOT NULL,
                                  y INTEGER NOT NULL
                              )""");
            statement.execute("""
                              CREATE TABLE IF NOT EXISTS tutorial (
                                  account_id INTEGER PRIMARY KEY REFERENCES accounts(id),
                                  step TEXT NOT NULL,
                                  briefed INTEGER NOT NULL,
                                  complete INTEGER NOT NULL
                              )""");
        }
        catch (SQLException e) {
            connection.close();
            throw e;
        }
        return new AccountStore(connection);
    }

    /** @return the new account, or nothing when the name is taken */
    public Optional<Account> create(String username, byte[] passwordHash, byte[] salt, int iterations) throws SQLException {
        try (
            var insert = connection.prepareStatement("""
                                                     INSERT INTO accounts (username, username_key, password_hash, salt, iterations, created_at, last_login)
                                                     VALUES (?, ?, ?, ?, ?, ?, ?)""")
        ) {
            var now = Instant.now()
                .getEpochSecond();
            insert.setString(1, username);
            insert.setString(2, Usernames.key(username));
            insert.setBytes(3, passwordHash);
            insert.setBytes(4, salt);
            insert.setInt(5, iterations);
            insert.setLong(6, now);
            insert.setLong(7, now);
            insert.executeUpdate();
        }
        catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage()
                .contains(SQLITE_UNIQUE_CONSTRAINT)) {
                return Optional.empty();
            }
            throw e;
        }
        return find(username);
    }

    public Optional<Account> find(String username) throws SQLException {
        try (
            var select = connection.prepareStatement("""
                                                     SELECT id, username, password_hash, salt, iterations, banned, muted FROM accounts WHERE username_key = ?""")
        ) {
            select.setString(1, Usernames.key(username));
            try (var row = select.executeQuery()) {
                return row.next()
                    ? Optional.of(account(row))
                    : Optional.empty();
            }
        }
    }

    public void recordLogin(long accountId) throws SQLException {
        try (var update = connection.prepareStatement("UPDATE accounts SET last_login = ? WHERE id = ?")) {
            update.setLong(
                1, Instant.now()
                    .getEpochSecond()
            );
            update.setLong(2, accountId);
            update.executeUpdate();
        }
    }

    public void setBanned(long accountId, boolean banned) throws SQLException {
        try (var update = connection.prepareStatement("UPDATE accounts SET banned = ? WHERE id = ?")) {
            update.setInt(
                1, banned
                    ? 1
                    : 0
            );
            update.setLong(2, accountId);
            update.executeUpdate();
        }
    }

    /** Stops or lets the account chat; it takes effect at its next login. */
    public void setMuted(long accountId, boolean muted) throws SQLException {
        try (var update = connection.prepareStatement("UPDATE accounts SET muted = ? WHERE id = ?")) {
            update.setInt(
                1, muted
                    ? 1
                    : 0
            );
            update.setLong(2, accountId);
            update.executeUpdate();
        }
    }

    /** @return the account's saved game, compressed; empty when it has none */
    public byte[] loadSave(long accountId) throws SQLException {
        try (var select = connection.prepareStatement("SELECT data FROM saves WHERE account_id = ?")) {
            select.setLong(1, accountId);
            try (var row = select.executeQuery()) {
                return row.next()
                    ? row.getBytes(1)
                    : new byte[0];
            }
        }
    }

    public void storeSave(long accountId, byte[] data) throws SQLException {
        try (
            var upsert = connection.prepareStatement("""
                                                     INSERT INTO saves (account_id, data, saved_at) VALUES (?, ?, ?)
                                                     ON CONFLICT (account_id) DO UPDATE SET data = excluded.data, saved_at = excluded.saved_at""")
        ) {
            upsert.setLong(1, accountId);
            upsert.setBytes(2, data);
            upsert.setLong(
                3, Instant.now()
                    .getEpochSecond()
            );
            upsert.executeUpdate();
        }
    }

    /** @return the account's items, in no particular order; none for an account that never had any stored */
    public List<StoredItem> loadItems(long accountId) throws SQLException {
        try (var select = connection.prepareStatement("SELECT container, slot, item_id, amount FROM items WHERE account_id = ?")) {
            select.setLong(1, accountId);
            try (var row = select.executeQuery()) {
                var items = new ArrayList<StoredItem>();
                while (row.next()) {
                    items.add(new StoredItem(
                        ContainerKind.valueOf(row.getString("container")), row.getInt("slot"), row.getInt("item_id"),
                                             row.getInt("amount")
                    ));
                }
                return items;
            }
        }
    }

    /** Replaces the account's items with these, all at once or not at all. */
    public void storeItems(long accountId, List<StoredItem> items) throws SQLException {
        connection.setAutoCommit(false);
        try (
            var delete = connection.prepareStatement("DELETE FROM items WHERE account_id = ?");
            var insert = connection.prepareStatement("INSERT INTO items (account_id, container, slot, item_id, amount) VALUES (?, ?, ?, ?, ?)")
        ) {
            delete.setLong(1, accountId);
            delete.executeUpdate();
            for (var item : items) {
                insert.setLong(1, accountId);
                insert.setString(
                    2, item.container()
                        .name()
                );
                insert.setInt(3, item.slot());
                insert.setInt(4, item.itemId());
                insert.setInt(5, item.amount());
                insert.addBatch();
            }
            insert.executeBatch();
            connection.commit();
        }
        catch (SQLException e) {
            connection.rollback();
            throw e;
        }
        finally {
            connection.setAutoCommit(true);
        }
    }

    /** @return the account's experience in each skill it has stored; skills it never had stored are left out */
    public List<StoredSkill> loadSkills(long accountId) throws SQLException {
        try (var select = connection.prepareStatement("SELECT skill, experience FROM skills WHERE account_id = ?")) {
            select.setLong(1, accountId);
            try (var row = select.executeQuery()) {
                var skills = new ArrayList<StoredSkill>();
                while (row.next()) {
                    var skill = row.getString("skill");
                    try {
                        skills.add(new StoredSkill(SkillType.valueOf(skill), row.getInt("experience")));
                    }
                    catch (IllegalArgumentException e) {
                        log.warn("Account {} has experience in {}, which isn't a skill any more", accountId, skill);
                    }
                }
                return skills;
            }
        }
    }

    /** Replaces the account's skills with these, all at once or not at all. */
    public void storeSkills(long accountId, List<StoredSkill> skills) throws SQLException {
        connection.setAutoCommit(false);
        try (
            var delete = connection.prepareStatement("DELETE FROM skills WHERE account_id = ?");
            var insert = connection.prepareStatement("INSERT INTO skills (account_id, skill, experience) VALUES (?, ?, ?)")
        ) {
            delete.setLong(1, accountId);
            delete.executeUpdate();
            for (var skill : skills) {
                insert.setLong(1, accountId);
                insert.setString(
                    2, skill.skill()
                        .name()
                );
                insert.setInt(3, skill.experience());
                insert.addBatch();
            }
            insert.executeBatch();
            connection.commit();
        }
        catch (SQLException e) {
            connection.rollback();
            throw e;
        }
        finally {
            connection.setAutoCommit(true);
        }
    }

    /** @return the account's health when it last left the game; empty if it never did */
    public OptionalInt loadHealth(long accountId) throws SQLException {
        try (var select = connection.prepareStatement("SELECT current FROM health WHERE account_id = ?")) {
            select.setLong(1, accountId);
            try (var row = select.executeQuery()) {
                return row.next()
                    ? OptionalInt.of(row.getInt("current"))
                    : OptionalInt.empty();
            }
        }
    }

    public void storeHealth(long accountId, int health) throws SQLException {
        try (
            var upsert = connection.prepareStatement(
                "INSERT INTO health (account_id, current) VALUES (?, ?) ON CONFLICT(account_id) DO UPDATE SET current = excluded.current")
        ) {
            upsert.setLong(1, accountId);
            upsert.setInt(2, health);
            upsert.executeUpdate();
        }
    }

    /** @return the accounts on the account's friends list */
    public List<Friend> loadFriends(long accountId) throws SQLException {
        try (
            var select = connection.prepareStatement("""
                                                     SELECT accounts.id, accounts.username FROM friends JOIN accounts ON accounts.id = friends.friend_id
                                                     WHERE friends.account_id = ?""")
        ) {
            select.setLong(1, accountId);
            try (var row = select.executeQuery()) {
                var friends = new ArrayList<Friend>();
                while (row.next()) {
                    friends.add(new Friend(row.getLong("id"), row.getString("username")));
                }
                return friends;
            }
        }
    }

    public void addFriend(long accountId, long friendId) throws SQLException {
        try (var insert = connection.prepareStatement("INSERT OR IGNORE INTO friends (account_id, friend_id) VALUES (?, ?)")) {
            insert.setLong(1, accountId);
            insert.setLong(2, friendId);
            insert.executeUpdate();
        }
    }

    public void removeFriend(long accountId, long friendId) throws SQLException {
        try (var delete = connection.prepareStatement("DELETE FROM friends WHERE account_id = ? AND friend_id = ?")) {
            delete.setLong(1, accountId);
            delete.setLong(2, friendId);
            delete.executeUpdate();
        }
    }

    /** @return where the account's player last stood; empty if the server never kept it */
    public Optional<StoredPlace> loadPlace(long accountId) throws SQLException {
        try (var select = connection.prepareStatement("SELECT region, x, y FROM places WHERE account_id = ?")) {
            select.setLong(1, accountId);
            try (var row = select.executeQuery()) {
                return row.next()
                    ? Optional.of(new StoredPlace(row.getInt("region"), new TilePoint(row.getInt("x"), row.getInt("y"))))
                    : Optional.empty();
            }
        }
    }

    public void storePlace(long accountId, StoredPlace place) throws SQLException {
        try (
            var upsert = connection.prepareStatement("""
                                                     INSERT INTO places (account_id, region, x, y) VALUES (?, ?, ?, ?)
                                                     ON CONFLICT(account_id) DO UPDATE SET region = excluded.region, x = excluded.x, y = excluded.y""")
        ) {
            upsert.setLong(1, accountId);
            upsert.setInt(2, place.regionId());
            upsert.setInt(
                3, place.tile()
                    .x()
            );
            upsert.setInt(
                4, place.tile()
                    .y()
            );
            upsert.executeUpdate();
        }
    }

    /** @return the account's tutorial progress; empty if the server never kept it */
    public Optional<StoredTutorial> loadTutorial(long accountId) throws SQLException {
        try (var select = connection.prepareStatement("SELECT step, briefed, complete FROM tutorial WHERE account_id = ?")) {
            select.setLong(1, accountId);
            try (var row = select.executeQuery()) {
                if (! row.next()) {
                    return Optional.empty();
                }
                var step = row.getString("step");
                if (Arrays.stream(TutorialStep.values())
                    .noneMatch(known -> known.name()
                        .equals(step))) {
                    log.warn("Account {} has tutorial step '{}', which no longer exists; starting it over", accountId, step);
                    return Optional.empty();
                }
                return Optional.of(new StoredTutorial(TutorialStep.valueOf(step), row.getInt("briefed") == 1, row.getInt("complete") == 1));
            }
        }
    }

    public void storeTutorial(long accountId, StoredTutorial tutorial) throws SQLException {
        try (
            var upsert = connection.prepareStatement("""
                                                     INSERT INTO tutorial (account_id, step, briefed, complete) VALUES (?, ?, ?, ?)
                                                     ON CONFLICT(account_id) DO UPDATE SET step = excluded.step, briefed = excluded.briefed,
                                                     complete = excluded.complete""")
        ) {
            upsert.setLong(1, accountId);
            upsert.setString(
                2, tutorial.step()
                    .name()
            );
            upsert.setInt(
                3, tutorial.briefed()
                    ? 1
                    : 0
            );
            upsert.setInt(
                4, tutorial.complete()
                    ? 1
                    : 0
            );
            upsert.executeUpdate();
        }
    }

    private static Account account(ResultSet row) throws SQLException {
        return new Account(
            row.getLong("id"), row.getString("username"), row.getBytes("password_hash"), row.getBytes("salt"),
                           row.getInt("iterations"), row.getInt("banned") != 0, row.getInt("muted") != 0
        );
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
