package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.sound.Hearing;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Habitat;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Matter;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import org.jspecify.annotations.Nullable;

/**
 * Der Regen klingt überall anders (seit 2.0): Er rauscht im Laub, prasselt auf den See, trommelt aufs Dach, klirrt auf Glas – in jeder Richtung so,
 * wie es dort liegt. Drinnen kommt er von oben (das Dach) und durch Tür und Fenster. Hört er auf, tropft es noch eine Weile von den Bäumen.
 * Der Regen von Minecraft schweigt so lange; er hängt weiter am Regler „Wetter“.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
final class RainSounds {
    private static final Surround.Ring RING = new Surround.Ring();
    private static @Nullable LoopVoice roof;
    private static int activeUntil = -1;
    /** Wie nass die Bäume sind (0 bis 1): steigt, solange es regnet, und trocknet in ein paar Minuten. */
    private static float wet;

    private RainSounds() {}

    static void reset() {
        roof = null;
        wet = 0.0f;
        activeUntil = -1;
    }

    static float wet() {
        return wet;
    }

    static void tick(Scene scene, float rain) {
        wet = rain > 0.05f ? Math.min(1.0f, wet + rain / 900.0f) : Math.max(0.0f, wet - 1.0f / 3600.0f);
        drip(scene, rain);
        if (rain > 0.02f) {
            activeUntil = scene.ticks() + 40;
        }
        if (scene.ticks() > activeUntil) {
            return;
        }
        boolean storm = scene.level().getThunderLevel(1.0f) > 0.4f;
        float volume = rain * (storm ? 1.25f : 0.95f) * Mth.lerp(scene.water(), 1.0f, 0.12f) * share();
        String[] loops = new String[4];
        Matter[] land = scene.land().rain();
        for (int i = 0; i < 4; i++) {
            // je Viertel zählt, was dort überwiegt
            Matter matter = land[i * 2] != null ? land[i * 2] : land[i * 2 + 1];
            loops[i] = loop(matter, storm);
        }
        RING.tick(scene.ticks(), SoundSource.WEATHER, loops, volume, 0.12f, Surround.sides());
        overhead(scene, volume, storm);
    }

    /** Lautstärke aus den Einstellungen: am Regler „Wetter“, und etwas am Regler „Biom-Klänge“. */
    private static float share() {
        return 0.45f + 0.55f * Math.min(1.0f, BiomeAmbience.master() / 0.7f);
    }

    static String loop(Matter matter, boolean storm) {
        if (matter == null) {
            return storm ? "rain_heavy" : "rain_light";
        }
        return switch (matter) {
            case LEAVES -> "rain_leaves";
            case LIQUID -> "rain_water";
            case GLASS -> "rain_glass";
            case METAL -> "rain_metal";
            case WOOL -> "rain_tent";
            default -> storm ? "rain_heavy" : "rain_light";
        };
    }

    /** Was über dem Kopf ist: ein Dach, auf das es trommelt, oder eine Krone, in der es rauscht. */
    private static void overhead(Scene scene, float volume, boolean storm) {
        BlockPos ear = BlockPos.containing(scene.ear());
        int top = scene.level().getHeight(Heightmap.Types.MOTION_BLOCKING, ear.getX(), ear.getZ()) - 1;
        String loop = null;
        float loud = 0.0f;
        float dull = 0.0f;
        if (top > ear.getY()) {
            BlockState state = scene.level().getBlockState(new BlockPos(ear.getX(), top, ear.getZ()));
            Matter matter = Matter.of(state);
            loop = switch (matter) {
                case LEAVES, PLANT -> "rain_leaves";
                case GLASS -> "rain_glass";
                case METAL -> "rain_metal";
                case WOOL -> "rain_tent";
                case LIQUID -> "rain_water";
                default -> "rain_roof";
            };
            // dicke Decken und viel Luft dazwischen schlucken es
            int solid = 0;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int y = ear.getY() + 1; y <= top && solid < 8; y++) {
                pos.set(ear.getX(), y, ear.getZ());
                BlockState above = scene.level().getBlockState(pos);
                if (!above.isAir() && Matter.of(above) != Matter.LEAVES && above.getCollisionShape(scene.level(), pos).max(net.minecraft.core.Direction.Axis.Y) > 0.4) {
                    solid++;
                }
            }
            loud = volume * 0.55f * Mth.clamp(1.0f - (solid - 1) / 5.0f, 0.0f, 1.0f) * Mth.clamp(1.2f - (top - ear.getY()) / 30.0f, 0.15f, 1.0f);
            dull = matter == Matter.LEAVES ? 0.0f : Mth.clamp(0.1f + 0.16f * (solid - 1), 0.0f, 0.9f);
        }
        if (roof != null && (roof.over() || loop != null && !roof.name().equals(loop))) {
            roof = null;
        }
        if (loop == null) {
            return;
        }
        Vec3 at = new Vec3(scene.ear().x, Math.min(top + 0.5, scene.ear().y + 12.0), scene.ear().z);
        if (roof == null && loud > 0.005f) {
            roof = LoopVoice.play(loop, SoundSource.WEATHER, at, 0.4f);
        }
        if (roof != null) {
            roof.aim(at, loud, dull);
        }
    }

    /** Unter Bäumen fallen Tropfen – im Regen und noch Minuten danach. */
    private static void drip(Scene scene, float rain) {
        if (wet < 0.05f || !Hearing.outdoors() || scene.land().trees() < 0.03f) {
            return;
        }
        RandomSource random = scene.level().getRandom();
        if (random.nextFloat() >= wet * (0.022f + 0.02f * rain) * Math.min(1.0f, scene.land().trees() * 4.0f)) {
            return;
        }
        Vec3 at = Habitat.TREE.find(scene.level(), scene.ear(), 1, 12, random);
        if (at != null) {
            // der Tropfen klingt unten, wo er aufschlägt
            int ground = Math.min(Mth.floor(at.y), Mth.floor(scene.ear().y) + 3);
            SpotVoice.playAt("tree_drip", new Vec3(at.x, ground - random.nextInt(4), at.z), 0.9f * BiomeAmbience.master(), 1.0f, 0.0f);
        }
    }

    /** Der Regen von Minecraft setzt aus, solange dieser hier spielt. */
    @SubscribeEvent
    static void onPlay(PlaySoundEvent event) {
        if (event.getSound() != null && activeUntil > 0 && BiomeAmbience.running() && Minecraft.getInstance().isSameThread()) {
            String name = event.getSound().getIdentifier().getPath();
            if (event.getSound().getIdentifier().getNamespace().equals("minecraft") && (name.equals("weather.rain") || name.equals("weather.rain.above"))) {
                event.setSound(null);
            }
        }
    }
}
