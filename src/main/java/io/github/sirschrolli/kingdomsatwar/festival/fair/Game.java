package io.github.sirschrolli.kingdomsatwar.festival.fair;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Ein Spiel auf dem Dorffest (seit 2.0): das Gerät, der Platz und wer dort mitspielt. */
abstract class Game {
    final Fair fair;
    final FairPropEntity prop;
    final Ground.Plot plot;
    /** Festgäste, die nur zu diesem Spiel gehören. */
    final List<RevellerEntity> people = new ArrayList<>();

    Game(Fair fair, FairPropEntity prop, Ground.Plot plot) {
        this.fair = fair;
        this.prop = prop;
        this.plot = plot;
    }

    /** Ein Ort auf dem Platz: so weit nach rechts (von vorn gesehen nach links) und so weit nach vorn von der Mitte. */
    Vec3 at(double side, double front) {
        return at(this.plot, side, front);
    }

    static Vec3 at(Ground.Plot plot, double side, double front) {
        Vec3 ahead = Revel.ahead(plot.turn());
        return plot.at().add(ahead.scale(front)).add(-ahead.z * side, 0.0, ahead.x * side);
    }

    static float yaw(Vec3 direction) {
        return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
    }

    abstract void click(ServerLevel level, ServerPlayer player);

    void hit(ServerLevel level, ServerPlayer player) {}

    void tick(ServerLevel level) {}

    /** Das Fest ist vorbei: alle loslassen. */
    void over(ServerLevel level) {}
}
