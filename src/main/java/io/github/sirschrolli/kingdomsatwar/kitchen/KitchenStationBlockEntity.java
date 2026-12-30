package io.github.sirschrolli.kingdomsatwar.kitchen;

import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Was gerade auf der Kochstelle liegt (2.0): Solange jemand kocht, sieht jeder die Zutaten auf dem Tisch, auf dem Rost, im Topf oder am Spieß – sie garen, der Spieß dreht
 * sich, der Mühlstein läuft –, und ist es gelungen, steht das Gericht noch ein paar Augenblicke da. Nur zum Ansehen: Die Zutaten nimmt erst das Ende des Kochens aus dem
 * Inventar, und das Gericht bekommt, wer gekocht hat. Darum wird davon auch nichts gespeichert.
 */
public class KitchenStationBlockEntity extends BlockEntity {
    /** So viele Zutaten liegen höchstens da. */
    public static final int MOST = 6;
    /** So lange (Ticks) steht das fertige Gericht zum Bestaunen. */
    public static final int SHOW = 90;

    public enum Phase { IDLE, COOKING, SERVED }

    private Phase phase = Phase.IDLE;
    private final List<ItemStack> lying = new ArrayList<>();
    /** Was daraus wird (oder geworden ist). */
    private ItemStack made = ItemStack.EMPTY;
    private int soup = 0xD08A40;
    /** Welcher Braten am Spieß steckt (leer: keiner). */
    private String roast = "";
    private long since;
    private int length = 200;
    /** Der letzte Schlag mit dem Paddel (nur im Spiel des Betrachters). */
    private long stirred = -1000L;
    /** Nur aufgestellt (Vorführung): Es wird nicht abgeräumt. */
    private boolean pretended;

    public KitchenStationBlockEntity(BlockPos pos, BlockState state) {
        super(Kitchen.STATION_ENTITY.get(), pos, state);
    }

    public Station station() {
        return this.getBlockState().getBlock() instanceof KitchenStationBlock block ? block.station() : Station.STOVE;
    }

    public Phase phase() {
        return this.phase;
    }

    public List<ItemStack> lying() {
        return this.lying;
    }

    public ItemStack made() {
        return this.made;
    }

    public int soup() {
        return this.soup;
    }

    public String roast() {
        return this.roast;
    }

    /** Ticks, seit gekocht wird (oder seit das Gericht dasteht). */
    public float age(float partialTicks) {
        return this.level == null ? 0.0f : Math.max(0.0f, this.level.getGameTime() - this.since + partialTicks);
    }

    /** Wie gar es ist (0–1): Es geht dem Ende zu, ohne es vor dem Koch zu erreichen. */
    public float done(float partialTicks) {
        return this.phase == Phase.SERVED ? 1.0f : Math.min(0.97f, this.age(partialTicks) / this.length);
    }

    /** Ticks seit dem letzten Schlag mit dem Paddel (für den, der zusieht). */
    public float sinceStir(float partialTicks) {
        return this.level == null ? 1000.0f : this.level.getGameTime() - this.stirred + partialTicks;
    }

    // =====================================================================================
    // Der Server
    // =====================================================================================

    /** Jemand beginnt zu kochen: {@code things} liegen da, daraus wird {@code meal}, und es dauert etwa {@code ticks}. */
    void begin(Meal meal, List<ItemStack> things, int ticks) {
        this.phase = Phase.COOKING;
        this.lying.clear();
        this.lying.addAll(things.subList(0, Math.min(MOST, things.size())));
        this.made = meal.icon().copyWithCount(1);
        this.soup = KitchenParts.soup(meal);
        this.roast = this.station() == Station.SPIT ? roast(meal) : "";
        this.length = Math.max(40, ticks);
        this.stamp();
    }

    private static String roast(Meal meal) {
        String path = KitchenParts.roast(meal).get(net.minecraft.core.component.DataComponents.ITEM_MODEL).getPath();
        return path.substring(path.indexOf('/') + 1);
    }

    /** Es ist fertig und steht noch einen Moment da. */
    void show(Meal meal) {
        this.phase = Phase.SERVED;
        this.lying.clear();
        this.made = meal.icon().copyWithCount(1);
        this.soup = KitchenParts.soup(meal);
        this.roast = this.station() == Station.SPIT ? roast(meal) : "";
        this.stamp();
    }

    /** Für Vorführungen: Es liegt da und gart, als stünde jemand daran. */
    public void pretend(Meal meal, List<ItemStack> things, int ticks) {
        this.begin(meal, things, ticks);
        this.pretended = true;
    }

    /** Für Vorführungen: Das fertige Gericht steht da. */
    public void present(Meal meal) {
        this.show(meal);
        this.pretended = true;
    }

    /** Abgebrochen oder abgeräumt. */
    void clear() {
        if (this.phase != Phase.IDLE) {
            this.phase = Phase.IDLE;
            this.lying.clear();
            this.made = ItemStack.EMPTY;
            this.roast = "";
            this.stamp();
        }
    }

    private void stamp() {
        if (this.level != null) {
            this.since = this.level.getGameTime();
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Ein Freund rührt mit: Alle sehen das Paddel ausholen. */
    void stir() {
        if (this.level != null) {
            this.level.blockEvent(this.worldPosition, this.getBlockState().getBlock(), 1, 0);
        }
    }

    @Override
    public boolean triggerEvent(int id, int data) {
        if (id == 1 && this.level != null) {
            this.stirred = this.level.getGameTime();
            return true;
        }
        return super.triggerEvent(id, data);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, KitchenStationBlockEntity table) {
        if (table.phase == Phase.IDLE || table.pretended || level.getGameTime() % 10 != 0) {
            return;
        }
        if (table.phase == Phase.SERVED && table.age(0.0f) > SHOW || table.phase == Phase.COOKING && !Cooking.busy(level, pos)) {
            table.clear();
        }
    }

    // =====================================================================================
    // Das Spiel des Betrachters: Rauch, Funken, Dampf, Klänge
    // =====================================================================================

    static void clientTick(Level level, BlockPos pos, BlockState state, KitchenStationBlockEntity table) {
        if (table.phase == Phase.IDLE) {
            return;
        }
        RandomSource random = level.getRandom();
        double x = pos.getX() + 0.5;
        double y = pos.getY();
        double z = pos.getZ() + 0.5;
        Station station = table.station();
        if (table.phase == Phase.SERVED) {
            if (table.age(0.0f) < 40.0f && random.nextInt(3) == 0) {
                // was vom Feuer kommt, dampft; alles andere funkelt kurz
                boolean hot = station.fire() || station == Station.HERB_TABLE;
                level.addParticle(hot ? ParticleTypes.WHITE_SMOKE : ParticleTypes.WAX_OFF, x + spread(random, hot ? 0.3 : 0.7), y + top(station) + (hot ? 0.35 : 0.2 + random.nextDouble() * 0.4),
                        z + spread(random, hot ? 0.3 : 0.7), 0.0, hot ? 0.03 : 0.0, 0.0);
            }
            return;
        }
        long age = (long) table.age(0.0f);
        switch (station) {
            case GRILL -> {
                if (random.nextInt(2) == 0) {
                    level.addParticle(random.nextInt(4) == 0 ? ParticleTypes.SMOKE : ParticleTypes.WHITE_SMOKE, x + spread(random, 0.6), y + 0.95, z + spread(random, 0.6), 0.0, 0.035, 0.0);
                }
                if (random.nextInt(7) == 0) {
                    level.addParticle(ParticleTypes.SMALL_FLAME, x + spread(random, 0.6), y + 0.78, z + spread(random, 0.6), 0.0, 0.012, 0.0);
                }
                if (age % 12 == 0) {
                    level.playLocalSound(x, y + 0.8, z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.08f, 1.7f + random.nextFloat() * 0.3f, false);
                }
            }
            case SPIT -> {
                if (random.nextInt(3) == 0) {
                    level.addParticle(ParticleTypes.SMOKE, x + spread(random, 0.4), y + 1.1, z + spread(random, 0.3), 0.0, 0.03, 0.0);
                }
                if (random.nextInt(4) == 0) {
                    level.addParticle(ParticleTypes.FLAME, x + spread(random, 0.45), y + 0.32, z + spread(random, 0.3), 0.0, 0.02, 0.0);
                }
                if (random.nextInt(9) == 0) {
                    level.addParticle(ParticleTypes.FALLING_HONEY, x + spread(random, 0.4), y + 0.68, z + spread(random, 0.1), 0.0, 0.0, 0.0);
                }
                if (age % 16 == 0) {
                    level.playLocalSound(x, y + 0.8, z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.06f, 1.8f, false);
                }
            }
            case STOVE, CAULDRON -> {
                double w = station == Station.CAULDRON ? 0.62 : 0.24;
                double up = station == Station.CAULDRON ? 0.9 : 1.22;
                if (random.nextInt(2) == 0) {
                    level.addParticle(ParticleTypes.WHITE_SMOKE, x + spread(random, w), y + up, z + spread(random, w), 0.0, 0.03, 0.0);
                }
                if (age % 9 == 0) {
                    level.playLocalSound(x, y + 0.8, z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.25f, 0.6f + random.nextFloat() * 0.5f, false);
                }
            }
            case MILL -> {
                if (random.nextInt(3) == 0) {
                    level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SNOW_BLOCK.defaultBlockState()), x + spread(random, 0.6), y + 0.85, z + spread(random, 0.6), 0.0, 0.0, 0.0);
                }
                if (age % 22 == 0) {
                    level.playLocalSound(x, y + 0.8, z, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.16f, 0.6f, false);
                }
            }
            case CHURN -> {
                if (age % 11 == 0) {
                    level.playLocalSound(x, y + 0.8, z, SoundEvents.HONEY_BLOCK_STEP, SoundSource.BLOCKS, 0.4f, 0.9f + random.nextFloat() * 0.2f, false);
                }
            }
            case DOUGH_TABLE -> {
                if (random.nextInt(6) == 0) {
                    level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SNOW_BLOCK.defaultBlockState()), x + spread(random, 0.8), y + 1.1, z + spread(random, 0.8), 0.0, 0.0, 0.0);
                }
                if (age % 14 == 0) {
                    level.playLocalSound(x, y + 1.0, z, SoundEvents.WOOL_STEP, SoundSource.BLOCKS, 0.4f, 0.8f, false);
                }
            }
            case COOLING_BARREL -> {
                if (random.nextInt(3) == 0) {
                    level.addParticle(ParticleTypes.SNOWFLAKE, x + spread(random, 0.8), y + 1.05, z + spread(random, 0.8), 0.0, -0.005, 0.0);
                }
            }
            case JUICE_PRESS -> {
                if (age % 18 == 0) {
                    level.playLocalSound(x, y + 0.6, z, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.3f, 1.1f, false);
                }
            }
            case HERB_TABLE -> {
                if (random.nextInt(3) == 0) {
                    level.addParticle(ParticleTypes.WHITE_SMOKE, x + spread(random, 0.3), y + 1.45, z + spread(random, 0.3), 0.0, 0.03, 0.0);
                }
            }
            case FISH_TABLE, BOARD -> {
                if (age % 13 == 0) {
                    level.playLocalSound(x, y + 0.9, z, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.3f, 1.5f, false);
                }
            }
            default -> {
            }
        }
    }

    private static double spread(RandomSource random, double width) {
        return (random.nextDouble() - 0.5) * width;
    }

    /** Wie hoch über dem Boden des Blocks das fertige Gericht steht. */
    public static double top(Station station) {
        return switch (station) {
            case STOVE -> 14.25 / 16.0;
            case OVEN -> 14.4 / 16.0;
            case BOARD -> 1.6 / 16.0;
            case GRILL -> 13.0 / 16.0;
            case CAULDRON -> 15.2 / 16.0;
            case STONE_OVEN -> 7.0 / 16.0;
            case SPIT -> 3.4 / 16.0;
            case DOUGH_TABLE, CONFECTIONERY -> 14.1 / 16.0;
            case MILL -> 13.8 / 16.0;
            case CHURN -> 13.5 / 16.0;
            case FISH_TABLE -> 12.4 / 16.0;
            case COOLING_BARREL -> 14.6 / 16.0;
            case JUICE_PRESS -> 2.6 / 16.0;
            case HERB_TABLE -> 12.6 / 16.0;
        };
    }

    /** Wohin die Kochstelle schaut. */
    public Direction facing() {
        BlockState state = this.getBlockState();
        return state.hasProperty(KitchenStationBlock.FACING) ? state.getValue(KitchenStationBlock.FACING) : Direction.NORTH;
    }

    // =====================================================================================
    // Übertragen (gespeichert wird nichts davon)
    // =====================================================================================

    private void write(ValueOutput output) {
        output.putInt("phase", this.phase.ordinal());
        output.putLong("since", this.since);
        output.putInt("length", this.length);
        output.putInt("soup", this.soup);
        output.putString("roast", this.roast);
        output.store("made", ItemStack.OPTIONAL_CODEC, this.made);
        ValueOutput.TypedOutputList<ItemStack> list = output.list("lying", ItemStack.CODEC);
        for (ItemStack stack : this.lying) {
            if (!stack.isEmpty()) {
                list.add(stack);
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.phase = Phase.values()[Mth.clamp(input.getIntOr("phase", 0), 0, Phase.values().length - 1)];
        this.since = input.getLongOr("since", 0L);
        this.length = Math.max(1, input.getIntOr("length", 200));
        this.soup = input.getIntOr("soup", 0xD08A40);
        this.roast = input.getStringOr("roast", "");
        this.made = input.read("made", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        this.lying.clear();
        for (ItemStack stack : input.listOrEmpty("lying", ItemStack.CODEC)) {
            this.lying.add(stack);
        }
        if (this.level != null && this.level.isClientSide()) {
            // (eine Kochstelle aus der Zeit vor 2.0 bekommt ihren Inhalt erst jetzt: Der Abschnitt muss neu gezeichnet werden, sonst bliebe er unsichtbar)
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public @Nullable ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(this.problemPath(),
                org.slf4j.LoggerFactory.getLogger(KitchenStationBlockEntity.class))) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
            this.write(output);
            return output.buildResult();
        }
    }
}
