package dev.midnightcoder.rpg.dialogue.frame.impl;

import dev.midnightcoder.rpg.dialogue.frame.DialogueFrame;

/**
 * Ends the dialogue and runs a named game action, such as opening the bank. The name is the frame's text in the cache.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class ActionFrame extends DialogueFrame {
    private final String action;

    public ActionFrame(String id, String speaker, String action) {
        super(id, speaker);
        this.action = action;
    }

    public String getAction() {
        return action;
    }

    @Override
    public String getText() {
        return action;
    }
}
