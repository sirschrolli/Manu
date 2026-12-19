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

    /**
     * Die Musik der Kämpfe (4.0.11), ohne echte Bosse: Leisten erscheinen in der Anzeige wie vom Server geschickt – ein Drache
     * (bei 90 %, dann 40 %: die zweite Stufe; wieder 60 %: sie bleibt), sein Fall (5 %, die Leiste verschwindet: Stille und der
     * Siegesklang), ein Mini-Boss (Malachor), der Herrscher eines Reichs und Schrolli (der seine eigene Musik behält). Im Log
     * ("[Music]") steht jeweils, was spielt.
     */
    static void battle(Deque<Step> steps) {
        steps.add(Step.once(minecraft -> {
            for (SoundSource source : SoundSource.values()) {
                minecraft.options.getSoundSourceOptionInstance(source).set(
                        source == SoundSource.MASTER || source == SoundSource.MUSIC ? 1.0 : 0.0);
            }
            minecraft.options.musicToast().set(MusicToastDisplayState.PAUSE_AND_TOAST);
            minecraft.options.musicFrequency().set(MusicManager.MusicFrequency.DEFAULT);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.waitTicks(20));
        steps.add(stop());
        net.minecraft.world.BossEvent dragon = bar("boss.kingdomsatwar.fire", 0.9f);
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getBossOverlay().update(
                net.minecraft.network.protocol.game.ClientboundBossEventPacket.createAddPacket(dragon))));
        steps.add(Step.until(() -> Minecraft.getInstance().getMusicManager().getCurrentMusicTranslationKey() != null, 200));
        log(steps, "Drache 90 %");
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("music_battle_dragon", true));
        progress(steps, dragon, 0.4f);
        steps.add(Step.waitTicks(40));
        log(steps, "Drache 40 %");
        progress(steps, dragon, 0.6f);
        steps.add(Step.waitTicks(40));
        log(steps, "Drache wieder 60 %");
        progress(steps, dragon, 0.05f);
        steps.add(Step.waitTicks(20));
        remove(steps, dragon);
        steps.add(Step.waitTicks(5));
        log(steps, "Drache gefallen");
        steps.add(Step.waitTicks(200));
        record Kampf(String key, Object arg, String name) {}
        for (Kampf kampf : List.of(new Kampf("boss.kingdomsatwar.necromancer.named", "Malachor", "Malachor (Mini-Boss)"),
                new Kampf("entity.kingdomsatwar.realm_warrior.of", "Herrscher", "Herrscher eines Reichs"),
                new Kampf("boss.kingdomsatwar.schrolli", null, "Schrolli (eigene Musik)"))) {
            steps.add(stop());
            net.minecraft.world.BossEvent event = kampf.arg() == null ? bar(kampf.key(), 0.9f)
                    : bar(net.minecraft.network.chat.Component.translatable(kampf.key(), kampf.arg(), "Reich"), 0.9f);
            steps.add(Step.once(minecraft -> minecraft.gui.hud.getBossOverlay().update(
                    net.minecraft.network.protocol.game.ClientboundBossEventPacket.createAddPacket(event))));
            steps.add(Step.waitTicks(60));
            log(steps, kampf.name());
            remove(steps, event);
            steps.add(Step.waitTicks(5));
            log(steps, kampf.name() + " fort (80 %, kein Sieg)");
        }
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Music] Ende {}", System.currentTimeMillis())));
    }

    private static net.minecraft.world.BossEvent bar(String key, float progress) {
        return bar(net.minecraft.network.chat.Component.translatable(key), progress);
    }

    private static net.minecraft.world.BossEvent bar(net.minecraft.network.chat.Component name, float progress) {
        net.minecraft.world.BossEvent event = new net.minecraft.world.BossEvent(java.util.UUID.randomUUID(), name,
                net.minecraft.world.BossEvent.BossBarColor.RED, net.minecraft.world.BossEvent.BossBarOverlay.NOTCHED_10) {};
        event.setProgress(progress);
        return event;
    }

    private static void progress(Deque<Step> steps, net.minecraft.world.BossEvent event, float progress) {
        steps.add(Step.once(minecraft -> {
            event.setProgress(progress);
            minecraft.gui.hud.getBossOverlay().update(
                    net.minecraft.network.protocol.game.ClientboundBossEventPacket.createUpdateProgressPacket(event));
        }));
    }

    private static void remove(Deque<Step> steps, net.minecraft.world.BossEvent event) {
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getBossOverlay().update(
                net.minecraft.network.protocol.game.ClientboundBossEventPacket.createRemovePacket(event.getId()))));
    }

    private static void log(Deque<Step> steps, String what) {
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Music] {} {}: {}", what, System.currentTimeMillis(),
                minecraft.getMusicManager().getCurrentMusicTranslationKey())));
    }
}
