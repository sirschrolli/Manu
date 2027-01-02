package io.github.sirschrolli.kingdomsatwar.war;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

/**
 * Was zwischen den Reichen der Spieler gilt (seit 3.0.3), an der Oberwelt gespeichert: Bündnisse und Fehden zwischen zwei Siedlungen,
 * die Waffenruhe nach einem Frieden und der Lehnseid eines Vasallen samt seinem Tribut. Die Siedlungen stehen mit ihrer Kennung
 * darin. Was es bedeutet, regelt {@link PlayerRealms}.
 */
public final class LordBonds {
    /** Ein Band zwischen zwei Siedlungen. */
    public enum Kind implements StringRepresentable {
        ALLIANCE("alliance"), WAR("war");

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        private final String id;

        Kind(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return this.id;
        }
    }

    /** Ein Bündnis oder eine Fehde zwischen {@code a} und {@code b}, seit {@code since} (Spielzeit). */
    public record Bond(UUID a, UUID b, Kind kind, long since) {
        static final Codec<Bond> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("a").forGetter(Bond::a),
                UUIDUtil.CODEC.fieldOf("b").forGetter(Bond::b),
                Kind.CODEC.fieldOf("kind").forGetter(Bond::kind),
                Codec.LONG.fieldOf("since").forGetter(Bond::since)).apply(i, Bond::new));

        public boolean between(UUID x, UUID y) {
            return this.a.equals(x) && this.b.equals(y) || this.a.equals(y) && this.b.equals(x);
        }

        public boolean involves(UUID x) {
            return this.a.equals(x) || this.b.equals(x);
        }

        /** Die andere Seite. */
        public UUID other(UUID x) {
            return this.a.equals(x) ? this.b : this.a;
        }
    }

    /** Nach einem Frieden: Bis {@code until} (Spielzeit) sagt keiner dem anderen die Fehde an. */
    public record Truce(UUID a, UUID b, long until) {
        static final Codec<Truce> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("a").forGetter(Truce::a),
                UUIDUtil.CODEC.fieldOf("b").forGetter(Truce::b),
                Codec.LONG.fieldOf("until").forGetter(Truce::until)).apply(i, Truce::new));

        boolean between(UUID x, UUID y) {
            return this.a.equals(x) && this.b.equals(y) || this.a.equals(y) && this.b.equals(x);
        }
    }

    /**
     * Ein Lehen: {@code vassal} hat {@code liege} den Lehnseid geleistet (seit {@code since}). Für jeden Tag schuldet er Tribut
     * ({@code owed}, in Bronze; höchstens eine Woche lang), den er zahlt, sobald er da ist und Geld hat; was gezahlt ist, aber den
     * Lehnsherrn noch nicht erreicht hat, steht in {@code due}. {@code day}: der letzte abgerechnete Tag.
     */
    public static final class Fealty {
        static final Codec<Fealty> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("vassal").forGetter(Fealty::vassal),
                UUIDUtil.CODEC.fieldOf("liege").forGetter(Fealty::liege),
                Codec.LONG.fieldOf("since").forGetter(Fealty::since),
                Codec.LONG.optionalFieldOf("day", 0L).forGetter(Fealty::day),
                Codec.INT.optionalFieldOf("owed", 0).forGetter(Fealty::owed),
                Codec.INT.optionalFieldOf("due", 0).forGetter(Fealty::due)).apply(i, Fealty::new));

        private final UUID vassal;
        private final UUID liege;
        private final long since;
        private long day;
        private int owed;
        private int due;

        Fealty(UUID vassal, UUID liege, long since, long day, int owed, int due) {
            this.vassal = vassal;
            this.liege = liege;
            this.since = since;
            this.day = day;
            this.owed = owed;
            this.due = due;
        }

        public UUID vassal() {
            return this.vassal;
        }

        public UUID liege() {
            return this.liege;
        }

        public long since() {
            return this.since;
        }

        public long day() {
            return this.day;
        }

        public int owed() {
            return this.owed;
        }

        public int due() {
            return this.due;
        }

        public void setDay(long day) {
            this.day = day;
        }

        public void setOwed(int owed) {
            this.owed = Math.max(0, owed);
        }

        public void setDue(int due) {
            this.due = Math.max(0, due);
        }
    }

    public static final Codec<LordBonds> CODEC = RecordCodecBuilder.create(i -> i.group(
            Bond.CODEC.listOf().optionalFieldOf("bonds", List.of()).forGetter(b -> List.copyOf(b.bonds)),
            Truce.CODEC.listOf().optionalFieldOf("truces", List.of()).forGetter(b -> List.copyOf(b.truces)),
            Fealty.CODEC.listOf().optionalFieldOf("fealties", List.of()).forGetter(b -> List.copyOf(b.fealties.values())))
            .apply(i, LordBonds::new));

    private final List<Bond> bonds = new ArrayList<>();
    private final List<Truce> truces = new ArrayList<>();
    private final Map<UUID, Fealty> fealties = new LinkedHashMap<>();

    public LordBonds() {}

    private LordBonds(List<Bond> bonds, List<Truce> truces, List<Fealty> fealties) {
        this.bonds.addAll(bonds);
        this.truces.addAll(truces);
        for (Fealty fealty : fealties) {
            this.fealties.put(fealty.vassal(), fealty);
        }
    }

    public static LordBonds of(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.LORD_BONDS);
    }

    /** Merkt die Änderungen zum Speichern vor. */
    public void save(MinecraftServer server) {
        server.overworld().setData(ModAttachments.LORD_BONDS, this);
    }

    // =====================================================================================
    // Bündnis und Fehde
    // =====================================================================================

    /** Was zwischen zwei Siedlungen gilt ({@code null}: nichts – Frieden). */
    public @Nullable Kind kind(UUID a, UUID b) {
        for (Bond bond : this.bonds) {
            if (bond.between(a, b)) {
                return bond.kind();
            }
        }
        return null;
    }

    public @Nullable Bond bond(UUID a, UUID b) {
        for (Bond bond : this.bonds) {
            if (bond.between(a, b)) {
                return bond;
            }
        }
        return null;
    }

    /** Setzt, was zwischen zwei Siedlungen gilt ({@code null}: Frieden). */
    public void set(UUID a, UUID b, @Nullable Kind kind, long now) {
        this.bonds.removeIf(bond -> bond.between(a, b));
        if (kind != null && !a.equals(b)) {
            this.bonds.add(new Bond(a, b, kind, now));
        }
    }

    public List<Bond> bonds() {
        return List.copyOf(this.bonds);
    }

    /** Bis wann die Waffenruhe zwischen zwei Siedlungen gilt (0: keine). */
    public long truceUntil(UUID a, UUID b) {
        for (Truce truce : this.truces) {
            if (truce.between(a, b)) {
                return truce.until();
            }
        }
        return 0L;
    }

    public void truce(UUID a, UUID b, long until) {
        this.truces.removeIf(truce -> truce.between(a, b));
        if (until > 0L) {
            this.truces.add(new Truce(a, b, until));
        }
    }

    /** Vergessene Waffenruhen fortwerfen. */
    public boolean expireTruces(long now) {
        return this.truces.removeIf(truce -> truce.until() <= now);
    }

    // =====================================================================================
    // Lehen
    // =====================================================================================

    /** Wem diese Siedlung den Lehnseid geleistet hat ({@code null}: niemandem). */
    public @Nullable Fealty fealty(UUID vassal) {
        return this.fealties.get(vassal);
    }

    /** Die Vasallen einer Siedlung. */
    public List<Fealty> vassalsOf(UUID liege) {
        List<Fealty> list = new ArrayList<>();
        for (Fealty fealty : this.fealties.values()) {
            if (fealty.liege().equals(liege)) {
                list.add(fealty);
            }
        }
        return list;
    }

    public Collection<Fealty> fealties() {
        return List.copyOf(this.fealties.values());
    }

    /** {@code vassal} leistet {@code liege} den Lehnseid; abgerechnet wird ab dem Tag {@code day}. */
    public Fealty swear(UUID vassal, UUID liege, long now, long day) {
        Fealty fealty = new Fealty(vassal, liege, now, day, 0, 0);
        this.fealties.put(vassal, fealty);
        return fealty;
    }

    /** Das Lehen endet (gibt es zurück, mit dem, was noch offen war). */
    public @Nullable Fealty release(UUID vassal) {
        return this.fealties.remove(vassal);
    }

    // =====================================================================================
    // Aufräumen
    // =====================================================================================

    /** Eine Siedlung gibt es nicht mehr: alles, was sie band, ist vergessen. Gibt zurück, ob sich etwas geändert hat. */
    public boolean forget(UUID town) {
        boolean changed = this.bonds.removeIf(bond -> bond.involves(town));
        changed |= this.truces.removeIf(truce -> truce.a().equals(town) || truce.b().equals(town));
        changed |= this.fealties.values().removeIf(fealty -> fealty.vassal().equals(town) || fealty.liege().equals(town));
        return changed;
    }
}
