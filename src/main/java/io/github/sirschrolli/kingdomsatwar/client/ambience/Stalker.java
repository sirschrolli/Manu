package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.sound.Hearing;
import io.github.sirschrolli.kingdomsatwar.client.sound.Trace;
import java.util.ArrayDeque;
import java.util.Iterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.Vec3;

/**
 * Etwas verfolgt einen (seit 2.0): Schritte auf dem Weg, den man selbst gerade gegangen ist, auf demselben Boden, und sie kommen näher. In fremden
 * Welten steht es am Ende dicht hinter einem und atmet. Wer sich umdreht, sieht niemanden – und dann ist auch nichts mehr zu hören.
 */
final class Stalker {
    /** Der eigene Weg: alle paar Schritte eine Stelle, die letzte zuerst. */
    private static final ArrayDeque<Vec3> TRAIL = new ArrayDeque<>();
    private static boolean walking;
    private static boolean breathes;
    private static int left;
    private static int wait;
    private static int behind;

    private Stalker() {}

    static void reset() {
        TRAIL.clear();
        walking = false;
    }

    /** Verstummt sofort. */
    static void vanish() {
        walking = false;
    }

    /** Beginnt, einem zu folgen; {@code breath}: am Ende steht es hinter einem und atmet. {@code false}: Man ist noch nicht weit genug gegangen. */
    static boolean begin(RandomSource random, boolean breath) {
        if (walking || TRAIL.size() < 7) {
            return false;
        }
        walking = true;
        breathes = breath;
        left = 5 + random.nextInt(4) + (breath ? 3 : 0);
        behind = Math.min(TRAIL.size() - 1, 6 + random.nextInt(3) + (breath ? 2 : 0));
        wait = 0;
        return true;
    }

    /** Jeden Tick: merkt sich den Weg und geht ihn nach. */
    static void tick(Scene scene) {
        remember(scene);
        if (!walking || --wait > 0) {
            return;
        }
        if (BiomeAmbience.fight() > 0.25f) {
            walking = false;     // im Kampf soll man hören, was wirklich da ist
            return;
        }
        Vec3 at = null;
        int index = 0;
        Iterator<Vec3> it = TRAIL.iterator();
        while (it.hasNext() && index <= behind) {
            at = it.next();
            index++;
        }
        if (at == null || index <= behind) {
            walking = false;
            return;
        }
        Vec3 way = at.add(0.0, 1.2, 0.0).subtract(scene.ear());
        // umgedreht? Dann ist da niemand
        if (way.normalize().dot(scene.player().getViewVector(1.0f)) > 0.45 || way.length() > 18.0) {
            walking = false;
            return;
        }
        if (left <= 0) {
            walking = false;
            if (breathes) {
                Vec3 look = scene.player().getViewVector(1.0f);
                Vec3 back = new Vec3(-look.x, 0.0, -look.z).normalize();
                SpotVoice.playAt("cave_breath", scene.ear().add(back.scale(1.9)), 0.9f * scene.master(), 0.94f, 0.0f);
            }
            return;
        }
        BlockPos ground = BlockPos.containing(at.x, at.y - 0.2, at.z);
        SoundType floor = scene.level().getBlockState(ground).getSoundType();
        RandomSource random = scene.level().getRandom();
        Hearing.Way heard = Hearing.way(scene.level(), scene.ear(), at.add(0.0, 0.3, 0.0));
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(floor.getStepSound().location(), BiomeAmbience.SOURCE, 0.42f * scene.master() * floor.getVolume(),
                floor.getPitch() * (0.86f + random.nextFloat() * 0.08f), SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.LINEAR,
                heard.from().x, heard.from().y, heard.from().z, false));
        if (BiomeAmbience.DEBUG) {
            KingdomsAtWar.LOGGER.info("[Klang] + Schritt hinter dir, {} Blöcke", Math.round(way.length() * 10.0) / 10.0);
            Trace.sound("step", heard.from(), 0.42f, heard.dull());
        }
        left--;
        // er kommt näher, aber nie ganz heran
        behind = Math.max(2, behind - 1);
        wait = 6 + random.nextInt(3) + (left == 1 ? 14 : 0) + (left == 0 ? 10 : 0);
    }

    private static void remember(Scene scene) {
        Vec3 at = scene.player().position();
        if (scene.player().onGround() && (TRAIL.isEmpty() || TRAIL.getFirst().distanceToSqr(at) > 0.9)) {
            if (!TRAIL.isEmpty() && TRAIL.getFirst().distanceToSqr(at) > 100.0) {
                TRAIL.clear();
            }
            TRAIL.addFirst(at);
            while (TRAIL.size() > 24) {
                TRAIL.removeLast();
            }
        }
    }
}
