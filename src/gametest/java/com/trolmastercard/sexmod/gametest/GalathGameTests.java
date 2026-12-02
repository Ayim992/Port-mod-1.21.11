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
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/** Galath's pounce with its escape, and the other end of her taming. */
final class GalathGameTests {
    private GalathGameTests() {}

    static void add(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("galath_cues_are_read_from_the_animation_files", GalathGameTests::cues);
        tests.put("galath_pounce_grabs_holds_and_lets_go_after_the_climax", GalathGameTests::pounce);
        tests.put("galath_pounce_can_be_escaped", GalathGameTests::escape);
        tests.put("galath_knocked_out_during_a_pounce_lets_go", GalathGameTests::knockedOutWhilePouncing);
        tests.put("manglelie_flees_players_and_runs_to_a_free_galath", GalathGameTests::mangAdoption);
        tests.put("manglelie_rides_her_mommy_and_takes_no_damage", GalathGameTests::mangRides);
        tests.put("galath_threesome_with_her_manglelie", GalathGameTests::threesome);
        tests.put("wild_galath_masturbating_stops_when_a_player_comes_close", GalathGameTests::masturbating);
        tests.put("corrupt_scene_with_a_manglelie_holds_and_shoots_a_nearby_mob", GalathGameTests::corruption);
        tests.put("manglelie_spawns_in_the_nether_and_characters_have_their_original_stats", GalathGameTests::spawnsAndStats);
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

    private static void spawnsAndStats(GameTestHelper h) {
        var biomes = h.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME);
        var wastes = biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.NETHER_WASTES).value();
        var mobType = Main.GIRLS.get(GirlType.MANGLELIE).get();
        boolean spawns = wastes.getMobSettings().getMobs(mobType.getCategory()).unwrap().stream()
                .anyMatch(entry -> entry.value().type() == mobType && entry.weight() == 5);
        h.assertTrue(spawns, "the Manglelie spawns in the nether wastes with weight 5");
        var bee = h.spawn(Main.GIRLS.get(GirlType.BEE).get(), new BlockPos(4, 1, 4));
        h.assertTrue(bee.getMaxHealth() == 12.0F, "the bee has 12 health");
        h.assertTrue(Math.abs(bee.getBbWidth() - 0.3F) < 0.001F && Math.abs(bee.getBbHeight() - 1.5F) < 0.001F, "the bee is 0.3 x 1.5");
        var kobold = h.spawn(Main.GIRLS.get(GirlType.KOBOLD).get(), new BlockPos(6, 1, 4));
        h.assertTrue(kobold.getMaxHealth() == 69.0F, "the kobold has 69 health");
        var galath = galath(h);
        h.assertTrue(Math.abs(galath.getBbHeight() - 1.8F) < 0.001F, "Galath is 1.8 tall like the original");
        h.succeed();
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

    private static GirlEntity mang(GameTestHelper h, int x, int z) {
        return h.spawn(Main.GIRLS.get(GirlType.MANGLELIE).get(), new BlockPos(x, 1, z));
    }

    private static void mangAdoption(GameTestHelper h) {
        // alone with a player she is afraid
        GirlEntity shy = mang(h, 2, 2);
        ServerPlayer player = victim(h, shy);
        player.setPos(shy.getX() + 4.0, shy.getY(), shy.getZ());
        // far away from the shy one, a free Galath and a Mang who has found her
        GirlEntity galath = h.spawn(Main.GIRLS.get(GirlType.GALATH).get(), new BlockPos(10, 1, 12));
        GirlEntity mang = mang(h, 10, 8);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(shy.mangBrain().scared(), "a wild Manglelie runs from a player"))
                .thenWaitUntil(() -> h.assertTrue(galath.hasMang() && mang.mommyId() != null && mang.mommyId().equals(galath.getUUID()),
                        "she runs to the free Galath and is hugged, was " + mang.actionClip() + " at " + mang.distanceTo(galath)))
                .thenExecute(() -> {
                    h.assertTrue(galath.getAnimation().equals("hug_mang") && mang.actionClip().equals("sit_on_galath"), "the hug begins, she sits on her head");
                    h.assertTrue(galath.galathBrain().mangId().equals(mang.getUUID()), "Galath knows her");
                })
                .thenSucceed();
    }

    private static void mangRides(GameTestHelper h) {
        GirlEntity galath = galath(h);
        galath.setOwner(java.util.UUID.randomUUID());
        galath.galathBrain().spawnMang();
        var level = h.getLevel();
        GirlEntity mang = galath.galathBrain().mang();
        h.assertTrue(mang != null && galath.hasMang(), "a Galath who has one makes her anew");
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    h.assertTrue(Math.abs(mang.getY() - (galath.getY() + com.trolmastercard.sexmod.galath.MangBrain.SEAT_HEIGHT)) < 0.01 && mang.distanceToSqr(galath.getX(), mang.getY(), galath.getZ()) < 0.01,
                            "she sits on Galath's head");
                    float health = mang.getHealth();
                    float galathHealth = galath.getHealth();
                    mang.hurtServer(level, level.damageSources().generic(), 5.0F);
                    h.assertTrue(mang.getHealth() == health && galath.getHealth() < galathHealth, "the hit goes to her mommy");
                    h.assertTrue(!mang.isPickable(), "nobody can click her");
                    var coin = new net.minecraft.world.item.ItemStack(Main.GALATH_COIN.get());
                    com.trolmastercard.sexmod.item.GalathCoinItem.bind(coin, galath.getOwnerId(), galath.getHealth(), galath.hasMang());
                    h.assertTrue(com.trolmastercard.sexmod.item.GalathCoinItem.soul(coin).mang(), "the coin remembers her");
                    galath.galathBrain().deSummon();
                })
                .thenWaitUntil(() -> h.assertTrue(mang.isRemoved() && galath.hasMang(), "when Galath goes into her coin the little one goes with her"))
                .thenSucceed();
    }

    private static void threesome(GameTestHelper h) {
        GirlEntity galath = galath(h);
        ServerPlayer master = h.makeMockServerPlayerInLevel();
        master.setPos(galath.getX() + 1.0, galath.getY(), galath.getZ());
        galath.setOwner(master.getUUID());
        galath.performAction(master, "threesome");
        h.assertTrue(!galath.inScene(), "without a Manglelie the menu does not offer it");
        galath.galathBrain().spawnMang();
        GirlEntity mang = galath.galathBrain().mang();
        galath.performAction(master, "threesome");
        h.assertTrue(galath.inScene() && galath.getAnimation().equals("double_holding_slow") && master.getVehicle() == galath, "the master starts it, got " + galath.getAnimation());
        h.assertTrue(mang.isInvisible(), "her body is part of the combined model for its length");
        h.startSequence()
                .thenWaitUntil(() -> {
                    galath.advanceByPlayer(master);
                    h.assertTrue(galath.getAnimation().startsWith("double_holding_soft") || galath.getAnimation().startsWith("double_holding_hard"), "on to the harder pace, was " + galath.getAnimation());
                })
                .thenWaitUntil(() -> {
                    galath.advanceByPlayer(master);
                    h.assertTrue(galath.getAnimation().equals("double_holding_cum"), "and the climax, was " + galath.getAnimation());
                })
                .thenWaitUntil(() -> h.assertTrue(!galath.inScene() && master.getVehicle() == null, "then it is over"))
                .thenExecute(() -> h.assertTrue(!mang.isInvisible() && galath.hasMang(), "the little one is back on her head"))
                .thenSucceed();
    }

    private static void masturbating(GameTestHelper h) {
        GirlEntity galath = galath(h);
        galath.galathBrain().startMasturbating();
        h.assertTrue(galath.galathBrain().masturbating() && galath.actionClip().equals("masterbate"), "she is at it");
        ServerPlayer watcher = h.makeMockServerPlayerInLevel();
        watcher.setPos(galath.getX() + 20.0, galath.getY(), galath.getZ());
        h.startSequence()
                .thenIdle(25)
                .thenExecute(() -> {
                    h.assertTrue(galath.galathBrain().masturbating(), "far away nobody disturbs her");
                    watcher.setPos(galath.getX() + 3.0, galath.getY(), galath.getZ());
                })
                .thenWaitUntil(() -> h.assertTrue(!galath.galathBrain().masturbating() && galath.actionClip().isEmpty(), "a player close by makes her stop"))
                .thenSucceed();
    }

    private static void corruption(GameTestHelper h) {
        GirlEntity galath = galath(h);
        ServerPlayer master = h.makeMockServerPlayerInLevel();
        master.setPos(galath.getX() + 1.0, galath.getY(), galath.getZ());
        galath.setOwner(master.getUUID());
        galath.galathBrain().spawnMang();
        var zombie = h.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(8, 1, 13));
        zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(Items.IRON_HELMET));
        galath.performAction(master, "anal");
        h.assertTrue(galath.inScene() && galath.getAnimation().equals("corrupt_intro"), "the master starts the corrupt scene, got " + galath.getAnimation());
        var level = h.getLevel();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(zombie.getUUID().equals(galath.galathBrain().corruptTarget()) && zombie.isNoAi(), "a hostile mob is held in place"))
                .thenWaitUntil(() -> h.assertTrue(!level.getEntitiesOfClass(net.minecraft.world.entity.projectile.arrow.Arrow.class, new AABB(zombie.position(), zombie.position()).inflate(20.0)).isEmpty()
                        || zombie.getHealth() < zombie.getMaxHealth(), "an arrow flies at it from above Galath"))
                .thenWaitUntil(() -> h.assertTrue(galath.galathBrain().corruptTarget() == null && !zombie.isNoAi(), "after 60 ticks it is let go"))
                .thenSucceed();
    }

    private static void knockedOutWhilePouncing(GameTestHelper h) {
        GirlEntity galath = galath(h);
        ServerPlayer player = victim(h, galath);
        galath.galathBrain().pounce(player);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(galath.inScene() && galath.getAnimation().startsWith("rape"), "she grabs him, was " + galath.getAnimation()))
                .thenExecute(() -> galath.galathBrain().knockOut(null))
                .thenWaitUntil(() -> h.assertTrue(!galath.inScene() && player.getVehicle() == null && galath.isParalyzed() && !galath.galathBrain().rapeActive(), "being knocked out frees him"))
                .thenWaitUntil(() -> h.assertTrue(galath.galathBrain().canSurrender(), "and she waits on the ground for her surrender to be taken"))
                .thenSucceed();
    }
}
