package io.github.sirschrolli.kingdomsatwar.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Umrisse der Sitzmöbel, jeweils mit der Vorderseite nach Norden (Lehne im Süden). Sie folgen den Modellen aus
 * {@code datagen/FurnitureModels}.
 */
public final class FurnitureShapes {
    /** Stuhl: vier gedrechselte Beine, ein Strohsitz auf 9 Pixel Höhe, die Leiterlehne mit Knäufen. */
    public static final VoxelShape CHAIR = Shapes.or(
            Block.box(2.6, 7.2, 2.6, 13.4, 9, 13.4),
            Block.box(2.4, 0, 2.2, 4.4, 7.2, 4.2), Block.box(11.6, 0, 2.2, 13.6, 7.2, 4.2),
            Block.box(2.4, 0, 11.6, 4.4, 20, 13.6), Block.box(11.6, 0, 11.6, 13.6, 20, 13.6),
            Block.box(4.4, 10.6, 12.3, 11.6, 17.8, 13.6));
    public static final double CHAIR_SEAT = 9;

    /** Bank: über die volle Breite, damit mehrere nebeneinander eine lange Bank ergeben. */
    public static final VoxelShape BENCH = Shapes.or(
            Block.box(0, 7, 3.3, 16, 9, 12.7),
            Block.box(1.3, 0, 4.4, 3.1, 7, 11.6), Block.box(12.9, 0, 4.4, 14.7, 7, 11.6),
            Block.box(0, 9, 12.4, 16, 16, 13.6));
    public static final double BENCH_SEAT = 9;

    /** Thron: Sockel, Sitzkissen, Armlehnen und eine hohe Lehne mit goldener Krone. */
    public static final VoxelShape THRONE = Shapes.or(
            Block.box(0, 0, 0, 16, 7, 16),
            Block.box(2, 7, 1.5, 14, 8.5, 13),
            Block.box(0, 7, 0.5, 2, 13, 13), Block.box(14, 7, 0.5, 16, 13, 13),
            Block.box(0, 7, 13, 16, 27, 16));
    public static final double THRONE_SEAT = 8.5;

    private FurnitureShapes() {}
}
