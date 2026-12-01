package com.trolmastercard.sexmod.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.trolmastercard.sexmod.Main;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * The original's local skin override: <code>sexmod/player_skin/steve.png</code> (wide arms) or <code>alex.png</code> (slim arms; wins
 * if both exist) replaces the local player's skin on the character model during scenes. Any square skin works and is scaled to
 * the 64x64 layout the models are baked for; other shapes are ignored. Picked up again on the next world join.
 */
public final class PlayerSkinOverride {
    private static final Identifier TEXTURE = Main.id("player_skin_override");
    private static boolean loaded;
    private static boolean present;
    private static boolean slim;
    private static @Nullable DynamicTexture registered;

    private PlayerSkinOverride() {}

    public static void reset() {
        loaded = false;
        present = false;
        if (registered != null) {
            Minecraft.getInstance().getTextureManager().release(TEXTURE);
            registered = null;
        }
    }

    /** True when a usable override file exists. */
    public static boolean applies() {
        ensureLoaded();
        return present;
    }

    public static Identifier texture() {
        return TEXTURE;
    }

    public static boolean slim() {
        ensureLoaded();
        return slim;
    }

    private static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        Path dir = Minecraft.getInstance().gameDirectory.toPath().resolve("sexmod").resolve("player_skin");
        Path file = find(dir, "alex.png");
        boolean slimSkin = file != null;
        if (file == null) file = find(dir, "steve.png");
        if (file == null) return;
        try (InputStream in = Files.newInputStream(file); NativeImage source = NativeImage.read(in)) {
            if (source.getWidth() != source.getHeight() || source.getWidth() < 64) return;
            NativeImage skin = new NativeImage(64, 64, true);
            if (source.getWidth() == 64) {
                skin.copyFrom(source);
            } else {
                source.resizeSubRectTo(0, 0, source.getWidth(), source.getHeight(), skin);
            }
            registered = new DynamicTexture(() -> "sexmod player skin override", skin);
            Minecraft.getInstance().getTextureManager().register(TEXTURE, registered);
            slim = slimSkin;
            present = true;
        } catch (IOException | RuntimeException exception) {
            Main.LOGGER.warn("Could not read the skin override {}: {}", file, exception.toString());
        }
    }

    /** Case-insensitive lookup, as the original matched file names. */
    private static @Nullable Path find(Path dir, String name) {
        if (!Files.isDirectory(dir)) return null;
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).equals(name)).findFirst().orElse(null);
        } catch (IOException exception) {
            return null;
        }
    }
}
