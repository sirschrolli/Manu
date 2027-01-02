package io.github.sirschrolli.kingdomsatwar.war.honour;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;

/**
 * Das Buch der Gefallenen (seit 2.0, Teil 10, Anhang an der Oberwelt): Jeder Soldat, der für seinen Herrn fällt, steht darin mit Namen, Rang und Orden, dem Tag und wie es geschah. Das
 * Ehrenmal in der Siedlung zeigt die Namen ({@link MemorialTabletBlock}). Liegen dort heute Blumen, gehen die Lebenden mutiger in den Kampf.
 */
public final class FallenBook {
    /** So viele Namen behält es (die ältesten fallen heraus, gezählt werden alle). */
    public static final int KEEPS = 160;

    /** Ein Gefallener. */
    public record Fallen(Component name, int rank, int medals, long day, Component how) {
        public static final Codec<Fallen> CODEC = RecordCodecBuilder.create(i -> i.group(
                ComponentSerialization.CODEC.fieldOf("name").forGetter(Fallen::name),
                Codec.INT.optionalFieldOf("rank", 0).forGetter(Fallen::rank),
                Codec.INT.optionalFieldOf("medals", 0).forGetter(Fallen::medals),
                Codec.LONG.optionalFieldOf("day", 0L).forGetter(Fallen::day),
                ComponentSerialization.CODEC.optionalFieldOf("how", Component.empty()).forGetter(Fallen::how)
        ).apply(i, Fallen::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Fallen> STREAM_CODEC = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC, Fallen::name, ByteBufCodecs.VAR_INT, Fallen::rank, ByteBufCodecs.VAR_INT, Fallen::medals, ByteBufCodecs.VAR_LONG, Fallen::day,
                ComponentSerialization.STREAM_CODEC, Fallen::how, Fallen::new);
    }

    /** Die Gefallenen eines Herrn, die neuesten zuerst. */
    private static final class Roll {
        private static final Codec<Roll> CODEC = RecordCodecBuilder.create(i -> i.group(
                Fallen.CODEC.listOf().optionalFieldOf("men", List.of()).forGetter(r -> List.copyOf(r.men)),
                Codec.INT.optionalFieldOf("total", 0).forGetter(r -> r.total),
                Codec.LONG.optionalFieldOf("flowers", Long.MIN_VALUE).forGetter(r -> r.flowers)
        ).apply(i, Roll::new));

        private final List<Fallen> men = new ArrayList<>();
        private int total;
        private long flowers = Long.MIN_VALUE;

        private Roll() {}

        private Roll(List<Fallen> men, int total, long flowers) {
            this.men.addAll(men);
            this.total = Math.max(total, men.size());
            this.flowers = flowers;
        }
    }

    public static final Codec<FallenBook> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Roll.CODEC).xmap(FallenBook::new, b -> Map.copyOf(b.rolls));

    private final Map<UUID, Roll> rolls = new HashMap<>();

    public FallenBook() {}

    private FallenBook(Map<UUID, Roll> rolls) {
        this.rolls.putAll(rolls);
    }

    private static FallenBook of(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.FALLEN_BOOK);
    }

    private static void save(MinecraftServer server, FallenBook book) {
        server.overworld().setData(ModAttachments.FALLEN_BOOK, book);
    }

    /** Ein eigener Soldat ist gefallen. */
    public static void add(ServerLevel level, SoldierEntity man, DamageSource source) {
        UUID lord = man.getOwnerId();
        if (lord == null || man.isVillageGuard() || man.isMercenary() || man.getPersonalName().isEmpty() || source.is(DamageTypes.GENERIC_KILL)) {
            return;
        }
        Component name = man.getCustomName() == null ? man.getName() : man.getCustomName();
        enter(level.getServer(), lord, new Fallen(name.copy(), man.getRank(), man.medals(), PlayerRealms.day(level.getServer()), source.getLocalizedDeathMessage(man)));
    }

    public static void enter(MinecraftServer server, UUID lord, Fallen fallen) {
        FallenBook book = of(server);
        Roll roll = book.rolls.computeIfAbsent(lord, key -> new Roll());
        roll.men.addFirst(fallen);
        roll.total++;
        while (roll.men.size() > KEEPS) {
            roll.men.removeLast();
        }
        save(server, book);
    }

    /** Die Gefallenen dieses Herrn, die neuesten zuerst. */
    public static List<Fallen> of(MinecraftServer server, UUID lord) {
        Roll roll = of(server).rolls.get(lord);
        return roll == null ? List.of() : List.copyOf(roll.men);
    }

    public static int total(MinecraftServer server, UUID lord) {
        Roll roll = of(server).rolls.get(lord);
        return roll == null ? 0 : roll.total;
    }

    /** Blumen für die Gefallenen; {@code true}, wenn es heute die ersten sind. */
    public static boolean remember(MinecraftServer server, UUID lord) {
        FallenBook book = of(server);
        Roll roll = book.rolls.computeIfAbsent(lord, key -> new Roll());
        long day = PlayerRealms.day(server);
        if (roll.flowers == day) {
            return false;
        }
        roll.flowers = day;
        save(server, book);
        return true;
    }

    /** Liegen heute Blumen am Ehrenmal dieses Herrn? */
    public static boolean honoured(MinecraftServer server, UUID lord) {
        Roll roll = of(server).rolls.get(lord);
        return roll != null && roll.flowers == PlayerRealms.day(server);
    }

    public static void clear(MinecraftServer server, UUID lord) {
        FallenBook book = of(server);
        book.rolls.remove(lord);
        save(server, book);
    }
}
