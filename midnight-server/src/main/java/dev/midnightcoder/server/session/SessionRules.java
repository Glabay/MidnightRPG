package dev.midnightcoder.server.session;

import dev.midnightcoder.server.GameData;
import dev.midnightcoder.server.ServerConfig;
import dev.midnightcoder.server.account.Accounts;
import dev.midnightcoder.server.account.LoginOutcome;
import dev.midnightcoder.server.cache.CacheTransfer;
import dev.midnightcoder.server.cache.ServerCache;
import dev.midnightcoder.server.chat.ChatRules;
import dev.midnightcoder.server.chat.FriendRules;
import dev.midnightcoder.server.combat.CombatRules;
import dev.midnightcoder.server.dialogue.DialogueRules;
import dev.midnightcoder.server.item.ItemRules;
import dev.midnightcoder.server.npc.NpcRules;
import dev.midnightcoder.server.object.ObjectRules;
import dev.midnightcoder.server.skill.SkillRules;
import dev.midnightcoder.server.skill.SkillingRules;
import dev.midnightcoder.server.tutorial.TutorialRules;
import dev.midnightcoder.server.window.WindowRules;
import dev.midnightcoder.server.world.WorldRules;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.Protocol;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Optional;
import java.util.Random;
import java.util.function.ToIntFunction;

/**
 * What the server does with each packet in each state, run on the game thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class SessionRules {
    private static final Logger log = LoggerFactory.getLogger(SessionRules.class);
    static final String OUT_OF_DATE = "Your game is out of date. Please download the latest version to play.";
    static final String TOO_NEW = "The server hasn't been updated for your version of the game yet. Please try again later.";
    static final String TOO_SLOW = "The connection took too long to start.";
    static final String LOGIN_TOO_SLOW = "You took too long to log in.";
    /** How long a character whose connection dropped waits in the world for the player to come back. */
    static final Duration GRACE = Duration.ofSeconds(30);
    public static final String CANT_RESUME = "Your connection was lost for too long. Please log in again.";
    public static final String STILL_FIGHTING = "Your character is still in a fight. Please try again in %d seconds.";
    static final String TOO_MANY_PACKETS = "The game sent too much too fast, so the server closed the connection.";
    static final String UPDATE_FAILED = "Your game's data didn't update correctly. Please try again.";
    /** Caps how much of a cache update one session sends per update, so one download can't hog the game thread. */
    private static final int MAX_CHUNKS_PER_UPDATE = 16;

    private final ServerConfig.Timeouts timeouts;
    private final ServerCache cache;
    private final Accounts accounts;
    private final LoginRules logins;
    private final WorldRules<Session> world;
    private final ItemRules<Session> items;
    private final SkillRules<Session> skills;
    private final NpcRules<Session> npcs;
    private final CombatRules<Session> combat;
    private final ObjectRules<Session> objects;
    private final SkillingRules<Session> skilling;
    private final WindowRules<Session> windows;
    private final TutorialRules<Session> tutorial;
    private final DialogueRules<Session> dialogues;
    private final ChatRules<Session> chat;
    private final FriendRules<Session> friends;
    private final SaveTimer saveTimer = new SaveTimer(SaveTimer.SAVE_TICKS);
    /** Closed sessions whose players stay in the world until their fight is over. */
    private final Lingering<Session> lingering = new Lingering<>(this::secondsInCombat, this::leave, System::nanoTime);
    private final ResumeTokens<Session> tokens = new ResumeTokens<>();

    public SessionRules(ServerConfig.Timeouts timeouts, ServerConfig.Limits limits, ServerCache cache, Accounts accounts, GameData data) {
        this.timeouts = timeouts;
        this.cache = cache;
        this.accounts = accounts;
        this.logins = new LoginRules(accounts, this::takeBack, limits.loginAttemptsPerMinute());
        this.tutorial = new TutorialRules<>(accounts::saveTutorial);
        this.world = new WorldRules<>(data.world(), (session, region, from, to) -> tutorial.allowsStep(session, region.id(), from, to));
        this.items = new ItemRules<>(data.items(), data.loot(), new Random());
        this.skills = new SkillRules<>();
        this.npcs = new NpcRules<>(data.world(), data.npcSpawns(), data.npcs(), new Random());
        this.combat = new CombatRules<>(npcs, data.combat(), new SessionFighters(world, items, skills, tutorial), new Random());
        this.objects = new ObjectRules<>(data.world());
        this.skilling = new SkillingRules<>(
            data.skilling(), data.items(), objects, new SessionSkillers(world, items, skills, tutorial),
                                            new Random()
        );
        // The windows start conversations and conversations open windows, so the windows find theirs when asked.
        this.windows = new WindowRules<>(npcs, data.shops(), new SessionTraders(world, items, tutorial, this::dialogues));
        this.dialogues = new DialogueRules<>(data.dialogues(), data.npcNames(), new SessionTalkers(world, tutorial, windows));
        var chatters = new SessionChatters(tutorial);
        this.chat = new ChatRules<>(world, chatters);
        this.friends = new FriendRules<>(new AccountFriends(accounts), chatters::finishedTutorial);
    }

    private DialogueRules<Session> dialogues() {
        return dialogues;
    }

    public void handle(Session session, ClientPacket packet, long nowNanos) {
        switch (packet) {
            case ClientPacket.Heartbeat _ -> {
            }
            case ClientPacket.Handshake handshake when session.state() == SessionState.HANDSHAKE -> handshake(session, handshake, nowNanos);
            case ClientPacket.CacheCheck check when session.state() == SessionState.CACHE_CHECK -> checkCache(session, check, nowNanos);
            case ClientPacket.CacheVerified verified when session.state() == SessionState.CACHE_UPDATE && session.transfer()
                .isEmpty() -> verifyCache(session, verified, nowNanos);
            case ClientPacket.Register register when session.state() == SessionState.LOGIN -> logins.register(session, register, nowNanos);
            case ClientPacket.Login login when session.state() == SessionState.LOGIN -> logins.login(session, login, nowNanos);
            case ClientPacket.Resume resume when session.state() == SessionState.LOGIN -> resume(session, resume.token(), nowNanos);
            case ClientPacket.SaveGame save when session.state() == SessionState.IN_GAME -> {
                logins.save(session, save);
                saveProgress(session);
            }
            case ClientPacket.WalkRoute walk when session.state() == SessionState.IN_GAME -> {
                skilling.stop(session);
                windows.stop(session);
                world.walk(session, walk);
            }
            case ClientPacket.ObjectOption option when session.state() == SessionState.IN_GAME -> skilling.objectOption(session, option);
            case ClientPacket.Light light when session.state() == SessionState.IN_GAME -> skilling.light(session, light);
            case ClientPacket.Make make when session.state() == SessionState.IN_GAME -> skilling.make(session, make);
            case ClientPacket.DropItem drop when session.state() == SessionState.IN_GAME -> world.presence(session)
                .ifPresent(presence -> items.drop(session, presence, drop));
            case ClientPacket.TakeGroundItem take when session.state() == SessionState.IN_GAME -> items.take(session, take);
            case ClientPacket.Equip equip when session.state() == SessionState.IN_GAME -> items.equip(session, equip, levels(session));
            case ClientPacket.Unequip unequip when session.state() == SessionState.IN_GAME -> items.unequip(session, unequip);
            case ClientPacket.ItemsChanged claim when session.state() == SessionState.IN_GAME -> items.claim(session, claim);
            case ClientPacket.Attack attack when session.state() == SessionState.IN_GAME -> {
                skilling.stop(session);
                combat.attack(session, attack);
            }
            case ClientPacket.Consume consume when session.state() == SessionState.IN_GAME -> items.consume(session, consume)
                .ifPresent(healing -> combat.heal(session, healing));
            case ClientPacket.ChooseCombatStyle choice when session.state() == SessionState.IN_GAME -> combat.chooseStyle(session, choice);
            case ClientPacket.Autocast autocast when session.state() == SessionState.IN_GAME -> combat.autocast(session, autocast);
            case ClientPacket.NpcOption option when session.state() == SessionState.IN_GAME -> {
                skilling.stop(session);
                windows.npcOption(session, option);
            }
            case ClientPacket.BankTransfer transfer when session.state() == SessionState.IN_GAME -> windows.bankTransfer(session, transfer);
            case ClientPacket.DepositBackpack _ when session.state() == SessionState.IN_GAME -> windows.depositBackpack(session);
            case ClientPacket.ShopTrade trade when session.state() == SessionState.IN_GAME -> windows.shopTrade(session, trade);
            case ClientPacket.CloseWindow _ when session.state() == SessionState.IN_GAME -> windows.close(session);
            case ClientPacket.DialogueContinue click when session.state() == SessionState.IN_GAME -> dialogues.proceed(session, click);
            case ClientPacket.DialogueChoose pick when session.state() == SessionState.IN_GAME -> dialogues.choose(session, pick);
            case ClientPacket.PublicChat said when session.state() == SessionState.IN_GAME -> chat.say(session, said.text(), nowNanos);
            case ClientPacket.PrivateMessage message when session.state() == SessionState.IN_GAME ->
                chat.whisper(session, message.to(), message.text(), nowNanos);
            case ClientPacket.AddFriend add when session.state() == SessionState.IN_GAME -> friends.add(session, add.username());
            case ClientPacket.RemoveFriend remove when session.state() == SessionState.IN_GAME -> friends.remove(session, remove.username());
            case ClientPacket.Logout _ when session.state() == SessionState.IN_GAME -> logout(session, nowNanos);
            case ClientPacket.Handshake _, ClientPacket.CacheCheck _, ClientPacket.CacheVerified _, ClientPacket.Register _, ClientPacket.Login _,
                 ClientPacket.Resume _, ClientPacket.SaveGame _, ClientPacket.Logout _, ClientPacket.WalkRoute _, ClientPacket.DropItem _,
                 ClientPacket.TakeGroundItem _, ClientPacket.Equip _, ClientPacket.Unequip _, ClientPacket.ItemsChanged _, ClientPacket.Attack _,
                 ClientPacket.ChooseCombatStyle _, ClientPacket.Autocast _, ClientPacket.Consume _, ClientPacket.ObjectOption _, ClientPacket.Light _,
                 ClientPacket.Make _, ClientPacket.NpcOption _, ClientPacket.BankTransfer _, ClientPacket.DepositBackpack _, ClientPacket.ShopTrade _,
                 ClientPacket.CloseWindow _, ClientPacket.DialogueContinue _, ClientPacket.DialogueChoose _, ClientPacket.PublicChat _,
                 ClientPacket.PrivateMessage _, ClientPacket.AddFriend _, ClientPacket.RemoveFriend _ -> refuse(session, packet);
        }
    }

    /** Acts on a login the accounts thread has finished checking. */
    public void collectLogin(Session session, long nowNanos) {
        var before = session.state();
        logins.collect(session, nowNanos);
        if (before != SessionState.IN_GAME && session.state() == SessionState.IN_GAME) {
            session.account()
                .ifPresent(account -> {
                    world.enter(session, account.username());
                    world.placeAtLogin(session, account.place());
                    items.enter(session, account.accountId(), account.newAccount(), account.items());
                    skills.enter(session, account.accountId(), account.newAccount(), account.skills());
                    combat.enter(session, account.health());
                    tutorial.enter(session, account.accountId(), account.tutorial());
                    friends.enter(session, account.accountId(), account.username(), account.friends());
                    session.send(new ServerPacket.ResumeToken(tokens.issue(session)));
                });
        }
    }

    /** Logs the player out to the login screen, unless they fought too lately. */
    private void logout(Session session, long nowNanos) {
        var seconds = combat.secondsInCombat(session);
        if (seconds > 0) {
            session.send(new ServerPacket.LogoutRefused(seconds));
            return;
        }
        tokens.forget(session);
        keepProgress(session);
        leaveWorld(session);
        logins.logout(session, nowNanos);
        session.send(new ServerPacket.LoggedOut());
    }

    /**
     * Lets go of what a closed session held, such as its account and its place in the world. A player whose
     * connection went in the middle of a fight stays in the world until it is over, so leaving can't end one.
     */
    public void forget(Session session) {
        var playing = session.state() == SessionState.IN_GAME && session.account()
            .isPresent();
        lingering.gone(
            session, playing
                ? GRACE
                : Duration.ZERO
        );
    }

    /** A new connection asks for the character its token belongs to, waiting in the world after a drop. */
    private void resume(Session session, byte[] token, long nowNanos) {
        var waiting = tokens.find(token)
            .filter(lingering::has);
        if (waiting.isEmpty()) {
            logins.refuseResume(session, CANT_RESUME);
            return;
        }
        var old = waiting.get();
        if (! refusedForFight(session, old)) {
            var username = old.account()
                .orElseThrow()
                .username();
            lingering.leaveNow(old);
            logins.resume(session, username, nowNanos);
        }
    }

    /** A player logged in to an account already in the game: they get the character if it's only waiting. */
    private boolean takeBack(Session session, LoginOutcome.LoggedIn account, long nowNanos) {
        var waiting = lingering.find(old -> old.account()
            .filter(kept -> kept.accountId() == account.accountId())
            .isPresent());
        if (waiting.isEmpty()) {
            return false;
        }
        if (! refusedForFight(session, waiting.get())) {
            // Loaded again once the waiting character's progress is kept, which this login's load came before.
            lingering.leaveNow(waiting.get());
            logins.resume(session, account.username(), nowNanos);
        }
        return true;
    }

    private boolean refusedForFight(Session session, Session old) {
        var seconds = combat.secondsInCombat(old);
        if (seconds > 0) {
            logins.refuseResume(session, STILL_FIGHTING.formatted(seconds));
            return true;
        }
        return false;
    }

    /** Lets every player still lingering after a fight leave at once, as the server shuts down. */
    public void close() {
        lingering.releaseAll();
    }

    private int secondsInCombat(Session session) {
        return combat.secondsInCombat(session);
    }

    private void leave(Session session) {
        tokens.forget(session);
        keepProgress(session);
        leaveWorld(session);
        logins.forget(session);
    }


    private void leaveWorld(Session session) {
        skilling.stop(session);
        windows.leave(session);
        dialogues.leave(session);
        chat.leave(session);
        friends.leave(session);
        tutorial.leave(session);
        world.leave(session);
        npcs.leave(session);
        objects.leave(session);
    }

    /** @return the player's level in each skill, as the server has them; a player with none known is level 1 */
    private ToIntFunction<SkillType> levels(Session session) {
        var owned = skills.owned(session);
        return skill -> owned.map(found -> found.skills()
                .level(skill))
            .orElse(1);
    }

    private void savePlace(Session session) {
        session.account()
            .ifPresent(account -> world.place(session)
                .ifPresent(place -> accounts.savePlace(account.accountId(), place)));
    }

    private void saveProgress(Session session) {
        savePlace(session);
        items.owned(session)
            .ifPresent(owned -> accounts.saveItems(
                owned.accountId(), owned.items()
                    .stored()
            ));
        skills.owned(session)
            .ifPresent(owned -> {
                accounts.saveSkills(
                    owned.accountId(), owned.skills()
                        .stored()
                );
                combat.health(session)
                    .ifPresent(health -> accounts.saveHealth(owned.accountId(), health));
            });
    }

    /** Keeps the items, skills and health of a player who is leaving the game. */
    private void keepProgress(Session session) {
        savePlace(session);
        var health = combat.leave(session);
        skills.owned(session)
            .ifPresent(owned -> health.ifPresent(left -> accounts.saveHealth(owned.accountId(), left)));
        items.leave(session)
            .ifPresent(owned -> accounts.saveItems(
                owned.accountId(), owned.items()
                    .stored()
            ));
        skills.leave(session)
            .ifPresent(owned -> accounts.saveSkills(
                owned.accountId(), owned.skills()
                    .stored()
            ));
    }

    /**
     * Steps every walking player and NPC on by a tile, then moves the players' items on and tells them what
     * changed.
     */
    public void tick() {
        if (saveTimer.tick()) {
            world.players()
                .forEach(this::saveProgress);
        }
        world.tick();
        combat.tick();
        lingering.release();
        friends.tick();
        npcs.tick(world.occupiedRegions(), combat::gone);
        skilling.tick();
        objects.tick();
        windows.tick();
        items.tick(world::presence);
        items.sync(world::presence, Session::send);
        skills.sync(Session::send);
        dialogues.sync(Session::send);
        chat.sync(Session::send);
        friends.sync(Session::send);
        windows.sync(Session::send);
        tutorial.sync(Session::send);
        world.forEachPlaced((session, presence) -> {
            npcs.sync(session, presence, Session::send);
            objects.sync(session, presence, Session::send);
            combat.sync(session, presence, Session::send);
        });
    }

    /** Tells each player in the world where they and those around them stand, if that changed. */
    public void syncWorld() {
        world.sync(Session::send);
    }

    /** Sends the next chunks of the session's cache update, as many as the connection takes and the cap allows. */
    public void sendChunks(Session session) {
        session.transfer()
            .ifPresent(transfer -> {
                for (var sent = 0; sent < MAX_CHUNKS_PER_UPDATE && transfer.hasNext() && session.isWritable(); sent++) {
                    session.send(transfer.next());
                }
                if (! transfer.hasNext()) {
                    session.endTransfer();
                }
            });
    }

    /** Closes sessions that have stayed too long in a state with a deadline. */
    /** Disconnects a session whose client sent more packets than a connection may. */
    public void checkBudget(Session session) {
        if (session.overBudget()) {
            log.warn("{} sent more than {} packets in a tick; disconnecting it", session, PacketBudget.MAX_PACKETS);
            session.disconnect(TOO_MANY_PACKETS);
        }
    }

    public void checkDeadline(Session session, long nowNanos) {
        var state = session.state();
        deadline(state).ifPresent(deadline -> {
            if (session.timeInState(nowNanos)
                    .compareTo(deadline) > 0) {
                log.debug("{} ran out of time", session);
                session.disconnect(state == SessionState.LOGIN
                                       ? LOGIN_TOO_SLOW
                                       : TOO_SLOW);
            }
        });
    }

    private Optional<Duration> deadline(SessionState state) {
        return switch (state) {
            case HANDSHAKE -> Optional.of(timeouts.handshake());
            case CACHE_CHECK -> Optional.of(timeouts.cacheCheck());
            case CACHE_UPDATE -> Optional.of(timeouts.cacheUpdate());
            case LOGIN -> Optional.of(timeouts.login());
            // Checking a password takes as long as it takes; playing has no end.
            case AUTHENTICATING, IN_GAME -> Optional.empty();
        };
    }

    private void handshake(Session session, ClientPacket.Handshake handshake, long nowNanos) {
        var version = handshake.protocolVersion();
        if (version != Protocol.VERSION) {
            log.info("Turned away a client on protocol {} (build '{}'); the server is on {}", version, handshake.clientBuild(), Protocol.VERSION);
            session.sendAndClose(
                new ServerPacket.HandshakeRejected(
                    Protocol.VERSION, version < Protocol.VERSION
                    ? OUT_OF_DATE
                    : TOO_NEW
                ));
            return;
        }
        session.moveTo(SessionState.CACHE_CHECK, nowNanos);
        session.send(new ServerPacket.HandshakeAccepted());
    }

    private void checkCache(Session session, ClientPacket.CacheCheck check, long nowNanos) {
        var plan = cache.plan(check.tables());
        if (plan.isEmpty()) {
            ready(session, nowNanos);
            return;
        }
        log.debug("{} needs tables {} and drops {}", session, plan.replace(), plan.drop());
        session.moveTo(SessionState.CACHE_UPDATE, nowNanos);
        session.send(new ServerPacket.CacheUpdatePlan(plan.replace(), plan.drop(), CacheTransfer.totalBytes(cache, plan.replace())));
        session.startTransfer(new CacheTransfer(cache, plan.replace()));
    }

    private void verifyCache(Session session, ClientPacket.CacheVerified verified, long nowNanos) {
        if (! cache.matches(verified.tables())) {
            log.info("{} still differs after its cache update: {}", session, cache.plan(verified.tables()));
            session.disconnect(UPDATE_FAILED);
            return;
        }
        ready(session, nowNanos);
    }

    private static void ready(Session session, long nowNanos) {
        session.moveTo(SessionState.LOGIN, nowNanos);
        session.send(new ServerPacket.CacheReady());
    }

    private static void refuse(Session session, ClientPacket packet) {
        log.debug(
            "{} sent {} out of turn", session, packet.getClass()
                .getSimpleName()
        );
        session.disconnect("Unexpected " + packet.getClass()
            .getSimpleName() + ".");
    }
}
