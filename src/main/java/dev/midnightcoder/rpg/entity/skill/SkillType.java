package dev.midnightcoder.rpg.entity.skill;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-03
 */
public enum SkillType {
   ATTACK("⚔"),
   STRENGTH("\uD83D\uDCAA"),
   DEFENCE("\uD83D\uDEE1\uFE0F"),
   RANGED("\uD83C\uDFF9"),
   MAGIC("\uD83D\uDD2E"),
   HITPOINTS("♥"),
   MINING("⛏"),
   BLACKSMITH("\uD83D\uDD28"),
   WOODCUTTING("\uD83C\uDF34"),
   FISHING("\uD83C\uDFA3"),
   COOKING("♨\uFE0F"),
   FIREMAKING("\uD83D\uDD25"),
   FLETCHING("\u27B6"),
   CRAFTING("\u2702")
    ;

    private final String SkillIcon;

    SkillType(String skillIcon) {
        SkillIcon = skillIcon;
    }

    public String getSkillIcon() {
        return SkillIcon;
    }

    /**
     * Resolves a skill name stored in the cache.
     *
     * @throws IllegalStateException if the cache refers to a skill the game does not have
     */
    public static SkillType fromCache(String name) {
        try {
            return valueOf(name.strip().toUpperCase());
        }
        catch (IllegalArgumentException | NullPointerException e) {
            throw new IllegalStateException("Cache refers to unknown skill: '%s'".formatted(name), e);
        }
    }

    public String getDisplayName() {
        return name().charAt(0) + name().substring(1).toLowerCase();
    }
}
