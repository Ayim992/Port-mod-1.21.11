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
            if (!this.girl.isFollower()) return false;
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
            this.girl.setSprinting(false);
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
            this.girl.setSprinting(speed > 1.25);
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
            if ("bowcharge".equals(this.girl.actionClip())) this.girl.setActionClip("");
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
                    this.girl.playAttackClip();
                    this.girl.doHurtTarget(level, victim);
                }
            } else if (!bow.isEmpty() && distance > 6.0 && this.girl.hasLineOfSight(victim)) {
                this.girl.getNavigation().stop();
                if (this.bowTimer == 0) this.girl.setActionClip("bowcharge");
                if (++this.bowTimer >= 32) {
                    this.bowTimer = -20;
                    this.girl.setActionClip("");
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
            return this.girl.isFollower() && this.girl.isReturningHome() && this.girl.home() != null && !this.girl.hasOwner() && !this.girl.inScene();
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

    /** The slime girl moves by hopping, as in the original. */
    public static final class SlimeHop extends Goal {
        private final GirlEntity girl;
        private int cooldown = 20;

        public SlimeHop(GirlEntity girl) {
            this.girl = girl;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            if (this.girl.girlType() != com.trolmastercard.sexmod.GirlType.SLIME || this.girl.hasOwner() || this.girl.inScene()) return false;
            return this.girl.onGround() && --this.cooldown <= 0;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            this.cooldown = 22 + this.girl.getRandom().nextInt(8);
            float yaw = this.girl.slimeHopYaw();
            double radians = Math.toRadians(yaw);
            this.girl.setYRot(yaw);
            this.girl.setYHeadRot(yaw);
            this.girl.setDeltaMovement(-Math.sin(radians) * 0.3, 0.45, Math.cos(radians) * 0.3);
            this.girl.hurtMarked = true;
        }
    }

    /** Luna, when nobody owns her, wanders to the water after a while and fishes. */
    /**
     * Ellie, when nobody has her: after a long idle she walks to the side of a bed nearby and sits down on it (the original's sit-down
     * flow: "sitdown" for 109 ticks, then "sitdownidle", with her "come to mommy" line for a player who comes near). A hit, a scene or a
     * master ends it.
     */
    public static final class EllieSit extends Goal {
        private static final int IDLE_NEEDED = 2400;
        private static final int SIT_TICKS = 1800;
        private static final int DOWN_TICKS = 109;
        private final GirlEntity girl;
        private com.trolmastercard.sexmod.GirlBeds.@Nullable Spot spot;
        private int timeout;
        private int seated;
        private boolean greeted;

        public EllieSit(GirlEntity girl) {
            this.girl = girl;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.girl.girlType() != com.trolmastercard.sexmod.GirlType.ELLIE || this.girl.hasOwner() || this.girl.isReturningHome() || this.girl.inScene() || this.girl.isPlayerForm()) return false;
            this.girl.bedIdle += 2;
            if (this.girl.bedIdle < IDLE_NEEDED) return false;
            var found = com.trolmastercard.sexmod.GirlBeds.find(this.girl.level(), this.girl.blockPosition(), com.trolmastercard.sexmod.GirlBeds.Rule.ANY);
            if (found.spot() == null) {
                this.girl.bedIdle = IDLE_NEEDED / 2;
                return false;
            }
            this.spot = found.spot();
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return this.spot != null && !this.girl.hasOwner() && !this.girl.inScene() && this.girl.hurtTime == 0 && (this.seated > 0 ? this.seated < SIT_TICKS : this.timeout > 0);
        }

        @Override
        public void start() {
            this.timeout = 600;
            this.seated = 0;
            this.greeted = false;
            this.girl.getNavigation().moveTo(this.spot.stand().x, this.spot.stand().y, this.spot.stand().z, 0.35);
        }

        @Override
        public void tick() {
            if (this.spot == null) return;
            if (this.seated == 0) {
                this.timeout--;
                // she walks to the bed (trying again now and then) and, like the bed walk of the scenes, settles on the exact spot
                // once she is close or has been at it for 200 ticks
                double away = this.girl.position().distanceToSqr(this.spot.stand());
                if (away > 2.5 && this.timeout > 400) {
                    if (this.timeout % 40 == 0) this.girl.getNavigation().moveTo(this.spot.stand().x, this.spot.stand().y, this.spot.stand().z, 0.35);
                    return;
                }
                this.girl.getNavigation().stop();
                this.girl.setPos(this.spot.stand());
                this.girl.setYRot(this.spot.yaw());
                this.girl.yBodyRot = this.spot.yaw();
                this.girl.setYHeadRot(this.spot.yaw());
                this.seated = 1;
                this.girl.setActionClip("sitdown", DOWN_TICKS);
                return;
            }
            this.seated++;
            this.girl.getNavigation().stop();
            this.girl.setDeltaMovement(this.girl.getDeltaMovement().multiply(0.0, 1.0, 0.0));
            if (this.seated == DOWN_TICKS + 2) this.girl.setActionClip("sitdownidle");
            if (!this.greeted && this.seated > DOWN_TICKS && this.girl.level().getNearestPlayer(this.girl, 6.0) != null) {
                this.greeted = true;
                this.girl.say("ellie.dialogue.cometomommy");
            }
        }

        @Override
        public void stop() {
            if (this.seated > 0) this.girl.setActionClip("");
            this.spot = null;
            this.seated = 0;
            this.girl.bedIdle = 0;
            this.girl.getNavigation().stop();
        }

        public boolean sitting() {
            return this.seated > 0;
        }
    }

    public static final class LunaFishing extends Goal {
        private static final int IDLE_NEEDED = 1200;
        private final GirlEntity girl;
        private net.minecraft.core.@Nullable BlockPos shore;
        private net.minecraft.core.@Nullable BlockPos water;
        private int timeout;
        private boolean casting;

        public LunaFishing(GirlEntity girl) {
            this.girl = girl;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.girl.girlType() != com.trolmastercard.sexmod.GirlType.LUNA || this.girl.hasOwner() || this.girl.isReturningHome() || this.girl.inScene()) {
                return false;
            }
            this.girl.fishingIdle += 2;
            if (this.girl.fishingIdle < IDLE_NEEDED) return false;
            if (!this.findSpot()) {
                this.girl.fishingIdle = IDLE_NEEDED / 2;
                return false;
            }
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return this.shore != null && !this.girl.hasOwner() && !this.girl.inScene() && this.timeout > 0;
        }

        @Override
        public void start() {
            this.timeout = 600;
            this.casting = false;
            this.girl.getNavigation().moveTo(this.shore.getX() + 0.5, this.shore.getY(), this.shore.getZ() + 0.5, 0.8);
        }

        @Override
        public void stop() {
            this.shore = null;
            this.water = null;
            this.girl.getNavigation().stop();
        }

        private boolean findSpot() {
            var level = this.girl.level();
            var origin = this.girl.blockPosition();
            double best = Double.MAX_VALUE;
            this.shore = null;
            for (int dx = -10; dx <= 10; dx++) {
                for (int dz = -10; dz <= 10; dz++) {
                    for (int dy = -3; dy <= 2; dy++) {
                        var pos = origin.offset(dx, dy, dz);
                        if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) continue;
                        if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)) continue;
                        for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                            var side = pos.below().relative(direction);
                            if (level.getFluidState(side).is(net.minecraft.tags.FluidTags.WATER) && level.getBlockState(side.above()).isAir()) {
                                double distance = origin.distSqr(pos);
                                if (distance < best) {
                                    best = distance;
                                    this.shore = pos;
                                    this.water = side;
                                }
                            }
                        }
                    }
                }
            }
            return this.shore != null;
        }

        @Override
        public void tick() {
            this.timeout--;
            if (this.casting || this.shore == null || this.water == null) return;
            if (this.girl.blockPosition().distSqr(this.shore) > 2.0) return;
            this.casting = true;
            this.girl.getNavigation().stop();
            double dx = this.water.getX() + 0.5 - this.girl.getX();
            double dz = this.water.getZ() + 0.5 - this.girl.getZ();
            float yaw = (float)(Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
            this.girl.setYRot(yaw);
            this.girl.setYHeadRot(yaw);
            if (!(this.girl.level() instanceof ServerLevel level)) return;
            ItemStack rod = new ItemStack(com.trolmastercard.sexmod.Main.LUNA_ROD.get());
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, this.water.getCenter())
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL, rod)
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.FISHING);
            var loot = level.getServer().reloadableRegistries().getLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.FISHING).getRandomItems(params);
            boolean food = loot.stream().anyMatch(stack -> stack.has(net.minecraft.core.component.DataComponents.FOOD));
            java.util.List<String> stages = food ? java.util.List.of("start_fishing", "idle_fishing", "eat_fishing") : java.util.List.of("start_fishing", "idle_fishing");
            this.girl.beginScript("fishing", stages, () -> {
                if (!food) {
                    for (ItemStack stack : loot) this.girl.spawnAtLocation(level, stack);
                }
                this.girl.fishingIdle = 0;
            });
        }
    }
}
