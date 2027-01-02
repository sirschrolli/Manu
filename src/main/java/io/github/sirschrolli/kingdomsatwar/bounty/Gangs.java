package io.github.sirschrolli.kingdomsatwar.bounty;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

/**
 * Alle gesuchten Banden einer Welt (seit 2.3.2; Anhang an der Oberwelt, wird mit dem Spielstand gespeichert): die Banden selbst,
 * die nächste freie Nummer und welche Steckbriefe der Tafeln schon vergeben sind (Gegend, Woche und Platz).
 */
public final class Gangs {
    public static final Codec<Gangs> CODEC = RecordCodecBuilder.create(i -> i.group(
            Gang.CODEC.listOf().fieldOf("gangs").forGetter(g -> List.copyOf(g.gangs)),
            Codec.INT.fieldOf("next").forGetter(g -> g.next),
            Codec.STRING.listOf().optionalFieldOf("taken", List.of()).forGetter(g -> List.copyOf(g.taken))).apply(i, Gangs::new));

    private final List<Gang> gangs = new ArrayList<>();
    private final Set<String> taken = new LinkedHashSet<>();
    private int next = 1;

    public Gangs() {}

    private Gangs(List<Gang> gangs, int next, List<String> taken) {
        this.gangs.addAll(gangs);
        this.next = Math.max(1, next);
        this.taken.addAll(taken);
    }

    public static Gangs of(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.GANGS);
    }

    /** Merkt die Änderungen zum Speichern vor. */
    public void save(MinecraftServer server) {
        server.overworld().setData(ModAttachments.GANGS, this);
    }

    public List<Gang> all() {
        return List.copyOf(this.gangs);
    }

    public @Nullable Gang get(int id) {
        for (Gang gang : this.gangs) {
            if (gang.id() == id) {
                return gang;
            }
        }
        return null;
    }

    /** Ersetzt eine Bande (gleiche Nummer) durch ihren neuen Stand. */
    public void put(Gang gang) {
        for (int i = 0; i < this.gangs.size(); i++) {
            if (this.gangs.get(i).id() == gang.id()) {
                this.gangs.set(i, gang);
                return;
            }
        }
        this.gangs.add(gang);
    }

    /** Die nächste freie Nummer. */
    public int nextId() {
        return this.next++;
    }

    public boolean taken(String offer) {
        return this.taken.contains(offer);
    }

    public void take(String offer) {
        this.taken.add(offer);
        // nicht endlos wachsen lassen: alte Wochen vergessen
        while (this.taken.size() > 512) {
            this.taken.remove(this.taken.iterator().next());
        }
    }

    /** Vergisst ausgezahlte Banden, deren Steckbrief vor {@code before} (Tag) ausgestellt wurde. */
    public void prune(long before) {
        this.gangs.removeIf(gang -> gang.state() == Gang.CLOSED && gang.issued() < before);
    }

    /** Banden, deren Lager in {@code radius} Blöcken (waagrecht) um {@code pos} liegt. */
    public List<Gang> near(BlockPos pos, int radius) {
        List<Gang> list = new ArrayList<>();
        long r2 = (long) radius * radius;
        for (Gang gang : this.gangs) {
            long dx = gang.camp().getX() - pos.getX();
            long dz = gang.camp().getZ() - pos.getZ();
            if (dx * dx + dz * dz <= r2) {
                list.add(gang);
            }
        }
        return list;
    }
}
