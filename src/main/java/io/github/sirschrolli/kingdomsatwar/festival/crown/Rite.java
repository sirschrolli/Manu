package io.github.sirschrolli.kingdomsatwar.festival.crown;

import io.github.sirschrolli.kingdomsatwar.court.Nobles;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.network.CrownScenePayload;
import io.github.sirschrolli.kingdomsatwar.network.CrownTunePayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.Crowning;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Feier im Thronsaal (seit 2.0): Der König sitzt schon auf seinem Thron, da ziehen die Gäste ein – Adel, Gesandte und die Leibwache –, der Herold zählt seine Taten auf, ein Page bringt
 * die Krone auf einem Samtkissen herein, sie erhebt sich und senkt sich auf sein Haupt. Alles liegt auf den Takten der Musik {@code crown/rite}: Ein Takt dauert genau {@link #BAR} Ticks.
 */
public final class Rite {
    public static final int BAR = 64;
    /** Der Herold beginnt zu sprechen; die Krone wird hereingetragen; sie erhebt sich; sie sitzt; alle stehen auf; die Wache hebt die Schwerter; die Musik ist aus. */
    public static final int SPEAKS = 2 * BAR;
    public static final int BRINGS = 6 * BAR;
    public static final int RISES = 9 * BAR;
    public static final int CROWNED = 10 * BAR;
    public static final int STANDS = CROWNED + 74;
    public static final int ARCH = 12 * BAR;
    public static final int OVER = 14 * BAR;
    /** Wann welche Zeile zu lesen ist. */
    public static final int[] LINES = {SPEAKS, SPEAKS + BAR, SPEAKS + 2 * BAR, SPEAKS + 3 * BAR, RISES - 12, STANDS + 6};
    /** So weit vor dem Thron hält der Page. */
    private static final double HALT = 2.9;
    /** Die Gasse: so weit neben der Mitte steht die Wache, und so weit, wenn sie das Dach aus Schwertern bildet. */
    private static final double LANE = 2.25;
    private static final double BLADES = 1.45;
    private static final int MOST = 16;
    private static final double HEARD = 64.0;

    /** Ein Gast: wo er steht und wann er hereinkommt. */
    private record Seat(RevellerEntity who, Vec3 spot, boolean guard) {}

    private final Crownings.Feast feast;
    private final Hall hall;
    private final Vec3 from;
    private final List<Seat> seats = new ArrayList<>();
    /** Wer noch draußen wartet, mit seinem Platz. */
    private final List<Runnable> queue = new ArrayList<>();
    private @Nullable RevellerEntity herald;
    private @Nullable RevellerEntity page;
    private @Nullable CrownFlightEntity crown;
    private int t;

    Rite(ServerLevel level, ServerPlayer king, Town town, Crownings.Feast feast) {
        this.feast = feast;
        this.hall = feast.hall;
        this.from = this.hall.outside(level, 2.6);
    }

    int time() {
        return this.t;
    }

    Hall hall() {
        return this.hall;
    }

    /** Die Gäste, vorn die vom Thron. */
    List<RevellerEntity> guests(boolean guards) {
        return this.seats.stream().filter(seat -> seat.guard == guards).map(Seat::who).toList();
    }

    // =====================================================================================
    // Wer kommt
    // =====================================================================================

    private void invite(ServerLevel level, ServerPlayer king) {
        RandomSource random = level.getRandom();
        List<Vec3> lane = new ArrayList<>();
        for (double d = 5.4; d < this.hall.length() - 1.6 && lane.size() < 8; d += 3.3) {
            for (int s = -1; s <= 1; s += 2) {
                Vec3 at = this.hall.stand(level, d, s * LANE);
                if (at != null) {
                    lane.add(at);
                }
            }
        }
        List<Vec3> spots = new ArrayList<>(this.hall.places(level, 4.3, 1.45, LANE, 4.1));
        spots.removeIf(spot -> lane.stream().anyMatch(guard -> guard.distanceToSqr(spot) < 1.1));
        spots.sort(Comparator.comparingDouble(this.hall::depth));
        for (Vec3 at : lane) {
            this.queue.add(() -> this.enter(level, "royal_guard", false, TownNames.citizen(random, false), null, at, true));
        }
        List<Runnable> people = new ArrayList<>();
        int i = 0;
        for (Nobles.Head head : Nobles.heads(level.getServer(), king.getUUID())) {
            if (i < spots.size()) {
                Vec3 at = spots.get(i++);
                people.add(() -> this.enter(level, head.look(), head.female(), head.name(), head.full(), at, false));
            }
        }
        for (Crownings.Envoy envoy : Crownings.envoys(level, king.getUUID())) {
            if (i < spots.size()) {
                Vec3 at = spots.get(i++);
                people.add(() -> this.enter(level, "noble", envoy.female(), envoy.name(), Component.translatable("crown.kingdomsatwar.envoy", envoy.name(), envoy.realm().shortName()), at, false));
            }
        }
        for (; i < spots.size() && people.size() < MOST; i++) {
            Vec3 at = spots.get(i);
            boolean female = i % 2 == 1;
            people.add(() -> this.enter(level, "noble", female, TownNames.citizen(random, female), null, at, false));
        }
        this.queue.addAll(people);
    }

    private void enter(ServerLevel level, String trade, boolean female, String name, @Nullable Component full, Vec3 spot, boolean guard) {
        double side = this.seats.size() % 2 == 0 ? -0.8 : 0.8;
        Vec3 at = this.from.add(this.hall.beside().scale(side));
        RevellerEntity who = Crownings.person(level, this.feast, trade, female, name, at, this.hall.toThrone());
        if (who == null) {
            return;
        }
        if (full != null) {
            who.setCustomName(full);
        }
        if (guard) {
            who.tool("wp_longsword");
        }
        who.send(spot, 0.52);
        this.seats.add(new Seat(who, spot, guard));
    }

    // =====================================================================================
    // Takt für Takt
    // =====================================================================================

    /** Ein Tick; {@code true}, wenn die Feier vorbei ist. */
    boolean tick(ServerLevel level, ServerPlayer king, Town town) {
        int t = this.t++;
        if (t == 0) {
            this.begin(level, king, town);
        }
        if (t % 5 == 0 && !this.queue.isEmpty()) {
            for (int i = 0; i < 2 && !this.queue.isEmpty(); i++) {
                this.queue.removeFirst().run();
            }
        }
        if (t == SPEAKS + BAR) {
            // (wer jetzt noch draußen steht, hat den Weg nicht gefunden)
            for (Seat seat : this.seats) {
                if (!seat.who.there(1.6)) {
                    seat.who.teleportTo(seat.spot.x, seat.spot.y, seat.spot.z);
                }
            }
        }
        Vec3 throne = this.hall.at(0.0, 0.0).add(0.0, 1.4, 0.0);
        Vec3 looks = t > BRINGS - 30 && t < RISES && this.page != null ? this.page.getEyePosition() : this.crown != null && t < CROWNED ? this.crown.place(0.0f) : throne;
        for (Seat seat : this.seats) {
            if (seat.who.there(1.0)) {
                seat.who.face(t >= ARCH - 24 && seat.guard ? seat.who.position().subtract(this.hall.beside().scale(Math.signum(this.hall.side(seat.spot)))) : looks);
            }
        }
        this.speech(level, king, t);
        this.carry(level, king, t);
        if (t == CROWNED) {
            this.crowned(level, king, town);
        }
        if (t > CROWNED && t < OVER && t % 2 == 0) {
            Vec3 at = this.hall.at(2.0 + level.getRandom().nextDouble() * Math.max(2.0, this.hall.length() - 4.0), (level.getRandom().nextDouble() - 0.5) * 7.0);
            level.sendParticles(ParticleTypes.CHERRY_LEAVES, at.x, this.hall.floor() + 5.2, at.z, 2, 0.9, 0.2, 0.9, 0.0);
        }
        if (t == BRINGS - 20) {
            for (Seat seat : this.seats) {
                if (seat.guard) {
                    seat.who.loop("praesentiert", level.getGameTime());
                }
            }
        }
        if (t == STANDS) {
            for (Seat seat : this.seats) {
                seat.who.kneels(false);
                if (seat.guard) {
                    seat.who.loop("", 0L);
                } else {
                    seat.who.loop(switch (seat.who.getId() % 3) {
                        case 0 -> "jubelt";
                        case 1 -> "klatscht";
                        default -> "winkt_hoch";
                    }, level.getGameTime());
                }
            }
            level.playSound(null, king.blockPosition(), ModSounds.VENTOR_CROWD.get(), SoundSource.NEUTRAL, 1.1f, 1.0f);
            level.playSound(null, king.blockPosition(), ModSounds.MYSTIK_APPLAUSE.get(), SoundSource.NEUTRAL, 1.0f, 1.0f);
        }
        if (t == ARCH - 24 || t == ARCH) {
            this.arch(level, t == ARCH);
        }
        return t >= OVER;
    }

    private void begin(ServerLevel level, ServerPlayer king, Town town) {
        this.hall.doors(level, true);
        king.setData(Crowning.BARE, true);
        this.invite(level, king);
        boolean queen = town.queen();
        RandomSource random = level.getRandom();
        Vec3 stands = this.hall.stand(level, 3.1, -1.9);
        this.herald = Crownings.person(level, this.feast, "crier", queen, TownNames.citizen(random, queen), this.from, this.hall.toThrone());
        if (this.herald != null) {
            this.herald.send(stands == null ? this.hall.floor(level, 3.4, -1.9) : stands, 0.62);
        }
        this.page = Crownings.person(level, this.feast, "page", random.nextBoolean(), TownNames.citizen(random, false), this.from.add(this.hall.ahead().scale(1.8)), this.hall.toThrone());
        if (this.page != null) {
            this.page.tool(Crownings.CUSHION);
            this.page.led(true);
        }
        CrownTunePayload.play(level, king.position(), CrownTunePayload.RITE, HEARD);
        List<Component> lines = Crownings.speech(king, town);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(king) < HEARD * HEARD) {
                ModNetwork.send(player, new CrownScenePayload(player == king, this.hall.throne(), this.hall.facing(), (float) this.hall.length(), (float) this.hall.floor(), level.getGameTime(),
                        king.getId(), this.herald == null ? 0 : this.herald.getId(), this.page == null ? 0 : this.page.getId(), lines));
            }
        }
        level.playSound(null, king.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.6f, 0.8f);
    }

    private void speech(ServerLevel level, ServerPlayer king, int t) {
        if (this.herald == null) {
            return;
        }
        if (this.herald.there(1.0)) {
            this.herald.face(t < SPEAKS - 60 || t >= CROWNED ? king.getEyePosition() : this.hall.at(10.0, 1.0).add(0.0, 1.0, 0.0));
        } else if (t == SPEAKS - 46) {
            Vec3 way = this.herald.way();
            if (way != null) {
                this.herald.teleportTo(way.x, way.y, way.z);
            }
        }
        if (t == SPEAKS - 44) {
            this.herald.act("blaest");
        }
        for (int i = 0; i < 4; i++) {
            if (t == SPEAKS + i * BAR + 4) {
                this.herald.act(List.of("redet_a", "redet_b", "redet_c", "redet_a").get(i));
                level.playSound(null, this.herald.blockPosition(), ModSounds.humanYes(this.herald.isFeminine()), SoundSource.NEUTRAL, 0.9f, this.herald.getVoicePitch());
            }
        }
    }

    /** Der Page geht im Takt den Gang hinauf; dann erhebt sich die Krone von seinem Kissen. */
    private void carry(ServerLevel level, ServerPlayer king, int t) {
        if (this.page != null && t <= RISES) {
            double u = Mth.clamp((t - (BRINGS - 26)) / (double) (RISES - 14 - (BRINGS - 26)), 0.0, 1.0);
            double d = Mth.lerp(u, this.hall.length() + 4.4, HALT);
            Vec3 at = this.hall.floor(level, d, 0.0);
            // (über eine Stufe geht er, statt zu springen)
            double y = Mth.lerp(0.3, this.page.getY(), at.y);
            this.page.lead(new Vec3(at.x, Math.abs(y - at.y) < 0.02 ? at.y : y, at.z), this.hall.toThrone());
        }
        if (t == RISES) {
            // (dort lag sie im Bild auf dem Kissen: RevellerRenderer)
            Vec3 cushion = (this.page == null ? this.hall.floor(level, HALT, 0.0) : this.page.position()).add(0.0, 1.0, 0.0).subtract(this.hall.ahead().scale(0.40));
            if (this.page != null) {
                this.page.tool(Crownings.EMPTY_CUSHION);
            }
            this.crown = CrownFlightEntity.rise(level, cushion, king, CROWNED - RISES);
            level.playSound(null, king.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.2f, 0.8f);
        }
        if (t == CROWNED + 40 && this.page != null) {
            this.page.led(false);
            this.page.act("verneigt");
        }
        if (t == CROWNED + 90 && this.page != null) {
            this.page.send(this.hall.floor(level, HALT + 0.4, 2.1), 0.4);
        }
    }

    private void crowned(ServerLevel level, ServerPlayer king, Town town) {
        if (this.crown != null) {
            this.crown.discard();
            this.crown = null;
        }
        Crownings.crowned(king, town, this.hall.throne());
        for (Seat seat : this.seats) {
            if (!seat.guard) {
                seat.who.kneels(true);
            }
        }
        if (this.herald != null) {
            this.herald.act("verneigt");
        }
        Vec3 head = king.position().add(0.0, 1.9, 0.0);
        level.sendParticles(CrownFlightEntity.GLEAM, head.x, head.y, head.z, 70, 0.55, 0.45, 0.55, 0.0);
        for (int i = 0; i < 2; i++) {
            level.playSound(null, king.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2.0f, i == 0 ? 0.75f : 1.0f);
        }
    }

    /** Die Wache tritt in die Gasse und hebt die Schwerter zu einem Dach. */
    private void arch(ServerLevel level, boolean raise) {
        for (Seat seat : this.seats) {
            if (seat.guard) {
                Vec3 in = this.hall.stand(level, this.hall.depth(seat.spot), Math.signum(this.hall.side(seat.spot)) * BLADES);
                if (!raise) {
                    seat.who.send(in == null ? seat.spot : in, 0.4);
                    continue;
                }
                seat.who.led(true);
                seat.who.lead(in == null ? seat.who.position() : in, this.turned(seat.spot));
                seat.who.loop("spalier", level.getGameTime());
            }
        }
    }

    /** Zur Mitte hin. */
    private float turned(Vec3 spot) {
        Vec3 in = this.hall.beside().scale(-Math.signum(this.hall.side(spot)));
        return (float) Math.toDegrees(Math.atan2(-in.x, in.z));
    }

    /** Er ist vor der Zeit aufgestanden: Die Krone kehrt auf das Kissen zurück, und alle gehen wieder. */
    void stop(ServerPlayer king) {
        king.setData(Crowning.BARE, false);
        if (this.crown != null) {
            this.crown.discard();
            this.crown = null;
        }
    }

    /** Ist er schon gekrönt? */
    boolean done() {
        return this.t > CROWNED;
    }
}
