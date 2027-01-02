package io.github.sirschrolli.kingdomsatwar.trade;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Inhalt des Marktstands (seit 2.3): neun Plätze für die Auslage und die Kasse (Gold, Silber, Bronze). Am Tag (wie die
 * Arbeitszeit der Dorfbewohner) schaut sich der Stand nach Kundschaft um – Dorfbewohner und Bürger in {@value #RADIUS} Blöcken.
 * Sind welche da und liegt etwas in der Auslage, geht dann und wann einer hinüber (siehe {@link MarketVisitGoal}), sieht sich
 * die Waren an und kauft einen Posten zum Marktpreis ({@link MarketPrices}); die Münzen landen in der Kasse. Ein Kunde kommt
 * im Schnitt alle {@value #INTERVAL} Ticks (gut eine Minute), mit mehr Leuten ringsum etwas öfter – höchstens fast doppelt so
 * oft. Nachts ist der Markt geschlossen.
 */
public class MarketStallBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
    public static final int GOODS = 9;
    public static final int GOLD = 9;
    public static final int SILVER = 10;
    public static final int BRONZE = 11;
    public static final int SLOTS = 12;
    /** So weit sieht sich der Stand nach Kundschaft um (Blöcke, waagrecht). */
    public static final int RADIUS = 24;
    /** So lange (Ticks) dauert es im Schnitt bis zum nächsten Kunden (mit einem einzigen Kunden in der Nähe). */
    public static final int INTERVAL = 1500;
    /** Der erste Kunde kommt bald (Ticks), damit man sieht, dass der Stand läuft. */
    static final int FIRST = 400;
    /** So lange (Ticks) hat ein Kunde Zeit für den Weg; schafft er es nicht, kommt bald ein anderer. */
    static final int VISIT_TICKS = 600;
    static final int RETRY = 200;
    /** Öffnungszeiten (Tageszeit der Oberwelt): wie die Arbeit der Dorfbewohner, bis zum Abend. */
    static final long OPEN_FROM = 1000;
    static final long OPEN_UNTIL = 11500;

    /** Was der Stand gerade tut (für das Fenster). */
    public static final int OPEN = 0;
    public static final int CLOSED = 1;
    public static final int NO_CUSTOMERS = 2;
    public static final int EMPTY = 3;
    /** Die Werte im Fenster: Zustand, Kunden in der Nähe, Verkäufe heute, Erlös heute (Bronze), Farbe, Sekunden bis zum nächsten Kunden. */
    public static final int DATA = 6;

    private static final int[] GOODS_SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8};
    private static final int[] COIN_SLOTS = {GOLD, SILVER, BRONZE};

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private @Nullable UUID owner;
    private String ownerName = "";
    /** Bruchteile einer Bronzemünze (Tausendstel), die noch nicht ausgezahlt sind. */
    private int change;
    /** Bronze, das nicht mehr in die Kasse passte (sie ist voll). */
    private int pending;
    private int nextSale = FIRST;
    private @Nullable UUID visitor;
    private long visitUntil;
    private long day = -1;
    private int salesToday;
    private int earnedToday;
    private int totalEarned;
    private int clock;
    // für das Fenster
    private int status = CLOSED;
    private int customers;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            MarketStallBlockEntity stall = MarketStallBlockEntity.this;
            return switch (index) {
                case 0 -> stall.status;
                case 1 -> stall.customers;
                case 2 -> stall.salesToday;
                case 3 -> stall.earnedToday;
                case 4 -> stall.getBlockState().hasProperty(MarketStallBlock.COLOR) ? stall.getBlockState().getValue(MarketStallBlock.COLOR).getId() : 14;
                case 5 -> stall.visitor != null ? 0 : Math.max(0, stall.nextSale / 20);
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

    public MarketStallBlockEntity(BlockPos pos, BlockState state) {
        super(Trade.MARKET_STALL_ENTITY.get(), pos, state);
    }

    // =====================================================================================
    // Besitzer
    // =====================================================================================

    public void setOwner(Player player) {
        this.owner = player.getUUID();
        this.ownerName = player.getName().getString();
        this.setChanged();
    }

    /** Wer einen Stand ohne Besitzer (etwa aus einem Befehl) zuerst öffnet, dem gehört er. */
    void claimIfUnowned(ServerPlayer player) {
        if (this.owner == null) {
            this.setOwner(player);
        }
    }

    public boolean mayOpen(Player player) {
        return this.owner == null || this.owner.equals(player.getUUID()) || player.isCreative();
    }

    public @Nullable UUID owner() {
        return this.owner;
    }

    public String ownerName() {
        return this.ownerName;
    }

    // =====================================================================================
    // Der Markttag
    // =====================================================================================

    /** Ist Markt? (Tag in der Oberwelt, wie die Arbeitszeit der Dorfbewohner.) */
    public static boolean open(ServerLevel level) {
        if (level.dimensionType().hasFixedTime()) {
            return false;
        }
        long time = Math.floorMod(level.getOverworldClockTime(), 24000L);
        return time >= OPEN_FROM && time < OPEN_UNTIL;
    }

    /** Wer in der Nähe einkaufen könnte: wache Dorfbewohner (keine Vampire) und Bürger. */
    public List<PathfinderMob> customers(ServerLevel level) {
        AABB box = new AABB(this.worldPosition).inflate(RADIUS, 8, RADIUS);
        return level.getEntitiesOfClass(PathfinderMob.class, box, mob -> mob.isAlive() && !mob.isSleeping()
                && (mob instanceof VillagerEntity villager && !villager.isVampire() || mob instanceof CitizenEntity));
    }

    public void serverTick(ServerLevel level) {
        if (++this.clock % 20 != 0) {
            return;
        }
        long today = Math.floorDiv(level.getOverworldClockTime(), 24000L);
        if (today != this.day) {
            this.day = today;
            this.salesToday = 0;
            this.earnedToday = 0;
        }
        boolean open = open(level);
        List<PathfinderMob> around = open ? this.customers(level) : List.of();
        this.customers = around.size();
        int slot = this.pick(level.getRandom());
        this.status = !open ? CLOSED : slot < 0 ? EMPTY : around.isEmpty() ? NO_CUSTOMERS : OPEN;
        // ein Kunde ist unterwegs: abwarten (kommt er nicht an, versucht es bald ein anderer)
        if (this.visitor != null) {
            if (level.getGameTime() > this.visitUntil || this.status != OPEN) {
                this.visitor = null;
                this.nextSale = RETRY;
            }
            return;
        }
        if (this.status != OPEN) {
            return;
        }
        // (steht nebenan der Jahrmarkt, kommen zweieinhalbmal so viele Kunden – seit 2.0)
        this.nextSale -= io.github.sirschrolli.kingdomsatwar.festival.fair.Markets.busy(level, this.worldPosition) ? 50 : 20;
        if (this.nextSale > 0) {
            return;
        }
        PathfinderMob customer = around.get(level.getRandom().nextInt(around.size()));
        Vec3 spot = this.frontSpot(level);
        if (spot == null) {
            // kein Platz vor der Theke: dann kauft er im Vorbeigehen, wenn er nah genug ist
            if (customer.distanceToSqr(Vec3.atCenterOf(this.worldPosition)) < 6.0 * 6.0) {
                this.sellTo(level, customer);
            } else {
                this.nextSale = RETRY;
            }
            return;
        }
        this.visitor = customer.getUUID();
        this.visitUntil = level.getGameTime() + VISIT_TICKS;
        MarketVisitGoal.invite(customer, this.worldPosition, spot, this.visitUntil);
    }

    /** Wie lange bis zum nächsten Kunden: mit mehr Leuten ringsum öfter (höchstens fast doppelt so oft), gewürfelt ±25 %. */
    static int interval(RandomSource random, int customers) {
        double crowd = 1.0 + 0.12 * Math.clamp(customers - 1, 0, 7);
        return (int) Math.round(INTERVAL / crowd * (0.75 + 0.5 * random.nextDouble()));
    }

    /** Ein Platz der Auslage mit verkäuflicher Ware (zufällig gewählt) oder -1. */
    private int pick(RandomSource random) {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < GOODS; i++) {
            if (MarketPrices.sellable(this.items.get(i))) {
                slots.add(i);
            }
        }
        return slots.isEmpty() ? -1 : slots.get(random.nextInt(slots.size()));
    }

    /** Wo ein Kunde steht: vor der Theke, sonst daneben (oder {@code null}: nirgends Platz). */
    @Nullable Vec3 frontSpot(ServerLevel level) {
        Direction facing = this.getBlockState().getValue(MarketStallBlock.FACING);
        List<BlockPos> spots = List.of(this.worldPosition.relative(facing), this.worldPosition.relative(facing).relative(facing.getClockWise()),
                this.worldPosition.relative(facing).relative(facing.getCounterClockWise()), this.worldPosition.relative(facing.getClockWise()),
                this.worldPosition.relative(facing.getCounterClockWise()));
        for (BlockPos spot : spots) {
            for (int dy = 0; dy >= -1; dy--) {
                BlockPos p = spot.above(dy);
                if (level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                        && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                        && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) && level.getFluidState(p).isEmpty()) {
                    return Vec3.atBottomCenterOf(p);
                }
            }
        }
        return null;
    }

    /**
     * Der Kunde ist da und kauft einen Posten (oder, was von der Ware noch da ist): Die Ware verschwindet aus der Auslage, die
     * Münzen landen in der Kasse. {@code false}, wenn es nichts zu verkaufen gab oder der Markt schon zu ist.
     */
    public boolean sellTo(ServerLevel level, @Nullable LivingEntity customer) {
        if (customer != null && customer.getUUID().equals(this.visitor)) {
            this.visitor = null;
        }
        this.nextSale = interval(level.getRandom(), Math.max(1, this.customers));
        if (!open(level)) {
            return false;
        }
        int slot = this.pick(level.getRandom());
        if (slot < 0) {
            return false;
        }
        ItemStack stack = this.items.get(slot);
        MarketPrices.Lot lot = MarketPrices.lot(stack);
        if (lot == null) {
            return false;
        }
        int count = Math.min(lot.count(), stack.getCount());
        double value = MarketPrices.value(stack, count, level.getServer());
        ItemStack sold = stack.split(count);
        this.change += (int) Math.round(value * 1000.0);
        int bronze = this.change / 1000;
        this.change -= bronze * 1000;
        this.deposit(bronze);
        this.salesToday++;
        this.earnedToday += bronze;
        this.totalEarned += bronze;
        this.setChanged();
        // das sieht und hört man: Münzen klimpern, der Kunde freut sich, ein wenig von der Ware stäubt
        Vec3 counter = Vec3.atCenterOf(this.worldPosition).add(0.0, 0.35, 0.0);
        level.playSound(null, this.worldPosition, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.5f, 1.7f);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, sold.getItem()), counter.x, counter.y, counter.z, 6, 0.15, 0.05, 0.15, 0.05);
        if (customer != null) {
            customer.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            level.playSound(null, customer.getX(), customer.getY(), customer.getZ(),
                    io.github.sirschrolli.kingdomsatwar.registry.ModSounds.humanYes(customer instanceof VillagerEntity villager ? villager.isFeminine()
                            : customer instanceof CitizenEntity citizen && citizen.isFeminine()),
                    SoundSource.NEUTRAL, 0.6f, 1.05f);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, customer.getX(), customer.getEyeY() + 0.4, customer.getZ(), 4, 0.25, 0.15, 0.25, 0.0);
        }
        // Fortschritte für den Besitzer (wenn er gerade da ist)
        ServerPlayer owner = this.owner == null ? null : level.getServer().getPlayerList().getPlayer(this.owner);
        if (owner != null) {
            Achievements.grant(owner, "kingdoms/market_day");
            if (this.totalEarned >= Coin.GOLD.value()) {
                Achievements.grant(owner, "kingdoms/market_gold");
            }
        }
        return true;
    }

    /** Legt Bronze in die Kasse und wechselt dabei in möglichst große Münzen (was nicht mehr passt, wartet). */
    void deposit(int bronze) {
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

    public int totalEarned() {
        return this.totalEarned;
    }

    /** Für Tests: der nächste Kunde gleich. */
    public void hurry() {
        this.nextSale = 0;
        this.visitor = null;
    }

    public boolean waitingForVisitor() {
        return this.visitor != null;
    }

    // =====================================================================================
    // Fenster und Inhalt
    // =====================================================================================

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.kingdomsatwar.market_stall");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MarketStallMenu(id, inventory, this, this.data);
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

    /** In die Auslage nur, was der Markt nimmt; in die Kasse legt man nichts hinein. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot < GOODS && MarketPrices.sellable(stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? COIN_SLOTS : GOODS_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return this.canPlaceItem(slot, stack);
    }

    /** Ein Trichter darunter holt die Münzen aus der Kasse – die Ware bleibt in der Auslage. */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && slot >= GOODS;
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

    /** Was in der Auslage liegt, sieht man auf der Theke – jede Änderung geht an die Spieler in der Nähe. */
    @Override
    public void setChanged() {
        super.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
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
        this.change = input.getIntOr("change", 0);
        this.pending = input.getIntOr("pending", 0);
        this.nextSale = input.getIntOr("next_sale", FIRST);
        this.day = input.getLongOr("day", -1L);
        this.salesToday = input.getIntOr("sales_today", 0);
        this.earnedToday = input.getIntOr("earned_today", 0);
        this.totalEarned = input.getIntOr("total_earned", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items, true);
        if (this.owner != null) {
            output.store("owner", UUIDUtil.CODEC, this.owner);
        }
        output.putString("owner_name", this.ownerName);
        output.putInt("change", this.change);
        output.putInt("pending", this.pending);
        output.putInt("next_sale", this.nextSale);
        output.putLong("day", this.day);
        output.putInt("sales_today", this.salesToday);
        output.putInt("earned_today", this.earnedToday);
        output.putInt("total_earned", this.totalEarned);
    }

    @Override
    public @Nullable ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** An die Spieler: nur was auf der Theke liegt (für das Bild). */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(this.problemPath(),
                org.slf4j.LoggerFactory.getLogger(MarketStallBlockEntity.class))) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
            ContainerHelper.saveAllItems(output, this.items, true);
            return output.buildResult();
        }
    }

    /** Die Waren und die Kasse (für das Bild). */
    public NonNullList<ItemStack> items() {
        return this.items;
    }
}
