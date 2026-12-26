package io.github.sirschrolli.kingdomsatwar.riddle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

/**
 * Was auf einer Rätselkarte steht (seit 2.6.0): wo sie entrollt wurde, die Hinweise der Reihe nach – zwei Wahrzeichen, zuletzt der
 * Schatz – und wie viele davon schon gefunden sind. Ein Hinweis sagt, in welche Richtung (0 = Mitternacht, im Uhrzeigersinn in
 * Achteln) und wie viele Schritte es vom letzten Punkt aus sind, was dort steht und mit welchem Vers es beschrieben wird; die Lage
 * des Ziels steht dabei (die Karte selbst zeigt sie nicht).
 */
public record RiddleHunt(BlockPos start, List<Clue> clues, int found) {
    /** Am Ziel liegt kein Wahrzeichen, sondern der Schatz. */
    public static final int TREASURE = -1;

    public record Clue(int mark, int direction, int steps, int verse, BlockPos pos) {
        static final Codec<Clue> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("mark").forGetter(Clue::mark),
                Codec.INT.fieldOf("direction").forGetter(Clue::direction),
                Codec.INT.fieldOf("steps").forGetter(Clue::steps),
                Codec.INT.optionalFieldOf("verse", 0).forGetter(Clue::verse),
                BlockPos.CODEC.fieldOf("pos").forGetter(Clue::pos)).apply(i, Clue::new));
        static final StreamCodec<ByteBuf, Clue> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Clue::mark,
                ByteBufCodecs.VAR_INT, Clue::direction,
                ByteBufCodecs.VAR_INT, Clue::steps,
                ByteBufCodecs.VAR_INT, Clue::verse,
                BlockPos.STREAM_CODEC, Clue::pos,
                Clue::new);

        public boolean treasure() {
            return this.mark == TREASURE;
        }
    }

    public static final Codec<RiddleHunt> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("start").forGetter(RiddleHunt::start),
            Clue.CODEC.listOf().fieldOf("clues").forGetter(RiddleHunt::clues),
            Codec.INT.optionalFieldOf("found", 0).forGetter(RiddleHunt::found)).apply(i, RiddleHunt::new));
    public static final StreamCodec<ByteBuf, RiddleHunt> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RiddleHunt::start,
            Clue.STREAM_CODEC.apply(ByteBufCodecs.list(8)), RiddleHunt::clues,
            ByteBufCodecs.VAR_INT, RiddleHunt::found,
            RiddleHunt::new);

    public RiddleHunt {
        clues = List.copyOf(clues);
    }

    /** Alle Hinweise gefunden – der Schatz ist entdeckt. */
    public boolean solved() {
        return this.found >= this.clues.size();
    }

    /** Der Hinweis, dem man gerade folgt (oder keiner mehr). */
    public @Nullable Clue current() {
        return this.solved() ? null : this.clues.get(this.found);
    }

    /** Derselbe Hinweis, einen weiter. */
    public RiddleHunt advance() {
        return new RiddleHunt(this.start, this.clues, Math.min(this.clues.size(), this.found + 1));
    }
}
