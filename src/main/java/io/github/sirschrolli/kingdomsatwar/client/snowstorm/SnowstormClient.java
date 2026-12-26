package io.github.sirschrolli.kingdomsatwar.client.snowstorm;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import io.github.sirschrolli.kingdomsatwar.world.sandstorm.Sandstorm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Der Schneesturm (seit 3.4.3) auf dem Bildschirm: Wo es auf den Gletschern und Gipfeln schneit ({@code Snowstorm}), zieht ein weißer
 * Dunst auf – in den Böen reicht die Sicht nur zehn Blöcke weit, in den Pausen gut doppelt so weit, im Gewitter noch weniger –, Flocken
 * schießen mit dem Wind vorbei, Wolken aus Schneestaub ziehen durch, und der Wind heult (siehe {@code BiomeAmbience}). Unter Dach und
 * unter der Erde legt sich das meiste, am Rand der Gipfel wird es nach und nach dünner. Der Wind weht wie über der Wüste.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class SnowstormClient {
    /** Wie stark der Sturm um die Kamera tobt (0 bis 1, weich nachgeführt) – jetzt und im Tick davor. */
    private static float strength;
    private static float previous;

    private SnowstormClient() {}

    /** Wie stark der Sturm um die Kamera gerade tobt (0 bis 1). */
    public static float strength(float partial) {
        return Mth.lerp(partial, previous, strength);
    }

    /** Böen: 0 (Pause) bis 1 (die stärkste Böe), langsam auf und ab – etwas rascher als im Sand. */
    static float gust(double time) {
        double g = 0.5 + 0.3 * Math.sin(time / 131.0) + 0.13 * Math.sin(time / 47.0 + 0.4) + 0.07 * Math.sin(time / 19.0 + 1.9);
        return (float) Mth.clamp(g, 0.0, 1.0);
    }

    /** Wie weit man im vollen Sturm sieht (Blöcke): in den Böen zehn, in den Pausen gut zwanzig, im Gewitter ein Viertel weniger. */
    static float sight(ClientLevel level, float partial) {
        return Mth.lerp(gust(level.getGameTime() + partial), 24.0f, 10.0f) * (1.0f - 0.25f * level.getThunderLevel(partial));
    }

    private static float ease(float s) {
        float c = Mth.clamp(s, 0.0f, 1.0f);
        return c * c * (3.0f - 2.0f * c);
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        Entity camera = minecraft.getCameraEntity();
        if (level == null || camera == null) {
            strength = 0.0f;
            previous = 0.0f;
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        previous = strength;
        float target = 0.0f;
        float rain = level.dimension() == Level.OVERWORLD ? level.getRainLevel(1.0f) : 0.0f;
        if (rain > 0.0f) {
            BlockPos eye = BlockPos.containing(camera.getEyePosition());
            int stormy = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos at = eye.offset(dx * 12, 0, dz * 12);
                    Holder<Biome> biome = level.getBiome(at);
                    if (biome.is(ModTags.Biomes.HAS_SNOWSTORMS) && biome.value().coldEnoughToSnow(at, level.getSeaLevel())) {
                        stormy++;
                    }
                }
            }
            if (stormy > 0) {
                float open = Mth.clamp((level.getBrightness(LightLayer.SKY, eye) - 4.0f) / 9.0f, 0.0f, 1.0f);
                int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, eye.getX(), eye.getZ());
                float deep = Mth.clamp((surface - eye.getY() - 3.0f) / 8.0f, 0.0f, 1.0f);
                target = rain * stormy / 9.0f * Mth.lerp(open, 0.2f, 1.0f) * (1.0f - deep);
            }
        }
        strength += (target - strength) * 0.04f;
        if (target <= 0.0f && strength < 0.002f) {
            strength = 0.0f;
        }
        if (strength > 0.03f) {
            particles(level, camera, strength);
        }
    }

    /**
     * Flocken und Schneestaub, vom Wind herangetragen – dort, wohin man blickt, ein Teil auch ringsum; nur im Freien. Gegen den Wind
     * startet jedes ein Stück früher, so zieht es durchs Bild.
     */
    private static void particles(ClientLevel level, Entity camera, float s) {
        RandomSource random = level.getRandom();
        double wind = Sandstorm.wind(level.getGameTime());
        double wx = Math.cos(wind);
        double wz = Math.sin(wind);
        float gust = gust(level.getGameTime());
        Vec3 eye = camera.getEyePosition();
        Vec3 look = camera.getViewVector(1.0f);
        int flakes = Math.round(s * (70.0f + 70.0f * gust));
        for (int i = 0; i < flakes; i++) {
            double x;
            double y;
            double z;
            if (i % 3 == 0) {
                x = eye.x + (random.nextDouble() - 0.5) * 16.0;
                y = eye.y + (random.nextDouble() - 0.55) * 7.0;
                z = eye.z + (random.nextDouble() - 0.5) * 16.0;
            } else {
                double d = 1.6 + random.nextDouble() * 7.0;
                x = eye.x + look.x * d + (random.nextDouble() - 0.5) * d * 1.6;
                y = eye.y + look.y * d + (random.nextDouble() - 0.5) * d * 1.1;
                z = eye.z + look.z * d + (random.nextDouble() - 0.5) * d * 1.6;
            }
            x -= wx * 3.0;
            z -= wz * 3.0;
            if (!outside(level, x, y, z)) {
                continue;
            }
            double speed = 0.4 + random.nextDouble() * 0.4 + gust * 0.35;
            level.addParticle(ModParticles.SNOW_FLURRY.get(), x, y, z, wx * speed, (random.nextDouble() - 0.6) * 0.08, wz * speed);
        }
        float drifts = s * (0.45f + 0.75f * gust);
        while (drifts > 0.0f) {
            if (random.nextFloat() < drifts) {
                double d = 2.5 + random.nextDouble() * 6.5;
                double x = eye.x + look.x * d + (random.nextDouble() - 0.5) * d * 1.8 - wx * 4.0;
                double y = eye.y - 1.4 + random.nextDouble() * 3.2;
                double z = eye.z + look.z * d + (random.nextDouble() - 0.5) * d * 1.8 - wz * 4.0;
                if (outside(level, x, y, z)) {
                    double speed = 0.15 + random.nextDouble() * 0.12 + gust * 0.14;
                    level.addParticle(ModParticles.SNOW_DRIFT.get(), x, y, z, wx * speed, (random.nextDouble() - 0.5) * 0.01, wz * speed);
                }
            }
            drifts -= 1.0f;
        }
    }

    private static boolean outside(ClientLevel level, double x, double y, double z) {
        BlockPos at = BlockPos.containing(x, y, z);
        return level.getBlockState(at).isAir() && y >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) - 1;
    }

    // =====================================================================================
    // Dunst
    // =====================================================================================

    /** Der Dunst rückt heran: Je stärker der Sturm, desto näher endet die Sicht – auch der Himmel und die Wolken verschwinden darin. */
    @SubscribeEvent
    static void onRenderFog(ViewportEvent.RenderFog event) {
        if (event.getType() == FogType.WATER || event.getType() == FogType.LAVA || event.getType() == FogType.POWDER_SNOW) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        float partial = (float) event.getPartialTick();
        float s = ease(strength(partial));
        if (s <= 0.002f) {
            return;
        }
        float far = Math.max(event.getFarPlaneDistance(), 1.0f);
        float storm = 1.0f / Mth.lerp(s, 1.0f / far, 1.0f / sight(level, partial));
        event.setFarPlaneDistance(Math.min(far, storm));
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), Mth.lerp(s, event.getNearPlaneDistance(), storm * 0.1f)));
        FogData data = event.getFogData();
        data.skyEnd = Math.min(data.skyEnd, Mth.lerp(s, data.skyEnd, storm * 0.8f));
        data.cloudEnd = Math.min(data.cloudEnd, Mth.lerp(s, data.cloudEnd, storm));
    }

    /** Der Dunst ist weiß mit einem Hauch Blau, so hell, wie es gerade ist. */
    @SubscribeEvent
    static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        float s = ease(strength((float) event.getPartialTick()));
        if (s <= 0.002f) {
            return;
        }
        float r = event.getRed();
        float g = event.getGreen();
        float b = event.getBlue();
        float light = Mth.clamp(Math.max(r, Math.max(g, b)) / 0.62f, 0.05f, 1.0f);
        event.setRed(Mth.lerp(s, r, 0.84f * light));
        event.setGreen(Mth.lerp(s, g, 0.88f * light));
        event.setBlue(Mth.lerp(s, b, 0.94f * light));
    }
}
