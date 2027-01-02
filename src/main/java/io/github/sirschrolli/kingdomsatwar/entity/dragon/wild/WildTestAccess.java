package io.github.sirschrolli.kingdomsatwar.entity.dragon.wild;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/** Was Tests und Vorführungen von den wilden Drachen brauchen (im Spiel benutzt es niemand). */
public final class WildTestAccess {
    private WildTestAccess() {}

    public static WildLairs.Lair settle(ServerLevel level, BlockPos core, DragonBreed breed, boolean elder) {
        return WildLairs.settle(level, core, breed, elder);
    }

    public static WildLairs.@Nullable Lair at(ServerLevel level, BlockPos core) {
        return WildLairs.of(level).at(core);
    }

    public static void forget(ServerLevel level, BlockPos core) {
        WildLairs.forget(level, core);
    }

    /** Als stünde der Hort schon lange leer. */
    public static void longAgo(ServerLevel level, WildLairs.Lair lair) {
        lair.since = level.getGameTime() - WildLairs.EMPTY_FOR - 10L;
    }

    public static @Nullable DragonEntity wake(ServerLevel level, WildLairs.Lair lair, BlockPos nest) {
        return WildDragon.wake(level, lair, nest, 0.0f);
    }

    public static @Nullable DragonEntity raid(ServerLevel level, WildLairs.Lair lair, BlockPos center) {
        return WildRaids.begin(level, lair, center);
    }

    /** Als wäre er schon lange genug am Boden und ausgeruht genug für einen Griff. */
    public static void restless(DragonEntity dragon) {
        dragon.wild().restless();
    }

    /** Was er gerade vorhat (für Fehlermeldungen). */
    public static String state(DragonEntity dragon) {
        return dragon.wild().describe();
    }

    public static boolean over(ServerLevel level, BlockPos pos) {
        return WildRaids.over(level, pos);
    }
}
