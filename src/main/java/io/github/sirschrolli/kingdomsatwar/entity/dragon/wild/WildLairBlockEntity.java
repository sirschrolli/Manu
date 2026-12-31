package io.github.sirschrolli.kingdomsatwar.entity.dragon.wild;

import io.github.sirschrolli.kingdomsatwar.block.ElementalDragonEggBlock;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.registry.DragonWilds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Der Kern unter dem Nest eines wilden Drachen (seit 2.0): Kommt jemand in die Nähe, liegt der Drache auf seinem Gold; ist er erschlagen, bleibt der Hort leer, bis
 * nach langer Zeit ein anderer einzieht. Hebt jemand das Ei aus dem Nest, erwacht er sofort.
 */
public class WildLairBlockEntity extends BlockEntity {
    /** So nah muss ein Spieler sein, damit der Drache da ist (waagrecht; so sieht man ihn von weitem kreisen). */
    static final double CALLS = 112.0;

    private DragonBreed breed = DragonBreed.FIRE;
    private boolean elder;
    /** So hoch über dem Kern liegt er, und wohin er schaut. */
    private int above = 4;
    private float faces;
    private @Nullable BlockPos egg;
    private boolean eggSeen;

    public WildLairBlockEntity(BlockPos pos, BlockState state) {
        super(DragonWilds.WILD_LAIR.get(), pos, state);
    }

    /** Wer hier haust (vom Bauplan des Horts). */
    public void furnish(DragonBreed breed, boolean elder, int above, float faces, @Nullable BlockPos egg) {
        this.breed = breed;
        this.elder = elder;
        this.above = above;
        this.faces = faces;
        this.egg = egg;
        this.setChanged();
    }

    public DragonBreed breed() {
        return this.breed;
    }

    /** Wo er schläft. */
    public BlockPos nest() {
        return this.worldPosition.above(this.above);
    }

    public float faces() {
        return this.faces;
    }

    public @Nullable BlockPos egg() {
        return this.egg;
    }

    void serverTick(ServerLevel level) {
        if ((level.getGameTime() + this.worldPosition.asLong()) % 10 != 0) {
            return;
        }
        WildLairs.Lair lair = WildLairs.settle(level, this.worldPosition, this.breed, this.elder);
        if (!lair.alive) {
            if (level.getGameTime() - lair.since > WildLairs.EMPTY_FOR) {
                lair.moveIn(level, false);
                WildLairs.changed(level);
            }
            return;
        }
        DragonEntity dragon = level.getEntity(lair.dragon) instanceof DragonEntity d ? d : null;
        if (dragon == null) {
            if (!lair.away && this.called(level) && level.areEntitiesLoaded(ChunkPos.pack(this.worldPosition.getX() >> 4, this.worldPosition.getZ() >> 4))) {
                this.call(level);
            }
            return;
        }
        this.guardEgg(level, dragon);
    }

    private boolean called(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - this.worldPosition.getX();
            double dz = player.getZ() - this.worldPosition.getZ();
            if (!player.isSpectator() && player.isAlive() && dx * dx + dz * dz < CALLS * CALLS) {
                return true;
            }
        }
        return false;
    }

    /** Legt den Drachen in sein Nest – schlafend. */
    public @Nullable DragonEntity call(ServerLevel level) {
        WildLairs.Lair lair = WildLairs.settle(level, this.worldPosition, this.breed, this.elder);
        BlockPos nest = this.nest();
        return WildDragon.wake(level, lair, nest, this.faces);
    }

    /** Fehlt das Ei, das eben noch da lag, weiß er auch im Schlaf, wer es hat. */
    private void guardEgg(ServerLevel level, DragonEntity dragon) {
        if (this.egg == null) {
            return;
        }
        boolean there = level.getBlockState(this.egg).getBlock() instanceof ElementalDragonEggBlock;
        if (there) {
            this.eggSeen = true;
            return;
        }
        if (this.eggSeen) {
            Player thief = level.getNearestPlayer(this.egg.getX() + 0.5, this.egg.getY() + 0.5, this.egg.getZ() + 0.5, 24.0, false);
            dragon.wild().robbed(thief);
        }
        this.egg = null;
        this.eggSeen = false;
        this.setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("Breed", DragonBreed.CODEC, this.breed);
        output.putBoolean("Elder", this.elder);
        output.putInt("Above", this.above);
        output.putFloat("Faces", this.faces);
        if (this.egg != null) {
            output.store("Egg", BlockPos.CODEC, this.egg);
            output.putBoolean("EggSeen", this.eggSeen);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.breed = input.read("Breed", DragonBreed.CODEC).orElse(DragonBreed.FIRE);
        this.elder = input.getBooleanOr("Elder", false);
        this.above = input.getIntOr("Above", 4);
        this.faces = input.getFloatOr("Faces", 0.0f);
        this.egg = input.read("Egg", BlockPos.CODEC).orElse(null);
        this.eggSeen = input.getBooleanOr("EggSeen", false);
    }
}
