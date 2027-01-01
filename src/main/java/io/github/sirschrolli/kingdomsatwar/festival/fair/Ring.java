package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Der Reigen (seit 2.0): Acht Festgäste stehen herum, schwatzen und trinken, bis die Spielleute aufspielen; dann fassen sie sich an den Händen und tanzen ({@link Choreography}). Wer einen von
 * ihnen anklickt, tanzt beim nächsten Mal mit – dafür setzt einer der Gäste aus. Schleichen genügt, um aufzuhören.
 */
final class Ring {
    static final int DANCERS = 8;
    /** Bis zum nächsten Tanz (Ticks), und wie lange höchstens gewartet wird, bis alle stehen. */
    private static final int PAUSE = 420;
    private static final int PATIENCE = 260;
    /** Ab diesem Schlag darf niemand mehr einsteigen, und so viel muss man mitgetanzt haben, damit es zählt. */
    private static final int LATE = 120;
    private static final int ENOUGH = 90;
    /** So nah muss jemand sein, damit sie aufspielen (die Musik trägt gut doppelt so weit: Wer sie hört, hört sie von Anfang an). */
    private static final double NEAR = 24.0;
    /** So weit weg schaut man noch zu. */
    public static final double WATCH = 9.0;

    enum Phase {REST, CALL, DANCE}

    final Vec3 center;
    final double radius = Choreography.radius(DANCERS);
    final List<RevellerEntity> dancers = new ArrayList<>();
    final List<RevellerEntity> minstrels = new ArrayList<>();
    /** Wer an welcher Stelle statt eines Festgasts tanzt, und seit welchem Schlag. */
    final @Nullable UUID[] guests = new UUID[DANCERS];
    private final double[] joined = new double[DANCERS];
    /** Wer beim nächsten Tanz dabei sein will. */
    private final Set<UUID> eager = new HashSet<>();
    Phase phase = Phase.REST;
    private int timer = 120;
    private long since;

    Ring(Vec3 center) {
        this.center = center;
    }

    private double beat(ServerLevel level) {
        return Choreography.beat(level.getGameTime() - this.since);
    }

    void tick(ServerLevel level) {
        switch (this.phase) {
            case REST -> this.rest(level);
            case CALL -> this.call(level);
            case DANCE -> this.dance(level);
        }
    }

    // ---------------------------------------------------------------- herumstehen

    private void rest(ServerLevel level) {
        RandomSource random = level.getRandom();
        for (RevellerEntity who : this.dancers) {
            if (random.nextInt(360) == 0 && who.there(1.2)) {
                this.stroll(level, who);
            }
        }
        if (--this.timer <= 0 && level.getNearestPlayer(this.center.x, this.center.y, this.center.z, NEAR, false) != null) {
            this.phase = Phase.CALL;
            this.timer = 0;
            for (int i = 0; i < this.dancers.size(); i++) {
                RevellerEntity who = this.dancers.get(i);
                who.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                who.send(Choreography.spot(this.center, this.radius, i, DANCERS, 0.0), 0.55);
            }
            for (ServerPlayer player : level.players()) {
                if (this.eager.contains(player.getUUID())) {
                    player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.dance.soon").withStyle(ChatFormatting.GOLD));
                }
            }
        }
    }

    /** Er schlendert woandershin, manchmal mit einem Krug in der Hand. */
    void stroll(ServerLevel level, RevellerEntity who) {
        RandomSource random = level.getRandom();
        for (int tries = 0; tries < 6; tries++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double r = this.radius + 1.6 + random.nextDouble() * 3.6;
            Vec3 at = io.github.sirschrolli.kingdomsatwar.court.Court.ground(level, this.center.add(Math.cos(a) * r, 0.0, Math.sin(a) * r), 2);
            if (at != null) {
                who.send(at, 0.42);
                who.setItemInHand(InteractionHand.MAIN_HAND, random.nextInt(3) == 0 ? new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.ModItems.ALE.get()) : ItemStack.EMPTY);
                return;
            }
        }
    }

    // ---------------------------------------------------------------- aufstellen

    private void call(ServerLevel level) {
        this.timer++;
        boolean ready = this.dancers.stream().allMatch(who -> who.there(0.9));
        for (RevellerEntity who : this.dancers) {
            if (who.there(0.9)) {
                who.face(this.center.add(0.0, 1.5, 0.0));
            }
        }
        if (ready && this.timer > 40 || this.timer > PATIENCE) {
            this.start(level);
        }
    }

    void start(ServerLevel level) {
        this.phase = Phase.DANCE;
        this.since = level.getGameTime();
        level.playSound(null, this.center.x, this.center.y + 1.0, this.center.z, Fairground.DANCE_MUSIC.get(), SoundSource.RECORDS, 3.0f, 1.0f);
        for (RevellerEntity who : this.dancers) {
            who.led(true);
            who.loop(RevellerEntity.DANCE, this.since);
        }
        for (RevellerEntity who : this.minstrels) {
            who.loop(who.part, this.since);
        }
        for (UUID id : this.eager) {
            if (level.getPlayerByUUID(id) instanceof ServerPlayer player && player.position().distanceTo(this.center) < 16.0) {
                this.enter(level, player);
            }
        }
        this.eager.clear();
    }

    // ---------------------------------------------------------------- tanzen

    private void dance(ServerLevel level) {
        double beat = this.beat(level);
        if (beat >= Choreography.BEATS) {
            this.finish(level, true);
            return;
        }
        for (int i = 0; i < this.dancers.size(); i++) {
            RevellerEntity who = this.dancers.get(i);
            if (this.guests[i] != null) {
                if (level.getPlayerByUUID(this.guests[i]) instanceof ServerPlayer player && player.isAlive() && !player.isShiftKeyDown()
                        && player.position().distanceTo(Choreography.spot(this.center, this.radius, i, DANCERS, beat)) < 6.0) {
                    if (who.there(1.2)) {
                        who.face(this.center.add(0.0, 1.5, 0.0));                              // (er setzt aus und klatscht)
                    }
                    continue;
                }
                this.leave(level, i, beat);
                continue;
            }
            if (who.loop().equals(RevellerEntity.DANCE)) {
                who.lead(Choreography.spot(this.center, this.radius, i, DANCERS, beat), Choreography.yaw(this.center, this.radius, i, DANCERS, beat));
            }
        }
        if (level.getGameTime() % 10 == 3) {
            this.aside(level);
        }
        if (level.getGameTime() % 12 == 5 && !this.minstrels.isEmpty()) {
            RevellerEntity who = this.minstrels.get(level.getRandom().nextInt(this.minstrels.size()));
            level.sendParticles(ParticleTypes.NOTE, who.getX(), who.getY() + 2.1, who.getZ(), 0, level.getRandom().nextInt(25) / 24.0, 0.0, 0.0, 1.0);
        }
    }

    /** Die Leute aus dem Dorf machen Platz und schauen zu (und klatschen: {@code client.renderer.ruler.CivilRenderer}). */
    private void aside(ServerLevel level) {
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(this.center, this.center).inflate(WATCH, 3.0, WATCH), who -> who instanceof Townsfolk && !(who instanceof RevellerEntity) && who.isAlive()
                && !who.isSleeping() && !who.isPassenger())) {
            Vec3 from = mob.position().subtract(this.center).multiply(1.0, 0.0, 1.0);
            double far = from.length();
            if (far < this.radius + 0.9) {
                Vec3 out = this.center.add((far < 0.1 ? new Vec3(1.0, 0.0, 0.0) : from.scale(1.0 / far)).scale(this.radius + 2.6));
                mob.getNavigation().moveTo(out.x, out.y, out.z, 0.65);
            } else if (mob.getNavigation().isDone()) {
                mob.getLookControl().setLookAt(this.center.x, this.center.y + 1.3, this.center.z, 20.0f, 20.0f);
            }
        }
    }

    private void finish(ServerLevel level, boolean whole) {
        for (int i = 0; i < DANCERS; i++) {
            if (this.guests[i] == null) {
                continue;
            }
            if (level.getPlayerByUUID(this.guests[i]) instanceof ServerPlayer player) {
                player.setData(Fairground.REVEL, Revel.NONE);
                if (whole && Choreography.BEATS - this.joined[i] >= ENOUGH) {
                    player.addEffect(new MobEffectInstance(MobEffects.SPEED, 3600, 0));
                    player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 3600, 1));
                    player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.dance.done").withStyle(ChatFormatting.GOLD));
                    Achievements.grant(player, "adventure/danced");
                }
            }
            this.guests[i] = null;
        }
        for (RevellerEntity who : this.dancers) {
            who.loop("", 0L);
            who.led(false);
            who.act(level.getRandom().nextBoolean() ? "lacht" : "nickt");
        }
        for (RevellerEntity who : this.minstrels) {
            who.loop("", 0L);
            who.act("verneigt");
        }
        this.phase = Phase.REST;
        this.timer = PAUSE + level.getRandom().nextInt(260);
    }

    // ---------------------------------------------------------------- mittanzen

    boolean dances(ServerPlayer player) {
        for (UUID id : this.guests) {
            if (player.getUUID().equals(id)) {
                return true;
            }
        }
        return false;
    }

    /** Er möchte mittanzen: gleich, wenn gerade getanzt wird, sonst beim nächsten Mal. */
    boolean join(ServerLevel level, ServerPlayer player) {
        if (this.dances(player)) {
            return true;
        }
        if (this.phase == Phase.DANCE && this.beat(level) < LATE) {
            return this.enter(level, player);
        }
        boolean fresh = this.eager.add(player.getUUID());
        if (!fresh) {
            this.eager.remove(player.getUUID());
        }
        player.sendOverlayMessage(Component.translatable(fresh ? "fair.kingdomsatwar.dance.next" : "fair.kingdomsatwar.dance.not").withStyle(ChatFormatting.GOLD));
        if (fresh && this.phase == Phase.REST) {
            this.timer = Math.min(this.timer, 60);                                             // (für einen Gast spielen sie gleich auf)
        }
        return true;
    }

    private boolean enter(ServerLevel level, ServerPlayer player) {
        double beat = this.beat(level);
        int best = -1;
        double near = Double.MAX_VALUE;
        for (int i = 0; i < DANCERS; i++) {
            double far = Choreography.spot(this.center, this.radius, i, DANCERS, beat).distanceToSqr(player.position());
            if (this.guests[i] == null && far < near) {
                near = far;
                best = i;
            }
        }
        if (best < 0) {
            player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.dance.full").withStyle(ChatFormatting.GRAY));
            return false;
        }
        player.stopRiding();
        this.guests[best] = player.getUUID();
        this.joined[best] = beat;
        player.setData(Fairground.REVEL, new Revel(Revel.Kind.DANCE, this.since, this.center, (float) this.radius, best, DANCERS));
        player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.dance.join").withStyle(ChatFormatting.GOLD));
        if (best < this.dancers.size()) {
            // dafür setzt einer aus: Er tritt einen Schritt zurück und klatscht
            RevellerEntity who = this.dancers.get(best);
            who.loop("klatscht", this.since);
            who.led(false);
            Vec3 back = who.position().subtract(this.center).multiply(1.0, 0.0, 1.0).normalize().scale(this.radius + 2.2);
            Vec3 at = io.github.sirschrolli.kingdomsatwar.court.Court.ground(level, this.center.add(back), 2);
            who.send(at == null ? this.center.add(back) : at, 0.5);
        }
        return true;
    }

    private void leave(ServerLevel level, int slot, double beat) {
        UUID id = this.guests[slot];
        this.guests[slot] = null;
        if (id != null && level.getPlayerByUUID(id) instanceof ServerPlayer player) {
            player.setData(Fairground.REVEL, Revel.NONE);
        }
        if (slot < this.dancers.size()) {
            RevellerEntity who = this.dancers.get(slot);
            who.led(true);
            who.loop(RevellerEntity.DANCE, this.since);
            who.lead(Choreography.spot(this.center, this.radius, slot, DANCERS, beat), Choreography.yaw(this.center, this.radius, slot, DANCERS, beat));
        }
    }

    /** Das Fest ist vorbei: Niemand bleibt im Tanz gefangen. */
    void over(ServerLevel level) {
        if (this.phase == Phase.DANCE) {
            this.finish(level, false);
        }
    }

    /** Für Prüfungen und Vorführungen: Es geht sofort los (bei diesem Schlag). */
    void force(ServerLevel level, double beat, ServerPlayer... players) {
        if (this.phase == Phase.DANCE) {
            this.finish(level, false);
        }
        this.eager.clear();
        for (ServerPlayer player : players) {
            this.eager.add(player.getUUID());
        }
        this.start(level);
        this.since = level.getGameTime() - Mth.floor(beat * Choreography.BEAT);
        for (RevellerEntity who : this.dancers) {
            who.loop(RevellerEntity.DANCE, this.since);
        }
        for (RevellerEntity who : this.minstrels) {
            who.loop(who.part, this.since);
        }
        for (int i = 0; i < DANCERS; i++) {
            if (this.guests[i] != null && level.getPlayerByUUID(this.guests[i]) instanceof ServerPlayer player) {
                this.joined[i] = 0.0;
                player.setData(Fairground.REVEL, new Revel(Revel.Kind.DANCE, this.since, this.center, (float) this.radius, i, DANCERS));
            }
        }
    }

    Iterable<? extends Entity> people() {
        List<Entity> all = new ArrayList<>(this.dancers);
        all.addAll(this.minstrels);
        return all;
    }
}
