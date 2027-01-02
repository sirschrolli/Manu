package io.github.sirschrolli.kingdomsatwar.curse;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Der Fluch an einem Stück (seit 3.6.3, eine Datenkomponente): welcher Fluch, und ob ein Priester ihn schon gelöst hat. Ein gelöstes
 * Stück behält seine Kraft – nur der Fluch wirkt nicht mehr.
 */
public record CursedItem(Curse curse, boolean lifted) {
    public static final Codec<CursedItem> CODEC = RecordCodecBuilder.create(i -> i.group(
            Curse.CODEC.fieldOf("curse").forGetter(CursedItem::curse),
            Codec.BOOL.optionalFieldOf("lifted", false).forGetter(CursedItem::lifted)).apply(i, CursedItem::new));
    public static final StreamCodec<ByteBuf, CursedItem> STREAM_CODEC = StreamCodec.composite(
            Curse.STREAM_CODEC, CursedItem::curse, ByteBufCodecs.BOOL, CursedItem::lifted, CursedItem::new);

    /** Wirkt der Fluch noch? */
    public boolean active() {
        return !this.lifted;
    }

    /** Derselbe Fluch, gelöst. */
    public CursedItem lift() {
        return new CursedItem(this.curse, true);
    }
}
