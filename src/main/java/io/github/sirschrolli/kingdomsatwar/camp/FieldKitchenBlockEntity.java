package io.github.sirschrolli.kingdomsatwar.camp;

import io.github.sirschrolli.kingdomsatwar.economy.town.TownFood;
import io.github.sirschrolli.kingdomsatwar.registry.Camps;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Der Kessel der {@link FieldKitchenBlock Feldküche}: wie viel Eintopf darin ist (als Nährwert, eine Mahlzeit sind {@value TownFood#MEAL}). */
public class FieldKitchenBlockEntity extends BlockEntity {
    /** So viel Nährwert fasst der Kessel: gut fünfzig Mahlzeiten. */
    public static final int CAPACITY = 300;

    private int stock;

    public FieldKitchenBlockEntity(BlockPos pos, BlockState state) {
        super(Camps.FIELD_KITCHEN_ENTITY.get(), pos, state);
    }

    /** Wie viel Nährwert im Kessel ist. */
    public int stock() {
        return this.stock;
    }

    /** Für wie viele Mahlzeiten das reicht. */
    public int meals() {
        return this.stock / TownFood.MEAL;
    }

    /**
     * Gibt bis zu {@code count} Stück Essen mit je {@code nutrition} Nährwert hinein, solange der Kessel noch nicht voll ist (das
     * letzte Stück darf ihn überlaufen lassen – mehr als voll wird er nicht). Wie viele Stück genommen wurden.
     */
    public int add(int nutrition, int count) {
        if (nutrition <= 0 || count <= 0 || this.stock >= CAPACITY) {
            return 0;
        }
        int taken = Math.min(count, (CAPACITY - this.stock + nutrition - 1) / nutrition);
        this.setStock(Math.min(CAPACITY, this.stock + taken * nutrition));
        return taken;
    }

    /** Nimmt eine Mahlzeit heraus – {@code false}, wenn nicht mehr genug darin ist. */
    public boolean takeMeal() {
        if (this.stock < TownFood.MEAL) {
            return false;
        }
        this.setStock(this.stock - TownFood.MEAL);
        return true;
    }

    /** Für Tests und Vorführungen: den Kessel auf {@code stock} Nährwert füllen. */
    public void setStock(int stock) {
        this.stock = Math.max(0, Math.min(CAPACITY, stock));
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            BlockState state = this.getBlockState();
            boolean stew = this.stock >= TownFood.MEAL;
            if (state.hasProperty(FieldKitchenBlock.STEW) && state.getValue(FieldKitchenBlock.STEW) != stew) {
                this.level.setBlock(this.worldPosition, state.setValue(FieldKitchenBlock.STEW, stew), Block.UPDATE_ALL);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Stock", this.stock);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.stock = Math.max(0, Math.min(CAPACITY, input.getIntOr("Stock", 0)));
    }
}
