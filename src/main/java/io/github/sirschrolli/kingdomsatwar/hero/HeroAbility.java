package io.github.sirschrolli.kingdomsatwar.hero;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.Locale;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

/**
 * Die aktiven Fähigkeiten des Helden (seit 1.11): Seit 3.8.0 sind sie Knoten im Talentbaum ({@link #skill()}) – der erste Punkt schaltet
 * sie frei, jeder weitere lässt sie um {@value HeroSkill#ABILITY_HASTE} schneller wieder bereit sein (bis dahin kamen sie auf den Stufen
 * 10, 30, 60, 100, 150, 250, 350 und 450). Sie ruhen nach jedem Einsatz eine Weile. Eingesetzt wird die gewählte mit der Fähigkeitstaste
 * (kurz tippen); gehalten öffnet dieselbe Taste das Fähigkeitenrad, und im Charakterfenster lässt sich die gewählte auch anklicken.
 */
public enum HeroAbility implements StringRepresentable {
    /** Sturmlauf: sechs Sekunden schneller (Tempo II) und höher springen. */
    SPRINT(45, 0xFF7AE4FF),
    /** Kampfschrei: Monster ringsum (acht Blöcke) werden geschwächt und langsam, eigene Soldaten und Tiere stärker. */
    WAR_CRY(60, 0xFFFFB84A),
    /** Eiserne Haut: sechs Sekunden Resistenz II. */
    IRON_SKIN(90, 0xFFB8CCFF),
    /** Zweiter Atem: heilt sofort drei Zehntel der Lebenspunkte und nimmt alle schädlichen Wirkungen. */
    SECOND_WIND(120, 0xFFFF6A86),
    /** Wirbelschlag: ein Rundumschlag – jeder Feind bis vier Blöcke nimmt anderthalbfachen Waffenschaden und fliegt zurück. */
    WHIRLWIND(30, 0xFF9AE0FF),
    /** Adlerblick: Feinde bis 48 Blöcke leuchten zwölf Sekunden lang durch Wände. */
    EAGLE_EYE(60, 0xFFFFD24A),
    /** Himmelssturz: ein Satz hoch und weit nach vorn, beim Landen eine Schockwelle; kein Fallschaden. */
    SKYFALL(45, 0xFF8AC4FF),
    /** Letztes Gefecht: acht Sekunden lang sinkt man nicht unter ein halbes Herz; danach ist man erschöpft. */
    LAST_STAND(300, 0xFFFF4A30);

    private final int cooldownSeconds;
    private final int color;

    HeroAbility(int cooldownSeconds, int color) {
        this.cooldownSeconds = cooldownSeconds;
        this.color = color;
    }

    /** Ihr Knoten im Talentbaum (seit 3.8.0). */
    public HeroSkill skill() {
        return switch (this) {
            case SPRINT -> HeroSkill.SPRINT;
            case WAR_CRY -> HeroSkill.WAR_CRY;
            case IRON_SKIN -> HeroSkill.IRON_SKIN;
            case SECOND_WIND -> HeroSkill.SECOND_WIND;
            case WHIRLWIND -> HeroSkill.WHIRLWIND;
            case EAGLE_EYE -> HeroSkill.EAGLE_EYE;
            case SKYFALL -> HeroSkill.SKYFALL;
            case LAST_STAND -> HeroSkill.LAST_STAND;
        };
    }

    /** Ab dieser Heldenstufe öffnet sich ihr Knoten im Baum. */
    public int level() {
        return this.skill().level();
    }

    /** So lange ruht sie nach einem Einsatz (Sekunden), ohne weitere Punkte in ihrem Knoten. */
    public int cooldownSeconds() {
        return this.cooldownSeconds;
    }

    public int cooldownTicks() {
        return this.cooldownSeconds * 20;
    }

    /** So lange ruht sie bei diesem Helden: jeder Punkt nach dem ersten {@value HeroSkill#ABILITY_HASTE} kürzer. */
    public int cooldownTicks(HeroLevel.Hero hero) {
        return this.cooldownTicks(hero.rank(this.skill()));
    }

    /** So lange ruht sie mit {@code rank} Punkten in ihrem Knoten (Ticks; mindestens eine Sekunde). */
    public int cooldownTicks(int rank) {
        int extra = Math.max(0, rank - 1);
        return Math.max(20, Math.round(this.cooldownTicks() * (1.0f - HeroSkill.ABILITY_HASTE * extra)));
    }

    /** Ihre Farbe (ARGB). */
    public int color() {
        return this.color;
    }

    /** Hat der Held sie (einen Punkt in ihrem Knoten)? */
    public boolean unlocked(HeroLevel.Hero hero) {
        return hero.rank(this.skill()) > 0;
    }

    /** Ihr Bild ({@code textures/gui/sprites/hero/ability/<name>.png}). */
    public Identifier icon() {
        return KingdomsAtWar.id("hero/ability/" + this.getSerializedName());
    }

    public String translationKey() {
        return "hero.kingdomsatwar.ability." + this.getSerializedName();
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** Wie viele Fähigkeiten der Held hat. */
    public static int count(HeroLevel.Hero hero) {
        int n = 0;
        for (HeroAbility ability : values()) {
            if (ability.unlocked(hero)) {
                n++;
            }
        }
        return n;
    }

    public static HeroAbility byIndex(int index) {
        HeroAbility[] all = values();
        return all[Math.floorMod(index, all.length)];
    }
}
