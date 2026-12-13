package io.github.sirschrolli.kingdomsatwar.client.snowstorm;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;

/**
 * Der Schneesturm (seit 3.4.3) im Bild: Flocken, die mit dem Wind vorbeischießen und dabei taumeln, und Wolken aus Schneestaub, die
 * langsamer vorbeiziehen und dabei wachsen – weiß mit einem Hauch Blau, mit dem Licht der Stelle (nachts dunkel).
 */
public class SnowParticle extends SingleQuadParticle {
    private final boolean drift;
    private final float spin;
    private final float peak;
    private final float grow;

    protected SnowParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, boolean drift) {
        super(level, x, y, z, 0, 0, 0, sprites.get(level.getRandom()));
        this.drift = drift;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.hasPhysics = false;
        this.friction = drift ? 0.995f : 0.99f;
        this.gravity = drift ? 0.0f : 0.006f;
        this.lifetime = drift ? 50 + this.random.nextInt(40) : 20 + this.random.nextInt(20);
        this.quadSize = drift ? 1.0f + this.random.nextFloat() * 1.3f : 0.045f + this.random.nextFloat() * 0.045f;
        this.grow = drift ? 1.6f + this.random.nextFloat() * 0.6f : 1.0f;
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.spin = (this.random.nextFloat() - 0.5f) * (drift ? 0.02f : 0.4f);
        this.peak = drift ? 0.32f + this.random.nextFloat() * 0.22f : 0.92f + this.random.nextFloat() * 0.08f;
        float shade = drift ? 0.9f + this.random.nextFloat() * 0.12f : 0.96f + this.random.nextFloat() * 0.04f;
        this.rCol = Math.min(1.0f, 0.93f * shade);
        this.gCol = Math.min(1.0f, 0.96f * shade);
        this.bCol = Math.min(1.0f, 1.0f * shade);
        this.alpha = 0.0f;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.removed) {
            this.oRoll = this.roll;
            this.roll += this.spin;
            // die Flocken taumeln im Wind auf und ab
            if (!this.drift) {
                this.yd += (this.random.nextFloat() - 0.5f) * 0.016f;
            }
            float t = (float) this.age / this.lifetime;
            this.alpha = this.peak * Math.min(1.0f, t / 0.15f) * Math.min(1.0f, (1.0f - t) / 0.3f);
        }
    }

    @Override
    public float getQuadSize(float partial) {
        if (!this.drift) {
            return this.quadSize;
        }
        float t = Mth.clamp((this.age + partial) / this.lifetime, 0.0f, 1.0f);
        return this.quadSize * (1.0f + (this.grow - 1.0f) * t);
    }

    /** Eine Wolke dicht vor der Kamera wird blasser (sonst verdeckte eine einzige das halbe Bild). */
    @Override
    protected void extractRotatedQuad(QuadParticleRenderState state, Quaternionf rotation, float x, float y, float z, float partial) {
        if (!this.drift) {
            super.extractRotatedQuad(state, rotation, x, y, z, partial);
            return;
        }
        float alpha = this.alpha;
        float distance = Mth.sqrt(x * x + y * y + z * z);
        this.alpha = alpha * Mth.clamp((distance - 1.5f) / 3.0f, 0.0f, 1.0f);
        super.extractRotatedQuad(state, rotation, x, y, z, partial);
        this.alpha = alpha;
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    /** Erzeuger: Flocken ({@code drift = false}) oder Wolken aus Schneestaub. */
    public record Provider(SpriteSet sprites, boolean drift) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd,
                double zd, RandomSource random) {
            return new SnowParticle(level, x, y, z, xd, yd, zd, this.sprites, this.drift);
        }
    }
}
