package com.trolmastercard.sexmod.client;

import com.mojang.brigadier.arguments.BoolArgumentType;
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
        event.getDispatcher().register(Commands.literal("futa")
                .executes(context -> {
                    context.getSource().sendSuccess(() -> Component.translatable(Config.FUTA.get() ? "msg.sexmod.futa_on" : "msg.sexmod.futa_off"), false);
                    return Config.FUTA.get() ? 1 : 0;
                })
                .then(Commands.argument("enabled", BoolArgumentType.bool()).executes(context -> {
                    boolean enabled = BoolArgumentType.getBool(context, "enabled");
                    Config.FUTA.set(enabled);
                    Config.FUTA.save();
                    context.getSource().sendSuccess(() -> Component.translatable(enabled ? "msg.sexmod.futa_on" : "msg.sexmod.futa_off"), false);
                    return 1;
                })));
    }
}
