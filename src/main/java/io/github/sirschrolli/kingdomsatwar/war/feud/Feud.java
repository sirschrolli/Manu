package io.github.sirschrolli.kingdomsatwar.war.feud;

import com.mojang.serialization.Codec;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Ein Krieg zweier Reiche gegeneinander (seit 2.0, Teil 10): wer, warum, wie weit er ist, wo die nächste Schlacht geschlagen wird und auf wessen Seite die Spieler stehen. */
public final class Feud {
    /** Wie weit er ist. */
    public enum Stage {
        /** Der Streit ist ausgebrochen; Boten ziehen los und werben um Hilfe. */
        TENSION,
        /** Ort und Zeit der Schlacht stehen fest. */
        MARCH,
        /** Es wird gekämpft. */
        BATTLE,
        /** Die Heere sammeln neue Kraft für die nächste Schlacht. */
        LULL
    }

    static final Codec<Feud> CODEC = CompoundTag.CODEC.xmap(Feud::new, Feud::write);

    /** Zwei gewonnene Schlachten, und der Verlierer verliert seine Burg. */
    public static final int WINS = 2;
    /** So viele Gründe gibt es, sich zu streiten. */
    public static final int CAUSES = 8;
    /** Ab hier ist es kein Krieg zwischen Nachbarn, sondern ein Streit um den Thron ({@link io.github.sirschrolli.kingdomsatwar.war.fall.Strifes}): a will an die Stelle von b treten. */
    public static final int CIVIL = 100;

    final UUID id;
    final Realm a;
    final Realm b;
    final int cause;
    Stage stage = Stage.TENSION;
    /** Seit wann diese Stufe läuft (Uhr der Oberwelt: Wer die Nacht verschläft, für den vergeht auch sie). */
    long since;
    /** Wann es weitergeht (Uhr der Oberwelt); in {@link Stage#MARCH} der Beginn der Schlacht. */
    long due;
    /** Seit wann die Heere sich gegenüberstehen (Spielzeit). */
    long drawn;
    int round;
    int winsA;
    int winsB;
    /** Das Schlachtfeld und die Richtung von a nach b (Grad, 0 = Osten, 90 = Süden). */
    @Nullable BlockPos field;
    float toward;
    /** Ist der Platz schon genau ausgesucht (dort war jemand)? */
    boolean settled;
    /** Auf wessen Seite ein Spieler steht: 1 für a, −1 für b. */
    final Map<UUID, Integer> sides = new HashMap<>();
    /** Wessen Gold er genommen hat (1: von a, 2: von b, 3: von beiden). */
    final Map<UUID, Integer> paid = new HashMap<>();
    /** Was ihm für den Sieg versprochen ist (Silber). */
    final Map<UUID, Integer> promised = new HashMap<>();
    /** Wie viele Gegner er in dieser Schlacht besiegt hat. */
    final Map<UUID, Integer> deeds = new HashMap<>();
    /** In wie vielen Schlachten dieses Kriegs er wirklich mitgekämpft hat. */
    final Map<UUID, Integer> helped = new HashMap<>();
    /** Welche Boten schon bei wem waren (1: von a, 2: von b). */
    final Map<UUID, Integer> visited = new HashMap<>();
    // die laufende Schlacht
    int size;
    int leftA;
    int leftB;
    int fallenA;
    int fallenB;
    boolean charged;
    /** Seit wie vielen Ticks niemand mehr zusieht. */
    int alone;
    final Set<UUID> menA = new LinkedHashSet<>();
    final Set<UUID> menB = new LinkedHashSet<>();

    Feud(UUID id, Realm a, Realm b, int cause, long now) {
        this.id = id;
        this.a = a;
        this.b = b;
        this.cause = cause;
        this.since = now;
    }

    public UUID id() {
        return this.id;
    }

    public Realm a() {
        return this.a;
    }

    public Realm b() {
        return this.b;
    }

    public Stage stage() {
        return this.stage;
    }

    public long due() {
        return this.due;
    }

    public @Nullable BlockPos field() {
        return this.field;
    }

    public int winsA() {
        return this.winsA;
    }

    public int winsB() {
        return this.winsB;
    }

    public int cause() {
        return this.cause;
    }

    /** Streiten hier der Herrscher (b) und ein Anwärter (a, sein Reich gibt es noch nicht) um denselben Thron? */
    public boolean civil() {
        return this.cause >= CIVIL;
    }

    /** So viele Schlachten muss einer gewinnen: Um den Thron geht es nur einmal. */
    int needed() {
        return this.civil() ? 1 : WINS;
    }

    /** Wer auf einer Seite steht (1 für a, −1 für b), und in wie vielen Schlachten er wirklich mitgekämpft hat. */
    public Map<UUID, Integer> sides() {
        return Map.copyOf(this.sides);
    }

    public int helped(UUID player) {
        return this.helped.getOrDefault(player, 0);
    }

    /** Auf wessen Seite er steht: 1 für a, −1 für b, 0 für niemanden. */
    public int side(UUID player) {
        return this.sides.getOrDefault(player, 0);
    }

    public Realm realm(int side) {
        return side >= 0 ? this.a : this.b;
    }

    public boolean involves(Realm realm) {
        return this.a.equals(realm) || this.b.equals(realm);
    }

    /** Die Kennung einer Seite: Ihre Krieger tragen sie wie die eines Heerhaufens. */
    public UUID camp(int side) {
        return new UUID(FieldBattle.PREFIX | this.id.getMostSignificantBits() & 0xFFFFFFFEL | (side >= 0 ? 1L : 0L), this.id.getLeastSignificantBits());
    }

    /** Das Kennzeichen einer Seite in {@link #paid} und {@link #visited}. */
    static int bit(int side) {
        return side >= 0 ? 1 : 2;
    }

    Set<UUID> men(int side) {
        return side >= 0 ? this.menA : this.menB;
    }

    /** „Es begann mit einem versetzten Grenzstein.“ */
    public Component reason() {
        return this.civil() ? io.github.sirschrolli.kingdomsatwar.war.fall.Hold.reason(this.cause - CIVIL) : Component.translatable("feud.kingdomsatwar.cause." + Math.floorMod(this.cause, CAUSES));
    }

    /** Wie man diese Seite nennt (ein Anwärter hat noch kein Reich, aber man nennt ihn schon nach dem Haus, aus dem er stammt). */
    public Component called(int side) {
        return this.realm(side).shortName();
    }

    // =====================================================================================
    // Speichern
    // =====================================================================================

    private Feud(CompoundTag tag) {
        this.id = tag.read("Id", UUIDUtil.CODEC).orElseGet(UUID::randomUUID);
        this.a = realm(tag, "A", Realm.EISENMARK);
        this.b = realm(tag, "B", Realm.RABENSTEIN);
        this.cause = tag.getIntOr("Cause", 0);
        this.stage = Stage.values()[Math.clamp(tag.getIntOr("Stage", 0), 0, Stage.values().length - 1)];
        this.since = tag.getLongOr("Since", 0L);
        this.due = tag.getLongOr("Due", 0L);
        this.round = tag.getIntOr("Round", 0);
        this.winsA = tag.getIntOr("WinsA", 0);
        this.winsB = tag.getIntOr("WinsB", 0);
        this.field = tag.read("Field", BlockPos.CODEC).orElse(null);
        this.toward = tag.getFloatOr("Toward", 0.0f);
        this.settled = tag.getBooleanOr("Settled", false);
        read(tag, "Sides", this.sides);
        read(tag, "Paid", this.paid);
        read(tag, "Promised", this.promised);
        read(tag, "Deeds", this.deeds);
        read(tag, "Helped", this.helped);
        read(tag, "Visited", this.visited);
        this.size = tag.getIntOr("Size", 0);
        this.leftA = tag.getIntOr("LeftA", 0);
        this.leftB = tag.getIntOr("LeftB", 0);
        this.fallenA = tag.getIntOr("FallenA", 0);
        this.fallenB = tag.getIntOr("FallenB", 0);
        this.charged = tag.getBooleanOr("Charged", false);
        this.drawn = tag.getLongOr("Drawn", 0L);
        this.menA.addAll(tag.read("MenA", UUIDUtil.CODEC.listOf()).orElse(List.of()));
        this.menB.addAll(tag.read("MenB", UUIDUtil.CODEC.listOf()).orElse(List.of()));
    }

    private static Realm realm(CompoundTag tag, String key, Realm instead) {
        Realm realm = Realm.byId(tag.getStringOr(key, ""));
        return realm == null ? instead : realm;
    }

    private CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.store("Id", UUIDUtil.CODEC, this.id);
        tag.putString("A", this.a.id());
        tag.putString("B", this.b.id());
        tag.putInt("Cause", this.cause);
        tag.putInt("Stage", this.stage.ordinal());
        tag.putLong("Since", this.since);
        tag.putLong("Due", this.due);
        tag.putInt("Round", this.round);
        tag.putInt("WinsA", this.winsA);
        tag.putInt("WinsB", this.winsB);
        if (this.field != null) {
            tag.store("Field", BlockPos.CODEC, this.field);
        }
        tag.putFloat("Toward", this.toward);
        tag.putBoolean("Settled", this.settled);
        write(tag, "Sides", this.sides);
        write(tag, "Paid", this.paid);
        write(tag, "Promised", this.promised);
        write(tag, "Deeds", this.deeds);
        write(tag, "Helped", this.helped);
        write(tag, "Visited", this.visited);
        tag.putInt("Size", this.size);
        tag.putInt("LeftA", this.leftA);
        tag.putInt("LeftB", this.leftB);
        tag.putInt("FallenA", this.fallenA);
        tag.putInt("FallenB", this.fallenB);
        tag.putBoolean("Charged", this.charged);
        tag.putLong("Drawn", this.drawn);
        tag.store("MenA", UUIDUtil.CODEC.listOf(), new ArrayList<>(this.menA));
        tag.store("MenB", UUIDUtil.CODEC.listOf(), new ArrayList<>(this.menB));
        return tag;
    }

    private static final Codec<Map<UUID, Integer>> NUMBERS = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT);

    private static void read(CompoundTag tag, String key, Map<UUID, Integer> into) {
        tag.read(key, NUMBERS).ifPresent(into::putAll);
    }

    private static void write(CompoundTag tag, String key, Map<UUID, Integer> from) {
        if (!from.isEmpty()) {
            tag.store(key, NUMBERS, from);
        }
    }
}
