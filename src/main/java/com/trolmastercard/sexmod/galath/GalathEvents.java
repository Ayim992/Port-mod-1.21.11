package com.trolmastercard.sexmod.galath;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.NpcRequests;
import com.trolmastercard.sexmod.item.GalathCoinItem;
import com.trolmastercard.sexmod.registry.ModComponents.GalathSoul;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import org.jspecify.annotations.Nullable;

/**
 * Where Galath turns up in the world: wild ones replace some natural wither skeleton and blaze spawns (the Nether), and a
 * master carrying her coin can have her waiting at his bedside in the morning, where she asks before anything happens.
 */
@EventBusSubscriber(modid = Main.MODID)
public final class GalathEvents {
    /** One natural wither skeleton or blaze spawn in this many becomes a wild Galath. */
    public static final int SPAWN_ODDS = 25;
    private static final double LONELY_RADIUS = 96.0;

    private GalathEvents() {}

    @SubscribeEvent
    public static void replaceNaturalSpawn(FinalizeSpawnEvent event) {
        if (event.getSpawnType() != EntitySpawnReason.NATURAL) return;
        Mob mob = event.getEntity();
        if (!(mob instanceof WitherSkeleton) && !(mob instanceof Blaze)) return;
        if (!(event.getLevel().getLevel() instanceof ServerLevel level) || level.getRandom().nextInt(SPAWN_ODDS) != 0) return;
        AABB around = new AABB(event.getX(), event.getY(), event.getZ(), event.getX(), event.getY(), event.getZ()).inflate(LONELY_RADIUS);
        if (!level.getEntitiesOfClass(GirlEntity.class, around, girl -> girl.girlType() == GirlType.GALATH && !girl.hasOwner()).isEmpty()) return;
        GirlEntity galath = Main.GIRLS.get(GirlType.GALATH).get().create(level, EntitySpawnReason.NATURAL);
        if (galath == null) return;
        event.setSpawnCancelled(true);
        galath.snapTo(event.getX(), event.getY(), event.getZ(), level.getRandom().nextFloat() * 360.0F, 0.0F);
        level.addFreshEntity(galath);
    }

    /** The master wakes up in the morning: Galath waits beside the bed and asks. */
    @SubscribeEvent
    public static void onWake(PlayerWakeUpEvent event) {
        if (event.wakeImmediately() || !(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) return;
        if (!level.isBrightOutside() || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
        GalathSoul soul = boundCoin(player);
        if (soul == null) return;
        BlockPos bedside = findBedside(level, player);
        if (bedside == null) {
            player.displayClientMessage(Component.translatable("msg.sexmod.galath_bed_space"), false);
            return;
        }
        GirlEntity galath = GalathCoinItem.summoned(level, player.getUUID());
        if (galath != null && (galath.inScene() || galath.isFlightRide() || galath.isParalyzed())) return;
        Vec3 at = Vec3.atBottomCenterOf(bedside);
        float yaw = (float)(Math.atan2(player.getZ() - at.z, player.getX() - at.x) * 180.0 / Math.PI) - 90.0F;
        if (galath == null) {
            galath = Main.GIRLS.get(GirlType.GALATH).get().create(level, EntitySpawnReason.MOB_SUMMONED);
            if (galath == null) return;
            galath.setOwner(player.getUUID());
            galath.setHealth(Math.max(soul.health(), galath.getMaxHealth() * 0.3F));
            galath.snapTo(at.x, at.y, at.z, yaw, 0.0F);
            level.addFreshEntity(galath);
        } else {
            galath.teleportTo(at.x, at.y, at.z);
            galath.setYRot(yaw);
        }
        galath.setYHeadRot(yaw);
        galath.yBodyRot = yaw;
        player.displayClientMessage(Component.translatable("msg.sexmod.galath_morning"), true);
        NpcRequests.ask(player, galath, "bed");
    }

    private static @Nullable GalathSoul boundCoin(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            GalathSoul soul = GalathCoinItem.soul(stack);
            if (stack.is(Main.GALATH_COIN.get()) && soul != null && soul.owner().equals(player.getUUID())) return soul;
        }
        return null;
    }

    /** A spot beside the bed with room for her: two blocks of air above solid ground, within two blocks of the player. */
    public static @Nullable BlockPos findBedside(ServerLevel level, ServerPlayer player) {
        BlockPos origin = player.blockPosition();
        for (int radius = 1; radius <= 2; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    BlockPos pos = origin.offset(dx, 0, dz);
                    if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                            && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                            && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                            && !level.getBlockState(pos).liquid()) {
                        return pos;
                    }
                }
            }
        }
        return null;
    }
}
