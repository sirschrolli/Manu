package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.shadow.ShadowBiomes;
import io.github.sirschrolli.kingdomsatwar.world.ambience.PlantTone;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Realm;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Im Feenreich (und auf den Glimmerwiesen der Schattenwelt) läuten die Blumen und brummen die Pilze, an denen man vorbeigeht ({@link PlantTone}, seit 2.0). */
final class Plants {
    /** Wann welche Pflanze zuletzt geklungen hat. */
    private static final Long2IntOpenHashMap RUNG = new Long2IntOpenHashMap();
    private static int next;
    /** Wie dicht es gerade klingt (0 bis 1): Wer durch ein Blumenfeld läuft, hört ein leises Perlen, kein Glockenspiel. */
    private static float busy;

    private Plants() {}

    static void reset() {
        RUNG.clear();
        next = 0;
        busy = 0.0f;
    }

    static void tick(Scene scene) {
        busy = Math.max(0.0f, busy - 0.012f);
        if (scene.ticks() < next || scene.water() > 0.5f || scene.realm() != Realm.FAE && !scene.level().getBiome(scene.player().blockPosition()).is(ShadowBiomes.GLIMMER_MEADOWS)) {
            return;
        }
        Vec3 speed = scene.player().getDeltaMovement();
        if (speed.x * speed.x + speed.z * speed.z < 0.002) {
            return;
        }
        if (RUNG.size() > 400) {
            RUNG.clear();
        }
        Vec3 feet = scene.player().position();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = 0; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    pos.set(Mth.floor(feet.x) + dx, Mth.floor(feet.y) + dy, Mth.floor(feet.z) + dz);
                    double ax = pos.getX() + 0.5 - feet.x;
                    double az = pos.getZ() + 0.5 - feet.z;
                    if (ax * ax + az * az > 1.7) {
                        continue;
                    }
                    PlantTone tone = PlantTone.of(scene.level().getBlockState(pos));
                    long key = pos.asLong();
                    if (tone == null || RUNG.containsKey(key) && scene.ticks() - RUNG.get(key) < 70) {
                        continue;
                    }
                    RUNG.put(key, scene.ticks());
                    next = scene.ticks() + 4 + Math.round(busy * 7.0f) + scene.level().getRandom().nextInt(3);
                    SpotVoice.exactly(tone.sound(), new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5), (0.5f - 0.2f * busy) * scene.master(), PlantTone.pitch(pos));
                    busy = Math.min(1.0f, busy + 0.22f);
                    return;
                }
            }
        }
    }
}
