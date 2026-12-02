package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.GirlEntity;
import net.minecraft.client.Minecraft;

/** Client-side scene queries shared by the camera and render code. */
public final class SceneState {
    private SceneState() {}

    /** The character the local player is a scene partner of; null when not in a scene (a flight ride is not a scene). */
    public static GirlEntity sceneGirl() {
        Minecraft client = Minecraft.getInstance();
        return client.player != null && client.player.getVehicle() instanceof GirlEntity girl && !girl.isFlightRide() ? girl : null;
    }

    /** The Galath the local player is flying on, if any. */
    public static GirlEntity flightRide() {
        Minecraft client = Minecraft.getInstance();
        return client.player != null && client.player.getVehicle() instanceof GirlEntity girl && girl.isFlightRide() ? girl : null;
    }

    /** True while the local player is a scene partner (used to hide the first-person hand). */
    public static boolean localPlayerInScene() {
        return sceneGirl() != null;
    }

    /** Players in a scene are hidden; the character model draws them with their skin. */
    public static boolean hidesPlayer(net.minecraft.world.entity.Entity entity) {
        if (!(entity instanceof net.minecraft.world.entity.player.Player player)) return false;
        if (player.getVehicle() instanceof GirlEntity girl && !girl.isFlightRide()) return true;
        if (goblinRigReplaces(player)) return true;
        // A transformed player is drawn as her character: hide the body, held items and all.
        if (!player.isInvisible() || Minecraft.getInstance().level == null) return false;
        for (net.minecraft.world.entity.Entity other : Minecraft.getInstance().level.entitiesForRendering()) {
            if (other instanceof GirlEntity girl && girl.isPlayerForm() && player.getUUID().equals(girl.getOwnerId())) return true;
        }
        return false;
    }

    /**
     * A player who carries a goblin (in their hands, on the shoulder, or caught): the goblin's own player rig stands in for them,
     * with their skin (the original cancelled the player's render for this). Throwing is the exception: the player is drawn normally.
     */
    public static boolean goblinRigReplaces(net.minecraft.world.entity.Entity entity) {
        return carriedGoblinClip(entity, true) != null;
    }

    /** A player who holds a goblin in their hands (picked up or caught): no first-person hand, the rig's arms do the holding. */
    public static boolean goblinInHands(net.minecraft.world.entity.Entity entity) {
        String clip = carriedGoblinClip(entity, false);
        return clip != null;
    }

    private static String carriedGoblinClip(net.minecraft.world.entity.Entity entity, boolean includeShoulder) {
        if (!(entity instanceof net.minecraft.world.entity.player.Player player)) return null;
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return null;
        for (net.minecraft.world.entity.Entity other : client.level.entitiesForRendering()) {
            if (other instanceof GirlEntity girl && girl.girlType() == com.trolmastercard.sexmod.GirlType.GOBLIN && player.getUUID().equals(girl.carrierId())) {
                String clip = girl.actionClip();
                if (clip.startsWith("pick_up") || clip.startsWith("catch_") || (includeShoulder && clip.startsWith("shoulder"))) return clip;
            }
        }
        return null;
    }

    /** In first person the local player's own proxy character is hidden, or the camera would sit inside her head. */
    public static boolean hidesOwnProxy(net.minecraft.world.entity.Entity entity) {
        if (!(entity instanceof GirlEntity girl) || !girl.isPlayerForm()) return false;
        Minecraft client = Minecraft.getInstance();
        return client.player != null && client.player.getUUID().equals(girl.getOwnerId())
                && client.options.getCameraType().isFirstPerson();
    }
}
