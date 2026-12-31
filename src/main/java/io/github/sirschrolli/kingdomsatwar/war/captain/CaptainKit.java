package io.github.sirschrolli.kingdomsatwar.war.captain;

import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;

/** Womit ein Hauptmann kämpft (Teil 10): Jeder führt eine andere Waffe, mit den Bewegungen und Angriffen der Truppe, aus der er kommt. */
public enum CaptainKit {
    LONG("long", WarriorRole.CAPTAIN),
    GREAT("great", WarriorRole.GREATSWORD),
    HALBERD("halberd", WarriorRole.HALBERDIER),
    AXES("axes", WarriorRole.BERSERKER),
    SWORD("sword", WarriorRole.KNIGHT);

    private final String id;
    private final WarriorRole like;

    CaptainKit(String id, WarriorRole like) {
        this.id = id;
        this.like = like;
    }

    public String id() {
        return this.id;
    }

    /** Wessen Waffe und Angriffe er hat. */
    public WarriorRole like() {
        return this.like;
    }

    /** Hat er eine Hand frei für das Horn? */
    public boolean horn() {
        return this == LONG || this == GREAT || this == HALBERD;
    }

    public static CaptainKit byId(String id) {
        for (CaptainKit kit : values()) {
            if (kit.id.equals(id)) {
                return kit;
            }
        }
        return LONG;
    }
}
