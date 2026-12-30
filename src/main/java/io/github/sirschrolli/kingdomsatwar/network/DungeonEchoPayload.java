package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Server an Spiel (seit 2.0): Hier wartet der Wächter dieser Ebene. Man hört ihn durch die Wände, je näher, desto deutlicher. */
public record DungeonEchoPayload(double x, double y, double z) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<DungeonEchoPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("dungeon_echo"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DungeonEchoPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, DungeonEchoPayload::x, ByteBufCodecs.DOUBLE, DungeonEchoPayload::y, ByteBufCodecs.DOUBLE, DungeonEchoPayload::z, DungeonEchoPayload::new);

    public Vec3 at() {
        return new Vec3(this.x, this.y, this.z);
    }

    @Override
    public CustomPacketPayload.Type<DungeonEchoPayload> type() {
        return TYPE;
    }
}
