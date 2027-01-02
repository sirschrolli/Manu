package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Merkt sich (nur auf dem Bildschirm), wann jemand an die Schnur gestoßen ist: Danach schwingt sie eine Weile. */
public class TrinketBlockEntity extends BlockEntity {
    /** Spielzeit der letzten Berührung. */
    private long touched = Long.MIN_VALUE / 2;
    /** Der Server: So lange (Spielzeit) läutet es nicht noch einmal. */
    long quiet;

    public TrinketBlockEntity(BlockPos pos, BlockState state) {
        super(MagpieGuild.TRINKET_ENTITY.get(), pos, state);
    }

    /** So lange (Ticks) ist das her. */
    public float since(float partialTicks) {
        return this.level == null ? 10_000.0f : Math.min(10_000.0f, this.level.getGameTime() - this.touched + partialTicks);
    }

    @Override
    public boolean triggerEvent(int id, int data) {
        if (id == 1) {
            if (this.level != null) {
                this.touched = this.level.getGameTime();
            }
            return true;
        }
        return super.triggerEvent(id, data);
    }
}
