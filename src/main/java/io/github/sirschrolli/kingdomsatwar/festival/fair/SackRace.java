package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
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
 * Sackhüpfen (seit 2.0): vier Bahnen, am Start jeder in einem Sack. Gehen kann man darin nicht, nur springen – und am weitesten kommt, wer im richtigen Takt springt (das rechnet das Spiel des
 * Spielers selbst, {@code client/festival/RevelClient}). Wo kein Spieler steht, hüpft ein Festgast mit.
 */
public final class SackRace extends Game {
    static final int LANES = 4;
    /** So lang ist die Bahn, und so weit liegen zwei Bahnen auseinander. */
    public static final double LENGTH = 12.5;
    static final double LANE = 1.55;
    /** Gemessen von der Mitte des Platzes: wo die Startlinie ist (gehüpft wird nach vorn, auf das Dorf zu). */
    static final double START = -6.4;
    private static final int SIGNUP = 160;
    private static final int COUNT = 60;
    private static final int TIMEOUT = 900;
    /** Ein Hüpfer der Festgäste (Ticks; so lang ist ihre Bewegung „huepft_im_sack“), und von wann bis wann sie dabei in der Luft sind. */
    private static final int HOP = 16;
    private static final double UP = 5.0;
    private static final double DOWN = 11.0;

    enum Phase {OPEN, SIGNUP, COUNT, RUN}

    private static final class Runner {
        final int lane;
        final @Nullable UUID player;
        final @Nullable RevellerEntity guest;
        double way;
        double from;
        double hop;
        long began;
        int place;

        Runner(int lane, @Nullable UUID player, @Nullable RevellerEntity guest) {
            this.lane = lane;
            this.player = player;
            this.guest = guest;
        }
    }

    Phase phase = Phase.OPEN;
    private int timer;
    private long start;
    private int finished;
    private final List<UUID> signed = new ArrayList<>();
    private final List<Runner> runners = new ArrayList<>();

    SackRace(Fair fair, FairPropEntity prop, Ground.Plot plot) {
        super(fair, prop, plot);
    }

    private Vec3 lane(int lane, double way) {
        return this.at((lane - (LANES - 1) / 2.0) * LANE, START + way);
    }

    @Override
    void click(ServerLevel level, ServerPlayer player) {
        if (this.phase == Phase.COUNT || this.phase == Phase.RUN) {
            player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.sacks.busy").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (this.signed.contains(player.getUUID())) {
            this.timer = 1;                                                                    // (noch einmal anklicken: gleich los)
            return;
        }
        if (this.signed.size() >= LANES) {
            player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.sacks.full").withStyle(ChatFormatting.GRAY));
            return;
        }
        this.signed.add(player.getUUID());
        if (this.phase == Phase.OPEN) {
            this.phase = Phase.SIGNUP;
            this.timer = SIGNUP;
        }
        level.playSound(null, this.prop, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1.0f, 0.8f);
        player.sendSystemMessage(Component.translatable("fair.kingdomsatwar.sacks.signed").withStyle(ChatFormatting.GOLD));
    }

    @Override
    void tick(ServerLevel level) {
        switch (this.phase) {
            case OPEN -> {
                for (int i = 0; i < this.people.size(); i++) {
                    RevellerEntity who = this.people.get(i);
                    if (level.getRandom().nextInt(400) == 0) {
                        who.send(this.at((i - 1) * 1.7 + level.getRandom().nextDouble() - 0.5, START - 1.9 - level.getRandom().nextDouble() * 0.6), 0.4);
                    }
                }
            }
            case SIGNUP -> {
                this.signed.removeIf(id -> !(level.getPlayerByUUID(id) instanceof ServerPlayer player) || !player.isAlive() || player.position().distanceTo(this.plot.at()) > 24.0);
                if (this.signed.isEmpty()) {
                    this.phase = Phase.OPEN;
                } else if (--this.timer <= 0) {
                    this.line(level);
                } else if (this.timer % 20 == 0 && this.timer <= 100) {
                    this.tell(level, Component.translatable("fair.kingdomsatwar.sacks.soon", this.timer / 20).withStyle(ChatFormatting.GOLD));
                }
            }
            case COUNT -> this.count(level);
            case RUN -> this.run(level);
        }
        if (this.phase != Phase.OPEN && level.getGameTime() % 15 == 2) {
            this.clear(level);
        }
    }

    private void tell(ServerLevel level, Component text) {
        for (UUID id : this.signed) {
            if (level.getPlayerByUUID(id) instanceof ServerPlayer player) {
                player.sendOverlayMessage(text);
            }
        }
    }

    /** Alle stellen sich auf: erst die Spieler, in die freien Bahnen Festgäste. */
    private void line(ServerLevel level) {
        this.phase = Phase.COUNT;
        this.timer = COUNT;
        this.finished = 0;
        this.start = level.getGameTime() + COUNT;
        this.runners.clear();
        Vec3 ahead = Revel.ahead(this.plot.turn());
        float yaw = yaw(ahead);
        int[] order = {1, 2, 0, 3};
        for (int i = 0; i < LANES; i++) {
            int lane = order[i];
            Vec3 at = this.lane(lane, 0.0);
            if (i < this.signed.size() && level.getPlayerByUUID(this.signed.get(i)) instanceof ServerPlayer player) {
                player.stopRiding();
                player.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, 8.0f, true);
                player.setDeltaMovement(Vec3.ZERO);
                player.setData(Fairground.REVEL, new Revel(Revel.Kind.SACK, this.start, at, (float) LENGTH, this.plot.turn(), LANES));
                this.runners.add(new Runner(lane, player.getUUID(), null));
            } else if (i - this.signed.size() < this.people.size()) {
                RevellerEntity who = this.people.get(Math.max(0, i - this.signed.size()));
                who.led(true);
                who.tool("wt_sack");
                who.loop("huepft_im_sack", -1L);
                who.lead(at, yaw);
                Runner runner = new Runner(lane, null, who);
                runner.began = this.start + level.getRandom().nextInt(5);
                this.runners.add(runner);
            }
        }
    }

    private void count(ServerLevel level) {
        this.timer--;
        if (this.timer % 20 == 0) {
            int left = this.timer / 20;
            this.tell(level, left > 0 ? Component.literal(String.valueOf(left)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD) : Component.translatable("fair.kingdomsatwar.sacks.go").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            level.playSound(null, this.prop, left > 0 ? SoundEvents.NOTE_BLOCK_HAT.value() : SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.4f, left > 0 ? 0.9f : 1.4f);
        }
        if (this.timer <= 0) {
            this.phase = Phase.RUN;
            this.timer = 0;
        }
    }

    /** Wer auf der Bahn herumsteht, geht zur Seite. */
    private void clear(ServerLevel level) {
        Vec3 ahead = Revel.ahead(this.plot.turn());
        net.minecraft.world.phys.AABB lanes = this.plot.box(FairProp.SACKS.width + 0.6, FairProp.SACKS.depth);
        for (net.minecraft.world.entity.Mob mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, lanes, who -> who instanceof io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk
                && !(who instanceof RevellerEntity) && who.isAlive() && !who.isPassenger())) {
            Vec3 from = mob.position().subtract(this.plot.at());
            double side = -ahead.z * from.x + ahead.x * from.z;
            Vec3 out = mob.position().add(new Vec3(-ahead.z, 0.0, ahead.x).scale(Math.copySign(FairProp.SACKS.width / 2.0 + 1.6 - Math.abs(side), side)));
            mob.getNavigation().moveTo(out.x, out.y, out.z, 0.75);
        }
    }

    private void run(ServerLevel level) {
        this.timer++;
        long now = level.getGameTime();
        Vec3 ahead = Revel.ahead(this.plot.turn());
        RandomSource random = level.getRandom();
        for (Runner runner : this.runners) {
            if (runner.place > 0) {
                continue;
            }
            if (runner.guest != null) {
                this.hop(level, runner, now, random);
            } else if (level.getPlayerByUUID(runner.player) instanceof ServerPlayer player && player.isAlive() && !player.isShiftKeyDown()) {
                runner.way = player.position().subtract(this.lane(runner.lane, 0.0)).dot(ahead);
                if (player.position().distanceTo(this.lane(runner.lane, runner.way)) > 3.5 || runner.way > LENGTH + 2.5) {
                    this.out(level, runner);                                                   // (so weit hüpft niemand: Er hat sich woandershin gezaubert)
                    continue;
                }
            } else {
                this.out(level, runner);
                continue;
            }
            if (runner.way >= LENGTH) {
                runner.place = ++this.finished;
                this.arrived(level, runner);
            }
        }
        boolean players = this.runners.stream().anyMatch(r -> r.player != null && r.place == 0);
        if (!players || this.timer > TIMEOUT) {
            this.end(level);
        }
    }

    /** Ein Festgast hüpft: mal weit, mal kurz, und manchmal verheddert er sich. */
    private void hop(ServerLevel level, Runner runner, long now, RandomSource random) {
        long t = now - runner.began;
        if (t < 0) {
            return;
        }
        if (t >= HOP || runner.hop == 0.0) {
            runner.way = runner.from + runner.hop;
            runner.from = runner.way;
            runner.hop = 0.95 + random.nextDouble() * 0.45;
            runner.began = now;
            if (random.nextInt(9) == 0) {
                runner.began = now + 12 + random.nextInt(16);                                  // (verheddert)
                level.sendParticles(ParticleTypes.POOF, runner.guest.getX(), runner.guest.getY() + 0.2, runner.guest.getZ(), 4, 0.2, 0.05, 0.2, 0.01);
                runner.guest.loop("huepft_im_sack", -1L);
                return;
            }
            runner.guest.loop("huepft_im_sack", now);
            level.playSound(null, runner.guest, SoundEvents.WOOL_STEP, SoundSource.NEUTRAL, 0.7f, 0.9f + random.nextFloat() * 0.2f);
            t = 0;
        }
        double u = Mth.clamp((t - UP) / (DOWN - UP), 0.0, 1.0);
        runner.way = runner.from + runner.hop * u;
        runner.guest.lead(this.lane(runner.lane, runner.way), yaw(Revel.ahead(this.plot.turn())));
    }

    private void arrived(ServerLevel level, Runner runner) {
        Vec3 at = this.lane(runner.lane, LENGTH);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y + 1.0, at.z, 10, 0.4, 0.5, 0.4, 0.02);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.2f, runner.place == 1 ? 1.6f : 1.0f);
        if (runner.guest != null) {
            runner.guest.loop("jubelt", level.getGameTime());
            return;
        }
        if (level.getPlayerByUUID(runner.player) instanceof ServerPlayer player) {
            player.setData(Fairground.REVEL, Revel.NONE);
            int place = runner.place;
            player.sendSystemMessage(Component.translatable("fair.kingdomsatwar.sacks.place", place, this.runners.size(), String.format(java.util.Locale.ROOT, "%.1f", this.timer / 20.0))
                    .withStyle(place == 1 ? ChatFormatting.GOLD : ChatFormatting.YELLOW));
            if (place == 1) {
                this.fair.cheer(level);
                this.fair.prize(player, FairProp.SACKS);
            }
        }
    }

    private void out(ServerLevel level, Runner runner) {
        runner.place = LANES + 1;
        if (runner.player != null && level.getPlayerByUUID(runner.player) instanceof ServerPlayer player) {
            player.setData(Fairground.REVEL, Revel.NONE);
            player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.sacks.out").withStyle(ChatFormatting.GRAY));
        }
    }

    private void end(ServerLevel level) {
        for (Runner runner : this.runners) {
            if (runner.player != null && level.getPlayerByUUID(runner.player) instanceof ServerPlayer player && Revel.of(player).is(Revel.Kind.SACK)) {
                player.setData(Fairground.REVEL, Revel.NONE);
            }
            if (runner.guest != null) {
                runner.guest.loop("", 0L);
                runner.guest.tool("");
                runner.guest.led(false);
                runner.guest.send(this.at((this.people.indexOf(runner.guest) - 1) * 1.7, START - 2.0), 0.45);
            }
        }
        this.runners.clear();
        this.signed.clear();
        this.phase = Phase.OPEN;
    }

    @Override
    void over(ServerLevel level) {
        this.end(level);
    }

    /** Wie weit die Läufer sind (Spieler zuerst), für Prüfungen. */
    List<Double> ways() {
        return this.runners.stream().map(r -> r.way).toList();
    }
}
