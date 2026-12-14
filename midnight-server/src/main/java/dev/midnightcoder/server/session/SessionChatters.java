package dev.midnightcoder.server.session;

import dev.midnightcoder.server.account.LoginOutcome;
import dev.midnightcoder.server.chat.ChatRules;
import dev.midnightcoder.server.tutorial.TutorialRules;
import dev.midnightcoder.shared.tutorial.TutorialProgress;

/**
 * What chat knows of each session's player: their tutorial and whether their account is muted.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
record SessionChatters(TutorialRules<Session> tutorial) implements ChatRules.Players<Session> {

    @Override
    public boolean finishedTutorial(Session key) {
        return tutorial.progress(key)
            .map(TutorialProgress::isComplete)
            .orElse(false);
    }

    @Override
    public boolean muted(Session key) {
        return key.account()
            .map(LoginOutcome.LoggedIn::muted)
            .orElse(true);
    }
}
