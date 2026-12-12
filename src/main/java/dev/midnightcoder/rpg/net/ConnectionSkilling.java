package dev.midnightcoder.rpg.net;

import dev.midnightcoder.rpg.content.skills.ServerSkilling;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * Sends the player's skilling to the server as requests.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record ConnectionSkilling(Consumer<ClientPacket> send) implements ServerSkilling {

    @Override
    public void objectOption(TilePoint tile, int objectId, String option) {
        send.accept(new ClientPacket.ObjectOption(tile, objectId, option));
    }

    @Override
    public void light(int slot, int itemId) {
        send.accept(new ClientPacket.Light(slot, itemId));
    }

    @Override
    public void make(int recipeId, Optional<TilePoint> station) {
        send.accept(new ClientPacket.Make(recipeId, station));
    }
}
