package io.github.sirschrolli.kingdomsatwar.kitchen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.EventHooks;
import org.jspecify.annotations.Nullable;

/**
 * Der gedeckte Tisch (2.0): bis zu {@value #MOST} Speisen, jede mit ihrem Platz, ihrer Drehung und – bei großen Platten – den Stücken, die schon fehlen.
 *
 * <p><b>Essen:</b> Man hält die rechte Maustaste, bis man fertig ist (so lange wie aus der Hand). Ein Teller, eine Schüssel, ein Krug ist dann leer; Schüssel
 * und Krug bleiben stehen. Von einer großen Platte ({@link Served#shared}) isst man <b>ein Stück</b>: Es sättigt halb so viel wie die ganze Portion aus der Hand,
 * aber ihre Wirkung bekommt jeder, der mitisst – einmal je Platte. So lohnt es sich, gemeinsam zu essen.
 */
public class ServingBlockEntity extends BlockEntity {
    /** So viele Sachen passen in einen Block. */
    public static final int MOST = 6;
    /** Kommt so lange (Ticks) kein weiterer Klick, hat man die Taste losgelassen. */
    private static final int PAUSE = 7;
    /** So lange (Ticks) dampft, was frisch hingestellt ist: vier Minuten. */
    private static final int STEAM = 4800;

    /** Was kalt auf den Tisch kommt, obwohl es an Herd oder Ofen entsteht (Teile der Namen). */
    private static final List<String> COLD = List.of("cake", "tart", "cookies", "gugelhupf", "marzipan", "compote", "pudding", "caramel", "cold", "bread", "loaf", "helene",
            "herb_beer", "elder_wine");
    /** An diesen Tischen wird nichts heiß. */
    private static final java.util.Set<Station> COLD_TABLES = java.util.Set.of(Station.BOARD, Station.FISH_TABLE, Station.COOLING_BARREL, Station.JUICE_PRESS, Station.CHURN,
            Station.CONFECTIONERY, Station.MILL);

    /** Eine Speise auf dem Tisch: ihr Platz (Bildpunkte im Block), ihre Drehung (Grad), wie viele Stücke fehlen, wer schon davon hatte. */
    public static final class Place {
        static final Codec<Place> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStack.CODEC.fieldOf("dish").forGetter(p -> p.stack),
                Codec.FLOAT.fieldOf("x").forGetter(p -> p.x),
                Codec.FLOAT.fieldOf("z").forGetter(p -> p.z),
                Codec.FLOAT.optionalFieldOf("yaw", 0.0f).forGetter(p -> p.yaw),
                Codec.INT.optionalFieldOf("eaten", 0).forGetter(p -> p.eaten),
                Codec.LONG.optionalFieldOf("since", 0L).forGetter(p -> p.since),
                UUIDUtil.CODEC.listOf().optionalFieldOf("eaters", List.of()).forGetter(p -> List.copyOf(p.eaters))).apply(i, Place::new));

        private ItemStack stack;
        private final float x;
        private final float z;
        private final float yaw;
        private int eaten;
        private long since;
        private final List<UUID> eaters;

        Place(ItemStack stack, float x, float z, float yaw, int eaten, long since, List<UUID> eaters) {
            this.stack = stack;
            this.x = x;
            this.z = z;
            this.yaw = yaw;
            this.eaten = eaten;
            this.since = since;
            this.eaters = new ArrayList<>(eaters);
        }

        public ItemStack stack() {
            return this.stack;
        }

        public float x() {
            return this.x;
        }

        public float z() {
            return this.z;
        }

        public float yaw() {
            return this.yaw;
        }

        /** So viele Stücke fehlen schon. */
        public int eaten() {
            return this.eaten;
        }

        public @Nullable Served served() {
            return Served.of(this.stack);
        }

        public float radius() {
            Served served = this.served();
            return served == null ? 3.0f : served.radius();
        }

        public float top() {
            Served served = this.served();
            return served == null ? 3.0f : served.top();
        }

        /** Dampft es noch: Suppen, Pfannen und Braten, die eben erst hingestellt wurden (Kuchen und Süßes nicht)? */
        boolean steams(long now) {
            if (this.since <= 0L || now - this.since >= STEAM || !(this.stack.getItem() instanceof DishItem item) || item.dish().vessel() == Dish.Vessel.BOTTLE) {
                return false;
            }
            String id = item.dish().id();
            if (id.equals("pancakes") || id.equals("potato_pancakes") || id.equals("fish_cakes") || id.equals("crab_cakes") || id.equals("honey_waffles")) {
                return true;
            }
            return !COLD_TABLES.contains(item.dish().station()) && COLD.stream().noneMatch(id::contains);
        }
    }

    /** Einer isst gerade: woran, seit wann, wann zuletzt geklickt; {@code done}: fertig, aber die Taste ist noch gedrückt. */
    private static final class Bite {
        Place place;
        long begun;
        long last;
        boolean done;
    }

    private final List<Place> places = new ArrayList<>();
    private final Map<UUID, Bite> bites = new HashMap<>();
    private @Nullable VoxelShape shape;

    public ServingBlockEntity(BlockPos pos, BlockState state) {
        super(Kitchen.SERVED_DISH_ENTITY.get(), pos, state);
    }

    public List<Place> places() {
        return this.places;
    }

    // =====================================================================================
    // Hinstellen
    // =====================================================================================

    /**
     * Stellt eine Speise hin, möglichst genau an die Stelle ({@code x}, {@code z}) – steht dort schon etwas, rückt sie zur Seite.
     *
     * @return ob noch Platz war
     */
    public boolean put(ItemStack one, float x, float z, float yaw) {
        Served served = Served.of(one);
        if (served == null || this.places.size() >= MOST) {
            return false;
        }
        float r = served.radius();
        for (int ring = 0; ring <= 12; ring++) {
            for (int step = 0; step < Math.max(1, ring * 6); step++) {
                double angle = ring == 0 ? 0.0 : Math.PI * 2.0 * step / (ring * 6);
                float px = Mth.clamp(x + (float) Math.cos(angle) * ring, r, 16.0f - r);
                float pz = Mth.clamp(z + (float) Math.sin(angle) * ring, r, 16.0f - r);
                if (this.free(px, pz, r)) {
                    long now = this.level == null ? 0L : this.level.getGameTime();
                    this.places.add(new Place(one, Math.round(px * 2.0f) / 2.0f, Math.round(pz * 2.0f) / 2.0f, yaw, 0, now, List.of()));
                    this.setChanged();
                    return true;
                }
            }
        }
        return false;
    }

    /** Ist um ({@code x}, {@code z}) Platz für etwas mit dem Halbmesser {@code r} (Ränder dürfen sich ein wenig überlappen)? */
    private boolean free(float x, float z, float r) {
        for (Place place : this.places) {
            float need = r + place.radius() - 0.9f;
            float dx = place.x - x;
            float dz = place.z - z;
            if (dx * dx + dz * dz < need * need) {
                return false;
            }
        }
        return true;
    }

    /** Die Speise, die man an dieser Stelle der Welt anklickt. */
    public @Nullable Place at(Vec3 hit) {
        double x = (hit.x - this.worldPosition.getX()) * 16.0;
        double z = (hit.z - this.worldPosition.getZ()) * 16.0;
        Place best = null;
        double least = Double.MAX_VALUE;
        for (Place place : this.places) {
            double d = Math.max(Math.abs(place.x - x), Math.abs(place.z - z)) / place.radius();
            if (d < least) {
                least = d;
                best = place;
            }
        }
        return best;
    }

    /** Was man anklicken kann: je Speise ein Kasten. */
    public VoxelShape shape() {
        if (this.shape == null) {
            VoxelShape all = Shapes.empty();
            for (Place place : this.places) {
                float r = place.radius();
                all = Shapes.or(all, Block.box(Math.max(0.0, place.x - r), 0.0, Math.max(0.0, place.z - r), Math.min(16.0, place.x + r), Math.min(16.0, place.top()),
                        Math.min(16.0, place.z + r)));
            }
            this.shape = all.isEmpty() ? Block.box(4, 0, 4, 12, 2, 12) : all;
        }
        return this.shape;
    }

    // =====================================================================================
    // Essen
    // =====================================================================================

    /** Ein Klick auf eine Speise; solange die Taste gedrückt bleibt, kommt alle vier Ticks einer. */
    void bite(ServerPlayer player, Place place) {
        long now = player.level().getGameTime();
        Consumable consumable = place.stack.get(DataComponents.CONSUMABLE);
        Bite bite = this.bites.get(player.getUUID());
        boolean holding = bite != null && now - bite.last <= PAUSE;
        if (holding && (bite.done || bite.place != place)) {
            bite.last = now;
            return;
        }
        if (io.github.sirschrolli.kingdomsatwar.registry.Provisions.tableware(place.stack)) {
            // Teller und Leuchter bleiben stehen (schleichend nimmt man sie wieder mit)
            return;
        }
        if (consumable == null) {
            // leere Schüsseln und Krüge, ein Käselaib: einfach nehmen
            this.take(player, place);
            this.hold(player, place, now).done = true;
            return;
        }
        FoodProperties food = place.stack.get(DataComponents.FOOD);
        if (food != null && !player.canEat(food.canAlwaysEat())) {
            player.sendOverlayMessage(Component.translatable("kitchen.kingdomsatwar.table.full").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!holding) {
            bite = this.hold(player, place, now);
        }
        bite.last = now;
        ServerLevel level = player.level();
        Vec3 at = this.spot(place);
        level.playSound(null, at.x, at.y, at.z, consumable.sound(), SoundSource.PLAYERS, 0.5f, 0.9f + level.getRandom().nextFloat() * 0.2f);
        if (consumable.hasConsumeParticles()) {
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, place.stack.getItem()), at.x, at.y, at.z, 3, 0.08, 0.04, 0.08, 0.03);
        }
        if (now - bite.begun >= Math.max(8, consumable.consumeTicks() - 4)) {
            bite.done = true;
            this.finish(player, place, consumable, food);
        }
    }

    private Bite hold(ServerPlayer player, Place place, long now) {
        this.bites.values().removeIf(old -> now - old.last > 100);
        Bite bite = new Bite();
        bite.place = place;
        bite.begun = now;
        bite.last = now;
        this.bites.put(player.getUUID(), bite);
        return bite;
    }

    private Vec3 spot(Place place) {
        return new Vec3(this.worldPosition.getX() + place.x / 16.0, this.worldPosition.getY() + place.top() / 16.0, this.worldPosition.getZ() + place.z / 16.0);
    }

    /** Aufgegessen – oder ein Stück davon. */
    private void finish(ServerPlayer player, Place place, Consumable consumable, @Nullable FoodProperties food) {
        Served served = place.served();
        if (served != null && served.shared()) {
            this.piece(player, place, served, consumable, food);
        } else {
            ItemStack eaten = place.stack.copyWithCount(1);
            ItemStack rest = EventHooks.onItemUseFinish(player, eaten.copy(), 0, eaten.copy().finishUsingItem(player.level(), player));
            int index = this.places.indexOf(place);
            this.places.remove(place);
            if (!rest.isEmpty() && !ItemStack.isSameItem(rest, eaten)) {
                if (Served.of(rest) != null && index >= 0) {
                    // Schüssel und Krug bleiben leer stehen
                    this.places.add(index, new Place(rest.copyWithCount(1), place.x, place.z, place.yaw, 0, 0L, List.of()));
                } else {
                    player.getInventory().placeItemBackInInventory(rest, Prediction.SERVER_ONLY);
                }
            }
        }
        this.changed();
    }

    /** Ein Stück von der großen Platte: halb so sättigend wie die ganze Portion, die Wirkung für jeden einmal. */
    private void piece(ServerPlayer player, Place place, Served served, Consumable consumable, @Nullable FoodProperties food) {
        ItemStack slice = place.stack.copyWithCount(1);
        if (food != null) {
            FoodProperties share = share(food);
            slice.set(DataComponents.FOOD, share);
            player.getFoodData().eat(share);
        }
        if (!place.eaters.contains(player.getUUID())) {
            place.eaters.add(player.getUUID());
            for (ConsumeEffect effect : consumable.onConsumeEffects()) {
                effect.apply(player.level(), slice, player);
            }
        }
        player.awardStat(Stats.ITEM_USED.get(slice.getItem()));
        CriteriaTriggers.CONSUME_ITEM.trigger(player, slice);
        EventHooks.onItemUseFinish(player, slice, 0, ItemStack.EMPTY);
        place.eaten++;
        if (place.eaten >= served.pieces()) {
            this.places.remove(place);
        }
        ServingEvents.shared(player, place.eaters.size());
    }

    /** Was ein Stück sättigt: die Hälfte der ganzen Portion. */
    public static FoodProperties share(FoodProperties food) {
        return new FoodProperties((food.nutrition() + 1) / 2, food.saturation() * 0.5f, food.canAlwaysEat());
    }

    /** Wieder mitnehmen – aber nur, was noch ganz ist. */
    void take(ServerPlayer player, Place place) {
        if (place.eaten > 0) {
            player.sendOverlayMessage(Component.translatable("kitchen.kingdomsatwar.table.started").withStyle(ChatFormatting.GRAY));
            return;
        }
        this.places.remove(place);
        pack(player, place.stack);
        player.level().playSound(null, this.worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4f, 1.3f);
        this.changed();
    }

    /** Ins Gepäck – aber möglichst nicht in die leere Hand: So räumt man mit der Hand gleich das Nächste ab. */
    private static void pack(ServerPlayer player, ItemStack stack) {
        Inventory inventory = player.getInventory();
        if (inventory.getSlotWithRemainingSpace(stack) < 0 && player.getMainHandItem().isEmpty()) {
            for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
                if (slot != inventory.getSelectedSlot() && inventory.getItem(slot).isEmpty()) {
                    inventory.setItem(slot, stack);
                    return;
                }
            }
        }
        inventory.placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
    }

    // =====================================================================================
    // Der Block
    // =====================================================================================

    /** Etwas hat sich geändert; steht nichts mehr da, verschwindet der Block. */
    private void changed() {
        if (this.places.isEmpty() && this.level != null) {
            this.level.removeBlock(this.worldPosition, false);
        } else {
            this.setChanged();
        }
    }

    @Override
    public void setChanged() {
        this.shape = null;
        super.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            boolean lit = this.places.stream().anyMatch(place -> place.stack().is(io.github.sirschrolli.kingdomsatwar.registry.Provisions.CANDLESTICK.get()));
            BlockState state = this.getBlockState();
            if (state.hasProperty(ServingBlock.LIT) && state.getValue(ServingBlock.LIT) != lit && this.level.getBlockState(this.worldPosition) == state) {
                this.level.setBlock(this.worldPosition, state.setValue(ServingBlock.LIT, lit), Block.UPDATE_ALL);
            }
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Abgeräumt: Was ganz ist, fällt herunter; von Angeschnittenem bleibt nichts. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null) {
            for (Place place : this.places) {
                if (place.eaten == 0) {
                    Containers.dropItemStack(this.level, pos.getX() + place.x / 16.0, pos.getY() + 0.1, pos.getZ() + place.z / 16.0, place.stack);
                }
            }
            this.places.clear();
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.places.clear();
        for (Place place : input.listOrEmpty("places", Place.CODEC)) {
            this.places.add(place);
        }
        this.shape = null;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ValueOutput.TypedOutputList<Place> list = output.list("places", Place.CODEC);
        for (Place place : this.places) {
            list.add(place);
        }
    }

    @Override
    public @Nullable ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(this.problemPath(),
                org.slf4j.LoggerFactory.getLogger(ServingBlockEntity.class))) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
            this.saveAdditional(output);
            return output.buildResult();
        }
    }

    /** Nur für Vorführungen und Tests: {@code eaten} Stücke fehlen. */
    public void showEaten(int index, int eaten) {
        this.places.get(index).eaten = eaten;
        this.setChanged();
    }

    Optional<Place> first() {
        return this.places.isEmpty() ? Optional.empty() : Optional.of(this.places.get(0));
    }
}
