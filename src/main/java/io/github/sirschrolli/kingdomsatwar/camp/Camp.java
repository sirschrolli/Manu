package io.github.sirschrolli.kingdomsatwar.camp;

import io.github.sirschrolli.kingdomsatwar.registry.Camps;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.Nullable;

/**
 * Das Heerlager (seit 3.0.6): Zelte und Feldküchen in der Nähe der Soldaten. Gefunden werden sie wie die Betten der Dorfbewohner
 * über die Merkpunkte der Welt (das Kopfteil jedes {@link TentBlock Zelts}, jede {@link FieldKitchenBlock Feldküche}). Ein Soldat,
 * der zu einem Zelt unterwegs ist, hält es sich frei, bis er darin liegt (dann ist es belegt) – höchstens zehn Sekunden auf einmal.
 */
@EventBusSubscriber(modid = io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.MODID)
public final class Camp {
    /** So weit sucht ein Soldat nach einem Zelt und einer Feldküche (Blöcke) – so weit reicht auch das Feldlager am Tisch. */
    public static final int RANGE = 24;
    /** So lange hält ein Soldat sein Zelt frei, ohne sich neu zu melden (Ticks). */
    private static final long CLAIM_TICKS = 200L;

    private record Claim(UUID who, long until) {}

    private static final Map<GlobalPos, Claim> CLAIMS = new HashMap<>();

    private Camp() {}

    /** Ist an {@code pos} das Kopfteil eines Zelts? */
    public static boolean isTentHead(BlockState state) {
        return state.is(Camps.TENT.get()) && state.getValue(AbstractBedBlock.PART) == BedPart.HEAD;
    }

    /** Die Zelte (ihr Kopfteil) bis {@code radius} Blöcke um {@code center}, das nächste zuerst. */
    public static List<BlockPos> tents(ServerLevel level, BlockPos center, int radius) {
        return level.getPoiManager().findAllClosestFirstWithType(type -> type.is(Camps.TENT_POI.getKey()), pos -> true, center, radius,
                PoiManager.Occupancy.ANY).map(pair -> pair.getSecond()).filter(pos -> isTentHead(level.getBlockState(pos))).toList();
    }

    /** Ein freies Zelt für {@code who}: weder belegt noch von einem anderen auf dem Weg dorthin freigehalten (das nächste zuerst). */
    public static @Nullable BlockPos freeTent(ServerLevel level, BlockPos center, Entity who, @Nullable BlockPos avoid) {
        long now = level.getGameTime();
        for (BlockPos tent : tents(level, center, RANGE)) {
            if (tent.equals(avoid) || level.getBlockState(tent).getValue(AbstractBedBlock.OCCUPIED)) {
                continue;
            }
            Claim claim = CLAIMS.get(GlobalPos.of(level.dimension(), tent));
            if (claim == null || claim.until < now || claim.who.equals(who.getUUID())) {
                return tent;
            }
        }
        return null;
    }

    /** {@code who} hält sich das Zelt frei (erneut melden, solange er unterwegs ist). */
    public static void claim(ServerLevel level, BlockPos tent, Entity who) {
        CLAIMS.put(GlobalPos.of(level.dimension(), tent.immutable()), new Claim(who.getUUID(), level.getGameTime() + CLAIM_TICKS));
        if (CLAIMS.size() > 512) {
            long now = level.getGameTime();
            CLAIMS.values().removeIf(claim -> claim.until < now);
        }
    }

    /** {@code who} braucht das Zelt nicht mehr. */
    public static void release(ServerLevel level, BlockPos tent, Entity who) {
        GlobalPos key = GlobalPos.of(level.dimension(), tent);
        Claim claim = CLAIMS.get(key);
        if (claim != null && claim.who.equals(who.getUUID())) {
            CLAIMS.remove(key);
        }
    }

    /** Die Feldküchen bis {@code radius} Blöcke um {@code center}, die nächste zuerst. */
    public static List<FieldKitchenBlockEntity> kitchens(ServerLevel level, BlockPos center, int radius) {
        return level.getPoiManager().findAllClosestFirstWithType(type -> type.is(Camps.KITCHEN_POI.getKey()), pos -> true, center, radius,
                        PoiManager.Occupancy.ANY).map(pair -> level.getBlockEntity(pair.getSecond()))
                .filter(entity -> entity instanceof FieldKitchenBlockEntity).map(entity -> (FieldKitchenBlockEntity) entity).toList();
    }

    /** Eine Feldküche in Reichweite, in der noch eine Mahlzeit ist – oder {@code null}. */
    public static @Nullable FieldKitchenBlockEntity kitchenWithMeal(ServerLevel level, BlockPos center) {
        for (FieldKitchenBlockEntity kitchen : kitchens(level, center, RANGE)) {
            if (kitchen.meals() > 0) {
                return kitchen;
            }
        }
        return null;
    }

    /** Für das Fenster des Feldherrentischs: Zelte und Mahlzeiten im Feldlager um den Tisch (−1: keine Feldküche). */
    public record Info(int tents, int meals) {
        public static final Info NONE = new Info(0, -1);
    }

    public static Info info(ServerLevel level, BlockPos table) {
        int tents = tents(level, table, RANGE).size();
        List<FieldKitchenBlockEntity> kitchens = kitchens(level, table, RANGE);
        int meals = kitchens.isEmpty() ? -1 : kitchens.stream().mapToInt(FieldKitchenBlockEntity::meals).sum();
        return new Info(tents, meals);
    }

    /** Der Server hält an: Was freigehalten war, ist es nicht mehr. */
    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        CLAIMS.clear();
    }
}
