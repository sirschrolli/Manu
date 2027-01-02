package io.github.sirschrolli.kingdomsatwar.festival.crown;

import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.network.CrownTunePayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.honour.Triumph;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Das Gefolge beim Krönungszug (seit 2.0): vier Träger mit dem Himmel über dem König, hinter ihm zwei Banner, die Leibwache und alle Gäste aus dem Saal in Zweierreihen auf seiner eigenen Spur,
 * und am Straßenrand Leute aus den Dörfern ringsum, die immer wieder nach vorn laufen. (Die Bürger der Stadt bringt {@link Triumph}.)
 */
final class Retinue {
    private static final int FANS = 12;
    /** So weit hinter dem König geht die erste Reihe, und so viel Abstand halten die Reihen. */
    private static final double FIRST = 3.7;
    private static final double ROW = 1.55;
    private static final double STEP = 0.38;
    private static final int THROW = 30;
    private static final int FLIES = 12;
    /** Die Marschmusik dauert so lange (Ticks); dann beginnt sie von vorn. */
    private static final int TUNE = 37 * 52 + 50;
    private static final List<Item> PETALS = List.of(Items.POPPY, Items.DANDELION, Items.PINK_TULIP, Items.OXEYE_DAISY, Items.CORNFLOWER);
    private static final List<String> CHEERS = List.of("jubelt", "wirft_blumen", "klatscht", "winkt_hoch");

    private static final class Fan {
        private final RevellerEntity who;
        private @Nullable Vec3 spot;
        private int since;

        private Fan(RevellerEntity who) {
            this.who = who;
        }
    }

    private final @Nullable CanopyEntity canopy;
    private final List<RevellerEntity> bearers = new ArrayList<>();
    private final List<RevellerEntity> train = new ArrayList<>();
    private final Set<UUID> joined = new HashSet<>();
    private final List<Fan> fans = new ArrayList<>();
    private boolean arrived;
    private int t;

    Retinue(ServerLevel level, ServerPlayer king, Crownings.Feast feast, Rite rite) {
        Hall hall = feast.hall;
        RandomSource random = level.getRandom();
        Vec3 waits = hall.outside(level, 5.2);
        this.canopy = CanopyEntity.raise(level, waits, hall.toDoor(), king);
        for (int i = 0; i < CanopyEntity.BEARERS; i++) {
            Vec3 at = this.canopy == null ? waits : this.canopy.bearer(i);
            RevellerEntity who = Crownings.person(level, feast, "bearer", random.nextInt(3) == 0, TownNames.citizen(random, false), at, hall.toDoor());
            if (who != null && this.canopy != null) {
                who.led(true);
                who.carry(this.canopy, i);
                this.bearers.add(who);
            }
        }
        for (int i = 0; i < 2; i++) {
            RevellerEntity who = Crownings.person(level, feast, "royal_guard", false, TownNames.citizen(random, false), hall.floor(level, hall.length() + 3.0, i == 0 ? 1.4 : -1.4), hall.toDoor());
            if (who != null) {
                who.tool("wp_banner");
                this.train.add(who);
            }
        }
        this.train.addAll(pairs(hall, rite.guests(true)));
        this.train.addAll(pairs(hall, rite.guests(false)));
        for (int i = 0; i < FANS; i++) {
            boolean female = i % 2 == 0;
            Vec3 at = hall.floor(level, hall.length() + 7.0 + i / 2 * 1.6, (i % 2 == 0 ? -1 : 1) * (3.4 + random.nextDouble()));
            RevellerEntity who = Crownings.person(level, feast, i % 3 == 0 ? "peasant" : "reveller", female, TownNames.citizen(random, female), at, hall.toThrone());
            if (who != null) {
                Fan fan = new Fan(who);
                fan.spot = at;
                this.fans.add(fan);
            }
        }
    }

    /** Immer zwei nebeneinander, abwechselnd einer von rechts und einer von links; wer an der Tür steht, geht zuerst – so überholt keiner den anderen. */
    private static List<RevellerEntity> pairs(Hall hall, List<RevellerEntity> people) {
        List<RevellerEntity> right = new ArrayList<>();
        List<RevellerEntity> left = new ArrayList<>();
        for (RevellerEntity who : people) {
            if (!who.isRemoved()) {
                (hall.side(who.position()) > 0.0 ? right : left).add(who);
            }
        }
        List<RevellerEntity> out = new ArrayList<>();
        for (List<RevellerEntity> side : List.of(right, left)) {
            side.sort(Comparator.comparingDouble((RevellerEntity who) -> -hall.depth(who.position())));
        }
        while (!right.isEmpty() || !left.isEmpty()) {
            out.add(right.isEmpty() ? left.removeFirst() : right.removeFirst());
            if (!left.isEmpty() || !right.isEmpty()) {
                out.add(left.isEmpty() ? right.removeFirst() : left.removeFirst());
            }
        }
        return out;
    }

    @Nullable CanopyEntity canopy() {
        return this.canopy;
    }

    boolean knows(Entity who) {
        return who == this.canopy;
    }

    void tick(ServerLevel level, ServerPlayer king) {
        int t = this.t++;
        if (t % TUNE == 0) {
            CrownTunePayload.follow(level, king, CrownTunePayload.MARCH, 72.0);
        }
        if (this.canopy != null) {
            if (!this.canopy.follows() && this.canopy.position().subtract(king.position()).horizontalDistanceSqr() < 1.8 * 1.8) {
                this.canopy.follow(king);
                level.playSound(null, king.blockPosition(), ModSounds.TROOP_HORN_ADVANCE.get(), SoundSource.NEUTRAL, 1.6f, 1.05f);
            }
            for (int i = 0; i < this.bearers.size(); i++) {
                RevellerEntity who = this.bearers.get(i);
                Vec3 at = this.canopy.bearer(i);
                Vec3 ground = Court.ground(level, at, 2);
                double y = ground == null ? at.y : ground.y;
                who.lead(new Vec3(at.x, glide(who.getY(), y), at.z), this.canopy.heading());
            }
        }
        for (int i = 0; i < this.train.size(); i++) {
            this.march(level, king, this.train.get(i), i, t);
        }
        if (t % 10 == 3) {
            this.crowd(level, king);
        }
        for (Fan fan : this.fans) {
            this.cheer(level, king, fan);
        }
    }

    /** Stufen nimmt er in ein paar Ticks, statt zu springen. */
    private static double glide(double from, double to) {
        return Math.abs(to - from) > 2.5 || Math.abs(to - from) < 0.03 ? to : from + (to - from) * 0.45;
    }

    /** Jeder reiht sich ein, sobald sein Platz in der Reihe an ihm vorüberkommt; von da an geht er genau auf der Spur des Königs. */
    private void march(ServerLevel level, ServerPlayer king, RevellerEntity who, int index, int t) {
        if (who.isRemoved()) {
            return;
        }
        Vec3[] place = Triumph.behind(king, FIRST + index / 2 * ROW);
        if (place == null) {
            return;
        }
        Vec3 dir = place[1];
        Vec3 side = new Vec3(-dir.z, 0.0, dir.x).scale(index % 2 == 0 ? 0.85 : -0.85);
        Vec3 to = place[0].add(side);
        Vec3 way = to.subtract(who.position());
        double far = way.horizontalDistance();
        if (!this.joined.contains(who.getUUID())) {
            // (er wartet, bis sein Platz bei ihm angekommen ist – sonst liefe er dem Zug entgegen)
            double ahead = -(way.x * dir.x + way.z * dir.z);
            if (far > 4.9 || ahead > 0.5 || Triumph.walked(king.getUUID()) < FIRST + index / 2 * ROW - 1.0) {
                if (t > 700 && far > 24.0) {
                    who.discard();
                } else if (who.there(1.0) && who.loop().isEmpty()) {
                    who.face(king.getEyePosition());
                }
                return;
            }
            this.joined.add(who.getUUID());
            who.kneels(false);
            who.loop("", 0L);
            who.led(true);
        }
        if (this.arrived) {
            if (far < 0.4 || this.t % 7 == 0) {
                if (who.loop().isEmpty() && !who.tool().equals("wp_banner")) {
                    who.loop(CHEERS.get(Math.floorMod(who.getId(), 2) * 2), level.getGameTime());
                }
            }
        }
        double step = Math.min(far, far > 3.0 ? STEP * 1.5 : STEP);
        Vec3 next = far < 1.0e-3 ? who.position() : who.position().add(way.x / far * step, 0.0, way.z / far * step);
        Vec3 ground = Court.ground(level, new Vec3(next.x, Math.max(who.getY(), to.y) + 0.6, next.z), 3);
        float yaw = far < 0.06 && !this.arrived ? who.getYRot() : this.arrived && far < 0.4 ? yaw(king.position().subtract(who.position())) : yaw(far > 0.6 ? way : dir);
        who.lead(new Vec3(next.x, glide(who.getY(), ground == null ? to.y : ground.y), next.z), net.minecraft.util.Mth.approachDegrees(who.getYRot(), yaw, 16.0f));
    }

    private static float yaw(Vec3 way) {
        return (float) Math.toDegrees(Math.atan2(-way.x, way.z));
    }

    // =====================================================================================
    // Am Straßenrand
    // =====================================================================================

    private void crowd(ServerLevel level, ServerPlayer king) {
        RandomSource random = level.getRandom();
        Vec3[] back = Triumph.behind(king, 3.0);
        Vec3 dir = back == null || back[1].lengthSqr() < 0.5 ? Vec3.directionFromRotation(0.0f, king.getYRot()) : back[1];
        Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
        for (int i = 0; i < this.fans.size(); i++) {
            Fan fan = this.fans.get(i);
            fan.since += 10;
            if (this.canopy != null && !this.canopy.follows() && this.t < 400) {
                continue;                                                                      // (er ist noch im Saal: Sie warten vor der Tür)
            }
            if (fan.spot != null) {
                Vec3 to = fan.spot.subtract(king.position());
                double lasts = this.arrived ? 60.0 : 5.0 + i % 3 * 5.0;
                if (to.x * dir.x + to.z * dir.z > -lasts && to.horizontalDistance() < (this.arrived ? 13.0 : 32.0) && fan.since < 900) {
                    continue;
                }
            }
            for (int k = 0; k < 12; k++) {
                double a = random.nextDouble() * Math.PI * 2.0;
                Vec3 at = this.arrived ? king.position().add(Math.cos(a) * (5.5 + random.nextDouble() * 4.0), 0.5, Math.sin(a) * (5.5 + random.nextDouble() * 4.0))
                        : king.position().add(dir.scale(5.0 + random.nextDouble() * 12.0)).add(side.scale((random.nextBoolean() ? 1 : -1) * (3.1 + random.nextDouble() * 1.8))).add(0.0, 0.5, 0.0);
                Vec3 ground = Court.ground(level, at, 3);
                if (ground != null && level.canSeeSky(BlockPos.containing(ground).above()) && this.fans.stream().noneMatch(o -> o != fan && o.spot != null && o.spot.distanceToSqr(ground) < 1.7)) {
                    fan.spot = ground;
                    fan.since = 0;
                    fan.who.loop("", 0L);
                    fan.who.send(ground, 0.74);
                    break;
                }
            }
        }
    }

    private void cheer(ServerLevel level, ServerPlayer king, Fan fan) {
        RevellerEntity who = fan.who;
        if (who.isRemoved() || fan.spot == null || who.position().distanceToSqr(fan.spot) > 1.6 * 1.6) {
            return;
        }
        who.face(king.getEyePosition());
        String cheer = CHEERS.get(Math.floorMod(who.getId() + fan.since / 220, CHEERS.size()));
        if (!who.loop().equals(cheer)) {
            who.loop(cheer, level.getGameTime());
        }
        if (cheer.equals("wirft_blumen") && who.tickCount % THROW == FLIES && who.distanceToSqr(king) < 14.0 * 14.0) {
            Vec3 to = king.position().subtract(who.position());
            double far = Math.max(1.0, to.horizontalDistance());
            Item petal = PETALS.get(who.getRandom().nextInt(PETALS.size()));
            for (int i = 0; i < 7; i++) {
                double speed = 0.10 + who.getRandom().nextDouble() * 0.12;
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, petal), who.getX(), who.getY() + 2.0, who.getZ(), 0, to.x / far * speed + (who.getRandom().nextDouble() - 0.5) * 0.06,
                        0.26 + who.getRandom().nextDouble() * 0.1, to.z / far * speed + (who.getRandom().nextDouble() - 0.5) * 0.06, 1.0);
            }
        }
        if (who.getRandom().nextInt(160) == 0) {
            who.playSound(ModSounds.humanYes(who.isFeminine()), 0.7f, who.getVoicePitch());
        }
    }

    // =====================================================================================
    // Das Ende
    // =====================================================================================

    void arrive(ServerLevel level, ServerPlayer king) {
        this.arrived = true;
        for (Fan fan : this.fans) {
            fan.spot = null;
        }
    }

    void end() {
        if (this.canopy != null && !this.canopy.isRemoved()) {
            if (this.canopy.level() instanceof ServerLevel level) {
                Vec3 at = this.canopy.position();
                level.sendParticles(ParticleTypes.CHERRY_LEAVES, at.x, at.y + 2.9, at.z, 50, 1.0, 0.3, 1.0, 0.02);
                level.sendParticles(ParticleTypes.POOF, at.x, at.y + 2.9, at.z, 16, 1.0, 0.2, 1.0, 0.01);
                CrownTunePayload.stop(level, at);
            }
            this.canopy.discard();
        }
        for (RevellerEntity who : this.bearers) {
            who.tool("");
        }
    }
}
