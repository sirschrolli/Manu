package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.festival.FestivalEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Ein Jahrmarkt (seit 2.0): sechs Buden mit besonderen Händlern, das Zelt der Wahrsagerin, ein Puppentheater mit Kindern davor, vier Gaukler und Leute, die von Bude zu Bude schlendern. Was
 * davon Platz findet, entscheidet das Dorf selbst ({@link Ground}). Was die Händler dabeihaben, würfelt der Tag aus ({@link Stalls}): Beim nächsten Jahrmarkt ist es etwas anderes.
 */
public final class Market extends Gathering {
    private static final int STROLLERS = 6;
    private static final int CHILDREN = 4;
    /** So lange ist Pause zwischen zwei Vorstellungen im Puppentheater. */
    private static final int PAUSE = 420;
    /** So weit reicht das Rad, das der Akrobat schlägt. */
    private static final double WHEEL = 5.0;

    /** Eine Bude (oder das Zelt, oder das Theater) auf ihrem Platz, und wer dort steht. */
    record Booth(FairPropEntity prop, Ground.Plot plot, @Nullable KeeperEntity keeper) {
        int spots() {
            return this.prop.kind() == FairProp.STAGE ? 5 : this.prop.kind() == FairProp.FORTUNE ? 2 : 3;
        }

        /** Wo man davor steht. */
        Vec3 spot(int i) {
            return switch (this.prop.kind()) {
                case STAGE -> Game.at(this.plot, (i - 2) * 0.95, 2.6 + (i % 2) * 0.35);
                case FORTUNE -> Game.at(this.plot, i * 1.2 - 0.2, 1.0 + i * 0.7);
                default -> Game.at(this.plot, (i - 1) * 0.95, 0.65 + (i % 2) * 0.15);
            };
        }

        Vec3 look() {
            return this.prop.position().add(0.0, 1.5, 0.0);
        }
    }

    /** Ein Platz vor einer Bude, den gerade jemand hat. */
    record Place(Booth booth, int number, Vec3 at, Vec3 look) {}

    private static final class Stroll {
        final RevellerEntity who;
        @Nullable Place place;
        boolean there;
        long until;

        Stroll(RevellerEntity who) {
            this.who = who;
        }
    }

    final List<Booth> booths = new ArrayList<>();
    final List<RevellerEntity> artists = new ArrayList<>();
    final List<RevellerEntity> children = new ArrayList<>();
    private final List<Stroll> strolls = new ArrayList<>();
    private final Map<UUID, Place> places = new HashMap<>();
    /** Wann wer zuletzt angesprochen wurde (damit ein Händler nicht ununterbrochen ruft). */
    private final Map<UUID, Long> called = new HashMap<>();
    /** Wie lange jeder Spieler bei dieser Vorstellung schon zuschaut. */
    private final Map<UUID, Integer> watched = new HashMap<>();
    private long wheel = -1000L;
    private int wheels;
    private @Nullable Vec3 wheelFrom;
    private @Nullable Vec3 roam;
    private long rest;
    private long flame = -1000L;
    /** Ein Stück der Drehleier (Ticks), und wie lange die Spielleute danach verschnaufen. */
    private static final int TUNE = 1510;
    private static final int BREATH = 170;
    private static final String[] PARTS = {"spielt_fidel", "spielt_floete"};
    private static final String[] TOOLS = {"wt_fiddle", "wt_flute"};
    private final List<RevellerEntity> minstrels = new ArrayList<>();
    private long tune = -10000L;

    Market(FestivalEntity square) {
        super(square);
    }

    // =====================================================================================
    // Aufbauen
    // =====================================================================================

    @Override
    void lay(ServerLevel level, List<AABB> taken) {
        BlockPos center = BlockPos.containing(this.square.position()).below();
        long seed = Markets.day(level) * 7919L + center.asLong();
        for (FairProp kind : FairProp.STALLS) {
            Ground.Plot plot = Ground.find(level, center, kind.width, kind.depth, 4, 4.0, 34.0, taken, true);
            if (plot == null) {
                continue;
            }
            taken.add(plot.box(kind.width + 0.6, kind.depth + 0.6));
            FairPropEntity prop = prop(level, kind, plot.turn(), Game.at(plot, 0.0, kind == FairProp.STAGE ? -2.3 : -1.2));
            KeeperEntity keeper = this.keeper(level, kind, plot, prop, seed);
            this.booths.add(new Booth(prop, plot, keeper));
            if (kind == FairProp.STAGE) {
                this.audience(level, plot);
            }
        }
        this.artists(level, center, taken);
        for (int i = 0; i < STROLLERS && !this.booths.isEmpty(); i++) {
            double a = level.getRandom().nextDouble() * Math.PI * 2.0;
            double far = 3.0 + level.getRandom().nextDouble() * 9.0;
            Vec3 at = Court.ground(level, this.square.position().add(Math.cos(a) * far, 0.0, Math.sin(a) * far), 2);
            RevellerEntity who = at == null ? null : guest(level, i % 3 == 0 ? "peasant" : "reveller", i % 2 == 0, at, level.getRandom().nextFloat() * 360.0f);
            if (who != null) {
                this.strolls.add(new Stroll(who));
            }
        }
        KingdomsAtWar.LOGGER.info("[Jahrmarkt] {}: {}, {} Gaukler, {} Besucher", this.square.villageName(), this.booths.stream().map(booth -> booth.prop.kind().id()).toList(), this.artists.size(),
                this.strolls.size());
    }

    private @Nullable KeeperEntity keeper(ServerLevel level, FairProp kind, Ground.Plot plot, FairPropEntity prop, long seed) {
        KeeperEntity who = Fairground.KEEPER.get().create(level, EntitySpawnReason.EVENT);
        if (who == null) {
            return null;
        }
        Vec3 ahead = Revel.ahead(plot.turn());
        boolean female = kind == FairProp.FORTUNE || kind != FairProp.STAGE && (seed >> 3 & 1) == (kind.ordinal() & 1);
        // im Zelt hinter dem Tisch, sonst hinter der Theke; der Puppenspieler steht neben seinem Theater (wer spielt, darf man nicht sehen)
        Vec3 at = switch (kind) {
            case FORTUNE -> prop.position().subtract(ahead.scale(0.80));
            case STAGE -> Game.at(plot, 1.75, -1.7);
            default -> prop.position().subtract(ahead.scale(0.06));
        };
        settle(level, who, Stalls.trade(kind), female, at, Game.yaw(ahead));
        who.led(true);
        who.lead(at, Game.yaw(ahead));
        who.keeps(kind, Stalls.goods(level, kind, seed));
        return who;
    }

    /** Vor dem Puppentheater stehen Kinder. */
    private void audience(ServerLevel level, Ground.Plot plot) {
        for (int i = 0; i < CHILDREN; i++) {
            Vec3 at = Game.at(plot, (i - 1.5) * 0.72, 0.25 + (i % 2) * 0.5);
            float yaw = Game.yaw(Revel.ahead(plot.turn()).reverse());
            RevellerEntity who = guest(level, "child", i % 2 == 0, at, yaw);
            if (who != null) {
                who.led(true);
                who.lead(at, yaw);
                this.children.add(who);
            }
        }
    }

    private void artists(ServerLevel level, BlockPos center, List<AABB> taken) {
        // zwei Spielleute: der mit der Fidel dreht auch die Leier
        Ground.Plot stand = Ground.find(level, center, 4, 3, 3, 2.0, 18.0, taken, false);
        if (stand != null) {
            taken.add(stand.box(4.4, 3.4));
            for (int i = 0; i < PARTS.length; i++) {
                float yaw = stand.turn() * 90.0f;
                Vec3 at = Game.at(stand, i * 1.3 - 0.65, 0.0);
                RevellerEntity who = guest(level, "minstrel", i == 1, at, yaw);
                if (who != null) {
                    who.led(true);
                    who.lead(at, yaw);
                    who.lively();
                    who.tool(TOOLS[i]);
                    this.minstrels.add(who);
                    this.artists.add(who);
                }
            }
        }
        String[] trades = {"juggler", "acrobat", "fire_eater"};
        for (String trade : trades) {
            boolean wheels = trade.equals("acrobat");
            Ground.Plot plot = Ground.find(level, center, wheels ? 7 : 3, 3, 3, 3.0, 28.0, taken, wheels);
            if (plot == null) {
                continue;
            }
            taken.add(plot.box(wheels ? 7.6 : 4.0, 4.0));
            Vec3 at = wheels ? Game.at(plot, -WHEEL / 2.0, 0.0) : plot.at();
            RevellerEntity who = guest(level, trade, level.getRandom().nextBoolean(), at, plot.turn() * 90.0f);
            if (who != null) {
                who.led(true);
                who.lead(at, plot.turn() * 90.0f);
                if (wheels) {
                    this.wheelFrom = at;
                } else {
                    who.loop(trade.equals("juggler") ? "jongliert" : "haelt_fackel", level.getGameTime());
                    who.tool(trade.equals("juggler") ? "" : "wt_torch");
                }
                this.artists.add(who);
            }
        }
        // der Stelzenläufer braucht keinen Platz: Er stakst über den ganzen Markt
        Vec3 at = this.point(level, 3.0, 8.0);
        RevellerEntity who = at == null ? null : guest(level, "stilt_walker", level.getRandom().nextBoolean(), at, 0.0f);
        if (who != null) {
            this.artists.add(who);
        }
    }

    private @Nullable Vec3 point(ServerLevel level, double from, double to) {
        for (int tries = 0; tries < 12; tries++) {
            double a = level.getRandom().nextDouble() * Math.PI * 2.0;
            double far = from + level.getRandom().nextDouble() * (to - from);
            Vec3 at = Court.ground(level, this.square.position().add(Math.cos(a) * far, 0.0, Math.sin(a) * far), 2);
            if (at != null && this.booths.stream().noneMatch(booth -> booth.prop.getBoundingBox().inflate(0.8).contains(at))) {
                return at;
            }
        }
        return null;
    }

    // =====================================================================================
    // Jeden Tick
    // =====================================================================================

    @Override
    void live(ServerLevel level) {
        long now = level.getGameTime();
        for (Booth booth : this.booths) {
            if (booth.prop.kind() == FairProp.STAGE) {
                this.play(level, booth, now);
            }
            if (booth.keeper != null && (now + booth.keeper.getId()) % 4 == 0) {
                this.serve(level, booth, booth.keeper, now);
            }
        }
        for (RevellerEntity who : this.artists) {
            switch (who.trade()) {
                case "fire_eater" -> {
                    long t = now - this.flame;
                    fire(level, who, t >= 0 && t < 60 ? t : (now + who.getId() * 31L) % 190L, t >= 0 && t < 60);
                }
                case "acrobat" -> this.wheel(level, who, now);
                case "stilt_walker" -> this.stalk(level, who, now);
                default -> {}
            }
        }
        this.music(level, now);
        if (now % 5 == 0) {
            for (Stroll stroll : this.strolls) {
                this.stroll(level, stroll, now);
            }
        }
        if (now % 40 == 11) {
            this.places.keySet().removeIf(id -> !(level.getEntity(id) instanceof LivingEntity living) || !living.isAlive());
        }
    }

    /** Die Spielleute: Solange jemand zuhören kann, spielen sie Stück um Stück. */
    private void music(ServerLevel level, long now) {
        if (this.minstrels.isEmpty()) {
            return;
        }
        long t = now - this.tune;
        RevellerEntity first = this.minstrels.getFirst();
        if (t > TUNE + BREATH) {
            if (now % 20 == 4 && level.getNearestPlayer(first.getX(), first.getY(), first.getZ(), 40.0, false) != null) {
                this.tune = now;
                for (int i = 0; i < this.minstrels.size(); i++) {
                    this.minstrels.get(i).loop(PARTS[i], now);
                }
                level.playSound(null, first.getX(), first.getY() + 1.2, first.getZ(), Fairground.MARKET_MUSIC.get(), SoundSource.RECORDS, 1.9f, 1.0f);
            }
        } else if (t == TUNE) {
            this.minstrels.forEach(who -> {
                who.loop("", now);
                who.act("verneigt");
            });
        } else if (t < TUNE && t % 13 == 0) {
            RevellerEntity who = this.minstrels.get((int) (t / 13 % this.minstrels.size()));
            level.sendParticles(ParticleTypes.NOTE, who.getX(), who.getY() + 2.15, who.getZ(), 0, level.getRandom().nextDouble(), 0.0, 0.0, 1.0);
        }
    }

    /** Der Händler schaut dem ins Gesicht, der vor seiner Bude steht, und ruft ihm etwas zu. */
    private void serve(ServerLevel level, Booth booth, KeeperEntity keeper, long now) {
        Vec3 front = booth.spot(1);
        ServerPlayer guest = level.getNearestPlayer(front.x, front.y, front.z, 6.0, false) instanceof ServerPlayer player && !player.isSpectator() ? player : null;
        float body = keeper.getYRot();
        float head = body;
        float pitch = 0.0f;
        if (guest != null) {
            Vec3 to = guest.getEyePosition().subtract(keeper.getEyePosition());
            head = body + Mth.clamp(Mth.wrapDegrees(Game.yaw(to) - body), -62.0f, 62.0f);
            pitch = Mth.clamp((float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())), -35.0f, 35.0f);
        } else if ((now / 80 + keeper.getId()) % 3 == 0) {
            head = body + Mth.sin(now * 0.02f + keeper.getId()) * 34.0f;
        }
        keeper.setYHeadRot(Mth.approachDegrees(keeper.getYHeadRot(), head, 16.0f));
        keeper.setXRot(Mth.approach(keeper.getXRot(), pitch, 10.0f));
        if (guest != null && booth.prop.kind() != FairProp.STAGE) {
            Long last = this.called.get(guest.getUUID());
            boolean near = guest.position().distanceToSqr(front) < 4.2 * 4.2;
            if (near && keeper.calls(guest.getUUID(), now) && (last == null || now - last > 90L)) {
                this.called.put(guest.getUUID(), now);
                keeper.act(level.getRandom().nextBoolean() ? "winkt" : "redet_a");
                guest.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.call." + booth.prop.kind().id() + "." + (1 + level.getRandom().nextInt(2)), keeper.personName())
                        .withStyle(ChatFormatting.GOLD));
            }
        }
        if (level.getRandom().nextInt(70) == 0) {
            keeper.act(new String[] {"redet_a", "redet_b", "redet_c", "nickt", "schaut"}[level.getRandom().nextInt(5)]);
        }
    }

    // ------------------------------------------------------------------ das Puppentheater

    private void play(ServerLevel level, Booth booth, long now) {
        FairPropEntity stage = booth.prop;
        long t = stage.since() < 0 ? Long.MAX_VALUE : now - stage.since();
        Vec3 front = Game.at(booth.plot, 0.0, 1.0);
        if (t > PuppetPlay.LENGTH + PAUSE) {
            if (now % 20 == 0 && level.getNearestPlayer(front.x, front.y, front.z, 18.0, false) != null) {
                this.open(level, booth);
            }
            return;
        }
        int line = PuppetPlay.line(t);
        if (line > 0) {
            boolean shout = PuppetPlay.at(PuppetPlay.SHOUTS, t);
            Component text = Component.translatable("fair.kingdomsatwar.play." + line).withStyle(shout ? ChatFormatting.YELLOW : ChatFormatting.WHITE);
            for (ServerPlayer player : level.players()) {
                if (player.position().distanceToSqr(front) < 12.0 * 12.0) {
                    player.sendOverlayMessage(text);
                }
            }
        }
        Vec3 at = stage.position().add(0.0, 1.6, 0.0);
        if (PuppetPlay.at(PuppetPlay.SHOUTS, t)) {
            for (RevellerEntity child : this.children) {
                child.loop("jubelt", now);
                level.playSound(null, child, ModSounds.humanYes(child.isFeminine()), SoundSource.NEUTRAL, 0.9f, child.getVoicePitch());
            }
        } else if (PuppetPlay.at(PuppetPlay.SHOUTS, t - 40)) {
            this.children.forEach(child -> child.loop("", now));
        }
        if (PuppetPlay.at(PuppetPlay.BLOWS, t)) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 1.0f, 1.5f + level.getRandom().nextFloat() * 0.3f);
        }
        if (t == 297 || t == 317) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.NEUTRAL, 0.5f, t == 297 ? 1.7f : 1.9f);
        }
        if (t == PuppetPlay.FALL) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.WOOL_FALL, SoundSource.NEUTRAL, 1.0f, 0.6f);
            level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 5, 0.25, 0.05, 0.1, 0.01);
            this.children.forEach(child -> child.act("lacht"));
        }
        if (t > 578 && t < 690 && t % 23 == 3) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.NEUTRAL, 0.5f, new float[] {1.0f, 1.26f, 1.5f, 1.26f, 1.68f}[(int) (t / 23 % 5)]);
        }
        if (t == PuppetPlay.BOW) {
            this.children.forEach(child -> child.loop("jubelt", now));
            level.playSound(null, at.x, at.y, at.z, ModSounds.VENTOR_CROWD.get(), SoundSource.NEUTRAL, 0.7f, 1.2f);
            this.applause(level, front);
        }
        if (t == PuppetPlay.LENGTH) {
            this.children.forEach(child -> child.loop("", now));
        }
        if (t % 20 == 10 && t < PuppetPlay.LENGTH) {
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator() && player.position().distanceToSqr(front) < 9.0 * 9.0) {
                    this.watched.merge(player.getUUID(), 1, Integer::sum);
                }
            }
        }
    }

    /** Vorhang auf. */
    void open(ServerLevel level, Booth booth) {
        this.watched.clear();
        booth.prop.show(1, level.getGameTime());
        Vec3 at = booth.prop.position();
        level.playSound(null, at.x, at.y + 1.0, at.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 1.0f, 1.0f);
        if (booth.keeper != null) {
            booth.keeper.act("verneigt");
        }
    }

    private void applause(ServerLevel level, Vec3 front) {
        for (Stroll stroll : this.strolls) {
            if (stroll.there && stroll.place != null && stroll.place.booth.prop.kind() == FairProp.STAGE) {
                stroll.who.act("lacht");
            }
        }
        for (ServerPlayer player : level.players()) {
            // wer fast das ganze Stück gesehen hat (eine Zahl je Sekunde)
            if (this.watched.getOrDefault(player.getUUID(), 0) >= PuppetPlay.LENGTH / 20 * 3 / 4) {
                Achievements.grant(player, "adventure/puppet_play");
            }
        }
    }

    // ------------------------------------------------------------------ die Gaukler

    /** Der Akrobat schlägt ein Rad hinüber, verneigt sich und schlägt eins zurück. */
    private void wheel(ServerLevel level, RevellerEntity who, long now) {
        if (this.wheelFrom == null) {
            return;
        }
        long t = now - this.wheel;
        if (t > 190) {
            this.wheel = now;
            this.wheels++;
            who.spin(this.wheels % 2 == 1 ? 1 : -1);
            who.loop(RevellerEntity.WHEEL, now);
            return;
        }
        if (t <= RevellerEntity.WHEEL_TICKS) {
            Vec3 ahead = Vec3.directionFromRotation(0.0f, who.getYRot());
            Vec3 side = new Vec3(-ahead.z, 0.0, ahead.x);
            double u = t / (double) RevellerEntity.WHEEL_TICKS;
            double along = (this.wheels % 2 == 1 ? u : 1.0 - u) * WHEEL;
            who.lead(this.wheelFrom.add(side.scale(along)), who.getYRot());
            if (t == 4 || t == 15) {
                level.playSound(null, who, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 0.25f, 1.5f);
            }
        }
        if (t == RevellerEntity.WHEEL_TICKS + 2) {
            who.loop("", now);
            level.playSound(null, who, SoundEvents.WOOL_FALL, SoundSource.NEUTRAL, 0.8f, 1.1f);
        } else if (t == RevellerEntity.WHEEL_TICKS + 12) {
            who.act("verneigt");
        }
    }

    /** Auf Stelzen quer über den Markt. */
    private void stalk(ServerLevel level, RevellerEntity who, long now) {
        if (now % 5 != 0 || now < this.rest) {
            return;
        }
        if (this.roam == null) {
            this.roam = this.point(level, 3.0, 15.0);
            if (this.roam != null) {
                who.send(this.roam, 0.40);
                this.rest = 0L;
            }
            return;
        }
        if (who.there(1.3) || level.getRandom().nextInt(120) == 0) {
            who.send(null, 0.40);
            who.act(level.getRandom().nextBoolean() ? "winkt" : "lacht");
            this.roam = null;
            this.rest = now + 50 + level.getRandom().nextInt(60);
        }
    }

    // ------------------------------------------------------------------ die Besucher

    /** Ein freier Platz vor einer Bude ({@code null}: alle voll). Wer ihn bekommt, behält ihn, bis er ihn zurückgibt. */
    @Nullable Place claim(UUID who, RandomSource random) {
        this.release(who);
        List<Place> free = new ArrayList<>();
        for (Booth booth : this.booths) {
            for (int i = 0; i < booth.spots(); i++) {
                int number = i;
                if (this.places.values().stream().noneMatch(place -> place.booth == booth && place.number == number)) {
                    free.add(new Place(booth, i, booth.spot(i), booth.look()));
                }
            }
        }
        if (free.isEmpty()) {
            return null;
        }
        Place place = free.get(random.nextInt(free.size()));
        this.places.put(who, place);
        return place;
    }

    void release(UUID who) {
        this.places.remove(who);
    }

    int visitors() {
        return this.places.size();
    }

    private void stroll(ServerLevel level, Stroll stroll, long now) {
        RevellerEntity who = stroll.who;
        if (stroll.place == null || now > stroll.until) {
            stroll.place = this.claim(who.getUUID(), level.getRandom());
            stroll.there = false;
            stroll.until = now + 460;
            if (stroll.place != null) {
                who.send(stroll.place.at, 0.42);
            }
            return;
        }
        if (!stroll.there) {
            if (who.there(0.75)) {
                stroll.there = true;
                stroll.until = now + 180 + level.getRandom().nextInt(260);
                who.send(null, 0.42);
            }
            return;
        }
        who.face(stroll.place.look);
        if (level.getRandom().nextInt(16) == 0) {
            who.act(new String[] {"redet_a", "redet_b", "nickt", "kratzt", "schaut", "lacht"}[level.getRandom().nextInt(6)]);
        }
    }

    // =====================================================================================
    // Wer mitmacht
    // =====================================================================================

    @Override
    boolean gone() {
        return this.booths.stream().anyMatch(booth -> booth.prop.isRemoved() || booth.keeper != null && booth.keeper.isRemoved()) || this.artists.stream().anyMatch(Entity::isRemoved)
                || this.children.stream().anyMatch(Entity::isRemoved) || this.strolls.stream().anyMatch(stroll -> stroll.who.isRemoved());
    }

    @Override
    boolean has(Entity entity) {
        return this.booths.stream().anyMatch(booth -> booth.prop == entity || booth.keeper == entity) || entity instanceof RevellerEntity && (this.artists.contains(entity) || this.children.contains(entity)
                || this.strolls.stream().anyMatch(stroll -> stroll.who == entity));
    }

    @Nullable Booth booth(Entity entity) {
        for (Booth booth : this.booths) {
            if (booth.prop == entity || booth.keeper == entity) {
                return booth;
            }
        }
        return null;
    }

    @Override
    void click(ServerLevel level, ServerPlayer player, FairPropEntity prop) {
        Booth booth = this.booth(prop);
        if (booth != null) {
            this.buy(level, player, booth);
        }
    }

    private void buy(ServerLevel level, ServerPlayer player, Booth booth) {
        if (booth.prop.kind() == FairProp.STAGE) {
            this.hat(level, player, booth);
            return;
        }
        KeeperEntity keeper = booth.keeper;
        if (keeper == null) {
            return;
        }
        if (io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.shunned(player)) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.merchant.vampire", keeper.getName()).withStyle(ChatFormatting.DARK_RED));
            return;
        }
        if (booth.prop.kind() == FairProp.FORTUNE) {
            Oracle.welcome(player, keeper);
        } else {
            Trading.open(player, keeper);
        }
    }

    /** Eine Münze in den Hut des Puppenspielers: Läuft gerade nichts, geht der Vorhang auf. */
    private void hat(ServerLevel level, ServerPlayer player, Booth booth) {
        long t = booth.prop.since() < 0 ? Long.MAX_VALUE : level.getGameTime() - booth.prop.since();
        if (t <= PuppetPlay.LENGTH) {
            player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.stage.hush").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!this.coin(level, player)) {
            player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.stage.coin").withStyle(ChatFormatting.GRAY));
            return;
        }
        this.open(level, booth);
    }

    private boolean coin(ServerLevel level, ServerPlayer player) {
        if (!Coins.pay(player, 1)) {
            return false;
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.5f, 1.8f);
        return true;
    }

    @Override
    boolean talk(ServerLevel level, ServerPlayer player, RevellerEntity who) {
        Booth booth = this.booth(who);
        if (booth != null) {
            this.buy(level, player, booth);
            return true;
        }
        if (this.artists.contains(who)) {
            if (!this.coin(level, player)) {
                player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.artist.coin", who.personName()).withStyle(ChatFormatting.GOLD));
                return true;
            }
            player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.artist.thanks", who.personName()).withStyle(ChatFormatting.GOLD));
            Achievements.grant(player, "adventure/fair_coin");
            switch (who.trade()) {
                case "fire_eater" -> this.flame = level.getGameTime();
                case "acrobat" -> this.wheel = Math.min(this.wheel, level.getGameTime() - 180L);
                default -> who.act("verneigt");
            }
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, who.getX(), who.getY() + 1.9, who.getZ(), 6, 0.3, 0.3, 0.3, 0.0);
            return true;
        }
        if (this.children.contains(who)) {
            who.act("lacht");
            return true;
        }
        for (Stroll stroll : this.strolls) {
            if (stroll.who == who) {
                String where = stroll.place == null ? "" : stroll.place.booth.prop.kind().id();
                player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.visitor." + (where.isEmpty() ? "any" : where), who.personName()).withStyle(ChatFormatting.GRAY));
                who.act("redet_a");
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Abbauen
    // =====================================================================================

    @Override
    void over(ServerLevel level) {
        for (Booth booth : this.booths) {
            booth.prop.discard();
            if (booth.keeper != null) {
                booth.keeper.discard();
            }
        }
        this.artists.forEach(Entity::discard);
        this.children.forEach(Entity::discard);
        this.strolls.forEach(stroll -> stroll.who.discard());
        this.booths.clear();
        this.artists.clear();
        if (level.getGameTime() - this.tune < TUNE) {
            // (wer einpackt, hört auf zu spielen)
            var hush = new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(Fairground.MARKET_MUSIC.getId(), SoundSource.RECORDS);
            level.players().stream().filter(player -> player.distanceToSqr(this.square) < 64.0 * 64.0).forEach(player -> player.connection.send(hush));
        }
        this.minstrels.clear();
        this.tune = -10000L;
        this.children.clear();
        this.strolls.clear();
        this.places.clear();
        this.wheelFrom = null;
        this.roam = null;
    }

    List<RevellerEntity> strollers() {
        return this.strolls.stream().map(stroll -> stroll.who).toList();
    }
}
