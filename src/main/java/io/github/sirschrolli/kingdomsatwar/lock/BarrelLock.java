package io.github.sirschrolli.kingdomsatwar.lock;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * Das Schloss an einem Fass (seit 1.1): wer es angebracht hat und seine vier Ziffern (0 bis 9999). Es hängt als Anhang am Fass und wird mit
 * ihm gespeichert. Auf den Rechner der Spieler gelangt nur, <em>dass</em> und von wem es verschlossen ist – die PIN nie.
 */
public record BarrelLock(UUID owner, int pin) {
    /** Statt der PIN steht beim Client das hier. */
    private static final int HIDDEN = -1;

    public static final MapCodec<BarrelLock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(BarrelLock::owner),
            Codec.intRange(0, 9999).fieldOf("pin").forGetter(BarrelLock::pin)).apply(i, BarrelLock::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, BarrelLock> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, BarrelLock::owner, owner -> new BarrelLock(owner, HIDDEN));

    /** (die PIN soll auch in keinem Protokoll stehen) */
    @Override
    public String toString() {
        return "BarrelLock[" + this.owner + "]";
    }
}
