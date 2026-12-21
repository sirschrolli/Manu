package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Was das Stadtfenster zeigt: ein Abbild der Siedlung für einen Spieler (Name, Stufe, Bewohner, Preise, Baustellen,
 * Voraussetzungen der Krönung, der Rat). Wird vom Server geschickt. {@code isOwner}: Der Spieler darf die Siedlung
 * verwalten (Herr oder Mitregent); {@code lord}: Er ist ihr Herr. {@code council}: die Namen der Mitregenten;
 * {@code candidates}: wen der Herr gerade ernennen könnte (Spieler bei ihm am Banner).
 */
public record TownView(String name, String owner, boolean isOwner, int tier, int capacity, int radius, int reputation, boolean crowned,
        boolean queen, List<ResidentView> residents, List<HireView> hires, List<BuildView> builds, List<ProjectView> projects, int crown,
        boolean storage, List<Integer> stock, int food, boolean lord, List<String> council, List<String> candidates, List<LordView> lords,
        java.util.Optional<ReignView> reign) {

    /**
     * Seit 3.0.4: wie die Siedlung regiert wird (für den Reiter „Herrschaft“). {@code tax}: {@link
     * io.github.sirschrolli.kingdomsatwar.war.ReignState.Tax}; {@code mood}: Stimmung (0–100), {@code trend}: wie sie sich jeden Tag
     * ändert, {@code chance}: wie wahrscheinlich morgen ein Aufstand losbricht (Prozent); {@code treasury}/{@code capacity}: Stadtkasse und
     * was sie fasst, {@code income}: was am Tag einkommt, {@code taxes}: davon die Steuern; {@code fiefs}: Lehensdörfer, {@code levy}:
     * so viele Mann stellt der Heerbann, {@code levyWait}: in so vielen Tagen wieder; {@code decree}: {@link
     * io.github.sirschrolli.kingdomsatwar.war.ReignState.Decree}, {@code decreeLocked}: heute schon geändert; {@code rebels}: wie viele
     * noch kämpfen, {@code risen}: wie viele sich erhoben haben; {@code hungry}: Bürger ohne Mahlzeit; {@code targets}: Reiche für die
     * Spione (Kennung) mit {@code chances} (Prozent); {@code spyRealm}/{@code spyMission}/{@code spyTicks}: der Spion unterwegs (leer:
     * keiner); {@code reportRealm}/{@code reportMission}/{@code reportOutcome}: wie die letzte Mission ausging (leer: noch keine).
     */
    public record ReignView(int tax, int mood, int trend, int chance, int treasury, int capacity, int income, int taxes, int fiefs, int levy,
            int levyWait, int decree, boolean decreeLocked, int rebels, int risen, int hungry, List<String> targets, List<Integer> chances,
            String spyRealm, int spyMission, int spyTicks, String reportRealm, int reportMission, int reportOutcome) {
        static final StreamCodec<RegistryFriendlyByteBuf, ReignView> STREAM_CODEC = StreamCodec.of(ReignView::write, ReignView::read);
        private static final StreamCodec<io.netty.buffer.ByteBuf, List<String>> IDS = ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(64));
        private static final StreamCodec<io.netty.buffer.ByteBuf, List<Integer>> INTS = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(64));

        private static void write(RegistryFriendlyByteBuf buf, ReignView v) {
            buf.writeVarInt(v.tax);
            buf.writeVarInt(v.mood);
            buf.writeInt(v.trend);
            buf.writeVarInt(v.chance);
            buf.writeVarInt(v.treasury);
            buf.writeVarInt(v.capacity);
            buf.writeVarInt(v.income);
            buf.writeVarInt(v.taxes);
            buf.writeVarInt(v.fiefs);
            buf.writeVarInt(v.levy);
            buf.writeVarInt(v.levyWait);
            buf.writeVarInt(v.decree);
            buf.writeBoolean(v.decreeLocked);
            buf.writeVarInt(v.rebels);
            buf.writeVarInt(v.risen);
            buf.writeVarInt(v.hungry);
            IDS.encode(buf, v.targets);
            INTS.encode(buf, v.chances);
            buf.writeUtf(v.spyRealm, 64);
            buf.writeVarInt(v.spyMission);
            buf.writeVarInt(v.spyTicks);
            buf.writeUtf(v.reportRealm, 64);
            buf.writeVarInt(v.reportMission);
            buf.writeVarInt(v.reportOutcome);
        }

        private static ReignView read(RegistryFriendlyByteBuf buf) {
            return new ReignView(buf.readVarInt(), buf.readVarInt(), buf.readInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), IDS.decode(buf), INTS.decode(buf), buf.readUtf(64), buf.readVarInt(),
                    buf.readVarInt(), buf.readUtf(64), buf.readVarInt(), buf.readVarInt());
        }

        /** Was der Herr gerade sieht – auf dem Server gebaut. */
        static ReignView of(ServerPlayer player, Town town) {
            net.minecraft.server.MinecraftServer server = player.level().getServer();
            var rule = io.github.sirschrolli.kingdomsatwar.war.Reign.rule(server, town.id());
            ServerLevel level = server.getLevel(town.dimension());
            int hungry = 0;
            if (level != null) {
                for (Town.Resident r : town.residents()) {
                    if (level.getEntity(r.entity()) instanceof CitizenEntity citizen && citizen.isHungry()) {
                        hungry++;
                    }
                }
            }
            List<String> targets = new ArrayList<>();
            List<Integer> chances = new ArrayList<>();
            for (io.github.sirschrolli.kingdomsatwar.war.Realm realm : io.github.sirschrolli.kingdomsatwar.war.Reign.spyTargets(player)) {
                if (targets.size() >= 64) {
                    break;
                }
                targets.add(realm.id());
                chances.add(Math.round(io.github.sirschrolli.kingdomsatwar.war.Reign.spyChance(realm) * 100.0f));
            }
            var spy = rule.spy();
            var report = rule.report();
            long now = server.overworld().getGameTime();
            return new ReignView(rule.tax().ordinal(), rule.mood(), io.github.sirschrolli.kingdomsatwar.war.Reign.trend(rule),
                    io.github.sirschrolli.kingdomsatwar.war.Reign.uprisingChance(town, rule), rule.treasury(),
                    io.github.sirschrolli.kingdomsatwar.war.Reign.capacity(town, rule), io.github.sirschrolli.kingdomsatwar.war.Reign.income(town, rule),
                    rule.rising() ? 0 : io.github.sirschrolli.kingdomsatwar.war.Reign.taxes(town, rule), rule.fiefs(),
                    io.github.sirschrolli.kingdomsatwar.war.Reign.levySize(rule), io.github.sirschrolli.kingdomsatwar.war.Reign.levyWait(server, rule),
                    town.crowned() ? rule.decree().ordinal() : 0, rule.decreeDay() == io.github.sirschrolli.kingdomsatwar.war.Reign.day(server),
                    rule.rebels().size(), rule.risen(), hungry, targets, chances, spy == null ? "" : spy.realm(),
                    spy == null ? -1 : spy.mission().ordinal(), spy == null ? 0 : (int) Math.max(0L, spy.back() - now),
                    report == null ? "" : report.realm(), report == null ? -1 : report.mission().ordinal(),
                    report == null ? -1 : report.outcome().ordinal());
        }
    }

    /**
     * Seit 3.0.3: ein anderes Reich eines Spielers, wie es zum eigenen steht (für den Reiter „Reiche“). {@code id}: Kennung der Siedlung;
     * {@code standing}: {@link io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Standing}; {@code derived}: bestimmt über einen
     * Lehnsherrn; {@code incoming}/{@code outgoing}: offenes Angebot von ihm / an ihn ({@link
     * io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Proposal}, −1: keines); {@code days}: Tage Waffenruhe; {@code tribute}: Tribut
     * am Tag (bei Lehen), {@code owed}: was offen ist; {@code online}: sein Herr ist da; {@code actions}: was der Betrachter tun kann
     * (Bits von {@link io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action}).
     */
    public record LordView(String id, String name, String lord, int tier, int standing, boolean derived, int incoming, int outgoing, int days,
            int tribute, int owed, boolean online, int actions) {
        static final StreamCodec<RegistryFriendlyByteBuf, LordView> STREAM_CODEC = StreamCodec.of(LordView::write, LordView::read);

        private static void write(RegistryFriendlyByteBuf buf, LordView v) {
            buf.writeUtf(v.id, 64);
            buf.writeUtf(v.name, 128);
            buf.writeUtf(v.lord, 64);
            buf.writeVarInt(v.tier);
            buf.writeVarInt(v.standing);
            buf.writeBoolean(v.derived);
            buf.writeVarInt(v.incoming);
            buf.writeVarInt(v.outgoing);
            buf.writeVarInt(v.days);
            buf.writeVarInt(v.tribute);
            buf.writeVarInt(v.owed);
            buf.writeBoolean(v.online);
            buf.writeVarInt(v.actions);
        }

        private static LordView read(RegistryFriendlyByteBuf buf) {
            return new LordView(buf.readUtf(64), buf.readUtf(128), buf.readUtf(64), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt());
        }
    }

    /**
     * Ein Bürger: Name, Beruf, Zustand (0 = unterwegs, 1 = bei der Arbeit, 2 = schläft, 3 = fern, 4 = hungrig, 5 = im Aufstand,
     * 6 = hat aufgegeben), mit Bett und Werkstatt.
     */
    public record ResidentView(String name, int profession, int variant, int state, boolean bed, boolean work) {
        static final StreamCodec<RegistryFriendlyByteBuf, ResidentView> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, ResidentView::name,
                ByteBufCodecs.VAR_INT, ResidentView::profession,
                ByteBufCodecs.VAR_INT, ResidentView::variant,
                ByteBufCodecs.VAR_INT, ResidentView::state,
                ByteBufCodecs.BOOL, ResidentView::bed,
                ByteBufCodecs.BOOL, ResidentView::work,
                ResidentView::new);
    }

    /** Anheuern: Preis, wie viele es schon gibt, und ob es geht (0 = ja, 1 = keine Werkstatt, 2 = kein Bett). */
    public record HireView(int price, int count, int blocked) {
        static final StreamCodec<RegistryFriendlyByteBuf, HireView> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, HireView::price,
                ByteBufCodecs.VAR_INT, HireView::count,
                ByteBufCodecs.VAR_INT, HireView::blocked,
                HireView::new);
    }

    /**
     * Bauen: Preis, wie viele stehen, ob die Stufe reicht, und die Baustoffe (Einheiten je {@link Material}: erst das
     * Höchste, dann das Wenigste, was einer der Entwürfe braucht).
     */
    public record BuildView(int price, int count, boolean allowed, List<Integer> costs) {
        static final StreamCodec<RegistryFriendlyByteBuf, BuildView> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, BuildView::price,
                ByteBufCodecs.VAR_INT, BuildView::count,
                ByteBufCodecs.BOOL, BuildView::allowed,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), BuildView::costs,
                BuildView::new);

        /** Höchstens so viel braucht ein Entwurf. */
        public int cost(Material material) {
            return material.ordinal() < this.costs.size() ? this.costs.get(material.ordinal()) : 0;
        }

        /** Mindestens so viel braucht ein Entwurf. */
        public int minCost(Material material) {
            int i = Material.values().length + material.ordinal();
            return i < this.costs.size() ? this.costs.get(i) : this.cost(material);
        }
    }

    /**
     * Eine Baustelle: was gebaut wird (bei eigenen Plänen mit Namen), wie weit (Promille), auf welchen Baustoff sie wartet
     * (−1: auf keinen) oder auf welchen kostbaren Block (leer: keinen), und ob abschnittsweise gebaut wird.
     */
    public record ProjectView(int type, String name, int permille, int waiting, net.minecraft.world.item.ItemStack waitingItem, boolean fast,
            java.util.Optional<SiteView> site, Lack lack) {
        static final StreamCodec<RegistryFriendlyByteBuf, ProjectView> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ProjectView::type,
                ByteBufCodecs.STRING_UTF8, ProjectView::name,
                ByteBufCodecs.VAR_INT, ProjectView::permille,
                ByteBufCodecs.VAR_INT, ProjectView::waiting,
                net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC, ProjectView::waitingItem,
                ByteBufCodecs.BOOL, ProjectView::fast,
                ByteBufCodecs.optional(SiteView.STREAM_CODEC), ProjectView::site,
                Lack.STREAM_CODEC, ProjectView::lack,
                ProjectView::new);

        /** Wartet der Baumeister dieser Baustelle gerade auf einen Baustoff oder einen kostbaren Block? */
        public boolean stalled() {
            return this.waiting >= 0 || !this.waitingItem.isEmpty();
        }
    }

    /**
     * Was einer Baustelle für den Rest des Baus fehlt (seit 1.0 Beta 13): Einheiten je Baustoff (in der Reihenfolge von
     * {@link Material}) und kostbare Blöcke – über das hinaus, was im Lager liegt und die Baumeister schon bei sich tragen.
     */
    public record Lack(List<Integer> units, List<PreciousLack> precious) {
        public static final Lack NONE = new Lack(List.of(), List.of());
        static final StreamCodec<RegistryFriendlyByteBuf, Lack> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Lack::units,
                PreciousLack.STREAM_CODEC.apply(ByteBufCodecs.list()), Lack::precious,
                Lack::new);

        public int units(Material material) {
            return material.ordinal() < this.units.size() ? this.units.get(material.ordinal()) : 0;
        }

        /** Fehlt überhaupt etwas? */
        public boolean any() {
            return !this.precious.isEmpty() || this.units.stream().anyMatch(n -> n > 0);
        }

        /** Als Text für den Chat: „40 Holz, 12 Stein und 3× Glas“. */
        public Component describe() {
            List<Component> parts = new ArrayList<>();
            for (Material m : Material.values()) {
                if (this.units(m) > 0) {
                    parts.add(Component.translatable("message.kingdomsatwar.town.lack.units", this.units(m), Component.translatable(m.translationKey())));
                }
            }
            for (PreciousLack p : this.precious) {
                parts.add(Component.translatable("message.kingdomsatwar.town.lack.precious", p.count(), p.item().getHoverName()));
            }
            if (parts.isEmpty()) {
                return Component.empty();
            }
            MutableComponent out = parts.getFirst().copy();
            for (int i = 1; i < parts.size(); i++) {
                out.append(Component.translatable(i == parts.size() - 1 ? "message.kingdomsatwar.town.lack.and" : "message.kingdomsatwar.town.lack.comma"))
                        .append(parts.get(i));
            }
            return out;
        }
    }

    /** Ein kostbarer Block, von dem einer Baustelle noch {@code count} Stück fehlen. */
    public record PreciousLack(net.minecraft.world.item.ItemStack item, int count) {
        static final StreamCodec<RegistryFriendlyByteBuf, PreciousLack> STREAM_CODEC = StreamCodec.composite(
                net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC, PreciousLack::item,
                ByteBufCodecs.VAR_INT, PreciousLack::count,
                PreciousLack::new);
    }

    /**
     * Was die Siedlung für ihre Baustellen schon hat (seit 1.0 Beta 13): das Lager und was die Baumeister bei sich tragen. Es
     * wird Baustelle für Baustelle aufgebraucht (die erste zuerst), damit zwei Baustellen nicht dieselbe Truhe zählen.
     */
    public static final class Supply {
        private final ServerLevel level;
        private final Town town;
        private final int[] units;
        private final java.util.Map<net.minecraft.world.item.Item, Integer> carried = new java.util.HashMap<>();
        private final java.util.Map<net.minecraft.world.item.Item, Integer> items = new java.util.HashMap<>();

        public Supply(ServerLevel level, Town town, int[] stock) {
            this.level = level;
            this.town = town;
            this.units = java.util.Arrays.copyOf(stock, Material.values().length);
            for (Town.Resident r : town.residents()) {
                if (r.profession() == Profession.BUILDER && level.getEntity(r.entity()) instanceof CitizenEntity citizen) {
                    for (Material m : Material.values()) {
                        this.units[m.ordinal()] += citizen.stock(m);
                    }
                    net.minecraft.world.SimpleContainer box = citizen.carried();
                    for (int i = 0; i < box.getContainerSize(); i++) {
                        net.minecraft.world.item.ItemStack s = box.getItem(i);
                        if (!s.isEmpty()) {
                            this.carried.merge(s.getItem(), s.getCount(), Integer::sum);
                        }
                    }
                }
            }
        }

        /** Nimmt bis zu {@code want} Einheiten des Baustoffs und sagt, wie viele fehlen. */
        int take(Material m, int want) {
            int got = Math.min(want, this.units[m.ordinal()]);
            this.units[m.ordinal()] -= got;
            return want - got;
        }

        /** Nimmt bis zu {@code want} Stück des Blocks und sagt, wie viele fehlen. */
        int take(net.minecraft.world.item.Item item, int want) {
            int have = this.items.computeIfAbsent(item, i -> TownStorage.count(this.level, this.town, i) + this.carried.getOrDefault(i, 0));
            int got = Math.min(want, have);
            this.items.put(item, have - got);
            return want - got;
        }
    }

    /** Was dieser Baustelle für den Rest des Baus fehlt, nachdem die Baustellen vor ihr sich aus dem Lager bedient haben. */
    public static Lack lack(ServerLevel level, Town town, Town.Project project) {
        Supply supply = new Supply(level, town, TownStorage.counts(level, town));
        for (Town.Project p : town.projects()) {
            Lack lack = lack(level, p, supply);
            if (p == project) {
                return lack;
            }
        }
        return lack(level, project, supply);
    }

    /**
     * Was einer Baustelle für den Rest des Baus fehlt (seit 1.0 Beta 13): was sie noch braucht, abzüglich dessen, was im Lager
     * liegt und die Baumeister schon bei sich tragen ({@code supply}, wird dabei aufgebraucht). Wartet sie gerade auf etwas,
     * steht das auf jeden Fall dabei.
     */
    public static Lack lack(ServerLevel level, Town.Project project, Supply supply) {
        int[] need = project.remaining(level);
        List<Integer> units = new ArrayList<>();
        for (Material m : Material.values()) {
            int missing = supply.take(m, need[m.ordinal()]);
            units.add(project.waiting == m ? Math.max(1, missing) : missing);
        }
        java.util.Map<net.minecraft.world.item.Item, Integer> want = project.remainingPrecious(level);
        if (project.waitingItem != null) {
            want.merge(project.waitingItem, 1, Math::max);
        }
        List<PreciousLack> precious = new ArrayList<>();
        for (java.util.Map.Entry<net.minecraft.world.item.Item, Integer> e : want.entrySet()) {
            int missing = supply.take(e.getKey(), e.getValue());
            if (e.getKey() == project.waitingItem) {
                missing = Math.max(1, missing);
            }
            if (missing > 0) {
                precious.add(new PreciousLack(new net.minecraft.world.item.ItemStack(e.getKey()), missing));
            }
        }
        return new Lack(units, precious);
    }

    /**
     * Eine Großbaustelle im Stadtfenster: die Karte ihrer Abschnitte ({@link SiteSections#map}, Zeile für Zeile, {@code width}
     * breit) und wie viele Baumeister gerade daran arbeiten.
     */
    public record SiteView(int width, byte[] map, int builders) {
        static final StreamCodec<RegistryFriendlyByteBuf, SiteView> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SiteView::width,
                ByteBufCodecs.BYTE_ARRAY, SiteView::map,
                ByteBufCodecs.VAR_INT, SiteView::builders,
                SiteView::new);

        /** Wie viele Abschnitte ganz fertig sind. */
        public int done() {
            int n = 0;
            for (byte b : this.map) {
                if (b == SiteSections.DONE) {
                    n++;
                }
            }
            return n;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof SiteView v && v.width == this.width && v.builders == this.builders && java.util.Arrays.equals(v.map, this.map);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.width, this.builders, java.util.Arrays.hashCode(this.map));
        }
    }

    /** Für wie viele Tage das Essen im Lager alle Bürger satt macht. */
    public int foodDays() {
        return TownFood.days(this.food, this.residents.size());
    }

    /** Wie viele Einheiten eines Baustoffs im Lager liegen. */
    public int stock(Material material) {
        return material.ordinal() < this.stock.size() ? this.stock.get(material.ordinal()) : 0;
    }

    /** Bits der Krönungs-Voraussetzungen. */
    public static final int CROWN_SEAL = 1;
    public static final int CROWN_CITY = 2;
    public static final int CROWN_REPUTATION = 4;
    public static final int CROWN_HALL = 8;
    public static final int CROWN_CROWN = 16;
    public static final int CROWN_DONE = 32;

    public static final StreamCodec<RegistryFriendlyByteBuf, TownView> STREAM_CODEC = StreamCodec.of(TownView::write, TownView::read);

    private static void write(RegistryFriendlyByteBuf buf, TownView v) {
        buf.writeUtf(v.name);
        buf.writeUtf(v.owner);
        buf.writeBoolean(v.isOwner);
        buf.writeVarInt(v.tier);
        buf.writeVarInt(v.capacity);
        buf.writeVarInt(v.radius);
        buf.writeVarInt(v.reputation);
        buf.writeBoolean(v.crowned);
        buf.writeBoolean(v.queen);
        ResidentView.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, v.residents);
        HireView.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, v.hires);
        BuildView.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, v.builds);
        ProjectView.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, v.projects);
        buf.writeVarInt(v.crown);
        buf.writeBoolean(v.storage);
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).encode(buf, v.stock);
        buf.writeVarInt(v.food);
        buf.writeBoolean(v.lord);
        NAMES.encode(buf, v.council);
        NAMES.encode(buf, v.candidates);
        LORDS.encode(buf, v.lords);
        ByteBufCodecs.optional(ReignView.STREAM_CODEC).encode(buf, v.reign);
    }

    /** Die anderen Reiche (höchstens so viele, wie das Fenster zeigt). */
    private static final StreamCodec<RegistryFriendlyByteBuf, List<LordView>> LORDS = LordView.STREAM_CODEC.apply(
            ByteBufCodecs.list(io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.MAX_ROWS));

    /** Spielernamen (eine Handvoll). */
    private static final StreamCodec<io.netty.buffer.ByteBuf, List<String>> NAMES = ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(16));

    private static TownView read(RegistryFriendlyByteBuf buf) {
        return new TownView(buf.readUtf(), buf.readUtf(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readBoolean(), buf.readBoolean(),
                ResidentView.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
                HireView.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
                BuildView.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
                ProjectView.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
                buf.readVarInt(), buf.readBoolean(), ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).decode(buf), buf.readVarInt(),
                buf.readBoolean(), NAMES.decode(buf), NAMES.decode(buf), LORDS.decode(buf), ByteBufCodecs.optional(ReignView.STREAM_CODEC).decode(buf));
    }

    public TownTier tierValue() {
        return TownTier.values()[Math.max(0, Math.min(TownTier.values().length - 1, this.tier))];
    }

    public Reputation.Rank rank() {
        return Reputation.Rank.of(this.reputation);
    }

    /** Das Abbild der Siedlung für diesen Spieler. */
    public static TownView of(ServerPlayer player, Town town) {
        ServerLevel level = player.level().getServer().getLevel(town.dimension());
        List<ResidentView> residents = new ArrayList<>();
        for (Town.Resident r : town.residents()) {
            int state = 3;
            if (level != null && level.getEntity(r.entity()) instanceof CitizenEntity citizen) {
                // seit 3.0.4: 5 – im Aufstand, 6 – hat aufgegeben
                state = citizen.isRebel() ? 5 : citizen.hasSurrendered() ? 6 : citizen.isSleeping() ? 2 : citizen.isHungry() ? 4
                        : citizen.isWorking() ? 1 : 0;
            }
            residents.add(new ResidentView(r.name(), r.profession().ordinal(), r.variant(), state, r.bed().isPresent(),
                    r.work().isPresent() || r.profession().workplace() == null));
        }
        List<HireView> hires = new ArrayList<>();
        for (Profession p : Profession.values()) {
            int blocked = !TownManager.hasWorkplace(town, p) ? 1 : town.freeBeds() <= 0 ? 2 : 0;
            hires.add(new HireView(TownManager.hirePrice(town, p, player), town.count(p), blocked));
        }
        List<BuildView> builds = new ArrayList<>();
        for (BuildingType type : BuildingType.values()) {
            builds.add(new BuildView(TownManager.buildPrice(town, type, player), town.count(type),
                    town.tier().ordinal() >= type.tier().ordinal(), ints(concat(type.maxCosts(), type.minCosts()))));
        }
        int[] stock = level == null ? new int[Material.values().length] : TownStorage.counts(level, town);
        // was im Lager liegt und die Baumeister tragen, verteilt sich Baustelle für Baustelle (die erste zuerst)
        Supply supply = level == null ? null : new Supply(level, town, stock);
        List<ProjectView> projects = new ArrayList<>();
        for (Town.Project p : town.projects()) {
            io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info = p.info();
            SiteSections site = p.sectioned() ? p.site() : null;
            long now = level == null ? 0L : level.getGameTime();
            java.util.Optional<SiteView> siteView = site == null ? java.util.Optional.empty()
                    : java.util.Optional.of(new SiteView(site.width(), site.map(now), site.builders(now)));
            // Name: der eigene Plan, beim Burgplan der Baustein (als Übersetzungsschlüssel)
            String name = info != null ? info.name() : p.type.castle() ? p.type.designKey(p.design) : "";
            projects.add(new ProjectView(p.type.ordinal(), name, Math.round(p.fraction() * 1000),
                    p.waiting == null ? -1 : p.waiting.ordinal(),
                    p.waitingItem == null ? net.minecraft.world.item.ItemStack.EMPTY : new net.minecraft.world.item.ItemStack(p.waitingItem), p.fast,
                    siteView, supply == null ? Lack.NONE : lack(level, p, supply)));
        }
        boolean storage = level != null && TownStorage.exists(level, town);
        int food = level == null ? 0 : TownFood.pantry(level, town);
        boolean lord = town.owner().equals(player.getUUID());
        List<String> council = town.coRulers().stream().map(Town.CoRuler::name).toList();
        // seit 3.0.3: die Reiche der anderen Spieler – für Herrn und Mitregenten (verhandeln darf nur der Herr)
        List<LordView> lords = town.mayManage(player.getUUID()) && town.hasBanner()
                ? io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.rows(player, town) : List.of();
        return new TownView(town.name(), town.ownerName(), town.mayManage(player.getUUID()), town.tier().ordinal(), town.capacity(),
                town.radius(), Reputation.points(player), town.crowned(), town.queen(), residents, hires, builds, projects,
                Coronation.requirements(player, town), storage, ints(stock), food, lord, council, lord ? candidates(player, town) : List.of(),
                lords, town.mayManage(player.getUUID()) && town.hasBanner() ? java.util.Optional.of(ReignView.of(player, town)) : java.util.Optional.empty());
    }

    /** Wen der Herr ernennen könnte: Spieler bei ihm am Banner, die noch nicht im Rat sitzen. */
    static List<String> candidates(ServerPlayer lord, Town town) {
        if (!town.hasBanner() || town.coRulers().size() >= Town.MAX_CO_RULERS) {
            return List.of();
        }
        net.minecraft.world.phys.Vec3 banner = net.minecraft.world.phys.Vec3.atCenterOf(town.banner());
        List<String> names = new ArrayList<>();
        for (ServerPlayer other : lord.level().getServer().getPlayerList().getPlayers()) {
            if (other != lord && other.level() == lord.level() && !other.isSpectator() && !town.mayManage(other.getUUID())
                    && other.distanceToSqr(banner) <= TownActions.RANGE * TownActions.RANGE && names.size() < 8) {
                names.add(other.getName().getString());
            }
        }
        return names;
    }

    private static int[] concat(int[] a, int[] b) {
        int[] out = java.util.Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    private static List<Integer> ints(int[] values) {
        List<Integer> list = new ArrayList<>(values.length);
        for (int v : values) {
            list.add(v);
        }
        return list;
    }
}
