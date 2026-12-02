package com.trolmastercard.sexmod.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.trolmastercard.sexmod.Main;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * The Allie's lamp is painted with the holder's own skin: the skin's opaque pixels replace the pixels of the lamp's picture (the
 * original's blend), so the lamp's UV layout shows the player's face and clothes. Made once per skin; if the skin's pixels cannot
 * be read the plain lamp picture is used.
 */
final class LampSkin {
    private static final Identifier BASE = Main.id("textures/entity/allie/lamp.png");
    private static @Nullable Identifier skinOf;
    private static Identifier blended = BASE;

    private LampSkin() {}

    static Identifier texture() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return BASE;
        Identifier skin = client.player.getSkin().body().texturePath();
        if (skin.equals(skinOf)) return blended;
        skinOf = skin;
        blended = BASE;
        try (NativeImage base = readResource(BASE); NativeImage skinPixels = pixels(skin)) {
            if (base == null || skinPixels == null) return blended;
            NativeImage result = new NativeImage(base.getWidth(), base.getHeight(), false);
            for (int x = 0; x < base.getWidth(); x++) {
                for (int y = 0; y < base.getHeight(); y++) {
                    int pixel = x < skinPixels.getWidth() && y < skinPixels.getHeight() ? skinPixels.getPixel(x, y) : 0;
                    result.setPixel(x, y, (pixel >>> 24) != 0 ? pixel : base.getPixel(x, y));
                }
            }
            Identifier id = Main.id("lamp_skin/" + Integer.toHexString(skin.hashCode()));
            client.getTextureManager().register(id, new DynamicTexture(() -> "sexmod lamp skin", result));
            blended = id;
        } catch (RuntimeException exception) {
            Main.LOGGER.warn("Could not paint the lamp with the player's skin: {}", exception.toString());
        }
        return blended;
    }

    private static @Nullable NativeImage pixels(Identifier skin) {
        Minecraft client = Minecraft.getInstance();
        AbstractTexture texture = client.getTextureManager().getTexture(skin);
        if (texture instanceof DynamicTexture dynamic && dynamic.getPixels() != null) {
            NativeImage copy = new NativeImage(dynamic.getPixels().getWidth(), dynamic.getPixels().getHeight(), false);
            copy.copyFrom(dynamic.getPixels());
            return copy;
        }
        return readResource(skin);
    }

    private static @Nullable NativeImage readResource(Identifier id) {
        try (InputStream in = Minecraft.getInstance().getResourceManager().getResource(id).orElseThrow().open()) {
            return NativeImage.read(in);
        } catch (IOException | RuntimeException exception) {
            return null;
        }
    }
}
