package io.github.sirschrolli.kingdomsatwar.bounty;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;

/**
 * Eine gesuchte Bande (seit 2.3.2): ihr Hauptmann (Vorname und Beiname, Gesicht), wo ihr Lager liegt, was auf ihn ausgesetzt ist
 * und – hat sie eine Karawane überfallen – was sie erbeutet hat. Dazu, wann der Steckbrief ausgestellt wurde, wie weit die Jagd ist
 * ({@link #WAITING} … {@link #CLOSED}), der Hauptmann (sobald das Lager steht), die Tafel, von der der Steckbrief stammt
 * ({@code offer}: Gegend, Woche und Platz – oder leer), und der Kartentisch, dessen Karawane sie überfiel.
 */
public record Gang(int id, String first, int epithet, int face, BlockPos camp, int reward, int loot, long issued, int state,
                   Optional<UUID> captain, Optional<String> offer, Optional<BlockPos> table) {
    /** Das Lager steht noch nicht (niemand war in der Nähe). */
    public static final int WAITING = 0;
    /** Das Lager steht, die Bande ist da. */
    public static final int CAMPED = 1;
    /** Der Hauptmann ist tot – sein Ring bringt das Kopfgeld. */
    public static final int BROKEN = 2;
    /** Das Kopfgeld ist ausgezahlt (oder, seit 3.2.4, der Hauptmann gegen Lösegeld freigelassen). */
    public static final int CLOSED = 3;
    /** Seit 3.2.4: Der Hauptmann ist gefangen (gefesselt oder im Kerker) – lebend ausgeliefert bringt er das Kopfgeld. */
    public static final int CAPTURED = 4;

    public static final Codec<Gang> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("id").forGetter(Gang::id),
            Codec.STRING.fieldOf("first").forGetter(Gang::first),
            Codec.INT.fieldOf("epithet").forGetter(Gang::epithet),
            Codec.INT.fieldOf("face").forGetter(Gang::face),
            BlockPos.CODEC.fieldOf("camp").forGetter(Gang::camp),
            Codec.INT.fieldOf("reward").forGetter(Gang::reward),
            Codec.INT.optionalFieldOf("loot", 0).forGetter(Gang::loot),
            Codec.LONG.fieldOf("issued").forGetter(Gang::issued),
            Codec.INT.fieldOf("state").forGetter(Gang::state),
            UUIDUtil.CODEC.optionalFieldOf("captain").forGetter(Gang::captain),
            Codec.STRING.optionalFieldOf("offer").forGetter(Gang::offer),
            BlockPos.CODEC.optionalFieldOf("table").forGetter(Gang::table)).apply(i, Gang::new));

    public Gang withState(int state) {
        return new Gang(this.id, this.first, this.epithet, this.face, this.camp, this.reward, this.loot, this.issued, state, this.captain,
                this.offer, this.table);
    }

    public Gang withCamp(BlockPos camp, UUID captain) {
        return new Gang(this.id, this.first, this.epithet, this.face, camp, this.reward, this.loot, this.issued, CAMPED, Optional.of(captain),
                this.offer, this.table);
    }

    /** Der Name des Hauptmanns, z. B. „Ulf der Rote“. */
    public Component name() {
        return name(this.first, this.epithet);
    }

    public static Component name(String first, int epithet) {
        return Component.translatable("bounty.kingdomsatwar.name", first, Component.translatable(BanditNames.epithetKey(epithet)));
    }

    /** Was beim Abgeben des Rings ausgezahlt wird: das Kopfgeld und, nach einem Überfall, die Beute. */
    public int payout() {
        return this.reward + this.loot;
    }
}
