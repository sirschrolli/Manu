package io.github.sirschrolli.kingdomsatwar.tourney;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec2;
import org.jspecify.annotations.Nullable;

/**
 * Ein laufendes Turnier an einer Turniertafel (seit 3.0.5): wer reitet, gegen welche drei Ritter (einer je Runde, immer stärker), die
 * Bahn, und wie es in der laufenden Tjost steht – Gang, Punkte, wer schon aus dem Sattel ist, und wo der Ritter gerade reitet. Den
 * Ablauf regelt {@link Joust}, Anfang und Ende {@link Tournament}.
 */
public final class Tourney {
    /** Wie weit die laufende Tjost ist. */
    public enum Phase {
        /** Der Ritter reitet in die Schranken bis an sein Ende. */
        ENTER,
        /** Er wartet am Ende; der Spieler soll ans andere Ende (zu Pferd, die Lanze in der Hand, neben der Schranke). */
        READY,
        /** Der Spieler wartet auf derselben Seite der Schranke: Der Ritter wendet um ihr Ende auf die andere. */
        SWITCH,
        /** Drei, zwei, eins … */
        COUNTDOWN,
        /** Der Ansturm: bis der Ritter hinter dem anderen Ende ausgeritten ist. */
        CHARGE,
        /** Nach dem Gang: Er wendet um das Ende der Schranke auf die andere Seite. */
        TURN,
        /** Die Tjost ist entschieden: Verkündung, Gruß, Abritt. */
        RESULT;

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        static Phase byId(String id) {
            for (Phase phase : values()) {
                if (phase.id().equals(id)) {
                    return phase;
                }
            }
            return ENTER;
        }
    }

    /** So viele Runden (Gegner) hat ein Turnier. */
    public static final int ROUNDS = 3;

    final UUID player;
    final List<String> opponents;
    final Lists lists;
    final int fee;
    int round;
    Phase phase = Phase.ENTER;
    int timer;
    int pass;
    int scorePlayer;
    int scoreKnight;
    /** Punkte im laufenden Gang (−1: noch keine Wertung). */
    int passPlayer = -1;
    int passKnight = -1;
    boolean knightUnhorsed;
    boolean playerUnhorsed;
    /** Sind die beiden im laufenden Gang schon aneinander vorbei? */
    boolean crossed;
    /** Hat der Spieler die laufende Tjost gewonnen (in {@link Phase#RESULT})? */
    boolean won;
    @Nullable UUID knight;
    @Nullable UUID horse;
    /** An welchem Ende der Ritter steht (oder losreitet), auf welcher Seite der Schranke, wie schnell (Blöcke je Tick). */
    int npcEnd = 1;
    int npcSide = 1;
    double npcSpeed;
    /** So lange (Ticks) ist der Spieler schon fort. */
    int away;

    // nicht gespeichert: der Weg des Ritters (längs, quer), wann sie aneinander vorbei waren, wie lange der Ritter fehlt, die Leiste oben
    @Nullable List<Vec2> route;
    /** Wo der Helm des Ritters in den letzten Ticks war (das Neueste vorn) – so weit hinkt das Bild beim Spieler hinterher. */
    final java.util.ArrayDeque<net.minecraft.world.phys.Vec3> trail = new java.util.ArrayDeque<>();
    int crossTick;
    int missing;
    @Nullable String barText;
    int routeIndex;
    float routeSpeed;
    float routeEndYaw;
    @Nullable ServerBossEvent bar;

    Tourney(UUID player, List<String> opponents, Lists lists, int fee) {
        this.player = player;
        this.opponents = new ArrayList<>(opponents);
        this.lists = lists;
        this.fee = fee;
    }

    public UUID player() {
        return this.player;
    }

    public Phase phase() {
        return this.phase;
    }

    public int round() {
        return this.round;
    }

    public int pass() {
        return this.pass;
    }

    public int scorePlayer() {
        return this.scorePlayer;
    }

    public int scoreKnight() {
        return this.scoreKnight;
    }

    public Lists lists() {
        return this.lists;
    }

    /** Punkte im laufenden Gang (−1: noch keine Wertung). */
    public int passPlayer() {
        return this.passPlayer;
    }

    public int passKnight() {
        return this.passKnight;
    }

    public boolean crossed() {
        return this.crossed;
    }

    public boolean knightUnhorsed() {
        return this.knightUnhorsed;
    }

    public @Nullable UUID knight() {
        return this.knight;
    }

    public @Nullable UUID horse() {
        return this.horse;
    }

    /** Der Schlüssel des Ritters der laufenden Runde (in der {@link Ranking Rangliste}). */
    public String opponent() {
        return this.opponents.get(Math.min(this.round, this.opponents.size() - 1));
    }

    public List<String> opponents() {
        return List.copyOf(this.opponents);
    }

    // =====================================================================================
    // Speichern
    // =====================================================================================

    void save(ValueOutput output) {
        output.store("Player", UUIDUtil.CODEC, this.player);
        output.store("Opponents", Codec.STRING.listOf(), this.opponents);
        output.store("Lists", Lists.CODEC, this.lists);
        output.putInt("Fee", this.fee);
        output.putInt("Round", this.round);
        output.putString("Phase", this.phase.id());
        output.putInt("Timer", this.timer);
        output.putInt("Pass", this.pass);
        output.putInt("ScorePlayer", this.scorePlayer);
        output.putInt("ScoreKnight", this.scoreKnight);
        output.putInt("PassPlayer", this.passPlayer);
        output.putInt("PassKnight", this.passKnight);
        output.putBoolean("KnightUnhorsed", this.knightUnhorsed);
        output.putBoolean("PlayerUnhorsed", this.playerUnhorsed);
        output.putBoolean("Crossed", this.crossed);
        output.putBoolean("Won", this.won);
        output.storeNullable("Knight", UUIDUtil.CODEC, this.knight);
        output.storeNullable("Horse", UUIDUtil.CODEC, this.horse);
        output.putInt("NpcEnd", this.npcEnd);
        output.putInt("NpcSide", this.npcSide);
        output.putDouble("NpcSpeed", this.npcSpeed);
    }

    static @Nullable Tourney load(ValueInput input) {
        UUID player = input.read("Player", UUIDUtil.CODEC).orElse(null);
        Lists lists = input.read("Lists", Lists.CODEC).orElse(null);
        List<String> opponents = input.read("Opponents", Codec.STRING.listOf()).orElse(List.of());
        if (player == null || lists == null || opponents.isEmpty()) {
            return null;
        }
        Tourney tourney = new Tourney(player, opponents, lists, input.getIntOr("Fee", 0));
        tourney.round = input.getIntOr("Round", 0);
        tourney.phase = Phase.byId(input.getStringOr("Phase", "enter"));
        tourney.timer = input.getIntOr("Timer", 0);
        tourney.pass = input.getIntOr("Pass", 0);
        tourney.scorePlayer = input.getIntOr("ScorePlayer", 0);
        tourney.scoreKnight = input.getIntOr("ScoreKnight", 0);
        tourney.passPlayer = input.getIntOr("PassPlayer", -1);
        tourney.passKnight = input.getIntOr("PassKnight", -1);
        tourney.knightUnhorsed = input.getBooleanOr("KnightUnhorsed", false);
        tourney.playerUnhorsed = input.getBooleanOr("PlayerUnhorsed", false);
        tourney.crossed = input.getBooleanOr("Crossed", false);
        tourney.won = input.getBooleanOr("Won", false);
        tourney.knight = input.read("Knight", UUIDUtil.CODEC).orElse(null);
        tourney.horse = input.read("Horse", UUIDUtil.CODEC).orElse(null);
        tourney.npcEnd = input.getIntOr("NpcEnd", 1);
        tourney.npcSide = input.getIntOr("NpcSide", 1);
        tourney.npcSpeed = input.getDoubleOr("NpcSpeed", 0.0);
        return tourney;
    }
}
