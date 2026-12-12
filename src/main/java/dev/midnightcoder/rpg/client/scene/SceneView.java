package dev.midnightcoder.rpg.client.scene;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.camera.Camera2D;
import dev.midnightcoder.rpg.world.EntityRef;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Something the screen draws in the world, built from what the game sent about it, that the player can click.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public sealed interface SceneView permits MobView, ObjectView, GroundItemView {

    /** @return what the game calls this when the player picks one of its options */
    EntityRef ref();

    /** @return the title of its right-click menu */
    String name();

    /** @return its right-click options, in order */
    List<String> options();

    /** @return what a left click does, if anything */
    default Optional<String> defaultOption() {
        return Optional.empty();
    }

    /** @return whether the world pixel is on it */
    boolean contains(int worldX, int worldY);

    void update(double delta);

    void render(Renderer renderer, Camera2D camera);

    /** @return the options that are set, skipping the blank ones a definition leaves */
    static List<String> optionsOf(String[] actions) {
        return actions == null ? List.of() : Arrays.stream(actions).filter(action -> action != null && !action.isBlank()).toList();
    }
}
