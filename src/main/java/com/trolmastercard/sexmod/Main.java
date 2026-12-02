package com.trolmastercard.sexmod;

import com.trolmastercard.sexmod.registry.ModEffects;
import com.trolmastercard.sexmod.registry.ModSounds;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * NeoForge entry point. Entity, scene and action layer adapted from wiarty/jenny-mod-26.3 (MIT),
 * which in turn ports the Jenny Mod / Fapcraft 1.1.0 characters by Schnurri (trolmastercard).
 */
@Mod(Main.MODID)
public class Main {
    public static final String MODID = "sexmod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    /** The droplets of the cum trails (client-only effect, but the type must exist on both sides). */
    public static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLE_TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, MODID);
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.core.particles.ParticleType<?>, net.minecraft.core.particles.SimpleParticleType> CUM_PARTICLE =
            PARTICLE_TYPES.register("cum", () -> new net.minecraft.core.particles.SimpleParticleType(false));
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);

    /** The original's inert fire (sexmod:fire): flames that never spread or burn anything. */
    public static final net.neoforged.neoforge.registries.DeferredBlock<com.trolmastercard.sexmod.block.InertFireBlock> INERT_FIRE = BLOCKS.registerBlock("fire",
            com.trolmastercard.sexmod.block.InertFireBlock::new,
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().replaceable().noCollision().instabreak().lightLevel(state -> 15)
                    .sound(net.minecraft.world.level.block.SoundType.WOOL).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY).noLootTable());

    public static final DeferredHolder<Item, Item> ALLIES_LAMP = ITEMS.register("allies_lamp", () -> new com.trolmastercard.sexmod.item.AlliesLampItem(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id("allies_lamp"))).stacksTo(1)));

    /** The original's Winchester: a placeholder with no behaviour (its model was a blank entity renderer). */
    public static final DeferredHolder<Item, Item> WINCHESTER = ITEMS.register("winchester", () -> new Item(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id("winchester"))).stacksTo(1)));
    public static final DeferredHolder<Item, Item> LUNA_ROD = ITEMS.register("luna_rod", () -> new net.minecraft.world.item.FishingRodItem(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id("luna_rod"))).durability(64)));

    public static final DeferredHolder<Item, Item> GIRL_WAND = ITEMS.register("girl_wand", () -> new com.trolmastercard.sexmod.item.GirlWandItem(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id("girl_wand"))).stacksTo(1)));

    public static final DeferredHolder<Item, Item> KOBOLD_EGG = ITEMS.register("kobold_egg", () -> new com.trolmastercard.sexmod.item.KoboldEggItem(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id("kobold_egg"))).stacksTo(16)));
    public static final DeferredHolder<Item, Item> TRIBE_EGG = ITEMS.register("tribe_egg", () -> new com.trolmastercard.sexmod.item.TribeEggItem(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id("tribe_egg"))).stacksTo(16)));
    public static final DeferredHolder<Item, Item> DRAGON_STAFF = ITEMS.register("dragon_staff", () -> new com.trolmastercard.sexmod.item.DragonStaffItem(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id("dragon_staff"))).stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE)));

    public static final DeferredHolder<EntityType<?>, EntityType<com.trolmastercard.sexmod.kobold.KoboldEggEntity>> KOBOLD_EGG_ENTITY = ENTITY_TYPES.register("kobold_egg", () ->
            EntityType.Builder.<com.trolmastercard.sexmod.kobold.KoboldEggEntity>of(com.trolmastercard.sexmod.kobold.KoboldEggEntity::new, MobCategory.MISC)
                    .sized(0.45F, 0.6F).clientTrackingRange(8).updateInterval(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id("kobold_egg"))));

    public static final DeferredHolder<Item, Item> GALATH_COIN = ITEMS.register("galath_coin", () -> new com.trolmastercard.sexmod.item.GalathCoinItem(
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id("galath_coin"))).stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));

    public static final DeferredHolder<EntityType<?>, EntityType<com.trolmastercard.sexmod.galath.EnergyBall>> ENERGY_BALL = ENTITY_TYPES.register("galath_energy_ball", () ->
            EntityType.Builder.<com.trolmastercard.sexmod.galath.EnergyBall>of(com.trolmastercard.sexmod.galath.EnergyBall::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(1)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id("galath_energy_ball"))));

    public static final DeferredHolder<EntityType<?>, EntityType<WildSlime>> WILD_SLIME = ENTITY_TYPES.register("friendly_slime", () ->
            EntityType.Builder.<WildSlime>of(WildSlime::new, MobCategory.CREATURE).sized(0.52F, 0.52F).eyeHeight(0.325F).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id("friendly_slime"))));

    public static final Map<GirlType, DeferredHolder<EntityType<?>, EntityType<GirlEntity>>> GIRLS = new EnumMap<>(GirlType.class);
    public static final Map<GirlType, DeferredHolder<Item, Item>> SPAWN_EGGS = new EnumMap<>(GirlType.class);

    static {
        for (GirlType type : GirlType.values()) {
            DeferredHolder<EntityType<?>, EntityType<GirlEntity>> entity = ENTITY_TYPES.register(type.id, () -> {
                ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id(type.id));
                return EntityType.Builder
                        .<GirlEntity>of((entityType, level) -> new GirlEntity(entityType, level, type), MobCategory.CREATURE)
                        .sized(type.width, type.height)
                        .eyeHeight(type.height * 0.9F)
                        .build(key);
            });
            GIRLS.put(type, entity);
            SPAWN_EGGS.put(type, ITEMS.register(type.id + "_spawn_egg", () -> {
                ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(type.id + "_spawn_egg"));
                return new SpawnEggItem(new Item.Properties().setId(key).spawnEgg(entity.get()));
            }));
        }
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    public Main(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, Config.SPEC);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, Config.CLIENT_SPEC);
        BLOCKS.register(modBus);
        ENTITY_TYPES.register(modBus);
        ITEMS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        com.trolmastercard.sexmod.registry.ModComponents.COMPONENTS.register(modBus);
        com.trolmastercard.sexmod.worldgen.ModStructures.TYPES.register(modBus);
        com.trolmastercard.sexmod.worldgen.ModStructures.PIECES.register(modBus);
        modBus.addListener(Main::registerSpawnPlacements);
        PARTICLE_TYPES.register(modBus);
        ModEffects.EFFECTS.register(modBus);
        ModEffects.POTIONS.register(modBus);
        modBus.addListener(Main::registerAttributes);
        modBus.addListener(Main::fillCreativeTab);
        modBus.addListener(Main::registerPayloads);
        printBanner();
    }

    private static void registerSpawnPlacements(net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent event) {
        for (GirlType type : new GirlType[] {GirlType.SLIME, GirlType.BEE, GirlType.MANGLELIE}) {
            event.register(GIRLS.get(type).get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    net.minecraft.world.entity.Mob::checkMobSpawnRules,
                    net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        GIRLS.forEach((girlType, holder) -> event.put(holder.get(), GirlEntity.createAttributes(girlType).build()));
        event.put(WILD_SLIME.get(), net.minecraft.world.entity.monster.Monster.createMonsterAttributes().build());
    }

    private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            SPAWN_EGGS.values().forEach(egg -> event.accept(egg.get()));
        }
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ALLIES_LAMP.get());
            event.accept(LUNA_ROD.get());
            event.accept(WINCHESTER.get());
            event.accept(GIRL_WAND.get());
            event.accept(DRAGON_STAFF.get());
            event.accept(TRIBE_EGG.get());
            event.accept(KOBOLD_EGG.get());
        }
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(OpenMenuPayload.TYPE, OpenMenuPayload.CODEC, (payload, context) -> {
            if (context.player().level().getEntity(payload.entityId()) instanceof GirlEntity girl) GirlEntity.openMenu.accept(girl);
        });
        registrar.playToClient(com.trolmastercard.sexmod.form.OpenPickerPayload.TYPE, com.trolmastercard.sexmod.form.OpenPickerPayload.CODEC,
                (payload, context) -> com.trolmastercard.sexmod.form.PlayerForms.openPicker.accept(payload.currentForm()));
        registrar.playToServer(com.trolmastercard.sexmod.form.PickFormPayload.TYPE, com.trolmastercard.sexmod.form.PickFormPayload.CODEC, (payload, context) -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) com.trolmastercard.sexmod.form.PlayerForms.onPick(player, payload.form());
        });
        registrar.playToServer(FinishScenePayload.TYPE, FinishScenePayload.CODEC, (payload, context) -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer player && player.getVehicle() instanceof GirlEntity girl) {
                girl.finishByPlayer(player);
            }
        });
        registrar.playToServer(SetBonesPayload.TYPE, SetBonesPayload.CODEC, (payload, context) -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer player
                    && player.level().getEntity(payload.entityId()) instanceof GirlEntity girl) {
                girl.applyWardrobe(player, payload.hidden());
            }
        });
        registrar.playToServer(SetBodyPayload.TYPE, SetBodyPayload.CODEC, (payload, context) -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer player
                    && player.level().getEntity(payload.entityId()) instanceof GirlEntity girl) {
                girl.applyBody(player, payload.dna(), payload.bodyColor(), payload.eyeColor(), payload.size());
            }
        });
        registrar.playToServer(SetWearPayload.TYPE, SetWearPayload.CODEC, (payload, context) -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer player
                    && player.level().getEntity(payload.entityId()) instanceof GirlEntity girl) {
                girl.applyWear(player, payload.parts());
            }
        });
        registrar.playToServer(ActionPayload.TYPE, ActionPayload.CODEC, (payload, context) -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer player
                    && player.level().getEntity(payload.entityId()) instanceof GirlEntity girl) {
                girl.performAction(player, payload.action());
            }
        });
        registrar.playToClient(com.trolmastercard.sexmod.kobold.StaffPayloads.Open.TYPE, com.trolmastercard.sexmod.kobold.StaffPayloads.Open.CODEC,
                (payload, context) -> com.trolmastercard.sexmod.kobold.StaffPayloads.openScreen.accept(payload));
        registrar.playToClient(com.trolmastercard.sexmod.kobold.StaffPayloads.Ring.TYPE, com.trolmastercard.sexmod.kobold.StaffPayloads.Ring.CODEC,
                (payload, context) -> com.trolmastercard.sexmod.kobold.StaffPayloads.ringColors = payload.colors());
        registrar.playToServer(com.trolmastercard.sexmod.kobold.StaffPayloads.Command.TYPE, com.trolmastercard.sexmod.kobold.StaffPayloads.Command.CODEC, (payload, context) -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) com.trolmastercard.sexmod.kobold.StaffPayloads.handle(player, payload);
        });
        registrar.playToServer(com.trolmastercard.sexmod.galath.EscapePayload.TYPE, com.trolmastercard.sexmod.galath.EscapePayload.CODEC, (payload, context) -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer player && player.getVehicle() instanceof GirlEntity girl && girl.isGalath()) {
                girl.galathBrain().escape(player);
            }
        });
        registrar.playToClient(com.trolmastercard.sexmod.custom.ModelPayloads.Offer.TYPE, com.trolmastercard.sexmod.custom.ModelPayloads.Offer.CODEC,
                (payload, context) -> com.trolmastercard.sexmod.custom.ClientHooks.offer.accept(payload));
        registrar.playToClient(com.trolmastercard.sexmod.custom.ModelPayloads.Piece.TYPE, com.trolmastercard.sexmod.custom.ModelPayloads.Piece.CODEC,
                (payload, context) -> com.trolmastercard.sexmod.custom.ClientHooks.piece.accept(payload));
        registrar.playToServer(com.trolmastercard.sexmod.custom.ModelPayloads.Request.TYPE, com.trolmastercard.sexmod.custom.ModelPayloads.Request.CODEC, (payload, context) -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) com.trolmastercard.sexmod.custom.ServerModels.send(player, payload.names());
        });
        registrar.playToServer(AdvancePayload.TYPE, AdvancePayload.CODEC, (payload, context) -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer player
                    && player.getVehicle() instanceof GirlEntity girl) {
                girl.advanceByPlayer(player);
            }
        });
    }

    private static void printBanner() {
        try (java.io.InputStream in = Main.class.getResourceAsStream("/banner.txt")) {
            if (in == null) return;
            new java.io.BufferedReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
                .lines().forEach(l -> LOGGER.info(l.replace("%VERSION%", "1.1.0")));
        } catch (java.io.IOException e) {
            LOGGER.warn("Could not read banner.txt: {}", e.toString());
        }
    }
}
