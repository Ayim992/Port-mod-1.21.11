package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.Config;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.Main;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import software.bernie.geckolib.constant.dataticket.DataTicket;

/**
 * The cum trails of Galath's scenes (the original's CummyEntity and DynamicTrailRenderer). A cue starts a stream: every tick six
 * droplets leave the spot (a bone of her model, as it was drawn last) with a momentum along a direction and some randomness, until
 * the stream's number of droplets is out. The droplets arc down and stay where they land until her scene says {@code clearcum}.
 * <ul>
 *   <li>{@code masterbateCumming}: 90 from the tip of the futa cock (only with /futa on)</li>
 *   <li>{@code creampie}: 100 from the creampie spot, thrown out behind her, then like {@code creampieGalath}</li>
 *   <li>{@code creampieGalath}: 130 from the tip of the futa cock (only with /futa on)</li>
 *   <li>{@code doubleSemen0} / {@code doubleSemen}: 10 from the semen emitter of the threesome</li>
 * </ul>
 */
public final class CumTrails {
    /** The id of the character a render pass is for, so her bones' positions can be kept. */
    public static final DataTicket<Integer> ENTITY = DataTicket.create("sexmod_cum_entity", Integer.class);
    /** The bones whose positions the trails need. */
    public static final List<String> BONES = List.of("futaCockTip", "futaCockTipDirHelp", "creampiePos", "semenEmitter", "semenDir", "cockParticles");

    private static final int PER_TICK = 6;
    private static final Map<Integer, Map<String, Vec3>> POSITIONS = new HashMap<>();
    private static final List<Stream> STREAMS = new ArrayList<>();

    private static final class Stream {
        final GirlEntity girl;
        final int total;
        final Supplier<@Nullable Vec3> source;
        final Supplier<@Nullable Vec3> direction;
        final float jitter;
        int spawned;

        Stream(GirlEntity girl, int total, Supplier<@Nullable Vec3> source, Supplier<@Nullable Vec3> direction, float jitter) {
            this.girl = girl;
            this.total = total;
            this.source = source;
            this.direction = direction;
            this.jitter = jitter;
        }
    }

    private CumTrails() {}

    /** The renderer reports where a bone of this character was drawn. */
    public static void bone(int entityId, String name, Vec3 world) {
        POSITIONS.computeIfAbsent(entityId, id -> new HashMap<>()).put(name, world);
    }

    private static @Nullable Vec3 position(GirlEntity girl, String name) {
        Map<String, Vec3> bones = POSITIONS.get(girl.getId());
        return bones == null ? null : bones.get(name);
    }

    /** From the tip of her futa cock, out along the line from the helper bone through the tip. */
    private static void futa(GirlEntity girl, int total) {
        if (!Config.FUTA.get()) return;
        STREAMS.add(new Stream(girl, total, () -> position(girl, "futaCockTip"), () -> along(girl, "futaCockTip", "futaCockTipDirHelp"), 0.3F));
    }

    private static @Nullable Vec3 along(GirlEntity girl, String tip, String helper) {
        Vec3 from = position(girl, tip);
        Vec3 to = position(girl, helper);
        return from == null || to == null || from.distanceToSqr(to) < 1.0E-8 ? null : from.subtract(to).normalize();
    }

    /** A cue of a character's animation: starts or wipes the trails it stands for. */
    public static void onCue(GirlEntity girl, String cue) {
        if (!girl.isGalath()) return;
        switch (cue) {
            case "masterbateCumming" -> futa(girl, 90);
            case "creampie" -> {
                STREAMS.add(new Stream(girl, 100, () -> position(girl, "creampiePos"), () -> Vec3.directionFromRotation(0.0F, girl.getYRot()).scale(0.6), 0.6F));
                futa(girl, 130);
            }
            case "creampieGalath" -> futa(girl, 130);
            case "doubleSemen0", "doubleSemen" -> STREAMS.add(new Stream(girl, 10, () -> position(girl, "semenEmitter"), () -> along(girl, "semenEmitter", "semenDir"), 0.3F));
            case "clearcum" -> clear(girl);
            default -> {}
        }
    }

    /** /futa was switched: ten wisps of dragon breath at the cock bone of every Galath in view (the original's feedback). */
    public static void puff() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        for (var entity : level.entitiesForRendering()) {
            if (!(entity instanceof GirlEntity galath) || !galath.isGalath() || !galath.isAlive()) continue;
            Vec3 at = position(galath, "cockParticles");
            if (at == null) continue;
            var random = galath.getRandom();
            for (int i = 0; i < 10; i++) {
                level.addParticle(net.minecraft.core.particles.PowerParticleOption.create(net.minecraft.core.particles.ParticleTypes.DRAGON_BREATH, 1.0F), at.x, at.y, at.z,
                        random.nextFloat() * 0.025 * (random.nextBoolean() ? 1 : -1), random.nextFloat() * 0.025 * (random.nextBoolean() ? 1 : -1), random.nextFloat() * 0.025 * (random.nextBoolean() ? 1 : -1));
            }
        }
    }

    /** Ends her streams and takes away her droplets. */
    public static void clear(GirlEntity girl) {
        STREAMS.removeIf(stream -> stream.girl == girl);
        CumParticle.clear(girl.getUUID());
    }

    public static void reset() {
        STREAMS.clear();
        POSITIONS.clear();
    }

    /** Every client tick: each stream lets out its next droplets. */
    public static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            reset();
            return;
        }
        for (var iterator = STREAMS.iterator(); iterator.hasNext(); ) {
            Stream stream = iterator.next();
            if (!stream.girl.isAlive() || stream.girl.level() != level) {
                iterator.remove();
                continue;
            }
            for (int i = 0; i < PER_TICK && stream.spawned < stream.total; i++) {
                Vec3 source = stream.source.get();
                Vec3 direction = stream.direction.get();
                if (source == null || direction == null) break;
                var random = stream.girl.getRandom();
                CumParticle.spawningFor = stream.girl.getUUID();
                level.addParticle(Main.CUM_PARTICLE.get(), source.x, source.y, source.z,
                        direction.x + (random.nextFloat() * 2.0F - 1.0F) * stream.jitter,
                        direction.y + (random.nextFloat() * 2.0F - 1.0F) * stream.jitter,
                        direction.z + (random.nextFloat() * 2.0F - 1.0F) * stream.jitter);
                CumParticle.spawningFor = null;
                stream.spawned++;
            }
            if (stream.spawned >= stream.total) iterator.remove();
        }
        if (level.getGameTime() % 600 == 0) POSITIONS.keySet().removeIf(id -> level.getEntity(id) == null);
    }
}
