package io.github.sirschrolli.kingdomsatwar.entity.dragon.wild;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/**
 * Was die Welt über die wilden Drachen weiß (seit 2.0): Zu jedem Hort, den je jemand gesehen hat, wer dort haust, wie es ihm geht, wann er zuletzt auf Raubzug
 * war und ob er noch lebt. Der Drache selbst wird nie gespeichert – sein Hort ruft ihn, sobald jemand in die Nähe kommt (siehe {@link WildLairBlockEntity}).
 */
public final class WildLairs {
    /** So lange (Ticks) bleibt ein Hort leer, dessen Herr erschlagen wurde; dann zieht ein junger Drache ein. */
    public static final long EMPTY_FOR = 24000L * 30;

    /** Ein Hort und sein Drache. */
    public static final class Lair {
        static final Codec<Lair> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("core").forGetter(l -> l.core),
                UUIDUtil.CODEC.fieldOf("dragon").forGetter(l -> l.dragon),
                DragonBreed.CODEC.fieldOf("breed").forGetter(l -> l.breed),
                Codec.BOOL.optionalFieldOf("elder", false).forGetter(l -> l.elder),
                Codec.BOOL.optionalFieldOf("alive", true).forGetter(l -> l.alive),
                Codec.FLOAT.optionalFieldOf("health", 1.0f).forGetter(l -> l.health),
                Codec.LONG.optionalFieldOf("since", 0L).forGetter(l -> l.since),
                Codec.LONG.optionalFieldOf("last_raid", Long.MIN_VALUE / 2).forGetter(l -> l.lastRaid)).apply(i, Lair::new));

        /** Der Kern unter dem Nest. */
        final BlockPos core;
        /** Die Kennung des Drachen: Aus ihr kommen sein Name und sein Wesen. */
        UUID dragon;
        DragonBreed breed;
        /** Ein Uralter (sonst ausgewachsen). */
        boolean elder;
        boolean alive;
        /** Wie viel seines Lebens er noch hat (0 bis 1). */
        float health;
        /** Seit wann er hier haust – oder, ist er tot, seit wann der Hort leer steht. */
        long since;
        long lastRaid;
        /** Gerade auf Raubzug (nicht gespeichert: Nach einem Neustart ist er wieder daheim). */
        boolean away;

        Lair(BlockPos core, UUID dragon, DragonBreed breed, boolean elder, boolean alive, float health, long since, long lastRaid) {
            this.core = core.immutable();
            this.dragon = dragon;
            this.breed = breed;
            this.elder = elder;
            this.alive = alive;
            this.health = health;
            this.since = since;
            this.lastRaid = lastRaid;
        }

        public BlockPos core() {
            return this.core;
        }

        public UUID dragon() {
            return this.dragon;
        }

        public DragonBreed breed() {
            return this.breed;
        }

        public boolean elder() {
            return this.elder;
        }

        public boolean alive() {
            return this.alive;
        }

        public boolean away() {
            return this.away;
        }

        public float health() {
            return this.health;
        }

        /** Ein neuer Drache zieht ein. */
        void moveIn(ServerLevel level, boolean elder) {
            this.dragon = new UUID(level.getRandom().nextLong(), level.getRandom().nextLong());
            this.elder = elder;
            this.alive = true;
            this.health = 1.0f;
            this.since = level.getGameTime();
            this.lastRaid = level.getGameTime();
        }
    }

    public static final Codec<WildLairs> CODEC = Lair.CODEC.listOf().xmap(WildLairs::new, w -> new ArrayList<>(w.lairs.values()));

    private final Map<BlockPos, Lair> lairs = new LinkedHashMap<>();

    public WildLairs() {}

    private WildLairs(List<Lair> list) {
        list.forEach(lair -> this.lairs.put(lair.core, lair));
    }

    public static WildLairs of(ServerLevel level) {
        return level.getData(ModAttachments.WILD_LAIRS);
    }

    /** Etwas hat sich geändert: beim nächsten Speichern mitnehmen. */
    static void changed(ServerLevel level) {
        level.setData(ModAttachments.WILD_LAIRS, of(level));
    }

    public Collection<Lair> all() {
        return Collections.unmodifiableCollection(this.lairs.values());
    }

    public @Nullable Lair at(BlockPos core) {
        return this.lairs.get(core);
    }

    /** Der Hort dieses Drachen ({@code null}: Er hat keinen). */
    public @Nullable Lair of(UUID dragon) {
        for (Lair lair : this.lairs.values()) {
            if (lair.dragon.equals(dragon)) {
                return lair;
            }
        }
        return null;
    }

    /** Trägt einen Hort ein, den noch niemand gesehen hat (oder gibt den bekannten zurück). */
    static Lair settle(ServerLevel level, BlockPos core, DragonBreed breed, boolean elder) {
        WildLairs known = of(level);
        Lair lair = known.lairs.get(core);
        if (lair == null) {
            lair = new Lair(core, UUID.randomUUID(), breed, elder, true, 1.0f, level.getGameTime(), Long.MIN_VALUE / 2);
            known.lairs.put(lair.core, lair);
            changed(level);
        }
        return lair;
    }

    /** Vergisst einen Hort (für Tests). */
    static void forget(ServerLevel level, BlockPos core) {
        if (of(level).lairs.remove(core) != null) {
            changed(level);
        }
    }

    /** Der nächste Hort mit lebendem Herrn im Umkreis {@code radius} (waagrecht). */
    public @Nullable Lair nearest(BlockPos from, double radius) {
        Lair best = null;
        double least = radius * radius;
        for (Lair lair : this.lairs.values()) {
            double dx = lair.core.getX() - from.getX();
            double dz = lair.core.getZ() - from.getZ();
            double d = dx * dx + dz * dz;
            if (lair.alive && d <= least) {
                least = d;
                best = lair;
            }
        }
        return best;
    }
}
