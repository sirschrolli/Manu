package io.github.sirschrolli.kingdomsatwar.dragon;

import com.mojang.serialization.Codec;
import java.util.UUID;
import net.minecraft.util.StringRepresentable;

/**
 * Das Wesen eines Drachen (seit 2.0). Es steht fest, solange er lebt – auch bei denen, die es schon vor 2.0 gab – und zeigt sich in kleinen Dingen: was er gut kann, wie er
 * sich die Zeit vertreibt, was er mag. Keins ist besser als die anderen.
 */
public enum DragonCharacter implements StringRepresentable {
    /** Schlägt härter zu, und als Junges scheut er keinen Kampf. */
    BRAVE("brave", 1.08, 1.0, 0.0, 1.0),
    /** Ist sein Herr schwer verletzt und kein Feind in der Nähe, wärmt er ihn. */
    GENTLE("gentle", 1.0, 1.0, 0.0, 1.0),
    /** Fliegt schneller und bringt ab und zu etwas an, das er gefunden hat. */
    PLAYFUL("playful", 1.0, 1.0, 0.0, 1.10),
    /** Zäh, aber gemächlich; gähnt viel. */
    LAZY("lazy", 1.0, 1.12, 0.0, 0.94),
    /** Wächst vom Fressen schneller – und Gold frisst er auch. */
    GREEDY("greedy", 1.0, 1.0, 0.0, 1.0),
    /** Trägt seine Schuppen wie einen Panzer und brüllt gern. */
    PROUD("proud", 1.0, 1.0, 2.0, 1.0),
    /** Hat ein Auge auf alles: Er knurrt und zeigt, was seinem Herrn auflauert. */
    WATCHFUL("watchful", 1.0, 1.0, 0.0, 1.0),
    /** Holt schneller Luft für den nächsten Odem. */
    FIERCE("fierce", 1.0, 1.0, 0.0, 1.0);

    public static final Codec<DragonCharacter> CODEC = StringRepresentable.fromEnum(DragonCharacter::values);
    private static final DragonCharacter[] ALL = values();

    private final String id;
    private final double attack;
    private final double health;
    private final double armor;
    private final double flight;

    DragonCharacter(String id, double attack, double health, double armor, double flight) {
        this.id = id;
        this.attack = attack;
        this.health = health;
        this.armor = armor;
        this.flight = flight;
    }

    /** Welches Wesen zu dieser Kennung gehört: immer dasselbe, auf dem Server und auf jedem Bildschirm. */
    public static DragonCharacter of(UUID id) {
        long mixed = (id.getLeastSignificantBits() ^ id.getMostSignificantBits() * 31L) * 0x9E3779B97F4A7C15L;
        return ALL[(int) Math.floorMod(mixed >>> 23, (long) ALL.length)];
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    /** Angriff und Leben als Vielfaches, Rüstung als Zusatz, Flugtempo als Vielfaches. */
    public double attack() {
        return this.attack;
    }

    public double health() {
        return this.health;
    }

    public double armor() {
        return this.armor;
    }

    public double flight() {
        return this.flight;
    }

    public String translationKey() {
        return "dragon.kingdomsatwar.character." + this.id;
    }
}
