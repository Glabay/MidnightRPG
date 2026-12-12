package dev.midnightcoder.rpg.entity.mob.player;

import dev.midnightcoder.cache.model.SkillRecipeDefinition;
import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.rpg.content.shop.Shop;
import dev.midnightcoder.rpg.dialogue.DialogueSession;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * What one player has open: a conversation, the bank or a shop, and any question waiting on an answer, such as
 * how many to withdraw or what to make.
 *
 * <p>The rules keep this, not the screen, so they can check every answer the player sends: an amount with no
 * question asked, or a pick from a menu that was never offered, is ignored. Everything the player should see goes
 * out as a {@link ClientEvent}.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class PlayerInterfaces {

    /** A window that stays open beside the backpack while the player stays near whoever opened it. */
    public sealed interface Window {
        /** @return who opened the window, if anyone did */
        Optional<NPC> owner();

        record Bank(NPC banker) implements Window {
            @Override
            public Optional<NPC> owner() {
                return Optional.ofNullable(banker);
            }
        }

        record ShopWindow(Shop shop, NPC shopkeeper) implements Window {
            @Override
            public Optional<NPC> owner() {
                return Optional.ofNullable(shopkeeper);
            }
        }
    }

    private record MakeOffer(List<SkillRecipeDefinition> recipes, Consumer<SkillRecipeDefinition> onChoose) {
    }

    /** Null until a screen or connection is attached; events sent before then wait in {@link #pending}. */
    private Consumer<ClientEvent> client;
    private final List<ClientEvent> pending = new ArrayList<>();
    private Window window;
    private DialogueSession dialogue;
    private IntConsumer pendingAmount;
    private MakeOffer makeOffer;

    /** @param client where this player's events go: the local screen, or a connection on a server */
    public void setClient(Consumer<ClientEvent> client) {
        this.client = Objects.requireNonNull(client);
        pending.forEach(client);
        pending.clear();
    }

    public void send(ClientEvent event) {
        if (client == null) {
            pending.add(event);
            return;
        }
        client.accept(event);
    }

    public void showInfo(String title, String... lines) {
        send(new ClientEvent.InfoShown(title, List.of(lines)));
    }

    public void openBank(NPC banker) {
        pendingAmount = null;
        window = new Window.Bank(banker);
        send(new ClientEvent.BankOpened());
    }

    public void openShop(Shop shop, NPC shopkeeper) {
        pendingAmount = null;
        window = new Window.ShopWindow(Objects.requireNonNull(shop), shopkeeper);
        send(new ClientEvent.ShopOpened(shop.getDefinition().getName()));
    }

    /** Closes the bank or shop, if one is open, and drops any amount it was asking for. */
    public void closeWindow() {
        if (window == null) {
            return;
        }
        window = null;
        pendingAmount = null;
        send(new ClientEvent.WindowClosed());
    }

    public Optional<Window> getWindow() {
        return Optional.ofNullable(window);
    }

    public boolean isBankOpen() {
        return window instanceof Window.Bank;
    }

    public Optional<Shop> getOpenShop() {
        return window instanceof Window.ShopWindow(var shop, var _) ? Optional.of(shop) : Optional.empty();
    }

    /**
     * Asks the player how many; the answer goes to {@code onAnswer} once, through {@link #submitAmount}.
     */
    public void requestAmount(IntConsumer onAnswer) {
        pendingAmount = Objects.requireNonNull(onAnswer);
        send(new ClientEvent.AmountRequested());
    }

    /**
     * @return true when an amount was being asked for and the answer was used
     */
    public boolean submitAmount(int amount) {
        var answer = pendingAmount;
        pendingAmount = null;
        if (answer == null || amount <= 0) {
            return false;
        }
        answer.accept(amount);
        return true;
    }

    public void cancelAmount() {
        pendingAmount = null;
    }

    public boolean isAwaitingAmount() {
        return pendingAmount != null;
    }

    /**
     * Offers things to make; the player's pick goes to {@code onChoose} once, through {@link #chooseMake}.
     */
    public void offerMake(String verb, List<SkillRecipeDefinition> recipes, Consumer<SkillRecipeDefinition> onChoose) {
        makeOffer = new MakeOffer(List.copyOf(recipes), Objects.requireNonNull(onChoose));
        send(new ClientEvent.MakeMenuShown(verb, recipes));
    }

    /**
     * @param index the pick's place in the list that was offered
     * @return true when something was on offer at that place and it was chosen
     */
    public boolean chooseMake(int index) {
        var offer = makeOffer;
        makeOffer = null;
        if (offer == null || index < 0 || index >= offer.recipes().size()) {
            return false;
        }
        offer.onChoose().accept(offer.recipes().get(index));
        return true;
    }

    public Optional<DialogueSession> getDialogue() {
        return Optional.ofNullable(dialogue);
    }

    public void startDialogue(DialogueSession session) {
        this.dialogue = Objects.requireNonNull(session);
    }

    /** Ends the conversation, if there is one, and closes the dialogue box. */
    public void endDialogue() {
        if (dialogue == null) {
            return;
        }
        dialogue = null;
        send(new ClientEvent.DialogueClosed());
    }

    /** Closes everything, as when the player changes region or logs out. */
    public void closeAll() {
        closeWindow();
        endDialogue();
        pendingAmount = null;
        makeOffer = null;
    }
}
