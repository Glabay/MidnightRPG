package dev.midnightcoder.server;

import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.PacketCodecs;
import dev.midnightcoder.shared.net.ServerPacket;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.SslHandler;

import java.nio.file.Path;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * A bare client for the tests: it speaks TLS and packets, and records what the server sends.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
final class TestClient implements AutoCloseable {
    private final EventLoopGroup group = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());
    private final BlockingQueue<ServerPacket> received = new LinkedBlockingQueue<>();
    private final Channel channel;

    TestClient(int port, Path trustedCertificate) throws Exception {
        var tls = SslContextBuilder.forClient().trustManager(trustedCertificate.toFile()).build();
        channel = new Bootstrap()
            .group(group)
            .channel(NioSocketChannel.class)
            .handler(new ChannelInitializer<SocketChannel>() {
                @Override
                protected void initChannel(SocketChannel channel) {
                    channel.pipeline().addLast("tls", tls.newHandler(channel.alloc(), "localhost", port));
                    PacketCodecs.install(channel.pipeline(), ServerPacket.REGISTRY, ClientPacket.REGISTRY, ClientPacket.class);
                    channel.pipeline().addLast(new SimpleChannelInboundHandler<ServerPacket>() {
                        @Override
                        protected void channelRead0(ChannelHandlerContext context, ServerPacket packet) {
                            received.add(packet);
                        }

                        @Override
                        public void exceptionCaught(ChannelHandlerContext context, Throwable cause) {
                            // The tests check the outcome, a closed connection or a failed connect, not the error.
                            context.close();
                        }
                    });
                }
            })
            .connect("127.0.0.1", port)
            .sync()
            .channel();
        channel.pipeline().get(SslHandler.class).handshakeFuture().sync();
    }

    void send(ClientPacket packet) {
        channel.writeAndFlush(packet).syncUninterruptibly();
    }

    /** Sends the packet that many times in one flush, without waiting: the server may close the connection midway. */
    void flood(ClientPacket packet, int times) {
        for (var i = 0; i < times; i++) {
            channel.write(packet);
        }
        channel.flush();
    }

    /** Writes bytes straight onto the encrypted connection, past the packet and frame encoders. */
    void sendRaw(ByteBuf bytes) {
        channel.pipeline().context("frame-encoder").writeAndFlush(bytes).syncUninterruptibly();
    }

    ServerPacket next() throws InterruptedException {
        var packet = received.poll(5, TimeUnit.SECONDS);
        if (packet == null) {
            throw new AssertionError("The server sent nothing");
        }
        return packet;
    }

    /** @return the next packet of that type, passing over the game's updates sent before it */
    <P extends ServerPacket> P next(Class<P> type) throws InterruptedException {
        while (true) {
            var packet = next();
            if (type.isInstance(packet)) {
                return type.cast(packet);
            }
        }
    }

    /** @return whether the server closed the connection within the time */
    boolean closesWithin(long millis) {
        return channel.closeFuture().awaitUninterruptibly(millis);
    }

    @Override
    public void close() {
        if (group.isShuttingDown()) {
            return;
        }
        channel.close().syncUninterruptibly();
        group.shutdownGracefully(0, 100, TimeUnit.MILLISECONDS).syncUninterruptibly();
    }
}
