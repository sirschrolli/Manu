package io.github.sirschrolli.kingdomsatwar.festival.ball;

import io.github.sirschrolli.kingdomsatwar.festival.crown.Hall;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairProp;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairPropEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.Vec3;

/**
 * Der Festschmuck beim Hofball (seit 2.0): hohe Kerzenleuchter an den Wänden, Rosengirlanden von Säule zu Säule, und im ganzen Saal ist es hell. Am Bau ändert sich dabei nichts –
 * Leuchter und Girlanden zeichnet das Spiel, und in der Luft steht nur unsichtbares Licht. Wo das steht, merkt sich die Welt: Geht das Spiel mitten im Ball aus, wird es später
 * weggeräumt.
 */
final class BallDecor {
    /** So weit sind zwei Säulen auseinander, damit eine Girlande dazwischen hängt, und so hoch über dem Boden hängt sie. */
    private static final int NEXT = 3;
    private static final int LAST = 6;
    private static final double HIGH = 3.3;
    /** So weit steht ihr Draht vor der Säule. */
    private static final double FRONT = 0.66;
    private static final int STEP = 4;

    private final List<FairPropEntity> things = new ArrayList<>();
    private final List<GlobalPos> lights = new ArrayList<>();

    BallDecor(ServerLevel level, Ballroom room) {
        Hall hall = room.hall();
        for (Vec3 at : room.candles()) {
            this.stand(level, FairProp.CANDLES, at, inward(hall, hall.side(at)), 0);
            this.light(level, BlockPos.containing(at.x, at.y + 1.2, at.z), 14);
        }
        for (int way = -1; way <= 1; way += 2) {
            this.roses(level, hall, way);
        }
        for (int d = STEP; d < hall.length(); d += STEP) {
            Vec3 at = hall.at(d, 0.0);
            this.light(level, BlockPos.containing(at.x, hall.floor() + 3.2, at.z), 15);
        }
        Balls.lights(level.getServer(), this.lights, true);
    }

    /** Die Vorderseite schaut zur Mitte des Saals. */
    private static Direction inward(Hall hall, double side) {
        return side > 0.0 ? hall.facing().getCounterClockWise() : hall.facing().getClockWise();
    }

    private void stand(ServerLevel level, FairProp kind, Vec3 at, Direction front, int value) {
        FairPropEntity thing = Fairground.PROP.get().create(level, EntitySpawnReason.EVENT);
        if (thing != null) {
            thing.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
            thing.stand(kind, front.get2DDataValue(), value);
            level.addFreshEntity(thing);
            this.things.add(thing);
        }
    }

    /** Auf dieser Seite Girlanden von Säule zu Säule (oder an der Wand entlang, wo es keine Säulen gibt). */
    private void roses(ServerLevel level, Hall hall, int way) {
        for (int s = 2; s <= 10; s++) {
            List<Integer> posts = new ArrayList<>();
            for (int d = 0; d < hall.length() - 0.5; d++) {
                if (post(level, hall, d, s * way) && !post(level, hall, d, (s - 1) * way)) {
                    posts.add(d);
                }
            }
            if (posts.size() < 3) {
                continue;
            }
            int from = posts.getFirst();
            for (int to : posts) {
                if (to - from < NEXT) {
                    continue;
                }
                if (to - from <= LAST) {
                    Vec3 at = hall.at((from + to) / 2.0, (s - FRONT) * way);
                    this.stand(level, FairProp.ROSES, new Vec3(at.x, hall.floor() + HIGH, at.z), inward(hall, way), (to - from) * 16);
                }
                from = to;
            }
            return;
        }
    }

    /** Steht hier (vom Boden bis über die Girlande) eine Säule oder Wand? */
    private static boolean post(ServerLevel level, Hall hall, int d, int s) {
        Vec3 at = hall.at(d, s);
        for (int y = 2; y <= 4; y++) {
            BlockPos pos = BlockPos.containing(at.x, hall.floor() + y + 0.1, at.z);
            if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private void light(ServerLevel level, BlockPos pos, int bright) {
        if (level.isLoaded(pos) && level.getBlockState(pos).isAir()) {
            level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, bright), Block.UPDATE_CLIENTS);
            this.lights.add(GlobalPos.of(level.dimension(), pos.immutable()));
        }
    }

    boolean has(FairPropEntity thing) {
        return this.things.contains(thing);
    }

    List<GlobalPos> lights() {
        return this.lights;
    }

    /** Wie viele davon gerade im Saal sind. */
    int count(FairProp kind) {
        return (int) this.things.stream().filter(thing -> !thing.isRemoved() && thing.kind() == kind).count();
    }

    /** Die Kerzen gehen aus, alles wird weggeräumt. */
    void away(MinecraftServer server) {
        for (FairPropEntity thing : this.things) {
            if (thing.isRemoved() || !(thing.level() instanceof ServerLevel level)) {
                continue;
            }
            if (thing.kind() == FairProp.CANDLES) {
                level.sendParticles(ParticleTypes.SMOKE, thing.getX(), thing.getY() + 1.75, thing.getZ(), 9, 0.3, 0.1, 0.3, 0.008);
                level.playSound(null, thing.blockPosition(), SoundEvents.CANDLE_EXTINGUISH, SoundSource.NEUTRAL, 0.7f, 0.9f + level.getRandom().nextFloat() * 0.2f);
            }
            thing.discard();
        }
        this.things.clear();
        List<GlobalPos> gone = this.lights.stream().filter(pos -> dark(server, pos)).toList();
        Balls.lights(server, gone, false);
        this.lights.removeAll(gone);
    }

    /** Macht dieses Licht aus; {@code false}: Dort ist die Welt gerade nicht geladen. */
    static boolean dark(MinecraftServer server, GlobalPos light) {
        ServerLevel level = server.getLevel(light.dimension());
        if (level == null) {
            return true;
        }
        if (!level.isLoaded(light.pos())) {
            return false;
        }
        if (level.getBlockState(light.pos()).is(Blocks.LIGHT)) {
            level.setBlock(light.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        return true;
    }
}
