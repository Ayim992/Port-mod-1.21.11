package com.trolmastercard.sexmod.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.trolmastercard.sexmod.AdvancePayload;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/** NeoForge client wiring (adapted from the Fabric client entrypoint of wiarty/jenny-mod-26.3, MIT). */
public final class ClientSetup {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Main.id("main"));
    private static final KeyMapping ADVANCE = new KeyMapping("key.sexmod.advance", InputConstants.Type.KEYSYM, InputConstants.KEY_G, CATEGORY);
    /** While transformed: the wardrobe for the player's own character (the original's "open character customisation menu", L). */
    private static final KeyMapping WARDROBE = new KeyMapping("key.sexmod.wardrobe", InputConstants.Type.KEYSYM, InputConstants.KEY_L, CATEGORY);
    /** The reskin pack browser (the original's K key). */
    private static final KeyMapping RESKINS = new KeyMapping("key.sexmod.reskins", InputConstants.Type.KEYSYM, InputConstants.KEY_K, CATEGORY);

    /** Camera mode to restore once the player leaves a scene; null while not in one. */
    private static @Nullable CameraType cameraBeforeScene;
    private static int lastClipSeq = -1;

    private ClientSetup() {}

    /** Whether the player is using (holding the use button on) an item of this kind. */
    private static boolean usingItem(Class<?> kind) {
        var player = Minecraft.getInstance().player;
        return player != null && player.isUsingItem() && kind.isInstance(player.getUseItem().getItem());
    }

    @EventBusSubscriber(modid = Main.MODID, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            for (GirlType type : GirlType.values()) {
                event.registerEntityRenderer(Main.GIRLS.get(type).get(), context -> new GirlRenderer<>(context, type));
            }
            event.registerEntityRenderer(Main.WILD_SLIME.get(), net.minecraft.client.renderer.entity.SlimeRenderer::new);
            event.registerEntityRenderer(Main.ENERGY_BALL.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
            event.registerEntityRenderer(Main.KOBOLD_EGG_ENTITY.get(), KoboldEggRenderer::new);
            com.trolmastercard.sexmod.item.AlliesLampItem.using = () -> usingItem(com.trolmastercard.sexmod.item.AlliesLampItem.class);
            com.trolmastercard.sexmod.item.GalathCoinItem.using = () -> usingItem(com.trolmastercard.sexmod.item.GalathCoinItem.class);
            com.trolmastercard.sexmod.kobold.StaffPayloads.openScreen = StaffScreens::open;
            com.trolmastercard.sexmod.custom.ClientHooks.offer = ClientModels::onOffer;
            com.trolmastercard.sexmod.custom.ClientHooks.piece = ClientModels::onPiece;
            GirlEntity.openMenu = girl -> Minecraft.getInstance().setScreen(new ActionScreen(girl));
            GirlEntity.firstPersonCarrier = girl -> {
                Minecraft client = Minecraft.getInstance();
                return client.player != null && client.player.getUUID().equals(girl.carrierId()) && client.options.getCameraType().isFirstPerson();
            };
            GirlEntity.openWardrobe = girl -> Minecraft.getInstance().setScreen(new WardrobeScreen(girl));
            com.trolmastercard.sexmod.form.PlayerForms.openPicker = form -> Minecraft.getInstance().setScreen(new GirlPickerScreen(form));
            GirlEntity.playCue = (girl, cue) -> {
                girl.noteCue(cue);
                CueSounds.play(girl, girl.girlType().id, cue);
                CueDialogue.say(girl, girl.girlType().id, cue);
                MeterCues.apply(girl.girlType().id, cue);
                CumTrails.onCue(girl, cue);
                if (cue.equalsIgnoreCase("blackscreen")) TransitionOverlay.start();
            };
        }

        @SubscribeEvent
        public static void registerParticles(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) {
            event.registerSpriteSet(Main.CUM_PARTICLE.get(), CumParticle.Provider::new);
        }

        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.register(ADVANCE);
            event.register(WARDROBE);
            event.register(RESKINS);
        }

        @SubscribeEvent
        public static void registerLayers(net.neoforged.neoforge.client.event.RegisterGuiLayersEvent event) {
            event.registerAboveAll(Main.id("horny_meter"), HornyMeter::render);
            event.registerAboveAll(Main.id("transition"), TransitionOverlay::render);
            event.registerAboveAll(Main.id("galath_flight"), FlightHud::render);
            event.registerAboveAll(Main.id("galath_escape"), EscapeHud::render);
        }
    }

    @EventBusSubscriber(modid = Main.MODID, value = Dist.CLIENT)
    public static final class GameBus {
        @SubscribeEvent
        public static void onScreen(ScreenEvent.Opening event) {
            if (event.getNewScreen() instanceof TitleScreen && !AgeGateScreen.isConfirmed()) {
                event.setNewScreen(new AgeGateScreen(event.getNewScreen()));
            }
        }

        @SubscribeEvent
        public static void cumTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
            CumTrails.tick();
        }

        /** A new world or server: look for a changed skin override file again. */
        @SubscribeEvent
        public static void onJoin(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) {
            PlayerSkinOverride.reset();
            // The reskin packs applied for this world (or server) come back.
            String world = ReskinManager.INSTANCE.worldKey();
            if (world != null) Minecraft.getInstance().execute(() -> ReskinManager.INSTANCE.loadForWorld(world));
        }

        /** Girl wand, left click on a character: copies her wardrobe code to the clipboard (the original's "code$parts"). */
        @SubscribeEvent
        public static void wandCopy(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
            Minecraft client = Minecraft.getInstance();
            if (!event.isAttack() || client.player == null || !client.player.getMainHandItem().is(Main.GIRL_WAND.get())) return;
            if (!(client.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit) || !(hit.getEntity() instanceof GirlEntity girl)) return;
            client.keyboardHandler.setClipboard(com.trolmastercard.sexmod.WardrobeCode.format(girl.girlType(), girl.hiddenBones(), String.join(",", girl.wornParts())));
            client.player.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.sexmod.wand_copied", girl.getDisplayName()), true);
            event.setSwingHand(false);
            event.setCanceled(true);
        }

        /** The scene camera is the partner rig's eye, so the block the player's body is parked in must not darken the screen. */
        @SubscribeEvent
        public static void noWallOverlay(net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent event) {
            if (SceneState.localPlayerInScene()) event.setCanceled(true);
        }

        /** During a scene the player is only a camera, so no first-person hand or held item. */
        @SubscribeEvent
        public static void hideHand(RenderHandEvent event) {
            if (SceneState.localPlayerInScene() || SceneState.goblinInHands(Minecraft.getInstance().player)) event.setCanceled(true);
        }

        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            Minecraft client = Minecraft.getInstance();
            HornyMeter.tick(client);
            EscapeHud.tick(client);
            TransitionOverlay.tick();
            boolean inScene = SceneState.localPlayerInScene();
            if (inScene && cameraBeforeScene == null) {
                cameraBeforeScene = client.options.getCameraType();
                client.options.setCameraType(CameraType.FIRST_PERSON);
                GirlEntity girl = (GirlEntity) client.player.getVehicle();
                client.player.lookAt(EntityAnchorArgument.Anchor.EYES, girl.position().add(0.0, girl.getBbHeight() * 0.55, 0.0));
                SceneCamera.aim();
            } else if (!inScene && cameraBeforeScene != null) {
                client.options.setCameraType(cameraBeforeScene);
                cameraBeforeScene = null;
            }
            if (inScene && client.player.getVehicle() instanceof GirlEntity girl && girl.getAnimationSeq() != lastClipSeq) {
                lastClipSeq = girl.getAnimationSeq();
                SceneCamera.aim();
            }
            while (ADVANCE.consumeClick()) {
                if (inScene) {
                    ClientPacketDistributor.sendToServer(AdvancePayload.INSTANCE);
                } else if (client.screen == null && client.player != null && client.level != null) {
                    // a goblin on the shoulder: the pad
                    for (net.minecraft.world.entity.Entity entity : client.level.entitiesForRendering()) {
                        if (entity instanceof GirlEntity girl && girl.girlType() == GirlType.GOBLIN && client.player.getUUID().equals(girl.carrierId())
                                && girl.actionClip().equals("shoulder_idle")) {
                            client.setScreen(new GoblinPadScreen(girl, ADVANCE));
                            break;
                        }
                    }
                }
            }
            while (RESKINS.consumeClick()) {
                if (client.player != null && client.screen == null) ReskinBrowserScreen.show(client, null);
            }
            while (WARDROBE.consumeClick()) {
                if (client.player == null || client.level == null || client.screen != null) continue;
                for (net.minecraft.world.entity.Entity entity : client.level.entitiesForRendering()) {
                    if (entity instanceof GirlEntity girl && girl.isPlayerForm() && client.player.getUUID().equals(girl.getOwnerId())) {
                        client.setScreen(new WardrobeScreen(girl));
                        break;
                    }
                }
            }
        }
    }
}
