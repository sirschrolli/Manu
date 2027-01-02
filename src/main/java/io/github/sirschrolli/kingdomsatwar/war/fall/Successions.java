package io.github.sirschrolli.kingdomsatwar.war.fall;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jspecify.annotations.Nullable;

/**
 * Alte Reiche gehen unter, neue entstehen (seit 2.0). Zerbricht ein kleineres Reich an einem {@link Strifes Thronstreit}, herrscht in seiner Burg fortan ein anderes: mit eigenem Namen, eigenen Farben,
 * eigenem Wappen und einem neuen Herrscher. Was mit dem alten vereinbart war, gilt nicht mehr. Hier steht, welches Reich heute an welchem Sitz herrscht; {@link Realm#origin} ist das, das die Burg einst
 * baute. Die vier großen Reiche gehen nie unter.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Successions {
    /** So viele Untergänge merkt sich die Welt. */
    private static final int REMEMBERED = 60;

    /** Ein Reich ging unter, ein anderes trat an seine Stelle: an welchem Tag, und woran es zerbrach. */
    public record Past(Realm old, Realm now, long day, int cause) {
        static final Codec<Past> CODEC = RecordCodecBuilder.create(i -> i.group(
                Realm.CODEC.fieldOf("old").forGetter(Past::old), Realm.CODEC.fieldOf("now").forGetter(Past::now), Codec.LONG.fieldOf("day").forGetter(Past::day),
                Codec.INT.optionalFieldOf("cause", 0).forGetter(Past::cause)).apply(i, Past::new));
    }

    /** Was gespeichert wird (an der Oberwelt). */
    public static final class Book {
        private static final Codec<Map<Realm, Integer>> NUMBERS = Codec.unboundedMap(Realm.CODEC, Codec.INT);
        public static final Codec<Book> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(Realm.CODEC, Realm.CODEC).optionalFieldOf("now", Map.of()).forGetter(b -> Map.copyOf(b.now)),
                NUMBERS.optionalFieldOf("hold", Map.of()).forGetter(b -> Map.copyOf(b.hold)),
                NUMBERS.optionalFieldOf("trouble", Map.of()).forGetter(b -> Map.copyOf(b.trouble)),
                Codec.LONG.optionalFieldOf("counted", -1L).forGetter(b -> b.counted),
                Codec.LONG.optionalFieldOf("calm", -1L).forGetter(b -> b.calm),
                Codec.unboundedMap(Realm.CODEC, Codec.LONG).optionalFieldOf("enters", Map.of()).forGetter(b -> Map.copyOf(b.enters)),
                Past.CODEC.listOf().optionalFieldOf("past", List.of()).forGetter(b -> List.copyOf(b.past))
        ).apply(i, Book::new));

        /** An welchem Sitz (Schlüssel: das Reich, das die Burg baute) heute wer herrscht. */
        final Map<Realm, Realm> now = new HashMap<>();
        /** Der innere Halt der Reiche, um die es nicht steht wie am ersten Tag ({@link Hold}). */
        final Map<Realm, Integer> hold = new HashMap<>();
        /** Woran ein Reich gerade krankt ({@link Hold.Cause}). */
        final Map<Realm, Integer> trouble = new HashMap<>();
        /** Der letzte gezählte Tag, und ab welchem Tag wieder irgendwo etwas aus den Fugen gerät. */
        long counted;
        long calm;
        /** In wessen Burg der neue Herrscher noch einziehen muss, und bis wann (Spielzeit) es dabei etwas zu sehen gibt ({@link Takeover}). */
        final Map<Realm, Long> enters = new HashMap<>();
        final List<Past> past = new ArrayList<>();

        public Book() {
            this.counted = -1L;
            this.calm = -1L;
        }

        private Book(Map<Realm, Realm> now, Map<Realm, Integer> hold, Map<Realm, Integer> trouble, long counted, long calm, Map<Realm, Long> enters, List<Past> past) {
            this.now.putAll(now);
            this.hold.putAll(hold);
            this.trouble.putAll(trouble);
            this.counted = counted;
            this.calm = calm;
            this.enters.putAll(enters);
            this.past.addAll(past);
        }
    }

    /** Dasselbe wie {@link Book#now}, für alle, die gerade keine Welt zur Hand haben (das Bauteil einer Burg, die Karte der Reiche); gefüllt, sobald die Oberwelt geladen ist. */
    private static final Map<Realm, Realm> NOW = new ConcurrentHashMap<>();

    private Successions() {}

    static Book book(ServerLevel level) {
        return level.getServer().overworld().getData(ModAttachments.SUCCESSIONS);
    }

    static void save(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        overworld.setData(ModAttachments.SUCCESSIONS, overworld.getData(ModAttachments.SUCCESSIONS));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            NOW.clear();
            NOW.putAll(level.getData(ModAttachments.SUCCESSIONS).now);
        }
    }

    // =====================================================================================
    // Wer heute herrscht
    // =====================================================================================

    /** Das Reich, das heute dort herrscht, wo dieses herrschte (meistens es selbst; ein Spiel, das nur zuschaut, weiß von keinem Umsturz und glaubt, was ihm der Server nennt). */
    public static Realm now(Realm realm) {
        return NOW.isEmpty() ? realm : NOW.getOrDefault(realm.origin(), realm);
    }

    /** Gibt es dieses Reich nicht mehr? */
    public static boolean gone(Realm realm) {
        return now(realm) != realm;
    }

    /** Der letzte Umsturz an diesem Sitz ({@code null}: Dort herrscht, wer schon immer dort herrschte). */
    public static @Nullable Past last(ServerLevel level, Realm realm) {
        Past found = null;
        for (Past past : book(level).past) {
            if (past.now.equals(realm)) {
                found = past;
            }
        }
        return found;
    }

    // =====================================================================================
    // Der Umsturz
    // =====================================================================================

    /** Ein Reich, das es noch nicht gibt, für diesen Sitz: mit anderen Farben und einem anderen Namen als alle, die dort schon herrschten. */
    static Realm pretender(ServerLevel level, Realm old) {
        List<Realm> before = new ArrayList<>(List.of(old, old.origin()));
        for (Past past : book(level).past) {
            if (past.now.origin() == old.origin()) {
                before.add(past.now);
            }
        }
        Realm made = Realm.successor(old, level.getRandom().nextLong());
        for (int i = 0; i < 40 && before.contains(made) | made.field() == old.field() | before.stream().anyMatch(made::namesake); i++) {
            made = Realm.successor(old, level.getRandom().nextLong());
        }
        return made;
    }

    /** Das alte Reich ist Geschichte: Ab jetzt herrscht das neue, und niemand ist mehr an alte Verträge gebunden. */
    public static void fall(ServerLevel any, Realm old, Realm now, int cause) {
        ServerLevel level = any.getServer().overworld();
        Book book = book(level);
        book.now.put(old.origin(), now);
        NOW.put(old.origin(), now);
        book.hold.remove(old);
        book.trouble.remove(old);
        book.hold.put(now, Hold.FRESH);
        book.enters.remove(old);
        book.enters.put(now, level.getGameTime() + Takeover.WAITS);
        book.past.add(new Past(old, now, PlayerRealms.day(level.getServer()), cause));
        while (book.past.size() > REMEMBERED) {
            book.past.removeFirst();
        }
        save(level);
        RealmState.of(level).succeed(old, now);
        RealmState.of(level).save(level);
        io.github.sirschrolli.kingdomsatwar.war.feud.Feuds.succeed(level, old, now);
        io.github.sirschrolli.kingdomsatwar.war.captain.Captains.leave(level, old);
        io.github.sirschrolli.kingdomsatwar.siege.WallCollapse.succeed(level, old, now);
        io.github.sirschrolli.kingdomsatwar.embassy.Embassies.fell(level, old, now);
        List<Entity> theirs = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof RealmWarriorEntity || entity instanceof RealmEnvoyEntity) {
                theirs.add(entity);
            }
        }
        theirs.forEach(entity -> convert(level, entity));
        KingdomsAtWar.LOGGER.info("{} ist untergegangen; an seiner Stelle herrscht jetzt {} ({})", old.id(), now.id(), Hold.Cause.of(cause));
    }

    /**
     * Wer noch die Farben eines untergegangenen Reichs trägt, dient jetzt dem neuen (gerufen, sobald ihn jemand sieht). Der alte Herrscher ist über alle Berge, und sein Platz bleibt frei, bis der neue
     * einzieht. {@code false}: Ihn gibt es nicht mehr.
     */
    public static boolean convert(ServerLevel level, Entity entity) {
        if (entity instanceof RealmEnvoyEntity envoy) {
            if (gone(envoy.realm())) {
                envoy.setRealm(now(envoy.realm()));
            }
            return true;
        }
        if (!(entity instanceof RealmWarriorEntity man) || man.raid() != null || !gone(man.realm())) {
            return true;
        }
        if (man instanceof RealmLordEntity lord) {
            if (lord.fate() == RealmLordEntity.FREE) {
                lord.discard();
                return false;
            }
            return true;                                                                       // (ein Gefangener oder ein Statthalter bleibt, wer er ist)
        }
        man.setRealm(now(man.realm()));
        return true;
    }

    /** Alles vergessen (Prüfungen). */
    public static void reset(ServerLevel any) {
        ServerLevel level = any.getServer().overworld();
        Book book = book(level);
        book.now.clear();
        NOW.clear();
        book.hold.clear();
        book.trouble.clear();
        book.enters.clear();
        book.past.clear();
        book.counted = -1L;
        book.calm = -1L;
        save(level);
    }
}
