package io.github.sirschrolli.kingdomsatwar.bounty;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Was auf einem Steckbrief steht (seit 2.3.2) – und im Ring eines Hauptmanns: welche Bande, der Name und das Gesicht des
 * Hauptmanns, wo das Lager liegt, das Kopfgeld, die Beute einer überfallenen Karawane und ob das Kopfgeld schon ausgezahlt ist.
 */
public record Wanted(int gang, String first, int epithet, int face, BlockPos camp, int reward, int loot, boolean done) {
    public static final Codec<Wanted> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("gang").forGetter(Wanted::gang),
            Codec.STRING.fieldOf("first").forGetter(Wanted::first),
            Codec.INT.fieldOf("epithet").forGetter(Wanted::epithet),
            Codec.INT.fieldOf("face").forGetter(Wanted::face),
            BlockPos.CODEC.fieldOf("camp").forGetter(Wanted::camp),
            Codec.INT.fieldOf("reward").forGetter(Wanted::reward),
            Codec.INT.optionalFieldOf("loot", 0).forGetter(Wanted::loot),
            Codec.BOOL.optionalFieldOf("done", false).forGetter(Wanted::done)).apply(i, Wanted::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Wanted> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Wanted::gang,
            ByteBufCodecs.STRING_UTF8, Wanted::first,
            ByteBufCodecs.VAR_INT, Wanted::epithet,
            ByteBufCodecs.VAR_INT, Wanted::face,
            BlockPos.STREAM_CODEC, Wanted::camp,
            ByteBufCodecs.VAR_INT, Wanted::reward,
            ByteBufCodecs.VAR_INT, Wanted::loot,
            ByteBufCodecs.BOOL, Wanted::done,
            Wanted::new);

    public static Wanted of(Gang gang) {
        return new Wanted(gang.id(), gang.first(), gang.epithet(), gang.face(), gang.camp(), gang.reward(), gang.loot(), gang.state() == Gang.CLOSED);
    }

    public Wanted closed() {
        return new Wanted(this.gang, this.first, this.epithet, this.face, this.camp, this.reward, this.loot, true);
    }

    public Component name() {
        return Gang.name(this.first, this.epithet);
    }
}
