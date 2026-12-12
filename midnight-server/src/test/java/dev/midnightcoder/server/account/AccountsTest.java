package dev.midnightcoder.server.account;

import dev.midnightcoder.server.item.StoredItem;
import dev.midnightcoder.server.skill.StoredSkill;
import dev.midnightcoder.server.tutorial.StoredTutorial;
import dev.midnightcoder.server.world.StoredPlace;
import dev.midnightcoder.shared.tutorial.TutorialStep;
import dev.midnightcoder.shared.world.RegionId;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.inventory.ContainerKind;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.zip.Deflater;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
class AccountsTest {
    @TempDir
    Path folder;
    private AccountStore store;
    private Accounts accounts;

    @BeforeEach
    void open() throws Exception {
        store = AccountStore.open(folder.resolve("data/accounts.db"));
        accounts = new Accounts(store, 1000);
    }

    @AfterEach
    void close() {
        accounts.close();
    }

    @Test
    @DisplayName("a new account logs straight in, and its name is taken in any case or spacing")
    void register() {
        var loggedIn = assertInstanceOf(LoginOutcome.LoggedIn.class, accounts.register("Iron Man", "correct horse").join());
        assertEquals("Iron Man", loggedIn.username());
        assertTrue(loggedIn.newAccount());
        assertEquals(0, loggedIn.save().length);
        assertEquals(new LoginOutcome.Refused("That username is taken."), accounts.register("iron_MAN", "another one").join());
    }

    @Test
    @DisplayName("bad names and short passwords are refused before anything is stored")
    void badRegistration() throws Exception {
        assertInstanceOf(LoginOutcome.Refused.class, accounts.register("Zez!ma", "correct horse").join());
        assertInstanceOf(LoginOutcome.Refused.class, accounts.register("Zezima", "short").join());
        assertTrue(store.find("Zezima").isEmpty());
    }

    @Test
    @DisplayName("logging in takes the right password, in the name's any case")
    void login() {
        var registered = (LoginOutcome.LoggedIn) accounts.register("Zezima", "correct horse").join();
        var loggedIn = assertInstanceOf(LoginOutcome.LoggedIn.class, accounts.login("ZEZIMA", "correct horse").join());
        assertEquals(registered.accountId(), loggedIn.accountId());
        assertEquals("Zezima", loggedIn.username(), "the name shows as it was registered");
        assertFalse(loggedIn.newAccount());
        assertEquals(new LoginOutcome.WrongDetails("zezima"), accounts.login("Zezima", "wrong horse").join());
        assertEquals(new LoginOutcome.WrongDetails("nobody"), accounts.login("Nobody", "correct horse").join(),
            "an unknown name is refused just like a wrong password");
    }

    @Test
    @DisplayName("an account's items are kept, replaced whole, and come back at login")
    void items() {
        var registered = (LoginOutcome.LoggedIn) accounts.register("Zezima", "correct horse").join();
        assertEquals(List.of(), registered.items());
        var first = List.of(new StoredItem(ContainerKind.BACKPACK, 0, 74, 25), new StoredItem(ContainerKind.BANK, 0, 10, 3));
        accounts.saveItems(registered.accountId(), first).join();
        var second = List.of(new StoredItem(ContainerKind.BACKPACK, 3, 74, 20), new StoredItem(ContainerKind.EQUIPMENT, 3, 15, 1));
        accounts.saveItems(registered.accountId(), second).join();

        var loggedIn = (LoginOutcome.LoggedIn) accounts.login("Zezima", "correct horse").join();
        assertEquals(Set.copyOf(second), Set.copyOf(loggedIn.items()));
    }

    @Test
    @DisplayName("an account's experience is kept, and comes back at the next login")
    void skills() {
        var registered = (LoginOutcome.LoggedIn) accounts.register("Zezima", "correct horse").join();
        assertEquals(List.of(), registered.skills());
        accounts.saveSkills(registered.accountId(), List.of(new StoredSkill(SkillType.ATTACK, 500))).join();
        var kept = List.of(new StoredSkill(SkillType.ATTACK, 900), new StoredSkill(SkillType.WOODCUTTING, 25));
        accounts.saveSkills(registered.accountId(), kept).join();

        var loggedIn = (LoginOutcome.LoggedIn) accounts.login("Zezima", "correct horse").join();
        assertEquals(Set.copyOf(kept), Set.copyOf(loggedIn.skills()));
    }

    @Test
    @DisplayName("a banned account can't log in")
    void banned() throws Exception {
        var registered = (LoginOutcome.LoggedIn) accounts.register("Zezima", "correct horse").join();
        store.setBanned(registered.accountId(), true);
        assertEquals(new LoginOutcome.Refused("This account has been banned."), accounts.login("Zezima", "correct horse").join());
    }

    @Test
    @DisplayName("a save is kept with its account and comes back at the next login")
    void saves() {
        var registered = (LoginOutcome.LoggedIn) accounts.register("Zezima", "correct horse").join();
        var save = save("first");
        accounts.save(registered.accountId(), save).join();
        accounts.save(registered.accountId(), new byte[]{1, 2, 3}).join();
        var loggedIn = (LoginOutcome.LoggedIn) accounts.login("Zezima", "correct horse").join();
        assertArrayEquals(save, loggedIn.save(), "something that isn't a save doesn't replace one");
    }

    @Test
    @DisplayName("tutorial progress is first taken from the save, then kept by the server, which wins from then on")
    void tutorial() throws Exception {
        var registered = (LoginOutcome.LoggedIn) accounts.register("Zezima", "correct horse").join();
        assertEquals(Optional.empty(), registered.tutorial());
        accounts.save(registered.accountId(), tutorialSave(TutorialStep.CATCH_FISH)).join();

        var fromSave = new StoredTutorial(TutorialStep.CATCH_FISH, true, false);
        assertEquals(Optional.of(fromSave), ((LoginOutcome.LoggedIn) accounts.login("Zezima", "correct horse").join()).tutorial());
        assertEquals(Optional.of(fromSave), store.loadTutorial(registered.accountId()));

        var kept = new StoredTutorial(TutorialStep.COOK_FISH, false, false);
        accounts.saveTutorial(registered.accountId(), kept).join();
        assertEquals(Optional.of(kept), ((LoginOutcome.LoggedIn) accounts.login("Zezima", "correct horse").join()).tutorial());
    }

    /** A compressed save, as the game makes them, whose tutorial is on the step, briefed, standing in Highmoor at (44, 60). */
    private byte[] tutorialSave(TutorialStep step) throws Exception {
        var file = folder.resolve("player.db");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE tutorial (id INT PRIMARY KEY, step TEXT, briefed INT, complete INT)");
            statement.execute("INSERT INTO tutorial VALUES (1, '%s', 1, 0)".formatted(step.name()));
            statement.execute("CREATE TABLE location (id INT NOT NULL PRIMARY KEY, region_id INT NOT NULL)");
            statement.execute("INSERT INTO location VALUES (1, %d)".formatted(RegionId.HIGHMOOR));
            statement.execute("CREATE TABLE position (x INT NOT NULL DEFAULT 0, y INT NOT NULL DEFAULT 0)");
            statement.execute("INSERT INTO position VALUES (%d, %d)".formatted(44 * 32, 60 * 32));
        }
        return deflate(Files.readAllBytes(file));
    }

    @Test
    @DisplayName("a player's place is first taken from the save, in tiles, then kept by the server")
    void place() throws Exception {
        var registered = (LoginOutcome.LoggedIn) accounts.register("Zezima", "correct horse").join();
        assertEquals(Optional.empty(), registered.place());
        accounts.save(registered.accountId(), tutorialSave(TutorialStep.CATCH_FISH)).join();

        var fromSave = new StoredPlace(RegionId.HIGHMOOR, new TilePoint(44, 60));
        assertEquals(Optional.of(fromSave), ((LoginOutcome.LoggedIn) accounts.login("Zezima", "correct horse").join()).place());

        var kept = new StoredPlace(RegionId.TUTORIAL_ISLAND, new TilePoint(3, 4));
        accounts.savePlace(registered.accountId(), kept).join();
        assertEquals(Optional.of(kept), ((LoginOutcome.LoggedIn) accounts.login("Zezima", "correct horse").join()).place());
    }

    @Test
    @DisplayName("a friend is found by name and kept with the account; one that doesn't exist isn't")
    void friends() throws Exception {
        var alice = (LoginOutcome.LoggedIn) accounts.register("Alice", "correct horse").join();
        var bob = (LoginOutcome.LoggedIn) accounts.register("Bob Smith", "correct horse").join();
        assertEquals(Optional.of(new Friend(bob.accountId(), "Bob Smith")), accounts.addFriend(alice.accountId(), "bob_smith").join());
        assertEquals(Optional.empty(), accounts.addFriend(alice.accountId(), "Nobody").join());
        assertEquals(List.of(new Friend(bob.accountId(), "Bob Smith")),
            ((LoginOutcome.LoggedIn) accounts.login("Alice", "correct horse").join()).friends());

        accounts.removeFriend(alice.accountId(), bob.accountId()).join();
        assertEquals(List.of(), ((LoginOutcome.LoggedIn) accounts.login("Alice", "correct horse").join()).friends());
    }

    @Test
    @DisplayName("a muted account logs in muted; a new one isn't")
    void muted() throws Exception {
        var registered = (LoginOutcome.LoggedIn) accounts.register("Zezima", "correct horse").join();
        assertFalse(registered.muted());
        store.setMuted(registered.accountId(), true);
        assertTrue(((LoginOutcome.LoggedIn) accounts.login("Zezima", "correct horse").join()).muted());
    }

    @Test
    @DisplayName("only compressed SQLite files of a sane size count as saves")
    void looksLikeSave() {
        assertTrue(Accounts.looksLikeSave(save("ok")));
        assertFalse(Accounts.looksLikeSave(new byte[]{1, 2, 3}));
        assertFalse(Accounts.looksLikeSave(deflate("not a database".getBytes(StandardCharsets.US_ASCII))));
        assertFalse(Accounts.looksLikeSave(deflate(new byte[9 * 1024 * 1024])), "a compression bomb is refused");
    }

    /** A compressed file that starts as SQLite files do. */
    static byte[] save(String content) {
        return deflate(("SQLite format 3\0" + content).getBytes(StandardCharsets.US_ASCII));
    }

    static byte[] deflate(byte[] bytes) {
        var deflater = new Deflater();
        deflater.setInput(bytes);
        deflater.finish();
        var out = new ByteArrayOutputStream();
        var buffer = new byte[8192];
        while (!deflater.finished()) {
            out.write(buffer, 0, deflater.deflate(buffer));
        }
        deflater.end();
        return out.toByteArray();
    }
}
