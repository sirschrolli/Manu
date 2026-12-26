package io.github.sirschrolli.kingdomsatwar.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Die Spuren der Questreihen, die noch entstehen müssen (Anhang an der Oberwelt, seit 3.1.0): die überfallene Karawane wird erst
 * gebaut, wenn jemand in die Nähe kommt und die Welt dort läuft – wie die Wahrzeichen der Rätselkarten.
 */
public final class QuestSites {
    /** Eine Spur: wo (waagrecht) und mit welchem Zufall. */
    public record Site(BlockPos pos, long seed) {
        static final Codec<Site> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Site::pos),
                Codec.LONG.optionalFieldOf("seed", 0L).forGetter(Site::seed)).apply(i, Site::new));
    }

    public static final Codec<QuestSites> CODEC = Site.CODEC.listOf().xmap(QuestSites::new, sites -> List.copyOf(sites.pending));

    private final List<Site> pending = new ArrayList<>();

    public QuestSites() {}

    private QuestSites(List<Site> sites) {
        this.pending.addAll(sites);
    }

    public static QuestSites of(ServerLevel level) {
        return level.getServer().overworld().getData(ModAttachments.QUEST_SITES);
    }

    /** Merkt die Änderungen zum Speichern vor. */
    public void save(ServerLevel level) {
        level.getServer().overworld().setData(ModAttachments.QUEST_SITES, this);
    }

    public List<Site> pending() {
        return List.copyOf(this.pending);
    }

    /** Muss bei {@code pos} noch etwas entstehen? */
    public boolean waiting(BlockPos pos) {
        for (Site site : this.pending) {
            if (site.pos().getX() == pos.getX() && site.pos().getZ() == pos.getZ()) {
                return true;
            }
        }
        return false;
    }

    public void add(Site site) {
        this.pending.add(site);
    }

    public boolean remove(Site site) {
        return this.pending.remove(site);
    }
}
