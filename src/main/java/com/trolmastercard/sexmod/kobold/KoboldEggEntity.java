package com.trolmastercard.sexmod.kobold;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A kobold egg: it wiggles more and more over 12000 ticks (ten minutes), then hatches into a kobold of the egg's colour that
 * joins the tribe whose id is on the egg. Hitting it breaks it.
 */
public class KoboldEggEntity extends Entity implements GeoEntity {
    public static final int HATCH_TICKS = 12000;
    private static final EntityDataAccessor<String> COLOR = SynchedEntityData.defineId(KoboldEggEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(KoboldEggEntity.class, EntityDataSerializers.INT);

    private @Nullable UUID tribe;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public KoboldEggEntity(EntityType<? extends KoboldEggEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(COLOR, KoboldColor.DEFAULT.name());
        builder.define(AGE, 0);
    }

    public KoboldColor color() {
        return KoboldColor.byName(this.entityData.get(COLOR));
    }

    public void setColor(KoboldColor color) {
        this.entityData.set(COLOR, color.name());
    }

    public int age() {
        return this.entityData.get(AGE);
    }

    public void setAge(int age) {
        this.entityData.set(AGE, age);
    }

    public @Nullable UUID tribe() {
        return this.tribe;
    }

    public void setTribe(@Nullable UUID tribe) {
        this.tribe = tribe;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) return;
        if (!this.onGround()) this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.04, 0.0));
        this.move(net.minecraft.world.entity.MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.8));
        this.setAge(this.age() + 1);
        if (this.age() >= HATCH_TICKS && this.level() instanceof ServerLevel level) this.hatch(level);
    }

    /** The egg breaks open: a new kobold of the egg's colour, in the tribe the egg was laid for. */
    public void hatch(ServerLevel level) {
        GirlEntity kobold = Main.GIRLS.get(GirlType.KOBOLD).get().create(level, EntitySpawnReason.BREEDING);
        if (kobold != null) {
            kobold.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
            kobold.randomizeLook();
            kobold.setBodyColor(this.color().name());
            kobold.setBodySize(level.getRandom().nextFloat() * 0.25F);
            level.addFreshEntity(kobold);
            TribeManager.joinOnHatch(level, kobold, this.tribe);
            for (net.minecraft.world.entity.player.Player player : level.getEntitiesOfClass(net.minecraft.world.entity.player.Player.class, this.getBoundingBox().inflate(24.0))) {
                player.displayClientMessage(Component.translatable("msg.sexmod.egg_hatched", kobold.getDisplayName()).withStyle(this.color().chat), false);
            }
        }
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.3, this.getZ(), 30, 0.2, 0.2, 0.2, 0.05);
        level.playSound(null, this.blockPosition(), SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.NEUTRAL, 1.0F, 1.0F);
        this.discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isRemoved()) return false;
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.3, this.getZ(), 8, 0.2, 0.2, 0.2, 0.02);
        this.discard();
        return true;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putString("Color", this.color().name());
        output.putInt("Age", this.age());
        output.storeNullable("Tribe", UUIDUtil.CODEC, this.tribe);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(COLOR, KoboldColor.byName(input.getStringOr("Color", "")).name());
        this.setAge(input.getIntOr("Age", 0));
        this.tribe = input.read("Tribe", UUIDUtil.CODEC).orElse(null);
    }

    // --- GeckoLib: the wiggle escalates with age ---------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<KoboldEggEntity>("main", 0, test -> {
            int age = this.age();
            double progress = age / (double)HATCH_TICKS;
            String clip = age >= HATCH_TICKS - 20 ? "hatch" : progress > 0.98 ? "veryfast" : progress > 0.85 ? "fast" : progress > 0.75 ? "medium" : progress > 0.5 ? "slow" : "null";
            return test.setAndContinue(RawAnimation.begin().thenLoop("animation.model." + clip));
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
