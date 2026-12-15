package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MusicToastDisplayState;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.sounds.SoundSource;

/**
 * Nur zur Prüfung der Musik der Welten (4.0.10): Der Zuschauer steht nacheinander in der Oberwelt (am Tag, dann nachts), im
 * Nether, weit draußen im End und in den fünf Welten der Mod. Die Musik läuft ohne Pausen („ständig“); jedes Stück wird nach
 * einigen Sekunden angehalten, damit das nächste kommt. Im Log steht, welches Stück wann lief ("[Music]"), die Bilder zeigen
 * die Anzeige „Jetzt läuft“ mit dem Titel. Mit {@code ALSOFT_CONF} (Ausgabe in eine WAV-Datei) lässt sich mitschneiden, was
 * das Spiel wirklich spielt.
 */
final class MusicShowcase {
    private MusicShowcase() {}

    static void listen(Deque<Step> steps) {
        steps.add(Step.once(minecraft -> {
            for (SoundSource source : SoundSource.values()) {
                minecraft.options.getSoundSourceOptionInstance(source).set(
                        source == SoundSource.MASTER || source == SoundSource.MUSIC ? 1.0 : 0.0);
            }
            minecraft.options.musicToast().set(MusicToastDisplayState.PAUSE_AND_TOAST);
            minecraft.options.musicFrequency().set(MusicManager.MusicFrequency.CONSTANT);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.waitTicks(20));
        steps.add(stop());
        // Oberwelt am Tag: erst das eigene Stück, dann zwei von Minecraft; nachts wieder ein eigenes (das Nachtstück)
        song(steps, "Oberwelt Tag", "music_overworld_day");
        song(steps, "Oberwelt Tag", null);
        song(steps, "Oberwelt Tag", null);
        steps.add(Step.command("time set 18000"));
        song(steps, "Oberwelt Nacht", "music_overworld_night");
        record World(String name, String dimension, String pos, String shot) {}
        for (World world : List.of(
                new World("Nether", "minecraft:the_nether", "0 100 0", "music_nether"),
                new World("End", "minecraft:the_end", "1500 80 1500", "music_end"),
                new World("Schattenwelt", "kingdomsatwar:shadow_world", "0 120 0", "music_shadow_world"),
                new World("Leere", "kingdomsatwar:the_void", "0 120 0", "music_void"),
                new World("Feenreich", "kingdomsatwar:fae_realm", "0 120 0", "music_fae_realm"),
                new World("Urmeer", "kingdomsatwar:urmeer", "0 90 0", "music_urmeer"),
                new World("Abgrund", "kingdomsatwar:the_abyss", "0 120 0", "music_abyss"))) {
            steps.add(Step.command("execute in " + world.dimension() + " run tp @s " + world.pos()));
            steps.add(Step.waitTicks(40));
            steps.add(Step.waitForChunks(300));
            steps.add(stop());
            song(steps, world.name(), world.shot());
            song(steps, world.name(), null);
        }
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Music] Ende {}", System.currentTimeMillis())));
    }

    /** Wartet auf das nächste Stück, schreibt es ins Log (und macht ein Bild mit der Anzeige), lässt es kurz laufen, hält es an. */
    private static void song(Deque<Step> steps, String where, String shot) {
        steps.add(Step.until(() -> Minecraft.getInstance().getMusicManager().getCurrentMusicTranslationKey() != null, 900));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Music] {} {}: {}", where, System.currentTimeMillis(),
                minecraft.getMusicManager().getCurrentMusicTranslationKey())));
        if (shot != null) {
            steps.add(Step.waitTicks(30));
            steps.add(Step.screenshot(shot, true));
            steps.add(Step.waitTicks(70));
        } else {
            steps.add(Step.waitTicks(60));
        }
        // läuft es noch (oder hat eine andere Musik es ersetzt)?
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Music] {} noch: {}", where,
                minecraft.getMusicManager().getCurrentMusicTranslationKey())));
        steps.add(stop());
    }

    private static Step stop() {
        return Step.once(minecraft -> minecraft.getMusicManager().stopPlaying());
    }
}
