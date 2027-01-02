package io.github.sirschrolli.kingdomsatwar.festival;

import io.github.sirschrolli.kingdomsatwar.festival.crown.SkyPlan;
import io.github.sirschrolli.kingdomsatwar.festival.crown.SkyShowEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Der Festplatz (seit 2.4.3): steht unsichtbar in der Mitte des Dorfplatzes, solange gefeiert wird. Rings um den Platz stehen
 * geschmückte Masten, zwischen ihnen hängen Wimpelketten in den Farben des Fests (gezeichnet vom Client – an den Blöcken des
 * Dorfs ändert sich nichts); nach Einbruch der Nacht steigt von hier Feuerwerk auf. Ist das Fest vorbei, verschwindet er.
 */
public class FestivalEntity extends Entity {
    /** So viele Masten stehen höchstens im Ring. */
    public static final int POLES = 8;
    /** So hoch ist ein Mast (in Blöcken); die Ketten hängen etwas tiefer. */
    public static final float POLE_HEIGHT = 5.0f;
    public static final float HANG = 4.55f;

    private static final EntityDataAccessor<Byte> DATA_FESTIVAL = SynchedEntityData.defineId(FestivalEntity.class, EntityDataSerializers.BYTE);
    /** Der Ring der Masten: Halbmesser, Drehung, Anzahl … */
    private static final EntityDataAccessor<Float> DATA_RADIUS = SynchedEntityData.defineId(FestivalEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PHASE = SynchedEntityData.defineId(FestivalEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Byte> DATA_COUNT = SynchedEntityData.defineId(FestivalEntity.class, EntityDataSerializers.BYTE);
    /** … welche Masten stehen (Bit 0–7) und von welchen eine Kette zum nächsten hängt (Bit 8–15) … */
    private static final EntityDataAccessor<Integer> DATA_MASK = SynchedEntityData.defineId(FestivalEntity.class, EntityDataSerializers.INT);
    /** … und wie hoch jeder Mast steht (je zwei Bit: einen Block tiefer, gleich hoch, einen Block höher als der Platz). */
    private static final EntityDataAccessor<Integer> DATA_HEIGHTS = SynchedEntityData.defineId(FestivalEntity.class, EntityDataSerializers.INT);

    private long day = -1L;
    private String villageName = "";
    private int nextRocket;
    /** Wann das nächste kleine Feuerwerk am Himmel steigt (Ticks; seit 2.0). */
    private int nextShow = 60;

    public FestivalEntity(EntityType<? extends FestivalEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_FESTIVAL, (byte) 0);
        builder.define(DATA_RADIUS, 6.0f);
        builder.define(DATA_PHASE, 0.0f);
        builder.define(DATA_COUNT, (byte) POLES);
        builder.define(DATA_MASK, 0);
        builder.define(DATA_HEIGHTS, 0x5555);
    }

    public Festival festival() {
        return Festival.byId(this.entityData.get(DATA_FESTIVAL));
    }

    public String villageName() {
        return this.villageName;
    }

    public int count() {
        return Mth.clamp(this.entityData.get(DATA_COUNT), 0, POLES);
    }

    /** Steht Mast {@code i}? */
    public boolean pole(int i) {
        return (this.entityData.get(DATA_MASK) >> i & 1) != 0;
    }

    /** Hängt vom Mast {@code i} eine Kette zum nächsten stehenden Mast? */
    public boolean garland(int i) {
        return (this.entityData.get(DATA_MASK) >> (8 + i) & 1) != 0;
    }

    /** Wo Mast {@code i} steht: seine Mitte am Fuß (relativ zum Festplatz). */
    public Vec3 poleBase(int i) {
        return base(this.entityData.get(DATA_RADIUS), this.entityData.get(DATA_PHASE), this.count(), i,
                (this.entityData.get(DATA_HEIGHTS) >> (2 * i) & 3) - 1);
    }

    private static Vec3 base(float radius, float phase, int count, int i, int dy) {
        double a = phase + i * Math.PI * 2.0 / Math.max(1, count);
        return new Vec3(Math.cos(a) * radius, dy, Math.sin(a) * radius);
    }

    // =====================================================================================
    // Aufstellen
    // =====================================================================================

    /**
     * Schmückt den Dorfplatz um {@code center} (das Pflaster in der Mitte) für das Fest: sucht einen Ring von Masten, die frei
     * stehen (fester Boden, darüber Luft bis über die Mastspitze), und Ketten, die frei hängen.
     */
    public static FestivalEntity place(ServerLevel level, BlockPos center, Festival festival, String villageName) {
        return settle(new FestivalEntity(Sky.FESTIVAL.get(), level), level, center, festival, villageName);
    }

    /** Schmückt den Platz für {@code square} (auch der Jahrmarkt hat Masten und Wimpel, {@link io.github.sirschrolli.kingdomsatwar.festival.fair.MarketEntity}). */
    protected static <T extends FestivalEntity> T settle(T square, ServerLevel level, BlockPos center, Festival festival, String villageName) {
        FestivalEntity plain = square;
        plain.snapTo(center.getX() + 0.5, center.getY() + 1.0, center.getZ() + 0.5, 0.0f, 0.0f);
        plain.entityData.set(DATA_FESTIVAL, (byte) festival.ordinal());
        plain.day = Festivals.day(level);
        plain.villageName = villageName == null ? "" : villageName;
        plain.ring(level, center);
        level.addFreshEntity(square);
        return square;
    }

    /** Wählt den Ring, in dem die meisten Masten frei stehen (bei gleich vielen den weiteren). */
    void ring(ServerLevel level, BlockPos center) {
        int bestScore = -1;
        float bestRadius = 6.0f;
        float bestPhase = 0.0f;
        int bestCount = POLES;
        int bestMask = 0;
        int bestHeights = 0x5555;
        for (float radius = 8.5f; radius >= 4.5f; radius -= 1.0f) {
            int count = radius >= 6.0f ? 8 : 6;
            for (int k = 0; k < 6; k++) {
                float phase = (float) (k * Math.PI * 2.0 / count / 6.0);
                int mask = 0;
                int heights = 0;
                int poles = 0;
                for (int i = 0; i < count; i++) {
                    Vec3 at = base(radius, phase, count, i, 0).add(center.getX() + 0.5, center.getY() + 1.0, center.getZ() + 0.5);
                    int dy = stand(level, BlockPos.containing(at));
                    if (dy != Integer.MIN_VALUE) {
                        mask |= 1 << i;
                        heights |= (dy + 1) << (2 * i);
                        poles++;
                    } else {
                        heights |= 1 << (2 * i);
                    }
                }
                if (poles < 3) {
                    continue;
                }
                int garlands = 0;
                for (int i = 0; i < count; i++) {
                    int j = next(mask, count, i);
                    if ((mask >> i & 1) != 0 && j >= 0 && free(level, center, radius, phase, count, heights, i, j)) {
                        mask |= 1 << (8 + i);
                        garlands++;
                    }
                }
                int score = garlands * 100 + poles * 10 + Math.round(radius);
                if (score > bestScore) {
                    bestScore = score;
                    bestRadius = radius;
                    bestPhase = phase;
                    bestCount = count;
                    bestMask = mask;
                    bestHeights = heights;
                }
            }
        }
        this.entityData.set(DATA_RADIUS, bestRadius);
        this.entityData.set(DATA_PHASE, bestPhase);
        this.entityData.set(DATA_COUNT, (byte) bestCount);
        this.entityData.set(DATA_MASK, bestScore < 0 ? 0 : bestMask);
        this.entityData.set(DATA_HEIGHTS, bestHeights);
    }

    /** Der nächste stehende Mast nach {@code i} im Ring (höchstens zwei übersprungen) – oder -1. */
    public static int next(int mask, int count, int i) {
        for (int step = 1; step <= 3 && step < count; step++) {
            int j = (i + step) % count;
            if ((mask >> j & 1) != 0) {
                return j;
            }
        }
        return -1;
    }

    /**
     * Kann hier ein Mast stehen? Fester Boden auf Höhe des Platzes (oder einen Block darüber oder darunter), darüber nichts im Weg
     * bis über die Spitze. Gibt den Höhenunterschied zurück (oder {@link Integer#MIN_VALUE}).
     */
    static int stand(ServerLevel level, BlockPos foot) {
        for (int dy : new int[] {0, -1, 1}) {
            BlockPos pos = foot.above(dy);
            BlockState ground = level.getBlockState(pos.below());
            if (!ground.isFaceSturdy(level, pos.below(), Direction.UP) || !level.getFluidState(pos.below()).isEmpty()) {
                continue;
            }
            boolean clear = true;
            for (int h = 0; h <= (int) POLE_HEIGHT + 1 && clear; h++) {
                BlockPos up = pos.above(h);
                clear = level.getBlockState(up).getCollisionShape(level, up).isEmpty() && level.getFluidState(up).isEmpty();
            }
            if (clear) {
                return dy;
            }
        }
        return Integer.MIN_VALUE;
    }

    /** Hängt eine Kette von Mast {@code i} zu Mast {@code j} frei (kein Dach, kein Baum im Weg)? */
    static boolean free(ServerLevel level, BlockPos center, float radius, float phase, int count, int heights, int i, int j) {
        Vec3 origin = new Vec3(center.getX() + 0.5, center.getY() + 1.0, center.getZ() + 0.5);
        Vec3 a = base(radius, phase, count, i, (heights >> (2 * i) & 3) - 1).add(origin).add(0.0, HANG, 0.0);
        Vec3 b = base(radius, phase, count, j, (heights >> (2 * j) & 3) - 1).add(origin).add(0.0, HANG, 0.0);
        double sag = sag(a.distanceTo(b));
        for (int k = 1; k < 8; k++) {
            double s = k / 8.0;
            Vec3 p = a.lerp(b, s).subtract(0.0, sag * 4.0 * s * (1.0 - s), 0.0);
            BlockPos pos = BlockPos.containing(p);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Wie tief eine Kette dieser Spannweite in der Mitte durchhängt. */
    public static double sag(double span) {
        return 0.25 + span * 0.08;
    }

    // =====================================================================================
    // Das Fest
    // =====================================================================================

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.tickCount % 20 == 0 && this.over(level)) {
            this.discard();
            return;
        }
        // Tanz, Spiele und Gaukler (seit 2.0)
        io.github.sirschrolli.kingdomsatwar.festival.fair.Fairs.tick(level, this);
        if (this.rockets() && Festivals.time(level) >= Festivals.FIREWORKS) {
            if (--this.nextRocket <= 0) {
                this.nextRocket = 70 + this.random.nextInt(150);
                this.firework(level, 1 + this.random.nextInt(2));
            }
            if (--this.nextShow <= 0) {
                this.nextShow = SkyPlan.length(SkyPlan.VILLAGE) + 260 + this.random.nextInt(300);
                SkyShowEntity.launch(level, this.position(), this.random.nextInt(360), SkyPlan.VILLAGE, 30);
            }
        }
    }

    /** Ist das Fest vorbei (oder schon ein anderer Tag)? */
    public boolean over(ServerLevel level) {
        return Festivals.active(level) != this.festival() || !this.stillToday(level);
    }

    /** Ist noch derselbe Tag wie beim Aufbauen? */
    protected boolean stillToday(ServerLevel level) {
        return Festivals.day(level) == this.day;
    }

    /** Steigt nach Einbruch der Nacht Feuerwerk auf? */
    protected boolean rockets() {
        return true;
    }

    /** Ein Feuerwerk steigt auf ({@code flight}: wie hoch, 1 bis 3): an einem Mast oder in der Mitte, in den Farben des Fests. */
    public void firework(ServerLevel level, int flight) {
        RandomSource random = this.random;
        Vec3 from = this.position();
        int count = this.count();
        int i = random.nextInt(Math.max(1, count));
        if (this.pole(i)) {
            from = from.add(this.poleBase(i)).add(0.0, POLE_HEIGHT + 0.6, 0.0);
        } else {
            from = from.add((random.nextDouble() - 0.5) * 3.0, 6.0, (random.nextDouble() - 0.5) * 3.0);
        }
        Festival festival = this.festival();
        IntList colors = new IntArrayList();
        int first = random.nextInt(5);
        for (int c = 0; c < 1 + random.nextInt(3); c++) {
            colors.add(festival.pennant(first + c));
        }
        FireworkExplosion.Shape[] shapes = {FireworkExplosion.Shape.SMALL_BALL, FireworkExplosion.Shape.LARGE_BALL, FireworkExplosion.Shape.STAR,
                FireworkExplosion.Shape.BURST};
        FireworkExplosion explosion = new FireworkExplosion(shapes[random.nextInt(shapes.length)], colors, IntList.of(0xFFFFFF),
                random.nextBoolean(), random.nextInt(3) == 0);
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        rocket.set(DataComponents.FIREWORKS, new Fireworks(flight, List.of(explosion)));
        level.addFreshEntity(new FireworkRocketEntity(level, from.x, from.y, from.z, rocket));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160.0 * 160.0;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(DATA_FESTIVAL, (byte) input.getIntOr("Festival", 0));
        this.entityData.set(DATA_RADIUS, input.getFloatOr("Radius", 6.0f));
        this.entityData.set(DATA_PHASE, input.getFloatOr("Phase", 0.0f));
        this.entityData.set(DATA_COUNT, (byte) input.getIntOr("Poles", POLES));
        this.entityData.set(DATA_MASK, input.getIntOr("Mask", 0));
        this.entityData.set(DATA_HEIGHTS, input.getIntOr("Heights", 0x5555));
        this.day = input.getLongOr("Day", -1L);
        this.villageName = input.getStringOr("Village", "");
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Festival", this.entityData.get(DATA_FESTIVAL));
        output.putFloat("Radius", this.entityData.get(DATA_RADIUS));
        output.putFloat("Phase", this.entityData.get(DATA_PHASE));
        output.putInt("Poles", this.count());
        output.putInt("Mask", this.entityData.get(DATA_MASK));
        output.putInt("Heights", this.entityData.get(DATA_HEIGHTS));
        output.putLong("Day", this.day);
        output.putString("Village", this.villageName);
    }
}
