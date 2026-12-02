package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.custom.ModelFiles;
import com.trolmastercard.sexmod.custom.ModelPayloads;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Custom models from servers: a server offers its packs, and only if the player trusted that server with {@code /whitelistserver}
 * are they requested, written to {@code sexmod/custom_models/servers/<server>/<pack>/} (names, paths, extensions and sizes checked)
 * and mounted. The player is asked first and nothing is fetched from a server that was not whitelisted.
 */
public final class ClientModels {
    private static List<ModelFiles.PackInfo> lastOffer = List.of();
    private static final Set<String> TOLD = new HashSet<>();
    private static final Set<String> RECEIVED = new HashSet<>();
    private static boolean reloadAfterReceiving;

    private ClientModels() {}

    /** A file-safe name for the server the player is on; null in a single-player world. */
    public static @Nullable String currentServerKey() {
        Minecraft client = Minecraft.getInstance();
        var server = client.getCurrentServer();
        if (server == null || client.getSingleplayerServer() != null || server.ip == null) return null;
        return server.ip.toLowerCase().replaceAll("[^a-z0-9._-]", "_");
    }

    private static Path whitelistFile() {
        return ModelPacks.root().resolve("whitelisted_servers.txt");
    }

    public static boolean whitelisted(String serverKey) {
        try {
            Path file = whitelistFile();
            if (!Files.isRegularFile(file)) return false;
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (line.strip().equalsIgnoreCase(serverKey)) return true;
            }
        } catch (IOException exception) {
            Main.LOGGER.warn("Could not read the server whitelist", exception);
        }
        return false;
    }

    public static boolean whitelist(String serverKey) {
        try {
            Files.createDirectories(ModelPacks.root());
            if (!whitelisted(serverKey)) Files.writeString(whitelistFile(), serverKey + System.lineSeparator(), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            return true;
        } catch (IOException exception) {
            Main.LOGGER.warn("Could not write the server whitelist", exception);
            return false;
        }
    }

    public static List<ModelFiles.PackInfo> lastOffer() {
        return lastOffer;
    }

    private static Path packFolder(String serverKey, String pack) {
        return ModelPacks.root().resolve("servers").resolve(serverKey).resolve(pack);
    }

    private static List<String> needed(String serverKey, List<ModelFiles.PackInfo> offer) {
        List<String> names = new ArrayList<>();
        for (ModelFiles.PackInfo info : offer) {
            if (!ModelFiles.validName(info.name()) || info.size() > ModelFiles.MAX_PACK || info.files() > ModelFiles.MAX_FILES) continue;
            Path hash = packFolder(serverKey, info.name()).resolve(".sexmod_hash");
            try {
                if (Files.isRegularFile(hash) && Files.readString(hash).strip().equals(Long.toString(info.hash()))) continue;
            } catch (IOException ignored) {
            }
            names.add(info.name());
        }
        return names;
    }

    /** The server offered its packs. */
    public static void onOffer(ModelPayloads.Offer offer) {
        lastOffer = offer.packs();
        String key = currentServerKey();
        if (key == null || offer.packs().isEmpty()) return;
        if (whitelisted(key)) {
            request(key);
        } else if (TOLD.add(key)) {
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) client.player.displayClientMessage(Component.translatable("msg.sexmod.models_offered", offer.packs().size()), false);
        }
    }

    /** Asks the server for the packs that are missing or out of date. */
    public static int request(String serverKey) {
        List<String> names = needed(serverKey, lastOffer);
        if (names.isEmpty()) return 0;
        RECEIVED.clear();
        reloadAfterReceiving = true;
        ClientPacketDistributor.sendToServer(new ModelPayloads.Request(names));
        return names.size();
    }

    /** A piece of a file arrived. */
    public static void onPiece(ModelPayloads.Piece piece) {
        String key = currentServerKey();
        if (key == null || !whitelisted(key) || !ModelFiles.validName(piece.pack()) || !ModelFiles.validPath(piece.path())) return;
        if (piece.total() < 0 || piece.total() > ModelFiles.MAX_FILE || piece.offset() < 0 || piece.offset() + piece.data().length > piece.total()) return;
        Path folder = packFolder(key, piece.pack()).toAbsolutePath().normalize();
        Path file = folder.resolve(piece.path()).normalize();
        if (!file.startsWith(folder)) return;
        try {
            Files.createDirectories(file.getParent());
            if (piece.offset() == 0) Files.write(file, piece.data());
            else Files.write(file, piece.data(), StandardOpenOption.APPEND);
            if (piece.last()) {
                Files.writeString(folder.resolve(".sexmod_hash"), Long.toString(piece.packHash()), StandardCharsets.UTF_8);
                RECEIVED.add(piece.pack());
                if (reloadAfterReceiving) {
                    reloadAfterReceiving = false;
                    Minecraft.getInstance().execute(ModelPacks::reload);
                }
            }
        } catch (IOException exception) {
            Main.LOGGER.warn("Could not store the custom model file {}", file, exception);
        }
    }
}
