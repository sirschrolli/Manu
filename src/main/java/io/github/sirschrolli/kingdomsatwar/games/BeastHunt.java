package io.github.sirschrolli.kingdomsatwar.games;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.Bear;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Bestienhatz (seit 2.0): fünf Runden, jede kommt aus dem Zwinger – Wölfe, Wildschweine, Bären, Spinnen und zuletzt ein Ungeheuer. Alle, die auf dem Sand stehen, wenn das Gitter
 * fällt, kämpfen zusammen. Zwischen zwei Runden ist Zeit zum Atemholen.
 */
public final class BeastHunt extends Bout {
    /** An diesem Zeichen erkennt man die Bestien der Arena: Sie lassen nichts fallen und überleben keinen Neustart. */
    public static final String MARK = "kaw_arena_beast";
    public static final int ROUNDS = 5;
    private static final int WAITS = 1_800;
    /** So lange (Ticks) ist zwischen zwei Runden Ruhe. */
    private static final int BREATH = 130;

    private enum Phase {
        CALLED, CALM, RELEASED, ENDS
    }

    private final UUID caller;
    private final List<Mob> beasts = new ArrayList<>();
    private Phase phase = Phase.CALLED;
    private int since;
    private int round;

    BeastHunt(Arena arena, ServerPlayer caller) {
        super(arena);
        this.caller = caller.getUUID();
    }

    @Override
    void opens() {
        this.tell(said("hunt.enter").withStyle(ChatFormatting.GOLD));
    }

    private void phase(Phase phase) {
        this.phase = phase;
        this.since = 0;
    }

    public int round() {
        return this.round;
    }

    public List<Mob> beasts() {
        return this.beasts;
    }

    @Override
    boolean fighting() {
        return this.phase == Phase.RELEASED;
    }

    @Override
    void step() {
        this.since++;
        switch (this.phase) {
            case CALLED -> this.gather();
            case CALM -> {
                if (this.alone()) {
                    return;
                }
                if (this.since == BREATH - 40) {
                    this.release();
                }
                if (this.since >= BREATH) {
                    this.arena.den(true);
                    this.arena.gong();
                    this.phase(Phase.RELEASED);
                }
            }
            case RELEASED -> this.fight();
            case ENDS -> {
                if (this.since == 50) {
                    this.arena.react(CrowdEntity.Mood.WAVE, 1.0f);
                    this.arena.gate(true);
                }
                if (this.since > 170) {
                    this.end();
                }
            }
        }
    }

    /** Wer auf dem Sand steht, macht mit. */
    private void gather() {
        ServerPlayer caller = this.level.getServer().getPlayerList().getPlayer(this.caller);
        if (caller == null || this.since > WAITS) {
            this.end();
            return;
        }
        if (caller.level() == this.level && this.arena.onSand(caller) && this.arena.local(caller.position()).z > -9.0) {
            this.players.add(this.caller);
            for (ServerPlayer player : this.level.players()) {
                if (counts(player) && this.arena.onSand(player)) {
                    this.players.add(player.getUUID());
                }
            }
            this.arena.gate(false);
            this.arena.react(CrowdEntity.Mood.CHEER, 1.1f);
            this.arena.crowd().watch(caller);
            this.round = 1;
            this.announce();
            this.phase(Phase.CALM);
        } else if (this.since % 60 == 0) {
            this.overlay(caller, said("hunt.enter").withStyle(ChatFormatting.GOLD));
        }
    }

    private void announce() {
        this.fighters().forEach(player -> this.overlay(player, said("hunt.round", this.round, ROUNDS, said("hunt.beast." + this.round)).withStyle(ChatFormatting.GOLD)));
    }

    /** Keiner mehr da? Dann ist es aus. */
    private boolean alone() {
        if (!this.fighters().isEmpty()) {
            return false;
        }
        this.scatter();
        this.phase(Phase.ENDS);
        return true;
    }

    /** Die Bestien dieser Runde stehen im Zwinger bereit. */
    private void release() {
        int extra = Math.max(0, this.players.size() - 1);
        switch (this.round) {
            case 1 -> this.call(ModEntities.WOLF.get(), 5 + extra * 2, 22.0, 5.0, 1.0f);
            case 2 -> {
                this.call(ModEntities.WILD_BOAR.get(), 4 + extra, 34.0, 7.0, 1.1f);
                this.call(ModEntities.WOLF.get(), 2, 24.0, 6.0, 1.0f);
            }
            case 3 -> this.call(ModEntities.BEAR.get(), 3 + extra, 60.0, 10.0, 1.05f);
            case 4 -> {
                this.call(ModEntities.SPIDER.get(), 5 + extra * 2, 30.0, 7.0, 1.0f);
                this.call(ModEntities.CAVE_SPIDER.get(), 4, 18.0, 5.0, 1.0f);
            }
            default -> {
                boolean troll = this.level.getRandom().nextBoolean();
                this.call(troll ? ModEntities.CAVE_TROLL.get() : ModEntities.LINDWORM.get(), 1, 320.0 + 160.0 * extra, 15.0, troll ? 1.0f : 1.15f);
                this.call(ModEntities.WOLF.get(), 2 + extra, 26.0, 6.0, 1.0f);
            }
        }
    }

    private void call(EntityType<? extends Mob> type, int count, double health, double damage, float size) {
        for (int i = 0; i < count; i++) {
            Mob beast = type.create(this.level, EntitySpawnReason.EVENT);
            if (beast == null) {
                continue;
            }
            double x = Mth.lerp(count == 1 ? 0.5 : i / (count - 1.0), -2.6, 2.6);
            Vec3 at = this.arena.at(new Vec3(x, 0.05, 13.4 + (i % 2) * 1.7));
            float yaw = this.arena.yaw(180.0f);
            beast.addTag(MARK);
            if (beast instanceof Bear bear) {
                bear.setBreed(i % 3 == 2 ? Bear.Breed.SCHWARZ : Bear.Breed.BRAUN);             // (Eisbären wären von weit her)
            }
            beast.snapTo(at.x, at.y, at.z, yaw, 0.0f);
            beast.setYBodyRot(yaw);
            beast.setYHeadRot(yaw);
            beast.setPersistenceRequired();
            set(beast, Attributes.MAX_HEALTH, health);
            set(beast, Attributes.ATTACK_DAMAGE, damage);
            set(beast, Attributes.FOLLOW_RANGE, 48.0);
            if (size != 1.0f) {
                set(beast, Attributes.SCALE, size);
            }
            beast.setHealth(beast.getMaxHealth());
            this.level.addFreshEntity(beast);
            this.beasts.add(beast);
        }
    }

    private static void set(Mob beast, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double value) {
        var instance = beast.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    /** Wer noch im Zwinger steht, kommt heraus: erst vor die Öffnung, dann hindurch (die Großen verkeilen sich dort sonst). */
    private void out(Mob beast) {
        Vec3 at = this.arena.local(beast.position());
        if (at.z < 10.2 || Math.abs(at.x) > 5.5 || at.y > 3.0) {
            return;
        }
        Vec3 to = this.arena.at(new Vec3(0.0, 0.0, Math.abs(at.x) > 0.7 && at.z > 12.4 ? 12.6 : 7.5));
        Vec3 way = to.subtract(beast.position()).multiply(1.0, 0.0, 1.0);
        if (way.lengthSqr() > 0.01) {
            way = way.normalize().scale(0.045);
            beast.setDeltaMovement(beast.getDeltaMovement().add(way.x, 0.0, way.z));
        }
        if (this.since % 10 == 0) {
            beast.getNavigation().moveTo(to.x, to.y, to.z, 1.1);
        }
    }

    /** Was sonst noch über den Sand läuft (die Brut einer Spinne, ein Untoter, der sich verirrt hat), gehört jetzt dazu. */
    private void adopt() {
        for (Mob mob : this.level.getEntitiesOfClass(Mob.class, AABB.ofSize(this.arena.at(new Vec3(0.0, 3.0, 0.0)), 36.0, 10.0, 36.0),
                mob -> mob instanceof Enemy && mob.isAlive() && mob.getMaxHealth() < 60.0f && !mob.entityTags().contains(MARK) && this.arena.onSand(mob))) {
            mob.addTag(MARK);
            this.beasts.add(mob);
        }
    }

    private void fight() {
        if (this.alone()) {
            return;
        }
        List<ServerPlayer> there = this.fighters();
        if (this.since % 10 == 5) {
            this.adopt();
        }
        if (this.since > 14 && this.since < 300) {
            this.beasts.forEach(this::out);
        }
        this.beasts.removeIf(beast -> beast.isRemoved() || !beast.isAlive());
        if (this.since % 10 == 0) {
            for (Mob beast : this.beasts) {
                LivingEntity target = beast.getTarget();
                if (target == null || !target.isAlive() || !this.players.contains(target.getUUID())) {
                    beast.setTarget(nearest(there, beast));
                }
                if (!this.arena.onSand(beast) && this.since > 160) {
                    Vec3 at = this.arena.local(beast.position());
                    if (at.z < 10.0 || at.y > 3.5) {                                          // (auf den Rängen hat keine Bestie etwas zu suchen)
                        Vec3 back = this.arena.at(new Vec3(0.0, 0.1, 6.0));
                        beast.snapTo(back.x, back.y, back.z, beast.getYRot(), 0.0f);
                    }
                }
            }
            this.arena.crowd().watch(there.get(this.since / 80 % there.size()));
        }
        if (this.since == 120) {
            this.arena.den(false);
        }
        if (this.beasts.isEmpty() && this.since > 10) {
            this.won(there);
        } else if (this.since > 20 * 60 * 5) {
            this.arena.react(CrowdEntity.Mood.BOO, 1.0f);
            this.scatter();
            this.phase(Phase.ENDS);
        }
    }

    private static ServerPlayer nearest(List<ServerPlayer> there, Mob beast) {
        ServerPlayer best = there.getFirst();
        for (ServerPlayer player : there) {
            if (player.distanceToSqr(beast) < best.distanceToSqr(beast)) {
                best = player;
            }
        }
        return best;
    }

    private void won(List<ServerPlayer> there) {
        this.arena.den(false);
        this.arena.react(CrowdEntity.Mood.CHEER, 1.3f);
        ArenaBook book = ArenaBook.of(this.level.getServer());
        for (ServerPlayer player : there) {
            book.player(this.level.getServer(), player.getUUID(), book.player(player.getUUID()).hunted(this.round));
        }
        if (this.round < ROUNDS) {
            this.round++;
            there.forEach(player -> player.heal(6.0f));
            this.announce();
            this.phase(Phase.CALM);
            return;
        }
        for (ServerPlayer player : there) {
            int paid = this.prize(player, 90, 3);
            this.shower(player);
            this.overlay(player, (paid > 0 ? said("hunt.won", Coins.format(paid)) : said("hunt.won.fame")).withStyle(ChatFormatting.GOLD));
            Achievements.grant(player, "kingdoms/arena_hunt");
        }
        this.phase(Phase.ENDS);
    }

    private void scatter() {
        this.beasts.forEach(Mob::discard);
        this.beasts.clear();
    }

    @Override
    boolean opposes(GladiatorEntity me, LivingEntity other) {
        return false;
    }

    @Override
    double nearest(ServerPlayer player) {
        double best = 99.0;
        for (Mob beast : this.beasts) {
            best = Math.min(best, beast.distanceTo(player));
        }
        return this.beasts.isEmpty() ? 0.0 : best;
    }

    @Override
    void beaten(GladiatorEntity who, LivingEntity by) {}

    /** Wer fällt, scheidet aus (er geht durch das Tor hinaus); kämpft niemand mehr, sind die Bestien die Sieger. */
    @Override
    void fallen(ServerPlayer player) {
        if (this.phase != Phase.RELEASED && this.phase != Phase.CALM) {
            return;
        }
        this.spare(player);
        this.players.remove(player.getUUID());
        Vec3 out = this.arena.at(new Vec3(0.0, 0.1, -14.0));
        player.teleportTo(out.x, out.y, out.z);
        this.arena.react(CrowdEntity.Mood.GASP, 1.2f);
        if (this.players.isEmpty()) {
            int paid = this.round > 1 ? this.prize(player, 12 * (this.round - 1), 1) : 0;
            Component text = paid > 0 ? said("hunt.lost.paid", this.round, Coins.format(paid)) : said("hunt.lost", this.round);
            this.overlay(player, text);
            this.scatter();
            this.arena.den(false);
            this.phase(Phase.ENDS);
        }
    }

    @Override
    void close() {
        this.scatter();
    }

    /** Gehört diese Bestie zu einer Hatz, in der dieser Spieler mitmacht? */
    static boolean hunts(@Nullable LivingEntity beast, Player player) {
        return beast != null && beast.entityTags().contains(MARK);
    }
}
