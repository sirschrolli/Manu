package io.github.sirschrolli.kingdomsatwar.client.siege;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.BlastPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.siege.Blasts;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/** Die großen Bilder zu Kanone, Pulverfass und einstürzender Mauer (seit 2.0, Teil 10): Der Server sagt nur, wo es kracht; hier entstehen Feuerball, Rauch, Staub und Funken. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class BlastFx {
    static final Supplier<SimpleParticleType> FIRE = ModParticles.BLAST_FIRE;
    static final Supplier<SimpleParticleType> POWDER = ModParticles.POWDER_SMOKE;
    static final Supplier<SimpleParticleType> SOOT = ModParticles.SOOT_SMOKE;
    static final Supplier<SimpleParticleType> DUST = ModParticles.STONE_DUST;
    static final Supplier<SimpleParticleType> FLASH = ModParticles.BLAST_FLASH;
    static final Supplier<SimpleParticleType> EMBER = ModParticles.BLAST_EMBER;

    private BlastFx() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(BlastPayload.TYPE, (payload, context) -> play(payload));
    }

    static @Nullable BlastParticle add(Supplier<SimpleParticleType> type, double x, double y, double z, double xd, double yd, double zd) {
        return Minecraft.getInstance().particleEngine.createParticle(type.get(), x, y, z, xd, yd, zd) instanceof BlastParticle made ? made : null;
    }

    private static @Nullable BlastParticle add(Supplier<SimpleParticleType> type, Vec3 at, Vec3 way) {
        return add(type, at.x, at.y, at.z, way.x, way.y, way.z);
    }

    /** Weniger, wenn der Spieler es so eingestellt hat. */
    private static int count(double wish) {
        ParticleStatus status = Minecraft.getInstance().options.particles().get();
        return (int) Math.round(wish * (status == ParticleStatus.ALL ? 1.0 : status == ParticleStatus.DECREASED ? 0.55 : 0.25));
    }

    public static void play(BlastPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        RandomSource random = level.getRandom();
        Vec3 at = new Vec3(p.x(), p.y(), p.z());
        Vec3 way = new Vec3(p.dx(), p.dy(), p.dz());
        switch (p.kind()) {
            case Blasts.MUZZLE -> muzzle(level, random, at, way.normalize(), p.power());
            case Blasts.STRIKE -> strike(level, random, at, way.normalize(), p.power(), Block.stateById(p.stone()));
            case Blasts.POWDER -> powder(level, random, at, p.power());
            case Blasts.RUBBLE -> rubble(level, random, at, way, p.power(), Block.stateById(p.stone()));
            case Blasts.FLOUR -> flour(random, at, way.normalize(), p.power());
            default -> {
            }
        }
    }

    private static Vec3 ball(RandomSource random) {
        double y = random.nextDouble() * 2.0 - 1.0;
        double a = random.nextDouble() * Math.PI * 2.0;
        double r = Math.sqrt(1.0 - y * y);
        return new Vec3(Math.cos(a) * r, y, Math.sin(a) * r);
    }

    /** Aus der Mündung: ein Blitz, eine Feuerzunge, ein Rauchring und die lange Wolke; unter dem Geschütz springt der Staub. */
    private static void muzzle(ClientLevel level, RandomSource random, Vec3 at, Vec3 dir, float power) {
        Vec3 u = Math.abs(dir.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(-dir.z, 0.0, dir.x).normalize();
        Vec3 v = u.cross(dir).normalize();
        BlastParticle flash = add(FLASH, at.add(dir.scale(0.35 * power)), Vec3.ZERO);
        if (flash != null) {
            flash.shape(1.7f * power, 2.3f * power, 4);
        }
        for (int i = count(20 * power); i > 0; i--) {
            double far = random.nextDouble();
            Vec3 side = u.scale(random.nextGaussian()).add(v.scale(random.nextGaussian())).scale(0.05 + 0.06 * far);
            BlastParticle fire = add(FIRE, at.add(dir.scale(0.2 * random.nextDouble())), dir.scale((0.12 + 0.85 * far) * power).add(side.scale(power)));
            if (fire != null) {
                fire.shape((0.42f - 0.16f * (float) far) * power, (1.0f - 0.35f * (float) far) * power, 9).drag(0.80f, -0.01f);
            }
        }
        int ring = count(16 * power);
        for (int i = 0; i < ring; i++) {
            double a = Math.PI * 2.0 * i / ring;
            Vec3 out = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
            BlastParticle puff = add(POWDER, at.add(out.scale(0.2 * power)), out.scale(0.17 * power).add(dir.scale(0.30 * power)));
            if (puff != null) {
                puff.shape(0.20f * power, 0.52f * power, 24).after(1);
            }
        }
        for (int i = count(27 * power); i > 0; i--) {
            double far = random.nextDouble();
            Vec3 side = u.scale(random.nextGaussian()).add(v.scale(random.nextGaussian())).scale(0.035 + 0.055 * far);
            BlastParticle puff = add(POWDER, at.add(dir.scale(0.3)), dir.scale((0.08 + 0.78 * far) * power).add(side.scale(power)));
            if (puff != null) {
                puff.shape((0.38f + 0.14f * (float) far) * power, (0.80f + 0.35f * random.nextFloat()) * power, 50).drag(0.83f, -0.005f).after(1 + random.nextInt(2));
            }
        }
        for (int i = count(26 * power); i > 0; i--) {
            Vec3 way = dir.scale(0.35 + 0.95 * random.nextDouble()).add(ball(random).scale(0.22));
            BlastParticle ember = add(EMBER, at.add(dir.scale(0.4)), way.scale(power));
            if (ember != null) {
                ember.shape(0.085f, 0.04f, 26);
            }
        }
        if (power > 0.7f) {
            // unter dem Geschütz
            Vec3 under = at.subtract(dir.scale(1.6));
            BlockPos ground = BlockPos.containing(under.x, under.y - 1.6, under.z);
            for (int i = count(13); i > 0; i--) {
                double a = random.nextDouble() * Math.PI * 2.0;
                Vec3 out = new Vec3(Math.cos(a), 0.0, Math.sin(a));
                BlastParticle dust = add(DUST, under.x + out.x * 0.8, ground.getY() + 1.15, under.z + out.z * 0.8, out.x * 0.17, 0.02, out.z * 0.17);
                if (dust != null) {
                    dust.shape(0.25f, 0.68f, 32);
                    tint(dust, level, level.getBlockState(ground), 0.6f);
                }
            }
        }
    }

    /** Eine Kugel schlägt ein: Staub spritzt aus der Mauer zurück, Splitter fliegen, ein paar Funken. */
    private static void strike(ClientLevel level, RandomSource random, Vec3 at, Vec3 dir, float power, BlockState stone) {
        Vec3 back = dir.scale(-1.0);
        BlastParticle flash = add(FLASH, at.add(back.scale(0.3)), Vec3.ZERO);
        if (flash != null) {
            flash.shape(0.9f * power, 1.3f * power, 3);
        }
        for (int i = count(21 * power); i > 0; i--) {
            Vec3 way = ball(random).scale(0.24).add(back.scale(0.08 + 0.34 * random.nextDouble()));
            BlastParticle dust = add(DUST, at.add(ball(random).scale(0.5)), way.scale(power));
            if (dust != null) {
                dust.shape(0.36f * power, 0.95f * power, 38);
                tint(dust, level, stone, 0.75f);
            }
        }
        for (int i = count(12 * power); i > 0; i--) {
            Vec3 way = ball(random).scale(0.3).add(back.scale(0.45 * random.nextDouble())).add(0.0, 0.2, 0.0);
            BlastParticle ember = add(EMBER, at.add(back.scale(0.2)), way);
            if (ember != null) {
                ember.shape(0.07f, 0.03f, 16);
            }
        }
        chips(level, random, at, back, count(46 * power), stone);
    }

    private static void chips(ClientLevel level, RandomSource random, Vec3 at, Vec3 back, int count, BlockState stone) {
        if (stone.isAir()) {
            return;
        }
        BlockParticleOption chip = new BlockParticleOption(ParticleTypes.BLOCK, stone);
        for (int i = 0; i < count; i++) {
            Vec3 way = ball(random).scale(0.28).add(back.scale(0.5 * random.nextDouble())).add(0.0, 0.16, 0.0);
            level.addParticle(chip, at.x + (random.nextDouble() - 0.5) * 0.9, at.y + (random.nextDouble() - 0.5) * 0.9, at.z + (random.nextDouble() - 0.5) * 0.9, way.x, way.y, way.z);
        }
    }

    /** Ein Pulverfass: Blitz, Feuerball, ein Staubring über dem Boden, Funken und Trümmer mit Rauchfahnen, zuletzt die dunkle Säule. */
    private static void powder(ClientLevel level, RandomSource random, Vec3 at, float power) {
        for (int i = 0; i < 2; i++) {
            BlastParticle flash = add(FLASH, at.add(0.0, 0.5, 0.0), Vec3.ZERO);
            if (flash != null) {
                flash.shape((3.4f + i) * power, (5.0f + i) * power, 4);
            }
        }
        for (int i = count(46 * power); i > 0; i--) {
            Vec3 way = ball(random);
            way = new Vec3(way.x, Math.abs(way.y) * 0.95 + 0.08, way.z).scale((0.12 + 0.40 * random.nextDouble()) * power);
            BlastParticle fire = add(FIRE, at.add(way.scale(1.2)), way);
            if (fire != null) {
                fire.shape(0.85f * power, 2.1f * power, 20).after(random.nextInt(3));
            }
        }
        for (int i = count(32 * power); i > 0; i--) {
            double r = 1.5 * Math.sqrt(random.nextDouble()) * power;
            double a = random.nextDouble() * Math.PI * 2.0;
            BlastParticle soot = add(SOOT, at.x + Math.cos(a) * r, at.y + 0.6 + random.nextDouble() * 1.6 * power, at.z + Math.sin(a) * r, Math.cos(a) * 0.05,
                    (0.10 + 0.30 * random.nextDouble()) * power, Math.sin(a) * 0.05);
            if (soot != null) {
                soot.shape(0.85f * power, 2.0f * power, 66).drag(0.93f, -0.009f).after(7 + random.nextInt(9));
            }
        }
        BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.8, at.z));
        int ring = count(28 * power);
        for (int i = 0; i < ring; i++) {
            double a = Math.PI * 2.0 * (i + random.nextDouble() * 0.6) / ring;
            double speed = (0.42 + 0.18 * random.nextDouble()) * power;
            BlastParticle dust = add(DUST, at.x + Math.cos(a) * 0.9, at.y + 0.35, at.z + Math.sin(a) * 0.9, Math.cos(a) * speed, 0.015, Math.sin(a) * speed);
            if (dust != null) {
                dust.shape(0.55f * power, 1.35f * power, 36).drag(0.88f, 0.0f).after(1);
                tint(dust, level, ground, 0.55f);
            }
        }
        for (int i = count(64 * power); i > 0; i--) {
            Vec3 way = ball(random);
            way = new Vec3(way.x, Math.abs(way.y) + 0.25, way.z).scale((0.30 + 0.62 * random.nextDouble()) * power);
            BlastParticle ember = add(EMBER, at.add(0.0, 0.5, 0.0), way);
            if (ember != null) {
                ember.shape(0.12f, 0.05f, 40);
                if (i <= 11) {
                    ember.shape(0.2f, 0.1f, 46).trailing();
                }
            }
        }
        chips(level, random, at.add(0.0, 0.4, 0.0), new Vec3(0.0, 0.8, 0.0), count(40 * power), net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
    }

    /** Stürzendes Mauerwerk: {@code half} ist das halbe Maß der Stelle; der Staub quillt nach allen Seiten heraus und rollt über den Boden. */
    private static void rubble(ClientLevel level, RandomSource random, Vec3 at, Vec3 half, float power, BlockState stone) {
        for (int i = count(13 * power); i > 0; i--) {
            double x = (random.nextDouble() * 2.0 - 1.0) * half.x;
            double z = (random.nextDouble() * 2.0 - 1.0) * half.z;
            Vec3 out = new Vec3(x + random.nextGaussian() * 0.6, 0.0, z + random.nextGaussian() * 0.6);
            out = out.lengthSqr() < 1.0e-3 ? new Vec3(1.0, 0.0, 0.0) : out.normalize();
            double speed = 0.10 + 0.26 * random.nextDouble();
            BlastParticle dust = add(DUST, at.x + x, at.y + (random.nextDouble() * 2.0 - 1.0) * half.y, at.z + z, out.x * speed, 0.01 + 0.07 * random.nextDouble(), out.z * speed);
            if (dust != null) {
                dust.shape(0.55f, 1.55f, 50).drag(0.91f, -0.001f).after(2 + random.nextInt(8));
                tint(dust, level, stone, 0.75f);
            }
        }
        for (int i = count(14 * power); i > 0; i--) {
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, stone), at.x + (random.nextDouble() * 2.0 - 1.0) * half.x, at.y + (random.nextDouble() * 2.0 - 1.0) * half.y,
                    at.z + (random.nextDouble() * 2.0 - 1.0) * half.z, random.nextGaussian() * 0.12, 0.15, random.nextGaussian() * 0.12);
        }
    }

    /** Mehl: ein Fächer heller Ballen, der einen Augenblick in der Luft steht und dann herabsinkt. */
    private static void flour(RandomSource random, Vec3 at, Vec3 dir, float power) {
        for (int i = count(46 * power); i > 0; i--) {
            double far = random.nextDouble();
            Vec3 way = dir.yRot((float) ((random.nextDouble() - 0.5) * 1.3)).scale((0.08 + 0.72 * far) * power).add(0.0, (random.nextDouble() - 0.4) * (0.05 + 0.13 * far), 0.0);
            BlastParticle puff = add(POWDER, at.add(dir.scale(0.2 * random.nextDouble())), way);
            if (puff != null) {
                puff.shape((0.15f + 0.13f * (float) far) * power, (0.46f + 0.44f * (float) far) * power, 42).drag(0.84f, 0.007f).after(random.nextInt(3)).dye(1.08f, 1.08f, 1.06f);
            }
        }
    }

    /** Der Staub nimmt die Farbe des Steins an ({@code share}: wie sehr). */
    private static void tint(BlastParticle dust, ClientLevel level, BlockState stone, float share) {
        if (stone.isAir()) {
            return;
        }
        int c = stone.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col;
        if (c == 0) {
            return;
        }
        // etwas heller und viel blasser als der Stein selbst: So sieht Staub aus (die Bilder sind im Mittel 178/169/150)
        float red = c >> 16 & 255;
        float green = c >> 8 & 255;
        float blue = c & 255;
        float gray = (red * 0.30f + green * 0.59f + blue * 0.11f) * 0.7f;
        dust.dye(Mth.lerp(share, 1.0f, ((red * 0.3f + gray) * 0.55f + 78.0f) / 178.0f), Mth.lerp(share, 1.0f, ((green * 0.3f + gray) * 0.55f + 74.0f) / 169.0f),
                Mth.lerp(share, 1.0f, ((blue * 0.3f + gray) * 0.55f + 68.0f) / 150.0f));
    }
}
