package io.github.sirschrolli.kingdomsatwar.festival.ball;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.court.Nobles;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Hall;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Revel;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.network.CrownTunePayload;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RulerHead;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Abend (seit 2.0): Die Gäste ziehen Paar für Paar ein, der Herold ruft ihre Namen aus; dann wird geredet und getrunken, getanzt ({@link BallDance}), jemand sorgt für Aufregung
 * ({@link BallTrouble}), und am Ende verabschieden sich alle und lassen Geschenke da.
 */
final class BallNight {
    enum Stage {ENTRY, MINGLE, CALL, DANCE, FAREWELL, LEAVES}

    /** So viele Paare kommen höchstens aus den Reichen, und so viele sollen es wenigstens sein (sonst kommen die eigenen Häuser und reiche Bürger dazu). */
    static final int MOST = 6;
    private static final int LEAST = 4;
    /** So viele Ticks nach dem Anfang zieht das erste Paar ein, so viele liegen zwischen zweien, und so lange verneigen sie sich. */
    private static final int FIRST = 70;
    private static final int GAP = 104;
    private static final int BOW = 52;
    /** So weit stehen sie draußen hintereinander an. */
    private static final double QUEUE = 1.6;
    /** So schnell (Blöcke je Tick) schreiten sie herein (die Bewegung läuft entsprechend schneller: {@code RevellerRenderer}), so weit vor dem Thron bleiben sie stehen. */
    static final double PACE = 0.0572;
    private static final double FRONT = 5.4;
    /** So viel höher oder tiefer als im Saal darf es vor der Tür sein. */
    private static final double STEPS = 3.2;
    /** Halb so weit gehen Herr und Dame auseinander, Hand in Hand. */
    private static final double HAND = BallDance.Figure.PROMENADE.wide;
    /** So lange wird zwischendurch geredet: vor dem ersten Tanz und danach (wer tanzen will, kann den Herold bitten). */
    private static final int WARM_UP = 420;
    static final int PAUSE = 1300;
    private static final int PATIENCE = 260;
    /** So viel vom Tanz muss man mitgemacht haben, damit es zählt. */
    private static final double ENOUGH = 150.0;
    /** Bis zu diesem Achtel darf man noch einsteigen. */
    private static final double LATE = 200.0;
    private static final double HEARD = 46.0;

    /** Jemand, der eingeladen ist. */
    static final class Guest {
        final @Nullable Realm realm;
        final RevellerEntity who;
        final boolean lady;
        final boolean ruler;
        final int couple;
        /** Was heute Abend schon besprochen ist, und welche Seite des Gesprächs offen ist. */
        boolean praised;
        boolean gossiped;
        boolean gifted;
        boolean danced;
        /** Er ist im Zorn gegangen. */
        boolean gone;
        String page = "";
        List<Realm.Trait> praise = List.of();

        Guest(@Nullable Realm realm, RevellerEntity who, boolean lady, boolean ruler, int couple) {
            this.realm = realm;
            this.who = who;
            this.lady = lady;
            this.ruler = ruler;
            this.couple = couple;
        }
    }

    /** Ein Paar beim Einzug: wie weit vom Thron es gerade ist. */
    private static final class Couple {
        final Guest lord;
        final Guest lady;
        final Component call;
        double depth;
        /** 0 wartet draußen, 1 schreitet herein, 2 verneigt sich, 3 hat seinen Platz. */
        int step;
        int t;
        boolean called;

        Couple(Guest lord, Guest lady, Component call, double depth) {
            this.lord = lord;
            this.lady = lady;
            this.call = call;
            this.depth = depth;
        }

        Guest of(boolean lady) {
            return lady ? this.lady : this.lord;
        }
    }

    final UUID host;
    final UUID town;
    final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;
    final Ballroom room;
    final BallDecor decor;
    final List<Guest> guests = new ArrayList<>();
    final List<RevellerEntity> cupbearers = new ArrayList<>();
    final List<RevellerEntity> cast = new ArrayList<>();
    private final List<Couple> couples = new ArrayList<>();
    private final List<RevellerEntity> minstrels = new ArrayList<>();
    final @Nullable RevellerEntity herald;
    /** Wer beim nächsten Tanz mit wem tanzt, und wer gerade an wessen Stelle tanzt (Paar mal zwei, plus eins für die Dame) und seit welchem Achtel. */
    private final Map<UUID, Guest> asked = new LinkedHashMap<>();
    private final Map<UUID, Integer> dancing = new HashMap<>();
    private final Map<UUID, Double> joined = new HashMap<>();
    /** Wie die Reiche zu Anfang zum Gastgeber standen. */
    private final Map<Realm, Integer> before = new LinkedHashMap<>();
    /** Wer heute schon seinen Becher Wein bekommen hat. */
    final Set<UUID> served = new HashSet<>();
    /** Wer schon welchen Platz hat. */
    private final Map<RevellerEntity, Vec3> spots = new HashMap<>();
    /** Hier ist gerade Platz gemacht worden (um zwei, die sich streiten, stehen alle im Kreis), und so weit. */
    private @Nullable Vec3 ring;
    private double wide;
    Stage stage = Stage.ENTRY;
    int t;
    int dances;
    private long since;
    private double lastBeat;
    private boolean wanted;
    @Nullable BallTrouble trouble;
    /** Heute ist schon etwas dazwischengekommen. */
    private boolean troubled;
    private int away;

    // =====================================================================================
    // Wer kommt
    // =====================================================================================

    BallNight(ServerLevel level, ServerPlayer host, Town town, Ballroom room) {
        this.host = host.getUUID();
        this.town = town.id();
        this.dimension = level.dimension();
        this.room = room;
        Hall hall = room.hall();
        RandomSource random = level.getRandom();
        Vec3 out = hall.outside(level, 3.0);
        for (Invited invited : invited(level, host.getUUID(), room.floor().pairs())) {
            int number = this.couples.size();
            Guest[] pair = new Guest[2];
            for (int i = 0; i < 2; i++) {
                boolean lady = i == 1;
                boolean ruler = lady == invited.female;
                String name = ruler ? invited.name : invited.consort;
                Vec3 at = this.way(level, hall.length() + 3.0 + number * QUEUE, lady ? -HAND : HAND);
                RevellerEntity who = this.person(level, invited.realm != null && ruler ? "ball_ruler" : "ball_guest", lady, name, at, hall.toThrone());
                if (who == null) {
                    throw new IllegalStateException("Kein Gast für den Ball");
                }
                if (invited.head != null) {
                    who.garb(invited.head.key() + (ruler ? "|r" : "|c"));
                }
                who.setCustomName(ruler ? invited.title : Component.translatable("ball.kingdomsatwar.consort", name, invited.house));
                pair[i] = new Guest(invited.realm, who, lady, ruler, number);
                this.guests.add(pair[i]);
            }
            Guest first = pair[invited.female ? 1 : 0];
            Guest second = pair[invited.female ? 0 : 1];
            this.couples.add(new Couple(pair[0], pair[1], Component.translatable("ball.kingdomsatwar.call", first.who.getDisplayName(), second.who.getDisplayName()), hall.length() + 3.0 + number * QUEUE));
            if (invited.realm != null) {
                this.before.put(invited.realm, Goodwill.of(level, invited.realm, this.host));
            }
        }
        // die Spielleute: an der Wand, dem Thron am nächsten; die Mundschenke und der Herold
        List<Vec3> near = new ArrayList<>(room.aside());
        near.sort(Comparator.comparingDouble(hall::depth));
        for (int i = 0; i < 3; i++) {
            RevellerEntity who = this.person(level, "minstrel", i == 1, TownNames.citizen(random, i == 1), near.isEmpty() ? out : near.removeFirst(), hall.toDoor());
            if (who != null) {
                who.tool(List.of("wt_fiddle", "wt_flute", "wt_tabor").get(i));
                this.minstrels.add(who);
            }
        }
        near.sort(Comparator.comparingDouble(at -> -hall.depth(at)));
        this.herald = this.person(level, "crier", false, TownNames.citizen(random, false), near.isEmpty() ? out : near.removeFirst(), hall.toThrone());
        for (int i = 0; i < 2; i++) {
            boolean female = i == 1;
            RevellerEntity who = this.person(level, "cupbearer", female, TownNames.citizen(random, female), near.isEmpty() ? out : near.remove(near.size() / 2), hall.toThrone());
            if (who != null) {
                who.tool("k_tray");
                who.loop("serviert", level.getGameTime());
                this.cupbearers.add(who);
            }
        }
        hall.doors(level, true);
        this.decor = new BallDecor(level, room);
    }

    private @Nullable RevellerEntity person(ServerLevel level, String trade, boolean female, String name, Vec3 at, float yaw) {
        RevellerEntity who = Fairground.REVELLER.get().create(level, EntitySpawnReason.EVENT);
        if (who == null) {
            return null;
        }
        who.become(trade, name, female, this.host);
        who.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        who.setYBodyRot(yaw);
        who.setYHeadRot(yaw);
        this.cast.add(who);
        level.addFreshEntity(who);
        return who;
    }

    /** Ein eingeladenes Paar: der Herrscher (oder wer das Haus führt) und wer ihn begleitet. */
    record Invited(@Nullable Realm realm, @Nullable RulerHead head, String name, Component title, boolean female, String consort, Component house) {}

    /** Die Herrscher aller Reiche, die er kennt und mit denen er nicht im Krieg liegt, die großen und die freundlichen zuerst; sind es wenige, kommen seine Häuser und reiche Bürger dazu. */
    static List<Invited> invited(ServerLevel level, UUID host, int room) {
        ServerLevel home = level.getServer().overworld();
        RealmState state = RealmState.of(home);
        List<Realm> realms = new ArrayList<>();
        for (Realm realm : state.known()) {
            if (!state.isConquered(realm) && !state.isLordFallen(realm) && state.throne(realm).fate != RealmState.Fate.CAPTIVE && Diplomacy.standing(home, realm, host) != Diplomacy.Standing.WAR) {
                realms.add(realm);
            }
        }
        realms.sort(Comparator.comparingInt((Realm realm) -> (realm.great() ? 1000 : 0) + Goodwill.of(home, realm, host)).reversed());
        List<Invited> out = new ArrayList<>();
        int most = Math.min(MOST, room);
        for (Realm realm : realms) {
            if (out.size() < most) {
                RulerHead head = state.head(realm);
                RandomSource fixed = RandomSource.create(head.seed() * 31L + 11L);
                out.add(new Invited(realm, head, head.name().getString(), head.name(), head.female(), TownNames.citizen(fixed, !head.female()), realm.shortName()));
            }
        }
        for (Nobles.Head noble : Nobles.heads(level.getServer(), host)) {
            if (out.size() < Math.min(LEAST, most)) {
                RandomSource fixed = RandomSource.create(noble.name().hashCode() * 31L + 11L);
                out.add(new Invited(null, null, noble.name(), noble.full(), noble.female(), TownNames.citizen(fixed, !noble.female()), Component.translatable("ball.kingdomsatwar.house")));
            }
        }
        RandomSource random = level.getRandom();
        while (out.size() < Math.min(LEAST, most)) {
            boolean female = random.nextBoolean();
            String name = TownNames.citizen(random, female);
            out.add(new Invited(null, null, name, Component.translatable("ball.kingdomsatwar.citizen" + (female ? ".female" : ""), name), female, TownNames.citizen(random, !female),
                    Component.translatable("ball.kingdomsatwar.house")));
        }
        return out;
    }

    // =====================================================================================
    // Jeden Tick
    // =====================================================================================

    /** {@code false}: Alle sind fort. */
    boolean tick(ServerLevel level, @Nullable ServerPlayer host) {
        this.t++;
        if (this.stage != Stage.LEAVES) {
            boolean there = host != null && host.isAlive() && host.level() == level && host.position().distanceTo(this.room.floor().center()) < 48.0;
            this.away = there ? 0 : this.away + 1;
            if (this.away > 400) {
                this.say(level, Component.translatable("ball.kingdomsatwar.host_gone").withStyle(ChatFormatting.GRAY));
                this.leave(level);
                return true;
            }
        }
        switch (this.stage) {
            case ENTRY -> this.entry(level);
            case MINGLE -> this.mingle(level, host);
            case CALL -> this.call(level);
            case DANCE -> this.dance(level);
            case FAREWELL -> this.farewell(level, host);
            case LEAVES -> {
                return this.leaves();
            }
        }
        if (level.getGameTime() % 20 == 9) {
            // (wer im Zorn ging, ist draußen um die Ecke)
            for (Guest guest : this.guests) {
                if (guest.gone && !guest.who.isRemoved() && guest.who.there(1.9)) {
                    puff(guest.who);
                    this.cast.remove(guest.who);
                }
            }
        }
        if (level.getGameTime() % 10 == 4) {
            for (RevellerEntity who : this.minstrels) {
                if (who.there(1.3)) {
                    who.face(this.room.floor().center().add(0.0, 1.5, 0.0));
                }
            }
        }
        return true;
    }

    /** Alle, die dabei sind, lesen das (über der Leiste). */
    void say(ServerLevel level, Component text) {
        for (ServerPlayer player : this.audience(level)) {
            player.sendOverlayMessage(text);
        }
    }

    List<ServerPlayer> audience(ServerLevel level) {
        Vec3 center = this.room.floor().center();
        return level.players().stream().filter(player -> player.position().distanceTo(center) < HEARD).toList();
    }

    private void stage(Stage stage) {
        this.stage = stage;
        this.t = 0;
    }

    // ---------------------------------------------------------------- der Einzug

    private void entry(ServerLevel level) {
        if (this.t == 24 && this.herald != null) {
            this.herald.act("blaest");
        }
        if (this.t % 20 == 5) {
            this.room.hall().doors(level, true);                                               // (wer durch ist, macht sonst hinter sich zu)
        }
        boolean all = true;
        for (int i = 0; i < this.couples.size(); i++) {
            Couple couple = this.couples.get(i);
            // (wer weiter hinten ansteht, geht früher los: In der Tür ist der Abstand dann bei allen gleich)
            if (couple.step == 0 && this.t >= FIRST + i * (GAP - QUEUE / PACE)) {
                couple.step = 1;
                for (boolean lady : new boolean[] {false, true}) {
                    RevellerEntity who = couple.of(lady).who;
                    who.led(true);
                    who.loop(lady ? RevellerEntity.ESCORTED : RevellerEntity.ESCORT, level.getGameTime());
                }
            }
            if (couple.step == 1 && !couple.called && couple.depth < this.room.hall().length() + 0.6) {
                couple.called = true;
                if (this.herald != null) {
                    this.herald.act(List.of("redet_a", "redet_b", "redet_c").get(i % 3));
                    level.playSound(null, this.herald.blockPosition(), ModSounds.humanYes(false), SoundSource.NEUTRAL, 1.1f, this.herald.getVoicePitch());
                }
                this.say(level, couple.call.copy().withStyle(ChatFormatting.GOLD));
            }
            if (couple.step == 1) {
                couple.depth -= PACE;
                if (couple.depth <= FRONT) {
                    couple.depth = FRONT;
                    couple.step = 2;
                    couple.t = 0;
                    this.release(couple, "");
                    couple.lord.who.act("verneigt");
                    couple.lady.who.act("knickst");
                }
                this.walk(level, couple);
            } else if (couple.step == 2 && ++couple.t > BOW) {
                couple.step = 3;
                this.settle(level, couple.lord.who);
                this.settle(level, couple.lady.who);
            }
            all &= couple.step == 3;
        }
        if (all) {
            this.stage(Stage.MINGLE);
            this.say(level, Component.translatable("ball.kingdomsatwar.hint.talk").withStyle(ChatFormatting.GOLD));
        }
    }

    /** Beide stehen nebeneinander auf dem Gang, der Herr links von seiner Dame (beide schauen zum Thron). */
    private void walk(ServerLevel level, Couple couple) {
        Hall hall = this.room.hall();
        for (boolean lady : new boolean[] {false, true}) {
            RevellerEntity who = couple.of(lady).who;
            // (vom Thron aus gesehen steht seine Rechte links)
            Vec3 at = this.way(level, couple.depth, lady ? -HAND : HAND);
            double y = Math.abs(at.y - who.getY()) < 0.05 ? at.y : Mth.lerp(0.3, who.getY(), at.y);
            who.lead(new Vec3(at.x, y, at.z), hall.toThrone());
        }
    }

    /** Eine Stelle auf dem Weg herein. (In der Tür ist für die Suche nach dem Boden kein Platz; sie fände das Dach, und dorthin schwebten sie.) */
    private Vec3 way(ServerLevel level, double depth, double side) {
        Hall hall = this.room.hall();
        Vec3 at = hall.floor(level, depth, side);
        return Math.abs(at.y - hall.floor()) > STEPS ? new Vec3(at.x, hall.floor(), at.z) : at;
    }

    private void release(Couple couple, String loop) {
        for (boolean lady : new boolean[] {false, true}) {
            couple.of(lady).who.loop(loop, 0L);
        }
    }

    // ---------------------------------------------------------------- reden und trinken

    /** Sucht ihm einen freien Platz im Saal. */
    void settle(ServerLevel level, RevellerEntity who) {
        this.settle(level, who, this.room.places());
    }

    private void settle(ServerLevel level, RevellerEntity who, List<Vec3> places) {
        who.led(false);
        who.loop("", 0L);
        List<Vec3> free = new ArrayList<>(places);
        if (this.stage == Stage.ENTRY) {
            // (auf dem Gang kommen noch die anderen herein)
            List<Vec3> clear = free.stream().filter(at -> Math.abs(this.room.hall().side(at)) > 1.8).toList();
            if (clear.size() > 4) {
                free = new ArrayList<>(clear);
            }
        }
        this.spots.remove(who);
        // (auch nicht dort, wo die Spielleute stehen)
        free.removeIf(at -> this.spots.values().stream().anyMatch(taken -> taken.distanceToSqr(at) < 0.9) || this.minstrels.stream().anyMatch(other -> other != who && other.distanceToSqr(at) < 1.2)
                || this.herald != null && this.herald != who && this.herald.distanceToSqr(at) < 1.2);
        if (this.ring != null) {
            List<Vec3> clear = free.stream().filter(at -> !this.inside(at)).sorted(Comparator.comparingDouble(at -> at.distanceTo(this.ring))).toList();
            if (!clear.isEmpty()) {
                // (ganz vorn sieht man am besten)
                free = new ArrayList<>(clear.subList(0, Math.min(6, clear.size())));
            }
        }
        Vec3 to = free.isEmpty() ? this.room.hall().floor(level, FRONT, 0.0) : free.get(level.getRandom().nextInt(free.size()));
        this.spots.put(who, to);
        who.tool("");
        who.send(to, 0.46);
    }

    private boolean inside(Vec3 at) {
        return this.ring != null && at.distanceTo(this.ring) < this.wide;
    }

    /** Alle machen Platz und schauen zu; in diesem Kreis steht nur noch, wer dazugehört ({@code null}: Es geht weiter wie zuvor). */
    void makeRoom(ServerLevel level, @Nullable Vec3 center, double wide) {
        this.ring = center;
        this.wide = wide;
        for (Guest guest : this.guests) {
            if (!guest.gone && this.inside(guest.who.position()) && (this.trouble == null || !this.trouble.busy(guest.who))) {
                this.settle(level, guest.who);
            }
        }
        for (RevellerEntity who : this.cupbearers) {
            if (!who.isRemoved() && this.inside(who.position()) && (this.trouble == null || !this.trouble.busy(who))) {
                Vec3 away = who.position().subtract(center).multiply(1.0, 0.0, 1.0);
                who.send(center.add((away.lengthSqr() < 0.01 ? this.room.floor().beside() : away.normalize()).scale(wide + 0.3)), 0.44);
            }
        }
    }

    private void mingle(ServerLevel level, @Nullable ServerPlayer host) {
        RandomSource random = level.getRandom();
        for (Guest guest : this.guests) {
            RevellerEntity who = guest.who;
            if (guest.gone || this.trouble != null && this.trouble.busy(who)) {
                continue;
            }
            if (who.there(1.2)) {
                if (who.tool().isEmpty() && random.nextInt(60) == 0) {
                    who.tool("k_cup");
                    who.loop("haelt_kelch", level.getGameTime());
                }
                if (random.nextInt(240) == 0 && this.ring == null) {
                    boolean toast = !who.tool().isEmpty() && random.nextInt(3) > 0;
                    who.act(toast ? "stoesst_an" : List.of("redet_a", "redet_b", "lacht", "nickt").get(random.nextInt(who.tool().isEmpty() ? 4 : 1)));
                    if (toast) {
                        level.playSound(null, who.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.45f, 1.9f);
                    } else {
                        // (leise Stimmen, mal hier, mal da)
                        level.playSound(null, who.blockPosition(), ModSounds.humanYes(guest.lady), SoundSource.NEUTRAL, 0.32f, who.getVoicePitch());
                    }
                }
                if (random.nextInt(520) == 0 && this.ring == null) {
                    this.settle(level, who);
                } else if (who.tickCount % 10 == 0) {
                    who.face(this.ring != null ? this.ring.add(0.0, 1.5, 0.0) : this.company(who));
                }
            }
        }
        this.serve(level);
        if (this.trouble != null) {
            if (!this.trouble.tick(level, host)) {
                this.trouble = null;
                this.makeRoom(level, null, 0.0);
                this.t = Math.min(this.t, PAUSE - 500);
            }
            return;                                                                            // (so lange tanzt niemand)
        }
        if (!this.troubled && this.dances > 0 && this.t >= 160 && this.t < PAUSE - 300 && host != null) {
            this.troubled = true;
            this.trouble = BallTrouble.start(level, this, host, null);
            return;
        }
        int until = this.dances == 0 ? WARM_UP : PAUSE;
        if (this.wanted || this.t >= until) {
            if (this.wanted || this.dances == 0 || !this.asked.isEmpty()) {
                this.summon(level);
            } else {
                this.stage(Stage.FAREWELL);
            }
        }
    }

    /** Wem er sich zuwendet: dem nächsten Gast, sonst der Mitte des Saals. */
    private Vec3 company(RevellerEntity who) {
        RevellerEntity near = this.cast.stream().filter(other -> other != who && !other.isRemoved() && other.distanceToSqr(who) < 6.5).min(Comparator.comparingDouble(who::distanceToSqr)).orElse(null);
        return near == null ? this.room.floor().center().add(0.0, 1.5, 0.0) : near.getEyePosition();
    }

    /** Die Mundschenke gehen von Gast zu Gast und bieten an. */
    private void serve(ServerLevel level) {
        for (RevellerEntity who : this.cupbearers) {
            if (who.isRemoved() || this.trouble != null && this.trouble.busy(who)) {
                continue;
            }
            if (who.there(1.3)) {
                if (who.tickCount % 90 == 0) {
                    who.act("bietet_an");
                    level.playSound(null, who.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.35f, 1.7f);
                } else if (who.tickCount % 90 == 60) {
                    Guest guest = this.guests.get(level.getRandom().nextInt(this.guests.size()));
                    if (!guest.gone) {
                        Vec3 at = guest.who.position();
                        Vec3 way = who.position().subtract(at).multiply(1.0, 0.0, 1.0);
                        Vec3 to = at.add(way.normalize().scale(1.25));
                        if (!this.inside(to)) {
                            who.send(to, 0.44);
                        }
                    }
                }
            }
            if (who.tickCount % 10 == 0 && who.there(1.3)) {
                who.face(this.company(who));
            }
        }
    }

    /** Der Gastgeber (oder die Uhr) will Musik. */
    void music() {
        this.wanted = true;
    }

    void bye() {
        if (this.stage == Stage.MINGLE && this.trouble == null) {
            this.stage(Stage.FAREWELL);
        }
    }

    // ---------------------------------------------------------------- aufstellen und tanzen

    private void summon(ServerLevel level) {
        this.stage(Stage.CALL);
        this.wanted = false;
        this.ring = null;
        this.say(level, Component.translatable("ball.kingdomsatwar.hint.dance").withStyle(ChatFormatting.GOLD));
        int pair = 0;
        for (Couple couple : this.couples) {
            if (couple.lord.gone || couple.lady.gone) {
                continue;
            }
            for (boolean lady : new boolean[] {false, true}) {
                RevellerEntity who = couple.of(lady).who;
                who.led(false);
                who.tool("");
                who.loop("", 0L);
                who.floor(this.room.floor(), pair, lady);
                who.send(who.step(this.room.floor(), 0.0).at(), 0.5);
            }
            pair++;
        }
        this.spots.clear();
        for (RevellerEntity who : this.cupbearers) {
            this.settle(level, who, this.room.aside());
            who.tool("k_tray");
            who.loop("serviert", level.getGameTime());
        }
    }

    private List<Guest> dancers() {
        return this.guests.stream().filter(guest -> !guest.gone && guest.who.floor() != null && !this.couples.get(guest.couple).lord.gone && !this.couples.get(guest.couple).lady.gone).toList();
    }

    private void call(ServerLevel level) {
        boolean ready = true;
        for (Guest guest : this.dancers()) {
            if (guest.who.there(0.8)) {
                float yaw = guest.who.step(this.room.floor(), 0.0).yaw();
                guest.who.face(guest.who.getEyePosition().add(Vec3.directionFromRotation(0.0f, yaw)));
            } else {
                ready = false;
            }
        }
        if (ready && this.t > 50 || this.t > PATIENCE) {
            this.strike(level);
        }
    }

    /** Die Spielleute spielen auf. */
    void strike(ServerLevel level) {
        this.stage(Stage.DANCE);
        this.dances++;
        this.since = level.getGameTime();
        this.lastBeat = -1.0;
        CrownTunePayload.play(level, this.room.floor().center(), CrownTunePayload.BALL, HEARD);
        for (Guest guest : this.dancers()) {
            guest.who.led(true);
            guest.who.loop(RevellerEntity.BALL, this.since);
        }
        for (int i = 0; i < this.minstrels.size(); i++) {
            this.minstrels.get(i).loop(List.of("spielt_fidel", "spielt_floete", "spielt_trommel").get(i), this.since);
        }
        this.asked.forEach((id, guest) -> {
            if (level.getPlayerByUUID(id) instanceof ServerPlayer player && player.position().distanceTo(this.room.floor().center()) < 20.0) {
                this.enter(level, player, guest);
            }
        });
        this.asked.clear();
    }

    double beat(ServerLevel level) {
        return BallDance.beat(level.getGameTime() - this.since);
    }

    private void dance(ServerLevel level) {
        double beat = this.beat(level);
        if (beat >= BallDance.BEATS) {
            this.finish(level, true);
            return;
        }
        BallFloor floor = this.room.floor();
        for (Guest guest : this.dancers()) {
            if (!guest.who.loop().equals(RevellerEntity.BALL)) {
                if (guest.who.there(1.2)) {
                    guest.who.face(floor.center().add(0.0, 1.5, 0.0));                         // (an seiner Stelle tanzt gerade ein Spieler)
                    if (guest.who.loop().isEmpty()) {
                        guest.who.loop("klatscht", this.since);
                    }
                }
                continue;
            }
            BallDance.Step step = guest.who.step(floor, level.getGameTime() - this.since);
            // (wer noch nicht ganz auf seinem Platz war, holt das in den ersten Takten auf)
            Vec3 way = step.at().subtract(guest.who.position());
            guest.who.lead(way.lengthSqr() > 0.09 ? guest.who.position().add(way.scale(0.3 / way.length())) : step.at(), step.yaw());
            for (double bow : BallDance.BOWS) {
                if (this.lastBeat < bow && beat >= bow) {
                    guest.who.act(guest.lady ? "knickst" : "verneigt");
                }
            }
        }
        for (Map.Entry<UUID, Integer> entry : List.copyOf(this.dancing.entrySet())) {
            boolean still = level.getPlayerByUUID(entry.getKey()) instanceof ServerPlayer player && player.isAlive() && !player.isShiftKeyDown()
                    && player.position().distanceTo(BallDance.step(floor, entry.getValue() >> 1, (entry.getValue() & 1) != 0, beat).at()) < 7.0;
            if (!still) {
                this.quit(level, entry.getKey(), true);
            }
        }
        if (this.lastBeat < BallDance.PAVANE && beat >= BallDance.PAVANE) {
            // der Springtanz beginnt: Von der Decke rieseln Blüten
            level.playSound(null, floor.center().x, floor.center().y + 1.0, floor.center().z, ModSounds.VENTOR_CROWD.get(), SoundSource.NEUTRAL, 0.7f, 1.1f);
        }
        RandomSource random = level.getRandom();
        if (beat > BallDance.PAVANE && beat < BallDance.END && level.getGameTime() % 3 == 0) {
            Vec3 at = floor.center().add(floor.along().scale((random.nextDouble() - 0.5) * (floor.straight() + 2.0 * floor.radius() + 2.0)))
                    .add(floor.beside().scale((random.nextDouble() - 0.5) * 2.0 * (floor.radius() + 1.0)));
            level.sendParticles(ParticleTypes.CHERRY_LEAVES, at.x, at.y + 3.4, at.z, 1, 0.3, 0.1, 0.3, 0.0);
        }
        if (level.getGameTime() % 12 == 5 && !this.minstrels.isEmpty()) {
            RevellerEntity who = this.minstrels.get(random.nextInt(this.minstrels.size()));
            level.sendParticles(ParticleTypes.NOTE, who.getX(), who.getY() + 2.1, who.getZ(), 0, random.nextInt(25) / 24.0, 0.0, 0.0, 1.0);
        }
        this.lastBeat = beat;
    }

    /** Der Tanz ist aus ({@code whole}: bis zum letzten Ton). */
    private void finish(ServerLevel level, boolean whole) {
        for (UUID id : List.copyOf(this.dancing.keySet())) {
            Guest with = this.partner(this.dancing.get(id));
            double long_ = this.beat(level) - this.joined.getOrDefault(id, 0.0);
            this.quit(level, id, false);
            if (whole && long_ >= ENOUGH && level.getPlayerByUUID(id) instanceof ServerPlayer player) {
                this.danced(level, player, with);
            }
        }
        for (Guest guest : this.guests) {
            if (!guest.gone) {
                this.settle(level, guest.who);
                guest.who.act(level.getRandom().nextBoolean() ? "lacht" : "nickt");
            }
        }
        for (RevellerEntity who : this.minstrels) {
            who.loop("", 0L);
            who.act("verneigt");
        }
        if (whole) {
            Vec3 at = this.room.floor().center();
            level.playSound(null, at.x, at.y + 1.0, at.z, ModSounds.MYSTIK_APPLAUSE.get(), SoundSource.NEUTRAL, 1.0f, 1.0f);
        }
        this.stage(Stage.MINGLE);
    }

    /** Er hat bis zum Schluss getanzt. */
    private void danced(ServerLevel level, ServerPlayer player, @Nullable Guest with) {
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, 3600, 0));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 3600, 1));
        Achievements.grant(player, "kingdoms/ball_dance");
        if (with != null) {
            player.sendOverlayMessage(Component.translatable("ball.kingdomsatwar.danced", with.who.getDisplayName()).withStyle(ChatFormatting.GOLD));
            if (with.realm != null && !with.danced) {
                with.danced = true;
                this.pleased(level, player, with.realm, 10);
            }
        }
    }

    /** Ein Reich ist jetzt besser (oder schlechter) auf ihn zu sprechen. */
    void pleased(ServerLevel level, ServerPlayer player, Realm realm, int by) {
        Goodwill.Mood mood = Goodwill.mood(level, realm, player.getUUID());
        Goodwill.add(level, realm, player.getUUID(), by);
        Goodwill.Mood now = Goodwill.mood(level, realm, player.getUUID());
        if (now != mood) {
            player.sendSystemMessage(Component.translatable(by > 0 ? "goodwill.kingdomsatwar.up" : "goodwill.kingdomsatwar.down", realm.shortName(), now.displayName()).withStyle(ChatFormatting.YELLOW));
        }
    }

    // ---------------------------------------------------------------- mit einem Spieler tanzen

    private @Nullable Guest at(int slot) {
        return this.dancers().stream().filter(guest -> guest.who.slot() == slot).findFirst().orElse(null);
    }

    private @Nullable Guest partner(int slot) {
        return this.at(slot ^ 1);
    }

    boolean dances(UUID player) {
        return this.dancing.containsKey(player);
    }

    /** Er bittet diesen Gast zum Tanz: gleich, wenn der Tanz eben erst begonnen hat, sonst zum nächsten. */
    boolean ask(ServerLevel level, ServerPlayer player, Guest guest) {
        if (this.taken(guest)) {
            return false;
        }
        if (this.stage == Stage.DANCE && this.beat(level) < LATE) {
            return this.enter(level, player, guest);
        }
        this.asked.values().remove(guest);
        this.asked.put(player.getUUID(), guest);
        if (this.stage == Stage.MINGLE && this.trouble == null) {
            this.t = Math.max(this.t, (this.dances == 0 ? WARM_UP : PAUSE) - 80);               // (für ihn spielen sie bald auf)
        }
        return true;
    }

    /** Tanzt schon ein Spieler mit ihm, oder hat er es einem versprochen? */
    boolean taken(Guest guest) {
        return this.asked.containsValue(guest) || this.dancing.values().stream().anyMatch(slot -> this.partner(slot) == guest || this.at(slot) == guest);
    }

    /** Er tritt an die Stelle dessen, mit dem der Gast gekommen ist. */
    private boolean enter(ServerLevel level, ServerPlayer player, Guest guest) {
        if (guest.who.floor() == null || this.dancing.containsKey(player.getUUID())) {
            return false;
        }
        int slot = guest.who.slot() ^ 1;
        Guest other = this.at(slot);
        if (other == null || this.dancing.containsValue(slot) || this.dancing.containsValue(slot ^ 1)) {
            return false;
        }
        player.stopRiding();
        this.dancing.put(player.getUUID(), slot);
        this.joined.put(player.getUUID(), Math.max(0.0, this.beat(level)));
        BallFloor floor = this.room.floor();
        player.setData(Fairground.REVEL, new Revel(Revel.Kind.BALL, this.since, floor.center(), 0.0f, slot, floor.code()));
        player.sendOverlayMessage(Component.translatable("ball.kingdomsatwar.dance.join").withStyle(ChatFormatting.GOLD));
        // der andere macht Platz, schaut zu und klatscht
        List<Vec3> free = this.room.aside();
        other.who.led(false);
        other.who.loop("", 0L);
        other.who.send(free.isEmpty() ? other.who.position() : Collections.min(free, Comparator.comparingDouble(at -> at.distanceToSqr(other.who.position()))), 0.5);
        return true;
    }

    /** Er hört auf; der Begleiter des Gasts kommt zurück. */
    private void quit(ServerLevel level, UUID id, boolean back) {
        Integer slot = this.dancing.remove(id);
        this.joined.remove(id);
        if (level.getPlayerByUUID(id) instanceof ServerPlayer player) {
            player.setData(Fairground.REVEL, Revel.NONE);
        }
        Guest other = slot == null ? null : this.at(slot);
        if (other != null && back) {
            other.who.led(true);
            other.who.loop(RevellerEntity.BALL, this.since);
        }
    }

    // ---------------------------------------------------------------- der Abschied

    private void farewell(ServerLevel level, @Nullable ServerPlayer host) {
        if (host == null) {
            return;                                                                            // (er kommt gleich wieder, oder sie gehen: {@link #tick})
        }
        if (this.t == 1) {
            this.say(level, Component.translatable("ball.kingdomsatwar.farewell").withStyle(ChatFormatting.GOLD));
            for (Guest guest : this.guests) {
                if (!guest.gone) {
                    guest.who.tool("");
                    guest.who.loop("", 0L);
                    guest.who.send(null, 0.5);
                }
            }
        }
        for (Guest guest : this.guests) {
            if (!guest.gone && this.t < 90) {
                guest.who.face(host.getEyePosition());
            }
        }
        if (this.t == 40) {
            for (Guest guest : this.guests) {
                if (!guest.gone) {
                    guest.who.act(guest.lady ? "knickst" : "verneigt");
                }
            }
        }
        if (this.t == 96) {
            this.presents(level, host);
            Balls.over(host);
            this.leave(level);
        }
    }

    /** Wer ihn mag, lässt etwas da; und zum Schluss steht im Chat, wie die Reiche jetzt zu ihm stehen. */
    private void presents(ServerLevel level, ServerPlayer host) {
        if (this.before.isEmpty()) {
            host.sendSystemMessage(Component.translatable("ball.kingdomsatwar.over.home").withStyle(ChatFormatting.GOLD));
            return;
        }
        host.sendSystemMessage(Component.translatable("ball.kingdomsatwar.over").withStyle(ChatFormatting.GOLD));
        int bronze = 0;
        Set<Realm> left = new HashSet<>();
        for (Guest guest : this.guests) {
            if (guest.gone && guest.realm != null) {
                left.add(guest.realm);
            }
        }
        for (Realm realm : this.before.keySet()) {
            if (!left.contains(realm)) {
                Goodwill.add(level, realm, this.host, 5);                                      // (schon die Einladung hat ihn gefreut)
            }
            int now = Goodwill.of(level, realm, this.host);
            int change = now - this.before.get(realm);
            MutableComponent line = Component.literal(" • ").withStyle(ChatFormatting.GRAY).append(Component.translatable("ball.kingdomsatwar.over.realm", realm.shortName(),
                    Goodwill.mood(now).displayName(), Component.literal((change >= 0 ? "+" : "") + change).withStyle(change >= 0 ? ChatFormatting.GREEN : ChatFormatting.RED)));
            if (!left.contains(realm) && now >= Goodwill.Mood.FRIENDLY.from) {
                int coins = now >= Goodwill.Mood.WARM.from ? 45 : 27;
                bronze += coins;
                line.append(" ").append(Component.translatable("ball.kingdomsatwar.over.gift", Coins.format(coins)));
            }
            host.sendSystemMessage(line);
        }
        if (bronze > 0) {
            Coins.give(host, bronze);
            level.playSound(null, host.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.3f);
        }
    }

    /** Alle gehen zur Tür hinaus. */
    void leave(ServerLevel level) {
        if (this.stage == Stage.DANCE) {
            this.finish(level, false);
            CrownTunePayload.stop(level, this.room.floor().center());
        }
        this.trouble = null;
        this.ring = null;
        this.room.hall().doors(level, true);
        this.stage(Stage.LEAVES);
        RandomSource random = level.getRandom();
        for (RevellerEntity who : this.cast) {
            if (!who.isRemoved()) {
                who.led(false);
                who.loop("", 0L);
                who.tool("");
                who.send(this.room.hall().outside(level, 4.0 + random.nextDouble() * 5.0), 0.5);
            }
        }
    }

    private boolean leaves() {
        if (this.t > 420) {
            this.vanish();
            return false;
        }
        if (this.t % 20 == 0) {
            this.cast.removeIf(who -> {
                if (!who.isRemoved() && this.t > 60 && who.there(1.9)) {
                    puff(who);
                }
                return who.isRemoved();
            });
        }
        return !this.cast.isEmpty();
    }

    void vanish() {
        this.cast.forEach(who -> {
            if (!who.isRemoved()) {
                puff(who);
            }
        });
        this.cast.clear();
    }

    private static void puff(RevellerEntity who) {
        if (who.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, who.getX(), who.getY() + 0.8, who.getZ(), 7, 0.25, 0.5, 0.25, 0.01);
        }
        who.discard();
    }

    /** Ein Paar geht im Zorn (oder wird hinausgeworfen). */
    void storm(ServerLevel level, Guest guest) {
        Couple couple = this.couples.get(guest.couple);
        for (boolean lady : new boolean[] {false, true}) {
            Guest one = couple.of(lady);
            one.gone = true;
            one.who.led(false);
            one.who.loop("", 0L);
            one.who.tool("");
            one.who.send(this.room.hall().outside(level, 6.0), 0.62);
            this.spots.remove(one.who);
        }
    }

    @Nullable Guest guest(RevellerEntity who) {
        return this.guests.stream().filter(guest -> guest.who == who).findFirst().orElse(null);
    }

    /** Jemand Neues kommt zur Tür herein (der falsche Mundschenk). */
    @Nullable RevellerEntity enter(ServerLevel level, String trade, boolean female) {
        return this.person(level, trade, female, TownNames.citizen(level.getRandom(), female), this.room.hall().outside(level, 2.0), this.room.hall().toThrone());
    }

    void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

    // ---------------------------------------------------------------- für Prüfungen und Vorführungen

    /** Springt gleich ans Ende des Einzugs: Alle stehen auf ihren Plätzen. */
    void arrived(ServerLevel level) {
        for (Couple couple : this.couples) {
            couple.step = 3;
            for (boolean lady : new boolean[] {false, true}) {
                RevellerEntity who = couple.of(lady).who;
                this.settle(level, who);
                Vec3 at = this.spots.get(who);
                who.snapTo(at.x, at.y, at.z, who.getYRot(), 0.0f);
            }
        }
        this.stage(Stage.MINGLE);
    }

    /** Es wird sofort getanzt, ab diesem Achtel. */
    void force(ServerLevel level, double beat) {
        if (this.stage == Stage.ENTRY) {
            this.arrived(level);
        }
        this.summon(level);
        for (Guest guest : this.dancers()) {
            BallDance.Step step = guest.who.step(this.room.floor(), 0.0);
            guest.who.snapTo(step.at().x, step.at().y, step.at().z, step.yaw(), 0.0f);
        }
        this.strike(level);
        this.skip(level, beat);
    }

    /** Der laufende Tanz springt zu diesem Achtel. */
    void skip(ServerLevel level, double beat) {
        this.since = level.getGameTime() - Math.round(beat * BallDance.EIGHTH);
        this.lastBeat = beat;
        for (Guest guest : this.dancers()) {
            if (guest.who.loop().equals(RevellerEntity.BALL)) {
                guest.who.loop(RevellerEntity.BALL, this.since);
            }
        }
        for (RevellerEntity who : this.minstrels) {
            who.loop(who.loop(), this.since);
        }
        for (Map.Entry<UUID, Integer> entry : this.dancing.entrySet()) {
            this.joined.put(entry.getKey(), 0.0);
            if (level.getPlayerByUUID(entry.getKey()) instanceof ServerPlayer player) {
                player.setData(Fairground.REVEL, new Revel(Revel.Kind.BALL, this.since, this.room.floor().center(), 0.0f, entry.getValue(), this.room.floor().code()));
            }
        }
    }
}
