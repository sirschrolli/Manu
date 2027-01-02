package io.github.sirschrolli.kingdomsatwar.world.expedition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Was auf einem Kartenblatt der verschollenen Expedition steht (seit 3.3.10): zu welcher Spur es gehört (das Basislager und sein Samen)
 * und von welchem Lager es weiterführt ({@code leg} 1 bis 3: vom ersten zum zweiten, vom zweiten zum dritten, vom dritten zum letzten).
 */
public record ExpeditionLeg(BlockPos origin, long seed, int leg) {
    public static final Codec<ExpeditionLeg> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("origin").forGetter(ExpeditionLeg::origin),
            Codec.LONG.fieldOf("seed").forGetter(ExpeditionLeg::seed),
            Codec.INT.fieldOf("leg").forGetter(ExpeditionLeg::leg)
    ).apply(instance, ExpeditionLeg::new));

    public static final StreamCodec<ByteBuf, ExpeditionLeg> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ExpeditionLeg::origin,
            ByteBufCodecs.VAR_LONG, ExpeditionLeg::seed,
            ByteBufCodecs.VAR_INT, ExpeditionLeg::leg,
            ExpeditionLeg::new);
}
