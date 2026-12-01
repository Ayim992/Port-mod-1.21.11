package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.GirlEntity;
import net.minecraft.client.Minecraft;

/** Client-side scene queries shared by the camera and render code. */
public final class SceneState {
    private SceneState() {}

    /** True while the local player is a scene partner (used to hide the first-person hand). */
    public static boolean localPlayerInScene() {
        Minecraft client = Minecraft.getInstance();
        return client.player != null && client.player.getVehicle() instanceof GirlEntity;
    }

    /** Players in a scene are hidden; the character model draws them with their skin. */
    public static boolean hidesPlayer(net.minecraft.world.entity.Entity entity) {
        return entity instanceof net.minecraft.world.entity.player.Player && entity.getVehicle() instanceof GirlEntity;
    }
}
