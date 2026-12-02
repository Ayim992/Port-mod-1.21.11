package com.trolmastercard.sexmod.client;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.SetBonesPayload;
import com.trolmastercard.sexmod.WardrobeCode;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import com.trolmastercard.sexmod.Config;
import com.trolmastercard.sexmod.Main;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/** Client-only commands: the original's /futa toggle for Galath's futa bones. */
@EventBusSubscriber(modid = Main.MODID, value = Dist.CLIENT)
public final class ClientCommands {
    private ClientCommands() {}

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        // /models: pick custom model packs from the archive and download them
        event.getDispatcher().register(Commands.literal("models").executes(context -> {
            Minecraft.getInstance().schedule(() -> Minecraft.getInstance().setScreen(new ModelDownloadScreen(null)));
            return 1;
        }));
        // /reskins: the pack browser (apply, remove and order the installed packs)
        event.getDispatcher().register(Commands.literal("reskins").executes(context -> {
            Minecraft.getInstance().schedule(() -> ReskinBrowserScreen.show(Minecraft.getInstance(), null));
            return 1;
        }));
        // /whitelistserver [confirm]: trust the server you are on with custom models
        event.getDispatcher().register(Commands.literal("whitelistserver")
                .executes(context -> whitelist(context.getSource(), false))
                .then(Commands.literal("confirm").executes(context -> whitelist(context.getSource(), true))));
        // /setmodelcode <code>: the wardrobe code of the character you look at, or of your own character
        event.getDispatcher().register(Commands.literal("setmodelcode").then(Commands.argument("code", StringArgumentType.greedyString()).executes(context -> {
            Minecraft client = Minecraft.getInstance();
            var parsed = WardrobeCode.parse(StringArgumentType.getString(context, "code"));
            if (parsed == null) {
                context.getSource().sendFailure(Component.translatable("msg.sexmod.modelcode_bad"));
                return 0;
            }
            GirlEntity target = null;
            if (client.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit && hit.getEntity() instanceof GirlEntity girl) target = girl;
            if (target == null && client.level != null && client.player != null) {
                for (net.minecraft.world.entity.Entity entity : client.level.entitiesForRendering()) {
                    if (entity instanceof GirlEntity girl && girl.isPlayerForm() && client.player.getUUID().equals(girl.getOwnerId())) target = girl;
                }
            }
            if (target == null) {
                context.getSource().sendFailure(Component.translatable("msg.sexmod.modelcode_no_target"));
                return 0;
            }
            if (parsed.type() != null && parsed.type() != target.girlType()) {
                context.getSource().sendFailure(Component.translatable("msg.sexmod.modelcode_wrong_girl", Component.translatable("entity.sexmod." + parsed.type().id)));
                return 0;
            }
            ClientPacketDistributor.sendToServer(new SetBonesPayload(target.getId(), String.join(",", parsed.bones())));
            if (!parsed.parts().isEmpty()) ClientPacketDistributor.sendToServer(new com.trolmastercard.sexmod.SetWearPayload(target.getId(), String.join(",", parsed.parts())));
            context.getSource().sendSuccess(() -> Component.translatable("msg.sexmod.modelcode_sent"), false);
            return 1;
        })));
        event.getDispatcher().register(Commands.literal("futa")
                .executes(context -> {
                    context.getSource().sendSuccess(() -> Component.translatable(Config.FUTA.get() ? "msg.sexmod.futa_on" : "msg.sexmod.futa_off"), false);
                    return Config.FUTA.get() ? 1 : 0;
                })
                .then(Commands.argument("enabled", BoolArgumentType.bool()).executes(context -> {
                    boolean enabled = BoolArgumentType.getBool(context, "enabled");
                    Config.FUTA.set(enabled);
                    Config.FUTA.save();
                    Minecraft.getInstance().schedule(CumTrails::puff);
                    context.getSource().sendSuccess(() -> Component.translatable(enabled ? "msg.sexmod.futa_on" : "msg.sexmod.futa_off"), false);
                    return 1;
                })));
    }

    private static int whitelist(net.minecraft.commands.CommandSourceStack source, boolean confirm) {
        String key = ClientModels.currentServerKey();
        if (key == null) {
            source.sendFailure(Component.translatable("msg.sexmod.whitelist_singleplayer"));
            return 0;
        }
        if (!confirm) {
            source.sendSuccess(() -> Component.translatable("msg.sexmod.whitelist_warn", key), false);
            return 1;
        }
        if (!ClientModels.whitelist(key)) return 0;
        source.sendSuccess(() -> Component.translatable("msg.sexmod.whitelist_done", key), false);
        int requested = ClientModels.request(key);
        if (requested == 0) ModelPacks.reload();
        return 1;
    }
}
