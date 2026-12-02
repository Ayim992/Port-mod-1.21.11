package com.trolmastercard.sexmod.item;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.registry.ModComponents;
import com.trolmastercard.sexmod.registry.ModComponents.GalathSoul;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The coin Galath's soul is bound to. Holding use for the 4-second summon window calls her to her master's side;
 * using the coin on her sends her back. A coin that is not bound to anyone does nothing.
 */
public class GalathCoinItem extends Item implements GeoItem {
    public static final int SUMMON_TICKS = 80;
    /** Her soul's health floor on a summon, so a master is never handed a girl at 1 HP for long. */
    private static final float MIN_HEALTH_FRACTION = 0.3F;

    public GalathCoinItem(Properties properties) {
        super(properties);
    }

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    /** The client says whether the player is using this item right now (drives the use animation). */
    public static BooleanSupplier using = () -> false;

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<GalathCoinItem>("main", 0, test -> test.setAndContinue(using.getAsBoolean() ? RawAnimation.begin().thenPlayAndHold("animation.galath_coin.summon") : RawAnimation.begin().thenLoop("animation.galath_coin.new"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(new GeoRenderProvider() {
            private GeoItemRenderer<?> renderer;

            @Override
            public GeoItemRenderer<?> getGeoItemRenderer() {
                if (this.renderer == null) this.renderer = com.trolmastercard.sexmod.client.GeoItemRenderers.coin();
                return this.renderer;
            }
        });
    }

    public static void bind(ItemStack coin, UUID owner, float health) {
        bind(coin, owner, health, false);
    }

    /** The coin also remembers whether she has a Manglelie, who is made anew whenever she is called. */
    public static void bind(ItemStack coin, UUID owner, float health, boolean mang) {
        coin.set(ModComponents.GALATH_SOUL.get(), new GalathSoul(owner, health, mang));
    }

    public static @Nullable GalathSoul soul(ItemStack stack) {
        return stack.get(ModComponents.GALATH_SOUL.get());
    }

    /** The master's summoned Galath in this level, if any. */
    public static @Nullable GirlEntity summoned(Level level, UUID owner) {
        for (net.minecraft.world.entity.Entity entity : level instanceof ServerLevel server ? server.getAllEntities() : java.util.List.<net.minecraft.world.entity.Entity>of()) {
            if (entity instanceof GirlEntity girl && girl.girlType() == GirlType.GALATH && owner.equals(girl.getOwnerId()) && !girl.isRemoved()) return girl;
        }
        return null;
    }

    /** Writes the health she goes back with into her master's coin (the coin keeps her soul between summons). */
    public static void rememberHealth(GirlEntity galath) {
        UUID owner = galath.getOwnerId();
        if (owner == null || !(galath.level() instanceof ServerLevel server) || !(server.getPlayerByUUID(owner) instanceof ServerPlayer player)) return;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            GalathSoul soul = soul(stack);
            if (stack.is(Main.GALATH_COIN.get()) && soul != null && soul.owner().equals(owner)) {
                bind(stack, owner, galath.getHealth(), galath.hasMang());
                return;
            }
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        GalathSoul soul = soul(stack);
        if (soul == null) {
            if (!level.isClientSide()) player.displayClientMessage(Component.translatable("msg.sexmod.coin_cold"), true);
            return InteractionResult.FAIL;
        }
        if (!soul.owner().equals(player.getUUID())) {
            if (!level.isClientSide()) player.displayClientMessage(Component.translatable("msg.sexmod.coin_not_yours"), true);
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide() && summoned(level, player.getUUID()) != null) {
            player.displayClientMessage(Component.translatable("msg.sexmod.galath_here"), true);
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        GalathSoul soul = soul(stack);
        if (soul == null || !(target instanceof GirlEntity girl) || girl.girlType() != GirlType.GALATH || !soul.owner().equals(girl.getOwnerId())
                || !player.getUUID().equals(girl.getOwnerId())) {
            return InteractionResult.PASS;
        }
        if (!player.level().isClientSide() && !girl.isParalyzed()) girl.galathBrain().deSummon();
        return InteractionResult.SUCCESS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BRUSH;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return SUMMON_TICKS;
    }

    private static Vec3 summonPoint(Player player) {
        double yaw = Math.toRadians(player.getYHeadRot());
        return player.position().add(-Math.sin(yaw) * 2.0, 0.0, Math.cos(yaw) * 2.0);
    }

    /** Energy streams from the coin to the summon point between 1 and 3 seconds of the window. */
    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server) || !(user instanceof Player player)) return;
        int ticks = SUMMON_TICKS - remaining;
        if (ticks < 20 || ticks > 60) return;
        Vec3 from = player.getEyePosition().add(player.getLookAngle().scale(0.6)).add(0.0, -0.4, 0.0);
        Vec3 to = summonPoint(player).add(0.0, 1.0, 0.0);
        double along = (ticks - 20) / 40.0;
        Vec3 at = from.lerp(to, along);
        server.sendParticles(ParticleTypes.PORTAL, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.4);
        server.sendParticles(net.minecraft.core.particles.PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0F), at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0.01);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!(level instanceof ServerLevel server) || !(user instanceof ServerPlayer player)) return stack;
        GalathSoul soul = soul(stack);
        if (soul == null || !soul.owner().equals(player.getUUID()) || summoned(level, player.getUUID()) != null) return stack;
        Vec3 at = summonPoint(player);
        GirlEntity galath = Main.GIRLS.get(GirlType.GALATH).get().create(server, EntitySpawnReason.MOB_SUMMONED);
        if (galath == null) return stack;
        float yaw = player.getYHeadRot() + 180.0F;
        galath.snapTo(at.x, at.y + 0.2, at.z, yaw, 0.0F);
        galath.setYHeadRot(yaw);
        galath.setOwner(player.getUUID());
        galath.setHealth(Math.max(soul.health(), galath.getMaxHealth() * MIN_HEALTH_FRACTION));
        server.addFreshEntity(galath);
        galath.galathBrain().beginSummon();
        if (soul.mang()) galath.galathBrain().spawnMang();
        server.sendParticles(ParticleTypes.PORTAL, at.x, at.y + 1.0, at.z, 120, 0.6, 1.0, 0.6, 0.5);
        server.sendParticles(net.minecraft.core.particles.PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0F), at.x, at.y + 1.0, at.z, 40, 0.5, 0.8, 0.5, 0.02);
        return stack;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return soul(stack) != null;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.sexmod.galath_coin.desc").withStyle(net.minecraft.ChatFormatting.GRAY));
        if (soul(stack) == null) builder.accept(Component.translatable("item.sexmod.galath_coin.unbound").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }
}
