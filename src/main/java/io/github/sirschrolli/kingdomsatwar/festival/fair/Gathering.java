package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.festival.FestivalEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Was auf einem geschmückten Platz los ist (seit 2.0): Tanz und Spiele am Festtag ({@link Fair}) oder Buden und Gaukler am Markttag ({@link Market}). Gebaut wird nichts: Alles gehört zum
 * {@link FestivalEntity Platz} und verschwindet mit ihm. Nicht gespeichert – wird das Dorf neu geladen, kommen alle wieder.
 */
abstract class Gathering {
    /** So nah muss jemand sein, damit sich etwas rührt. */
    private static final double NEAR = 72.0;

    final FestivalEntity square;
    private boolean laid;
    private boolean awake;

    Gathering(FestivalEntity square) {
        this.square = square;
    }

    // =====================================================================================
    // Was jede Sorte Platz selbst weiß
    // =====================================================================================

    /** Aufbauen: {@code taken} sind die Stellen, die schon belegt sind (die Masten). */
    abstract void lay(ServerLevel level, List<AABB> taken);

    /** Ein Tick, solange jemand in der Nähe ist. */
    abstract void live(ServerLevel level);

    /** Fehlt jemand (ein Stück des Dorfs war nicht geladen)? */
    abstract boolean gone();

    abstract boolean has(Entity entity);

    /** Ein Spieler spricht einen der Leute an; {@code false}: Der hat ihm nichts zu sagen. */
    abstract boolean talk(ServerLevel level, ServerPlayer player, RevellerEntity who);

    abstract void click(ServerLevel level, ServerPlayer player, FairPropEntity prop);

    void hit(ServerLevel level, ServerPlayer player, FairPropEntity prop) {}

    /** Abbauen. */
    abstract void over(ServerLevel level);

    // =====================================================================================
    // Jeden Tick
    // =====================================================================================

    final void tick(ServerLevel level) {
        if (level.getGameTime() % 20 == 3 || !this.laid) {
            this.awake = level.getNearestPlayer(this.square.getX(), this.square.getY(), this.square.getZ(), NEAR, false) != null;
        }
        if (!this.awake) {
            return;
        }
        if (this.laid && level.getGameTime() % 100 == 57 && this.gone()) {
            this.over(level);                                                                  // (ein Stück des Dorfs war nicht geladen: alle noch einmal)
            this.laid = false;
        }
        if (!this.laid) {
            this.laid = true;
            List<AABB> taken = new ArrayList<>();
            // (die geschmückten Masten stehen nur im Bild, aber auch in einem Bild tanzt man nicht durch sie hindurch)
            for (int i = 0; i < this.square.count(); i++) {
                if (this.square.pole(i)) {
                    Vec3 pole = this.square.position().add(this.square.poleBase(i));
                    taken.add(new AABB(pole, pole).inflate(0.35, 2.0, 0.35));
                }
            }
            this.lay(level, taken);
        }
        this.live(level);
    }

    // =====================================================================================
    // Was beide brauchen
    // =====================================================================================

    static @Nullable RevellerEntity guest(ServerLevel level, String trade, boolean female, Vec3 at, float yaw) {
        RevellerEntity who = Fairground.REVELLER.get().create(level, EntitySpawnReason.EVENT);
        if (who != null) {
            settle(level, who, trade, female, at, yaw);
        }
        return who;
    }

    static void settle(ServerLevel level, RevellerEntity who, String trade, boolean female, Vec3 at, float yaw) {
        who.become(trade, TownNames.citizen(level.getRandom(), female), female, null);
        who.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        who.setYBodyRot(yaw);
        who.setYHeadRot(yaw);
        level.addFreshEntity(who);
    }

    static FairPropEntity prop(ServerLevel level, FairProp kind, int turn, Vec3 at) {
        FairPropEntity prop = new FairPropEntity(Fairground.PROP.get(), level);
        prop.become(kind, turn);
        prop.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        level.addFreshEntity(prop);
        return prop;
    }

    /** Der Feuerspeier: Alle paar Sekunden holt er Luft und speit eine Flamme ({@code great}: eine besonders große, weil ihm jemand etwas zugesteckt hat). */
    static void fire(ServerLevel level, RevellerEntity who, long t, boolean great) {
        if (t == 0) {
            who.act("speit_feuer");
        } else if (t == 14) {
            level.playSound(null, who, SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL, great ? 1.2f : 0.8f, great ? 0.8f : 1.1f);
        }
        if (t >= 13 && t < 28) {
            Vec3 ahead = Vec3.directionFromRotation(0.0f, who.getYRot());
            Vec3 mouth = who.position().add(0.0, 1.62, 0.0).add(ahead.scale(1.0));
            RandomSource random = level.getRandom();
            for (int i = 0; i < (great ? 12 : 5); i++) {
                double speed = (great ? 0.24 : 0.16) + random.nextDouble() * (great ? 0.24 : 0.16);
                level.sendParticles(ParticleTypes.FLAME, mouth.x, mouth.y, mouth.z, 0, ahead.x + (random.nextDouble() - 0.5) * 0.34, 0.30 + (random.nextDouble() - 0.5) * 0.3,
                        ahead.z + (random.nextDouble() - 0.5) * 0.34, speed);
            }
            if (t % 4 == 0) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, mouth.x + ahead.x * 1.8, mouth.y + 0.6, mouth.z + ahead.z * 1.8, 2, 0.2, 0.1, 0.2, 0.01);
            }
        }
    }
}
