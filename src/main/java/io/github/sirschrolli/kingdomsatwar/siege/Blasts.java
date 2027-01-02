package io.github.sirschrolli.kingdomsatwar.siege;

import io.github.sirschrolli.kingdomsatwar.network.BlastPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Wo es kracht (seit 2.0, Teil 10): Der Server schickt nur Ort, Richtung und Stärke; die Bilder dazu malt {@code BlastFx} bei jedem Spieler selbst. */
public final class Blasts {
    /** Ein Schuss aus einem Rohr; die Richtung ist die des Rohrs. */
    public static final int MUZZLE = 0;
    /** Etwas schlägt in Stein ein; die Richtung ist die des Flugs. */
    public static final int STRIKE = 1;
    /** Pulver geht hoch. */
    public static final int POWDER = 2;
    /** Mauerwerk stürzt; statt der Richtung steht dort das halbe Maß der Stelle. */
    public static final int RUBBLE = 3;
    /** Eine Handvoll Mehl, ins Gesicht geworfen (der Bäcker in der Großen Arena); die Richtung ist die des Wurfs. */
    public static final int FLOUR = 4;

    /** So weit (Blöcke) sieht man es. */
    private static final double SEEN = 220.0;

    private Blasts() {}

    public static void muzzle(ServerLevel level, Vec3 at, Vec3 dir, float power) {
        send(level, MUZZLE, at, dir, power, Blocks.AIR.defaultBlockState());
    }

    public static void strike(ServerLevel level, Vec3 at, Vec3 dir, float power, BlockState stone) {
        send(level, STRIKE, at, dir, power, stone);
    }

    public static void powder(ServerLevel level, Vec3 at, float power) {
        send(level, POWDER, at, Vec3.ZERO, power, Blocks.AIR.defaultBlockState());
    }

    public static void rubble(ServerLevel level, Vec3 at, Vec3 half, float power, BlockState stone) {
        send(level, RUBBLE, at, half, power, stone);
    }

    public static void flour(ServerLevel level, Vec3 at, Vec3 dir, float power) {
        send(level, FLOUR, at, dir, power, Blocks.AIR.defaultBlockState());
    }

    private static void send(ServerLevel level, int kind, Vec3 at, Vec3 way, float power, BlockState stone) {
        BlastPayload payload = new BlastPayload(kind, at.x, at.y, at.z, (float) way.x, (float) way.y, (float) way.z, power, Block.getId(stone));
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(at) < SEEN * SEEN) {
                ModNetwork.send(player, payload);
            }
        }
    }
}
