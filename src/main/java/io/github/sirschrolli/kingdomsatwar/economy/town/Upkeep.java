package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.architect.BuildRules;
import io.github.sirschrolli.kingdomsatwar.architect.PlanInfo;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * Der Zustand der Gebäude einer Siedlung (seit 1.0 Beta 17). Bis dahin zählte ein Gebäude für immer: Riss man ein Haus ab oder sprengte
 * es ein Creeper weg, standen in der Siedlung weiter seine Betten in der Liste, und an seiner Stelle ließ sich nichts Neues bauen. Jetzt
 * sieht das Stadtfenster, was fehlt, der Baumeister bessert auf Befehl aus (nur, was fehlt – was der Spieler dazugestellt hat, bleibt)
 * oder reißt ab, und wovon nichts mehr steht, das zählt nicht länger zur Siedlung.
 */
public final class Upkeep {
    /** Ab so viel Schaden (Anteil der Blöcke) gilt ein Gebäude als beschädigt; ein paar Blöcke darf der Spieler umgebaut haben. */
    public static final float DAMAGED = 0.04f;
    private static final int DAMAGED_BLOCKS = 4;
    /** So lange (Ticks) gilt, was zuletzt gezählt wurde. */
    private static final long FRESH = 200;
    /** Eigene Pläne mit mehr Blöcken werden nicht nachgezählt, ausgebessert oder abgerissen (eine Burg des Dragon Architect). */
    private static final int LARGE = 6000;

    /** Wie viele der {@code total} Blöcke eines Gebäudes fehlen (gezählt zur Spielzeit {@code at}). */
    public record State(int missing, int total, long at) {
        /** Nicht geladen oder zu groß zum Nachzählen. */
        public static final State UNKNOWN = new State(0, 0, Long.MIN_VALUE);

        public float damage() {
            return this.total <= 0 ? 0.0f : this.missing / (float) this.total;
        }

        public boolean damaged() {
            return this.missing >= DAMAGED_BLOCKS && this.damage() >= DAMAGED;
        }
    }

    private record Key(UUID town, BlockPos origin) {}

    private static final Map<Key, State> STATES = new HashMap<>();
    /** Gebäude, von denen beim letzten Nachsehen nichts mehr stand (erst beim zweiten Mal zählen sie nicht mehr). */
    private static final Set<Key> GONE = new HashSet<>();

    private Upkeep() {}

    /** Was beim Ausbessern oder Abreißen herauskam (mit dem Schlüssel der Meldung im Stadtfenster). */
    public enum Result {
        REPAIR, DEMOLISH, RELEASED, WHOLE, BUSY, LIMIT, TOO_LARGE, FAR, UNKNOWN;

        public boolean good() {
            return this == REPAIR || this == DEMOLISH || this == RELEASED;
        }

        public String key() {
            return "gui.kingdomsatwar.town.upkeep." + this.name().toLowerCase(Locale.ROOT);
        }
    }

    // =====================================================================================
    // Nachsehen
    // =====================================================================================

    /** Steht hier nichts mehr (Luft, Gras, Schnee, Wasser, Feuer – oder nur ein Gerüst)? */
    private static boolean empty(BlockState now) {
        return now.isAir() || now.canBeReplaced() || now.getBlock() instanceof LiquidBlock || now.is(BlockTags.FIRE)
                || now.is(ModBlocks.BUILDER_SCAFFOLD.get());
    }

    /** Fehlt dieser Block des Plans? Was jemand durch etwas anderes ersetzt hat, fehlt nicht; Pflanzen sät der Bauer selbst. */
    private static boolean missing(BlockState plan, BlockState now) {
        return !plan.isAir() && !(plan.getBlock() instanceof VegetationBlock) && now.getBlock() != plan.getBlock() && empty(now);
    }

    /** Muss der Baumeister hier ausbessern? */
    public static boolean missing(ServerLevel level, Blueprint.Step step) {
        return missing(step.state(), level.getBlockState(step.pos()));
    }

    /**
     * Steht hier noch etwas vom Gebäude (das der Baumeister abreißt)? Bei einem fertigen Haus alles, was an der Stelle eines Blocks aus
     * dem Bauplan steht – auch, was der Spieler dort ausgetauscht hat; bei einem abgebrochenen Neubau ({@code strict}) nur, was der
     * Baumeister selbst gesetzt hat (der Hügel, den er noch nicht abgetragen hatte, bleibt).
     */
    public static boolean standing(ServerLevel level, Blueprint.Step step, boolean strict) {
        if (step.state().isAir()) {
            return false;
        }
        BlockState now = level.getBlockState(step.pos());
        return now.getBlock() == step.state().getBlock() || !strict && !empty(now) && now.getDestroySpeed(level, step.pos()) >= 0.0f;
    }

    /** Die Fingerabdrücke der Baupläne (für jede Welt dieselben). */
    private static final Map<BuildingType, int[]> PRINTS = new java.util.EnumMap<>(BuildingType.class);

    /**
     * Der Fingerabdruck eines Entwurfs: welcher Block an welcher Stelle. Er steht beim fertigen Gebäude; so merkt eine spätere Version,
     * dass das Haus nach einem anderen Plan gebaut wurde als dem, den es dort heute gibt (nie 0).
     */
    static int print(BuildingType type, int design) {
        if (type.custom()) {
            return 0;
        }
        synchronized (PRINTS) {
            int[] prints = PRINTS.computeIfAbsent(type, t -> new int[t.designs()]);
            int d = Math.floorMod(design, prints.length);
            if (prints[d] == 0) {
                int hash = 17;
                for (Blueprint.Entry e : type.blueprint(d).blocks()) {
                    // (Pflanzen und Luft zählen nicht: Sie sagen nichts darüber, ob das Haus noch dasselbe ist)
                    if (!e.state().isAir() && !(e.state().getBlock() instanceof VegetationBlock)) {
                        hash += (e.pos().getX() * 31 + e.pos().getY()) * 31 * 31 + e.pos().getZ()
                                ^ net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(e.state().getBlock()).toString().hashCode();
                    }
                }
                prints[d] = hash == 0 ? 1 : hash;
            }
            return prints[d];
        }
    }

    /** Ist der Plan zu groß, um ihn nachzuzählen, auszubessern oder abzureißen? */
    static boolean large(Town.Building building) {
        PlanInfo info = building.info();
        return building.custom().isPresent() && (info == null || info.costs().blocks() > LARGE || SiteSections.large(info));
    }

    private static boolean loaded(ServerLevel level, BoundingBox b) {
        for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++) {
            for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Wie es um ein Gebäude steht (höchstens alle zehn Sekunden neu gezählt). */
    public static State state(ServerLevel level, Town town, Town.Building building) {
        Key key = new Key(town.id(), building.origin());
        State old = STATES.get(key);
        long now = level.getGameTime();
        if (old != null && now >= old.at() && now - old.at() < FRESH) {
            return old;
        }
        if (large(building) || !level.dimension().equals(town.dimension()) || !loaded(level, building.bounds())) {
            return old != null ? old : State.UNKNOWN;
        }
        int missing = 0;
        int other = 0;
        int total = 0;
        for (Blueprint.Entry e : building.plan().blocks()) {
            if (e.state().isAir() || e.state().getBlock() instanceof VegetationBlock) {
                continue;
            }
            total++;
            BlockState there = level.getBlockState(building.world(e.pos()));
            if (missing(e.state(), there)) {
                missing++;
            } else if (there.getBlock() != e.state().getBlock()) {
                other++;
            }
        }
        // Steht das Haus nach dem heutigen Plan da? Bei Gebäuden aus älteren Versionen (ohne Fingerabdruck) sieht man es ihm an: Stehen
        // an vielen Stellen andere Blöcke, sah der Entwurf damals anders aus (oder jemand hat umgebaut) – dann fehlt ihm nichts, und
        // niemand flickt den neuen Entwurf in das alte Haus. Stimmt fast alles, wird der Fingerabdruck nachgetragen.
        if (building.custom().isEmpty()) {
            int print = print(building.type(), building.design());
            if (building.print() != print && (building.print() != 0 || other * 100 >= total * OTHER_PLAN)) {
                missing = 0;
            } else if (building.print() == 0 && missing * 100 < total * 2 && other * 100 < total * 3) {
                town.replaceBuilding(building, building.withPrint(print));
                Towns.of(level.getServer()).save(level.getServer());
            }
        }
        State state = new State(missing, total, now);
        STATES.put(key, state);
        return state;
    }

    /** Stehen an so vielen Stellen (Prozent) andere Blöcke, wurde nach einem anderen Plan gebaut. */
    private static final int OTHER_PLAN = 8;

    /** Beim nächsten Mal neu zählen. */
    static void forget(Town town, BlockPos origin) {
        Key key = new Key(town.id(), origin);
        STATES.remove(key);
        GONE.remove(key);
    }

    /**
     * Steht von diesem Gebäude praktisch nichts mehr? Gezählt wird über dem Boden, und nur, wenn dort auch sonst nichts steht – ein
     * Haus, das jemand umgebaut hat (oder das nach einem älteren Plan gebaut wurde), ist keine Ruine. Felder und andere flache Bauten
     * verschwinden nie von selbst.
     */
    static boolean gone(ServerLevel level, Town.Building building) {
        int total = 0;
        int there = 0;
        for (Blueprint.Entry e : building.plan().blocks()) {
            if (e.pos().getY() < 1 || e.state().isAir() || e.state().getBlock() instanceof VegetationBlock) {
                continue;
            }
            total++;
            if (!empty(level.getBlockState(building.world(e.pos())))) {
                there++;
            }
        }
        if (total < 24 || there * 100 >= total * 10) {
            return false;
        }
        BoundingBox b = building.bounds();
        int other = 0;
        for (BlockPos pos : BlockPos.betweenClosed(b.minX(), building.origin().getY() + 1, b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
            BlockState now = level.getBlockState(pos);
            if (!empty(now) && !now.is(BlockTags.LEAVES) && ++other * 100 >= total * 15) {
                return false;
            }
        }
        return true;
    }

    /**
     * Alle fünf Sekunden je Siedlung ein Gebäude (reihum): Steht davon nichts mehr – auch beim nächsten Nachsehen nicht –, zählt es nicht
     * länger zur Siedlung, und die Bewohner bekommen andere Betten und Werkstätten.
     */
    static void check(ServerLevel level, Town town) {
        var buildings = town.buildings();
        if (buildings.isEmpty()) {
            return;
        }
        int step = (int) Math.floorMod(level.getGameTime() / 100L, (long) buildings.size());
        Town.Building building = buildings.get(step);
        // was beim letzten Mal schon verdächtig war, kommt gleich wieder dran
        for (Town.Building b : buildings) {
            if (GONE.contains(new Key(town.id(), b.origin()))) {
                building = b;
                break;
            }
        }
        Key key = new Key(town.id(), building.origin());
        if (large(building) || town.project(building.origin()) != null || !loaded(level, building.bounds()) || !gone(level, building)) {
            GONE.remove(key);
            return;
        }
        if (GONE.add(key)) {
            return;
        }
        release(level, town, building);
        TownManager.tell(level, town, Component.translatable("message.kingdomsatwar.town.building_gone", TownManager.name(building),
                Component.literal(town.name())).withStyle(ChatFormatting.GOLD));
    }

    /** Das Gebäude gehört nicht mehr zur Siedlung: Betten und Werkstätten werden neu verteilt. */
    private static void release(ServerLevel level, Town town, Town.Building building) {
        town.removeBuilding(building);
        forget(town, building.origin());
        TownManager.assignHomes(level, town);
        Towns.of(level.getServer()).save(level.getServer());
    }

    // =====================================================================================
    // Ausbessern und abreißen
    // =====================================================================================

    /** Der Baumeister soll ein beschädigtes Gebäude ausbessern: nur, was fehlt; die Baustoffe kommen aus dem Lager, Münzen kostet es keine. */
    public static Result repair(ServerPlayer player, Town town, BlockPos origin) {
        Town.Building building = town.building(origin);
        ServerLevel level = player.level().getServer().getLevel(town.dimension());
        if (building == null || level == null || !town.mayManage(player.getUUID())) {
            return Result.UNKNOWN;
        }
        if (town.project(origin) != null) {
            return Result.BUSY;
        }
        if (large(building)) {
            return Result.TOO_LARGE;
        }
        if (!loaded(level, building.bounds())) {
            return Result.FAR;
        }
        forget(town, origin);
        if (state(level, town, building).missing() <= 0) {
            return Result.WHOLE;
        }
        if (town.projects().size() >= TownManager.MAX_PROJECTS) {
            return Result.LIMIT;
        }
        town.addProject(Town.Project.at(building, Town.Kind.REPAIR));
        Towns.of(level.getServer()).save(level.getServer());
        return Result.REPAIR;
    }

    /**
     * Der Baumeister soll ein Gebäude abreißen: Ab jetzt zählt es nicht mehr zur Siedlung. Einen riesigen eigenen Bau reißt niemand ab, und
     * auch zu einem Haus weit draußen geht niemand (das Banner ließ sich früher beliebig weit versetzen) – die gehören dann nur nicht mehr
     * dazu.
     */
    public static Result demolish(ServerPlayer player, Town town, BlockPos origin) {
        Town.Building building = town.building(origin);
        ServerLevel level = player.level().getServer().getLevel(town.dimension());
        if (building == null || level == null || !town.mayManage(player.getUUID())) {
            return Result.UNKNOWN;
        }
        if (town.project(origin) != null) {
            return Result.BUSY;
        }
        if (large(building) || TownManager.outlying(town, building.bounds())) {
            release(level, town, building);
            return Result.RELEASED;
        }
        if (town.projects().size() >= TownManager.MAX_PROJECTS) {
            return Result.LIMIT;
        }
        town.addProject(Town.Project.at(building, Town.Kind.DEMOLISH));
        release(level, town, building);
        level.playSound(null, origin, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.0f, 0.7f);
        return Result.DEMOLISH;
    }

    /**
     * Reißt einen Block ab. Was in einer Truhe lag, kommt ins Lager; unter der Erde wird zugeschüttet statt ausgehöhlt. Gibt zurück,
     * welchen Baustoff man wiederverwenden kann ({@code null}: keinen).
     */
    public static @Nullable Material tear(ServerLevel level, Town town, Town.Project project, Blueprint.Step step, boolean loud) {
        BlockPos pos = step.pos();
        BlockState now = level.getBlockState(pos);
        if (io.github.sirschrolli.kingdomsatwar.lock.BarrelLocks.locked(level.getBlockEntity(pos))) {
            return null;   // ein verschlossenes Fass bleibt stehen (seit 1.1)
        }
        if (level.getBlockEntity(pos) instanceof Container box) {
            for (int i = 0; i < box.getContainerSize(); i++) {
                ItemStack stack = box.getItem(i);
                if (!stack.isEmpty()) {
                    box.setItem(i, ItemStack.EMPTY);
                    ItemStack rest = TownStorage.storeElsewhere(level, town, stack, pos);
                    if (!rest.isEmpty()) {
                        Block.popResource(level, pos, rest);
                    }
                }
            }
        }
        if (loud) {
            level.levelEvent(2001, pos, Block.getId(now));
        }
        boolean own = now.getBlock() == step.state().getBlock();
        if (!own) {
            // hier hat der Spieler etwas anderes hingesetzt: Das gehört ihm und kommt im Ganzen ins Lager
            for (ItemStack drop : Block.getDrops(now, level, pos, level.getBlockEntity(pos))) {
                ItemStack rest = TownStorage.storeElsewhere(level, town, drop, pos);
                if (!rest.isEmpty()) {
                    Block.popResource(level, pos, rest);
                }
            }
        }
        // (ohne dass die Nachbarn es merken: Sonst fielen Türen, Laternen und Fackeln als Gegenstände herunter, bevor er sie abbaut)
        boolean below = pos.getY() < project.origin.getY();
        level.setBlock(pos, below ? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState(),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        if (!own || !project.type.costsMaterials()) {
            return null;
        }
        Item precious = project.custom == null || project.type.wonder() ? null : BuildRules.precious(step.state(), true);
        if (precious != null) {
            ItemStack rest = TownStorage.storeElsewhere(level, town, new ItemStack(precious), pos);
            if (!rest.isEmpty()) {
                Block.popResource(level, pos, rest);
            }
            return null;
        }
        return project.custom != null ? BuildRules.material(step.state()) : Blueprint.cost(step);
    }

    /**
     * Der Abriss ist fertig: Schächte und Keller werden zugeschüttet, damit niemand hineinfällt, über das Fundament wächst wieder Gras
     * (oder was ringsum liegt), und was nun in der Luft hängt – die Fackel des Spielers an der Hauswand etwa –, fällt herunter.
     */
    static void tidy(ServerLevel level, Town.Project project) {
        BoundingBox b = project.bounds();
        if (!loaded(level, b)) {
            return;
        }
        int top = project.origin.getY() - 1;
        for (BlockPos pos : BlockPos.betweenClosed(b.minX(), Math.min(b.minY(), top + 1), b.minZ(), b.maxX(), top, b.maxZ())) {
            if (empty(level.getBlockState(pos))) {
                level.setBlock(pos, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        BlockState turf = turf(level, project);
        for (Blueprint.Step step : project.plan().steps(project.origin, project.rotation)) {
            if (step.foundation() && step.pos().getY() == top) {
                BlockState ground = level.getBlockState(step.pos());
                if (ground.getBlock() == step.state().getBlock() || ground.is(Blocks.DIRT) || ground.is(Blocks.COARSE_DIRT) || ground.is(Blocks.DIRT_PATH)) {
                    level.setBlock(step.pos(), turf, Block.UPDATE_CLIENTS);
                }
            }
        }
        for (BlockPos p : BlockPos.betweenClosed(b.minX() - 1, top, b.minZ() - 1, b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1)) {
            BlockState state = level.getBlockState(p);
            if (state.isAir()) {
                continue;
            }
            BlockPos pos = p.immutable();
            if (!state.getFluidState().isEmpty()) {
                level.scheduleTick(pos, state.getFluidState().getType(), 5);
            }
            BlockState fresh = Block.updateFromNeighbourShapes(state, level, pos);
            if (fresh != state) {
                Block.updateOrDestroy(state, fresh, level, pos, Block.UPDATE_ALL);
            }
        }
    }

    /** Was rings um den Bau den Boden bedeckt: Gras – oder Sand in der Wüste. */
    private static BlockState turf(ServerLevel level, Town.Project project) {
        BlockPos before = Blueprint.world(project.origin, project.rotation, project.entranceLocal());
        for (int dy = 0; dy >= -2; dy--) {
            BlockState state = level.getBlockState(before.above(dy));
            if (state.is(BlockTags.SAND)) {
                return state;
            }
        }
        return Blocks.GRASS_BLOCK.defaultBlockState();
    }

    /** Baustoffe (Einheiten) als Gegenstände: ein Brett, ein Bruchstein, ein Eisenbarren je Einheit. */
    public static ItemStack asItem(Material material, int units) {
        return new ItemStack(switch (material) {
            case WOOD -> Items.OAK_PLANKS;
            case STONE -> Items.COBBLESTONE;
            case METAL -> Items.IRON_INGOT;
        }, units);
    }
}
