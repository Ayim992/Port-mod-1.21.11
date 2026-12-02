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
        if ("galath".equals(System.getProperty("sexmod.clienttest.mode"))) {
            buildGalathSteps();
            return;
        }
        if ("companion".equals(System.getProperty("sexmod.clienttest.mode"))) {
            buildCompanionSteps();
            return;
        }
        if ("skin".equals(System.getProperty("sexmod.clienttest.mode"))) {
            buildSkinSteps();
            return;
        }
        if ("preview".equals(System.getProperty("sexmod.clienttest.mode"))) {
            buildPreviewSteps();
            return;
        }
        if ("goblin".equals(System.getProperty("sexmod.clienttest.mode"))) {
            buildGoblinSteps();
            return;
        }
        if ("mang".equals(System.getProperty("sexmod.clienttest.mode"))) {
            buildMangSteps();
            return;
        }
        if ("pounce".equals(System.getProperty("sexmod.clienttest.mode"))) {
            buildPounceSteps();
            return;
        }
        if ("models".equals(System.getProperty("sexmod.clienttest.mode"))) {
            buildModelSteps();
            return;
        }
        if ("reskin".equals(System.getProperty("sexmod.clienttest.mode"))) {
            buildReskinSteps();
            return;
        }
        if ("wear".equals(System.getProperty("sexmod.clienttest.mode"))) {
            buildWearSteps();
            return;
        }
        if ("items".equals(System.getProperty("sexmod.clienttest.mode"))) {
            buildItemSteps();
            return;
        }
        if ("cum".equals(System.getProperty("sexmod.clienttest.mode"))) {
            buildCumSteps();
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
        String[][] scenes = {{"ELLIE", "missionary"}, {"BIA", "anal"}, {"BEE", "sex"}, {"ALLIE", null}, {"LUNA", "headpat"}, {"SLIME", "doggy"}};   // Galath's scenes are only offered to her master: see the "galath" mode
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
                // Ellie's bed scenes open after her hug: let her have had it.
                if (type == GirlType.ELLIE) {
                    GirlEntity ellie = find(mc, type);
                    var server = mc.getSingleplayerServer();
                    if (ellie != null && server != null) server.execute(() -> {
                        if (server.overworld().getEntity(ellie.getId()) instanceof GirlEntity real) real.setHugged(true);
                    });
                }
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


    /** Turns the local player's camera towards Galath's chest (the client owns the camera, so no command is needed). */
    private static void faceGalath(Minecraft mc) {
        faceGirl(mc, GirlType.GALATH);
    }

    private static void faceGirl(Minecraft mc, GirlType type) {
        GirlEntity galath = find(mc, type);
        if (galath == null) return;
        var eye = mc.player.getEyePosition();
        var target = galath.position().add(0.0, galath.getBbHeight() * 0.6, 0.0);
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        double flat = Math.sqrt(dx * dx + dz * dz);
        mc.player.setYRot((float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
        mc.player.setXRot((float)-Math.toDegrees(Math.atan2(dy, flat)));
    }

    private static void standBeside(Minecraft mc, double distance) {
        GirlEntity galath = find(mc, GirlType.GALATH);
        if (galath != null) command(mc, String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f", galath.getX(), galath.getY(), galath.getZ() + distance));
    }

    private static void buildGalathSteps() {
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "gamerule send_command_feedback false");
            command(mc, "time set noon");
            command(mc, "weather clear");
            command(mc, "tp @s 0 -60 6 180 5");
            command(mc, "effect give @s minecraft:resistance 3000 5 true");
            command(mc, "effect give @s minecraft:regeneration 3000 5 true");
        }));
        STEPS.add(new Step(3, "summon wild galath", mc -> command(mc, "summon sexmod:galath 0 -60 -9 {Rotation:[0f,0f]}")));
        STEPS.add(new Step(40, "wild idle", mc -> shot(mc, "g00_wild_idle")));
        STEPS.add(new Step(5, "close to her", mc -> command(mc, "tp @s 0 -60 -5 180 0")));
        STEPS.add(new Step(10, "face", ClientTestDriver::faceGalath));
        STEPS.add(new Step(10, "futa a", mc -> shot(mc, "g00d_futa_a")));
        STEPS.add(new Step(10, "futa b", mc -> shot(mc, "g00e_futa_b")));
        STEPS.add(new Step(5, "futa off", mc -> command(mc, "futa false")));
        STEPS.add(new Step(15, "futa off shot", mc -> shot(mc, "g00f_futa_off")));
        STEPS.add(new Step(5, "futa on", mc -> command(mc, "futa true")));
        STEPS.add(new Step(5, "behind her", mc -> command(mc, "tp @s 0 -60 -13 0 0")));
        STEPS.add(new Step(30, "wild back", mc -> shot(mc, "g00b_wild_back")));
        STEPS.add(new Step(5, "side", mc -> command(mc, "tp @s 7 -60 -9 90 0")));
        STEPS.add(new Step(30, "wild side", mc -> shot(mc, "g00c_wild_side")));
        STEPS.add(new Step(5, "back to the start", mc -> command(mc, "tp @s 0 -60 6 180 5")));
        STEPS.add(new Step(5, "survival", mc -> command(mc, "gamemode survival")));
        for (int i = 1; i <= 16; i++) {
            final int n = i;
            STEPS.add(new Step(5, "face", ClientTestDriver::faceGalath));
            STEPS.add(new Step(14, "fight " + i, mc -> {
                GirlEntity galath = find(mc, GirlType.GALATH);
                System.out.println("[clienttest] fight " + n + " clip=" + (galath == null ? "?" : galath.actionClip()) + " hp=" + (galath == null ? "?" : galath.getHealth()));
                shot(mc, String.format("g%02d_fight", 1 + n));
            }));
        }
        STEPS.add(new Step(5, "knock out", mc -> command(mc, "damage @e[type=sexmod:galath,limit=1] 1000 minecraft:player_attack by @s")));
        STEPS.add(new Step(10, "face", ClientTestDriver::faceGalath));
        STEPS.add(new Step(10, "knockout air", mc -> shot(mc, "g20_knockout_air")));
        STEPS.add(new Step(50, "knocked out", mc -> {
            GirlEntity galath = find(mc, GirlType.GALATH);
            System.out.println("[clienttest] knocked: paralyzed=" + (galath != null && galath.isParalyzed()) + " clip=" + (galath == null ? "?" : galath.actionClip()));
            standBeside(mc, 2.2);
        }));
        STEPS.add(new Step(5, "face", ClientTestDriver::faceGalath));
        STEPS.add(new Step(10, "shot knocked out", mc -> shot(mc, "g21_knocked_out_ground")));
        STEPS.add(new Step(5, "surrender", mc -> {
            GirlEntity galath = find(mc, GirlType.GALATH);
            if (galath != null) System.out.println("[clienttest] interact -> " + mc.gameMode.interact(mc.player, galath, net.minecraft.world.InteractionHand.MAIN_HAND));
        }));
        STEPS.add(new Step(50, "the corrupt intro plays", mc -> shot(mc, "g22_corrupt_intro")));
        STEPS.add(new Step(2, "next stage", mc -> advance(mc)));
        STEPS.add(new Step(30, "corrupt hard", mc -> shot(mc, "g22b_corrupt_hard")));
        STEPS.add(new Step(2, "next stage", mc -> advance(mc)));
        STEPS.add(new Step(60, "give coin a", mc -> shot(mc, "g22c_give_coin_a")));
        STEPS.add(new Step(5, "face", ClientTestDriver::faceGalath));
        STEPS.add(new Step(150, "give coin b", mc -> shot(mc, "g23_give_coin_b")));
        STEPS.add(new Step(60, "after the scene", mc -> {
            GirlEntity galath = find(mc, GirlType.GALATH);
            boolean coin = false;
            for (int slot = 0; slot < mc.player.getInventory().getContainerSize(); slot++) {
                if (mc.player.getInventory().getItem(slot).is(Main.GALATH_COIN.get())) coin = true;
            }
            System.out.println("[clienttest] tamed: owner=" + (galath == null ? "?" : galath.getOwnerId()) + " me=" + mc.player.getUUID() + " coin=" + coin);
            faceGalath(mc);
            shot(mc, "g24_tamed_idle");
        }));
        STEPS.add(new Step(10, "menu", mc -> {
            GirlEntity galath = find(mc, GirlType.GALATH);
            if (galath != null) mc.setScreen(new ActionScreen(galath));
        }));
        STEPS.add(new Step(10, "shot menu", mc -> shot(mc, "g25_menu")));
        STEPS.add(new Step(5, "close", mc -> mc.setScreen(null)));
        STEPS.add(new Step(5, "cowgirl", mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            act(mc, GirlType.GALATH, "cowgirl");
        }));
        STEPS.add(new Step(60, "cowgirl first", mc -> shot(mc, "g26_cowgirl_first_person")));
        STEPS.add(new Step(5, "third", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        STEPS.add(new Step(30, "cowgirl third", mc -> shot(mc, "g27_cowgirl_third_person")));
        STEPS.add(new Step(5, "stop", mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.keyShift.setDown(true);
        }));
        STEPS.add(new Step(10, "release sneak", mc -> mc.options.keyShift.setDown(false)));
        STEPS.add(new Step(40, "settle", mc -> {}));
        STEPS.add(new Step(5, "anal", mc -> standBeside(mc, 1.6)));
        STEPS.add(new Step(10, "anal go", mc -> act(mc, GirlType.GALATH, "anal")));
        STEPS.add(new Step(60, "anal first", mc -> shot(mc, "g28_anal_first_person")));
        STEPS.add(new Step(5, "stop", mc -> mc.options.keyShift.setDown(true)));
        STEPS.add(new Step(10, "release sneak", mc -> mc.options.keyShift.setDown(false)));
        STEPS.add(new Step(40, "settle", mc -> {}));
        STEPS.add(new Step(5, "ride", mc -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            act(mc, GirlType.GALATH, "ride");
        }));
        STEPS.add(new Step(30, "ride shot", mc -> {
            System.out.println("[clienttest] riding=" + (mc.player.getVehicle() instanceof GirlEntity g && g.isFlightRide()));
            shot(mc, "g29_ride_hover");
        }));
        STEPS.add(new Step(5, "front view", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        STEPS.add(new Step(20, "ride front shot", mc -> shot(mc, "g29b_ride_front")));
        STEPS.add(new Step(5, "back view", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        STEPS.add(new Step(5, "forward", mc -> mc.options.keyUp.setDown(true)));
        STEPS.add(new Step(40, "ride fly", mc -> shot(mc, "g30_ride_flying")));
        STEPS.add(new Step(5, "boost", mc -> mc.options.keyJump.setDown(true)));
        STEPS.add(new Step(2, "boost release", mc -> mc.options.keyJump.setDown(false)));
        STEPS.add(new Step(30, "boost shot", mc -> shot(mc, "g31_ride_boost")));
        STEPS.add(new Step(5, "first person hud", mc -> mc.options.setCameraType(CameraType.FIRST_PERSON)));
        STEPS.add(new Step(30, "hud shot", mc -> shot(mc, "g32_ride_first_person_hud")));
        STEPS.add(new Step(5, "stop flying", mc -> {
            mc.options.keyUp.setDown(false);
            mc.options.keyShift.setDown(true);
        }));
        STEPS.add(new Step(10, "release sneak", mc -> mc.options.keyShift.setDown(false)));
        STEPS.add(new Step(40, "after ride", mc -> {
            GirlEntity galath = find(mc, GirlType.GALATH);
            System.out.println("[clienttest] after ride: ride=" + (galath != null && galath.isFlightRide()));
            if (galath != null) command(mc, String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f", galath.getX(), -60.0, galath.getZ() + 5.0));
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }));
        STEPS.add(new Step(5, "face", ClientTestDriver::faceGalath));
        STEPS.add(new Step(30, "tamed flying", mc -> shot(mc, "g33_tamed_idle_flying")));
        // coin: use it on her to send her back, then call her again
        STEPS.add(new Step(5, "select coin", mc -> {
            for (int slot = 0; slot < 9; slot++) {
                if (mc.player.getInventory().getItem(slot).is(Main.GALATH_COIN.get())) mc.player.getInventory().setSelectedSlot(slot);
            }
        }));
        STEPS.add(new Step(10, "recall", mc -> {
            GirlEntity galath = find(mc, GirlType.GALATH);
            if (galath != null) System.out.println("[clienttest] recall -> " + mc.gameMode.interact(mc.player, galath, net.minecraft.world.InteractionHand.MAIN_HAND));
        }));
        STEPS.add(new Step(5, "face", ClientTestDriver::faceGalath));
        STEPS.add(new Step(60, "desummon shot", mc -> shot(mc, "g34_desummon")));
        STEPS.add(new Step(120, "gone?", mc -> System.out.println("[clienttest] galath after recall: " + find(mc, GirlType.GALATH))));
        STEPS.add(new Step(100, "call her", mc -> mc.options.keyUse.setDown(true)));
        STEPS.add(new Step(10, "release", mc -> mc.options.keyUse.setDown(false)));
        STEPS.add(new Step(5, "face", ClientTestDriver::faceGalath));
        STEPS.add(new Step(25, "summon shot", mc -> shot(mc, "g35_summon")));
        STEPS.add(new Step(40, "summoned?", mc -> System.out.println("[clienttest] galath after call: " + find(mc, GirlType.GALATH))));
        STEPS.add(new Step(5, "quit", mc -> mc.stop()));
    }


    private static String ownerTag(Minecraft mc) {
        int[] id = net.minecraft.core.UUIDUtil.uuidToIntArray(mc.player.getUUID());
        return "Owner:[I;" + id[0] + "," + id[1] + "," + id[2] + "," + id[3] + "]";
    }

    private static void buildCompanionSteps() {
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "gamerule send_command_feedback false");
            command(mc, "difficulty easy");
            command(mc, "time set noon");
            command(mc, "weather clear");
            command(mc, "tp @s 0 -60 0 180 5");
        }));
        STEPS.add(new Step(3, "downed jenny", mc -> command(mc, "summon sexmod:jenny -3 -60 -6 {" + ownerTag(mc) + ",Downed:1b,Health:1f,Rotation:[0f,0f]}")));
        STEPS.add(new Step(3, "ellie", mc -> command(mc, "summon sexmod:ellie 3 -60 -6 {" + ownerTag(mc) + ",Rotation:[0f,0f]}")));
        STEPS.add(new Step(40, "downed shot", mc -> shot(mc, "c0_downed_jenny")));
        STEPS.add(new Step(3, "zombie", mc -> command(mc, "summon minecraft:zombie 3 -60 -9 {NoAI:1b,ArmorItems:[{},{},{},{id:\"minecraft:iron_helmet\",count:1}]}")));
        for (int i = 0; i < 6; i++) {
            final int n = i;
            STEPS.add(new Step(7, "fight watch " + i, mc -> {
                GirlEntity ellie = find(mc, GirlType.ELLIE);
                System.out.println("[clienttest] ellie clip=" + (ellie == null ? "?" : ellie.actionClip()) + " sprint=" + (ellie != null && ellie.isSprinting()));
                shot(mc, "c1_ellie_fight_" + n);
            }));
        }
        STEPS.add(new Step(60, "wait for the fight", mc -> {}));
        STEPS.add(new Step(5, "go home", mc -> act(mc, GirlType.ELLIE, "gohome")));
        STEPS.add(new Step(25, "pearl", mc -> {
            GirlEntity ellie = find(mc, GirlType.ELLIE);
            System.out.println("[clienttest] after gohome ellie animation=" + (ellie == null ? "gone" : ellie.getAnimation()));
            shot(mc, "c2_throw_pearl");
        }));
        STEPS.add(new Step(5, "armored jenny", mc -> command(mc, "summon sexmod:jenny 0 -60 -3 {NoAI:1b,Rotation:[0f,0f],Items:[{Slot:0b,id:\"minecraft:diamond_sword\",count:1},{Slot:2b,id:\"minecraft:iron_helmet\",count:1},{Slot:3b,id:\"minecraft:iron_chestplate\",count:1},{Slot:4b,id:\"minecraft:golden_leggings\",count:1},{Slot:5b,id:\"minecraft:leather_boots\",count:1}]}")));
        STEPS.add(new Step(5, "look", mc -> command(mc, "tp @s 0 -60 0 180 5")));
        STEPS.add(new Step(40, "shot armor", mc -> shot(mc, "c3_armored_jenny")));
        STEPS.add(new Step(5, "quit", mc -> mc.stop()));
    }


    private static void buildSkinSteps() {
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "gamerule send_command_feedback false");
            command(mc, "time set noon");
            command(mc, "tp @s 0 -60 0 180 5");
        }));
        STEPS.add(new Step(3, "write the skin override", mc -> {
            try {
                File dir = new File(mc.gameDirectory, "sexmod/player_skin");
                dir.mkdirs();
                var image = new java.awt.image.BufferedImage(128, 128, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                for (int x = 0; x < 128; x++) {
                    for (int y = 0; y < 128; y++) image.setRGB(x, y, ((x + y) / 8) % 2 == 0 ? 0xFFFF00FF : 0xFFFFFF00);
                }
                javax.imageio.ImageIO.write(image, "png", new File(dir, "Steve.png"));
                com.trolmastercard.sexmod.client.PlayerSkinOverride.reset();
                System.out.println("[clienttest] override applies=" + com.trolmastercard.sexmod.client.PlayerSkinOverride.applies() + " slim=" + com.trolmastercard.sexmod.client.PlayerSkinOverride.slim());
            } catch (Exception e) {
                System.out.println("[clienttest] could not write the skin: " + e);
            }
        }));
        STEPS.add(new Step(3, "summon ellie", mc -> command(mc, "summon sexmod:ellie 0 -60 -3 {NoAI:1b,Rotation:[0f,0f]}")));
        STEPS.add(new Step(40, "scene", mc -> act(mc, GirlType.ELLIE, "missionary")));
        STEPS.add(new Step(5, "third person", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        STEPS.add(new Step(150, "shot", mc -> shot(mc, "s0_skin_override")));
        STEPS.add(new Step(5, "quit", mc -> mc.stop()));
    }


    // --- goblin ------------------------------------------------------------------------------------------

    private static void onServer(Minecraft mc, Consumer<net.minecraft.server.level.ServerLevel> task) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try {
                task.accept(server.overworld());
            } catch (Throwable t) {
                System.out.println("[clienttest] server task failed: " + t);
                t.printStackTrace(System.out);
            }
        });
    }

    private static net.minecraft.server.level.ServerPlayer sPlayer(Minecraft mc) {
        return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
    }

    /** The n-th goblin (by entity id) of the server world. */
    private static GirlEntity sGoblin(net.minecraft.server.level.ServerLevel level, int n) {
        java.util.List<GirlEntity> all = new java.util.ArrayList<>();
        for (var entity : level.getAllEntities()) {
            if (entity instanceof GirlEntity girl && girl.girlType() == GirlType.GOBLIN && !girl.isRemoved() && girl.isAlive()) all.add(girl);
        }
        all.sort(Comparator.comparingInt(GirlEntity::getId));
        return n < all.size() ? all.get(n) : null;
    }

    private static void goblinMode(Minecraft mc, int n, com.trolmastercard.sexmod.goblin.GoblinBrain.Mode mode) {
        onServer(mc, level -> {
            GirlEntity goblin = sGoblin(level, n);
            var player = sPlayer(mc);
            if (goblin == null || player == null) return;
            goblin.setCarrier(player.getUUID());
            goblin.setTamed(true);
            goblin.goblinBrain().setMode(mode);
        });
    }

    /** The goblin the local player holds (shoulder, caught) or, failing that, the nearest one. */
    private static void actHeld(Minecraft mc, String action) {
        GirlEntity held = null;
        for (var entity : mc.level.entitiesForRendering()) {
            if (entity instanceof GirlEntity girl && girl.girlType() == GirlType.GOBLIN && mc.player.getUUID().equals(girl.carrierId())) held = girl;
        }
        if (held == null) held = find(mc, GirlType.GOBLIN);
        System.out.println("[clienttest] action " + action + " on goblin " + (held == null ? "NONE" : held.getId() + " clip=" + held.actionClip()));
        if (held != null) ClientPacketDistributor.sendToServer(new ActionPayload(held.getId(), action));
    }

    private static GirlEntity sGirl(net.minecraft.server.level.ServerLevel level, GirlType type) {
        for (var entity : level.getAllEntities()) {
            if (entity instanceof GirlEntity girl && girl.girlType() == type && !girl.isRemoved() && girl.isAlive()) return girl;
        }
        return null;
    }

    private static void buildMangSteps() {
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "gamerule send_command_feedback false");
            command(mc, "time set noon");
            command(mc, "weather clear");
            command(mc, "tp @s 0 -60 0 180 0");
        }));
        STEPS.add(new Step(5, "a tamed galath with her manglelie", mc -> onServer(mc, level -> {
            GirlEntity galath = Main.GIRLS.get(GirlType.GALATH).get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            galath.setPos(0.5, -60, -3.5);
            galath.setOwner(sPlayer(mc).getUUID());
            level.addFreshEntity(galath);
            galath.galathBrain().spawnMang();
        })));
        STEPS.add(new Step(2, "look", mc -> command(mc, "tp @s 0.5 -60 -0.5 180 -8")));
        STEPS.add(new Step(40, "shot: mang on the head", mc -> shot(mc, "m0_head")));
        STEPS.add(new Step(2, "threesome", mc -> actOn(mc, GirlType.GALATH, "threesome")));
        STEPS.add(new Step(40, "threesome slow, first person", mc -> shot(mc, "m1_threesome_slow")));
        STEPS.add(new Step(2, "third person", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        STEPS.add(new Step(10, "threesome slow, third person", mc -> shot(mc, "m2_threesome_tp")));
        STEPS.add(new Step(2, "next", mc -> advance(mc)));
        STEPS.add(new Step(60, "threesome hard", mc -> shot(mc, "m3_threesome_hard")));
        STEPS.add(new Step(2, "next", mc -> advance(mc)));
        STEPS.add(new Step(30, "threesome cum", mc -> shot(mc, "m4_threesome_cum")));
        STEPS.add(new Step(100, "after", mc -> shot(mc, "m5_after")));
        // a wild pair: the hug
        STEPS.add(new Step(2, "clean up", mc -> {
            command(mc, "kill @e[type=sexmod:galath]");
            command(mc, "kill @e[type=sexmod:manglelie]");
            command(mc, "tp @s 0.5 -60 0.5 180 -8");
        }));
        STEPS.add(new Step(30, "wild pair", mc -> {
            command(mc, "summon sexmod:galath 0.5 -60 -6.5 {Rotation:[0f,0f]}");
            command(mc, "summon sexmod:manglelie 4.5 -60 -6.5");
        }));
        STEPS.add(new Step(120, "the mang runs up and the hug begins", mc -> shot(mc, "m6_hug_a")));
        STEPS.add(new Step(100, "the hug", mc -> shot(mc, "m7_hug_b")));
        STEPS.add(new Step(5, "quit", mc -> mc.stop()));
    }

    private static void buildPounceSteps() {
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "gamerule send_command_feedback false");
            command(mc, "time set noon");
            command(mc, "weather clear");
            command(mc, "gamemode survival");
            command(mc, "tp @s 0 -60 0 180 0");
        }));
        STEPS.add(new Step(5, "a wild galath", mc -> onServer(mc, level -> {
            GirlEntity galath = Main.GIRLS.get(GirlType.GALATH).get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            galath.setPos(0.5, -58, -6.5);
            level.addFreshEntity(galath);
            galath.galathBrain().pounce(sPlayer(mc));
        })));
        STEPS.add(new Step(40, "she hovers", mc -> shot(mc, "x0_hover")));
        STEPS.add(new Step(60, "the swoop or the grab", mc -> shot(mc, "x1_swoop")));
        STEPS.add(new Step(60, "pinned: the minigame card", mc -> shot(mc, "x2_pinned")));
        STEPS.add(new Step(2, "third person", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        STEPS.add(new Step(10, "pinned, third person", mc -> shot(mc, "x3_pinned_tp")));
        STEPS.add(new Step(5, "quit", mc -> mc.stop()));
    }

    private static void buildModelSteps() {
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "gamerule send_command_feedback false");
            command(mc, "time set noon");
            command(mc, "weather clear");
            command(mc, "tp @s 0 -60 0 180 0");
            command(mc, "summon sexmod:jenny 0 -60 -3 {NoAI:1b,Rotation:[0f,0f]}");
        }));
        STEPS.add(new Step(40, "before", mc -> shot(mc, "c0_before")));
        STEPS.add(new Step(2, "write a texture pack", mc -> {
            try {
                java.nio.file.Path pack = com.trolmastercard.sexmod.client.ModelPacks.root().resolve("test_pack").resolve("assets/sexmod/textures/entity/jenny");
                java.nio.file.Files.createDirectories(pack);
                var image = new java.awt.image.BufferedImage(128, 128, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                for (int x = 0; x < 128; x++) for (int y = 0; y < 128; y++) image.setRGB(x, y, ((x + y) / 8) % 2 == 0 ? 0xFFFF00FF : 0xFF00FFFF);
                javax.imageio.ImageIO.write(image, "png", pack.resolve("jenny.png").toFile());
                System.out.println("[clienttest] packs found: " + com.trolmastercard.sexmod.client.ModelPacks.discover().size());
            } catch (Exception e) {
                System.out.println("[clienttest] could not write the pack: " + e);
            }
        }));
        STEPS.add(new Step(2, "open the models screen", mc -> com.trolmastercard.sexmod.client.ReskinBrowserScreen.show(mc, null)));
        STEPS.add(new Step(15, "shot screen", mc -> shot(mc, "c1_screen")));
        STEPS.add(new Step(2, "reload", mc -> {
            mc.setScreen(null);
            com.trolmastercard.sexmod.client.ModelPacks.reload();
        }));
        for (int i = 0; i < 24; i++) {
            final int n = i;
            STEPS.add(new Step(40, "poll " + i, mc -> System.out.println("[clienttest] overlay=" + (mc.getOverlay() == null ? "none" : mc.getOverlay().getClass().getSimpleName()) + " at poll " + n)));
        }
        STEPS.add(new Step(5, "after", mc -> shot(mc, "c2_after")));
        STEPS.add(new Step(5, "quit", mc -> mc.stop()));
    }


    /** Writes a zip with the given entries (name to bytes). */
    private static void zip(java.nio.file.Path file, java.util.Map<String, byte[]> entries) throws java.io.IOException {
        java.nio.file.Files.createDirectories(file.getParent());
        try (var out = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(file))) {
            for (var entry : entries.entrySet()) {
                out.putNextEntry(new java.util.zip.ZipEntry(entry.getKey()));
                out.write(entry.getValue());
                out.closeEntry();
            }
        }
    }

    private static byte[] png(int rgb, int size) throws java.io.IOException {
        var image = new java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < size; x++) for (int y = 0; y < size; y++) image.setRGB(x, y, 0xFF000000 | (((x + y) / 8) % 2 == 0 ? rgb : rgb ^ 0x303030));
        var bytes = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "png", bytes);
        return bytes.toByteArray();
    }

    private static void requeueUntilIdle(Minecraft mc) {
        if (mc.getOverlay() != null) STEPS.addFirst(new Step(10, "still reloading", ClientTestDriver::requeueUntilIdle));
    }

    private static void awaitReload() {
        STEPS.add(new Step(10, "wait for the reload", ClientTestDriver::requeueUntilIdle));
    }

    private static String sourceOf(Minecraft mc, String path) {
        return mc.getResourceManager().getResource(com.trolmastercard.sexmod.Main.id(path)).map(resource -> resource.sourcePackId()).orElse("none");
    }

    private static com.trolmastercard.sexmod.reskin.ReskinEntry reskinEntry(String name) {
        for (var entry : com.trolmastercard.sexmod.client.ReskinManager.INSTANCE.scan()) if (entry.displayName.equals(name)) return entry;
        throw new IllegalStateException("no pack named " + name);
    }

    private static void buildReskinSteps() {
        var manager = com.trolmastercard.sexmod.client.ReskinManager.INSTANCE;
        String texture = "textures/entity/jenny/jenny.png";
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "gamerule send_command_feedback false");
            command(mc, "time set noon");
            command(mc, "weather clear");
            command(mc, "tp @s 0 -60 0 180 0");
            command(mc, "summon sexmod:jenny 0 -60 -3 {NoAI:1b,Rotation:[0f,0f]}");
            manager.revertAll();
        }));
        awaitReload();
        STEPS.add(new Step(40, "before", mc -> {
            System.out.println("[clienttest] CHECK before: texture from " + sourceOf(mc, texture));
            shot(mc, "r0_before");
        }));
        STEPS.add(new Step(2, "write two zip packs", mc -> {
            try {
                var root = com.trolmastercard.sexmod.client.ModelPacks.root();
                // pink: the layout at the top, a preview picture and a decoy geometry file that must be ignored
                zip(root.resolve("jenny/pink.zip"), java.util.Map.of(
                        "assets/sexmod/textures/entity/jenny/jenny.png", png(0xFF00FF, 128),
                        "pack.png", png(0xFF00FF, 64),
                        "assets/sexmod/geo/jenny/jennydressed.geo.json", "{\"format_version\":\"1.12.0\",\"minecraft:geometry\":[{\"description\":{\"identifier\":\"geometry.fake_01\"}}]}".getBytes()));
                // green: the layout one folder down, upper case names
                zip(root.resolve("jenny/green.zip"), java.util.Map.of(
                        "GREEN/assets/sexmod/textures/entity/jenny/Jenny.png", png(0x00FF00, 128),
                        "GREEN/pack.png", png(0x00FF00, 64)));
                manager.rescan();
                System.out.println("[clienttest] CHECK scanned " + manager.scan().size() + " packs: " + manager.scan());
            } catch (Exception e) {
                System.out.println("[clienttest] could not write the packs: " + e);
            }
        }));
        STEPS.add(new Step(2, "open the browser", mc -> com.trolmastercard.sexmod.client.ReskinBrowserScreen.show(mc, null)));
        STEPS.add(new Step(40, "shot the list", mc -> shot(mc, "r1_list")));
        STEPS.add(new Step(2, "apply pink", mc -> System.out.println("[clienttest] " + manager.apply(reskinEntry("pink.zip")).getString())));
        awaitReload();
        STEPS.add(new Step(30, "pink is on top", mc -> {
            System.out.println("[clienttest] CHECK pink applied: texture from " + sourceOf(mc, texture) + ", geometry from " + sourceOf(mc, "geckolib/models/jenny/jennydressed.geo.json"));
            shot(mc, "r2_pink_screen");
        }));
        STEPS.add(new Step(2, "close the screen", mc -> mc.setScreen(null)));
        STEPS.add(new Step(30, "pink in the world", mc -> shot(mc, "r3_pink_world")));
        STEPS.add(new Step(2, "apply green on top", mc -> System.out.println("[clienttest] " + manager.apply(reskinEntry("green.zip")).getString())));
        awaitReload();
        STEPS.add(new Step(30, "green is on top", mc -> {
            System.out.println("[clienttest] CHECK green applied last: texture from " + sourceOf(mc, texture));
            shot(mc, "r4_green_world");
        }));
        STEPS.add(new Step(2, "move green down", mc -> manager.move(reskinEntry("green.zip"), 1)));
        awaitReload();
        STEPS.add(new Step(30, "pink wins again", mc -> {
            System.out.println("[clienttest] CHECK green moved down: texture from " + sourceOf(mc, texture));
            shot(mc, "r5_pink_again");
        }));
        STEPS.add(new Step(2, "the saved list", mc -> {
            try {
                var file = mc.gameDirectory.toPath().resolve("sexmod/reskins/single-sexmod_clienttest.json");
                System.out.println("[clienttest] CHECK saved for this world: " + (java.nio.file.Files.isRegularFile(file) ? java.nio.file.Files.readString(file) : "NO FILE"));
            } catch (Exception e) {
                System.out.println("[clienttest] CHECK saved list unreadable: " + e);
            }
        }));
        STEPS.add(new Step(2, "revert all", mc -> manager.revertAll()));
        awaitReload();
        STEPS.add(new Step(30, "back to the mod's own", mc -> {
            System.out.println("[clienttest] CHECK reverted: texture from " + sourceOf(mc, texture));
            shot(mc, "r6_reverted");
        }));
        // The archive downloader against a server on this machine.
        STEPS.add(new Step(2, "start an archive server", mc -> {
            try {
                var server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
                byte[] blue = zipBytes(java.util.Map.of("assets/sexmod/textures/entity/bia/bia.png", png(0x0000FF, 128), "pack.png", png(0x0000FF, 64)));
                server.createContext("/tree", exchange -> {
                    byte[] body = ("{\"tree\":[{\"type\":\"blob\",\"path\":\"bia/Blue Bia.zip\",\"size\":" + blue.length + "},{\"type\":\"blob\",\"path\":\"jenny/Red Jenny.zip\",\"size\":123456},{\"type\":\"blob\",\"path\":\"kobold/Tribal.rar\",\"size\":4096}]}").getBytes();
                    exchange.sendResponseHeaders(200, body.length);
                    exchange.getResponseBody().write(body);
                    exchange.close();
                });
                server.createContext("/raw/", exchange -> {
                    exchange.sendResponseHeaders(200, blue.length);
                    exchange.getResponseBody().write(blue);
                    exchange.close();
                });
                server.start();
                String base = "http://127.0.0.1:" + server.getAddress().getPort();
                com.trolmastercard.sexmod.reskin.ArchiveIndex.configure(com.trolmastercard.sexmod.client.ModelPacks.root().resolve("archive_index.json"), base + "/tree", base + "/raw/");
                mc.setScreen(new com.trolmastercard.sexmod.client.ModelDownloadScreen(null));
            } catch (Exception e) {
                System.out.println("[clienttest] could not start the archive server: " + e);
            }
        }));
        STEPS.add(new Step(40, "the archive list", mc -> shot(mc, "r7_archive_list")));
        STEPS.add(new Step(2, "download one pack", mc -> {
            var packs = com.trolmastercard.sexmod.reskin.ArchiveIndex.state().packs();
            System.out.println("[clienttest] CHECK archive index: " + packs);
            var pick = packs.stream().filter(pack -> pack.name.equals("Blue Bia")).toList();
            System.out.println("[clienttest] CHECK started: " + com.trolmastercard.sexmod.reskin.ModelDownloadManager.INSTANCE.start(pick, com.trolmastercard.sexmod.client.ModelPacks.root(), () -> mc.execute(manager::rescan)));
        }));
        STEPS.add(new Step(60, "downloaded", mc -> {
            System.out.println("[clienttest] CHECK download: " + com.trolmastercard.sexmod.reskin.ModelDownloadManager.INSTANCE.snapshot());
            System.out.println("[clienttest] CHECK packs now: " + manager.scan());
            shot(mc, "r8_downloaded");
        }));
        STEPS.add(new Step(5, "quit", mc -> mc.stop()));
    }

    private static byte[] zipBytes(java.util.Map<String, byte[]> entries) throws java.io.IOException {
        var bytes = new java.io.ByteArrayOutputStream();
        try (var out = new java.util.zip.ZipOutputStream(bytes)) {
            for (var entry : entries.entrySet()) {
                out.putNextEntry(new java.util.zip.ZipEntry(entry.getKey()));
                out.write(entry.getValue());
                out.closeEntry();
            }
        }
        return bytes.toByteArray();
    }


    private static byte[] hatGeo(String name) {
        return ("{\"format_version\":\"1.12.0\",\"minecraft:geometry\":[{\"description\":{\"identifier\":\"geometry." + name + "\",\"texture_width\":16,\"texture_height\":16,"
                + "\"visible_bounds_width\":2,\"visible_bounds_height\":2,\"visible_bounds_offset\":[0,1,0]},\"bones\":[{\"name\":\"customHead\",\"pivot\":[0,31.05,0],"
                + "\"cubes\":[{\"origin\":[-6,31.05,-6],\"size\":[12,3,12],\"uv\":[0,0]},{\"origin\":[-3,34,-3],\"size\":[6,5,6],\"uv\":[0,0]}]}]}]}").getBytes();
    }

    private static void buildWearSteps() {
        var manager = com.trolmastercard.sexmod.client.ReskinManager.INSTANCE;
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "gamerule send_command_feedback false");
            command(mc, "time set midnight");
            command(mc, "weather clear");
            command(mc, "tp @s 0 -60 0 180 5");
            manager.revertAll();
        }));
        awaitReload();
        STEPS.add(new Step(2, "write the part packs", mc -> {
            try {
                var root = com.trolmastercard.sexmod.client.ModelPacks.root();
                // the original's flat layout: name.cfg + name.geo.json + name.png, one folder down
                for (String[] part : new String[][] {{"hatd", "DEFAULT", "0xFF8000"}, {"hats", "SEXMOD", "0x00C0FF"}, {"hatn", "NONE", "0xFF00C0"}}) {
                    zip(root.resolve("parts/" + part[0] + ".zip"), java.util.Map.of(
                            "Parts/" + part[0] + ".cfg", ("wear_type=HEAD\nwhich_girls=JENNY\nwhich_lighting=" + part[1] + "\nauthor=test\nenable_when_nude=yes\nversion=1.0\n").getBytes(),
                            "Parts/" + part[0] + ".geo.json", hatGeo(part[0]),
                            "Parts/" + part[0] + ".png", png(Integer.decode(part[2]), 16)));
                }
                manager.rescan();
                System.out.println("[clienttest] CHECK parts packs: " + manager.scan());
                for (var entry : manager.scan()) System.out.println("[clienttest] " + manager.apply(entry).getString());
            } catch (Exception e) {
                System.out.println("[clienttest] could not write the parts: " + e);
            }
        }));
        awaitReload();
        STEPS.add(new Step(20, "the parts are known", mc -> {
            System.out.println("[clienttest] CHECK wear registry: " + com.trolmastercard.sexmod.client.WearRegistry.all().stream().map(part -> part.name() + "=" + part.type() + "/" + part.lighting()).toList()
                    + " errors=" + com.trolmastercard.sexmod.client.WearRegistry.errors());
            command(mc, "summon sexmod:jenny -3 -60 -4 {NoAI:1b,Rotation:[0f,0f],WearParts:\"hatd\"}");
            command(mc, "summon sexmod:jenny 0 -60 -4 {NoAI:1b,Rotation:[0f,0f],WearParts:\"hats\"}");
            command(mc, "summon sexmod:jenny 3 -60 -4 {NoAI:1b,Rotation:[0f,0f],WearParts:\"hatn\"}");
            command(mc, "summon sexmod:jenny 6 -60 -4 {NoAI:1b,Rotation:[0f,0f]}");
        }));
        STEPS.add(new Step(60, "three hats at night", mc -> shot(mc, "w0_hats")));
        STEPS.add(new Step(2, "close up", mc -> command(mc, "tp @s 0 -59 -1 180 10")));
        STEPS.add(new Step(30, "close up shot", mc -> shot(mc, "w1_closeup")));
        STEPS.add(new Step(2, "the wardrobe parts page", mc -> {
            GirlEntity girl = find(mc, GirlType.JENNY);
            if (girl != null) mc.setScreen(new com.trolmastercard.sexmod.client.WardrobeScreen(girl).showParts());
        }));
        STEPS.add(new Step(20, "wardrobe shot", mc -> shot(mc, "w2_wardrobe")));
        // the body sliders on a kobold
        STEPS.add(new Step(2, "a kobold and the wand", mc -> {
            mc.setScreen(null);
            command(mc, "tp @s 6 -59 -6 180 5");
            command(mc, "summon sexmod:kobold 6 -60 -9 {NoAI:1b,Rotation:[0f,0f]}");
            command(mc, "give @s sexmod:girl_wand");
        }));
        STEPS.add(new Step(30, "hold the wand", mc -> mc.player.getInventory().setSelectedSlot(1)));
        STEPS.add(new Step(10, "before the sliders", mc -> shot(mc, "w3_kobold_before")));
        STEPS.add(new Step(2, "open the sliders", mc -> {
            GirlEntity kobold = find(mc, GirlType.KOBOLD);
            System.out.println("[clienttest] CHECK kobold before: dna=" + kobold.dna() + " body=" + kobold.bodyColor() + " eyes=" + kobold.eyeColor() + " size=" + kobold.bodySize());
            mc.setScreen(new com.trolmastercard.sexmod.client.BodySlidersScreen(kobold));
        }));
        STEPS.add(new Step(10, "sliders shot", mc -> shot(mc, "w4_sliders")));
        STEPS.add(new Step(2, "move the sliders", mc -> {
            var screen = (com.trolmastercard.sexmod.client.BodySlidersScreen)mc.screen;
            screen.setOption(1, 2);
            screen.setOption(3, 6);
            screen.setOption(0, 100);
        }));
        STEPS.add(new Step(20, "after the sliders", mc -> {
            GirlEntity kobold = find(mc, GirlType.KOBOLD);
            System.out.println("[clienttest] CHECK kobold after: dna=" + kobold.dna() + " body=" + kobold.bodyColor() + " eyes=" + kobold.eyeColor() + " size=" + kobold.bodySize());
            mc.setScreen(null);
        }));
        STEPS.add(new Step(20, "kobold changed", mc -> shot(mc, "w5_kobold_after")));
        STEPS.add(new Step(5, "quit", mc -> mc.stop()));
    }


    private static void buildItemSteps() {
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "gamerule send_command_feedback false");
            command(mc, "time set noon");
            command(mc, "weather clear");
            command(mc, "gamemode survival");
            command(mc, "tp @s 0 -60 0 180 20");
            command(mc, "clear @s");
            command(mc, "give @s sexmod:allies_lamp");
            command(mc, "give @s sexmod:galath_coin");
            command(mc, "give @s sexmod:kobold_egg");
            command(mc, "give @s sexmod:dragon_staff");
            command(mc, "give @s sexmod:winchester");
        }));
        String[] names = {"lamp", "coin", "egg", "staff", "winchester"};
        for (int slot = 0; slot < 5; slot++) {
            final int s = slot;
            STEPS.add(new Step(25, "hold " + names[slot], mc -> mc.player.getInventory().setSelectedSlot(s)));
            STEPS.add(new Step(10, "first person " + names[slot], mc -> shot(mc, "i" + s + "_" + names[s] + "_first")));
        }
        STEPS.add(new Step(2, "the staff again, no tribe", mc -> mc.player.getInventory().setSelectedSlot(3)));
        STEPS.add(new Step(40, "staff again", mc -> shot(mc, "i3a_staff_again")));
        STEPS.add(new Step(2, "the staff with a tribe", mc -> {
            com.trolmastercard.sexmod.kobold.StaffPayloads.ringColors = new int[] {0xFF3030, 0x30FF30, 0x3050FF, 0xFFE030, 0xFF30FF};
        }));
        STEPS.add(new Step(2, "keep the tribe", mc -> com.trolmastercard.sexmod.kobold.StaffPayloads.ringColors = new int[] {0xFF3030, 0x30FF30, 0x3050FF, 0xFFE030, 0xFF30FF}));
        STEPS.add(new Step(2, "staff with sparks", mc -> {
            com.trolmastercard.sexmod.kobold.StaffPayloads.ringColors = new int[] {0xFF3030, 0x30FF30, 0x3050FF, 0xFFE030, 0xFF30FF};
            shot(mc, "i3b_staff_ring");
        }));
        STEPS.add(new Step(2, "third person", mc -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            mc.player.getInventory().setSelectedSlot(0);
        }));
        STEPS.add(new Step(25, "third person lamp", mc -> shot(mc, "i5_lamp_third")));
        STEPS.add(new Step(2, "first person again, inventory", mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        }));
        STEPS.add(new Step(20, "inventory", mc -> shot(mc, "i6_inventory")));
        STEPS.add(new Step(2, "drop them", mc -> {
            mc.setScreen(null);
            command(mc, "summon item 0 -59 -2 {Item:{id:\"sexmod:allies_lamp\",count:1}}");
            command(mc, "summon item 1 -59 -2 {Item:{id:\"sexmod:galath_coin\",count:1}}");
            command(mc, "summon item -1 -59 -2 {Item:{id:\"sexmod:kobold_egg\",count:1}}");
            command(mc, "summon item 2 -59 -2 {Item:{id:\"sexmod:dragon_staff\",count:1}}");
        }));
        STEPS.add(new Step(30, "on the ground", mc -> shot(mc, "i7_ground")));
        STEPS.add(new Step(5, "quit", mc -> mc.stop()));
    }


    private static void buildCumSteps() {
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "gamerule send_command_feedback false");
            command(mc, "time set noon");
            command(mc, "weather clear");
            command(mc, "tp @s 0 -59 0 180 15");
            command(mc, "summon sexmod:galath 0 -60 -4 {NoAI:1b,Rotation:[0f,0f]}");
        }));
        STEPS.add(new Step(60, "she is drawn", mc -> shot(mc, "k0_galath")));
        STEPS.add(new Step(2, "the futa cum", mc -> {
            GirlEntity galath = find(mc, GirlType.GALATH);
            System.out.println("[clienttest] CHECK futa=" + com.trolmastercard.sexmod.Config.FUTA.get());
            com.trolmastercard.sexmod.client.CumTrails.onCue(galath, "masterbateCumming");
        }));
        STEPS.add(new Step(8, "futa cum, early", mc -> shot(mc, "k1_futa_early")));
        STEPS.add(new Step(20, "futa cum, later", mc -> shot(mc, "k2_futa_later")));
        STEPS.add(new Step(2, "the creampie", mc -> com.trolmastercard.sexmod.client.CumTrails.onCue(find(mc, GirlType.GALATH), "creampie")));
        STEPS.add(new Step(12, "creampie, early", mc -> shot(mc, "k3_creampie_early")));
        STEPS.add(new Step(40, "creampie, landed", mc -> shot(mc, "k4_creampie_landed")));
        STEPS.add(new Step(2, "clear", mc -> com.trolmastercard.sexmod.client.CumTrails.onCue(find(mc, GirlType.GALATH), "clearcum")));
        STEPS.add(new Step(10, "cleared", mc -> shot(mc, "k5_cleared")));
        STEPS.add(new Step(5, "quit", mc -> mc.stop()));
    }

    private static void actOn(Minecraft mc, GirlType type, String action) {
        GirlEntity girl = find(mc, type);
        System.out.println("[clienttest] action " + type + " " + action + " -> " + (girl == null ? "NOT FOUND" : "entity " + girl.getId()));
        if (girl != null) ClientPacketDistributor.sendToServer(new ActionPayload(girl.getId(), action));
    }

    private static void advance(Minecraft mc) {
        ClientPacketDistributor.sendToServer(com.trolmastercard.sexmod.AdvancePayload.INSTANCE);
    }

    private static void buildGoblinSteps() {
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "gamerule send_command_feedback false");
            command(mc, "time set noon");
            command(mc, "weather clear");
            command(mc, "tp @s 0 -60 0 180 0");
        }));
        // a row of five goblins with their own looks
        for (int i = 0; i < 5; i++) {
            final int x = i * 2 - 4;
            STEPS.add(new Step(2, "summon goblin " + i, mc -> command(mc, "summon sexmod:goblin " + x + " -60 -4 {NoAI:1b,Rotation:[0f,0f]}")));
        }
        STEPS.add(new Step(5, "look from the front", mc -> command(mc, "tp @s 0 -60 -1 180 6")));
        STEPS.add(new Step(40, "shot looks", mc -> shot(mc, "g0_looks")));
        STEPS.add(new Step(5, "pick the middle one up", mc -> onServer(mc, level -> {
            GirlEntity goblin = sGoblin(level, 2);
            if (goblin != null) {
                goblin.setPos(sPlayer(mc).position().add(0, 0, -1.0));
                goblin.goblinBrain().interact(sPlayer(mc));
            }
        })));
        STEPS.add(new Step(12, "pick up, first person", mc -> shot(mc, "g1_pickup_fp")));
        STEPS.add(new Step(2, "third person back", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        STEPS.add(new Step(5, "pick up, third person", mc -> shot(mc, "g2_pickup_tp")));
        STEPS.add(new Step(45, "shoulder, third person", mc -> shot(mc, "g3_shoulder_tp")));
        STEPS.add(new Step(2, "first person", mc -> mc.options.setCameraType(CameraType.FIRST_PERSON)));
        STEPS.add(new Step(5, "shoulder, first person", mc -> shot(mc, "g4_shoulder_fp")));
        STEPS.add(new Step(2, "third person front for the throw", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        STEPS.add(new Step(2, "throw", mc -> actHeld(mc, "throw")));
        STEPS.add(new Step(7, "throw, third person front", mc -> shot(mc, "g5_throw")));
        STEPS.add(new Step(90, "landed", mc -> shot(mc, "g6_landed")));
        STEPS.add(new Step(2, "third person back", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        STEPS.add(new Step(2, "catch the thrown goblin", mc -> {
            onServer(mc, level -> {
                GirlEntity goblin = sGoblin(level, 2);
                if (goblin == null) return;
                goblin.setPos(sPlayer(mc).position().add(0, 0, -0.5));
                goblin.setCarrier(sPlayer(mc).getUUID());
                goblin.goblinBrain().setMode(com.trolmastercard.sexmod.goblin.GoblinBrain.Mode.CATCH);
            });
        }));
        STEPS.add(new Step(40, "catch, third person", mc -> shot(mc, "g7_catch")));
        STEPS.add(new Step(2, "the menu", mc -> {
            GirlEntity goblin = find(mc, GirlType.GOBLIN);
            onServer(mc, level -> sGoblin(level, 2).goblinBrain().setMode(com.trolmastercard.sexmod.goblin.GoblinBrain.Mode.CATCH_BJ_IDLE));
        }));
        STEPS.add(new Step(10, "open the menu", mc -> {
            for (var entity : mc.level.entitiesForRendering()) {
                if (entity instanceof GirlEntity girl && girl.girlType() == GirlType.GOBLIN && girl.actionClip().contains("Bj_idle")) {
                    mc.setScreen(new ActionScreen(girl));
                    break;
                }
            }
        }));
        STEPS.add(new Step(10, "shot menu", mc -> shot(mc, "g8_menu")));
        STEPS.add(new Step(2, "close", mc -> mc.setScreen(null)));
        STEPS.add(new Step(2, "use her", mc -> actHeld(mc, "use_her")));
        STEPS.add(new Step(125, "paizuri idle, third person", mc -> shot(mc, "g9_paizuri_idle")));
        STEPS.add(new Step(2, "next stage", mc -> advance(mc)));
        STEPS.add(new Step(30, "paizuri slow", mc -> shot(mc, "g10_paizuri_slow")));
        STEPS.add(new Step(2, "next stage", mc -> advance(mc)));
        STEPS.add(new Step(20, "paizuri fast", mc -> shot(mc, "g11_paizuri_fast")));
        STEPS.add(new Step(2, "next stage", mc -> advance(mc)));
        STEPS.add(new Step(20, "paizuri cum", mc -> shot(mc, "g12_paizuri_cum")));
        STEPS.add(new Step(60, "wait for the end", mc -> {}));
        STEPS.add(new Step(2, "a nelson", mc -> {
            command(mc, "kill @e[type=sexmod:goblin]");
            command(mc, "tp @s 0 -60 0 180 0");
        }));
        STEPS.add(new Step(10, "summon", mc -> command(mc, "summon sexmod:goblin 0 -60 -1 {Rotation:[0f,0f]}")));
        STEPS.add(new Step(55, "pick up", mc -> onServer(mc, level -> sGoblin(level, 0).goblinBrain().interact(sPlayer(mc)))));
        STEPS.add(new Step(5, "nelson", mc -> actHeld(mc, "nelson")));
        STEPS.add(new Step(60, "nelson intro", mc -> shot(mc, "g13_nelson_intro")));
        STEPS.add(new Step(2, "next stage", mc -> advance(mc)));
        STEPS.add(new Step(30, "nelson slow", mc -> shot(mc, "g14_nelson_slow")));
        // the lair: rock all around, one opening in the north wall, the queen on her throne
        STEPS.add(new Step(2, "leave the nelson", mc -> {
            command(mc, "kill @e[type=sexmod:goblin]");
            command(mc, "gamemode spectator");
        }));
        STEPS.add(new Step(30, "build the lair", mc -> onServer(mc, level -> {
            net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos(-5, -58, 14);
            for (int x = -1; x <= 12; x++) {
                for (int y = -2; y <= 7; y++) {
                    for (int z = -1; z <= 12; z++) level.setBlock(origin.offset(x, y, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                }
            }
            level.setBlock(origin.offset(5, 0, 0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(origin.offset(5, 1, 0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            for (int z = -3; z < 0; z++) {
                level.setBlock(origin.offset(5, 0, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(origin.offset(5, 1, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            var queen = com.trolmastercard.sexmod.goblin.GoblinLair.tryPlaceAt(level, origin, level.getRandom());
            System.out.println("[clienttest] lair queen=" + (queen == null ? "NONE" : queen.position()));
        })));
        STEPS.add(new Step(5, "inside the lair", mc -> command(mc, "tp @s 0.5 -56.5 15.5 0 25")));
        STEPS.add(new Step(30, "shot lair", mc -> shot(mc, "g15_lair")));
        STEPS.add(new Step(5, "a look from the throne", mc -> command(mc, "tp @s 0.5 -56 21 180 10")));
        STEPS.add(new Step(30, "shot queen", mc -> shot(mc, "g16_queen")));
        STEPS.add(new Step(5, "walk in", mc -> {
            command(mc, "gamemode survival");
            command(mc, "tp @s 0.5 -58 16.5 0 0");
        }));
        STEPS.add(new Step(10, "jump", mc -> shot(mc, "g17_jump")));
        STEPS.add(new Step(60, "intro", mc -> shot(mc, "g18_intro")));
        STEPS.add(new Step(200, "intro later", mc -> shot(mc, "g19_intro_late")));
        STEPS.add(new Step(40, "slow", mc -> shot(mc, "g20_slow")));
        STEPS.add(new Step(2, "overview", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        STEPS.add(new Step(10, "overview shot", mc -> shot(mc, "g20b_overview")));
        STEPS.add(new Step(2, "first person again", mc -> mc.options.setCameraType(CameraType.FIRST_PERSON)));
        STEPS.add(new Step(2, "next stage", mc -> advance(mc)));
        STEPS.add(new Step(25, "fast", mc -> shot(mc, "g21_fast")));
        STEPS.add(new Step(2, "next stage", mc -> advance(mc)));
        STEPS.add(new Step(30, "cum", mc -> shot(mc, "g22_cum")));
        STEPS.add(new Step(150, "tableau", mc -> shot(mc, "g23_tableau")));
        STEPS.add(new Step(5, "quit", mc -> mc.stop()));
    }

    /** Every character in a row at in-game scale, from the front and from the side. */
    private static void buildPreviewSteps() {
        STEPS.add(new Step(20, "setup", mc -> {
            command(mc, "gamerule send_command_feedback false");
            command(mc, "time set noon");
            command(mc, "weather clear");
            command(mc, "tp @s 0 -60 4 180 8");
        }));
        String[] types = System.getProperty("sexmod.preview.types", "jenny,kobold,goblin,manglelie,galath").split(",");
        int x = -(types.length - 1);
        for (String type : types) {
            final int sx = x;
            STEPS.add(new Step(3, "summon " + type, mc -> command(mc, "summon sexmod:" + type + " " + sx + " -60 -2 {NoAI:1b,Rotation:[0f,0f]}")));
            x += 2;
        }
        STEPS.add(new Step(60, "front", mc -> shot(mc, "p0_front")));
        STEPS.add(new Step(5, "close", mc -> command(mc, "tp @s 0 -60 1.0 180 8")));
        STEPS.add(new Step(30, "close front", mc -> shot(mc, "p1_close")));
        STEPS.add(new Step(5, "very close", mc -> command(mc, "tp @s 0 -60 0.3 180 32")));
        STEPS.add(new Step(30, "very close shot", mc -> shot(mc, "p3_very_close")));
        STEPS.add(new Step(5, "back", mc -> command(mc, "tp @s 0 -60 -6 0 8")));
        STEPS.add(new Step(30, "back view", mc -> shot(mc, "p2_back")));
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
        STEPS.add(new Step(5, "close", mc -> mc.setScreen(null)));
        STEPS.add(new Step(5, "stand close", mc -> command(mc, "tp @s 0 -60 -2 180 0")));
        STEPS.add(new Step(10, "aim at her", mc -> faceGirl(mc, GirlType.JENNY)));
        STEPS.add(new Step(5, "left click with the wand", mc -> {
            System.out.println("[clienttest] crosshair=" + mc.hitResult + " holding wand=" + mc.player.getMainHandItem().is(Main.GIRL_WAND.get()));
            mc.keyboardHandler.setClipboard("(untouched)");
            net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(0));
        }));
        STEPS.add(new Step(10, "clipboard", mc -> System.out.println("[clienttest] clipboard after wand click: " + mc.keyboardHandler.getClipboard())));
        STEPS.add(new Step(5, "paste", mc -> {
            mc.keyboardHandler.setClipboard("jenny$Head2,armL,notABone");
            GirlEntity jenny = find(mc, GirlType.JENNY);
            var screen = new com.trolmastercard.sexmod.client.WardrobeScreen(jenny);
            mc.setScreen(screen);
            screen.paste();
            System.out.println("[clienttest] pasted bones: " + screen.hiddenBones());
            mc.keyboardHandler.setClipboard("ellie$Head2");
            screen.paste();
            System.out.println("[clienttest] after a code for another character: " + screen.hiddenBones());
        }));
        STEPS.add(new Step(10, "shot paste", mc -> shot(mc, "w2_wardrobe_paste")));
        STEPS.add(new Step(5, "close", mc -> mc.setScreen(null)));
        STEPS.add(new Step(5, "fire", mc -> command(mc, "setblock 2 -60 -3 sexmod:fire")));
        STEPS.add(new Step(5, "fire 2", mc -> command(mc, "setblock 1 -60 -3 sexmod:fire")));
        STEPS.add(new Step(10, "look at the fire", mc -> command(mc, "tp @s 0 -60 -1 200 25")));
        STEPS.add(new Step(10, "shot fire", mc -> shot(mc, "w3_inert_fire")));
        STEPS.add(new Step(150, "fire should be gone", mc -> System.out.println("[clienttest] fire block now: " + mc.level.getBlockState(new net.minecraft.core.BlockPos(2, -60, -3)))));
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
