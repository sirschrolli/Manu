package io.github.sirschrolli.kingdomsatwar.entity.realm.troop;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerTimes;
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

/**
 * Die Zeiten der Bewegungen der Truppen (seit 2.0), für den Server wie {@link RulerTimes}: je Kampfart (Schwert, Spieß, Bogen …) wie lange
 * jede dauert, wann sie trifft, wie weit die Waffe reicht und wie weit sie ihn vorwärts trägt. Erzeugt von
 * tools/entitygen/rulers/truppen_export.py, gelesen aus {@code assets/kingdomsatwar/troop/times.json}.
 */
public final class TroopTimes {
    private static final Map<String, RulerTimes.Table> ALL = read();

    private TroopTimes() {}

    /** Die Bewegungen einer Kampfart (sword, long, great, halberd, pike, axes, bow, xbow, pot, heal, drum, banner, staff, knives, scout, rider, riderbow). */
    public static RulerTimes.Table of(String kind) {
        RulerTimes.Table table = ALL.get(kind);
        if (table == null) {
            throw new IllegalArgumentException("unbekannte Kampfart: " + kind);
        }
        return table;
    }

    public static java.util.Set<String> kinds() {
        return ALL.keySet();
    }

    private static Map<String, RulerTimes.Table> read() {
        JsonObject data;
        try (InputStream raw = TroopTimes.class.getResourceAsStream("/assets/kingdomsatwar/troop/times.json")) {
            if (raw == null) {
                throw new IOException("fehlt: troop/times.json");
            }
            data = JsonParser.parseReader(new InputStreamReader(raw, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        Map<String, RulerTimes.Table> all = new HashMap<>();
        data.entrySet().forEach(kind -> {
            List<RulerTimes.Move> moves = new ArrayList<>();
            Map<String, Integer> index = new LinkedHashMap<>();
            kind.getValue().getAsJsonObject().entrySet().forEach(e -> {
                JsonObject m = e.getValue().getAsJsonObject();
                Map<String, float[]> marks = new HashMap<>();
                m.getAsJsonObject("marks").entrySet().forEach(mark -> marks.put(mark.getKey(), numbers(mark.getValue().getAsJsonArray())));
                index.put(e.getKey(), moves.size());
                moves.add(new RulerTimes.Move(e.getKey(), m.get("t").getAsFloat(), m.get("loop").getAsBoolean(), m.get("stride").getAsFloat(), Map.copyOf(marks),
                        numbers(m.getAsJsonArray("adv"))));
            });
            all.put(kind.getKey(), new RulerTimes.Table(List.copyOf(moves), index));
        });
        return Map.copyOf(all);
    }

    private static float[] numbers(JsonArray array) {
        float[] out = new float[array.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = array.get(i).getAsFloat();
        }
        return out;
    }
}
