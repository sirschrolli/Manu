package io.github.sirschrolli.kingdomsatwar.entity.creature.kobold;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.EventHooks;
import org.jspecify.annotations.Nullable;

/**
 * Der Kobold (seit 3.4.2): ein kleiner Dieb aus den Höhlen. Er stiehlt, was in den Gängen leuchtet und glänzt – die Fackeln von Wand
 * und Boden, bis es dunkel ist, und offenliegendes Erz, das er mit seiner kleinen Hacke herausschlägt (zurück bleibt tauber Stein, wie
 * es die Bergleute den Kobolden immer nachgesagt haben). Was er stiehlt, steckt in seinem Sack, der mit der Beute wächst: Ein Schlag
 * schüttelt etwas heraus, und stirbt er, fällt alles heraus. Ein Kobold mit Beute verschwindet nicht von selbst – man kann ihn jagen.
 *
 * <p>Seit 1.1 rennt er immer davon (bis dahin schlich er Spielern nach und erstarrte, wenn man ihn ansah): vor jedem, der ihm nahe
 * kommt, ob der ihn sieht oder nicht, und er hört nicht auf, solange jemand in der Nähe ist. Fackeln und Erz holt er sich, wenn gerade
 * keiner da ist; die Fackel am Weg nimmt er auch im Vorbeirennen mit, und wem er dabei in die Quere kommt, dem greift er in die Tasche
 * (Fackeln, Kohle, rohes Erz). Er ist etwa so schnell wie ein rennender Spieler: Einholen kann man ihn, aber mit Mühe.
 *
 * <p>Er kämpft nicht. Fackeln, die drei Blöcke über dem Boden hängen, erreicht er nicht; Redstonefackeln lässt er stehen. Stehlen tut er
 * nur, wenn Wesen Blöcke verändern dürfen (Spielregel {@code mobGriefing}).
 *
 * <p>Seit 1.0 Beta 9 bleibt er nicht mehr: Zwanzig Sekunden nach seinem ersten Diebstahl gräbt er sich mit allem, was er hat, in den Boden
 * – dann ist die Beute fort. Bis dahin rennt er vor jedem davon; wer ihn vorher erwischt, bekommt sie zurück. Und unter Tage taucht er
 * mitunter aus dem Gestein auf, wo eben noch niemand war ({@link KoboldBurrows}) – in Höhlen wie in den Gängen, die man selbst gräbt.
 */
public class Kobold extends Monster {
    public static final byte EVENT_SNATCH = 61;
    public static final byte EVENT_HIT = 62;
    /**
     * Er taucht aus dem Boden auf, er gräbt sich ein (für die Bilder im Client). Jenseits der Ereignisse des Spiels (bis 72): 63 etwa
     * fängt der Client schon vorher ab (der Schnüffler) – das brach die Verbindung ab.
     */
    public static final byte EVENT_EMERGE = 116;
    public static final byte EVENT_BURY = 117;
    /** So lange nach seinem ersten Diebstahl gräbt er sich ein (Ticks: zwanzig Sekunden). */
    public static final int GETAWAY_TICKS = 400;
    /** So lange dauert das Auftauchen und das Eingraben (Ticks). */
    public static final int EMERGE_TICKS = 30;
    public static final int BURY_TICKS = 36;
    /** So viele Gegenstände trägt er höchstens in seinem Sack. */
    public static final int SACK_LIMIT = 32;
    /** So lange schlägt er auf ein Erz ein, bis er es heraushat (Ticks; alle zehn Ticks ein Schlag). */
    public static final int DIG_TICKS = 50;
    /** So lange rennt er nach einem Diebstahl (oder einem Schlag) davon. */
    public static final int FLEE_TICKS = 100;
    /**
     * Seit 1.1 rennt er davon, sobald er so nahe (Blöcke) jemanden sehen könnte; auf {@link #HEAR} hört er ihn auch durch den Fels. Einmal
     * aufgeschreckt, hört er erst auf, wenn alle weiter fort sind als {@link #CALM} – auch hinter der nächsten Biegung.
     */
    public static final double SCARE = 16.0;
    public static final double HEAR = 7.0;
    public static final double CALM = 20.0;
    /** Sein Lauf auf der Flucht (gegen den gewöhnlichen): mit Abstand 4,9 Blöcke je Sekunde, dicht verfolgt 5,5 (ein Spieler rennt 5,6), nach einem Schlag 6,4. */
    static final double RUN = 1.2;
    static final double DASH = 1.28;
    static final double SCURRY = 1.38;
    /** So weit sucht er nach Fackeln und Erz (waagrecht; senkrecht zwei Blöcke hinab, drei hinauf). */
    public static final int SEARCH = 8;
    /** Welche Fackel er in der Hand trägt. */
    public static final int TORCH_NONE = 0;
    public static final int TORCH_FIRE = 1;
    public static final int TORCH_SOUL = 2;
    public static final int TORCH_COPPER = 3;
    private static final EntityDataAccessor<Integer> DATA_LOOT = SynchedEntityData.defineId(Kobold.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_TORCH = SynchedEntityData.defineId(Kobold.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_DIGGING = SynchedEntityData.defineId(Kobold.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_PROWLING = SynchedEntityData.defineId(Kobold.class, EntityDataSerializers.BOOLEAN);

    /** Was er gestohlen hat. */
    private final SimpleContainer sack = new SimpleContainer(9);
    private int fleeTicks;
    private int stealCooldown;
    private int giggleIn;
    /** Ticks bis zu seinem dreckigen Lachen (nach einem Griff in fremde Taschen). */
    private int cackleIn;
    /** Ticks, bis er sich mit der Beute eingräbt (-1: Er hat noch nichts gestohlen). */
    private int getaway = -1;
    /** Er taucht auf (über 0: so viele Ticks noch) oder gräbt sich ein (unter 0: so viele Ticks schon). */
    private int burrow;
    /** Im Client: das Zugreifen (der rechte Arm schnellt vor) und die Schläge der Hacke. */
    public final AnimationState snatchAnimation = new AnimationState();
    public final AnimationState hitAnimation = new AnimationState();
    /** Im Client: das Auftauchen aus dem Boden und das Eingraben. */
    public final AnimationState emergeAnimation = new AnimationState();
    public final AnimationState buryAnimation = new AnimationState();

    public Kobold(EntityType<? extends Kobold> type, Level level) {
        super(type, level);
        this.xpReward = 5;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 14.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new BurrowGoal(this));
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // vor Feuer und Lava; ist jemand in der Nähe, weiß RunGoal besser, wohin
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.5) {
            @Override
            public boolean canUse() {
                return super.canUse() && Kobold.this.frightener() == null;
            }
        });
        this.goalSelector.addGoal(2, new RunGoal(this));
        this.goalSelector.addGoal(4, new RaidGoal(this));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LOOT, 0);
        builder.define(DATA_TORCH, (byte) TORCH_NONE);
        builder.define(DATA_DIGGING, false);
        builder.define(DATA_PROWLING, false);
    }

    // ------------------------------------------------------------------ Zustand

    /** Wie viele Gegenstände in seinem Sack stecken. */
    public int lootCount() {
        return this.entityData.get(DATA_LOOT);
    }

    /** Wie voll sein Sack ist (0..1). */
    public float lootFill() {
        return Math.min(1.0f, this.lootCount() / (float) SACK_LIMIT);
    }

    /** Welche Fackel er trägt ({@link #TORCH_NONE} …). */
    public int torchKind() {
        return this.entityData.get(DATA_TORCH);
    }

    /** Schlägt er gerade auf ein Erz ein? */
    public boolean isDigging() {
        return this.entityData.get(DATA_DIGGING);
    }

    public void setDigging(boolean digging) {
        this.entityData.set(DATA_DIGGING, digging);
    }

    /** Schleicht er sich gerade an jemanden heran (geduckt, lautlos)? */
    public boolean isProwling() {
        return this.entityData.get(DATA_PROWLING);
    }

    public void setProwling(boolean prowling) {
        this.entityData.set(DATA_PROWLING, prowling);
    }

    public SimpleContainer sack() {
        return this.sack;
    }

    /** Passt noch etwas in seinen Sack? */
    public boolean canCarry() {
        return this.lootCount() < SACK_LIMIT;
    }

    /** Steckt {@code stack} in seinen Sack; was nicht mehr hineinpasst, fällt herunter. */
    public void stash(ItemStack stack) {
        ItemStack rest = this.sack.addItem(stack);
        if (!rest.isEmpty() && this.level() instanceof ServerLevel level) {
            this.spawnAtLocation(level, rest);
        }
        this.sackChanged();
    }

    private void sackChanged() {
        int count = 0;
        int torch = TORCH_NONE;
        for (ItemStack stack : this.sack.getItems()) {
            count += stack.getCount();
            if (torch == TORCH_NONE) {
                torch = torchKind(stack);
            }
        }
        this.entityData.set(DATA_LOOT, count);
        this.entityData.set(DATA_TORCH, (byte) torch);
    }

    static int torchKind(ItemStack stack) {
        if (stack.is(Items.TORCH)) {
            return TORCH_FIRE;
        }
        if (stack.is(Items.SOUL_TORCH)) {
            return TORCH_SOUL;
        }
        return stack.is(Items.COPPER_TORCH) ? TORCH_COPPER : TORCH_NONE;
    }

    /** Darf und will er gerade stehlen (nicht auf der Flucht, nicht gleich wieder, Platz im Sack, Spielregel {@code mobGriefing})? */
    boolean mayThieve() {
        return this.stealCooldown <= 0 && this.fleeTicks <= 0 && this.burrow == 0 && this.canCarry() && this.level() instanceof ServerLevel level
                && EventHooks.canEntityGrief(level, this);
    }

    // ------------------------------------------------------------------ Auftauchen und Eingraben

    /** Hat er schon gestohlen – und läuft die Zeit, bis er sich eingräbt? */
    public boolean escaping() {
        return this.getaway >= 0;
    }

    /** Wie viele Ticks noch, bis er sich eingräbt (-1: Er hat noch nichts gestohlen). */
    public int getawayTicks() {
        return this.getaway;
    }

    /** Taucht er gerade auf oder gräbt er sich ein? */
    public boolean isBurrowing() {
        return this.burrow != 0;
    }

    /** Gräbt er sich gerade ein? */
    public boolean isBurying() {
        return this.burrow < 0;
    }

    /** Nach dem ersten Diebstahl läuft die Zeit: zwanzig Sekunden, dann ist er mit allem fort. */
    private void startGetaway() {
        if (this.getaway < 0) {
            this.getaway = GETAWAY_TICKS;
        }
    }

    /** Er gräbt sich in {@code ticks} Ticks ein (für Vorführungen; 0: sobald er Boden unter den Füßen hat). */
    public void escapeIn(int ticks) {
        this.getaway = Math.max(0, ticks);
    }

    /** Er taucht aus dem Boden auf (frisch erschienen; anderthalb Sekunden). */
    public void emerge() {
        this.burrow = EMERGE_TICKS;
        this.getNavigation().stop();
        if (this.level() instanceof ServerLevel level) {
            level.broadcastEntityEvent(this, EVENT_EMERGE);
            this.playSound(ModSounds.KOBOLD_DIG.get(), 1.0f, 0.8f);
        }
    }

    /** Er gräbt sich ein – dreckig lachend: noch knapp zwei Sekunden, in denen man ihn erwischen kann. */
    private void startBury(ServerLevel level) {
        this.burrow = -1;
        this.getNavigation().stop();
        level.broadcastEntityEvent(this, EVENT_BURY);
        this.playSound(ModSounds.KOBOLD_CACKLE.get(), 1.0f, 1.0f);
    }

    /** Was beim Graben aufstiebt: Brocken des Bodens, auf dem er steht. */
    private void dirt(ServerLevel level, int count) {
        BlockState floor = level.getBlockState(this.blockPosition().below());
        if (floor.isAir()) {
            floor = Blocks.STONE.defaultBlockState();
        }
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, floor),
                this.getX(), this.getY() + 0.1, this.getZ(), count, 0.22, 0.05, 0.22, 0.15);
    }

    private void burrowTick(ServerLevel level) {
        if (this.burrow > 0) {
            this.burrow--;
            if (this.burrow % 3 == 0) {
                this.dirt(level, 5);
            }
            if (this.burrow % 8 == 0) {
                this.playSound(ModSounds.KOBOLD_DIG.get(), 0.8f, 0.85f + this.random.nextFloat() * 0.2f);
            }
            if (this.burrow == 0) {
                this.giggleIn = 4;
            }
            return;
        }
        this.burrow--;
        if (-this.burrow % 3 == 0) {
            this.dirt(level, 6);
        }
        if (-this.burrow % 7 == 0) {
            this.playSound(ModSounds.KOBOLD_DIG.get(), 0.9f, 0.8f + this.random.nextFloat() * 0.2f);
        }
        if (-this.burrow >= BURY_TICKS) {
            this.vanish(level);
        }
    }

    /** Fort ist er – und mit ihm alles in seinem Sack (ohne Meldung: man hört nur noch das Loch zufallen). */
    private void vanish(ServerLevel level) {
        this.dirt(level, 14);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), net.minecraft.sounds.SoundEvents.ROOTED_DIRT_BREAK,
                net.minecraft.sounds.SoundSource.HOSTILE, 0.8f, 0.8f);
        this.sack.clearContent();
        this.sackChanged();
        this.discard();
    }

    // ------------------------------------------------------------------ Flucht

    /** Vor wem er davonläuft: seit 1.1 vor jedem lebenden Spieler im Überlebens- oder Abenteuermodus, ob der ihn ansieht oder nicht. */
    public boolean shuns(Player player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    /** Der nächste Spieler im Umkreis {@code range}, vor dem er davonläuft ({@code null}: Die Luft ist rein). */
    @Nullable Player hunter(double range) {
        return this.level().getNearestPlayer(this.getX(), this.getY(), this.getZ(), range, e -> e instanceof Player p && this.shuns(p));
    }

    /**
     * Wer ihn gerade aufschreckt: der nächste Spieler, den er hört oder der freie Sicht zu ihm hat (nicht der im Gang nebenan, zehn Blöcke
     * Fels weiter – dann aber vielleicht dessen Freund, der ein Stück dahinter um die Ecke kommt).
     */
    @Nullable Player frightener() {
        Player nearest = null;
        double best = SCARE * SCARE;
        for (Player player : this.level().players()) {
            double distance = this.distanceToSqr(player);
            if (distance < best && this.shuns(player) && (distance < HEAR * HEAR || this.hasLineOfSight(player))) {
                nearest = player;
                best = distance;
            }
        }
        return nearest;
    }

    /** Was am Weg liegt, nimmt er im Vorbeirennen mit: die Fackel in Reichweite – und wem er in die Quere kommt, dem greift er in die Tasche. */
    private void grab(ServerLevel level, Player hunter) {
        if (this.stealCooldown > 0 || this.burrow != 0 || !this.canCarry() || !EventHooks.canEntityGrief(level, this)) {
            return;
        }
        double dx = hunter.getX() - this.getX();
        double dz = hunter.getZ() - this.getZ();
        if (!this.escaping() && dx * dx + dz * dz < 1.5 * 1.5 && Math.abs(hunter.getY() - this.getY()) < 1.5 && this.canRob(hunter)) {
            this.rob(level, hunter);
            return;
        }
        if (this.tickCount % 4 == 0) {
            for (BlockPos pos : BlockPos.betweenClosed(this.blockPosition().offset(-1, -1, -1), this.blockPosition().offset(1, 2, 1))) {
                BlockState state = level.getBlockState(pos);
                if (isTorch(state) && this.canReach(pos)) {
                    this.takeTorch(level, pos.immutable(), state);
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ Taschendiebstahl

    static boolean isLoot(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModTags.Items.KOBOLD_LOOT);
    }

    /** Kann er {@code player} bestehlen (im Überlebens- oder Abenteuermodus, mit etwas, das ihn lockt)? */
    public boolean canRob(Player player) {
        if (!player.isAlive() || player.isCreative() || player.isSpectator() || !this.canCarry()) {
            return false;
        }
        Inventory inventory = player.getInventory();
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            if (isLoot(inventory.getItem(i))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Er greift {@code player} in die Tasche: ein paar Fackeln oder ein, zwei Stück Kohle oder Erz, zwickt dabei (ein halbes Herz) –
     * und rennt dreckig lachend davon.
     */
    public void rob(ServerLevel level, Player player) {
        Inventory inventory = player.getInventory();
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            if (isLoot(inventory.getItem(i))) {
                slots.add(i);
            }
        }
        if (slots.isEmpty()) {
            return;
        }
        int slot = slots.get(this.random.nextInt(slots.size()));
        ItemStack from = inventory.getItem(slot);
        int want = torchKind(from) != TORCH_NONE ? 2 + this.random.nextInt(5) : 1 + this.random.nextInt(3);
        int amount = Math.min(want, Math.min(from.getCount(), SACK_LIMIT - this.lootCount()));
        if (amount <= 0) {
            return;
        }
        ItemStack taken = inventory.removeItem(slot, amount);
        if (taken.isEmpty()) {
            return;
        }
        this.stash(taken);
        this.snatch(level);
        // keine Meldung: Er zwickt (immer ein halbes Herz) und lacht dreckig, statt zu kichern
        player.hurtServer(level, this.pinch(level), PINCH);
        this.giggleIn = 0;
        this.cackleIn = 5;
        this.fleeTicks = FLEE_TICKS;
        this.stealCooldown = 300 + this.random.nextInt(300);
        this.startGetaway();
    }

    /** So viel zwickt er beim Griff in die Tasche: ein halbes Herz. */
    public static final float PINCH = 1.0f;

    private DamageSource pinch(ServerLevel level) {
        return new DamageSource(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getOrThrow(io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes.KOBOLD_PINCH), this);
    }

    /** Er greift zu (der Arm schnellt vor), es klimpert – und gleich darauf kichert er. */
    private void snatch(ServerLevel level) {
        level.broadcastEntityEvent(this, EVENT_SNATCH);
        this.playSound(ModSounds.KOBOLD_SNATCH.get(), 1.0f, 0.95f + this.random.nextFloat() * 0.1f);
        this.giggleIn = 12;
    }

    // ------------------------------------------------------------------ Fackeln und Erz

    static boolean isTorch(BlockState state) {
        return state.is(ModTags.Blocks.KOBOLD_TORCHES);
    }

    static boolean isOre(BlockState state) {
        return state.is(Tags.Blocks.ORES);
    }

    private boolean exposed(BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (this.level().getBlockState(pos.relative(direction)).isAir()) {
                return true;
            }
        }
        return false;
    }

    /** Ist bei {@code pos} etwas zu holen: eine Fackel oder offenliegendes Erz (nicht das, auf dem er steht)? */
    public boolean isPrize(BlockPos pos) {
        BlockState state = this.level().getBlockState(pos);
        if (isTorch(state)) {
            return true;
        }
        return isOre(state) && this.exposed(pos) && !pos.equals(this.blockPosition().below());
    }

    /** Kommt er von hier aus an {@code pos} heran (eine Fackel hoch an der Wand nicht)? */
    public boolean canReach(BlockPos pos) {
        double dx = pos.getX() + 0.5 - this.getX();
        double dz = pos.getZ() + 0.5 - this.getZ();
        double dy = pos.getY() + 0.5 - this.getY();
        return dx * dx + dz * dz < 1.7 * 1.7 && dy > -1.2 && dy < 2.6;
    }

    private static boolean reachableFrom(BlockPos stand, BlockPos target) {
        int dy = target.getY() - stand.getY();
        return Math.abs(target.getX() - stand.getX()) <= 1 && Math.abs(target.getZ() - stand.getZ()) <= 1 && dy >= -1 && dy <= 2;
    }

    /** Die nächste Fackel oder das nächste offenliegende Erz in seiner Nähe, zu dem er hinkommt (oder nichts). */
    public @Nullable BlockPos findPrize() {
        BlockPos home = this.blockPosition();
        List<BlockPos> found = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dy = -2; dy <= 3; dy++) {
            for (int dx = -SEARCH; dx <= SEARCH; dx++) {
                for (int dz = -SEARCH; dz <= SEARCH; dz++) {
                    cursor.setWithOffset(home, dx, dy, dz);
                    if (this.isPrize(cursor)) {
                        found.add(cursor.immutable());
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(pos -> pos.distSqr(home)));
        for (int i = 0; i < Math.min(3, found.size()); i++) {
            BlockPos pos = found.get(i);
            if (this.canReach(pos)) {
                return pos;
            }
            Path path = this.getNavigation().createPath(pos, 1);
            Node end = path == null ? null : path.getEndNode();
            if (end != null && reachableFrom(end.asBlockPos(), pos)) {
                return pos;
            }
        }
        return null;
    }

    /** Er nimmt die Fackel bei {@code pos} weg und steckt sie ein. */
    public void takeTorch(ServerLevel level, BlockPos pos, BlockState state) {
        ItemStack stack = new ItemStack(state.getBlock().asItem());
        level.removeBlock(pos, false);
        level.gameEvent(GameEvent.BLOCK_DESTROY, pos, GameEvent.Context.of(this, state));
        if (!stack.isEmpty()) {
            this.stash(stack);
        }
        this.snatch(level);
        this.stealCooldown = 40 + this.random.nextInt(60);
        this.startGetaway();
    }

    /** Das Erz bei {@code pos} ist heraus: Was es hergibt, kommt in den Sack, zurück bleibt tauber Stein. */
    public void mineOre(ServerLevel level, BlockPos pos, BlockState state) {
        List<ItemStack> drops = Block.getDrops(state, level, pos, null, this, ItemStack.EMPTY);
        level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, pos, Block.getId(state));
        level.setBlock(pos, rock(state), Block.UPDATE_ALL);
        level.gameEvent(GameEvent.BLOCK_DESTROY, pos, GameEvent.Context.of(this, state));
        drops.forEach(this::stash);
        this.giggleIn = 8;
        this.stealCooldown = 60 + this.random.nextInt(80);
        this.startGetaway();
    }

    /** Der taube Stein, der vom Erz bleibt: Tiefenschiefer, Netherrack oder Stein. */
    static BlockState rock(BlockState ore) {
        if (ore.is(Tags.Blocks.ORES_IN_GROUND_DEEPSLATE)) {
            return Blocks.DEEPSLATE.defaultBlockState();
        }
        if (ore.is(Tags.Blocks.ORES_IN_GROUND_NETHERRACK)) {
            return Blocks.NETHERRACK.defaultBlockState();
        }
        return Blocks.STONE.defaultBlockState();
    }

    // ------------------------------------------------------------------ Takt

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.burrow != 0 && this.isAlive()) {
            this.burrowTick(level);
        } else if (this.getaway > 0) {
            this.getaway--;
        } else if (this.getaway == 0 && this.isAlive() && this.onGround() && !this.isInWater() && !this.isPassenger()) {
            // die Zeit ist um: Er gräbt sich mit der Beute ein (in der Luft und im Wasser erst, wenn er wieder Boden hat)
            this.startBury(level);
        }
        if (this.fleeTicks > 0) {
            this.fleeTicks--;
        }
        if (this.stealCooldown > 0) {
            this.stealCooldown--;
        }
        if (this.giggleIn > 0 && --this.giggleIn == 0 && this.isAlive()) {
            this.playSound(ModSounds.KOBOLD_GIGGLE.get(), 1.0f, 0.95f + this.random.nextFloat() * 0.15f);
        }
        if (this.cackleIn > 0 && --this.cackleIn == 0 && this.isAlive()) {
            this.playSound(ModSounds.KOBOLD_CACKLE.get(), 1.1f, 0.95f + this.random.nextFloat() * 0.1f);
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_SNATCH) {
            this.snatchAnimation.start(this.tickCount);
        } else if (id == EVENT_HIT) {
            this.hitAnimation.start(this.tickCount);
        } else if (id == EVENT_EMERGE) {
            this.buryAnimation.stop();
            this.emergeAnimation.start(this.tickCount);
        } else if (id == EVENT_BURY) {
            this.emergeAnimation.stop();
            this.buryAnimation.start(this.tickCount);
        } else {
            super.handleEntityEvent(id);
        }
    }

    // ------------------------------------------------------------------ Schläge und Tod

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && this.isAlive()) {
            this.fleeTicks = FLEE_TICKS;
            if (source.getEntity() instanceof Player && this.random.nextBoolean()) {
                this.spill(level);
            }
        }
        return hurt;
    }

    /** Ein Schlag schüttelt etwas aus seinem Sack (die Hälfte von einem Häufchen). */
    private void spill(ServerLevel level) {
        List<Integer> full = new ArrayList<>();
        for (int i = 0; i < this.sack.getContainerSize(); i++) {
            if (!this.sack.getItem(i).isEmpty()) {
                full.add(i);
            }
        }
        if (full.isEmpty()) {
            return;
        }
        int slot = full.get(this.random.nextInt(full.size()));
        ItemStack part = this.sack.removeItem(slot, Math.max(1, this.sack.getItem(slot).getCount() / 2));
        this.spawnAtLocation(level, part);
        this.sackChanged();
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        Containers.dropContents(level, this, this.sack);
        this.sack.clearContent();
        this.sackChanged();
    }

    /** Mit Beute im Sack verschwindet er nicht von selbst. */
    @Override
    public boolean requiresCustomPersistence() {
        return super.requiresCustomPersistence() || this.lootCount() > 0;
    }

    // ------------------------------------------------------------------ Spawnregeln

    /** Tief und dunkel, ohne Himmel darüber – und nie mehr als drei in der Gegend. (Seit 1.1 öfter: vorher nur unter 40 und nur jedes zweite Mal.) */
    public static boolean checkKoboldSpawnRules(EntityType<? extends Monster> type, ServerLevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random) {
        if (EntitySpawnReason.isSpawner(reason)) {
            return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
        }
        return pos.getY() <= KoboldBurrows.DEPTH && !level.canSeeSky(pos)
                && level.getEntitiesOfClass(Kobold.class, new AABB(pos).inflate(48.0)).size() < 3
                && Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    // ------------------------------------------------------------------ Klänge

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isProwling() ? null : ModSounds.KOBOLD_AMBIENT.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.KOBOLD_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.KOBOLD_DEATH.get();
    }

    /** Barfuß tappt er leise; wenn er sich anschleicht, hört man ihn gar nicht. */
    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (!this.isProwling()) {
            this.playSound(ModSounds.KOBOLD_STEP.get(), 0.4f, 1.0f + this.random.nextFloat() * 0.2f);
        }
    }

    /** Schleicht er sich an, macht er weder Schritte noch Erschütterungen (kein Sculk hört ihn). */
    @Override
    protected net.minecraft.world.entity.Entity.MovementEmission getMovementEmission() {
        return this.isProwling() ? net.minecraft.world.entity.Entity.MovementEmission.NONE : super.getMovementEmission();
    }

    // ------------------------------------------------------------------ Speichern

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        ContainerHelper.saveAllItems(output.child("Sack"), this.sack.getItems());
        // gräbt er sich gerade ein, ist er nach dem Laden gleich wieder dabei
        output.putInt("Getaway", this.burrow < 0 ? 0 : this.getaway);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.sack.clearContent();
        input.child("Sack").ifPresent(sack -> ContainerHelper.loadAllItems(sack, this.sack.getItems()));
        this.sackChanged();
        // ältere Kobolde mit Beute (vor 1.0 Beta 9) bekommen ihre zwanzig Sekunden ab jetzt
        this.getaway = input.getIntOr("Getaway", this.lootCount() > 0 ? GETAWAY_TICKS : -1);
    }

    // ------------------------------------------------------------------ Ziele

    /**
     * Seit 1.1: Er rennt vor jedem davon, der ihm nahe kommt, und hört nicht auf, solange jemand in der Nähe ist. Von mehreren Wegen nimmt
     * er den, der am weitesten fort und nicht am Verfolger vorbeiführt; in der Sackgasse bleibt nur der an ihm vorbei.
     */
    static final class RunGoal extends Goal {
        /**
         * Die Richtungen, in die er zu entkommen sucht (gegen die geradewegs fort vom Verfolger). Sie dürfen mitten in den Fels zeigen: Der Weg
         * führt dann so nahe heran, wie es geht. Nur gewürfelte Stellen reichten nicht – im schmalen Gang trifft Minecraft fast nie eine, auf
         * der man stehen kann, und er blieb stehen.
         */
        private static final double[] TURNS = {0.0, 0.9, -0.9, 1.8, -1.8};
        private static final double AWAY = 16.0;
        private final Kobold kobold;
        private @Nullable Player hunter;
        private int think;

        RunGoal(Kobold kobold) {
            this.kobold = kobold;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            this.hunter = this.kobold.isBurrowing() ? null : this.kobold.frightener();
            return this.hunter != null;
        }

        @Override
        public boolean canContinueToUse() {
            Player seen = this.kobold.isBurrowing() ? null : this.kobold.frightener();
            this.hunter = seen != null || this.kobold.isBurrowing() ? seen : this.kobold.hunter(CALM);
            return this.hunter != null;
        }

        @Override
        public void start() {
            this.think = 0;
        }

        @Override
        public void stop() {
            this.hunter = null;
            this.kobold.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Player hunter = this.hunter;
            if (hunter == null || !(this.kobold.level() instanceof ServerLevel level)) {
                return;
            }
            this.kobold.grab(level, hunter);
            double speed = this.kobold.fleeTicks > 0 ? SCURRY : this.kobold.distanceToSqr(hunter) < 8.0 * 8.0 ? DASH : RUN;
            if (--this.think <= 0 && (this.kobold.getNavigation().isDone() || this.intoHisArms(hunter))) {
                this.think = 5;
                Path path = this.escape(hunter);
                if (path != null) {
                    this.kobold.getNavigation().moveTo(path, speed);
                }
            }
            this.kobold.getNavigation().setSpeedModifier(speed);
            if (this.kobold.giggleIn <= 0 && this.kobold.random.nextInt(200) == 0) {
                this.kobold.giggleIn = 1;       // im Rennen kichert er
            }
        }

        /** Führt der Weg, auf dem er gerade ist, dem Verfolger geradewegs in die Arme? */
        private boolean intoHisArms(Player hunter) {
            Path path = this.kobold.getNavigation().getPath();
            if (path == null || path.isDone()) {
                return true;
            }
            double now = this.kobold.distanceToSqr(hunter);
            int ahead = Math.min(path.getNodeCount() - 1, path.getNextNodeIndex() + 3);
            return now < 10.0 * 10.0 && path.getNodePos(ahead).distToCenterSqr(hunter.position()) < now * 0.8;
        }

        private @Nullable Path escape(Player hunter) {
            Vec3 danger = hunter.position();
            Vec3 here = this.kobold.position();
            double away = Math.atan2(here.z - danger.z, here.x - danger.x);
            List<BlockPos> goals = new ArrayList<>();
            for (double turn : TURNS) {
                double angle = away + turn + (this.kobold.random.nextDouble() - 0.5) * 0.6;
                goals.add(BlockPos.containing(here.x + Math.cos(angle) * AWAY, here.y, here.z + Math.sin(angle) * AWAY));
            }
            for (Vec3 rolled : new Vec3[] {DefaultRandomPos.getPosAway(this.kobold, 16, 7, danger), DefaultRandomPos.getPos(this.kobold, 16, 7)}) {
                if (rolled != null) {
                    goals.add(BlockPos.containing(rolled));
                }
            }
            Path best = null;
            double score = Double.NEGATIVE_INFINITY;
            for (BlockPos goal : goals) {
                // (über die Menge: createPath mit einem einzelnen Ziel schöbe eines im Fels hinauf bis zur nächsten Höhle)
                Path path = this.kobold.getNavigation().createPath(Set.of(goal), 0);
                if (path == null || path.getNodeCount() < 2) {
                    continue;
                }
                double closest = Double.MAX_VALUE;
                for (int n = 1; n < path.getNodeCount(); n++) {
                    closest = Math.min(closest, path.getNodePos(n).distToCenterSqr(danger));
                }
                double end = Math.sqrt(path.getNodePos(path.getNodeCount() - 1).distToCenterSqr(danger));
                double value = end + Math.min(Math.sqrt(closest), 8.0);
                if (value > score) {
                    score = value;
                    best = path;
                }
            }
            return best;
        }
    }

    /** Solange er auftaucht oder sich eingräbt, steht er still über seinem Loch. */
    static final class BurrowGoal extends Goal {
        private final Kobold kobold;

        BurrowGoal(Kobold kobold) {
            this.kobold = kobold;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return this.kobold.isBurrowing();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.kobold.getNavigation().stop();
            Vec3 motion = this.kobold.getDeltaMovement();
            this.kobold.setDeltaMovement(0.0, Math.min(0.0, motion.y), 0.0);
        }
    }

    /** Er holt sich Fackeln von Wand und Boden und schlägt offenliegendes Erz heraus. */
    static final class RaidGoal extends Goal {
        private static final int GIVE_UP = 400;
        private final Kobold kobold;
        private @Nullable BlockPos target;
        private int ticks;
        private int dig;
        private int repath;
        private int pause;

        RaidGoal(Kobold kobold) {
            this.kobold = kobold;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.pause > 0) {
                this.pause--;
                return false;
            }
            if (!this.kobold.mayThieve() || this.kobold.getRandom().nextInt(reducedTickDelay(10)) != 0) {
                return false;
            }
            this.target = this.kobold.findPrize();
            if (this.target == null) {
                this.pause = reducedTickDelay(60);
                return false;
            }
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return this.target != null && this.ticks < GIVE_UP && this.kobold.mayThieve() && this.kobold.isPrize(this.target);
        }

        @Override
        public void start() {
            this.ticks = 0;
            this.dig = 0;
            this.repath = 0;
        }

        @Override
        public void stop() {
            if (this.target != null) {
                this.kobold.level().destroyBlockProgress(this.kobold.getId(), this.target, -1);
            }
            if (this.ticks >= GIVE_UP) {
                this.pause = reducedTickDelay(200);
            }
            this.kobold.setDigging(false);
            this.kobold.getNavigation().stop();
            this.target = null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            BlockPos target = this.target;
            if (target == null || !(this.kobold.level() instanceof ServerLevel level)) {
                return;
            }
            this.ticks++;
            Vec3 center = Vec3.atCenterOf(target);
            this.kobold.getLookControl().setLookAt(center.x, center.y, center.z);
            if (!this.kobold.canReach(target)) {
                this.kobold.setDigging(false);
                if (--this.repath <= 0) {
                    this.repath = 10;
                    Path path = this.kobold.getNavigation().createPath(target, 1);
                    if (path == null) {
                        this.ticks = GIVE_UP;                   // nicht zu erreichen
                        return;
                    }
                    this.kobold.getNavigation().moveTo(path, 1.0);
                }
                return;
            }
            this.kobold.getNavigation().stop();
            BlockState state = level.getBlockState(target);
            if (isTorch(state)) {
                this.kobold.takeTorch(level, target, state);
                this.target = null;
                return;
            }
            // das Erz: alle zehn Ticks ein Schlag mit der Hacke, bis es heraus ist
            this.kobold.setDigging(true);
            if (this.dig % 10 == 0) {
                Direction face = Direction.getApproximateNearest(this.kobold.getX() - center.x, this.kobold.getEyeY() - center.y,
                        this.kobold.getZ() - center.z);
                level.broadcastEntityEvent(this.kobold, EVENT_HIT);
                level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_PROGRESS, target, face.ordinal());
                this.kobold.playSound(ModSounds.KOBOLD_DIG.get(), 0.8f, 0.9f + this.kobold.getRandom().nextFloat() * 0.2f);
            }
            this.dig++;
            level.destroyBlockProgress(this.kobold.getId(), target, Math.min(9, this.dig * 10 / DIG_TICKS));
            if (this.dig >= DIG_TICKS) {
                level.destroyBlockProgress(this.kobold.getId(), target, -1);
                this.kobold.mineOre(level, target, state);
                this.target = null;
            }
        }
    }
}
