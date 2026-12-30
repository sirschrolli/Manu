package io.github.sirschrolli.kingdomsatwar.client.sound;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Matter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import org.jspecify.annotations.Nullable;

/**
 * Das Echo der Berge (seit 2.0): Steht man im Freien und ragt ringsum Fels auf, kommen laute Geräusche – Donner, Hörner, Drachen, Explosionen,
 * ein Wolf – leiser und dumpfer von den Wänden zurück, so spät, wie der Weg lang ist. Und der Donner eines fernen Blitzes braucht seine Zeit, bis
 * er da ist.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class Echoes {
    private static final int DIRECTIONS = 16;
    private static final double REACH = 120.0;
    /** Näher als das hört man kein Echo, nur Nachhall. */
    private static final double NEAREST = 22.0;
    /** Schall in Blöcken je Sekunde – etwas gemächlicher als in Wirklichkeit, damit man ihn hört. */
    private static final double SPEED = 250.0;
    private static final @Nullable Vec3[] WALLS = new Vec3[DIRECTIONS];
    private static final @Nullable Vec3[] LOW = new Vec3[DIRECTIONS];
    private static int turn;
    private static int ticks;
    private static @Nullable Level lastLevel;
    private static int lastEcho = -100;
    /** Was unterwegs ist: Minecrafts eigene Warteschlange wird gerade durchlaufen, wenn ein Geräusch gemeldet wird – darum eine eigene. */
    private static final List<Coming> COMING = new ArrayList<>();

    private static final class Coming {
        private final Repeat sound;
        private int ticks;

        private Coming(Repeat sound, int ticks) {
            this.sound = sound;
            this.ticks = ticks;
        }
    }

    private Echoes() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (level != lastLevel) {
            lastLevel = level;
            java.util.Arrays.fill(WALLS, null);
            COMING.clear();
        }
        if (level == null || minecraft.isPaused()) {
            return;
        }
        if (!COMING.isEmpty()) {
            List<Repeat> now = new ArrayList<>();
            COMING.removeIf(coming -> --coming.ticks <= 0 && now.add(coming.sound));
            now.forEach(minecraft.getSoundManager()::play);
            if (Trace.ON) {
                now.forEach(sound -> Trace.sound("echo", new Vec3(sound.getX(), sound.getY(), sound.getZ()), 0.5f, 0.5f));
            }
        }
        ticks++;
        if (!SpatialSound.enabled() || !Hearing.outdoors()) {
            return;
        }
        if (ticks % 2 == 0) {
            look(level, Hearing.ear(minecraft));
        }
    }

    /** Ein Strahl je Aufruf: erst flach, dann etwas steiler – trifft beides, steht dort eine Wand. */
    private static void look(Level level, Vec3 ear) {
        int direction = turn / 2 % DIRECTIONS;
        boolean high = turn % 2 == 1;
        turn = (turn + 1) % (DIRECTIONS * 2);
        double angle = direction * Math.PI * 2.0 / DIRECTIONS;
        double rise = high ? 0.24 : 0.05;
        Vec3 way = new Vec3(Math.cos(angle), rise, Math.sin(angle)).normalize();
        Vec3 from = ear.add(0.0, 0.8, 0.0);
        BlockHitResult hit = level.clip(new ClipContext(from, from.add(way.scale(REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        Vec3 at = hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
        if (!high) {
            Matter matter = at == null ? Matter.AIR : Matter.of(level.getBlockState(hit.getBlockPos()));
            // Laub und Schnee werfen nichts zurück
            LOW[direction] = matter == Matter.ROCK || matter == Matter.MASONRY || matter == Matter.ICE || matter == Matter.EARTH || matter == Matter.SAND ? at : null;
            return;
        }
        Vec3 low = LOW[direction];
        WALLS[direction] = low != null && at != null && low.distanceTo(from) >= NEAREST && at.distanceTo(from) < low.distanceTo(from) + 34.0 ? low : null;
    }

    /** Wie viele Richtungen gerade ein Echo geben (für die Vorführung). */
    public static int walls() {
        int count = 0;
        for (Vec3 wall : WALLS) {
            count += wall == null ? 0 : 1;
        }
        return count;
    }

    @SubscribeEvent
    static void onPlay(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        Minecraft minecraft = Minecraft.getInstance();
        if (sound == null || sound instanceof Repeat || sound.isRelative() || sound.isLooping() || minecraft.level == null || !minecraft.isSameThread()
                || !SpatialSound.enabled()) {
            return;
        }
        String name = sound.getIdentifier().getPath();
        Vec3 ear = Hearing.ear(minecraft);
        Vec3 source = new Vec3(sound.getX(), sound.getY(), sound.getZ());
        double distance = ear.distanceTo(source);
        int late = 0;
        if (name.equals("entity.lightning_bolt.thunder")) {
            // erst der Blitz, dann der Donner: je weiter weg, desto später, leiser und dumpfer
            late = (int) Math.round(distance / SPEED * 20.0);
            float far = (float) Mth.clamp(distance / 260.0, 0.0, 1.0);
            Hearing.Way way = Hearing.way(minecraft.level, ear, ear.add(source.subtract(ear).normalize().scale(Math.min(distance, 60.0))));
            float gain = Mth.lerp(far, 1.0f, 0.5f);
            Repeat thunder = new Repeat(sound, way.from(), gain, Math.max(way.dull() * 0.7f, far * 0.72f), true);
            event.setSound(null);
            COMING.add(new Coming(thunder, late));
        }
        float loud = loudness(name);
        if (loud <= 0.0f || !Hearing.outdoors() || ticks - lastEcho < 4) {
            return;
        }
        List<Vec3> walls = new ArrayList<>();
        for (Vec3 wall : WALLS) {
            if (wall != null && walls.stream().noneMatch(other -> direction(ear, other).dot(direction(ear, wall)) > 0.8)) {
                walls.add(wall);
            }
        }
        walls.sort(Comparator.comparingDouble(wall -> wall.distanceToSqr(ear)));
        int count = 0;
        for (Vec3 wall : walls) {
            // der Umweg über die Wand, länger als der gerade Weg
            double detour = source.distanceTo(wall) + wall.distanceTo(ear);
            int delay = (int) Math.round((detour - Math.min(distance, detour)) / SPEED * 20.0);
            float gain = loud * 0.55f * (float) Math.exp(-detour / 170.0);
            if (delay < 4 || gain < 0.06f) {
                continue;
            }
            float dull = Mth.clamp(0.32f + (float) detour / 420.0f, 0.0f, 0.8f);
            COMING.add(new Coming(new Repeat(sound, ear.add(direction(ear, wall).scale(24.0)), gain, dull, false), late + delay));
            lastEcho = ticks;
            if (++count == 3) {
                return;
            }
        }
    }

    private static Vec3 direction(Vec3 ear, Vec3 at) {
        return at.subtract(ear).normalize();
    }

    /** Wie laut ein Geräusch in den Bergen steht (0: kein Echo). */
    static float loudness(String name) {
        if (name.contains("thunder") || name.contains("explode") || name.contains("explosion") || name.contains("blast") || name.contains("rockfall") || name.contains("collapse")) {
            return 1.0f;
        }
        if (name.contains("horn") || name.contains("roar") || name.contains("dragon.growl") || name.contains("dragon_far") || name.contains("gong") || name.contains("cannon")) {
            return 0.9f;
        }
        if (name.contains("howl") || name.contains("scream") || name.contains("wither.spawn") || name.contains("bell") || name.contains("coyote") || name.contains("anvil.land")) {
            return 0.65f;
        }
        if (name.contains("chough") || name.contains("raven") || name.contains("goat") || name.contains("cuckoo") || name.contains("woodpecker") || name.contains("peacock")) {
            return 0.45f;
        }
        return 0.0f;
    }
}
