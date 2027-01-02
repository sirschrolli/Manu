package io.github.sirschrolli.kingdomsatwar.entity.dragon.wild;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Wen ein Drache ohne Herrn als Feind ansieht (seit 2.0): der wilde jeden Spieler, jeden fremden Drachen und alles, was Waffen trägt – Dorfbewohner und Vieh
 * verschont sein Odem –, der eines Drachenreiters die Feinde seines Reichs.
 */
public final class WildFoes {
    private WildFoes() {}

    public static boolean hates(DragonEntity dragon, LivingEntity entity) {
        if (entity == dragon.getTarget()) {
            return true;
        }
        if (dragon.isMount()) {
            return hatesForRealm(dragon, entity);
        }
        if (entity instanceof Player player) {
            return WildDragon.fair(player);
        }
        if (entity instanceof DragonEntity other) {
            return other.isMount() || other.isWild() && other.getTarget() == dragon
                    || other.isTame() && other.getStage().number() >= 3 && other.getBreed() != DragonBreed.PYGMY;
        }
        return entity instanceof SoldierEntity || entity instanceof AbstractGolem || entity instanceof RealmWarriorEntity
                || entity instanceof Mob mob && mob.getTarget() == dragon;
    }

    /** Der Drache eines Reiters: gegen die, mit denen sein Reich im Krieg liegt, und gegen jeden, der auf ihn losgeht. */
    private static boolean hatesForRealm(DragonEntity dragon, LivingEntity entity) {
        if (!(dragon.level() instanceof ServerLevel level) || !(dragon.getFirstPassenger() instanceof RealmWarriorEntity rider)) {
            return entity instanceof Mob mob && mob.getTarget() == dragon;
        }
        if (entity instanceof RealmWarriorEntity other) {
            return other.realm() != rider.realm() && other.getTarget() == dragon;
        }
        if (entity instanceof DragonEntity other && other.isWild()) {
            return true;
        }
        UUID side = side(entity);
        return side != null && !(entity instanceof Player player && !WildDragon.fair(player)) && RealmState.of(level).atWar(rider.realm(), side);
    }

    /** Zu welchem Spieler gehört dieses Wesen? */
    static @Nullable UUID side(LivingEntity entity) {
        if (entity instanceof Player) {
            return entity.getUUID();
        }
        if (entity instanceof SoldierEntity soldier) {
            return soldier.getOwnerId();
        }
        return entity instanceof DragonEntity dragon && dragon.getOwnerReference() != null ? dragon.getOwnerReference().getUUID() : null;
    }
}
