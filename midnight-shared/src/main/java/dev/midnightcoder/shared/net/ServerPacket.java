package dev.midnightcoder.shared.net;

import dev.midnightcoder.shared.chat.ChatText;
import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.inventory.SlotContents;
import dev.midnightcoder.shared.shop.Shop;
import dev.midnightcoder.shared.tutorial.TutorialStep;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.world.TilePoint;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.EncoderException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * What the server may send the client.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public sealed interface ServerPacket {
    int MAX_REASON_BYTES = 512;
    /** The most of a table one chunk carries; the frame limit leaves room for the rest of the packet. */
    int MAX_CHUNK_BYTES = 64 * 1024;
    /** The largest container, the bank. */
    int MAX_CONTAINER_SLOTS = 500;
    /** More ground items than a region shows at once; past it, the rest wait for the next update. */
    int MAX_GROUND_ITEMS = 1024;
    int MAX_MESSAGE_BYTES = 512;

    /** The client speaks this server's protocol; the connection moves on to checking the cache. */
    record HandshakeAccepted() implements ServerPacket {
    }

    /** The client can't talk to this server, for a reason to show the player; the server then closes the connection. */
    record HandshakeRejected(int serverVersion, String reason) implements ServerPacket {
    }

    /** Sent when the server has had nothing else to say for a while, so the client knows it's still there. */
    record Heartbeat() implements ServerPacket {
    }

    /**
     * The cache tables the client is about to be sent, which replace its own, and the ones it should drop.
     *
     * @param totalBytes the size of all the chunks to come, for showing progress
     */
    record CacheUpdatePlan(List<String> replace, List<String> drop, long totalBytes) implements ServerPacket {
        public CacheUpdatePlan {
            replace = List.copyOf(replace);
            drop = List.copyOf(drop);
        }
    }

    /** The next part of one table's encoded bytes; the last part says so. Tables arrive one after another. */
    record CacheChunk(String table, boolean last, byte[] data) implements ServerPacket {

        @Override
        public boolean equals(Object other) {
            return other instanceof CacheChunk(var otherTable, var otherLast, var otherData)
                && table.equals(otherTable) && last == otherLast && Arrays.equals(data, otherData);
        }

        @Override
        public int hashCode() {
            return Objects.hash(table, last, Arrays.hashCode(data));
        }

        @Override
        public String toString() {
            return "CacheChunk[table=%s, last=%s, %d bytes]".formatted(table, last, data.length);
        }
    }

    /** The client's cache matches the server's, so it can load it and move on to logging in. */
    record CacheReady() implements ServerPacket {
    }

    /** The server is closing the connection, for a reason to show the player. */
    record Disconnect(String reason) implements ServerPacket {
    }

    /**
     * The player is logged in.
     *
     * @param username   the account's name as it was registered, which is how it's shown
     * @param newAccount whether the account was just created
     * @param save       the saved game the server keeps for the account, compressed; empty when there's none yet
     */
    /**
     * The secret that takes the character back if the connection drops, sent with each login. It works once, and only
     * while the character waits in the world. Never shown.
     */
    record ResumeToken(byte[] token) implements ServerPacket {
        public static final int TOKEN_BYTES = 32;

        @Override
        public boolean equals(Object other) {
            return other instanceof ResumeToken(var otherToken) && Arrays.equals(token, otherToken);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(token);
        }

        @Override
        public String toString() {
            return "ResumeToken[hidden]";
        }
    }

    record LoginAccepted(String username, boolean newAccount, byte[] save) implements ServerPacket {
        @Override
        public boolean equals(Object other) {
            return other instanceof LoginAccepted(var otherName, var otherNew, var otherSave)
                && username.equals(otherName) && newAccount == otherNew && Arrays.equals(save, otherSave);
        }

        @Override
        public int hashCode() {
            return 31 * Objects.hash(username, newAccount) + Arrays.hashCode(save);
        }

        @Override
        public String toString() {
            return "LoginAccepted[username=%s, newAccount=%s, save=%d bytes]".formatted(username, newAccount, save.length);
        }
    }

    /**
     * Where the player and everyone else in their region stand, sent after a tick that changed any of it.
     *
     * @param ack      the last movement request the server has acted on; the client trusts the rest only once it
     *                 matches the last one it sent
     * @param regionId the player's region
     * @param tile     the player's tile
     * @param walking  whether the player has more of a route to walk
     * @param others   the other players in the region
     */
    /** @param skilling what the player is training, shown over their head */
    record PlayerSync(int ack, int regionId, TilePoint tile, boolean walking, Skilling skilling, List<OtherPlayer> others)
        implements ServerPacket {
        public static final int MAX_OTHERS = 255;

        public PlayerSync {
            others = List.copyOf(others);
        }
    }

    /** @param index the player's number on the server, the same for as long as they're logged in */
    record OtherPlayer(int index, String username, TilePoint tile, int health, int maxHealth, Skilling skilling) {
    }

    /**
     * What a player is training, shown over their head with a bar that fills over each attempt.
     *
     * @param iconItemId    the item shown, such as their tool, or {@link #NO_ICON} when they aren't skilling
     * @param cycleTicks    how many ticks one attempt takes
     * @param cyclesStarted how many attempts have begun; the bar starts again when this changes
     */
    record Skilling(int iconItemId, int cycleTicks, int cyclesStarted) {
        public static final int NO_ICON = -1;
        public static final Skilling NONE = new Skilling(NO_ICON, 0, 0);
    }

    /** Something the player's skilling did, for the tutorial. */
    enum SkillDoneKind {
        GATHERED,
        MADE,
        FIRE_LIT
    }

    /** @param itemId what was gathered or made; for a fire, the logs burnt */
    record SkillDone(SkillDoneKind kind, int itemId) implements ServerPacket {
    }

    /**
     * What a container holds now, as the server has it.
     *
     * @param ack   the last of the player's item claims the server has dealt with, and this includes
     * @param size  how many slots it has, which for the bank grows and shrinks with its stacks
     * @param slots the slots that changed, or every slot when the client hasn't been sent the container before
     */
    record ContainerUpdate(int ack, ContainerKind container, int size, List<SlotContents> slots) implements ServerPacket {
        public ContainerUpdate {
            slots = List.copyOf(slots);
        }
    }

    /**
     * The ground items the player can now see in their region, and those they no longer can, by uid. A new region
     * starts with nothing shown.
     */
    record GroundItemUpdate(int regionId, List<GroundStack> shown, List<Integer> hidden) implements ServerPacket {
        public GroundItemUpdate {
            shown = List.copyOf(shown);
            hidden = List.copyOf(hidden);
        }
    }

    /** A pile of one item on a tile. */
    record GroundStack(int uid, int itemId, int amount, TilePoint tile) {
    }

    /** The player's experience in a skill, as the server has it; the level follows from it. */
    record SkillUpdate(SkillType skill, int experience) implements ServerPacket {
    }

    /** Every NPC in the player's region, as the server has them, sent when any of it changed. */
    record NpcUpdate(int regionId, List<NpcState> npcs) implements ServerPacket {
        public static final int MAX_NPCS = 255;

        public NpcUpdate {
            npcs = List.copyOf(npcs);
        }
    }

    /**
     * @param index    the NPC's number on the server, the same until the server restarts
     * @param dialogue the conversation talking to it starts, empty for its usual one; the game still runs talking
     */
    record NpcState(int index, int npcId, TilePoint tile, int health, int maxHealth, String dialogue) {
        public static final int MAX_DIALOGUE_BYTES = 64;
    }

    /** What a mob in a fight is to the player told of it. */
    enum MobKind {
        /** The player told; the index means nothing. */
        YOU,
        /** Another player, by their number on the server. */
        PLAYER,
        /** An NPC, by its number on the server. */
        NPC
    }

    record MobRef(MobKind kind, int index) {
    }

    /** A hit landed in the player's region, a miss being one of 0. */
    record HitShown(MobRef target, int damage) implements ServerPacket {
    }

    /** An arrow or spell set off in the player's region. */
    record ProjectileShown(MobRef source, MobRef target, int textureId) implements ServerPacket {
    }

    /** The player's own health, sent when it changed. */
    record HealthUpdate(int health, int maxHealth) implements ServerPacket {
    }

    /** An NPC the player fought died. */
    record Killed(int npcId) implements ServerPacket {
    }

    /** The player died; the server has them at full health again, and has sent them home. */
    record Died() implements ServerPacket {
    }

    /**
     * Where the objects in the player's region differ from its map, as the server has them, sent when any of that
     * changed: rocks and trees that ran out, and fires.
     */
    record ObjectUpdate(int regionId, List<ObjectChange> changes) implements ServerPacket {
        public static final int MAX_CHANGES = 1024;

        public ObjectUpdate {
            changes = List.copyOf(changes);
        }
    }

    /**
     * @param tile     the top-left tile of the object
     * @param objectId what stands there in place of the map's object, or {@link #NONE} for nothing
     */
    record ObjectChange(TilePoint tile, int objectId) {
        public static final int NONE = -1;
    }

    /** Which window beside the backpack the server opened. */
    enum WindowKind {
        BANK,
        SHOP
    }

    /**
     * The server opened the bank or a shop for the player, who keeps it open while they stay near the NPC. The
     * shop's stock follows in a {@link ShopStock}.
     *
     * @param shopName     the shop's name; empty for the bank
     * @param generalStore whether the shop buys anything tradeable; false for the bank
     */
    record WindowOpened(WindowKind kind, int npcIndex, String shopName, boolean generalStore) implements ServerPacket {
        public static final int MAX_NAME_BYTES = 64;
    }

    /** The server closed the player's bank or shop, such as when they walked away from it. */
    record WindowClosed() implements ServerPacket {
    }

    /** The whole stock of the shop the player has open, sent when it opens and whenever it changes. */
    record ShopStock(List<StockLine> stock) implements ServerPacket {
        public ShopStock {
            stock = List.copyOf(stock);
        }
    }

    /** @param baseAmount how many the shop keeps when nobody trades; 0 for something sold to a general store */
    record StockLine(int itemId, int amount, int baseAmount) {
    }

    /**
     * A line of the conversation the player is having, and the options to pick from when it asks them to choose.
     *
     * @param frame counts the lines the player has been shown, so a click meant for one line can't move on the next
     */
    record DialogueShown(int frame, String speaker, String text, List<String> choices) implements ServerPacket {
        public static final int MAX_SPEAKER_BYTES = 64;
        public static final int MAX_TEXT_BYTES = 1024;
        public static final int MAX_CHOICES = 8;
        public static final int MAX_CHOICE_BYTES = 256;

        public DialogueShown {
            choices = List.copyOf(choices);
        }
    }

    /** The conversation has ended. */
    record DialogueClosed() implements ServerPacket {
    }

    /** Something a player in the region said aloud, the player's own included. */
    record PublicChatMessage(String speaker, String text) implements ServerPacket {
    }

    /** A private message another player sent this one. */
    record PrivateMessageReceived(String from, String text) implements ServerPacket {
    }

    /** The player's private message reached the player named, as the server spells their name. */
    record PrivateMessageSent(String to, String text) implements ServerPacket {
    }

    /** The player's whole friends list, sent again whenever it or a friend's status changes. */
    record FriendList(List<FriendStatus> friends) implements ServerPacket {
        public static final int MAX_FRIENDS = 100;

        public FriendList {
            friends = List.copyOf(friends);
        }
    }

    /** A friend, and whether they can be messaged now. */
    record FriendStatus(String username, boolean online) {
    }

    /** The server let the player log out: the connection is back at the login screen. */
    record LoggedOut() implements ServerPacket {
    }

    /** The player can't log out yet: they fought too lately. */
    record LogoutRefused(int secondsLeft) implements ServerPacket {
    }

    /** A box of information for the player to read, such as what a guide reminds them to do. */
    record InfoShown(String title, String text) implements ServerPacket {
        public static final int MAX_TITLE_BYTES = 64;
    }

    /** Where the player is in the tutorial, sent when they enter the game and whenever it moves on. */
    record TutorialUpdate(TutorialStep step, boolean briefed, boolean complete) implements ServerPacket {
    }

    /** A line for the chat box, such as why something can't be done. */
    record GameMessage(String text) implements ServerPacket {
    }

    /** The login or registration was refused, with what to tell the player. The connection stays open. */
    record LoginRefused(String reason) implements ServerPacket {
    }

    private static void writeSync(PlayerSync sync, ByteBuf out) {
        out.writeInt(sync.ack());
        out.writeInt(sync.regionId());
        Bytes.writeTile(out, sync.tile());
        out.writeBoolean(sync.walking());
        writeSkilling(out, sync.skilling());
        if (sync.others().size() > PlayerSync.MAX_OTHERS) {
            throw new EncoderException("%d players is more than %d".formatted(sync.others().size(), PlayerSync.MAX_OTHERS));
        }
        out.writeByte(sync.others().size());
        for (var other : sync.others()) {
            out.writeInt(other.index());
            Bytes.writeString(out, other.username(), ClientPacket.MAX_USERNAME_BYTES);
            Bytes.writeTile(out, other.tile());
            out.writeInt(other.health());
            out.writeInt(other.maxHealth());
            writeSkilling(out, other.skilling());
        }
    }

    private static void writeSkilling(ByteBuf out, Skilling skilling) {
        out.writeInt(skilling.iconItemId());
        out.writeInt(skilling.cycleTicks());
        out.writeInt(skilling.cyclesStarted());
    }

    private static Skilling readSkilling(ByteBuf in) {
        return new Skilling(in.readInt(), in.readInt(), in.readInt());
    }

    private static void writeMob(ByteBuf out, MobRef mob) {
        Bytes.writeEnum(out, mob.kind());
        out.writeInt(mob.index());
    }

    private static MobRef readMob(ByteBuf in) {
        return new MobRef(Bytes.readEnum(in, MobKind.class), in.readInt());
    }

    private static void writeNpc(ByteBuf out, NpcState npc) {
        out.writeInt(npc.index());
        out.writeInt(npc.npcId());
        Bytes.writeTile(out, npc.tile());
        out.writeInt(npc.health());
        out.writeInt(npc.maxHealth());
        Bytes.writeString(out, npc.dialogue(), NpcState.MAX_DIALOGUE_BYTES);
    }

    private static NpcState readNpc(ByteBuf in) {
        return new NpcState(in.readInt(), in.readInt(), Bytes.readTile(in), in.readInt(), in.readInt(),
            Bytes.readString(in, NpcState.MAX_DIALOGUE_BYTES));
    }

    private static PlayerSync readSync(ByteBuf in) {
        var ack = in.readInt();
        var regionId = in.readInt();
        var tile = Bytes.readTile(in);
        var walking = in.readBoolean();
        var skilling = readSkilling(in);
        var count = in.readUnsignedByte();
        var others = new ArrayList<OtherPlayer>(count);
        for (var i = 0; i < count; i++) {
            others.add(new OtherPlayer(in.readInt(), Bytes.readString(in, ClientPacket.MAX_USERNAME_BYTES), Bytes.readTile(in),
                in.readInt(), in.readInt(), readSkilling(in)));
        }
        return new PlayerSync(ack, regionId, tile, walking, skilling, others);
    }

    PacketRegistry<ServerPacket> REGISTRY = new PacketRegistry<>(
        PacketCodec.empty(1, HandshakeAccepted.class, new HandshakeAccepted()),
        new PacketCodec<>(2, HandshakeRejected.class,
            (packet, out) -> {
                out.writeInt(packet.serverVersion());
                Bytes.writeString(out, packet.reason(), MAX_REASON_BYTES);
            },
            in -> new HandshakeRejected(in.readInt(), Bytes.readString(in, MAX_REASON_BYTES))),
        PacketCodec.empty(3, Heartbeat.class, new Heartbeat()),
        new PacketCodec<>(4, Disconnect.class,
            (packet, out) -> Bytes.writeString(out, packet.reason(), MAX_REASON_BYTES),
            in -> new Disconnect(Bytes.readString(in, MAX_REASON_BYTES))),
        new PacketCodec<>(5, CacheUpdatePlan.class,
            (packet, out) -> {
                Bytes.writeStrings(out, packet.replace(), TableChecksum.MAX_TABLES, TableChecksum.MAX_NAME_BYTES);
                Bytes.writeStrings(out, packet.drop(), TableChecksum.MAX_TABLES, TableChecksum.MAX_NAME_BYTES);
                out.writeLong(packet.totalBytes());
            },
            in -> new CacheUpdatePlan(
                Bytes.readStrings(in, TableChecksum.MAX_TABLES, TableChecksum.MAX_NAME_BYTES),
                Bytes.readStrings(in, TableChecksum.MAX_TABLES, TableChecksum.MAX_NAME_BYTES),
                in.readLong())),
        new PacketCodec<>(6, CacheChunk.class,
            (packet, out) -> {
                Bytes.writeString(out, packet.table(), TableChecksum.MAX_NAME_BYTES);
                out.writeBoolean(packet.last());
                Bytes.writeBytes(out, packet.data(), MAX_CHUNK_BYTES);
            },
            in -> new CacheChunk(Bytes.readString(in, TableChecksum.MAX_NAME_BYTES), in.readBoolean(),
                Bytes.readBytes(in, MAX_CHUNK_BYTES))),
        PacketCodec.empty(7, CacheReady.class, new CacheReady()),
        new PacketCodec<>(8, LoginAccepted.class,
            (packet, out) -> {
                Bytes.writeString(out, packet.username(), ClientPacket.MAX_USERNAME_BYTES);
                out.writeBoolean(packet.newAccount());
                Bytes.writeBytes(out, packet.save(), ClientPacket.MAX_SAVE_BYTES);
            },
            in -> new LoginAccepted(Bytes.readString(in, ClientPacket.MAX_USERNAME_BYTES), in.readBoolean(),
                Bytes.readBytes(in, ClientPacket.MAX_SAVE_BYTES))),
        new PacketCodec<>(9, LoginRefused.class,
            (packet, out) -> Bytes.writeString(out, packet.reason(), MAX_REASON_BYTES),
            in -> new LoginRefused(Bytes.readString(in, MAX_REASON_BYTES))),
        new PacketCodec<>(10, PlayerSync.class, ServerPacket::writeSync, ServerPacket::readSync),
        new PacketCodec<>(11, ContainerUpdate.class,
            (packet, out) -> {
                out.writeInt(packet.ack());
                Bytes.writeEnum(out, packet.container());
                out.writeShort(packet.size());
                Bytes.writeList(out, packet.slots(), MAX_CONTAINER_SLOTS, ServerPacket::writeSlot);
            },
            in -> new ContainerUpdate(in.readInt(), Bytes.readEnum(in, ContainerKind.class), in.readUnsignedShort(),
                Bytes.readList(in, MAX_CONTAINER_SLOTS, ServerPacket::readSlot))),
        new PacketCodec<>(12, GroundItemUpdate.class,
            (packet, out) -> {
                out.writeInt(packet.regionId());
                Bytes.writeList(out, packet.shown(), MAX_GROUND_ITEMS, ServerPacket::writeStack);
                Bytes.writeList(out, packet.hidden(), MAX_GROUND_ITEMS, ByteBuf::writeInt);
            },
            in -> new GroundItemUpdate(in.readInt(), Bytes.readList(in, MAX_GROUND_ITEMS, ServerPacket::readStack),
                Bytes.readList(in, MAX_GROUND_ITEMS, ByteBuf::readInt))),
        new PacketCodec<>(13, GameMessage.class,
            (packet, out) -> Bytes.writeString(out, packet.text(), MAX_MESSAGE_BYTES),
            in -> new GameMessage(Bytes.readString(in, MAX_MESSAGE_BYTES))),
        new PacketCodec<>(14, SkillUpdate.class,
            (packet, out) -> {
                Bytes.writeEnum(out, packet.skill());
                out.writeInt(packet.experience());
            },
            in -> new SkillUpdate(Bytes.readEnum(in, SkillType.class), in.readInt())),
        new PacketCodec<>(15, NpcUpdate.class,
            (packet, out) -> {
                out.writeInt(packet.regionId());
                Bytes.writeList(out, packet.npcs(), NpcUpdate.MAX_NPCS, ServerPacket::writeNpc);
            },
            in -> new NpcUpdate(in.readInt(), Bytes.readList(in, NpcUpdate.MAX_NPCS, ServerPacket::readNpc))),
        new PacketCodec<>(16, HitShown.class,
            (packet, out) -> {
                writeMob(out, packet.target());
                out.writeInt(packet.damage());
            },
            in -> new HitShown(readMob(in), in.readInt())),
        new PacketCodec<>(17, ProjectileShown.class,
            (packet, out) -> {
                writeMob(out, packet.source());
                writeMob(out, packet.target());
                out.writeInt(packet.textureId());
            },
            in -> new ProjectileShown(readMob(in), readMob(in), in.readInt())),
        new PacketCodec<>(18, HealthUpdate.class,
            (packet, out) -> {
                out.writeInt(packet.health());
                out.writeInt(packet.maxHealth());
            },
            in -> new HealthUpdate(in.readInt(), in.readInt())),
        new PacketCodec<>(19, Killed.class, (packet, out) -> out.writeInt(packet.npcId()), in -> new Killed(in.readInt())),
        PacketCodec.empty(20, Died.class, new Died()),
        new PacketCodec<>(21, ObjectUpdate.class,
            (packet, out) -> {
                out.writeInt(packet.regionId());
                Bytes.writeList(out, packet.changes(), ObjectUpdate.MAX_CHANGES, (buf, change) -> {
                    Bytes.writeTile(buf, change.tile());
                    buf.writeInt(change.objectId());
                });
            },
            in -> new ObjectUpdate(in.readInt(), Bytes.readList(in, ObjectUpdate.MAX_CHANGES,
                buf -> new ObjectChange(Bytes.readTile(buf), buf.readInt())))),
        new PacketCodec<>(22, SkillDone.class,
            (packet, out) -> {
                Bytes.writeEnum(out, packet.kind());
                out.writeInt(packet.itemId());
            },
            in -> new SkillDone(Bytes.readEnum(in, SkillDoneKind.class), in.readInt())),
        new PacketCodec<>(23, WindowOpened.class,
            (packet, out) -> {
                Bytes.writeEnum(out, packet.kind());
                out.writeInt(packet.npcIndex());
                Bytes.writeString(out, packet.shopName(), WindowOpened.MAX_NAME_BYTES);
                out.writeBoolean(packet.generalStore());
            },
            in -> new WindowOpened(Bytes.readEnum(in, WindowKind.class), in.readInt(),
                Bytes.readString(in, WindowOpened.MAX_NAME_BYTES), in.readBoolean())),
        PacketCodec.empty(24, WindowClosed.class, new WindowClosed()),
        new PacketCodec<>(25, ShopStock.class,
            (packet, out) -> Bytes.writeList(out, packet.stock(), Shop.CAPACITY, (buf, line) -> {
                buf.writeInt(line.itemId());
                buf.writeInt(line.amount());
                buf.writeInt(line.baseAmount());
            }),
            in -> new ShopStock(Bytes.readList(in, Shop.CAPACITY,
                buf -> new StockLine(buf.readInt(), buf.readInt(), buf.readInt())))),
        new PacketCodec<>(26, TutorialUpdate.class,
            (packet, out) -> {
                Bytes.writeEnum(out, packet.step());
                out.writeBoolean(packet.briefed());
                out.writeBoolean(packet.complete());
            },
            in -> new TutorialUpdate(Bytes.readEnum(in, TutorialStep.class), in.readBoolean(), in.readBoolean())),
        new PacketCodec<>(27, DialogueShown.class,
            (packet, out) -> {
                out.writeInt(packet.frame());
                Bytes.writeString(out, packet.speaker(), DialogueShown.MAX_SPEAKER_BYTES);
                Bytes.writeString(out, packet.text(), DialogueShown.MAX_TEXT_BYTES);
                Bytes.writeStrings(out, packet.choices(), DialogueShown.MAX_CHOICES, DialogueShown.MAX_CHOICE_BYTES);
            },
            in -> new DialogueShown(in.readInt(), Bytes.readString(in, DialogueShown.MAX_SPEAKER_BYTES),
                Bytes.readString(in, DialogueShown.MAX_TEXT_BYTES),
                Bytes.readStrings(in, DialogueShown.MAX_CHOICES, DialogueShown.MAX_CHOICE_BYTES))),
        PacketCodec.empty(28, DialogueClosed.class, new DialogueClosed()),
        new PacketCodec<>(29, InfoShown.class,
            (packet, out) -> {
                Bytes.writeString(out, packet.title(), InfoShown.MAX_TITLE_BYTES);
                Bytes.writeString(out, packet.text(), MAX_MESSAGE_BYTES);
            },
            in -> new InfoShown(Bytes.readString(in, InfoShown.MAX_TITLE_BYTES), Bytes.readString(in, MAX_MESSAGE_BYTES))),
        PacketCodec.empty(30, LoggedOut.class, new LoggedOut()),
        new PacketCodec<>(31, LogoutRefused.class,
            (packet, out) -> out.writeInt(packet.secondsLeft()),
            in -> new LogoutRefused(in.readInt())),
        new PacketCodec<>(32, PublicChatMessage.class,
            (packet, out) -> {
                Bytes.writeString(out, packet.speaker(), ClientPacket.MAX_USERNAME_BYTES);
                Bytes.writeString(out, packet.text(), ChatText.MAX_BYTES);
            },
            in -> new PublicChatMessage(Bytes.readString(in, ClientPacket.MAX_USERNAME_BYTES),
                Bytes.readString(in, ChatText.MAX_BYTES))),
        new PacketCodec<>(33, PrivateMessageReceived.class,
            (packet, out) -> {
                Bytes.writeString(out, packet.from(), ClientPacket.MAX_USERNAME_BYTES);
                Bytes.writeString(out, packet.text(), ChatText.MAX_BYTES);
            },
            in -> new PrivateMessageReceived(Bytes.readString(in, ClientPacket.MAX_USERNAME_BYTES),
                Bytes.readString(in, ChatText.MAX_BYTES))),
        new PacketCodec<>(34, PrivateMessageSent.class,
            (packet, out) -> {
                Bytes.writeString(out, packet.to(), ClientPacket.MAX_USERNAME_BYTES);
                Bytes.writeString(out, packet.text(), ChatText.MAX_BYTES);
            },
            in -> new PrivateMessageSent(Bytes.readString(in, ClientPacket.MAX_USERNAME_BYTES),
                Bytes.readString(in, ChatText.MAX_BYTES))),
        new PacketCodec<>(35, FriendList.class,
            (packet, out) -> Bytes.writeList(out, packet.friends(), FriendList.MAX_FRIENDS, (buf, friend) -> {
                Bytes.writeString(buf, friend.username(), ClientPacket.MAX_USERNAME_BYTES);
                buf.writeBoolean(friend.online());
            }),
            in -> new FriendList(Bytes.readList(in, FriendList.MAX_FRIENDS,
                buf -> new FriendStatus(Bytes.readString(buf, ClientPacket.MAX_USERNAME_BYTES), buf.readBoolean())))),
        new PacketCodec<>(36, ResumeToken.class,
            (packet, out) -> Bytes.writeBytes(out, packet.token(), ResumeToken.TOKEN_BYTES),
            in -> new ResumeToken(Bytes.readBytes(in, ResumeToken.TOKEN_BYTES)))
    );

    private static void writeSlot(ByteBuf out, SlotContents slot) {
        out.writeShort(slot.slot());
        out.writeInt(slot.itemId());
        out.writeInt(slot.amount());
    }

    private static SlotContents readSlot(ByteBuf in) {
        return new SlotContents(in.readUnsignedShort(), in.readInt(), in.readInt());
    }

    private static void writeStack(ByteBuf out, GroundStack stack) {
        out.writeInt(stack.uid());
        out.writeInt(stack.itemId());
        out.writeInt(stack.amount());
        Bytes.writeTile(out, stack.tile());
    }

    private static GroundStack readStack(ByteBuf in) {
        return new GroundStack(in.readInt(), in.readInt(), in.readInt(), Bytes.readTile(in));
    }
}
