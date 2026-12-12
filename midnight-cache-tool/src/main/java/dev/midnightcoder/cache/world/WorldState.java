package dev.midnightcoder.cache.world;

import dev.midnightcoder.cache.regions.RegionDraft;
import javafx.scene.image.Image;

import java.util.List;
import java.util.Map;

/**
 * Everything the world map shows, read from the cache when the map opens or is refreshed.
 *
 * @param drafts     each region's maps, by region id; a region whose maps can't be read has none
 * @param overviews  each region's small picture, by region id
 * @param mismatches edges where neighbouring regions don't line up
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
record WorldState(WorldLayout layout, Map<Integer, RegionDraft> drafts, Map<Integer, Image> overviews,
                  List<EdgeCheck.Mismatch> mismatches) {
}
