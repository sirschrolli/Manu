package io.github.sirschrolli.kingdomsatwar.block;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WoolCarpetBlock;
import org.jspecify.annotations.Nullable;

/** Die Decke auf einem Tisch (2.0): keine oder eine in den sechzehn Farben der Teppiche, aus denen man sie auflegt. */
public enum TableCloth implements StringRepresentable {
    NONE(null),
    WHITE(DyeColor.WHITE), ORANGE(DyeColor.ORANGE), MAGENTA(DyeColor.MAGENTA), LIGHT_BLUE(DyeColor.LIGHT_BLUE), YELLOW(DyeColor.YELLOW), LIME(DyeColor.LIME),
    PINK(DyeColor.PINK), GRAY(DyeColor.GRAY), LIGHT_GRAY(DyeColor.LIGHT_GRAY), CYAN(DyeColor.CYAN), PURPLE(DyeColor.PURPLE), BLUE(DyeColor.BLUE), BROWN(DyeColor.BROWN),
    GREEN(DyeColor.GREEN), RED(DyeColor.RED), BLACK(DyeColor.BLACK);

    private final @Nullable DyeColor color;

    TableCloth(@Nullable DyeColor color) {
        this.color = color;
    }

    @Override
    public String getSerializedName() {
        return this.color == null ? "none" : this.color.getSerializedName();
    }

    /** Die Decke in dieser Farbe. */
    public static TableCloth of(DyeColor color) {
        for (TableCloth cloth : values()) {
            if (cloth.color == color) {
                return cloth;
            }
        }
        return NONE;
    }

    /** Die Decke, die aus diesem Teppich wird (oder {@link #NONE}). */
    static TableCloth of(ItemStack stack) {
        return Block.byItem(stack.getItem()) instanceof WoolCarpetBlock carpet ? of(carpet.getColor()) : NONE;
    }

    /** Der Teppich, den man beim Abnehmen zurückbekommt. */
    ItemStack carpet() {
        if (this.color == null) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(this.color.getSerializedName() + "_carpet"));
        return new ItemStack(item);
    }
}
