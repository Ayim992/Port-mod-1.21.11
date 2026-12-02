package com.trolmastercard.sexmod.gametest;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.form.PlayerForms;
import com.trolmastercard.sexmod.goblin.GoblinBrain;
import com.trolmastercard.sexmod.goblin.GoblinBrain.Mode;
import com.trolmastercard.sexmod.goblin.GoblinLair;
import com.trolmastercard.sexmod.goblin.GoblinQueen;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The goblin: carrying, throwing, the thief, the paizuri, the queen's breeding and the lairs. */
final class GoblinGameTests {
    private GoblinGameTests() {}

    static void add(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("goblin_is_picked_up_carried_and_thrown", GoblinGameTests::carryAndThrow);
        tests.put("goblin_thief_is_caught_and_the_menu_decides", GoblinGameTests::thief);
        tests.put("goblin_paizuri_and_nelson_from_the_shoulder", GoblinGameTests::shoulderScenes);
        tests.put("goblin_queen_steals_gold_and_breeds", GoblinGameTests::queen);
        tests.put("goblin_lair_is_built_around_a_cave_opening", GoblinGameTests::lair);
        tests.put("goblin_player_form_is_carried_with_the_player", GoblinGameTests::formCarry);
    }

    private static GirlEntity goblin(GameTestHelper h, int x, int z) {
        GirlEntity goblin = h.spawn(Main.GIRLS.get(GirlType.GOBLIN).get(), new BlockPos(x, 1, z));
        goblin.setDna("0-0-0-0-0-0-0-0-0-0"); // keep the look a spawned goblin would roll
        return goblin;
    }

    private static ServerPlayer player(GameTestHelper h, GirlEntity near) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setPos(near.getX() + 1.0, near.getY(), near.getZ());
        return player;
    }

    private static void carryAndThrow(GameTestHelper h) {
        GirlEntity goblin = goblin(h, 4, 4);
        ServerPlayer player = player(h, goblin);
        GoblinBrain brain = goblin.goblinBrain();
        brain.interact(player);
        h.assertTrue(brain.mode() == Mode.PICK_UP && goblin.isTamed() && player.getUUID().equals(goblin.carrierId()), "a click picks her up");
        GirlEntity other = goblin(h, 8, 8);
        other.goblinBrain().interact(player);
        h.assertTrue(other.goblinBrain().mode() == Mode.NULL, "one goblin per player");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(brain.mode() == Mode.SHOULDER, "after 45 ticks she sits on the shoulder, was " + brain.mode()))
                .thenExecute(() -> {
                    h.assertTrue(goblin.position().distanceTo(player.position()) < 0.5, "she rides with the player");
                    h.assertTrue(!goblin.isPickable(), "nobody can click her on the shoulder");
                    // straight up, so the flight stays in the arena
                    player.setXRot(-90.0F);
                    goblin.performAction(player, "throw");
                    h.assertTrue(brain.mode() == Mode.THROWING, "the pad's throw starts the throw");
                })
                .thenWaitUntil(() -> h.assertTrue(brain.mode() == Mode.THROWN, "after 39 ticks she is in flight, was " + brain.mode()))
                .thenExecute(() -> h.assertTrue(goblin.carrierId() == null && goblin.isTamed(), "a thrown goblin is free but stays tamed"))
                .thenWaitUntil(() -> h.assertTrue(brain.mode() == Mode.STAND_UP, "she lands and gets up, was " + brain.mode()))
                .thenWaitUntil(() -> h.assertTrue(brain.mode() == Mode.NULL, "then she stands guard, was " + brain.mode()))
                .thenSucceed();
    }

    private static void thief(GameTestHelper h) {
        GirlEntity goblin = goblin(h, 4, 4);
        ServerPlayer player = player(h, goblin);
        player.setPos(goblin.getX() + 6.0, goblin.getY(), goblin.getZ());
        GoblinBrain brain = goblin.goblinBrain();
        brain.setMode(Mode.RUN);
        brain.setStolen(new ItemStack(Items.GOLD_INGOT, 5));
        h.assertTrue(goblin.getMainHandItem().is(Items.GOLD_INGOT), "she carries what she stole in her hand");
        brain.interact(player);
        h.assertTrue(brain.mode() == Mode.RUN, "from too far away she cannot be caught");
        player.setPos(goblin.getX() + 1.0, goblin.getY(), goblin.getZ());
        brain.interact(player);
        h.assertTrue(brain.mode() == Mode.CATCH && player.getUUID().equals(goblin.carrierId()), "close by, she is caught");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(brain.mode() == Mode.CATCH_BJ_IDLE, "after the dialogue she waits for the choice, was " + brain.mode()))
                .thenExecute(() -> {
                    goblin.performAction(player, "take_stuff");
                    int gold = 0;
                    for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                        if (player.getInventory().getItem(slot).is(Items.GOLD_INGOT)) gold += player.getInventory().getItem(slot).getCount();
                    }
                    h.assertTrue(gold == 5 && brain.stolen().isEmpty(), "taking the stuff back returns it, got " + gold);
                    h.assertTrue(brain.mode() == Mode.THROWING, "and throws her away");
                })
                .thenSucceed();
    }

    /** The caught thief's other choice, and the two scenes of the shoulder pad. */
    private static void shoulderScenes(GameTestHelper h) {
        // use her: the caught thief's paizuri, ending with her gone (she was never tamed) and her loot lost
        GirlEntity thief = goblin(h, 3, 3);
        ServerPlayer guest = player(h, thief);
        thief.goblinBrain().setMode(Mode.CATCH_BJ_IDLE);
        thief.setCarrier(guest.getUUID());
        thief.goblinBrain().setStolen(new ItemStack(Items.GOLD_INGOT, 2));
        thief.performAction(guest, "use_her");
        h.assertTrue(thief.inScene() && thief.getAnimation().equals("paizuri_start") && guest.getVehicle() == thief, "use her starts the paizuri, got " + thief.getAnimation());
        // nelson: from a tamed goblin on the shoulder
        GirlEntity tamed = goblin(h, 10, 10);
        ServerPlayer owner = player(h, tamed);
        tamed.goblinBrain().interact(owner);
        h.startSequence()
                .thenWaitUntil(() -> {
                    thief.advanceByPlayer(guest);
                    h.assertTrue(thief.isRemoved(), "after the cum the untamed thief goes back to her lair, was " + thief.getAnimation());
                })
                .thenWaitUntil(() -> h.assertTrue(tamed.goblinBrain().mode() == Mode.SHOULDER, "the tamed goblin sits on the shoulder"))
                .thenExecute(() -> {
                    tamed.performAction(owner, "nelson");
                    h.assertTrue(tamed.inScene() && tamed.getAnimation().equals("nelson_intro") && owner.getVehicle() == tamed, "the pad's nelson starts the scene, got " + tamed.getAnimation());
                    h.assertTrue(tamed.carrierId() == null && tamed.isTamed(), "she steps off the shoulder and stays tamed");
                })
                .thenWaitUntil(() -> {
                    tamed.advanceByPlayer(owner);
                    h.assertTrue(!tamed.inScene(), "the nelson runs to its end, was " + tamed.getAnimation());
                })
                .thenExecute(() -> h.assertTrue(!tamed.isRemoved() && tamed.goblinBrain().mode() == Mode.NULL, "a tamed goblin stays"))
                .thenSucceed();
    }

    private static void queen(GameTestHelper h) {
        GirlEntity queen = goblin(h, 8, 10);
        var level = h.getLevel();
        Vec3 throne = h.absoluteVec(new Vec3(8.5, 1.0, 10.5));
        queen.goblinBrain().queen().crown(throne, 180.0F);
        queen.goblinBrain().queen().setRobTicks(31999);
        h.assertTrue(queen.isTribeLeader() && queen.goblinBrain().mode() == Mode.SIT && !queen.dna().isEmpty(), "she sits on her throne");
        h.assertTrue(queen.goblinBrain().interact(player(h, queen)) == net.minecraft.world.InteractionResult.SUCCESS && queen.goblinBrain().mode() == Mode.SIT, "nobody picks the queen up");
        ServerPlayer guest = h.makeMockServerPlayerInLevel();
        guest.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        guest.setInvulnerable(true);
        guest.getInventory().setItem(0, new ItemStack(Items.GOLD_INGOT, 3));
        guest.setPos(throne.x, throne.y, throne.z + 4.0); // behind the throne, outside the throne room
        guest.setOnGround(true);
        h.startSequence()
                .thenWaitUntil(() -> {
                    List<GirlEntity> thieves = level.getEntitiesOfClass(GirlEntity.class, new AABB(throne, throne).inflate(80.0),
                            other -> other != queen && other.girlType() == GirlType.GOBLIN && other.goblinBrain().mode() == Mode.RUN);
                    h.assertTrue(!thieves.isEmpty() && thieves.get(0).goblinBrain().stolen().is(Items.GOLD_INGOT), "the queen's thief runs off with the gold (players=" + level.players().contains(guest)
                            + ", onGround=" + guest.onGround() + ", creative=" + guest.isCreative() + ", mode=" + queen.goblinBrain().mode() + ", scene=" + queen.inScene()
                            + ", slot0=" + guest.getInventory().getItem(0) + ", dist=" + guest.distanceTo(queen) + ")");
                    h.assertTrue(guest.getInventory().getItem(0).isEmpty(), "and the player is robbed of it");
                    thieves.get(0).discard();
                })
                .thenExecute(() -> {
                    // breeding: stepping into the throne room
                    guest.setPos(throne.x, throne.y, throne.z - 3.0);
                    guest.setOnGround(true);
                })
                .thenWaitUntil(() -> h.assertTrue(queen.inScene() && queen.getAnimation().equals("jump_1") && guest.getVehicle() == queen, "they leap onto the player, got " + queen.getAnimation()))
                .thenExecute(() -> {
                    List<GirlEntity> guards = queen.goblinBrain().queen().ensureGuards(level);
                    h.assertTrue(guards.size() == 2, "two guards");
                    h.assertTrue(guards.get(0).actionClip().equals("jump_2") && guards.get(1).actionClip().equals("jump_3"), "the guards leap too");
                })
                .thenWaitUntil(() -> h.assertTrue(queen.getAnimation().equals("breeding_intro_1"), "after 26 ticks the intro starts, got " + queen.getAnimation()))
                .thenExecute(() -> {
                    Vec3 landing = throne.add(GoblinQueen.THROW_YAW_180);
                    h.assertTrue(queen.position().distanceTo(landing) < 0.3, "she lands at the foot of the throne");
                    for (GirlEntity guard : queen.goblinBrain().queen().ensureGuards(level)) {
                        h.assertTrue(guard.position().distanceTo(landing) < 0.3, "and so do the guards");
                    }
                })
                .thenWaitUntil(() -> h.assertTrue(queen.getAnimation().startsWith("breeding_slow_1"), "then the slow pace, got " + queen.getAnimation()))
                .thenWaitUntil(() -> {
                    List<GirlEntity> guards = queen.goblinBrain().queen().ensureGuards(level);
                    h.assertTrue(guards.get(1).actionClip().equals("breeding_slow_3") && guards.get(0).actionClip().equals("breeding_2"), "the guards follow her pace, got "
                            + guards.get(0).actionClip() + "/" + guards.get(1).actionClip());
                    queen.advanceByPlayer(guest);
                    h.assertTrue(queen.getAnimation().startsWith("breeding_fast_1"), "faster, got " + queen.getAnimation());
                })
                .thenWaitUntil(() -> {
                    queen.advanceByPlayer(guest);
                    h.assertTrue(queen.getAnimation().equals("breeding_cum_1") && queen.goblinPregnant(), "the climax leaves the queen pregnant, got " + queen.getAnimation());
                })
                .thenWaitUntil(() -> h.assertTrue(!queen.inScene() && guest.getVehicle() == null, "after the climax the scene is over"))
                .thenExecute(() -> {
                    List<GirlEntity> guards = queen.goblinBrain().queen().ensureGuards(level);
                    for (GirlEntity guard : guards) h.assertTrue(guard.goblinBrain().mode() == Mode.AWAIT, "the guards kneel as the reward");
                    Vec3 spot = throne.add(GoblinBrain.rotateYaw(GoblinQueen.BREEDING_PLAYER, 360.0F));
                    h.assertTrue(Math.abs(guest.getX() - spot.x) < 0.6 && Math.abs(guest.getZ() - spot.z) < 0.6, "the player is set down in front of the throne");
                    // the player picks one of them
                    guards.get(0).goblinBrain().interact(guest);
                    h.assertTrue(guards.get(0).isTamed() && guards.get(0).goblinBrain().mode() == Mode.PICK_UP, "the chosen guard is the player's");
                })
                .thenWaitUntil(() -> {
                    List<GirlEntity> left = level.getEntitiesOfClass(GirlEntity.class, new AABB(throne, throne).inflate(10.0),
                            other -> other != queen && other.girlType() == GirlType.GOBLIN && other.goblinBrain().mode() == Mode.VANISH);
                    h.assertTrue(!left.isEmpty(), "the other one vanishes with the queen's farewell");
                })
                .thenExecute(() -> {
                    h.assertTrue(queen.goblinPregnant(), "the queen stays pregnant");
                    guest.setPos(throne.x, throne.y, throne.z - 3.0);
                    guest.setOnGround(true);
                })
                .thenIdle(30)
                .thenExecute(() -> h.assertTrue(!queen.inScene() && queen.goblinPregnant(), "a pregnant queen refuses"))
                .thenSucceed();
    }

    private static void lair(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos origin = h.absolutePos(new BlockPos(2, 6, 2));
        // solid rock all around (a margin of one block), with one cave opening in the north wall
        for (int x = -1; x <= 12; x++) {
            for (int y = -2; y <= 7; y++) {
                for (int z = -1; z <= 12; z++) level.setBlock(origin.offset(x, y, z), Blocks.STONE.defaultBlockState(), 2);
            }
        }
        level.setBlock(origin.offset(5, 0, 0), Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(origin.offset(5, 1, 0), Blocks.AIR.defaultBlockState(), 2);
        GirlEntity queen = GoblinLair.tryPlaceAt(level, origin, level.getRandom());
        h.assertTrue(queen != null, "a sealed room beside a cave opening takes a lair");
        h.assertTrue(queen.isTribeLeader() && queen.goblinBrain().mode() == Mode.SIT, "with a queen on her throne");
        Vec3 expected = new Vec3(origin.getX() + 5.5, origin.getY() + 1.0, origin.getZ() + 9.5);
        h.assertTrue(queen.position().distanceTo(expected) < 0.01, "at the throne spot for a door in the north wall, got " + queen.position());
        h.assertTrue(queen.getYRot() == 180.0F, "facing the door");
        boolean glow = false;
        for (int x = 0; x <= 10 && !glow; x++) {
            for (int y = -1; y <= 6 && !glow; y++) {
                for (int z = 0; z <= 10 && !glow; z++) glow = level.getBlockState(origin.offset(x, y, z)).is(Blocks.GLOWSTONE);
            }
        }
        h.assertTrue(glow, "the template's lamps are there");
        h.assertTrue(level.getBlockState(origin.offset(5, 1, 5)).isAir(), "and the room is hollow");
        h.assertTrue(GoblinLair.get(level).nearest(origin) != null, "the lair is on the books for the locator");
        // not in the open
        BlockPos open = h.absolutePos(new BlockPos(2, 20, 2));
        h.assertTrue(GoblinLair.tryPlaceAt(level, open, level.getRandom()) == null, "no lair in thin air");
        h.succeed();
    }

    private static void formCarry(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        owner.setPos(h.absoluteVec(new Vec3(4.5, 1.0, 4.5)));
        PlayerForms.transform(owner, GirlType.GOBLIN);
        GirlEntity proxy = PlayerForms.proxyOf(owner);
        h.assertTrue(proxy != null && proxy.girlType() == GirlType.GOBLIN, "the player is a goblin");
        ServerPlayer carrier = h.makeMockServerPlayerInLevel();
        carrier.setPos(h.absoluteVec(new Vec3(10.5, 1.0, 10.5)));
        proxy.goblinBrain().interact(carrier);
        h.assertTrue(proxy.goblinBrain().mode() == Mode.PICK_UP && carrier.getUUID().equals(proxy.carrierId()) && owner.getUUID().equals(proxy.getOwnerId()),
                "someone else carries her and she still belongs to the player");
        h.startSequence()
                .thenWaitUntil(() -> {
                    PlayerForms.tickPlayer(owner);
                    h.assertTrue(owner.position().distanceTo(carrier.position()) < 1.0, "the carried player is dragged along, at " + owner.position());
                })
                .thenSucceed();
    }
}
