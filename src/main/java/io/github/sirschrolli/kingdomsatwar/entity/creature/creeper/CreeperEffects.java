package io.github.sirschrolli.kingdomsatwar.entity.creature.creeper;

import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Funken, Blätter, Schnee und Staub der Kriecher (seit 2.0): was um sie herumfliegt, was von ihnen bleibt – und was einen Getarnten verrät. */
public final class CreeperEffects {
    private CreeperEffects() {}

    /** Woraus eine Art besteht (so sehen ihre Splitter aus). */
    public static Block stuff(PlantCreeper.Look look) {
        return switch (look) {
            case WALD -> Blocks.OAK_WOOD;
            case WUESTE -> Blocks.CACTUS;
            case SCHNEE -> Blocks.SNOW_BLOCK;
            case HOEHLE -> Blocks.WARPED_WART_BLOCK;
            case DSCHUNGEL -> Blocks.MOSS_BLOCK;
            case SUMPF -> Blocks.MUD;
            case KUESTE -> Blocks.DRIED_KELP_BLOCK;
            case BERG -> Blocks.STONE;
            case TIEFE -> Blocks.AMETHYST_BLOCK;
            case GLUT -> Blocks.MAGMA_BLOCK;
            case LEERE -> Blocks.END_STONE;
        };
    }

    /** Die Farbe, in der eine Art leuchtet. */
    public static int color(PlantCreeper.Look look) {
        return switch (look) {
            case WALD -> 0xFFB03A;
            case WUESTE -> 0xFF9A2E;
            case SCHNEE -> 0x9FE8FF;
            case HOEHLE -> 0x6FF5E8;
            case DSCHUNGEL -> 0xE8C83A;
            case SUMPF -> 0xC9E04A;
            case KUESTE -> 0x5CFFF0;
            case BERG -> 0xFFB648;
            case TIEFE -> 0x9A7AF0;
            case GLUT -> 0xFF8420;
            case LEERE -> 0xC060FF;
        };
    }

    public static BlockParticleOption bits(PlantCreeper.Look look) {
        return new BlockParticleOption(ParticleTypes.BLOCK, stuff(look).defaultBlockState());
    }

    // =====================================================================================
    // Auf dem Server (alle sehen es)
    // =====================================================================================

    /** Er zerplatzt. */
    public static void burst(ServerLevel level, PlantCreeper mob) {
        PlantCreeper.Look look = mob.getLook();
        Vec3 at = mob.position().add(0.0, mob.getBbHeight() * 0.5, 0.0);
        level.sendParticles(bits(look), at.x, at.y, at.z, 120, 0.5, 0.5, 0.5, 0.35);
        splash(level, at, color(look), 70, 1.1);
        switch (look) {
            case SCHNEE -> level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 120, 1.4, 0.8, 1.4, 0.12);
            case HOEHLE -> level.sendParticles(ParticleTypes.WARPED_SPORE, at.x, at.y, at.z, 120, 1.8, 1.0, 1.8, 0.05);
            case SUMPF -> level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 80, 0.9, 0.7, 0.9, 0.12);
            case KUESTE -> level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 160, 1.5, 0.7, 1.5, 0.3);
            case BERG -> level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y, at.z, 18, 1.0, 0.4, 1.0, 0.02);
            case GLUT -> {
                level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 34, 0.8, 0.5, 0.8, 0.0);
                level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 90, 0.7, 0.6, 0.7, 0.2);
            }
            case LEERE -> level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 160, 0.6, 0.6, 0.6, 0.35);
            default -> {
            }
        }
    }

    /** Ein Spritzer aus leuchtendem Staub. */
    public static void splash(ServerLevel level, Vec3 at, int color, int count, double spread) {
        level.sendParticles(new DustParticleOptions(color, 1.6f), at.x, at.y, at.z, count, spread, spread * 0.7, spread, 0.0);
    }

    /** Ein Pfeil prallt ab. */
    public static void glance(ServerLevel level, PlantCreeper mob) {
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, mob.getX(), mob.getY() + mob.getBbHeight() * 0.6, mob.getZ(), 10, 0.35, 0.35, 0.35, 0.2);
    }

    // =====================================================================================
    // Auf dem Bildschirm
    // =====================================================================================

    public static void tick(PlantCreeper mob) {
        Level level = mob.level();
        RandomSource random = mob.getRandom();
        PlantCreeper.Look look = mob.getLook();
        float swell = mob.getSwelling(1.0f);
        if (mob.lurking()) {
            // wer genau hinsieht, sieht es: Ein Fels raucht nicht, ein Stumpf wirft keine Funken
            if (random.nextInt(70) == 0) {
                add(mob, hint(look), 0.5, 0.45, 0.0, 0.02, 0.0);
            }
            return;
        }
        if (swell > 0.0f) {
            for (int i = 0; i < 1 + (int) (swell * 4.0f); i++) {
                add(mob, new DustParticleOptions(color(look), 0.8f + swell), 0.75, 0.6, 0.0, 0.03, 0.0);
            }
            if (random.nextFloat() < swell) {
                add(mob, ParticleTypes.SMOKE, 0.5, 0.8, 0.0, 0.05, 0.0);
            }
        }
        boolean fast = mob.act() == CreeperAct.RUSH;
        double dx = mob.getX() - mob.xo;
        double dz = mob.getZ() - mob.zo;
        boolean moves = dx * dx + dz * dz > 0.0016;
        switch (look) {
            case WALD -> {
                if (moves && random.nextInt(5) == 0) {
                    add(mob, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LEAVES.defaultBlockState()), 0.4, 0.9, 0.0, 0.0, 0.0);
                }
            }
            case WUESTE -> {
                if (moves && random.nextInt(3) == 0) {
                    level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()), mob.getX(), mob.getY() + 0.25, mob.getZ(), 0.0, 0.0, 0.0);
                }
            }
            case SCHNEE -> {
                if (random.nextInt(fast ? 1 : 9) == 0) {
                    add(mob, ParticleTypes.SNOWFLAKE, 0.8, 0.6, -dx * 0.4, 0.01, -dz * 0.4);
                }
                if (fast) {
                    for (int i = 0; i < 5; i++) {
                        level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), mob.getRandomX(0.6), mob.getY() + 0.1, mob.getRandomZ(0.6),
                                -dx * 2.0, 0.25, -dz * 2.0);
                    }
                }
            }
            case HOEHLE -> {
                if (random.nextInt(3) == 0) {
                    add(mob, ParticleTypes.WARPED_SPORE, 1.0, 0.9, 0.0, -0.02, 0.0);
                }
            }
            case DSCHUNGEL -> {
                if (random.nextInt(9) == 0) {
                    add(mob, new DustParticleOptions(0xE8E07A, 0.6f), 0.9, 0.6, 0.0, 0.01, 0.0);
                }
            }
            case SUMPF -> {
                if (random.nextInt(7) == 0) {
                    add(mob, new DustParticleOptions(0xB8D03A, 1.0f), 0.8, 0.9, 0.0, 0.04, 0.0);
                }
            }
            case KUESTE -> {
                if (random.nextInt(6) == 0) {
                    add(mob, mob.isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.FALLING_WATER, 0.6, 0.5, 0.0, 0.0, 0.0);
                }
            }
            case BERG -> {
                if (moves && random.nextInt(4) == 0) {
                    level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.GRAVEL.defaultBlockState()), mob.getRandomX(0.5), mob.getY() + 0.8, mob.getRandomZ(0.5), 0.0, 0.0,
                            0.0);
                }
                if (fast) {
                    for (int i = 0; i < 6; i++) {
                        level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(mob.getOnPos())), mob.getRandomX(0.6), mob.getY() + 0.1, mob.getRandomZ(0.6),
                                -dx * 2.0, 0.22, -dz * 2.0);
                    }
                }
            }
            case TIEFE -> {
                if (random.nextInt(6) == 0) {
                    add(mob, new DustParticleOptions(random.nextBoolean() ? 0x7AF6E4 : 0xC08AFF, 0.45f), 0.8, 0.8, 0.0, 0.01, 0.0);
                }
            }
            case GLUT -> {
                if (random.nextInt(fast ? 1 : 3) == 0) {
                    level.addParticle(ParticleTypes.SMALL_FLAME, mob.getRandomX(0.3), mob.getY() + mob.getBbHeight() + 0.15, mob.getRandomZ(0.3), -dx * 0.2, 0.03, -dz * 0.2);
                }
                if (random.nextInt(6) == 0) {
                    level.addParticle(ParticleTypes.SMOKE, mob.getRandomX(0.3), mob.getY() + mob.getBbHeight() + 0.4, mob.getRandomZ(0.3), 0.0, 0.04, 0.0);
                }
                if (fast) {
                    level.addParticle(ParticleTypes.LAVA, mob.getX(), mob.getY() + 0.2, mob.getZ(), 0.0, 0.0, 0.0);
                }
            }
            case LEERE -> {
                if (random.nextInt(2) == 0) {
                    add(mob, ParticleTypes.PORTAL, 1.0, 0.6, (random.nextDouble() - 0.5) * 0.8, -random.nextDouble() * 0.6, (random.nextDouble() - 0.5) * 0.8);
                }
                if (mob.act() == CreeperAct.ATTACK) {
                    for (int i = 0; i < 5; i++) {
                        double a = random.nextDouble() * Mth.TWO_PI;
                        double r = 3.0 + random.nextDouble() * 4.5;
                        level.addParticle(ParticleTypes.PORTAL, mob.getX(), mob.getY() + 0.9, mob.getZ(), Math.cos(a) * r, random.nextDouble() * 1.4 - 0.4, Math.sin(a) * r);
                    }
                }
            }
        }
    }

    private static ParticleOptions hint(PlantCreeper.Look look) {
        return switch (look) {
            case SCHNEE -> ParticleTypes.SNOWFLAKE;
            case HOEHLE -> ParticleTypes.WARPED_SPORE;
            case SUMPF -> ParticleTypes.BUBBLE_POP;
            case GLUT -> ParticleTypes.SMOKE;
            case LEERE -> ParticleTypes.PORTAL;
            case BERG -> ParticleTypes.SMOKE;
            default -> new DustParticleOptions(color(look), 0.5f);
        };
    }

    private static void add(Entity mob, ParticleOptions particle, double wide, double high, double x, double y, double z) {
        mob.level().addParticle(particle, mob.getRandomX(wide), mob.getY() + mob.getBbHeight() * high * (0.5 + mob.getRandom().nextDouble() * 0.8), mob.getRandomZ(wide), x, y, z);
    }

    /** Was über dem hängt, was er zurücklässt. */
    static void hang(Aftermath field) {
        Level level = field.level();
        RandomSource random = field.getRandom();
        if (field.tickCount > field.life() - Aftermath.FADES) {
            return;
        }
        double a = random.nextDouble() * Mth.TWO_PI;
        double r = Math.sqrt(random.nextDouble()) * Aftermath.RADIUS * field.size();
        double x = field.getX() + Math.cos(a) * r;
        double y = field.getY() + 0.1;
        double z = field.getZ() + Math.sin(a) * r;
        switch (field.look()) {
            case WALD, WUESTE, BERG -> {
            }
            case SCHNEE -> {
                if (random.nextInt(3) == 0) {
                    level.addParticle(ParticleTypes.SNOWFLAKE, x, y + 0.2, z, 0.0, 0.02, 0.0);
                }
            }
            case HOEHLE -> level.addParticle(ParticleTypes.WARPED_SPORE, x, y + random.nextDouble() * 1.4, z, 0.0, 0.01, 0.0);
            case DSCHUNGEL -> {
                if (random.nextInt(3) == 0) {
                    level.addParticle(new DustParticleOptions(0xD8E83A, 0.9f), x, y, z, 0.0, 0.04, 0.0);
                }
            }
            case SUMPF -> {
                if (random.nextInt(3) == 0) {
                    level.addParticle(new DustParticleOptions(0xB8D03A, 1.4f), x, y + 0.3, z, 0.0, 0.05, 0.0);
                }
                if (random.nextInt(24) == 0) {
                    level.playLocalSound(x, y, z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, field.getSoundSource(), 0.6f, 0.6f + random.nextFloat() * 0.4f, false);
                }
            }
            case KUESTE -> {
                if (random.nextInt(4) == 0) {
                    level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y + 0.2, z, 0.0, 0.03, 0.0);
                }
            }
            case TIEFE -> {
                if (random.nextInt(6) == 0) {
                    level.addParticle(ParticleTypes.END_ROD, x, y + random.nextDouble(), z, 0.0, 0.01, 0.0);
                }
            }
            case GLUT -> {
                level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME, x, y + 0.1, z, 0.0, 0.02, 0.0);
                if (random.nextInt(9) == 0) {
                    level.addParticle(ParticleTypes.LAVA, x, y, z, 0.0, 0.0, 0.0);
                }
            }
            case LEERE -> {
                level.addParticle(ParticleTypes.PORTAL, field.getX(), y + 0.1, field.getZ(), x - field.getX(), 0.6 + random.nextDouble(), z - field.getZ());
                if (random.nextInt(4) == 0) {
                    level.addParticle(ParticleTypes.REVERSE_PORTAL, x, y, z, 0.0, 0.05, 0.0);
                }
            }
        }
    }

    /** Der Schweif eines Geschosses. */
    static void trail(CreeperShot shot) {
        Level level = shot.level();
        if (shot.kind() == CreeperShot.Kind.SPINE) {
            return;
        }
        if (shot.getRandom().nextInt(2) == 0) {
            level.addParticle(new DustParticleOptions(shot.kind() == CreeperShot.Kind.LAMP ? 0xFFD24A : 0xE8A83A, 0.8f), shot.getX(), shot.getY() + 0.25, shot.getZ(), 0.0, 0.0, 0.0);
        }
        if (shot.glows(0.0f) >= 0.0f) {
            level.addParticle(ParticleTypes.SMOKE, shot.getX(), shot.getY() + 0.5, shot.getZ(), 0.0, 0.04, 0.0);
        }
    }

    /** Das Gas wabert. */
    static void smell(GasCloud cloud) {
        RandomSource random = cloud.getRandom();
        for (int i = 0; i < 3 && cloud.tickCount < GasCloud.DRIFTS; i++) {
            cloud.level().addParticle(new DustParticleOptions(random.nextInt(3) == 0 ? 0xE0F06A : 0xA8C030, 1.8f), cloud.getX() + (random.nextDouble() - 0.5) * 3.4,
                    cloud.getY() + (random.nextDouble() - 0.5) * 1.8, cloud.getZ() + (random.nextDouble() - 0.5) * 3.4, 0.0, 0.01, 0.0);
        }
    }
}
