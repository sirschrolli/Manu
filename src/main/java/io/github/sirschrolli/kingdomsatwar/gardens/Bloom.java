package io.github.sirschrolli.kingdomsatwar.gardens;

import com.mojang.serialization.Codec;
import io.github.sirschrolli.kingdomsatwar.registry.EndBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Die zwanzig seltenen Blumen, von denen die Gärtnerin der Hängenden Gärten träumt (seit 2.0). Jede hat ihr eigenes Beet ({@link GardenPlan#beds()}, in derselben Reihenfolge): unten,
 * was in der Oberwelt wächst, weiter oben, was man aus dem Feenreich, dem Schattenreich, dem End und dem Reich der Leere mitbringen muss.
 */
public enum Bloom implements StringRepresentable {
    LAVENDER(ModBlocks.LAVENDER, 0x9A78D0),
    GARDEN_ROSE(ModBlocks.GARDEN_ROSE, 0xD8304A),
    BLUE_ORCHID(() -> Blocks.BLUE_ORCHID, 0x38B0F0),
    SUNFLOWER(() -> Blocks.SUNFLOWER, 0xF4C020),
    FIREWEED(ModBlocks.FIREWEED, 0xD458A8),
    FIRE_LILY(ModBlocks.FIRE_LILY, 0xF06820),
    FROST_FLOWER(ModBlocks.FROST_FLOWER, 0xBCE4F8),
    CACTUS_FLOWER(() -> Blocks.CACTUS_FLOWER, 0xF080B0),
    MOONFLOWER(ModBlocks.MOONFLOWER, 0xD8DCF8),
    GROVE_BELL(ModBlocks.GROVE_BELL, 0x80D8A0),
    TORCHFLOWER(() -> Blocks.TORCHFLOWER, 0xF08828),
    EYEBLOSSOM(() -> Blocks.OPEN_EYEBLOSSOM, 0xF8A040),
    MOONBELL(FaeBlocks.MOONBELL, 0x88C8F8),
    FAE_ROSE(FaeBlocks.FAE_ROSE, 0xF898D0),
    STARLACE(FaeBlocks.STARLACE, 0xF4F4FF),
    STAR_BLOSSOM(ShadowBlocks.STAR_BLOSSOM, 0xC8B8F8),
    LIFE_BLOSSOM(ModBlocks.LIFE_BLOSSOM, 0xF8B0C8),
    WITHER_ROSE(() -> Blocks.WITHER_ROSE, 0x2C2A30),
    ENDER_BELL(EndBlocks.ENDER_BELL, 0xB060E0),
    VOID_BLOOM(VoidBlocks.VOID_BLOOM, 0x6878F0);

    public static final Codec<Bloom> CODEC = StringRepresentable.fromEnum(Bloom::values);
    public static final List<Bloom> ALL = List.of(values());

    private final Supplier<? extends Block> flower;
    /** Die Farbe der Blütenblätter, die von dort herüberwehen. */
    public final int color;
    private final String id = this.name().toLowerCase(Locale.ROOT);

    Bloom(Supplier<? extends Block> flower, int color) {
        this.flower = flower;
        this.color = color;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public Block block() {
        return this.flower.get();
    }

    public ItemStack stack() {
        return new ItemStack(this.block());
    }

    /** So hoch wie zwei Blöcke? */
    public boolean tall() {
        return this.block() instanceof DoublePlantBlock;
    }

    /** Worin sie wächst: meist in dunkler Gartenerde, die Kaktusblüte in Sand, die Leerenblüte auf ihrem eigenen Moos. */
    public BlockState soil() {
        return switch (this) {
            case CACTUS_FLOWER -> Blocks.SAND.defaultBlockState();
            case VOID_BLOOM -> VoidBlocks.VOID_MOSS.get().defaultBlockState();
            case GROVE_BELL, LIFE_BLOSSOM -> Blocks.MOSS_BLOCK.defaultBlockState();
            default -> Blocks.COARSE_DIRT.defaultBlockState();
        };
    }

    /** Ist es diese Blume (auch wenn sie ihre Augen gerade geschlossen hat)? */
    public boolean grows(BlockState state) {
        return state.is(this.block()) || this == EYEBLOSSOM && state.is(Blocks.CLOSED_EYEBLOSSOM);
    }

    public static @Nullable Bloom of(ItemStack stack) {
        for (Bloom bloom : ALL) {
            if (stack.is(bloom.block().asItem()) || bloom == EYEBLOSSOM && stack.is(Blocks.CLOSED_EYEBLOSSOM.asItem())) {
                return bloom;
            }
        }
        return null;
    }

    /** Wo man sie findet. */
    public String hintKey() {
        return "gardens.kingdomsatwar.hint." + this.id;
    }
}
