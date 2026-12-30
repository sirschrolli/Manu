package io.github.sirschrolli.kingdomsatwar.client.mind;

import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import net.minecraft.client.Camera;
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
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Ein Zeichen über dem Kopf eines Monsters (seit 2.0): Es springt auf, wippt einmal nach, folgt dem Kopf und verblasst. Zu wem es gehört, steht in der
 * „Geschwindigkeit“, mit der es kommt (die Nummer des Wesens).
 */
public class SignParticle extends SingleQuadParticle {
    private static final int LIFE = 30;
    private static final float SIZE = 0.27f;

    private final @Nullable Entity owner;

    SignParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, @Nullable Entity owner) {
        super(level, x, y, z, sprites.first());
        this.owner = owner;
        this.lifetime = LIFE;
        this.gravity = 0.0f;
        this.hasPhysics = false;
        this.xd = 0.0;
        this.yd = 0.0;
        this.zd = 0.0;
        this.quadSize = SIZE;
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime || this.owner != null && this.owner.isRemoved()) {
            this.remove();
            return;
        }
        if (this.owner != null) {
            this.setPos(this.owner.getX(), this.owner.getY() + this.owner.getBbHeight() + 0.45, this.owner.getZ());
        }
        this.alpha = Mth.clamp((this.lifetime - this.age) / 7.0f, 0.0f, 1.0f);
    }

    /** Aufspringen: in vier Ticks über die volle Größe hinaus und zurück. */
    @Override
    public float getQuadSize(float partial) {
        float t = this.age + partial;
        float size = t < 4.0f ? Mth.sin(t / 4.0f * Mth.HALF_PI) * 1.3f : t < 8.0f ? Mth.lerp((t - 4.0f) / 4.0f, 1.3f, 1.0f) : 1.0f;
        return this.quadSize * size;
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partial) {
        if (ModClientConfig.MONSTER_SIGNS.get()) {
            super.extract(state, camera, partial);
        }
    }

    @Override
    public int getLightCoords(float partial) {
        return LightCoordsUtil.FULL_BRIGHT;
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    /** Erzeuger für eines der Zeichen. */
    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
            return new SignParticle(level, x, y, z, this.sprites, xd >= 1.0 ? level.getEntity((int) Math.round(xd)) : null);
        }
    }
}
