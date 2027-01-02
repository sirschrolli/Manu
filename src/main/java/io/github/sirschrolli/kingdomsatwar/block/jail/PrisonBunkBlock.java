package io.github.sirschrolli.kingdomsatwar.block.jail;

import io.github.sirschrolli.kingdomsatwar.block.SeatBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Die Pritsche (seit 3.2.4): ein niedriges Brettergestell mit einer Lage Stroh. Im Kerker sitzt darauf ein Gefangener (das Pult des
 * Kerkermeisters sucht freie Pritschen in seiner Nähe); sonst setzt man sich wie auf eine Bank.
 */
public class PrisonBunkBlock extends SeatBlock {
    /** Höhe der Sitzfläche (Pixel): auf dem Stroh. */
    public static final double SEAT = 9.0;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 4, 0, 16, 9, 16), Block.box(0, 0, 0, 2, 4, 2), Block.box(14, 0, 0, 16, 4, 2),
            Block.box(0, 0, 14, 2, 4, 16), Block.box(14, 0, 14, 16, 4, 16));

    public PrisonBunkBlock(Properties properties) {
        super(SHAPE, SEAT, properties);
    }
}
