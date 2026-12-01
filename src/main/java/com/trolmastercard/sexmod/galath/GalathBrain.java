package com.trolmastercard.sexmod.galath;

import com.trolmastercard.sexmod.AnimationIndex;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.item.GalathCoinItem;
import com.trolmastercard.sexmod.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Galath's behaviour (the original's flight state machine). A wild Galath fights players with glides, energy balls
 * (which raise wither-skeleton guards) and a sword dash; once her health runs out, or her own energy ball is sent back
 * at her, she is knocked out and yields. A tamed Galath follows, fights hostile mobs for her master, gives rides and can
 * be sent back into her coin.
 * Not ported: the original's pounce attack and the paralysis-then-"corrupt" taming scene.
 */
public final class GalathBrain {
    public enum State { IDLE, CHANGE_POSITION, SUMMON_SKELETON, ATTACK, KNOCKED_AIR, KNOCKED_GROUND, STAND_UP, DESUMMON }

    public static final int PARALYSIS_TICKS = 1200;
    public static final int MAX_BOOST_CHARGES = 3;
    private static final int ENGAGE_RANGE = 20;
    private static final int BOOST_TICKS = 43;
    private static final int BOOST_WINDUP = 13;
    private static final double BOOST_SPEED = 3.0;
    private static final int OWNER_GONE_TICKS = 60;

    private final GirlEntity galath;
    private State state = State.IDLE;
    private int ticks;
    private @Nullable UUID targetId;
    private final List<UUID> guards = new ArrayList<>();
    private boolean mirror;
    private @Nullable Vec3 glide;
    private int paralyzedTicks;
    private int boostTicks;
    private int boostCooldown;
    private int boostRegen;
    private double boostSpeed;
    private int ownerGone;
    private final ServerBossEvent bossBar = new ServerBossEvent(Component.translatable("entity.sexmod.galath"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);

    public GalathBrain(GirlEntity galath) {
        this.galath = galath;
        this.bossBar.setVisible(false);
    }

    public State state() {
        return this.state;
    }

    public boolean isIdle() {
        return this.state == State.IDLE;
    }

    /** True while she cannot steer herself (knocked out, or going back into her coin). */
    public boolean immobile() {
        return this.state == State.DESUMMON || this.galath.isParalyzed();
    }

    public boolean bossBarVisible() {
        return this.bossBar.isVisible();
    }

    public int guardCount() {
        return this.guards.size();
    }

    public void startSeenBy(ServerPlayer player) {
        this.bossBar.addPlayer(player);
    }

    public void stopSeenBy(ServerPlayer player) {
        this.bossBar.removePlayer(player);
    }

    public void onRemoved() {
        this.bossBar.removeAllPlayers();
        this.clearGuards();
    }

    /** She was saved while knocked out: wake up on the ground, still yielding. */
    public void restoreParalysis() {
        this.state = State.KNOCKED_GROUND;
        this.paralyzedTicks = 0;
        this.galath.setNoGravity(false);
        this.galath.setActionClip("knocked_out");
    }

    // --- per tick --------------------------------------------------------------------------------

    public void tick() {
        if (!(this.galath.level() instanceof ServerLevel level) || this.galath.isPlayerForm()) return;
        this.bossBar.setProgress(this.galath.getHealth() / this.galath.getMaxHealth());
        if (this.state == State.DESUMMON) {
            this.tickDesummon(level);
            return;
        }
        if (this.galath.isParalyzed()) {
            this.tickParalysis(level);
            return;
        }
        if (this.galath.hasOwner() && this.tickMaster(level)) return;
        if (this.galath.isFlightRide()) {
            this.tickRide(level);
            return;
        }
        if (this.galath.inScene() || this.galath.hasPendingBed()) return;
        LivingEntity target = this.resolveTarget(level);
        if (!this.guards.isEmpty() && this.galath.tickCount % 10 == 0) this.pruneGuards(level, target);
        boolean wildFight = !this.galath.hasOwner() && (target != null || this.galath.getHealth() < this.galath.getMaxHealth());
        this.bossBar.setVisible(wildFight);
        this.setSword(this.state == State.ATTACK);
        if (target == null) {
            if (this.state != State.IDLE) this.toIdle();
            return;
        }
        this.ticks++;
        this.faceTowards(target.position());
        switch (this.state) {
            case IDLE -> {
                this.galath.playSound(ModSounds.GIRLS_GALATH_DIALOG_DIALOG1.get(), 1.0F, 1.0F);
                this.begin(State.CHANGE_POSITION);
            }
            case CHANGE_POSITION -> this.tickGlide(target);
            case SUMMON_SKELETON -> this.tickSummon(level, target);
            case ATTACK -> this.tickAttack(level, target);
            default -> this.toIdle();
        }
    }

    /** Looks after the master: leaves with her if he is gone, hops closer when left behind. Returns true if she vanished. */
    private boolean tickMaster(ServerLevel level) {
        if (this.galath.inScene() && !this.galath.isFlightRide()) return false;
        Player owner = this.galath.getOwnerPlayer();
        if (owner == null || owner.isSpectator()) {
            if (++this.ownerGone > OWNER_GONE_TICKS) {
                this.deSummon();
                return true;
            }
            return false;
        }
        this.ownerGone = 0;
        if (!this.galath.isFlightRide() && this.galath.distanceToSqr(owner) > 100.0 * 100.0) {
            this.deSummon();
            return true;
        }
        return false;
    }

    private @Nullable LivingEntity resolveTarget(ServerLevel level) {
        if (this.targetId != null && level.getEntity(this.targetId) instanceof LivingEntity current && current.isAlive() && this.valid(current)
                && this.galath.distanceToSqr(current) < (ENGAGE_RANGE * 2.0) * (ENGAGE_RANGE * 2.0)) {
            return current;
        }
        this.targetId = null;
        if (this.galath.tickCount % 10 != 0) return null;
        AABB box = this.galath.getBoundingBox().inflate(this.galath.hasOwner() ? 7.0 : ENGAGE_RANGE);
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, box, this::valid)) {
            double distance = this.galath.distanceToSqr(candidate);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        if (best != null) this.targetId = best.getUUID();
        return best;
    }

    /** Wild: any player who is not in creative or spectator mode. Tamed: hostile mobs near her master. */
    private boolean valid(LivingEntity candidate) {
        if (candidate == this.galath || !candidate.isAlive()) return false;
        if (!this.galath.hasOwner()) {
            return candidate instanceof ServerPlayer player && isSurvival(player);
        }
        Player owner = this.galath.getOwnerPlayer();
        return owner != null && candidate instanceof Mob && candidate instanceof Enemy && !(candidate instanceof GirlEntity)
                && !(candidate instanceof com.trolmastercard.sexmod.WildSlime) && !this.guards.contains(candidate.getUUID())
                && candidate.distanceTo(owner) < 14.0F;
    }

    /** Survival and adventure players are fair game (the game mode itself is read, as creative flags can be faked). */
    private static boolean isSurvival(ServerPlayer player) {
        GameType mode = player.gameMode.getGameModeForPlayer();
        return mode == GameType.SURVIVAL || mode == GameType.ADVENTURE;
    }

    private void begin(State next) {
        this.state = next;
        this.ticks = 0;
        this.glide = null;
        switch (next) {
            case CHANGE_POSITION -> this.galath.setActionClip("idle_flying");
            case SUMMON_SKELETON -> {
                this.mirror = this.galath.getRandom().nextBoolean();
                this.galath.setActionClip(this.mirror ? "summon_skeletonMirrored" : "summon_skeleton");
            }
            case ATTACK -> this.galath.setActionClip("attack");
            default -> {}
        }
    }

    private void toIdle() {
        this.state = State.IDLE;
        this.ticks = 0;
        this.glide = null;
        this.galath.setActionClip("");
        this.setSword(false);
    }

    /** After a sword dash she cools down by gliding (the original collapses attack actions to CHANGE_POSITION); otherwise any other action. */
    private void next() {
        State finished = this.state;
        if (finished == State.ATTACK) {
            this.begin(State.CHANGE_POSITION);
            return;
        }
        List<State> options = new ArrayList<>(List.of(State.ATTACK, State.ATTACK, State.CHANGE_POSITION));
        if (!this.galath.hasOwner() && this.guards.size() < 2) options.add(State.SUMMON_SKELETON);
        options.remove(finished);
        this.begin(options.get(this.galath.getRandom().nextInt(options.size())));
    }

    private void setSword(boolean drawn) {
        ItemStack wanted = drawn ? new ItemStack(Items.IRON_SWORD) : ItemStack.EMPTY;
        if (!ItemStack.matches(this.galath.getItemBySlot(EquipmentSlot.MAINHAND), wanted)) this.galath.setItemSlot(EquipmentSlot.MAINHAND, wanted);
    }

    // --- actions ---------------------------------------------------------------------------------

    private void tickGlide(LivingEntity target) {
        if (this.glide == null) this.glide = this.pickGlidePoint(target);
        this.galath.getMoveControl().setWantedPosition(this.glide.x, this.glide.y, this.glide.z, 1.2);
        if (this.ticks > 50 || this.galath.position().distanceToSqr(this.glide) < 2.0) this.next();
    }

    private Vec3 pickGlidePoint(LivingEntity target) {
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = this.galath.getRandom().nextDouble() * Math.PI * 2.0;
            double radius = 6.0 + this.galath.getRandom().nextDouble() * 3.0;
            Vec3 point = new Vec3(target.getX() + Math.cos(angle) * radius, target.getY() + 2.0 + this.galath.getRandom().nextDouble() * 3.0, target.getZ() + Math.sin(angle) * radius);
            AABB box = this.galath.getBoundingBox().move(point.subtract(this.galath.position()));
            if (this.galath.level().noCollision(this.galath, box)) return point;
        }
        return target.position().add(0.0, 4.0, 0.0);
    }

    private void tickSummon(ServerLevel level, LivingEntity target) {
        this.galath.setDeltaMovement(this.galath.getDeltaMovement().scale(0.5));
        if (this.ticks == 30) {
            this.galath.playSound(ModSounds.GIRLS_GALATH_AAA_AAA0.get(), 1.0F, 1.0F);
            for (int i = 0; i < 2; i++) {
                EnergyBall ball = Main.ENERGY_BALL.get().create(level, EntitySpawnReason.MOB_SUMMONED);
                if (ball == null) continue;
                double side = (i == 0 ? 1.0 : -1.0) * (this.mirror ? -0.8 : 0.8);
                double yaw = Math.toRadians(this.galath.getYRot());
                Vec3 from = this.galath.position().add(-Math.cos(yaw) * side, 2.4, -Math.sin(yaw) * side);
                ball.setPos(from);
                Vec3 aim = target.getEyePosition().subtract(from).normalize().scale(0.4);
                Vec3 spread = new Vec3(this.galath.getRandom().nextGaussian(), this.galath.getRandom().nextGaussian() * 0.5, this.galath.getRandom().nextGaussian()).scale(0.05);
                ball.launch(this.galath, aim.add(spread));
                level.addFreshEntity(ball);
            }
        }
        if (this.ticks >= 45) this.next();
    }

    private void tickAttack(ServerLevel level, LivingEntity target) {
        if (this.ticks >= 24 && this.ticks < 32) {
            Vec3 goal = target.position().add(target.position().subtract(this.galath.position()).multiply(1.0, 0.0, 1.0).normalize().scale(2.5)).add(0.0, target.getBbHeight() * 0.5, 0.0);
            this.galath.setDeltaMovement(goal.subtract(this.galath.position()).scale(0.25));
        } else if (this.ticks < 24) {
            this.galath.setDeltaMovement(this.galath.getDeltaMovement().scale(0.6));
        }
        if ((this.ticks == 36 || this.ticks == 40) && this.galath.distanceToSqr(target) < 16.0) {
            target.invulnerableTime = 0;
            target.hurtServer(level, level.damageSources().mobAttack(this.galath), 5.0F);
        }
        if (this.ticks >= 54) {
            Vec3 away = target.position().subtract(this.galath.position()).multiply(1.0, 0.0, 1.0).normalize().scale(0.6);
            if (this.galath.distanceToSqr(target) < 16.0) target.push(away.x, 0.2, away.z);
            this.next();
        }
    }

    private void faceTowards(Vec3 point) {
        float yaw = (float)(Math.atan2(point.z - this.galath.getZ(), point.x - this.galath.getX()) * 180.0 / Math.PI) - 90.0F;
        this.galath.setYRot(yaw);
        this.galath.setYHeadRot(yaw);
        this.galath.yBodyRot = yaw;
    }

    /** Scenes are played standing: settle on the ground below her. */
    public void land() {
        if (this.galath.isFlightRide()) return;
        Vec3 from = this.galath.position().add(0.0, 0.2, 0.0);
        HitResult hit = this.galath.level().clip(new ClipContext(from, from.add(0.0, -24.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.galath));
        if (hit.getType() == HitResult.Type.BLOCK) this.galath.teleportTo(from.x, hit.getLocation().y, from.z);
    }

    /** True when she is on or right above the ground (the menu offers the ground scenes). */
    public boolean grounded() {
        if (this.galath.onGround()) return true;
        Vec3 from = this.galath.position().add(0.0, 0.1, 0.0);
        HitResult hit = this.galath.level().clip(new ClipContext(from, from.add(0.0, -1.2, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.galath));
        return hit.getType() == HitResult.Type.BLOCK;
    }

    // --- guards -----------------------------------------------------------------------------------

    /** An energy ball landed: if she has room for another guard, a wither skeleton rises there. */
    public boolean spawnGuardNear(Vec3 at) {
        if (this.guards.size() >= 2 || !(this.galath.level() instanceof ServerLevel level) || this.targetId == null) return false;
        if (!(level.getEntity(this.targetId) instanceof LivingEntity target) || target.position().distanceToSqr(at) > 15.0 * 15.0) return false;
        WitherSkeleton guard = EntityType.WITHER_SKELETON.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (guard == null) return false;
        guard.snapTo(at.x, at.y, at.z, this.galath.getYRot(), 0.0F);
        guard.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
        guard.setTarget(target);
        level.addFreshEntity(guard);
        this.guards.add(guard.getUUID());
        level.sendParticles(ParticleTypes.SMOKE, at.x, at.y + 1.0, at.z, 12, 0.3, 0.5, 0.3, 0.02);
        return true;
    }

    /** Guards that wandered more than 15 blocks from the fight, and those that fell, go away. */
    private void pruneGuards(ServerLevel level, @Nullable LivingEntity target) {
        this.guards.removeIf(id -> {
            if (!(level.getEntity(id) instanceof WitherSkeleton guard) || !guard.isAlive()) return true;
            if (target == null || guard.distanceToSqr(target) > 15.0 * 15.0) {
                level.sendParticles(ParticleTypes.SMOKE, guard.getX(), guard.getY() + 1.0, guard.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
                guard.discard();
                return true;
            }
            return false;
        });
    }

    private void clearGuards() {
        if (this.galath.level() instanceof ServerLevel level) {
            for (UUID id : this.guards) {
                if (level.getEntity(id) instanceof WitherSkeleton guard) {
                    level.sendParticles(ParticleTypes.SMOKE, guard.getX(), guard.getY() + 1.0, guard.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
                    guard.discard();
                }
            }
        }
        this.guards.clear();
    }

    // --- knockout, surrender and standing up ---------------------------------------------------------

    /** Wild Galath's health ran out (or her own energy ball came back): she falls and yields. */
    public void knockOut(@Nullable Vec3 from) {
        if (this.galath.isParalyzed() || this.galath.hasOwner()) return;
        this.galath.setHealth(1.0F);
        this.galath.setParalyzed(true);
        this.targetId = null;
        this.paralyzedTicks = 0;
        this.state = State.KNOCKED_AIR;
        this.clearGuards();
        this.bossBar.setVisible(false);
        this.setSword(false);
        this.galath.setNoGravity(false);
        this.galath.getNavigation().stop();
        this.galath.setActionClip("knockout_air");
        this.galath.playSound(ModSounds.GIRLS_GALATH_AAA_AAA0.get(), 1.0F, 1.0F);
        Vec3 push = from == null ? new Vec3(this.galath.getRandom().nextGaussian(), 0.0, this.galath.getRandom().nextGaussian()).scale(0.2)
                : this.galath.position().subtract(from).multiply(1.0, 0.0, 1.0).normalize().scale(0.3);
        this.galath.setDeltaMovement(push.x, 0.25, push.z);
        this.galath.hurtMarked = true;
        for (Player player : this.galath.level().getEntitiesOfClass(Player.class, this.galath.getBoundingBox().inflate(40.0))) {
            player.displayClientMessage(Component.translatable("msg.sexmod.galath_yields").withStyle(net.minecraft.ChatFormatting.YELLOW), false);
            player.displayClientMessage(Component.translatable("msg.sexmod.galath_yields_hint").withStyle(net.minecraft.ChatFormatting.GRAY), false);
        }
    }

    private void tickParalysis(ServerLevel level) {
        this.setSword(false);
        if (this.state == State.KNOCKED_AIR) {
            this.galath.setNoGravity(false);
            if (this.galath.onGround()) {
                this.state = State.KNOCKED_GROUND;
                this.galath.setActionClip("knocked_out");
            }
            return;
        }
        if (this.galath.inScene()) return; // surrendering: the give_coin clip is running
        if (this.state == State.KNOCKED_GROUND) {
            if (this.galath.tickCount % 40 == 0) {
                level.sendParticles(ParticleTypes.PORTAL, this.galath.getX(), this.galath.getY() + 0.5, this.galath.getZ(), 10, 0.4, 0.3, 0.4, 0.2);
            }
            if (++this.paralyzedTicks >= PARALYSIS_TICKS) {
                this.state = State.STAND_UP;
                this.ticks = 0;
                this.galath.setActionClip("knocked_out_stand_up");
            }
        } else if (this.state == State.STAND_UP) {
            this.ticks++;
            if (this.ticks == 39) {
                this.galath.setNoGravity(true);
                this.galath.setDeltaMovement(0.0, 0.6, 0.0);
                this.galath.hurtMarked = true;
                for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, this.galath.getBoundingBox().inflate(2.0), e -> e != this.galath)) {
                    Vec3 push = near.position().subtract(this.galath.position()).multiply(1.0, 0.0, 1.0).normalize().scale(1.0);
                    near.push(push.x, 0.3, push.z);
                    near.hurtServer(level, level.damageSources().mobAttack(this.galath), 0.5F);
                }
            }
            if (this.ticks >= 58) {
                this.galath.setParalyzed(false);
                this.galath.setHealth(this.galath.getMaxHealth() * 0.6F);
                this.toIdle();
            }
        }
    }

    public boolean canSurrender() {
        return this.galath.isParalyzed() && this.state == State.KNOCKED_GROUND && !this.galath.hasOwner() && !this.galath.inScene();
    }

    /** The player walked up and right-clicked her: she hands over her coin and swears to serve. */
    public void surrender(ServerPlayer player) {
        if (!this.canSurrender()) return;
        this.galath.beginScript("give_coin", List.of("give_coin"), () -> {
            this.galath.setParalyzed(false);
            this.galath.setOwner(player.getUUID());
            this.galath.setHealth(this.galath.getMaxHealth());
            this.galath.setNoGravity(true);
            this.toIdle();
            ItemStack coin = new ItemStack(Main.GALATH_COIN.get());
            GalathCoinItem.bind(coin, player.getUUID(), this.galath.getHealth());
            if (!player.getInventory().add(coin)) player.drop(coin, false);
            player.displayClientMessage(Component.translatable("msg.sexmod.galath_coin_given"), false);
        });
    }

    // --- summon / de-summon ----------------------------------------------------------------------------

    /** She was just called out of her coin. */
    public void beginSummon() {
        this.galath.beginScript("summon", List.of("summon"), null);
    }

    public void deSummon() {
        if (this.state == State.DESUMMON) return;
        this.clearGuards();
        this.galath.ejectPassengers();
        this.stopRide();
        this.setSword(false);
        this.galath.getNavigation().stop();
        this.land();
        this.state = State.DESUMMON;
        this.ticks = 0;
        this.galath.setActionClip(this.galath.onGround() ? "desummon_standing" : "desummon");
    }

    private void tickDesummon(ServerLevel level) {
        this.galath.setDeltaMovement(this.galath.getDeltaMovement().scale(0.8));
        int length = (int)(AnimationIndex.get(this.galath.girlType()).clip(this.galath.actionClip()) == null ? 100
                : AnimationIndex.get(this.galath.girlType()).clip(this.galath.actionClip()).seconds() * 20.0F) - 4;
        if (this.ticks >= 20 && this.ticks <= 60 && this.ticks % 4 == 0) {
            level.sendParticles(ParticleTypes.PORTAL, this.galath.getX(), this.galath.getY() + 1.5, this.galath.getZ(), 12, 0.4, 0.8, 0.4, 0.4);
        }
        if (++this.ticks >= Math.max(40, length)) {
            level.sendParticles(ParticleTypes.PORTAL, this.galath.getX(), this.galath.getY() + 1.5, this.galath.getZ(), 40, 0.5, 1.0, 0.5, 0.3);
            GalathCoinItem.rememberHealth(this.galath);
            this.galath.discard();
        }
    }

    // --- riding ----------------------------------------------------------------------------------------

    public boolean canBoost() {
        return this.boostTicks == 0 && this.boostCooldown == 0 && this.galath.boostCharges() > 0;
    }

    /** The master steers while riding: look direction and the forward keys; Jump spends a boost charge. */
    private void tickRide(ServerLevel level) {
        if (!(this.galath.getFirstPassenger() instanceof ServerPlayer rider)) {
            this.stopRide();
            return;
        }
        if (this.boostCooldown > 0) this.boostCooldown--;
        if (this.galath.boostCharges() < MAX_BOOST_CHARGES && ++this.boostRegen >= 100) {
            this.boostRegen = 0;
            this.galath.setBoostCharges(this.galath.boostCharges() + 1);
        }
        var input = rider.getLastClientInput();
        Vec3 look = rider.getLookAngle();
        double forward = (input.forward() ? 1.0 : 0.0) - (input.backward() ? 1.0 : 0.0);
        double strafe = (input.left() ? 1.0 : 0.0) - (input.right() ? 1.0 : 0.0);
        Vec3 left = new Vec3(look.z, 0.0, -look.x).normalize();
        Vec3 motion = look.scale(forward * 0.45).add(left.scale(strafe * 0.35));
        if (input.jump() && this.canBoost()) {
            this.galath.setBoostCharges(this.galath.boostCharges() - 1);
            this.boostCooldown = 60;
            this.boostTicks = BOOST_TICKS;
            this.boostSpeed = BOOST_SPEED;
            this.galath.setActionClip("boost");
            this.galath.playSound(ModSounds.GIRLS_GALATH_AAA_AAA1.get(), 1.0F, 1.0F);
        }
        if (this.boostTicks > 0) {
            int elapsed = BOOST_TICKS - this.boostTicks--;
            if (elapsed >= BOOST_WINDUP) {
                motion = look.scale(this.boostSpeed);
                this.boostSpeed *= 0.94;
            } else {
                motion = motion.scale(0.3);
            }
            if (this.galath.horizontalCollision) this.boostTicks = 0;
            if (this.boostTicks == 0) this.galath.setActionClip("controlled_flight");
        } else if (!"controlled_flight".equals(this.galath.actionClip())) {
            this.galath.setActionClip("controlled_flight");
        }
        this.galath.setNoGravity(true);
        this.galath.setDeltaMovement(motion);
        this.galath.setYRot(rider.getYRot());
        this.galath.setYHeadRot(rider.getYRot());
        this.galath.yBodyRot = rider.getYRot();
    }

    public void startRide(ServerPlayer rider) {
        this.galath.getNavigation().stop();
        this.galath.setFlightRide(true);
        this.galath.setBoostCharges(MAX_BOOST_CHARGES);
        this.boostRegen = 0;
        this.boostCooldown = 0;
        this.boostTicks = 0;
        rider.startRiding(this.galath, true, false);
        this.galath.setActionClip("controlled_flight");
    }

    public void stopRide() {
        if (!this.galath.isFlightRide()) return;
        this.galath.setFlightRide(false);
        this.galath.setActionClip("");
        this.boostTicks = 0;
    }
}
