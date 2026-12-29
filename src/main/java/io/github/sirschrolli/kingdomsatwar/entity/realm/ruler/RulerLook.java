package io.github.sirschrolli.kingdomsatwar.entity.realm.ruler;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RulerHead;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;

/**
 * Die Gestalt eines Herrschers und wie sie sich trägt (seit 2.0): die vier großen Herrscher mit eigenem Leib, eigener Waffe und eigenen
 * Bewegungen ({@code assets/kingdomsatwar/ruler/<id>.moves}) – und die vier Kampfarten der kleineren Reiche, in denen jeder Herrscher
 * anders aussieht (LordTraits im Spielclient würfelt Gesicht, Haar, Rüstung und Farben aus der Kennung des Reichs).
 */
public enum RulerLook {
    /** König Harald der Graue: Kriegshammer und Turmschild – schwer, langsam, der Boden bebt. */
    HARALD("harald", 1.20f, 0.092, 0.205, 11.0f, 2.6, 130.0f, 0x8A4FC0, () -> ModSounds.ROBBER_KNIGHT_SWING.get(), 0.72f),
    /** Herzogin Morwen: die Rabensense – weite Bögen, einhaken, heranziehen. */
    MORWEN("morwen", 1.10f, 0.108, 0.25, 17.0f, 3.1, 95.0f, 0xA62A2A, () -> ModSounds.PHASMOR_SWING.get(), 0.80f),
    /** Fürst Kasimir: die Doppelklinge – ein Rad aus Stahl. */
    KASIMIR("kasimir", 1.10f, 0.125, 0.26, 19.0f, 2.7, 100.0f, 0xD38A2C, () -> ModSounds.PHASMOR_SWING.get(), 1.0f),
    /** Graf Ansgar: zwei Silberklingen – Parade und Antwort. */
    ANSGAR("ansgar", 1.06f, 0.128, 0.28, 24.0f, 2.8, 85.0f, 0x3F8B4C, () -> ModSounds.PHASMOR_SWING.get(), 1.25f),
    /** Der Ritter: Langschwert und Wappenschild – gerade, sauber, gedeckt. */
    KNIGHT("knight", 1.08f, 0.112, 0.25, 17.0f, 2.7, 95.0f, 0xC8CCD4, () -> ModSounds.ROBBER_KNIGHT_SWING.get(), 1.05f),
    /** Der Haudegen: die Streitaxt – alles Wucht, kaum Deckung. */
    BRUTE("brute", 1.15f, 0.104, 0.245, 13.0f, 2.5, 115.0f, 0xB4552A, () -> ModSounds.ROBBER_KNIGHT_SWING.get(), 0.80f),
    /** Der Fechter: Rapier und Linkhand – Stiche, Paraden, schnelle Füße. */
    FENCER("fencer", 1.03f, 0.130, 0.29, 25.0f, 3.0, 72.0f, 0xE0C878, () -> ModSounds.PHASMOR_SWING.get(), 1.4f),
    /** Der Fuchs: Falchion und kleine Armbrust, Rauch und Sand – nie dort, wo man hinschlägt. */
    FOX("fox", 1.03f, 0.124, 0.29, 24.0f, 2.7, 74.0f, 0xD0702C, () -> ModSounds.PHASMOR_SWING.get(), 1.1f);

    private final String id;
    private final float scale;
    private final double walk;
    private final double run;
    private final float turn;
    private final double distance;
    private final float poise;
    private final int color;
    private final Supplier<SoundEvent> swing;
    private final float pitch;

    RulerLook(String id, float scale, double walk, double run, float turn, double distance, float poise, int color, Supplier<SoundEvent> swing,
            float pitch) {
        this.id = id;
        this.scale = scale;
        this.walk = walk;
        this.run = run;
        this.turn = turn;
        this.distance = distance;
        this.poise = poise;
        this.color = color;
        this.swing = swing;
        this.pitch = pitch;
    }

    /** Die Gestalt des ersten Herrschers eines Reichs. */
    public static RulerLook of(Realm realm) {
        return of(RulerHead.first(realm));
    }

    /** Die Gestalt eines Herrschers (auch der Erben der vier großen: Sie kämpfen wie die Herrscher der kleineren Reiche). */
    public static RulerLook of(RulerHead head) {
        if (head.great()) {
            return switch (head.realm().id()) {
                case "rabenstein" -> MORWEN;
                case "dornfels" -> KASIMIR;
                case "silberau" -> ANSGAR;
                default -> HARALD;
            };
        }
        // die kleineren Reiche: wie einer kämpft, sagt sein Beiname
        String epithet = head.epithet();
        return switch (epithet == null ? "" : epithet) {
            case "bold", "iron", "grim", "great", "red" -> BRUTE;
            case "young", "splendid", "quiet", "fair", "proud" -> FENCER;
            case "cunning", "black", "lame", "wise" -> FOX;
            default -> KNIGHT;                                                              // fromm, streng, gerecht, alt, milde, freigebig
        };
    }

    /** Einer der vier großen Herrscher mit fester Gestalt? */
    public boolean great() {
        return this.ordinal() <= ANSGAR.ordinal();
    }

    /** Trägt er in der ersten Phase einen Schild? */
    public boolean shielded() {
        return this == HARALD || this == KNIGHT;
    }

    public static RulerLook byId(String id) {
        for (RulerLook look : values()) {
            if (look.id.equals(id)) {
                return look;
            }
        }
        return HARALD;
    }

    /** Lebenskraft nach Rang: vom Baron bis zum König. */
    public static double life(Realm.Kind kind) {
        return switch (kind) {
            case BARONY -> 1200.0;
            case COUNTY -> 1600.0;
            case MARCH -> 1800.0;
            case PRINCIPALITY -> 2000.0;
            case DUCHY -> 2400.0;
            case KINGDOM -> 3000.0;
        };
    }

    /** Wie hart er zuschlägt, nach Rang. */
    public static float might(Realm.Kind kind) {
        return switch (kind) {
            case BARONY -> 0.84f;
            case COUNTY -> 0.92f;
            case MARCH -> 0.96f;
            case PRINCIPALITY -> 1.0f;
            case DUCHY -> 1.06f;
            case KINGDOM -> 1.14f;
        };
    }

    public String id() {
        return this.id;
    }

    /** Größer als ein Mensch: so sehr ist das Modell vergrößert. */
    public float scale() {
        return this.scale;
    }

    /** Schritt und Lauf (Blöcke je Tick). */
    public double walk() {
        return this.walk;
    }

    public double run() {
        return this.run;
    }

    /** So schnell dreht er sich zum Gegner (Grad je Tick). */
    public float turn() {
        return this.turn;
    }

    /** Diesen Abstand sucht er im Kampf (Blöcke). */
    public double distance() {
        return this.distance;
    }

    /** Standfestigkeit: So viel Schaden bringt ihn ins Wanken. */
    public float poise() {
        return this.poise;
    }

    /** Wie oft er einen Schlag von vorn mit Schild oder Waffe abfängt, wenn er gerade nichts anderes tut (0 bis 1). */
    public float guard() {
        return switch (this) {
            case HARALD -> 0.32f;
            case MORWEN -> 0.14f;
            case KASIMIR -> 0.18f;
            case ANSGAR -> 0.24f;
            case KNIGHT -> 0.30f;
            case BRUTE -> 0.12f;
            case FENCER -> 0.24f;
            case FOX -> 0.10f;
        };
    }

    /** Wie oft er stattdessen zur Seite tritt (Harald und der Haudegen nie). */
    public float evade() {
        return switch (this) {
            case HARALD, BRUTE -> 0.0f;
            case MORWEN -> 0.16f;
            case KASIMIR -> 0.14f;
            case ANSGAR -> 0.18f;
            case KNIGHT -> 0.06f;
            case FENCER -> 0.22f;
            case FOX -> 0.26f;
        };
    }

    public int color() {
        return this.color;
    }

    public SoundEvent swing() {
        return this.swing.get();
    }

    /** Tonhöhe seiner Hiebe. */
    public float pitch() {
        return this.pitch;
    }

    public RulerTimes.Table moves() {
        return RulerTimes.of(this.id);
    }
}
