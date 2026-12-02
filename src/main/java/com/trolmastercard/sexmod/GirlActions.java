package com.trolmastercard.sexmod;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Per-character action menus, with the item prices recovered from the 1.12.2 source.
 * Each scene is a chain of clips: one-shot clips advance on their own, looping clips wait for
 * the player's "next stage" key, and the scene ends after its last one-shot clip.
 */
public final class GirlActions {
    public static final String STRIP = "strip";
    public static final String DRESS = "dress";
    public static final String FOLLOW = "follow";
    public static final String UNFOLLOW = "unfollow";
    public static final String SET_HOME = "sethome";
    public static final String GO_HOME = "gohome";
    public static final String EQUIPMENT = "equipment";
    public static final String STORAGE = "storage";
    public static final String RIDE = "ride";

    /** A second price, whether only her master may choose it, and the payment clip played first for customers who pay. */
    public record Extras(@Nullable Item cost2, int count2, boolean masterOnly, @Nullable String paymentClip) {
        public static final Extras NONE = new Extras(null, 0, false, null);
    }

    public record Action(String id, @Nullable Item cost, int count, boolean partner, boolean stripFirst, List<String> stages, GirlBeds.Rule bed, Extras extras) {
        public Action(String id, @Nullable Item cost, int count, boolean partner, boolean stripFirst, List<String> stages) {
            this(id, cost, count, partner, stripFirst, stages, GirlBeds.Rule.NONE, Extras.NONE);
        }

        public Action(String id, @Nullable Item cost, int count, boolean partner, boolean stripFirst, List<String> stages, GirlBeds.Rule bed) {
            this(id, cost, count, partner, stripFirst, stages, bed, Extras.NONE);
        }

        /** The same action with other stages (a payment clip in front, say). */
        public Action withStages(List<String> newStages) {
            return new Action(this.id, this.cost, this.count, this.partner, this.stripFirst, newStages, this.bed, this.extras);
        }

        public String translationKey() {
            return "action.sexmod." + this.id;
        }
    }

    private static final Map<GirlType, List<Action>> ACTIONS = new EnumMap<>(GirlType.class);

    static {
        add(GirlType.JENNY, scene("blowjob", Items.EMERALD, 3, true, "blowjobintro", "blowjobsuck", "blowjobthrust", "blowjobcum"));
        add(GirlType.JENNY, scene("boobjob", Items.ENDER_PEARL, 2, true, "paizuri_start", "paizuri_slow", "paizuri_fast", "paizuri_cum"));
        add(GirlType.JENNY, bedScene(GirlBeds.Rule.ANY, "doggy", Items.DIAMOND, 2, true, "doggygoonbed", "doggystart", "doggyslow", "doggyfast_soft", "doggyfast_hard", "doggycum"));
        add(GirlType.JENNY, solo("wave", "wave"));

        add(GirlType.ELLIE, scene("missionary", null, 0, true, "missionary_start", "missionary_slow", "missionary_fast", "missionary_cum"));
        add(GirlType.ELLIE, scene("cowgirl", null, 0, true, "cowgirlstart", "cowgirlslow2", "cowgirlfast", "cowgirlcum"));
        add(GirlType.ELLIE, scene("carry", null, 0, true, "carry_intro", "carry_slow1", "carry_slow2", "carry_fast", "carry_cum"));
        add(GirlType.ELLIE, scene("hug", null, 0, false, "hug"));

        add(GirlType.BIA, bedScene(GirlBeds.Rule.END, "anal", null, 0, true, "anal_prepare", "anal_start", "anal_slow", "anal_fast", "anal_cum"));
        add(GirlType.BIA, bedScene(GirlBeds.Rule.END, "prone_doggy", null, 0, true, "sitdown", "prone_doggy_intro", "prone_doggy_insert", "prone_doggy_soft", "prone_doggy_hard1", "prone_doggy_cum"));
        add(GirlType.BIA, scene("headpat", null, 0, false, "headpat"));
        add(GirlType.BIA, solo("wave", "wave"));
        add(GirlType.BIA, solo("talk", "talk_horny", "talk_response"));

        add(GirlType.BEE, scene("sex", null, 0, false, "sex_start", "sex_slow", "sex_fast", "sex_cum"));

        add(GirlType.LUNA, bedScene(GirlBeds.Rule.ANY, "sex", Items.COD, 3, false, "sitting_intro", "sitting_slow", "sitting_fast", "sitting_cum"));
        add(GirlType.LUNA, scene("touch_boobs", Items.SALMON, 2, false, "touch_boobs_intro", "touch_boobs_slow", "touch_boobs_fast", "touch_boobs_cum"));
        add(GirlType.LUNA, scene("headpat", null, 0, false, "head_pat"));

        add(GirlType.ALLIE, scene("deepthroat", null, 0, false, "deepthroat_prepare", "deepthroat_start", "deepthroat_slow", "deepthroat_fast", "deepthroat_cum"));
        add(GirlType.ALLIE, scene("reverse_cowgirl", null, 0, false, "reverse_cowgirl_start", "reverse_cowgirl_slow1", "reverse_cowgirl_fasts", "reverse_cowgirl_cum"));
        add(GirlType.ALLIE, solo("rich", "rich"));

        add(GirlType.SLIME, scene("doggy", null, 0, true, "doggystart", "doggyslow", "doggyfast", "doggycum"));
        add(GirlType.SLIME, scene("blowjob", null, 0, true, "blowjobsuck", "blowjobthrust", "blowjobcum"));

        // Galath's tamed menu (the original's cowgirl / anal / ride); "bed" is the morning scene, also offered here.
        add(GirlType.GALATH, scene("cowgirl", null, 0, false, "cowgirl_intro", "cowgirl0", "cowgirl1", "cowgirl2", "cowgirl_cum"));
        add(GirlType.GALATH, scene("anal", null, 0, false, "corrupt_intro", "corrupt_slow", "corrupt_hard", "corrupt_cum"));
        add(GirlType.GALATH, scene("bed", null, 0, false, "bed_slow", "bed_fast", "bed_cum"));
        add(GirlType.GALATH, new Action(RIDE, null, 0, false, false, List.of("controlled_flight")));
        // her wild pounce (the escape minigame runs against it) and the taming scene of a knocked-out Galath: no menu offers these
        add(GirlType.GALATH, scene("rape", null, 0, false, "rape_intro", "rape0", "rape_cum"));
        add(GirlType.GALATH, scene("corrupt", null, 0, false, "corrupt_intro", "corrupt_slow", "corrupt_hard", "corrupt_cum", "give_coin"));
        // the threesome with her Manglelie (offered only to a master whose Galath has one)
        add(GirlType.GALATH, scene("threesome", null, 0, false, "double_holding_slow", "double_holding_soft", "double_holding_hard", "double_holding_cum"));

        // Kobold: customers pay three gold ingots and an iron pickaxe (after the payment clip); only her master gets the mating press.
        Extras kobold = new Extras(Items.IRON_PICKAXE, 1, false, "paymentBackpack");
        add(GirlType.KOBOLD, new Action("oral", Items.GOLD_INGOT, 3, true, false, List.of("blowjobStart", "blowjobSlowL", "blowjobFast", "blowjobCum"), GirlBeds.Rule.NONE, kobold));
        add(GirlType.KOBOLD, new Action("anal", Items.GOLD_INGOT, 3, true, false, List.of("analStart", "analSoft", "analHard", "analCum"), GirlBeds.Rule.NONE, kobold));
        add(GirlType.KOBOLD, new Action("mating", null, 0, true, false, List.of("mating_press_start", "mating_press_soft", "mating_press_hard", "mating_press_cum"),
                GirlBeds.Rule.NONE, new Extras(null, 0, true, null)));


        // Goblin: the paizuri (from the shoulder pad or the caught thief's menu), the nelson, and the queen's breeding (never offered in a menu).
        add(GirlType.GOBLIN, scene("paizuri", null, 0, false, "paizuri_start", "paizuri_idle", "paizuri_slow", "paizuri_fast", "paizuri_cum"));
        add(GirlType.GOBLIN, scene("nelson", null, 0, false, "nelson_intro", "nelson_slow", "nelson_fasts", "nelson_cum"));
        add(GirlType.GOBLIN, scene("breeding", null, 0, false, "jump_1", "breeding_intro_1", "breeding_slow_1l", "breeding_fast_1s", "breeding_cum_1"));
    }

    /** Scenes that no menu offers. */
    public static final java.util.Set<String> HIDDEN = java.util.Set.of("breeding", "rape", "corrupt");
    /** The goblin's use-her and take-your-stuff-back choices of the caught thief. */
    public static final String USE_HER = "use_her";
    public static final String TAKE_STUFF = "take_stuff";

    /** Clips that swap to a sister pose at the end of a loop (the original's random pose toggles). */
    private static final List<String[]> VARIANTS = List.of(
            new String[] {"goblin", "paizuri_slow", "paizuri_slow2"}, new String[] {"goblin", "paizuri_fast", "paizuri_fast_countinues"},
            new String[] {"goblin", "nelson_slow", "nelson_slow2"}, new String[] {"goblin", "nelson_fasts", "nelson_fastc"},
            new String[] {"goblin", "breeding_slow_1l", "breeding_slow_1r"}, new String[] {"goblin", "breeding_fast_1s", "breeding_fast_1c"},
            // Galath's rape and cowgirl loops cycle through their three poses (rape_switch keeps the next one different)
            new String[] {"galath", "rape0", "rape1", "rape2"}, new String[] {"galath", "cowgirl0", "cowgirl1", "cowgirl2"},
            new String[] {"galath", "double_holding_slow", "double_holding_slow1", "double_holding_slow2", "double_holding_slow3"},
            new String[] {"galath", "double_holding_hard", "double_holding_hard1", "double_holding_hard2"});

    /** The pose to continue with after a loop ends: half the time the sister pose, otherwise null (keep this one). */
    public static @Nullable String variantOf(GirlType type, String clip, net.minecraft.util.RandomSource random) {
        for (String[] group : VARIANTS) {
            if (!group[0].equals(type.id)) continue;
            for (int i = 1; i < group.length; i++) {
                if (!group[i].equalsIgnoreCase(clip)) continue;
                if (group.length == 3 && !random.nextBoolean()) return null;
                int other = 1 + random.nextInt(group.length - 2);
                return group[other >= i ? other + 1 : other];
            }
        }
        return null;
    }

    private GirlActions() {}

    private static Action scene(String id, @Nullable Item cost, int count, boolean stripFirst, String... stages) {
        return new Action(id, cost, count, true, stripFirst, List.of(stages));
    }

    /** A scene that needs a bed: the girl walks to one first (the original's goToSexBed). */
    private static Action bedScene(GirlBeds.Rule rule, String id, @Nullable Item cost, int count, boolean stripFirst, String... stages) {
        return new Action(id, cost, count, true, stripFirst, List.of(stages), rule);
    }

    private static Action solo(String id, String... stages) {
        return new Action(id, null, 0, false, false, List.of(stages));
    }

    private static void add(GirlType type, Action action) {
        ACTIONS.computeIfAbsent(type, ignored -> new ArrayList<>()).add(action);
    }

    /** The actions offered for a character; clips missing from the assets are dropped. */
    public static List<Action> forType(GirlType type) {
        AnimationIndex index = AnimationIndex.get(type);
        List<Action> result = new ArrayList<>();
        for (Action action : ACTIONS.getOrDefault(type, List.of())) {
            List<String> stages = action.stages().stream().filter(index::has).toList();
            if (!stages.isEmpty()) {
                result.add(action.withStages(stages));
            }
        }
        return result;
    }

    public static @Nullable Action find(GirlType type, String id) {
        for (Action action : forType(type)) {
            if (action.id().equals(id)) return action;
        }
        return null;
    }
}
