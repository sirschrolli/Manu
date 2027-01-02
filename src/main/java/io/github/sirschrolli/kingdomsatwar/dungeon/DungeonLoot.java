package io.github.sirschrolli.kingdomsatwar.dungeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Sterben im Dungeon (seit 3.2.5): Was man dort aus den Truhen geholt hat (es trägt das Zeichen {@link Dungeons#DUNGEON_LOOT}), ist
 * ganz verloren; von dem, was man mitgebracht hat, die Hälfte – Stapel werden halbiert, bei Einzelstücken (Waffen, Rüstung, Werkzeug)
 * entscheidet für jedes das Los. Den Rest behält man: Er liegt nicht im Dungeon herum, sondern ist wieder im Gepäck, wenn man vor dem
 * Schlund des Dungeons erwacht. Wer den Dungeon lebend verlässt, dem gehört die Beute ({@link #claim}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonLoot {
    /** Ein Platz im Gepäck und was darin bleibt. */
    public record Slot(int slot, ItemStack stack) {
        public static final Codec<Slot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("slot").forGetter(Slot::slot),
                ItemStack.CODEC.fieldOf("stack").forGetter(Slot::stack)
        ).apply(instance, Slot::new));
    }

    /** Was ein Spieler nach dem Tod im Dungeon mit der Nummer {@code dungeon} behält (bis er wieder erwacht). */
    public record Keep(int dungeon, List<Slot> items) {
        public static final Keep EMPTY = new Keep(-1, List.of());
        public static final Codec<Keep> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("dungeon", -1).forGetter(Keep::dungeon),
                Slot.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(Keep::items)
        ).apply(instance, Keep::new));

        public boolean empty() {
            return this.dungeon < 0;
        }
    }

    private DungeonLoot() {}

    /** Wie tief Behälter in Behältern durchsucht werden (ein Bündel in einer Kiste in einem Rucksack …). */
    private static final int NESTING = 4;

    /** Ist das Beute aus einer Truhe des Dungeons? */
    public static boolean marked(ItemStack stack) {
        return stack.has(Dungeons.DUNGEON_LOOT.get());
    }

    /** Zeichnet einen Stapel als Beute aus dem Dungeon. */
    public static void mark(ItemStack stack) {
        if (!stack.isEmpty()) {
            stack.set(Dungeons.DUNGEON_LOOT.get(), Unit.INSTANCE);
        }
    }

    /**
     * Beute bleibt Beute (seit 3.2.7): Was aus gezeichneter Beute hergestellt wird (im Feld des Inventars wie an der Werkbank),
     * trägt ebenfalls das Zeichen. Gibt {@code result} zurück.
     */
    public static ItemStack crafted(Container grid, ItemStack result) {
        if (result.isEmpty() || marked(result)) {
            return result;
        }
        for (int k = 0; k < grid.getContainerSize(); k++) {
            if (marked(grid.getItem(k))) {
                mark(result);
                break;
            }
        }
        return result;
    }

    /**
     * Lebend hinaus: Die Beute gehört dem Spieler (das Zeichen verschwindet) – seit 3.2.7 auch in Rucksäcken, Bündeln und Kisten, im
     * Rucksack auf dem Rücken und an dem, was er trägt. Gibt zurück, ob er Beute aus dem Dungeon trug.
     */
    public static boolean claim(ServerPlayer player) {
        // ein offener Rucksack schreibt seinen Inhalt zurück, was in der Werkbank oder an der Maus hängt, kommt ins Gepäck
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }
        boolean any = false;
        Inventory inventory = player.getInventory();
        for (int k = 0; k < inventory.getContainerSize(); k++) {
            any |= unmark(inventory.getItem(k));
        }
        any |= unmark(player.containerMenu.getCarried());
        for (net.minecraft.world.inventory.Slot slot : player.inventoryMenu.getInputGridSlots()) {
            any |= unmark(slot.getItem());
        }
        Worn worn = WornAccessories.of(player);
        Worn after = worn;
        for (int k = 0; k < AccessorySlot.SIZE; k++) {
            ItemStack copy = worn.get(k).copy();
            if (unmark(copy)) {
                after = after.with(k, copy);
            }
        }
        if (after != worn) {
            WornAccessories.set(player, after);
            any = true;
        }
        return any;
    }

    /** Nimmt dem Stapel das Zeichen – und allem, was darin liegt (Rucksack, Kiste, Bündel). Gibt zurück, ob etwas gezeichnet war. */
    public static boolean unmark(ItemStack stack) {
        boolean any = marked(stack);
        if (any) {
            stack.remove(Dungeons.DUNGEON_LOOT.get());
        }
        return inside(stack, true, 0) | any;
    }

    /**
     * Wirft die gezeichnete Beute aus einem Behälter (Rucksack, Kiste, Bündel) – mit dem Tod ist sie fort; was Grabesruhe trägt, bleibt.
     * Gibt zurück, ob etwas fort ist.
     */
    public static boolean purge(ItemStack stack) {
        return inside(stack, false, 0);
    }

    /** Der Inhalt eines Behälters: {@code keep} nimmt der Beute nur das Zeichen, sonst fliegt sie hinaus (auch verschachtelt). */
    private static boolean inside(ItemStack stack, boolean keep, int depth) {
        if (stack.isEmpty() || depth > NESTING) {
            return false;
        }
        boolean changed = false;
        ItemContainerContents box = stack.get(DataComponents.CONTAINER);
        if (box != null && box.size() > 0) {
            List<ItemStack> items = box.itemCopies().collect(Collectors.toCollection(ArrayList::new));
            if (rework(items, keep, depth)) {
                stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
                changed = true;
            }
        }
        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && !bundle.isEmpty()) {
            List<ItemStack> items = bundle.itemCopies().collect(Collectors.toCollection(ArrayList::new));
            if (rework(items, keep, depth)) {
                List<ItemStackTemplate> rest = new ArrayList<>();
                for (ItemStack item : items) {
                    if (!item.isEmpty()) {
                        rest.add(ItemStackTemplate.fromNonEmptyStack(item));
                    }
                }
                stack.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(rest));
                changed = true;
            }
        }
        return changed;
    }

    private static boolean rework(List<ItemStack> items, boolean keep, int depth) {
        boolean any = false;
        for (int i = 0; i < items.size(); i++) {
            ItemStack item = items.get(i);
            if (item.isEmpty()) {
                continue;
            }
            if (marked(item)) {
                if (keep) {
                    item.remove(Dungeons.DUNGEON_LOOT.get());
                    any = true;
                } else if (!SpoilsEvents.graveRest(item)) {
                    items.set(i, ItemStack.EMPTY);
                    any = true;
                    continue;
                }
            }
            any |= inside(item, keep, depth + 1);
        }
        return any;
    }

    /**
     * Die Abrechnung beim Tod: Beute fort, vom Mitgebrachten die Hälfte ({@code mercy}: nichts davon). Gibt zurück, was bleibt, und
     * leert das Gepäck (damit nichts im Dungeon liegen bleibt). Seit 3.2.7 ist die Beute auch aus Rucksäcken, Bündeln und Kisten fort,
     * aus dem Rucksack auf dem Rücken und von dem, was der Spieler trägt.
     */
    public static List<Slot> settle(ServerPlayer player, RandomSource random, boolean mercy) {
        return settle(player, random, mercy, false);
    }

    /** Wie {@link #settle(ServerPlayer, RandomSource, boolean)}; {@code greedy} (seit 3.2.10, Gieriger Tod): auch vom Mitgebrachten nichts. */
    public static List<Slot> settle(ServerPlayer player, RandomSource random, boolean mercy, boolean greedy) {
        // ein offener Rucksack zuerst zu (er schriebe sonst später, was er noch weiß, in den Rucksack zurück)
        if (player.containerMenu instanceof io.github.sirschrolli.kingdomsatwar.backpack.BackpackMenu) {
            player.closeContainer();
        }
        Inventory inventory = player.getInventory();
        List<Slot> kept = new ArrayList<>();
        for (int k = 0; k < inventory.getContainerSize(); k++) {
            ItemStack stack = inventory.getItem(k);
            if (stack.isEmpty()) {
                continue;
            }
            inventory.setItem(k, ItemStack.EMPTY);
            // Grabesruhe (seit 3.2.5, ein Buch der Tiefe): bleibt ganz – auch Beute aus den Truhen
            if (SpoilsEvents.graveRest(stack)) {
                kept.add(new Slot(k, stack));
                continue;
            }
            if (marked(stack) || greedy) {
                continue;
            }
            purge(stack);
            if (mercy) {
                kept.add(new Slot(k, stack));
            } else if (stack.getCount() > 1) {
                stack.setCount(stack.getCount() - stack.getCount() / 2);
                kept.add(new Slot(k, stack));
            } else if (random.nextBoolean()) {
                kept.add(new Slot(k, stack));
            }
        }
        player.containerMenu.setCarried(ItemStack.EMPTY);
        // was er trägt: gezeichnete Ringe und Ketten fort, die Beute aus dem Rucksack auf dem Rücken auch (das Übrige fällt wie sonst)
        Worn worn = WornAccessories.of(player);
        Worn after = worn;
        for (int k = 0; k < AccessorySlot.SIZE; k++) {
            ItemStack stack = worn.get(k);
            if (stack.isEmpty()) {
                continue;
            }
            if (marked(stack) && !SpoilsEvents.graveRest(stack)) {
                after = after.with(k, ItemStack.EMPTY);
                continue;
            }
            ItemStack copy = stack.copy();
            if (purge(copy)) {
                after = after.with(k, copy);
            }
        }
        if (after != worn) {
            WornAccessories.set(player, after);
        }
        return kept;
    }

    /**
     * Seit 3.2.10 (Sanduhr, Seelenpfand): Die Beute aus dem Dungeon ist fort – aus dem Gepäck, aus Rucksäcken, Bündeln und Kisten darin
     * und von dem, was er trägt. Was er mitbrachte, bleibt; Grabesruhe bewahrt auch hier.
     */
    public static void forfeit(ServerPlayer player) {
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }
        Inventory inventory = player.getInventory();
        for (int k = 0; k < inventory.getContainerSize(); k++) {
            ItemStack stack = inventory.getItem(k);
            if (stack.isEmpty()) {
                continue;
            }
            if (marked(stack) && !SpoilsEvents.graveRest(stack)) {
                inventory.setItem(k, ItemStack.EMPTY);
            } else {
                purge(stack);
            }
        }
        ItemStack carried = player.containerMenu.getCarried();
        if (marked(carried) && !SpoilsEvents.graveRest(carried)) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
        }
        Worn worn = WornAccessories.of(player);
        Worn after = worn;
        for (int k = 0; k < AccessorySlot.SIZE; k++) {
            ItemStack stack = worn.get(k);
            if (stack.isEmpty()) {
                continue;
            }
            if (marked(stack) && !SpoilsEvents.graveRest(stack)) {
                after = after.with(k, ItemStack.EMPTY);
                continue;
            }
            ItemStack copy = stack.copy();
            if (purge(copy)) {
                after = after.with(k, copy);
            }
        }
        if (after != worn) {
            WornAccessories.set(player, after);
        }
    }

    /** Wer im Dungeon stirbt (und nicht im Kreativ- oder Zuschauermodus spielt), rechnet ab, bevor etwas fallen kann. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()
                || !DungeonWorlds.isRealm(player.level())) {
            return;
        }
        DungeonWorlds worlds = DungeonWorlds.of(player.level().getServer());
        DungeonWorlds.Dungeon dungeon = worlds.at(player);
        if (dungeon == null) {
            return;
        }
        List<Slot> kept = settle(player, player.getRandom(), dungeon.has(DungeonBane.MERCY), dungeon.has(DungeonBane.GREEDY_DEATH));
        player.setData(ModAttachments.DUNGEON_KEEP, new Keep(dungeon.index(), kept));
        if (!dungeon.banes().isEmpty()) {
            DungeonBane.leaveAll(player);
        }
    }

    /** Wer auf anderem Weg als durch den hellen Schlund aus einer Dungeonwelt kommt (ein Befehl etwa), dem gehört die Beute ebenso. */
    @SubscribeEvent
    static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && DungeonTheme.of(event.getFrom()) != null && DungeonTheme.of(event.getTo()) == null) {
            claim(player);
        }
    }

    /** Nach dem Tod im Dungeon: wieder vor dem Schlund, mit dem, was blieb. */
    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.isEndConquered()) {
            return;
        }
        Keep keep = player.getData(ModAttachments.DUNGEON_KEEP);
        if (keep.empty()) {
            return;
        }
        player.setData(ModAttachments.DUNGEON_KEEP, Keep.EMPTY);
        Inventory inventory = player.getInventory();
        int returned = 0;
        for (Slot slot : keep.items()) {
            ItemStack stack = slot.stack().copy();
            returned += stack.getCount();
            if (slot.slot() >= 0 && slot.slot() < inventory.getContainerSize() && inventory.getItem(slot.slot()).isEmpty()) {
                inventory.setItem(slot.slot(), stack);
            } else if (!inventory.add(stack)) {
                player.spawnAtLocation(player.level(), stack);
            }
        }
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(player.level().getServer()).byIndex(keep.dungeon());
        DungeonWorlds.Return back = dungeon != null ? dungeon.returnOf(player.getUUID()) : null;
        ServerLevel level = back != null ? player.level().getServer().getLevel(back.level()) : null;
        if (back != null && level != null) {
            player.teleport(new TeleportTransition(level, back.pos(), Vec3.ZERO, back.yaw(), 0.0f, TeleportTransition.DO_NOTHING));
        }
        player.sendSystemMessage(Component.translatable(keep.items().isEmpty() ? "message.kingdomsatwar.dungeon.died_empty"
                : "message.kingdomsatwar.dungeon.died").withStyle(ChatFormatting.RED));
    }
}
