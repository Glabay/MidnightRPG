package dev.midnightcoder.shared.net;

import dev.midnightcoder.shared.chat.ChatText;
import dev.midnightcoder.shared.combat.CombatStyle;
import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.item.ItemAmount;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.world.TilePoint;
import io.netty.buffer.ByteBuf;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * What the client may send the server.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public sealed interface ClientPacket {
    int MAX_BUILD_BYTES = 64;
    /** Generous limits for the wire; the server checks the real rules for names and passwords. */
    int MAX_USERNAME_BYTES = 64;
    int MAX_PASSWORD_BYTES = 256;
    /** A saved game, compressed; it must fit in one packet. */
    int MAX_SAVE_BYTES = 64 * 1024;
    /** Longer than any route the path finder makes within its search radius. */
    int MAX_ROUTE_STEPS = 512;
    /** More different items than any one action of the game takes or gives. */
    int MAX_CHANGED_ITEMS = 64;

    /** The first packet on every connection: which protocol, and which build of the client, is talking. */
    record Handshake(int protocolVersion, String clientBuild) implements ClientPacket {
    }

    /** Sent when the client has had nothing else to say for a while, so the server knows it's still there. */
    record Heartbeat() implements ClientPacket {
    }

    /** The checksums of the client's cache tables, so the server can send the ones that differ from its own. */
    record CacheCheck(List<TableChecksum> tables) implements ClientPacket {
        public CacheCheck {
            tables = List.copyOf(tables);
        }
    }

    /** The client's checksums after writing the tables it was sent, for the server to confirm. */
    record CacheVerified(List<TableChecksum> tables) implements ClientPacket {
        public CacheVerified {
            tables = List.copyOf(tables);
        }
    }

    /** Creates an account and logs straight in to it. */
    record Register(String username, String password) implements ClientPacket {
        // A record's own toString would print the password wherever the packet is logged.
        @Override
        public String toString() {
            return "Register[username=%s]".formatted(username);
        }
    }

    record Login(String username, String password) implements ClientPacket {
        @Override
        public String toString() {
            return "Login[username=%s]".formatted(username);
        }
    }

    /**
     * The player's saved game, compressed, for the server to keep with the account. The game still plays on the
     * client for now, so it sends its save whenever it saves.
     */
    record SaveGame(byte[] data) implements ClientPacket {
        @Override
        public boolean equals(Object other) {
            return other instanceof SaveGame(var otherData) && Arrays.equals(data, otherData);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(data);
        }

        @Override
        public String toString() {
            return "SaveGame[%d bytes]".formatted(data.length);
        }
    }

    /**
     * Walks the player along a route, one tile a tick. The server checks every step against its own map before
     * taking it, and stops at the first it won't allow.
     *
     * @param seq      counts the player's movement requests, so the client knows which the server has seen
     * @param regionId the region the route is in; a route for another region than the player's is ignored
     * @param start    the tile the route starts from, where the client last saw the player
     * @param steps    the tiles to step onto in turn; none stops the player
     */
    record WalkRoute(int seq, int regionId, TilePoint start, List<TilePoint> steps) implements ClientPacket {
        public WalkRoute {
            steps = List.copyOf(steps);
        }
    }

    /** Leaves the game for the login screen, keeping the connection. */
    record Logout() implements ClientPacket {
    }

    /** Drops the item in a backpack slot where the player stands. The item id must match what the server has there. */
    record DropItem(int slot, int itemId) implements ClientPacket {
    }

    /** Picks up a ground item the player can see; the client has already walked them to it. */
    record TakeGroundItem(int uid) implements ClientPacket {
    }

    /** Wears or wields the item in a backpack slot. The item id must match what the server has there. */
    record Equip(int slot, int itemId) implements ClientPacket {
    }

    /** Takes off what is worn in an equipment slot, into the backpack. */
    record Unequip(EquipmentSlot slot) implements ClientPacket {
    }

    /**
     * Items one of the game's own rules took from or put in a container, such as logs cut, arrows fired or coins
     * paid. Those rules still run on the client for now: the server checks only that what was taken is there and
     * what was given fits, and then sends the container as it has it.
     *
     * @param seq counts the player's claims, so the game knows which the server's containers include
     */
    record ItemsChanged(int seq, ContainerKind container, List<ItemAmount> removed, List<ItemAmount> added) implements ClientPacket {
        public ItemsChanged {
            removed = List.copyOf(removed);
            added = List.copyOf(added);
        }
    }

    /**
     * Chooses an option of the object with its top-left on the tile, such as chopping a tree or adding logs to a
     * fire.
     */
    record ObjectOption(TilePoint tile, int objectId, String option) implements ClientPacket {
        public static final int MAX_OPTION_BYTES = 32;
    }

    /** Lights the logs in the backpack slot on the tile the player stands on. */
    record Light(int slot, int itemId) implements ClientPacket {
    }

    /**
     * Makes a recipe again and again while there is enough for it.
     *
     * @param station the top-left tile of the object it is made at, or nothing for a recipe made anywhere
     */
    record Make(int recipeId, Optional<TilePoint> station) implements ClientPacket {
    }

    /** Eats or drinks one of the item in the backpack slot. */
    record Consume(int slot, int itemId) implements ClientPacket {
    }

    /** The player means to fight the NPC: the game walks them up to it, and the server attacks once in reach. */
    record Attack(int npcIndex) implements ClientPacket {
    }

    /** The style the player fights with, for the kind of weapon it is for. */
    record ChooseCombatStyle(CombatStyle style) implements ClientPacket {
    }

    /** @param spellId the spell to cast on every attack, or {@link #NO_SPELL} to fight with the weapon */
    record Autocast(int spellId) implements ClientPacket {
        public static final int NO_SPELL = -1;
    }

    /** Chooses an option of the NPC, such as Bank or Trade, from where the player stands. */
    record NpcOption(int npcIndex, String option) implements ClientPacket {
        public static final int MAX_OPTION_BYTES = 32;
    }

    /** Which way items go between the bank and the backpack. */
    enum BankMove {
        /** Out of a bank slot into the backpack. */
        WITHDRAW,
        /** Out of a backpack slot into the bank. */
        DEPOSIT
    }

    /**
     * Moves up to {@code amount} of the item in the slot between the open bank and the backpack.
     *
     * @param slot a bank slot to withdraw from, or a backpack slot to deposit from
     */
    record BankTransfer(BankMove move, int slot, int itemId, int amount) implements ClientPacket {
    }

    /** Puts everything in the backpack into the open bank. */
    record DepositBackpack() implements ClientPacket {
    }

    /** Which way items go between the open shop and the backpack. */
    enum ShopMove {
        /** The player buys from a stock slot. */
        BUY,
        /** The player sells from a backpack slot. */
        SELL
    }

    /**
     * Trades up to {@code amount} of the item in the slot with the open shop.
     *
     * @param slot a stock slot to buy from, or a backpack slot to sell from
     */
    record ShopTrade(ShopMove move, int slot, int itemId, int amount) implements ClientPacket {
    }

    /** The player clicked to read on past the line of conversation numbered {@code frame}. */
    record DialogueContinue(int frame) implements ClientPacket {
    }

    /** The player picked the option at {@code choice}, counted from 0, on the line numbered {@code frame}. */
    record DialogueChoose(int frame, int choice) implements ClientPacket {
    }

    /** Something the player said aloud, for everyone in their region; see {@link ChatText} for what it may be. */
    record PublicChat(String text) implements ClientPacket {
    }

    /** A message for one player, by their username, wherever they are. */
    record PrivateMessage(String to, String text) implements ClientPacket {
    }

    /** Puts the player of that username on this player's friends list. */
    record AddFriend(String username) implements ClientPacket {
    }

    /** Takes the player of that username off this player's friends list. */
    record RemoveFriend(String username) implements ClientPacket {
    }

    /**
     * Takes back the character a dropped connection left in the world, proving it with the token the server gave at
     * login. Sent in place of a login. The token is a secret: it is never shown.
     */
    record Resume(byte[] token) implements ClientPacket {
        @Override
        public boolean equals(Object other) {
            return other instanceof Resume(var otherToken) && Arrays.equals(token, otherToken);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(token);
        }

        @Override
        public String toString() {
            return "Resume[token hidden]";
        }
    }

    /** The player closed the bank or shop. */
    record CloseWindow() implements ClientPacket {
    }

    PacketRegistry<ClientPacket> REGISTRY = new PacketRegistry<>(
        new PacketCodec<>(1, Handshake.class,
            (packet, out) -> {
                out.writeInt(packet.protocolVersion());
                Bytes.writeString(out, packet.clientBuild(), MAX_BUILD_BYTES);
            },
            in -> new Handshake(in.readInt(), Bytes.readString(in, MAX_BUILD_BYTES))),
        PacketCodec.empty(2, Heartbeat.class, new Heartbeat()),
        new PacketCodec<>(3, CacheCheck.class,
            (packet, out) -> TableChecksum.writeAll(out, packet.tables()),
            in -> new CacheCheck(TableChecksum.readAll(in))),
        new PacketCodec<>(4, CacheVerified.class,
            (packet, out) -> TableChecksum.writeAll(out, packet.tables()),
            in -> new CacheVerified(TableChecksum.readAll(in))),
        new PacketCodec<>(5, Register.class,
            (packet, out) -> {
                Bytes.writeString(out, packet.username(), MAX_USERNAME_BYTES);
                Bytes.writeString(out, packet.password(), MAX_PASSWORD_BYTES);
            },
            in -> new Register(Bytes.readString(in, MAX_USERNAME_BYTES), Bytes.readString(in, MAX_PASSWORD_BYTES))),
        new PacketCodec<>(6, Login.class,
            (packet, out) -> {
                Bytes.writeString(out, packet.username(), MAX_USERNAME_BYTES);
                Bytes.writeString(out, packet.password(), MAX_PASSWORD_BYTES);
            },
            in -> new Login(Bytes.readString(in, MAX_USERNAME_BYTES), Bytes.readString(in, MAX_PASSWORD_BYTES))),
        new PacketCodec<>(7, SaveGame.class,
            (packet, out) -> Bytes.writeBytes(out, packet.data(), MAX_SAVE_BYTES),
            in -> new SaveGame(Bytes.readBytes(in, MAX_SAVE_BYTES))),
        PacketCodec.empty(8, Logout.class, new Logout()),
        new PacketCodec<>(9, WalkRoute.class,
            (packet, out) -> {
                out.writeInt(packet.seq());
                out.writeInt(packet.regionId());
                Bytes.writeTile(out, packet.start());
                Bytes.writeTiles(out, packet.steps(), MAX_ROUTE_STEPS);
            },
            in -> new WalkRoute(in.readInt(), in.readInt(), Bytes.readTile(in), Bytes.readTiles(in, MAX_ROUTE_STEPS))),
        new PacketCodec<>(11, DropItem.class,
            (packet, out) -> {
                out.writeInt(packet.slot());
                out.writeInt(packet.itemId());
            },
            in -> new DropItem(in.readInt(), in.readInt())),
        new PacketCodec<>(12, TakeGroundItem.class,
            (packet, out) -> out.writeInt(packet.uid()),
            in -> new TakeGroundItem(in.readInt())),
        new PacketCodec<>(13, Equip.class,
            (packet, out) -> {
                out.writeInt(packet.slot());
                out.writeInt(packet.itemId());
            },
            in -> new Equip(in.readInt(), in.readInt())),
        new PacketCodec<>(14, Unequip.class,
            (packet, out) -> Bytes.writeEnum(out, packet.slot()),
            in -> new Unequip(Bytes.readEnum(in, EquipmentSlot.class))),
        new PacketCodec<>(15, ItemsChanged.class,
            (packet, out) -> {
                out.writeInt(packet.seq());
                Bytes.writeEnum(out, packet.container());
                Bytes.writeList(out, packet.removed(), MAX_CHANGED_ITEMS, ClientPacket::writeAmount);
                Bytes.writeList(out, packet.added(), MAX_CHANGED_ITEMS, ClientPacket::writeAmount);
            },
            in -> new ItemsChanged(in.readInt(), Bytes.readEnum(in, ContainerKind.class),
                Bytes.readList(in, MAX_CHANGED_ITEMS, ClientPacket::readAmount),
                Bytes.readList(in, MAX_CHANGED_ITEMS, ClientPacket::readAmount))),
        new PacketCodec<>(18, Attack.class, (packet, out) -> out.writeInt(packet.npcIndex()), in -> new Attack(in.readInt())),
        new PacketCodec<>(19, ChooseCombatStyle.class, (packet, out) -> Bytes.writeEnum(out, packet.style()),
            in -> new ChooseCombatStyle(Bytes.readEnum(in, CombatStyle.class))),
        new PacketCodec<>(20, Autocast.class, (packet, out) -> out.writeInt(packet.spellId()), in -> new Autocast(in.readInt())),
        new PacketCodec<>(21, Consume.class,
            (packet, out) -> {
                out.writeInt(packet.slot());
                out.writeInt(packet.itemId());
            },
            in -> new Consume(in.readInt(), in.readInt())),
        new PacketCodec<>(22, ObjectOption.class,
            (packet, out) -> {
                Bytes.writeTile(out, packet.tile());
                out.writeInt(packet.objectId());
                Bytes.writeString(out, packet.option(), ObjectOption.MAX_OPTION_BYTES);
            },
            in -> new ObjectOption(Bytes.readTile(in), in.readInt(), Bytes.readString(in, ObjectOption.MAX_OPTION_BYTES))),
        new PacketCodec<>(23, Light.class,
            (packet, out) -> {
                out.writeInt(packet.slot());
                out.writeInt(packet.itemId());
            },
            in -> new Light(in.readInt(), in.readInt())),
        new PacketCodec<>(24, Make.class,
            (packet, out) -> {
                out.writeInt(packet.recipeId());
                out.writeBoolean(packet.station().isPresent());
                packet.station().ifPresent(tile -> Bytes.writeTile(out, tile));
            },
            in -> new Make(in.readInt(), in.readBoolean() ? Optional.of(Bytes.readTile(in)) : Optional.empty())),
        new PacketCodec<>(25, NpcOption.class,
            (packet, out) -> {
                out.writeInt(packet.npcIndex());
                Bytes.writeString(out, packet.option(), NpcOption.MAX_OPTION_BYTES);
            },
            in -> new NpcOption(in.readInt(), Bytes.readString(in, NpcOption.MAX_OPTION_BYTES))),
        new PacketCodec<>(26, BankTransfer.class,
            (packet, out) -> {
                Bytes.writeEnum(out, packet.move());
                writeMove(out, packet.slot(), packet.itemId(), packet.amount());
            },
            in -> new BankTransfer(Bytes.readEnum(in, BankMove.class), in.readInt(), in.readInt(), in.readInt())),
        PacketCodec.empty(27, DepositBackpack.class, new DepositBackpack()),
        new PacketCodec<>(28, ShopTrade.class,
            (packet, out) -> {
                Bytes.writeEnum(out, packet.move());
                writeMove(out, packet.slot(), packet.itemId(), packet.amount());
            },
            in -> new ShopTrade(Bytes.readEnum(in, ShopMove.class), in.readInt(), in.readInt(), in.readInt())),
        PacketCodec.empty(29, CloseWindow.class, new CloseWindow()),
        new PacketCodec<>(30, DialogueContinue.class,
            (packet, out) -> out.writeInt(packet.frame()),
            in -> new DialogueContinue(in.readInt())),
        new PacketCodec<>(31, DialogueChoose.class,
            (packet, out) -> {
                out.writeInt(packet.frame());
                out.writeInt(packet.choice());
            },
            in -> new DialogueChoose(in.readInt(), in.readInt())),
        new PacketCodec<>(32, PublicChat.class,
            (packet, out) -> Bytes.writeString(out, packet.text(), ChatText.MAX_BYTES),
            in -> new PublicChat(Bytes.readString(in, ChatText.MAX_BYTES))),
        new PacketCodec<>(33, PrivateMessage.class,
            (packet, out) -> {
                Bytes.writeString(out, packet.to(), MAX_USERNAME_BYTES);
                Bytes.writeString(out, packet.text(), ChatText.MAX_BYTES);
            },
            in -> new PrivateMessage(Bytes.readString(in, MAX_USERNAME_BYTES), Bytes.readString(in, ChatText.MAX_BYTES))),
        new PacketCodec<>(34, AddFriend.class,
            (packet, out) -> Bytes.writeString(out, packet.username(), MAX_USERNAME_BYTES),
            in -> new AddFriend(Bytes.readString(in, MAX_USERNAME_BYTES))),
        new PacketCodec<>(35, RemoveFriend.class,
            (packet, out) -> Bytes.writeString(out, packet.username(), MAX_USERNAME_BYTES),
            in -> new RemoveFriend(Bytes.readString(in, MAX_USERNAME_BYTES))),
        new PacketCodec<>(36, Resume.class,
            (packet, out) -> Bytes.writeBytes(out, packet.token(), ServerPacket.ResumeToken.TOKEN_BYTES),
            in -> new Resume(Bytes.readBytes(in, ServerPacket.ResumeToken.TOKEN_BYTES)))
    );

    private static void writeMove(ByteBuf out, int slot, int itemId, int amount) {
        out.writeInt(slot);
        out.writeInt(itemId);
        out.writeInt(amount);
    }

    private static void writeAmount(ByteBuf out, ItemAmount amount) {
        out.writeInt(amount.itemId());
        out.writeInt(amount.amount());
    }

    private static ItemAmount readAmount(ByteBuf in) {
        return new ItemAmount(in.readInt(), in.readInt());
    }
}
