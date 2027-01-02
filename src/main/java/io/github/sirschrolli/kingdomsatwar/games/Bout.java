package io.github.sirschrolli.kingdomsatwar.games;

import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Spiel in der Großen Arena (seit 2.0). Was alle Spiele gemeinsam haben: Wer mitmacht, kann nicht sterben (wer fällt, dem schenkt die Menge das Leben), und die Menge sieht zu. Ihre
 * <b>Gunst</b> gewinnt, wer abwechselnd zuschlägt, ausweicht und abwehrt; wer davonläuft, verliert sie. Ist sie ganz auf seiner Seite, fliegen Blumen, Brot und Münzen in den Sand.
 */
public abstract class Bout {
    /** Unter so viel Leben ist einer besiegt. */
    static final float SPENT = 3.0f;
    /** So oft am Tag gibt es Preisgeld. */
    static final int PURSES = 6;

    final Arena arena;
    final ServerLevel level;
    /** Wer mitkämpft. */
    final Set<UUID> players = new LinkedHashSet<>();
    int tick;
    private boolean over;
    float favour = 30.0f;
    /** Wann zuletzt etwas geschah, und womit zuletzt getroffen wurde. */
    private int lastHit;
    private String lastMeans = "";
    private int same;
    private int away;

    Bout(Arena arena) {
        this.arena = arena;
        this.level = arena.level;
    }

    /** Es geht los: Die Ränge füllen sich. */
    abstract void opens();

    abstract void step();

    /** Kann er ihn treffen? */
    abstract boolean opposes(GladiatorEntity me, LivingEntity other);

    /** Ein Kämpfer ist am Ende seiner Kraft. */
    abstract void beaten(GladiatorEntity who, LivingEntity by);

    /** Ein Spieler ist gefallen (er lebt noch). */
    abstract void fallen(ServerPlayer player);

    /** Alles wegräumen. */
    abstract void close();

    /** Wird gerade gekämpft? Nur dann zählt die Gunst. */
    abstract boolean fighting();

    /** Hält er sich gerade auf, wo er nicht sein soll? */
    void leaves(ServerPlayer player) {}

    final void tick() {
        this.tick++;
        this.step();
        if (this.fighting()) {
            this.mood();
        }
        this.arena.crowd().favour(this.players.isEmpty() ? -1 : Math.round(this.favour));
    }

    public final boolean over() {
        return this.over;
    }

    final void end() {
        this.over = true;
    }

    final List<ServerPlayer> fighters() {
        List<ServerPlayer> there = new ArrayList<>();
        for (UUID id : this.players) {
            ServerPlayer player = this.level.getServer().getPlayerList().getPlayer(id);
            if (player != null && player.level() == this.level && player.isAlive()) {
                there.add(player);
            }
        }
        return there;
    }

    // =====================================================================================
    // Die Gunst der Menge
    // =====================================================================================

    private void mood() {
        List<ServerPlayer> there = this.fighters();
        if (there.isEmpty()) {
            return;
        }
        int still = this.tick - this.lastHit;
        if (still > 150) {
            this.favour(-0.07f);
        }
        // wer sich an der Mauer herumdrückt, statt zu kämpfen
        boolean flees = there.stream().allMatch(player -> this.nearest(player) > 11.0);
        this.away = flees ? this.away + 1 : 0;
        if (this.away > 70) {
            this.favour(-0.14f);
        }
        if ((this.away > 90 || still > 260) && this.tick % 130 == 0) {
            this.arena.react(CrowdEntity.Mood.BOO, 1.0f);
        }
        if (this.favour >= 99.5f) {
            this.favour = 42.0f;
            this.arena.react(this.level.getRandom().nextBoolean() ? CrowdEntity.Mood.WAVE : CrowdEntity.Mood.STOMP, 1.3f);
            there.forEach(this::shower);
        }
    }

    /** Wie weit der nächste Gegner weg ist. */
    abstract double nearest(ServerPlayer player);

    final void favour(float more) {
        this.favour = Mth.clamp(this.favour + more, 0.0f, 100.0f);
    }

    /** Ein Treffer: einer von ihnen oder einer gegen sie. */
    void landed(LivingEntity by, LivingEntity on, float damage) {
        if (by instanceof ServerPlayer player && this.players.contains(player.getUUID())) {
            // (immer derselbe Hieb langweilt)
            String means = player.getMainHandItem().getItem() + (player.onGround() ? "" : "^") + (player.isSprinting() ? ">" : "");
            this.same = means.equals(this.lastMeans) ? this.same + 1 : 0;
            this.lastMeans = means;
            this.lastHit = this.tick;
            this.favour(Math.max(0.6f, 3.4f - this.same * 0.45f));
            if (damage > on.getMaxHealth() * 0.07f) {
                this.arena.react(CrowdEntity.Mood.CLAP, 0.8f);
            }
        } else if (on instanceof ServerPlayer player && this.players.contains(player.getUUID())) {
            this.lastHit = this.tick;
            this.favour(-1.6f);
            if (player.getHealth() < player.getMaxHealth() * 0.35f) {
                this.arena.react(CrowdEntity.Mood.GASP, 0.9f);
            }
        } else if (damage > on.getMaxHealth() * 0.06f) {
            this.arena.react(CrowdEntity.Mood.CLAP, 0.8f);                                     // (zwei Kämpfer gegeneinander)
        }
    }

    /** Ein Hieb ging ins Leere, weil er ausgewichen ist. */
    void evaded(LivingEntity who) {
        if (this.players.contains(who.getUUID())) {
            this.favour(5.5f);
            this.lastMeans = "";
            this.arena.react(CrowdEntity.Mood.CLAP, 0.7f);
        }
    }

    /** {@code who} hat einen Hieb von {@code by} abgewehrt. */
    void parried(LivingEntity who, LivingEntity by) {
        if (this.players.contains(who.getUUID())) {
            this.favour(9.0f);
            this.lastMeans = "";
            this.arena.react(CrowdEntity.Mood.CHEER, 0.8f);
        } else if (this.players.isEmpty()) {
            this.arena.react(CrowdEntity.Mood.CLAP, 0.6f);
        }
    }

    void shows(GladiatorEntity who) {
        this.arena.react(CrowdEntity.Mood.GASP, 0.7f);
    }

    /** Blumen, Brot und Münzen fliegen von den Rängen. */
    final void shower(ServerPlayer player) {
        RandomSource random = this.level.getRandom();
        List<ItemStack> gifts = new ArrayList<>(Coins.stacks(6 + random.nextInt(7)));
        gifts.add(new ItemStack(Items.BREAD, 1 + random.nextInt(2)));
        gifts.add(new ItemStack(Items.POPPY));
        gifts.add(new ItemStack(random.nextBoolean() ? Items.CORNFLOWER : Items.OXEYE_DAISY));
        if (random.nextInt(4) == 0) {
            gifts.add(new ItemStack(Items.GOLDEN_APPLE));
        }
        for (ItemStack gift : gifts) {
            ArenaPlan.Seat seat = ArenaPlan.seats().get(random.nextInt(Math.max(1, this.arena.crowd().count())));
            Vec3 from = this.arena.at(new Vec3(seat.x(), seat.y() + 1.4, seat.z()));
            Vec3 to = player.position().add((random.nextDouble() - 0.5) * 4.0, 0.0, (random.nextDouble() - 0.5) * 4.0);
            ItemEntity thrown = new ItemEntity(this.level, from.x, from.y, from.z, gift);
            double ticks = 26.0;
            thrown.setDeltaMovement((to.x - from.x) / ticks * 1.28, (to.y - from.y) / ticks + 0.04 * ticks * 0.5 * 1.12, (to.z - from.z) / ticks * 1.28);
            thrown.setPickUpDelay(16);
            this.level.addFreshEntity(thrown);
        }
        player.heal(4.0f);
        this.level.sendParticles(ParticleTypes.CHERRY_LEAVES, player.getX(), player.getY() + 4.5, player.getZ(), 40, 2.4, 1.0, 2.4, 0.02);
        this.level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.3f);
    }

    // =====================================================================================
    // Sieg und Niederlage
    // =====================================================================================

    /** Wer fällt, dem schenkt die Menge das Leben. */
    final void spare(ServerPlayer player) {
        player.setHealth(Math.max(player.getHealth(), player.getMaxHealth() * 0.4f));
        player.clearFire();
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 120, 4, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 3, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false));
        player.sendOverlayMessage(Component.translatable("games.kingdomsatwar.spared").withStyle(ChatFormatting.GOLD));
        this.level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0f, 0.6f);
    }

    /** Preisgeld (nicht öfter als {@link #PURSES}-mal am Tag), dazu Ruhm für die Arena. */
    final int prize(ServerPlayer player, int bronze, int fame) {
        ArenaBook book = ArenaBook.of(this.level.getServer());
        long day = PlayerRealms.day(this.level.getServer());
        ArenaBook.Record record = book.player(player.getUUID());
        int paid = 0;
        if (record.today(day) < PURSES) {
            book.player(this.level.getServer(), player.getUUID(), record.paid(day));
            paid = Math.round(bronze * (0.8f + this.favour * 0.004f));
            Coins.give(player, paid);
        }
        book.famed(this.level.getServer(), this.arena.id, fame);
        return paid;
    }

    static MutableComponent said(String key, Object... with) {
        return Component.translatable("games.kingdomsatwar." + key, with);
    }

    final void overlay(@Nullable ServerPlayer player, Component text) {
        if (player != null) {
            player.sendOverlayMessage(text);
        }
    }

    /** Allen, die zusehen oder kämpfen. */
    final void tell(Component text) {
        for (ServerPlayer player : this.level.players()) {
            if (this.arena.around(player)) {
                player.sendOverlayMessage(text);
            }
        }
    }

    static boolean counts(Player player) {
        return player.isAlive() && !player.isSpectator();
    }
}
