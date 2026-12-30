package io.github.sirschrolli.kingdomsatwar.world.ambience;

/**
 * Eine Stimme der Umgebung (seit 2.0): was klingt, wann, und <b>wo es sitzt</b> – die Amsel im echten Baum, der Frosch am echten Ufer. Wie sie
 * sich verhält, gehört zur Stimme; wie oft sie in einem Biom vorkommt, steht in {@link AmbienceProfiles}.
 *
 * @param sound   Name des Einzelklangs ({@code ambient.spot.*}); bei Fliegenden auch eine Schleife ({@code ambient.loop.*})
 * @param when    wann
 * @param home    wo sie sitzt
 * @param near    kleinste Entfernung (Blöcke)
 * @param far     größte Entfernung (Blöcke)
 * @param volume  Lautstärke
 * @param pitch   Tonhöhe
 * @param min     so oft singt sie mindestens hintereinander von derselben Stelle
 * @param max     so oft höchstens
 * @param pause   kürzeste Pause dazwischen (Sekunden)
 * @param rest    längste Pause dazwischen (Sekunden)
 * @param answer  wie wahrscheinlich eine zweite antwortet (0 bis 1)
 * @param speed   mehr als 0: Sie zieht vorbei, so schnell (Blöcke je Sekunde)
 */
public record Voice(String sound, When when, Habitat home, int near, int far, float volume, float pitch, int min, int max, float pause, float rest,
        float answer, float speed) {

    /** Ein einzelner Laut irgendwo ringsum. */
    public static Voice of(String sound, Habitat home, int near, int far) {
        return new Voice(sound, When.ALWAYS, home, near, far, 1.0f, 1.0f, 1, 1, 0.0f, 0.0f, 0.0f, 0.0f);
    }

    public Voice when(When next) {
        return new Voice(this.sound, next, this.home, this.near, this.far, this.volume, this.pitch, this.min, this.max, this.pause, this.rest, this.answer,
                this.speed);
    }

    public Voice loud(float next) {
        return new Voice(this.sound, this.when, this.home, this.near, this.far, next, this.pitch, this.min, this.max, this.pause, this.rest, this.answer,
                this.speed);
    }

    public Voice pitched(float next) {
        return new Voice(this.sound, this.when, this.home, this.near, this.far, this.volume, next, this.min, this.max, this.pause, this.rest, this.answer,
                this.speed);
    }

    /** Singt von derselben Stelle mehrmals. */
    public Voice sings(int least, int most, float shortest, float longest) {
        return new Voice(this.sound, this.when, this.home, this.near, this.far, this.volume, this.pitch, least, most, shortest, longest, this.answer,
                this.speed);
    }

    /** Oft antwortet eine zweite. */
    public Voice answered(float chance) {
        return new Voice(this.sound, this.when, this.home, this.near, this.far, this.volume, this.pitch, this.min, this.max, this.pause, this.rest, chance,
                this.speed);
    }

    /** Zieht vorbei (Blöcke je Sekunde). */
    public Voice passing(float blocks) {
        return new Voice(this.sound, this.when, this.home, this.near, this.far, this.volume, this.pitch, this.min, this.max, this.pause, this.rest,
                this.answer, blocks);
    }

    public Voice at(Habitat next, int nearest, int farthest) {
        return new Voice(this.sound, this.when, next, nearest, farthest, this.volume, this.pitch, this.min, this.max, this.pause, this.rest, this.answer,
                this.speed);
    }
}
