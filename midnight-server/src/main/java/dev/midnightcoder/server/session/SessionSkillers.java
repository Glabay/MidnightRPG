package dev.midnightcoder.server.session;

import dev.midnightcoder.server.item.ItemRules;
import dev.midnightcoder.server.item.PlayerItems;
import dev.midnightcoder.server.skill.SkillRules;
import dev.midnightcoder.server.skill.SkillingRules;
import dev.midnightcoder.server.tutorial.TutorialRules;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.WorldRules;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.tutorial.TutorialEvent;

import java.util.Optional;

/**
 * What skilling needs of a session's player, from where they stand, the items they hold and the skills they have.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
record SessionSkillers(
    WorldRules<Session> world,
    ItemRules<Session> items,
    SkillRules<Session> skills,
    TutorialRules<Session> tutorial
) implements SkillingRules.Players<Session> {

    @Override
    public Optional<Presence> presence(Session key) {
        return world.presence(key);
    }

    @Override
    public int level(Session key, SkillType skill) {
        return skills.owned(key)
            .map(owned -> owned.skills()
                .level(skill))
            .orElse(1);
    }

    @Override
    public void addExperience(Session key, SkillType skill, int amount) {
        skills.owned(key)
            .ifPresent(owned -> owned.skills()
                .addExperience(skill, amount));
    }

    @Override
    public Optional<PlayerItems> items(Session key) {
        return items.owned(key)
            .map(ItemRules.Owned::items);
    }

    @Override
    public void message(Session key, String text) {
        key.send(new ServerPacket.GameMessage(text));
    }

    @Override
    public void done(Session key, ServerPacket.SkillDone done) {
        key.send(done);
        tutorial.onEvent(
            key, switch (done.kind()) {
                case GATHERED -> new TutorialEvent.Gathered(done.itemId());
                case MADE -> new TutorialEvent.Made(done.itemId());
                case FIRE_LIT -> new TutorialEvent.FireLit();
            }
        );
    }
}
