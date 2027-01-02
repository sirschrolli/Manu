package io.github.sirschrolli.kingdomsatwar.games;

import java.util.List;

/**
 * Die Kämpfer der Großen Arena (seit 2.0), vom leichtesten bis zum Champion. Jeder hat seine Waffe, seine Art zu fechten und genau eine besondere Kunst (die Bewegungen dazu stehen in
 * {@code tools/entitygen/rulers/truppen_arena_moves.py}, das Aussehen in {@code truppen_arena.py}). Der Letzte, {@link #MASTER}, kämpft nicht: Er leitet die Arena.
 */
public enum Fighter {
    /** Bartel der Bäcker: Brotschieber; wirft eine Wolke Mehl. */
    BAKER("baecker", "halberd", 140, 7.0f, 0.28f, 3.3, 0.10f, new Special("mehlwolke", 0.0, 5.0, 170),
            List.of(cut("rundhieb", 3.4, 9, 1.0f), cut("spalter", 3.5, 7, 1.25f), thrust("stielstoss", 2.4, 6, 0.8f), cut("knieholz", 3.0, 5, 0.9f))),
    /** Kessel-Kunz: Schöpfkelle und Topfdeckel; schlägt auf den Deckel, dass allen die Ohren klingen. */
    KETTLE("kessel", "sword", 180, 8.0f, 0.28f, 2.9, 0.50f, new Special("topfschlag", 0.0, 6.0, 210),
            List.of(cut("oberhau", 2.9, 9, 1.0f), cut("doppelhau", 2.9, 8, 0.65f), cut("schildstoss", 2.4, 7, 0.8f), cut("drehhau", 2.8, 5, 1.1f))),
    /** Netz-Jutta: Dreizack und Netz; wirft das Netz. */
    NET("netz", "pike", 220, 9.0f, 0.30f, 4.2, 0.08f, new Special("netzwurf", 4.0, 14.0, 200),
            List.of(thrust("stoss", 4.6, 10, 1.0f), thrust("stoss_hoch", 4.6, 7, 1.15f), thrust("doppelstoss", 4.4, 8, 0.7f), thrust("schaftstoss", 2.3, 6, 0.6f))),
    /** Reineke der Fuchs: zwei Messer; schlägt Haken. */
    FOX("fuchs", "knives", 250, 9.0f, 0.34f, 3.4, 0.12f, new Special("haken", 3.0, 10.0, 130),
            List.of(cut("doppelzahn", 2.7, 10, 0.6f), spin("wirbelklinge", 2.5, 7, 0.6f), thrust("genickstich", 4.0, 7, 1.2f), new Art("messerwurf", 5.0, 15.0, 6, 70, 12, 7, 26.0f, 0.0f, 0.0f))),
    /** Der Eber: Baumhammer; lässt ihn fallen, dass die Erde bebt. */
    BOAR("eber", "great", 340, 13.0f, 0.27f, 3.4, 0.05f, new Special("baumfall", 0.0, 7.0, 190),
            List.of(cut("zornhau", 3.5, 9, 1.0f), cut("rundhieb", 3.5, 9, 1.0f), cut("knieholz", 3.1, 6, 0.9f), cut("unterhau", 3.3, 6, 1.1f))),
    /** Isgard die Nordfrau: zwei Äxte; wirft sie beide, und sie kommen zurück. */
    NORTH("nord", "axes", 370, 12.0f, 0.31f, 3.1, 0.10f, new Special("axtwurf", 3.5, 16.0, 220),
            List.of(cut("wechsel", 2.9, 10, 0.6f), cut("kreuz", 2.7, 8, 1.2f), spin("wirbel", 2.9, 6, 0.55f), new Art("sprung", 3.2, 7.5, 9, 90, 16, 7, 24.0f, 1.3f, 65.0f))),
    /** Veit Himmelhoch: Hellebarde und Federturm; springt am Stab über einen hinweg. */
    PLUME("turm", "halberd", 420, 13.0f, 0.30f, 3.9, 0.15f, new Special("stabsprung", 3.0, 10.0, 170),
            List.of(thrust("stoss", 4.4, 9, 1.0f), thrust("doppelstoss", 4.3, 8, 0.7f), cut("rundhieb", 3.5, 8, 1.0f), cut("haken", 3.6, 6, 0.8f), cut("spalter", 3.6, 6, 1.3f))),
    /** Fechtmeister Alberich: Langschwert; wartet in der Hut, und wer ihn dann schlägt, hat verloren. */
    FENCER("fecht", "long", 480, 14.0f, 0.31f, 3.4, 0.35f, new Special("meisterhut", 0.0, 4.5, 150),
            List.of(cut("zornhau", 3.3, 9, 1.0f), cut("windmuehle", 3.2, 7, 0.7f), thrust("halbschwert", 3.4, 8, 1.0f), cut("unterhau", 3.2, 6, 1.1f), spin("wirbelhau", 3.2, 6, 0.9f))),
    /** Leonhard der Löwe, der Champion: Bidenhänder; springt wie ein Löwe, dreimal. */
    LION("loewe", "great", 680, 17.0f, 0.32f, 3.5, 0.25f, new Special("loewensprung", 2.5, 12.0, 200),
            List.of(cut("zornhau", 3.6, 9, 1.0f), cut("windmuehle", 3.5, 8, 0.7f), spin("wirbelhau", 3.5, 7, 0.9f), cut("rundhieb", 3.6, 7, 1.0f), cut("unterhau", 3.4, 6, 1.1f))),
    /** Der Arenameister. */
    MASTER("meister", "court", 40, 1.0f, 0.26f, 3.0, 0.0f, new Special("", 0.0, 0.0, 0), List.of());

    /** Ein Angriff: aus welchem Abstand, wie gern, wie lange danach nicht wieder, wie lange er danach wartet, bis wann er sich noch mitdreht, was ein Treffer wiegt, wie breit er trifft. */
    public record Art(String clip, double min, double max, int weight, int rest, int pause, int track, float turn, float factor, float half) {}

    /** Seine eine besondere Kunst: aus welchem Abstand, und so lange (Ticks) liegt zwischen zweien. */
    public record Special(String clip, double min, double max, int rest) {}

    /** Die neun, die kämpfen. */
    public static final List<Fighter> LADDER = List.of(BAKER, KETTLE, NET, FOX, BOAR, NORTH, PLUME, FENCER, LION);

    public final String id;
    /** Seine Kampfart (Name der Bewegungen). */
    public final String moves;
    public final int health;
    public final float damage;
    public final float speed;
    /** In diesem Abstand umkreist er seinen Gegner. */
    public final double ring;
    /** So oft wehrt er einen Hieb ab. */
    public final float guard;
    public final Special special;
    public final List<Art> arts;

    Fighter(String id, String moves, int health, float damage, float speed, double ring, float guard, Special special, List<Art> arts) {
        this.id = id;
        this.moves = moves;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.ring = ring;
        this.guard = guard;
        this.special = special;
        this.arts = arts;
    }

    private static Art cut(String clip, double max, int weight, float factor) {
        return new Art(clip, 0.0, max, weight, 55, 16, 7, 14.0f, factor, 75.0f);
    }

    private static Art thrust(String clip, double max, int weight, float factor) {
        return new Art(clip, 0.0, max, weight, 50, 16, 7, 18.0f, factor, 30.0f);
    }

    private static Art spin(String clip, double max, int weight, float factor) {
        return new Art(clip, 0.0, max, weight, 120, 20, 5, 10.0f, factor, 180.0f);
    }

    public static Fighter of(int index) {
        return values()[Math.clamp(index, 0, values().length - 1)];
    }

    /** Sein Platz auf der Leiter (0 bis 8). */
    public int rung() {
        return Math.min(this.ordinal(), LADDER.size());
    }

    public boolean fights() {
        return this != MASTER;
    }

    public String nameKey() {
        return (this == MASTER ? "entity.kingdomsatwar.arena_" : "boss.kingdomsatwar.arena_") + this.id;     // (der Meister kämpft nicht und hat keine Leiste)
    }
}
