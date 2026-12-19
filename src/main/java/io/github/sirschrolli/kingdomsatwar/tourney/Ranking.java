package io.github.sirschrolli.kingdomsatwar.tourney;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierNames;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/**
 * Die Rangliste der Turnierritter (seit 3.0.5, an der Oberwelt gespeichert): die Ritter der Reiche – je zwei aus jedem großen Reich,
 * je einer aus den kleineren Reichen, die ein Spieler kennt (höchstens {@value #MAX_LESSER}) – und die Spieler, die in den Schranken
 * geritten sind. Jeder hat Ruhm (eine Wertungszahl wie beim Schach: wer einen Stärkeren schlägt, gewinnt viel, wer gegen einen
 * Schwächeren verliert, verliert viel), dazu Tjoste, Siege und gewonnene Turniere. Die Ritter der Reiche reiten auch ohne Spieler
 * gegeneinander, jeden Tag ({@value #DAILY_BOUTS} Tjoste) – die Liste bleibt in Bewegung.
 */
public final class Ranking {
    /** Mit so viel Ruhm fängt ein Spieler an. */
    public static final int START = 1000;
    /** So stark ändert eine Tjost den Ruhm (höchstens; bei den Tjosten der Ritter untereinander etwas weniger). */
    public static final int K = 32;
    public static final int K_DAILY = 20;
    /** So viele Ritter der kleineren Reiche reiten höchstens mit. */
    public static final int MAX_LESSER = 8;
    /** So viele Tjoste reiten die Ritter jeden Tag untereinander. */
    public static final int DAILY_BOUTS = 2;

    /** Ein Ritter der Rangliste – einer der Reiche ({@code realm} gesetzt, {@code name} ist sein Vorname) oder ein Spieler. */
    public static final class Entry {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("key").forGetter(e -> e.key),
                Codec.STRING.fieldOf("name").forGetter(e -> e.name),
                Codec.STRING.optionalFieldOf("realm", "").forGetter(e -> e.realm),
                Codec.BOOL.optionalFieldOf("female", false).forGetter(e -> e.female),
                Codec.INT.optionalFieldOf("rating", START).forGetter(e -> e.rating),
                Codec.INT.optionalFieldOf("bouts", 0).forGetter(e -> e.bouts),
                Codec.INT.optionalFieldOf("wins", 0).forGetter(e -> e.wins),
                Codec.INT.optionalFieldOf("titles", 0).forGetter(e -> e.titles)
        ).apply(i, Entry::new));

        private final String key;
        private String name;
        private final String realm;
        private final boolean female;
        private int rating;
        private int bouts;
        private int wins;
        private int titles;

        Entry(String key, String name, String realm, boolean female, int rating, int bouts, int wins, int titles) {
            this.key = key;
            this.name = name;
            this.realm = realm;
            this.female = female;
            this.rating = rating;
            this.bouts = bouts;
            this.wins = wins;
            this.titles = titles;
        }

        public String key() {
            return this.key;
        }

        /** Der Vorname eines Ritters der Reiche, der Name eines Spielers. */
        public String name() {
            return this.name;
        }

        /** Das Reich des Ritters (leer bei Spielern). */
        public String realmId() {
            return this.realm;
        }

        public @Nullable Realm realm() {
            return this.realm.isEmpty() ? null : Realm.byId(this.realm);
        }

        public boolean player() {
            return this.realm.isEmpty();
        }

        public boolean female() {
            return this.female;
        }

        public int rating() {
            return this.rating;
        }

        public int bouts() {
            return this.bouts;
        }

        public int wins() {
            return this.wins;
        }

        public int titles() {
            return this.titles;
        }

        void addTitle() {
            this.titles++;
        }

        /** „Konrad von Eisenmark“ (in der Farbe des Reichs), bei Spielern der Name. */
        public Component displayName() {
            Realm realm = this.realm();
            if (realm == null) {
                return Component.literal(this.name);
            }
            return Component.translatable("tourney.kingdomsatwar.knight_name", this.name, realm.shortName());
        }

        /**
         * Wie geübt der Ritter in den Schranken ist, aus seinem Ruhm: 0 (bei 800 und weniger) bis 1 (bei 1600 und mehr) – danach
         * trifft er und hält er sich im Sattel.
         */
        public float skill() {
            return Math.clamp((this.rating - 800) / 800.0f, 0.0f, 1.0f);
        }
    }

    public static final Codec<Ranking> CODEC = RecordCodecBuilder.create(i -> i.group(
            Entry.CODEC.listOf().optionalFieldOf("knights", List.of()).forGetter(r -> List.copyOf(r.entries.values())),
            Codec.LONG.optionalFieldOf("sim_day", Long.MIN_VALUE).forGetter(r -> r.simDay),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("last_day", Map.of()).forGetter(r -> Map.copyOf(r.lastDay))
    ).apply(i, Ranking::new));

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private long simDay = Long.MIN_VALUE;
    /** Wann jeder Spieler zuletzt ein Turnier geritten ist (Tag). */
    private final Map<UUID, Long> lastDay = new LinkedHashMap<>();

    public Ranking() {}

    private Ranking(List<Entry> entries, long simDay, Map<UUID, Long> lastDay) {
        for (Entry entry : entries) {
            this.entries.put(entry.key, entry);
        }
        this.simDay = simDay;
        this.lastDay.putAll(lastDay);
    }

    public static Ranking of(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.RANKING);
    }

    /** Merkt die Änderungen zum Speichern vor. */
    public void save(MinecraftServer server) {
        server.overworld().setData(ModAttachments.RANKING, this);
    }

    // =====================================================================================
    // Die Ritter
    // =====================================================================================

    /**
     * Sorgt dafür, dass die Ritter der vier großen Reiche (je zwei) und der kleineren Reiche aus {@code lesser} (je einer, solange
     * Platz ist) auf der Liste stehen.
     */
    public void ensureRoster(Collection<Realm> lesser) {
        for (Realm realm : Realm.values()) {
            for (int index = 0; index < 2; index++) {
                this.addKnight(realm, index);
            }
        }
        int count = 0;
        for (Entry entry : this.entries.values()) {
            Realm realm = entry.realm();
            if (realm != null && !realm.great()) {
                count++;
            }
        }
        for (Realm realm : lesser) {
            if (count >= MAX_LESSER) {
                break;
            }
            if (!realm.great() && !this.entries.containsKey(knightKey(realm, 0))) {
                this.addKnight(realm, 0);
                count++;
            }
        }
    }

    private void addKnight(Realm realm, int index) {
        String key = knightKey(realm, index);
        if (this.entries.containsKey(key)) {
            return;
        }
        long seed = realm.id().hashCode() * 31L + index * 7919L + 17L;
        Random random = new Random(seed);
        boolean female = random.nextInt(7) == 0;
        String name = SoldierNames.random(RandomSource.create(seed), female);
        this.entries.put(key, new Entry(key, name, realm.id(), female, startRating(realm, index, random), 0, 0, 0));
    }

    /** Wie viel Ruhm ein Ritter anfangs hat: die großen Reiche mehr, ihr erster Ritter (der Meister) noch mehr; Reiterei hilft. */
    static int startRating(Realm realm, int index, Random random) {
        int rating = realm.great() ? 1120 : 1000;
        if (index == 0) {
            rating += 60;
        }
        rating += random.nextInt(121) - 60;
        if (realm.has(Realm.Trait.CAVALRY)) {
            rating += 80;
        } else if (realm.has(Realm.Trait.STALWART)) {
            rating += 30;
        }
        if (realm.has(Realm.Trait.UNDERMANNED)) {
            rating -= 30;
        } else if (realm.has(Realm.Trait.QUARRELSOME)) {
            rating -= 20;
        }
        return rating;
    }

    public static String knightKey(Realm realm, int index) {
        return realm.id() + "#" + index;
    }

    /** Der Eintrag des Spielers (wird angelegt; der Name wird aufgefrischt). */
    public Entry player(ServerPlayer player) {
        String key = player.getUUID().toString();
        Entry entry = this.entries.get(key);
        if (entry == null) {
            entry = new Entry(key, player.getName().getString(), "", false, START, 0, 0, 0);
            this.entries.put(key, entry);
        } else {
            entry.name = player.getName().getString();
        }
        return entry;
    }

    public @Nullable Entry get(String key) {
        return this.entries.get(key);
    }

    /** Alle, nach Ruhm (bei Gleichstand nach Siegen). */
    public List<Entry> sorted() {
        List<Entry> list = new ArrayList<>(this.entries.values());
        list.sort(Comparator.comparingInt((Entry e) -> -e.rating).thenComparingInt(e -> -e.titles).thenComparingInt(e -> -e.wins)
                .thenComparing(e -> e.key));
        return list;
    }

    /** Der Rang (1 = der beste) – oder 0, wenn er nicht auf der Liste steht. */
    public int rank(String key) {
        List<Entry> sorted = this.sorted();
        for (int i = 0; i < sorted.size(); i++) {
            if (sorted.get(i).key.equals(key)) {
                return i + 1;
            }
        }
        return 0;
    }

    /** Die Ritter der Reiche (ohne die Spieler). */
    public List<Entry> knights() {
        List<Entry> list = new ArrayList<>();
        for (Entry entry : this.entries.values()) {
            if (!entry.player()) {
                list.add(entry);
            }
        }
        return list;
    }

    // =====================================================================================
    // Tjoste
    // =====================================================================================

    /** Wie sicher {@code a} gegen {@code b} gewinnt (0 bis 1), nach ihrem Ruhm. */
    public static double expected(int a, int b) {
        return 1.0 / (1.0 + Math.pow(10.0, (b - a) / 400.0));
    }

    /** Eine Tjost ist entschieden: Ruhm wandert vom Verlierer zum Sieger (mehr, je stärker der Verlierer war). */
    public void bout(Entry winner, Entry loser, int k) {
        double expected = expected(winner.rating, loser.rating);
        int delta = Math.max(1, (int) Math.round(k * (1.0 - expected)));
        winner.rating += delta;
        loser.rating -= delta;
        winner.bouts++;
        winner.wins++;
        loser.bouts++;
    }

    /** Ein neuer Tag: Die Ritter der Reiche reiten {@value #DAILY_BOUTS} Tjoste gegeneinander (Ergebnis nach Ruhm und Glück). */
    public boolean newDay(long day, RandomSource random) {
        if (day == this.simDay) {
            return false;
        }
        boolean first = this.simDay == Long.MIN_VALUE;
        this.simDay = day;
        List<Entry> knights = this.knights();
        if (first || knights.size() < 2) {
            return true;
        }
        for (int bout = 0; bout < DAILY_BOUTS; bout++) {
            Entry a = knights.get(random.nextInt(knights.size()));
            Entry b = knights.get(random.nextInt(knights.size()));
            if (a == b) {
                continue;
            }
            if (random.nextDouble() < expected(a.rating, b.rating)) {
                this.bout(a, b, K_DAILY);
            } else {
                this.bout(b, a, K_DAILY);
            }
        }
        return true;
    }

    /** Ist ein Turnier für den Spieler heute noch frei? */
    public boolean mayRide(UUID player, long day) {
        Long last = this.lastDay.get(player);
        return last == null || last < day;
    }

    public void rode(UUID player, long day) {
        this.lastDay.put(player, day);
    }

    /** Für Tests: der Spieler darf heute wieder. */
    public void forgetDay(UUID player) {
        this.lastDay.remove(player);
    }
}
