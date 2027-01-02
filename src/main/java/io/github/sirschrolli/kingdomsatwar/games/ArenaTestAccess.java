package io.github.sirschrolli.kingdomsatwar.games;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Türen für Prüfungen und Vorführungen: Spiele beginnen, ohne den ganzen Einzug abzuwarten. */
public final class ArenaTestAccess {
    private ArenaTestAccess() {}

    public static boolean duel(Arena arena, ServerPlayer player, Fighter who) {
        return arena.start(new Duel(arena, player, who));
    }

    /** Der Kampf läuft sofort: Der Gegner steht {@code apart} Blöcke vor ihm. */
    public static GladiatorEntity fight(Arena arena, ServerPlayer player, Fighter who, Vec3 at) {
        if (arena.bout() != null) {
            arena.bout().close();
            arena.bout().end();
        }
        Duel duel = new Duel(arena, player, who);
        arena.stop();
        arena.start(duel);
        arena.gate(false);
        duel.rival = GladiatorEntity.call(arena.level, who, at, arena.yaw(180.0f), arena.id);
        duel.rival.fight(player, true);
        duel.phase(Duel.Phase.FIGHTS);
        arena.crowd().watch(duel.rival);
        return duel.rival;
    }

    public static boolean hunt(Arena arena, ServerPlayer player) {
        return arena.start(new BeastHunt(arena, player));
    }

    public static boolean tourney(Arena arena) {
        return arena.start(new Tourney(arena));
    }

    /** Zwei Kämpfer gegeneinander, sofort. */
    public static GladiatorEntity[] match(Arena arena, Fighter first, Fighter second, Vec3 a, Vec3 b) {
        arena.stop();
        Tourney tourney = new Tourney(arena);
        arena.start(tourney);
        arena.gate(false);
        return tourney.match(first, second, a, b);
    }

    public static boolean joust(Arena arena, ServerPlayer player) {
        return arena.start(new Joust(arena, player));
    }

    public static @Nullable GladiatorEntity rival(Arena arena) {
        return arena.bout() instanceof Duel duel ? duel.rival : null;
    }

    public static String phase(Arena arena) {
        return arena.bout() instanceof Duel duel ? duel.phase.name() : "";
    }

    public static float favour(Arena arena) {
        return arena.bout() == null ? -1.0f : arena.bout().favour;
    }

    public static void favour(Arena arena, float favour) {
        if (arena.bout() != null) {
            arena.bout().favour = favour;
        }
    }

    public static boolean opposes(GladiatorEntity me, LivingEntity other) {
        return Arenas.opposes(me, other);
    }

    public static boolean bet(Arena arena, ServerPlayer player, boolean first, int stake) {
        return arena.bout() instanceof Tourney tourney && tourney.bet(player, first, stake);
    }

    public static boolean gates(Arena arena, boolean den, boolean gate) {
        return arena.denOpen() == den && arena.gateOpen() == gate;
    }

    public static void gates(Arena arena, boolean open) {
        arena.den(open);
        arena.gate(open);
    }

    public static void stop(Arena arena) {
        arena.stop();
    }
}
