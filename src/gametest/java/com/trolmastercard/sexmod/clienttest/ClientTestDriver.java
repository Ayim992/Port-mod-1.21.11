package com.trolmastercard.sexmod.clienttest;

import com.trolmastercard.sexmod.ActionPayload;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.client.ActionScreen;
import com.trolmastercard.sexmod.client.GirlPickerScreen;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Development-only: with -Dsexmod.clienttest=true the client creates a flat creative world, lines up
 * the characters, runs a few scenes and menus, saves screenshots to run/screenshots and quits.
 */
@EventBusSubscriber(modid = Main.MODID, value = Dist.CLIENT)
public final class ClientTestDriver {
    private static final boolean ENABLED = Boolean.getBoolean("sexmod.clienttest");
    private record Step(int delay, String label, Consumer<Minecraft> action) {}
    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static int wait;
    private static boolean worldRequested;
    private static boolean stepsBuilt;
    private static int frames;

    static {
        if (ENABLED && !"agegate".equals(System.getProperty("sexmod.clienttest.mode"))) {
            try {
                File config = new File("config");
                config.mkdirs();
                Files.writeString(new File(config, "sexmod-age-confirmed").toPath(), "confirmed\n");
            } catch (Exception ignored) {
            }
        }
    }

    private ClientTestDriver() {}

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED) return;
        Minecraft mc = Minecraft.getInstance();
        frames++;
        mc.options.pauseOnLostFocus = false;
        if ("agegate".equals(System.getProperty("sexmod.clienttest.mode"))) {
            if (frames == 120) shot(mc, "a0_age_gate");
            if (frames == 140) {
                System.out.println("[clienttest] screen=" + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName()));
                mc.stop();
            }
            return;
        }
        if (!worldRequested) {
            if (mc.screen instanceof TitleScreen && frames > 60) {
                worldRequested = true;
                createWorld(mc);
            }
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (!stepsBuilt) {
            stepsBuilt = true;
            buildSteps();
            wait = 100;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        Step step = STEPS.poll();
        if (step == null) return;
        System.out.println("[clienttest] " + step.label());
        try {
            step.action().accept(mc);
        } catch (Throwable t) {
            System.out.println("[clienttest] step failed: " + step.label() + " -> " + t);
            t.printStackTrace(System.out);
        }
        wait = step.delay();
    }

    private static void createWorld(Minecraft mc) {
        File saves = new File(mc.gameDirectory, "saves/sexmod_clienttest");
        deleteTree(saves);
        LevelSettings settings = new LevelSettings("sexmod_clienttest", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                new GameRules(FeatureFlags.DEFAULT_FLAGS), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel("sexmod_clienttest", settings, WorldOptions.testWorldWithRandomSeed(),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                mc.screen);
    }

    private static void deleteTree(File file) {
        if (!file.exists()) return;
        try (var walk = Files.walk(file.toPath())) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (Exception ignored) {
        }
    }

    private static void command(Minecraft mc, String command) {
        mc.player.connection.sendCommand(command);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), 1, message -> System.out.println("[clienttest] saved " + name));
    }

    private static GirlEntity find(Minecraft mc, GirlType type) {
        return mc.level.getEntitiesOfClass(GirlEntity.class, mc.player.getBoundingBox().inflate(40.0), g -> g.girlType() == type)
                .stream().findFirst().orElse(null);
    }

    private static void act(Minecraft mc, GirlType type, String action) {
        GirlEntity girl = find(mc, type);
        System.out.println("[clienttest] action " + type + " " + action + " -> " + (girl == null ? "NOT FOUND" : "entity " + girl.getId()));
        if (girl != null) ClientPacketDistributor.sendToServer(new ActionPayload(girl.getId(), action));
    }

    private static void buildSteps() {
        if ("wardrobe".equals(System.getProperty("sexmod.clienttest.mode"))) {
            buildWardrobeSteps();
            return;
        }
        if ("hud".equals(System.getProperty("sexmod.clienttest.mode"))) {
            buildHudSteps();
            return;
        }
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "time set noon");
            command(mc, "weather clear");
            command(mc, "tp @s 0 -60 0 180 5");
        }));
        int x = -7;
        for (GirlType type : GirlType.values()) {
            final int sx = x;
            STEPS.add(new Step(3, "summon " + type, mc -> command(mc, "summon sexmod:" + type.id + " " + sx + " -60 -7 {NoAI:1b,Rotation:[0f,0f]}")));
            x += 2;
        }
        STEPS.add(new Step(80, "lineup", mc -> shot(mc, "01_lineup")));
        STEPS.add(new Step(5, "close up jenny", mc -> command(mc, "tp @s -7 -60 -3 180 5")));
        STEPS.add(new Step(30, "shot jenny", mc -> shot(mc, "02_jenny_closeup")));
        STEPS.add(new Step(5, "give wand", mc -> command(mc, "give @s sexmod:girl_wand")));
        STEPS.add(new Step(20, "select wand", mc -> mc.player.getInventory().setSelectedSlot(1)));
        STEPS.add(new Step(10, "wardrobe screen", mc -> {
            GirlEntity girl = find(mc, GirlType.JENNY);
            if (girl != null) mc.setScreen(new com.trolmastercard.sexmod.client.WardrobeScreen(girl));
        }));
        STEPS.add(new Step(10, "shot wardrobe", mc -> shot(mc, "05_wardrobe")));
        STEPS.add(new Step(5, "hide bones", mc -> {
            var names = com.trolmastercard.sexmod.client.BoneCatalog.bones(GirlType.JENNY);
            System.out.println("[clienttest] jenny bones: " + names.size() + " " + names.stream().limit(60).toList());
            String hide = names.stream().filter(n -> n.equals("Head2") || n.equals("armL") || n.equals("armR")).collect(java.util.stream.Collectors.joining(","));
            System.out.println("[clienttest] hiding: " + hide);
            GirlEntity girl = find(mc, GirlType.JENNY);
            if (girl != null) ClientPacketDistributor.sendToServer(new com.trolmastercard.sexmod.SetBonesPayload(girl.getId(), hide));
            mc.setScreen(null);
        }));
        STEPS.add(new Step(40, "shot bones hidden", mc -> shot(mc, "05b_jenny_hair_hidden")));
        STEPS.add(new Step(5, "jenny wave", mc -> act(mc, GirlType.JENNY, "wave")));
        STEPS.add(new Step(10, "shot wave a", mc -> shot(mc, "03_jenny_wave_a")));
        STEPS.add(new Step(20, "shot wave b", mc -> shot(mc, "03_jenny_wave_b")));
        STEPS.add(new Step(40, "menu", mc -> {
            GirlEntity girl = find(mc, GirlType.JENNY);
            if (girl != null) mc.setScreen(new ActionScreen(girl));
        }));
        STEPS.add(new Step(10, "shot menu", mc -> shot(mc, "04_menu")));
        STEPS.add(new Step(5, "close", mc -> mc.setScreen(null)));
        STEPS.add(new Step(5, "armored jenny", mc -> command(mc, "summon sexmod:jenny -2 -60 -3 {NoAI:1b,Rotation:[0f,0f],Items:[{Slot:0b,id:\"minecraft:diamond_sword\",count:1},{Slot:2b,id:\"minecraft:iron_helmet\",count:1},{Slot:3b,id:\"minecraft:iron_chestplate\",count:1},{Slot:4b,id:\"minecraft:golden_leggings\",count:1},{Slot:5b,id:\"minecraft:leather_boots\",count:1}]}")));
        STEPS.add(new Step(5, "look at her", mc -> command(mc, "tp @s -2 -60 0 180 5")));
        STEPS.add(new Step(50, "shot armor", mc -> shot(mc, "08_armored_jenny")));
        // every character's first partner scene, first person then third person
        String[][] scenes = {{"ELLIE", "missionary"}, {"BIA", "anal"}, {"BEE", "sex"}, {"ALLIE", null}, {"LUNA", "headpat"}, {"SLIME", "doggy"}, {"GALATH", "bed"}};
        int index = 6;
        for (String[] scene : scenes) {
            GirlType type = GirlType.valueOf(scene[0]);
            if (scene[1] == null) continue;
            final int number = index++;
            STEPS.add(new Step(10, "to " + type, mc -> {
                GirlEntity girl = find(mc, type);
                if (girl != null) command(mc, "tp @s " + girl.getX() + " -60 " + (girl.getZ() + 1.6) + " 180 5");
            }));
            STEPS.add(new Step(30, type + " " + scene[1], mc -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                act(mc, type, scene[1]);
            }));
            STEPS.add(new Step(50, "shot first person " + type, mc -> shot(mc, String.format("%02d_%s_first_person", number, type.id))));
            if (type == GirlType.ELLIE) STEPS.add(new Step(5, "meter on", mc -> {
            com.trolmastercard.sexmod.client.HornyMeter.show();
            com.trolmastercard.sexmod.client.HornyMeter.add(0.55);
        }));
        if (type == GirlType.ELLIE) STEPS.add(new Step(50, "shot meter", mc -> shot(mc, String.format("%02d_%s_meter", number, type.id))));
        if (type == GirlType.ELLIE) STEPS.add(new Step(5, "meter full + transition", mc -> {
            com.trolmastercard.sexmod.client.HornyMeter.add(1.0);
            com.trolmastercard.sexmod.client.TransitionOverlay.start();
        }));
        if (type == GirlType.ELLIE) STEPS.add(new Step(24, "shot transition", mc -> shot(mc, String.format("%02d_%s_transition", number, type.id))));
        if (type == GirlType.ELLIE) STEPS.add(new Step(60, "hold", mc -> {}));
        STEPS.add(new Step(5, "third person", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            STEPS.add(new Step(20, "shot third person " + type, mc -> shot(mc, String.format("%02d_%s_third_person", number, type.id))));
            STEPS.add(new Step(5, "stop " + type, mc -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.player.stopRiding();
            }));
            STEPS.add(new Step(20, "settle", mc -> {}));
        }
        // Allies lamp: rub it with the use key, watch the summon and the wish menu
        STEPS.add(new Step(5, "give lamp", mc -> command(mc, "give @s sexmod:allies_lamp")));
        STEPS.add(new Step(5, "away", mc -> command(mc, "tp @s 0 -60 20 180 10")));
        STEPS.add(new Step(30, "select lamp", mc -> mc.player.getInventory().setSelectedSlot(2)));
        STEPS.add(new Step(100, "rub lamp", mc -> mc.options.keyUse.setDown(true)));
        STEPS.add(new Step(10, "release", mc -> mc.options.keyUse.setDown(false)));
        STEPS.add(new Step(60, "allie intro", mc -> shot(mc, "12_allie_summon_intro")));
        STEPS.add(new Step(260, "wait for the intro to finish", mc -> {}));
        STEPS.add(new Step(30, "allie menu", mc -> shot(mc, "13_allie_wish_menu")));
        STEPS.add(new Step(5, "close menu", mc -> mc.setScreen(null)));
        // Horny potion: effect, picker, transformation
        STEPS.add(new Step(5, "effect", mc -> command(mc, "effect give @s sexmod:horny 180")));
        STEPS.add(new Step(5, "tp", mc -> command(mc, "tp @s 0 -60 40 180 10")));
        STEPS.add(new Step(130, "wait for picker", mc -> shot(mc, "14_picker_after_potion")));
        STEPS.add(new Step(5, "pick ellie", mc -> {
            ClientPacketDistributor.sendToServer(new com.trolmastercard.sexmod.form.PickFormPayload("ellie"));
            mc.setScreen(null);
        }));
        STEPS.add(new Step(40, "third person", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        STEPS.add(new Step(30, "transformed", mc -> shot(mc, "15_transformed_third_person")));
        STEPS.add(new Step(5, "first person", mc -> mc.options.setCameraType(CameraType.FIRST_PERSON)));
        // Houses (place template ignores the biome rule, so all four can be shown on the flat world)
        record House(String label, String command, int x, int z) {}
        House[] houses = {
                new House("jenny", "place structure sexmod:jenny_house %d -60 %d", 70, 80),
                new House("bia", "place template sexmod:bia %d -61 %d", 110, 80),
                new House("ellie", "place template sexmod:ellie %d -61 %d", 150, 80),
                new House("luna", "place template sexmod:luna %d -61 %d", 200, 80)};
        int number = 20;
        for (House house : houses) {
            final int n = number++;
            STEPS.add(new Step(90, "tp near " + house.label(), mc -> command(mc, "tp @s " + (house.x() - 4) + " -55 " + (house.z() - 14) + " 0 20")));
            STEPS.add(new Step(100, "place " + house.label(), mc -> command(mc, String.format(house.command(), house.x(), house.z()))));
            STEPS.add(new Step(10, "shot " + house.label(), mc -> shot(mc, String.format("%d_%s_house", n, house.label()))));
        }
        STEPS.add(new Step(5, "quit", mc -> mc.stop()));
    }

    private static void buildWardrobeSteps() {
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "time set noon");
            command(mc, "tp @s 0 -60 0 180 5");
        }));
        STEPS.add(new Step(3, "summon jenny", mc -> command(mc, "summon sexmod:jenny 0 -60 -4 {NoAI:1b,Rotation:[0f,0f]}")));
        STEPS.add(new Step(3, "give wand", mc -> command(mc, "give @s sexmod:girl_wand")));
        STEPS.add(new Step(40, "select wand", mc -> mc.player.getInventory().setSelectedSlot(1)));
        STEPS.add(new Step(10, "before", mc -> shot(mc, "w0_before")));
        STEPS.add(new Step(10, "hide", mc -> {
            var names = com.trolmastercard.sexmod.client.BoneCatalog.bones(GirlType.JENNY);
            String hide = String.join(",", java.util.List.of("Head2", "Torso2", "LeftArm", "RightArm", "LeftLeg", "RightLeg", "body"));
            GirlEntity girl = find(mc, GirlType.JENNY);
            System.out.println("[clienttest] catalog has " + names.size() + " bones; hiding " + hide + " on " + (girl == null ? "nobody" : "entity " + girl.getId()));
            if (girl != null) ClientPacketDistributor.sendToServer(new com.trolmastercard.sexmod.SetBonesPayload(girl.getId(), hide));
        }));
        STEPS.add(new Step(40, "after", mc -> {
            GirlEntity girl = find(mc, GirlType.JENNY);
            System.out.println("[clienttest] client sees hiddenBones=" + (girl == null ? "?" : girl.hiddenBones()));
            shot(mc, "w1_after");
        }));
        STEPS.add(new Step(10, "quit", mc -> mc.stop()));
    }

    private static void buildHudSteps() {
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "time set noon");
            command(mc, "tp @s 0 -60 0 180 5");
        }));
        STEPS.add(new Step(3, "summon ellie", mc -> command(mc, "summon sexmod:ellie 0 -60 -4 {NoAI:1b,Rotation:[0f,0f]}")));
        STEPS.add(new Step(40, "scene", mc -> act(mc, GirlType.ELLIE, "hug")));
        STEPS.add(new Step(10, "meter show", mc -> com.trolmastercard.sexmod.client.HornyMeter.show()));
        STEPS.add(new Step(40, "hud 0", mc -> shot(mc, "h0_empty")));
        STEPS.add(new Step(5, "hud 0.5", mc -> com.trolmastercard.sexmod.client.HornyMeter.add(0.5)));
        STEPS.add(new Step(40, "shot 0.5", mc -> shot(mc, "h1_half")));
        STEPS.add(new Step(5, "hud 1", mc -> com.trolmastercard.sexmod.client.HornyMeter.add(0.6)));
        STEPS.add(new Step(40, "shot 1", mc -> shot(mc, "h2_full")));
        STEPS.add(new Step(10, "quit", mc -> mc.stop()));
    }
}
