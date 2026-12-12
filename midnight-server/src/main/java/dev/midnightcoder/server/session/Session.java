package dev.midnightcoder.server.session;

import dev.midnightcoder.server.cache.CacheTransfer;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFutureListener;

import java.time.Duration;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * One client's connection. Netty's threads only queue the packets it receives; the game thread reads them and owns
 * everything else about the session.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class Session {
    private final Channel channel;
    private final Queue<ClientPacket> received = new ConcurrentLinkedQueue<>();
    private SessionState state = SessionState.HANDSHAKE;
    private long stateEnteredNanos;
    private boolean closing;
    private CacheTransfer transfer;

    public Session(Channel channel, long nowNanos) {
        this.channel = channel;
        this.stateEnteredNanos = nowNanos;
    }

    /** Called on a Netty thread when a packet arrives. */
    public void receive(ClientPacket packet) {
        received.add(packet);
    }

    /** @return the next packet received, or {@code null} when there are none */
    ClientPacket nextPacket() {
        return received.poll();
    }

    public SessionState state() {
        return state;
    }

    void moveTo(SessionState next, long nowNanos) {
        state = next;
        stateEnteredNanos = nowNanos;
    }

    Duration timeInState(long nowNanos) {
        return Duration.ofNanos(nowNanos - stateEnteredNanos);
    }

    void send(ServerPacket packet) {
        channel.writeAndFlush(packet);
    }

    /** @return whether the connection can take more without piling up in memory */
    boolean isWritable() {
        return channel.isWritable();
    }

    Optional<CacheTransfer> transfer() {
        return Optional.ofNullable(transfer);
    }

    void startTransfer(CacheTransfer transfer) {
        this.transfer = transfer;
    }

    void endTransfer() {
        transfer = null;
    }

    /** Sends a last packet, then closes the connection once it has gone; nothing more from the client is read. */
    void sendAndClose(ServerPacket packet) {
        closing = true;
        channel.writeAndFlush(packet).addListener(ChannelFutureListener.CLOSE);
    }

    void disconnect(String reason) {
        sendAndClose(new ServerPacket.Disconnect(reason));
    }

    /** @return whether the session has been told to close, or its connection has gone */
    public boolean isClosing() {
        return closing || !channel.isActive();
    }

    public boolean isClosed() {
        return !channel.isOpen();
    }

    @Override
    public String toString() {
        return "Session[%s, %s]".formatted(channel.remoteAddress(), state);
    }
}
