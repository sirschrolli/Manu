package io.github.sirschrolli.kingdomsatwar.war;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

/**
 * Wie jede Siedlung regiert wird (seit 3.0.4, an der Oberwelt gespeichert, nach der Kennung der Siedlung): Steuern, Stimmung der
 * Bürger, Stadtkasse, königlicher Erlass, Aufstand, Heerbann und Spione. Was es bedeutet, regelt {@link Reign}.
 */
public final class ReignState {
    /** Wie viel jeder Bürger am Tag zahlt (Bronze) und was das mit der Stimmung macht (je Tag). */
    public enum Tax implements StringRepresentable {
        NONE("none", 0, 3), LOW("low", 1, 1), FAIR("fair", 2, 0), HIGH("high", 3, -3), CRUSHING("crushing", 4, -6);

        public static final Codec<Tax> CODEC = StringRepresentable.fromEnum(Tax::values);
        private final String id;
        private final int perHead;
        private final int mood;

        Tax(String id, int perHead, int mood) {
            this.id = id;
            this.perHead = perHead;
            this.mood = mood;
        }

        public String id() {
            return this.id;
        }

        /** Bronze je Bürger und Tag. */
        public int perHead() {
            return this.perHead;
        }

        /** Was die Steuer jeden Tag mit der Stimmung macht. */
        public int mood() {
            return this.mood;
        }

        @Override
        public String getSerializedName() {
            return this.id;
        }
    }

    /** Ein königlicher Erlass – jeder mit Vor- und Nachteil; {@code mood}: was er jeden Tag mit der Stimmung macht. */
    public enum Decree implements StringRepresentable {
        NONE("none", 0), MARKET("market", -1), CORVEE("corvee", -2), CONSCRIPTION("conscription", -2), HARSH_LAW("harsh_law", -3),
        FEAST("feast", 5);

        public static final Codec<Decree> CODEC = StringRepresentable.fromEnum(Decree::values);
        private final String id;
        private final int mood;

        Decree(String id, int mood) {
            this.id = id;
            this.mood = mood;
        }

        public String id() {
            return this.id;
        }

        public int mood() {
            return this.mood;
        }

        @Override
        public String getSerializedName() {
            return this.id;
        }
    }

    /** Was ein Spion tun soll: Kriegspläne stehlen, sabotieren, Gerüchte streuen. */
    public enum Mission implements StringRepresentable {
        PLANS("plans"), SABOTAGE("sabotage"), RUMOURS("rumours");

        public static final Codec<Mission> CODEC = StringRepresentable.fromEnum(Mission::values);
        private final String id;

        Mission(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }

        @Override
        public String getSerializedName() {
            return this.id;
        }
    }

    /** Wie eine Mission ausging. */
    public enum Outcome implements StringRepresentable {
        SUCCESS("success"), FAILED("failed"), CAUGHT("caught");

        public static final Codec<Outcome> CODEC = StringRepresentable.fromEnum(Outcome::values);
        private final String id;

        Outcome(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }

        @Override
        public String getSerializedName() {
            return this.id;
        }
    }

    /** Ein Spion unterwegs: in welches Reich, was er tun soll, wer ihn schickte und wann er zurück ist (Spielzeit). */
    public record Spy(String realm, Mission mission, UUID sender, long back) {
        static final Codec<Spy> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("realm").forGetter(Spy::realm),
                Mission.CODEC.fieldOf("mission").forGetter(Spy::mission),
                UUIDUtil.CODEC.fieldOf("sender").forGetter(Spy::sender),
                Codec.LONG.fieldOf("back").forGetter(Spy::back)).apply(i, Spy::new));
    }

    /** Wie die letzte Mission ausging (fürs Fenster). */
    public record Report(String realm, Mission mission, Outcome outcome, long at) {
        static final Codec<Report> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("realm").forGetter(Report::realm),
                Mission.CODEC.fieldOf("mission").forGetter(Report::mission),
                Outcome.CODEC.fieldOf("outcome").forGetter(Report::outcome),
                Codec.LONG.fieldOf("at").forGetter(Report::at)).apply(i, Report::new));
    }

    /**
     * Wie eine Siedlung regiert wird. {@code day}: der zuletzt abgerechnete Tag ({@link Long#MIN_VALUE}: noch keiner);
     * {@code decreeDay}: an welchem Tag der Erlass zuletzt geändert wurde; {@code levyDay}: wann zuletzt der Heerbann gerufen wurde;
     * {@code rebels}: wer sich gerade erhoben hat (leer: kein Aufstand); {@code fiefs}: wie viele Dörfer im eigenen Land liegen
     * (zuletzt gezählt um {@code fiefsAt}, nicht gespeichert).
     */
    public static final class Rule {
        static final Codec<Rule> CODEC = RecordCodecBuilder.create(i -> i.group(
                Tax.CODEC.optionalFieldOf("tax", Tax.NONE).forGetter(r -> r.tax),
                Codec.INT.optionalFieldOf("mood", Reign.START_MOOD).forGetter(r -> r.mood),
                Codec.INT.optionalFieldOf("treasury", 0).forGetter(r -> r.treasury),
                Codec.LONG.optionalFieldOf("day", Long.MIN_VALUE).forGetter(r -> r.day),
                Decree.CODEC.optionalFieldOf("decree", Decree.NONE).forGetter(r -> r.decree),
                Codec.LONG.optionalFieldOf("decree_day", Long.MIN_VALUE).forGetter(r -> r.decreeDay),
                Codec.LONG.optionalFieldOf("levy_day", Long.MIN_VALUE).forGetter(r -> r.levyDay),
                UUIDUtil.CODEC.listOf().optionalFieldOf("rebels", List.of()).forGetter(r -> List.copyOf(r.rebels)),
                Codec.INT.optionalFieldOf("risen", 0).forGetter(r -> r.risen),
                Spy.CODEC.optionalFieldOf("spy").forGetter(r -> Optional.ofNullable(r.spy)),
                Report.CODEC.optionalFieldOf("report").forGetter(r -> Optional.ofNullable(r.report)),
                Codec.INT.optionalFieldOf("fiefs", 0).forGetter(r -> r.fiefs)).apply(i, Rule::new));

        private Tax tax = Tax.NONE;
        private int mood = Reign.START_MOOD;
        private int treasury;
        private long day = Long.MIN_VALUE;
        private Decree decree = Decree.NONE;
        private long decreeDay = Long.MIN_VALUE;
        private long levyDay = Long.MIN_VALUE;
        private final List<UUID> rebels = new ArrayList<>();
        private int risen;
        private @Nullable Spy spy;
        private @Nullable Report report;
        private int fiefs;
        /** Wann die Dörfer zuletzt gezählt wurden (nicht gespeichert: nach dem Laden wird neu gezählt). */
        long fiefsAt = Long.MIN_VALUE;

        Rule() {}

        private Rule(Tax tax, int mood, int treasury, long day, Decree decree, long decreeDay, long levyDay, List<UUID> rebels, int risen,
                Optional<Spy> spy, Optional<Report> report, int fiefs) {
            this.tax = tax;
            this.mood = net.minecraft.util.Mth.clamp(mood, 0, 100);
            this.treasury = Math.max(0, treasury);
            this.day = day;
            this.decree = decree;
            this.decreeDay = decreeDay;
            this.levyDay = levyDay;
            this.rebels.addAll(rebels);
            this.risen = risen;
            this.spy = spy.orElse(null);
            this.report = report.orElse(null);
            this.fiefs = fiefs;
        }

        public Tax tax() {
            return this.tax;
        }

        public void setTax(Tax tax) {
            this.tax = tax;
        }

        /** Die Stimmung der Bürger (0 bis 100). */
        public int mood() {
            return this.mood;
        }

        public void setMood(int mood) {
            this.mood = net.minecraft.util.Mth.clamp(mood, 0, 100);
        }

        /** Was in der Stadtkasse liegt (Bronze). */
        public int treasury() {
            return this.treasury;
        }

        public void setTreasury(int treasury) {
            this.treasury = Math.max(0, treasury);
        }

        public long day() {
            return this.day;
        }

        public void setDay(long day) {
            this.day = day;
        }

        public Decree decree() {
            return this.decree;
        }

        public long decreeDay() {
            return this.decreeDay;
        }

        public void setDecree(Decree decree, long day) {
            this.decree = decree;
            this.decreeDay = day;
        }

        public long levyDay() {
            return this.levyDay;
        }

        public void setLevyDay(long day) {
            this.levyDay = day;
        }

        /** Die Bürger, die sich gerade erhoben haben (veränderbar; leer: kein Aufstand). */
        public List<UUID> rebels() {
            return this.rebels;
        }

        public boolean rising() {
            return !this.rebels.isEmpty();
        }

        /** Wie viele sich beim letzten Aufstand erhoben haben (für die Anzeige „3 von 4 haben aufgegeben“). */
        public int risen() {
            return this.risen;
        }

        public void setRisen(int risen) {
            this.risen = risen;
        }

        public @Nullable Spy spy() {
            return this.spy;
        }

        public void setSpy(@Nullable Spy spy) {
            this.spy = spy;
        }

        public @Nullable Report report() {
            return this.report;
        }

        public void setReport(@Nullable Report report) {
            this.report = report;
        }

        /** Wie viele Dörfer im eigenen Land liegen (Lehensdörfer). */
        public int fiefs() {
            return this.fiefs;
        }

        public void setFiefs(int fiefs, long now) {
            this.fiefs = Math.max(0, fiefs);
            this.fiefsAt = now;
        }
    }

    public static final Codec<ReignState> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Rule.CODEC)
            .xmap(ReignState::new, state -> new LinkedHashMap<>(state.rules));

    private final Map<UUID, Rule> rules = new LinkedHashMap<>();

    public ReignState() {}

    private ReignState(Map<UUID, Rule> rules) {
        this.rules.putAll(rules);
    }

    public static ReignState of(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.REIGN);
    }

    /** Merkt die Änderungen zum Speichern vor. */
    public void save(MinecraftServer server) {
        server.overworld().setData(ModAttachments.REIGN, this);
    }

    /** Wie die Siedlung regiert wird (wird angelegt, wenn es noch nichts gibt). */
    public Rule rule(UUID town) {
        return this.rules.computeIfAbsent(town, id -> new Rule());
    }

    public @Nullable Rule ruleIfPresent(UUID town) {
        return this.rules.get(town);
    }

    public Map<UUID, Rule> rules() {
        return this.rules;
    }

    /** Eine Siedlung gibt es nicht mehr. */
    public boolean forget(UUID town) {
        return this.rules.remove(town) != null;
    }
}
