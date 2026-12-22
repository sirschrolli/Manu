package io.github.sirschrolli.kingdomsatwar.client.story;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import java.io.Reader;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

/**
 * Der Erzähler im Spiel: die Stimme (dieselbe wie im Intro) und der Text jeder Zeile. Die Zeilen heißen wie in
 * {@code tools/audio/lines.py} und {@code lines_mehr.py} (z. B. „kingdom“, „fallen_fire“, „boss_ice“, „page_prolog“); ihre Sprechdauer
 * steht in {@code assets/kingdomsatwar/story/narration.json}, die Töne heißen {@code kingdomsatwar:story.<zeile>.<de|en>}.
 *
 * <p>Solange er spricht, tritt die Musik zurück ({@link #duck}, über einen Mixin in der Lautstärke der Musik).
 */
public final class StoryNarration {
    private static final Identifier LOCATION = KingdomsAtWar.id("story/narration.json");
    /** So laut bleibt die Musik, während der Erzähler spricht. */
    private static final float DUCKED = 0.4f;
    /** Was der Erzähler zuletzt gesprochen hat. */
    private static @Nullable SoundInstance speaking;

    private StoryNarration() {}

    /** "de" für deutsche Spiele (auch de_at, de_ch …), sonst "en". */
    public static String language() {
        String selected = Minecraft.getInstance().getLanguageManager().getSelected().toLowerCase(Locale.ROOT);
        return selected.startsWith("de") ? "de" : "en";
    }

    /** Der Text einer Zeile in der Sprache des Spiels. */
    public static Component text(String line) {
        return Component.translatable("story.kingdomsatwar.narration." + line);
    }

    /** Sprechdauer einer Zeile in Sekunden – ohne Aufnahme geschätzt aus der Länge des Textes. */
    public static double duration(String line) {
        if (entry("lines", line) instanceof JsonElement seconds && seconds.isJsonPrimitive()) {
            return seconds.getAsDouble();
        }
        return 1.5 + text(line).getString().length() / 15.0;
    }

    /** Bei den vorgelesenen Seiten der Chronik: wann (Sekunden) jeder Absatz beginnt; leer, wenn es keine Aufnahme gibt. */
    public static double[] marks(String line) {
        if (entry("marks", line) instanceof JsonElement starts && starts.isJsonArray()) {
            return starts.getAsJsonArray().asList().stream().mapToDouble(JsonElement::getAsDouble).toArray();
        }
        return new double[0];
    }

    /** Lässt sich diese Zeile gerade hören (Aufnahme vorhanden, Stimme eingeschaltet)? */
    public static boolean audible(String line) {
        return ModClientConfig.NARRATOR_VOICE.get() && Minecraft.getInstance().getSoundManager().getSoundEvent(sound(line)) != null;
    }

    private static Identifier sound(String line) {
        return KingdomsAtWar.id("story." + line + "." + language());
    }

    /** Spielt die Stimme einer Zeile (falls eingeschaltet und vorhanden); gibt den Ton zurück, um ihn anhalten zu können. */
    public static @Nullable SoundInstance play(String line) {
        if (!audible(line)) {
            return null;
        }
        SoundInstance instance = new SimpleSoundInstance(sound(line), SoundSource.VOICE, 1.0f, 1.0f, SoundInstance.createUnseededRandom(), false, 0,
                SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true);
        Minecraft.getInstance().getSoundManager().play(instance);
        speaking = instance;
        return instance;
    }

    /** Spricht der Erzähler gerade? */
    public static boolean isSpeaking() {
        if (speaking != null && !Minecraft.getInstance().getSoundManager().isActive(speaking)) {
            speaking = null;
        }
        return speaking != null;
    }

    /** Die Lautstärke der Musik: leiser, solange der Erzähler spricht (das Spiel blendet weich hinüber und zurück). */
    public static float duck(float volume) {
        return isSpeaking() ? volume * DUCKED : volume;
    }

    /** Der Eintrag einer Zeile in der Sprache des Spiels. */
    private static @Nullable JsonElement entry(String table, String line) {
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(LOCATION)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            return root.get(table) instanceof JsonObject lines && lines.get(line) instanceof JsonObject languages ? languages.get(language()) : null;
        } catch (Exception e) {
            return null;
        }
    }
}
