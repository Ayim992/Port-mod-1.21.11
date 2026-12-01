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
        var galath = com.trolmastercard.sexmod.GirlActions.forType(GirlType.GALATH).stream().map(a -> a.id()).toList();
        h.assertTrue(galath.equals(java.util.List.of("bed", "anal")), "Galath offers only the bed and anal scenes, got " + galath);
        var bia = com.trolmastercard.sexmod.GirlActions.forType(GirlType.BIA).stream().map(a -> a.id()).toList();
        h.assertTrue(bia.contains("talk") && bia.contains("anal"), "Bia can talk, got " + bia);
        for (GirlType type : GirlType.values()) {
            h.assertTrue(!com.trolmastercard.sexmod.GirlActions.forType(type).isEmpty() || type == GirlType.GALATH, type + " should have scenes");
        }
        h.succeed();
    }

    private static void bee(GameTestHelper h) {
        GirlEntity bee = spawn(h, GirlType.BEE, 2, 2);
        h.assertTrue(bee.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.FlyingPathNavigation, "the bee uses flying navigation");
        ServerPlayer player = levelPlayer(h, bee);
        bee.performAction(player, "follow");
        h.assertTrue(bee.hasOwner(), "the bee can be asked to follow");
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
}
