package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.lock.BarrelLocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * Das Lager der Siedlung: alle Truhen und Fässer in den Lagerhäusern und – solange es noch keins gibt, aber auch danach –
 * die Truhen und Fässer, die bis zu {@link #BANNER_RADIUS} Blöcke neben dem Stadtbanner stehen; dazu das Baustellenlager
 * rings um eine Großbaustelle. Hierher bringen die Bürger abends, was sie gesammelt haben, und hier holt der Baumeister
 * seine Baustoffe.
 */
public final class TownStorage {
    /** So weit um das Banner zählen Truhen und Fässer zum Lager. */
    public static final int BANNER_RADIUS = 4;
    /** … und so tief darunter oder hoch darüber (seit 1.0 Beta 17; vorher zählte am Hang eine Truhe drei Blöcke tiefer nicht). */
    private static final int BANNER_DEPTH = 5;

    private TownStorage() {}

    /** Alle Behälter des Lagers (nur geladene). */
    public static List<BlockPos> containers(ServerLevel level, Town town) {
        return scanAll(level, town);
    }

    private static List<BlockPos> scanAll(ServerLevel level, Town town) {
        List<BlockPos> list = new ArrayList<>();
        if (!level.dimension().equals(town.dimension())) {
            return list;
        }
        for (Town.Building building : town.buildings()) {
            if (building.type() == BuildingType.STOREHOUSE) {
                scan(level, building.bounds(), list);
            }
        }
        if (town.hasBanner()) {
            BlockPos b = town.banner();
            scan(level, new BoundingBox(b.getX() - BANNER_RADIUS, b.getY() - BANNER_DEPTH, b.getZ() - BANNER_RADIUS,
                    b.getX() + BANNER_RADIUS, b.getY() + BANNER_DEPTH, b.getZ() + BANNER_RADIUS), list);
        }
        // Baustellenlager: Truhen und Fässer rings um eine Großbaustelle (bis SITE_RING Blöcke vom Rand, nicht auf ihr)
        for (Town.Project project : town.projects()) {
            if (project.sectioned()) {
                site(level, project.bounds(), list);
            }
        }
        return list;
    }

    /** So weit um eine Großbaustelle zählen Truhen und Fässer zum Lager (dort holen die Baumeister ihre Baustoffe ab). */
    public static final int SITE_RING = 10;

    private static void site(ServerLevel level, BoundingBox site, List<BlockPos> into) {
        BoundingBox ring = new BoundingBox(site.minX() - SITE_RING, site.minY() - 4, site.minZ() - SITE_RING,
                site.maxX() + SITE_RING, site.maxY(), site.maxZ() + SITE_RING);
        for (int cx = ring.minX() >> 4; cx <= ring.maxX() >> 4; cx++) {
            for (int cz = ring.minZ() >> 4; cz <= ring.maxZ() >> 4; cz++) {
                boolean within = (cx << 4) > site.minX() && (cx << 4) + 15 < site.maxX() && (cz << 4) > site.minZ() && (cz << 4) + 15 < site.maxZ();
                if (within || !level.hasChunk(cx, cz)) {
                    continue; // ganz auf der Baustelle (oder nicht geladen)
                }
                for (java.util.Map.Entry<BlockPos, BlockEntity> e : level.getChunk(cx, cz).getBlockEntities().entrySet()) {
                    BlockPos pos = e.getKey();
                    if (ring.isInside(pos) && !site.isInside(pos) && counts(e.getValue()) && !into.contains(pos)) {
                        into.add(pos.immutable());
                    }
                }
            }
        }
    }

    /** Die Reihenfolge, in der die Behälter drankommen (immer dieselbe, gleich wie der Chunk sie auflistet). */
    private static final java.util.Comparator<BlockPos> ORDER = java.util.Comparator.<BlockPos>comparingInt(BlockPos::getZ)
            .thenComparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX);

    /**
     * Truhen und Fässer in einem Kasten. (Seit 1.0 Beta 17 aus der Liste der Behälter jedes Chunks statt Block für Block – so darf das
     * Lager öfter nachgesehen werden, ohne dass es etwas kostet.)
     */
    private static void scan(ServerLevel level, BoundingBox box, List<BlockPos> into) {
        List<BlockPos> found = new ArrayList<>();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                for (BlockPos pos : level.getChunk(cx, cz).getBlockEntitiesPos()) {
                    if (box.isInside(pos) && !into.contains(pos) && counts(level.getBlockEntity(pos))) {
                        found.add(pos.immutable());
                    }
                }
            }
        }
        found.sort(ORDER);
        into.addAll(found);
    }

    /** Eine Truhe oder ein Fass – aber keines mit Schloss (seit 1.1): Das gehört dem, der die PIN kennt, nicht der Siedlung. */
    private static boolean counts(@Nullable BlockEntity block) {
        return (block instanceof ChestBlockEntity || block instanceof BarrelBlockEntity) && !BarrelLocks.locked(block);
    }

    static @Nullable Container container(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) ? BarrelLocks.container(level.getBlockEntity(pos)) : null;
    }

    /** So viele Einheiten müssen in einer fremden Truhe liegen, damit es sich lohnt, davon zu sprechen. */
    private static final int WORTH_MENTIONING = 8;

    /**
     * Die nächste Truhe der Siedlung, in der liegt, worauf die Baustelle wartet – die aber nicht zum Lager gehört, weil sie zu weit vom Banner
     * steht ({@code null}: keine). Seit 1.0 Beta 17 weist der Baumeister darauf hin; vorher stand er ratlos da, obwohl der Spieler die
     * Baustoffe doch „in die Truhe gelegt“ hatte. Truhen in Werkstätten und Häusern zählen nicht, und in eine ungeöffnete Schatztruhe schaut
     * niemand.
     */
    public static @Nullable BlockPos stray(ServerLevel level, Town town, @Nullable Material material, net.minecraft.world.item.@Nullable Item item) {
        if (!town.hasBanner() || !level.dimension().equals(town.dimension()) || material == null && item == null) {
            return null;
        }
        BlockPos b = town.banner();
        int r = town.radius();
        List<BlockPos> chests = new ArrayList<>();
        scan(level, new BoundingBox(b.getX() - r, b.getY() - 24, b.getZ() - r, b.getX() + r, b.getY() + 24, b.getZ() + r), chests);
        chests.removeAll(containers(level, town));
        BlockPos nearest = null;
        for (BlockPos pos : chests) {
            if (nearest != null && pos.distSqr(b) >= nearest.distSqr(b) || town.buildings().stream().anyMatch(x -> x.bounds().isInside(pos))
                    || level.getBlockEntity(pos) instanceof net.minecraft.world.RandomizableContainer loot && loot.getLootTable() != null) {
                continue;
            }
            Container c = container(level, pos);
            int units = 0;
            for (int i = 0; c != null && i < c.getContainerSize(); i++) {
                ItemStack stack = c.getItem(i);
                units += item != null ? stack.is(item) ? stack.getCount() * WORTH_MENTIONING : 0 : material.units(stack) * stack.getCount();
            }
            if (units >= WORTH_MENTIONING) {
                nearest = pos;
            }
        }
        return nearest;
    }

    /** Gibt es überhaupt ein Lager? */
    public static boolean exists(ServerLevel level, Town town) {
        return !containers(level, town).isEmpty();
    }

    /** Wie viele Einheiten jedes Baustoffs im Lager liegen. */
    public static int[] counts(ServerLevel level, Town town) {
        int[] counts = new int[Material.values().length];
        for (BlockPos pos : containers(level, town)) {
            Container c = container(level, pos);
            if (c == null) {
                continue;
            }
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack stack = c.getItem(i);
                for (Material m : Material.values()) {
                    counts[m.ordinal()] += m.units(stack) * stack.getCount();
                }
            }
        }
        return counts;
    }

    /** Wie viele Stück eines Gegenstands im Lager liegen (für die kostbaren Blöcke eigener Baupläne). */
    public static int count(ServerLevel level, Town town, net.minecraft.world.item.Item item) {
        int n = 0;
        for (BlockPos pos : containers(level, town)) {
            Container c = container(level, pos);
            if (c == null) {
                continue;
            }
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack stack = c.getItem(i);
                if (stack.is(item)) {
                    n += stack.getCount();
                }
            }
        }
        return n;
    }

    /** Nimmt bis zu {@code count} Stück eines Gegenstands aus dem Lager; gibt sie zurück (leer, wenn keiner da ist). */
    public static ItemStack takeItem(ServerLevel level, Town town, net.minecraft.world.item.Item item, int count) {
        ItemStack got = ItemStack.EMPTY;
        for (BlockPos pos : containers(level, town)) {
            Container c = container(level, pos);
            if (c == null) {
                continue;
            }
            for (int i = 0; i < c.getContainerSize() && got.getCount() < count; i++) {
                ItemStack stack = c.getItem(i);
                if (stack.is(item) && (got.isEmpty() || ItemStack.isSameItemSameComponents(got, stack))) {
                    int n = Math.min(stack.getCount(), count - got.getCount());
                    if (got.isEmpty()) {
                        got = stack.copyWithCount(n);
                    } else {
                        got.grow(n);
                    }
                    stack.shrink(n);
                    c.setChanged();
                }
            }
        }
        return got;
    }

    /**
     * Nimmt Gegenstände für (mindestens) {@code units} Einheiten des Baustoffs aus dem Lager – erst Bretter und Bruchstein,
     * dann Stämme. Gibt zurück, wie viele Einheiten es wirklich waren (ein Stamm bringt vier, auch wenn nur eine fehlte).
     */
    public static int take(ServerLevel level, Town town, Material material, int units) {
        int got = 0;
        List<BlockPos> containers = containers(level, town);
        for (int pass = 1; pass <= 4 && got < units; pass++) {
            for (BlockPos pos : containers) {
                Container c = container(level, pos);
                if (c == null) {
                    continue;
                }
                for (int i = 0; i < c.getContainerSize() && got < units; i++) {
                    ItemStack stack = c.getItem(i);
                    int each = material.units(stack);
                    if (each != pass) {
                        continue;
                    }
                    int n = Math.min(stack.getCount(), (units - got + each - 1) / each);
                    stack.shrink(n);
                    got += n * each;
                    c.setChanged();
                }
            }
        }
        return got;
    }

    /** Legt einen Stapel ins Lager (in den Behälter, der ihm am nächsten steht, dann in die anderen); gibt den Rest zurück. */
    public static ItemStack store(ServerLevel level, Town town, ItemStack stack, BlockPos near) {
        return store(level, town, stack, near, null);
    }

    /** Wie {@link #store}, aber nicht in den Behälter an dieser Stelle (er wird gerade abgerissen; seit 1.0 Beta 17). */
    static ItemStack storeElsewhere(ServerLevel level, Town town, ItemStack stack, BlockPos not) {
        return store(level, town, stack, not, not);
    }

    private static ItemStack store(ServerLevel level, Town town, ItemStack stack, BlockPos near, @Nullable BlockPos not) {
        ItemStack rest = stack.copy();
        List<BlockPos> containers = containers(level, town);
        containers.sort((a, b) -> Double.compare(a.distSqr(near), b.distSqr(near)));
        for (BlockPos pos : containers) {
            if (rest.isEmpty()) {
                break;
            }
            Container c = pos.equals(not) ? null : container(level, pos);
            if (c == null) {
                continue;
            }
            rest = insert(c, rest);
            c.setChanged();
        }
        return rest;
    }

    /** Legt einen Stapel in einen Behälter (erst zu gleichen Stapeln, dann in freie Fächer); gibt den Rest zurück. */
    public static ItemStack insert(Container container, ItemStack stack) {
        ItemStack rest = stack.copy();
        for (int i = 0; i < container.getContainerSize() && !rest.isEmpty(); i++) {
            ItemStack slot = container.getItem(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, rest) && slot.getCount() < slot.getMaxStackSize()) {
                int move = Math.min(rest.getCount(), slot.getMaxStackSize() - slot.getCount());
                slot.grow(move);
                rest.shrink(move);
            }
        }
        for (int i = 0; i < container.getContainerSize() && !rest.isEmpty(); i++) {
            if (container.getItem(i).isEmpty()) {
                container.setItem(i, rest.copy());
                rest = ItemStack.EMPTY;
            }
        }
        return rest;
    }

    /** Der Behälter des Lagers, der einer Stelle am nächsten steht (oder {@code null}, wenn es kein Lager gibt). */
    public static @Nullable BlockPos nearest(ServerLevel level, Town town, BlockPos from) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : containers(level, town)) {
            double d = pos.distSqr(from);
            if (d < bestDist) {
                bestDist = d;
                best = pos;
            }
        }
        return best;
    }

    /**
     * Für Tests und Vorführungen: stellt bei {@code pos} eine Truhe auf (und, wenn eine nicht reicht, weitere nach Osten) und
     * füllt sie mit Stämmen, Bruchstein und Eisen für die angegebenen Einheiten.
     */
    public static void supply(ServerLevel level, BlockPos pos, int[] units) {
        List<ItemStack> stacks = new ArrayList<>();
        addStacks(stacks, new ItemStack(net.minecraft.world.item.Items.OAK_LOG), (units[Material.WOOD.ordinal()] + 3) / 4);
        addStacks(stacks, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE), units[Material.STONE.ordinal()]);
        addStacks(stacks, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT), units[Material.METAL.ordinal()]);
        BlockPos chest = pos;
        int slot = 27;
        Container container = null;
        for (ItemStack stack : stacks) {
            if (container == null || slot >= container.getContainerSize()) {
                level.setBlock(chest, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
                container = container(level, chest);
                chest = chest.east(2);
                slot = 0;
                if (container == null) {
                    return;
                }
            }
            container.setItem(slot++, stack);
        }
    }

    private static void addStacks(List<ItemStack> into, ItemStack item, int count) {
        while (count > 0) {
            int n = Math.min(count, item.getMaxStackSize());
            into.add(item.copyWithCount(n));
            count -= n;
        }
    }

    /** Ist im Lager noch Platz für diesen Stapel (ganz oder teilweise)? */
    public static boolean hasRoom(ServerLevel level, Town town, ItemStack stack) {
        for (BlockPos pos : containers(level, town)) {
            Container c = container(level, pos);
            if (c == null) {
                continue;
            }
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack slot = c.getItem(i);
                if (slot.isEmpty() || ItemStack.isSameItemSameComponents(slot, stack) && slot.getCount() < slot.getMaxStackSize()) {
                    return true;
                }
            }
        }
        return false;
    }
}
