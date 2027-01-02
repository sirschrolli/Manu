package io.github.sirschrolli.kingdomsatwar.brewing;

import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Der Inhalt des Braukessels (seit 2.2): die Zutaten im Wasser (die Menge Wasser steht im Blockzustand), wie lange der Sud
 * schon kocht, und – sobald die erste Flasche abgefüllt ist – was er geworden ist und wie gut.
 * <p>
 * Die Güte: fünf Sterne, wenn genau die Zutaten des Rezepts darin sind und der Sud so lange kocht, wie er soll. Jede Zutat zu
 * viel oder zu wenig kostet einen Stern; zu kurz gekocht (unter 80 %) einen, roh (unter 50 %) drei; zu lange (über 130 %)
 * einen, über 180 % zwei. Über 250 % brennt er an – und gehört eine Zutat in keinen Sud, ist er ohnehin gepanscht.
 */
public class BrewKettleBlockEntity extends BlockEntity {
    /** So viele Flaschen gibt ein voller Kessel. */
    public static final int PORTIONS = 3;
    /** Ab diesem Anteil der Kochzeit ist der Sud gar, bis zu diesem ist er nicht verkocht, ab diesem brennt er an. */
    public static final float READY = 0.8f;
    public static final float OVERDONE = 1.3f;
    public static final float BURNT = 2.5f;

    private final Map<Item, Integer> ingredients = new LinkedHashMap<>();
    private int cook;
    /** Fest, sobald die erste Flasche abgefüllt ist (-1: noch nicht). */
    private int quality = -1;
    private @Nullable BrewKind kind;

    public BrewKettleBlockEntity(BlockPos pos, BlockState state) {
        super(Brewery.BREW_KETTLE_ENTITY.get(), pos, state);
    }

    // =====================================================================================
    // Abfragen
    // =====================================================================================

    public int water() {
        return this.getBlockState().getValue(BrewKettleBlock.LEVEL);
    }

    public Map<Item, Integer> ingredients() {
        return Map.copyOf(this.ingredients);
    }

    public int cookTicks() {
        return this.cook;
    }

    /** Der Sud, den diese Zutaten ergeben (nach ihren Sorten), oder keiner. */
    public @Nullable BrewKind recipe() {
        return BrewKind.exact(this.ingredients.keySet());
    }

    /** Steht Feuer, Glut oder Lava unter dem Kessel? */
    public static boolean heated(BlockGetter level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return CampfireBlock.isLitCampfire(below) || below.is(BlockTags.FIRE) || below.is(Blocks.MAGMA_BLOCK)
                || below.getFluidState().is(FluidTags.LAVA);
    }

    /** Wie weit die Kochzeit erreicht ist (Anteil, 1 = genau richtig). */
    public float doneness() {
        BrewKind recipe = this.recipe();
        return recipe == null ? 0.0f : this.cook / (float) recipe.cookTicks();
    }

    /**
     * Was aus dem Sud würde, wenn man ihn jetzt abfüllte: die Art (oder keine: gepanscht) und die Güte (0: gepanscht).
     */
    public Brew evaluate() {
        if (this.quality >= 0) {
            return new Brew(java.util.Optional.ofNullable(this.kind), this.quality, 0, 0);
        }
        BrewKind recipe = this.recipe();
        float done = this.doneness();
        if (recipe == null || done > BURNT) {
            return new Brew(java.util.Optional.empty(), 0, 0, 0);
        }
        int q = Brew.MAX_QUALITY;
        for (Map.Entry<Item, Integer> entry : recipe.recipe().entrySet()) {
            q -= Math.abs(this.ingredients.getOrDefault(entry.getKey(), 0) - entry.getValue());
        }
        if (done < 0.5f) {
            q -= 3;
        } else if (done < READY) {
            q -= 1;
        } else if (done > 1.8f) {
            q -= 2;
        } else if (done > OVERDONE) {
            q -= 1;
        }
        return new Brew(java.util.Optional.of(recipe), Mth.clamp(q, 1, Brew.MAX_QUALITY), 0, 0);
    }

    // =====================================================================================
    // Benutzen
    // =====================================================================================

    /** Ein Gegenstand in der Hand am Kessel: Wasser, Zutat oder Flasche (sonst nichts). */
    public InteractionResult use(ItemStack stack, Player player, InteractionHand hand) {
        Level level = this.level;
        if (level == null) {
            return InteractionResult.PASS;
        }
        int water = this.water();
        boolean fresh = this.ingredients.isEmpty() && this.quality < 0;
        // Wasser hinein: ein Eimer füllt den Kessel, eine Wasserflasche gibt eine Portion
        if (stack.is(Items.WATER_BUCKET)) {
            if (water >= PORTIONS || !fresh) {
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide()) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
                this.setWater(PORTIONS);
                level.playSound(null, this.worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0f, 1.0f);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.POTION) && stack.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS, PotionContents.EMPTY)
                .is(Potions.WATER)) {
            if (water >= PORTIONS || !fresh) {
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide()) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
                this.setWater(water + 1);
                level.playSound(null, this.worldPosition, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0f, 1.0f);
            }
            return InteractionResult.SUCCESS;
        }
        // Wasser wieder heraus (nur, solange nichts darin ist)
        if (stack.is(Items.BUCKET)) {
            if (water < PORTIONS || !fresh) {
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide()) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.WATER_BUCKET)));
                this.setWater(0);
                level.playSound(null, this.worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0f, 1.0f);
            }
            return InteractionResult.SUCCESS;
        }
        // abfüllen
        if (stack.is(Items.GLASS_BOTTLE)) {
            if (water <= 0 || this.ingredients.isEmpty()) {
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide()) {
                Brew brew = this.evaluate();
                this.quality = brew.quality();
                this.kind = brew.kind().orElse(null);
                ItemStack must = this.kind == null ? Brew.spoiledMust() : Brew.must(this.kind, this.quality);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, must));
                level.playSound(null, this.worldPosition, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0f, 1.0f);
                if (water - 1 <= 0) {
                    this.clear();
                } else {
                    this.setWater(water - 1);
                }
                if (this.kind != null && this.quality >= Brew.MAX_QUALITY && player instanceof net.minecraft.server.level.ServerPlayer server) {
                    io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(server, "kingdoms/brewmaster");
                }
            }
            return InteractionResult.SUCCESS;
        }
        // eine Zutat (nur ins Wasser, und nur bis abgefüllt wird); mit Schleichen der ganze Stapel
        if (BrewKind.isIngredient(stack.getItem())) {
            if (water <= 0 || this.quality >= 0) {
                if (!level.isClientSide()) {
                    player.sendOverlayMessage(Component.translatable(water <= 0 ? "block.kingdomsatwar.brew_kettle.no_water"
                            : "block.kingdomsatwar.brew_kettle.bottling").withStyle(ChatFormatting.GRAY));
                }
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide()) {
                int count = player.isShiftKeyDown() ? stack.getCount() : 1;
                Item item = stack.getItem();
                for (int i = 0; i < count; i++) {
                    if (stack.is(Items.HONEY_BOTTLE)) {
                        ItemStack rest = ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE));
                        player.setItemInHand(hand, rest);
                        stack = rest;
                    } else {
                        stack.consume(1, player);
                    }
                    this.ingredients.merge(item, 1, Integer::sum);
                    if (!stack.is(item)) {
                        break;
                    }
                }
                level.playSound(null, this.worldPosition, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4f, 1.4f);
                this.updateLiquid();
                this.setChanged();
                if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                    player.sendOverlayMessage(this.status());
                    io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(server, "kingdoms/brewing");
                }
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    /** Mit leerer Hand: was im Kessel ist und wie weit der Sud ist; mit Schleichen wird er ausgekippt. */
    public InteractionResult useEmpty(Player player) {
        if (this.level == null || this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && (this.water() > 0 || !this.ingredients.isEmpty())) {
            this.clear();
            this.level.playSound(null, this.worldPosition, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.8f, 0.8f);
            player.sendOverlayMessage(Component.translatable("block.kingdomsatwar.brew_kettle.emptied").withStyle(ChatFormatting.GRAY));
            return InteractionResult.SUCCESS;
        }
        player.sendOverlayMessage(this.status());
        return InteractionResult.SUCCESS;
    }

    /** Der Stand des Kessels in einer Zeile: Wasser, Zutaten, wohin der Sud geht, ob er gar ist. */
    public Component status() {
        int water = this.water();
        if (water <= 0) {
            return Component.translatable("block.kingdomsatwar.brew_kettle.empty").withStyle(ChatFormatting.GRAY);
        }
        if (this.ingredients.isEmpty()) {
            return Component.translatable("block.kingdomsatwar.brew_kettle.water", water, PORTIONS).withStyle(ChatFormatting.AQUA);
        }
        BrewKind candidate = BrewKind.candidate(this.ingredients.keySet());
        if (candidate == null) {
            return Component.translatable("block.kingdomsatwar.brew_kettle.spoiled").withStyle(ChatFormatting.DARK_GREEN);
        }
        MutableComponent line = Component.translatable("item.kingdomsatwar.brew_must." + candidate.getSerializedName()).withStyle(ChatFormatting.GOLD)
                .append(Component.literal(": ").withStyle(ChatFormatting.GRAY));
        boolean first = true;
        for (Map.Entry<Item, Integer> entry : candidate.recipe().entrySet()) {
            int have = this.ingredients.getOrDefault(entry.getKey(), 0);
            if (!first) {
                line.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
            }
            first = false;
            ChatFormatting color = have == entry.getValue() ? ChatFormatting.GREEN : have > entry.getValue() ? ChatFormatting.RED : ChatFormatting.WHITE;
            line.append(Component.literal(have + "/" + entry.getValue() + " ").withStyle(color))
                    .append(entry.getKey().getDefaultInstance().getHoverName().copy().withStyle(color));
        }
        if (this.level != null && !heated(this.level, this.worldPosition) && this.recipe() != null) {
            return line.append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable("block.kingdomsatwar.brew_kettle.cold").withStyle(ChatFormatting.BLUE));
        }
        if (this.recipe() != null) {
            float done = this.doneness();
            String key = done > BURNT ? "burnt" : done > OVERDONE ? "overdone" : done >= READY ? "ready" : "cooking";
            ChatFormatting color = done > BURNT ? ChatFormatting.DARK_RED : done > OVERDONE ? ChatFormatting.RED : done >= READY ? ChatFormatting.GREEN
                    : ChatFormatting.YELLOW;
            line.append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable("block.kingdomsatwar.brew_kettle." + key, Math.round(Math.min(done, 9.99f) * 100)).withStyle(color));
        }
        return line;
    }

    // =====================================================================================
    // Kochen
    // =====================================================================================

    public void serverTick(ServerLevel level) {
        if (this.water() <= 0) {
            return;
        }
        boolean hot = heated(level, this.worldPosition);
        BrewKind recipe = this.recipe();
        if (hot && !this.ingredients.isEmpty() && this.quality < 0) {
            float before = this.doneness();
            this.cook++;
            float after = this.doneness();
            if (recipe != null && before < READY && after >= READY) {
                // gar: ein heller Klang und goldene Funken
                level.playSound(null, this.worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8f, 1.2f);
                this.setChanged();
            }
            if (recipe != null && before <= BURNT && after > BURNT) {
                level.playSound(null, this.worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7f, 0.8f);
                this.updateLiquid();
                this.setChanged();
            }
            if (this.cook % 20 == 0) {
                this.setChanged();
            }
        }
        if (hot && level.getGameTime() % 6 == 0) {
            double x = this.worldPosition.getX() + 0.5;
            double y = this.worldPosition.getY() + 0.25 + 0.25 * this.water();
            double z = this.worldPosition.getZ() + 0.5;
            float done = this.doneness();
            if (recipe != null && this.quality < 0 && done >= READY && done <= OVERDONE) {
                level.sendParticles(new DustParticleOptions(0xFFD24A, 0.8f), x, y + 0.1, z, 2, 0.2, 0.05, 0.2, 0.0);
            } else if (recipe != null && this.quality < 0 && done > BURNT) {
                level.sendParticles(ParticleTypes.SMOKE, x, y + 0.1, z, 2, 0.2, 0.05, 0.2, 0.01);
            }
            if (level.getRandom().nextInt(8) == 0) {
                level.playSound(null, this.worldPosition, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.4f, 0.8f + level.getRandom().nextFloat() * 0.3f);
            }
        }
    }

    // =====================================================================================
    // Zustand
    // =====================================================================================

    private void setWater(int water) {
        if (this.level != null) {
            this.level.setBlock(this.worldPosition, this.getBlockState().setValue(BrewKettleBlock.LEVEL, Mth.clamp(water, 0, PORTIONS)), Block.UPDATE_ALL);
        }
        this.updateLiquid();
        this.setChanged();
    }

    /** Alles fort: kein Wasser, keine Zutaten. */
    public void clear() {
        this.ingredients.clear();
        this.cook = 0;
        this.quality = -1;
        this.kind = null;
        if (this.level != null) {
            this.level.setBlock(this.worldPosition, this.getBlockState().setValue(BrewKettleBlock.LEVEL, 0)
                    .setValue(BrewKettleBlock.LIQUID, BrewKettleBlock.Liquid.WATER), Block.UPDATE_ALL);
        }
        this.setChanged();
    }

    /** Die Farbe im Kessel: Wasser, die Farbe des werdenden Suds oder trübes Grün (gepanscht oder angebrannt). */
    private void updateLiquid() {
        if (this.level == null) {
            return;
        }
        BrewKettleBlock.Liquid liquid;
        if (this.ingredients.isEmpty()) {
            liquid = BrewKettleBlock.Liquid.WATER;
        } else {
            BrewKind candidate = BrewKind.candidate(this.ingredients.keySet());
            liquid = candidate == null || this.recipe() != null && this.doneness() > BURNT ? BrewKettleBlock.Liquid.SPOILED
                    : BrewKettleBlock.Liquid.of(candidate);
        }
        BlockState state = this.getBlockState();
        if (state.getValue(BrewKettleBlock.LIQUID) != liquid) {
            this.level.setBlock(this.worldPosition, state.setValue(BrewKettleBlock.LIQUID, liquid), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.ingredients.clear();
        for (String entry : input.getStringOr("ingredients", "").split(",")) {
            int at = entry.lastIndexOf('*');
            if (at <= 0) {
                continue;
            }
            Identifier id = Identifier.tryParse(entry.substring(0, at));
            int count = Integer.parseInt(entry.substring(at + 1));
            if (id != null) {
                BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> this.ingredients.put(item, count));
            }
        }
        this.cook = input.getIntOr("cook", 0);
        this.quality = input.getIntOr("quality", -1);
        String kind = input.getStringOr("kind", "");
        this.kind = kind.isEmpty() ? null : BrewKind.byName(kind);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        StringBuilder list = new StringBuilder();
        for (Map.Entry<Item, Integer> entry : this.ingredients.entrySet()) {
            if (!list.isEmpty()) {
                list.append(',');
            }
            list.append(BuiltInRegistries.ITEM.getKey(entry.getKey())).append('*').append(entry.getValue());
        }
        output.putString("ingredients", list.toString());
        output.putInt("cook", this.cook);
        output.putInt("quality", this.quality);
        output.putString("kind", this.kind == null ? "" : this.kind.getSerializedName());
    }

    /** Für Tests: genau diese Zutaten und Kochzeit (Wasser über den Blockzustand). */
    public void setForTest(Map<Item, Integer> ingredients, int cook) {
        this.ingredients.clear();
        this.ingredients.putAll(ingredients);
        this.cook = cook;
        this.quality = -1;
        this.kind = null;
        this.updateLiquid();
        this.setChanged();
    }

    @Override
    public @Nullable ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(this.problemPath(),
                org.slf4j.LoggerFactory.getLogger(BrewKettleBlockEntity.class))) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
            this.saveAdditional(output);
            return output.buildResult();
        }
    }

    /** Für die Anzeige in Tests und Vorführungen: die Zutaten als Liste. */
    public List<Map.Entry<Item, Integer>> ingredientList() {
        return List.copyOf(this.ingredients.entrySet());
    }
}
