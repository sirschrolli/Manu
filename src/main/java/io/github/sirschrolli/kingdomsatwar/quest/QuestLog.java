package io.github.sirschrolli.kingdomsatwar.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;

/**
 * Die Aufträge eines Spielers (seit 2.0, bleibt nach dem Tod): was die Gilde ihm heute anbietet ({@code offered}), was er
 * angenommen hat ({@code active}, höchstens {@value Quests#MAX_ACTIVE}), an welchem Tag zuletzt neue Angebote kamen und wie
 * viele Aufträge er schon erfüllt hat.
 */
public record QuestLog(List<Quest> offered, List<Quest> active, long day, int done) {
    public static final QuestLog EMPTY = new QuestLog(List.of(), List.of(), -1L, 0);

    public static final Codec<QuestLog> CODEC = RecordCodecBuilder.create(i -> i.group(
            Quest.CODEC.listOf().optionalFieldOf("offered", List.of()).forGetter(QuestLog::offered),
            Quest.CODEC.listOf().optionalFieldOf("active", List.of()).forGetter(QuestLog::active),
            Codec.LONG.optionalFieldOf("day", -1L).forGetter(QuestLog::day),
            Codec.INT.optionalFieldOf("done", 0).forGetter(QuestLog::done)
    ).apply(i, QuestLog::new));

    public QuestLog {
        offered = List.copyOf(offered);
        active = List.copyOf(active);
    }

    public QuestLog withOffered(List<Quest> offered, long day) {
        return new QuestLog(offered, this.active, day, this.done);
    }

    public QuestLog withActive(List<Quest> active) {
        return new QuestLog(this.offered, active, this.day, this.done);
    }

    /** Ein Angebot annehmen: es wandert von den Angeboten zu den eigenen Aufträgen. */
    public QuestLog accept(int index) {
        List<Quest> offered = new ArrayList<>(this.offered);
        List<Quest> active = new ArrayList<>(this.active);
        active.add(offered.remove(index));
        return new QuestLog(offered, active, this.day, this.done);
    }

    /** Ein eigener Auftrag ist erledigt (abgegeben) oder aufgegeben. */
    public QuestLog remove(int index, boolean completed) {
        List<Quest> active = new ArrayList<>(this.active);
        active.remove(index);
        return new QuestLog(this.offered, active, this.day, this.done + (completed ? 1 : 0));
    }
}
