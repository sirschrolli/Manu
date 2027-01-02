package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel: Fenster des Feldherrentischs bei {@code pos} öffnen (mit Größe der Armee und ob es eine Garnison gibt) – seit
 * 3.0.6 auch, wie viele Zelte im Feldlager stehen und für wie viele Mahlzeiten Eintopf in den Feldküchen ist (−1: keine Feldküche).
 */
public record OpenRecruitScreenPayload(BlockPos pos, int armyLimit, int armySize, boolean hasTown, int tents, int meals)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenRecruitScreenPayload> TYPE =
            new CustomPacketPayload.Type<>(KingdomsAtWar.id("open_recruit_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenRecruitScreenPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OpenRecruitScreenPayload::pos,
            ByteBufCodecs.VAR_INT, OpenRecruitScreenPayload::armyLimit,
            ByteBufCodecs.VAR_INT, OpenRecruitScreenPayload::armySize,
            ByteBufCodecs.BOOL, OpenRecruitScreenPayload::hasTown,
            ByteBufCodecs.VAR_INT, OpenRecruitScreenPayload::tents,
            ByteBufCodecs.INT, OpenRecruitScreenPayload::meals,
            OpenRecruitScreenPayload::new);

    @Override
    public CustomPacketPayload.Type<OpenRecruitScreenPayload> type() {
        return TYPE;
    }
}
