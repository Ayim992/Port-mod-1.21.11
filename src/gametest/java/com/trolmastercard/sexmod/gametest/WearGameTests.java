package com.trolmastercard.sexmod.gametest;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.WardrobeCode;
import com.trolmastercard.sexmod.reskin.ReskinApplier;
import com.trolmastercard.sexmod.reskin.ReskinEntry;
import com.trolmastercard.sexmod.wear.Lighting;
import com.trolmastercard.sexmod.wear.WearCfg;
import com.trolmastercard.sexmod.wear.WearType;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/** Wear parts: the cfg, who may put them on, how they are saved and how a pack's files become a part. */
final class WearGameTests {
    private WearGameTests() {}

    static void add(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("wear_cfg_is_read_and_bad_values_are_named", WearGameTests::cfg);
        tests.put("wear_parts_are_put_on_by_the_wand_holder_saved_and_copied_in_codes", WearGameTests::wearing);
        tests.put("wear_parts_in_the_original_flat_layout_are_planned_for_this_port", WearGameTests::plan);
        tests.put("body_slider_changes_are_checked_by_the_server", WearGameTests::body);
    }

    private static void body(GameTestHelper h) {
        GirlEntity kobold = h.spawn(Main.GIRLS.get(GirlType.KOBOLD).get(), new BlockPos(6, 1, 6));
        GirlEntity goblin = h.spawn(Main.GIRLS.get(GirlType.GOBLIN).get(), new BlockPos(10, 1, 6));
        GirlEntity jenny = h.spawn(Main.GIRLS.get(GirlType.JENNY).get(), new BlockPos(8, 1, 10));
        ServerPlayer holder = h.makeMockServerPlayerInLevel();
        ServerPlayer bystander = h.makeMockServerPlayerInLevel();
        holder.setPos(kobold.getX() + 1.0, kobold.getY(), kobold.getZ());
        bystander.setPos(kobold.getX() + 1.0, kobold.getY(), kobold.getZ() + 1.0);
        holder.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Main.GIRL_WAND.get()));
        String before = kobold.dna();
        kobold.applyBody(bystander, "3-1-2-4-0-1-2-1", "RED", "LIGHT_BLUE", 0.1F);
        h.assertTrue(kobold.dna().equals(before), "without the wand nothing changes");
        kobold.applyBody(holder, "3-1-2-4-0-1-2-1", "RED", "LIGHT_BLUE", 0.1F);
        h.assertTrue(kobold.dna().equals("3-1-2-4-0-1-2-1") && kobold.bodyColor().equals("RED") && kobold.eyeColor().equals("LIGHT_BLUE") && Math.abs(kobold.bodySize() - 0.1F) < 0.001F, "the kobold's look follows the sliders, got " + kobold.dna() + " " + kobold.bodyColor());
        kobold.applyBody(holder, "8-0-0-0-0-0-0-0", "GREEN", "GREEN", 0.1F);
        kobold.applyBody(holder, "1-1-1", "GREEN", "GREEN", 0.1F);
        kobold.applyBody(holder, "a-b-c-d-e-f-g-h", "GREEN", "GREEN", 0.1F);
        h.assertTrue(kobold.dna().equals("3-1-2-4-0-1-2-1") && kobold.bodyColor().equals("RED"), "a gene out of range, the wrong count or junk changes nothing");
        kobold.applyBody(holder, "0-0-0-0-0-0-0-0", "NOT_A_COLOR", "RED", 9.0F);
        h.assertTrue(kobold.bodyColor().equals("RED") && kobold.eyeColor().equals("RED") && kobold.bodySize() == 0.25F, "an unknown colour is ignored and the size is held to its range, got " + kobold.bodyColor() + " " + kobold.bodySize());
        goblin.applyBody(holder, "1-0-2-3-4-5-6-1-2-0", "", "", Float.NaN);
        h.assertTrue(goblin.dna().equals("1-0-2-3-4-5-6-1-2-0"), "a goblin's ten genes, got " + goblin.dna());
        goblin.applyBody(holder, "99-99-99-99-99-99-99-99-99-99", "", "", Float.NaN);
        h.assertTrue(goblin.dna().equals("3-2-2-15-15-5-7-4-5-1"), "genes out of range are held to the largest value of each, got " + goblin.dna());
        String goblinNow = goblin.dna();
        goblin.applyBody(holder, "1-2-3", "", "", Float.NaN);
        h.assertTrue(goblin.dna().equals(goblinNow), "the wrong number of genes changes nothing");
        String jennyDna = jenny.dna();
        jenny.applyBody(holder, "1-2-3-4-5-6-7-8", "RED", "RED", 0.1F);
        h.assertTrue(jenny.dna().equals(jennyDna), "other characters have no body sliders");
        h.succeed();
    }

    private static void cfg(GameTestHelper h) {
        var result = WearCfg.parse("hat", "wear_type=HEAD\nwhich_girls=JENNY, ELLIE\nwhich_lighting=SEXMOD\nbones_to_hide=head, hair\nenable_when_nude=yes\ngui_size_factor=0,5\nauthor=me\nversion=1.2");
        var part = result.part();
        h.assertTrue(part != null, "a good cfg gives a part, got " + result.error());
        h.assertTrue(part.type() == WearType.HEAD && "customHead".equals(part.anchorBone()), "a HEAD part sits on customHead");
        h.assertTrue(part.girls().equals(java.util.Set.of("jenny", "ellie")) && part.fits("jenny") && !part.fits("bia"), "it fits the two characters it names");
        h.assertTrue(part.lighting() == Lighting.SEXMOD && part.bonesToHide().equals(List.of("head", "hair")) && part.enableWhenNude(), "lighting, hidden bones and the nude flag");
        h.assertTrue(part.guiScale() == 0.5F && part.author().equals("me") && part.shownWhen(false) && part.shownWhen(true), "a comma is a decimal point, and it shows nude");
        var plain = WearCfg.parse("plain", "wear_type=foot_l").part();
        h.assertTrue(plain != null && plain.fits("bia") && plain.lighting() == Lighting.DEFAULT && "customShoeL".equals(plain.anchorBone()), "no girls means every character, lighting defaults");
        h.assertTrue(plain.shownWhen(true) && !plain.shownWhen(false), "without enable_when_nude it is worn only while she is dressed");
        var custom = WearCfg.parse("belt", "wear_type=CUSTOM_BONE\ncustom_bone=torso").part();
        h.assertTrue(custom != null && "torso".equals(custom.anchorBone()), "a custom bone names its own bone");
        h.assertTrue(WearCfg.parse("belt", "wear_type=CUSTOM_BONE").error() != null, "CUSTOM_BONE without a bone is an error");
        h.assertTrue(WearCfg.parse("x", "which_girls=JENNY").error() != null, "wear_type is required");
        h.assertTrue(WearCfg.parse("x", "wear_type=NECK").error() != null, "an unknown wear_type is named");
        h.assertTrue(WearCfg.parse("x", "wear_type=HEAD\nwhich_lighting=BRIGHT").error() != null, "an unknown lighting is named");
        h.assertTrue(WearCfg.parse("x", "wear_type=HEAD\nwhich_girls=NOBODY").error() != null, "an unknown character is named");
        h.assertTrue(WearCfg.parse("x", "wear_type=HEAD\nbones_to_hide=a b!").error() != null, "junk in a bone name is refused");
        h.assertTrue(WearCfg.parse("x", "wear_type=HEAD\ngui_size_factor=big").error() != null, "a bad number is refused");
        h.assertTrue(WearCfg.parse("cross", "wear_type=HEAD").error() != null && WearCfg.parse("My Hat", "wear_type=HEAD").error() != null && WearCfg.parse("../x", "wear_type=HEAD").error() != null, "the name 'cross' and odd names are refused");
        h.succeed();
    }

    private static void wearing(GameTestHelper h) {
        GirlEntity jenny = h.spawn(Main.GIRLS.get(GirlType.JENNY).get(), new BlockPos(8, 1, 8));
        ServerPlayer holder = h.makeMockServerPlayerInLevel();
        ServerPlayer bystander = h.makeMockServerPlayerInLevel();
        holder.setPos(jenny.getX() + 1.0, jenny.getY(), jenny.getZ());
        bystander.setPos(jenny.getX() + 1.0, jenny.getY(), jenny.getZ() + 1.0);
        holder.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Main.GIRL_WAND.get()));
        jenny.applyWear(bystander, "hat");
        h.assertTrue(jenny.wornParts().isEmpty(), "without the wand nothing changes");
        jenny.applyWear(holder, "hat, hat2,bad name!,../x,CAPS,hat");
        h.assertTrue(jenny.wornParts().equals(List.of("hat", "hat2")), "plain names only, no repeats, got " + jenny.wornParts());
        StringBuilder many = new StringBuilder();
        for (int i = 0; i < 30; i++) many.append("p").append(i).append(',');
        jenny.applyWear(holder, many.toString());
        h.assertTrue(jenny.wornParts().size() == 16, "at most sixteen parts, got " + jenny.wornParts().size());
        jenny.applyWear(holder, "hat,shoes");
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, h.getLevel().registryAccess());
        jenny.saveWithoutId(out);
        GirlEntity copy = Main.GIRLS.get(GirlType.JENNY).get().create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.LOAD);
        copy.load(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), out.buildResult()));
        h.assertTrue(copy.wornParts().equals(List.of("hat", "shoes")), "the worn parts are saved with her, got " + copy.wornParts());
        // owned by somebody else: the wand holder cannot change her
        jenny.setOwner(bystander.getUUID());
        jenny.applyWear(holder, "other");
        h.assertTrue(jenny.wornParts().equals(List.of("hat", "shoes")), "an owned character is changed only by her owner");
        // the clipboard code carries the parts as its third segment
        String code = WardrobeCode.format(GirlType.JENNY, "armL,armR", "hat,shoes");
        var parsed = WardrobeCode.parse(code);
        h.assertTrue(code.equals("jenny$armL,armR$hat,shoes") && parsed != null && parsed.parts().equals(List.of("hat", "shoes")) && parsed.bones().equals(List.of("armL", "armR")), "a code reads back with its parts, got " + code);
        h.assertTrue(WardrobeCode.parse("jenny$armL$hat").parts().equals(List.of("hat")) && WardrobeCode.parse("jenny$armL").parts().isEmpty(), "the parts are optional");
        h.assertTrue(WardrobeCode.parse("jenny$armL$bad part!") == null, "junk in a part name is refused");
        h.succeed();
    }

    private static void plan(GameTestHelper h) {
        ReskinEntry entry = new ReskinEntry(Path.of("hats.zip"), ReskinEntry.Kind.ZIP);
        for (String name : new String[] {"Hats/Sun Hat.cfg", "Hats/hat.cfg", "Hats/Hat.GEO.json", "Hats/hat.png", "Hats/other.png", "Hats/half.cfg", "Hats/half.png", "Hats/pack.png"}) {
            entry.files.add(new ReskinEntry.FileInfo(name, 10));
        }
        List<String> paths = new ArrayList<>();
        for (var op : ReskinApplier.plan(entry)) paths.add(op.kind() + ":" + op.path());
        h.assertTrue(paths.contains("WEAR_CFG:wear/hat.cfg") && paths.contains("GEO:geckolib/models/wear/hat.geo.json") && paths.contains("TEXTURE:textures/wear/hat.png"), "a cfg with its geometry and picture becomes a part, got " + paths);
        h.assertTrue(paths.size() == 3, "'Sun Hat' has a space, 'half' has no geometry: neither is planned, got " + paths);
        h.succeed();
    }
}
