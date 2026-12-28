package io.github.sirschrolli.kingdomsatwar.client.architect;

import io.github.sirschrolli.kingdomsatwar.economy.town.TownEdge;
import io.github.sirschrolli.kingdomsatwar.network.TownEdgePayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Siedlungsrand zum Bauplan in der Hand (seit 1.1.1): eine goldene Linie, die rings um die Siedlung auf dem Boden liegt und jede Stufe mitgeht, darüber ein Schleier,
 * der nach oben vergeht. Wo man ihr nahe kommt, steht, wessen Rand es ist.
 *
 * <p>Wie weit die Siedlung reicht, weiß nur der Server; er sagt es zweimal je Sekunde ({@link TownEdgePayload}). Bleibt die Nachricht aus, vergeht auch die Linie.
 */
final class TownEdgeLine {
    private static final int GOLD = 0xF2C23A;
    private static final int LABEL = 0xFFFFE9A8;
    /** So weit (Blöcke, waagrecht) sieht man den Rand; auf dem letzten Stück vergeht er. */
    private static final double FAR = 104.0;
    private static final double FADE = 32.0;
    /** So nah muss man ihm sein, damit sein Name dasteht. */
    private static final double NAMED = 28.0;
    /** So lange (Millisekunden) gilt eine Nachricht, und so lange braucht der Rand, um zu erscheinen. */
    private static final long VALID = 1500L;
    private static final double APPEARS = 350.0;
    /** Länge eines Stücks der Linie: Auf dem kleinsten Kreis weicht die Sehne keine vier Hundertstel vom Bogen ab. */
    private static final double PIECE = 3.0;
    /** So weit (Blöcke) liegt sie über dem Boden, und so breit (Bildpunkte) ist sie. */
    private static final double LIFT = 0.05;
    private static final float WIDTH = 4.0f;
    /** Der Schleier über ihr: Streifen übereinander, jeder blasser als der darunter (Oberkante in Blöcken, Deckkraft). */
    private static final double[] VEIL = {0.25, 0.55, 0.9, 1.3, 1.75};
    private static final int[] VEIL_ALPHA = {0x5C, 0x44, 0x2E, 0x1A, 0x0B};

    /**
     * Ein Stück der Linie: an beiden Enden die Punkte vom Boden bis zur Oberkante des Schleiers. {@code step}: Hier kam das vorige Stück auf einer anderen Höhe an, und
     * die Linie geht senkrecht weiter.
     */
    private record Piece(Vec3[] left, Vec3[] right, @Nullable Vec3 step) {}

    private static @Nullable TownEdgePayload edge;
    private static @Nullable ResourceKey<Level> dimension;
    /** Wann die letzte Nachricht kam und seit wann der Rand ununterbrochen da ist (Millisekunden). */
    private static long heard;
    private static long since;
    /** Die Linie, wie sie gerade auf dem Boden liegt; neu gerechnet mit jeder Nachricht (es wird ja gebaut, und man geht umher). */
    private static List<Piece> line = List.of();

    private TownEdgeLine() {}

    /** Eine Nachricht vom Server: Hier verläuft der Rand. */
    static void hear(TownEdgePayload payload, LocalPlayer player) {
        long now = System.currentTimeMillis();
        ResourceKey<Level> here = player.level().dimension();
        if (now - heard > VALID || !here.equals(dimension) || edge == null || !edge.banner().equals(payload.banner())) {
            since = now;
        }
        heard = now;
        edge = payload;
        dimension = here;
        line = trace(player.level(), payload, player.position());
    }

    private static boolean known(Level level) {
        return edge != null && level.dimension().equals(dimension) && System.currentTimeMillis() - heard <= VALID;
    }

    /** Ragt ein Bau mit diesem Umriss über den Rand hinaus? (So prüft es auch der Server; ohne Siedlung: nein.) */
    static boolean crossed(Level level, BoundingBox box, BlockPos origin, boolean castle, boolean custom) {
        TownEdgePayload e = edge;
        return e != null && known(level) && !TownEdge.allows(e.banner(), e.radius(), box, origin, castle, custom);
    }

    /** Zeichnet den Rand, soweit man ihn von hier sieht. */
    static void draw(LocalPlayer player, Vec3 camera) {
        TownEdgePayload e = edge;
        if (e == null || !known(player.level())) {
            return;
        }
        double appeared = Math.min(1.0, (System.currentTimeMillis() - since) / APPEARS);
        for (Piece p : line) {
            Vec3[] left = p.left();
            Vec3[] right = p.right();
            double away = Math.hypot((left[0].x + right[0].x) / 2.0 - camera.x, (left[0].z + right[0].z) / 2.0 - camera.z);
            double strength = appeared * Math.min(1.0, (FAR - away) / FADE);
            if (strength <= 0.02) {
                continue;
            }
            Gizmos.line(left[0], right[0], gold(0xFF, strength), WIDTH);
            if (p.step() != null) {
                Gizmos.line(p.step(), left[0], gold(0xFF, strength), WIDTH);
            }
            for (int i = 0; i < VEIL.length; i++) {
                Gizmos.rect(left[i], right[i], right[i + 1], left[i + 1], GizmoStyle.fill(gold(VEIL_ALPHA[i], strength)));
            }
        }
        name(player, e);
    }

    /** An der Stelle des Rands, die einem am nächsten ist: wessen Rand es ist. */
    private static void name(LocalPlayer player, TownEdgePayload e) {
        double cx = e.banner().getX() + 0.5;
        double cz = e.banner().getZ() + 0.5;
        double dx = player.getX() - cx;
        double dz = player.getZ() - cz;
        double out = Math.sqrt(dx * dx + dz * dz);
        double r = e.radius() + 0.5;
        if (out < 1.0 || Math.abs(out - r) > NAMED) {
            return;
        }
        double x = cx + dx / out * r;
        double z = cz + dz / out * r;
        double y = ground(player.level(), new BlockPos.MutableBlockPos(), Mth.floor(x), Mth.floor(z), player.getEyeY());
        ArchitectClient.text(I18n.get("gui.kingdomsatwar.town.edge", e.town()), new Vec3(x, y + 2.2, z), LABEL, 0.45f);
    }

    private static int gold(int alpha, double strength) {
        return Mth.clamp((int) Math.round(alpha * strength), 0, 255) << 24 | GOLD;
    }

    // =====================================================================================
    // Die Linie auf dem Boden
    // =====================================================================================

    /** Legt die Linie auf den Boden: rings um das Banner, durch die Außenkante der letzten Säule, die noch dazugehört; ein Stück je Höhe und höchstens {@value #PIECE} Blöcke lang. */
    private static List<Piece> trace(Level level, TownEdgePayload e, Vec3 viewer) {
        double cx = e.banner().getX() + 0.5;
        double cz = e.banner().getZ() + 0.5;
        double r = e.radius() + 0.5;
        int steps = (int) Math.ceil(2.0 * Math.PI * r * 6.0);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        List<Piece> pieces = new ArrayList<>();
        boolean open = false;
        // die Höhe, auf der das vorige Stück hier ankam (keine: Die Linie fängt gerade erst an)
        double arrived = Double.NaN;
        double ax = 0.0;
        double az = 0.0;
        double y = 0.0;
        double px = 0.0;
        double pz = 0.0;
        int column = 0;
        int row = 0;
        for (int i = 0; i <= steps; i++) {
            double angle = i * 2.0 * Math.PI / steps;
            double x = cx + Math.cos(angle) * r;
            double z = cz + Math.sin(angle) * r;
            if (Math.hypot(x - viewer.x, z - viewer.z) > FAR + 12.0) {
                // zu weit weg, um es zu sehen
                if (open) {
                    pieces.add(piece(ax, az, px, pz, y, arrived));
                }
                open = false;
                arrived = Double.NaN;
                continue;
            }
            int bx = Mth.floor(x);
            int bz = Mth.floor(z);
            if (!open) {
                y = ground(level, at, bx, bz, viewer.y);
                ax = x;
                az = z;
                open = true;
            } else if (bx != column || bz != row) {
                double here = ground(level, at, bx, bz, viewer.y);
                if (Math.abs(here - y) > 0.01) {
                    // eine andere Höhe: Das Stück endet genau an der Kante zwischen den beiden Säulen
                    double t = crossing(px, pz, x, z, column, row);
                    double ex = Mth.lerp(t, px, x);
                    double ez = Mth.lerp(t, pz, z);
                    pieces.add(piece(ax, az, ex, ez, y, arrived));
                    ax = ex;
                    az = ez;
                    arrived = y;
                    y = here;
                }
            }
            if (Math.hypot(x - ax, z - az) >= PIECE || i == steps) {
                pieces.add(piece(ax, az, x, z, y, arrived));
                ax = x;
                az = z;
                arrived = y;
            }
            column = bx;
            row = bz;
            px = x;
            pz = z;
        }
        return List.copyOf(pieces);
    }

    private static Piece piece(double ax, double az, double bx, double bz, double y, double arrived) {
        Vec3[] left = new Vec3[VEIL.length + 1];
        Vec3[] right = new Vec3[VEIL.length + 1];
        for (int i = 0; i <= VEIL.length; i++) {
            double height = y + LIFT + (i == 0 ? 0.0 : VEIL[i - 1]);
            left[i] = new Vec3(ax, height, az);
            right[i] = new Vec3(bx, height, bz);
        }
        return new Piece(left, right, Double.isNaN(arrived) || arrived == y ? null : new Vec3(ax, arrived + LIFT, az));
    }

    /** Wo auf dem Weg von (px, pz) nach (x, z) die Säule verlassen wird (0 bis 1). */
    private static double crossing(double px, double pz, double x, double z, int column, int row) {
        double low = 0.0;
        double high = 1.0;
        for (int i = 0; i < 8; i++) {
            double t = (low + high) / 2.0;
            if (Mth.floor(Mth.lerp(t, px, x)) == column && Mth.floor(Mth.lerp(t, pz, z)) == row) {
                low = t;
            } else {
                high = t;
            }
        }
        return high;
    }

    /**
     * Wie hoch der Boden in dieser Säule liegt: Laub, Stämme und Pflanzen zählen nicht, eine Schneedecke und das Wasser schon. Wo eine Decke über der Welt liegt (Nether),
     * wird von knapp über den Augen an gesucht.
     */
    private static double ground(Level level, BlockPos.MutableBlockPos at, int x, int z, double eye) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        if (level.dimensionType().hasCeiling()) {
            top = Math.min(top, Mth.floor(eye) + 12);
        }
        int bottom = Math.max(level.getMinY(), top - 64);
        for (int y = top; y > bottom; y--) {
            BlockState state = level.getBlockState(at.set(x, y - 1, z));
            if (state.isAir() || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)) {
                continue;
            }
            if (!state.getFluidState().isEmpty()) {
                return y - 1 + state.getFluidState().getHeight(level, at);
            }
            if (state.getCollisionShape(level, at).isEmpty()) {
                continue;
            }
            double height = y - 1 + state.getShape(level, at).max(Direction.Axis.Y);
            BlockState above = level.getBlockState(at.set(x, y, z));
            return above.is(Blocks.SNOW) ? y + above.getShape(level, at).max(Direction.Axis.Y) : height;
        }
        return top;
    }
}
