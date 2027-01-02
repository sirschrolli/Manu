package io.github.sirschrolli.kingdomsatwar.entity.combat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.util.RandomSource;

/**
 * Der Kampfstil eines einzelnen Monsters: sein Temperament, sein besonderer Angriff und sein eigenes Tempo. Wird beim
 * ersten Erscheinen ausgewürfelt und mit dem Monster gespeichert.
 *
 * <p>Seit 1.0 Beta 8 beherrscht jedes Monster <b>genau einen</b> besonderen Angriff – zufällig aus den vielen seiner
 * Familie (siehe {@link Family}). Zwei Wiedergänger kämpfen so ganz verschieden: Der eine lässt sich auf einen fallen, der
 * andere speit Galle, der dritte wirft seinen Arm. Das Temperament bringt keinen zweiten Angriff mit; es bestimmt nur
 * Tempo, Leben und Verhalten.
 *
 * @param tempo Faktor auf die Wartezeit zwischen den besonderen Angriffen (kleiner = öfter)
 */
public record Style(Temper temper, List<MoveKind> moves, float tempo) {
    public static final Style NONE = new Style(Temper.UNGESTUEM, List.of(), 1.0f);

    public static final Codec<Style> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Temper.CODEC.fieldOf("temper").forGetter(Style::temper),
            MoveKind.CODEC.listOf().fieldOf("moves").forGetter(Style::moves),
            Codec.FLOAT.fieldOf("tempo").forGetter(Style::tempo)
    ).apply(instance, Style::new));

    public Style {
        moves = List.copyOf(moves);
    }

    public boolean isNone() {
        return this == NONE || this.moves.isEmpty() && this.tempo == 1.0f && this.temper == Temper.UNGESTUEM;
    }

    /** Würfelt einen Kampfstil für ein Monster dieser Familie aus: ein Temperament und genau einen Angriff. */
    public static Style roll(RandomSource random, Family family, boolean ranged) {
        Temper temper = Temper.roll(random);
        List<MoveKind> pool = family.pool(ranged);
        List<MoveKind> chosen = pool.isEmpty() ? List.of() : List.of(pool.get(random.nextInt(pool.size())));
        float tempo = 0.82f + random.nextFloat() * 0.4f;
        return new Style(temper, chosen, tempo);
    }

    /**
     * Ein gespeicherter Kampfstil nach den Regeln von heute: Monster aus älteren Spielständen beherrschten bis zu vier
     * Angriffe (dazu, was ihr Temperament mitbrachte) – sie behalten einen davon, der zu ihrer Familie gehört; passt
     * keiner mehr, würfeln sie einen neuen aus. Temperament und Tempo bleiben.
     */
    public Style settled(RandomSource random, Family family, boolean ranged) {
        List<MoveKind> pool = family.pool(ranged);
        if (this.moves.size() == (pool.isEmpty() ? 0 : 1) && pool.containsAll(this.moves)) {
            return this;
        }
        if (pool.isEmpty()) {
            return new Style(this.temper, List.of(), this.tempo);
        }
        List<MoveKind> fitting = this.moves.stream().filter(pool::contains).toList();
        MoveKind keep = fitting.isEmpty() ? pool.get(random.nextInt(pool.size())) : fitting.get(random.nextInt(fitting.size()));
        return new Style(this.temper, List.of(keep), this.tempo);
    }
}
