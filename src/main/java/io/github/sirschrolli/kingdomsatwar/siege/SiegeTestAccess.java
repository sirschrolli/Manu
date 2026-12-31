package io.github.sirschrolli.kingdomsatwar.siege;

import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/** Was Tests und Vorführungen von Kanonen und einstürzenden Mauern brauchen (im Spiel benutzt es niemand). */
public final class SiegeTestAccess {
    private SiegeTestAccess() {}

    /**
     * Eine gedachte Mauer (19 breit, {@code thick} dick, 14 hoch über drei Schichten Boden) mit einem Loch von {@code hole} Blöcken Breite, drei hoch, {@code deep} tief: Wie viele Blöcke
     * fallen?
     */
    public static int wall(int thick, int hole, int deep) {
        WallCollapse.Window window = new WallCollapse.Window(0, 0, 0, 18, 31, 18);
        boolean[] was = new boolean[window.size()];
        for (int x = 0; x < 19; x++) {
            for (int z = 0; z < 19; z++) {
                for (int y = 0; y < 17; y++) {
                    was[window.at(x, y, z)] = y < 3 || z >= 8 && z < 8 + thick;
                }
            }
        }
        boolean[] now = was.clone();
        for (int x = 9 - hole / 2; x <= 9 + hole / 2 && hole > 0; x++) {
            for (int z = 8; z < 8 + deep; z++) {
                for (int y = 4; y < 7; y++) {
                    now[window.at(x, y, z)] = false;
                }
            }
        }
        Set<Integer> falls = new HashSet<>(WallCollapse.loose(window, was, now));
        return falls.size();
    }

    public static int repair(ServerLevel level) {
        return WallCollapse.repair(level, true);
    }

    public static @Nullable SiegeWeaponEntity gun(ServerLevel level, Realm realm, BlockPos post, BlockPos center) {
        return CastleGuns.place(level, realm, post, center);
    }

    public static boolean manned(ServerLevel level, SiegeWeaponEntity gun) {
        return CastleGuns.gunner(level, gun) != null;
    }

    public static net.minecraft.world.InteractionResult seize(ServerLevel level, SiegeWeaponEntity gun, net.minecraft.world.entity.player.Player player) {
        return CastleGuns.seize(level, gun, player);
    }
}
