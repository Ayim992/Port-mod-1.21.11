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
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Summons Allie after a 95-tick rub. Three rubs per lamp, one wish per rub. The summon is skipped
 * (and the rub not counted) when she would appear on sand, which she is afraid of.
 */
public class AlliesLampItem extends Item implements GeoItem {
    public static final int RUB_TICKS = 95;
    private static final int PARTICLE_START = 50;
    public static final int MAX_USES = 3;

    public AlliesLampItem(Properties properties) {
        super(properties);
    }

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    /** The client says whether the player is using this item right now (drives the use animation). */
    public static BooleanSupplier using = () -> false;

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<AlliesLampItem>("main", 0, test -> test.setAndContinue(using.getAsBoolean() ? RawAnimation.begin().thenPlayAndHold("animation.lamp.rub") : RawAnimation.begin().thenLoop("animation.lamp.null"))));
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
                if (this.renderer == null) this.renderer = com.trolmastercard.sexmod.client.GeoItemRenderers.lamp();
                return this.renderer;
            }
        });
    }

    public static int uses(ItemStack stack) {
        return stack.getOrDefault(ModComponents.LAMP_USES.get(), 0);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (uses(stack) >= MAX_USES) {
            if (!level.isClientSide()) player.displayClientMessage(Component.translatable("msg.sexmod.lamp_empty"), true);
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide() && activeAllie(level, player) != null) {
            player.displayClientMessage(Component.translatable("msg.sexmod.allie_here"), true);
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    private static GirlEntity activeAllie(Level level, Player player) {
        for (GirlEntity girl : level.getEntitiesOfClass(GirlEntity.class, player.getBoundingBox().inflate(64.0))) {
            if (girl.girlType() == GirlType.ALLIE && player.getUUID().equals(girl.getOwnerId())) return girl;
        }
        return null;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BRUSH;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return RUB_TICKS;
    }

    private static Vec3 summonPoint(Player player) {
        double yaw = Math.toRadians(player.getYHeadRot());
        return player.position().add(-Math.sin(yaw) * 2.0, 0.0, Math.cos(yaw) * 2.0);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server) || !(user instanceof Player player)) return;
        int ticks = RUB_TICKS - remaining;
        if (ticks <= PARTICLE_START) return;
        double progress = (double)(ticks - PARTICLE_START) / (RUB_TICKS - PARTICLE_START);
        Vec3 at = summonPoint(player).add(0.0, player.getEyeHeight() * (1.0 - progress), 0.0);
        server.sendParticles(ParticleTypes.ENCHANTED_HIT, at.x, at.y, at.z, (int)(progress * 8.0), 0.3 * progress, 0.2, 0.3 * progress, 0.02);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!(level instanceof ServerLevel server) || !(user instanceof Player player)) return stack;
        Vec3 at = summonPoint(player);
        BlockPos below = BlockPos.containing(at).below();
        boolean sand = server.getBlockState(below).is(BlockTags.SAND) || server.getBlockState(below.above()).is(BlockTags.SAND);
        GirlEntity allie = Main.GIRLS.get(GirlType.ALLIE).get().create(server, EntitySpawnReason.MOB_SUMMONED);
        if (allie == null) return stack;
        float yaw = player.getYHeadRot() + 180.0F;
        allie.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        allie.setYHeadRot(yaw);
        int usesAfter = uses(stack) + (sand ? 0 : 1);
        if (!sand) stack.set(ModComponents.LAMP_USES.get(), usesAfter);
        server.addFreshEntity(allie);
        allie.beginSummon(player, usesAfter == 1, usesAfter, sand);
        server.sendParticles(ParticleTypes.ENCHANTED_HIT, at.x, at.y + 1.0, at.z, 150, 0.75, 1.0, 0.75, 0.1);
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display,
            java.util.function.Consumer<Component> builder, net.minecraft.world.item.TooltipFlag flag) {
        int left = MAX_USES - uses(stack);
        builder.accept(Component.translatable(left <= 0 ? "item.sexmod.allies_lamp.wishes.none" : left == 1 ? "item.sexmod.allies_lamp.wishes.one" : "item.sexmod.allies_lamp.wishes.many", left)
                .withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return uses(stack) < MAX_USES;
    }
}
