package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.Main;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Local custom models. A folder under {@code sexmod/custom_models/} with an {@code assets} directory is mounted on top of the
 * mod's own assets, so a pack can replace a character's model, animations or texture, or add its own. Zip and RAR archives are
 * not mounted on sight: the reskin browser applies them, one stack per world ({@link ReskinManager}). Packs a trusted server
 * pushed live under {@code servers/<server>/} and are only mounted while the player is connected to that server.
 */
@EventBusSubscriber(modid = Main.MODID, value = Dist.CLIENT)
public final class ModelPacks {
    private ModelPacks() {}

    public static Path root() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("sexmod").resolve("custom_models");
    }

    /** A pack on disk: a folder or a zip, with the name shown for it. */
    public record Found(Path path, String id, String title, boolean zip) {}

    @SubscribeEvent
    public static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        event.addRepositorySource(consumer -> {
            for (Found found : discover()) {
                Pack pack = create(found);
                if (pack != null) consumer.accept(pack);
            }
            ReskinManager.INSTANCE.mountPacks(consumer);
        });
    }

    /** All packs to mount now, local ones first and then the connected server's, if the player trusts it. */
    public static List<Found> discover() {
        List<Found> found = new ArrayList<>();
        Path root = root();
        if (!Files.isDirectory(root)) return found;
        collect(root, root, 0, found);
        String server = ClientModels.currentServerKey();
        if (server != null && ClientModels.whitelisted(server)) collect(root.resolve("servers").resolve(server), root, 0, found);
        return found;
    }

    private static void collect(Path directory, Path root, int depth, List<Found> found) {
        if (!Files.isDirectory(directory)) return;
        try (Stream<Path> entries = Files.list(directory)) {
            for (Path entry : (Iterable<Path>)entries.sorted()::iterator) {
                String name = entry.getFileName().toString();
                if (depth == 0 && name.equals("servers") && directory.equals(root)) continue;
                if (Files.isDirectory(entry)) {
                    if (Files.isDirectory(entry.resolve("assets"))) found.add(new Found(entry, id(root, entry), name, false));
                    else if (depth < 2) collect(entry, root, depth + 1, found);
                } else if (name.toLowerCase().endsWith(".zip") && directory.startsWith(root.resolve("servers"))) {
                    found.add(new Found(entry, id(root, entry), name, true));
                }
            }
        } catch (IOException exception) {
            Main.LOGGER.warn("Could not look through {}", directory, exception);
        }
    }

    private static String id(Path root, Path pack) {
        return "sexmod_custom/" + root.relativize(pack).toString().replace('\\', '/').toLowerCase().replaceAll("[^a-z0-9/._-]", "_");
    }

    private static Pack create(Found found) {
        try {
            PackLocationInfo info = new PackLocationInfo(found.id(), Component.literal(found.title()), PackSource.DEFAULT, Optional.empty());
            Pack.ResourcesSupplier supplier = found.zip() ? new FilePackResources.FileResourcesSupplier(found.path()) : new PathPackResources.PathResourcesSupplier(found.path());
            Pack.Metadata metadata = new Pack.Metadata(Component.translatable("gui.sexmod.models.pack"), PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of());
            return new Pack(info, supplier, metadata, new PackSelectionConfig(true, Pack.Position.TOP, false));
        } catch (RuntimeException exception) {
            Main.LOGGER.warn("Could not mount the custom model pack {}", found.path(), exception);
            return null;
        }
    }

    /** Looks for packs again and reloads the resources, so new or changed ones show up. */
    public static void reload() {
        Minecraft.getInstance().reloadResourcePacks();
    }
}
