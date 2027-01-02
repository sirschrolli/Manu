package io.github.sirschrolli.kingdomsatwar.games;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.registry.ArenaGames;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Zweikampf (seit 2.0): Die Ränge füllen sich, während der Herausforderer durch das Tor geht. Kaum steht er auf dem Sand, fällt das Gitter hinter ihm zu, gegenüber schwingt der Zwinger
 * auf, und sein Gegner kommt heraus, lässt sich feiern und grüßt. Dann der Gong.
 */
public class Duel extends Bout {
    /** So lange (Ticks) wird auf ihn gewartet, und so lange dauert ein Kampf höchstens. */
    private static final int WAITS = 1_800;
    private static final int LONGEST = 20 * 60 * 6;

    enum Phase {
        CALLED, ENTERS, GREETS, FIGHTS, ENDS
    }

    Fighter who;
    final ServerPlayer challenger;
    @Nullable GladiatorEntity rival;
    Phase phase = Phase.CALLED;
    int since;
    private int outside;
    private boolean won;

    Duel(Arena arena, ServerPlayer challenger, Fighter who) {
        super(arena);
        this.challenger = challenger;
        this.who = who;
        this.players.add(challenger.getUUID());
    }

    @Override
    void opens() {
        this.overlay(this.challenger, said("enter").withStyle(ChatFormatting.GOLD));
    }

    final void phase(Phase phase) {
        this.phase = phase;
        this.since = 0;
    }

    @Override
    boolean fighting() {
        return this.phase == Phase.FIGHTS;
    }

    @Override
    void step() {
        this.since++;
        ServerPlayer player = this.level.getServer().getPlayerList().getPlayer(this.challenger.getUUID());
        if (this.phase != Phase.ENDS && (player == null || player.level() != this.level || !player.isAlive() || player.isSpectator())) {
            this.leavesAll();
            return;
        }
        switch (this.phase) {
            case CALLED -> {
                Vec3 at = this.arena.local(player.position());
                if (this.arena.onSand(player) && at.z > -9.6) {
                    this.arena.gate(false);
                    this.arena.react(CrowdEntity.Mood.CHEER, 1.0f);
                    this.arena.crowd().watch(player);
                    this.phase(Phase.ENTERS);
                } else if (this.since > WAITS) {
                    this.overlay(player, said("late"));
                    this.end();
                } else if (this.since % 60 == 0) {
                    this.overlay(player, said("enter").withStyle(ChatFormatting.GOLD));
                }
            }
            case ENTERS -> {
                if (this.since == 46) {
                    this.rival = GladiatorEntity.call(this.level, this.who, this.arena.at(Arena.DEN), this.arena.yaw(180.0f), this.arena.id);
                }
                if (this.since == 56) {
                    this.arena.den(true);
                }
                if (this.since == 78 && this.rival != null) {
                    this.rival.go(this.arena.at(Arena.RIVAL), this.who == Fighter.BOAR ? 0.75 : 0.85);
                    this.arena.crowd().watch(this.rival);
                    this.tell(Component.translatable(this.who.nameKey()).withStyle(ChatFormatting.GOLD).append(Component.literal(" – ").append(said("fighter." + this.who.id))
                            .withStyle(ChatFormatting.YELLOW)));
                }
                if (this.since > 84 && this.rival != null && (this.rival.arrived() || this.since > 340)) {
                    this.arena.den(false);
                    this.rival.eyes(player.position());
                    this.rival.act(this.rival.fencingTimes().has("jubelt") ? "jubelt" : "gruesst");
                    this.arena.react(this.who == Fighter.BOAR || this.who == Fighter.FOX ? CrowdEntity.Mood.BOO : CrowdEntity.Mood.CHEER, 1.0f);
                    this.phase(Phase.GREETS);
                }
            }
            case GREETS -> {
                if (this.rival != null) {
                    this.rival.eyes(player.position());
                }
                if (this.since == 50 && this.rival != null && this.rival.fencingTimes().has("gruesst")) {
                    this.rival.act("gruesst");
                }
                if (this.since >= 92) {
                    this.arena.gong();
                    if (this.rival != null) {
                        this.rival.fight(player, true);
                    }
                    this.phase(Phase.FIGHTS);
                }
            }
            case FIGHTS -> {
                this.outside = this.arena.onSand(player) ? 0 : this.outside + 1;
                if (this.outside == 20) {
                    this.overlay(player, said("back").withStyle(ChatFormatting.RED));
                }
                if (this.rival == null || this.rival.isRemoved() || this.outside > 160 || this.since > LONGEST) {
                    this.arena.react(CrowdEntity.Mood.BOO, 1.2f);
                    this.overlay(player, said("fled"));
                    this.ends(false);
                }
                if (this.rival != null && this.since % 10 == 0) {
                    this.arena.crowd().watch(this.since / 60 % 3 == 0 ? player : this.rival);
                }
            }
            case ENDS -> this.ending(player);
        }
    }

    private void ending(@Nullable ServerPlayer player) {
        if (this.rival == null || this.rival.isRemoved()) {
            if (this.since > 40) {
                this.end();
            }
            return;
        }
        if (this.since == 60) {
            this.arena.react(this.won || this.favour > 35.0f ? CrowdEntity.Mood.WAVE : CrowdEntity.Mood.CLAP, 1.0f);
        }
        if (this.since == 100) {
            if (!this.won || !this.more()) {
                this.arena.gate(true);
            }
            this.arena.den(true);
            if (this.won) {
                this.rival.stay("");
                this.rival.act("steht_auf");
            }
        }
        if (this.since == 134) {
            this.rival.eyes(null);
            this.rival.go(this.arena.at(Arena.DEN), 0.7);
        }
        if (this.since > 140 && (this.rival.arrived() || this.since > 420)) {
            this.rival.discard();
            this.rival = null;
            if (this.won && player != null && this.more()) {
                this.arena.den(false);
                this.advance(player);
            } else {
                this.end();
            }
        }
    }

    /** Kommt nach diesem Sieg noch ein Gegner? (Im Turnier, siehe {@link Joust}.) */
    boolean more() {
        return false;
    }

    void advance(ServerPlayer player) {}

    final void ends(boolean won) {
        this.won = won;
        if (this.rival != null) {
            this.rival.rest();
        }
        this.phase(Phase.ENDS);
    }

    @Override
    boolean opposes(GladiatorEntity me, LivingEntity other) {
        return this.phase == Phase.FIGHTS && me == this.rival && this.players.contains(other.getUUID());
    }

    @Override
    double nearest(ServerPlayer player) {
        return this.rival == null ? 0.0 : this.rival.distanceTo(player);
    }

    @Override
    void beaten(GladiatorEntity who, LivingEntity by) {
        if (this.phase != Phase.FIGHTS) {
            return;
        }
        this.ends(true);
        who.eyes(null);
        who.act("kniet_nieder");
        who.stay("kniet");
        this.arena.react(CrowdEntity.Mood.CHEER, 1.4f);
        if (by instanceof ServerPlayer player) {
            this.arena.crowd().watch(player);
            this.reward(player);
        }
    }

    /** Preisgeld; beim ersten Sieg über ihn dreimal so viel. Wer den Löwen besiegt, bekommt den Siegerkranz. */
    void reward(ServerPlayer player) {
        ArenaBook book = ArenaBook.of(this.level.getServer());
        boolean first = book.player(player.getUUID()).rung() <= this.who.rung();
        int purse = (9 + this.who.rung() * 9) * (first ? 3 : 1);
        book.player(this.level.getServer(), player.getUUID(), book.player(player.getUUID()).beat(this.who));
        int paid = this.prize(player, purse, first ? 4 : 1);
        this.shower(player);
        Component name = Component.translatable(this.who.nameKey());
        this.overlay(player, (paid > 0 ? said("won", name, Coins.format(paid)) : said("won.fame", name)).withStyle(ChatFormatting.GOLD));
        Achievements.grant(player, "kingdoms/arena_duel");
        if (first && this.who == Fighter.LION) {
            ItemStack laurel = new ItemStack(ArenaGames.LAUREL.get());
            if (!player.getInventory().add(laurel)) {
                player.spawnAtLocation(this.level, laurel);
            }
            Achievements.grant(player, "kingdoms/arena_champion");
        }
    }

    @Override
    void fallen(ServerPlayer player) {
        if (this.phase != Phase.FIGHTS) {
            return;
        }
        this.spare(player);
        boolean liked = this.favour > 45.0f;
        this.arena.react(liked ? CrowdEntity.Mood.CLAP : CrowdEntity.Mood.GASP, 1.2f);
        if (this.rival != null) {
            this.ends(false);
            this.rival.eyes(null);
            this.rival.act(this.rival.fencingTimes().has("jubelt") ? "jubelt" : "gruesst");
            this.arena.crowd().watch(this.rival);
        }
        ArenaBook.of(this.level.getServer()).famed(this.level.getServer(), this.arena.id, 1);
    }

    /** Er ist fort (abgemeldet, verschwunden). */
    private void leavesAll() {
        this.arena.react(CrowdEntity.Mood.BOO, 1.0f);
        this.ends(false);
    }

    @Override
    void close() {
        if (this.rival != null) {
            this.rival.discard();
        }
    }
}
