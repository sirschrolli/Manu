package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Die Blockentität der Trophäe: Sie trägt nichts, außer (nur im Spiel des Betrachters) dem kleinen Bild des Gegners, das gezeichnet wird
 * – ein Wesen, das nie in die Welt kommt.
 */
public class DungeonTrophyBlockEntity extends BlockEntity {
    private @Nullable Entity statue;

    public DungeonTrophyBlockEntity(BlockPos pos, BlockState state) {
        super(DungeonSpoils.TROPHY_ENTITY.get(), pos, state);
    }

    /** Das Bild des Gegners (einmal angelegt; null, wenn es keins gibt). */
    public @Nullable Entity statue(Level level) {
        if (this.statue == null && this.getBlockState().getBlock() instanceof DungeonTrophyBlock trophy) {
            this.statue = trophy.boss().create(level, EntitySpawnReason.LOAD);
            if (this.statue != null) {
                // (wie das Wesen im Spawner: eine Nummer, die nie in der Welt vorkommt)
                this.statue.setId(-1);
            }
            if (this.statue instanceof Mob mob) {
                mob.setNoAi(true);
            }
        }
        return this.statue;
    }
}
