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

    private static final Map<String, Table> ALL = Map.ofEntries(
            Map.entry("harald", index(harald())),
            Map.entry("morwen", index(morwen())),
            Map.entry("kasimir", index(kasimir())),
            Map.entry("ansgar", index(ansgar())));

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
                new Move("hieb", 30F, false, 0F, Map.of("hit", new float[] {15.8F}, "reach", new float[] {2.343F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.009F, 0.041F, 0.093F, 0.154F, 0.205F, 0.238F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F}),
                new Move("rueckhand", 28.5F, false, 0F, Map.of("hit", new float[] {13.1F}, "reach", new float[] {2.28F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.003F, 0.028F, 0.081F, 0.155F, 0.227F, 0.28F, 0.308F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F}),
                new Move("beben", 46F, false, 0F, Map.of("hit", new float[] {21.7F}, "reach", new float[] {2.335F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.016F, 0.07F, 0.155F, 0.238F, 0.292F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F}),
                new Move("schildstoss", 25F, false, 0F, Map.of("hit", new float[] {10.4F}, "reach", new float[] {1.485F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.169F, 0.681F, 1.184F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.379F, 1.388F, 1.402F, 1.419F, 1.438F, 1.456F, 1.473F, 1.487F, 1.496F, 1.5F}),
                new Move("konter", 23F, false, 0F, Map.of("hit", new float[] {8.1F}, "reach", new float[] {2.286F}), new float[] {0F, 0F, 0F, 0F, 0F, 0.02F, 0.084F, 0.186F, 0.285F, 0.35F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F}),
                new Move("dreischlag", 66.5F, false, 0F, Map.of("hit", new float[] {13.7F, 25.8F, 42.2F}, "reach", new float[] {2.439F, 2.322F, 2.482F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.005F, 0.044F, 0.13F, 0.248F, 0.364F, 0.448F, 0.492F, 0.505F, 0.539F, 0.594F, 0.656F, 0.711F, 0.745F, 0.755F, 0.794F, 0.88F, 0.998F, 1.114F, 1.198F, 1.242F, 1.252F, 1.265F, 1.286F, 1.312F, 1.339F, 1.36F, 1.373F, 1.381F, 1.436F, 1.552F, 1.693F, 1.806F, 1.865F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F}),
                new Move("wirbel", 84F, false, 0F, Map.of("hit", new float[] {22F, 27.4F, 32.8F, 38.2F, 43.6F, 49F}, "reach", new float[] {2.242F, 2.242F, 2.242F, 2.242F, 2.242F, 2.242F}), new float[] {}),
                new Move("sprung", 52F, false, 0F, Map.of("hit", new float[] {23.9F}, "jump", new float[] {8F}, "reach", new float[] {2.55F}), new float[] {}),
                new Move("erdspalter", 39F, false, 0F, Map.of("hit", new float[] {18.6F}, "reach", new float[] {2.382F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.011F, 0.046F, 0.107F, 0.186F, 0.263F, 0.323F, 0.36F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F}),
                new Move("befehl", 34F, false, 0F, Map.of("order", new float[] {18F}), new float[] {}),
                new Move("befehl2", 35F, false, 0F, Map.of("order", new float[] {18F}), new float[] {}),
                new Move("bruch", 57F, false, 0F, Map.of("break", new float[] {33F}), new float[] {}),
                new Move("taumelt", 32F, false, 0F, Map.of(), new float[] {0F, -0.218F, -0.38F, -0.488F, -0.546F, -0.562F, -0.576F, -0.611F, -0.661F, -0.719F, -0.776F, -0.826F, -0.862F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F}),
                new Move("kniet_nieder", 24F, false, 0F, Map.of(), new float[] {}),
                new Move("kniet", 56F, true, 0F, Map.of(), new float[] {}),
                new Move("steht_auf", 28F, false, 0F, Map.of(), new float[] {}),
                new Move("faellt", 49F, false, 0F, Map.of(), new float[] {0F, -0.09F, -0.163F, -0.221F, -0.264F, -0.293F, -0.308F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F}),
                new Move("sitzt", 80F, true, 0F, Map.of(), new float[] {}),
                new Move("erhebt", 36F, false, 0F, Map.of("rise", new float[] {12F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.035F, 0.13F, 0.27F, 0.44F, 0.625F, 0.81F, 0.98F, 1.12F, 1.215F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F}),
                new Move("stampfer", 34.5F, false, 0F, Map.of("hit", new float[] {14.2F}, "reach", new float[] {1.468F}), new float[] {}),
                new Move("hakenzug", 38.5F, false, 0F, Map.of("hit", new float[] {23.9F}, "hook", new float[] {12.2F}, "pull", new float[] {17.5F}, "reach", new float[] {1.709F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.029F, 0.122F, 0.248F, 0.341F, 0.375F, 0.375F, 0.372F, 0.344F, 0.287F, 0.216F, 0.16F, 0.13F, 0.15F, 0.376F, 0.738F, 0.965F, 1F, 1F, 1F, 1F, 1.001F, 1.008F, 1.02F, 1.035F, 1.053F, 1.072F, 1.09F, 1.105F, 1.117F, 1.124F}),
                new Move("schildkante", 34F, false, 0F, Map.of("hit", new float[] {8.8F, 15.7F}, "reach", new float[] {1.658F, 2.252F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.069F, 0.279F, 0.484F, 0.562F, 0.582F, 0.647F, 0.748F, 0.848F, 0.913F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F}),
                new Move("rundschlag", 38.5F, false, 0F, Map.of("hit", new float[] {15F, 17.5F, 20F}, "reach", new float[] {2.226F, 2.226F, 2.226F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.003F, 0.021F, 0.056F, 0.103F, 0.158F, 0.219F, 0.281F, 0.342F, 0.397F, 0.444F, 0.479F, 0.497F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F}),
                new Move("kopfstoss", 18F, false, 0F, Map.of("hit", new float[] {6.4F}, "reach", new float[] {1.421F}), new float[] {0F, 0F, 0F, 0F, 0F, 0.084F, 0.285F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F}),
                new Move("schildbeben", 39F, false, 0F, Map.of("hit", new float[] {15.7F}, "reach", new float[] {1.424F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.012F, 0.054F, 0.133F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F}),
                new Move("pendel", 61F, false, 0F, Map.of("hit", new float[] {11.6F, 23.3F, 38.7F}, "reach", new float[] {2.436F, 2.315F, 2.484F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.021F, 0.092F, 0.21F, 0.347F, 0.462F, 0.534F, 0.562F, 0.595F, 0.672F, 0.765F, 0.843F, 0.875F, 0.896F, 0.967F, 1.085F, 1.222F, 1.337F, 1.409F, 1.438F, 1.456F, 1.502F, 1.562F, 1.623F, 1.669F, 1.688F, 1.714F, 1.8F, 1.935F, 2.068F, 2.155F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F, 2.188F}),
                new Move("hammerstoss", 22F, false, 0F, Map.of("hit", new float[] {9.1F}, "reach", new float[] {2.374F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.092F, 0.371F, 0.646F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F}),
                new Move("fallbeil", 56F, false, 0F, Map.of("hit", new float[] {24.8F}, "reach", new float[] {2.489F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.057F, 0.245F, 0.497F, 0.681F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F}),
                new Move("drehschritt", 28.5F, false, 0F, Map.of("dash", new float[] {0F}, "hit", new float[] {13.1F}, "reach", new float[] {2.459F}), new float[] {0F, -0.047F, -0.174F, -0.356F, -0.573F, -0.802F, -1.019F, -1.201F, -1.328F, -1.375F, -1.303F, -1.065F, -0.678F, -0.26F, 0.056F, 0.222F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F}),
                new Move("bebenkette", 64F, false, 0F, Map.of("hit", new float[] {13.8F, 27.8F, 41.8F}, "reach", new float[] {2.585F, 2.586F, 2.585F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.048F, 0.204F, 0.414F, 0.568F, 0.625F, 0.625F, 0.625F, 0.625F, 0.644F, 0.69F, 0.75F, 0.81F, 0.856F, 0.875F, 0.923F, 1.079F, 1.289F, 1.443F, 1.5F, 1.5F, 1.5F, 1.5F, 1.519F, 1.565F, 1.625F, 1.685F, 1.731F, 1.75F, 1.798F, 1.954F, 2.164F, 2.318F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F}),
                new Move("geroell", 30F, false, 0F, Map.of("hit", new float[] {14.4F}, "reach", new float[] {2.434F}, "throw", new float[] {14.8F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.02F, 0.084F, 0.186F, 0.285F, 0.35F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F}),
                new Move("blockt", 11F, false, 0F, Map.of(), new float[] {}),
                new Move("blockt2", 11F, false, 0F, Map.of(), new float[] {}),
                new Move("droht", 36F, false, 0F, Map.of("clang", new float[] {9.4F, 17.4F, 25.4F}), new float[] {}),
                new Move("droht2", 33F, false, 0F, Map.of(), new float[] {}),
                new Move("waffenspiel", 50F, false, 0F, Map.of(), new float[] {}),
                new Move("siegt", 50F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_vorn", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_hinten", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_links", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_rechts", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_vorn2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_hinten2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_links2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_rechts2", 10F, false, 0F, Map.of(), new float[] {}));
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
                new Move("maehen", 28.5F, false, 0F, Map.of("hit", new float[] {13.7F}, "reach", new float[] {2.173F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.003F, 0.028F, 0.081F, 0.155F, 0.227F, 0.28F, 0.308F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F}),
                new Move("gegenschwung", 26F, false, 0F, Map.of("hit", new float[] {11.3F}, "reach", new float[] {1.954F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.012F, 0.051F, 0.117F, 0.193F, 0.257F, 0.297F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F}),
                new Move("haken", 31F, false, 0F, Map.of("hook", new float[] {15F}, "pull", new float[] {17.5F}, "reach", new float[] {2.206F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.02F, 0.084F, 0.186F, 0.285F, 0.35F, 0.375F, 0.375F, 0.375F, 0.356F, 0.293F, 0.209F, 0.148F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F}),
                new Move("rabenflug", 31F, false, 0F, Map.of("dash", new float[] {7F}, "hit", new float[] {10F, 13F}, "reach", new float[] {2.05F, 2.05F}), new float[] {}),
                new Move("mondbogen", 46.5F, false, 0F, Map.of("hit", new float[] {19.2F}, "reach", new float[] {2.349F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.005F, 0.046F, 0.132F, 0.238F, 0.323F, 0.368F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F}),
                new Move("rabenruf", 32F, false, 0F, Map.of("order", new float[] {15.5F}), new float[] {}),
                new Move("befehl", 33F, false, 0F, Map.of("order", new float[] {16.5F}), new float[] {}),
                new Move("befehl2", 33F, false, 0F, Map.of("order", new float[] {16.5F}), new float[] {}),
                new Move("reigen", 65.5F, false, 0F, Map.of("hit", new float[] {9.6F, 19.3F, 28F, 32F, 44.2F}, "reach", new float[] {2.201F, 2.107F, 2.105F, 2.055F, 2.335F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.029F, 0.127F, 0.279F, 0.428F, 0.526F, 0.562F, 0.594F, 0.667F, 0.748F, 0.804F, 0.819F, 0.874F, 0.989F, 1.13F, 1.243F, 1.303F, 1.322F, 1.375F, 1.428F, 1.443F, 1.484F, 1.555F, 1.648F, 1.75F, 1.852F, 1.945F, 2.016F, 2.057F, 2.066F, 2.09F, 2.125F, 2.16F, 2.184F, 2.197F, 2.278F, 2.435F, 2.59F, 2.674F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F, 2.688F}),
                new Move("federsturm", 82F, false, 0F, Map.of("hit", new float[] {17F, 21.7F, 26.4F, 31.1F, 35.8F, 40.5F, 45.2F, 49.9F, 54.6F}, "reach", new float[] {2.031F, 2.031F, 2.031F, 2.031F, 2.031F, 2.031F, 2.031F, 2.031F, 2.032F}), new float[] {}),
                new Move("sensenwurf", 48F, false, 0F, Map.of("catch", new float[] {34F}, "throw", new float[] {11.6F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.024F, 0.102F, 0.207F, 0.284F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.225F, 0.166F, 0.134F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F, 0.125F}),
                new Move("rueckschnitt", 27F, false, 0F, Map.of("dash", new float[] {9F}, "hit", new float[] {7.3F}, "reach", new float[] {2.246F}), new float[] {0F, 0F, 0F, 0F, 0F, -0.01F, -0.042F, -0.093F, -0.143F, -0.175F, -0.188F, -0.326F, -0.683F, -1.171F, -1.704F, -2.192F, -2.549F, -2.688F, -2.688F, -2.688F, -2.688F, -2.688F, -2.688F, -2.688F, -2.688F, -2.688F, -2.688F, -2.688F}),
                new Move("bruch", 57F, false, 0F, Map.of("break", new float[] {30F}), new float[] {}),
                new Move("taumelt", 32F, false, 0F, Map.of(), new float[] {0F, -0.218F, -0.38F, -0.488F, -0.546F, -0.562F, -0.576F, -0.611F, -0.661F, -0.719F, -0.776F, -0.826F, -0.862F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F}),
                new Move("kniet_nieder", 24F, false, 0F, Map.of(), new float[] {}),
                new Move("kniet", 56F, true, 0F, Map.of(), new float[] {}),
                new Move("steht_auf", 28F, false, 0F, Map.of(), new float[] {}),
                new Move("faellt", 49F, false, 0F, Map.of(), new float[] {0F, -0.09F, -0.163F, -0.221F, -0.264F, -0.293F, -0.308F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F}),
                new Move("sitzt", 80F, true, 0F, Map.of(), new float[] {}),
                new Move("erhebt", 36F, false, 0F, Map.of("rise", new float[] {12F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.035F, 0.13F, 0.27F, 0.44F, 0.625F, 0.81F, 0.98F, 1.12F, 1.215F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F}),
                new Move("stielstoss", 20F, false, 0F, Map.of("hit", new float[] {8.7F}, "reach", new float[] {1.93F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.092F, 0.347F, 0.534F, 0.562F, 0.562F, 0.562F, 0.562F, 0.562F, 0.562F, 0.562F, 0.562F, 0.562F, 0.562F, 0.562F}),
                new Move("stabrad", 47F, false, 0F, Map.of("hit", new float[] {10.5F, 16.5F, 22.5F, 33.6F}, "reach", new float[] {1.812F, 1.813F, 1.821F, 2.19F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.049F, 0.097F, 0.146F, 0.194F, 0.243F, 0.292F, 0.34F, 0.389F, 0.438F, 0.486F, 0.535F, 0.583F, 0.632F, 0.681F, 0.729F, 0.778F, 0.826F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.895F, 0.959F, 1.061F, 1.16F, 1.225F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F}),
                new Move("tiefmaht", 28.5F, false, 0F, Map.of("hit", new float[] {13.7F}, "reach", new float[] {2.208F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.003F, 0.028F, 0.081F, 0.155F, 0.227F, 0.28F, 0.308F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F}),
                new Move("aufzug", 28F, false, 0F, Map.of("hit", new float[] {11.8F}, "reach", new float[] {2.101F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.014F, 0.061F, 0.14F, 0.231F, 0.308F, 0.356F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F}),
                new Move("kreisschritt", 29F, false, 0F, Map.of("dash", new float[] {3F}, "hit", new float[] {16.8F}, "reach", new float[] {2.183F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.005F, 0.046F, 0.13F, 0.224F, 0.288F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F}),
                new Move("nackenhieb", 28.5F, false, 0F, Map.of("hook", new float[] {12F}, "pull", new float[] {15.4F}, "reach", new float[] {2.285F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.038F, 0.163F, 0.331F, 0.454F, 0.5F, 0.486F, 0.439F, 0.376F, 0.33F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F}),
                new Move("todesrad", 54F, false, 0F, Map.of("hit", new float[] {10.1F, 20.3F, 33.7F}, "reach", new float[] {2.222F, 2.006F, 2.383F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.033F, 0.141F, 0.309F, 0.475F, 0.584F, 0.625F, 0.657F, 0.729F, 0.81F, 0.866F, 0.883F, 0.952F, 1.096F, 1.272F, 1.413F, 1.488F, 1.507F, 1.554F, 1.625F, 1.696F, 1.743F, 1.761F, 1.861F, 2.063F, 2.288F, 2.442F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F}),
                new Move("sichelsprung", 43F, false, 0F, Map.of("hit", new float[] {20.9F}, "jump", new float[] {7F}, "reach", new float[] {2.43F}), new float[] {}),
                new Move("krallen", 29F, false, 0F, Map.of("hit", new float[] {7.8F, 17.1F}, "reach", new float[] {2.214F, 1.979F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0.031F, 0.135F, 0.286F, 0.418F, 0.489F, 0.505F, 0.54F, 0.585F, 0.62F, 0.632F, 0.699F, 0.833F, 0.984F, 1.087F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F}),
                new Move("rabenzug", 36F, false, 0F, Map.of("dash", new float[] {6F, 20F}, "hit", new float[] {9.4F, 22.9F}, "reach", new float[] {2.188F, 1.972F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.242F, 1.041F, 2.29F, 3.517F, 4.321F, 4.625F, 4.625F, 4.625F, 4.625F, 4.625F, 4.625F, 4.625F, 4.625F, 4.625F, 4.867F, 5.666F, 6.915F, 8.142F, 8.946F, 9.25F, 9.25F, 9.25F, 9.25F, 9.25F, 9.25F, 9.25F, 9.25F, 9.25F, 9.25F, 9.25F}),
                new Move("aufspiessen", 45F, false, 0F, Map.of("hit", new float[] {12.2F}, "reach", new float[] {1.85F}, "throw", new float[] {27.4F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.092F, 0.371F, 0.646F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F}),
                new Move("rueckwirbel", 42F, false, 0F, Map.of("dash", new float[] {6F}, "hit", new float[] {10F, 16.6F, 23.2F}, "reach", new float[] {2.037F, 2.034F, 2.036F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, -0.023F, -0.09F, -0.197F, -0.338F, -0.509F, -0.707F, -0.927F, -1.165F, -1.415F, -1.674F, -1.938F, -2.201F, -2.46F, -2.71F, -2.948F, -3.168F, -3.366F, -3.537F, -3.678F, -3.785F, -3.852F, -3.875F, -3.875F, -3.875F, -3.875F, -3.875F, -3.875F, -3.875F, -3.875F, -3.875F, -3.875F, -3.875F, -3.875F, -3.875F, -3.875F, -3.875F}),
                new Move("blockt", 11F, false, 0F, Map.of(), new float[] {}),
                new Move("blockt2", 11F, false, 0F, Map.of(), new float[] {}),
                new Move("droht", 34F, false, 0F, Map.of(), new float[] {}),
                new Move("droht2", 27F, false, 0F, Map.of(), new float[] {}),
                new Move("waffenspiel", 35F, false, 0F, Map.of(), new float[] {}),
                new Move("siegt", 50F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_vorn", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_hinten", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_links", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_rechts", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("ausweichen_l", 14F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("ausweichen_r", 14F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("ausweichen_h", 15F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("getroffen_vorn2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_hinten2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_links2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_rechts2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("ausweichen_l2", 14F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("ausweichen_r2", 14F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("ausweichen_h2", 15F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}));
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
                new Move("doppelschlag", 31F, false, 0F, Map.of("hit", new float[] {9.6F, 18.6F}, "reach", new float[] {2.225F, 2.135F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.023F, 0.099F, 0.217F, 0.333F, 0.409F, 0.438F, 0.47F, 0.53F, 0.562F, 0.585F, 0.661F, 0.779F, 0.895F, 0.971F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F}),
                new Move("rad", 55.5F, false, 0F, Map.of("hit", new float[] {10.6F, 18.1F, 25.6F, 33.1F, 40.6F}, "reach", new float[] {1.865F, 1.865F, 1.865F, 1.865F, 1.865F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.125F, 0.25F, 0.375F, 0.5F, 0.625F, 0.75F, 0.875F, 1F, 1.125F, 1.25F, 1.375F, 1.5F, 1.625F, 1.75F, 1.875F, 2F, 2.125F, 2.25F, 2.375F, 2.5F, 2.625F, 2.75F, 2.875F, 3F, 3.125F, 3.25F, 3.375F, 3.5F, 3.625F, 3.75F, 3.875F, 4F, 4.125F, 4.25F, 4.375F, 4.5F, 4.625F, 4.688F, 4.688F, 4.688F, 4.688F, 4.688F, 4.688F, 4.688F, 4.688F, 4.688F, 4.688F, 4.688F}),
                new Move("stich", 25.5F, false, 0F, Map.of("hit", new float[] {11.5F}, "reach", new float[] {2.219F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.025F, 0.251F, 0.613F, 0.84F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F, 0.875F}),
                new Move("sprungwirbel", 36F, false, 0F, Map.of("hit", new float[] {11F, 14.5F, 18F}, "jump", new float[] {7F}, "reach", new float[] {1.773F, 1.722F, 1.709F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.018F, 0.067F, 0.143F, 0.241F, 0.356F, 0.484F, 0.619F, 0.756F, 0.891F, 1.019F, 1.134F, 1.232F, 1.308F, 1.357F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F}),
                new Move("feger", 30.5F, false, 0F, Map.of("hit", new float[] {13F, 15.5F}, "reach", new float[] {1.849F, 1.849F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.003F, 0.023F, 0.059F, 0.105F, 0.156F, 0.207F, 0.254F, 0.289F, 0.31F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F, 0.312F}),
                new Move("befehl", 36F, false, 0F, Map.of("order", new float[] {19.5F}), new float[] {}),
                new Move("zwilling", 49F, false, 0F, Map.of("hit", new float[] {9F, 14F, 19F, 24F, 34.5F}, "reach", new float[] {2.174F, 2.174F, 2.176F, 2.186F, 2.367F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.038F, 0.163F, 0.331F, 0.454F, 0.5F, 0.538F, 0.663F, 0.831F, 0.954F, 1F, 1.038F, 1.163F, 1.331F, 1.454F, 1.5F, 1.529F, 1.622F, 1.748F, 1.841F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.923F, 2.079F, 2.289F, 2.443F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F, 2.5F}),
                new Move("kreuzsprung", 33F, false, 0F, Map.of("hit", new float[] {17.2F}, "jump", new float[] {7F}, "reach", new float[] {2.247F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.539F, 0.981F, 1.328F, 1.584F, 1.756F, 1.849F, 1.875F, 1.942F, 2.16F, 2.454F, 2.67F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F, 2.75F}),
                new Move("sonnenrad", 55F, false, 0F, Map.of("dash", new float[] {7F}, "hit", new float[] {11F, 15F, 19F, 23F, 27F, 31F}, "reach", new float[] {2.183F, 2.235F, 2.245F, 2.245F, 2.245F, 2.248F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.022F, 0.087F, 0.192F, 0.332F, 0.506F, 0.708F, 0.938F, 1.19F, 1.461F, 1.749F, 2.05F, 2.362F, 2.679F, 3F, 3.321F, 3.638F, 3.95F, 4.251F, 4.539F, 4.81F, 5.062F, 5.292F, 5.494F, 5.668F, 5.808F, 5.913F, 5.978F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F, 6F}),
                new Move("befehl2", 34F, false, 0F, Map.of("order", new float[] {17.5F}), new float[] {}),
                new Move("bruch", 60F, false, 0F, Map.of("break", new float[] {35F}), new float[] {}),
                new Move("taumelt", 32F, false, 0F, Map.of(), new float[] {0F, -0.218F, -0.38F, -0.488F, -0.546F, -0.562F, -0.576F, -0.611F, -0.661F, -0.719F, -0.776F, -0.826F, -0.862F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F}),
                new Move("kniet_nieder", 24F, false, 0F, Map.of(), new float[] {}),
                new Move("kniet", 56F, true, 0F, Map.of(), new float[] {}),
                new Move("steht_auf", 28F, false, 0F, Map.of(), new float[] {}),
                new Move("faellt", 49F, false, 0F, Map.of(), new float[] {0F, -0.09F, -0.163F, -0.221F, -0.264F, -0.293F, -0.308F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F}),
                new Move("sitzt", 80F, true, 0F, Map.of(), new float[] {}),
                new Move("erhebt", 36F, false, 0F, Map.of("rise", new float[] {12F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.035F, 0.13F, 0.27F, 0.44F, 0.625F, 0.81F, 0.98F, 1.12F, 1.215F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F}),
                new Move("wirbeldach", 48F, false, 0F, Map.of("hit", new float[] {11F, 16F, 29.7F}, "reach", new float[] {1.918F, 1.907F, 2.206F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.036F, 0.071F, 0.107F, 0.143F, 0.179F, 0.214F, 0.25F, 0.286F, 0.321F, 0.357F, 0.393F, 0.429F, 0.464F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.548F, 0.704F, 0.914F, 1.068F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F}),
                new Move("gegenende", 23F, false, 0F, Map.of("hit", new float[] {7.6F, 11.5F}, "reach", new float[] {2.092F, 2.016F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0.061F, 0.231F, 0.356F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F}),
                new Move("wippe", 42.4F, false, 0F, Map.of("hit", new float[] {7.4F, 15F, 22.6F, 30.2F}, "reach", new float[] {2.119F, 2.182F, 2.145F, 2.228F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0.046F, 0.192F, 0.37F, 0.479F, 0.506F, 0.556F, 0.612F, 0.632F, 0.718F, 0.891F, 1.05F, 1.121F, 1.147F, 1.206F, 1.248F, 1.279F, 1.406F, 1.588F, 1.714F, 1.752F, 1.794F, 1.853F, 1.877F, 1.942F, 2.104F, 2.274F, 2.364F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F}),
                new Move("drehstich", 30F, false, 0F, Map.of("hit", new float[] {16F}, "reach", new float[] {2.228F}), new float[] {0F, 0F, 0F, 0F, 0F, 0.021F, 0.079F, 0.162F, 0.261F, 0.364F, 0.463F, 0.546F, 0.604F, 0.625F, 0.748F, 1.12F, 1.486F, 1.625F, 1.625F, 1.625F, 1.625F, 1.625F, 1.625F, 1.625F, 1.625F, 1.625F, 1.625F, 1.625F, 1.625F, 1.625F, 1.625F}),
                new Move("rueckensprung", 32F, false, 0F, Map.of("dash", new float[] {9F}, "hit", new float[] {7.4F}, "reach", new float[] {2.15F}), new float[] {0F, 0F, 0F, 0F, 0F, -0.01F, -0.042F, -0.093F, -0.143F, -0.175F, -0.188F, -0.282F, -0.535F, -0.9F, -1.334F, -1.791F, -2.225F, -2.59F, -2.843F, -2.938F, -2.938F, -2.938F, -2.938F, -2.938F, -2.938F, -2.938F, -2.938F, -2.938F, -2.938F, -2.938F, -2.938F, -2.938F, -2.938F}),
                new Move("stabsprung", 31F, false, 0F, Map.of("hit", new float[] {12.4F}, "jump", new float[] {7F}, "reach", new float[] {1.993F}), new float[] {0F, 0.021F, 0.074F, 0.148F, 0.227F, 0.301F, 0.354F, 0.375F, 0.747F, 1.039F, 1.255F, 1.4F, 1.478F, 1.5F, 1.5F, 1.5F, 1.565F, 1.727F, 1.938F, 2.148F, 2.31F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F, 2.375F}),
                new Move("scherenlauf", 25F, false, 0F, Map.of("dash", new float[] {6F}, "hit", new float[] {10.4F}, "reach", new float[] {2.251F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.109F, 0.469F, 1.072F, 1.771F, 2.361F, 2.732F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F}),
                new Move("fontaene", 27F, false, 0F, Map.of("hit", new float[] {10.2F}, "reach", new float[] {2.227F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.026F, 0.113F, 0.248F, 0.38F, 0.467F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F}),
                new Move("trommelfeuer", 47.16F, false, 0F, Map.of("hit", new float[] {9F, 13.22F, 17.26F, 21.12F, 24.8F, 28.3F, 31.62F, 34.76F}, "reach", new float[] {2.173F, 2.214F, 2.209F, 2.214F, 2.207F, 2.212F, 2.207F, 2.229F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.033F, 0.108F, 0.19F, 0.244F, 0.264F, 0.331F, 0.418F, 0.485F, 0.506F, 0.568F, 0.658F, 0.732F, 0.756F, 0.82F, 0.914F, 0.988F, 1.012F, 1.089F, 1.188F, 1.248F, 1.283F, 1.38F, 1.474F, 1.506F, 1.585F, 1.694F, 1.75F, 1.808F, 1.923F, 1.998F, 2F, 2F, 2F, 2F, 2F, 2F, 2F, 2F, 2F, 2F, 2F}),
                new Move("doppelstoss", 28.5F, false, 0F, Map.of("hit", new float[] {12.6F}, "reach", new float[] {2.339F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.032F, 0.322F, 0.788F, 1.081F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F}),
                new Move("kreisel", 41F, false, 0F, Map.of("hit", new float[] {11F, 15.2F, 19.4F, 23.6F}, "reach", new float[] {2.217F, 2.223F, 2.216F, 2.047F}), new float[] {}),
                new Move("klingenkreuz", 35F, false, 0F, Map.of("hit", new float[] {20.4F}, "reach", new float[] {2.203F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.077F, 0.309F, 0.538F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F}),
                new Move("blockt", 11F, false, 0F, Map.of(), new float[] {}),
                new Move("blockt2", 11F, false, 0F, Map.of(), new float[] {}),
                new Move("droht", 39F, false, 0F, Map.of(), new float[] {}),
                new Move("droht2", 26F, false, 0F, Map.of("clang", new float[] {8.5F, 16.5F}), new float[] {}),
                new Move("waffenspiel", 39F, false, 0F, Map.of(), new float[] {}),
                new Move("siegt", 50F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_vorn", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_hinten", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_links", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_rechts", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("ausweichen_l", 14F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("ausweichen_r", 14F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("ausweichen_h", 15F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("getroffen_vorn2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_hinten2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_links2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_rechts2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("ausweichen_l2", 14F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("ausweichen_r2", 14F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("ausweichen_h2", 15F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}));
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
                new Move("doppelhieb", 23F, false, 0F, Map.of("hit", new float[] {7.9F, 12.9F}, "reach", new float[] {2.11F, 2.128F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0.029F, 0.122F, 0.248F, 0.341F, 0.375F, 0.404F, 0.497F, 0.623F, 0.716F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F, 0.75F}),
                new Move("ausfall", 20F, false, 0F, Map.of("hit", new float[] {8.7F}, "reach", new float[] {2.281F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.163F, 0.616F, 0.95F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F}),
                new Move("parade", 30F, true, 0F, Map.of(), new float[] {}),
                new Move("abwehr", 7.5F, false, 0F, Map.of(), new float[] {}),
                new Move("antwort", 19.5F, false, 0F, Map.of("hit", new float[] {5.1F, 9.6F}, "reach", new float[] {2.209F, 2.167F}), new float[] {0F, 0F, 0F, 0.017F, 0.169F, 0.442F, 0.666F, 0.75F, 0.786F, 0.9F, 1.035F, 1.113F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F, 1.125F}),
                new Move("seit_links", 17F, false, 0F, Map.of("dash", new float[] {0F}, "hit", new float[] {6.9F}, "reach", new float[] {2.133F}), new float[] {0F, 0F, 0F, 0F, 0F, 0.029F, 0.122F, 0.248F, 0.341F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F}),
                new Move("seit_rechts", 17F, false, 0F, Map.of("dash", new float[] {0F}, "hit", new float[] {6.9F}, "reach", new float[] {2.178F}), new float[] {0F, 0F, 0F, 0F, 0F, 0.029F, 0.122F, 0.248F, 0.341F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F, 0.375F}),
                new Move("schwanentanz", 30F, false, 0F, Map.of("hit", new float[] {9.5F, 12.5F, 15.5F}, "reach", new float[] {2.068F, 2.094F, 2.094F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.017F, 0.064F, 0.135F, 0.226F, 0.33F, 0.442F, 0.558F, 0.67F, 0.774F, 0.865F, 0.936F, 0.983F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F}),
                new Move("schere", 25.5F, false, 0F, Map.of("hit", new float[] {12.3F}, "reach", new float[] {2.062F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.018F, 0.179F, 0.438F, 0.6F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F, 0.625F}),
                new Move("befehl", 34F, false, 0F, Map.of("order", new float[] {17.5F}), new float[] {}),
                new Move("klingentanz", 62.2F, false, 0F, Map.of("hit", new float[] {6.4F, 10.6F, 14.8F, 19F, 23.8F, 27.2F, 35.2F, 39.4F, 47F}, "reach", new float[] {2.193F, 2.147F, 2.157F, 2.138F, 2.067F, 2.072F, 2.151F, 2.13F, 2.063F}), new float[] {0F, 0F, 0F, 0F, 0F, 0.049F, 0.199F, 0.359F, 0.434F, 0.468F, 0.601F, 0.77F, 0.864F, 0.892F, 1.004F, 1.178F, 1.291F, 1.32F, 1.411F, 1.582F, 1.713F, 1.751F, 1.787F, 1.863F, 1.967F, 2.088F, 2.212F, 2.327F, 2.422F, 2.483F, 2.5F, 2.5F, 2.5F, 2.502F, 2.572F, 2.735F, 2.882F, 2.938F, 2.979F, 3.108F, 3.245F, 3.309F, 3.312F, 3.312F, 3.312F, 3.361F, 3.568F, 3.815F, 3.932F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F, 3.938F}),
                new Move("pfeilschritt", 48F, false, 0F, Map.of("dash", new float[] {7F, 19F, 31F}, "hit", new float[] {9.8F, 21.8F, 33.8F}, "reach", new float[] {2.164F, 2.162F, 2.16F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.335F, 1.427F, 2.897F, 3.974F, 4.375F, 4.375F, 4.375F, 4.375F, 4.375F, 4.375F, 4.375F, 4.375F, 4.71F, 5.802F, 7.272F, 8.349F, 8.75F, 8.75F, 8.75F, 8.75F, 8.75F, 8.75F, 8.75F, 8.75F, 9.085F, 10.177F, 11.647F, 12.724F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F, 13.125F}),
                new Move("befehl2", 34F, false, 0F, Map.of("order", new float[] {17.5F}), new float[] {}),
                new Move("bruch", 55F, false, 0F, Map.of("break", new float[] {28F}), new float[] {}),
                new Move("taumelt", 32F, false, 0F, Map.of(), new float[] {0F, -0.218F, -0.38F, -0.488F, -0.546F, -0.562F, -0.576F, -0.611F, -0.661F, -0.719F, -0.776F, -0.826F, -0.862F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F, -0.875F}),
                new Move("kniet_nieder", 24F, false, 0F, Map.of(), new float[] {}),
                new Move("kniet", 56F, true, 0F, Map.of(), new float[] {}),
                new Move("steht_auf", 28F, false, 0F, Map.of(), new float[] {}),
                new Move("faellt", 49F, false, 0F, Map.of(), new float[] {0F, -0.09F, -0.163F, -0.221F, -0.264F, -0.293F, -0.308F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F, -0.312F}),
                new Move("sitzt", 80F, true, 0F, Map.of(), new float[] {}),
                new Move("erhebt", 36F, false, 0F, Map.of("rise", new float[] {12F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.035F, 0.13F, 0.27F, 0.44F, 0.625F, 0.81F, 0.98F, 1.12F, 1.215F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F}),
                new Move("schnappschnitt", 13F, false, 0F, Map.of("hit", new float[] {5.4F}, "reach", new float[] {1.977F}), new float[] {0F, 0F, 0F, 0F, 0.009F, 0.093F, 0.205F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F, 0.25F}),
                new Move("kreuzhieb", 24F, false, 0F, Map.of("hit", new float[] {11.2F}, "reach", new float[] {2.189F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.038F, 0.163F, 0.331F, 0.454F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F}),
                new Move("fluegelschlag", 23F, false, 0F, Map.of("hit", new float[] {9.7F}, "reach", new float[] {2.12F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.038F, 0.163F, 0.331F, 0.454F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F}),
                new Move("stichfolge", 25.9F, false, 0F, Map.of("hit", new float[] {7.4F, 11F, 14.6F}, "reach", new float[] {2.309F, 2.309F, 2.491F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0.086F, 0.306F, 0.432F, 0.474F, 0.623F, 0.771F, 0.816F, 0.939F, 1.195F, 1.357F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F, 1.375F}),
                new Move("rolle", 25F, false, 0F, Map.of("dash", new float[] {0F}, "hit", new float[] {14.4F}, "reach", new float[] {2.233F}), new float[] {0F, 0.41F, 0.685F, 0.834F, 0.875F, 1.179F, 1.482F, 1.786F, 2.089F, 2.393F, 2.696F, 3F, 3.026F, 3.113F, 3.248F, 3.38F, 3.467F, 3.5F, 3.5F, 3.5F, 3.5F, 3.5F, 3.5F, 3.5F, 3.5F, 3.5F}),
                new Move("finte", 26.5F, false, 0F, Map.of("hit", new float[] {14.2F}, "reach", new float[] {2.079F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.035F, 0.35F, 0.77F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F, 0.938F}),
                new Move("sturzflug", 40F, false, 0F, Map.of("hit", new float[] {18.6F}, "jump", new float[] {6F}, "reach", new float[] {1.552F}), new float[] {}),
                new Move("acht", 34F, false, 0F, Map.of("hit", new float[] {7.9F, 12.9F, 17.9F, 22.9F}, "reach", new float[] {2.234F, 2.165F, 2.231F, 2.163F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0.062F, 0.265F, 0.538F, 0.738F, 0.812F, 0.875F, 1.077F, 1.35F, 1.551F, 1.625F, 1.687F, 1.89F, 2.163F, 2.363F, 2.438F, 2.5F, 2.702F, 2.975F, 3.176F, 3.25F, 3.25F, 3.25F, 3.25F, 3.25F, 3.25F, 3.25F, 3.25F, 3.25F, 3.25F}),
                new Move("windmuehle", 39.2F, false, 0F, Map.of("hit", new float[] {7.8F, 12F, 16.2F, 20.4F, 24.6F, 28.8F}, "reach", new float[] {2.139F, 2.147F, 2.186F, 2.139F, 2.182F, 2.124F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0.045F, 0.145F, 0.25F, 0.31F, 0.342F, 0.436F, 0.544F, 0.617F, 0.642F, 0.727F, 0.836F, 0.92F, 0.946F, 1.019F, 1.127F, 1.22F, 1.252F, 1.312F, 1.417F, 1.518F, 1.562F, 1.607F, 1.708F, 1.813F, 1.873F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F, 1.875F}),
                new Move("rueckkehr", 24F, false, 0F, Map.of("dash", new float[] {0F, 7.5F}, "hit", new float[] {11.5F}, "reach", new float[] {2.289F}), new float[] {0F, -0.95F, -1.697F, -2.249F, -2.619F, -2.819F, -2.875F, -2.875F, -2.8F, -2.13F, -0.833F, 0.442F, 1.139F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F, 1.25F}),
                new Move("federschritt", 23F, false, 0F, Map.of("dash", new float[] {3F, 9F}, "hit", new float[] {6.6F, 12.6F}, "reach", new float[] {2.274F, 2.164F}), new float[] {0F, 0F, 0F, 0F, 0.026F, 0.113F, 0.248F, 0.38F, 0.467F, 0.5F, 0.526F, 0.613F, 0.748F, 0.88F, 0.967F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F}),
                new Move("schwanengesang", 54.2F, false, 0F, Map.of("hit", new float[] {6.6F, 11.2F, 16.7F, 20.2F, 31.7F}, "reach", new float[] {2.155F, 2.132F, 2.089F, 2.09F, 2.217F}), new float[] {0F, 0F, 0F, 0F, 0F, 0.046F, 0.192F, 0.37F, 0.479F, 0.507F, 0.593F, 0.766F, 0.925F, 0.996F, 1.016F, 1.075F, 1.167F, 1.283F, 1.411F, 1.542F, 1.664F, 1.767F, 1.84F, 1.874F, 1.972F, 2.058F, 2.107F, 2.125F, 2.161F, 2.323F, 2.573F, 2.778F, 2.87F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F, 2.875F}),
                new Move("blockt", 11F, false, 0F, Map.of(), new float[] {}),
                new Move("blockt2", 11F, false, 0F, Map.of(), new float[] {}),
                new Move("droht", 35F, false, 0F, Map.of(), new float[] {}),
                new Move("droht2", 26F, false, 0F, Map.of("clang", new float[] {7F}), new float[] {}),
                new Move("waffenspiel", 31F, false, 0F, Map.of(), new float[] {}),
                new Move("siegt", 50F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_vorn", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_hinten", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_links", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_rechts", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("ausweichen_l", 14F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("ausweichen_r", 14F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("ausweichen_h", 15F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("getroffen_vorn2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_hinten2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_links2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("getroffen_rechts2", 10F, false, 0F, Map.of(), new float[] {}),
                new Move("ausweichen_l2", 14F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("ausweichen_r2", 14F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}),
                new Move("ausweichen_h2", 15F, false, 0F, Map.of("dash", new float[] {0F}), new float[] {}));
    }
}
