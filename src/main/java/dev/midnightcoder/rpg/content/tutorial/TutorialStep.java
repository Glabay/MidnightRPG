package dev.midnightcoder.rpg.content.tutorial;

import dev.midnightcoder.rpg.content.tutorial.TutorialEvent.*;
import dev.midnightcoder.shared.item.ItemId;
import dev.midnightcoder.rpg.util.NpcId;
import dev.midnightcoder.rpg.util.ObjectId;

import java.util.Set;
import java.util.function.Predicate;

/**
 * The tutorial's steps, in order. A step with a guide first has the player talk to that guide, whose
 * dialogue explains what to do; a step with no guide shows its tip as soon as it begins. A step with no task is done
 * once its guide has been talked to.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public enum TutorialStep {
    MEET_POKEY(NpcId.POKEY, "tutorial_pokey_intro", "Getting started", null,
        null, TutorialTarget.NONE, null),
    CHOP_LOGS(NpcId.SURVIVAL_GUIDE, "tutorial_survival", "Woodcutting", "Chop a tree to get some logs.",
        null, new TutorialTarget.Objects(ObjectId.NORMAL_TREE),
        event -> event instanceof Gathered(var item) && item == ItemId.NORMAL_LOGS),
    LIGHT_FIRE(-1, null, "Firemaking", "Light a fire with your logs.",
        "Right-click your logs and choose Light. Your tinderbox will start the fire.",
        TutorialTarget.NONE, event -> event instanceof FireLit),
    CATCH_FISH(-1, null, "Fishing", "Catch a fish at the dock.",
        "Head south to the dock, right-click a fishing spot and choose Fish. You'll need your fishing rod.",
        new TutorialTarget.Objects(ObjectId.FISHING_SPOT),
        event -> event instanceof Gathered(var item) && item == ItemId.RAW_FISH),
    COOK_FISH(-1, null, "Cooking", "Cook your fish on a fire.",
        "Right-click your fire, or the cooking fire by the furnace, and choose Cook. Cooked food heals you when eaten.",
        new TutorialTarget.Objects(ObjectId.FIRE, ObjectId.COOKING_FIRE),
        event -> event instanceof Made(var item) && item == ItemId.COOKED_FISH),
    MINE_COPPER(NpcId.MINING_GUIDE, "tutorial_mining", "Mining", "Mine some copper ore.",
        null, new TutorialTarget.Objects(ObjectId.COPPER_ROCK),
        event -> event instanceof Gathered(var item) && item == ItemId.COPPER_ORE),
    MINE_TIN(-1, null, "Mining", "Mine some tin ore.",
        "Bronze is made from copper and tin. Mine a tin rock next.",
        new TutorialTarget.Objects(ObjectId.TIN_ROCK),
        event -> event instanceof Gathered(var item) && item == ItemId.TIN_ORE),
    SMELT_BRONZE(-1, null, "Smelting", "Smelt a bronze bar at the furnace.",
        "Take your ores to the furnace in the south. Right-click it and choose Smelt.",
        new TutorialTarget.Objects(ObjectId.FURNACE),
        event -> event instanceof Made(var item) && item == ItemId.BRONZE_BAR),
    SMITH_BRONZE(-1, null, "Smithing", "Smith something from your bronze bar.",
        "Right-click the anvil beside the furnace and choose Smith. A dagger needs just one bar and your hammer.",
        new TutorialTarget.Objects(ObjectId.ANVIL),
        event -> event instanceof Made(var item) && Products.SMITHED.contains(item)),
    KILL_CHICKEN(NpcId.COMBAT_GUIDE, "tutorial_combat", "Combat", "Kill a chicken.",
        null, new TutorialTarget.Npc(NpcId.CHICKEN),
        event -> event instanceof Killed(var npc) && npc == NpcId.CHICKEN),
    FLETCH_ARROWS(-1, null, "Fletching", "Fletch some headless arrows.",
        "Pick up the chicken's feathers. Right-click logs and choose Fletch to carve arrow shafts with your knife, then Fletch the shafts to add the feathers.",
        TutorialTarget.NONE,
        event -> event instanceof Made(var item) && item == ItemId.HEADLESS_ARROW),
    CRAFT_LEATHER(-1, null, "Crafting", "Craft some leather armour.",
        "Kill a cow in the east field for its hide. Right-click the cowhide and choose Craft. Your needle does the sewing.",
        new TutorialTarget.Npc(NpcId.COW),
        event -> event instanceof Made(var item) && Products.LEATHER.contains(item)),
    OPEN_BANK(-1, null, "Banking", "Open your bank.",
        "The Banker in the north-east house keeps your items safe. Right-click the Banker and choose Bank.",
        new TutorialTarget.Npc(NpcId.BANKER), event -> event instanceof BankOpened),
    RETURN_TO_POKEY(NpcId.POKEY, "tutorial_pokey_farewell", "Setting sail", null,
        null, TutorialTarget.NONE, null);

    /** Held apart from the enum because its constants can't refer to the enum's own static fields. */
    private static final class Products {
        static final Set<Integer> SMITHED = Set.of(ItemId.BRONZE_DAGGER, ItemId.BRONZE_HATCHET,
            ItemId.BRONZE_PICKAXE, ItemId.BRONZE_HELMET, ItemId.BRONZE_ARROWHEADS, ItemId.BRONZE_SWORD,
            ItemId.BRONZE_SHIELD, ItemId.BRONZE_PLATELEGS, ItemId.BRONZE_PLATEBODY);
        static final Set<Integer> LEATHER = Set.of(ItemId.LEATHER_VAMBRACES, ItemId.LEATHER_COWL,
            ItemId.LEATHER_CHAPS, ItemId.LEATHER_BODY);
    }

    private final int guideNpcId;
    private final String briefingDialogueId;
    private final String title;
    private final String objective;
    private final String tip;
    private final TutorialTarget target;
    private final Predicate<TutorialEvent> task;

    TutorialStep(int guideNpcId, String briefingDialogueId, String title, String objective, String tip,
                 TutorialTarget target, Predicate<TutorialEvent> task) {
        this.guideNpcId = guideNpcId;
        this.briefingDialogueId = briefingDialogueId;
        this.title = title;
        this.objective = objective;
        this.tip = tip;
        this.target = target;
        this.task = task;
    }

    public boolean hasGuide() {
        return briefingDialogueId != null;
    }

    public int getGuideNpcId() {
        return guideNpcId;
    }

    public String getBriefingDialogueId() {
        return briefingDialogueId;
    }

    public boolean hasTask() {
        return task != null;
    }

    public boolean isCompletedBy(TutorialEvent event) {
        return task != null && task.test(event);
    }

    public String getTitle() {
        return title;
    }

    public String getObjective() {
        return objective;
    }

    /**
     * @return the hint shown when the step begins, or {@code null} for a step whose guide explains it
     */
    public String getTip() {
        return tip;
    }

    public TutorialTarget getTarget() {
        return target;
    }

    /**
     * @return the step after this one, or {@code null} for the last
     */
    public TutorialStep next() {
        var steps = values();
        return ordinal() + 1 < steps.length ? steps[ordinal() + 1] : null;
    }

    /**
     * @return the step's number counting from 1, for showing progress
     */
    public int number() {
        return ordinal() + 1;
    }
}
