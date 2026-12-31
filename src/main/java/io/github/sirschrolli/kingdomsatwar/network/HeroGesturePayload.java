package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Eine kurze Bewegung eines anderen Spielers (seit 2.0): Parade, Blasrohr, Rückstoß – siehe {@code arms.Gestures}. */
public record HeroGesturePayload(int entity, int gesture) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<HeroGesturePayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("hero_gesture"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HeroGesturePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HeroGesturePayload::entity, ByteBufCodecs.VAR_INT, HeroGesturePayload::gesture, HeroGesturePayload::new);

    @Override
    public CustomPacketPayload.Type<HeroGesturePayload> type() {
        return TYPE;
    }
}
