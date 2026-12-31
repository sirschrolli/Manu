package io.github.sirschrolli.kingdomsatwar.client.siege;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;

/**
 * Ein Ballen einer Explosion (seit 2.0, Teil 10): Feuer, Pulverrauch, Ruß, Steinstaub, der grelle Blitz und glühende Funken. Jede Art hat mehrere gerechnete Fassungen
 * ({@code tools/explosion_partikel.py}); ein Ballen quillt auf, wird langsamer, treibt mit dem Wind und zerfällt in Fetzen.
 */
public class BlastParticle extends SingleQuadParticle {
    /** Wie viele Fassungen es gibt und wie sich die Art verhält. */
    public enum Kind {
        FIRE(4, 14, 24, 0.8f, 2.0f, 0.84f, -0.020f, false),
        POWDER(5, 46, 90, 0.5f, 1.8f, 0.86f, -0.0035f, true),
        SOOT(4, 50, 100, 0.8f, 2.6f, 0.90f, -0.0060f, true),
        DUST(5, 40, 80, 0.6f, 2.2f, 0.87f, 0.0015f, true),
        FLASH(3, 3, 4, 2.4f, 3.4f, 1.0f, 0.0f, false),
        EMBER(3, 10, 24, 0.055f, 0.025f, 0.975f, 0.55f, true);

        final int variants;
        final int minLife;
        final int maxLife;
        final float start;
        final float end;
        final float friction;
        final float gravity;
        final boolean solid;

        Kind(int variants, int minLife, int maxLife, float start, float end, float friction, float gravity, boolean solid) {
            this.variants = variants;
            this.minLife = minLife;
            this.maxLife = maxLife;
            this.start = start;
            this.end = end;
            this.friction = friction;
            this.gravity = gravity;
            this.solid = solid;
        }
    }

    /** So viele Bilder hat eine Fassung (Feuer 10, Rauch 8, Blitz und Glut 4). */
    private static int frames(Kind kind) {
        return switch (kind) {
            case FIRE -> 10;
            case FLASH, EMBER -> 4;
            default -> 8;
        };
    }

    private final SpriteSet sprites;
    private final Kind kind;
    private final int variant;
    private final float spin;
    private float start;
    private float end;
    private int wait;
    /** Ein großes Trümmerstück: Es zieht eine Rauchfahne hinter sich her. */
    private boolean trail;

    protected BlastParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, Kind kind) {
        super(level, x, y, z, 0, 0, 0, sprites.first());
        this.sprites = sprites;
        this.kind = kind;
        this.variant = this.random.nextInt(kind.variants);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.friction = kind.friction;
        this.gravity = kind.gravity;
        this.hasPhysics = kind.solid;
        this.lifetime = kind.minLife + this.random.nextInt(kind.maxLife - kind.minLife + 1);
        float size = 0.8f + this.random.nextFloat() * 0.45f;
        this.start = kind.start * size;
        this.end = kind.end * size;
        this.quadSize = this.start;
        // beleuchtet ist er von oben links: Er darf sich nur ein wenig neigen
        this.roll = kind == Kind.EMBER || kind == Kind.FLASH ? this.random.nextFloat() * Mth.TWO_PI : (this.random.nextFloat() - 0.5f) * 0.9f;
        this.oRoll = this.roll;
        this.spin = (this.random.nextFloat() - 0.5f) * (kind == Kind.EMBER ? 0.3f : 0.018f);
        float shade = kind == Kind.POWDER || kind == Kind.DUST || kind == Kind.SOOT ? 0.88f + this.random.nextFloat() * 0.12f : 1.0f;
        this.setColor(shade, shade, shade);
        this.picture();
    }

    /** Größe am Anfang und am Ende (Blöcke) und wie lange er zu sehen ist. */
    public BlastParticle shape(float start, float end, int life) {
        float size = 0.8f + this.random.nextFloat() * 0.45f;
        this.start = start * size;
        this.end = end * size;
        this.quadSize = this.start;
        this.lifetime = Math.max(2, Math.round(life * (0.75f + this.random.nextFloat() * 0.5f)));
        return this;
    }

    /** Er beginnt erst so viele Ticks später. */
    public BlastParticle after(int ticks) {
        this.wait = ticks;
        return this;
    }

    public BlastParticle drag(float friction, float gravity) {
        this.friction = friction;
        this.gravity = gravity;
        return this;
    }

    public BlastParticle trailing() {
        this.trail = true;
        return this;
    }

    /** Färbt ihn: Staub von dunklem Schiefer ist dunkler als der von Sandstein. */
    public BlastParticle dye(float r, float g, float b) {
        this.setColor(Mth.clamp(this.rCol * r, 0.0f, 1.0f), Mth.clamp(this.gCol * g, 0.0f, 1.0f), Mth.clamp(this.bCol * b, 0.0f, 1.0f));
        return this;
    }

    private void picture() {
        int frames = frames(this.kind);
        int frame = Mth.clamp((int) ((float) this.age / Math.max(1, this.lifetime) * frames), 0, frames - 1);
        this.setSprite(this.sprites.get(this.variant * frames + frame, this.kind.variants * frames - 1));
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
        if (this.kind == Kind.POWDER || this.kind == Kind.SOOT || this.kind == Kind.DUST) {
            // der Wind dreht langsam
            double w = this.level.getGameTime() * 0.0004;
            double k = 0.0035 * (this.kind == Kind.DUST ? 0.5 : 1.0);
            this.xd += Math.cos(w) * k;
            this.zd += Math.sin(w * 1.3 + 0.8) * k;
        }
        if (this.trail && this.age % 2 == 0 && this.age < this.lifetime * 0.8) {
            BlastParticle puff = BlastFx.add(BlastFx.SOOT, this.x, this.y, this.z, this.xd * 0.12, this.yd * 0.12, this.zd * 0.12);
            if (puff != null) {
                puff.shape(0.13f, 0.34f, 16);
            }
        }
        if (this.kind == Kind.EMBER && this.onGround) {
            this.xd *= 0.6;
            this.zd *= 0.6;
        }
    }

    @Override
    public float getQuadSize(float partial) {
        float t = Mth.clamp((this.age + partial) / this.lifetime, 0.0f, 1.0f);
        float open = 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
        return (this.start + (this.end - this.start) * open) * this.near;
    }

    /** Dicht vor den Augen wird ein Ballen kleiner (sonst verdeckte ein einziger das halbe Bild). */
    private float near = 1.0f;

    @Override
    protected void extractRotatedQuad(QuadParticleRenderState state, Quaternionf rotation, float x, float y, float z, float partial) {
        if (this.wait > 0) {
            return;
        }
        float distance = Mth.sqrt(x * x + y * y + z * z);
        this.near = 1.0f;
        float size = this.getQuadSize(partial);
        this.near = Math.min(1.0f, distance * 0.34f / Math.max(size, 1.0e-3f));
        super.extractRotatedQuad(state, rotation, x, y, z, partial);
        this.near = 1.0f;
    }

    @Override
    public int getLightCoords(float partial) {
        if (this.kind == Kind.FLASH || this.kind == Kind.EMBER) {
            return LightCoordsUtil.FULL_BRIGHT;
        }
        int here = super.getLightCoords(partial);
        if (this.kind != Kind.FIRE) {
            return here;
        }
        // das Feuer leuchtet, der Rauch, zu dem es wird, nicht mehr
        float t = (float) this.age / this.lifetime;
        int glow = Math.round(15.0f * Mth.clamp(1.25f - t * 1.35f, 0.0f, 1.0f));
        return LightCoordsUtil.pack(Math.max(here >> 4 & 15, glow), Math.max(here >> 20 & 15, glow));
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.OPAQUE;
    }

    /** Erzeuger für eine Art. */
    public record Provider(SpriteSet sprites, Kind kind) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
            return new BlastParticle(level, x, y, z, xd, yd, zd, this.sprites, this.kind);
        }
    }
}
