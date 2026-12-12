package dev.midnightcoder.rpg.client;

import dev.midnightcoder.shared.inventory.ContainerKind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests how the screen's copy of a container follows the changes sent to it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("ClientContainers")
class ClientContainersTest {
    private final ClientContainers containers = new ClientContainers();

    @Test
    @DisplayName("a container nothing was sent for is empty")
    void unknownContainerIsEmpty() {
        assertEquals(0, containers.size(ContainerKind.BANK));
        assertNull(containers.get(ContainerKind.BANK, 0));
        assertEquals(0, containers.count(ContainerKind.BANK, 1));
    }

    @Test
    @DisplayName("a smaller size drops the slots past the end, as when the bank shrinks")
    void shrinks() {
        containers.apply(new ClientEvent.ContainerChanged(ContainerKind.BANK, 3, List.of()));
        assertEquals(3, containers.size(ContainerKind.BANK));
        containers.apply(new ClientEvent.ContainerChanged(ContainerKind.BANK, 1, List.of()));
        assertEquals(1, containers.size(ContainerKind.BANK));
        assertNull(containers.get(ContainerKind.BANK, 2));
    }
}
