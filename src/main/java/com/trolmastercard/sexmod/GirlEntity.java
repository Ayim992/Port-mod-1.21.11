package com.trolmastercard.sexmod;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;
import com.trolmastercard.sexmod.ai.CompanionGoals;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import com.trolmastercard.sexmod.form.PlayerForms;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** One of the mod's characters: wanders around, offers an action menu and plays scenes with a player. */
public class GirlEntity extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<String> ANIMATION = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> ANIMATION_SEQ = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DRESSED = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.BOOLEAN);
    /** Owner UUID as a string; empty means no owner. */
    private static final EntityDataAccessor<String> OWNER = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DOWNED = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> HIDDEN_BONES = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.STRING);
    /** Ellie: the hug is done, so her bed scenes are on offer (and the hug is not). */
    private static final EntityDataAccessor<Boolean> HUGGED = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.BOOLEAN);
    /** The wear parts she has on, comma separated names. */
    private static final EntityDataAccessor<String> WEAR_PARTS = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.STRING);
    /** A clip played by a mob action that moves (Galath's flight actions): unlike a scene it does not hold her still. */
    private static final EntityDataAccessor<String> ACTION_CLIP = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> ACTION_SEQ = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> PARALYZED = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FLIGHT_RIDE = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> BOOST_CHARGES = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.INT);
    /** The bee's "horny flag": she is tamed (and may follow, have a home and keep a chest) once a scene with her has gone her way. */
    private static final EntityDataAccessor<Boolean> TAMED = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.BOOLEAN);
    /** Kobold and goblin looks: body colour, eye colour (KoboldColor names), the DNA genes ("a-b-c-...") and the body size. */
    private static final EntityDataAccessor<String> BODY_COLOR = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> EYE_COLOR = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DNA = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> BODY_SIZE = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.FLOAT);
    /** The tribe a kobold belongs to (a UUID, empty for none) and whether she leads it. */
    private static final EntityDataAccessor<String> TRIBE = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> LEADER = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.BOOLEAN);
    /** The player carrying or catching a goblin (a goblin's "owner" while she is held), and whether the queen is pregnant. */
    private static final EntityDataAccessor<String> CARRIER = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> GOBLIN_PREGNANT = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> PLAYER_FORM = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SUMMON_FIRST = SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.BOOLEAN);
    private static final double MAX_ACTION_DISTANCE_SQ = 8.0 * 8.0;

    /** Set by the client entrypoint; opens the action menu. */
    public static Consumer<GirlEntity> openMenu = girl -> {};
    /** Set by the client entrypoint; opens the wardrobe (girl wand). */
    public static Consumer<GirlEntity> openWardrobe = girl -> {};
    /** Set by the client entrypoint; whether the local player is looking out of this (held) goblin's owner in first person (the "1person" clips). */
    public static java.util.function.Predicate<GirlEntity> firstPersonCarrier = girl -> false;
    /** Set by the client entrypoint; plays a sound keyframe from the original animation files. */
    public static BiConsumer<GirlEntity, String> playCue = (girl, cue) -> {};

    private final GirlType girlType;
    private final com.trolmastercard.sexmod.galath.@Nullable GalathBrain galathBrain;
    private final com.trolmastercard.sexmod.kobold.@Nullable KoboldBrain koboldBrain;
    private final com.trolmastercard.sexmod.goblin.@Nullable GoblinBrain goblinBrain;
    private final com.trolmastercard.sexmod.galath.@Nullable MangBrain mangBrain;
    private final GirlInventory inventory = new GirlInventory(this);
    private final SimpleContainer storage = new SimpleContainer(27);
    private @Nullable BlockPos home;
    private boolean returningHome;
    private @Nullable Runnable scriptEnd;
    private @Nullable PendingBed pendingBed;
    /** Wild advances: ticks until the character may ask a player again, bee arousal timer, slime pregnancy state. */
    public int askCooldown;
    public int hornyTimer = 3200;
    public int slimeProgress;
    public int birthTimer;
    private int slimeHopCount;

    /** A bedded scene waiting for the girl to reach her side of the bed. */
    private record PendingBed(GirlActions.Action action, UUID player, GirlBeds.Spot spot, int ticks) {}
    /** Luna: ticks spent idle without an owner; once high enough she goes fishing. */
    public int fishingIdle;
    /** Ellie: the same, after which she sits down on a bed. */
    public int bedIdle;
    /** Set by PlayerForms while the owner of a player-form character has accepted a scene request. */
    public boolean approvedRequest;
    /** Allie only: 0 not summoned, 1 intro playing, 2 waiting for the wish, 3 vanishing. */
    private int summonStage;
    private int summonTicks;
    private int actionClipTicks;
    private int nextAttack;
    /** Kobold: ticks until the mating press lays an egg for the partner, and who the partner is. */
    private int eggTicks;
    private boolean sceneLocked;
    private @Nullable UUID scenePartner;
    /** The roll after a bee scene; replaceable so tests can decide it. */
    public java.util.function.BooleanSupplier tameRoll = () -> this.random.nextBoolean();
    /** Bee: ticks into the afterglow after a scene (heart or angry particles, and the roll that tames her). */
    private int afterglow;
    private int vanishTimer = -1;
    private boolean sandSummon;
    private int usesAtSummon;
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    private GirlActions.@Nullable Action scene;
    private int stage;
    private int stageTicks;
    private boolean stripping;
    private float sceneYaw;

    public GirlEntity(EntityType<? extends GirlEntity> entityType, Level level, GirlType girlType) {
        super(entityType, level);
        this.girlType = girlType;
        this.galathBrain = girlType == GirlType.GALATH ? new com.trolmastercard.sexmod.galath.GalathBrain(this) : null;
        this.koboldBrain = girlType == GirlType.KOBOLD ? new com.trolmastercard.sexmod.kobold.KoboldBrain(this) : null;
        this.goblinBrain = girlType == GirlType.GOBLIN ? new com.trolmastercard.sexmod.goblin.GoblinBrain(this) : null;
        this.mangBrain = girlType == GirlType.MANGLELIE ? new com.trolmastercard.sexmod.galath.MangBrain(this) : null;
        if (girlType.companion) {
            this.inventory.setItem(GirlInventory.WEAPON, new ItemStack(Items.IRON_SWORD));
            this.inventory.setItem(GirlInventory.BOW, new ItemStack(Items.BOW));
        }
        if (girlType.flier) {
            // The bee and Galath hover: flying navigation and move control instead of the ground ones.
            this.moveControl = new net.minecraft.world.entity.ai.control.FlyingMoveControl(this, 20, true);
            var flying = new net.minecraft.world.entity.ai.navigation.FlyingPathNavigation(this, level);
            flying.setCanOpenDoors(false);
            flying.setCanFloat(true);
            this.navigation = flying;
            this.setNoGravity(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes(GirlType type) {
        if (type == GirlType.GALATH) {
            // The original's Galath: 110 health, 0.6 flying and movement speed, 50 follow range.
            return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 110.0).add(Attributes.MOVEMENT_SPEED, 0.6)
                    .add(Attributes.FLYING_SPEED, 0.6).add(Attributes.FOLLOW_RANGE, 50.0).add(Attributes.ATTACK_DAMAGE, 5.0);
        }
        if (type == GirlType.BEE) {
            // The original's bee: 12 health, 0.2 speed, 16 follow range.
            return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 12.0).add(Attributes.MOVEMENT_SPEED, 0.2)
                    .add(Attributes.ATTACK_DAMAGE, 2.0).add(Attributes.FOLLOW_RANGE, 16.0).add(Attributes.FLYING_SPEED, 0.5);
        }
        if (type == GirlType.KOBOLD) {
            // The original's kobold: 69 health (its spawnHealth), 30 follow range.
            return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 69.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                    .add(Attributes.ATTACK_DAMAGE, 2.0).add(Attributes.FOLLOW_RANGE, 30.0).add(Attributes.FLYING_SPEED, 0.5);
        }
        return createAttributes();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 2.0).add(Attributes.FOLLOW_RANGE, 32.0).add(Attributes.FLYING_SPEED, 0.5);
    }

    public GirlType girlType() {
        return this.girlType;
    }

    /** Galath's behaviour; only exists for her. */
    public com.trolmastercard.sexmod.galath.GalathBrain galathBrain() {
        if (this.galathBrain == null) throw new IllegalStateException(this.girlType + " has no Galath brain");
        return this.galathBrain;
    }

    public com.trolmastercard.sexmod.kobold.KoboldBrain koboldBrain() {
        if (this.koboldBrain == null) throw new IllegalStateException(this.girlType + " has no kobold brain");
        return this.koboldBrain;
    }

    public com.trolmastercard.sexmod.goblin.GoblinBrain goblinBrain() {
        if (this.goblinBrain == null) throw new IllegalStateException(this.girlType + " has no goblin brain");
        return this.goblinBrain;
    }

    /** The player carrying or holding this goblin, if any. */
    public @Nullable UUID carrierId() {
        String raw = this.entityData.get(CARRIER);
        if (raw.isEmpty()) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public void setCarrier(@Nullable UUID carrier) {
        this.entityData.set(CARRIER, carrier == null ? "" : carrier.toString());
    }

    public @Nullable Player carrierPlayer() {
        UUID id = this.carrierId();
        return id == null ? null : this.level().getPlayerByUUID(id);
    }

    public com.trolmastercard.sexmod.galath.MangBrain mangBrain() {
        if (this.mangBrain == null) throw new IllegalStateException(this.girlType + " has no Manglelie brain");
        return this.mangBrain;
    }

    /** Galath: she has a Manglelie riding her head (shares the leader flag, which no Galath uses otherwise). */
    public boolean hasMang() {
        return this.girlType == GirlType.GALATH && this.entityData.get(LEADER);
    }

    public void setHasMang(boolean has) {
        this.entityData.set(LEADER, has);
    }

    /** Manglelie: her mommy's UUID (the tribe field, which no Manglelie uses otherwise). */
    public @Nullable UUID mommyId() {
        return this.girlType == GirlType.MANGLELIE ? this.tribeId() : null;
    }

    public void setMommy(@Nullable UUID mommy) {
        this.setTribe(mommy);
    }

    public boolean goblinPregnant() {
        return this.entityData.get(GOBLIN_PREGNANT);
    }

    public void setGoblinPregnant(boolean pregnant) {
        this.entityData.set(GOBLIN_PREGNANT, pregnant);
    }

    public boolean isGalath() {
        return this.girlType == GirlType.GALATH;
    }

    /** Follows an owner and has a home; false while the constructor is still running. */
    public boolean isFollower() {
        return this.girlType != null && this.girlType.follower;
    }

    /** False while the constructor is still running (girlType not assigned yet). */
    public boolean isCompanion() {
        return this.girlType != null && this.girlType.companion;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // Called from the Mob constructor, before girlType is assigned: the companion goals check lazily.
        this.goalSelector.addGoal(1, new CompanionGoals.Combat(this));
        this.goalSelector.addGoal(2, new CompanionGoals.Follow(this));
        this.goalSelector.addGoal(3, new CompanionGoals.GoHome(this));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.7) {
            @Override
            public boolean canUse() {
                return !GirlEntity.this.girlType.flier && GirlEntity.this.girlType != GirlType.SLIME && !GirlEntity.this.hasOwner() && !GirlEntity.this.isReturningHome() && super.canUse();
            }
        });
        this.goalSelector.addGoal(4, new net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return GirlEntity.this.girlType != null && GirlEntity.this.girlType.flier && !GirlEntity.this.hasOwner() && !GirlEntity.this.isReturningHome()
                        && (GirlEntity.this.galathBrain == null || GirlEntity.this.galathBrain.isIdle() && !GirlEntity.this.isParalyzed()) && super.canUse();
            }
        });
        this.goalSelector.addGoal(4, new CompanionGoals.SlimeHop(this));
        this.goalSelector.addGoal(4, new CompanionGoals.LunaFishing(this));
        this.goalSelector.addGoal(4, new CompanionGoals.EllieSit(this));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ANIMATION, "");
        builder.define(ANIMATION_SEQ, 0);
        builder.define(DRESSED, true);
        builder.define(OWNER, "");
        builder.define(DOWNED, false);
        builder.define(SUMMON_FIRST, false);
        builder.define(PLAYER_FORM, false);
        builder.define(CARRIER, "");
        builder.define(GOBLIN_PREGNANT, false);
        builder.define(ACTION_CLIP, "");
        builder.define(ACTION_SEQ, 0);
        builder.define(PARALYZED, false);
        builder.define(FLIGHT_RIDE, false);
        builder.define(BOOST_CHARGES, 0);
        builder.define(TAMED, false);
        builder.define(BODY_COLOR, "");
        builder.define(EYE_COLOR, "");
        builder.define(DNA, "");
        builder.define(BODY_SIZE, 0.25F);
        builder.define(TRIBE, "");
        builder.define(LEADER, false);
        builder.define(HIDDEN_BONES, "");
        builder.define(WEAR_PARTS, "");
        builder.define(HUGGED, false);
    }

    // --- synced state -------------------------------------------------------------------------

    /** Short clip name currently forced by a scene, or "" for automatic idle/walk. */
    public String getAnimation() {
        return this.entityData.get(ANIMATION);
    }

    public int getAnimationSeq() {
        return this.entityData.get(ANIMATION_SEQ);
    }

    private void setAnimation(String clip) {
        if (this.girlType == GirlType.KOBOLD && "mating_press_cum".equals(clip)) this.eggTicks = 132;
        if (this.goblinBrain != null && !clip.isEmpty()) this.goblinBrain.queen().onClip(clip);
        if (this.galathBrain != null && !clip.isEmpty()) this.galathBrain.onClip(clip);
        this.entityData.set(ANIMATION, clip);
        this.entityData.set(ANIMATION_SEQ, this.getAnimationSeq() + 1);
        this.stageTicks = 0;
    }

    public boolean isDressed() {
        return !this.girlType.hasOutfit() || this.entityData.get(DRESSED);
    }

    public void setDressed(boolean dressed) {
        this.entityData.set(DRESSED, dressed);
    }

    public boolean inScene() {
        return !this.getAnimation().isEmpty();
    }

    // --- companion state ------------------------------------------------------------------------

    public @Nullable UUID getOwnerId() {
        String raw = this.entityData.get(OWNER);
        if (raw.isEmpty()) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public boolean hasOwner() {
        return !this.entityData.get(OWNER).isEmpty();
    }

    public @Nullable Player getOwnerPlayer() {
        UUID id = this.getOwnerId();
        return id == null ? null : this.level().getPlayerByUUID(id);
    }

    public void setOwner(@Nullable UUID owner) {
        this.entityData.set(OWNER, owner == null ? "" : owner.toString());
    }

    public boolean isDowned() {
        return this.entityData.get(DOWNED);
    }

    /** True for the proxy that stands in for a transformed player (see PlayerForms). */
    public boolean isPlayerForm() {
        return this.entityData.get(PLAYER_FORM);
    }

    public void becomePlayerForm(Player owner) {
        this.entityData.set(PLAYER_FORM, true);
        this.setOwner(owner.getUUID());
        this.setNoAi(true);
        this.setInvulnerable(true);
        this.setNoGravity(true);
        this.setCustomName(owner.getName());
        this.setCustomNameVisible(true);
    }

    @Override
    public boolean shouldBeSaved() {
        return !this.isPlayerForm() && super.shouldBeSaved();
    }

    public String actionClip() {
        return this.entityData.get(ACTION_CLIP);
    }

    public int actionSeq() {
        return this.entityData.get(ACTION_SEQ);
    }

    /** Plays a clip without freezing her (empty string returns to the automatic idle/walk/fly). */
    public void setActionClip(String clip) {
        if (clip.equals(this.actionClip()) && clip.isEmpty()) return;
        this.entityData.set(ACTION_CLIP, clip);
        this.entityData.set(ACTION_SEQ, this.actionSeq() + 1);
    }

    /** A timed action clip: it clears by itself after the given number of ticks. */
    public void setActionClip(String clip, int ticks) {
        this.setActionClip(clip);
        this.actionClipTicks = ticks;
    }

    /** Melee swings cycle through attack0, attack1 and attack2 (the original's nextAttack counter). */
    public void playAttackClip() {
        String clip = "attack" + this.nextAttack;
        this.nextAttack = (this.nextAttack + 1) % 3;
        AnimationIndex.Clip info = AnimationIndex.get(this.girlType).clip(clip);
        if (info != null) this.setActionClip(clip, Math.max(4, Math.round(info.seconds() * 20.0F)));
    }

    public boolean isParalyzed() {
        return this.entityData.get(PARALYZED);
    }

    public void setParalyzed(boolean paralyzed) {
        this.entityData.set(PARALYZED, paralyzed);
    }

    /** True while the owner flies on her back. */
    public boolean isFlightRide() {
        return this.entityData.get(FLIGHT_RIDE);
    }

    public void setFlightRide(boolean ride) {
        this.entityData.set(FLIGHT_RIDE, ride);
    }

    /** The bee only: tamed by the roll after a scene (a bee that already has an owner counts as tamed). */
    public boolean isTamed() {
        return this.entityData.get(TAMED) || this.hasOwner();
    }

    public void setTamed(boolean tamed) {
        this.entityData.set(TAMED, tamed);
    }

    public String bodyColor() {
        return this.entityData.get(BODY_COLOR);
    }

    public void setBodyColor(String color) {
        this.entityData.set(BODY_COLOR, color);
    }

    public String eyeColor() {
        return this.entityData.get(EYE_COLOR);
    }

    public void setEyeColor(String color) {
        this.entityData.set(EYE_COLOR, color);
    }

    public String dna() {
        return this.entityData.get(DNA);
    }

    public void setDna(String dna) {
        this.entityData.set(DNA, dna);
    }

    public float bodySize() {
        return this.entityData.get(BODY_SIZE);
    }

    public void setBodySize(float size) {
        this.entityData.set(BODY_SIZE, Math.max(0.0F, Math.min(0.25F, size)));
    }

    public @Nullable UUID tribeId() {
        String raw = this.entityData.get(TRIBE);
        if (raw.isEmpty()) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public void setTribe(@Nullable UUID tribe) {
        this.entityData.set(TRIBE, tribe == null ? "" : tribe.toString());
    }

    public boolean isTribeLeader() {
        return this.entityData.get(LEADER);
    }

    public void setTribeLeader(boolean leader) {
        this.entityData.set(LEADER, leader);
    }

    /** Client: animation cues that have fired during the current clip (the egg bone shows after "renderEgg"). */
    private final java.util.Set<String> cues = new java.util.HashSet<>();
    private int cueSeq = -1;

    public void noteCue(String cue) {
        if (this.cueSeq != this.getAnimationSeq()) {
            this.cues.clear();
            this.cueSeq = this.getAnimationSeq();
        }
        this.cues.add(cue);
    }

    public boolean hasCue(String cue) {
        return this.cueSeq == this.getAnimationSeq() && this.cues.contains(cue);
    }

    /** Galath's boost pips while she is being ridden (0 to 3). */
    public int boostCharges() {
        return this.entityData.get(BOOST_CHARGES);
    }

    public void setBoostCharges(int charges) {
        this.entityData.set(BOOST_CHARGES, Math.max(0, Math.min(com.trolmastercard.sexmod.galath.GalathBrain.MAX_BOOST_CHARGES, charges)));
    }

    /** Bones hidden by the wardrobe, comma separated. */
    public String hiddenBones() {
        return this.entityData.get(HIDDEN_BONES);
    }

    /** How long the hug lasts as a key to her bed scenes: two minutes. */
    private static final int HUG_TICKS = 2400;
    private int huggedTicks;
    /** Whether her intro clip (the hug that follows a scene choice) is playing before the scene's own clips. */
    private boolean introClip;

    /** Ellie: whether the hug is done, which opens her bed scenes. */
    public boolean hugged() {
        return this.entityData.get(HUGGED);
    }

    public void setHugged(boolean hugged) {
        this.entityData.set(HUGGED, hugged);
        this.huggedTicks = hugged ? HUG_TICKS : 0;
    }

    /** The wear parts she has on, by name. */
    public java.util.List<String> wornParts() {
        String names = this.entityData.get(WEAR_PARTS);
        return names.isEmpty() ? java.util.List.of() : java.util.Arrays.asList(names.split(","));
    }

    /** Whether this player may change her wardrobe: her own transformed player, or whoever holds the wand within reach (and owns her, if she is owned). */
    private boolean mayEditWardrobe(Player player) {
        // A transformed player edits their own character from the wardrobe key, no wand needed.
        boolean ownForm = this.isPlayerForm() && player.getUUID().equals(this.getOwnerId());
        boolean holdsWand = player.getMainHandItem().is(Main.GIRL_WAND.get()) || player.getOffhandItem().is(Main.GIRL_WAND.get());
        if (!ownForm && (!holdsWand || player.distanceToSqr(this) > 64.0)) return false;
        return !this.hasOwner() || player.getUUID().equals(this.getOwnerId());
    }

    /** Server: apply a wardrobe change from a player holding the girl wand within reach. */
    public void applyWardrobe(Player player, String hidden) {
        if (!this.mayEditWardrobe(player)) return;
        String clean = hidden.replaceAll("[^A-Za-z0-9_,]", "");
        this.entityData.set(HIDDEN_BONES, clean.length() > 7000 ? clean.substring(0, 7000) : clean);
    }

    /** Server: change a kobold's or goblin's look from the body sliders (the same rules as the wardrobe; every value is checked). */
    public void applyBody(Player player, String dna, String bodyColor, String eyeColor, float size) {
        if (!this.mayEditWardrobe(player)) return;
        if (this.girlType == GirlType.GOBLIN) {
            String[] parts = dna.split("-", -1);
            if (parts.length != com.trolmastercard.sexmod.goblin.GoblinLook.RANGES.length) return;
            this.setDna(com.trolmastercard.sexmod.goblin.GoblinLook.join(com.trolmastercard.sexmod.goblin.GoblinLook.genes(dna)));
        } else if (this.girlType == GirlType.KOBOLD) {
            String clean = com.trolmastercard.sexmod.kobold.KoboldGenes.valid(dna);
            if (clean == null) return;
            this.setDna(clean);
            for (com.trolmastercard.sexmod.kobold.KoboldColor color : com.trolmastercard.sexmod.kobold.KoboldColor.values()) {
                if (color.name().equals(bodyColor)) this.setBodyColor(color.name());
                if (color.name().equals(eyeColor)) this.setEyeColor(color.name());
            }
            if (!Float.isNaN(size)) this.setBodySize(size);
        }
    }

    /** Server: put wear parts on her (the same rules as the wardrobe). Names are plain and at most 16 of them. */
    public void applyWear(Player player, String parts) {
        if (!this.mayEditWardrobe(player)) return;
        java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>();
        for (String piece : parts.split(",")) {
            if (com.trolmastercard.sexmod.wear.WearCfg.validName(piece.strip()) && names.size() < 16) names.add(piece.strip());
        }
        this.entityData.set(WEAR_PARTS, String.join(",", names));
    }

    public GirlInventory inventory() {
        return this.inventory;
    }

    public @Nullable BlockPos home() {
        return this.home;
    }

    public boolean hasPendingBed() {
        return this.pendingBed != null;
    }

    public boolean isReturningHome() {
        return this.returningHome;
    }

    public void setReturningHome(boolean returningHome) {
        this.returningHome = returningHome;
    }

    /** True if the stack can be worn in the given armour slot. */
    public boolean isValidEquipment(ItemStack stack, EquipmentSlot slot) {
        var equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot() == slot;
    }

    /** Mirrors the equipment container into the real equipment slots so armour and sword take effect. */
    public void syncEquipment() {
        if (this.level().isClientSide()) return;
        for (int slot = 0; slot < GirlInventory.USED; slot++) {
            EquipmentSlot equipmentSlot = GirlInventory.equipmentFor(slot);
            if (equipmentSlot != null) {
                this.setItemSlot(equipmentSlot, this.inventory.getItem(slot).copy());
                this.setDropChance(equipmentSlot, 0.0F);
            }
        }
    }

    /** The girl says a line to everyone nearby, like the original's chat messages. */
    public void say(String key, Object... args) {
        if (this.level().isClientSide()) return;
        Component line = Component.literal("<").append(this.getDisplayName()).append("> ").append(Component.translatable(key, args));
        for (Player player : this.level().getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(40.0))) {
            player.displayClientMessage(line, false);
        }
    }

    private void sayEvent(GirlDialogue.Event event, Object... args) {
        String key = GirlDialogue.key(this.girlType, event);
        if (key != null) this.say(key, args);
    }

    // --- interaction --------------------------------------------------------------------------

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.goblinBrain != null && hand == InteractionHand.MAIN_HAND) return this.interactGoblin(player);
        if (this.mangBrain != null && !this.isPlayerForm()) return InteractionResult.PASS; // she has no menu
        if (hand != InteractionHand.MAIN_HAND || player.isShiftKeyDown()) return super.mobInteract(player, hand);
        if (this.isGalath() && !this.isPlayerForm()) return this.interactGalath(player);
        if (this.level().isClientSide() && !this.inScene()) openMenu.accept(this);
        return InteractionResult.SUCCESS;
    }

    /**
     * Goblin: a click picks her up (or catches the thief); a transformed player's goblin is carried with sneak+click
     * and offers her scenes on a plain click.
     */
    private InteractionResult interactGoblin(Player player) {
        if (this.isPlayerForm()) {
            if (!player.isShiftKeyDown()) {
                if (this.level().isClientSide() && !this.inScene() && !this.goblinBrain.carried()) openMenu.accept(this);
                return InteractionResult.SUCCESS;
            }
            if (this.level().isClientSide()) return InteractionResult.SUCCESS;
            if (player.getUUID().equals(this.getOwnerId()) || PlayerForms.isTransformed(player) || !(player instanceof ServerPlayer carrier)) return InteractionResult.PASS;
            return this.goblinBrain.interact(carrier);
        }
        if (this.level().isClientSide()) {
            // an unclaimed goblin with nothing to ask has no menu: the click itself is the action
            return InteractionResult.SUCCESS;
        }
        return player instanceof ServerPlayer serverPlayer ? this.goblinBrain.interact(serverPlayer) : InteractionResult.PASS;
    }

    /**
     * Galath: a wild one has no menu (a knocked-out one takes her surrender when right-clicked), her coin in hand
     * sends her back, and only her master gets the menu.
     */
    private InteractionResult interactGalath(Player player) {
        if (player.getMainHandItem().is(Main.GALATH_COIN.get())) return InteractionResult.PASS;
        if (!this.hasOwner() || this.isParalyzed()) {
            if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) this.galathBrain().surrender(serverPlayer);
            return InteractionResult.SUCCESS;
        }
        boolean busy = this.inScene() || this.isFlightRide() || this.actionClip().startsWith("desummon");
        if (this.level().isClientSide() && !busy && player.getUUID().equals(this.getOwnerId())) openMenu.accept(this);
        return InteractionResult.SUCCESS;
    }

    /** Server handler for an action chosen in the client menu. */
    public void performAction(ServerPlayer player, String actionId) {
        if (player.distanceToSqr(this) > MAX_ACTION_DISTANCE_SQ) {
            player.displayClientMessage(Component.translatable("msg.sexmod.too_far"), true);
            return;
        }
        if (this.goblinBrain != null && this.goblinBrain.handleAction(player, actionId)) return;
        if ("threesome".equals(actionId) && !this.hasMang()) return;
        if (this.inScene() || this.pendingBed != null) {
            this.sayEvent(GirlDialogue.Event.BUSY);
            player.displayClientMessage(Component.translatable("msg.sexmod.busy", this.getDisplayName()), true);
            return;
        }
        if (this.girlType == GirlType.ALLIE && (this.summonStage != 2 || !player.getUUID().equals(this.getOwnerId()))) return;
        boolean realGalath = this.isGalath() && !this.isPlayerForm();
        if (realGalath && (!player.getUUID().equals(this.getOwnerId()) || this.isParalyzed() || this.isFlightRide() || this.galathBrain().immobile())) return;
        if (GirlActions.RIDE.equals(actionId)) {
            if (realGalath) this.galathBrain().startRide(player);
            return;
        }
        if (this.isPlayerForm()) {
            if (!this.approvedRequest) {
                com.trolmastercard.sexmod.form.PlayerForms.request(player, this, actionId);
                return;
            }
            this.approvedRequest = false;
        }
        AnimationIndex index = AnimationIndex.get(this.girlType);
        if (this.girlType.follower && !realGalath && this.performCompanionAction(player, actionId)) return;
        if (GirlActions.DRESS.equals(actionId)) {
            if (!this.girlType.hasOutfit()) return;
            this.setDressed(true);
            return;
        }
        if (GirlActions.STRIP.equals(actionId)) {
            if (!this.girlType.hasOutfit() || !this.isDressed()) {
                player.displayClientMessage(Component.translatable("msg.sexmod.no_outfit"), true);
                return;
            }
            if (this.girlType == GirlType.JENNY && !this.isPlayerForm() && !charge(player, new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT), 1)) return;
            if (index.has("strip")) {
                this.scene = new GirlActions.Action(GirlActions.STRIP, null, 0, false, false, java.util.List.of());
                this.stage = -1;
                this.stripping = true;
                this.lockRotation();
                this.setAnimation("strip");
            } else {
                this.setDressed(false);
            }
            return;
        }

        if (this.girlType == GirlType.ELLIE && !this.isPlayerForm() && ("cowgirl".equals(actionId) || "missionary".equals(actionId)) && !this.hugged()) {
            // The original's hug gate: her bed scenes only open after the hug.
            player.displayClientMessage(Component.translatable("msg.sexmod.ellie_hug_first", this.getDisplayName()), true);
            return;
        }
        GirlActions.Action action = GirlActions.find(this.girlType, actionId);
        if (action == null) return;
        if (action.partner() && (player.isPassenger() || this.isVehicle())) {
            player.displayClientMessage(Component.translatable("msg.sexmod.busy", this.getDisplayName()), true);
            return;
        }
        GirlBeds.Spot bedSpot = null;
        if (action.bed() != GirlBeds.Rule.NONE && !this.isPlayerForm()) {
            GirlBeds.Result found = GirlBeds.find(this.level(), this.blockPosition(), action.bed());
            if (found.spot() == null) {
                this.sayEvent(found.bedSeen() ? GirlDialogue.Event.BED_BLOCKED : GirlDialogue.Event.NO_BED);
                player.displayClientMessage(Component.translatable(found.bedSeen() ? "msg.sexmod.bed_blocked" : "msg.sexmod.no_bed"), true);
                return;
            }
            bedSpot = found.spot();
        }
        if (action.extras().masterOnly() && !player.getUUID().equals(this.getOwnerId())) {
            player.displayClientMessage(Component.translatable("msg.sexmod.master_only", this.getDisplayName()), true);
            return;
        }
        if (!this.isPlayerForm() && !this.chargeAction(player, action)) return;
        action = this.withPayment(player, action);
        if (bedSpot != null) {
            // The original sends the girl to the bed first; the scene starts when she gets there.
            this.pendingBed = new PendingBed(action, player.getUUID(), bedSpot, 0);
            this.getNavigation().moveTo(bedSpot.stand().x, bedSpot.stand().y, bedSpot.stand().z, 1.0);
            return;
        }
        this.startScene(player, action);
    }

    /** For tests: a customer picks the mating press, which only her master is offered. */
    public void performMating(ServerPlayer player) {
        this.performAction(player, "mating");
    }

    /** A scene started by the character herself (the goblin queen's breeding): no menu, payment or bed. */
    public void beginGoblinScene(ServerPlayer player, String actionId) {
        this.beginHiddenScene(player, actionId);
    }

    /** A scene that no menu offers, started by the character herself (Galath's pounce and taming scenes, the goblin queen's breeding). */
    public void beginHiddenScene(ServerPlayer player, String actionId) {
        GirlActions.Action action = GirlActions.find(this.girlType, actionId);
        if (action != null && !this.inScene() && !player.isPassenger() && !this.isVehicle()) this.startScene(player, action);
    }

    public void setSceneYaw(float yaw) {
        this.sceneYaw = yaw;
    }

    /** Begins the chosen scene (after payment and, for bedded scenes, after the walk to the bed). */
    private void startScene(ServerPlayer player, GirlActions.Action action) {
        AnimationIndex index = AnimationIndex.get(this.girlType);
        if (this.galathBrain != null) this.galathBrain.land();
        if (this.galathBrain != null) this.galathBrain.beforeScene(action);
        if (this.goblinBrain != null) this.goblinBrain.beforeScene(player, action);
        this.scene = action;
        this.scenePartner = player.getUUID();
        this.lockRotation();
        if (action.partner()) {
            player.startRiding(this, true, false);
            // a held partner (the wild pounce) cannot stop it, so there is nothing to tell them
            if (!this.sceneLocked) {
                player.displayClientMessage(Component.translatable("msg.sexmod.scene",
                        Component.keybind("key.sexmod.advance"), Component.keybind("key.sneak")), true);
            }
        }
        if (this.girlType == GirlType.ELLIE && !this.isPlayerForm() && this.hugged() && index.has("hugselected") && ("cowgirl".equals(action.id()) || "missionary".equals(action.id()))) {
            // She says yes first ("Mhm.. I know~", "follow me, darling~"), then strips and the scene begins.
            this.introClip = true;
            this.stage = -1;
            this.stripping = false;
            this.setAnimation("hugselected");
            return;
        }
        this.beginStages(action, index);
    }

    /** The first clip of a scene: her strip when she is dressed and the scene asks for it, else the scene's own first clip. */
    private void beginStages(GirlActions.Action action, AnimationIndex index) {
        if (action.stripFirst() && this.girlType.hasOutfit() && this.isDressed() && index.has("strip")) {
            this.stage = -1;
            this.stripping = true;
            this.setAnimation("strip");
        } else {
            this.stage = 0;
            this.stripping = false;
            this.setAnimation(action.stages().get(0));
        }
    }

    /** Allie: called by the Allies lamp right after she is spawned. */
    public void beginSummon(Player summoner, boolean first, int usesAfter, boolean sand) {
        this.setOwner(summoner.getUUID());
        this.entityData.set(SUMMON_FIRST, first);
        this.usesAtSummon = usesAfter;
        this.sandSummon = sand;
        this.summonStage = 1;
        this.summonTicks = 0;
        String clip = sand ? "summon_sand" : first ? "summon" : "summon_normal";
        this.scene = new GirlActions.Action("summon", null, 0, false, false, java.util.List.of(clip));
        this.stage = 0;
        this.stripping = false;
        this.lockRotation();
        this.setAnimation(clip);
    }

    /** Runs a server-side scripted clip chain without a partner, then calls onEnd. */
    public void beginScript(String id, java.util.List<String> stages, @Nullable Runnable onEnd) {
        this.scene = new GirlActions.Action(id, null, 0, false, false, stages);
        this.stage = 0;
        this.stripping = false;
        this.scriptEnd = onEnd;
        this.lockRotation();
        this.setAnimation(stages.get(0));
    }

    public int summonStage() {
        return this.summonStage;
    }

    /** Allie: what happens when a scripted or chosen scene finishes. */
    private void allieSceneEnded(GirlActions.@Nullable Action ended) {
        if (this.summonStage == 1) {
            if (this.sandSummon) {
                this.summonStage = 3;
                this.vanishTimer = 40;
            } else {
                this.summonStage = 2;
                this.summonTicks = 0;
                Player owner = this.getOwnerPlayer();
                if (owner instanceof ServerPlayer serverPlayer && serverPlayer.connection.hasChannel(OpenMenuPayload.TYPE)) {
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(serverPlayer, new OpenMenuPayload(this.getId()));
                }
            }
        } else if (this.summonStage == 2 && ended != null) {
            if ("rich".equals(ended.id())) this.grantRichWish();
            this.summonStage = 3;
            this.vanishTimer = 40;
        }
    }

    private void grantRichWish() {
        if (!(this.level() instanceof ServerLevel server)) return;
        this.spawnAtLocation(server, new ItemStack(Items.DIAMOND, this.random.nextInt(2) + 1));
        this.spawnAtLocation(server, new ItemStack(Items.EMERALD, this.random.nextInt(2) + 1));
        this.spawnAtLocation(server, new ItemStack(Items.GOLD_INGOT, this.random.nextInt(2) + 1));
    }

    private void tickAllie() {
        if (this.summonStage == 0) return;
        if (this.vanishTimer >= 0) {
            if (this.level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.ENCHANTED_HIT, this.getX(), this.getY() + 1.0, this.getZ(), 6, 0.4, 0.8, 0.4, 0.05);
            }
            if (this.vanishTimer-- == 0) this.discard();
            return;
        }
        if (this.summonStage == 2 && this.scene == null && ++this.summonTicks > 2400) {
            this.summonStage = 3;
            this.vanishTimer = 40;
        }
        if (this.getOwnerPlayer() == null && this.tickCount % 200 == 0) this.discard();
    }

    /** Follow / stop following / home / equipment. Returns true when the id was one of those. */
    private boolean performCompanionAction(ServerPlayer player, String actionId) {
        boolean companionAction = actionId.equals(GirlActions.FOLLOW) || actionId.equals(GirlActions.UNFOLLOW) || actionId.equals(GirlActions.SET_HOME)
                || actionId.equals(GirlActions.GO_HOME) || actionId.equals(GirlActions.STORAGE) || actionId.equals(GirlActions.EQUIPMENT);
        if (companionAction && this.girlType == GirlType.BEE && !this.isTamed()) return true; // she has to like you first
        switch (actionId) {
            case GirlActions.FOLLOW -> {
                if (this.hasOwner()) return true;
                this.setOwner(player.getUUID());
                this.returningHome = false;
                this.sayEvent(GirlDialogue.Event.FOLLOW, player.getDisplayName());
            }
            case GirlActions.UNFOLLOW -> {
                if (!player.getUUID().equals(this.getOwnerId())) return true;
                this.setOwner(null);
                this.returningHome = true;
                this.sayEvent(GirlDialogue.Event.UNFOLLOW);
            }
            case GirlActions.SET_HOME -> {
                if (this.hasOwner() && !player.getUUID().equals(this.getOwnerId())) return true;
                this.home = this.blockPosition();
                player.displayClientMessage(Component.translatable("msg.sexmod.home_set"), true);
            }
            case GirlActions.GO_HOME -> {
                if (this.hasOwner() && !player.getUUID().equals(this.getOwnerId())) return true;
                this.setOwner(null);
                this.sayEvent(GirlDialogue.Event.GO_HOME);
                Runnable leave = () -> {
                    if (this.home == null) return;
                    this.level().playSound(null, this.blockPosition(), net.minecraft.sounds.SoundEvents.ENDER_PEARL_THROW, net.minecraft.sounds.SoundSource.NEUTRAL, 1.0F, 1.0F);
                    this.teleportTo(this.home.getX() + 0.5, this.home.getY(), this.home.getZ() + 0.5);
                };
                AnimationIndex pearls = AnimationIndex.get(this.girlType);
                String throwClip = pearls.has("throwpearl") ? "throwpearl" : pearls.has("throw_pearl") ? "throw_pearl" : null;
                if (throwClip != null && !this.inScene()) {
                    // She throws a pearl first, and is gone when the throw ends.
                    this.beginScript("gohome", java.util.List.of(throwClip), leave);
                } else {
                    leave.run();
                }
            }
            case GirlActions.STORAGE -> {
                if (!this.girlType.storage || !player.getUUID().equals(this.getOwnerId())) return true;
                player.openMenu(new SimpleMenuProvider((id, inventory, p) -> net.minecraft.world.inventory.ChestMenu.threeRows(id, inventory, this.storage), this.getDisplayName()));
            }
            case GirlActions.EQUIPMENT -> {
                if (!this.girlType.companion || !player.getUUID().equals(this.getOwnerId())) return true;
                player.openMenu(new SimpleMenuProvider((id, inventory, p) -> this.inventory.createMenu(id, inventory), this.getDisplayName()));
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** The partner's meter is full and they pressed Jump: skip to the scene's final (cum) stage. */
    public void finishByPlayer(ServerPlayer player) {
        if (this.scene == null || !this.scene.partner() || !this.hasPassenger(player) || this.stripping) return;
        int last = this.scene.stages().size() - 1;
        if (this.stage >= last) return;
        this.stage = last;
        this.setAnimation(this.scene.stages().get(last));
    }

    /** Called when the partner presses the "next stage" key: leaves a looping clip. */
    public void advanceByPlayer(ServerPlayer player) {
        if (this.scene == null || !this.hasPassenger(player) || this.stripping) return;
        AnimationIndex.Clip clip = AnimationIndex.get(this.girlType).clip(this.getAnimation());
        if (clip != null && clip.loops()) this.nextStage();
    }

    /** Customers of a kobold go through her payment clip first; her master and the horny do not. */
    private GirlActions.Action withPayment(ServerPlayer player, GirlActions.Action action) {
        String clip = action.extras().paymentClip();
        if (clip == null || !AnimationIndex.get(this.girlType).has(clip)) return action;
        if (player.getUUID().equals(this.getOwnerId()) || player.hasEffect(com.trolmastercard.sexmod.registry.ModEffects.HORNY)) return action;
        java.util.List<String> stages = new java.util.ArrayList<>(action.stages());
        stages.add(0, clip);
        return action.withStages(stages);
    }

    /** Both prices at once: nothing is taken unless the player can pay everything. */
    private boolean chargeAction(ServerPlayer player, GirlActions.Action action) {
        java.util.List<ItemStack> prices = new java.util.ArrayList<>();
        if (action.cost() != null) prices.add(new ItemStack(action.cost(), action.count()));
        if (action.extras().cost2() != null) prices.add(new ItemStack(action.extras().cost2(), action.extras().count2()));
        if (prices.isEmpty() || player.isCreative() || player.hasEffect(com.trolmastercard.sexmod.registry.ModEffects.HORNY)) return true;
        if (this.girlType == GirlType.KOBOLD && player.getUUID().equals(this.getOwnerId())) return true; // a kobold does not charge her own master
        var inventory = player.getInventory();
        for (ItemStack price : prices) {
            int found = inventory.clearOrCountMatchingItems(stack -> ItemStack.isSameItem(stack, price), 0, player.inventoryMenu.getCraftSlots());
            if (found < price.getCount()) {
                player.displayClientMessage(Component.translatable("msg.sexmod.need", price.getCount(), price.getHoverName()), true);
                return false;
            }
        }
        for (ItemStack price : prices) {
            inventory.clearOrCountMatchingItems(stack -> ItemStack.isSameItem(stack, price), price.getCount(), player.inventoryMenu.getCraftSlots());
        }
        return true;
    }

    private static boolean charge(ServerPlayer player, ItemStack price, int count) {
        if (player.isCreative() || player.hasEffect(com.trolmastercard.sexmod.registry.ModEffects.HORNY)) return true;
        var inventory = player.getInventory();
        int found = inventory.clearOrCountMatchingItems(stack -> ItemStack.isSameItem(stack, price), 0, player.inventoryMenu.getCraftSlots());
        if (found < count) {
            player.displayClientMessage(Component.translatable("msg.sexmod.need", count, price.getHoverName()), true);
            return false;
        }
        inventory.clearOrCountMatchingItems(stack -> ItemStack.isSameItem(stack, price), count, player.inventoryMenu.getCraftSlots());
        return true;
    }

    // --- scene progression (server) ------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) return;
        this.tickCompanion();
        this.tickAllie();
        this.tickBedWalk();
        this.tickWild();
        if (this.girlType == GirlType.BEE) this.tickAfterglow();
        if ((this.girlType == GirlType.KOBOLD || this.girlType == GirlType.GOBLIN) && this.dna().isEmpty()) this.randomizeLook();
        if (this.galathBrain != null) this.galathBrain.tick();
        if (this.koboldBrain != null && this.level() instanceof ServerLevel serverLevel) this.koboldBrain.tick(serverLevel);
        if (this.goblinBrain != null && !this.isRemoved() && this.level() instanceof ServerLevel serverLevel) this.goblinBrain.tick(serverLevel);
        if (this.mangBrain != null && !this.isRemoved() && this.level() instanceof ServerLevel serverLevel) this.mangBrain.tick(serverLevel);
        if (this.eggTicks > 0 && --this.eggTicks == 0) this.layEgg();
        if (this.actionClipTicks > 0 && --this.actionClipTicks == 0 && this.galathBrain == null) this.setActionClip("");
        if (this.scene == null) {
            // Scenes are not saved, but riding is: after a reload the partner would stay mounted
            // on a character that walks around. Drop them (a flight ride is the exception), and clear any stale clip.
            if (this.isVehicle() && !this.isFlightRide()) this.ejectPassengers();
            if (this.inScene()) this.setAnimation("");
            return;
        }

        if (this.scene.partner() && !this.stripping && !this.isVehicle() && this.stage >= 0) {
            Player held = this.sceneLocked && this.scenePartner != null ? this.level().getPlayerByUUID(this.scenePartner) : null;
            if (held != null && held.isAlive()) {
                // a held partner cannot step out of the scene
                held.startRiding(this, true, false);
            } else {
                this.endScene();
                return;
            }
        }
        this.getNavigation().stop();
        this.setYRot(this.sceneYaw);
        this.setYBodyRot(this.sceneYaw);
        this.setYHeadRot(this.sceneYaw);

        this.stageTicks++;
        AnimationIndex.Clip clip = AnimationIndex.get(this.girlType).clip(this.getAnimation());
        if (clip == null) {
            this.endScene();
            return;
        }
        int clipTicks = Math.max(1, Math.round(clip.seconds() * 20.0F));
        Integer cap = AnimationIndex.cap(this.girlType, this.getAnimation());
        this.fireCues(clip, clipTicks);
        if (!clip.loops()) {
            if (this.stageTicks >= (cap == null ? clipTicks : Math.min(clipTicks, cap))) this.nextStage();
        } else if (this.stageTicks % clipTicks == 0) {
            // a loop starts over: some clips swap to their other pose now and then (the original's random toggles)
            String variant = GirlActions.variantOf(this.girlType, this.getAnimation(), this.random);
            if (variant != null) this.setAnimation(variant);
        }
    }

    /** The keyframe effects of the clip that this tick passed, as the server sees them (the clients play the sounds from the same keyframes). */
    private void fireCues(AnimationIndex.Clip clip, int clipTicks) {
        if (clip.cues().isEmpty() || this.galathBrain == null) return;
        int now = this.stageTicks;
        int before = now - 1;
        for (AnimationIndex.Cue cue : clip.cues()) {
            boolean fires;
            if (clip.loops()) {
                int phase = now % clipTicks;
                int prev = before % clipTicks;
                fires = phase > prev ? cue.tick() > prev && cue.tick() <= phase : cue.tick() > prev || cue.tick() <= phase;
                if (cue.tick() >= clipTicks) fires = false;
            } else {
                fires = cue.tick() > before && cue.tick() <= now;
            }
            if (fires) this.galathBrain.onCue(cue.name());
        }
    }

    /** Whether the scene's partner is held on the character: the original anchored and locked the player (the wild pounce). */
    public void setSceneLocked(boolean locked) {
        this.sceneLocked = locked;
    }

    public boolean sceneLocked() {
        return this.sceneLocked;
    }

    /** Jumps the running scene to the stage that plays the named clip (the original's cum actions). */
    public void goToStage(String clip) {
        if (this.scene == null) return;
        int index = this.scene.stages().indexOf(clip);
        if (index < 0) return;
        this.stage = index;
        this.setAnimation(clip);
    }

    /** Ends the running scene right now (the player got away, or the scene was cut short). */
    public void cutScene() {
        if (this.scene != null) this.endScene();
    }

    // --- wild advances (bee, pregnant slime girl): she asks, the player answers ---------------------------

    /** Starts a scene a player just accepted from an advance: free of charge and without a bed. */
    public boolean startApproved(ServerPlayer player, String actionId) {
        GirlActions.Action action = GirlActions.find(this.girlType, actionId);
        if (action == null || this.inScene() || this.pendingBed != null || player.isPassenger() || this.isVehicle()) return false;
        if (player.distanceToSqr(this) > MAX_ACTION_DISTANCE_SQ * 4) return false;
        this.startScene(player, action);
        return true;
    }

    /** The player said no: she backs off for a while. */
    public void onAdvanceDeclined(ServerPlayer player) {
        this.askCooldown = 2400;
        this.hornyTimer = 0;
        player.displayClientMessage(Component.translatable("msg.sexmod.advance_declined", this.getDisplayName()), true);
        if (this.galathBrain != null && this.hasOwner()) this.galathBrain.deSummon();
    }

    public boolean isPregnant() {
        return this.slimeProgress >= 2;
    }

    private @Nullable ServerPlayer nearestFreePlayer(double range) {
        ServerPlayer best = null;
        double bestDistance = range * range;
        for (Player candidate : this.level().getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(range))) {
            if (!(candidate instanceof ServerPlayer player) || player.isSpectator() || player.isPassenger() || player.getUUID().equals(this.getOwnerId())) continue;
            if (PlayerForms.isTransformed(player)) continue;
            double distance = this.distanceToSqr(player);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = player;
            }
        }
        return best;
    }

    /** Server tick for the bee's arousal timer and the slime girl's pregnancy and birth. */
    private void tickWild() {
        if (this.askCooldown > 0) this.askCooldown--;
        if (this.isPlayerForm() || this.inScene() || this.pendingBed != null) return;
        if (this.girlType == GirlType.BEE && !this.hasOwner()) {
            if (this.hornyTimer < 4800) {
                this.hornyTimer++;
            } else if (this.askCooldown <= 0) {
                ServerPlayer target = this.nearestFreePlayer(10.0);
                if (target != null) {
                    if (this.distanceToSqr(target) > 4.0) {
                        this.getNavigation().moveTo(target, 1.0);
                    } else {
                        this.hornyTimer = 0;
                        this.askCooldown = 1200;
                        this.getNavigation().stop();
                        NpcRequests.ask(target, this, "sex");
                    }
                }
            }
        }
        if (this.girlType == GirlType.SLIME) this.tickSlime();
    }

    /** The mating press ends with an egg for the partner, in the tribe's colour and laid for the tribe. */
    private void layEgg() {
        if (this.scenePartner == null || !(this.level().getPlayerByUUID(this.scenePartner) instanceof ServerPlayer partner)) return;
        ItemStack egg = com.trolmastercard.sexmod.item.KoboldEggItem.create(com.trolmastercard.sexmod.kobold.KoboldColor.byName(this.bodyColor()), this.tribeId());
        if (!partner.getInventory().add(egg)) partner.drop(egg, false);
        this.playSound(com.trolmastercard.sexmod.registry.ModSounds.pick("misc.plob", this.random), 1.0F, 1.0F);
        partner.displayClientMessage(Component.translatable("msg.sexmod.egg_laid", this.getDisplayName()), true);
    }

    /** A fresh kobold or goblin gets its own colours, genes and size (a name tag renames her). */
    public void randomizeLook() {
        RandomSource r = this.random;
        if (this.girlType == GirlType.GOBLIN) {
            this.setDna(com.trolmastercard.sexmod.goblin.GoblinLook.randomDna(r));
            return;
        }
        this.setBodyColor(com.trolmastercard.sexmod.kobold.KoboldColor.random(r).name());
        this.setEyeColor(com.trolmastercard.sexmod.kobold.KoboldColor.random(r).name());
        this.setDna(com.trolmastercard.sexmod.kobold.KoboldGenes.random(r));
        this.setBodySize(r.nextFloat() * 0.25F);
        if (!this.hasCustomName()) this.setCustomName(Component.literal(com.trolmastercard.sexmod.kobold.KoboldNames.random(r)));
    }

    /**
     * The bee's afterglow after a scene (the original's doParticleStuff): sparkles, then at tick 200 a coin flip decides whether
     * she takes to you (hearts, and from then on she can follow, have a home and keep a chest) or not (angry villager particles).
     */
    private void tickAfterglow() {
        if (this.afterglow <= 0 || !(this.level() instanceof ServerLevel server)) return;
        int state = this.afterglow++;
        if (state < 200) {
            if (state < 40 && this.isTamed()) server.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.0, this.getZ(), 1, 0.4, 0.4, 0.4, 0.0);
            if (state % 4 == 0) server.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 1.0, this.getZ(), 2, 0.4, 0.4, 0.4, 0.0);
        } else if (state == 200 && !this.isTamed()) {
            this.setTamed(this.tameRoll.getAsBoolean());
        } else if (state > 200 && state % 4 == 0) {
            server.sendParticles(this.isTamed() ? ParticleTypes.HEART : ParticleTypes.ANGRY_VILLAGER, this.getX(), this.getY() + 1.0, this.getZ(), 1, 0.4, 0.4, 0.4, 0.0);
        }
        if (state >= 250) this.afterglow = 0;
    }

    private void tickSlime() {
        if (this.level() instanceof ServerLevel server && (this.isPregnant() || this.birthTimer > 0) && this.tickCount % 10 == 0) {
            server.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.4, this.getZ(), 1, 0.3, 0.3, 0.3, 0.0);
        }
        if (this.birthTimer > 0 && --this.birthTimer == 0) this.giveBirth();
        if (this.isPregnant() && this.askCooldown <= 0 && !this.hasOwner()) {
            ServerPlayer target = this.nearestFreePlayer(30.0);
            if (target != null && this.distanceToSqr(target) < 4.0 && this.onGround()) {
                this.askCooldown = 1200;
                String action = this.slimeProgress >= 4 && this.random.nextBoolean() ? "doggy" : "blowjob";
                NpcRequests.ask(target, this, action);
            }
        }
    }

    /** Called by the hop goal: slime hops raise pregnancy progress and she hops toward the nearest player once pregnant. */
    public float slimeHopYaw() {
        this.slimeHopCount++;
        if (this.isPregnant()) {
            this.slimeProgress++;
            ServerPlayer target = this.nearestFreePlayer(30.0);
            if (target != null) {
                return (float)(Math.atan2(target.getZ() - this.getZ(), target.getX() - this.getX()) * 180.0 / Math.PI) - 90.0F;
            }
        }
        return this.random.nextFloat() * 360.0F;
    }

    private void giveBirth() {
        if (!(this.level() instanceof ServerLevel server)) return;
        WildSlime baby = Main.WILD_SLIME.get().create(server, EntitySpawnReason.BREEDING);
        if (baby != null) {
            baby.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
            baby.setSize(1, true);
            server.addFreshEntity(baby);
        }
        server.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 1.0, this.getZ(), 20, 0.5, 0.6, 0.5, 0.1);
        this.playSound(com.trolmastercard.sexmod.registry.ModSounds.pick("misc.plob", this.random), 1.0F, 1.0F);
        this.slimeProgress = 0;
        this.setDressed(true);
    }

    /** The horny potion on a slime girl is the original's "impregnation" step. */
    @Override
    protected void onEffectAdded(net.minecraft.world.effect.MobEffectInstance effect, @Nullable Entity source) {
        super.onEffectAdded(effect, source);
        if (this.girlType == GirlType.SLIME && !this.level().isClientSide() && effect.getEffect().is(com.trolmastercard.sexmod.registry.ModEffects.HORNY)
                && !this.isPregnant() && this.birthTimer == 0 && !this.inScene()) {
            this.slimeProgress = 2;
            this.setDressed(false);
            this.removeEffect(com.trolmastercard.sexmod.registry.ModEffects.HORNY);
        }
    }

    private void tickBedWalk() {
        PendingBed pending = this.pendingBed;
        if (pending == null) return;
        Player partner = this.level().getPlayerByUUID(pending.player());
        if (!(partner instanceof ServerPlayer actor) || this.isRemoved() || this.inScene() || this.isDowned()) {
            this.pendingBed = null;
            return;
        }
        Vec3 stand = pending.spot().stand();
        int ticks = pending.ticks() + 1;
        boolean arrived = this.distanceToSqr(stand) < 0.6 || ticks > 200;
        if (!arrived) {
            if (ticks % 40 == 0) this.getNavigation().moveTo(stand.x, stand.y, stand.z, 1.0);
            this.pendingBed = new PendingBed(pending.action(), pending.player(), pending.spot(), ticks);
            return;
        }
        this.pendingBed = null;
        this.getNavigation().stop();
        this.teleportTo(stand.x, stand.y, stand.z);
        this.setYRot(pending.spot().yaw());
        this.setYHeadRot(pending.spot().yaw());
        this.yBodyRot = pending.spot().yaw();
        if (actor.distanceToSqr(this) > MAX_ACTION_DISTANCE_SQ * 4) {
            actor.displayClientMessage(Component.translatable("msg.sexmod.too_far"), true);
            return;
        }
        this.startScene(actor, pending.action());
    }

    private void tickCompanion() {
        if (this.huggedTicks > 0 && !this.inScene() && --this.huggedTicks == 0) this.entityData.set(HUGGED, false);
        if (this.home == null) this.home = this.blockPosition();
        if (this.tickCount == 1) this.syncEquipment();
        if (this.isDowned() && this.getHealth() >= this.getMaxHealth()) this.entityData.set(DOWNED, false);
        if (this.tickCount % 80 != 0 || this.getHealth() >= this.getMaxHealth()) return;
        if (!this.girlType.companion || !this.hasOwner()) {
            this.heal(1.0F);
            return;
        }
        boolean hostiles = !this.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                this.getBoundingBox().inflate(7.0, 1.0, 7.0), mob -> mob instanceof Enemy).isEmpty();
        float amount = hostiles ? 1.0F : 4.0F;
        this.heal(amount);
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.0 + this.random.nextDouble(),
                    this.getZ(), (int)amount, 1.0, 1.0, 1.0, this.random.nextGaussian());
        }
    }

    private void nextStage() {
        if (this.scene == null) return;
        if (this.introClip) {
            this.introClip = false;
            this.beginStages(this.scene, AnimationIndex.get(this.girlType));
            return;
        }
        if (this.stripping) {
            this.stripping = false;
            this.setDressed(false);
        }
        this.stage++;
        if (this.stage >= this.scene.stages().size()) {
            this.endScene();
        } else {
            this.setAnimation(this.scene.stages().get(this.stage));
        }
    }

    private void endScene() {
        GirlActions.Action ended = this.scene;
        this.scene = null;
        this.stripping = false;
        this.stage = 0;
        this.sceneLocked = false;
        this.ejectPassengers();
        this.setAnimation("");
        if (this.galathBrain != null) {
            Player partner = this.scenePartner == null ? null : this.level().getPlayerByUUID(this.scenePartner);
            this.galathBrain.onSceneEnded(ended, partner instanceof ServerPlayer serverPartner ? serverPartner : null);
        }
        if (this.goblinBrain != null) {
            Player partner = this.scenePartner == null ? null : this.level().getPlayerByUUID(this.scenePartner);
            this.goblinBrain.onSceneEnded(ended, partner instanceof ServerPlayer serverPartner ? serverPartner : null);
        }
        this.introClip = false;
        if (this.girlType == GirlType.ELLIE && !this.isPlayerForm() && ended != null) {
            if ("hug".equals(ended.id())) {
                // The hug is done: her bed scenes open, and the menu comes back for the one she hugged.
                this.setHugged(true);
                Player hugged = this.scenePartner == null ? null : this.level().getPlayerByUUID(this.scenePartner);
                if (hugged instanceof ServerPlayer serverPlayer && serverPlayer.connection.hasChannel(OpenMenuPayload.TYPE)) {
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(serverPlayer, new OpenMenuPayload(this.getId()));
                }
            } else if ("cowgirl".equals(ended.id()) || "missionary".equals(ended.id())) {
                this.setHugged(false);
            }
        }
        if (this.girlType == GirlType.ALLIE) this.allieSceneEnded(ended);
        if (this.girlType == GirlType.BEE && ended != null && ended.partner()) this.afterglow = 1;
        if (this.girlType == GirlType.SLIME && ended != null && ended.partner() && this.isPregnant()) {
            this.birthTimer = 2400;
            this.slimeProgress = 0;
        }
        Runnable end = this.scriptEnd;
        this.scriptEnd = null;
        if (end != null) end.run();
    }

    private void lockRotation() {
        this.sceneYaw = this.getYRot();
        this.getNavigation().stop();
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.inScene() || this.isDowned() || (this.galathBrain != null && this.galathBrain.immobile())
                || (this.goblinBrain != null && this.goblinBrain.immobile()) || (this.mangBrain != null && this.mangBrain.immobile());
    }

    // --- riding: the partner is hidden and drawn through the character's own player rig ---------

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Player && this.getPassengers().isEmpty();
    }

    /** Sideways distance of the (hidden) partner's eyes from the character during a scene. */
    private static final double VIEW_DISTANCE = 2.6;

    /**
     * The partner is drawn by the character's own player rig, so the real player only serves as the
     * camera: park their eyes beside the character at chest height, where nothing blocks the view.
     */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction moveFunction) {
        if (this.isFlightRide()) {
            // Flying with her master on her back.
            double yaw = Math.toRadians(this.getYRot());
            moveFunction.accept(passenger, this.getX() + Math.sin(yaw) * 0.25, this.getY() + this.getBbHeight() * 0.55, this.getZ() - Math.cos(yaw) * 0.25);
            return;
        }
        double yaw = Math.toRadians(this.getYRot());
        double eyeY = this.getY() + this.getBbHeight() * 0.6;
        double y = eyeY - passenger.getEyeHeight();
        // beside her, or on the other side, or in front or behind when a wall is in the way (a player inside a block sees black)
        double[][] spots = {{Math.cos(yaw), Math.sin(yaw)}, {-Math.cos(yaw), -Math.sin(yaw)}, {-Math.sin(yaw), Math.cos(yaw)}, {Math.sin(yaw), -Math.cos(yaw)}};
        for (double[] spot : spots) {
            double x = this.getX() + spot[0] * VIEW_DISTANCE;
            double z = this.getZ() + spot[1] * VIEW_DISTANCE;
            if (!this.level().getBlockState(BlockPos.containing(x, y, z)).blocksMotion()
                    && !this.level().getBlockState(BlockPos.containing(x, y + passenger.getEyeHeight(), z)).blocksMotion()) {
                moveFunction.accept(passenger, x, y, z);
                return;
            }
        }
        moveFunction.accept(passenger, this.getX(), this.getY() + this.getBbHeight() + 0.5, this.getZ());
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (this.level().isClientSide()) return;
        if (this.isFlightRide() && this.galathBrain != null) this.galathBrain.stopRide();
        if (this.scene != null && this.scene.partner() && !this.sceneLocked) this.endScene();
    }

    @Override
    public boolean isPushable() {
        return !this.inScene() && !this.isPlayerForm() && (this.goblinBrain == null || !this.goblinBrain.immobile()) && super.isPushable();
    }

    /** A goblin on someone's shoulder or in a scene cannot be clicked. */
    @Override
    public boolean isPickable() {
        return (this.goblinBrain == null || this.goblinBrain.pickable()) && (this.mangBrain == null || this.mangBrain.pickable()) && super.isPickable();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isGalath() && !this.isPlayerForm()) return this.hurtGalath(level, source, amount);
        if (this.girlType == GirlType.KOBOLD && !this.isPlayerForm()) return this.hurtKobold(level, source, amount);
        if (this.girlType == GirlType.GOBLIN && !this.isPlayerForm()) return this.hurtGoblin(level, source, amount);
        if (this.mangBrain != null && !this.isPlayerForm() && this.mangBrain.bound()) return this.mangBrain.hurt(level, source, amount) && super.hurtServer(level, source, amount);
        // The original characters enter their own states instead of dying to player hits.
        if (source.getEntity() instanceof Player) return false;
        if (this.girlType.companion && this.hasOwner() && !this.isDowned() && amount >= this.getHealth()) {
            // Bound girls go down at 0 HP instead of dying; healing to full gets them back up.
            this.entityData.set(DOWNED, true);
            this.setHealth(1.0F);
            this.setTarget(null);
            return true;
        }
        return super.hurtServer(level, source, amount);
    }

    /**
     * Galath ignores fire, drowning, cactus, falls and walls. Wild, players can fight her and running out of health knocks
     * her out instead of killing her; tamed, only the world can hurt her and she returns to her coin instead of dying.
     */
    private boolean hurtGalath(ServerLevel level, DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) || source.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING)
                || source.is(net.minecraft.tags.DamageTypeTags.IS_FALL) || source.is(net.minecraft.world.damagesource.DamageTypes.CACTUS)
                || source.is(net.minecraft.world.damagesource.DamageTypes.FLY_INTO_WALL) || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
            return false;
        }
        if (this.isParalyzed() || this.galathBrain().immobile()) return false;
        if (this.hasOwner()) {
            if (source.getEntity() instanceof Player) return false;
            if (amount >= this.getHealth()) {
                this.setHealth(1.0F);
                this.galathBrain().deSummon();
                return true;
            }
            return super.hurtServer(level, source, amount);
        }
        if (amount >= this.getHealth()) {
            Entity attacker = source.getEntity();
            this.galathBrain().knockOut(attacker == null ? null : attacker.position());
            return true;
        }
        return super.hurtServer(level, source, amount);
    }

    /** A goblin that someone holds takes no damage but the void's; otherwise she can be hurt and killed like any mob. */
    private boolean hurtGoblin(ServerLevel level, DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
        if (this.carrierId() != null || this.goblinBrain.mode() == com.trolmastercard.sexmod.goblin.GoblinBrain.Mode.SCENE
                || this.goblinBrain.mode() == com.trolmastercard.sexmod.goblin.GoblinBrain.Mode.GUARD_SCENE) return false;
        if (source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) && this.goblinBrain.mode() == com.trolmastercard.sexmod.goblin.GoblinBrain.Mode.SIT) return false;
        return super.hurtServer(level, source, amount);
    }

    /** Kobolds are hurt by anybody but their master; a hit calls the tribe to arms. IN_WALL damage lifts her out instead. */
    private boolean hurtKobold(ServerLevel level, DamageSource source, float amount) {
        if (source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
            this.teleportTo(this.getX(), this.getY() + 1.0, this.getZ());
            return false;
        }
        Entity attacker = source.getEntity();
        if (attacker != null && attacker.getUUID().equals(this.getOwnerId())) return false;
        if (attacker instanceof Player player && player.isCreative()) return false;
        var manager = com.trolmastercard.sexmod.kobold.TribeManager.get(level);
        var tribe = manager.tribe(this.tribeId());
        if (tribe != null && attacker instanceof net.minecraft.world.entity.LivingEntity living && !(living instanceof GirlEntity)) {
            tribe.alertTicks = 1200;
            tribe.combatants.add(living.getUUID());
            if (level.getGameTime() - tribe.lastAlert > 200 && tribe.master != null && level.getPlayerByUUID(tribe.master) instanceof Player master) {
                tribe.lastAlert = level.getGameTime();
                master.displayClientMessage(Component.translatable("msg.sexmod.tribe_attacked").withStyle(net.minecraft.ChatFormatting.RED), true);
            }
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.girlType == GirlType.KOBOLD && this.level() instanceof ServerLevel level) com.trolmastercard.sexmod.kobold.TribeManager.onMemberDeath(level, this);
        if (this.goblinBrain != null && this.level() instanceof ServerLevel level) this.goblinBrain.onDeath(level);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        // only a kobold's master renames her with a name tag
        if (this.girlType == GirlType.KOBOLD && player.getItemInHand(hand).is(Items.NAME_TAG) && !player.getUUID().equals(this.getOwnerId())) return InteractionResult.PASS;
        return super.interact(player, hand);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (this.galathBrain != null) this.galathBrain.startSeenBy(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (this.galathBrain != null) this.galathBrain.stopSeenBy(player);
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (this.galathBrain != null) this.galathBrain.onRemoved();
        super.remove(reason);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        for (int slot = 0; slot < this.inventory.getContainerSize(); slot++) {
            ItemStack stack = this.inventory.getItem(slot);
            if (!stack.isEmpty()) this.spawnAtLocation(level, stack.copy());
        }
        this.inventory.clearContent();
        for (int slot = 0; slot < this.storage.getContainerSize(); slot++) {
            ItemStack stack = this.storage.getItem(slot);
            if (!stack.isEmpty()) this.spawnAtLocation(level, stack.copy());
        }
        this.storage.clearContent();
    }

    public SimpleContainer storage() {
        return this.storage;
    }

    // --- voice: the original's hurt, death and (rare) ambient sounds --------------------------------

    @Override
    protected net.minecraft.sounds.@Nullable SoundEvent getAmbientSound() {
        if (this.random.nextInt(10000) != 0) return null;
        this.say("sexmod.whopa");
        return com.trolmastercard.sexmod.registry.ModSounds.pick("misc.fart", this.random);
    }

    @Override
    protected net.minecraft.sounds.@Nullable SoundEvent getHurtSound(DamageSource source) {
        return switch (this.girlType) {
            case JENNY -> null;
            case LUNA -> com.trolmastercard.sexmod.registry.ModSounds.pick("girls.luna.ouu", this.random);
            case GALATH -> this.tickCount % 20 == 0 ? com.trolmastercard.sexmod.registry.ModSounds.pick("girls.galath.uuh", this.random) : null;
            default -> super.getHurtSound(source);
        };
    }

    @Override
    protected net.minecraft.sounds.@Nullable SoundEvent getDeathSound() {
        return switch (this.girlType) {
            case JENNY -> com.trolmastercard.sexmod.registry.ModSounds.pick("girls.jenny.sigh", this.random);
            case LUNA -> this.random.nextFloat() * 100.0F > 95.0F
                    ? com.trolmastercard.sexmod.registry.ModSounds.GIRLS_ALLIE_SCAWY_SCAWY2.get()
                    : com.trolmastercard.sexmod.registry.ModSounds.GIRLS_LUNA_OUU_OUU12.get();
            case GALATH -> null;
            default -> super.getDeathSound();
        };
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Dressed", this.entityData.get(DRESSED));
        output.storeNullable("Owner", UUIDUtil.CODEC, this.getOwnerId());
        output.storeNullable("Home", BlockPos.CODEC, this.home);
        output.putBoolean("Downed", this.isDowned());
        output.putString("HiddenBones", this.hiddenBones());
        output.putString("WearParts", this.entityData.get(WEAR_PARTS));
        output.putInt("SlimeProgress", this.slimeProgress);
        output.putInt("BirthTimer", this.birthTimer);
        output.putInt("HornyTimer", this.hornyTimer);
        if (this.isParalyzed()) output.putBoolean("Paralyzed", true);
        if (this.entityData.get(TAMED)) output.putBoolean("Tamed", true);
        if (!this.dna().isEmpty()) {
            output.putString("Dna", this.dna());
            output.putString("BodyColor", this.bodyColor());
            output.putString("EyeColor", this.eyeColor());
            output.putFloat("BodySize", this.bodySize());
        }
        output.storeNullable("Tribe", UUIDUtil.CODEC, this.tribeId());
        if (this.galathBrain != null) output.storeNullable("Mang", UUIDUtil.CODEC, this.galathBrain.mangId());
        if (this.goblinBrain != null) this.goblinBrain.save(output);
        if (this.isTribeLeader()) output.putBoolean("Leader", true);
        net.minecraft.world.ContainerHelper.saveAllItems(output, this.inventory.getItems());
        if (this.girlType.storage || this.girlType == GirlType.KOBOLD) net.minecraft.world.ContainerHelper.saveAllItems(output.child("Storage"), this.storage.getItems());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setDressed(input.getBooleanOr("Dressed", true));
        this.setOwner(input.read("Owner", UUIDUtil.CODEC).orElse(null));
        this.home = input.read("Home", BlockPos.CODEC).orElse(null);
        this.entityData.set(DOWNED, input.getBooleanOr("Downed", false));
        this.entityData.set(HIDDEN_BONES, input.getStringOr("HiddenBones", ""));
        this.entityData.set(WEAR_PARTS, input.getStringOr("WearParts", ""));
        this.slimeProgress = input.getIntOr("SlimeProgress", 0);
        this.birthTimer = input.getIntOr("BirthTimer", 0);
        this.hornyTimer = input.getIntOr("HornyTimer", 3200);
        this.setTamed(input.getBooleanOr("Tamed", false));
        this.setDna(input.getStringOr("Dna", ""));
        this.setBodyColor(input.getStringOr("BodyColor", ""));
        this.setEyeColor(input.getStringOr("EyeColor", ""));
        this.setBodySize(input.getFloatOr("BodySize", 0.25F));
        this.setTribe(input.read("Tribe", UUIDUtil.CODEC).orElse(null));
        this.setTribeLeader(input.getBooleanOr("Leader", false));
        if (this.galathBrain != null) this.galathBrain.setMangId(input.read("Mang", UUIDUtil.CODEC).orElse(null));
        if (this.goblinBrain != null) this.goblinBrain.load(input);
        if (this.galathBrain != null && input.getBooleanOr("Paralyzed", false) && !this.hasOwner()) {
            this.setParalyzed(true);
            this.galathBrain.restoreParalysis();
        }
        this.inventory.clearContent();
        net.minecraft.world.ContainerHelper.loadAllItems(input, this.inventory.getItems());
        this.syncEquipment();
        if (this.girlType.storage || this.girlType == GirlType.KOBOLD) {
            this.storage.clearContent();
            net.minecraft.world.ContainerHelper.loadAllItems(input.childOrEmpty("Storage"), this.storage.getItems());
        }
    }

    // --- GeckoLib -------------------------------------------------------------------------------

    private int observedSeq = -1;
    private int observedActionSeq = -1;

    /** A companion's clip outside scenes: a sword swing or bow draw, the downed pose, crouching under low ceilings, running or walking. */
    private String companionClip(boolean moving, AnimationIndex index) {
        String forced = this.actionClip();
        if (!forced.isEmpty() && index.has(forced)) return forced;
        if (this.isDowned() && index.has("downed")) return "downed";
        if (this.girlType == GirlType.ELLIE && this.isBedBlocked() && index.has("crouchwalk")) return moving ? "crouchwalk" : "crouchidle";
        if (moving) return this.isSprinting() && index.has("run") ? "run" : index.has("walk") ? "walk" : "idle";
        return index.has("idle") ? "idle" : "null";
    }

    /**
     * A goblin's clip outside a scene: the clip her state forces ("%" is 1 for the carrier looking out of first person, else 3),
     * the running clip in the air, the walk, or the idle.
     */
    private String goblinClip(boolean moving, AnimationIndex index) {
        String forced = this.actionClip();
        if (!forced.isEmpty()) {
            if (forced.equals("running") && !this.onGround() && index.has("fly")) return "fly";
            // The carrier looking out of first person plays the "1person" clips (the original's camera mode string); everyone else, the "3person" ones.
            if (forced.contains("%") && firstPersonCarrier.test(this)) {
                String first = forced.replace("%", "1");
                if (index.has(first)) return first;
            }
            String resolved = forced.replace("%", "3");
            if (index.has(resolved)) return resolved;
        }
        if (moving && !this.onGround() && index.has("fly")) return "fly";
        if (moving && index.has("walk")) return "walk";
        return index.has("idle") ? "idle" : "null";
    }

    /** The original's isBedBlocked: a block two above her feet (a low ceiling) makes Ellie crouch. */
    public boolean isBedBlocked() {
        BlockPos above = this.blockPosition().above(2);
        return !this.level().getBlockState(above).getCollisionShape(this.level(), above).isEmpty();
    }

    /** Galath's clip outside scenes: a forced action clip, the ride, flying idle, or the ground walk. */
    private String galathClip(boolean moving, AnimationIndex index) {
        String forced = this.actionClip();
        if (!forced.isEmpty() && index.has(forced)) return forced;
        if (this.isFlightRide()) return "controlled_flight";
        boolean grounded = this.onGround() || (this.getY() - Math.floor(this.getY()) < 0.3 && !this.level().getBlockState(this.blockPosition().below()).getCollisionShape(this.level(), this.blockPosition().below()).isEmpty());
        if (!grounded) return "idle_flying";
        if (moving) return this.isSprinting() && index.has("run") ? "run" : "walk";
        return "idle";
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationIndex index = AnimationIndex.get(this.girlType);
        AnimationController<GirlEntity> controller = new AnimationController<>("main", 4, test -> {
            String clipName = this.getAnimation();
            if (clipName.isEmpty()) {
                if (this.girlType == GirlType.BEE) {
                    clipName = this.hasOwner() && index.has("idle_has_chest") ? "idle_has_chest" : "idle";
                } else if (this.girlType == GirlType.SLIME) {
                    clipName = !this.onGround() && index.has("jumpair") ? "jumpair" : "idle";
                } else if (this.girlType == GirlType.ALLIE) {
                    clipName = this.entityData.get(SUMMON_FIRST) ? "summon_wait" : "summon_normal_wait";
                } else if (this.girlType == GirlType.GALATH) {
                    clipName = this.galathClip(test.isMoving(), index);
                    if (clipName.equals(this.actionClip()) && this.observedActionSeq != this.actionSeq()) {
                        this.observedActionSeq = this.actionSeq();
                        test.controller().reset();
                    }
                } else if (this.girlType == GirlType.MANGLELIE) {
                    clipName = this.actionClip().isEmpty() || !index.has(this.actionClip()) ? (test.isMoving() && index.has("walk") ? "walk" : index.has("idle") ? "idle" : "null") : this.actionClip();
                    if (!this.actionClip().isEmpty() && this.observedActionSeq != this.actionSeq()) {
                        this.observedActionSeq = this.actionSeq();
                        test.controller().reset();
                    }
                } else if (this.girlType == GirlType.GOBLIN) {
                    clipName = this.goblinClip(test.isMoving(), index);
                    if (!this.actionClip().isEmpty() && this.observedActionSeq != this.actionSeq()) {
                        this.observedActionSeq = this.actionSeq();
                        test.controller().reset();
                    }
                } else if (this.girlType.companion) {
                    clipName = this.companionClip(test.isMoving(), index);
                    if (clipName.equals(this.actionClip()) && this.observedActionSeq != this.actionSeq()) {
                        this.observedActionSeq = this.actionSeq();
                        test.controller().reset();
                    }
                } else {
                    clipName = test.isMoving() && index.has("walk") ? "walk" : index.has("idle") ? "idle" : "null";
                }
            } else if (this.observedSeq != this.getAnimationSeq()) {
                this.observedSeq = this.getAnimationSeq();
                test.controller().reset();
            }
            AnimationIndex.Clip clip = index.clip(clipName);
            if (clip == null) return PlayState.STOP;
            return test.setAndContinue(clip.loops() ? RawAnimation.begin().thenLoop(clip.fullName()) : RawAnimation.begin().thenPlay(clip.fullName()));
        });
        controller.setSoundKeyframeHandler(event -> playCue.accept(this, event.keyframeData().getSound()));
        controllers.add(controller);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }
}
