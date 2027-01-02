package io.github.sirschrolli.kingdomsatwar.war.holding;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.ReignState;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** Eine eroberte Burg, die einem Spieler gehört (seit 2.0, Teil 10): ihr Statthalter, die Steuern, die Stimmung im Land, die Burgkasse, die Burgmannen und der Aufstand. */
public final class Holding {
    static final Codec<Holding> CODEC = CompoundTag.CODEC.xmap(Holding::new, Holding::write);
    /** So viele Begebenheiten merkt sich das Burgbuch. */
    static final int NOTES = 6;

    /** Wer die Burg verwaltet: was für einer, wie er heißt. */
    public record Steward(StewardKind kind, String name, boolean female) {
        static final Codec<Steward> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.xmap(StewardKind::byNumber, StewardKind::ordinal).fieldOf("kind").forGetter(Steward::kind),
                Codec.STRING.optionalFieldOf("name", "").forGetter(Steward::name),
                Codec.BOOL.optionalFieldOf("female", false).forGetter(Steward::female)).apply(i, Steward::new));

        /** Seine Aufmachung im Kleiderschrank (troop/civil.json). */
        public String trade() {
            return "steward_" + this.kind.id();
        }
    }

    /** Eine Zeile im Burgbuch: der wievielte Tag, was geschah ({@code holding.kingdomsatwar.note.<key>}), wer und wie viel. */
    public record Note(int day, String key, String who, int count) {
        static final Codec<Note> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("day").forGetter(Note::day),
                Codec.STRING.fieldOf("key").forGetter(Note::key),
                Codec.STRING.optionalFieldOf("who", "").forGetter(Note::who),
                Codec.INT.optionalFieldOf("count", 0).forGetter(Note::count)).apply(i, Note::new));
    }

    final Realm realm;
    UUID owner;
    /** Der Tag der Eroberung und der zuletzt abgerechnete ({@link Long#MIN_VALUE}: noch keiner). */
    long since;
    long day = Long.MIN_VALUE;
    ReignState.Tax tax = ReignState.Tax.FAIR;
    int mood = Holdings.START_MOOD;
    /** Was in der Burgkasse liegt (Bronze). */
    int coffers;
    @Nullable Steward steward;
    /** Wo der Statthalter gerade zu finden ist (seine Kennung). */
    @Nullable UUID body;
    /** Der wievielte Statthalter es ist: Danach richtet sich, wer sich als Nächstes bewirbt. */
    int term;
    /** So viele Burgmannen soll es geben, und wer Dienst tut. */
    int guards;
    final List<UUID> men = new ArrayList<>();
    /** An welchem Tag zuletzt ein Fest war, und an welchem Brot verteilt wurde. */
    long feast = Long.MIN_VALUE;
    long bread = Long.MIN_VALUE;
    /** An diesem Tag schlägt der alte Herrscher los (0: Er denkt nicht daran). */
    long plot;
    /** Welche Hinweise der Spieler schon bekam. */
    int told;

    // ---- der Aufstand
    /** Ist gerade Aufstand? */
    boolean risen;
    /** So lange (Ticks, solange der Herr da ist) halten sich seine Leute noch, dann ist die Burg verloren. */
    int left;
    /** So viele Aufständische waren es, und so viele haben noch nicht aufgegeben. */
    int strength;
    int standing;
    /** Führt der alte Herrscher sie an? */
    boolean led;
    /** Stehen sie schon in der Burg? Und wer. */
    boolean placed;
    final List<UUID> rebels = new ArrayList<>();
    @Nullable UUID head;
    /** Was sie verlangen: Geld (Bronze), und ob der Statthalter gehen muss. Die Steuern müssen immer herunter. */
    int price;
    boolean out;

    final List<Note> notes = new ArrayList<>();

    Holding(Realm realm, UUID owner) {
        this.realm = realm;
        this.owner = owner;
    }

    public Realm realm() {
        return this.realm;
    }

    public UUID owner() {
        return this.owner;
    }

    public @Nullable Steward steward() {
        return this.steward;
    }

    public ReignState.Tax tax() {
        return this.tax;
    }

    public int mood() {
        return this.mood;
    }

    public int coffers() {
        return this.coffers;
    }

    public int guards() {
        return this.guards;
    }

    public boolean risen() {
        return this.risen;
    }

    public boolean led() {
        return this.led;
    }

    public int standing() {
        return this.standing;
    }

    void mood(int mood) {
        this.mood = Mth.clamp(mood, 0, 100);
    }

    void note(long day, String key, String who, int count) {
        this.notes.add(new Note((int) Math.max(0L, day - this.since) + 1, key, who, count));
        while (this.notes.size() > NOTES) {
            this.notes.removeFirst();
        }
    }

    private Holding(CompoundTag tag) {
        Realm realm = Realm.byId(tag.getStringOr("Realm", ""));
        this.realm = realm == null ? Realm.EISENMARK : realm;
        this.owner = tag.read("Owner", UUIDUtil.CODEC).orElseGet(UUID::randomUUID);
        this.since = tag.getLongOr("Since", 0L);
        this.day = tag.getLongOr("Day", Long.MIN_VALUE);
        this.tax = tag.read("Tax", ReignState.Tax.CODEC).orElse(ReignState.Tax.FAIR);
        this.mood(tag.getIntOr("Mood", Holdings.START_MOOD));
        this.coffers = Math.max(0, tag.getIntOr("Coffers", 0));
        this.steward = tag.read("Steward", Steward.CODEC).orElse(null);
        this.body = tag.read("Body", UUIDUtil.CODEC).orElse(null);
        this.term = tag.getIntOr("Term", 0);
        this.guards = Math.max(0, tag.getIntOr("Guards", 0));
        this.men.addAll(tag.read("Men", UUIDUtil.CODEC.listOf()).orElse(List.of()));
        this.feast = tag.getLongOr("Feast", Long.MIN_VALUE);
        this.bread = tag.getLongOr("Bread", Long.MIN_VALUE);
        this.plot = tag.getLongOr("Plot", 0L);
        this.told = tag.getIntOr("Told", 0);
        this.risen = tag.getBooleanOr("Risen", false);
        this.left = tag.getIntOr("Left", 0);
        this.strength = tag.getIntOr("Strength", 0);
        this.standing = tag.getIntOr("Standing", 0);
        this.led = tag.getBooleanOr("Led", false);
        this.placed = tag.getBooleanOr("Placed", false);
        this.rebels.addAll(tag.read("Rebels", UUIDUtil.CODEC.listOf()).orElse(List.of()));
        this.head = tag.read("Head", UUIDUtil.CODEC).orElse(null);
        this.price = tag.getIntOr("Price", 0);
        this.out = tag.getBooleanOr("Out", false);
        this.notes.addAll(tag.read("Notes", Note.CODEC.listOf()).orElse(List.of()));
    }

    private CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Realm", this.realm.id());
        tag.store("Owner", UUIDUtil.CODEC, this.owner);
        tag.putLong("Since", this.since);
        tag.putLong("Day", this.day);
        tag.store("Tax", ReignState.Tax.CODEC, this.tax);
        tag.putInt("Mood", this.mood);
        tag.putInt("Coffers", this.coffers);
        tag.storeNullable("Steward", Steward.CODEC, this.steward);
        tag.storeNullable("Body", UUIDUtil.CODEC, this.body);
        tag.putInt("Term", this.term);
        tag.putInt("Guards", this.guards);
        tag.store("Men", UUIDUtil.CODEC.listOf(), this.men);
        tag.putLong("Feast", this.feast);
        tag.putLong("Bread", this.bread);
        tag.putLong("Plot", this.plot);
        tag.putInt("Told", this.told);
        if (this.risen) {
            tag.putBoolean("Risen", true);
            tag.putInt("Left", this.left);
            tag.putInt("Strength", this.strength);
            tag.putInt("Standing", this.standing);
            tag.putBoolean("Led", this.led);
            tag.putBoolean("Placed", this.placed);
            tag.store("Rebels", UUIDUtil.CODEC.listOf(), this.rebels);
            tag.storeNullable("Head", UUIDUtil.CODEC, this.head);
            tag.putInt("Price", this.price);
            tag.putBoolean("Out", this.out);
        }
        tag.store("Notes", Note.CODEC.listOf(), this.notes);
        return tag;
    }
}
