package io.github.sirschrolli.kingdomsatwar.client.sea;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;

/**
 * Meeresschnee (seit 2.0): In der Tiefe des Urmeers rieselt es unaufhörlich aus der Höhe herab, was oben gelebt hat. Die Flocken sinken langsam, wiegen sich in der
 * Strömung und sind so blass, dass man sie gerade noch sieht – auch dort, wohin kein Licht reicht (Bilder: {@code tools/tiefsee_flocken.py}).
 */
public class MarineSnow extends SingleQuadParticle {
    private final float spin;
    private final float peak;
    private final float sway;

    protected MarineSnow(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z, 0, 0, 0, sprites.get(level.getRandom()));
        this.hasPhysics = false;
        this.friction = 0.98f;
        this.gravity = 0.0f;
        this.lifetime = 160 + this.random.nextInt(140);
        this.quadSize = 0.022f + this.random.nextFloat() * this.random.nextFloat() * 0.062f;
        this.xd = (this.random.nextFloat() - 0.5f) * 0.012f;
        this.yd = -0.008f - this.random.nextFloat() * 0.014f;
        this.zd = (this.random.nextFloat() - 0.5f) * 0.012f;
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.spin = (this.random.nextFloat() - 0.5f) * 0.03f;
        this.peak = 0.35f + this.random.nextFloat() * 0.45f;
        this.sway = this.random.nextFloat() * Mth.TWO_PI;
        this.alpha = 0.0f;
    }

    @Override
    public void tick() {
        double sink = this.yd;
        super.tick();
        if (this.removed) {
            return;
        }
        this.yd = sink;
        this.xd += Mth.sin(this.sway + this.age * 0.035f) * 0.00035;
        this.zd += Mth.cos(this.sway * 1.7f + this.age * 0.029f) * 0.00035;
        this.oRoll = this.roll;
        this.roll += this.spin;
        float t = (float) this.age / this.lifetime;
        this.alpha = this.peak * Math.min(1.0f, t / 0.16f) * Math.min(1.0f, (1.0f - t) / 0.25f);
        if (this.age % 8 == 0 && !this.level.getFluidState(BlockPos.containing(this.x, this.y, this.z)).is(FluidTags.WATER)) {
            this.remove();
        }
    }

    /** Eine Flocke dicht vor dem Auge verblasst (sonst verdeckte eine einzige das halbe Bild). */
    @Override
    protected void extractRotatedQuad(QuadParticleRenderState state, Quaternionf rotation, float x, float y, float z, float partial) {
        float near = Mth.clamp((Mth.sqrt(x * x + y * y + z * z) - 1.4f) / 2.2f, 0.0f, 1.0f);
        if (near <= 0.0f) {
            return;
        }
        float alpha = this.alpha;
        this.alpha = alpha * near;
        super.extractRotatedQuad(state, rotation, x, y, z, partial);
        this.alpha = alpha;
    }

    /** Ein wenig heller als das Wasser ringsum (sonst wären sie im Dunkeln schwarze Punkte). */
    @Override
    public int getLightCoords(float partial) {
        int light = super.getLightCoords(partial);
        int block = light & 0xFFFF;
        return light & 0xFFFF0000 | Math.max(block, 7 << 4);
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
            return new MarineSnow(level, x, y, z, this.sprites);
        }
    }
}
