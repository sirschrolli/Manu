package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Was die Truppen der Reiche tragen können (seit 2.0): alle Stücke des Kleiderschranks mit ihren Knochen, was jede Rolle trägt und woraus sie
 * wählt, die Tonleitern der kodierten Texturen. Steht in {@code assets/kingdomsatwar/troop/troops.json} (erzeugt von
 * tools/entitygen/rulers/truppen_export.py).
 */
final class TroopData {
    record Face(boolean female, int old) {}

    /** Ein Hauptmann einer Räuberbande, Stück für Stück. */
    record Chief(List<String> wear, String face, String hair, String beard, List<String> scars, int people, String palette) {}

    /** Eine Rolle: was sie immer trägt, woraus sie je Zeile eines wählt (mit „+“ verbunden: was zusammengehört), und ihre Kampfart. */
    record Outfit(List<String> wear, List<List<String>> pick, String moves) {}

    /** Die Tonleitern in der Reihenfolge ihrer Nummern in den kodierten Texturen. */
    static final List<String> KEYS;
    /** Je Tonleiter, unter der gewählt wird, die Tabelle, aus der sie kommt. */
    static final Map<String, String> KIND;
    static final Map<String, Map<String, int[]>> RAMPS;
    static final Map<String, int[]> FIXED;
    /** Haut, Haar und Augen, die zusammengehören. */
    static final List<List<String>> PEOPLE;
    static final Map<String, List<String>> GEAR;
    static final Map<String, List<String>> FOLK;
    /** Kleine Teile, die in der Ferne verschwinden. */
    static final List<String> FINE;
    /** Teile, die sonst nie zu sehen sind, nur wenn eine Bewegung (oder der Zustand der Waffe) es sagt. */
    static final List<String> SHOWN;
    static final Map<String, Face> FACES;
    static final List<String> HAIR;
    static final List<String> BEARD;
    static final Map<String, Outfit> ROLES;
    static final Map<String, List<String>> GUARDS;
    static final Set<String> COVERS_TOP;
    static final Set<String> COVERS_HAIR;
    static final Set<String> COVERS_FACE;
    static final Set<String> CLOSED;
    /** Alle wählbaren Knochen beider Modelle in fester Reihenfolge: So genügt für jedes Aussehen eine Liste von Ja und Nein. */
    static final List<String> GEAR_BONES;
    static final List<String> FOLK_BONES;
    /** Was nur die eigenen Soldaten tragen (drittes Modell, own.json), ihre Aufmachungen, und wie ihre Rangzeichen heißen. */
    static final Map<String, List<String>> OWN;
    static final List<String> OWN_BONES;
    static final List<String> OWN_FINE;
    static final Map<String, Outfit> SOLDIERS;
    static final List<String> RANKS;
    /** Über diesen Wämsern liegt die Schärpe weiter außen. */
    static final Set<String> WIDE;
    /** Was nur Räuber und Piraten tragen (viertes Modell, rogue.json), ihre Aufmachungen und Farben. */
    static final Map<String, List<String>> ROGUE;
    static final List<String> ROGUE_BONES;
    static final List<String> ROGUE_FINE;
    static final Map<String, Outfit> ROGUES;
    static final Map<String, Map<String, String>> PALETTES;
    /** Die Hauptleute der gesuchten Banden: je Gesicht einer, mit festem Aussehen (wie auf dem Steckbrief). */
    static final List<Chief> CHIEFS;
    /** Was die Leute im Alltag tragen und womit sie arbeiten (civil.json): Aufmachungen ({@code beruf_m}, {@code beruf_f}), Farbkästen je Beruf, Handgriffe. */
    static final Map<String, List<String>> CIVIL;
    static final List<String> CIVIL_BONES;
    static final List<String> CIVIL_FINE;
    static final Map<String, Outfit> CIVILS;
    static final Map<String, List<String>> COLORS;
    static final Map<String, Work> WORK;
    /** Wer auch beim Gehen und Warten seinen Stab bei sich hat. */
    static final Set<String> STAFF;
    /** Wer immer graues Haar hat. */
    static final Set<String> OLD;
    /** Wer noch ein Kind ist: kein Bart, keine Falten, der Kopf etwas größer. */
    static final Set<String> YOUNG;
    /** Die Gesichter der Leute im Alltag ({@code m}, {@code f}). */
    static final Map<String, List<String>> CIVIL_FACES;
    /** Was nur die Kämpfer der Großen Arena und ihr Meister tragen (arena.json), und wie jeder von ihnen aussieht. */
    static final Map<String, List<String>> ARENA;
    static final List<String> ARENA_BONES;
    static final List<String> ARENA_FINE;
    static final List<String> ARENA_SHOWN;
    static final Map<String, Chief> FIGHTERS;

    /** Das Gerät ({@code null}: er hält den Gegenstand selbst; leer: nichts), die Haltung bei der Arbeit und der Handgriff. */
    record Work(@Nullable String tool, @Nullable String stance, String stroke) {}

    static {
        JsonObject data = file("troops");
        KEYS = strings(data.getAsJsonArray("keys"));
        Map<String, String> kind = new HashMap<>();
        data.getAsJsonObject("choices").entrySet().forEach(e -> kind.put(e.getKey(), e.getValue().getAsString()));
        KIND = Map.copyOf(kind);
        Map<String, Map<String, int[]>> ramps = new HashMap<>();
        data.getAsJsonObject("ramps").entrySet().forEach(e -> ramps.put(e.getKey(), ramps(e.getValue().getAsJsonObject())));
        RAMPS = Map.copyOf(ramps);
        FIXED = ramps(data.getAsJsonObject("fixed"));
        List<List<String>> people = new ArrayList<>();
        data.getAsJsonArray("people").forEach(p -> people.add(strings(p.getAsJsonArray())));
        PEOPLE = List.copyOf(people);
        GEAR = pieces(data.getAsJsonObject("gear"));
        FOLK = pieces(data.getAsJsonObject("folk"));
        FINE = strings(data.getAsJsonArray("fine"));
        SHOWN = strings(data.getAsJsonArray("shown"));
        Map<String, Face> faces = new LinkedHashMap<>();
        data.getAsJsonObject("faces").entrySet().forEach(e -> faces.put(e.getKey(), new Face(e.getValue().getAsJsonObject().get("female").getAsBoolean(),
                e.getValue().getAsJsonObject().get("old").getAsInt())));
        FACES = faces;
        HAIR = strings(data.getAsJsonArray("hair"));
        BEARD = strings(data.getAsJsonArray("beard"));
        ROLES = roles(data.getAsJsonObject("roles"));
        GUARDS = pieces(data.getAsJsonObject("guards"));
        JsonObject rogue = file("rogue");
        JsonObject civil = file("civil");
        JsonObject arena = file("arena");
        COVERS_TOP = all("coversTop", data, rogue, civil, arena);
        COVERS_HAIR = all("coversHair", data, rogue, civil, arena);
        COVERS_FACE = all("coversFace", data, rogue, civil, arena);
        CLOSED = Set.copyOf(strings(data.getAsJsonArray("closed")));
        GEAR_BONES = bones(GEAR, List.of());
        FOLK_BONES = bones(FOLK, HAIR);
        JsonObject own = file("own");
        OWN = pieces(own.getAsJsonObject("own"));
        OWN_BONES = bones(OWN, List.of());
        OWN_FINE = strings(own.getAsJsonArray("fine"));
        SOLDIERS = roles(own.getAsJsonObject("roles"));
        RANKS = strings(own.getAsJsonArray("ranks"));
        WIDE = Set.copyOf(strings(own.getAsJsonArray("wide")));
        ROGUE = pieces(rogue.getAsJsonObject("rogue"));
        ROGUE_BONES = bones(ROGUE, List.of());
        ROGUE_FINE = strings(rogue.getAsJsonArray("fine"));
        ROGUES = roles(rogue.getAsJsonObject("roles"));
        Map<String, Map<String, String>> palettes = new HashMap<>();
        for (JsonObject source : List.of(rogue, civil, arena)) {
            source.getAsJsonObject("palettes").entrySet().forEach(e -> {
                Map<String, String> palette = new HashMap<>();
                e.getValue().getAsJsonObject().entrySet().forEach(c -> palette.put(c.getKey(), c.getValue().getAsString()));
                palettes.put(e.getKey(), Map.copyOf(palette));
            });
        }
        PALETTES = Map.copyOf(palettes);
        CIVIL = pieces(civil.getAsJsonObject("civil"));
        CIVIL_BONES = bones(CIVIL, List.of());
        CIVIL_FINE = strings(civil.getAsJsonArray("fine"));
        CIVILS = roles(civil.getAsJsonObject("roles"));
        COLORS = pieces(civil.getAsJsonObject("colors"));
        Map<String, Work> work = new HashMap<>();
        civil.getAsJsonObject("work").entrySet().forEach(e -> {
            JsonObject w = e.getValue().getAsJsonObject();
            String tool = w.get("tool").isJsonNull() ? null : w.get("tool").getAsString();
            work.put(e.getKey(), new Work("-".equals(tool) ? "" : tool, w.get("stance").isJsonNull() ? null : w.get("stance").getAsString(), w.get("stroke").getAsString()));
        });
        WORK = Map.copyOf(work);
        STAFF = Set.copyOf(strings(civil.getAsJsonArray("staff")));
        OLD = civil.has("old") ? Set.copyOf(strings(civil.getAsJsonArray("old"))) : Set.of();
        YOUNG = civil.has("young") ? Set.copyOf(strings(civil.getAsJsonArray("young"))) : Set.of();
        CIVIL_FACES = pieces(civil.getAsJsonObject("faces"));
        ARENA = pieces(arena.getAsJsonObject("arena"));
        ARENA_SHOWN = strings(arena.getAsJsonArray("shown"));
        ARENA_BONES = bones(ARENA, ARENA_SHOWN);
        ARENA_FINE = strings(arena.getAsJsonArray("fine"));
        Map<String, Chief> fighters = new LinkedHashMap<>();
        arena.getAsJsonObject("fighters").entrySet().forEach(e -> {
            JsonObject c = e.getValue().getAsJsonObject();
            fighters.put(e.getKey(), new Chief(strings(c.getAsJsonArray("wear")), c.get("face").getAsString(), c.get("hair").getAsString(), c.get("beard").getAsString(),
                    strings(c.getAsJsonArray("scars")), c.get("people").getAsInt(), "arena_" + e.getKey()));
        });
        FIGHTERS = fighters;
        List<Chief> chiefs = new ArrayList<>();
        rogue.getAsJsonArray("captains").forEach(e -> {
            JsonObject c = e.getAsJsonObject();
            chiefs.add(new Chief(strings(c.getAsJsonArray("wear")), c.get("face").getAsString(), c.get("hair").getAsString(), c.get("beard").getAsString(), strings(c.getAsJsonArray("scars")),
                    c.get("people").getAsInt(), c.get("palette").getAsString()));
        });
        CHIEFS = List.copyOf(chiefs);
    }

    private static Set<String> all(String key, JsonObject... sources) {
        Set<String> all = new java.util.HashSet<>();
        for (JsonObject source : sources) {
            all.addAll(strings(source.getAsJsonArray(key)));
        }
        return Set.copyOf(all);
    }

    private TroopData() {}

    private static JsonObject file(String name) {
        try (InputStream raw = TroopData.class.getResourceAsStream("/assets/kingdomsatwar/troop/" + name + ".json")) {
            if (raw == null) {
                throw new IOException("fehlt: troop/" + name + ".json");
            }
            return JsonParser.parseReader(new InputStreamReader(raw, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private static Map<String, Outfit> roles(JsonObject table) {
        Map<String, Outfit> roles = new HashMap<>();
        table.entrySet().forEach(e -> {
            JsonObject role = e.getValue().getAsJsonObject();
            List<List<String>> pick = new ArrayList<>();
            role.getAsJsonArray("pick").forEach(row -> pick.add(strings(row.getAsJsonArray())));
            roles.put(e.getKey(), new Outfit(strings(role.getAsJsonArray("wear")), List.copyOf(pick), role.get("moves").getAsString()));
        });
        return Map.copyOf(roles);
    }

    /** Alle Knochen der Stücke; dazu beim Haar der obere Teil, der unter Mützen verschwindet. */
    private static List<String> bones(Map<String, List<String>> pieces, List<String> hair) {
        List<String> out = new ArrayList<>();
        pieces.values().forEach(out::addAll);
        hair.stream().filter(h -> !h.equals("bald")).forEach(h -> out.add("hair_" + h + "_top"));
        return List.copyOf(out);
    }

    private static Map<String, List<String>> pieces(JsonObject table) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        table.entrySet().forEach(e -> out.put(e.getKey(), strings(e.getValue().getAsJsonArray())));
        return out;
    }

    private static List<String> strings(JsonArray array) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : array) {
            out.add(e.getAsString());
        }
        return List.copyOf(out);
    }

    private static Map<String, int[]> ramps(JsonObject table) {
        Map<String, int[]> out = new HashMap<>();
        table.entrySet().forEach(e -> {
            JsonArray stops = e.getValue().getAsJsonArray();
            int[] ramp = new int[stops.size()];
            for (int i = 0; i < ramp.length; i++) {
                ramp[i] = Integer.parseInt(stops.get(i).getAsString().substring(1), 16);
            }
            out.put(e.getKey(), ramp);
        });
        return Map.copyOf(out);
    }

    /** Eine Tonleiter nach ihrem Namen in der Textur und der Wahl ({@code null}: fest). */
    static int[] ramp(String key, Map<String, String> chosen) {
        String choice = chosen.get(key);
        if (choice != null) {
            int[] ramp = RAMPS.get(KIND.get(key)).get(choice);
            if (ramp == null) {
                ramp = RAMPS.get("cloth").get(choice);                                         // Räuber tragen auch dort Erdtöne, wo Reiche ihre Farben haben
            }
            if (ramp != null) {
                return ramp;
            }
        }
        int[] fixed = FIXED.get(key);
        return fixed != null ? fixed : FIXED.get("under");
    }
}
