package io.github.sirschrolli.kingdomsatwar.client.intro;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jspecify.annotations.Nullable;

/**
 * Ablauf des Erzähl-Intros aus {@code assets/kingdomsatwar/intro/intro.json}: Musik, Gesamtlänge,
 * Beginn der Titelkarte, Abschnitte und je Sprache die Erzählzeilen mit Startzeit und Dauer.
 * Die Datei erzeugt {@code tools/audio/build_audio.py} passend zu den Tonaufnahmen.
 */
public record IntroScript(Identifier music, double length, double titleCardStart, Map<String, Double> sections,
        Map<String, List<Line>> languages, String fallbackLanguage, @Nullable Song song) {

    public static final Identifier LOCATION = KingdomsAtWar.id("intro/intro.json");

    /** Eine Erzählzeile: Übersetzungsschlüssel des Textes, Ton-Ereignis, Beginn und Dauer in Sekunden. */
    public record Line(String key, Identifier sound, double start, double duration) {
        public double end() {
            return this.start + this.duration;
        }
    }

    /** Eine gesungene Zeile: Übersetzungsschlüssel, Beginn und Ende in Sekunden. */
    public record Verse(String key, double start, double end) {}

    /**
     * Das Lied zum Schluss (seit 1.0 Beta 17): wann der Refrain einsetzt, wie lang ein Takt ist (die Bilder wechseln auf den Schlag) und je
     * Sprache, was gesungen wird und was dazu zu sehen ist. Eine Sprache darf ihre eigene Aufnahme der Musik haben.
     */
    public record Song(double start, double bar, Map<String, List<Verse>> verses, Map<String, List<Scene>> scenes, Map<String, Identifier> music) {}

    /** Ein Bild des Liedes: von wann bis wann (in Takten ab dem Refrain) und auf welchen Schlag es hinausläuft (−1: auf keinen). */
    public record Scene(Kind kind, double from, double to, double hit) {
        /** Der Flug durch die Nacht, die Wacht der Sechs, das Siegel zerbricht, das Licht, der Anflug, das Heer im Morgenrot, der Morgen mit dem Titel. */
        public enum Kind { RIDE, WATCH, BREAK, LIGHT, CHARGE, DAWN, MORNING }
    }

    /** Zeilen in der Sprache des Spielers (z. B. "de_de"), sonst in der Ersatzsprache. */
    public List<Line> linesFor(String language) {
        return this.pick(this.languages, language, List.of());
    }

    /** Was im Refrain gesungen wird. */
    public List<Verse> versesFor(String language) {
        return this.song == null ? List.of() : this.pick(this.song.verses(), language, List.of());
    }

    /** Was zum Refrain zu sehen ist. */
    public List<Scene> scenesFor(String language) {
        return this.song == null ? List.of() : this.pick(this.song.scenes(), language, List.of());
    }

    /** Die Musik in der Sprache des Spielers. */
    public Identifier musicFor(String language) {
        return this.song == null ? this.music : this.pick(this.song.music(), language, this.music);
    }

    private <T> T pick(Map<String, T> byLanguage, String language, T otherwise) {
        String lang = language.toLowerCase(Locale.ROOT);
        if (byLanguage.containsKey(lang)) {
            return byLanguage.get(lang);
        }
        // "de_at", "de_ch" ... bekommen die deutsche Stimme
        for (Map.Entry<String, T> entry : byLanguage.entrySet()) {
            if (entry.getKey().regionMatches(0, lang, 0, 2)) {
                return entry.getValue();
            }
        }
        return byLanguage.getOrDefault(this.fallbackLanguage, otherwise);
    }

    public double section(String name, double fallback) {
        return this.sections.getOrDefault(name, fallback);
    }

    private static Song song(JsonObject json) {
        Map<String, List<Verse>> verses = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("verses").entrySet()) {
            List<Verse> lines = new ArrayList<>();
            for (JsonElement element : entry.getValue().getAsJsonArray()) {
                JsonObject verse = element.getAsJsonObject();
                lines.add(new Verse(verse.get("key").getAsString(), verse.get("start").getAsDouble(), verse.get("end").getAsDouble()));
            }
            verses.put(entry.getKey(), List.copyOf(lines));
        }
        Map<String, List<Scene>> scenes = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("scenes").entrySet()) {
            JsonArray cuts = entry.getValue().getAsJsonArray();
            List<Scene> list = new ArrayList<>();
            for (int i = 0; i < cuts.size(); i++) {
                JsonObject cut = cuts.get(i).getAsJsonObject();
                double to = i + 1 < cuts.size() ? cuts.get(i + 1).getAsJsonObject().get("bar").getAsDouble() : Double.MAX_VALUE;
                list.add(new Scene(Scene.Kind.valueOf(cut.get("scene").getAsString().toUpperCase(Locale.ROOT)), cut.get("bar").getAsDouble(), to,
                        cut.has("hit") ? cut.get("hit").getAsDouble() : -1.0));
            }
            scenes.put(entry.getKey(), List.copyOf(list));
        }
        Map<String, Identifier> music = new HashMap<>();
        if (json.has("music")) {
            json.getAsJsonObject("music").asMap().forEach((language, sound) -> music.put(language, Identifier.parse(sound.getAsString())));
        }
        return new Song(json.get("start").getAsDouble(), json.get("bar").getAsDouble(), Map.copyOf(verses), Map.copyOf(scenes),
                Map.copyOf(music));
    }

    public static @Nullable IntroScript load(ResourceManager resources) {
        try (Reader reader = resources.openAsReader(LOCATION)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            Map<String, Double> sections = new HashMap<>();
            for (JsonElement element : root.getAsJsonArray("sections")) {
                JsonObject section = element.getAsJsonObject();
                sections.put(section.get("name").getAsString(), section.get("start").getAsDouble());
            }
            Map<String, List<Line>> languages = new HashMap<>();
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("languages").entrySet()) {
                List<Line> lines = new ArrayList<>();
                for (JsonElement element : entry.getValue().getAsJsonObject().getAsJsonArray("lines")) {
                    JsonObject line = element.getAsJsonObject();
                    lines.add(new Line(line.get("key").getAsString(), Identifier.parse(line.get("sound").getAsString()),
                            line.get("start").getAsDouble(), line.get("duration").getAsDouble()));
                }
                languages.put(entry.getKey(), List.copyOf(lines));
            }
            return new IntroScript(Identifier.parse(root.get("music").getAsString()), root.get("length").getAsDouble(),
                    root.get("title_card_start").getAsDouble(), Map.copyOf(sections), Map.copyOf(languages),
                    root.has("fallback_language") ? root.get("fallback_language").getAsString() : "en_us",
                    root.has("song") ? song(root.getAsJsonObject("song")) : null);
        } catch (Exception e) {
            KingdomsAtWar.LOGGER.error("Intro konnte nicht geladen werden ({})", LOCATION, e);
            return null;
        }
    }
}
