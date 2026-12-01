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
        if (ENABLED) {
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
        STEPS.add(new Step(5, "jenny wave", mc -> act(mc, GirlType.JENNY, "wave")));
        STEPS.add(new Step(12, "shot wave", mc -> shot(mc, "03_jenny_wave")));
        STEPS.add(new Step(40, "menu", mc -> {
            GirlEntity girl = find(mc, GirlType.JENNY);
            if (girl != null) mc.setScreen(new ActionScreen(girl));
        }));
        STEPS.add(new Step(10, "shot menu", mc -> shot(mc, "04_menu")));
        STEPS.add(new Step(5, "close", mc -> mc.setScreen(null)));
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
        STEPS.add(new Step(30, "select lamp", mc -> mc.player.getInventory().setSelectedSlot(1)));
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
        STEPS.add(new Step(5, "houses", mc -> command(mc, "tp @s 60 -60 60 0 10")));
        STEPS.add(new Step(100, "place jenny house", mc -> command(mc, "place structure sexmod:jenny_house 70 -60 80")));
        STEPS.add(new Step(5, "place bia", mc -> command(mc, "place template sexmod:bia 110 -61 80")));
        STEPS.add(new Step(5, "place ellie", mc -> command(mc, "place template sexmod:ellie 150 -61 80")));
        STEPS.add(new Step(5, "place luna", mc -> command(mc, "place template sexmod:luna 200 -61 80")));
        STEPS.add(new Step(150, "tp to jenny house", mc -> command(mc, "tp @s 66 -57 66 0 20")));
        STEPS.add(new Step(5, "shot jenny house", mc -> shot(mc, "20_jenny_house")));
        STEPS.add(new Step(5, "tp to bia house", mc -> command(mc, "tp @s 108 -57 64 0 20")));
        STEPS.add(new Step(40, "shot bia house", mc -> shot(mc, "21_bia_house")));
        STEPS.add(new Step(5, "tp to ellie house", mc -> command(mc, "tp @s 148 -52 52 0 25")));
        STEPS.add(new Step(40, "shot ellie house", mc -> shot(mc, "22_ellie_house")));
        STEPS.add(new Step(5, "tp to luna house", mc -> command(mc, "tp @s 196 -55 66 0 20")));
        STEPS.add(new Step(40, "shot luna house", mc -> shot(mc, "23_luna_house")));
        STEPS.add(new Step(5, "quit", mc -> mc.stop()));
    }
}
