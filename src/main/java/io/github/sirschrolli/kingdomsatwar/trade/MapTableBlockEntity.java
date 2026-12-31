package io.github.sirschrolli.kingdomsatwar.trade;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.network.MapTablePayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import io.github.sirschrolli.kingdomsatwar.trade.MarketPrices.Category;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Kartentisch (seit 2.3.1): neun Plätze für die Ladung der Karawane, die Kasse (Gold, Silber, Bronze), die Landkarte der
 * Gegend und die Dörfer darauf. Der Besitzer wählt ein Dorf, lädt Waren auf und schickt die Karawane los
 * ({@link #dispatch}): Proviant (und Geleitschutz) zahlt er gleich, die Waren gehen mit, und beim Aufbruch steht fest, was sie
 * bringen und ob Banditen sie unterwegs erwischen ({@link Caravan}). Ist die Fahrt um und jemand in der Nähe, kommt die
 * Karawane sichtbar heim und legt den Erlös in die Kasse; sonst liegt er einfach da, wenn man wiederkommt. Solange sie
 * unterwegs ist, lässt sich der Tisch nicht abbauen (sie fände ihn sonst nicht wieder).
 */
public class MapTableBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
    public static final int CARGO = 9;
    public static final int GOLD = 9;
    public static final int SILVER = 10;
    public static final int BRONZE = 11;
    public static final int SLOTS = 12;

    /** Wo die Karawane ist (für das Fenster). */
    public static final int IDLE = 0;
    public static final int OUTBOUND = 1;
    public static final int MARKET = 2;
    public static final int HOMEBOUND = 3;
    public static final int ARRIVING = 4;

    /**
     * Die Werte im Fenster: wo die Karawane ist, wie weit die Fahrt ist (Tausendstel), Sekunden bis zur Heimkehr, das gewählte
     * Dorf und das Ziel der Fahrt (Platz in der Liste + 1), Geleitschutz, was die letzte Fahrt brachte (−1: noch keine) und ob
     * sie überfallen wurde, und was die Waren der laufenden Fahrt im Dorf bringen.
     */
    public static final int DATA = 9;

    /** So nah (Blöcke) muss jemand sein, damit die Karawane sichtbar heimkommt. */
    static final int WATCH = 48;
    /** So weit vom Tisch erscheint die heimkehrende Karawane. */
    static final int APPEAR = 34;
    /** So lange (Ticks) darf sie für das letzte Stück brauchen; dann liegt der Erlös trotzdem da. */
    static final int ARRIVE_TICKS = 1200;
    /** So weit (Blöcke) sieht man die aufbrechende Karawane fortziehen. */
    static final int DEPART = 40;
    /** So weit reicht die Karte (Blöcke vom Tisch in jede Richtung; ein Dorf am Rand wird noch ganz gezeichnet). */
    public static final int REACH = TerrainMap.SIZE * TerrainMap.STEP / 2 - 12;

    private static final int[] CARGO_SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8};
    private static final int[] COIN_SLOTS = {GOLD, SILVER, BRONZE};

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private @Nullable UUID owner;
    private String ownerName = "";
    /** Bronze, das nicht mehr in die Kasse passte. */
    private int pending;
    private Caravan.@Nullable Trip trip;
    private @Nullable BlockPos selected;
    private boolean escort;
    private int lastPayout = -1;
    private boolean lastRobbed;
    private String lastVillage = "";
    private int trips;
    private int totalEarned;
    // nicht gespeichert
    /** Bis wann die heimkehrende Karawane am Tisch sein muss (0: keine unterwegs). */
    private long arriveBy;
    private @Nullable List<VillageLocator.Found> villages;
    private VillageLocator.@Nullable Search search;
    private @Nullable CompletableFuture<byte[]> drawing;
    private byte @Nullable [] map;
    private final Set<UUID> waiting = new HashSet<>();
    private int clock;
    /** Auf dem Spiel: Ist die Karawane unterwegs? (Dann lässt sich der Tisch nicht abbauen.) */
    private boolean away;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            MapTableBlockEntity table = MapTableBlockEntity.this;
            long now = table.level != null ? table.level.getGameTime() : 0L;
            Caravan.Trip trip = table.trip;
            return switch (index) {
                case 0 -> table.phase(now);
                case 1 -> trip == null ? 0 : Math.round(trip.progress(now) * 1000.0f);
                case 2 -> trip == null ? 0 : (int) Math.min(Short.MAX_VALUE, Math.max(0L, (trip.back() - now + 19) / 20));
                case 3 -> table.index(table.selected) + 1;
                case 4 -> trip == null ? 0 : table.index(trip.target()) + 1;
                case 5 -> table.escort ? 1 : 0;
                case 6 -> Math.min(Short.MAX_VALUE, table.lastPayout);
                case 7 -> table.lastRobbed ? 1 : 0;
                case 8 -> trip == null ? 0 : Math.min(Short.MAX_VALUE, trip.revenue());
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return DATA;
        }
    };

    public MapTableBlockEntity(BlockPos pos, BlockState state) {
        super(Trade.MAP_TABLE_ENTITY.get(), pos, state);
    }

    // =====================================================================================
    // Besitzer
    // =====================================================================================

    public void setOwner(Player player) {
        this.owner = player.getUUID();
        this.ownerName = player.getName().getString();
        this.setChanged();
    }

    void claimIfUnowned(ServerPlayer player) {
        if (this.owner == null) {
            this.setOwner(player);
        }
    }

    public boolean mayOpen(Player player) {
        return this.owner == null || this.owner.equals(player.getUUID()) || player.isCreative();
    }

    public String ownerName() {
        return this.ownerName;
    }

    // =====================================================================================
    // Karte und Dörfer
    // =====================================================================================

    /** Die Dörfer auf der Karte, das nächste zuerst – {@code null}, solange noch gesucht wird. */
    public @Nullable List<VillageLocator.Found> villages() {
        return this.villages;
    }

    /** Die Dörfer auf der Karte – wenn nötig gleich gesucht (für Tests und Vorführungen; im Spiel sucht der Tisch in Häppchen). */
    public List<VillageLocator.Found> villagesNow(ServerLevel level) {
        if (this.villages == null) {
            VillageLocator.Search search = this.search != null ? this.search : new VillageLocator.Search(level, this.worldPosition, Caravan.MAX_DISTANCE);
            while (!search.step(64)) {
                // weiter
            }
            this.search = null;
            this.found(search.found());
        }
        return this.villages;
    }

    /** Die Suche ist fertig: was auf der Karte liegt, das nächste zuerst. */
    private void found(List<VillageLocator.Found> all) {
        List<VillageLocator.Found> found = new ArrayList<>();
        for (VillageLocator.Found village : all) {
            if (Math.abs(village.center().getX() - this.worldPosition.getX()) <= REACH
                    && Math.abs(village.center().getZ() - this.worldPosition.getZ()) <= REACH) {
                found.add(village);
            }
        }
        found.sort(Comparator.comparingDouble(village -> this.distance(village.center())));
        this.villages = List.copyOf(found);
    }

    /** Für Tests und Vorführungen: Diese Dörfer liegen auf der Karte. */
    public void setVillages(List<VillageLocator.Found> villages) {
        List<VillageLocator.Found> sorted = new ArrayList<>(villages);
        sorted.sort(Comparator.comparingDouble(village -> this.distance(village.center())));
        this.villages = List.copyOf(sorted);
    }

    /** Wie weit ein Ort vom Tisch ist (Blöcke, waagrecht). */
    public double distance(BlockPos pos) {
        double dx = pos.getX() + 0.5 - (this.worldPosition.getX() + 0.5);
        double dz = pos.getZ() + 0.5 - (this.worldPosition.getZ() + 0.5);
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Taugt dieses Dorf als Ziel (weit genug, nicht zu weit)? */
    public boolean reachable(BlockPos center) {
        double distance = this.distance(center);
        return distance >= Caravan.MIN_DISTANCE && distance <= Caravan.MAX_DISTANCE;
    }

    private int index(@Nullable BlockPos center) {
        if (center == null || this.villages == null) {
            return -1;
        }
        for (int i = 0; i < this.villages.size(); i++) {
            if (this.villages.get(i).center().equals(center)) {
                return i;
            }
        }
        return -1;
    }

    /** Das gewählte Dorf (oder {@code null}). */
    public VillageLocator.@Nullable Found selectedVillage() {
        int index = this.index(this.selected);
        return index < 0 ? null : this.villages.get(index);
    }

    /**
     * Für die Karte im Fenster: Die Landkarte wird (einmal) gezeichnet und die Dörfer (einmal) gesucht – beides nebenher; ist es
     * fertig, bekommt der Spieler die Karte.
     */
    public void opened(ServerPlayer player) {
        ServerLevel level = player.level();
        if (this.villages == null && this.search == null) {
            this.search = new VillageLocator.Search(level, this.worldPosition, Caravan.MAX_DISTANCE);
        }
        if (this.map == null && this.drawing == null) {
            this.drawing = TerrainMap.render(level, this.worldPosition.getX(), this.worldPosition.getZ());
        }
        if (this.map != null && this.villages != null) {
            ModNetwork.send(player, this.payload(level));
        } else {
            this.waiting.add(player.getUUID());
        }
    }

    /** Die Karte gleich zeichnen (für Tests). */
    public void drawNow(ServerLevel level) {
        this.map = TerrainMap.renderNow(level, this.worldPosition.getX(), this.worldPosition.getZ());
    }

    public byte @Nullable [] map() {
        return this.map;
    }

    /** Was das Fenster bekommt: die Karte und die Dörfer (wo sie liegen, wie sie heißen, was sie gerade suchen). */
    public MapTablePayload payload(ServerLevel level) {
        long day = Math.floorDiv(level.getOverworldClockTime(), 24000L);
        List<MapTablePayload.Village> list = new ArrayList<>();
        for (VillageLocator.Found village : this.villages != null ? this.villages : List.<VillageLocator.Found>of()) {
            int demand = 0;
            for (Category category : Caravan.demand(village.center(), day)) {
                demand |= 1 << category.ordinal();
            }
            list.add(new MapTablePayload.Village(village.center().getX() - this.worldPosition.getX(),
                    village.center().getZ() - this.worldPosition.getZ(), village.name(), village.style().ordinal(), demand));
        }
        // die Lager gesuchter Banden auf der Karte (seit 2.3.2), solange das Kopfgeld nicht ausgezahlt ist
        List<MapTablePayload.Camp> camps = new ArrayList<>();
        for (io.github.sirschrolli.kingdomsatwar.bounty.Gang gang : io.github.sirschrolli.kingdomsatwar.bounty.Gangs.of(level.getServer())
                .near(this.worldPosition, REACH + 200)) {
            int dx = gang.camp().getX() - this.worldPosition.getX();
            int dz = gang.camp().getZ() - this.worldPosition.getZ();
            if (gang.state() < io.github.sirschrolli.kingdomsatwar.bounty.Gang.CLOSED && Math.abs(dx) <= REACH && Math.abs(dz) <= REACH) {
                camps.add(new MapTablePayload.Camp(dx, dz, gang.first(), gang.epithet(), gang.reward(), gang.loot(), gang.state()));
            }
        }
        return new MapTablePayload(this.worldPosition, this.map != null ? this.map : new byte[0], list, camps);
    }

    // =====================================================================================
    // Die Fahrt
    // =====================================================================================

    /** Wo die Karawane gerade ist ({@link #IDLE} …). */
    public int phase(long now) {
        if (this.trip == null) {
            return IDLE;
        }
        if (this.arriveBy > 0 || now >= this.trip.back()) {
            return ARRIVING;
        }
        return switch (this.trip.leg(now)) {
            case 0 -> OUTBOUND;
            case 1 -> MARKET;
            default -> HOMEBOUND;
        };
    }

    public Caravan.@Nullable Trip trip() {
        return this.trip;
    }

    public boolean away() {
        return this.away;
    }

    public boolean escort() {
        return this.escort;
    }

    public int lastPayout() {
        return this.lastPayout;
    }

    public boolean lastRobbed() {
        return this.lastRobbed;
    }

    public int trips() {
        return this.trips;
    }

    public int totalEarned() {
        return this.totalEarned;
    }

    /** Ein Dorf auf der Karte wählen ({@code index}: Platz in der Liste). */
    public boolean select(int index) {
        if (this.villages == null || index < 0 || index >= this.villages.size()) {
            return false;
        }
        BlockPos center = this.villages.get(index).center();
        if (!this.reachable(center)) {
            return false;
        }
        this.selected = center;
        this.setChanged();
        return true;
    }

    public void toggleEscort() {
        this.escort = !this.escort;
        this.setChanged();
    }

    public void setEscort(boolean escort) {
        this.escort = escort;
        this.setChanged();
    }

    /** Was die Fahrt zum gewählten Dorf kostet (Bronze: Proviant und, wenn gewählt, Geleitschutz). */
    public int cost() {
        VillageLocator.Found target = this.selectedVillage();
        if (target == null) {
            return 0;
        }
        double distance = this.distance(target.center());
        return Caravan.fee(distance) + (this.escort ? Caravan.escortFee(distance) : 0);
    }

    /**
     * Die Karawane bricht auf: zum gewählten Dorf, mit allem, was der Markt aus der Ladung nimmt. Proviant und Geleitschutz zahlt
     * der Spieler gleich (aus dem Inventar). {@code false} (mit einer Meldung), wenn es nicht geht.
     */
    public boolean dispatch(ServerPlayer player) {
        if (!(this.level instanceof ServerLevel level)) {
            return false;
        }
        if (this.trip != null) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.map_table.away").withStyle(ChatFormatting.GOLD));
            return false;
        }
        if (io.github.sirschrolli.kingdomsatwar.war.WarPlans.surrounded(level, this.worldPosition)) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.map_table.besieged").withStyle(ChatFormatting.RED));
            return false;
        }
        VillageLocator.Found target = this.selectedVillage();
        if (target == null || !this.reachable(target.center())) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.map_table.no_target").withStyle(ChatFormatting.GOLD));
            return false;
        }
        List<ItemStack> cargo = new ArrayList<>();
        for (int i = 0; i < CARGO; i++) {
            if (MarketPrices.sellable(this.items.get(i))) {
                cargo.add(this.items.get(i).copy());
            }
        }
        if (cargo.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.map_table.no_cargo").withStyle(ChatFormatting.GOLD));
            return false;
        }
        double distance = this.distance(target.center());
        int cost = this.cost();
        if (!Coins.pay(player, cost)) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.map_table.no_money", Coins.format(cost))
                    .withStyle(ChatFormatting.GOLD));
            return false;
        }
        for (int i = 0; i < CARGO; i++) {
            if (MarketPrices.sellable(this.items.get(i))) {
                this.items.set(i, ItemStack.EMPTY);
            }
        }
        long day = Math.floorDiv(level.getOverworldClockTime(), 24000L);
        List<Category> demanded = Caravan.demand(target.center(), day);
        int revenue = (int) Math.floor(Caravan.revenue(cargo, distance, demanded, Hardness.active(level.getServer())));
        boolean robbed = level.getRandom().nextDouble() < Caravan.risk(distance, this.escort);
        long now = level.getGameTime();
        this.trip = new Caravan.Trip(target.center(), target.name(), cargo, now, now + Caravan.duration(distance), this.escort, revenue, robbed,
                demanded.stream().map(Enum::ordinal).toList());
        this.arriveBy = 0;
        this.setChanged();
        // man sieht sie aufbrechen: der Führer und zwei Packlamas ziehen in Richtung des Dorfs davon
        Vec3 dir = this.direction(target.center());
        Vec3 table = Vec3.atBottomCenterOf(this.worldPosition);
        Vec3 from = table.add(dir.scale(3.2));
        from = new Vec3(from.x, CaravanLeader.ground(level, from.x, from.z, table.y), from.z);
        Vec3 goal = table.add(dir.scale(DEPART));
        goal = new Vec3(goal.x, CaravanLeader.ground(level, goal.x, goal.z, table.y), goal.z);
        CaravanLeader.spawn(level, from, goal, null);
        level.playSound(null, this.worldPosition, SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.BLOCKS, 0.8f, 1.0f);
        int minutes = Math.max(1, Math.round((this.trip.back() - now) / 1200.0f));
        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.map_table.departed", target.name(), minutes)
                .withStyle(ChatFormatting.GOLD));
        Achievements.grant(player, "kingdoms/caravan");
        return true;
    }

    /** Die Richtung vom Tisch zu einem Ort (waagrecht, Länge 1). */
    private Vec3 direction(BlockPos to) {
        Vec3 dir = new Vec3(to.getX() - this.worldPosition.getX(), 0.0, to.getZ() - this.worldPosition.getZ());
        return dir.lengthSqr() < 1.0e-4 ? new Vec3(0.0, 0.0, 1.0) : dir.normalize();
    }

    public void serverTick(ServerLevel level) {
        // die Dörfer suchen (ein paar Rasterfelder je Tick) und die Karte zeichnen lassen; ist beides fertig, an alle, die warten
        if (this.search != null && this.search.step(2)) {
            this.found(this.search.found());
            this.search = null;
        }
        if (this.drawing != null && this.drawing.isDone()) {
            try {
                this.map = this.drawing.join();
            } catch (RuntimeException e) {
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.warn("[Kartentisch] Karte bei {} nicht gezeichnet", this.worldPosition, e);
                this.map = new byte[TerrainMap.SIZE * TerrainMap.SIZE];
            }
            this.drawing = null;
        }
        if (!this.waiting.isEmpty() && this.map != null && this.villages != null) {
            for (UUID id : this.waiting) {
                ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
                if (player != null && player.containerMenu instanceof MapTableMenu menu && menu.table() == this) {
                    ModNetwork.send(player, this.payload(level));
                }
            }
            this.waiting.clear();
        }
        if (++this.clock % 20 != 0 || this.trip == null) {
            return;
        }
        long now = level.getGameTime();
        if (now < this.trip.back()) {
            return;
        }
        if (this.arriveBy > 0) {
            if (now >= this.arriveBy) {
                this.arrive(level);
            }
            return;
        }
        if (io.github.sirschrolli.kingdomsatwar.war.WarPlans.surrounded(level, this.worldPosition)) {
            return;                                                                          // (seit 2.0: Ein Heer sperrt die Wege, sie wartet, bis es abzieht)
        }
        // zurück: Ist jemand in der Nähe, kommt sie sichtbar heim – sonst liegt der Erlös einfach in der Kasse
        Vec3 center = Vec3.atCenterOf(this.worldPosition);
        if (level.getNearestPlayer(center.x, center.y, center.z, WATCH, entity -> !entity.isSpectator()) != null && this.homecoming(level)) {
            this.arriveBy = now + ARRIVE_TICKS;
        } else {
            this.arrive(level);
        }
    }

    /** Lässt die Karawane heimkommen: ein Stück vor dem Tisch, aus der Richtung des Dorfs. {@code false}: kein Platz dafür. */
    public boolean homecoming(ServerLevel level) {
        return this.homecoming(level, APPEAR);
    }

    /**
     * Wie {@link #homecoming(ServerLevel)}, die Karawane erscheint {@code distance} Blöcke vor dem Tisch (oder etwas seitlich davon,
     * zuletzt näher) – nur dort, wo die Welt gerade läuft, auf festem Boden und nicht im Wasser.
     */
    public boolean homecoming(ServerLevel level, double distance) {
        Caravan.Trip trip = this.trip;
        if (trip == null) {
            return false;
        }
        Vec3 dir = this.direction(trip.target());
        Vec3 table = Vec3.atBottomCenterOf(this.worldPosition);
        Vec3 goal = table.add(dir.scale(2.0));
        goal = new Vec3(goal.x, CaravanLeader.ground(level, goal.x, goal.z, table.y), goal.z);
        double[][] tries = {{0, distance}, {25, distance}, {-25, distance}, {50, distance}, {-50, distance}, {0, distance * 0.6}};
        for (double[] t : tries) {
            double angle = Math.toRadians(t[0]);
            double dx = dir.x * Math.cos(angle) - dir.z * Math.sin(angle);
            double dz = dir.x * Math.sin(angle) + dir.z * Math.cos(angle);
            double x = table.x + dx * t[1];
            double z = table.z + dz * t[1];
            BlockPos column = BlockPos.containing(x, table.y, z);
            if (!level.isPositionEntityTicking(column)) {
                continue;
            }
            double y = CaravanLeader.ground(level, x, z, table.y);
            BlockPos at = BlockPos.containing(x, y, z);
            if (Math.abs(y - table.y) > 12 || !level.getFluidState(at).isEmpty() || !level.getFluidState(at.below()).isEmpty()) {
                continue;
            }
            return CaravanLeader.spawn(level, new Vec3(x, y, z), goal, this.worldPosition) != null;
        }
        return false;
    }

    /** Die Karawane ist zurück: der Erlös in die Kasse, eine Nachricht an den Besitzer. */
    public void arrive(ServerLevel level) {
        Caravan.Trip trip = this.trip;
        if (trip == null) {
            return;
        }
        this.trip = null;
        this.arriveBy = 0;
        int payout = trip.payout();
        this.deposit(payout);
        this.lastPayout = payout;
        this.lastRobbed = trip.robbed();
        this.lastVillage = trip.name();
        this.trips++;
        this.totalEarned += payout;
        this.setChanged();
        Vec3 top = Vec3.atCenterOf(this.worldPosition).add(0.0, 0.6, 0.0);
        level.playSound(null, this.worldPosition, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.6f, 1.6f);
        level.playSound(null, this.worldPosition, SoundEvents.LLAMA_AMBIENT, SoundSource.NEUTRAL, 0.6f, 1.1f);
        level.sendParticles(trip.robbed() ? ParticleTypes.SMOKE : ParticleTypes.HAPPY_VILLAGER, top.x, top.y, top.z, 6, 0.3, 0.1, 0.3, 0.0);
        ServerPlayer owner = this.owner == null ? null : level.getServer().getPlayerList().getPlayer(this.owner);
        // überfallen: Die Bande wird gesucht – ihr Steckbrief liegt am Tisch (in der Ladung, sonst obendrauf)
        net.minecraft.network.chat.Component wanted = null;
        if (trip.robbed()) {
            ItemStack poster = io.github.sirschrolli.kingdomsatwar.bounty.Bounties.robbed(level, this.worldPosition, trip);
            io.github.sirschrolli.kingdomsatwar.bounty.Wanted info = poster.get(io.github.sirschrolli.kingdomsatwar.registry.Bounty.WANTED.get());
            if (info != null) {
                wanted = Component.translatable("message.kingdomsatwar.map_table.wanted", info.name(),
                        io.github.sirschrolli.kingdomsatwar.bounty.Bounties.direction(this.worldPosition, info.camp()));
            }
            boolean placed = false;
            for (int i = 0; i < CARGO && !placed; i++) {
                if (this.items.get(i).isEmpty()) {
                    this.items.set(i, poster);
                    placed = true;
                }
            }
            if (!placed) {
                Containers.dropItemStack(level, this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 1.1, this.worldPosition.getZ() + 0.5, poster);
            }
            this.setChanged();
        }
        if (owner != null) {
            if (trip.robbed()) {
                owner.sendSystemMessage(Component.translatable("message.kingdomsatwar.map_table.robbed", trip.name(), Coins.format(payout))
                        .withStyle(ChatFormatting.RED));
                if (wanted != null) {
                    owner.sendSystemMessage(wanted.copy().withStyle(ChatFormatting.GOLD));
                }
            } else {
                owner.sendSystemMessage(Component.translatable("message.kingdomsatwar.map_table.returned", trip.name(), Coins.format(payout))
                        .withStyle(ChatFormatting.GREEN));
            }
            if (payout >= Coin.GOLD.value()) {
                Achievements.grant(owner, "kingdoms/caravan_gold");
            }
        }
    }

    /** Für Tests: Die Fahrt ist (fast) um. */
    public void hurry(ServerLevel level) {
        if (this.trip != null) {
            Caravan.Trip t = this.trip;
            long now = level.getGameTime();
            this.trip = new Caravan.Trip(t.target(), t.name(), t.cargo(), now - (t.back() - t.start()), now, t.escort(), t.revenue(), t.robbed(),
                    t.demanded());
        }
    }

    /** Für Tests: eine Fahrt, die so ausgeht. */
    public void setTrip(Caravan.@Nullable Trip trip) {
        this.trip = trip;
        this.arriveBy = 0;
        this.setChanged();
    }

    /** Legt Bronze in die Kasse und wechselt dabei in möglichst große Münzen (was nicht mehr passt, wartet). */
    public void deposit(int bronze) {
        int total = this.pending + bronze;
        for (int slot : COIN_SLOTS) {
            total += Coins.value(this.items.get(slot));
        }
        int gold = Math.min(64, total / Coin.GOLD.value());
        total -= gold * Coin.GOLD.value();
        int silver = Math.min(64, total / Coin.SILVER.value());
        total -= silver * Coin.SILVER.value();
        int copper = Math.min(64, total);
        total -= copper;
        this.pending = total;
        this.items.set(GOLD, gold > 0 ? new ItemStack(Coin.GOLD.item(), gold) : ItemStack.EMPTY);
        this.items.set(SILVER, silver > 0 ? new ItemStack(Coin.SILVER.item(), silver) : ItemStack.EMPTY);
        this.items.set(BRONZE, copper > 0 ? new ItemStack(Coin.BRONZE.item(), copper) : ItemStack.EMPTY);
    }

    /** Was in der Kasse liegt (Bronze). */
    public int till() {
        int total = this.pending;
        for (int slot : COIN_SLOTS) {
            total += Coins.value(this.items.get(slot));
        }
        return total;
    }

    // =====================================================================================
    // Fenster und Inhalt
    // =====================================================================================

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.kingdomsatwar.map_table");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MapTableMenu(id, inventory, this, this.data, this);
    }

    @Override
    public int getContainerSize() {
        return SLOTS;
    }

    @Override
    public boolean isEmpty() {
        return this.items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack removed = ContainerHelper.removeItem(this.items, slot, count);
        if (!removed.isEmpty()) {
            this.setChanged();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.items.set(slot, stack);
        stack.limitSize(this.getMaxStackSize(stack));
        this.setChanged();
    }

    /** Als Ladung nur, was der Markt nimmt; in die Kasse legt man nichts hinein. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot < CARGO && MarketPrices.sellable(stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? COIN_SLOTS : CARGO_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return this.canPlaceItem(slot, stack);
    }

    /** Ein Trichter darunter holt die Münzen aus der Kasse – die Ladung bleibt liegen. */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && slot >= CARGO;
    }

    @Override
    public boolean stillValid(Player player) {
        return net.minecraft.world.Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.items.clear();
        this.pending = 0;
    }

    /** Ob die Karawane unterwegs ist, wissen auch die Spieler in der Nähe (dann lässt sich der Tisch nicht abbauen). */
    @Override
    public void setChanged() {
        super.setChanged();
        boolean away = this.trip != null;
        if (this.level != null && !this.level.isClientSide() && away != this.away) {
            this.away = away;
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null) {
            Containers.dropContents(this.level, pos, this.items);
            for (ItemStack coins : Coins.stacks(this.pending)) {
                Containers.dropItemStack(this.level, pos.getX(), pos.getY(), pos.getZ(), coins);
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.clear();
        ContainerHelper.loadAllItems(input, this.items);
        this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        this.ownerName = input.getStringOr("owner_name", "");
        this.pending = input.getIntOr("pending", 0);
        this.trip = input.read("trip", Caravan.Trip.CODEC).orElse(null);
        this.selected = input.read("selected", BlockPos.CODEC).orElse(null);
        this.escort = input.getBooleanOr("escort", false);
        this.lastPayout = input.getIntOr("last_payout", -1);
        this.lastRobbed = input.getBooleanOr("last_robbed", false);
        this.lastVillage = input.getStringOr("last_village", "");
        this.trips = input.getIntOr("trips", 0);
        this.totalEarned = input.getIntOr("total_earned", 0);
        this.away = this.trip != null || input.getBooleanOr("away", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items, true);
        if (this.owner != null) {
            output.store("owner", UUIDUtil.CODEC, this.owner);
        }
        output.putString("owner_name", this.ownerName);
        output.putInt("pending", this.pending);
        if (this.trip != null) {
            output.store("trip", Caravan.Trip.CODEC, this.trip);
        }
        if (this.selected != null) {
            output.store("selected", BlockPos.CODEC, this.selected);
        }
        output.putBoolean("escort", this.escort);
        output.putInt("last_payout", this.lastPayout);
        output.putBoolean("last_robbed", this.lastRobbed);
        output.putString("last_village", this.lastVillage);
        output.putInt("trips", this.trips);
        output.putInt("total_earned", this.totalEarned);
    }

    @Override
    public @Nullable ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** An die Spieler: nur, ob die Karawane unterwegs ist. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("away", this.trip != null);
        return tag;
    }

    public String lastVillage() {
        return this.lastVillage;
    }

    /** Für die Anzeige: Wie lange (Minuten, aufgerundet) eine Fahrt zu diesem Ort dauert. */
    public static int minutes(double distance) {
        return Mth.ceil(Caravan.duration(distance) / 1200.0);
    }
}
