package io.github.sirschrolli.kingdomsatwar.entity.realm.ruler;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Die Zeiten der Bewegungen der Herrscher (seit 2.0), für den Server: wie lange jede dauert, wann sie trifft und wie weit sie ihn dabei
 * vorwärts trägt. Die Bewegungen selbst (für das Bild) stehen in assets/kingdomsatwar/ruler.
 *
 * <p>ERZEUGT von tools/generate_entities.py (tools/entitygen/rulers/export.py) – nicht von Hand ändern.
 */
public final class RulerTimes {
    /**
     * Eine Bewegung. {@code marks}: Augenblicke in Ticks ("hit" Treffer, "dash" Satz, "jump" Absprung, "order" Befehl, "break" die Rüstung
     * bricht …) und als "reach" je Treffer, wie weit die Klinge reicht (Blöcke, unvergrößert); {@code advance}: Weg nach vorn in Blöcken am
     * Ende jedes Ticks (leer: bleibt stehen); {@code stride}: Blöcke je Doppelschritt.
     */
    public record Move(String name, float ticks, boolean loop, float stride, Map<String, float[]> marks, float[] advance) {
        private static final float[] NONE = {};

        public float[] at(String mark) {
            return this.marks.getOrDefault(mark, NONE);
        }

        public int length() {
            return (int) Math.ceil(this.ticks);
        }

        /** Weg nach vorn (Blöcke) in diesem Tick (0 = erster). */
        public float step(int tick) {
            return tick >= 0 && tick + 1 < this.advance.length ? this.advance[tick + 1] - this.advance[tick] : 0.0F;
        }
    }

    /** Die Bewegungen eines Herrschers: nach Nummer (für die Übertragung) und nach Name. */
    public record Table(List<Move> moves, Map<String, Integer> index) {
        public int number(String name) {
            return this.index.getOrDefault(name, -1);
        }

        public Move get(String name) {
            int i = this.number(name);
            if (i < 0) {
                throw new IllegalArgumentException("unbekannte Bewegung: " + name);
            }
            return this.moves.get(i);
        }

        public boolean has(String name) {
            return this.index.containsKey(name);
        }
    }

    private static final Map<String, Table> ALL = new LinkedHashMap<>();

    static {
        ALL.put("harald", index(harald()));
        ALL.put("morwen", index(morwen()));
        ALL.put("kasimir", index(kasimir()));
        ALL.put("ansgar", index(ansgar()));
    }

    private RulerTimes() {}

    public static Table of(String ruler) {
        return ALL.get(ruler);
    }

    public static java.util.Set<String> rulers() {
        return ALL.keySet();
    }

    private static Table index(List<Move> moves) {
        Map<String, Integer> index = new LinkedHashMap<>();
        for (int i = 0; i < moves.size(); i++) {
            index.put(moves.get(i).name(), i);
        }
        return new Table(moves, index);
    }

    private static List<Move> harald() {
        return List.of(
                new Move("steht", 64F, true, 0F, Map.of(), new float[] {}),
                new Move("steht2", 44F, true, 0F, Map.of(), new float[] {}),
                new Move("geht", 26F, true, 1.875F, Map.of(), new float[] {}),
                new Move("geht2", 22F, true, 2F, Map.of(), new float[] {}),
                new Move("weicht", 26F, true, 1.375F, Map.of(), new float[] {}),
                new Move("weicht2", 24F, true, 1.375F, Map.of(), new float[] {}),
                new Move("links", 28F, true, 1.25F, Map.of(), new float[] {}),
                new Move("links2", 26F, true, 1.25F, Map.of(), new float[] {}),
                new Move("rechts", 28F, true, 1.25F, Map.of(), new float[] {}),
                new Move("rechts2", 26F, true, 1.25F, Map.of(), new float[] {}),
                new Move("wall", 40F, true, 0F, Map.of(), new float[] {}),
                new Move("sturm", 13F, true, 2.875F, Map.of(), new float[] {}),
                new Move("rennt2", 13F, true, 2.875F, Map.of(), new float[] {}),
                new Move("hieb", 33F, false, 0F, Map.of("hit", new float[] {14.4F}, "reach", new float[] {2.136F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.009F, 0.041F, 0.093F, 0.154F, 0.205F, 0.238F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F}),
                new Move("rueckhand", 28.5F, false, 0F, Map.of("hit", new float[] {13.1F}, "reach", new float[] {1.703F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.003F, 0.028F, 0.081F, 0.155F, 0.227F, 0.28F, 0.308F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F}),
                new Move("beben", 46F, false, 0F, Map.of("hit", new float[] {20.8F}, "reach", new float[] {2.434F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.016F, 0.07F, 0.155F, 0.238F, 0.292F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F}),
                new Move("schildstoss", 25F, false, 0F, Map.of("hit", new float[] {10.4F}, "reach", new float[] {1.331F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.169F, 0.681F, 1.184F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.379F, 1.388F, 1.402F, 1.419F, 1.438F, 1.456F, 1.473F, 1.487F, 1.496F, 1.5F}),
                new Move("konter", 23F, false, 0F, Map.of("hit", new float[] {7F}, "reach", new float[] {2.127F}), new float[] {0F, 0F, 0F, 0F, 0F, 0.02F, 0.084F, 0.186F, 0.285F, 0.35F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F}),
                new Move("dreischlag", 67.5F, false, 0F, Map.of("hit", new float[] {13.1F, 26.1F, 42.3F}, "reach", new float[] {2.088F, 1.574F, 2.271F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.005F, 0.044F, 0.13F, 0.248F, 0.364F, 0.448F, 0.492F, 0.505F, 0.539F, 0.594F, 0.656F, 0.711F, 0.745F, 0.755F, 0.794F, 0.88F, 0.998F, 1.114F, 1.198F, 1.242F, 1.251F, 1.262F, 1.279F, 1.301F, 1.324F, 1.346F, 1.363F, 1.374F, 1.381F, 1.436F, 1.552F, 1.693F, 1.806F, 1.865F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F}),
                new Move("wirbel", 85F, false, 0F, Map.of("hit", new float[] {23F, 28.4F, 33.8F, 39.2F, 44.6F, 50F}, "reach", new float[] {2.04F, 2.046F, 1.98F, 1.959F, 1.959F, 1.959F}), new float[] {}),
                new Move("sprung", 52F, false, 0F, Map.of("hit", new float[] {23.2F}, "jump", new float[] {8F}, "reach", new float[] {2.293F}), new float[] {}),
                new Move("erdspalter", 39F, false, 0F, Map.of("hit", new float[] {18.4F}, "reach", new float[] {2.376F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.011F, 0.046F, 0.107F, 0.186F, 0.263F, 0.323F, 0.36F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F}),
                new Move("befehl", 34F, false, 0F, Map.of("order", new float[] {18F}), new float[] {}),
                new Move("befehl2", 34F, false, 0F, Map.of("order", new float[] {18F}), new float[] {}),
                new Move("bruch", 57F, false, 0F, Map.of("break", new float[] {33F}), new float[] {}),
                new Move("taumelt", 32F, false, 0F, Map.of(), new float[] {0F, -0.218F, -0.38F, -0.488F, -0.546F, -0.562F, -0.576F, -0.611F, -0.661F, -0.719F, -0.776F, -0.826F, -0.862F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F}),
                new Move("kniet_nieder", 24F, false, 0F, Map.of(), new float[] {}),
                new Move("kniet", 56F, true, 0F, Map.of(), new float[] {}),
                new Move("steht_auf", 28F, false, 0F, Map.of(), new float[] {}),
                new Move("faellt", 49F, false, 0F, Map.of(), new float[] {0F, -0.09F, -0.163F, -0.221F, -0.264F, -0.293F, -0.308F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F}),
                new Move("sitzt", 80F, true, 0F, Map.of(), new float[] {}),
                new Move("erhebt", 36F, false, 0F, Map.of("rise", new float[] {12F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.035F, 0.13F, 0.27F, 0.44F, 0.625F, 0.81F, 0.98F, 1.12F, 1.215F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F}));
    }

    private static List<Move> morwen() {
        return List.of(
                new Move("steht", 70F, true, 0F, Map.of(), new float[] {}),
                new Move("steht2", 40F, true, 0F, Map.of(), new float[] {}),
                new Move("geht", 22F, true, 1.688F, Map.of(), new float[] {}),
                new Move("weicht", 22F, true, 1.375F, Map.of(), new float[] {}),
                new Move("links", 22F, true, 1.312F, Map.of(), new float[] {}),
                new Move("rechts", 22F, true, 1.312F, Map.of(), new float[] {}),
                new Move("rennt", 12F, true, 2.75F, Map.of(), new float[] {}),
                new Move("geht2", 22F, true, 1.688F, Map.of(), new float[] {}),
                new Move("weicht2", 22F, true, 1.375F, Map.of(), new float[] {}),
                new Move("links2", 22F, true, 1.312F, Map.of(), new float[] {}),
                new Move("rechts2", 22F, true, 1.312F, Map.of(), new float[] {}),
                new Move("rennt2", 12F, true, 2.75F, Map.of(), new float[] {}),
                new Move("maehen", 28.5F, false, 0F, Map.of("hit", new float[] {13F}, "reach", new float[] {2.219F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.003F, 0.028F, 0.081F, 0.155F, 0.227F, 0.28F, 0.308F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F}),
                new Move("gegenschwung", 26F, false, 0F, Map.of("hit", new float[] {11.5F}, "reach", new float[] {2.333F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.012F, 0.051F, 0.117F, 0.193F, 0.257F, 0.297F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F}),
                new Move("haken", 31F, false, 0F, Map.of("hook", new float[] {15F}, "pull", new float[] {17.5F}, "reach", new float[] {2.137F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.02F, 0.084F, 0.186F, 0.285F, 0.35F, 0.375F, 0.375F, 0.375F, 0.356F, 0.293F, 0.209F, 0.148F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F}),
                new Move("rabenflug", 31F, false, 0F, Map.of("dash", new float[] {7F}, "hit", new float[] {10F, 13F}, "reach", new float[] {2.072F, 2.07F}), new float[] {}),
                new Move("mondbogen", 46.5F, false, 0F, Map.of("hit", new float[] {17.9F}, "reach", new float[] {2.642F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.005F, 0.046F, 0.132F, 0.238F, 0.323F, 0.368F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F}),
                new Move("rabenruf", 32F, false, 0F, Map.of("order", new float[] {15.5F}), new float[] {}),
                new Move("befehl", 33F, false, 0F, Map.of("order", new float[] {16.5F}), new float[] {}),
                new Move("befehl2", 33F, false, 0F, Map.of("order", new float[] {16.5F}), new float[] {}),
                new Move("reigen", 65F, false, 0F, Map.of("hit", new float[] {9F, 19F, 27.5F, 31.5F, 42.6F}, "reach", new float[] {2.2F, 2.33F, 2.12F, 2.084F, 2.594F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.029F, 0.127F, 0.279F, 0.428F, 0.526F, 0.562F, 0.602F, 0.688F, 0.773F, 0.812F, 0.839F, 0.925F, 1.06F, 1.193F, 1.28F, 1.312F, 1.345F, 1.405F, 1.438F, 1.459F, 1.516F, 1.6F, 1.698F, 1.802F, 1.9F, 1.984F, 2.041F, 2.062F, 2.075F, 2.107F, 2.143F, 2.175F, 2.188F, 2.226F, 2.351F, 2.519F, 2.642F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F}),
                new Move("federsturm", 82F, false, 0F, Map.of("hit", new float[] {17F, 21.7F, 26.4F, 31.1F, 35.8F, 40.5F, 45.2F, 49.9F, 54.6F}, "reach", new float[] {2.142F, 2.127F, 2.11F, 2.093F, 2.084F, 2.084F, 2.084F, 2.084F, 2.084F}), new float[] {}),
                new Move("sensenwurf", 48F, false, 0F, Map.of("catch", new float[] {34F}, "throw", new float[] {11.6F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.024F, 0.102F, 0.207F, 0.284F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.225F, 0.166F, 0.134F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F}),
                new Move("rueckschnitt", 24F, false, 0F, Map.of("dash", new float[] {4F}, "hit", new float[] {7F}, "reach", new float[] {2.215F}), new float[] {0F, 0F, 0F, 0F, 0F, -0.072F, -0.307F, -0.717F, -1.238F, -1.752F, -2.153F, -2.401F, -2.5F, -2.5F, -2.5F, -2.5F, -2.5F, -2.5F, -2.5F, -2.5F, -2.5F, -2.5F, -2.5F, -2.5F, -2.5F}),
                new Move("bruch", 57F, false, 0F, Map.of("break", new float[] {30F}), new float[] {}),
                new Move("taumelt", 32F, false, 0F, Map.of(), new float[] {0F, -0.218F, -0.38F, -0.488F, -0.546F, -0.562F, -0.576F, -0.611F, -0.661F, -0.719F, -0.776F, -0.826F, -0.862F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F}),
                new Move("kniet_nieder", 24F, false, 0F, Map.of(), new float[] {}),
                new Move("kniet", 56F, true, 0F, Map.of(), new float[] {}),
                new Move("steht_auf", 28F, false, 0F, Map.of(), new float[] {}),
                new Move("faellt", 49F, false, 0F, Map.of(), new float[] {0F, -0.09F, -0.163F, -0.221F, -0.264F, -0.293F, -0.308F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F}),
                new Move("sitzt", 80F, true, 0F, Map.of(), new float[] {}),
                new Move("erhebt", 36F, false, 0F, Map.of("rise", new float[] {12F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.035F, 0.13F, 0.27F, 0.44F, 0.625F, 0.81F, 0.98F, 1.12F, 1.215F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F}));
    }

    private static List<Move> kasimir() {
        return List.of(
                new Move("steht", 52F, true, 0F, Map.of(), new float[] {}),
                new Move("steht2", 38F, true, 0F, Map.of(), new float[] {}),
                new Move("geht", 20F, true, 1.75F, Map.of(), new float[] {}),
                new Move("weicht", 20F, true, 1.375F, Map.of(), new float[] {}),
                new Move("links", 20F, true, 1.375F, Map.of(), new float[] {}),
                new Move("rechts", 20F, true, 1.375F, Map.of(), new float[] {}),
                new Move("geht2", 20F, true, 1.75F, Map.of(), new float[] {}),
                new Move("weicht2", 20F, true, 1.375F, Map.of(), new float[] {}),
                new Move("links2", 20F, true, 1.375F, Map.of(), new float[] {}),
                new Move("rechts2", 20F, true, 1.375F, Map.of(), new float[] {}),
                new Move("rennt", 11F, true, 2.875F, Map.of(), new float[] {}),
                new Move("rennt2", 11F, true, 2.875F, Map.of(), new float[] {}),
                new Move("doppelschlag", 28F, false, 0F, Map.of("hit", new float[] {8.8F, 14F}, "reach", new float[] {2.114F, 1.867F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.023F, 0.099F, 0.217F, 0.333F, 0.409F, 0.438F, 0.582F, 0.696F, 0.78F, 0.836F, 0.867F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F}),
                new Move("rad", 55.5F, false, 0F, Map.of("hit", new float[] {10.6F, 18.1F, 25.6F, 33.1F, 40.6F}, "reach", new float[] {2.103F, 2.103F, 2.103F, 2.103F, 2.103F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.125F, 0.25F, 0.375F, 0.5F, 0.625F, 0.75F, 0.875F, 1F, 1.125F, 1.25F, 1.375F, 1.5F, 1.625F, 1.75F, 1.875F, 2F, 2.125F, 2.25F, 2.375F, 2.5F, 2.625F, 2.75F, 2.875F, 3F, 3.125F, 3.25F, 3.375F, 3.5F, 3.625F, 3.75F, 3.875F, 4F, 4.125F, 4.25F, 4.375F, 4.5F, 4.625F, 4.688F, 4.688F, 4.688F, 4.688F, 4.688F, 4.688F, 4.688F, 4.688F, 4.688F, 4.688F, 4.688F}),
                new Move("stich", 25.5F, false, 0F, Map.of("hit", new float[] {11.5F}, "reach", new float[] {2.595F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.025F, 0.251F, 0.613F, 0.84F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F}),
                new Move("sprungwirbel", 36F, false, 0F, Map.of("hit", new float[] {11F, 14.5F, 18F}, "jump", new float[] {7F}, "reach", new float[] {2.02F, 1.927F, 1.915F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.018F, 0.067F, 0.143F, 0.241F, 0.356F, 0.484F, 0.619F, 0.756F, 0.891F, 1.019F, 1.134F, 1.232F, 1.308F, 1.357F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F}),
                new Move("feger", 28.5F, false, 0F, Map.of("hit", new float[] {13F}, "reach", new float[] {2.21F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.003F, 0.028F, 0.081F, 0.155F, 0.227F, 0.28F, 0.308F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F}),
                new Move("befehl", 36F, false, 0F, Map.of("order", new float[] {19.5F}), new float[] {}),
                new Move("zwilling", 48F, false, 0F, Map.of("hit", new float[] {8.6F, 13.6F, 18.6F, 23.6F, 32F}, "reach", new float[] {2.187F, 2.16F, 2.187F, 2.16F, 2.474F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.038F, 0.163F, 0.331F, 0.454F, 0.5F, 0.538F, 0.663F, 0.831F, 0.954F, 1F, 1.038F, 1.163F, 1.331F, 1.454F, 1.5F, 1.529F, 1.622F, 1.748F, 1.841F, 1.875F, 1.875F, 1.875F, 1.875F, 1.923F, 2.079F, 2.289F, 2.443F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F}),
                new Move("kreuzsprung", 33F, false, 0F, Map.of("hit", new float[] {17F}, "jump", new float[] {7F}, "reach", new float[] {2.266F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.539F, 0.981F, 1.328F, 1.584F, 1.756F, 1.849F, 1.875F, 1.942F, 2.16F, 2.454F, 2.67F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F}),
                new Move("sonnenrad", 55F, false, 0F, Map.of("dash", new float[] {7F}, "hit", new float[] {11F, 15F, 19F, 23F, 27F, 31F}, "reach", new float[] {2.496F, 2.579F, 2.606F, 2.606F, 2.606F, 2.606F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.022F, 0.087F, 0.192F, 0.332F, 0.506F, 0.708F, 0.938F, 1.19F, 1.461F, 1.749F, 2.05F, 2.362F, 2.679F, 3F, 3.321F, 3.638F, 3.95F, 4.251F, 4.539F, 4.81F, 5.062F, 5.292F, 5.494F, 5.668F, 5.808F, 5.913F, 5.978F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F}),
                new Move("befehl2", 34F, false, 0F, Map.of("order", new float[] {17.5F}), new float[] {}),
                new Move("bruch", 60F, false, 0F, Map.of("break", new float[] {35F}), new float[] {}),
                new Move("taumelt", 32F, false, 0F, Map.of(), new float[] {0F, -0.218F, -0.38F, -0.488F, -0.546F, -0.562F, -0.576F, -0.611F, -0.661F, -0.719F, -0.776F, -0.826F, -0.862F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F}),
                new Move("kniet_nieder", 24F, false, 0F, Map.of(), new float[] {}),
                new Move("kniet", 56F, true, 0F, Map.of(), new float[] {}),
                new Move("steht_auf", 28F, false, 0F, Map.of(), new float[] {}),
                new Move("faellt", 49F, false, 0F, Map.of(), new float[] {0F, -0.09F, -0.163F, -0.221F, -0.264F, -0.293F, -0.308F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F}),
                new Move("sitzt", 80F, true, 0F, Map.of(), new float[] {}),
                new Move("erhebt", 36F, false, 0F, Map.of("rise", new float[] {12F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.035F, 0.13F, 0.27F, 0.44F, 0.625F, 0.81F, 0.98F, 1.12F, 1.215F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F}));
    }

    private static List<Move> ansgar() {
        return List.of(
                new Move("steht", 66F, true, 0F, Map.of(), new float[] {}),
                new Move("steht2", 38F, true, 0F, Map.of(), new float[] {}),
                new Move("geht", 18F, true, 1.562F, Map.of(), new float[] {}),
                new Move("weicht", 18F, true, 1.312F, Map.of(), new float[] {}),
                new Move("links", 17F, true, 1.312F, Map.of(), new float[] {}),
                new Move("rechts", 17F, true, 1.312F, Map.of(), new float[] {}),
                new Move("rennt", 10.5F, true, 2.875F, Map.of(), new float[] {}),
                new Move("geht2", 18F, true, 1.562F, Map.of(), new float[] {}),
                new Move("weicht2", 18F, true, 1.312F, Map.of(), new float[] {}),
                new Move("links2", 17F, true, 1.312F, Map.of(), new float[] {}),
                new Move("rechts2", 17F, true, 1.312F, Map.of(), new float[] {}),
                new Move("rennt2", 10.5F, true, 2.875F, Map.of(), new float[] {}),
                new Move("doppelhieb", 23F, false, 0F, Map.of("hit", new float[] {7.5F, 12.5F}, "reach", new float[] {1.775F, 1.656F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0.029F, 0.122F, 0.248F, 0.341F, 0.375F, 0.404F, 0.497F, 0.623F, 0.716F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F}),
                new Move("ausfall", 20F, false, 0F, Map.of("hit", new float[] {8.7F}, "reach", new float[] {2.343F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.163F, 0.616F, 0.95F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F}),
                new Move("parade", 30F, true, 0F, Map.of(), new float[] {}),
                new Move("abwehr", 7.5F, false, 0F, Map.of(), new float[] {}),
                new Move("antwort", 19.5F, false, 0F, Map.of("hit", new float[] {4.8F, 9.3F}, "reach", new float[] {1.695F, 1.651F}), new float[] {0F, 0F, 0F, 0.017F, 0.169F, 0.442F, 0.666F, 0.75F, 0.786F, 0.9F, 1.035F, 1.113F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F}),
                new Move("seit_links", 17F, false, 0F, Map.of("dash", new float[] {0F}, "hit", new float[] {6.6F}, "reach", new float[] {1.729F}), new float[] {0F, 0F, 0F, 0F, 0F, 0.029F, 0.122F, 0.248F, 0.341F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F}),
                new Move("seit_rechts", 17F, false, 0F, Map.of("dash", new float[] {0F}, "hit", new float[] {6.6F}, "reach", new float[] {1.728F}), new float[] {0F, 0F, 0F, 0F, 0F, 0.029F, 0.122F, 0.248F, 0.341F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F}),
                new Move("schwanentanz", 30F, false, 0F, Map.of("hit", new float[] {9.5F, 12.5F, 15.5F}, "reach", new float[] {2.192F, 2.205F, 2.205F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.017F, 0.064F, 0.135F, 0.226F, 0.33F, 0.442F, 0.558F, 0.67F, 0.774F, 0.865F, 0.936F, 0.983F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F}),
                new Move("schere", 25.5F, false, 0F, Map.of("hit", new float[] {12.3F}, "reach", new float[] {2.108F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.018F, 0.179F, 0.438F, 0.6F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F}),
                new Move("befehl", 34F, false, 0F, Map.of("order", new float[] {17.5F}), new float[] {}),
                new Move("klingentanz", 62.2F, false, 0F, Map.of("hit", new float[] {6.2F, 10.4F, 14.6F, 18.8F, 23.8F, 27.2F, 35F, 39.2F, 47F}, "reach", new float[] {1.763F, 1.643F, 1.762F, 1.645F, 2.205F, 2.205F, 1.757F, 2.091F, 2.103F}), new float[] {0F, 0F, 0F, 0F, 0F, 0.049F, 0.199F, 0.359F, 0.434F, 0.468F, 0.601F, 0.77F, 0.864F, 0.892F, 1.004F, 1.178F, 1.291F, 1.32F, 1.411F, 1.582F, 1.713F, 1.751F, 1.787F, 1.863F, 1.967F, 2.088F, 2.212F, 2.327F, 2.422F, 2.483F, 2.5F, 2.5F, 2.5F, 2.502F, 2.572F, 2.735F, 2.882F, 2.938F, 2.979F, 3.108F, 3.245F, 3.309F, 3.312F, 3.312F, 3.312F, 3.361F, 3.568F, 3.815F, 3.932F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F}),
                new Move("pfeilschritt", 48F, false, 0F, Map.of("dash", new float[] {7F, 19F, 31F}, "hit", new float[] {9.5F, 21.5F, 33.5F}, "reach", new float[] {1.962F, 1.962F, 1.962F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.335F, 1.427F, 2.897F, 3.974F, 4.375F, 4.375F, 4.375F, 4.375F, 4.375F, 4.375F, 4.375F, 4.375F, 4.71F, 5.802F, 7.272F, 8.349F, 8.75F, 8.75F, 8.75F, 8.75F, 8.75F, 8.75F, 8.75F, 8.75F, 9.085F, 10.177F, 11.647F, 12.724F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F}),
                new Move("befehl2", 34F, false, 0F, Map.of("order", new float[] {17.5F}), new float[] {}),
                new Move("bruch", 55F, false, 0F, Map.of("break", new float[] {28F}), new float[] {}),
                new Move("taumelt", 32F, false, 0F, Map.of(), new float[] {0F, -0.218F, -0.38F, -0.488F, -0.546F, -0.562F, -0.576F, -0.611F, -0.661F, -0.719F, -0.776F, -0.826F, -0.862F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F}),
                new Move("kniet_nieder", 24F, false, 0F, Map.of(), new float[] {}),
                new Move("kniet", 56F, true, 0F, Map.of(), new float[] {}),
                new Move("steht_auf", 28F, false, 0F, Map.of(), new float[] {}),
                new Move("faellt", 49F, false, 0F, Map.of(), new float[] {0F, -0.09F, -0.163F, -0.221F, -0.264F, -0.293F, -0.308F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F}),
                new Move("sitzt", 80F, true, 0F, Map.of(), new float[] {}),
                new Move("erhebt", 36F, false, 0F, Map.of("rise", new float[] {12F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.035F, 0.13F, 0.27F, 0.44F, 0.625F, 0.81F, 0.98F, 1.12F, 1.215F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F}));
    }
}
