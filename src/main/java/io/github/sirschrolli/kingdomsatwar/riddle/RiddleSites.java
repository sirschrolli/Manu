package io.github.sirschrolli.kingdomsatwar.riddle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Die Orte der Rätselkarten, die noch entstehen müssen (Anhang an der Oberwelt, seit 2.6.0): Wahrzeichen und Schätze werden erst
 * gebaut, wenn jemand in die Nähe kommt und die Welt dort läuft – so wird nie ein fremdes Stück Welt eigens erzeugt.
 */
public final class RiddleSites {
    /** Ein Ort: wo (waagrecht), was ({@link Landmark} oder {@link RiddleHunt#TREASURE}) und mit welchem Zufall. */
    public record Site(BlockPos pos, int mark, long seed) {
        static final Codec<Site> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Site::pos),
                Codec.INT.fieldOf("mark").forGetter(Site::mark),
                Codec.LONG.optionalFieldOf("seed", 0L).forGetter(Site::seed)).apply(i, Site::new));
    }

    public static final Codec<RiddleSites> CODEC = Site.CODEC.listOf().xmap(RiddleSites::new, sites -> List.copyOf(sites.pending));

    private final List<Site> pending = new ArrayList<>();

    public RiddleSites() {}

    private RiddleSites(List<Site> sites) {
        this.pending.addAll(sites);
    }

    public static RiddleSites of(ServerLevel level) {
        return level.getServer().overworld().getData(ModAttachments.RIDDLE_SITES);
    }

    /** Merkt die Änderungen zum Speichern vor. */
    public void save(ServerLevel level) {
        level.getServer().overworld().setData(ModAttachments.RIDDLE_SITES, this);
    }

    public List<Site> pending() {
        return List.copyOf(this.pending);
    }

    public void add(Site site) {
        this.pending.add(site);
    }

    public boolean remove(Site site) {
        return this.pending.remove(site);
    }
}
