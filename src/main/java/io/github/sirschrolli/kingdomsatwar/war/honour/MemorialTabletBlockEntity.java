package io.github.sirschrolli.kingdomsatwar.war.honour;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.network.FallenBookPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.Honour;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Was auf einer Tafel steht: ihre Namen aus dem {@link FallenBook}, und die Blumen, die davor liegen. */
public class MemorialTabletBlockEntity extends BlockEntity {
    /** Namen auf der ersten Tafel (unter der Überschrift) und auf jeder weiteren. */
    public static final int FIRST = 4;
    public static final int LINES = 7;
    /** So viele Blumen liegen höchstens davor, und so viele Tage bleiben sie. */
    public static final int FLOWERS = 6;
    private static final int LASTS = 3;

    private @Nullable UUID owner;
    private List<Component> names = List.of();
    private int total;
    private List<ItemStack> flowers = new ArrayList<>();
    private long flowerDay = Long.MIN_VALUE;
    /** So viele Blöcke tiefer als die Tafel liegt der Boden davor. */
    private int drop;

    public MemorialTabletBlockEntity(BlockPos pos, BlockState state) {
        super(Honour.MEMORIAL_TABLET_ENTITY.get(), pos, state);
    }

    public int page() {
        BlockState state = this.getBlockState();
        return state.hasProperty(MemorialTabletBlock.PAGE) ? state.getValue(MemorialTabletBlock.PAGE) : 0;
    }

    public List<Component> names() {
        return this.names;
    }

    public int total() {
        return this.total;
    }

    public List<ItemStack> flowers() {
        return this.flowers;
    }

    public int drop() {
        return this.drop;
    }

    void belongsTo(UUID owner) {
        this.owner = owner;
        this.setChanged();
    }

    /** Für Prüfungen: Diese Tafel gehört {@code owner}. */
    public void claim(UUID owner) {
        this.belongsTo(owner);
    }

    /** Wessen Gefallene: die des Herrn der Siedlung, sonst die dessen, der die Tafel gesetzt hat. */
    public @Nullable UUID lord(ServerLevel level) {
        Town town = Towns.of(level.getServer()).at(level.dimension(), this.worldPosition);
        return town == null ? this.owner : town.owner();
    }

    void tick(ServerLevel level) {
        if ((level.getGameTime() + this.worldPosition.hashCode()) % 40 == 0) {
            this.refresh(level);
        }
    }

    /** Liest die Namen dieser Tafel neu aus dem Buch; welke Blumen verschwinden. */
    public void refresh(ServerLevel level) {
        UUID lord = this.lord(level);
        int page = this.page();
        List<FallenBook.Fallen> all = lord == null ? List.of() : FallenBook.of(level.getServer(), lord);
        int from = page == 0 ? 0 : FIRST + (page - 1) * LINES;
        int to = Math.min(all.size(), from + (page == 0 ? FIRST : LINES));
        List<Component> now = new ArrayList<>();
        for (int i = from; i < to; i++) {
            now.add(all.get(i).name());
        }
        int count = lord == null ? 0 : FallenBook.total(level.getServer(), lord);
        boolean changed = count != this.total || !now.equals(this.names);
        if (!this.flowers.isEmpty() && PlayerRealms.day(level.getServer()) >= this.flowerDay + LASTS) {
            this.flowers = new ArrayList<>();
            changed = true;
        }
        int deep = this.floor(level);
        if (changed || deep != this.drop) {
            this.names = List.copyOf(now);
            this.total = count;
            this.drop = deep;
            this.sync(level);
        }
    }

    private int floor(ServerLevel level) {
        Direction facing = this.getBlockState().getValue(MemorialTabletBlock.FACING);
        BlockPos front = this.worldPosition.relative(facing);
        for (int i = 0; i < 4; i++) {
            BlockPos below = front.below(i + 1);
            if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                return i;
            }
        }
        return 0;
    }

    private void sync(ServerLevel level) {
        this.setChanged();
        level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Jemand legt eine Blume nieder. */
    public void flower(ServerPlayer player, ItemStack stack) {
        if (!(this.level instanceof ServerLevel level)) {
            return;
        }
        if (this.flowers.size() >= FLOWERS) {
            this.flowers.removeFirst();
        }
        this.flowers.add(stack.copyWithCount(1));
        this.flowerDay = PlayerRealms.day(level.getServer());
        this.drop = this.floor(level);
        stack.consume(1, player);
        this.sync(level);
        Direction facing = this.getBlockState().getValue(MemorialTabletBlock.FACING);
        BlockPos at = this.worldPosition.relative(facing).below(this.drop);
        level.playSound(null, at, SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.BLOCKS, 0.9f, 1.0f);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, 5, 0.3, 0.15, 0.3, 0.0);
        UUID lord = this.lord(level);
        if (lord != null && FallenBook.total(level.getServer(), lord) > 0 && FallenBook.remember(level.getServer(), lord)) {
            level.playSound(null, this.worldPosition, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.0f, 0.8f);
            player.sendSystemMessage(Component.translatable("honour.kingdomsatwar.memorial.flowers").withStyle(ChatFormatting.GOLD));
            Achievements.grant(player, "kingdoms/never_forgotten");
        } else {
            player.sendOverlayMessage(Component.translatable("honour.kingdomsatwar.memorial.flower").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Öffnet das Buch der Gefallenen. */
    public void open(ServerPlayer player) {
        if (!(this.level instanceof ServerLevel level)) {
            return;
        }
        UUID lord = this.lord(level);
        List<FallenBook.Fallen> all = lord == null ? List.of() : FallenBook.of(level.getServer(), lord);
        ModNetwork.send(player, new FallenBookPayload(lord == null ? 0 : FallenBook.total(level.getServer(), lord), all));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("Owner", UUIDUtil.CODEC, this.owner);
        if (!this.names.isEmpty()) {
            output.store("Names", ComponentSerialization.CODEC.listOf(), this.names);
        }
        output.putInt("Total", this.total);
        output.putInt("Drop", this.drop);
        if (!this.flowers.isEmpty()) {
            output.store("Flowers", ItemStack.CODEC.listOf(), this.flowers);
            output.putLong("FlowerDay", this.flowerDay);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
        this.names = input.read("Names", ComponentSerialization.CODEC.listOf()).orElse(List.of());
        this.total = input.getIntOr("Total", 0);
        this.drop = input.getIntOr("Drop", 0);
        this.flowers = new ArrayList<>(input.read("Flowers", ItemStack.CODEC.listOf()).orElse(List.of()));
        this.flowerDay = input.getLongOr("FlowerDay", Long.MIN_VALUE);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveCustomOnly(registries);
    }
}
