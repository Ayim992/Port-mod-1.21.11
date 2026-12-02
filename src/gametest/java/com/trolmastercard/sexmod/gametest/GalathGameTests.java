package com.trolmastercard.sexmod.gametest;

import com.trolmastercard.sexmod.AnimationIndex;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.galath.GalathBrain;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** Galath's pounce with its escape, and the other end of her taming. */
final class GalathGameTests {
    private GalathGameTests() {}

    static void add(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("galath_cues_are_read_from_the_animation_files", GalathGameTests::cues);
        tests.put("galath_pounce_grabs_holds_and_lets_go_after_the_climax", GalathGameTests::pounce);
        tests.put("galath_pounce_can_be_escaped", GalathGameTests::escape);
    }

    private static GirlEntity galath(GameTestHelper h) {
        return h.spawn(Main.GIRLS.get(GirlType.GALATH).get(), new BlockPos(8, 1, 8));
    }

    private static ServerPlayer victim(GameTestHelper h, GirlEntity near) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setPos(near.getX() + 1.0, near.getY(), near.getZ());
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.setOnGround(true);
        return player;
    }

    private static void cues(GameTestHelper h) {
        var index = AnimationIndex.get(GirlType.GALATH);
        var rape = index.clip("rape0");
        h.assertTrue(rape != null && rape.loops(), "the pose loops");
        h.assertTrue(rape.cues().stream().anyMatch(cue -> cue.name().equals("poundRape") && cue.tick() == 7), "a thrust at 0.33 s");
        h.assertTrue(rape.cues().stream().anyMatch(cue -> cue.name().equals("rape_switch") && cue.tick() == 15), "the pose switch at 0.75 s");
        var slow = index.clip("corrupt_slow");
        h.assertTrue(slow != null && slow.loops(), "the taming scene's slow stage waits for the player");
        h.assertTrue(AnimationIndex.cap(GirlType.GALATH, "rape_cum") == 28, "the climax lasts 28 ticks");
        h.succeed();
    }

    private static void pounce(GameTestHelper h) {
        GirlEntity galath = galath(h);
        ServerPlayer player = victim(h, galath);
        galath.galathBrain().pounce(player);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(galath.inScene() && galath.getAnimation().equals("rape_intro") && player.getVehicle() == galath,
                        "she grabs him mid-swoop, was " + galath.galathBrain().state() + "/" + galath.getAnimation()))
                .thenExecute(() -> {
                    h.assertTrue(galath.sceneLocked() && galath.galathBrain().rapeActive(), "the scene holds him");
                    player.stopRiding();
                })
                .thenIdle(3)
                .thenWaitUntil(() -> h.assertTrue(player.getVehicle() == galath && galath.inScene(), "he cannot step out of it"))
                .thenWaitUntil(() -> h.assertTrue(galath.getAnimation().startsWith("rape") && !galath.getAnimation().equals("rape_intro"), "the scene goes on, was " + galath.getAnimation()))
                .thenExecute(() -> player.setHealth(1.0F))
                .thenWaitUntil(() -> h.assertTrue(galath.getAnimation().equals("rape_cum"), "at one health she finishes him, was " + galath.getAnimation()))
                .thenWaitUntil(() -> h.assertTrue(!galath.inScene() && player.getVehicle() == null, "the climax ends and she lets go"))
                .thenExecute(() -> h.assertTrue(!galath.galathBrain().rapeActive() && galath.galathBrain().state() == GalathBrain.State.CHANGE_POSITION && !galath.sceneLocked(),
                        "she glides off, was " + galath.galathBrain().state()))
                .thenSucceed();
    }

    private static void escape(GameTestHelper h) {
        GirlEntity galath = galath(h);
        ServerPlayer player = victim(h, galath);
        galath.galathBrain().pounce(player);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(galath.inScene() && galath.getAnimation().startsWith("rape"), "she grabs him, was " + galath.getAnimation()))
                .thenExecute(() -> galath.galathBrain().escape(player))
                .thenWaitUntil(() -> h.assertTrue(!galath.inScene() && player.getVehicle() == null && !galath.galathBrain().rapeActive(), "winning the minigame frees him"))
                .thenExecute(() -> h.assertTrue(galath.galathBrain().state() == GalathBrain.State.CHANGE_POSITION && player.getY() > galath.getY() - 0.5, "she backs off"))
                .thenSucceed();
    }
}
