package com.trolmastercard.sexmod.galath;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.Main;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Manglelie's behaviour. A wild one runs from players, unless a Galath who has none is near: then she runs to her and is adopted
 * (the hug), and from then on rides on her head and takes no damage of her own. All her hits go to her mommy.
 */
public final class MangBrain {
    public static final double SEEK_RANGE = 15.0;
    public static final double HUG_RANGE = 3.65;
    public static final double FLEE_RANGE = 20.0;
    private static final int ORPHAN_TICKS = 60;
    /** Her seat on Galath's head (the model's "mangPos" bone: 24.8 pixels up). */
    public static final double SEAT_HEIGHT = 1.55;

    private final GirlEntity mang;
    private int orphaned;
    private boolean scared;

    public MangBrain(GirlEntity mang) {
        this.mang = mang;
    }

    public boolean bound() {
        return this.mang.mommyId() != null;
    }

    /** She sits on her mommy and cannot be moved or clicked. */
    public boolean immobile() {
        return this.bound();
    }

    public boolean pickable() {
        return !this.bound();
    }

    public boolean scared() {
        return this.scared;
    }

    /** The adoption: she belongs to this Galath from now on. */
    public void adopt(GirlEntity galath) {
        this.mang.setMommy(galath.getUUID());
        this.mang.getNavigation().stop();
        this.mang.setActionClip("sit_on_galath");
        this.mang.noPhysics = true;
        this.mang.setNoGravity(true);
        this.scared = false;
    }

    /** Hits on her go to her mommy; returns true when the hit is hers after all (the void still kills her). */
    public boolean hurt(ServerLevel level, DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        UUID mommy = this.mang.mommyId();
        if (mommy != null && level.getEntity(mommy) instanceof GirlEntity galath && galath.isAlive()) {
            galath.hurtServer(level, source, amount);
        }
        return false;
    }

    public void tick(ServerLevel level) {
        UUID mommy = this.mang.mommyId();
        if (mommy != null) {
            this.tickBound(level, mommy);
            return;
        }
        this.tickWild(level);
    }

    private void tickBound(ServerLevel level, UUID mommy) {
        if (!(level.getEntity(mommy) instanceof GirlEntity galath) || !galath.isGalath() || galath.isRemoved()) {
            if (++this.orphaned > ORPHAN_TICKS) {
                Main.LOGGER.warn("A Manglelie lost her mommy; removing her");
                this.mang.discard();
            }
            return;
        }
        this.orphaned = 0;
        this.mang.noPhysics = true;
        this.mang.setNoGravity(true);
        if (!"sit_on_galath".equals(this.mang.actionClip())) this.mang.setActionClip("sit_on_galath");
        this.mang.setPos(galath.getX(), galath.getY() + SEAT_HEIGHT, galath.getZ());
        this.mang.setYRot(galath.getYRot());
        this.mang.yBodyRot = galath.yBodyRot;
        this.mang.setYHeadRot(galath.getYHeadRot());
        this.mang.setDeltaMovement(Vec3.ZERO);
    }

    private void tickWild(ServerLevel level) {
        this.mang.noPhysics = false;
        if (this.mang.tickCount % 10 != 0) return;
        GirlEntity galath = this.nearestFreeGalath(level);
        if (galath != null) {
            this.setScared(false);
            this.mang.setActionClip("running");
            this.mang.getNavigation().moveTo(galath, 1.0);
            if (this.mang.distanceTo(galath) <= HUG_RANGE) galath.galathBrain().hugMang(this.mang);
            return;
        }
        if ("running".equals(this.mang.actionClip())) this.mang.setActionClip("");
        // players frighten her, unless a Galath who has a master is around
        Player player = level.getNearestPlayer(this.mang, FLEE_RANGE);
        if (player != null && !this.protectedByMaster(level)) {
            Vec3 away = this.mang.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
            Vec3 goal = away.lengthSqr() < 1.0E-4 ? this.mang.position().add(1.0, 0.0, 0.0) : this.mang.position().add(away.normalize().scale(10.0));
            this.setScared(this.mang.getNavigation().moveTo(goal.x, goal.y, goal.z, player.distanceTo(this.mang) < 8.0F ? 1.2 : 1.0));
        } else {
            this.setScared(false);
        }
    }

    private void setScared(boolean scared) {
        if (this.scared == scared) return;
        this.scared = scared;
        if ("scared_run".equals(this.mang.actionClip()) || scared) this.mang.setActionClip(scared ? "scared_run" : "");
    }

    private boolean protectedByMaster(ServerLevel level) {
        for (GirlEntity girl : level.getEntitiesOfClass(GirlEntity.class, this.mang.getBoundingBox().inflate(FLEE_RANGE), other -> other.isGalath() && other.hasOwner())) {
            if (girl.isAlive()) return true;
        }
        return false;
    }

    /** The nearest Galath on the ground within 15 blocks who has no Mang yet (a wild one, or one whose master has none with her). */
    private @Nullable GirlEntity nearestFreeGalath(ServerLevel level) {
        GirlEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (GirlEntity girl : level.getEntitiesOfClass(GirlEntity.class, this.mang.getBoundingBox().inflate(SEEK_RANGE), other -> other.isGalath() && !other.isPlayerForm())) {
            if (girl.hasMang() || girl.isParalyzed() || girl.isFlightRide() || girl.inScene() || !girl.galathBrain().grounded() || !girl.isAlive()) continue;
            double distance = girl.distanceToSqr(this.mang);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = girl;
            }
        }
        return best;
    }
}
