package io.github.sirschrolli.kingdomsatwar.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

/**
 * Wie weit ein Spieler mit den Questreihen ist (seit 3.1.0, bleibt nach dem Tod): welche Reihe er gerade verfolgt ({@code active}, leer
 * für keine), in welchem Kapitel, wie weit das Kapitel ist (bei der Jagd der Zähler), wohin es geht ({@code target}: die Spur, das Lager,
 * das Bauwerk des Gegners), welche Bande er stellen soll ({@code gang}, 0 für keine) und welche Reihen er schon abgeschlossen hat.
 */
public record ChainLog(String active, int chapter, int progress, Optional<BlockPos> target, int gang, List<String> done) {
    public static final ChainLog EMPTY = new ChainLog("", 0, 0, Optional.empty(), 0, List.of());

    public static final Codec<ChainLog> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("active", "").forGetter(ChainLog::active),
            Codec.INT.optionalFieldOf("chapter", 0).forGetter(ChainLog::chapter),
            Codec.INT.optionalFieldOf("progress", 0).forGetter(ChainLog::progress),
            BlockPos.CODEC.optionalFieldOf("target").forGetter(ChainLog::target),
            Codec.INT.optionalFieldOf("gang", 0).forGetter(ChainLog::gang),
            Codec.STRING.listOf().optionalFieldOf("done", List.of()).forGetter(ChainLog::done)
    ).apply(i, ChainLog::new));

    public ChainLog {
        done = List.copyOf(done);
    }

    /** Die Reihe, die er verfolgt (oder null). */
    public @Nullable QuestChain chain() {
        return this.active.isEmpty() ? null : QuestChain.byId(this.active);
    }

    public boolean finished(QuestChain chain) {
        return this.done.contains(chain.id());
    }

    /** Eine Reihe beginnt (beim ersten Kapitel). */
    public ChainLog begin(QuestChain chain) {
        return new ChainLog(chain.id(), 0, 0, Optional.empty(), 0, this.done);
    }

    /** Das nächste Kapitel beginnt: Zähler, Ziel und Bande von vorn. */
    public ChainLog next() {
        return new ChainLog(this.active, this.chapter + 1, 0, Optional.empty(), 0, this.done);
    }

    public ChainLog withProgress(int progress) {
        return new ChainLog(this.active, this.chapter, progress, this.target, this.gang, this.done);
    }

    public ChainLog withTarget(@Nullable BlockPos target, int gang) {
        return new ChainLog(this.active, this.chapter, this.progress, Optional.ofNullable(target), gang, this.done);
    }

    /** Die Reihe ist zu Ende (abgeschlossen) oder aufgegeben. */
    public ChainLog end(boolean completed) {
        List<String> done = new ArrayList<>(this.done);
        if (completed && !this.active.isEmpty() && !done.contains(this.active)) {
            done.add(this.active);
        }
        return new ChainLog("", 0, 0, Optional.empty(), 0, done);
    }

    /**
     * Was das Fenster des Herolds über die Questreihen wissen muss: der Stand, die Heldenstufe (welche Reihen offen sind), wie weit
     * das Kapitel ist (beim Bringen: was er bei sich hat) und der Name des Gegners (der Hauptmann der Bande).
     */
    public record View(ChainLog log, int level, int have, Component foe) {
        public static final StreamCodec<RegistryFriendlyByteBuf, View> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, v -> v.log().active(),
                ByteBufCodecs.VAR_INT, v -> v.log().chapter(),
                ByteBufCodecs.VAR_INT, v -> v.log().progress(),
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC), v -> v.log().target(),
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), v -> v.log().done(),
                ByteBufCodecs.VAR_INT, View::level,
                ByteBufCodecs.VAR_INT, View::have,
                ComponentSerialization.STREAM_CODEC, View::foe,
                (active, chapter, progress, target, done, level, have, foe) ->
                        new View(new ChainLog(active, chapter, progress, target, 0, done), level, have, foe));
    }
}
