package io.github.sirschrolli.kingdomsatwar.enchant;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.Locks;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.NormalCraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;

/**
 * Abschreiben an der Werkbank (seit 1.1): ein Rezept mit fester Form, bei dem die Vorlage ({@code keeps}) im Feld liegen bleibt, alles andere
 * wird verbraucht. So verdoppelt man ein Buch mit „Reparatur“ – verzauberte Bücher lassen sich nicht stapeln, darum kommt eines heraus und das
 * alte bleibt, statt dass es gleich zwei wären. Im Rezeptbuch steht es wie jedes andere Rezept.
 */
public final class CopyingRecipe extends NormalCraftingRecipe {
    private static final MapCodec<CopyingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter(r -> r.commonInfo),
            CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(r -> r.bookInfo),
            ShapedRecipePattern.MAP_CODEC.forGetter(r -> r.pattern),
            Ingredient.CODEC.fieldOf("keeps").forGetter(r -> r.keeps),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(r -> r.result)).apply(i, CopyingRecipe::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, CopyingRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, r -> r.commonInfo,
            CraftingRecipe.CraftingBookInfo.STREAM_CODEC, r -> r.bookInfo,
            ShapedRecipePattern.STREAM_CODEC, r -> r.pattern,
            Ingredient.CONTENTS_STREAM_CODEC, r -> r.keeps,
            ItemStackTemplate.STREAM_CODEC, r -> r.result, CopyingRecipe::new);
    public static final RecipeSerializer<CopyingRecipe> SERIALIZER = new RecipeSerializer<>(CODEC, STREAM_CODEC);

    private final ShapedRecipePattern pattern;
    private final Ingredient keeps;
    private final ItemStackTemplate result;

    public CopyingRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, ShapedRecipePattern pattern, Ingredient keeps,
            ItemStackTemplate result) {
        super(commonInfo, bookInfo);
        this.pattern = pattern;
        this.keeps = keeps;
        this.result = result;
    }

    @Override
    public RecipeSerializer<CopyingRecipe> getSerializer() {
        return SERIALIZER;
    }

    @Override
    protected PlacementInfo createPlacementInfo() {
        return PlacementInfo.createFromOptionals(this.pattern.ingredients());
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return this.pattern.matches(input);
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return this.result.create();
    }

    /** Die Vorlage bleibt liegen. */
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> left = CraftingRecipe.defaultCraftingReminder(input);
        for (int slot = 0; slot < input.size(); slot++) {
            if (this.keeps.test(input.getItem(slot))) {
                left.set(slot, input.getItem(slot).copyWithCount(1));
            }
        }
        return left;
    }

    /** Die Vorlage gleicht dem Ergebnis: So steht auch im Rezeptbuch dabei, welches Buch in das Feld gehört. */
    @Override
    public List<RecipeDisplay> display() {
        SlotDisplay made = new SlotDisplay.ItemStackSlotDisplay(this.result);
        List<SlotDisplay> slots = this.pattern.ingredients().stream()
                .map(slot -> slot.map(needed -> needed.isSimple() ? needed.display() : made).orElse(SlotDisplay.Empty.INSTANCE)).toList();
        return List.of(new ShapedCraftingRecipeDisplay(this.pattern.width(), this.pattern.height(), slots,
                made, new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)));
    }

    /** Liegt alles richtig, nur steckt im Buch etwas anderes als Reparatur, erfährt es der Spieler (statt dass wortlos nichts herauskommt). */
    public static void hint(ServerPlayer player, CraftingInput grid) {
        if (grid.width() != 3 || grid.height() != 3 || !grid.getItem(4).is(Locks.BLANK_ENCHANTED_BOOK.get()) || !grid.getItem(1).is(Items.ENCHANTED_BOOK)) {
            return;
        }
        for (int slot = 0; slot < 9; slot++) {
            if (slot != 1 && slot != 4 && !grid.getItem(slot).is(Items.EXPERIENCE_BOTTLE)) {
                return;
            }
        }
        player.sendOverlayMessage(Component.translatable("item.kingdomsatwar.blank_enchanted_book.only_mending").withStyle(ChatFormatting.GOLD));
    }
}
