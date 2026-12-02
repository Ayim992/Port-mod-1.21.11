package com.trolmastercard.sexmod.gametest;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** Ellie's hug gate: her bed scenes open only after the hug, and she says yes before the scene begins. */
final class EllieGameTests {
    private EllieGameTests() {}

    static void add(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("ellie_bed_scenes_open_after_the_hug_and_she_says_yes_first", EllieGameTests::hugGate);
    }

    private static void hugGate(GameTestHelper h) {
        GirlEntity ellie = h.spawn(Main.GIRLS.get(GirlType.ELLIE).get(), new BlockPos(8, 1, 8));
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setPos(ellie.getX() + 1.0, ellie.getY(), ellie.getZ());
        ellie.performAction(player, "cowgirl");
        h.assertTrue(!ellie.inScene() && !ellie.hugged(), "her cowgirl scene is not on offer before the hug");
        ellie.performAction(player, "missionary");
        h.assertTrue(!ellie.inScene(), "nor is the missionary scene");
        ellie.performAction(player, "hug");
        h.assertTrue(ellie.inScene() && ellie.getAnimation().equals("hug"), "the hug can be chosen, got '" + ellie.getAnimation() + "'");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(ellie.hugged() && !ellie.inScene(), "when the hug is done her bed scenes open"))
                .thenExecute(() -> {
                    ellie.performAction(player, "cowgirl");
                    h.assertTrue(ellie.inScene() && ellie.getAnimation().equals("hugselected"), "she says yes first, got '" + ellie.getAnimation() + "'");
                })
                .thenWaitUntil(() -> h.assertTrue(ellie.getAnimation().equals("strip"), "then she strips, got '" + ellie.getAnimation() + "'"))
                .thenWaitUntil(() -> h.assertTrue(ellie.getAnimation().equals("cowgirlstart"), "then the scene begins, got '" + ellie.getAnimation() + "'"))
                .thenExecute(() -> {
                    ellie.cutScene();
                    h.assertTrue(!ellie.hugged(), "once the scene is over the hug has to be earned again");
                })
                .thenSucceed();
    }
}
