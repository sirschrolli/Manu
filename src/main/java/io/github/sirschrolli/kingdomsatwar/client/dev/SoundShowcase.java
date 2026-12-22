package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.sound.SpatialSound;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Hörprüfung des Raumklangs (seit 1.0 Beta 17): derselbe kurze Schlag von rechts, links, hinten und oben – auf freiem Feld, in einer
 * steinernen Halle, in einer Holzhütte, hinter einer Mauer und unter Wasser. Läuft mit {@code ALSOFT_DRIVERS=wave}, dann schreibt OpenAL alles
 * in eine Datei, die sich ausmessen lässt; die Zeilen „[KLANG]“ im Protokoll sagen, was wann zu hören sein muss.
 */
final class SoundShowcase {
    private static final int OZ = 260;

    private SoundShowcase() {}

    static void rooms(Deque<Step> steps) {
        steps.add(Step.server(level -> {
            int g = Showcase.ground;
            Showcase.fill(level, new BlockPos(-20, g - 1, OZ - 20), new BlockPos(20, g - 1, OZ + 20), Blocks.GRASS_BLOCK.defaultBlockState());
            Showcase.fill(level, new BlockPos(-20, g, OZ - 20), new BlockPos(20, g + 14, OZ + 20), Blocks.AIR.defaultBlockState());
            box(level, new BlockPos(48, g - 1, OZ - 13), new BlockPos(74, g + 13, OZ + 13), Blocks.STONE_BRICKS.defaultBlockState());
            box(level, new BlockPos(97, g - 1, OZ - 3), new BlockPos(103, g + 4, OZ + 3), Blocks.OAK_PLANKS.defaultBlockState());
            // eine dicke Mauer rechts vom Spieler auf dem Feld (nur für die vierte Prüfung wichtig)
            Showcase.fill(level, new BlockPos(14, g, OZ - 8), new BlockPos(16, g + 7, OZ + 8), Blocks.STONE_BRICKS.defaultBlockState());
        }));
        steps.add(Step.once(minecraft -> {
            minecraft.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0);
            minecraft.options.getSoundSourceOptionInstance(SoundSource.AMBIENT).set(0.0);
            ModClientConfig.BIOME_AMBIENCE.set(false);
        }));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("kill @e[type=!player]"));
        place(steps, "feld", 0.5, OZ + 0.5, 6.0, true);
        place(steps, "halle", 61.5, OZ + 0.5, 6.0, true);
        place(steps, "huette", 100.5, OZ + 0.5, 1.8, true);
        // rechts hinter der Mauer
        place(steps, "mauer", 10.5, OZ + 0.5, 9.0, false);
        steps.add(Step.waitTicks(40));
        steps.add(Step.once(minecraft -> {
            minecraft.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(1.0);
            minecraft.options.getSoundSourceOptionInstance(SoundSource.AMBIENT).set(1.0);
            ModClientConfig.BIOME_AMBIENCE.set(true);
        }));
    }

    /** An einem Ort: still werden lassen, dann der Schlag aus vier Richtungen (Blick nach Norden: Osten ist rechts). */
    private static void place(Deque<Step> steps, String name, double x, double z, double away, boolean all) {
        steps.add(Showcase.tp(x, 0.0, z, 180, 0));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(60));
        beat(steps, name, "rechts", new Vec3(away, 0.0, 0.0));
        if (all) {
            beat(steps, name, "links", new Vec3(-away, 0.0, 0.0));
            beat(steps, name, "hinten", new Vec3(0.0, 0.0, away));
            beat(steps, name, "oben", new Vec3(0.0, away == 6.0 ? 6.0 : 1.4, 0.0));
        }
    }

    private static void beat(Deque<Step> steps, String place, String way, Vec3 offset) {
        steps.add(Step.once(minecraft -> {
            Vec3 ear = minecraft.gameRenderer.mainCamera().position();
            Vec3 at = ear.add(offset);
            KingdomsAtWar.LOGGER.info("[KLANG] {} {} Raum {} Richtungen {}", place, way, SpatialSound.room(),
                    Minecraft.getInstance().options.directionalAudio().get());
            // ein eigener, kurzer, harter Laut (die Klänge von Minecraft fehlen in der Entwicklungsumgebung), immer dieselbe Aufnahme
            minecraft.getSoundManager().play(new SimpleSoundInstance(KingdomsAtWar.id("entity.giant_crab.step"), SoundSource.BLOCKS, 1.0f, 1.0f,
                    RandomSource.create(5L), false, 0, SoundInstance.Attenuation.LINEAR, at.x, at.y, at.z, false));
        }));
        steps.add(Step.waitTicks(80));
    }

    private static void box(net.minecraft.server.level.ServerLevel level, BlockPos from, BlockPos to, BlockState wall) {
        Showcase.fill(level, from, to, wall);
        Showcase.fill(level, from.offset(1, 1, 1), to.offset(-1, -1, -1), Blocks.AIR.defaultBlockState());
        Showcase.fill(level, new BlockPos((from.getX() + to.getX()) / 2, from.getY() + 1, (from.getZ() + to.getZ()) / 2 - 1),
                new BlockPos((from.getX() + to.getX()) / 2, from.getY() + 1, (from.getZ() + to.getZ()) / 2 - 1), Blocks.LIGHT.defaultBlockState());
    }
}
