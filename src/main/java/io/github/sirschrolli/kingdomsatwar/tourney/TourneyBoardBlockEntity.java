package io.github.sirschrolli.kingdomsatwar.tourney;

import io.github.sirschrolli.kingdomsatwar.registry.Tourneys;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Die Turniertafel als Blockobjekt (seit 3.0.5): Hier steht, welches {@link Tourney Turnier} gerade läuft; jeden Tick führt
 * {@link Joust} den Ritter und zählt die Gänge. Wird die Tafel abgebaut, ist das Turnier aus.
 */
public class TourneyBoardBlockEntity extends BlockEntity {
    private @Nullable Tourney tourney;

    public TourneyBoardBlockEntity(BlockPos pos, BlockState state) {
        super(Tourneys.TOURNEY_BOARD_ENTITY.get(), pos, state);
    }

    /** Das laufende Turnier (oder {@code null}). */
    public @Nullable Tourney tourney() {
        return this.tourney;
    }

    void setTourney(@Nullable Tourney tourney) {
        this.tourney = tourney;
        this.setChanged();
    }

    static void serverTick(ServerLevel level, TourneyBoardBlockEntity board) {
        if (board.tourney != null) {
            Joust.tick(level, board, board.tourney);
            board.setChanged();
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.tourney != null && this.level instanceof ServerLevel level) {
            Tournament.abort(level, this, "tourney.kingdomsatwar.aborted.board");
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.tourney = input.child("Tourney").map(Tourney::load).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (this.tourney != null) {
            this.tourney.save(output.child("Tourney"));
        }
    }
}
