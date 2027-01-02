package io.github.sirschrolli.kingdomsatwar.entity.creator;

import io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind;
import io.github.sirschrolli.kingdomsatwar.arena.CreatorArena;
import io.github.sirschrolli.kingdomsatwar.arena.CreatorStages;
import io.github.sirschrolli.kingdomsatwar.arena.StagePlan;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Hof lebt mit (seit 2.0, nur in der Schöpfung): Am Rand erwachen die Kolosse und lassen ihre Schwerter niederfahren, und im Herzen der Sonne und im All bricht der Boden –
 * ganze Stücke glühen auf, reißen ab und stürzen in die Tiefe, bis sie nach einer Weile wieder zusammenfinden.
 */
final class CourtLife {
    /** Wo die Kolosse stehen: Winkel (0 Osten, 90 Süden), Abstand von der Mitte, Höhe über dem Platz (wie in tools/schoepfung). */
    private static final double[] NICHES = {45.0, 135.0, 225.0, 315.0};
    private static final double COLOSSUS_RING = 88.0;
    private static final double COLOSSUS_UP = 3.0;
    /** Vom Aufglühen bis zum Sturz eines Stücks, und bis es zurückkehrt. */
    static final int PLATE_WARN = 56;
    static final int PLATE_GONE = 420;

    /** Ein Stück Boden, das bricht: zwischen zwei Abständen und zwei Winkeln. */
    private static final class Plate {
        final double from;
        final double to;
        final double angle;
        final double half;
        final List<BlockPos> blocks = new ArrayList<>();
        int age;

        Plate(double from, double to, double angle, double half) {
            this.from = from;
            this.to = to;
            this.angle = angle;
            this.half = half;
        }

        boolean holds(double r, double deg) {
            return r >= this.from && r < this.to && Math.abs(Mth.wrapDegrees(deg - this.angle)) < this.half;
        }

        Vec3 middle(Vec3 c) {
            double a = Math.toRadians(this.angle);
            double r = (this.from + this.to) / 2.0;
            return c.add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
        }
    }

    private final SchrolliEntity boss;
    private final List<CreatorColossusEntity> colossi = new ArrayList<>();
    private final List<Plate> plates = new ArrayList<>();
    private int colossusRest = 420;
    private int plateRest = 300;
    private int lastColossus = -1;
    private @Nullable CreatorVistaEntity vista;

    CourtLife(SchrolliEntity boss) {
        this.boss = boss;
    }

    private CreatorStages.Stage stage() {
        return CreatorStages.Stage.of(this.boss.phase() - 1);
    }

    void tick(ServerLevel level) {
        if (!this.boss.real() || !BossArenaKind.isArena(level) || this.boss.altar() == null) {
            return;
        }
        if ((this.vista == null || this.vista.isRemoved()) && this.boss.isAlive() && this.boss.tickCount % 20 == 1) {
            for (CreatorVistaEntity old : level.getEntitiesOfClass(CreatorVistaEntity.class, this.boss.getBoundingBox().inflate(160.0))) {
                old.discard();
            }
            this.vista = CreatorVistaEntity.create(level, this.boss.center(), this.boss.phase());
        }
        this.colossi.removeIf(CreatorColossusEntity::isRemoved);
        boolean calm = this.boss.attack == SchrolliEntity.Attack.AWAKEN || this.boss.attack.shift() || this.boss.attack == SchrolliEntity.Attack.EXIT || !this.boss.isAlive();
        if (this.colossi.isEmpty() && !this.boss.attack.shift() && this.stage() != CreatorStages.Stage.COSMOS && this.boss.tickCount % 20 == 0) {
            this.raise(level);
        }
        for (CreatorColossusEntity colossus : this.colossi) {
            this.follow(level, colossus);
        }
        this.crumble(level, calm);
        if (calm || this.boss.getTarget() == null) {
            return;
        }
        if (--this.colossusRest <= 0) {
            this.wake(level);
        }
    }

    // ------------------------------------------------------------------ Kolosse

    /** Stellt die vier auf, den Blick zur Mitte. */
    private void raise(ServerLevel level) {
        for (CreatorColossusEntity old : level.getEntitiesOfClass(CreatorColossusEntity.class, this.boss.getBoundingBox().inflate(160.0))) {
            old.discard();
        }
        Vec3 c = this.boss.center();
        for (double niche : NICHES) {
            double a = Math.toRadians(niche);
            Vec3 at = c.add(Math.cos(a) * COLOSSUS_RING, COLOSSUS_UP, Math.sin(a) * COLOSSUS_RING);
            this.colossi.add(CreatorColossusEntity.create(level, at, (float) DivineFx.yaw(at, c), Math.min(3, this.boss.phase())));
        }
    }

    /** Der Koloss erwacht, dem ein Gegner am nächsten ist (selten zweimal derselbe); im Herzen der Sonne oft zwei. */
    private void wake(ServerLevel level) {
        int form = this.boss.phase();
        float left = this.boss.getHealth() / this.boss.getMaxHealth();
        this.colossusRest = (form == 1 ? left > 0.8f ? 620 : 460 : form == 2 ? 380 : 320) + this.boss.getRandom().nextInt(120);
        List<ServerPlayer> players = this.boss.challengers(level);
        int strikes = form >= 3 && this.boss.getRandom().nextBoolean() ? 2 : 1;
        for (int n = 0; n < strikes; n++) {
            CreatorColossusEntity best = null;
            LivingEntity prey = null;
            double most = -1.0e9;
            for (int i = 0; i < this.colossi.size(); i++) {
                CreatorColossusEntity colossus = this.colossi.get(i);
                if (!colossus.resting()) {
                    continue;
                }
                LivingEntity near = null;
                double d = Double.MAX_VALUE;
                for (LivingEntity e : players.isEmpty() && this.boss.getTarget() != null ? List.of(this.boss.getTarget()) : List.copyOf(players)) {
                    double far = DivineFx.flat(e.position(), colossus.position());
                    if (far < d) {
                        d = far;
                        near = e;
                    }
                }
                double score = -d - (i == this.lastColossus ? 40.0 : 0.0) + this.boss.getRandom().nextDouble() * 12.0;
                if (near != null && score > most) {
                    most = score;
                    best = colossus;
                    prey = near;
                }
            }
            if (best == null) {
                return;
            }
            this.lastColossus = this.colossi.indexOf(best);
            best.strike(Mth.wrapDegrees((float) DivineFx.yaw(best.position(), prey.position().add(prey.getDeltaMovement().multiply(8.0, 0.0, 8.0))) - best.getYRot()));
            this.boss.sayOnce(level, "colossus");
        }
    }

    private void follow(ServerLevel level, CreatorColossusEntity colossus) {
        int t = colossus.act();
        if (t >= CreatorColossusEntity.STILL) {
            return;
        }
        Vec3 at = colossus.position();
        Vec3 way = colossus.blade();
        Vec3 near = this.boss.ground(at.add(way.scale(CreatorColossusEntity.NEAR)).with(net.minecraft.core.Direction.Axis.Y, this.boss.center().y));
        Vec3 far = this.boss.ground(at.add(way.scale(CreatorColossusEntity.FAR)).with(net.minecraft.core.Direction.Axis.Y, this.boss.center().y));
        if (t == 1) {
            DivineFx.sound(level, at.add(0.0, 24.0, 0.0), ModSounds.SCHROLLI_COLOSSUS.get(), 8.0f, 1.0f);
            SchrolliWonders.quake(level, at, 0.5f, 24, 90.0);
        }
        if (t < 40 && t % 2 == 0) {
            // Staub rieselt aus seinen Fugen
            double a = level.getRandom().nextDouble() * Math.PI * 2.0;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.QUARTZ_BLOCK.defaultBlockState()), at.x + Math.cos(a) * 6.0, at.y + 14.0 + level.getRandom().nextDouble() * 20.0,
                    at.z + Math.sin(a) * 6.0, 10, 1.4, 1.0, 1.4, 0.05);
        }
        if (t == CreatorColossusEntity.WAKE) {
            int warn = CreatorColossusEntity.IMPACT - CreatorColossusEntity.WAKE;
            for (int k = 0; k <= 4; k++) {
                Vec3 p = near.lerp(far, k / 4.0);
                DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, this.boss.ground(p).add(0.0, 0.06, 0.0), DivineFx.EMBER, warn, 3.9f).spawn();
            }
            Vec3 side = new Vec3(-way.z, 0.0, way.x).scale(3.6);
            for (int s = -1; s <= 1; s += 2) {
                DivineFx.fx(level, SpellFxEntity.Kind.BEAM, near.add(side.scale(s)).add(0.0, 0.2, 0.0), DivineFx.EMBER, warn, 0.22f).end(far.add(side.scale(s)).add(0.0, 0.2, 0.0)).spawn();
            }
        }
        if (t == CreatorColossusEntity.FALL) {
            DivineFx.sound(level, at.add(way.scale(16.0)).add(0.0, 24.0, 0.0), ModSounds.SCHROLLI_SWING.get(), 7.0f, 0.4f);
        }
        if (t != CreatorColossusEntity.IMPACT) {
            return;
        }
        // die Klinge schlägt auf ganzer Länge auf
        Vec3 mid = near.lerp(far, 0.5);
        DivineFx.sound(level, mid, ModSounds.SCHROLLI_COLOSSUS_HIT.get(), 8.0f, 1.0f);
        SchrolliWonders.quake(level, mid, 1.9f, 26, 90.0);
        int color = SchrolliWonders.light(this.boss);
        for (int k = 0; k <= 8; k++) {
            Vec3 p = this.boss.ground(near.lerp(far, k / 8.0));
            SchrolliAttacks.dust(this.boss, level, p, 3.0, 14);
            DivineFx.sparks(level, p.add(0.0, 0.8, 0.0), 16, 1.6, 0.3);
            if (k % 2 == 0) {
                for (int s = -1; s <= 1; s += 2) {
                    DivineFx.fx(level, SpellFxEntity.Kind.FISSURE, p.add(0.0, 0.05, 0.0), color, 60, 1.1f).param(0.0f)
                            .end(p.add(DivineFx.dir(colossus.getYRot() + colossus.aim() + s * (58.0 + level.getRandom().nextDouble() * 30.0)).scale(6.0 + level.getRandom().nextDouble() * 4.0))).spawn();
                }
            }
        }
        DivineFx.fx(level, SpellFxEntity.Kind.FISSURE, near.add(0.0, 0.05, 0.0), color, 90, 2.2f).param(0.0f).end(far.add(way.scale(3.0))).spawn();
        DivineFx.flash(level, mid.add(0.0, 2.0, 0.0), DivineFx.WHITE);
        Vec3 a = near.add(0.0, 1.0, 0.0);
        Vec3 b = far.add(0.0, 1.0, 0.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(5.0, 7.0, 5.0), this.boss::canStrike)) {
            if (DivineFx.distanceToSegment(new Vec3(e.getX(), a.y, e.getZ()), a, b) < 4.0 && e.getY() < a.y + 6.0 && this.boss.strike(level, e, 26.0f, true)) {
                Vec3 off = e.position().subtract(a);
                double sign = Math.signum(off.x * -way.z + off.z * way.x);
                e.push(-way.z * (sign == 0.0 ? 1.0 : sign) * 1.4, 0.8, way.x * (sign == 0.0 ? 1.0 : sign) * 1.4);
                e.needsSync = true;
            }
        }
        Set<UUID> hit = new HashSet<>();
        DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, far.add(0.0, 0.1, 0.0), color, 34, 2.0f).param(0.8f)
                .onTick(fx -> SchrolliAttacks.ringHits(this.boss, level, fx, far.y, 12.0f, false, hit)).spawn();
    }

    // ------------------------------------------------------------------ der Boden bricht

    private @Nullable StagePlan plan() {
        return switch (this.stage()) {
            case SUN_HEART, COSMOS -> StagePlan.of(this.stage().plan());
            default -> null;
        };
    }

    private void crumble(ServerLevel level, boolean calm) {
        StagePlan plan = this.plan();
        if (plan == null) {
            this.plates.clear();
            return;
        }
        Vec3 c = this.boss.center();
        for (Iterator<Plate> it = this.plates.iterator(); it.hasNext();) {
            Plate plate = it.next();
            plate.age++;
            Vec3 mid = plate.middle(c);
            if (plate.age < PLATE_WARN) {
                // es glüht auf und bebt
                if (plate.age % 4 == 0) {
                    for (int k = 0; k < 5; k++) {
                        double a = Math.toRadians(plate.angle + (level.getRandom().nextDouble() * 2.0 - 1.0) * plate.half);
                        double r = Mth.lerp(level.getRandom().nextDouble(), plate.from, plate.to);
                        Vec3 p = c.add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
                        level.sendParticles(ParticleTypes.LAVA, p.x, p.y + 0.1, p.z, 1, 0.2, 0.0, 0.2, 0.0);
                        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.x, p.y + 0.1, p.z, 1, 0.3, 0.0, 0.3, 0.01);
                    }
                }
                if (plate.age % 18 == 0) {
                    DivineFx.sound(level, mid, ModSounds.SCHROLLI_CRUMBLE.get(), 4.0f, 1.1f);
                    SchrolliWonders.quake(level, mid, 0.5f, 12, 40.0);
                }
            } else if (plate.age == PLATE_WARN) {
                this.drop(level, plate, mid);
            } else if (plate.age == PLATE_GONE || calm && plate.age > PLATE_WARN && !this.boss.attack.shift()) {
                this.mend(level, plan, plate, mid);
                it.remove();
            }
        }
        if (calm || this.boss.getTarget() == null || --this.plateRest > 0) {
            return;
        }
        float left = this.boss.getHealth() / this.boss.getMaxHealth();
        int most = this.stage() == CreatorStages.Stage.COSMOS ? left < 0.5f ? 4 : 3 : left < 0.5f ? 3 : 2;
        this.plateRest = 150 + this.boss.getRandom().nextInt(90);
        if (this.plates.size() >= most) {
            return;
        }
        // am liebsten dort, wo jemand steht; nie neben einem Stück, das schon fehlt, und nie die Mitte
        LivingEntity target = this.boss.getTarget();
        Vec3 off = target.position().subtract(c);
        double deg = Math.toDegrees(Math.atan2(off.z, off.x));
        boolean outer = Math.hypot(off.x, off.z) > 44.0;
        for (int tries = 0; tries < 8; tries++) {
            double angle = Math.round((deg + (tries == 0 ? 0.0 : this.boss.getRandom().nextDouble() * 360.0)) / 30.0) * 30.0;
            Plate plate = outer ? new Plate(45.5, 62.0, angle, 14.0) : new Plate(27.0, 44.5, angle, 14.0);
            if (this.plates.stream().anyMatch(p -> Math.abs(Mth.wrapDegrees(p.angle - plate.angle)) < 45.0)) {
                outer = this.boss.getRandom().nextBoolean();
                continue;
            }
            this.begin(level, plate, c);
            return;
        }
    }

    private void begin(ServerLevel level, Plate plate, Vec3 c) {
        BlockPos floor = BlockPos.containing(c).below();
        int reach = (int) Math.ceil(plate.to);
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                if (plate.holds(Math.hypot(x, z), Math.toDegrees(Math.atan2(z, x)))) {
                    plate.blocks.add(floor.offset(x, 0, z));
                }
            }
        }
        this.plates.add(plate);
        Vec3 mid = plate.middle(c);
        DivineFx.sound(level, mid, ModSounds.SCHROLLI_CRUMBLE.get(), 5.0f, 0.9f);
        // ringsum laufen Risse, und ein Kreis warnt
        for (int k = 0; k < 7; k++) {
            double a = Math.toRadians(plate.angle + (k / 3.0 - 1.0) * plate.half);
            double b = Math.toRadians(plate.angle + (k / 3.0 - 1.0 + (k % 2 == 0 ? 0.25 : -0.25)) * plate.half);
            DivineFx.fx(level, SpellFxEntity.Kind.FISSURE, c.add(Math.cos(a) * plate.from, 0.05, Math.sin(a) * plate.from), DivineFx.EMBER, PLATE_WARN, 1.0f).param(0.0f)
                    .end(c.add(Math.cos(b) * plate.to, 0.05, Math.sin(b) * plate.to)).spawn();
        }
        DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, mid.add(0.0, 0.06, 0.0), DivineFx.EMBER, PLATE_WARN, (float) ((plate.to - plate.from) * 0.5)).spawn();
    }

    /** Es reißt ab: ein Teil der Blöcke ist fallen zu sehen, der Rest verschwindet; wer darauf steht, stürzt mit. */
    private void drop(ServerLevel level, Plate plate, Vec3 mid) {
        DivineFx.sound(level, mid, ModSounds.SCHROLLI_COLLAPSE.get(), 7.0f, 1.0f);
        SchrolliWonders.quake(level, mid, 1.4f, 24, 70.0);
        for (BlockPos top : plate.blocks) {
            BlockState state = level.getBlockState(top);
            boolean falls = !state.isAir() && level.getRandom().nextInt(9) == 0;
            for (int d = 0; d <= 3; d++) {
                BlockPos p = top.below(d);
                if (!level.getBlockState(p).isAir()) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
            if (falls) {
                FallingBlockEntity piece = FallingBlockEntity.fall(level, top, state);
                piece.disableDrop();
                piece.setDeltaMovement((level.getRandom().nextDouble() - 0.5) * 0.12, -0.05 - level.getRandom().nextDouble() * 0.35, (level.getRandom().nextDouble() - 0.5) * 0.12);
            }
            if (level.getRandom().nextInt(7) == 0) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state.isAir() ? Blocks.BLACKSTONE.defaultBlockState() : state), top.getX() + 0.5, top.getY() + 1.0, top.getZ() + 0.5, 5, 0.5, 0.2,
                        0.5, 0.1);
            }
        }
    }

    /** Die Stücke finden wieder zusammen, in einem Aufleuchten. */
    private void mend(ServerLevel level, StagePlan plan, Plate plate, Vec3 mid) {
        BlockPos floor = BlockPos.containing(this.boss.center()).below();
        for (BlockPos top : plate.blocks) {
            for (int d = 3; d >= 0; d--) {
                BlockPos p = top.below(d);
                BlockState want = plan.at(p.getX() - floor.getX(), p.getY() - floor.getY(), p.getZ() - floor.getZ());
                if (!want.isAir()) {
                    level.setBlock(p, want, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
            if (level.getRandom().nextInt(10) == 0) {
                level.sendParticles(ParticleTypes.END_ROD, top.getX() + 0.5, top.getY() + 1.2, top.getZ() + 0.5, 1, 0.2, 0.3, 0.2, 0.02);
            }
        }
        DivineFx.sound(level, mid, ModSounds.SCHROLLI_HEAL.get(), 3.0f, 0.8f);
        // wer gerade darunter stürzt, wird nicht eingemauert: Er steht wieder oben
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(mid, mid).inflate(14.0, 5.0, 14.0), e -> e.getY() < mid.y && e.getY() > mid.y - 5.0)) {
            e.teleportTo(e.getX(), mid.y + 0.1, e.getZ());
        }
    }

    // ------------------------------------------------------------------ Wechsel und Ende

    /** Die Ungeheuer am Himmel; sind sie (noch) nicht da, erscheinen sie. */
    CreatorVistaEntity vista(ServerLevel level) {
        if (this.vista == null || this.vista.isRemoved()) {
            this.vista = CreatorVistaEntity.create(level, this.boss.center(), this.boss.phase());
        }
        return this.vista;
    }

    /** Die Augen am Himmel blicken wieder wie sonst. */
    void calm() {
        if (this.vista != null && !this.vista.isRemoved()) {
            this.vista.stare(false);
        }
    }

    /** Die Bühne wechselt (zur Gestalt {@code form}): Die Kolosse der alten vergehen, die der neuen stellen sich auf, sobald er wieder kämpft. */
    void shift(int form) {
        this.clear();
        if (this.vista != null) {
            this.vista.form(form);
        }
        this.colossusRest = 360;
        this.plateRest = 260;
    }

    void end() {
        this.clear();
        if (this.vista != null) {
            this.vista.discard();
            this.vista = null;
        }
    }

    private void clear() {
        for (CreatorColossusEntity colossus : this.colossi) {
            colossus.discard();
        }
        this.colossi.clear();
        this.plates.clear();
    }

    /** Für Tests und die Vorführung: Jetzt soll einer zuschlagen, jetzt soll ein Stück brechen. */
    void hurry(boolean colossus, boolean plate) {
        if (colossus) {
            this.colossusRest = 1;
        }
        if (plate) {
            this.plateRest = 1;
        }
    }
}
