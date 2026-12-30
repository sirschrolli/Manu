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
     * Ein Teppich.
     *
     * @param sound  Name: {@code ambient.loop.*} ({@code around}) oder {@code ambient.bed.*}
     * @param around steht mit vier Schleifen ringsum in der Welt (hat also Richtungen und kommt drinnen durch Tür und Fenster); sonst ein
     *               beidohriger Teppich, der überall ist (fremde Welten)
     * @param volume Lautstärke im Freien
     * @param when   wann
     * @param indoor nur ohne {@code around}: Anteil, der in Häusern und Höhlen bleibt (1 = überall gleich laut, auch tief unter der Erde)
     * @param high   Zuwachs hoch über dem Land (Wind auf Gipfeln)
     * @param gust   wie stark er in Böen an- und abschwillt (0 bis 1)
     */
    public record Bed(String sound, boolean around, float volume, When when, float indoor, float high, float gust) {}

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
            this.beds.add(new Bed(loop, true, volume, WINDY, 0.0f, 0.7f, 0.7f));
            return this;
        }

        /** Etwas, das ringsum in der Luft liegt (Grillen, ferne Vögel, Zikaden). */
        public Builder air(String loop, float volume, When when) {
            this.beds.add(new Bed(loop, true, volume, when, 0.0f, 0.0f, 0.2f));
            return this;
        }

        /** Ein beidohriger Teppich fremder Welten ({@code indoor} = Anteil drinnen, 1 = auch tief unter der Erde). */
        public Builder everywhere(String bed, float volume, float indoor) {
            this.beds.add(new Bed(bed, false, volume, When.ALWAYS, indoor, 0.0f, 0.0f));
            return this;
        }

        /** Ein beidohriger Teppich, der hoch oben lauter wird. */
        public Builder bed(float volume, String bed, float indoor, float high) {
            this.beds.add(new Bed(bed, false, volume, When.ALWAYS, indoor, high, 0.0f));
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
