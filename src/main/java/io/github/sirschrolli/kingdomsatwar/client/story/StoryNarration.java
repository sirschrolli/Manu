package io.github.sirschrolli.kingdomsatwar.client.story;

import net.minecraft.network.chat.Component;

/**
 * Der Erzähler im Spiel: der Text jeder Zeile und wie lange er zu lesen ist. Er spricht nicht – seine Worte erscheinen als Untertitel, dazu
 * spielt die Musik. Die Zeilen heißen wie in {@code tools/audio/lines.py} und {@code lines_mehr.py} (z. B. „kingdom“, „fallen_fire“, „boss_ice“).
 */
public final class StoryNarration {
    /** So viele Zeichen liest man bequem in einer Sekunde. */
    private static final double READING = 14.0;

    private StoryNarration() {}

    /** Der Text einer Zeile in der Sprache des Spiels. */
    public static Component text(String line) {
        return Component.translatable("story.kingdomsatwar.narration." + line);
    }

    /** So lange (Sekunden) bleibt eine Zeile stehen: Zeit, sie in Ruhe zu lesen. */
    public static double duration(String line) {
        return 2.0 + text(line).getString().length() / READING;
    }
}
