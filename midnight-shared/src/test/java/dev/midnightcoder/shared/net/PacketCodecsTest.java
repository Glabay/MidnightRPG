package dev.midnightcoder.shared.net;

import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.inventory.SlotContents;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.combat.CombatStyle;
import dev.midnightcoder.shared.item.ItemAmount;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.tutorial.TutorialStep;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import io.netty.handler.codec.TooLongFrameException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Sends every packet across a pair of channels and checks it arrives unchanged, and that broken frames are refused.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
class PacketCodecsTest {
    private final EmbeddedChannel client = new EmbeddedChannel();
    private final EmbeddedChannel server = new EmbeddedChannel();

    PacketCodecsTest() {
        PacketCodecs.install(client.pipeline(), ServerPacket.REGISTRY, ClientPacket.REGISTRY, ClientPacket.class);
        PacketCodecs.install(server.pipeline(), ClientPacket.REGISTRY, ServerPacket.REGISTRY, ServerPacket.class);
    }

    @AfterEach
    void close() {
        client.finishAndReleaseAll();
        server.finishAndReleaseAll();
    }

    static List<ClientPacket> clientPackets() {
        var tables = List.of(new TableChecksum("items", 0xFFFF_FFFFL, 75), new TableChecksum("maps", 7, 0));
        return List.of(new ClientPacket.Handshake(Protocol.VERSION, "dev-ü"), new ClientPacket.Heartbeat(),
            new ClientPacket.CacheCheck(tables), new ClientPacket.CacheCheck(List.of()), new ClientPacket.CacheVerified(tables),
            new ClientPacket.Register("Zezima", "correct horse"), new ClientPacket.Login("zezima", "pässwörd"),
            new ClientPacket.SaveGame(new byte[ClientPacket.MAX_SAVE_BYTES]), new ClientPacket.Logout(),
            new ClientPacket.WalkRoute(7, 3, new TilePoint(10, 12), List.of(new TilePoint(11, 12), new TilePoint(12, 13))),
            new ClientPacket.WalkRoute(8, 0, new TilePoint(0, 65535), List.of()),
            new ClientPacket.DropItem(19, 74), new ClientPacket.TakeGroundItem(1234), new ClientPacket.Equip(0, 15),
            new ClientPacket.Unequip(EquipmentSlot.QUIVER),
            new ClientPacket.ItemsChanged(4, ContainerKind.BACKPACK, List.of(new ItemAmount(74, 10)),
                List.of(new ItemAmount(10, 1), new ItemAmount(11, 2))),
            new ClientPacket.ItemsChanged(5, ContainerKind.EQUIPMENT, List.of(), List.of()),
            new ClientPacket.Attack(3),
            new ClientPacket.ChooseCombatStyle(CombatStyle.RAPID),
            new ClientPacket.Autocast(ClientPacket.Autocast.NO_SPELL),
            new ClientPacket.Consume(4, 315),
            new ClientPacket.ObjectOption(new TilePoint(9, 3), 14, "Chop"),
            new ClientPacket.Light(2, 10),
            new ClientPacket.Make(7, Optional.of(new TilePoint(4, 4))),
            new ClientPacket.Make(8, Optional.empty()),
            new ClientPacket.NpcOption(12, "Bank"),
            new ClientPacket.BankTransfer(ClientPacket.BankMove.WITHDRAW, 3, 10, Integer.MAX_VALUE),
            new ClientPacket.DepositBackpack(),
            new ClientPacket.ShopTrade(ClientPacket.ShopMove.SELL, 27, 54, 5),
            new ClientPacket.CloseWindow(),
            new ClientPacket.DialogueContinue(3),
            new ClientPacket.DialogueChoose(4, 1),
            new ClientPacket.PublicChat("Hello, world"),
            new ClientPacket.PrivateMessage("Zezima", "Hello, you"),
            new ClientPacket.AddFriend("Zezima"),
            new ClientPacket.RemoveFriend("Zezima"),
            new ClientPacket.Resume(new byte[ServerPacket.ResumeToken.TOKEN_BYTES]));
    }

    static List<ServerPacket> serverPackets() {
        return List.of(
            new ServerPacket.HandshakeAccepted(),
            new ServerPacket.HandshakeRejected(3, "Your game is out of date."),
            new ServerPacket.Heartbeat(),
            new ServerPacket.Disconnect("Timed out"),
            new ServerPacket.CacheUpdatePlan(List.of("items", "maps"), List.of("old"), 123_456_789L),
            new ServerPacket.CacheChunk("audio", false, new byte[ServerPacket.MAX_CHUNK_BYTES]),
            new ServerPacket.CacheChunk("items", true, new byte[]{1, 2, 3}),
            new ServerPacket.CacheReady(),
            new ServerPacket.LoginAccepted("Zezima", true, new byte[0]),
            new ServerPacket.LoginAccepted("Zezima", false, new byte[]{9, 8, 7}),
            new ServerPacket.LoginRefused("That username is taken."),
            new ServerPacket.PlayerSync(7, 1, new TilePoint(40, 41), true, new ServerPacket.Skilling(4, 3, 2), List.of(
                new ServerPacket.OtherPlayer(2, "Zezima", new TilePoint(42, 41), 7, 10, ServerPacket.Skilling.NONE),
                new ServerPacket.OtherPlayer(5, "Woox", new TilePoint(1, 1), 99, 99, new ServerPacket.Skilling(7, 4, 9)))),
            new ServerPacket.PlayerSync(0, 0, new TilePoint(37, 50), false, ServerPacket.Skilling.NONE, List.of()),
            new ServerPacket.ContainerUpdate(9, ContainerKind.BANK, 500, List.of(new SlotContents(499, 74, Integer.MAX_VALUE),
                SlotContents.empty(0))),
            new ServerPacket.ContainerUpdate(0, ContainerKind.BACKPACK, 20, List.of()),
            new ServerPacket.GroundItemUpdate(4, List.of(new ServerPacket.GroundStack(7, 74, 100, new TilePoint(3, 4))),
                List.of(1, 2)),
            new ServerPacket.GameMessage("You don't have enough inventory space."),
            new ServerPacket.SkillUpdate(SkillType.HITPOINTS, 1154),
            new ServerPacket.NpcUpdate(2, List.of(new ServerPacket.NpcState(7, 4, new TilePoint(5, 6), 8, 8, ""),
                new ServerPacket.NpcState(8, 17, new TilePoint(9, 9), 10, 10, "citizen_market"))),
            new ServerPacket.HitShown(new ServerPacket.MobRef(ServerPacket.MobKind.NPC, 7), 3),
            new ServerPacket.ProjectileShown(new ServerPacket.MobRef(ServerPacket.MobKind.YOU, 0),
                new ServerPacket.MobRef(ServerPacket.MobKind.PLAYER, 4), 12),
            new ServerPacket.HealthUpdate(6, 10),
            new ServerPacket.Killed(4),
            new ServerPacket.Died(),
            new ServerPacket.SkillDone(ServerPacket.SkillDoneKind.FIRE_LIT, 10),
            new ServerPacket.ObjectUpdate(2, List.of(new ServerPacket.ObjectChange(new TilePoint(3, 4), 6),
                new ServerPacket.ObjectChange(new TilePoint(5, 1), ServerPacket.ObjectChange.NONE))),
            new ServerPacket.WindowOpened(ServerPacket.WindowKind.SHOP, 9, "Highmoor Général Store", true),
            new ServerPacket.WindowOpened(ServerPacket.WindowKind.BANK, 4, "", false),
            new ServerPacket.WindowClosed(),
            new ServerPacket.TutorialUpdate(TutorialStep.CATCH_FISH, true, false),
            new ServerPacket.DialogueShown(3, "Pokey", "Ready to sail, %s?", List.of("Yes", "Not yet")),
            new ServerPacket.DialogueShown(4, "", "Welcome.", List.of()),
            new ServerPacket.DialogueClosed(),
            new ServerPacket.InfoShown("Survival Guide", "Your task: Light a fire."),
            new ServerPacket.LoggedOut(),
            new ServerPacket.LogoutRefused(4),
            new ServerPacket.PublicChatMessage("Zezima", "Selling lobbies"),
            new ServerPacket.PrivateMessageReceived("Zezima", "hey"),
            new ServerPacket.PrivateMessageSent("Bob", "hey back"),
            new ServerPacket.FriendList(List.of(new ServerPacket.FriendStatus("Bob", true),
                new ServerPacket.FriendStatus("Zezima", false))),
            new ServerPacket.ResumeToken(new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20,
                21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32}),
            new ServerPacket.ShopStock(List.of(new ServerPacket.StockLine(0, 10, 10), new ServerPacket.StockLine(29, 3, 0))));
    }

    @ParameterizedTest
    @MethodSource("clientPackets")
    @DisplayName("client packets reach the server unchanged")
    void clientRoundTrip(ClientPacket packet) {
        client.writeOutbound(packet);
        server.writeInbound(sent(client));
        assertEquals(packet, server.readInbound());
    }

    @ParameterizedTest
    @MethodSource("serverPackets")
    @DisplayName("server packets reach the client unchanged")
    void serverRoundTrip(ServerPacket packet) {
        server.writeOutbound(packet);
        client.writeInbound(sent(server));
        assertEquals(packet, client.readInbound());
    }

    @Test
    @DisplayName("packets split across reads, or sent together, are read whole")
    void framing() {
        client.writeOutbound(new ClientPacket.Handshake(1, "a"), new ClientPacket.Heartbeat());
        var joined = sent(client);
        server.writeInbound(joined.readRetainedSlice(3));
        assertNull(server.readInbound(), "nothing is read until the frame is whole");
        server.writeInbound(joined.readRetainedSlice(joined.readableBytes()));
        joined.release();
        assertEquals(new ClientPacket.Handshake(1, "a"), server.readInbound());
        assertEquals(new ClientPacket.Heartbeat(), server.readInbound());
    }

    @Test
    @DisplayName("a route longer than any real one isn't sent")
    void longRoute() {
        var client = new EmbeddedChannel();
        PacketCodecs.install(client.pipeline(), ServerPacket.REGISTRY, ClientPacket.REGISTRY, ClientPacket.class);
        var steps = java.util.Collections.nCopies(ClientPacket.MAX_ROUTE_STEPS + 1, new TilePoint(1, 1));
        assertThrows(Exception.class, () -> client.writeOutbound(new ClientPacket.WalkRoute(1, 0, new TilePoint(1, 1), steps)));
    }

    @Test
    @DisplayName("a container or slot that doesn't exist is refused")
    void unknownEnum() {
        var payload = Unpooled.buffer().writeByte(14).writeByte(EquipmentSlot.values().length);
        assertThrows(DecoderException.class, () -> server.writeInbound(lengthPrefixed(payload)));
    }

    @Test
    @DisplayName("a password never shows in a packet's description")
    void passwordsHidden() {
        assertFalse(new ClientPacket.Login("zezima", "hunter2").toString().contains("hunter2"));
        assertFalse(new ClientPacket.Register("zezima", "hunter2").toString().contains("hunter2"));
    }

    @Test
    @DisplayName("an unknown opcode is refused")
    void unknownOpcode() {
        var error = assertThrows(DecoderException.class, () -> server.writeInbound(frame(200)));
        assertEquals("Unknown opcode 200", error.getMessage().substring(error.getMessage().indexOf("Unknown")));
    }

    @Test
    @DisplayName("bytes left over after a packet are refused")
    void leftOverBytes() {
        assertThrows(DecoderException.class, () -> server.writeInbound(frame(2, 7)));
    }

    @Test
    @DisplayName("a packet cut short is refused")
    void truncated() {
        assertThrows(DecoderException.class, () -> server.writeInbound(frame(1, 0, 0)));
    }

    @Test
    @DisplayName("text longer than its limit is refused when read, and when written")
    void longText() {
        var payload = Unpooled.buffer().writeByte(1).writeInt(1).writeShort(ClientPacket.MAX_BUILD_BYTES + 1)
            .writeZero(ClientPacket.MAX_BUILD_BYTES + 1);
        assertThrows(DecoderException.class, () -> server.writeInbound(lengthPrefixed(payload)));
        var tooLong = new ClientPacket.Handshake(1, "x".repeat(ClientPacket.MAX_BUILD_BYTES + 1));
        assertThrows(EncoderException.class, () -> client.writeOutbound(tooLong));
    }

    @Test
    @DisplayName("a frame claiming more than the limit is refused before it arrives")
    void oversizedFrame() {
        var header = Unpooled.buffer().writeInt(Protocol.MAX_FRAME_BYTES + 1).writeByte(2);
        assertThrows(TooLongFrameException.class, () -> server.writeInbound(header));
    }

    @Test
    @DisplayName("a packet over the frame limit is refused when written")
    void oversizedPacket() {
        var registry = new PacketRegistry<String>(new PacketCodec<>(9, String.class,
            (_, out) -> out.writeZero(Protocol.MAX_FRAME_BYTES + 1), _ -> "huge"));
        var channel = new EmbeddedChannel();
        PacketCodecs.install(channel.pipeline(), registry, registry, String.class);
        assertThrows(EncoderException.class, () -> channel.writeOutbound("huge"));
        channel.finishAndReleaseAll();
    }

    @Test
    @DisplayName("a chunk claiming more bytes than the limit is refused")
    void oversizedChunk() {
        var payload = Unpooled.buffer().writeByte(6).writeShort(1).writeByte('a').writeBoolean(true)
            .writeInt(ServerPacket.MAX_CHUNK_BYTES + 1).writeZero(ServerPacket.MAX_CHUNK_BYTES + 1);
        assertThrows(DecoderException.class, () -> client.writeInbound(lengthPrefixed(payload)));
    }

    @Test
    @DisplayName("two packets can't share an opcode")
    void duplicateOpcode() {
        assertThrows(IllegalArgumentException.class, () -> new PacketRegistry<Object>(
            PacketCodec.empty(1, ClientPacket.Heartbeat.class, new ClientPacket.Heartbeat()),
            PacketCodec.empty(1, ServerPacket.Heartbeat.class, new ServerPacket.Heartbeat())));
    }

    /** @return everything the channel wrote, as the bytes the other end would read */
    private static ByteBuf sent(EmbeddedChannel channel) {
        var joined = Unpooled.buffer();
        for (ByteBuf part; (part = channel.readOutbound()) != null; part.release()) {
            joined.writeBytes(part);
        }
        return joined;
    }

    private static ByteBuf frame(int... bytes) {
        var payload = Unpooled.buffer();
        for (var value : bytes) {
            payload.writeByte(value);
        }
        return lengthPrefixed(payload);
    }

    private static ByteBuf lengthPrefixed(ByteBuf payload) {
        var frame = Unpooled.buffer().writeInt(payload.readableBytes()).writeBytes(payload);
        payload.release();
        return frame;
    }
}
