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
 * Her pounce (hover, swoop, grab, the scene with its escape minigame and the lethal climax) and the taming "corrupt" scene of a
 * knocked-out one are here too.
 */
public final class GalathBrain {
    public enum State { IDLE, CHANGE_POSITION, SUMMON_SKELETON, ATTACK, POUNCE_PREPARE, POUNCE_CHARGE, KNOCKED_AIR, KNOCKED_GROUND, STAND_UP, DESUMMON }

    public static final int PARALYSIS_TICKS = 1200;
    public static final int MAX_BOOST_CHARGES = 3;
    private static final int ENGAGE_RANGE = 20;
    private static final int BOOST_TICKS = 43;
    private static final int BOOST_WINDUP = 13;
    private static final double BOOST_SPEED = 3.0;
    private static final int OWNER_GONE_TICKS = 60;
    /** The pounce: she hovers for 48 ticks, then swoops at the player at one block per tick. */
    private static final int POUNCE_WAIT = 48;
    private static final int POUNCE_COOLDOWN = 400;
    private static final double GRAB_RANGE = 0.65;
    /** In the climax the wild one drains the player for good, 15 ticks in. */
    private static final int LETHAL_TICK = 15;
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> SUCCUBUS = net.minecraft.resources.ResourceKey.create(
            net.minecraft.core.registries.Registries.DAMAGE_TYPE, Main.id("succubus"));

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
    private int pounceCooldown = 200;
    private @Nullable Vec3 chargeFrom;
    private @Nullable Vec3 chargeTo;
    private double chargeLength;
    private double chargeT;
    private boolean rapeActive;
    private int lethal = -1;
    private boolean taming;
    private @Nullable UUID mangId;
    private boolean rolled;
    private String sceneId = "";
    private @Nullable UUID corruptTarget;
    private int corruptTicks;
    private boolean masturbating;
    /** One wild Galath in ten is found touching herself and takes no notice of anything until a player comes close. */
    private static final float MASTURBATE_CHANCE = 0.10F;
    private static final double NOTICE_RANGE = 8.0;
    private final ServerBossEvent bossBar = new ServerBossEvent(Component.translatable("entity.sexmod.galath"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);

    public GalathBrain(GirlEntity galath) {
        this.galath = galath;
        this.bossBar.setVisible(false);
    }

    public State state() {
        return this.state;
    }

    public @Nullable UUID mangId() {
        return this.mangId;
    }

    public void setMangId(@Nullable UUID id) {
        this.mangId = id;
    }

    /** Her Manglelie, if she has one and it is loaded. */
    public @Nullable GirlEntity mang() {
        return this.mangId != null && this.galath.level() instanceof ServerLevel level && level.getEntity(this.mangId) instanceof GirlEntity mang && !mang.isRemoved() ? mang : null;
    }

    /** A Manglelie ran up to her: the hug, after which the little one rides on her head for good. */
    public void hugMang(GirlEntity mang) {
        if (this.galath.hasMang() || this.galath.inScene() || this.galath.isParalyzed() || this.galath.isFlightRide() || mang.mommyId() != null) return;
        this.galath.setHasMang(true);
        this.mangId = mang.getUUID();
        mang.mangBrain().adopt(this.galath);
        this.galath.beginScript("hug_mang", List.of("hug_mang"), null);
    }

    /** Called back from a coin summon (or a morning scene) of a Galath that has a Mang: a fresh one is made and sits on her head. */
    public void spawnMang() {
        if (!(this.galath.level() instanceof ServerLevel level)) return;
        GirlEntity mang = Main.GIRLS.get(com.trolmastercard.sexmod.GirlType.MANGLELIE).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (mang == null) return;
        mang.setPos(this.galath.getX(), this.galath.getY() + MangBrain.SEAT_HEIGHT, this.galath.getZ());
        this.galath.setHasMang(true);
        this.mangId = mang.getUUID();
        mang.mangBrain().adopt(this.galath);
        level.addFreshEntity(mang);
    }

    /** She goes back into her coin: the little one goes with her (the coin remembers that she has one). */
    private void dropMang() {
        GirlEntity mang = this.mang();
        if (mang != null) mang.discard();
        this.mangId = null;
    }

    /** A scene with the Manglelie: her own body is part of the combined model for its length. */
    public void beforeScene(com.trolmastercard.sexmod.GirlActions.Action action) {
        this.sceneId = action.id();
        GirlEntity mang = this.mang();
        if (mang != null && action.id().equals("threesome")) mang.setInvisible(true);
    }

    public boolean isIdle() {
        return this.state == State.IDLE;
    }

    /** True while she cannot steer herself (knocked out, or going back into her coin). */
    public boolean immobile() {
        return this.state == State.DESUMMON || this.galath.isParalyzed() || this.masturbating;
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
        if (this.rapeActive) this.tickRape(level);
        this.tickCorruption(level);
        if (this.galath.isFlightRide()) {
            this.tickRide(level);
            return;
        }
        if (this.galath.inScene() || this.galath.hasPendingBed()) return;
        if (!this.rolled) {
            this.rolled = true;
            if (!this.galath.hasOwner() && this.state == State.IDLE && this.galath.getHealth() >= this.galath.getMaxHealth() && this.galath.getRandom().nextFloat() < MASTURBATE_CHANCE) this.startMasturbating();
        }
        if (this.masturbating) {
            this.tickMasturbating(level);
            return;
        }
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
        if (this.pounceCooldown > 0) this.pounceCooldown--;
        if (this.state != State.POUNCE_CHARGE) this.faceTowards(target.position());
        switch (this.state) {
            case IDLE -> {
                this.galath.playSound(ModSounds.GIRLS_GALATH_DIALOG_DIALOG1.get(), 1.0F, 1.0F);
                this.begin(State.CHANGE_POSITION);
            }
            case CHANGE_POSITION -> this.tickGlide(target);
            case SUMMON_SKELETON -> this.tickSummon(level, target);
            case ATTACK -> this.tickAttack(level, target);
            case POUNCE_PREPARE -> this.tickPounceWait(target);
            case POUNCE_CHARGE -> this.tickPounceCharge(level, target);
            default -> this.toIdle();
        }
    }

    /** Looks after the master: leaves with her if he is gone, hops closer when left behind. Returns true if she vanished. */
    private boolean tickMaster(ServerLevel level) {
        if (this.galath.inScene() && !this.galath.isFlightRide()) return false;
        Player owner = this.galath.getOwnerPlayer();
        if (owner == null) {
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
            case POUNCE_PREPARE -> {
                this.chargeFrom = null;
                this.galath.setActionClip("rape_prepare");
            }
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
        if (!this.galath.hasOwner() && this.pounceCooldown <= 0 && this.pounceTarget() != null) options.add(State.POUNCE_PREPARE);
        options.remove(finished);
        this.begin(options.get(this.galath.getRandom().nextInt(options.size())));
    }

    // --- the corruption arrow ----------------------------------------------------------------------------

    /**
     * While her master has her in the corrupt scene with her Manglelie watching, a hostile mob within 15 blocks is held in place for
     * 60 ticks and, 28 ticks in, an arrow is shot at it from above Galath's head (the original's corruption beam).
     */
    private void tickCorruption(ServerLevel level) {
        boolean scene = this.galath.inScene() && this.sceneId.equals("anal") && this.galath.hasMang() && this.mang() != null;
        if (!scene) {
            this.releaseCorruptTarget(level);
            return;
        }
        if (this.corruptTarget == null) {
            if (this.galath.tickCount % 10 != 0) return;
            for (Mob mob : level.getEntitiesOfClass(Mob.class, this.galath.getBoundingBox().inflate(15.0), other -> other instanceof Enemy && other.isAlive() && !(other instanceof GirlEntity))) {
                this.corruptTarget = mob.getUUID();
                this.corruptTicks = 0;
                break;
            }
            return;
        }
        if (!(level.getEntity(this.corruptTarget) instanceof Mob mob) || !mob.isAlive()) {
            this.corruptTarget = null;
            return;
        }
        mob.setNoAi(true);
        mob.setDeltaMovement(Vec3.ZERO);
        if (++this.corruptTicks == 28) {
            Vec3 from = this.galath.position().add(0.0, 3.5, 0.0);
            net.minecraft.world.entity.projectile.arrow.Arrow arrow = EntityType.ARROW.create(level, EntitySpawnReason.TRIGGERED);
            if (arrow != null) {
                arrow.setPos(from);
                Vec3 aim = mob.getEyePosition().subtract(from);
                arrow.shoot(aim.x, aim.y, aim.z, 4.0F, 0.0F);
                level.addFreshEntity(arrow);
                this.galath.playSound(net.minecraft.sounds.SoundEvents.ARROW_SHOOT, 1.0F, 1.0F);
            }
        }
        if (this.corruptTicks >= 60) this.releaseCorruptTarget(level);
    }

    private void releaseCorruptTarget(ServerLevel level) {
        if (this.corruptTarget == null) return;
        if (level.getEntity(this.corruptTarget) instanceof Mob mob) mob.setNoAi(false);
        this.corruptTarget = null;
        this.corruptTicks = 0;
    }

    public @Nullable UUID corruptTarget() {
        return this.corruptTarget;
    }

    // --- caught in the act -------------------------------------------------------------------------------

    /** She settles on the ground and plays the masturbation clip (for tests and the 10% roll). */
    public void startMasturbating() {
        this.masturbating = true;
        this.rolled = true;
        this.land();
        this.galath.getNavigation().stop();
        this.galath.setActionClip("masterbate");
    }

    public boolean masturbating() {
        return this.masturbating;
    }

    private void tickMasturbating(ServerLevel level) {
        this.galath.setDeltaMovement(Vec3.ZERO);
        Player near = level.getNearestPlayer(this.galath, NOTICE_RANGE);
        if (near != null && !near.isSpectator()) {
            this.masturbating = false;
            this.toIdle();
        }
    }

    // --- the pounce (the original's RAPE flight action) ---------------------------------------------------

    /** Starts the hover before a pounce on this player (the flight chooser does this by itself now and then). */
    public void pounce(ServerPlayer target) {
        this.targetId = target.getUUID();
        this.pounceCooldown = 0;
        this.begin(State.POUNCE_PREPARE);
    }

    /** Only a player standing on the ground, not already in someone's scene, can be pounced on. */
    private @Nullable ServerPlayer pounceTarget() {
        if (this.targetId == null || !(this.galath.level() instanceof ServerLevel level)) return null;
        if (level.getEntity(this.targetId) instanceof ServerPlayer player && isSurvival(player) && player.onGround() && !player.isPassenger()
                && !com.trolmastercard.sexmod.form.PlayerForms.isTransformed(player)) return player;
        return null;
    }

    private void tickPounceWait(LivingEntity target) {
        this.galath.setDeltaMovement(this.galath.getDeltaMovement().scale(0.5));
        if (this.ticks < POUNCE_WAIT) return;
        this.state = State.POUNCE_CHARGE;
        this.ticks = 0;
        this.galath.setActionClip("rape_charge");
        this.chargeFrom = this.galath.position();
        this.chargeTo = target.position().add(0.0, target.getEyeHeight() / 2.0, 0.0);
        this.chargeLength = Math.max(1.0, this.chargeFrom.distanceTo(this.chargeTo));
        this.chargeT = 0.0;
        this.faceTowards(this.chargeTo);
        this.galath.setDeltaMovement(Vec3.ZERO);
    }

    /**
     * The swoop: down to the player's chest along an eased curve and on past him back up to the height she came from.
     * Anyone grounded within 0.65 blocks of her on the way is grabbed.
     */
    private void tickPounceCharge(ServerLevel level, LivingEntity target) {
        if (this.chargeFrom == null || this.chargeTo == null) {
            this.begin(State.CHANGE_POSITION);
            return;
        }
        Vec3 here = this.galath.position();
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, this.galath.getBoundingBox().inflate(GRAB_RANGE),
                other -> other.isAlive() && other.onGround() && isSurvival(other) && !other.isPassenger() && !com.trolmastercard.sexmod.form.PlayerForms.isTransformed(other))) {
            this.grab(level, player);
            return;
        }
        // while she is still above the first half the target is tracked
        if (this.chargeT < 0.9) this.chargeTo = target.position().add(0.0, target.getEyeHeight() / 2.0, 0.0);
        this.chargeT += 1.0 / this.chargeLength;
        Vec3 from = this.chargeFrom;
        Vec3 to = this.chargeTo;
        Vec3 past = new Vec3(to.x + (to.x - from.x), from.y, to.z + (to.z - from.z));
        Vec3 point;
        if (this.chargeT <= 1.0) {
            double t = this.chargeT;
            double eased = t < 0.5 ? 2.0 * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 2.0) / 2.0;
            point = new Vec3(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * eased, from.z + (to.z - from.z) * t);
        } else if (this.chargeT <= 2.0) {
            double t = this.chargeT - 1.0;
            point = new Vec3(to.x + (past.x - to.x) * t, to.y + (past.y - to.y) * t * t * t, to.z + (past.z - to.z) * t);
        } else {
            this.pounceCooldown = POUNCE_COOLDOWN / 4;
            this.begin(State.CHANGE_POSITION);
            return;
        }
        this.galath.setPos(point);
        this.galath.setDeltaMovement(point.subtract(here));
    }

    /** She caught a player: her skeletons vanish and the scene begins; the player cannot get out of it except through the escape minigame. */
    private void grab(ServerLevel level, ServerPlayer player) {
        this.clearGuards();
        this.chargeFrom = null;
        this.chargeTo = null;
        this.galath.setDeltaMovement(Vec3.ZERO);
        this.galath.setPos(player.getX(), player.getY(), player.getZ());
        this.faceTowards(player.position().add(player.getLookAngle().scale(-1.0)));
        this.rapeActive = true;
        this.lethal = -1;
        this.galath.setSceneLocked(true);
        this.galath.beginHiddenScene(player, "rape");
        if (!this.galath.inScene()) {
            this.rapeActive = false;
            this.galath.setSceneLocked(false);
            this.begin(State.CHANGE_POSITION);
        }
    }

    private @Nullable ServerPlayer partner() {
        return this.galath.getFirstPassenger() instanceof ServerPlayer player ? player : null;
    }

    private net.minecraft.world.damagesource.DamageSource succubus(ServerLevel level) {
        return new net.minecraft.world.damagesource.DamageSource(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getOrThrow(SUCCUBUS), this.galath);
    }

    /** The climax of the wild scene is lethal. */
    private void tickRape(ServerLevel level) {
        if (this.lethal < 0) return;
        if (--this.lethal > 0) return;
        this.lethal = -1;
        ServerPlayer player = this.partner();
        if (player != null) {
            player.invulnerableTime = 0;
            player.hurtServer(level, this.succubus(level), 2.1474836E9F);
        }
    }

    /** Server-side keyframe effects of her clips. */
    public void onCue(String cue) {
        if (!this.rapeActive || !(this.galath.level() instanceof ServerLevel level)) return;
        ServerPlayer player = this.partner();
        if (player == null) return;
        switch (cue) {
            case "poundRape", "rapeHurt" -> {
                // one point of health per thrust, never the last one (that is the climax's), and she feeds on it
                if (player.isCreative() || player.getHealth() - 1.0F <= 0.0F || this.lethal >= 0) return;
                player.invulnerableTime = 0;
                player.hurtServer(level, this.succubus(level), 1.0F);
                if (cue.equals("poundRape")) this.galath.heal(1.5F);
            }
            case "rape_switch" -> {
                if (player.getHealth() - 1.0F <= 0.0F) this.galath.goToStage("rape_cum");
            }
            default -> {
            }
        }
    }

    public void onClip(String clip) {
        switch (clip.toLowerCase()) {
            case "rape_cum" -> {
                if (this.rapeActive) this.lethal = LETHAL_TICK;
            }
            case "give_coin" -> this.taming = true;
            default -> {
            }
        }
    }

    /** The player pressed their way out of the wild scene (the escape minigame was won): she backs off and lets go. */
    public void escape(ServerPlayer player) {
        if (!this.rapeActive || this.partner() != player || this.lethal >= 0) return;
        this.galath.cutScene();
    }

    public boolean rapeActive() {
        return this.rapeActive;
    }

    /** A scene of hers ended: after the pounce she lets go and glides off; the taming scene gives the coin when it was seen through. */
    public void onSceneEnded(com.trolmastercard.sexmod.GirlActions.@Nullable Action ended, @Nullable ServerPlayer partner) {
        this.sceneId = "";
        if (ended == null) return;
        if (ended.id().equals("threesome")) {
            GirlEntity mang = this.mang();
            if (mang != null) mang.setInvisible(false);
        }
        if (ended.id().equals("rape")) {
            this.rapeActive = false;
            this.lethal = -1;
            this.pounceCooldown = POUNCE_COOLDOWN;
            if (partner != null && partner.isAlive()) {
                partner.teleportTo(partner.getX(), Math.ceil(partner.getY()) + 1.0, partner.getZ());
                partner.invulnerableTime = 40;
            }
            this.begin(State.CHANGE_POSITION);
        } else if (ended.id().equals("corrupt") && this.galath.isParalyzed() && !this.galath.hasOwner()) {
            if (this.taming && partner != null) this.completeTaming(partner);
            this.taming = false;
        }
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
        // knocked out in the middle of a pounce: the player is let go
        if (this.rapeActive) this.galath.cutScene();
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

    /** The player walked up and right-clicked her: the taming scene begins, and its end gives him the coin. */
    public void surrender(ServerPlayer player) {
        if (!this.canSurrender()) return;
        this.taming = false;
        this.galath.beginHiddenScene(player, "corrupt");
    }

    /** She yields for good: he gets her coin and is her master. */
    private void completeTaming(ServerPlayer player) {
        this.galath.setParalyzed(false);
        this.galath.setOwner(player.getUUID());
        this.galath.setHealth(this.galath.getMaxHealth());
        this.galath.setNoGravity(true);
        this.toIdle();
        ItemStack coin = new ItemStack(Main.GALATH_COIN.get());
        GalathCoinItem.bind(coin, player.getUUID(), this.galath.getHealth(), this.galath.hasMang());
        if (!player.getInventory().add(coin)) player.drop(coin, false);
        player.displayClientMessage(Component.translatable("msg.sexmod.galath_coin_given"), false);
    }

    // --- summon / de-summon ----------------------------------------------------------------------------

    /** She was just called out of her coin. */
    public void beginSummon() {
        this.galath.beginScript("summon", List.of("summon"), null);
    }

    public void deSummon() {
        if (this.state == State.DESUMMON) return;
        this.clearGuards();
        this.dropMang();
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
