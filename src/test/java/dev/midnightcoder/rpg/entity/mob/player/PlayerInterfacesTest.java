package dev.midnightcoder.rpg.entity.mob.player;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.cache.model.ShopDefinition;
import dev.midnightcoder.cache.model.SkillRecipeDefinition;
import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.rpg.content.shop.Shop;
import dev.midnightcoder.shared.item.ItemId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests that a player's answers are only used when the rules asked for them.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("PlayerInterfaces")
class PlayerInterfacesTest {
    private final List<ClientEvent> sent = new ArrayList<>();
    private final List<Integer> answers = new ArrayList<>();
    private PlayerInterfaces interfaces;

    @BeforeEach
    void setUp() {
        interfaces = new PlayerInterfaces();
        interfaces.setClient(sent::add);
    }

    private static Shop shop() {
        var coins = new ItemDefinition(ItemId.COINS);
        coins.setStackable(true);
        var definition = new ShopDefinition(0);
        definition.setName("Test shop");
        definition.setStock("");
        return new Shop(definition, _ -> coins);
    }

    @Test
    @DisplayName("events sent before a screen is attached reach it, in order, once it is")
    void holdsEventsUntilAttached() {
        var late = new PlayerInterfaces();
        late.send(new ClientEvent.MessageShown("Welcome"));
        late.showInfo("Pokey", "Hello");
        var received = new ArrayList<ClientEvent>();
        late.setClient(received::add);
        late.send(new ClientEvent.MessageShown("After"));
        assertEquals(List.of(new ClientEvent.MessageShown("Welcome"), new ClientEvent.InfoShown("Pokey", List.of("Hello")),
            new ClientEvent.MessageShown("After")), received);
    }

    @Test
    @DisplayName("an amount is used once, and only when one was asked for")
    void amountOnlyWhenAsked() {
        assertFalse(interfaces.submitAmount(5), "nothing was asked");
        interfaces.requestAmount(answers::add);
        assertEquals(List.of(new ClientEvent.AmountRequested()), sent);
        assertTrue(interfaces.submitAmount(5));
        assertFalse(interfaces.submitAmount(7), "the question was already answered");
        assertEquals(List.of(5), answers);
    }

    @Test
    @DisplayName("an amount of zero or less is refused and ends the question")
    void nonPositiveAmount() {
        interfaces.requestAmount(answers::add);
        assertFalse(interfaces.submitAmount(0));
        assertFalse(interfaces.isAwaitingAmount());
        assertTrue(answers.isEmpty());
    }

    @Test
    @DisplayName("closing the bank drops the amount it was asking for")
    void closingWindowDropsAmount() {
        interfaces.openBank(null);
        interfaces.requestAmount(answers::add);
        interfaces.closeWindow();
        assertFalse(interfaces.submitAmount(3));
        assertFalse(interfaces.isBankOpen());
        assertEquals(new ClientEvent.WindowClosed(), sent.getLast());
    }

    @Test
    @DisplayName("the bank and a shop replace each other")
    void oneWindowAtATime() {
        interfaces.openBank(null);
        assertTrue(interfaces.isBankOpen());
        var shop = shop();
        interfaces.openShop(shop, null);
        assertFalse(interfaces.isBankOpen());
        assertSame(shop, interfaces.getOpenShop().orElseThrow());
        assertEquals(new ClientEvent.ShopOpened(shop.getDefinition().getName()), sent.getLast());
    }

    @Test
    @DisplayName("closing with nothing open tells the screen nothing")
    void closeWithNothingOpen() {
        interfaces.closeWindow();
        interfaces.endDialogue();
        assertTrue(sent.isEmpty());
    }

    @Test
    @DisplayName("a pick from the make menu must be one that was offered")
    void makeOnlyWhatWasOffered() {
        var chosen = new ArrayList<SkillRecipeDefinition>();
        var offered = List.of(new SkillRecipeDefinition(1), new SkillRecipeDefinition(2));
        assertFalse(interfaces.chooseMake(0), "nothing was offered");

        interfaces.offerMake("Smith", offered, chosen::add);
        assertFalse(interfaces.chooseMake(2), "only two were offered");
        assertFalse(interfaces.chooseMake(1), "a bad pick ends the offer");

        interfaces.offerMake("Smith", offered, chosen::add);
        assertTrue(interfaces.chooseMake(1));
        assertEquals(List.of(offered.get(1)), chosen);
    }
}
