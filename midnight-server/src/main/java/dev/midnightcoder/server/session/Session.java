package dev.midnightcoder.server.session;

import dev.midnightcoder.server.account.LoginOutcome;
import dev.midnightcoder.server.cache.CacheTransfer;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFutureListener;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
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
    private final ServerStats stats;
    private final Queue<ClientPacket> received = new ConcurrentLinkedQueue<>();
    private final PacketBudget budget = new PacketBudget();
    private volatile boolean overBudget;
    private SessionState state = SessionState.HANDSHAKE;
    private long stateEnteredNanos;
    private boolean closing;
    private CacheTransfer transfer;
    private CompletableFuture<LoginOutcome> login;
    private int refusedLogins;
    private LoginOutcome.LoggedIn account;

    public Session(Channel channel, long nowNanos, ServerStats stats) {
        this.channel = channel;
        this.stats = stats;
        this.stateEnteredNanos = nowNanos;
    }

    /** Called on a Netty thread when a packet arrives. Past the budget nothing more is taken from the connection. */
    public void receive(ClientPacket packet, long nowNanos) {
        if (overBudget) {
            return;
        }
        if (! budget.take(nowNanos)) {
            overBudget = true;
            return;
        }
        stats.packetIn();
        received.add(packet);
    }

    /** @return whether the client sent more packets than a connection may */
    boolean overBudget() {
        return overBudget;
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
        stats.packetOut();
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

    /** @return the address the client connects from, for limits on logging in */
    InetAddress address() {
        return channel.remoteAddress() instanceof InetSocketAddress socket
            ? socket.getAddress()
            : InetAddress.getLoopbackAddress();
    }

    Optional<CompletableFuture<LoginOutcome>> login() {
        return Optional.ofNullable(login);
    }

    void startLogin(CompletableFuture<LoginOutcome> login) {
        this.login = login;
    }

    void endLogin() {
        login = null;
    }

    /** @return how many logins this connection has had refused, counting this one */
    int refuseLogin() {
        return ++ refusedLogins;
    }

    /** @return the account logged in on this session, if any */
    Optional<LoginOutcome.LoggedIn> account() {
        return Optional.ofNullable(account);
    }

    void setAccount(LoginOutcome.LoggedIn account) {
        this.account = account;
    }

    /** Sends a last packet, then closes the connection once it has gone; nothing more from the client is read. */
    void sendAndClose(ServerPacket packet) {
        closing = true;
        stats.packetOut();
        channel.writeAndFlush(packet)
            .addListener(ChannelFutureListener.CLOSE);
    }

    /**
     * Tells the client the server is shutting down and closes the connection once that has gone. Unlike
     * {@link #disconnect}, what the client already sent, such as a last save, is still acted on.
     */
    void shutDown(String reason) {
        stats.packetOut();
        channel.writeAndFlush(new ServerPacket.Disconnect(reason))
            .addListener(ChannelFutureListener.CLOSE);
    }

    void disconnect(String reason) {
        sendAndClose(new ServerPacket.Disconnect(reason));
    }

    /** @return whether the server has decided to close the session */
    boolean closeRequested() {
        return closing;
    }

    /** @return whether the session has been told to close, or its connection has gone */
    public boolean isClosing() {
        return closing || ! channel.isActive();
    }

    public boolean isClosed() {
        return ! channel.isOpen();
    }

    @Override
    public String toString() {
        return account == null
            ? "Session[%s, %s]".formatted(channel.remoteAddress(), state)
            : "Session[%s, %s, %s]".formatted(channel.remoteAddress(), state, account.username());
    }
}
