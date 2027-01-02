package io.github.sirschrolli.kingdomsatwar.entity.mind;

import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.group.Downed;
import io.github.sirschrolli.kingdomsatwar.group.Lobby;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was die Monster rings um einen Spieler von ihm merken können (seit 2.0): seine Spur, wie gut man ihn sieht, ob er blutet, welche Kniffe sie schon kennen
 * und wer ihn gerade umringt. Nichts davon wird gespeichert.
 */
public final class Prey {
    /** Ein Punkt seiner Spur. {@code part}: Wo Wasser, ein Ritt oder ein Flug sie unterbricht, beginnt ein neuer Teil. */
    record Step(Vec3 pos, long time, boolean bloody, boolean faint, int part) {}

    private static final Map<UUID, Prey> ALL = new HashMap<>();

    /** So weit (Blöcke) liegen zwei Punkte der Spur auseinander. */
    private static final double STRIDE = 2.0;
    /** So lange (Ticks) hält sich eine Spur: gewöhnlich, wenn er blutet, wenn er schleicht. Im Regen nur halb so lang. */
    static final int SCENT = 1200;
    static final int BLOOD_SCENT = 2400;
    static final int FAINT_SCENT = 400;
    private static final int LONGEST = 160;
    /** Höchstens so viele Monster zugleich machen sich nach ihm auf die Suche. */
    static final int MOST_SEEKERS = 6;
    /** Unter diesem Anteil seiner Lebenskraft blutet er. */
    public static final float BLEEDS = 0.5f;

    private final List<Step> trail = new ArrayList<>();
    /** So viele Punkte sind vorn schon weggefallen (damit jeder seine Nummer behält). */
    private long gone;
    private int part;
    private boolean cut = true;
    private @Nullable ResourceKey<Level> world;
    private Vec3 at = Vec3.ZERO;
    private Vec3 speed = Vec3.ZERO;

    final Habits habits = new Habits();
    final Ring ring = new Ring();
    private final Set<Mob> seekers = Collections.newSetFromMap(new WeakHashMap<>());

    /** Wie laut er zuletzt war und bis wann Leiseres daneben nicht zählt. */
    float loud;
    long loudUntil;
    /** Wann ihn zuletzt ein Monster gejagt hat. */
    long hunted = -10000L;
    /** Bis dahin bedrängen sie ihn (er heilt sich oder isst). */
    long opening;
    /** Wann ihm zuletzt jemand den Schild beiseitegeschlagen, wann zuletzt jemand einen Stein geworfen hat. */
    long bashed = -10000L;
    long stoned = -10000L;
    /** Welche Hinweise er schon bekommen hat ({@link Tip}). */
    int told;
    /** Wann zuletzt ein Zeichen über einem Kopf erschien. */
    long signed;
    private boolean home;
    private boolean bleeding;
    private boolean lit;
    private float visibility = 1.0f;

    private Prey() {}

    public static Prey of(Player player) {
        return ALL.computeIfAbsent(player.getUUID(), id -> new Prey());
    }

    static void drop(Player player) {
        ALL.remove(player.getUUID());
    }


    /** Kümmert er die Monster überhaupt? (Nicht im Kreativ- und Zuschauermodus, nicht im Warteraum, und nicht, wenn er verwundet am Boden liegt.) */
    static boolean fair(Player player) {
        return player.isAlive() && !player.isRemoved() && !player.isCreative() && !player.isSpectator() && !Downed.is(player) && !Lobby.safe(player);
    }

    // =====================================================================================
    // Jeder Tick
    // =====================================================================================

    void tick(ServerLevel level, ServerPlayer player) {
        long now = level.getGameTime();
        if (this.world != level.dimension()) {
            this.world = level.dimension();
            this.trail.clear();
            this.cut = true;
            this.at = player.position();
            this.speed = Vec3.ZERO;
        }
        Vec3 moved = player.position().subtract(this.at);
        this.at = player.position();
        this.speed = moved.lengthSqr() > 9.0 ? Vec3.ZERO : this.speed.scale(0.75).add(moved.scale(0.25));
        if (!fair(player)) {
            this.cut = true;
            this.bleeding = false;
            this.lit = false;
            return;
        }
        int t = player.tickCount;
        if (t % 20 == 3) {
            this.home = Towns.of(level.getServer()).at(level.dimension(), player.blockPosition()) != null;
        }
        if (t % 5 == 1) {
            this.bleeding = player.getHealth() < player.getMaxHealth() * BLEEDS;
            boolean torch = Stealth.carriesLight(player);
            this.visibility = Stealth.visibility(level, player, torch, this.bleeding);
            this.lit = Stealth.shines(level, player, torch);
        }
        if (t % 4 == 0) {
            this.tread(level, player, now);
        }
        if (this.bleeding && t % 14 == 0) {
            level.sendParticles(new DustParticleOptions(0x7D0A0A, 0.9f), player.getX(), player.getY() + 0.9, player.getZ(), 2, 0.16, 0.2, 0.16, 0.0);
        }
        if (!this.home && Senses.open(level)) {
            if (this.bleeding && t % 40 == 7) {
                Senses.smell(level, player);
            }
            if (this.lit && t % 40 == 27) {
                Senses.glimpse(level, player);
            }
        }
        if (t % 40 == 11 && now - this.hunted > 400) {
            this.habits.forget();
        }
    }

    // =====================================================================================
    // Die Spur
    // =====================================================================================

    private void tread(ServerLevel level, ServerPlayer player, long now) {
        int old = 0;
        while (old < this.trail.size() && (this.trail.size() - old > LONGEST || now - this.trail.get(old).time() > lasts(level, this.trail.get(old)))) {
            old++;
        }
        if (old > 0) {
            this.trail.subList(0, old).clear();
            this.gone += old;
        }
        if (this.home || !Senses.open(level) || player.isPassenger() || player.isInWater() || player.isInLava() || player.getAbilities().flying || player.isFallFlying()) {
            this.cut = true;
            return;
        }
        if (!player.onGround()) {
            return;
        }
        double far = this.trail.isEmpty() ? Double.MAX_VALUE : this.trail.getLast().pos().distanceToSqr(this.at);
        if (far > 64.0) {
            this.cut = true;
        }
        if (this.cut || far >= STRIDE * STRIDE) {
            if (this.cut) {
                this.part++;
                this.cut = false;
            }
            this.trail.add(new Step(this.at, now, this.bleeding, player.isCrouching(), this.part));
        }
    }

    private static int lasts(ServerLevel level, Step step) {
        int ticks = step.bloody() ? BLOOD_SCENT : step.faint() ? FAINT_SCENT : SCENT;
        return level.isRainingAt(BlockPos.containing(step.pos()).above()) ? ticks / 2 : ticks;
    }

    /** Die Nummer des jüngsten Punkts seiner Spur in Reichweite, nicht älter als {@code since} (oder -1). */
    long find(Vec3 from, double reach, long since) {
        for (int i = this.trail.size() - 1; i >= 0; i--) {
            Step step = this.trail.get(i);
            if (step.time() < since) {
                return -1L;
            }
            double dx = step.pos().x - from.x;
            double dz = step.pos().z - from.z;
            if (Math.abs(step.pos().y - from.y) < 2.6 && dx * dx + dz * dz < reach * reach) {
                return this.gone + i;
            }
        }
        return -1L;
    }

    /** Dieser Punkt der Spur ({@code null}: verweht, oder so weit ist er noch nicht gegangen). */
    @Nullable Step step(long number) {
        long i = number - this.gone;
        return i < 0 || i >= this.trail.size() ? null : this.trail.get((int) i);
    }

    /** Ist schon alles verweht, was vor diesem Punkt lag, und er selbst auch? */
    boolean faded(long number) {
        return number < this.gone;
    }

    public int trailLength() {
        return this.trail.size();
    }

    // =====================================================================================
    // Was man von ihm merkt
    // =====================================================================================

    /** Seine geglättete Geschwindigkeit (Blöcke je Tick). */
    Vec3 speed() {
        return this.speed;
    }

    /** Wie weit man ihn sieht (Anteil): Dunkelheit und hohes Gras verbergen ihn, Licht und Blut verraten ihn. */
    public float visibility() {
        return this.visibility;
    }

    public boolean bleeding() {
        return this.bleeding;
    }

    /** Ist er in einer Siedlung? Dort zieht er keine Monster hinter sich her. */
    boolean home() {
        return this.home;
    }

    // =====================================================================================
    // Wer nach ihm sucht
    // =====================================================================================

    /** Darf sich noch eines auf die Suche machen? */
    boolean room(Mob mob) {
        this.seekers.removeIf(m -> !m.isAlive() || m.isRemoved() || !Minds.seeks(m));
        return this.seekers.contains(mob) || this.seekers.size() < MOST_SEEKERS;
    }

    void seeks(Mob mob) {
        this.seekers.add(mob);
    }

    int seekers() {
        this.seekers.removeIf(m -> !m.isAlive() || m.isRemoved() || !Minds.seeks(m));
        return this.seekers.size();
    }
}
