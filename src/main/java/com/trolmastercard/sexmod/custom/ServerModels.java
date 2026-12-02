package com.trolmastercard.sexmod.custom;

import com.mojang.brigadier.CommandDispatcher;
import com.trolmastercard.sexmod.Main;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * The server's custom models: every folder under {@code sexmod_custom_models/} in the server directory is a pack that players who
 * trust the server may download. {@code /reloadcustommodels} (op level 2) looks the folders over again and tells everybody.
 */
@EventBusSubscriber(modid = Main.MODID)
public final class ServerModels {
    private static final Map<String, ModelFiles.PackInfo> PACKS = new LinkedHashMap<>();
    private static @Nullable Path root;

    private ServerModels() {}

    private static Path root(MinecraftServer server) {
        return server.getServerDirectory().resolve("sexmod_custom_models");
    }

    public static synchronized List<ModelFiles.PackInfo> scan(MinecraftServer server) {
        root = root(server);
        PACKS.clear();
        if (Files.isDirectory(root)) {
            try (var directories = Files.list(root)) {
                for (Path pack : (Iterable<Path>)directories.filter(Files::isDirectory).sorted()::iterator) {
                    String name = pack.getFileName().toString();
                    if (!ModelFiles.validName(name)) continue;
                    try {
                        ModelFiles.PackInfo info = ModelFiles.describe(pack);
                        if (info.files() > 0 && info.size() <= ModelFiles.MAX_PACK) PACKS.put(name, info);
                    } catch (IOException exception) {
                        Main.LOGGER.warn("Could not read the custom model pack {}", name, exception);
                    }
                }
            } catch (IOException exception) {
                Main.LOGGER.warn("Could not read the custom model folder", exception);
            }
        }
        return new ArrayList<>(PACKS.values());
    }

    public static synchronized List<ModelFiles.PackInfo> packs() {
        return new ArrayList<>(PACKS.values());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.connection == null || !player.connection.hasChannel(ModelPayloads.Offer.TYPE)) return;
        List<ModelFiles.PackInfo> packs = scan(player.level().getServer());
        if (!packs.isEmpty()) PacketDistributor.sendToPlayer(player, new ModelPayloads.Offer(packs));
    }

    /** A client asked for packs: every file of each, in pieces. */
    public static void send(ServerPlayer player, List<String> names) {
        MinecraftServer server = player.level().getServer();
        int sent = 0;
        for (String name : names) {
            ModelFiles.PackInfo info;
            synchronized (ServerModels.class) {
                info = PACKS.get(name);
            }
            if (info == null || ++sent > 32) continue;
            Path pack = root(server).resolve(name);
            try {
                List<ModelFiles.FileEntry> files = ModelFiles.list(pack);
                for (int i = 0; i < files.size(); i++) {
                    byte[] data = Files.readAllBytes(pack.resolve(files.get(i).path()));
                    boolean lastFile = i == files.size() - 1;
                    int pieces = Math.max(1, (data.length + ModelFiles.CHUNK - 1) / ModelFiles.CHUNK);
                    for (int piece = 0; piece < pieces; piece++) {
                        int from = piece * ModelFiles.CHUNK;
                        byte[] part = Arrays.copyOfRange(data, from, Math.min(data.length, from + ModelFiles.CHUNK));
                        PacketDistributor.sendToPlayer(player, new ModelPayloads.Piece(name, files.get(i).path(), from, data.length, part, lastFile && piece == pieces - 1, info.hash()));
                    }
                }
            } catch (IOException exception) {
                Main.LOGGER.warn("Could not send the custom model pack {}", name, exception);
            }
        }
    }

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("reloadcustommodels").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            MinecraftServer server = context.getSource().getServer();
            List<ModelFiles.PackInfo> packs = scan(server);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.connection != null && player.connection.hasChannel(ModelPayloads.Offer.TYPE)) PacketDistributor.sendToPlayer(player, new ModelPayloads.Offer(packs));
            }
            context.getSource().sendSuccess(() -> Component.translatable("msg.sexmod.models_reloaded", packs.size()), true);
            return packs.size();
        }));
    }
}
