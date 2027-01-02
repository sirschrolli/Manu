package io.github.sirschrolli.kingdomsatwar.entity.boss.iridia;

import org.jspecify.annotations.Nullable;

/** Was Iridia gerade tut. Die Bewegungen dazu stehen in tools/wesen/iridia_clips.py; wie lange sie dauern und wann darin etwas geschieht, sagt {@link IridiaClips}. */
public enum IridiaAct {
    NONE(IridiaForm.CATERPILLAR, null, 0),
    // ---- die Raupe
    /** Sie bricht aus dem Gras und kriecht herbei. */
    ENTER(IridiaForm.CATERPILLAR, null, 0),
    /** Aufbäumen, die Gabel im Nacken glüht: Jetzt beginnt der Kampf. */
    THREATEN(IridiaForm.CATERPILLAR, "drohen"),
    BITE(IridiaForm.CATERPILLAR, "biss"),
    /** Drei Schüsse Seide. */
    SPIT(IridiaForm.CATERPILLAR, "spucken"),
    /** Der Rücken wird rund, alle Dornen schnellen los. */
    BRISTLES(IridiaForm.CATERPILLAR, "borsten"),
    CURL(IridiaForm.CATERPILLAR, "einrollen"),
    /** Als Rad über den Platz. */
    ROLL(IridiaForm.CATERPILLAR, "rollen", 0),
    UNCURL(IridiaForm.CATERPILLAR, "ausrollen"),
    /** Gegen etwas Hartes gerollt: Sie liegt auf dem Rücken. */
    DAZED(IridiaForm.CATERPILLAR, "benommen", 100),
    /** Zum Haken unter der Glockenblume. */
    LEAVE(IridiaForm.CATERPILLAR, null, 0),
    /** Sie spinnt sich ein und steigt am Faden empor. */
    SPIN(IridiaForm.CATERPILLAR, "verpuppen"),
    // ---- die Puppe
    HANG(IridiaForm.CHRYSALIS, null, 0),
    /** Ein Lichtschlag, der alles fortstößt. */
    PULSE(IridiaForm.CHRYSALIS, null, 44),
    /** Die Hülle reißt. */
    TEAR(IridiaForm.CHRYSALIS, "reissen"),
    // ---- der Falter
    HATCH(IridiaForm.BUTTERFLY, "schlupf"),
    /** Die Augen auf den Flügeln: Wer hinsieht, wird verhext. */
    EYES(IridiaForm.BUTTERFLY, "augen"),
    /** Flügelsturm: Wirbel voller messerscharfer Blütenblätter. */
    STORM(IridiaForm.BUTTERFLY, "sturm"),
    SILK(IridiaForm.BUTTERFLY, "spinnen"),
    /** Hunderte Falter heben ihr Opfer in die Höhe. */
    SWARM(IridiaForm.BUTTERFLY, "schwarm"),
    /** Hinauf … */
    RISE(IridiaForm.BUTTERFLY, "gleiten", 30),
    /** … und mit den Sicheln voran herab. */
    DIVE(IridiaForm.BUTTERFLY, "sturz", 50),
    /** Die Sicheln stecken im Boden. */
    STUCK(IridiaForm.BUTTERFLY, "steckt", 64),
    CLAWS(IridiaForm.BUTTERFLY, "krallen"),
    /** Erschöpft: Niemand hat hingesehen, oder sie ist zu früh geschlüpft. */
    WEARY(IridiaForm.BUTTERFLY, null, 70);

    private static final IridiaAct[] ALL = values();

    public final IridiaForm form;
    /** Die Bewegung dazu ({@code null}: keine eigene). */
    public final @Nullable String clip;
    /** So lange dauert es (Ticks); 0: bis etwas anderes geschieht. */
    public final int ticks;

    IridiaAct(IridiaForm form, String clip) {
        this(form, clip, IridiaClips.of(form.id, clip).ticks());
    }

    IridiaAct(IridiaForm form, @Nullable String clip, int ticks) {
        this.form = form;
        this.clip = clip;
        this.ticks = ticks;
    }

    public static IridiaAct of(int ordinal) {
        return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : NONE;
    }

    /** Wann (Tick) das darin geschieht. */
    public int at(String mark) {
        return this.clip == null ? 0 : IridiaClips.of(this.form.id, this.clip).at(mark);
    }
}
