package com.trolmastercard.sexmod.galath;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.Main;
import net.minecraft.core.BlockPos;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Galath's energy ball (the original DragonEntity): flies straight with dragon-breath particles. A player hit turns
 * it around ("charging") and, if it reaches Galath, knocks her out; arrows destroy it; it hurts whatever else it hits.
 */
public class EnergyBall extends Projectile {
    private static final double RETURN_SPEED = 0.9;
    private @Nullable UUID galath;
    private boolean reflected;
    private int life;

    public EnergyBall(EntityType<? extends EnergyBall> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void launch(GirlEntity from, Vec3 direction) {
        this.galath = from.getUUID();
        this.setOwner(from);
        this.setDeltaMovement(direction);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {}

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity instanceof EnergyBall || !super.canHitEntity(entity)) return false;
        if (entity instanceof Player player && (player.isCreative() || player.isSpectator())) return false;
        if (entity.getUUID().equals(this.galath)) return this.reflected;
        return !(entity instanceof GirlEntity girl && !this.reflected && girl.hasOwner());
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public float getPickRadius() {
        return 0.35F;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.reflected && this.level() instanceof ServerLevel level && level.getEntity(this.galath) instanceof GirlEntity target) {
            // A ball sent back homes in on the one who threw it.
            Vec3 want = target.getBoundingBox().getCenter().subtract(this.position()).normalize().scale(RETURN_SPEED);
            this.setDeltaMovement(this.getDeltaMovement().lerp(want, 0.4));
        }
        Vec3 motion = this.getDeltaMovement();
        if (!this.level().isClientSide()) {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) this.hitTargetOrDeflectSelf(hit);
            if (this.isRemoved()) return;
            if (++this.life > (this.reflected ? 100 : 200)) {
                this.discard();
                return;
            }
        } else {
            this.level().addParticle(net.minecraft.core.particles.PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0F), this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
        }
        this.setPos(this.position().add(motion));
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof AbstractArrow arrow) {
            arrow.discard();
            this.discard();
            return true;
        }
        if (source.getEntity() instanceof Player attacker && level.getEntity(this.galath) instanceof GirlEntity target) {
            this.reflected = true;
            this.life = 0;
            this.setOwner(attacker);
            this.setDeltaMovement(target.getBoundingBox().getCenter().subtract(this.position()).normalize().scale(RETURN_SPEED));
            return true;
        }
        return false;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (!(this.level() instanceof ServerLevel level)) return;
        Entity hit = result.getEntity();
        if (hit instanceof GirlEntity girl && girl.getUUID().equals(this.galath) && this.reflected) {
            girl.galathBrain().knockOut(this.position());
            level.explode(this, this.getX(), this.getY(), this.getZ(), 1.0F, Level.ExplosionInteraction.NONE);
            this.discard();
            return;
        }
        if (hit instanceof LivingEntity living && !(hit instanceof GirlEntity)) {
            living.hurtServer(level, level.damageSources().magic(), 6.0F);
        }
        level.explode(this, this.getX(), this.getY(), this.getZ(), 2.0F, Level.ExplosionInteraction.NONE);
        this.discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        if (!(this.level() instanceof ServerLevel level)) return;
        Vec3 landing = Vec3.atBottomCenterOf(result.getBlockPos().relative(result.getDirection()));
        if (!this.reflected && level.getEntity(this.galath) instanceof GirlEntity girl && girl.galathBrain().spawnGuardNear(landing)) {
            this.discard();
            return;
        }
        level.explode(this, this.getX(), this.getY(), this.getZ(), 2.0F, Level.ExplosionInteraction.NONE);
        scorch(level, landing);
        this.discard();
    }

    /** A few flames of the inert kind where the ball burst on the ground: they set things alight but never spread. */
    private static void scorch(ServerLevel level, Vec3 at) {
        BlockPos center = BlockPos.containing(at);
        for (int attempt = 0; attempt < 6; attempt++) {
            BlockPos pos = center.offset(level.getRandom().nextInt(5) - 2, level.getRandom().nextInt(2) - 1, level.getRandom().nextInt(5) - 2);
            if (level.getBlockState(pos).isAir() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)) {
                level.setBlockAndUpdate(pos, Main.INERT_FIRE.get().defaultBlockState());
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Reflected", this.reflected);
        output.putInt("Life", this.life);
        if (this.galath != null) output.putString("Galath", this.galath.toString());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.reflected = input.getBooleanOr("Reflected", false);
        this.life = input.getIntOr("Life", 0);
        String id = input.getStringOr("Galath", "");
        if (!id.isEmpty()) this.galath = UUID.fromString(id);
    }
}
