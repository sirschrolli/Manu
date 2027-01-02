package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonWar;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.CaptainMind;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopOrder;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.captain.Quirk;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Mut und Angst (Teil 10): Jeder Krieger der Reiche und jeder eigene Soldat hat Mut. Gefallene Kameraden, schwere Wunden, Drachen, Feuer und
 * Kanonen nehmen ihn; Banner, Trommeln, ein Hauptmann und der eigene Herr geben ihn zurück. Wer keinen mehr hat, rennt davon – und wer dabei
 * keinen Hauptmann mehr hat, kommt oft nicht wieder. Wo ein Banner weht, weicht keiner.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.MODID)
public final class Courage {
    /** Wer Mut hat (und verlieren kann). */
    public interface Brave {
        Courage courage();
    }

    /** Darunter läuft er davon; damit fängt er sich wieder. */
    public static final float BREAKS = 12.0f;
    private static final float RECOVERS = 42.0f;
    /** So weit (Blöcke) gibt ein Banner Mut. */
    public static final double BANNER = 14.0;
    /** So weit weg vom Feind (Blöcke) verschwindet, wer endgültig genug hat. */
    private static final double GONE = 26.0;

    private final Mob me;
    private float value = -1.0f;
    private long broken;
    private int breaks;
    private boolean leaderless;
    private Vec3 threat = Vec3.ZERO;
    private Vec3 to = Vec3.ZERO;
    private long bannered = Long.MIN_VALUE;

    public Courage(Mob me) {
        this.me = me;
    }

    public float value() {
        return this.value < 0.0f ? this.limit() : this.value;
    }

    /** Läuft er gerade davon? */
    public boolean panics() {
        return this.broken > this.me.level().getGameTime();
    }

    public int breaks() {
        return this.breaks;
    }

    /** So viel Mut kann er haben. */
    public float limit() {
        return 40.0f + 60.0f * this.nerve();
    }

    /** Wie abgebrüht er ist (0 bis 1). */
    private float nerve() {
        if (this.me instanceof RealmWarriorEntity warrior) {
            return warrior.fighter() == null ? 1.0f : warrior.fighter().style().courage();
        }
        if (this.me instanceof SoldierEntity soldier) {
            float calm = switch (soldier.getSoldierType()) {
                case KNIGHT, MAN_AT_ARMS, LANCER -> 0.75f;
                case CAPTAIN -> 0.95f;
                case SHIELDBEARER -> 0.65f;
                case SWORDSMAN, SPEARMAN -> 0.5f;
                default -> 0.38f;
            };
            return Math.min(1.0f, calm + 0.07f * soldier.getRank() + 0.012f * (soldier.getCombatLevel() - 1)
                    + io.github.sirschrolli.kingdomsatwar.war.honour.Honours.NERVE * Integer.bitCount(soldier.medals()));
        }
        return 0.5f;
    }

    // =====================================================================================
    // Jeden Tick
    // =====================================================================================

    public void tick(ServerLevel level) {
        if (this.value < 0.0f) {
            this.value = this.limit();
        }
        if ((this.me.tickCount + this.me.getId()) % 20 == 0) {
            this.drift(level);
        }
        if (this.panics()) {
            this.run(level);
        }
    }

    /** Einmal in der Sekunde: Was macht ihm Mut, was nimmt ihn? */
    private void drift(ServerLevel level) {
        if (!this.feels()) {
            return;
        }
        boolean fights = this.me.getTarget() != null;
        float gain = fights ? 0.8f : 4.0f;
        if (this.me.isOnFire()) {
            gain -= 7.0f;
        }
        if (this.me instanceof RealmWarriorEntity warrior) {
            if (warrior.fighter() != null && warrior.fighter().inspired(level)) {
                this.bannered = level.getGameTime() + 30;
                gain += 4.0f;
            }
            if (warrior.fighter() != null && warrior.fighter().hurried(level)) {
                gain += 2.5f;
            }
        } else if (this.me instanceof SoldierEntity soldier) {
            if ((fights || this.panics()) && this.banner(level)) {
                this.bannered = level.getGameTime() + 45;
                gain += 4.0f;
            }
            UUID lord = soldier.getOwnerId();
            if (lord != null && io.github.sirschrolli.kingdomsatwar.war.honour.FallenBook.honoured(level.getServer(), lord)) {
                gain += 1.5f;                                                                // heute liegen Blumen am Ehrenmal
            }
            Entity player = lord == null ? null : level.getPlayerByUUID(lord);
            if (player != null && player.isAlive() && player.distanceToSqr(this.me) < 14.0 * 14.0) {
                gain += 4.0f;
            }
        }
        if (fights || this.panics()) {
            AABB near = this.me.getBoundingBox().inflate(26.0, 22.0, 26.0);
            for (DragonEntity dragon : level.getEntitiesOfClass(DragonEntity.class, near, d -> d.isAlive() && this.fears(level, d))) {
                gain -= 6.5f;
                this.threat = dragon.position();
                break;
            }
            if (this.leader(level)) {
                gain += 2.5f;
            } else if (this.leaderless) {
                gain -= 1.5f;
            }
        }
        if (gain >= 0.0f) {
            this.value = Math.min(this.leaderless ? this.limit() * 0.7f : this.limit(), this.value + gain);
        } else {
            this.lose(level, -gain, null);
        }
    }

    /** Hat er überhaupt Angst? Berserker, Leibgarde, Hauptleute, Herrscher, Tiere und Reiter nicht. */
    private boolean feels() {
        if (this.me instanceof RealmWarriorEntity warrior) {
            WarriorRole role = warrior.role();
            return !role.beast() && !role.mounted() && !role.flies() && role != WarriorRole.CAPTAIN && role != WarriorRole.LORD && role != WarriorRole.GUARD && role != WarriorRole.BERSERKER
                    && role != WarriorRole.BANNERMAN && !warrior.hasYielded() && !warrior.isSpying() && !warrior.aboard();
        }
        return !(this.me instanceof SoldierEntity soldier) || !soldier.isPassenger();
    }

    /** Hält ihn gerade etwas (Banner, ein eiserner Hauptmann, der eigene Herr dicht dabei)? */
    private boolean held(ServerLevel level) {
        if (this.bannered > level.getGameTime()) {
            return true;
        }
        if (this.me instanceof RealmWarriorEntity warrior) {
            return !level.getEntitiesOfClass(RealmWarriorEntity.class, this.me.getBoundingBox().inflate(30.0, 12.0, 30.0),
                    w -> w.isAlive() && w.mind() != null && w.mind().quirk() == Quirk.IRON && w.sidesWith(warrior)).isEmpty();
        }
        return this.me instanceof SoldierEntity soldier && soldier.ledBy().contains(Quirk.IRON);
    }

    private boolean leader(ServerLevel level) {
        if (this.me instanceof RealmWarriorEntity warrior) {
            return !level.getEntitiesOfClass(RealmWarriorEntity.class, this.me.getBoundingBox().inflate(24.0, 12.0, 24.0),
                    w -> w.isAlive() && (w.role() == WarriorRole.CAPTAIN || w.role() == WarriorRole.LORD) && !w.hasYielded() && w.sidesWith(warrior)).isEmpty();
        }
        return !level.getEntitiesOfClass(SoldierEntity.class, this.me.getBoundingBox().inflate(24.0, 12.0, 24.0),
                s -> s.isAlive() && s.getSoldierType() == SoldierType.CAPTAIN && mates(this.me, s)).isEmpty();
    }

    /** Weht in der Nähe ein Banner (jedes aufgestellte zählt)? */
    private boolean banner(ServerLevel level) {
        BlockPos at = this.me.blockPosition();
        int r = (int) BANNER;
        for (var chunk : net.minecraft.world.level.ChunkPos.rangeClosed(net.minecraft.world.level.ChunkPos.containing(at.offset(-r, 0, -r)), net.minecraft.world.level.ChunkPos.containing(at.offset(r, 0, r))).toList()) {
            var loaded = level.getChunkSource().getChunkNow(chunk.x(), chunk.z());
            if (loaded == null) {
                continue;
            }
            for (var entry : loaded.getBlockEntities().entrySet()) {
                if (entry.getValue() instanceof net.minecraft.world.level.block.entity.BannerBlockEntity && entry.getKey().closerThan(at, BANNER)
                        && entry.getValue().getBlockState().getBlock() instanceof BannerBlock) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean fears(ServerLevel level, DragonEntity dragon) {
        if (this.me instanceof RealmWarriorEntity warrior) {
            UUID owner = DragonWar.ownerOf(dragon);
            return owner != null && warrior.role() != WarriorRole.DRAGONHUNTER && (RealmState.of(level).atWar(warrior.realm(), owner)
                    || warrior.raid() != null && owner.equals(WarPlans.quarry(level, warrior.raid())));
        }
        return dragon.getTarget() != null && DragonWar.ownerOf(dragon) == null && dragon.distanceToSqr(this.me) < 18.0 * 18.0;
    }

    // =====================================================================================
    // Verlieren und gewinnen
    // =====================================================================================

    /** Er verliert Mut ({@code from}: wovor er sich fürchtet). {@code true}: Jetzt läuft er. */
    public boolean lose(ServerLevel level, float amount, @Nullable Vec3 from) {
        if (!this.feels() || !this.me.isAlive()) {
            return false;
        }
        this.value = Math.max(0.0f, this.value() - amount * (1.35f - this.nerve()));
        if (from != null) {
            this.threat = from;
        }
        if (this.value > BREAKS || this.panics() || this.held(level)) {
            return false;
        }
        this.panic(level, 140 + this.me.getRandom().nextInt(90));
        return true;
    }

    public void gain(float amount) {
        this.value = Math.min(this.limit(), this.value() + amount);
        if (this.value >= RECOVERS && this.panics()) {
            this.calm();
        }
    }

    /** Er rennt davon, und Panik steckt an. */
    public void panic(ServerLevel level, int ticks) {
        this.broken = level.getGameTime() + ticks;
        this.breaks++;
        LivingEntity target = this.me.getTarget();
        if (target != null) {
            this.threat = target.position();
        }
        this.to = Vec3.ZERO;
        this.me.setTarget(null);
        this.me.playSound(ModSounds.SOLDIER_HURT.get(), 0.9f, 1.15f + this.me.getRandom().nextFloat() * 0.2f);
        this.me.playSound(ModSounds.TROOP_SHIELDS.get(), 0.5f, 1.3f);
        if (this.me instanceof RealmWarriorEntity warrior) {
            warrior.setPanicking(true);
        }
        for (Mob mate : around(level, this.me, 9.0)) {
            ((Brave) mate).courage().lose(level, 8.0f, this.threat);
        }
        this.tell(level);
    }

    private void calm() {
        this.broken = 0L;
        if (this.me instanceof RealmWarriorEntity warrior) {
            warrior.setPanicking(false);
            if (warrior.fighter() != null && warrior.fighter().order() != null && warrior.fighter().order().kind() == TroopOrder.Kind.FLEE) {
                warrior.fighter().order(null);
            }
        }
    }

    private void tell(ServerLevel level) {
        if (this.me instanceof SoldierEntity soldier && soldier.getOwnerId() != null && level.getPlayerByUUID(soldier.getOwnerId()) instanceof ServerPlayer lord
                && lord.distanceToSqr(this.me) < 64.0 * 64.0) {
            lord.sendSystemMessage(Component.translatable("courage.kingdomsatwar.soldier", soldier.getDisplayName()).withStyle(ChatFormatting.RED), true);
        }
    }

    private void run(ServerLevel level) {
        long left = this.broken - level.getGameTime();
        if (this.me.tickCount % 9 == 0) {
            level.sendParticles(ParticleTypes.SPLASH, this.me.getX(), this.me.getEyeY() + 0.35, this.me.getZ(), 3, 0.18, 0.05, 0.18, 0.02);
        }
        if (this.me instanceof RealmWarriorEntity warrior && warrior.raid() != null && !RealmWarriorEntity.PATROL.equals(warrior.raid()) && (this.leaderless || this.breaks >= 3)
                && this.me.tickCount % 10 == 0 && level.getNearestPlayer(this.me, GONE) == null) {
            // der kommt nicht wieder
            RealmRaids.yielded(level, warrior);
            level.sendParticles(ParticleTypes.POOF, this.me.getX(), this.me.getY() + 1.0, this.me.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
            this.me.discard();
            return;
        }
        if (left <= 1) {
            if (this.leaderless && this.me instanceof RealmWarriorEntity warrior && warrior.raid() != null && level.getNearestPlayer(this.me, GONE) != null) {
                this.broken = level.getGameTime() + 80;                                       // ohne Hauptmann hält ihn nichts mehr
            } else {
                this.value = Math.max(this.value, RECOVERS);
                this.calm();
                return;
            }
        }
        this.me.setTarget(null);
        boolean there = this.to != Vec3.ZERO && this.me.position().subtract(this.to).horizontalDistanceSqr() < 5.0;
        if (this.to == Vec3.ZERO || there || this.me.getNavigation().isDone() && this.me.tickCount % 10 == 0) {
            LivingEntity foe = this.nearest(level);
            Vec3 from = foe != null ? foe.position() : this.threat;
            Vec3 away = this.me instanceof net.minecraft.world.entity.PathfinderMob walker ? DefaultRandomPos.getPosAway(walker, 16, 6, from) : null;
            if (away == null) {
                Vec3 way = this.me.position().subtract(from).multiply(1.0, 0.0, 1.0);
                away = this.me.position().add(way.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : way.normalize().scale(9.0));
            }
            this.to = away;
        }
        if (this.me instanceof RealmWarriorEntity warrior && warrior.fighter() != null) {
            TroopOrder order = warrior.fighter().order();
            if (order == null || order.kind() != TroopOrder.Kind.FLEE || order.place().distanceToSqr(this.to) > 1.0 || order.until() - level.getGameTime() < 10) {
                warrior.fighter().rest();
                warrior.fighter().order(new TroopOrder(TroopOrder.Kind.FLEE, this.to, this.me.getYRot(), level.getGameTime() + 40, false));
            }
        }
    }

    /** Wohin er gerade rennt (für das Ziel der eigenen Soldaten). */
    public Vec3 refuge() {
        return this.to;
    }

    private @Nullable LivingEntity nearest(ServerLevel level) {
        LivingEntity best = null;
        double near = 18.0 * 18.0;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.me.getBoundingBox().inflate(18.0, 8.0, 18.0),
                e -> e.isAlive() && e != this.me && (e instanceof Mob mob && mob.getTarget() != null && mates(this.me, mob.getTarget())
                        || this.me instanceof RealmWarriorEntity warrior && warrior.isIntruder(e)))) {
            double off = other.distanceToSqr(this.me);
            if (off < near) {
                near = off;
                best = other;
            }
        }
        return best;
    }

    // =====================================================================================
    // Was in der Schlacht geschieht
    // =====================================================================================

    /** Stehen die beiden auf derselben Seite? */
    public static boolean mates(LivingEntity a, LivingEntity b) {
        if (a instanceof RealmWarriorEntity one && b instanceof RealmWarriorEntity two) {
            return one.sidesWith(two);
        }
        UUID lord = lordOf(a);
        return lord != null && lord.equals(lordOf(b));
    }

    private static @Nullable UUID lordOf(LivingEntity who) {
        return who instanceof net.minecraft.world.entity.player.Player ? who.getUUID() : who instanceof SoldierEntity soldier ? soldier.getOwnerId()
                : who instanceof RealmWarriorEntity warrior ? warrior.escortOf() : DragonWar.ownerOf(who);
    }

    /** Alle, die Mut haben und auf seiner Seite stehen. */
    private static List<Mob> around(ServerLevel level, Mob center, double radius) {
        return level.getEntitiesOfClass(Mob.class, center.getBoundingBox().inflate(radius, Math.min(radius, 12.0), radius), m -> m instanceof Brave && m != center && m.isAlive() && mates(center, m));
    }

    /** Einer ist gefallen: Seine Leute verlieren Mut, die anderen gewinnen welchen. */
    public static void fallen(ServerLevel level, LivingEntity dead, @Nullable Entity by) {
        if (!(dead instanceof Mob man) || !(dead instanceof Brave)) {
            return;
        }
        boolean captain = dead instanceof RealmWarriorEntity warrior ? warrior.role() == WarriorRole.CAPTAIN || warrior.role() == WarriorRole.LORD
                : dead instanceof SoldierEntity soldier && soldier.getSoldierType() == SoldierType.CAPTAIN;
        boolean banner = dead instanceof RealmWarriorEntity warrior && warrior.role() == WarriorRole.BANNERMAN;
        Vec3 from = by == null ? dead.position() : by.position();
        for (Mob mate : around(level, man, captain ? 44.0 : 20.0)) {
            Courage courage = ((Brave) mate).courage();
            if (captain) {
                if (!courage.leader(level)) {
                    courage.leaderless = true;
                }
                courage.lose(level, 62.0f, from);
            } else {
                courage.lose(level, banner ? 22.0f : mate.distanceToSqr(dead) < 11.0 * 11.0 ? 13.0f : 5.0f, from);
            }
        }
        if (by instanceof LivingEntity victor) {
            for (Mob other : level.getEntitiesOfClass(Mob.class, dead.getBoundingBox().inflate(16.0, 8.0, 16.0), m -> m instanceof Brave && m.isAlive() && mates(victor, m))) {
                ((Brave) other).courage().gain(captain ? 30.0f : 7.0f);
            }
        }
    }

    /** Ein schwerer Treffer nimmt Mut. */
    public void wounded(ServerLevel level, float amount, @Nullable Entity by) {
        float share = amount / Math.max(1.0f, this.me.getMaxHealth());
        if (share > 0.16f) {
            this.lose(level, 6.0f + 26.0f * Math.min(0.6f, share), by == null ? null : by.position());
        }
    }

    /** Seine Leute sehen, wie es ihm geht. */
    public static void shake(ServerLevel level, Mob center, double radius, float amount) {
        for (Mob mate : around(level, center, radius)) {
            ((Brave) mate).courage().lose(level, amount, center.position());
        }
    }

    /** Alle in seiner Nähe geben auf und laufen. */
    public static void rout(ServerLevel level, Mob center, double radius) {
        for (Mob mate : around(level, center, radius)) {
            Courage courage = ((Brave) mate).courage();
            if (courage.feels()) {
                courage.leaderless = true;
                courage.value = 0.0f;
                if (!courage.panics()) {
                    courage.threat = center.position();
                    courage.panic(level, 160 + mate.getRandom().nextInt(80));
                }
            }
        }
    }

    /** Ein Knall, ein Einschlag: Wer nahe steht, verliert Mut – außer dem, der ihn verursacht hat, und seinen Leuten. */
    public static void shock(ServerLevel level, Vec3 at, double radius, float amount, @Nullable Entity causing) {
        LivingEntity by = causing instanceof LivingEntity living ? living : null;
        CaptainMind.bang(level, at, radius * 1.6, by);
        for (Mob man : level.getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(radius), m -> m instanceof Brave && m.isAlive() && (by == null || m != by && !mates(by, m)))) {
            double off = Math.sqrt(man.distanceToSqr(at));
            if (off < radius) {
                ((Brave) man).courage().lose(level, amount * (float) (1.0 - 0.6 * off / radius), at);
            }
        }
    }

    /** Wann er zuletzt auf den Ruf seines Herrn gehört hat: Zu oft hintereinander wirkt er nicht. */
    private long rallied = Long.MIN_VALUE / 2;

    /** Der Herr ruft seine Leute: Wer gerade den Mut verliert oder schon läuft, fasst sich wieder. Gibt zurück, bei wie vielen es geholfen hat. */
    public static int rally(ServerLevel level, net.minecraft.world.entity.player.Player lord, double radius, float amount) {
        int count = 0;
        long now = level.getGameTime();
        for (SoldierEntity soldier : level.getEntitiesOfClass(SoldierEntity.class, lord.getBoundingBox().inflate(radius, 12.0, radius), s -> s.isAlive() && mates(lord, s))) {
            Courage courage = soldier.courage();
            boolean ran = courage.panics();
            if (now - courage.rallied < 300 || !ran && courage.value() > courage.limit() * 0.6f) {
                continue;
            }
            courage.rallied = now;
            courage.gain(amount);
            if (ran) {
                courage.calm();
            }
            count++;
        }
        return count;
    }

    /** Die Kriegstrommel ({@link WarDrumBlock}): Wer sie hört und zu {@code lord} gehört, fasst Mut, weicht eine Weile nicht und läuft schneller. */
    public static int drum(ServerLevel level, net.minecraft.world.entity.player.Player lord, Vec3 at, double radius, int holds) {
        int heard = 0;
        for (SoldierEntity soldier : level.getEntitiesOfClass(SoldierEntity.class, AABB.ofSize(at, radius * 2.0, 24.0, radius * 2.0),
                s -> s.isAlive() && s.position().distanceToSqr(at) < radius * radius && mates(lord, s))) {
            Courage courage = soldier.courage();
            courage.bannered = Math.max(courage.bannered, level.getGameTime() + holds);
            courage.gain(30.0f);
            if (courage.panics()) {
                courage.calm();
            }
            soldier.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, Math.min(holds, 200), 0, true, false));
            heard++;
        }
        return heard;
    }

    @net.neoforged.bus.api.SubscribeEvent
    static void onExplosion(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            shock(level, event.getExplosion().center(), 13.0, 22.0f, event.getExplosion().getIndirectSourceEntity());
        }
    }

    @net.neoforged.bus.api.SubscribeEvent
    static void onLightning(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.LightningBolt bolt && event.getLevel() instanceof ServerLevel level && !event.loadedFromDisk()) {
            shock(level, bolt.position(), 12.0, 18.0f, null);
        }
    }

    /** (für Tests und Vorführungen) */
    public void devSet(float value) {
        this.value = value;
    }
}
