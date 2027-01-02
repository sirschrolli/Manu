package io.github.sirschrolli.kingdomsatwar.client.sea;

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
 * Wasser in der Luft und auf den Wellen (seit 2.0; die Bilder rechnet {@code tools/gischt_partikel.py}): Gischt, die zerreißt und zurückfällt, Nebel, den der Wind verweht, Tropfen, und
 * Schaum, der flach auf dem Wasser liegt und sich auflöst.
 */
public class SeaParticle extends SingleQuadParticle {
    public enum Kind {
        SPRAY(5, 8, 0.985f, 0.85f),
        MIST(5, 8, 0.90f, 0.010f),
        FOAM(5, 8, 0.96f, 0.0f),
        DROP(3, 4, 0.985f, 0.95f);

        final int variants;
        final int frames;
        final float friction;
        final float gravity;

        Kind(int variants, int frames, float friction, float gravity) {
            this.variants = variants;
            this.frames = frames;
            this.friction = friction;
            this.gravity = gravity;
        }
    }

    private static final float FLAT = -Mth.HALF_PI;

    private final SpriteSet sprites;
    private final Kind kind;
    private final int variant;
    private final float spin;
    private float start = 0.2f;
    private float end = 0.5f;
    private int wait;
    /** Fällt er wieder bis hierher, ist er eins mit dem Meer. */
    private double sea = -1.0e6;

    protected SeaParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, Kind kind) {
        super(level, x, y, z, 0, 0, 0, sprites.first());
        this.sprites = sprites;
        this.kind = kind;
        this.variant = this.random.nextInt(kind.variants);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.friction = kind.friction;
        this.gravity = kind.gravity;
        this.hasPhysics = false;
        this.lifetime = 20 + this.random.nextInt(12);
        // beleuchtet sind Gischt und Nebel von oben links: Sie dürfen sich nur wenig neigen; Schaum liegt, wie er will
        this.roll = kind == Kind.FOAM ? this.random.nextFloat() * Mth.TWO_PI : (this.random.nextFloat() - 0.5f) * (kind == Kind.MIST ? 0.8f : 1.3f);
        this.oRoll = this.roll;
        this.spin = kind == Kind.DROP ? 0.0f : (this.random.nextFloat() - 0.5f) * (kind == Kind.SPRAY ? 0.05f : 0.01f);
        float shade = 0.92f + this.random.nextFloat() * 0.08f;
        this.setColor(shade, shade, shade);
        this.picture();
    }

    /** Größe am Anfang und am Ende (Blöcke, halbe Breite) und wie lange er zu sehen ist. */
    public SeaParticle shape(double start, double end, double life) {
        float size = 0.8f + this.random.nextFloat() * 0.45f;
        this.start = (float) start * size;
        this.end = (float) end * size;
        this.quadSize = this.start;
        this.lifetime = Math.max(3, (int) Math.round(life * (0.8f + this.random.nextFloat() * 0.4f)));
        return this;
    }

    /** Er beginnt erst so viele Ticks später. */
    public SeaParticle after(int ticks) {
        this.wait = ticks;
        return this;
    }

    /** So hoch steht hier das Meer. */
    public SeaParticle over(double y) {
        this.sea = y;
        return this;
    }

    private void picture() {
        int frame = Mth.clamp((int) ((float) this.age / Math.max(1, this.lifetime) * this.kind.frames), 0, this.kind.frames - 1);
        this.setSprite(this.sprites.get(this.variant * this.kind.frames + frame, this.kind.variants * this.kind.frames - 1));
    }

    @Override
    public void tick() {
        if (this.wait > 0) {
            this.wait--;
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            return;
        }
        super.tick();
        if (this.removed) {
            return;
        }
        this.oRoll = this.roll;
        this.roll += this.spin;
        this.picture();
        if (this.kind == Kind.MIST) {
            double w = this.level.getGameTime() * 0.0004;
            this.xd += Math.cos(w) * 0.0030;
            this.zd += Math.sin(w * 1.3 + 0.8) * 0.0030;
        } else if (this.kind != Kind.FOAM && this.yd < 0.0 && this.y < this.sea) {
            this.remove();
        }
    }

    @Override
    public float getQuadSize(float partial) {
        float t = Mth.clamp((this.age + partial) / this.lifetime, 0.0f, 1.0f);
        float open = 1.0f - (1.0f - t) * (1.0f - t);
        return (this.start + (this.end - this.start) * open) * this.near;
    }

    /** Dicht vor den Augen wird er kleiner (sonst verdeckte ein einziger das halbe Bild). */
    private float near = 1.0f;

    @Override
    protected void extractRotatedQuad(QuadParticleRenderState state, Quaternionf rotation, float x, float y, float z, float partial) {
        if (this.wait > 0) {
            return;
        }
        if (this.kind == Kind.FOAM) {
            super.extractRotatedQuad(state, new Quaternionf().rotationX(FLAT).rotateZ(Mth.lerp(partial, this.oRoll, this.roll)), x, y, z, partial);
            return;
        }
        this.near = 1.0f;
        float size = this.getQuadSize(partial);
        this.near = Math.min(1.0f, Mth.sqrt(x * x + y * y + z * z) * 0.34f / Math.max(size, 1.0e-3f));
        super.extractRotatedQuad(state, rotation, x, y, z, partial);
        this.near = 1.0f;
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.OPAQUE;
    }

    /** Erzeuger für eine Art. */
    public record Provider(SpriteSet sprites, Kind kind) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
            return new SeaParticle(level, x, y, z, xd, yd, zd, this.sprites, this.kind);
        }
    }
}
