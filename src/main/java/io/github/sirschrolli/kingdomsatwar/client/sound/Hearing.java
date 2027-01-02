package io.github.sirschrolli.kingdomsatwar.client.sound;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AirField;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AirField.Opening;
import io.github.sirschrolli.kingdomsatwar.world.ambience.RoomAcoustics;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Auf welchem Weg man etwas hört (seit 2.0): Unter einem Dach breitet sich vom Ohr aus ständig eine Flut durch die Luft aus ({@link AirField});
 * so ist bekannt, wo Türen, Fenster und Höhlenausgänge sind und wie es um die Ecken geht. Steht man draußen und klingt etwas in einem Haus,
 * läuft die Flut von dort. {@link #way} sagt dann zu jedem Klang: aus welcher Richtung, wie weit und wie dumpf.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class Hearing {
    /** So viele Stellen je Tick (eine Flut dauert damit höchstens eine Dreiviertelsekunde). */
    private static final int CELLS_PER_TICK = 650;
    /** So viele Stellen höchstens um eine Klangquelle in einem Haus. */
    private static final int CELLS_PER_SOURCE = 1700;

    /**
     * Wie ein Klang ankommt.
     *
     * @param from von hier (die Richtung stimmt, und die Entfernung ist die Länge des Weges)
     * @param path Länge des Weges
     * @param dull wie dumpf (0 bis 1)
     */
    public record Way(Vec3 from, float path, float dull) {}

    private record Enclosed(List<Opening> openings, int until) {}

    private static AirField ready = new AirField();
    private static AirField coming = new AirField();
    private static boolean known;
    private static boolean building;
    private static boolean outdoors = true;
    /** Eine Welt mit Decke (Nether, Dungeons): Dort gibt es kein Draußen, aber überall Wände, um die der Schall herum muss. */
    private static boolean closed;
    private static int age;
    private static int ticks;
    private static int searches;
    private static @Nullable Level lastLevel;
    private static final AirField SOURCE = new AirField();
    private static final Long2ObjectOpenHashMap<Enclosed> ENCLOSED = new Long2ObjectOpenHashMap<>();

    /** Was das Hören je Tick kostet (Nanosekunden, geglättet) und das meiste, das es je gekostet hat – für die Vorführung. */
    private static double cost;
    private static long worst;

    private Hearing() {}

    /** Rechenzeit eines Ticks vermerken (auch die der Umgebungsklänge). */
    public static void spent(long nanos) {
        cost += (nanos - cost) * 0.02;
        worst = Math.max(worst, nanos);
    }

    /** „0,12 ms je Tick, höchstens 1,30“; fängt danach neu an zu zählen. */
    public static String costs() {
        String text = String.format(java.util.Locale.ROOT, "%.2f ms je Tick, höchstens %.2f", cost / 1.0e6, worst / 1.0e6);
        worst = 0L;
        return text;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onClientTick(ClientTickEvent.Post event) {
        long begun = System.nanoTime();
        listen();
        spent(System.nanoTime() - begun);
    }

    private static void listen() {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (level != lastLevel) {
            lastLevel = level;
            known = false;
            building = false;
            outdoors = true;
            ENCLOSED.clear();
        }
        if (level == null || minecraft.player == null || minecraft.isPaused()) {
            return;
        }
        ticks++;
        searches = 0;
        if (ticks % 40 == 0) {
            ENCLOSED.values().removeIf(e -> e.until() < ticks);
        }
        Vec3 ear = ear(minecraft);
        BlockPos at = BlockPos.containing(ear);
        closed = level.dimensionType().hasCeiling();
        if (ticks % 4 == 0 || !known && !building) {
            // in einer Welt mit Decke (Nether) gibt es kein Draußen, das hereinkommt: Dort gilt alles als offen – und im Wasser, solange kein
            // Fels darüber ist
            outdoors = closed || AirField.outside(level, at.getX(), at.getY(), at.getZ())
                    || level.getFluidState(at).is(FluidTags.WATER) && !AirField.roofed(level, at.getX(), at.getY(), at.getZ());
        }
        if (outdoors && !closed) {
            known = false;
            building = false;
            return;
        }
        age++;
        if (!building && (!known || age > 50 || ready.ear().distanceToSqr(ear) > 2.0)) {
            coming.start(level, ear);
            building = true;
        }
        if (building && coming.advance(level, CELLS_PER_TICK)) {
            AirField done = coming;
            coming = ready;
            ready = done;
            known = true;
            building = false;
            age = 0;
        }
    }

    public static Vec3 ear(Minecraft minecraft) {
        return minecraft.gameRenderer.mainCamera().position();
    }

    /** Steht man im Freien (Laub zählt nicht als Dach)? */
    public static boolean outdoors() {
        return outdoors;
    }

    /** Die Luft ringsum; {@code null}: im Freien, oder sie ist noch nicht vermessen. In Nether und Dungeons gibt es sie immer. */
    public static @Nullable AirField field() {
        return known && (!outdoors || closed) ? ready : null;
    }

    /** Wo es ins Freie geht (leer im Freien und tief im Berg). */
    public static List<Opening> openings() {
        return known && !outdoors ? ready.openings() : List.of();
    }

    /** Wie viel von draußen ankommt (1 im Freien, 0 tief im Berg). */
    public static float exposure() {
        return outdoors ? 1.0f : known ? ready.exposure() : 0.3f;
    }

    /** Auf welchem Weg kommt etwas von {@code source} zum Ohr? */
    public static Way way(Level level, Vec3 ear, Vec3 source) {
        float straight = (float) ear.distanceTo(source);
        if (straight < 1.5f) {
            return new Way(source, straight, 0.0f);
        }
        float wall = straight > 96.0f ? 0.25f : RoomAcoustics.muffling(level, ear, source);
        if (wall <= 0.02f) {
            return new Way(source, straight, 0.0f);
        }
        Way around = around(level, ear, source);
        // durch die Wand oder außen herum: was lauter ankommt. (Der Umweg kostet Weite, die Wand Höhen und Kraft.)
        if (around == null || around.path() > straight * 2.6f + 14.0f || loud(straight, wall) > loud(around.path(), around.dull())) {
            return new Way(source, straight, wall);
        }
        return around;
    }

    private static float loud(float path, float dull) {
        return (1.0f - 0.72f * dull) / (1.0f + path / 14.0f);
    }

    private static @Nullable Way around(Level level, Vec3 ear, Vec3 source) {
        AirField field = field();
        if (field != null) {
            AirField.Route route = field.route(level, source);
            if (route != null) {
                return from(ear, route.seen(), route.path(), route.dull());
            }
            BlockPos at = BlockPos.containing(source);
            return AirField.outside(level, at.getX(), at.getY(), at.getZ()) ? best(level, ear, source, field.openings(), true) : null;
        }
        if (!outdoors) {
            return null;
        }
        return best(level, ear, source, enclosed(level, source), false);
    }

    /** Die günstigste Öffnung: drinnen am Ohr ({@code inside}) oder drinnen an der Quelle. */
    private static @Nullable Way best(Level level, Vec3 ear, Vec3 source, List<Opening> openings, boolean inside) {
        Way best = null;
        for (Opening opening : openings) {
            Vec3 far = inside ? source : ear;
            float path = opening.path() + (float) opening.at().distanceTo(far);
            float dull = Mth.clamp(opening.dull() + 0.06f, 0.0f, 1.0f);
            if (best == null || loud(path, dull) > loud(best.path(), best.dull())) {
                best = from(ear, inside ? opening.seen() : opening.at(), path, dull);
            }
        }
        return best;
    }

    /** Dieselbe Richtung, aber so weit weg, wie der Weg lang ist. */
    private static Way from(Vec3 ear, Vec3 seen, float path, float dull) {
        Vec3 way = seen.subtract(ear);
        double length = way.length();
        return new Way(length < 0.3 ? seen : ear.add(way.scale(Math.max(path, 1.0) / length)), path, dull);
    }

    /** Wo es aus dem Raum um diese Quelle ins Freie geht (gemerkt für zwei Sekunden; höchstens eine Suche je Tick). */
    private static List<Opening> enclosed(Level level, Vec3 source) {
        BlockPos at = BlockPos.containing(source);
        if (AirField.outside(level, at.getX(), at.getY(), at.getZ())) {
            return List.of();
        }
        long key = BlockPos.asLong(at.getX() >> 1, at.getY() >> 1, at.getZ() >> 1);
        Enclosed kept = ENCLOSED.get(key);
        if (kept != null && kept.until() >= ticks) {
            return kept.openings();
        }
        if (searches >= 1) {
            return List.of();
        }
        searches++;
        SOURCE.start(level, source);
        SOURCE.advance(level, CELLS_PER_SOURCE);
        SOURCE.finish(level);
        Enclosed found = new Enclosed(SOURCE.openings(), ticks + 40);
        ENCLOSED.put(key, found);
        return found.openings();
    }
}
