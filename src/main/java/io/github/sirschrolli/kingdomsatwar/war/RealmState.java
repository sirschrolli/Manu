package io.github.sirschrolli.kingdomsatwar.war;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/**
 * Der Zustand der vier Reiche (Anhang an der Oberwelt): Lage und Drehung der Stammburg (sobald sie erzeugt wurde), ob
 * der Herrscher gefallen ist, wer die Burg erobert hat und seit wann, wer mit dem Reich im Krieg liegt, wie viele
 * Krieger gefallen sind und wann zuletzt Tribut gezahlt wurde. Seit 3.0.2 auch, was jeder Spieler mit dem Reich abgemacht hat
 * ({@link Pact}), welche seiner Soldaten das Reich gefangen hält und wann sein Gesandter gefallen ist.
 */
public final class RealmState {
    /** Ein Vertrag mit einem Reich (seit 3.0.2). */
    public enum Treaty {
        NONE, TRADE, ALLIANCE;

        static final Codec<Treaty> CODEC = Codec.STRING.xmap(id -> {
            for (Treaty treaty : values()) {
                if (treaty.name().equalsIgnoreCase(id)) {
                    return treaty;
                }
            }
            return NONE;
        }, treaty -> treaty.name().toLowerCase(java.util.Locale.ROOT));
    }

    /**
     * Was ein Spieler mit einem Reich abgemacht hat (seit 3.0.2): welcher Vertrag seit wann, ob das Reich ihm Tribut zahlt (und ab
     * wann er anfällt), wann zuletzt Frieden geschlossen wurde (−1: nie), bis wann das Reich nicht mit ihm verhandelt, wann es zuletzt
     * Waffenhilfe schickte (−1: nie) und bis wann seine weiße Fahne nichts gilt.
     */
    public static final class Pact {
        static final Codec<Pact> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Treaty.CODEC.optionalFieldOf("treaty", Treaty.NONE).forGetter(p -> p.treaty),
                Codec.LONG.optionalFieldOf("since", 0L).forGetter(p -> p.since),
                Codec.BOOL.optionalFieldOf("tributary", false).forGetter(p -> p.tributary),
                Codec.LONG.optionalFieldOf("tribute_from", 0L).forGetter(p -> p.tributeFrom),
                Codec.LONG.optionalFieldOf("peace_at", -1L).forGetter(p -> p.peaceAt),
                Codec.LONG.optionalFieldOf("refuse_until", 0L).forGetter(p -> p.refuseUntil),
                Codec.LONG.optionalFieldOf("aid_at", -1L).forGetter(p -> p.aidAt),
                Codec.LONG.optionalFieldOf("faithless_until", 0L).forGetter(p -> p.faithlessUntil),
                Codec.LONG.optionalFieldOf("intel_until", 0L).forGetter(p -> p.intelUntil),
                Codec.LONG.optionalFieldOf("rumour_until", 0L).forGetter(p -> p.rumourUntil),
                Codec.INT.optionalFieldOf("goodwill", 0).forGetter(p -> p.goodwill),
                Codec.LONG.optionalFieldOf("goodwill_day", 0L).forGetter(p -> p.goodwillDay)
        ).apply(instance, Pact::new));

        private Treaty treaty = Treaty.NONE;
        private long since;
        private boolean tributary;
        private long tributeFrom;
        private long peaceAt = -1L;
        private long refuseUntil;
        private long aidAt = -1L;
        private long faithlessUntil;
        /** Seit 3.0.4: bis wann die gestohlenen Kriegspläne gelten und bis wann die Gerüchte der Spione wirken. */
        private long intelUntil;
        private long rumourUntil;
        /** Seit dem Hofball (2.0): wie gern das Reich ihn hat ({@link Goodwill}), und an welchem Tag das zuletzt so war. */
        private int goodwill;
        private long goodwillDay;

        Pact() {}

        private Pact(Treaty treaty, long since, boolean tributary, long tributeFrom, long peaceAt, long refuseUntil, long aidAt,
                long faithlessUntil, long intelUntil, long rumourUntil, int goodwill, long goodwillDay) {
            this.treaty = treaty;
            this.since = since;
            this.tributary = tributary;
            this.tributeFrom = tributeFrom;
            this.peaceAt = peaceAt;
            this.refuseUntil = refuseUntil;
            this.aidAt = aidAt;
            this.faithlessUntil = faithlessUntil;
            this.intelUntil = intelUntil;
            this.rumourUntil = rumourUntil;
            this.goodwill = goodwill;
            this.goodwillDay = goodwillDay;
        }

        int goodwill() {
            return this.goodwill;
        }

        long goodwillDay() {
            return this.goodwillDay;
        }

        void setGoodwill(int goodwill, long day) {
            this.goodwill = goodwill;
            this.goodwillDay = day;
        }

        public Treaty treaty() {
            return this.treaty;
        }

        public void setTreaty(Treaty treaty) {
            this.treaty = treaty;
        }

        /** Seit wann der Vertrag gilt (Spielzeit). */
        public long since() {
            return this.since;
        }

        public void setSince(long since) {
            this.since = since;
        }

        /** Zahlt das Reich dem Spieler Tribut (es hat sich unterworfen)? */
        public boolean tributary() {
            return this.tributary;
        }

        public void setTributary(boolean tributary) {
            this.tributary = tributary;
        }

        /** Ab wann der noch nicht abgeholte Tribut anfällt (Spielzeit). */
        public long tributeFrom() {
            return this.tributeFrom;
        }

        public void setTributeFrom(long tributeFrom) {
            this.tributeFrom = tributeFrom;
        }

        /** Wann zuletzt Frieden geschlossen wurde (−1: nie). */
        public long peaceAt() {
            return this.peaceAt;
        }

        public void setPeaceAt(long peaceAt) {
            this.peaceAt = peaceAt;
        }

        /** Bis wann das Reich nicht mit dem Spieler verhandelt (Spielzeit). */
        public long refuseUntil() {
            return this.refuseUntil;
        }

        public void setRefuseUntil(long refuseUntil) {
            this.refuseUntil = refuseUntil;
        }

        /** Wann das Reich zuletzt Waffenhilfe schickte (−1: nie). */
        public long aidAt() {
            return this.aidAt;
        }

        public void setAidAt(long aidAt) {
            this.aidAt = aidAt;
        }

        /** Bis wann die weiße Fahne des Spielers nichts gilt (nach Verrat). */
        public long faithlessUntil() {
            return this.faithlessUntil;
        }

        public void setFaithlessUntil(long faithlessUntil) {
            this.faithlessUntil = faithlessUntil;
        }

        /** Seit 3.0.4: Bis wann die Soldaten des Spielers die Schwächen des Reichs kennen (gestohlene Kriegspläne). */
        public long intelUntil() {
            return this.intelUntil;
        }

        public void setIntelUntil(long intelUntil) {
            this.intelUntil = intelUntil;
        }

        /** Seit 3.0.4: Bis wann die Gerüchte der Spione des Spielers im Reich umgehen. */
        public long rumourUntil() {
            return this.rumourUntil;
        }

        public void setRumourUntil(long rumourUntil) {
            this.rumourUntil = rumourUntil;
        }
    }

    /** Was aus dem Herrscher wurde (seit 2.0). */
    public enum Fate implements net.minecraft.util.StringRepresentable {
        /** Er sitzt auf seinem Thron (oder kämpft noch). */
        REIGNS,
        /** Begnadigt: Er herrscht weiter und zahlt Tribut. */
        PARDONED,
        /** Abgesetzt oder entkommen: Er lebt irgendwo und wartet. */
        EXILED,
        /** Gefesselt oder im Kerker. */
        CAPTIVE,
        /** Wirklich gefallen. */
        DEAD;

        static final Codec<Fate> CODEC = net.minecraft.util.StringRepresentable.fromEnum(Fate::values);

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Was als Nächstes geschieht, wenn die Zeit um ist (seit 2.0). */
    public enum Plan implements net.minecraft.util.StringRepresentable {
        NONE,
        /** Er kehrt zurück, stärker als vorher. */
        RETURN,
        /** Ein Erbe greift nach der Krone und will ihn rächen. */
        HEIR,
        /** Der Begnadigte bricht seinen Schwur. */
        OATH;

        static final Codec<Plan> CODEC = net.minecraft.util.StringRepresentable.fromEnum(Plan::values);

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /**
     * Der Thron eines Reichs (seit 2.0): der wievielte seiner Familie ihn hat, wie oft er schon besiegt zurückkam (jedes Mal stärker), was
     * nach der letzten Niederlage aus ihm wurde, wer ihn besiegte – und was wann als Nächstes geschieht. Was es bedeutet, regelt {@link Dynasty}.
     */
    public static final class Throne {
        static final Codec<Throne> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("reign", 0).forGetter(t -> t.reign),
                Codec.INT.optionalFieldOf("grudge", 0).forGetter(t -> t.grudge),
                Codec.INT.optionalFieldOf("defeats", 0).forGetter(t -> t.defeats),
                Fate.CODEC.optionalFieldOf("fate", Fate.REIGNS).forGetter(t -> t.fate),
                Plan.CODEC.optionalFieldOf("plan", Plan.NONE).forGetter(t -> t.plan),
                Codec.LONG.optionalFieldOf("due", 0L).forGetter(t -> t.due),
                UUIDUtil.CODEC.optionalFieldOf("victor").forGetter(t -> Optional.ofNullable(t.victor)),
                Codec.BOOL.optionalFieldOf("vacant", false).forGetter(t -> t.vacant),
                Codec.BOOL.optionalFieldOf("campaign", false).forGetter(t -> t.campaign)
        ).apply(instance, Throne::new));

        /** Der wievielte Herrscher (0: der erste). */
        public int reign;
        /** So oft kam er schon stärker zurück. */
        public int grudge;
        public int defeats;
        public Fate fate = Fate.REIGNS;
        public Plan plan = Plan.NONE;
        /** Wann der Plan fällig ist (Spielzeit). */
        public long due;
        /** Wer ihn (zuletzt) besiegte. */
        public @Nullable UUID victor;
        /** Er herrscht wieder, saß aber noch nicht auf dem Thron: Beim nächsten Mal, wenn niemand in der Nähe ist, sitzt er dort. */
        public boolean vacant;
        /** Den nächsten Heerhaufen gegen seinen Bezwinger führt er selbst an. */
        public boolean campaign;

        Throne() {}

        private Throne(int reign, int grudge, int defeats, Fate fate, Plan plan, long due, Optional<UUID> victor, boolean vacant, boolean campaign) {
            this.reign = reign;
            this.grudge = grudge;
            this.defeats = defeats;
            this.fate = fate;
            this.plan = plan;
            this.due = due;
            this.victor = victor.orElse(null);
            this.vacant = vacant;
            this.campaign = campaign;
        }
    }

    /** Ein Reich. */
    public static final class Entry {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.optionalFieldOf("castle").forGetter(e -> Optional.ofNullable(e.castle)),
                Codec.INT.optionalFieldOf("rotation", 0).forGetter(e -> e.rotation),
                Codec.BOOL.optionalFieldOf("lord_fallen", false).forGetter(e -> e.lordFallen),
                UUIDUtil.CODEC.optionalFieldOf("conqueror").forGetter(e -> Optional.ofNullable(e.conqueror)),
                Codec.LONG.optionalFieldOf("conquered_at", 0L).forGetter(e -> e.conqueredAt),
                UUIDUtil.CODEC.listOf().optionalFieldOf("enemies", List.of()).forGetter(e -> List.copyOf(e.enemies)),
                Codec.INT.optionalFieldOf("fallen", 0).forGetter(e -> e.fallen),
                Codec.LONG.optionalFieldOf("last_tribute", 0L).forGetter(e -> e.lastTribute),
                Codec.INT.optionalFieldOf("garrison", 0).forGetter(e -> e.garrison),
                Codec.LONG.optionalFieldOf("last_reinforcement", 0L).forGetter(e -> e.lastReinforcement),
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, Pact.CODEC).optionalFieldOf("pacts", Map.of()).forGetter(e -> Map.copyOf(e.pacts)),
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, CompoundTag.CODEC.listOf()).optionalFieldOf("prisoners", Map.of())
                        .forGetter(e -> {
                            Map<UUID, List<CompoundTag>> out = new LinkedHashMap<>();
                            e.prisoners.forEach((player, list) -> {
                                if (!list.isEmpty()) {
                                    out.put(player, List.copyOf(list));
                                }
                            });
                            return out;
                        }),
                Codec.LONG.optionalFieldOf("envoy_gone", 0L).forGetter(e -> e.envoyGone),
                Codec.LONG.optionalFieldOf("sabotaged_until", 0L).forGetter(e -> e.sabotagedUntil),
                Throne.CODEC.optionalFieldOf("throne").forGetter(e -> Optional.of(e.throne))
        ).apply(instance, Entry::new));

        private @Nullable BlockPos castle;
        private int rotation;
        private boolean lordFallen;
        private @Nullable UUID conqueror;
        private long conqueredAt;
        private final Set<UUID> enemies = new HashSet<>();
        private int fallen;
        private long lastTribute;
        private int garrison;
        private long lastReinforcement;
        /** Seit 3.0.2: was jeder Spieler mit dem Reich abgemacht hat, welche seiner Soldaten es gefangen hält, wann der Gesandte fiel. */
        private final Map<UUID, Pact> pacts = new HashMap<>();
        private final Map<UUID, List<CompoundTag>> prisoners = new HashMap<>();
        private long envoyGone;
        /** Seit 3.0.4: bis wann Saboteure den Nachschub aufhalten und die Waffenkammer verdorben haben. */
        private long sabotagedUntil;
        /** Seit 2.0: wer auf dem Thron sitzt und was aus den Besiegten wurde. */
        private Throne throne = new Throne();
        /** Spielzeit des letzten Alarms (nicht gespeichert). */
        private long lastAlarm = -100000L;
        /** Bis wann die Waffen ruhen, weil der Herrscher kniet (nicht gespeichert). */
        private long hushUntil;
        /** Ist in der eroberten Burg Aufstand (nicht hier gespeichert)? */
        private boolean revolt;

        Entry() {}

        private Entry(Optional<BlockPos> castle, int rotation, boolean lordFallen, Optional<UUID> conqueror, long conqueredAt,
                List<UUID> enemies, int fallen, long lastTribute, int garrison, long lastReinforcement, Map<UUID, Pact> pacts,
                Map<UUID, List<CompoundTag>> prisoners, long envoyGone, long sabotagedUntil, Optional<Throne> throne) {
            this.castle = castle.orElse(null);
            this.rotation = rotation;
            this.lordFallen = lordFallen;
            this.conqueror = conqueror.orElse(null);
            this.conqueredAt = conqueredAt;
            this.enemies.addAll(enemies);
            this.fallen = fallen;
            this.lastTribute = lastTribute;
            this.garrison = garrison;
            this.lastReinforcement = lastReinforcement;
            this.pacts.putAll(pacts);
            prisoners.forEach((player, list) -> this.prisoners.put(player, new ArrayList<>(list)));
            this.envoyGone = envoyGone;
            this.sabotagedUntil = sabotagedUntil;
            this.throne = throne.orElseGet(Throne::new);
        }
    }

    /** Gespeichert nach der Kennung des Reichs (die großen Reiche wie eh und je, seit 3.0 auch die anderen). */
    public static final Codec<RealmState> CODEC = Codec.unboundedMap(Realm.CODEC, Entry.CODEC)
            .xmap(RealmState::new, state -> new LinkedHashMap<>(state.entries));

    private final Map<Realm, Entry> entries = new LinkedHashMap<>();

    public RealmState() {
        this(Map.of());
    }

    private RealmState(Map<Realm, Entry> entries) {
        for (Realm realm : Realm.values()) {
            this.entries.put(realm, entries.getOrDefault(realm, new Entry()));
        }
        entries.forEach(this.entries::putIfAbsent);
    }

    public static RealmState of(ServerLevel level) {
        return level.getServer().overworld().getData(ModAttachments.REALMS);
    }

    /** Merkt die Änderungen zum Speichern vor. */
    public void save(ServerLevel level) {
        level.getServer().overworld().setData(ModAttachments.REALMS, this);
    }

    private Entry entry(Realm realm) {
        return this.entries.computeIfAbsent(realm, r -> new Entry());
    }

    /** Die Reiche, von denen etwas gespeichert ist (die großen immer, die anderen, sobald etwas mit ihnen geschah). */
    public List<Realm> known() {
        return List.copyOf(this.entries.keySet());
    }

    // =====================================================================================
    // Burg
    // =====================================================================================

    /** Mitte des Burghofs (sobald die Burg erzeugt wurde). */
    public @Nullable BlockPos castle(Realm realm) {
        return this.entry(realm).castle;
    }

    public int rotation(Realm realm) {
        return this.entry(realm).rotation;
    }

    public void setCastle(Realm realm, BlockPos center, int rotation) {
        Entry entry = this.entry(realm);
        entry.castle = center.immutable();
        entry.rotation = rotation;
    }

    // =====================================================================================
    // Herrscher, Eroberung, Krieg
    // =====================================================================================

    public boolean isLordFallen(Realm realm) {
        return this.entry(realm).lordFallen;
    }

    public void lordFallen(Realm realm) {
        this.entry(realm).lordFallen = true;
    }

    /** Seit 2.0: Das Reich hat wieder einen Herrscher (begnadigt, zurückgekehrt oder ein Erbe). */
    public void lordReigns(Realm realm) {
        this.entry(realm).lordFallen = false;
    }

    /** Seit 2.0: der Thron des Reichs (veränderbar; danach {@link #save}). */
    public Throne throne(Realm realm) {
        return this.entry(realm).throne;
    }

    /** Seit 2.0: Name dessen, der die Krone trägt. */
    public net.minecraft.network.chat.Component ruler(Realm realm) {
        return this.head(realm).name();
    }

    public RulerHead head(Realm realm) {
        return new RulerHead(realm, this.entry(realm).throne.reign);
    }

    /** Seit 2.0: Der Herrscher kniet – bis {@code until} (Spielzeit) greifen seine Leute niemanden an. */
    public void hush(Realm realm, long until) {
        this.entry(realm).hushUntil = until;
    }

    public boolean hushed(Realm realm, long now) {
        return now < this.entry(realm).hushUntil;
    }

    public boolean isConquered(Realm realm) {
        return this.entry(realm).conqueror != null;
    }

    public @Nullable UUID conqueror(Realm realm) {
        return this.entry(realm).conqueror;
    }

    public long conqueredAt(Realm realm) {
        return this.entry(realm).conqueredAt;
    }

    public void conquer(Realm realm, UUID player, long gameTime) {
        Entry entry = this.entry(realm);
        entry.conqueror = player;
        entry.conqueredAt = gameTime;
        entry.lastTribute = gameTime;
        entry.enemies.remove(player);
    }

    /** Liegt der Spieler mit dem Reich im Krieg (hat er einen seiner Krieger erschlagen)? */
    public boolean atWar(Realm realm, UUID player) {
        Entry entry = this.entry(realm);
        return entry.enemies.contains(player) || entry.revolt && player.equals(entry.conqueror);
    }

    /** Erheben sich die Leute gerade gegen ihren Eroberer (seit Teil 10; merkt sich {@link io.github.sirschrolli.kingdomsatwar.war.holding.Holdings})? */
    public void revolt(Realm realm, boolean revolt) {
        this.entry(realm).revolt = revolt;
    }

    /** Die Burg ist ihrem Eroberer entglitten (seit Teil 10): Das Reich ist wieder sein eigener Herr; die Posten füllen sich, sobald niemand zusieht. */
    public void free(Realm realm, int garrison, long gameTime) {
        Entry entry = this.entry(realm);
        UUID was = entry.conqueror;
        entry.conqueror = null;
        entry.conqueredAt = 0L;
        entry.revolt = false;
        entry.lordFallen = false;
        entry.fallen = Math.max(entry.fallen, garrison);
        entry.lastReinforcement = gameTime - 40L * 24000L;
        if (was != null) {
            entry.enemies.add(was);
        }
    }

    public void declareWar(Realm realm, UUID player) {
        Entry entry = this.entry(realm);
        if (!player.equals(entry.conqueror)) {
            entry.enemies.add(player);
        }
    }

    /** Frieden: der Spieler liegt nicht mehr mit dem Reich im Krieg. */
    public void makePeace(Realm realm, UUID player) {
        this.entry(realm).enemies.remove(player);
    }

    /** Alle Reiche, mit denen der Spieler im Krieg liegt. */
    public List<Realm> wars(UUID player) {
        List<Realm> out = new ArrayList<>();
        for (Realm realm : this.known()) {
            if (this.atWar(realm, player)) {
                out.add(realm);
            }
        }
        return out;
    }

    // =====================================================================================
    // Besatzung, Tribut, Alarm
    // =====================================================================================

    public int fallen(Realm realm) {
        return this.entry(realm).fallen;
    }

    public void warriorFallen(Realm realm) {
        this.entry(realm).fallen++;
    }

    /** Ein gefallener Krieger wurde ersetzt. */
    public void replaced(Realm realm) {
        Entry entry = this.entry(realm);
        entry.fallen = Math.max(0, entry.fallen - 1);
    }

    /** Bis wann der Nachschub schon nachgerückt ist (Spielzeit). */
    public long lastReinforcement(Realm realm) {
        return this.entry(realm).lastReinforcement;
    }

    public void setLastReinforcement(Realm realm, long gameTime) {
        this.entry(realm).lastReinforcement = gameTime;
    }

    public long lastTribute(Realm realm) {
        return this.entry(realm).lastTribute;
    }

    public void setLastTribute(Realm realm, long gameTime) {
        this.entry(realm).lastTribute = gameTime;
    }

    /** Wie viele eigene Soldaten die eroberte Burg bewachen. */
    public int garrison(Realm realm) {
        return this.entry(realm).garrison;
    }

    public void setGarrison(Realm realm, int count) {
        this.entry(realm).garrison = Math.max(0, count);
    }

    /** Alarm in der Burg: höchstens einmal je Minute läuten die Glocken. Gibt {@code true} zurück, wenn jetzt Alarm ist. */
    public boolean alarm(Realm realm, long gameTime) {
        Entry entry = this.entry(realm);
        if (gameTime - entry.lastAlarm < 1200L) {
            return false;
        }
        entry.lastAlarm = gameTime;
        return true;
    }

    // =====================================================================================
    // Verhandeln (seit 3.0.2)
    // =====================================================================================

    /** Was der Spieler mit dem Reich abgemacht hat (wird angelegt, wenn es noch nichts gibt). */
    public Pact pact(Realm realm, UUID player) {
        return this.entry(realm).pacts.computeIfAbsent(player, id -> new Pact());
    }

    /** Was der Spieler mit dem Reich abgemacht hat ({@code null}: nichts). */
    public @Nullable Pact pactIfPresent(Realm realm, UUID player) {
        return this.entry(realm).pacts.get(player);
    }

    /**
     * Seit 2.0: Das Reich {@code old} ist untergegangen, {@code now} tritt an seine Stelle. Was zur Burg gehört, erbt es (wo sie steht, wer im Kerker sitzt, wann Nachschub kam); Kriege, Verträge und
     * der alte Herrscher sind Geschichte. Auf dem Thron sitzt noch niemand: Der neue Herrscher hält erst Einzug.
     */
    public void succeed(Realm old, Realm now) {
        Entry before = this.entries.remove(old);
        Entry next = this.entry(now);
        if (before != null) {
            next.castle = before.castle;
            next.rotation = before.rotation;
            next.prisoners.putAll(before.prisoners);
            next.lastReinforcement = before.lastReinforcement;
            next.envoyGone = before.envoyGone;
            next.fallen = before.fallen;
        }
        next.throne.vacant = true;
    }

    /** Die Soldaten des Spielers, die das Reich gefangen hält (veränderbar; die ältesten zuerst). */
    public List<CompoundTag> prisoners(Realm realm, UUID player) {
        return this.entry(realm).prisoners.computeIfAbsent(player, id -> new ArrayList<>());
    }

    /** Wann der Gesandte des Reichs zuletzt gefallen ist (0: nie). */
    public long envoyGone(Realm realm) {
        return this.entry(realm).envoyGone;
    }

    public void setEnvoyGone(Realm realm, long gameTime) {
        this.entry(realm).envoyGone = gameTime;
    }

    // =====================================================================================
    // Spione (seit 3.0.4)
    // =====================================================================================

    /** Bis wann das Reich sabotiert ist: kein Nachschub, schwächere Hiebe (0: nie). */
    public long sabotagedUntil(Realm realm) {
        return this.entry(realm).sabotagedUntil;
    }

    public void setSabotagedUntil(Realm realm, long gameTime) {
        this.entry(realm).sabotagedUntil = gameTime;
    }

    /** Ist das Reich gerade sabotiert? */
    public boolean sabotaged(Realm realm, long now) {
        return this.entry(realm).sabotagedUntil > now;
    }

    /** Alles zurück auf Anfang (nur für Befehle und Tests). */
    public void reset(Realm realm) {
        BlockPos castle = this.entry(realm).castle;
        int rotation = this.entry(realm).rotation;
        Entry fresh = new Entry();
        fresh.castle = castle;
        fresh.rotation = rotation;
        this.entries.put(realm, fresh);
    }
}
