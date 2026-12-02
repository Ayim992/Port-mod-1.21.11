package com.trolmastercard.sexmod.gametest;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlInventory;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.item.AlliesLampItem;
import com.trolmastercard.sexmod.form.PlayerForms;
import com.trolmastercard.sexmod.registry.ModEffects;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Headless behaviour tests for the server-side logic; run with ./gradlew runGameTestServer. */
@EventBusSubscriber(modid = Main.MODID)
public final class SexmodGameTests {
    private static final Identifier ARENA = Main.id("arena");
    private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

    static {
        TESTS.put("solo_scene_runs_and_ends", SexmodGameTests::soloScene);
        TESTS.put("partner_scene_charges_price", SexmodGameTests::partnerPayment);
        TESTS.put("partner_scene_runs_to_the_end", SexmodGameTests::partnerScene);
        TESTS.put("horny_effect_makes_scenes_free", SexmodGameTests::hornyFree);
        TESTS.put("companion_follows_owner", SexmodGameTests::companionFollows);
        TESTS.put("companion_fights_hostiles", SexmodGameTests::companionFights);
        TESTS.put("companion_goes_down_and_revives", SexmodGameTests::downedRevives);
        TESTS.put("equipment_applies_and_validates", SexmodGameTests::equipment);
        TESTS.put("companion_state_survives_save", SexmodGameTests::persistence);
        TESTS.put("allie_lamp_flow", SexmodGameTests::allieFlow);
        TESTS.put("jenny_house_places_template_and_girl", SexmodGameTests::houses);
        TESTS.put("wardrobe_needs_the_wand", SexmodGameTests::wardrobe);
        TESTS.put("all_templates_have_sane_blocks", SexmodGameTests::templateBlocks);
        TESTS.put("loot_tables_and_guide_book_load", SexmodGameTests::dataAndBook);
        TESTS.put("full_meter_jump_finishes_the_scene", SexmodGameTests::finishByJump);
        TESTS.put("bedded_scene_needs_a_bed", SexmodGameTests::bedRefusal);
        TESTS.put("bedded_scene_walks_to_the_bed", SexmodGameTests::bedWalk);
        TESTS.put("bee_asks_before_a_scene", SexmodGameTests::beeAsks);
        TESTS.put("bee_advance_can_be_declined", SexmodGameTests::beeDeclined);
        TESTS.put("slime_pregnancy_birth_and_growth", SexmodGameTests::slimeLifecycle);
        TESTS.put("slime_hops", SexmodGameTests::slimeHops);
        TESTS.put("luna_goes_fishing", SexmodGameTests::lunaFishes);
        TESTS.put("menus_match_the_scope", SexmodGameTests::menus);
        TESTS.put("bee_flies_follows_and_keeps_chest", SexmodGameTests::bee);
        TESTS.put("player_form_proxy_follows_and_reverts", SexmodGameTests::formFollows);
        TESTS.put("player_form_scene_request_flow", SexmodGameTests::formRequest);
        TESTS.put("player_form_request_can_be_declined", SexmodGameTests::formDecline);
        TESTS.put("galath_wild_fight_knockout_and_surrender", SexmodGameTests::galathFightAndSurrender);
        TESTS.put("galath_energy_ball_reflects_into_knockout", SexmodGameTests::galathBallReflect);
        TESTS.put("galath_guards_rise_and_vanish", SexmodGameTests::galathGuards);
        TESTS.put("galath_coin_summons_and_recalls", SexmodGameTests::galathCoin);
        TESTS.put("galath_master_scenes_and_flight_ride", SexmodGameTests::galathMasterAndRide);
        TESTS.put("galath_obeys_only_her_master", SexmodGameTests::galathAuthority);
        TESTS.put("galath_fights_for_her_master", SexmodGameTests::galathFightsForMaster);
        TESTS.put("galath_leaves_when_master_is_gone", SexmodGameTests::galathMasterGone);
        TESTS.put("galath_morning_prompt_and_decline", SexmodGameTests::galathMorning);
        TESTS.put("galath_replaces_some_natural_spawns", SexmodGameTests::galathSpawns);
        TESTS.put("galath_knockout_survives_save", SexmodGameTests::galathSave);
        TESTS.put("wand_codes_roundtrip_and_reject_junk", SexmodGameTests::wandCodes);
        TESTS.put("inert_fire_never_spreads_and_burns_out", SexmodGameTests::inertFire);
        TESTS.put("bee_taming_roll_after_a_scene", SexmodGameTests::beeTaming);
        TESTS.put("companion_action_clips", SexmodGameTests::companionClips);
        TESTS.put("go_home_throws_a_pearl_first", SexmodGameTests::goHomePearl);
        TESTS.put("transformed_player_edits_own_wardrobe", SexmodGameTests::ownWardrobe);
        TESTS.put("galath_stands_up_if_nobody_takes_her_surrender", SexmodGameTests::galathStandsUp);
        TESTS.put("kobold_menu_price_and_payment_scene", SexmodGameTests::koboldPrice);
        TESTS.put("kobold_mating_press_lays_an_egg_and_it_hatches", SexmodGameTests::koboldEgg);
        TESTS.put("tribe_egg_claim_and_beds_gate", SexmodGameTests::tribeClaim);
        TESTS.put("tribe_fells_a_tree_and_stores_the_loot", SexmodGameTests::tribeFells);
        TESTS.put("tribe_rests_at_night_and_leader_fights", SexmodGameTests::tribeRestAndFight);
        TESTS.put("ellie_sits_on_a_bed_when_nobody_has_her_and_gets_up_for_a_master", SexmodGameTests::ellieSits);
        GoblinGameTests.add(TESTS);
        GalathGameTests.add(TESTS);
        ModelGameTests.add(TESTS);
        ReskinGameTests.add(TESTS);
        WearGameTests.add(TESTS);
        EllieGameTests.add(TESTS);
    }

    private SexmodGameTests() {}

    @SubscribeEvent
    public static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, helper -> TESTS.forEach((name, test) -> helper.register(Main.id(name), test)));
    }

    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition> environment = event.registerEnvironment(Main.id("default"), new TestEnvironmentDefinition.AllOf());
        for (String name : TESTS.keySet()) {
            event.registerTest(Main.id(name), new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, Main.id(name)),
                    new TestData<>(environment, ARENA, 1500, 0, true)));
        }
    }

    // ---------------------------------------------------------------------------------------------

    private static GirlEntity spawn(GameTestHelper h, GirlType type, int x, int z) {
        return h.spawn(Main.GIRLS.get(type).get(), new BlockPos(x, 1, z));
    }

    /** A survival-mode player (the vanilla mock player is always creative, which skips payment). */
    private static ServerPlayer survivalPlayer(GameTestHelper h, GirlEntity near) {
        ServerPlayer player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "tester"));
        player.getInventory().clearContent();
        player.removeAllEffects();
        player.setPos(near.getX() + 1.0, near.getY(), near.getZ());
        return player;
    }

    /** A player that the level knows about (so owner lookups by UUID work). */
    private static ServerPlayer levelPlayer(GameTestHelper h, GirlEntity near) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setPos(near.getX() + 1.0, near.getY(), near.getZ());
        return player;
    }

    private static int clipTicks(GirlType type, String clip) {
        var info = com.trolmastercard.sexmod.AnimationIndex.get(type).clip(clip);
        return info == null ? -1 : Math.round(info.seconds() * 20.0F);
    }

    private static void soloScene(GameTestHelper h) {
        GirlEntity girl = spawn(h, GirlType.JENNY, 8, 8);
        ServerPlayer player = survivalPlayer(h, girl);
        h.assertTrue(clipTicks(GirlType.JENNY, "wave") > 0, "the wave clip must exist in the converted animations");
        girl.performAction(player, "wave");
        h.assertTrue(girl.inScene(), "choosing 'wave' should start a scene");
        h.succeedWhen(() -> h.assertTrue(!girl.inScene(), "the wave scene should end by itself"));
    }

    private static void partnerPayment(GameTestHelper h) {
        GirlEntity girl = spawn(h, GirlType.JENNY, 8, 8);
        ServerPlayer player = survivalPlayer(h, girl);
        player.getInventory().add(new ItemStack(Items.EMERALD, 2));
        girl.performAction(player, "blowjob");
        h.assertTrue(!girl.inScene() && player.getInventory().countItem(Items.EMERALD) == 2, "2 emeralds are not enough for the 3 emerald price");
        player.getInventory().add(new ItemStack(Items.EMERALD, 1));
        girl.performAction(player, "blowjob");
        h.assertTrue(girl.inScene(), "3 emeralds should start the scene");
        h.assertTrue(player.getInventory().countItem(Items.EMERALD) == 0, "the 3 emerald price should be taken");
        h.succeed();
    }

    private static void partnerScene(GameTestHelper h) {
        GirlEntity girl = spawn(h, GirlType.JENNY, 8, 8);
        ServerPlayer player = levelPlayer(h, girl);
        girl.performAction(player, "blowjob");
        h.assertTrue(girl.isVehicle(), "the partner should be riding the character");
        h.succeedWhen(() -> {
            girl.advanceByPlayer(player);
            h.assertTrue(!girl.inScene() && !girl.isVehicle(), "scene should run to its end and release the partner");
        });
    }

    private static void hornyFree(GameTestHelper h) {
        GirlEntity girl = spawn(h, GirlType.JENNY, 8, 8);
        ServerPlayer player = survivalPlayer(h, girl);
        h.assertTrue(player.getInventory().countItem(Items.EMERALD) == 0, "player starts without payment");
        girl.performAction(player, "blowjob");
        h.assertTrue(!girl.inScene(), "without payment or potion the scene must be refused");
        player.addEffect(new MobEffectInstance(ModEffects.HORNY, 200));
        girl.performAction(player, "blowjob");
        h.assertTrue(girl.inScene(), "with the horny effect the scene is free");
        h.succeed();
    }

    private static void companionFollows(GameTestHelper h) {
        GirlEntity girl = spawn(h, GirlType.JENNY, 2, 2);
        ServerPlayer player = levelPlayer(h, girl);
        girl.performAction(player, "follow");
        h.assertTrue(girl.hasOwner(), "'follow' should bind the player as owner");
        Vec3 far = h.absoluteVec(new Vec3(13.5, 1.0, 13.5));
        player.setPos(far.x, far.y, far.z);
        h.succeedWhen(() -> h.assertTrue(girl.distanceTo(player) < 6.0F, "the companion should walk to her owner"));
    }

    private static void companionFights(GameTestHelper h) {
        GirlEntity girl = spawn(h, GirlType.JENNY, 3, 8);
        ServerPlayer player = levelPlayer(h, girl);
        girl.setOwner(player.getUUID());
        Monster spider = h.spawnWithNoFreeWill(EntityType.SPIDER, new BlockPos(9, 1, 8));
        float full = spider.getMaxHealth();
        h.succeedWhen(() -> h.assertTrue(!spider.isAlive() || spider.getHealth() < full, "the companion should attack hostile mobs near her owner"));
    }

    private static void downedRevives(GameTestHelper h) {
        GirlEntity girl = spawn(h, GirlType.ELLIE, 8, 8);
        ServerPlayer player = levelPlayer(h, girl);
        girl.setOwner(player.getUUID());
        girl.hurtServer(h.getLevel(), h.getLevel().damageSources().generic(), 1000.0F);
        h.assertTrue(girl.isAlive() && girl.isDowned() && girl.getHealth() == 1.0F, "a bound girl goes down instead of dying");
        girl.heal(1000.0F);
        h.succeedWhen(() -> h.assertTrue(!girl.isDowned(), "healing to full should get her up again"));
    }

    private static void equipment(GameTestHelper h) {
        GirlEntity girl = spawn(h, GirlType.BIA, 8, 8);
        girl.inventory().setItem(GirlInventory.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        h.assertTrue(girl.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE), "chestplate slot should be worn");
        h.assertTrue(girl.getMainHandItem().is(Items.IRON_SWORD), "default weapon is an iron sword");
        h.assertTrue(!girl.inventory().accepts(GirlInventory.HEAD, new ItemStack(Items.DIAMOND_SWORD)), "a sword is not a helmet");
        h.assertTrue(girl.inventory().accepts(GirlInventory.HEAD, new ItemStack(Items.IRON_HELMET)), "a helmet fits the head slot");
        h.assertTrue(girl.inventory().accepts(GirlInventory.BOW, new ItemStack(Items.BOW)), "a bow fits the bow slot");
        h.assertTrue(!girl.inventory().accepts(GirlInventory.BOW, new ItemStack(Items.STICK)), "a stick is not a bow");
        h.succeedWhen(() -> h.assertTrue(girl.getArmorValue() >= 6, "iron chestplate should give armour, got " + girl.getArmorValue()));
    }

    private static void persistence(GameTestHelper h) {
        GirlEntity girl = spawn(h, GirlType.LUNA, 8, 8);
        ServerPlayer player = levelPlayer(h, girl);
        girl.setOwner(player.getUUID());
        girl.performAction(player, "sethome");
        girl.inventory().setItem(GirlInventory.FEET, new ItemStack(Items.IRON_BOOTS));
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, h.getLevel().registryAccess());
        girl.saveWithoutId(out);
        GirlEntity copy = Main.GIRLS.get(GirlType.LUNA).get().create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.LOAD);
        copy.load(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), out.buildResult()));
        h.assertTrue(player.getUUID().equals(copy.getOwnerId()), "owner should survive saving");
        h.assertTrue(copy.home() != null && copy.home().equals(girl.home()), "home should survive saving");
        h.assertTrue(copy.inventory().getItem(GirlInventory.FEET).is(Items.IRON_BOOTS), "equipment should survive saving");
        h.assertTrue(copy.getItemBySlot(EquipmentSlot.FEET).is(Items.IRON_BOOTS), "loaded equipment should be worn");
        h.succeed();
    }

    private static void houses(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(8, 1, 8));
        var source = level.getServer().createCommandSourceStack().withLevel(level).withPosition(Vec3.atCenterOf(at));
        level.getServer().getCommands().performPrefixedCommand(source, "place structure sexmod:jenny_house " + at.getX() + " " + at.getY() + " " + at.getZ());
        AABB area = new AABB(at).inflate(20.0);
        long beds = BlockPos.betweenClosedStream(BlockPos.containing(area.minX, area.minY, area.minZ), BlockPos.containing(area.maxX, area.maxY, area.maxZ))
                .filter(pos -> level.getBlockState(pos).is(net.minecraft.tags.BlockTags.BEDS)).count();
        h.assertTrue(beds >= 1, "the house should contain a bed (legacy blocks must have been upgraded), found " + beds);
        boolean girl = !level.getEntitiesOfClass(GirlEntity.class, area, g -> g.girlType() == GirlType.JENNY).isEmpty();
        h.assertTrue(girl, "the template's embedded Jenny entity should be loaded");
        h.succeed();
    }

    private static void wardrobe(GameTestHelper h) {
        GirlEntity girl = spawn(h, GirlType.JENNY, 8, 8);
        ServerPlayer player = survivalPlayer(h, girl);
        girl.applyWardrobe(player, "hairFront,cloth");
        h.assertTrue(girl.hiddenBones().isEmpty(), "without the wand nothing changes");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Main.GIRL_WAND.get()));
        girl.applyWardrobe(player, "hairFront,cloth,bad name!");
        h.assertTrue(girl.hiddenBones().equals("hairFront,cloth,badname"), "with the wand the list is applied and sanitised, got " + girl.hiddenBones());
        girl.applyWardrobe(player, "");
        h.assertTrue(girl.hiddenBones().isEmpty(), "an empty list shows everything again");
        h.succeed();
    }

    private static void templateBlocks(GameTestHelper h) {
        var level = h.getLevel();
        var counts = new java.util.TreeMap<String, Integer>();
        for (String name : new String[] {"jenny", "ellie", "bia", "luna"}) {
            var template = level.getStructureManager().getOrCreate(Main.id(name));
            h.assertTrue(template.getSize().getX() > 1, name + " template should load");
            var source = level.getServer().createCommandSourceStack().withLevel(level);
            BlockPos at = h.absolutePos(new BlockPos(0, 6, 60 * (java.util.Arrays.asList("jenny", "ellie", "bia", "luna").indexOf(name) + 1)));
            for (int cx = at.getX() >> 4; cx <= (at.getX() + template.getSize().getX()) >> 4; cx++) {
                for (int cz = at.getZ() >> 4; cz <= (at.getZ() + template.getSize().getZ()) >> 4; cz++) level.getChunk(cx, cz);
            }
            level.getServer().getCommands().performPrefixedCommand(source, "place template sexmod:" + name + " " + at.getX() + " " + at.getY() + " " + at.getZ());
            var size = template.getSize();
            BlockPos.betweenClosedStream(at, at.offset(size.getX(), size.getY(), size.getZ())).forEach(pos -> {
                String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
                counts.merge(name + ":" + id, 1, Integer::sum);
            });
        }
        counts.forEach((k, v) -> System.out.println("[templates] " + k + " = " + v));
        for (String key : counts.keySet()) {
            h.assertTrue(!key.endsWith(":minecraft:barrier") && !key.endsWith(":minecraft:structure_void") && !key.endsWith(":minecraft:light") && !key.endsWith(":minecraft:jigsaw"), "unexpected block " + key);
        }
        h.succeed();
    }

    private static void dataAndBook(GameTestHelper h) {
        var tables = h.getLevel().getServer().reloadableRegistries();
        for (String id : new String[] {"entities/jenny", "entities/ellie", "entities/bia", "entities/slime", "chests/allies_lamp"}) {
            var table = tables.getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Main.id(id)));
            h.assertTrue(table != net.minecraft.world.level.storage.loot.LootTable.EMPTY, "loot table sexmod:" + id + " must load");
        }
        var content = com.trolmastercard.sexmod.GuideBook.create().get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
        h.assertTrue(content != null && content.pages().size() >= 6, "the guide book should have its pages");
        h.assertTrue(h.getLevel().getServer().registryAccess().lookupOrThrow(Registries.STRUCTURE).get(ResourceKey.create(Registries.STRUCTURE, Main.id("luna_house"))).isPresent(), "luna house structure data must load");
        h.succeed();
    }

    private static void finishByJump(GameTestHelper h) {
        GirlEntity girl = spawn(h, GirlType.JENNY, 8, 8);
        ServerPlayer player = levelPlayer(h, girl);
        girl.performAction(player, "boobjob");
        h.assertTrue(girl.isVehicle(), "partner scene started");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(!girl.getAnimation().equals("strip") && girl.inScene(), "wait for the undressing to be over"))
                .thenExecute(() -> {
                    girl.finishByPlayer(player);
                    h.assertTrue(girl.getAnimation().equals("paizuri_cum"), "jumping with a full meter goes to the cum stage, got " + girl.getAnimation());
                })
                .thenWaitUntil(() -> h.assertTrue(!girl.inScene() && !girl.isVehicle(), "and the scene ends after it"))
                .thenSucceed();
    }

    private static void bedRefusal(GameTestHelper h) {
        GirlEntity jenny = spawn(h, GirlType.JENNY, 8, 8);
        ServerPlayer player = survivalPlayer(h, jenny);
        player.getInventory().add(new ItemStack(Items.DIAMOND, 2));
        jenny.performAction(player, "doggy");
        h.assertTrue(!jenny.inScene() && !jenny.hasPendingBed(), "without a bed there is no scene");
        h.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 2, "and nothing is charged");
        h.succeed();
    }

    private static void bedWalk(GameTestHelper h) {
        // A bed 6 blocks away: foot at (12,1,8), head at (13,1,8).
        var foot = net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState()
                .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT)
                .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.EAST);
        h.setBlock(new BlockPos(12, 1, 8), foot);
        h.setBlock(new BlockPos(13, 1, 8), foot.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        GirlEntity jenny = spawn(h, GirlType.JENNY, 6, 8);
        ServerPlayer player = levelPlayer(h, jenny);
        jenny.performAction(player, "doggy");
        h.assertTrue(jenny.hasPendingBed() && !jenny.inScene(), "she walks to the bed first");
        h.succeedWhen(() -> {
            h.assertTrue(jenny.inScene() && jenny.isVehicle(), "then the scene starts with the partner on her");
            h.assertTrue(jenny.getAnimation().equals("doggygoonbed"), "starting with the climb onto the bed, got " + jenny.getAnimation());
            var bed = h.absolutePos(new BlockPos(12, 1, 8));
            h.assertTrue(jenny.position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(bed)) < 2.2, "standing beside the bed");
        });
    }

    private static void beeAsks(GameTestHelper h) {
        GirlEntity bee = spawn(h, GirlType.BEE, 8, 8);
        ServerPlayer player = levelPlayer(h, bee);
        bee.hornyTimer = 5000;
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(com.trolmastercard.sexmod.NpcRequests.hasPending(player), "the bee should ask the player nearby"))
                .thenExecute(() -> {
                    h.assertTrue(!bee.inScene(), "she must not start anything before the answer");
                    h.assertTrue(com.trolmastercard.sexmod.NpcRequests.accept(player), "accepting starts the scene");
                    h.assertTrue(bee.inScene() && bee.isVehicle(), "the partner is in the scene");
                })
                .thenWaitUntil(() -> {
                    bee.advanceByPlayer(player);
                    h.assertTrue(!bee.inScene() && !bee.isVehicle(), "the scene runs to its end");
                })
                .thenSucceed();
    }

    private static void beeDeclined(GameTestHelper h) {
        GirlEntity bee = spawn(h, GirlType.BEE, 8, 8);
        ServerPlayer player = levelPlayer(h, bee);
        bee.hornyTimer = 5000;
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(com.trolmastercard.sexmod.NpcRequests.hasPending(player), "she asks"))
                .thenExecute(() -> {
                    h.assertTrue(com.trolmastercard.sexmod.NpcRequests.decline(player), "the player declines");
                    h.assertTrue(bee.askCooldown > 1200 && bee.hornyTimer == 0, "she backs off for a good while");
                    h.assertTrue(!com.trolmastercard.sexmod.NpcRequests.accept(player) && !bee.inScene(), "a declined request is gone");
                })
                .thenSucceed();
    }

    private static void slimeLifecycle(GameTestHelper h) {
        GirlEntity slime = spawn(h, GirlType.SLIME, 8, 8);
        ServerPlayer player = levelPlayer(h, slime);
        slime.addEffect(new MobEffectInstance(ModEffects.HORNY, 200));
        h.assertTrue(slime.isPregnant() && !slime.isDressed() && !slime.hasEffect(ModEffects.HORNY), "the horny potion starts the slime girl's pregnancy");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(com.trolmastercard.sexmod.NpcRequests.hasPending(player), "a pregnant slime girl asks a player nearby"))
                .thenExecute(() -> h.assertTrue(com.trolmastercard.sexmod.NpcRequests.accept(player) && slime.inScene(), "accepting starts the scene"))
                .thenWaitUntil(() -> {
                    slime.advanceByPlayer(player);
                    h.assertTrue(!slime.inScene() && !slime.isVehicle(), "scene over");
                })
                .thenExecute(() -> {
                    h.assertTrue(slime.birthTimer > 0, "after the scene the birth countdown runs");
                    slime.birthTimer = 3;
                })
                .thenWaitUntil(() -> h.assertTrue(!h.getLevel().getEntitiesOfClass(com.trolmastercard.sexmod.WildSlime.class, slime.getBoundingBox().inflate(6.0)).isEmpty(), "a friendly slime is born"))
                .thenExecute(() -> {
                    var baby = h.getLevel().getEntitiesOfClass(com.trolmastercard.sexmod.WildSlime.class, slime.getBoundingBox().inflate(6.0)).get(0);
                    baby.setAge(com.trolmastercard.sexmod.WildSlime.MATURITY_TICKS - 3);
                })
                .thenWaitUntil(() -> {
                    var grownUp = h.getLevel().getEntitiesOfClass(GirlEntity.class, slime.getBoundingBox().inflate(8.0), g -> g.girlType() == GirlType.SLIME && g != slime);
                    h.assertTrue(!grownUp.isEmpty(), "the offspring grows into a new slime girl");
                })
                .thenSucceed();
    }

    private static void slimeHops(GameTestHelper h) {
        GirlEntity slime = spawn(h, GirlType.SLIME, 8, 8);
        Vec3 start = slime.position();
        h.succeedWhen(() -> h.assertTrue(slime.position().distanceTo(start) > 0.8, "the slime girl should hop away from where she started"));
    }

    private static void lunaFishes(GameTestHelper h) {
        h.setBlock(10, 0, 8, net.minecraft.world.level.block.Blocks.WATER);
        GirlEntity luna = spawn(h, GirlType.LUNA, 8, 8);
        luna.fishingIdle = 5000;
        h.succeedWhen(() -> h.assertTrue(luna.inScene() && luna.getAnimation().contains("fishing"), "Luna should walk to the water and cast"));
    }

    private static void menus(GameTestHelper h) {
        var galath = com.trolmastercard.sexmod.GirlActions.forType(GirlType.GALATH).stream().map(a -> a.id())
                .filter(id -> !com.trolmastercard.sexmod.GirlActions.HIDDEN.contains(id) && !id.equals("threesome")).toList();
        h.assertTrue(galath.equals(java.util.List.of("cowgirl", "anal", "bed", "ride")), "Galath's menu is cowgirl, anal, bed and ride, got " + galath);
        var cowgirl = com.trolmastercard.sexmod.GirlActions.find(GirlType.GALATH, "cowgirl");
        h.assertTrue(cowgirl != null && cowgirl.stages().equals(java.util.List.of("cowgirl_intro", "cowgirl0", "cowgirl1", "cowgirl2", "cowgirl_cum")), "her cowgirl chain uses the restored clips");
        var galathClips = com.trolmastercard.sexmod.AnimationIndex.get(GirlType.GALATH);
        h.assertTrue(galathClips.has("rape_prepare") && galathClips.has("rape_charge") && galathClips.has("cowgirl_intro"), "her wild attack clips and the neutral cowgirl aliases are there");
        var bia = com.trolmastercard.sexmod.GirlActions.forType(GirlType.BIA).stream().map(a -> a.id()).toList();
        h.assertTrue(bia.contains("talk") && bia.contains("anal"), "Bia can talk, got " + bia);
        for (GirlType type : GirlType.values()) {
            if (type == GirlType.GOBLIN || type == GirlType.MANGLELIE) continue; // their scenes come with their own tests
            h.assertTrue(!com.trolmastercard.sexmod.GirlActions.forType(type).isEmpty(), type + " should have scenes");
        }
        h.succeed();
    }

    private static void bee(GameTestHelper h) {
        GirlEntity bee = spawn(h, GirlType.BEE, 2, 2);
        h.assertTrue(bee.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.FlyingPathNavigation, "the bee uses flying navigation");
        ServerPlayer player = levelPlayer(h, bee);
        bee.performAction(player, "follow");
        h.assertTrue(!bee.hasOwner(), "a bee that has not taken to anyone cannot be asked to follow");
        bee.setTamed(true);
        bee.performAction(player, "follow");
        h.assertTrue(bee.hasOwner(), "a tamed bee can be asked to follow");
        bee.storage().setItem(0, new ItemStack(Items.DIAMOND, 5));
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, h.getLevel().registryAccess());
        bee.saveWithoutId(out);
        GirlEntity copy = Main.GIRLS.get(GirlType.BEE).get().create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.LOAD);
        copy.load(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), out.buildResult()));
        h.assertTrue(copy.storage().getItem(0).is(Items.DIAMOND) && copy.storage().getItem(0).getCount() == 5, "the bee's chest survives saving");
        Vec3 far = h.absoluteVec(new Vec3(13.5, 3.0, 13.5));
        player.setPos(far.x, far.y, far.z);
        h.succeedWhen(() -> h.assertTrue(bee.distanceTo(player) < 7.0F, "the bee should fly to her owner"));
    }

    private static void formFollows(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        Vec3 start = h.absoluteVec(new Vec3(8.5, 1.0, 8.5));
        owner.setPos(start.x, start.y, start.z);
        PlayerForms.transform(owner, GirlType.JENNY);
        GirlEntity proxy = PlayerForms.proxyOf(owner);
        h.assertTrue(proxy != null && proxy.isPlayerForm() && owner.isInvisible(), "transforming hides the player and spawns the proxy");
        h.assertTrue(PlayerForms.formOf(owner) == GirlType.JENNY, "the form should be remembered");
        Vec3 moved = h.absoluteVec(new Vec3(12.5, 1.0, 12.5));
        owner.setPos(moved.x, moved.y, moved.z);
        PlayerForms.tickPlayer(owner);
        h.assertTrue(proxy.distanceTo(owner) < 0.5F, "the proxy follows its owner");
        PlayerForms.revert(owner);
        h.assertTrue(PlayerForms.proxyOf(owner) == null && !owner.isInvisible() && !PlayerForms.isTransformed(owner), "reverting removes the proxy");
        h.succeed();
    }

    private static void formRequest(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        ServerPlayer visitor = h.makeMockServerPlayerInLevel();
        Vec3 spot = h.absoluteVec(new Vec3(8.5, 1.0, 8.5));
        owner.setPos(spot.x, spot.y, spot.z);
        visitor.setPos(spot.x + 1.5, spot.y, spot.z);
        PlayerForms.transform(owner, GirlType.ELLIE);
        GirlEntity proxy = PlayerForms.proxyOf(owner);
        proxy.performAction(visitor, "missionary");
        h.assertTrue(!proxy.inScene(), "the scene must wait for the owner's answer");
        h.assertTrue(PlayerForms.accept(owner), "the owner accepts the open request");
        h.assertTrue(proxy.inScene() && proxy.hasPassenger(visitor), "after accepting the visitor is the partner of the scene");
        h.succeedWhen(() -> {
            PlayerForms.tickPlayer(owner);
            proxy.advanceByPlayer(visitor);
            h.assertTrue(!proxy.inScene() && !proxy.isVehicle(), "the scene runs to its end");
        });
    }

    private static void formDecline(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        ServerPlayer visitor = h.makeMockServerPlayerInLevel();
        Vec3 spot = h.absoluteVec(new Vec3(8.5, 1.0, 8.5));
        owner.setPos(spot.x, spot.y, spot.z);
        visitor.setPos(spot.x + 1.5, spot.y, spot.z);
        PlayerForms.transform(owner, GirlType.BIA);
        GirlEntity proxy = PlayerForms.proxyOf(owner);
        proxy.performAction(visitor, "headpat");
        h.assertTrue(PlayerForms.decline(owner), "declining an open request works");
        h.assertTrue(!PlayerForms.accept(owner) && !proxy.inScene(), "a declined request cannot be accepted afterwards");
        PlayerForms.revert(owner);
        h.succeed();
    }

    private static void allieFlow(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        Vec3 spot = h.absoluteVec(new Vec3(8.5, 1.0, 8.5));
        player.setPos(spot.x, spot.y, spot.z);
        ItemStack lamp = new ItemStack(Main.ALLIES_LAMP.get());
        ((AlliesLampItem)lamp.getItem()).finishUsingItem(lamp, h.getLevel(), player);
        h.assertTrue(AlliesLampItem.uses(lamp) == 1, "rubbing the lamp counts one use");
        AABB box = new AABB(player.blockPosition()).inflate(8.0);
        GirlEntity allie = h.getLevel().getEntitiesOfClass(GirlEntity.class, box, g -> g.girlType() == GirlType.ALLIE).stream().findFirst().orElse(null);
        h.assertTrue(allie != null, "Allie should appear");
        h.assertTrue(allie.summonStage() == 1, "the summon intro starts first");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(allie.summonStage() == 2, "after her intro Allie waits for a wish"))
                .thenExecute(() -> allie.performAction(player, "rich"))
                .thenWaitUntil(() -> h.assertTrue(allie.isRemoved(), "Allie vanishes after granting the wish"))
                .thenExecute(() -> {
                    int found = h.getLevel().getEntitiesOfClass(ItemEntity.class, box.inflate(4.0)).size();
                    h.assertTrue(found >= 3, "the 'make me rich' wish drops diamond, emerald and gold, found " + found);
                })
                .thenSucceed();
    }

    // --- Galath ----------------------------------------------------------------------------------

    /** A survival-mode player the level knows about; invulnerable so a fight cannot end the test. */
    private static ServerPlayer survivalLevelPlayer(GameTestHelper h, GirlEntity near) {
        ServerPlayer player = levelPlayer(h, near);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.setInvulnerable(true);
        return player;
    }

    private static com.trolmastercard.sexmod.registry.ModComponents.GalathSoul soulOf(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(Main.GALATH_COIN.get())) return com.trolmastercard.sexmod.item.GalathCoinItem.soul(stack);
        }
        return null;
    }

    private static GirlEntity tamedGalath(GameTestHelper h, ServerPlayer owner, int x, int z) {
        GirlEntity galath = spawn(h, GirlType.GALATH, x, z);
        galath.setOwner(owner.getUUID());
        return galath;
    }

    private static void galathFightAndSurrender(GameTestHelper h) {
        GirlEntity galath = spawn(h, GirlType.GALATH, 8, 8);
        ServerPlayer player = survivalLevelPlayer(h, galath);
        var level = h.getLevel();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(galath.galathBrain().state() != com.trolmastercard.sexmod.galath.GalathBrain.State.IDLE
                        && galath.galathBrain().bossBarVisible(), "a wild Galath engages a survival player in range and shows her boss bar"))
                .thenExecute(() -> {
                    float before = galath.getHealth();
                    galath.hurtServer(level, level.damageSources().playerAttack(player), 10.0F);
                    h.assertTrue(galath.getHealth() < before, "players can hurt a wild Galath");
                    galath.hurtServer(level, level.damageSources().playerAttack(player), 1000.0F);
                    h.assertTrue(!galath.isRemoved() && galath.isParalyzed() && galath.getHealth() == 1.0F, "running out of health knocks her out instead of killing her");
                    h.assertTrue(!galath.hurtServer(level, level.damageSources().playerAttack(player), 5.0F), "she cannot be hurt while knocked out");
                    h.assertTrue(!galath.galathBrain().bossBarVisible(), "the boss bar goes away once she yields");
                })
                .thenWaitUntil(() -> h.assertTrue(galath.galathBrain().canSurrender(), "she lands and waits on the ground"))
                .thenExecute(() -> {
                    galath.galathBrain().surrender(player);
                    h.assertTrue(galath.inScene() && !galath.hasOwner() && galath.getAnimation().equals("corrupt_intro") && player.getVehicle() == galath,
                            "he takes her surrender in the corrupt scene, got " + galath.getAnimation());
                })
                .thenWaitUntil(() -> {
                    galath.advanceByPlayer(player);
                    h.assertTrue(galath.hasOwner() && !galath.isParalyzed() && !galath.inScene(), "after the scene (and its coin) she is his, was " + galath.getAnimation());
                })
                .thenExecute(() -> {
                    h.assertTrue(player.getUUID().equals(galath.getOwnerId()), "the victor is her master");
                    var soul = soulOf(player);
                    h.assertTrue(soul != null && soul.owner().equals(player.getUUID()), "he is handed a coin bound to his soul");
                    h.assertTrue(galath.getHealth() == galath.getMaxHealth(), "she is restored");
                })
                .thenSucceed();
    }

    private static void galathBallReflect(GameTestHelper h) {
        GirlEntity galath = spawn(h, GirlType.GALATH, 8, 8);
        ServerPlayer player = survivalLevelPlayer(h, galath);
        player.setPos(galath.getX() + 6.0, galath.getY(), galath.getZ());
        var level = h.getLevel();
        var ball = Main.ENERGY_BALL.get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        ball.setPos(galath.getX() + 3.0, galath.getY() + 1.0, galath.getZ());
        ball.launch(galath, new Vec3(0.4, 0.0, 0.0));
        level.addFreshEntity(ball);
        h.assertTrue(!galath.isParalyzed(), "her own ball does not hurt her unless it is sent back");
        h.assertTrue(ball.hurtServer(level, level.damageSources().playerAttack(player), 1.0F), "a player's hit turns the ball around");
        h.succeedWhen(() -> {
            h.assertTrue(galath.isParalyzed(), "the returned ball knocks Galath out");
            h.assertTrue(ball.isRemoved(), "the ball is spent");
        });
    }

    private static void galathGuards(GameTestHelper h) {
        GirlEntity galath = spawn(h, GirlType.GALATH, 8, 8);
        ServerPlayer player = survivalLevelPlayer(h, galath);
        var brain = galath.galathBrain();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(brain.state() != com.trolmastercard.sexmod.galath.GalathBrain.State.IDLE, "she has a target"))
                .thenExecute(() -> {
                    Vec3 near = player.position();
                    h.assertTrue(brain.spawnGuardNear(near) && brain.spawnGuardNear(near.add(1.0, 0.0, 0.0)), "an energy ball that lands near the target raises guards");
                    h.assertTrue(!brain.spawnGuardNear(near.add(2.0, 0.0, 0.0)), "at most two guards stand at once");
                    int skeletons = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.skeleton.WitherSkeleton.class, new AABB(h.absolutePos(new BlockPos(0, 0, 0))).inflate(64.0)).size();
                    h.assertTrue(skeletons == 2 && brain.guardCount() == 2, "two wither skeleton guards stand, got " + skeletons);
                    galath.hurtServer(h.getLevel(), h.getLevel().damageSources().playerAttack(player), 1000.0F);
                    h.assertTrue(brain.guardCount() == 0, "the guards are dismissed when she is knocked out");
                })
                .thenWaitUntil(() -> h.assertTrue(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.skeleton.WitherSkeleton.class,
                        new AABB(h.absolutePos(new BlockPos(0, 0, 0))).inflate(64.0)).isEmpty(), "no guard is left standing"))
                .thenSucceed();
    }

    private static void galathCoin(GameTestHelper h) {
        ServerPlayer player = levelPlayer(h, spawn(h, GirlType.JENNY, 2, 2));
        ItemStack coin = new ItemStack(Main.GALATH_COIN.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, coin);
        var item = (com.trolmastercard.sexmod.item.GalathCoinItem) coin.getItem();
        h.assertTrue(item.use(h.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND) == net.minecraft.world.InteractionResult.FAIL, "an unbound coin does nothing");
        com.trolmastercard.sexmod.item.GalathCoinItem.bind(coin, player.getUUID(), 60.0F);
        item.finishUsingItem(coin, h.getLevel(), player);
        GirlEntity galath = com.trolmastercard.sexmod.item.GalathCoinItem.summoned(h.getLevel(), player.getUUID());
        h.assertTrue(galath != null && galath.girlType() == GirlType.GALATH, "using the coin calls her");
        h.assertTrue(player.getUUID().equals(galath.getOwnerId()) && galath.inScene(), "she arrives as his, playing her summon clip");
        h.assertTrue(galath.getHealth() == 60.0F, "she comes back with the health she left with");
        h.assertTrue(item.use(h.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND) == net.minecraft.world.InteractionResult.FAIL, "the coin will not call a second one");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(!galath.inScene(), "the summon clip ends"))
                .thenExecute(() -> {
                    galath.setHealth(45.0F);
                    h.assertTrue(item.interactLivingEntity(coin, player, galath, net.minecraft.world.InteractionHand.MAIN_HAND) == net.minecraft.world.InteractionResult.SUCCESS, "using the coin on her sends her back");
                    h.assertTrue(galath.galathBrain().state() == com.trolmastercard.sexmod.galath.GalathBrain.State.DESUMMON, "she plays her de-summon clip");
                })
                .thenWaitUntil(() -> h.assertTrue(galath.isRemoved(), "she goes back into the coin"))
                .thenExecute(() -> {
                    var soul = com.trolmastercard.sexmod.item.GalathCoinItem.soul(coin);
                    h.assertTrue(soul != null && soul.health() >= 45.0F && soul.health() < 50.0F, "the coin keeps her health (she regenerates a little while leaving)");
                    h.assertTrue(com.trolmastercard.sexmod.item.GalathCoinItem.summoned(h.getLevel(), player.getUUID()) == null, "nobody is summoned any more");
                })
                .thenSucceed();
    }

    private static void galathMasterAndRide(GameTestHelper h) {
        ServerPlayer player = levelPlayer(h, spawn(h, GirlType.JENNY, 2, 2));
        player.setPos(h.absoluteVec(new Vec3(8.5, 1.0, 9.5)));
        GirlEntity galath = tamedGalath(h, player, 8, 8);
        galath.setPos(h.absoluteVec(new Vec3(8.5, 4.0, 8.5)));
        h.assertTrue(!galath.galathBrain().grounded(), "she hovers above the floor");
        galath.performAction(player, "cowgirl");
        h.assertTrue(galath.inScene() && galath.isVehicle() && galath.galathBrain().grounded(), "a ground scene lands her first and takes the partner");
        h.startSequence()
                .thenWaitUntil(() -> {
                    galath.advanceByPlayer(player);
                    h.assertTrue(!galath.inScene() && !galath.isVehicle(), "the cowgirl scene runs to its end and frees the partner");
                })
                .thenExecute(() -> {
                    galath.performAction(player, "ride");
                    h.assertTrue(galath.isFlightRide() && player.getVehicle() == galath, "ride puts him on her back");
                    h.assertTrue(galath.boostCharges() == 3, "he starts with three boost charges");
                    player.setYRot(0.0F);
                    player.setXRot(0.0F);
                    player.setLastClientInput(new net.minecraft.world.entity.player.Input(true, false, false, false, false, false, false));
                })
                .thenExecute(() -> {})
                .thenWaitUntil(() -> {
                    h.assertTrue(galath.position().distanceToSqr(h.absoluteVec(new Vec3(8.5, 3.0, 8.5))) > 25.0, "she carries him where he looks");
                    h.assertTrue(player.getVehicle() == galath, "he stays on her back");
                })
                .thenExecute(() -> {
                    player.setLastClientInput(new net.minecraft.world.entity.player.Input(true, false, false, false, true, false, false));
                })
                .thenWaitUntil(() -> h.assertTrue(galath.boostCharges() == 2 && galath.actionClip().equals("boost"), "jump spends a boost charge and plays the boost clip"))
                .thenExecute(() -> {
                    player.setLastClientInput(net.minecraft.world.entity.player.Input.EMPTY);
                    player.stopRiding();
                    h.assertTrue(!galath.isFlightRide() && galath.actionClip().isEmpty(), "dismounting ends the ride");
                })
                .thenSucceed();
    }

    private static void galathAuthority(GameTestHelper h) {
        ServerPlayer master = levelPlayer(h, spawn(h, GirlType.JENNY, 2, 2));
        ServerPlayer stranger = levelPlayer(h, spawn(h, GirlType.JENNY, 3, 3));
        GirlEntity tame = tamedGalath(h, master, 8, 8);
        tame.performAction(stranger, "cowgirl");
        h.assertTrue(!tame.inScene(), "a stranger cannot start her scenes");
        tame.performAction(stranger, GirlActions_FOLLOW());
        h.assertTrue(master.getUUID().equals(tame.getOwnerId()), "nobody else can take her");
        tame.performAction(master, "unfollow");
        h.assertTrue(master.getUUID().equals(tame.getOwnerId()), "she has no follow or unfollow, so her master cannot lose her that way either");
        GirlEntity wild = spawn(h, GirlType.GALATH, 12, 12);
        wild.performAction(stranger, GirlActions_FOLLOW());
        wild.performAction(stranger, "cowgirl");
        h.assertTrue(!wild.hasOwner() && !wild.inScene(), "a wild Galath cannot be taken or used from the menu");
        h.assertTrue(wild.interact(stranger, net.minecraft.world.InteractionHand.MAIN_HAND) != null && !wild.hasOwner(), "right-clicking a wild, standing Galath tames nothing");
        h.succeed();
    }

    private static String GirlActions_FOLLOW() {
        return com.trolmastercard.sexmod.GirlActions.FOLLOW;
    }

    private static void galathFightsForMaster(GameTestHelper h) {
        ServerPlayer master = levelPlayer(h, spawn(h, GirlType.JENNY, 2, 2));
        master.setPos(h.absoluteVec(new Vec3(8.5, 1.0, 10.5)));
        GirlEntity galath = tamedGalath(h, master, 8, 8);
        var zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(8, 1, 12));
        zombie.setNoAi(true);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); // no sun burning
        h.succeedWhen(() -> h.assertTrue(!zombie.isAlive() || zombie.getHealth() < zombie.getMaxHealth(), "a tamed Galath attacks hostile mobs near her master"));
        h.assertTrue(master.getHealth() > 0.0F && galath.hasOwner(), "she stays his");
    }

    private static void galathMasterGone(GameTestHelper h) {
        GirlEntity galath = spawn(h, GirlType.GALATH, 8, 8);
        galath.setOwner(java.util.UUID.randomUUID()); // a master that is not in this world
        h.succeedWhen(() -> h.assertTrue(galath.isRemoved(), "without her master around she goes back into her coin"));
    }

    private static void galathMorning(GameTestHelper h) {
        ServerPlayer player = levelPlayer(h, spawn(h, GirlType.JENNY, 2, 2));
        player.setPos(h.absoluteVec(new Vec3(8.5, 1.0, 8.5)));
        var level = h.getLevel();
        h.assertTrue(level.isBrightOutside() || true, "daylight is irrelevant to this check");
        // no coin: nothing happens
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent(player, false, false));
        h.assertTrue(com.trolmastercard.sexmod.item.GalathCoinItem.summoned(level, player.getUUID()) == null, "without her coin nobody waits at the bed");
        ItemStack coin = new ItemStack(Main.GALATH_COIN.get());
        com.trolmastercard.sexmod.item.GalathCoinItem.bind(coin, player.getUUID(), 100.0F);
        player.getInventory().add(coin);
        level.setDayTime(1000L);
        level.updateSkyBrightness();
        h.assertTrue(level.isBrightOutside(), "it is day for this test");
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent(player, false, false));
        GirlEntity galath = com.trolmastercard.sexmod.item.GalathCoinItem.summoned(level, player.getUUID());
        h.assertTrue(galath != null && !galath.inScene(), "with her coin she waits beside the bed and does nothing yet");
        h.assertTrue(com.trolmastercard.sexmod.NpcRequests.hasPending(player) && "bed".equals(com.trolmastercard.sexmod.NpcRequests.pendingAction(player)), "she asks first");
        h.assertTrue(com.trolmastercard.sexmod.NpcRequests.decline(player), "he says no");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(galath.isRemoved(), "declined, she goes back into her coin"))
                .thenExecute(() -> {
                    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent(player, false, false));
                    h.assertTrue(com.trolmastercard.sexmod.NpcRequests.accept(player), "this time he accepts");
                    GirlEntity again = com.trolmastercard.sexmod.item.GalathCoinItem.summoned(level, player.getUUID());
                    h.assertTrue(again != null && again.inScene() && again.isVehicle(), "the bed scene starts with him in it");
                })
                .thenSucceed();
    }

    private static void galathSpawns(GameTestHelper h) {
        // The nether is far from every other test's wild Galath, which would otherwise count as "one already nearby".
        var nether = h.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        h.assertTrue(nether != null, "the nether is loaded");
        nether.setChunkForced(0, 0, true);
        Vec3 where = new Vec3(8.5, 70.0, 8.5);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(nether.isPositionEntityTicking(BlockPos.containing(where)), "the nether chunk is ready"))
                .thenExecute(() -> {
                    int replaced = 0;
                    for (int attempt = 0; attempt < 800 && replaced == 0; attempt++) {
                        var mob = EntityType.WITHER_SKELETON.create(nether, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
                        var event = new net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent(mob, nether, where.x, where.y, where.z,
                                nether.getCurrentDifficultyAt(BlockPos.containing(where)), net.minecraft.world.entity.EntitySpawnReason.NATURAL, null, null);
                        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
                        if (event.isSpawnCancelled()) replaced++;
                    }
                    var wild = nether.getEntitiesOfClass(GirlEntity.class, new AABB(where, where).inflate(8.0), g -> g.girlType() == GirlType.GALATH && !g.hasOwner());
                    int again = 0;
                    for (int attempt = 0; attempt < 300; attempt++) {
                        var mob = EntityType.BLAZE.create(nether, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
                        var event = new net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent(mob, nether, where.x, where.y, where.z,
                                nether.getCurrentDifficultyAt(BlockPos.containing(where)), net.minecraft.world.entity.EntitySpawnReason.NATURAL, null, null);
                        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
                        if (event.isSpawnCancelled()) again++;
                    }
                    var spawnerMob = EntityType.WITHER_SKELETON.create(nether, net.minecraft.world.entity.EntitySpawnReason.SPAWNER);
                    var spawnerEvent = new net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent(spawnerMob, nether, where.x, where.y, where.z,
                            nether.getCurrentDifficultyAt(BlockPos.containing(where)), net.minecraft.world.entity.EntitySpawnReason.SPAWNER, null, null);
                    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(spawnerEvent);
                    int standing = wild.size();
                    wild.forEach(net.minecraft.world.entity.Entity::discard);
                    nether.setChunkForced(0, 0, false);
                    h.assertTrue(replaced == 1, "some natural wither skeleton spawns turn into a wild Galath");
                    h.assertTrue(standing == 1, "and she stands there");
                    h.assertTrue(again == 0, "never a second wild Galath right next to the first");
                    h.assertTrue(!spawnerEvent.isSpawnCancelled(), "spawner and spawn-egg mobs are left alone");
                })
                .thenSucceed();
    }

    private static void galathSave(GameTestHelper h) {
        GirlEntity galath = spawn(h, GirlType.GALATH, 8, 8);
        galath.galathBrain().knockOut(null);
        h.assertTrue(galath.isParalyzed(), "knocked out");
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, h.getLevel().registryAccess());
        galath.saveWithoutId(out);
        GirlEntity copy = Main.GIRLS.get(GirlType.GALATH).get().create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.LOAD);
        copy.load(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), out.buildResult()));
        h.assertTrue(copy.isParalyzed() && copy.galathBrain().state() == com.trolmastercard.sexmod.galath.GalathBrain.State.KNOCKED_GROUND, "a saved, knocked-out Galath wakes up still yielding");
        h.assertTrue(copy.getHealth() == 1.0F, "with the health she had");
        h.succeed();
    }

    // --- wand codes and the inert fire --------------------------------------------------------------

    private static void wandCodes(GameTestHelper h) {
        var parsed = com.trolmastercard.sexmod.WardrobeCode.parse(com.trolmastercard.sexmod.WardrobeCode.format(GirlType.JENNY, "Head2,armL,armR"));
        h.assertTrue(parsed != null && parsed.type() == GirlType.JENNY && parsed.bones().equals(java.util.List.of("Head2", "armL", "armR")), "a copied code reads back the same");
        var bare = com.trolmastercard.sexmod.WardrobeCode.parse(" Head2 , armL ");
        h.assertTrue(bare != null && bare.type() == null && bare.bones().size() == 2, "a bare bone list is accepted for any character");
        var empty = com.trolmastercard.sexmod.WardrobeCode.parse("ellie$");
        h.assertTrue(empty != null && empty.type() == GirlType.ELLIE && empty.bones().isEmpty(), "a code with nothing hidden shows everything");
        h.assertTrue(com.trolmastercard.sexmod.WardrobeCode.parse(null) == null && com.trolmastercard.sexmod.WardrobeCode.parse("   ") == null, "nothing to paste");
        h.assertTrue(com.trolmastercard.sexmod.WardrobeCode.parse("nobody$Head2") == null, "an unknown character is refused");
        h.assertTrue(com.trolmastercard.sexmod.WardrobeCode.parse("jenny$Head2,bad name!") == null, "junk in a bone name is refused");
        h.assertTrue(com.trolmastercard.sexmod.WardrobeCode.parse("a".repeat(com.trolmastercard.sexmod.WardrobeCode.MAX_LENGTH + 1)) == null, "oversized clipboards are refused");
        h.succeed();
    }

    private static void inertFire(GameTestHelper h) {
        BlockPos fire = new BlockPos(5, 1, 5);
        h.setBlock(new BlockPos(6, 1, 5), net.minecraft.world.level.block.Blocks.OAK_PLANKS);
        h.setBlock(new BlockPos(5, 2, 5), net.minecraft.world.level.block.Blocks.OAK_PLANKS);
        h.setBlock(fire, Main.INERT_FIRE.get());
        var pig = h.spawn(EntityType.PIG, new BlockPos(5, 1, 5));
        h.assertTrue(h.getBlockState(fire).is(Main.INERT_FIRE.get()), "the flames are placed");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(pig.isOnFire() || !pig.isAlive(), "standing in the flames sets an animal alight"))
                .thenWaitUntil(() -> h.assertTrue(h.getBlockState(fire).isAir(), "the flames burn out by themselves"))
                .thenExecute(() -> {
                    h.assertTrue(h.getBlockState(new BlockPos(6, 1, 5)).is(net.minecraft.world.level.block.Blocks.OAK_PLANKS)
                            && h.getBlockState(new BlockPos(5, 2, 5)).is(net.minecraft.world.level.block.Blocks.OAK_PLANKS), "they never burn the wood beside them");
                    for (int dx = 0; dx < 12; dx++) {
                        for (int dz = 0; dz < 12; dz++) {
                            for (int dy = 1; dy < 4; dy++) {
                                var state = h.getBlockState(new BlockPos(dx, dy, dz));
                                h.assertTrue(!state.is(net.minecraft.world.level.block.Blocks.FIRE) && !state.is(Main.INERT_FIRE.get()), "no fire is left or has spread");
                            }
                        }
                    }
                })
                .thenSucceed();
    }

    // --- bee taming and companion actions ----------------------------------------------------------

    private static void beeTaming(GameTestHelper h) {
        GirlEntity bee = spawn(h, GirlType.BEE, 8, 8);
        ServerPlayer player = levelPlayer(h, bee);
        bee.tameRoll = () -> false;
        bee.performAction(player, "sex");
        h.assertTrue(bee.inScene() && bee.isVehicle(), "the scene starts");
        h.startSequence()
                .thenWaitUntil(() -> {
                    bee.advanceByPlayer(player);
                    h.assertTrue(!bee.inScene() && !bee.isVehicle(), "the scene runs to its end");
                })
                .thenWaitUntil(() -> h.assertTrue(!bee.isTamed(), "the roll went against you: not tamed yet (the afterglow takes about ten seconds)"))
                .thenIdle(260)
                .thenExecute(() -> {
                    h.assertTrue(!bee.isTamed(), "an unlucky roll leaves her untamed");
                    bee.teleportTo(player.getX() + 1.0, player.getY(), player.getZ()); // she has wandered off while hovering
                    bee.performAction(player, "follow");
                    h.assertTrue(!bee.hasOwner(), "untamed, she will not follow");
                    bee.tameRoll = () -> true;
                    bee.performAction(player, "sex");
                    h.assertTrue(bee.inScene(), "you can try again");
                })
                .thenWaitUntil(() -> {
                    bee.advanceByPlayer(player);
                    h.assertTrue(!bee.inScene(), "second scene over");
                })
                .thenIdle(260)
                .thenExecute(() -> {
                    h.assertTrue(bee.isTamed(), "a lucky roll tames her");
                    bee.teleportTo(player.getX() + 1.0, player.getY(), player.getZ());
                    bee.performAction(player, "follow");
                    h.assertTrue(bee.hasOwner(), "now she follows");
                    TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, h.getLevel().registryAccess());
                    bee.saveWithoutId(out);
                    GirlEntity copy = Main.GIRLS.get(GirlType.BEE).get().create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.LOAD);
                    copy.load(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), out.buildResult()));
                    h.assertTrue(copy.isTamed(), "being tamed survives saving");
                })
                .thenSucceed();
    }

    private static void companionClips(GameTestHelper h) {
        GirlEntity jenny = spawn(h, GirlType.JENNY, 8, 8);
        ServerPlayer player = levelPlayer(h, jenny);
        jenny.setOwner(player.getUUID());
        jenny.playAttackClip();
        h.assertTrue(jenny.actionClip().equals("attack0"), "the first swing is attack0");
        jenny.playAttackClip();
        jenny.playAttackClip();
        jenny.playAttackClip();
        h.assertTrue(jenny.actionClip().equals("attack0"), "the swings cycle through three clips, got " + jenny.actionClip());
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(jenny.actionClip().isEmpty(), "a swing clip clears by itself"))
                .thenExecute(() -> {
                    var zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(8, 1, 11));
                    zombie.setNoAi(true);
                    zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                })
                .thenWaitUntil(() -> h.assertTrue(jenny.actionClip().startsWith("attack") || jenny.actionClip().equals("bowcharge"), "she swings or draws her bow at a hostile mob"))
                .thenSucceed();
    }

    private static void goHomePearl(GameTestHelper h) {
        GirlEntity jenny = spawn(h, GirlType.JENNY, 4, 4);
        ServerPlayer player = levelPlayer(h, jenny);
        jenny.setOwner(player.getUUID());
        jenny.performAction(player, "sethome");
        Vec3 home = jenny.position();
        jenny.teleportTo(home.x + 6.0, home.y, home.z + 6.0);
        jenny.performAction(player, "gohome");
        h.assertTrue(jenny.inScene() && !jenny.hasOwner(), "she throws her pearl first and stops following");
        h.assertTrue(jenny.position().distanceToSqr(home) > 20.0, "she has not left yet");
        h.succeedWhen(() -> h.assertTrue(!jenny.inScene() && jenny.position().distanceToSqr(home) < 2.0, "after the throw she is home"));
    }

    private static void ownWardrobe(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        ServerPlayer other = h.makeMockServerPlayerInLevel();
        Vec3 start = h.absoluteVec(new Vec3(8.5, 1.0, 8.5));
        owner.setPos(start.x, start.y, start.z);
        other.setPos(start.x + 1.0, start.y, start.z);
        PlayerForms.transform(owner, GirlType.ELLIE);
        GirlEntity proxy = PlayerForms.proxyOf(owner);
        proxy.applyWardrobe(other, "Head2");
        h.assertTrue(proxy.hiddenBones().isEmpty(), "somebody else cannot edit a transformed player's character");
        proxy.applyWardrobe(owner, "Head2,armL");
        h.assertTrue(proxy.hiddenBones().equals("Head2,armL"), "the transformed player can, without the wand, got " + proxy.hiddenBones());
        PlayerForms.revert(owner);
        h.succeed();
    }

    private static void galathStandsUp(GameTestHelper h) {
        GirlEntity galath = spawn(h, GirlType.GALATH, 8, 8);
        galath.galathBrain().knockOut(null);
        h.assertTrue(galath.isParalyzed(), "knocked out");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(galath.galathBrain().state() == com.trolmastercard.sexmod.galath.GalathBrain.State.KNOCKED_GROUND, "she lands"))
                .thenWaitUntil(() -> h.assertTrue(galath.galathBrain().state() == com.trolmastercard.sexmod.galath.GalathBrain.State.STAND_UP, "after the minute is up she starts to get up"))
                .thenWaitUntil(() -> h.assertTrue(!galath.isParalyzed(), "and is on her feet again"))
                .thenExecute(() -> {
                    h.assertTrue(galath.getHealth() >= galath.getMaxHealth() * 0.6F - 0.01F, "with most of her health back, got " + galath.getHealth());
                    h.assertTrue(galath.galathBrain().state() == com.trolmastercard.sexmod.galath.GalathBrain.State.IDLE && !galath.hasOwner(), "free and wild again");
                    h.assertTrue(!galath.galathBrain().canSurrender(), "too late to take her surrender");
                })
                .thenSucceed();
    }

    // --- Kobold and her tribe ---------------------------------------------------------------------------

    private static void koboldPrice(GameTestHelper h) {
        h.assertTrue(com.trolmastercard.sexmod.GirlActions.forType(GirlType.KOBOLD).stream().map(a -> a.id()).toList().equals(java.util.List.of("oral", "anal", "mating")), "oral, anal and the mating press");
        GirlEntity kobold = spawn(h, GirlType.KOBOLD, 8, 8);
        ServerPlayer customer = survivalPlayer(h, kobold);
        customer.getInventory().add(new ItemStack(Items.GOLD_INGOT, 3));
        kobold.performAction(customer, "oral");
        h.assertTrue(!kobold.inScene() && customer.getInventory().countItem(Items.GOLD_INGOT) == 3, "the gold alone is not the price, and nothing is taken");
        customer.getInventory().add(new ItemStack(Items.IRON_PICKAXE));
        kobold.performMating(customer);
        h.assertTrue(!kobold.inScene(), "a customer does not get the mating press");
        kobold.performAction(customer, "oral");
        h.assertTrue(kobold.inScene() && kobold.getAnimation().equals("paymentBackpack"), "paid, she plays her payment clip first, got " + kobold.getAnimation());
        h.assertTrue(customer.getInventory().countItem(Items.GOLD_INGOT) == 0 && customer.getInventory().countItem(Items.IRON_PICKAXE) == 0, "three gold and the pickaxe are taken");
        // a real partner rides along: after the payment clip the scene itself begins
        GirlEntity other = spawn(h, GirlType.KOBOLD, 3, 3);
        ServerPlayer guest = levelPlayer(h, other);
        other.performAction(guest, "oral");
        h.assertTrue(other.getAnimation().equals("paymentBackpack"), "she pays first, got " + other.getAnimation());
        h.succeedWhen(() -> h.assertTrue(other.getAnimation().equals("blowjobStart"), "then the scene itself begins, got " + other.getAnimation()));
    }

    private static void koboldEgg(GameTestHelper h) {
        GirlEntity kobold = spawn(h, GirlType.KOBOLD, 8, 8);
        ServerPlayer master = levelPlayer(h, kobold);
        kobold.setOwner(master.getUUID());
        kobold.setDna("0-0-0-0-0-0-0-0"); // a kobold with genes keeps her look (a fresh one rolls its own)
        kobold.setBodyColor("RED");
        kobold.performAction(master, "mating");
        h.assertTrue(kobold.inScene() && kobold.getAnimation().equals("mating_press_start"), "her master needs no payment clip, got " + kobold.getAnimation());
        // an egg laid for a tribe of her master's, one tick from hatching, and another that gets broken
        var tribe = com.trolmastercard.sexmod.kobold.TribeManager.get(h.getLevel()).create(com.trolmastercard.sexmod.kobold.KoboldColor.BROWN);
        tribe.master = master.getUUID();
        var broken = Main.KOBOLD_EGG_ENTITY.get().create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.SPAWN_ITEM_USE);
        broken.snapTo(h.absoluteVec(new Vec3(3.5, 1.0, 3.5)));
        broken.setTribe(tribe.id);
        h.getLevel().addFreshEntity(broken);
        h.assertTrue(broken.hurtServer(h.getLevel(), h.getLevel().damageSources().generic(), 1.0F) && broken.isRemoved(), "an egg breaks when it is hit");
        var egg = Main.KOBOLD_EGG_ENTITY.get().create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.SPAWN_ITEM_USE);
        egg.snapTo(h.absoluteVec(new Vec3(5.5, 1.0, 3.5)));
        egg.setColor(com.trolmastercard.sexmod.kobold.KoboldColor.BROWN);
        egg.setTribe(tribe.id);
        egg.setAge(com.trolmastercard.sexmod.kobold.KoboldEggEntity.HATCH_TICKS - 5);
        h.getLevel().addFreshEntity(egg);
        h.assertTrue(tribe.members.isEmpty(), "nobody has hatched yet");
        h.succeedWhen(() -> {
            kobold.advanceByPlayer(master);
            ItemStack laid = ItemStack.EMPTY;
            for (int slot = 0; slot < master.getInventory().getContainerSize(); slot++) {
                if (master.getInventory().getItem(slot).is(Main.KOBOLD_EGG.get())) laid = master.getInventory().getItem(slot);
            }
            var data = laid.get(com.trolmastercard.sexmod.registry.ModComponents.EGG.get());
            h.assertTrue(data != null && data.color().equals("RED"), "the press ends with an egg for him, in her colour");
            h.assertTrue(tribe.members.size() == 1, "the other egg hatches into a member of the tribe");
            GirlEntity born = (GirlEntity)h.getLevel().getEntity(tribe.members.iterator().next());
            h.assertTrue(born != null && born.girlType() == GirlType.KOBOLD && born.bodyColor().equals("BROWN") && master.getUUID().equals(born.getOwnerId()), "same colour, same master");
        });
    }

    private static void tribeClaim(GameTestHelper h) {
        ServerPlayer master = levelPlayer(h, spawn(h, GirlType.JENNY, 2, 2));
        var tribe = com.trolmastercard.sexmod.kobold.TribeManager.spawnTribe(h.getLevel(), h.absoluteVec(new Vec3(8.5, 1.0, 8.5)));
        h.assertTrue(tribe.members.size() == 4 && tribe.leader != null && !tribe.claimed(), "four kobolds, one leader, nobody's yet");
        GirlEntity leader = (GirlEntity)h.getLevel().getEntity(tribe.leader);
        h.assertTrue(leader.isTribeLeader() && leader.bodySize() == 0.25F, "the biggest leads");
        h.assertTrue(tribe.members.stream().allMatch(id -> h.getLevel().getEntity(id) instanceof GirlEntity k && k.bodyColor().equals(tribe.color.name())), "one colour for the tribe");
        master.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Main.DRAGON_STAFF.get()));
        com.trolmastercard.sexmod.kobold.StaffPayloads.handle(master, new com.trolmastercard.sexmod.kobold.StaffPayloads.Command(
                com.trolmastercard.sexmod.kobold.StaffPayloads.CLAIM, tribe.id, BlockPos.ZERO, 0, "  "));
        h.assertTrue(!tribe.claimed(), "a blank name claims nothing");
        com.trolmastercard.sexmod.kobold.StaffPayloads.handle(master, new com.trolmastercard.sexmod.kobold.StaffPayloads.Command(
                com.trolmastercard.sexmod.kobold.StaffPayloads.CLAIM, tribe.id, BlockPos.ZERO, 0, "The Sandy Scales Of Doom"));
        h.assertTrue(tribe.claimed() && tribe.name.length() == 15 && tribe.follow, "named (15 letters at most) and claimed, following");
        h.assertTrue(tribe.members.stream().allMatch(id -> master.getUUID().equals(((GirlEntity)h.getLevel().getEntity(id)).getOwnerId())), "every member is his");
        // orders need a bed for every member
        h.setBlock(new BlockPos(2, 1, 6), net.minecraft.world.level.block.Blocks.OAK_LOG);
        com.trolmastercard.sexmod.kobold.StaffPayloads.handle(master, new com.trolmastercard.sexmod.kobold.StaffPayloads.Command(
                com.trolmastercard.sexmod.kobold.StaffPayloads.FELL_TREE, tribe.id, h.absolutePos(new BlockPos(2, 1, 6)), 2, ""));
        h.assertTrue(tribe.tasks.isEmpty(), "without beds for everybody the tribe does not work");
        // another player cannot command it
        ServerPlayer stranger = levelPlayer(h, spawn(h, GirlType.JENNY, 3, 3));
        stranger.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Main.DRAGON_STAFF.get()));
        boolean before = tribe.follow;
        com.trolmastercard.sexmod.kobold.StaffPayloads.handle(stranger, new com.trolmastercard.sexmod.kobold.StaffPayloads.Command(
                com.trolmastercard.sexmod.kobold.StaffPayloads.FOLLOW, tribe.id, BlockPos.ZERO, 0, ""));
        h.assertTrue(tribe.follow == before, "only the master commands the tribe");
        h.succeed();
    }

    private static void tribeFells(GameTestHelper h) {
        ServerPlayer master = levelPlayer(h, spawn(h, GirlType.JENNY, 2, 2));
        var level = h.getLevel();
        var tribe = com.trolmastercard.sexmod.kobold.TribeManager.spawnTribe(level, h.absoluteVec(new Vec3(8.5, 1.0, 8.5)));
        tribe.forcedRest = false;
        tribe.master = master.getUUID();
        tribe.follow = false;
        for (var id : tribe.members) ((GirlEntity)level.getEntity(id)).setOwner(master.getUUID());
        // a three-block tree beside them, and beds for everyone (two blocks each)
        for (int y = 1; y <= 3; y++) h.setBlock(new BlockPos(12, y, 8), net.minecraft.world.level.block.Blocks.OAK_LOG);
        for (int i = 0; i < 8; i++) tribe.beds.add(h.absolutePos(new BlockPos(1 + i, 1, 1)));
        // a chest to deliver to
        h.setBlock(new BlockPos(9, 1, 9), net.minecraft.world.level.block.Blocks.CHEST);
        tribe.chests.add(h.absolutePos(new BlockPos(9, 1, 9)));
        master.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Main.DRAGON_STAFF.get()));
        com.trolmastercard.sexmod.kobold.StaffPayloads.handle(master, new com.trolmastercard.sexmod.kobold.StaffPayloads.Command(
                com.trolmastercard.sexmod.kobold.StaffPayloads.FELL_TREE, tribe.id, h.absolutePos(new BlockPos(12, 2, 8)), 2, ""));
        h.assertTrue(tribe.tasks.size() == 1, "with the beds in place the order is taken");
        h.succeedWhen(() -> {
            h.assertTrue(h.getBlockState(new BlockPos(12, 1, 8)).isAir() && h.getBlockState(new BlockPos(12, 2, 8)).isAir() && h.getBlockState(new BlockPos(12, 3, 8)).isAir(), "the tree is felled");
            h.assertTrue(tribe.tasks.isEmpty(), "and the order is done");
            int logs = 0;
            for (var id : tribe.members) {
                var bag = ((GirlEntity)level.getEntity(id)).storage();
                for (int i = 0; i < bag.getContainerSize(); i++) if (bag.getItem(i).is(Items.OAK_LOG)) logs += bag.getItem(i).getCount();
            }
            var chest = (net.minecraft.world.Container)level.getBlockEntity(h.absolutePos(new BlockPos(9, 1, 9)));
            for (int i = 0; i < chest.getContainerSize(); i++) if (chest.getItem(i).is(Items.OAK_LOG)) logs += chest.getItem(i).getCount();
            h.assertTrue(logs == 3, "the three logs are with the tribe, got " + logs);
        });
    }

    private static void tribeRestAndFight(GameTestHelper h) {
        ServerPlayer master = levelPlayer(h, spawn(h, GirlType.JENNY, 2, 2));
        var level = h.getLevel();
        var tribe = com.trolmastercard.sexmod.kobold.TribeManager.spawnTribe(level, h.absoluteVec(new Vec3(8.5, 1.0, 8.5)));
        tribe.master = master.getUUID();
        tribe.follow = false;
        tribe.forcedRest = true;
        for (var id : tribe.members) ((GirlEntity)level.getEntity(id)).setOwner(master.getUUID());
        h.assertTrue(com.trolmastercard.sexmod.kobold.TribeManager.get(level).tribe(tribe.id) == tribe, "the tribe is on the books");
        GirlEntity leader = (GirlEntity)level.getEntity(tribe.leader);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(tribe.resting, "at night the tribe rests"))
                .thenExecute(() -> {
                    tribe.forcedRest = false;
                    var zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(8, 1, 11));
                    zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                    zombie.setNoAi(true);
                    GirlEntity member = (GirlEntity)level.getEntity(tribe.members.stream().filter(id -> !id.equals(tribe.leader)).findFirst().get());
                    member.hurtServer(level, level.damageSources().mobAttack(zombie), 1.0F);
                    h.assertTrue(tribe.alertTicks > 0 && tribe.combatants.contains(zombie.getUUID()), "a hurt member calls the tribe to arms");
                    fightZombie = zombie;
                })
                .thenWaitUntil(() -> h.assertTrue(!fightZombie.isAlive() || fightZombie.getHealth() < fightZombie.getMaxHealth(), "the leader fights back"))
                .thenSucceed();
    }

    private static net.minecraft.world.entity.LivingEntity fightZombie;

    private static void ellieSits(GameTestHelper h) {
        var foot = net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState()
                .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT)
                .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.EAST);
        h.setBlock(new BlockPos(12, 1, 8), foot);
        h.setBlock(new BlockPos(13, 1, 8), foot.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        GirlEntity ellie = spawn(h, GirlType.ELLIE, 6, 8);
        ellie.bedIdle = 2400;
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(ellie.actionClip().equals("sitdown"), "after a long idle she sits down on a bed, was '" + ellie.actionClip() + "'"))
                .thenWaitUntil(() -> h.assertTrue(ellie.actionClip().equals("sitdownidle"), "then sits idle, was '" + ellie.actionClip() + "'"))
                .thenExecute(() -> {
                    var bed = h.absolutePos(new BlockPos(12, 1, 8));
                    h.assertTrue(ellie.position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(bed)) < 2.2, "beside the bed");
                    ellie.setOwner(java.util.UUID.randomUUID());
                })
                .thenWaitUntil(() -> h.assertTrue(ellie.actionClip().isEmpty(), "a master has her up again"))
                .thenSucceed();
    }
}
