package io.github.sirschrolli.kingdomsatwar.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Wie weit ein Spieler in der Geschichte ist (Anhang am Spieler, bleibt beim Tod erhalten): erreichte Ziele,
 * entdeckte Drachennester und welche Kapitelkarte er zuletzt gesehen hat.
 */
public final class StoryProgress {
    /** Ziele und Ereignisse der Geschichte (Neues nur hinten anfügen: Die Chronik schickt sie als Bitmaske). */
    public enum Flag {
        /** Die Chronik wurde dem Spieler überreicht. */
        CHRONICLE_GIVEN,
        /** Die Chronik wurde gelesen. */
        CHRONICLE_READ,
        /** Ein Feldherrentisch (früher Rekrutierungstisch) wurde aufgestellt. */
        TABLE_PLACED,
        /** Der erste Soldat wurde angeworben. */
        RECRUITED,
        /** Der Siegelkreis wurde gefunden. */
        FOUND_CIRCLE,
        /** Die Schattenwelt wurde betreten. */
        ENTERED_SHADOW,
        /** Der Spieler wurde gekrönt. */
        CROWNED,
        /** Der Spieler hat mit dem Stadtbanner seine Siedlung gegründet. */
        TOWN_FOUNDED,
        // --- seit 1.0 Beta 17 ---
        /** Nyxar ist gefallen (gilt für die ganze Welt, siehe {@link Story#has}). */
        NYXAR_DEFEATED,
        /** Die Leere wurde betreten. */
        ENTERED_VOID,
        /** Der Zerbrochene König ist gefallen (für die ganze Welt). */
        KING_DEFEATED,
        /** Der Abgrund wurde betreten. */
        ENTERED_ABYSS,
        /** Der Weltenfresser ist gefallen (für die ganze Welt). */
        EATER_DEFEATED,
        /** Der Schöpfer ist bezwungen (für die ganze Welt). */
        CREATOR_DEFEATED,
        /** Der Spieler war schon am Siegelkreis, als sein Königreich noch nicht stand – sobald es steht, gilt er als gefunden. */
        SAW_CIRCLE;

        private static Flag find(String name) {
            for (Flag flag : values()) {
                if (flag.name().equalsIgnoreCase(name)) {
                    return flag;
                }
            }
            return null;
        }

        /** Eine Liste von Zielen; unbekannte (etwa aus einer neueren Version) fallen weg, statt den ganzen Spielstand zu verwerfen. */
        public static final Codec<List<Flag>> LIST_CODEC = Codec.STRING.listOf().xmap(
                names -> names.stream().map(Flag::find).filter(java.util.Objects::nonNull).toList(),
                flags -> flags.stream().map(f -> f.name().toLowerCase(Locale.ROOT)).toList());
    }

    public static final Codec<StoryProgress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Flag.LIST_CODEC.optionalFieldOf("flags", List.of()).forGetter(p -> List.copyOf(p.flags)),
            DragonType.CODEC.listOf().optionalFieldOf("discovered", List.of()).forGetter(p -> List.copyOf(p.discovered)),
            Codec.INT.optionalFieldOf("last_card", -1).forGetter(p -> p.lastCard),
            Codec.INT.optionalFieldOf("defeats_told", 0).forGetter(p -> p.defeatsTold),
            Codec.STRING.listOf().optionalFieldOf("told", List.of()).forGetter(p -> List.copyOf(p.told))
    ).apply(instance, StoryProgress::new));

    private final EnumSet<Flag> flags = EnumSet.noneOf(Flag.class);
    private final EnumSet<DragonType> discovered = EnumSet.noneOf(DragonType.class);
    /** Kapitel, dessen Titelkarte der Spieler zuletzt gesehen hat (Index, -1: noch keine). */
    private int lastCard;
    /** Wie viele besiegte Drachen dem Spieler schon gemeldet wurden. */
    private int defeatsTold;
    /** Besondere Augenblicke, zu denen der Erzähler schon gesprochen hat (seit 1.0 Beta 17, siehe {@link Moments}). */
    private final Set<String> told = new LinkedHashSet<>();
    /** Bis zu dieser Spielzeit wartet die nächste Titelkarte (nicht gespeichert – damit sie nicht über einem anderen Titel liegt). */
    private long quietUntil;

    public StoryProgress() {
        this(List.of(), List.of(), -1, 0, List.of());
    }

    private StoryProgress(Collection<Flag> flags, List<DragonType> discovered, int lastCard, int defeatsTold, List<String> told) {
        this.flags.addAll(flags);
        this.discovered.addAll(discovered);
        this.lastCard = lastCard;
        this.defeatsTold = defeatsTold;
        this.told.addAll(told);
    }

    public boolean has(Flag flag) {
        return this.flags.contains(flag);
    }

    /** Setzt ein Ziel; true, wenn es neu ist. */
    public boolean set(Flag flag) {
        return this.flags.add(flag);
    }

    public boolean hasDiscovered(DragonType type) {
        return this.discovered.contains(type);
    }

    public boolean discover(DragonType type) {
        return this.discovered.add(type);
    }

    public Set<DragonType> discovered() {
        return this.discovered.isEmpty() ? EnumSet.noneOf(DragonType.class) : EnumSet.copyOf(this.discovered);
    }

    public int lastCard() {
        return this.lastCard;
    }

    public void setLastCard(int lastCard) {
        this.lastCard = lastCard;
    }

    public int defeatsTold() {
        return this.defeatsTold;
    }

    public void setDefeatsTold(int defeatsTold) {
        this.defeatsTold = defeatsTold;
    }

    /** Merkt sich, dass der Erzähler diesen Augenblick erzählt hat; false, wenn er es schon tat. */
    public boolean tell(String moment) {
        return this.told.add(moment);
    }

    public boolean hasTold(String moment) {
        return this.told.contains(moment);
    }

    public long quietUntil() {
        return this.quietUntil;
    }

    public void setQuietUntil(long gameTime) {
        this.quietUntil = gameTime;
    }

    /** Ziele als Bitmaske (für die Chronik auf dem Bildschirm). */
    public int flagBits() {
        int bits = 0;
        for (Flag flag : this.flags) {
            bits |= 1 << flag.ordinal();
        }
        return bits;
    }

    public void reset() {
        this.flags.clear();
        this.discovered.clear();
        this.lastCard = -1;
        this.defeatsTold = 0;
        this.told.clear();
        this.quietUntil = 0L;
    }
}
