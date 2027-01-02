package io.github.sirschrolli.kingdomsatwar.client.dragon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.DragonRenderer;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.joml.Vector3f;

/**
 * Der Odem der Drachen auf dem Bildschirm (seit 2.0): ein dichter Strahl aus großen Flammen, Frost, Funken, Sporen, Staub oder Wasser. Er kommt wirklich aus dem Maul – auch
 * im Flug und in der Kurve –, geht dorthin, wohin der Drache zielt, und breitet sich aus, wo er auf Boden oder Wand trifft. Wen er trifft, entscheidet der Server
 * ({@code DragonBreath}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class DragonBreathFx {
    /** Wie ein Strahl aus diesem Stoff fliegt: Tempo je Block Reichweite, Größe der Wolken, wie viele je Tick, wie breit er streut. */
    private record Stream(ParticleOptions main, float speed, float size, int count, float spread, int tint) {
        Stream(ParticleOptions main, float speed, float size, int count, float spread) {
            this(main, speed, size, count, spread, -1);
        }
    }

    private DragonBreathFx() {}

    private static Stream stream(DragonBreed breed) {
        return switch (breed) {
            case CRYSTAL -> new Stream(ModParticles.BOSS_FROST.get(), 0.125f, 0.52f, 7, 0.075f, 0xD79BFF);
            case BONE -> new Stream(ModParticles.BOSS_SHADOW.get(), 0.112f, 0.55f, 7, 0.085f, 0x6BFFD8);
            case PYGMY, TWIN -> stream(DragonBreed.FIRE);
            case FIRE -> new Stream(ModParticles.BOSS_FLAME.get(), 0.118f, 0.62f, 8, 0.085f);
            case ICE -> new Stream(ModParticles.BOSS_FROST.get(), 0.112f, 0.62f, 7, 0.085f);
            case LIGHTNING -> new Stream(ModParticles.BOSS_SPARK.get(), 0.205f, 1.10f, 9, 0.060f);
            case NATURE -> new Stream(ModParticles.BOSS_SPORE.get(), 0.092f, 0.70f, 6, 0.100f);
            case EARTH -> new Stream(ModParticles.BOSS_DUST.get(), 0.130f, 0.62f, 7, 0.095f);
            case WATER -> new Stream(ModParticles.BOSS_WATER.get(), 0.128f, 0.62f, 9, 0.055f);
        };
    }

    /** Kleines, das mitfliegt. */
    private static ParticleOptions crumbs(DragonBreed breed) {
        return switch (breed) {
            case CRYSTAL -> ParticleTypes.END_ROD;
            case BONE -> ParticleTypes.SOUL_FIRE_FLAME;
            case PYGMY, TWIN -> ParticleTypes.FLAME;
            case FIRE -> ParticleTypes.FLAME;
            case ICE -> ParticleTypes.SNOWFLAKE;
            case LIGHTNING -> ParticleTypes.ELECTRIC_SPARK;
            case NATURE -> ParticleTypes.HAPPY_VILLAGER;
            case EARTH -> new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState());
            case WATER -> ParticleTypes.SPLASH;
        };
    }

    /** Wo sein Maul gerade ist (in der Welt); wird er nicht gezeichnet, dort, wo es im Spiel gedacht ist. {@code head}: „kopf“ oder „kopf_b“ (der zweite). */
    public static Vec3 mouth(DragonEntity dragon, String head) {
        if (Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(dragon) instanceof DragonRenderer renderer) {
            DragonPoser poser = renderer.poser(dragon);
            if (poser.shape.measures.length > 17 && poser.awake(dragon.tickCount)) {
                Vector3f at = poser.point(head, 0.0f, -poser.shape.measures[16], -poser.shape.measures[17], new Vector3f());
                at.mul(dragon.getScale()).rotateY(-dragon.yBodyRot * Mth.DEG_TO_RAD);
                return dragon.position().add(at.x, at.y, at.z);
            }
        }
        return dragon.headPosition();
    }

    @SubscribeEvent
    static void tick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof DragonEntity dragon && dragon.level().isClientSide() && dragon.breathes()) {
            Vec3 dir = new Vec3(dragon.breathAim());
            if (dragon.getBreed() == DragonBreed.TWIN) {
                blow(dragon, mouth(dragon, "kopf"), dir, DragonBreed.FIRE, 0.7f);
                blow(dragon, mouth(dragon, "kopf_b"), dir, DragonBreed.ICE, 0.7f);
            } else {
                blow(dragon, mouth(dragon, "kopf"), dir, dragon.getBreed(), 1.0f);
            }
        }
    }

    private static void tinted(Particle particle, Stream s, float scale) {
        particle.scale(scale);
        if (s.tint != -1 && particle instanceof net.minecraft.client.particle.SingleQuadParticle quad) {
            quad.setColor((s.tint >> 16 & 255) / 255.0f, (s.tint >> 8 & 255) / 255.0f, (s.tint & 255) / 255.0f);
        }
    }

    private static void blow(DragonEntity dragon, Vec3 mouth, Vec3 dir, DragonBreed type, float share) {
        if (dir.lengthSqr() < 0.01) {
            return;
        }
        RandomSource random = dragon.getRandom();
        Stream s = stream(type);
        float body = dragon.getScale();
        double range = dragon.getStage().breathRange();
        BlockHitResult hit = dragon.level().clip(new ClipContext(mouth, mouth.add(dir.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, dragon));
        boolean wall = hit.getType() != HitResult.Type.MISS;
        double far = wall ? hit.getLocation().distanceTo(mouth) : range;
        Vec3 drift = new Vec3(dragon.getX() - dragon.xo, dragon.getY() - dragon.yo, dragon.getZ() - dragon.zo);
        double speed = s.speed * Math.min(range, far + 0.8);
        int count = Math.max(2, Math.round(s.count * share * (0.55f + 0.45f * body)));
        for (int i = 0; i < count; i++) {
            Vec3 v = dir.scale(speed * (0.75 + 0.35 * random.nextDouble())).add(scatter(random, s.spread * speed * 1.6)).add(drift.scale(0.85));
            Vec3 p = mouth.add(v.scale(random.nextDouble())).add(scatter(random, 0.05 * body));
            Particle particle = Minecraft.getInstance().particleEngine.createParticle(s.main, p.x, p.y, p.z, v.x, v.y, v.z);
            if (particle != null) {
                tinted(particle, s, s.size * (0.55f + 0.45f * body));
            }
        }
        ParticleOptions small = crumbs(type);
        for (int i = 0; i < 3; i++) {
            Vec3 v = dir.scale(speed * (0.3 + 0.4 * random.nextDouble())).add(scatter(random, 0.06)).add(drift);
            Vec3 p = mouth.add(dir.scale(random.nextDouble() * far * 0.7)).add(scatter(random, 0.25 * body));
            dragon.level().addParticle(small, p.x, p.y, p.z, v.x, v.y, v.z);
        }
        if (wall) {
            // wo er auftrifft, läuft er an der Fläche entlang auseinander
            Vec3 n = new Vec3(hit.getDirection().getUnitVec3i());
            for (int i = 0; i < 3; i++) {
                Vec3 along = scatter(random, 0.22 + 0.10 * body);
                along = along.subtract(n.scale(along.dot(n))).add(n.scale(0.04 + 0.05 * random.nextDouble()));
                Vec3 p = hit.getLocation().add(n.scale(0.15));
                Particle particle = Minecraft.getInstance().particleEngine.createParticle(s.main, p.x, p.y, p.z, along.x, along.y, along.z);
                if (particle != null) {
                    tinted(particle, s, s.size * (0.5f + 0.35f * body));
                }
            }
            if (type == DragonBreed.FIRE && random.nextInt(3) == 0) {
                dragon.level().addParticle(ParticleTypes.LARGE_SMOKE, hit.getLocation().x, hit.getLocation().y + 0.2, hit.getLocation().z, 0.0, 0.06, 0.0);
            }
        }
    }

    private static Vec3 scatter(RandomSource random, double by) {
        return new Vec3(random.nextGaussian() * by, random.nextGaussian() * by, random.nextGaussian() * by);
    }
}
