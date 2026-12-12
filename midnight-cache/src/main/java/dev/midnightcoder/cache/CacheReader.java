package dev.midnightcoder.cache;

import dev.midnightcoder.cache.model.*;

import java.util.List;
import java.util.Optional;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-13
 */
public class CacheReader {
    private static CacheReader instance;

    private final CacheManager cacheManager;

    public static CacheReader getInstance() {
        if (instance == null) {
            instance = new CacheReader(new CacheManager());
            instance.load();
        }
        return instance;
    }

    /** Forgets the loaded cache, so the next {@link #getInstance()} reads the cache file again. */
    public static void reset() {
        instance = null;
    }

    public CacheReader(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    public void load() {
        cacheManager.load();
    }

    public Optional<NPCDefinition> getNPCDefinition(int id) {
        return cacheManager.getNpcs().stream()
                .filter(def -> def.getId() == id)
                .findFirst();
    }

    public Optional<ItemDefinition> getItemDefinition(int id) {
        return cacheManager.getItems().stream()
                .filter(def -> def.getId() == id)
                .findFirst();
    }

    public Optional<ObjectDefinition> getObjectDefinition(int id) {
        return cacheManager.getObjects().stream()
                .filter(def -> def.getId() == id)
                .findFirst();
    }

    public Optional<AudioDefinition> getAudioDefinition(String name) {
        return cacheManager.getAudio().stream()
                .filter(def -> def.getName().equalsIgnoreCase(name))
                .findFirst();
    }

    public Optional<AudioDefinition> getAudioDefinition(int id) {
        return cacheManager.getAudio().stream()
                .filter(def -> def.getId() == id)
                .findFirst();
    }

    public Optional<DialogueDefinition> getDialogueDefinition(String dialogueId) {
        return cacheManager.getDialogues().stream()
                .filter(def -> def.getDialogueId().equalsIgnoreCase(dialogueId))
                .findFirst();
    }

    /**
     * @return the PNG bytes of a sprite; decoding them into an image is up to whoever draws it
     */
    public Optional<byte[]> getSpritePng(int spriteId) {
        return cacheManager.getSprites().stream()
                .filter(sprite -> sprite.getId() == spriteId)
                .findFirst()
                .map(Sprite::getPngData);
    }

    public Optional<SpriteSheet> getSpriteSheet(int spriteSheetId) {
        return cacheManager.getSpriteSheets().stream()
                .filter(sheet -> sheet.getId() == spriteSheetId)
                .findFirst();
    }

    /**
     * @return the texture entry: a whole sprite, or one frame of a sprite sheet
     */
    public Optional<Texture> getTextureDefinition(int textureId) {
        return cacheManager.getTextures().stream()
                .filter(texture -> texture.getId() == textureId)
                .findFirst();
    }

    public Optional<SkillResourceDefinition> getSkillResource(int objectId) {
        return cacheManager.getSkillResources().stream()
                .filter(def -> def.getObjectId() == objectId)
                .findFirst();
    }

    public List<SkillToolDefinition> getSkillTools(String skill) {
        return cacheManager.getSkillTools().stream()
                .filter(def -> def.getSkill().equalsIgnoreCase(skill))
                .toList();
    }

    /**
     * Recipes made anywhere (no station) of the given skill that use the item as an ingredient.
     */
    public List<SkillRecipeDefinition> getRecipesUsing(int itemId, String skill) {
        return cacheManager.getSkillRecipes().stream()
                .filter(def -> def.getStationObjectId() < 0 && def.getSkill().equalsIgnoreCase(skill))
                .filter(def -> def.getInputItemId() == itemId || def.getSecondaryItemId() == itemId)
                .toList();
    }

    public List<SkillRecipeDefinition> getSkillRecipesAt(int stationObjectId) {
        return cacheManager.getSkillRecipes().stream()
                .filter(def -> def.getStationObjectId() == stationObjectId)
                .toList();
    }

    public List<NpcDropDefinition> getNpcDrops() {
        return List.copyOf(cacheManager.getNpcDrops());
    }

    public Optional<FireLogDefinition> getFireLog(int itemId) {
        return cacheManager.getFireLogs().stream()
                .filter(def -> def.getItemId() == itemId)
                .findFirst();
    }

    public List<FireLogDefinition> getFireLogs() {
        return List.copyOf(cacheManager.getFireLogs());
    }

    public Optional<WeaponDefinition> getWeaponDefinition(int itemId) {
        return cacheManager.getWeapons().stream()
                .filter(def -> def.getItemId() == itemId)
                .findFirst();
    }

    public Optional<AmmunitionDefinition> getAmmunitionDefinition(int itemId) {
        return cacheManager.getAmmunition().stream()
                .filter(def -> def.getItemId() == itemId)
                .findFirst();
    }

    public List<RegionDefinition> getRegions() {
        return List.copyOf(cacheManager.getRegions());
    }

    public Optional<RegionDefinition> getRegion(int id) {
        return cacheManager.getRegions().stream().filter(def -> def.getId() == id).findFirst();
    }

    /** @return every kind of tile the regions' maps are painted with */
    public List<TileDefinition> getTiles() {
        return cacheManager.getTiles();
    }

    public List<NpcSpawnDefinition> getNpcSpawns(int regionId) {
        return cacheManager.getNpcSpawns().stream().filter(def -> def.getRegionId() == regionId).toList();
    }

    public List<ShopDefinition> getShops() {
        return List.copyOf(cacheManager.getShops());
    }

    public List<SpellDefinition> getSpells() {
        return List.copyOf(cacheManager.getSpells());
    }

    public CacheManager getCacheManager() {
        return cacheManager;
    }
}
