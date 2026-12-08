package io.github.sirschrolli.kingdomsatwar.client.sandstorm;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import io.github.sirschrolli.kingdomsatwar.world.sandstorm.Sandstorm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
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
 * Der Sandsturm (seit 3.3.8) auf dem Bildschirm: Wo es in Wüste oder Tafelbergen „regnet“ ({@link Sandstorm}), zieht ein Dunst in der
 * Farbe des Sands auf – in den Böen reicht die Sicht nur sechs Blöcke weit, in den Pausen dazwischen gut doppelt so weit, im Gewitter
 * noch weniger –, Körner schießen mit dem Wind vorbei, blasse Schwaden ziehen durch, und der Wind heult (siehe {@code BiomeAmbience}).
 * Unter Dach und unter der Erde legt sich das meiste, am Rand der Wüste wird es nach und nach dünner.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class SandstormClient {
    /** Wie stark der Sturm um die Kamera tobt (0 bis 1, weich nachgeführt) – jetzt und im Tick davor. */
    private static float strength;
    private static float previous;
    /** Wie viel davon Tafelberge sind (roter Sand). */
    private static float redness;

    private SandstormClient() {}

    /** Wie stark der Sturm um die Kamera gerade tobt (0 bis 1). */
    public static float strength(float partial) {
        return Mth.lerp(partial, previous, strength);
    }

    /** Böen: 0 (Pause) bis 1 (die stärkste Böe), langsam auf und ab. */
    static float gust(double time) {
        double g = 0.5 + 0.28 * Math.sin(time / 173.0) + 0.14 * Math.sin(time / 61.0 + 1.3) + 0.08 * Math.sin(time / 23.0 + 0.7);
        return (float) Mth.clamp(g, 0.0, 1.0);
    }

    /** Wie weit man im vollen Sturm sieht (Blöcke): in den Böen zehn, in den Pausen gut zwanzig, im Gewitter ein Viertel weniger. */
    static float sight(ClientLevel level, float partial) {
        return Mth.lerp(gust(level.getGameTime() + partial), 22.0f, 10.0f) * (1.0f - 0.25f * level.getThunderLevel(partial));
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
            int sandy = 0;
            int badlands = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Holder<Biome> biome = level.getBiome(eye.offset(dx * 12, 0, dz * 12));
                    if (biome.is(ModTags.Biomes.HAS_SANDSTORMS)) {
                        sandy++;
                        badlands += biome.is(BiomeTags.IS_BADLANDS) ? 1 : 0;
                    }
                }
            }
            if (sandy > 0) {
                float open = Mth.clamp((level.getBrightness(LightLayer.SKY, eye) - 4.0f) / 9.0f, 0.0f, 1.0f);
                int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, eye.getX(), eye.getZ());
                float deep = Mth.clamp((surface - eye.getY() - 3.0f) / 8.0f, 0.0f, 1.0f);
                target = rain * sandy / 9.0f * Mth.lerp(open, 0.2f, 1.0f) * (1.0f - deep);
                redness += (badlands / (float) sandy - redness) * 0.05f;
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
     * Körner und Schwaden, vom Wind herangetragen – dort, wohin man blickt (was hinter einem vorbeiweht, sieht ohnehin keiner), ein
     * Teil auch ringsum; nur im Freien (nicht in Wänden, nicht unter Dach). Gegen den Wind startet jedes ein Stück früher, so zieht es
     * durchs Bild.
     */
    private static void particles(ClientLevel level, Entity camera, float s) {
        RandomSource random = level.getRandom();
        double wind = Sandstorm.wind(level.getGameTime());
        double wx = Math.cos(wind);
        double wz = Math.sin(wind);
        float gust = gust(level.getGameTime());
        Vec3 eye = camera.getEyePosition();
        Vec3 look = camera.getViewVector(1.0f);
        int grains = Math.round(s * (60.0f + 60.0f * gust));
        for (int i = 0; i < grains; i++) {
            double x;
            double y;
            double z;
            if (i % 3 == 0) {
                x = eye.x + (random.nextDouble() - 0.5) * 16.0;
                y = eye.y + (random.nextDouble() - 0.62) * 6.0;
                z = eye.z + (random.nextDouble() - 0.5) * 16.0;
            } else {
                double d = 1.8 + random.nextDouble() * 6.5;
                x = eye.x + look.x * d + (random.nextDouble() - 0.5) * d * 1.6;
                y = eye.y + look.y * d + (random.nextDouble() - 0.55) * d * 1.0;
                z = eye.z + look.z * d + (random.nextDouble() - 0.5) * d * 1.6;
            }
            x -= wx * 3.0;
            z -= wz * 3.0;
            if (!outside(level, x, y, z)) {
                continue;
            }
            double speed = 0.45 + random.nextDouble() * 0.4 + gust * 0.3;
            level.addParticle(ModParticles.SAND_GRAIN.get(), x, y, z, wx * speed, (random.nextDouble() - 0.45) * 0.06, wz * speed);
        }
        float clouds = s * (1.0f + 1.4f * gust);
        while (clouds > 0.0f) {
            if (random.nextFloat() < clouds) {
                double d = 2.5 + random.nextDouble() * 6.5;
                double x = eye.x + look.x * d + (random.nextDouble() - 0.5) * d * 1.8 - wx * 4.0;
                double y = eye.y - 1.4 + random.nextDouble() * 3.2;
                double z = eye.z + look.z * d + (random.nextDouble() - 0.5) * d * 1.8 - wz * 4.0;
                if (outside(level, x, y, z)) {
                    double speed = 0.14 + random.nextDouble() * 0.12 + gust * 0.12;
                    level.addParticle(ModParticles.SAND_CLOUD.get(), x, y, z, wx * speed, (random.nextDouble() - 0.5) * 0.01, wz * speed);
                }
            }
            clouds -= 1.0f;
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
        // harmonisch überblendet: schon ein halber Sturm nimmt den größten Teil der Sicht
        float storm = 1.0f / Mth.lerp(s, 1.0f / far, 1.0f / sight(level, partial));
        event.setFarPlaneDistance(Math.min(far, storm));
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), Mth.lerp(s, event.getNearPlaneDistance(), storm * 0.12f)));
        FogData data = event.getFogData();
        data.skyEnd = Math.min(data.skyEnd, Mth.lerp(s, data.skyEnd, storm * 0.8f));
        data.cloudEnd = Math.min(data.cloudEnd, Mth.lerp(s, data.cloudEnd, storm));
    }

    /** Der Dunst hat die Farbe des Sands (auf den Tafelbergen rötlich), so hell, wie es gerade ist. */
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
        event.setRed(Mth.lerp(s, r, Mth.lerp(redness, 0.88f, 0.80f) * light));
        event.setGreen(Mth.lerp(s, g, Mth.lerp(redness, 0.71f, 0.49f) * light));
        event.setBlue(Mth.lerp(s, b, Mth.lerp(redness, 0.47f, 0.30f) * light));
    }
}
