package com.trolmastercard.sexmod;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The slime girl's offspring: a harmless slime blob that grows up into a new slime girl after 8400 ticks
 * (the original's WildSlimeEntity).
 */
public class WildSlime extends Slime {
    public static final int MATURITY_TICKS = 8400;

    private int age;

    public WildSlime(EntityType<? extends Slime> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        // Vanilla's slime goals are package-private; the offspring simply hops about.
        this.goalSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.FloatGoal(this));
        this.goalSelector.addGoal(5, new net.minecraft.world.entity.ai.goal.Goal() {
            private int cooldown = 20;

            {
                this.setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.JUMP));
            }

            @Override
            public boolean canUse() {
                return WildSlime.this.onGround() && --this.cooldown <= 0;
            }

            @Override
            public void start() {
                this.cooldown = 25 + WildSlime.this.getRandom().nextInt(25);
                float yaw = WildSlime.this.getRandom().nextFloat() * 360.0F;
                double radians = Math.toRadians(yaw);
                WildSlime.this.setYRot(yaw);
                WildSlime.this.setDeltaMovement(-Math.sin(radians) * 0.25, 0.42, Math.cos(radians) * 0.25);
                WildSlime.this.hurtMarked = true;
            }

            @Override
            public boolean canContinueToUse() {
                return false;
            }
        });
    }

    @Override
    protected boolean isDealsDamage() {
        return false;
    }

    @Override
    public void playerTouch(Player player) {
        // friendly: never attacks
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    public int age() {
        return this.age;
    }

    public void setAge(int age) {
        this.age = age;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            if (this.age > 5880 && this.age % 10 == 0) this.level().addParticle(ParticleTypes.HAPPY_VILLAGER, this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0.0, 0.0, 0.0);
            this.age++;
            return;
        }
        if (++this.age >= MATURITY_TICKS && this.level() instanceof ServerLevel level) this.matureInto(level);
    }

    private void matureInto(ServerLevel level) {
        GirlEntity girl = Main.GIRLS.get(GirlType.SLIME).get().create(level, EntitySpawnReason.CONVERSION);
        if (girl == null) return;
        girl.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
        level.addFreshEntity(girl);
        level.playSound(null, this.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 1.0F, 1.0F);
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Age", this.age);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.age = input.getIntOr("Age", 0);
        this.setSize(1, true);
    }
}
