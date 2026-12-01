package io.github.sirschrolli.kingdomsatwar.brewing;

import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Der Inhalt der Brennblase (seit 2.2): bis zu {@value #INPUTS} Getränke einer Familie (ihre Güte je Flasche) und bis zu
 * {@value #OUTPUTS} fertige Brände. Über Feuer brennt sie aus je zwei Getränken in {@value #DISTILL_TICKS} Ticks einen Brand –
 * so gut wie die beiden im Mittel.
 */
public class StillBlockEntity extends BlockEntity {
    public static final int INPUTS = 4;
    public static final int OUTPUTS = 2;
    public static final int DISTILL_TICKS = 600;

    private BrewKind.@Nullable Family family;
    private final List<Integer> inputs = new ArrayList<>();
    private final List<Integer> outputs = new ArrayList<>();
    private int progress;

    public StillBlockEntity(BlockPos pos, BlockState state) {
        super(Brewery.STILL_ENTITY.get(), pos, state);
    }

    public int inputs() {
        return this.inputs.size();
    }

    public int outputs() {
        return this.outputs.size();
    }

    public BrewKind.@Nullable Family family() {
        return this.family;
    }

    /** Ein Getränk hinein (die leere Flasche bleibt in der Hand) oder mit einer Glasflasche einen Brand heraus. */
    public InteractionResult use(ItemStack stack, Player player, InteractionHand hand) {
        Level level = this.level;
        if (level == null) {
            return InteractionResult.PASS;
        }
        if (stack.is(Items.GLASS_BOTTLE)) {
            if (this.outputs.isEmpty() || this.family == null) {
                return InteractionResult.TRY_WITH_EMPTY_HAND;
            }
            if (!level.isClientSide()) {
                int quality = this.outputs.removeFirst();
                ItemStack spirit = Brew.drink(this.family.spirit(), quality, 0);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, spirit));
                level.playSound(null, this.worldPosition, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0f, 1.2f);
                if (this.inputs.isEmpty() && this.outputs.isEmpty()) {
                    this.family = null;
                }
                this.changed();
                if (player instanceof ServerPlayer server) {
                    io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(server, "kingdoms/distiller");
                }
            }
            return InteractionResult.SUCCESS;
        }
        BrewKind kind = BrewKind.ofDrink(stack.getItem());
        if (kind == null) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (this.inputs.size() >= INPUTS || this.family != null && this.family != kind.family()) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable(this.inputs.size() >= INPUTS ? "block.kingdomsatwar.still.full"
                        : "block.kingdomsatwar.still.mixed").withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            this.family = kind.family();
            this.inputs.add(Brew.quality(stack));
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
            level.playSound(null, this.worldPosition, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0f, 0.9f);
            this.changed();
            player.sendOverlayMessage(this.status());
        }
        return InteractionResult.SUCCESS;
    }

    /** Was darin ist und wie weit sie ist. */
    public Component status() {
        if (this.family == null) {
            return Component.translatable("block.kingdomsatwar.still.empty").withStyle(ChatFormatting.GRAY);
        }
        Component spirit = this.family.spirit().getDefaultInstance().getHoverName();
        MutableComponent line = Component.translatable("block.kingdomsatwar.still.contents", this.inputs.size(), INPUTS, spirit)
                .withStyle(ChatFormatting.GOLD);
        if (this.inputs.size() >= 2 && this.outputs.size() < OUTPUTS) {
            boolean hot = this.level != null && BrewKettleBlockEntity.heated(this.level, this.worldPosition);
            line.append(Component.literal(" · ").withStyle(ChatFormatting.GRAY)).append(hot
                    ? Component.translatable("block.kingdomsatwar.still.running", this.progress * 100 / DISTILL_TICKS).withStyle(ChatFormatting.YELLOW)
                    : Component.translatable("block.kingdomsatwar.brew_kettle.cold").withStyle(ChatFormatting.BLUE));
        } else if (this.inputs.size() < 2 && this.outputs.isEmpty()) {
            line.append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable("block.kingdomsatwar.still.needs_two").withStyle(ChatFormatting.GRAY));
        }
        if (!this.outputs.isEmpty()) {
            line.append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable("block.kingdomsatwar.still.ready", this.outputs.size(), spirit).withStyle(ChatFormatting.GREEN));
        }
        return line;
    }

    public void serverTick(ServerLevel level) {
        boolean running = this.inputs.size() >= 2 && this.outputs.size() < OUTPUTS && BrewKettleBlockEntity.heated(level, this.worldPosition);
        BlockState state = this.getBlockState();
        if (state.getValue(StillBlock.RUNNING) != running) {
            level.setBlock(this.worldPosition, state.setValue(StillBlock.RUNNING, running), Block.UPDATE_CLIENTS);
        }
        if (!running) {
            return;
        }
        this.progress++;
        if (this.progress % 40 == 0) {
            level.playSound(null, this.worldPosition, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.35f, 0.7f);
        }
        if (this.progress >= DISTILL_TICKS) {
            this.distil();
            level.playSound(null, this.worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8f, 0.9f);
        }
        if (this.progress % 20 == 0) {
            this.setChanged();
        }
    }

    /** Zwei Getränke werden zu einem Brand (auch für Tests). */
    public void distil() {
        if (this.inputs.size() < 2) {
            return;
        }
        int a = this.inputs.removeFirst();
        int b = this.inputs.removeFirst();
        this.outputs.add(Math.round((a + b) / 2.0f));
        this.progress = 0;
        this.changed();
    }

    private void changed() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        String family = input.getStringOr("family", "");
        this.family = family.isEmpty() ? null : BrewKind.Family.valueOf(family);
        this.inputs.clear();
        this.outputs.clear();
        for (String q : input.getStringOr("inputs", "").split(",")) {
            if (!q.isEmpty()) {
                this.inputs.add(Integer.parseInt(q));
            }
        }
        for (String q : input.getStringOr("outputs", "").split(",")) {
            if (!q.isEmpty()) {
                this.outputs.add(Integer.parseInt(q));
            }
        }
        this.progress = input.getIntOr("progress", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("family", this.family == null ? "" : this.family.name());
        output.putString("inputs", String.join(",", this.inputs.stream().map(String::valueOf).toList()));
        output.putString("outputs", String.join(",", this.outputs.stream().map(String::valueOf).toList()));
        output.putInt("progress", this.progress);
    }
}
