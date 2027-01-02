package io.github.sirschrolli.kingdomsatwar.client.sound;

import com.mojang.blaze3d.audio.SoundBuffer;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.mixin.client.SoundBufferAccess;
import io.github.sirschrolli.kingdomsatwar.mixin.client.SoundEngineAccess;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.resources.Identifier;

/**
 * Vergisst Umgebungsklänge, die lange nicht mehr zu hören waren (seit 2.0). Minecraft behält jede einmal gehörte Aufnahme entpackt im Speicher, bis man es
 * beendet – eine Schleife sind drei bis vier Megabyte. Wer einen Abend lang durch alle Biome und Welten zieht, sammelte so mehrere hundert Megabyte an.
 * Was wieder gebraucht wird, lädt Minecraft einfach neu, bevor es klingt.
 */
final class SoundMemory {
    private static final int EVERY = 40;
    /** So viele Ticks bleibt eine Aufnahme liegen, nachdem sie zuletzt klang. */
    private static final int KEEP = Trace.ON ? 400 : 20 * 60 * 4;
    private static final Object2IntOpenHashMap<Identifier> HEARD = new Object2IntOpenHashMap<>();
    private static int ticks;

    private SoundMemory() {}

    static void tick(SoundEngine engine) {
        if (++ticks % EVERY != 0) {
            return;
        }
        SoundEngineAccess access = (SoundEngineAccess) engine;
        Map<Identifier, CompletableFuture<SoundBuffer>> cache = ((SoundBufferAccess) access.kingdomsatwar$buffers()).kingdomsatwar$cache();
        // was gerade spielt, hängt an einem Kanal und darf nicht verschwinden
        Set<Identifier> playing = new HashSet<>();
        for (SoundInstance sound : access.kingdomsatwar$channels().keySet()) {
            Sound file = sound.getSound();
            if (file != null) {
                playing.add(file.getPath());
            }
        }
        HEARD.keySet().retainAll(cache.keySet());
        List<SoundBuffer> old = new ArrayList<>();
        Iterator<Map.Entry<Identifier, CompletableFuture<SoundBuffer>>> all = cache.entrySet().iterator();
        while (all.hasNext()) {
            Map.Entry<Identifier, CompletableFuture<SoundBuffer>> entry = all.next();
            Identifier file = entry.getKey();
            if (!file.getNamespace().equals(KingdomsAtWar.MODID) || !file.getPath().startsWith("sounds/ambient/")) {
                continue;
            }
            if (playing.contains(file) || !HEARD.containsKey(file)) {
                HEARD.put(file, ticks);
            } else if (ticks - HEARD.getInt(file) > KEEP && entry.getValue().isDone() && !entry.getValue().isCompletedExceptionally()) {
                old.add(entry.getValue().join());
                HEARD.removeInt(file);
                all.remove();
            }
        }
        if (!old.isEmpty()) {
            // im Klang-Thread, nach allem, was dort noch ansteht: Der Kanal, an dem die Aufnahme zuletzt hing, ist dann schon frei
            access.kingdomsatwar$executor().execute(() -> old.forEach(SoundBuffer::discardAlBuffer));
            if (Trace.ON) {
                long bytes = old.stream().mapToLong(SoundBuffer::size).sum();
                KingdomsAtWar.LOGGER.info("[Klang] {} Aufnahmen vergessen, {} MB frei, {} liegen noch da", old.size(), Math.round(bytes / 1.0e5) / 10.0, HEARD.size());
            }
        }
    }
}
