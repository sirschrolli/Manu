package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel: Im Thronsaal beginnt eine Krönung (seit 2.0). Wer gekrönt wird, sieht sie als kleinen Film; alle anderen in der Nähe lesen nur, was der Herold sagt.
 *
 * @param king   ist es der eigene Spieler, der gekrönt wird?
 * @param length wie weit es vom Thron bis zur Tür ist, und {@code floor}: wie hoch der Boden des Saals liegt
 * @param start  die Spielzeit, in der die Musik beginnt
 * @param crowned, herald, page die Nummern des Königs, des Herolds und des Pagen
 * @param lines  was zu lesen ist (wann, steht in {@code Rite.LINES})
 */
public record CrownScenePayload(boolean king, BlockPos throne, Direction facing, float length, float floor, long start, int crowned, int herald, int page, List<Component> lines)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CrownScenePayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("crown_scene"));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Component>> LINES = ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(12));
    public static final StreamCodec<RegistryFriendlyByteBuf, CrownScenePayload> STREAM_CODEC = StreamCodec.of((buffer, p) -> {
        buffer.writeBoolean(p.king);
        buffer.writeBlockPos(p.throne);
        buffer.writeEnum(p.facing);
        buffer.writeFloat(p.length);
        buffer.writeFloat(p.floor);
        buffer.writeVarLong(p.start);
        buffer.writeVarInt(p.crowned);
        buffer.writeVarInt(p.herald);
        buffer.writeVarInt(p.page);
        LINES.encode(buffer, p.lines);
    }, buffer -> new CrownScenePayload(buffer.readBoolean(), buffer.readBlockPos(), buffer.readEnum(Direction.class), buffer.readFloat(), buffer.readFloat(), buffer.readVarLong(),
            buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), LINES.decode(buffer)));

    @Override
    public CustomPacketPayload.Type<CrownScenePayload> type() {
        return TYPE;
    }
}
