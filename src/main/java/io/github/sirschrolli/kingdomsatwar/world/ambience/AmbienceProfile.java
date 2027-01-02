package io.github.sirschrolli.kingdomsatwar.world.ambience;

import java.util.ArrayList;
import java.util.List;

/**
 * Die Klangwelt eines Bioms: was ringsum weht, plätschert und zirpt ({@link Bed}), wer sich meldet ({@link Spot}) und wie es darunter in den
 * Höhlen klingt ({@link CaveFlavor}). Die Namen verweisen auf {@link io.github.sirschrolli.kingdomsatwar.registry.AmbientSounds}; abgespielt
 * wird alles auf der Client-Seite ({@code client.ambience.BiomeAmbience}).
 *
 * @param beds  Teppiche
 * @param spots Stimmen
 * @param cave  die Höhlen darunter
 */
public record AmbienceProfile(List<Bed> beds, List<Spot> spots, CaveFlavor cave) {

    /**
     * Ein Teppich: vier Schleifen ringsum in der Welt. Er hat also Richtungen und kommt drinnen durch Tür und Fenster – oder, was überall in der Luft
     * liegt (das Dröhnen der Leere), aus den vier Richtungen, in die es am weitesten geht.
     *
     * @param sound  Name: {@code ambient.loop.*}
     * @param volume Lautstärke im Freien
     * @param when   wann
     * @param indoor Anteil, der in Häusern und Höhlen bleibt (0 = kommt nur von draußen herein, 1 = überall gleich laut, auch tief unter der Erde)
     * @param high   Zuwachs hoch über dem Land (Wind auf Gipfeln)
     * @param gust   wie stark er in Böen an- und abschwillt (0 bis 1)
     */
    public record Bed(String sound, float volume, When when, float indoor, float high, float gust) {}

    /**
     * Eine Stimme, die hier zu Hause ist.
     *
     * @param voice     wer
     * @param perMinute wie oft im Schnitt pro Minute eine anfängt (zur besten Zeit weit öfter, siehe {@link When})
     */
    public record Spot(Voice voice, float perMinute) {
        public String sound() {
            return this.voice.sound();
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Kurzschreibweise für die Profile. */
    public static final class Builder {
        /** Wind: weht stärker, wenn es regnet, und lässt kurz davor nach. */
        private static final When WINDY = new When(0.85f, 0.8f, 1.0f, 0.95f, 1, 0.9f, 1.25f, 1.15f, 1.25f, 0.7f);
        private final List<Bed> beds = new ArrayList<>();
        private final List<Spot> spots = new ArrayList<>();
        private CaveFlavor cave = CaveFlavor.PLAIN;

        private Builder() {}

        /** Wind ringsum: in Böen, auf Gipfeln stärker. */
        public Builder wind(String loop, float volume) {
            this.beds.add(new Bed(loop, volume, WINDY, 0.0f, 0.7f, 0.7f));
            return this;
        }

        /** Etwas, das ringsum in der Luft liegt (Grillen, ferne Vögel, Zikaden). */
        public Builder air(String loop, float volume, When when) {
            this.beds.add(new Bed(loop, volume, when, 0.0f, 0.0f, 0.2f));
            return this;
        }

        /** Was in fremden Welten überall in der Luft liegt ({@code indoor} = Anteil drinnen, 1 = auch tief unter der Erde); schwillt langsam an und ab. */
        public Builder everywhere(String loop, float volume, float indoor) {
            return this.everywhere(loop, volume, indoor, 0.0f, When.ALWAYS);
        }

        /** Dasselbe, hoch oben lauter ({@code high}) und nur zu bestimmten Zeiten. */
        public Builder everywhere(String loop, float volume, float indoor, float high, When when) {
            this.beds.add(new Bed(loop, volume, when, indoor, high, 0.35f));
            return this;
        }

        /** Eine Stimme und wie oft je Minute sie anfängt. */
        public Builder voice(Voice voice, float perMinute) {
            this.spots.add(new Spot(voice, perMinute));
            return this;
        }

        /** Dieselbe Stimme, hier öfter oder seltener: ersetzt die vorhandene. */
        public Builder instead(Voice voice, float perMinute) {
            this.without(voice);
            return this.voice(voice, perMinute);
        }

        /** Diese Stimme gibt es hier nicht. */
        public Builder without(Voice voice) {
            this.spots.removeIf(spot -> spot.voice().equals(voice));
            return this;
        }

        public Builder cave(CaveFlavor flavor) {
            this.cave = flavor;
            return this;
        }

        public AmbienceProfile build() {
            return new AmbienceProfile(List.copyOf(this.beds), List.copyOf(this.spots), this.cave);
        }
    }
}
