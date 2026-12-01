package com.trolmastercard.sexmod.ai;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlInventory;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** The companion behaviour of the original GirlFollowGoal, split into a follow goal and a combat goal. */
public final class CompanionGoals {
    private CompanionGoals() {}

    /** Walks after the owner (faster when they sprint or are far away) and teleports if left behind. */
    public static final class Follow extends Goal {
        private final GirlEntity girl;
        private @Nullable Player owner;
        private int recalc;

        public Follow(GirlEntity girl) {
            this.girl = girl;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!this.girl.isCompanion()) return false;
            Player player = this.girl.getOwnerPlayer();
            if (player == null || player.isSpectator() || this.girl.isDowned() || this.girl.inScene()) return false;
            if (this.girl.distanceToSqr(player) < 9.0) return false;
            this.owner = player;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return this.owner != null && this.owner.isAlive() && !this.girl.isDowned() && !this.girl.inScene()
                    && this.girl.distanceToSqr(this.owner) > 4.0;
        }

        @Override
        public void start() {
            this.recalc = 0;
        }

        @Override
        public void stop() {
            this.owner = null;
            this.girl.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (this.owner == null) return;
            this.girl.getLookControl().setLookAt(this.owner, 10.0F, this.girl.getMaxHeadXRot());
            if (--this.recalc > 0) return;
            this.recalc = 10;
            double distance = Math.sqrt(this.girl.distanceToSqr(this.owner));
            double speed = (this.owner.isSprinting() ? 1.3 : 1.0) + Math.floor(distance / 5.0) * 0.2;
            if (this.girl.isInWater()) speed *= 1.5;
            boolean moving = this.girl.getNavigation().moveTo(this.owner, speed);
            if (distance > 24.0 || (!moving && distance > 12.0)) this.teleportNearOwner();
        }

        private void teleportNearOwner() {
            for (int attempt = 0; attempt < 20; attempt++) {
                double x = this.owner.getX() + this.girl.getRandom().nextInt(7) - 3;
                double z = this.owner.getZ() + this.girl.getRandom().nextInt(7) - 3;
                if (this.girl.randomTeleport(x, this.owner.getY(), z, true)) {
                    this.girl.getNavigation().stop();
                    return;
                }
            }
            this.girl.teleportTo(this.owner.getX(), this.owner.getY(), this.owner.getZ());
        }
    }

    /** Attacks hostile mobs and whatever hurt the girl or her owner: sword up close, bow from range. */
    public static final class Combat extends Goal {
        private final GirlEntity girl;
        private @Nullable LivingEntity target;
        private int attackTimer;
        private int bowTimer;
        private int scanCooldown;

        public Combat(GirlEntity girl) {
            this.girl = girl;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean valid(@Nullable LivingEntity candidate, Player owner) {
            if (candidate == null || !candidate.isAlive() || candidate == this.girl || candidate == owner) return false;
            if (candidate instanceof GirlEntity || candidate instanceof Player) return false;
            if (!(candidate instanceof Mob)) return false;
            if (this.girl.distanceTo(owner) > 16.0F || this.girl.distanceTo(candidate) > 20.0F) return false;
            return candidate instanceof Enemy || candidate.getLastHurtByMob() == this.girl || candidate.getLastHurtByMob() == owner;
        }

        @Override
        public boolean canUse() {
            if (!this.girl.isCompanion()) return false;
            Player owner = this.girl.getOwnerPlayer();
            if (owner == null || this.girl.isDowned() || this.girl.inScene()) return false;
            // canUse() only runs every other tick (and only on ticks where tickCount + id is even), so count calls.
            if (--this.scanCooldown > 0) return false;
            this.scanCooldown = 5;
            LivingEntity found = null;
            for (LivingEntity candidate : new LivingEntity[] {this.girl.getLastHurtByMob(), owner.getLastHurtByMob(), owner.getLastHurtMob()}) {
                if (this.valid(candidate, owner)) {
                    found = candidate;
                    break;
                }
            }
            if (found == null) {
                AABB box = this.girl.getBoundingBox().inflate(10.0, 3.0, 10.0);
                double best = Double.MAX_VALUE;
                for (Mob mob : this.girl.level().getEntitiesOfClass(Mob.class, box, mob -> mob instanceof Enemy)) {
                    double distance = this.girl.distanceToSqr(mob);
                    if (distance < best && this.valid(mob, owner)) {
                        best = distance;
                        found = mob;
                    }
                }
            }
            this.target = found;
            return found != null;
        }

        @Override
        public boolean canContinueToUse() {
            Player owner = this.girl.getOwnerPlayer();
            return owner != null && !this.girl.isDowned() && !this.girl.inScene() && this.valid(this.target, owner);
        }

        @Override
        public void start() {
            this.girl.setTarget(this.target);
            this.attackTimer = 0;
            this.bowTimer = 0;
        }

        @Override
        public void stop() {
            this.girl.setTarget(null);
            this.target = null;
            this.girl.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity victim = this.target;
            if (victim == null || !(this.girl.level() instanceof ServerLevel level)) return;
            this.girl.getLookControl().setLookAt(victim, 30.0F, 30.0F);
            double distance = this.girl.distanceTo(victim);
            ItemStack bow = this.girl.inventory().getItem(GirlInventory.BOW);
            if (distance < 2.2) {
                this.girl.getNavigation().stop();
                if (--this.attackTimer <= 0) {
                    this.attackTimer = 20;
                    this.girl.swing(InteractionHand.MAIN_HAND);
                    this.girl.doHurtTarget(level, victim);
                }
            } else if (!bow.isEmpty() && distance > 6.0 && this.girl.hasLineOfSight(victim)) {
                this.girl.getNavigation().stop();
                if (++this.bowTimer >= 32) {
                    this.bowTimer = -20;
                    this.shoot(level, victim, bow);
                }
            } else {
                this.girl.getNavigation().moveTo(victim, distance < 4.0 ? 0.8 : 1.1);
            }
        }

        private void shoot(ServerLevel level, LivingEntity victim, ItemStack bow) {
            AbstractArrow arrow = ProjectileUtil.getMobArrow(this.girl, new ItemStack(Items.ARROW), 1.0F, bow);
            double dx = victim.getX() - this.girl.getX();
            double dy = victim.getY(0.3333) - arrow.getY();
            double dz = victim.getZ() - this.girl.getZ();
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            arrow.shoot(dx, dy + horizontal * 0.2, dz, 1.6F, 14 - level.getDifficulty().getId() * 4);
            this.girl.playSound(SoundEvents.SKELETON_SHOOT, 1.0F, 1.0F / (this.girl.getRandom().nextFloat() * 0.4F + 0.8F));
            level.addFreshEntity(arrow);
        }
    }

    /** After "stop following" the girl walks back to her home. */
    public static final class GoHome extends Goal {
        private final GirlEntity girl;
        private int timeout;

        public GoHome(GirlEntity girl) {
            this.girl = girl;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.girl.isCompanion() && this.girl.isReturningHome() && this.girl.home() != null && !this.girl.hasOwner() && !this.girl.inScene();
        }

        @Override
        public boolean canContinueToUse() {
            return this.canUse() && this.timeout > 0 && this.girl.blockPosition().distSqr(this.girl.home()) > 6.0;
        }

        @Override
        public void start() {
            this.timeout = 1200;
        }

        @Override
        public void stop() {
            this.girl.setReturningHome(false);
            this.girl.getNavigation().stop();
        }

        @Override
        public void tick() {
            this.timeout--;
            var home = this.girl.home();
            if (home == null) return;
            if (this.girl.getNavigation().isDone()) this.girl.getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.9);
        }
    }
}
