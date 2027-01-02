package io.github.sirschrolli.kingdomsatwar.games;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Turnier zum Zusehen (seit 2.0): Vier Kämpfer, zwei Halbfinale und ein Finale – einer kommt aus dem Zwinger, einer durch das Tor. Vor jedem Kampf darf jeder, der in der Arena ist, auf
 * einen der beiden setzen; wer auf den Schwächeren setzt, bekommt mehr zurück. (Wer selbst antreten will: {@link Joust}.)
 */
public final class Tourney extends Bout {
    /** So lange (Ticks) werden Wetten angenommen, und so lange dauert ein Kampf höchstens. */
    private static final int BETS = 420;
    private static final int LONGEST = 20 * 100;

    private enum Phase {
        BETS, ENTERS, GREETS, FIGHTS, ENDS
    }

    /** Eine Wette: auf den Ersten oder den Zweiten, und wie viel. */
    record Wager(boolean first, int stake) {}

    private final List<Fighter> left = new ArrayList<>();
    private final List<Fighter> winners = new ArrayList<>();
    private final Map<UUID, Wager> wagers = new HashMap<>();
    private Phase phase = Phase.BETS;
    private int since;
    private int fight;
    private @Nullable GladiatorEntity one;
    private @Nullable GladiatorEntity two;
    private @Nullable GladiatorEntity winner;

    Tourney(Arena arena) {
        super(arena);
        List<Fighter> all = new ArrayList<>(Fighter.LADDER);
        RandomSource random = arena.level.getRandom();
        for (int i = all.size() - 1; i > 0; i--) {
            Collections.swap(all, i, random.nextInt(i + 1));
        }
        this.left.addAll(all.subList(0, 4));
    }

    @Override
    void opens() {
        this.call();
    }

    private void phase(Phase phase) {
        this.phase = phase;
        this.since = 0;
    }

    /** Für Vorführungen: Diese beiden stehen schon auf dem Sand, und es geht sofort los. */
    GladiatorEntity[] match(Fighter first, Fighter second, Vec3 a, Vec3 b) {
        this.left.set(0, first);
        this.left.set(1, second);
        float yaw = (float) Math.toDegrees(Math.atan2(a.x - b.x, b.z - a.z));
        this.one = GladiatorEntity.call(this.level, first, a, yaw, this.arena.id);
        this.two = GladiatorEntity.call(this.level, second, b, yaw + 180.0f, this.arena.id);
        this.one.fight(this.two, false);
        this.two.fight(this.one, false);
        this.phase(Phase.FIGHTS);
        return new GladiatorEntity[] {this.one, this.two};
    }

    Fighter first() {
        return this.fight < 2 ? this.left.get(this.fight * 2) : this.winners.get(0);
    }

    Fighter second() {
        return this.fight < 2 ? this.left.get(this.fight * 2 + 1) : this.winners.get(1);
    }

    boolean bets() {
        return this.phase == Phase.BETS;
    }

    boolean last() {
        return this.fight >= 2;
    }

    /** Wie gut stehen die Aussichten des Ersten (0 bis 1)? Nach ihrer Stelle auf der Leiter. */
    float chance() {
        float a = 3.0f + this.first().rung();
        float b = 3.0f + this.second().rung();
        return a * a / (a * a + b * b);
    }

    /** So viel gibt es für den Einsatz zurück. */
    int pays(Wager wager) {
        float p = wager.first ? this.chance() : 1.0f - this.chance();
        return Math.max(wager.stake + 1, Math.round(wager.stake * 0.94f / p));
    }

    @Nullable Wager wager(UUID player) {
        return this.wagers.get(player);
    }

    /** {@code false}: Es werden keine Wetten mehr angenommen, oder er hat schon gesetzt, oder er hat nicht so viel Geld. */
    boolean bet(ServerPlayer player, boolean first, int stake) {
        if (!this.bets() || this.wagers.containsKey(player.getUUID()) || !Coins.pay(player, stake)) {
            return false;
        }
        this.wagers.put(player.getUUID(), new Wager(first, stake));
        return true;
    }

    private void call() {
        this.phase(Phase.BETS);
        this.tell(said(this.last() ? "tourney.final" : "tourney.semi", Component.translatable(this.first().nameKey()), Component.translatable(this.second().nameKey())).withStyle(ChatFormatting.GOLD));
        for (ServerPlayer player : this.level.players()) {
            if (this.arena.around(player) && counts(player)) {
                ArenaTalk.bets(player, this.arena, this);
            }
        }
    }

    @Override
    boolean fighting() {
        return this.phase == Phase.FIGHTS;
    }

    @Override
    void step() {
        this.since++;
        switch (this.phase) {
            case BETS -> {
                if (this.since % 100 == 0) {
                    this.tell(said("tourney.bets", (BETS - this.since) / 20));
                }
                if (this.since >= BETS) {
                    this.phase(Phase.ENTERS);
                }
            }
            case ENTERS -> this.enter();
            case GREETS -> {
                if (this.one == null || this.two == null) {
                    this.end();
                    return;
                }
                this.one.eyes(this.two.position());
                this.two.eyes(this.one.position());
                if (this.since == 46) {
                    for (GladiatorEntity who : new GladiatorEntity[] {this.one, this.two}) {
                        if (who.fencingTimes().has("gruesst")) {
                            who.act("gruesst");
                        }
                    }
                }
                if (this.since >= 86) {
                    this.arena.gong();
                    // (ein Schaukampf ist kürzer als einer um die Leiter)
                    this.one.setHealth(this.one.getMaxHealth() * 0.75f);
                    this.two.setHealth(this.two.getMaxHealth() * 0.75f);
                    this.one.fight(this.two, true);
                    this.two.fight(this.one, true);
                    this.phase(Phase.FIGHTS);
                }
            }
            case FIGHTS -> {
                if (this.one == null || this.two == null || this.one.isRemoved() || this.two.isRemoved()) {
                    this.end();
                    return;
                }
                if (this.since % 20 == 0) {
                    this.arena.crowd().watch(this.since / 80 % 2 == 0 ? this.one : this.two);
                }
                if (this.since > LONGEST) {                                                    // unentschieden? Dann gewinnt, wer noch mehr Kraft hat
                    boolean first = this.one.getHealth() / this.one.getMaxHealth() >= this.two.getHealth() / this.two.getMaxHealth();
                    this.beaten(first ? this.two : this.one, first ? this.one : this.two);
                }
            }
            case ENDS -> this.ending();
        }
    }

    private void enter() {
        if (this.since == 20) {
            this.one = GladiatorEntity.call(this.level, this.first(), this.arena.at(Arena.DEN), this.arena.yaw(180.0f), this.arena.id);
            this.two = GladiatorEntity.call(this.level, this.second(), this.arena.at(new Vec3(0.0, 0.0, -19.0)), this.arena.yaw(0.0f), this.arena.id);
            this.arena.gate(true);
        }
        if (this.since == 30) {
            this.arena.den(true);
        }
        if (this.since == 50 && this.one != null && this.two != null) {
            this.one.go(this.arena.at(Arena.RIVAL), 0.85);
            this.two.go(this.arena.at(Arena.CHALLENGER), 0.85);
            this.arena.crowd().watch(this.one);
            this.arena.react(CrowdEntity.Mood.CHEER, 1.0f);
        }
        if (this.since > 60 && this.one != null && this.two != null && (this.one.arrived() && this.two.arrived() || this.since > 420)) {
            this.arena.den(false);
            this.arena.gate(false);
            this.one.act("jubelt");
            this.two.act("jubelt");
            this.arena.react(CrowdEntity.Mood.CHEER, 1.1f);
            this.phase(Phase.GREETS);
        }
    }

    @Override
    void beaten(GladiatorEntity who, LivingEntity by) {
        if (this.phase != Phase.FIGHTS || this.one == null || this.two == null) {
            return;
        }
        this.winner = who == this.one ? this.two : this.one;
        this.one.rest();
        this.two.rest();
        who.act("kniet_nieder");
        who.stay("kniet");
        this.winner.act("jubelt");
        this.winners.add(this.winner.who());
        this.arena.crowd().watch(this.winner);
        this.arena.react(CrowdEntity.Mood.CHEER, 1.4f);
        boolean first = this.winner == this.one;
        for (Map.Entry<UUID, Wager> entry : this.wagers.entrySet()) {
            ServerPlayer player = this.level.getServer().getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            if (entry.getValue().first == first) {
                int paid = this.pays(entry.getValue());
                Coins.give(player, paid);
                this.overlay(player, said("tourney.right", Component.translatable(this.winner.who().nameKey()), Coins.format(paid)).withStyle(ChatFormatting.GOLD));
                Achievements.grant(player, "kingdoms/arena_bet");
            } else {
                this.overlay(player, said("tourney.wrong", Component.translatable(this.winner.who().nameKey())));
            }
        }
        this.wagers.clear();
        this.phase(Phase.ENDS);
    }

    private void ending() {
        if (this.one == null || this.two == null || this.winner == null) {
            this.end();
            return;
        }
        GladiatorEntity loser = this.winner == this.one ? this.two : this.one;
        if (this.since == 70) {
            this.arena.react(CrowdEntity.Mood.WAVE, 1.0f);
            loser.stay("");
            loser.act("steht_auf");
            this.arena.den(true);
            this.arena.gate(true);
        }
        if (this.since == 104) {
            this.one.go(this.arena.at(Arena.DEN), 0.8);
            this.two.go(this.arena.at(new Vec3(0.0, 0.0, -19.0)), 0.8);
        }
        if (this.since > 110 && (this.one.arrived() && this.two.arrived() || this.since > 420)) {
            this.one.discard();
            this.two.discard();
            this.one = this.two = null;
            if (this.last()) {
                ArenaBook.of(this.level.getServer()).famed(this.level.getServer(), this.arena.id, 3);
                this.end();
                return;
            }
            this.fight++;
            this.arena.den(false);
            this.call();
        }
    }

    @Override
    boolean opposes(GladiatorEntity me, LivingEntity other) {
        return this.phase == Phase.FIGHTS && (me == this.one && other == this.two || me == this.two && other == this.one);
    }

    @Override
    double nearest(ServerPlayer player) {
        return 0.0;
    }

    @Override
    void fallen(ServerPlayer player) {}

    @Override
    void close() {
        for (GladiatorEntity who : new GladiatorEntity[] {this.one, this.two}) {
            if (who != null) {
                who.discard();
            }
        }
        // (wer gesetzt hat und um den Kampf gebracht wurde, bekommt sein Geld zurück)
        this.wagers.forEach((id, wager) -> {
            ServerPlayer player = this.level.getServer().getPlayerList().getPlayer(id);
            if (player != null) {
                Coins.give(player, wager.stake);
            }
        });
        this.wagers.clear();
    }
}
