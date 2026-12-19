package io.github.sirschrolli.kingdomsatwar.block;

import net.minecraft.core.BlockPos;
import net.minecraft.util.ColorRGBA;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SandBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Flugsand (seit 3.3.8): der Sand, den ein Sandsturm über eine Dünenruine geweht hat. Er sieht aus wie Sand und ist wie Sand – er
 * rieselt, und wer ihn abbaut, bekommt Sand –, nur weiß die Düne so, was der nächste Sturm wieder fortträgt
 * (siehe {@link io.github.sirschrolli.kingdomsatwar.worldgen.site.DuneRuin}).
 */
public class DriftSandBlock extends SandBlock {
    public DriftSandBlock(Properties properties) {
        super(new ColorRGBA(14406560), properties);
    }

    /** Mit dem Mausrad gewählt: Sand (einen eigenen Gegenstand hat der Flugsand nicht). */
    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(Blocks.SAND);
    }
}
