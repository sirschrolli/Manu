package io.github.sirschrolli.kingdomsatwar.block.entity;

import io.github.sirschrolli.kingdomsatwar.registry.Borders;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Ein Grenzstein (seit 3.0.1) weiß, wessen Land vor und hinter ihm liegt: vorn (in Blickrichtung des Blocks) und hinten je ein
 * Reich (seine Kennung) oder das Land einer Siedlung ({@value #TOWN_PREFIX}Kennung). Hat ihn ein Spieler gesetzt, um sein Land
 * abzustecken, weiß er auch, zu welcher Siedlung er gehört. Das Spiel kennt beide Seiten und malt ihre Wappen auf den Stein.
 */
public class BorderStoneBlockEntity extends BlockEntity {
    /** So beginnt eine Seite, hinter der das Land einer Siedlung liegt (dahinter ihre Kennung). */
    public static final String TOWN_PREFIX = "town:";

    private String front = "";
    private String back = "";
    private @Nullable UUID town;

    public BorderStoneBlockEntity(BlockPos pos, BlockState state) {
        super(Borders.BORDER_STONE_ENTITY.get(), pos, state);
    }

    /** Wessen Land vor dem Stein liegt (in seiner Blickrichtung): Kennung eines Reichs, {@value #TOWN_PREFIX}…, oder leer. */
    public String front() {
        return this.front;
    }

    /** Wessen Land hinter dem Stein liegt. */
    public String back() {
        return this.back;
    }

    /** Die Siedlung, deren Land dieser Stein absteckt ({@code null}: ein Grenzstein der Reiche). */
    public @Nullable UUID town() {
        return this.town;
    }

    /** Ein Grenzstein zwischen zwei Reichen (nicht von einem Spieler gesetzt)? */
    public boolean betweenRealms() {
        return this.town == null && (!this.front.isEmpty() || !this.back.isEmpty());
    }

    public void setSides(String front, String back) {
        this.front = front;
        this.back = back;
        this.changed();
    }

    public void setTown(@Nullable UUID town) {
        this.town = town;
        this.changed();
    }

    private void changed() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Die Seite für eine Siedlung. */
    public static String townSide(UUID town) {
        return TOWN_PREFIX + town;
    }

    /** Ist ein Reich untergegangen, trägt der Stein (beim nächsten Laden) das Wappen dessen, das heute dort herrscht. */
    private static String today(String side) {
        return side.isEmpty() || side.startsWith(TOWN_PREFIX) ? side
                : io.github.sirschrolli.kingdomsatwar.war.fall.Successions.now(io.github.sirschrolli.kingdomsatwar.war.Realm.byId(side)).id();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.front = today(input.getStringOr("Front", ""));
        this.back = today(input.getStringOr("Back", ""));
        this.town = input.read("Town", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("Front", this.front);
        output.putString("Back", this.back);
        output.storeNullable("Town", UUIDUtil.CODEC, this.town);
    }

    @Override
    public @Nullable ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveCustomOnly(registries);
    }
}
