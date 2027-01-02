package io.github.sirschrolli.kingdomsatwar.client.boss;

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
 * Große, animierte Odem-Partikel der Drachen-Bosse. Sie wachsen beim Fliegen, werden langsamer, wechseln ihr Bild
 * (z. B. von heller Flamme zu dunklem Rauch) und blenden aus. Leuchtende Arten (Feuer, Funken) sind immer hell.
 */
public class BossParticle extends SingleQuadParticle {
    /** Verhalten einer Partikelart ({@code upright}: das Bild steht immer aufrecht, etwa eine Flamme). */
    public record Style(int minLife, int maxLife, float startSize, float endSize, float friction, float gravity, boolean emissive,
            boolean translucent, float spin, boolean upright) {
        public Style(int minLife, int maxLife, float startSize, float endSize, float friction, float gravity, boolean emissive,
                boolean translucent, float spin) {
            this(minLife, maxLife, startSize, endSize, friction, gravity, emissive, translucent, spin, false);
        }
    }

    public static final Style FLAME = new Style(16, 26, 0.55f, 2.4f, 0.9f, -0.012f, true, false, 0.12f);
    /** Dieselbe Flamme, klein: hinter einem Feuerbolzen und wo er einschlägt. */
    public static final Style BOLT = new Style(8, 15, 0.16f, 0.52f, 0.88f, -0.006f, true, false, 0.1f);
    public static final Style FROST = new Style(20, 32, 0.45f, 1.9f, 0.9f, 0.004f, false, true, 0.05f);
    public static final Style SPARK = new Style(5, 10, 0.35f, 0.7f, 0.86f, 0.0f, true, false, 0.4f);
    public static final Style SPORE = new Style(30, 50, 0.35f, 1.6f, 0.92f, -0.004f, false, true, 0.03f);
    public static final Style DUST = new Style(20, 32, 0.5f, 2.2f, 0.88f, 0.012f, false, true, 0.05f);
    public static final Style WATER = new Style(12, 20, 0.45f, 1.6f, 0.9f, 0.035f, false, true, 0.08f);
    public static final Style SHADOW = new Style(22, 36, 0.55f, 2.6f, 0.9f, -0.006f, false, true, 0.06f);
    /** Schlotrauch: dunkle Ballen, die langsam aufsteigen und sich ausbreiten. */
    public static final Style VENT_SMOKE = new Style(40, 70, 0.4f, 1.9f, 0.95f, -0.0025f, false, true, 0.03f);
    /** Meeresleuchten: winzige, leuchtende Punkte, die kaum treiben und verlöschen. */
    public static final Style SEA_GLOW = new Style(16, 34, 0.09f, 0.05f, 0.86f, -0.0015f, true, true, 0.0f);
    /** Feenfunkeln: winzige Sterne, die funkeln, langsam aufsteigen und verlöschen. */
    public static final Style FAE_SPARK = new Style(20, 40, 0.11f, 0.05f, 0.9f, -0.0025f, true, true, 0.08f);
    /** Göttlicher Funke: ein goldener, vierzackiger Stern, der aufleuchtet, sich dreht, langsam steigt und verlischt. */
    public static final Style DIVINE_SPARK = new Style(16, 34, 0.2f, 0.06f, 0.9f, -0.002f, true, true, 0.12f);
    /** Goldene Feder: trudelt langsam zu Boden. */
    public static final Style DIVINE_FEATHER = new Style(50, 80, 0.22f, 0.2f, 0.94f, 0.0035f, false, true, 0.25f);
    /** Totenfeuer (seit 3.5.0, der Nekromant): eine kleine grüne Flamme, die aufrecht flackert, steigt und verlischt. */
    public static final Style NECRO_FLAME = new Style(12, 22, 0.2f, 0.1f, 0.9f, -0.004f, true, true, 0.0f, true);

    /** So viele Bilder hat eine Fassung, wenn es mehrere gibt. */
    private static final int FRAMES = 8;

    private final SpriteSet sprites;
    private final Style style;
    private final float spinSpeed;
    /** Wie viele Fassungen es gibt, und welche dieses Teilchen zeigt. */
    private final int variants;
    private final int variant;

    protected BossParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites,
            Style style, int variants) {
        super(level, x, y, z, 0, 0, 0, sprites.first());
        this.sprites = sprites;
        this.style = style;
        this.variants = variants;
        this.variant = variants > 1 ? this.random.nextInt(variants) : 0;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.friction = style.friction();
        this.gravity = style.gravity();
        this.hasPhysics = false;
        this.lifetime = style.minLife() + this.random.nextInt(Math.max(1, style.maxLife() - style.minLife() + 1));
        this.quadSize = style.startSize() * (0.8f + this.random.nextFloat() * 0.4f);
        this.roll = style.upright() ? 0.0f : this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.spinSpeed = style.upright() ? 0.0f : (this.random.nextFloat() - 0.5f) * style.spin();
        this.show();
    }

    /** Das Bild, das zu seinem Alter gehört. */
    private void show() {
        if (this.variants <= 1) {
            this.setSpriteFromAge(this.sprites);
        } else {
            int frame = Math.min(FRAMES - 1, this.age * FRAMES / Math.max(1, this.lifetime));
            this.setSprite(this.sprites.get(this.variant * FRAMES + frame, this.variants * FRAMES - 1));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.removed) {
            this.show();
            this.oRoll = this.roll;
            this.roll += this.spinSpeed;
            float t = (float) this.age / this.lifetime;
            if (this.style.translucent()) {
                this.alpha = t < 0.15f ? t / 0.15f * 0.85f : 0.85f * (1.0f - Math.max(0.0f, (t - 0.55f) / 0.45f));
            }
        }
    }

    @Override
    public float getQuadSize(float partial) {
        return this.grownSize(partial) * this.nearScale;
    }

    private float grownSize(float partial) {
        float t = Mth.clamp((this.age + partial) / this.lifetime, 0.0f, 1.0f);
        float grow = 1.0f + (this.style.endSize() / this.style.startSize() - 1.0f) * (1.0f - (1.0f - t) * (1.0f - t));
        return this.quadSize * grow;
    }

    /** Verkleinerung dicht vor der Kamera (1 = keine), nur während des Zeichnens gesetzt. */
    private float nearScale = 1.0f;

    /**
     * Dicht vor der Kamera wird das Teilchen kleiner und (wenn es durchscheinend ist) blasser: Diese Teilchen sind groß –
     * ein einziges direkt vor den Augen verdeckte sonst das halbe Bild.
     */
    @Override
    protected void extractRotatedQuad(QuadParticleRenderState state, Quaternionf rotation, float x, float y, float z, float partial) {
        float distance = Mth.sqrt(x * x + y * y + z * z);
        float size = this.grownSize(partial);
        float alpha = this.alpha;
        // nah dran höchstens 0,15 × Abstand groß (gut ein Fünftel der Bildhöhe), ab fünf Blöcken schwindet die Grenze
        // rasch – die großen Odem-Wolken der Drachen bleiben aus der Ferne, wie sie sind
        float beyond = Math.max(0.0f, distance - 5.0f);
        this.nearScale = Math.min(1.0f, (distance * 0.15f + beyond * beyond * 0.5f) / Math.max(size, 1.0e-3f));
        if (this.style.translucent()) {
            this.alpha = alpha * Mth.clamp((distance - 1.0f) / 2.5f, 0.0f, 1.0f);
        }
        super.extractRotatedQuad(state, rotation, x, y, z, partial);
        this.alpha = alpha;
        this.nearScale = 1.0f;
    }

    @Override
    public int getLightCoords(float partial) {
        return this.style.emissive() ? LightCoordsUtil.FULL_BRIGHT : super.getLightCoords(partial);
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return this.style.translucent() ? SingleQuadParticle.Layer.TRANSLUCENT : SingleQuadParticle.Layer.OPAQUE;
    }

    /** Erzeuger für eine Partikelart. */
    public record Provider(SpriteSet sprites, Style style, int variants) implements ParticleProvider<SimpleParticleType> {
        public Provider(SpriteSet sprites, Style style) {
            this(sprites, style, 1);
        }

        @Override
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd,
                double zd, RandomSource random) {
            return new BossParticle(level, x, y, z, xd, yd, zd, this.sprites, this.style, this.variants);
        }
    }
}
