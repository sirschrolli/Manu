package io.github.sirschrolli.kingdomsatwar.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import java.util.Optional;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Wo eine Truhe eines Dungeons steht (seit 3.2.7): wenigstens auf Ebene {@code min_floor} (0 ist die oberste, jede weitere liegt
 * {@link DungeonRealm#FLOOR_PITCH} Blöcke tiefer) und, wenn angegeben, in einem Dungeon der Art {@code theme}. So wird die Beute Etage
 * für Etage besser, und jede Dungeonart hat ihre eigene. (Auf dem Testserver, wo eine Welt alle Dungeonwelten vertritt, zählt die Art
 * des Dungeons, in dessen Bereich die Truhe steht.)
 */
public record DungeonDepthCondition(int minFloor, Optional<DungeonTheme> theme) implements LootItemCondition {
    public static final MapCodec<DungeonDepthCondition> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(0, DungeonPlan.MAX_FLOORS - 1).optionalFieldOf("min_floor", 0).forGetter(DungeonDepthCondition::minFloor),
            DungeonTheme.CODEC.optionalFieldOf("theme").forGetter(DungeonDepthCondition::theme)
    ).apply(i, DungeonDepthCondition::new));

    @Override
    public MapCodec<? extends LootItemCondition> codec() {
        return ModLootConditions.DUNGEON_DEPTH.get();
    }

    @Override
    public Set<ContextKey<?>> getReferencedContextParams() {
        return Set.of(LootContextParams.ORIGIN);
    }

    @Override
    public boolean test(LootContext context) {
        Vec3 origin = context.getOptional(LootContextParams.ORIGIN);
        if (origin == null) {
            return false;
        }
        ServerLevel level = context.getLevel();
        if (this.minFloor > 0 && floor(level, origin) < this.minFloor) {
            return false;
        }
        return this.theme.isEmpty() || this.theme.get() == theme(level, origin);
    }

    /** Auf welcher Ebene eines Dungeons dieser Punkt liegt (−1: in keiner Dungeonwelt, oder zwischen den Ebenen). */
    public static int floor(ServerLevel level, Vec3 at) {
        return DungeonWorlds.isRealm(level) ? DungeonRealm.floorOf(at.y) : -1;
    }

    /** Die Art des Dungeons an diesem Punkt – oder {@code null} außerhalb der Dungeonwelten. */
    public static @Nullable DungeonTheme theme(ServerLevel level, Vec3 at) {
        DungeonTheme theme = DungeonTheme.of(level.dimension());
        if (theme != null || !DungeonWorlds.isRealm(level)) {
            return theme;
        }
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(level.getServer()).byIndex(DungeonRealm.index(at.x));
        return dungeon != null ? dungeon.theme() : null;
    }

    /** Die Truhe steht auf Ebene {@code floor} oder tiefer. */
    public static LootItemCondition.Builder deep(int floor) {
        return () -> new DungeonDepthCondition(floor, Optional.empty());
    }

    /** Die Truhe steht auf Ebene {@code floor} oder tiefer, in einem Dungeon der Art {@code theme}. */
    public static LootItemCondition.Builder deep(int floor, DungeonTheme theme) {
        return () -> new DungeonDepthCondition(floor, Optional.of(theme));
    }
}
