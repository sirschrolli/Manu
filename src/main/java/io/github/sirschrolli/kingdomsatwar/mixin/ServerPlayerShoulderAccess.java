package io.github.sirschrolli.kingdomsatwar.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Nur Spieler in den Dungeon (seit 3.2.7): Vor dem Schlund fliegen die Papageien von der Schulter – so, wie sie es auch beim Sprung ins
 * Wasser tun, nur ohne die Wartezeit nach dem Aufsitzen.
 */
@Mixin(ServerPlayer.class)
public interface ServerPlayerShoulderAccess {
    @Invoker("respawnEntityOnShoulder")
    void kingdomsatwar$respawnShoulderEntity(CompoundTag tag);

    @Invoker("setShoulderEntityLeft")
    void kingdomsatwar$setShoulderEntityLeft(CompoundTag tag);

    @Invoker("setShoulderEntityRight")
    void kingdomsatwar$setShoulderEntityRight(CompoundTag tag);
}
