package io.github.sirschrolli.kingdomsatwar.client.sandstorm;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;

/**
 * Der Sandsturm (seit 3.3.8) im Bild: Körner, die mit dem Wind vorbeischießen, und blasse Schwaden aus Staub, die langsamer
 * vorbeiziehen und dabei wachsen. Beide in der Farbe des Sands ringsum – auf den Tafelbergen rötlich –, mit dem Licht der Stelle
 * (nachts dunkel).
 */
public class SandParticle extends SingleQuadParticle {
    private final boolean cloud;
    private final float spin;
    private final float peak;
    private final float grow;

    protected SandParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, boolean cloud) {
        super(level, x, y, z, 0, 0, 0, sprites.get(level.getRandom()));
        this.cloud = cloud;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.hasPhysics = false;
        this.friction = cloud ? 0.995f : 0.99f;
        this.gravity = cloud ? 0.0f : 0.004f;
        this.lifetime = cloud ? 50 + this.random.nextInt(40) : 18 + this.random.nextInt(18);
        this.quadSize = cloud ? 1.0f + this.random.nextFloat() * 1.2f : 0.034f + this.random.nextFloat() * 0.03f;
        this.grow = cloud ? 1.6f + this.random.nextFloat() * 0.6f : 1.0f;
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.spin = (this.random.nextFloat() - 0.5f) * (cloud ? 0.02f : 0.3f);
        this.peak = cloud ? 0.35f + this.random.nextFloat() * 0.25f : 0.9f + this.random.nextFloat() * 0.1f;
        // die Körner hell (so sieht man sie gegen den Dunst vorbeischießen), die Schwaden mal heller, mal dunkler – so wogt der Sand
        boolean red = level.getBiome(BlockPos.containing(x, y, z)).is(BiomeTags.IS_BADLANDS);
        if (cloud) {
            float shade = this.random.nextBoolean() ? 1.14f + this.random.nextFloat() * 0.12f : 0.62f + this.random.nextFloat() * 0.12f;
            this.rCol = Math.min(1.0f, (red ? 0.82f : 0.88f) * shade);
            this.gCol = Math.min(1.0f, (red ? 0.50f : 0.70f) * shade);
            this.bCol = Math.min(1.0f, (red ? 0.31f : 0.47f) * shade);
        } else {
            float shade = 0.92f + this.random.nextFloat() * 0.08f;
            this.rCol = shade;
            this.gCol = (red ? 0.74f : 0.88f) * shade;
            this.bCol = (red ? 0.55f : 0.66f) * shade;
        }
        this.alpha = 0.0f;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.removed) {
            this.oRoll = this.roll;
            this.roll += this.spin;
            // die Körner tanzen im Wind ein wenig auf und ab
            if (!this.cloud) {
                this.yd += (this.random.nextFloat() - 0.5f) * 0.012f;
            }
            float t = (float) this.age / this.lifetime;
            this.alpha = this.peak * Math.min(1.0f, t / 0.15f) * Math.min(1.0f, (1.0f - t) / 0.3f);
        }
    }

    @Override
    public float getQuadSize(float partial) {
        if (!this.cloud) {
            return this.quadSize;
        }
        float t = Mth.clamp((this.age + partial) / this.lifetime, 0.0f, 1.0f);
        return this.quadSize * (1.0f + (this.grow - 1.0f) * t);
    }

    /** Ein Schwaden dicht vor der Kamera wird blasser (sonst verdeckte ein einziger das halbe Bild). */
    @Override
    protected void extractRotatedQuad(QuadParticleRenderState state, Quaternionf rotation, float x, float y, float z, float partial) {
        if (!this.cloud) {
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

    /** Erzeuger: Körner ({@code cloud = false}) oder Schwaden. */
    public record Provider(SpriteSet sprites, boolean cloud) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd,
                double zd, RandomSource random) {
            return new SandParticle(level, x, y, z, xd, yd, zd, this.sprites, this.cloud);
        }
    }
}
