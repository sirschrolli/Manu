package io.github.sirschrolli.kingdomsatwar.entity.creature.spider;

import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EntityAttachments;
import net.minecraft.world.entity.EntityDimensions;

/**
 * Die Arten der wilden Spinnen (seit 2.0) und was sie unterscheidet: Leben vor der Härte (die verdoppelt es), Schaden eines Bisses, Tempo, Rüstung, Größe, wie gern
 * sie an die Decke geht ({@code climbs}) und wie gern sie sich am Faden herablässt, statt zu fallen ({@code threads}).
 */
public enum SpiderKind {
    /** Wolfsspinne: läuft ihre Beute nieder und trägt ihre Brut auf dem Rücken. */
    WALD(26.0, 4.0, 0.31, 0.0, 1.4f, 0.85f, 0.35f, 0.0f),
    /** Vogelspinne: groß, stark, unter einem Deckel im Sand. */
    WUESTE(46.0, 6.0, 0.27, 4.0, 1.9f, 1.05f, 0.15f, 0.0f),
    /** Springspinne: springt dreimal, ehe man sich umgedreht hat. */
    DSCHUNGEL(24.0, 4.0, 0.34, 0.0, 1.05f, 0.8f, 0.8f, 0.1f),
    /** Schneespinne: ihr Netz ist kalt wie Eis. */
    SCHNEE(28.0, 4.0, 0.30, 2.0, 1.4f, 0.95f, 0.5f, 0.3f),
    /** Jagdspinne: läuft über das Wasser. */
    SUMPF(30.0, 5.0, 0.33, 0.0, 1.5f, 0.8f, 0.25f, 0.0f),
    /** Wespenspinne: webt Radnetze und wirft ein Fangnetz. */
    WIESE(24.0, 4.0, 0.29, 0.0, 1.1f, 0.9f, 0.5f, 0.6f),
    /** Krabbenspinne: sitzt zwischen den Blumen und packt zu. */
    BLUETE(22.0, 4.0, 0.28, 2.0, 1.05f, 0.75f, 0.2f, 0.2f),
    /** Weberknecht: hoch auf Stelzen; seine Beine kann er verlieren. */
    DUNKEL(30.0, 4.5, 0.30, 0.0, 1.2f, 1.9f, 0.0f, 0.0f),
    /** Schwarze Witwe: seilt sich lautlos ab und spinnt ihre Opfer ein. */
    WITWE(28.0, 4.5, 0.30, 2.0, 1.1f, 0.95f, 0.8f, 0.8f),
    /** Geißelspinne: tastet mit langen Fühlern durch die Finsternis und schlägt damit zu. */
    TIEFE(46.0, 6.0, 0.31, 6.0, 1.7f, 0.85f, 0.7f, 0.0f),
    /** Höhlenspinne: klein, giftig, nie allein. */
    HOEHLE(16.0, 3.0, 0.33, 0.0, 0.8f, 0.55f, 0.9f, 0.4f);

    public final double health;
    public final double damage;
    public final double speed;
    public final double armor;
    public final float climbs;
    public final float threads;
    public final EntityDimensions size;

    SpiderKind(double health, double damage, double speed, double armor, float width, float height, float climbs, float threads) {
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.armor = armor;
        this.climbs = climbs;
        this.threads = threads;
        // (wer auf ihr reitet, sitzt auf ihrem Rücken)
        this.size = EntityDimensions.scalable(width, height).withEyeHeight(height * 0.72f)
                .withAttachments(EntityAttachments.builder().attach(EntityAttachment.PASSENGER, 0.0f, height * 0.85f, 0.0f));
    }
}
