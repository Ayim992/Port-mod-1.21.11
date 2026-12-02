package com.trolmastercard.sexmod.client;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One droplet of a cum trail. It moves like the original's trail segment: its momentum is scaled by 0.95 every tick and pulled
 * down by 0.4905, a twentieth of the momentum is its step, and when it hits a block it stays there. It lives until its scene says
 * {@code clearcum} (or half a minute is up). The spawner sets the momentum (the particle's velocity) and the owner.
 */
public class CumParticle extends SingleQuadParticle {
    private static final int LIFETIME = 600;
    /** The droplets that are out, by the character they belong to, so a scene can wipe its own. */
    private static final List<CumParticle> ACTIVE = new ArrayList<>();
    /** Set just before a droplet is spawned: whose it is. */
    static @Nullable UUID spawningFor;

    private Vec3 momentum;
    private final @Nullable UUID owner;
    private boolean parked;

    CumParticle(ClientLevel level, double x, double y, double z, double mx, double my, double mz, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        this.momentum = new Vec3(mx, my, mz);
        this.owner = spawningFor;
        this.quadSize = 0.045F;
        this.lifetime = LIFETIME;
        this.hasPhysics = true;
        this.gravity = 0.0F;
        this.xd = 0.0;
        this.yd = 0.0;
        this.zd = 0.0;
        ACTIVE.add(this);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }
        if (this.parked) return;
        this.momentum = new Vec3(this.momentum.x * 0.95, (this.momentum.y - 0.4905) * 0.95, this.momentum.z * 0.95);
        Vec3 step = this.momentum.scale(0.05);
        this.move(step.x, step.y, step.z);
        // A block in the way shortens the step: the droplet stays where it hit.
        if (Math.abs(this.x - this.xo - step.x) > 1.0E-6 || Math.abs(this.y - this.yo - step.y) > 1.0E-6 || Math.abs(this.z - this.zo - step.z) > 1.0E-6) {
            this.parked = true;
            this.momentum = Vec3.ZERO;
        }
    }

    @Override
    public void remove() {
        super.remove();
        ACTIVE.remove(this);
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    /** Takes away every droplet that belongs to this character. */
    public static void clear(UUID owner) {
        for (CumParticle droplet : new ArrayList<>(ACTIVE)) {
            if (owner.equals(droplet.owner)) droplet.remove();
        }
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double mx, double my, double mz, RandomSource random) {
            return new CumParticle(level, x, y, z, mx, my, mz, this.sprites);
        }
    }
}
