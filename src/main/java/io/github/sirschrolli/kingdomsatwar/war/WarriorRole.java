package io.github.sirschrolli.kingdomsatwar.war;

/**
 * Die Krieger eines fremden Reichs. Seit 2.0 sind es dreiundzwanzig Rollen, der Kriegshund und der Streitwagen, jede mit eigener Ausrüstung, eigener Waffe und eigener Art zu
 * kämpfen (siehe {@code entity.realm.troop}); neue kommen ans Ende.
 *
 * @param health    Lebenspunkte
 * @param armor     Rüstungswert (die Rüstung ist Teil des Aussehens)
 * @param toughness Rüstungshärte
 * @param attack    Grundschaden (dazu kommt die Waffe)
 * @param speed     Laufgeschwindigkeit
 * @param knockback Rückstoßfestigkeit
 * @param variants  Anzahl der Gesichter (Texturen; seit 2.0 nur noch für die Turnierritter)
 * @param xp        Erfahrung beim Sieg
 */
public enum WarriorRole {
    /** Fußknecht mit Schwert und Schild. */
    FOOTMAN("footman", 40.0, 10.0, 1.0, 3.0, 0.30, 0.2, 3, 10),
    /** Bogenschütze auf dem Wehrgang. */
    ARCHER("archer", 28.0, 5.0, 0.0, 6.0, 0.31, 0.0, 3, 10),
    /** Armbrustschütze auf den Türmen. */
    CROSSBOWMAN("crossbowman", 34.0, 10.0, 1.0, 8.0, 0.28, 0.1, 2, 12),
    /** Ritter in Plattenrüstung, Wache im Thronsaal. */
    KNIGHT("knight", 70.0, 17.0, 5.0, 4.5, 0.28, 0.5, 2, 25),
    /** Hauptmann am Tor: führt die Wachen an. */
    CAPTAIN("captain", 130.0, 16.0, 4.0, 6.5, 0.30, 0.6, 1, 50),
    /** Der Herrscher selbst. */
    LORD("lord", 180.0, 16.0, 6.0, 7.0, 0.30, 0.8, 1, 120),

    // ---- seit 2.0: das Fußvolk
    /** Pikenier: hält mit dem langen Spieß auf Abstand und stemmt sich gegen Reiter. */
    PIKEMAN("pikeman", 38.0, 9.0, 1.0, 6.0, 0.28, 0.3, 1, 12),
    /** Doppelsöldner mit dem Bidenhänder: schlägt Breschen. */
    GREATSWORD("greatsword", 60.0, 11.0, 2.0, 8.0, 0.29, 0.4, 1, 22),
    /** Hellebardier: haut, sticht und hakt Reiter aus dem Sattel. */
    HALBERDIER("halberdier", 50.0, 12.0, 2.0, 4.5, 0.28, 0.4, 1, 18),
    /** Berserker mit zwei Äxten: reißt Schilde herunter und wird verwundet nur wilder. */
    BERSERKER("berserker", 70.0, 5.0, 0.0, 1.5, 0.33, 0.5, 1, 22),
    // ---- Schützen und Werfer
    /** Langbogenschütze: schießt am weitesten, auf Befehl mit Feuer. */
    LONGBOWMAN("longbowman", 32.0, 6.0, 0.0, 7.5, 0.30, 0.0, 1, 14),
    /** Armbrustschütze mit Setzschild. */
    PAVISIER("pavisier", 38.0, 11.0, 1.0, 9.0, 0.27, 0.2, 1, 15),
    /** Wirft brennende Töpfe über die eigene Linie. */
    FIREPOT("firepot", 32.0, 5.0, 0.0, 5.0, 0.30, 0.0, 1, 15),
    // ---- Helfer
    /** Feldheiler: verbindet Verwundete. */
    HEALER("healer", 34.0, 4.0, 0.0, 3.0, 0.31, 0.0, 1, 15),
    /** Trommler: treibt die eigenen Leute an. */
    DRUMMER("drummer", 36.0, 7.0, 0.0, 4.0, 0.29, 0.0, 1, 14),
    /** Bannerträger: macht Mut; wo sein Banner weht, weicht keiner. */
    BANNERMAN("bannerman", 62.0, 13.0, 2.0, 5.0, 0.29, 0.5, 1, 24),
    /** Kampfmagier: Feuer und Blitz. */
    BATTLEMAGE("battlemage", 50.0, 6.0, 2.0, 7.0, 0.29, 0.1, 1, 32),
    // ---- die Besonderen
    /** Meuchler: kommt von hinten. */
    ASSASSIN("assassin", 44.0, 6.0, 0.0, 8.0, 0.36, 0.0, 1, 26),
    /** Leibgarde des Herrschers, je Haus mit eigenem Helm. */
    GUARD("guard", 100.0, 18.0, 6.0, 7.0, 0.29, 0.6, 1, 38),
    /** Drachenjäger: Netze und schwere Bolzen. */
    DRAGONHUNTER("dragonhunter", 56.0, 12.0, 3.0, 11.0, 0.30, 0.3, 1, 28),
    // ---- zu Pferd
    /** Lanzenreiter: reitet mit eingelegter Lanze an. */
    LANCER("lancer", 64.0, 16.0, 4.0, 9.0, 0.30, 0.5, 1, 30),
    /** Berittener Bogenschütze: umkreist seinen Gegner. */
    HORSE_ARCHER("horse_archer", 36.0, 7.0, 0.0, 5.5, 0.31, 0.1, 1, 22),
    /** Späher: sieht, wen er sehen soll, und bläst ins Horn. */
    SCOUT("scout", 34.0, 5.0, 0.0, 2.0, 0.34, 0.0, 1, 14),
    /** Kriegshund: springt und verbeißt sich ({@code WarHoundEntity}); auf der Burg ein Wachhund mit feiner Nase. */
    HOUND("hound", 42.0, 8.0, 1.0, 5.0, 0.36, 0.3, 4, 12),
    /** Streitwagen: zwei Rosse, Lenker und Schütze ({@code WarChariotEntity}); er überrennt, was ihm vor die Hufe kommt. */
    CHARIOT("chariot", 190.0, 10.0, 2.0, 9.0, 0.30, 1.0, 4, 45),
    /** Drachenreiter: schießt aus dem Sattel eines Drachen, der unter ihm Feuer speit (siehe {@code entity.dragon.wild.SkyRiders}). */
    DRAGON_RIDER("dragon_rider", 64.0, 14.0, 3.0, 6.5, 0.30, 0.4, 1, 50);

    private final String id;
    private final double health;
    private final double armor;
    private final double toughness;
    private final double attack;
    private final double speed;
    private final double knockback;
    private final int variants;
    private final int xp;

    WarriorRole(String id, double health, double armor, double toughness, double attack, double speed, double knockback, int variants,
            int xp) {
        this.id = id;
        this.health = health;
        this.armor = armor;
        this.toughness = toughness;
        this.attack = attack;
        this.speed = speed;
        this.knockback = knockback;
        this.variants = variants;
        this.xp = xp;
    }

    public String id() {
        return this.id;
    }

    /** Name des Lebewesens in der Registry ("realm_footman" …). */
    public String entityId() {
        return "realm_" + this.id;
    }

    public double health() {
        return this.health;
    }

    public double armor() {
        return this.armor;
    }

    public double toughness() {
        return this.toughness;
    }

    public double attack() {
        return this.attack;
    }

    public double speed() {
        return this.speed;
    }

    public double knockback() {
        return this.knockback;
    }

    public int variants() {
        return this.variants;
    }

    public int xp() {
        return this.xp;
    }

    /** Kein Mann mit Waffe, sondern ein Tier oder ein Gespann (mit eigener Gestalt und eigener Art zu kämpfen)? */
    public boolean beast() {
        return this == HOUND || this == CHARIOT;
    }

    /** Schießt mit dem Bogen? */
    public boolean archer() {
        return this == ARCHER || this == LONGBOWMAN || this == HORSE_ARCHER || this == DRAGON_RIDER;
    }

    /** Schießt mit der Armbrust? */
    public boolean crossbow() {
        return this == CROSSBOWMAN || this == PAVISIER || this == DRAGONHUNTER;
    }

    /** Kämpft aus der Ferne (auch Werfer und Kampfmagier)? */
    public boolean ranged() {
        return this.archer() || this.crossbow() || this == FIREPOT || this == BATTLEMAGE;
    }

    /** Hilft den anderen, statt selbst zu kämpfen? */
    public boolean support() {
        return this == HEALER || this == DRUMMER || this == BANNERMAN;
    }

    /** Kämpft im Sattel (eines Pferdes)? */
    public boolean mounted() {
        return this == LANCER || this == HORSE_ARCHER;
    }

    /** Kommt auf einem Drachen? */
    public boolean flies() {
        return this == DRAGON_RIDER;
    }

    /** Wer seinen Posten nicht verlässt, solange niemand angreift (Schützen, Ritter, Leibgarde); die anderen gehen umher. */
    public boolean patrols() {
        return switch (this) {
            case FOOTMAN, CAPTAIN, PIKEMAN, GREATSWORD, HALBERDIER, BERSERKER, HEALER, LANCER, HORSE_ARCHER, SCOUT -> true;
            default -> false;
        };
    }

    public static WarriorRole byId(String id) {
        for (WarriorRole role : values()) {
            if (role.id.equals(id)) {
                return role;
            }
        }
        return FOOTMAN;
    }
}
