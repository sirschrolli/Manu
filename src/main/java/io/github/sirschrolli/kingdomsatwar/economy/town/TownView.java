package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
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
        boolean storage, List<Integer> stock, int food, boolean lord, List<String> council, List<String> candidates, List<LordView> lords) {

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

    /** Ein Bürger: Name, Beruf, Zustand (0 = unterwegs, 1 = bei der Arbeit, 2 = schläft, 3 = fern, 4 = hungrig), mit Bett und Werkstatt. */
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
            java.util.Optional<SiteView> site) {
        static final StreamCodec<RegistryFriendlyByteBuf, ProjectView> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ProjectView::type,
                ByteBufCodecs.STRING_UTF8, ProjectView::name,
                ByteBufCodecs.VAR_INT, ProjectView::permille,
                ByteBufCodecs.VAR_INT, ProjectView::waiting,
                net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC, ProjectView::waitingItem,
                ByteBufCodecs.BOOL, ProjectView::fast,
                ByteBufCodecs.optional(SiteView.STREAM_CODEC), ProjectView::site,
                ProjectView::new);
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
                buf.readBoolean(), NAMES.decode(buf), NAMES.decode(buf), LORDS.decode(buf));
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
                state = citizen.isSleeping() ? 2 : citizen.isHungry() ? 4 : citizen.isWorking() ? 1 : 0;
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
        List<ProjectView> projects = new ArrayList<>();
        for (Town.Project p : town.projects()) {
            io.github.sirschrolli.kingdomsatwar.architect.PlanInfo info = p.info();
            SiteSections site = p.sectioned() ? p.site() : null;
            long now = level == null ? 0L : level.getGameTime();
            java.util.Optional<SiteView> siteView = site == null ? java.util.Optional.empty()
                    : java.util.Optional.of(new SiteView(site.width(), site.map(now), site.builders(now)));
            projects.add(new ProjectView(p.type.ordinal(), info == null ? "" : info.name(), Math.round(p.fraction() * 1000),
                    p.waiting == null ? -1 : p.waiting.ordinal(),
                    p.waitingItem == null ? net.minecraft.world.item.ItemStack.EMPTY : new net.minecraft.world.item.ItemStack(p.waitingItem), p.fast,
                    siteView));
        }
        boolean storage = level != null && TownStorage.exists(level, town);
        int[] stock = level == null ? new int[Material.values().length] : TownStorage.counts(level, town);
        int food = level == null ? 0 : TownFood.pantry(level, town);
        boolean lord = town.owner().equals(player.getUUID());
        List<String> council = town.coRulers().stream().map(Town.CoRuler::name).toList();
        // seit 3.0.3: die Reiche der anderen Spieler – für Herrn und Mitregenten (verhandeln darf nur der Herr)
        List<LordView> lords = town.mayManage(player.getUUID()) && town.hasBanner()
                ? io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.rows(player, town) : List.of();
        return new TownView(town.name(), town.ownerName(), town.mayManage(player.getUUID()), town.tier().ordinal(), town.capacity(),
                town.radius(), Reputation.points(player), town.crowned(), town.queen(), residents, hires, builds, projects,
                Coronation.requirements(player, town), storage, ints(stock), food, lord, council, lord ? candidates(player, town) : List.of(),
                lords);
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
