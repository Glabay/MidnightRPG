package dev.midnightcoder.rpg.net;

import dev.midnightcoder.shared.net.ServerPacket;

/**
 * What Netty's thread saw on the connection, waiting for the game thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
sealed interface ConnectionEvent {

    record Received(ServerPacket packet) implements ConnectionEvent {
    }

    record Failed(String message) implements ConnectionEvent {
    }

    record Closed() implements ConnectionEvent {
    }
}
