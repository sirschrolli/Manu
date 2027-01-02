package io.github.sirschrolli.kingdomsatwar.client.arms;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** Ein „Z“, das über einem Schlafenden aufsteigt (seit 2.0): Es wächst, pendelt sacht und verblasst. */
public class SleepParticle extends SingleQuadParticle {
    private static final int LIFE = 44;
    private final double fromX;
    private final double fromZ;
    private final float phase;

    SleepParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, RandomSource random) {
        super(level, x, y, z, sprites.first());
        this.fromX = x;
        this.fromZ = z;
        this.phase = random.nextFloat() * Mth.TWO_PI;
        this.lifetime = LIFE;
        this.gravity = 0.0f;
        this.hasPhysics = false;
        this.xd = 0.0;
        this.yd = 0.0;
        this.zd = 0.0;
        this.quadSize = 0.17f;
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
        float swing = Mth.sin(this.phase + this.age * 0.16f) * 0.005f * this.age;
        this.setPos(this.fromX + swing, this.y + 0.022, this.fromZ + swing * 0.4);
        this.alpha = Mth.clamp((this.lifetime - this.age) / 14.0f, 0.0f, 1.0f);
    }

    @Override
    public float getQuadSize(float partial) {
        return this.quadSize * Math.min(1.0f, 0.35f + (this.age + partial) / 22.0f);
    }

    @Override
    public int getLightCoords(float partial) {
        return LightCoordsUtil.FULL_BRIGHT;
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
            return new SleepParticle(level, x, y, z, this.sprites, random);
        }
    }
}
