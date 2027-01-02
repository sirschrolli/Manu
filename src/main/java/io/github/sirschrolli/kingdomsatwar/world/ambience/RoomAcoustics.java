package io.github.sirschrolli.kingdomsatwar.world.ambience;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Wie klingt es hier? (seit 1.0 Beta 17) – schickt vom Ohr aus Strahlen in alle Richtungen und schätzt daraus den Raum: wie weit die
 * Wände weg sind, woraus sie bestehen und wie viel offen ist. Eine Höhle hallt lang, eine Holzhütte kaum, unter freiem Himmel gar nichts.
 *
 * <p>Die Strahlen verteilen sich über mehrere Ticks ({@link #sample}); das Ergebnis ({@link #room}) ist immer das Bild der letzten
 * Runde. Nur Blöcke, nichts vom Spielfenster – so lässt es sich auch im Spieltest prüfen.
 */
public final class RoomAcoustics {
    public static final int RAYS = 32;
    /** Weiter weg gilt es als offen. */
    public static final double REACH = 48.0;
    private static final Vec3[] DIRECTIONS = new Vec3[RAYS];

    static {
        // gleichmäßig über die Kugel verteilt (Sonnenblume); die Reihenfolge springt, damit schon die ersten acht alle Seiten abdecken
        for (int i = 0; i < RAYS; i++) {
            int k = i * 13 % RAYS;
            double y = 1.0 - 2.0 * (k + 0.5) / RAYS;
            double r = Math.sqrt(1.0 - y * y);
            double angle = k * Math.PI * (3.0 - Math.sqrt(5.0));
            DIRECTIONS[i] = new Vec3(Math.cos(angle) * r, y, Math.sin(angle) * r);
        }
    }

    private final float[] distance = new float[RAYS];
    private final float[] absorption = new float[RAYS];
    private int next;
    private int known;

    /**
     * Ein Raum: {@code openness} 0 (rundum zu) bis 1 (freies Feld), {@code size} mittlerer Weg bis zur Wand (Blöcke), {@code absorption}
     * wie viel die Wände schlucken (0 – 1), {@code decay} Nachhall in Sekunden, {@code strength} wie laut er ist (0 – 1), {@code brightness}
     * wie viel Höhen er behält (0 – 1).
     */
    public record Room(float openness, float size, float absorption, float decay, float strength, float brightness) {
        public static final Room OUTDOORS = new Room(1.0f, (float) REACH, 1.0f, 0.3f, 0.0f, 0.5f);

        /** Weicher Übergang: ein Stück weiter zum anderen Raum. */
        public Room towards(Room other, float step) {
            return new Room(Mth.lerp(step, this.openness, other.openness), Mth.lerp(step, this.size, other.size),
                    Mth.lerp(step, this.absorption, other.absorption), Mth.lerp(step, this.decay, other.decay),
                    Mth.lerp(step, this.strength, other.strength), Mth.lerp(step, this.brightness, other.brightness));
        }

        public boolean near(Room other) {
            return Math.abs(this.decay - other.decay) < 0.02f && Math.abs(this.strength - other.strength) < 0.004f
                    && Math.abs(this.brightness - other.brightness) < 0.01f && Math.abs(this.size - other.size) < 0.1f;
        }
    }

    /** Alles vergessen (andere Welt, weit gesprungen). */
    public void reset() {
        this.known = 0;
        this.next = 0;
    }

    /** Schickt die nächsten {@code rays} Strahlen los. */
    public void sample(Level level, Vec3 ear, int rays) {
        for (int i = 0; i < rays; i++) {
            Vec3 way = DIRECTIONS[this.next];
            BlockHitResult hit = clip(level, ear, ear.add(way.scale(REACH)));
            if (hit.getType() == HitResult.Type.MISS) {
                this.distance[this.next] = -1.0f;
                this.absorption[this.next] = 1.0f;
            } else {
                this.distance[this.next] = (float) hit.getLocation().distanceTo(ear);
                this.absorption[this.next] = absorption(level.getBlockState(hit.getBlockPos()));
            }
            this.next = (this.next + 1) % RAYS;
            this.known = Math.min(RAYS, this.known + 1);
        }
    }

    private static BlockHitResult clip(Level level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
    }

    /** Der Raum nach den bisherigen Strahlen. */
    public Room room() {
        if (this.known < 8) {
            return Room.OUTDOORS;
        }
        float open = 0.0f;
        float size = 0.0f;
        float swallowed = 0.0f;
        int walls = 0;
        for (int i = 0; i < this.known; i++) {
            if (this.distance[i] < 0.0f) {
                open++;
            } else {
                size += this.distance[i];
                swallowed += this.absorption[i];
                walls++;
            }
        }
        if (walls == 0) {
            return Room.OUTDOORS;
        }
        open /= this.known;
        size /= walls;
        swallowed /= walls;
        // Sabine: Nachhall ~ Volumen / (Fläche × Schluckgrad); durch Öffnungen geht der Schall verloren wie an Watte
        float lost = Mth.clamp(swallowed * (1.0f - open) + open, 0.05f, 1.0f);
        float decay = Mth.clamp(0.042f * size / lost, 0.15f, 7.0f);
        float strength = (float) Math.pow(1.0f - open, 1.6) * Mth.clamp(1.15f - swallowed, 0.1f, 1.0f);
        return new Room(open, size, swallowed, decay, strength, Mth.clamp(0.95f - 0.8f * swallowed, 0.25f, 0.9f));
    }

    /** Wie viel Schall dieser Block schluckt – nach dem Klang, den er selbst macht. */
    public static float absorption(BlockState state) {
        SoundType type = state.getSoundType();
        String name = type.getBreakSound().location().getPath();
        if (name.contains("wool") || name.contains("moss") || name.contains("carpet")) {
            return 0.85f;
        }
        if (name.contains("leaves") || name.contains("grass") || name.contains("snow") || name.contains("vine") || name.contains("crop")
                || name.contains("azalea") || name.contains("roots") || name.contains("cherry")) {
            return 0.7f;
        }
        if (name.contains("sand") || name.contains("gravel") || name.contains("mud") || name.contains("soul") || name.contains("rooted")
                || name.contains("nylium") || name.contains("wart") || name.contains("slime") || name.contains("honey")) {
            return 0.5f;
        }
        if (name.contains("wood") || name.contains("bamboo") || name.contains("ladder") || name.contains("scaffolding") || name.contains("stem")
                || name.contains("shelf") || name.contains("sign")) {
            return 0.28f;
        }
        if (name.contains("glass") || name.contains("metal") || name.contains("copper") || name.contains("anvil") || name.contains("amethyst")
                || name.contains("chain") || name.contains("lantern")) {
            return 0.08f;
        }
        return 0.12f;   // Stein und alles, was ähnlich hart ist
    }

    /**
     * Wie dumpf ein Geräusch hier ankommt, weil Wände dazwischen stehen: 0 (freie Sicht) bis 1 (dicker Fels). Kommt es um die Ecke, zählt
     * das nur halb.
     */
    public static float muffling(Level level, Vec3 ear, Vec3 source) {
        if (ear.distanceToSqr(source) < 2.25) {
            return 0.0f;
        }
        float direct = blocked(level, ear, source);
        if (direct <= 0.0f) {
            return 0.0f;
        }
        // führt ein kleiner Umweg daran vorbei (über die Kante, um die Ecke)?
        Vec3 along = source.subtract(ear).normalize();
        Vec3 side = Math.abs(along.y) > 0.9 ? new Vec3(1, 0, 0) : along.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 middle = ear.lerp(source, 0.5);
        for (Vec3 bend : new Vec3[] {new Vec3(0, 2.5, 0), side.scale(2.5), side.scale(-2.5)}) {
            Vec3 around = middle.add(bend);
            if (blocked(level, ear, around) < 0.12f && blocked(level, around, source) < 0.12f) {
                return direct * 0.45f;
            }
        }
        // draußen über den Hügel oder das Haus hinweg (seit 2.0)
        double distance = ear.distanceTo(source);
        if (distance > 9.0) {
            Vec3 over = middle.add(0.0, Math.min(18.0, distance * 0.42), 0.0);
            if (blocked(level, ear, over) < 0.12f && blocked(level, over, source) < 0.12f) {
                return direct * 0.6f;
            }
        }
        return direct;
    }

    private static float blocked(Level level, Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        double length = way.length();
        if (length < 0.01) {
            return 0.0f;
        }
        Vec3 step = way.scale(1.0 / length);
        BlockPos home = BlockPos.containing(to);
        float thickness = 0.0f;
        Vec3 at = from;
        int walls = 0;
        for (int i = 0; i < 14 && walls < 5 && thickness < 3.0f; i++) {
            BlockHitResult hit = clip(level, at, to);
            if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(home)) {
                break;   // das Geräusch kommt aus diesem Block selbst
            }
            BlockState wall = level.getBlockState(hit.getBlockPos());
            if (Matter.of(wall) == Matter.LEAVES) {
                thickness += 0.05f;     // durch eine Krone singt der Vogel fast ungehindert (seit 2.0)
            } else {
                // Wolle und Erde schlucken mehr als eine dünne Bretterwand
                thickness += 0.55f + absorption(wall) * 0.7f;
                walls++;
            }
            at = hit.getLocation().add(step.scale(1.01));
            if (at.subtract(from).dot(step) >= length) {
                break;
            }
        }
        return thickness <= 0.0f ? 0.0f : 1.0f - (float) Math.exp(-0.75 * thickness);
    }
}
