package io.github.sirschrolli.kingdomsatwar.dungeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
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

    /** Ist das Beute aus einer Truhe des Dungeons? */
    public static boolean marked(ItemStack stack) {
        return stack.has(Dungeons.DUNGEON_LOOT.get());
    }

    /** Lebend hinaus: Die Beute gehört dem Spieler (das Zeichen verschwindet). Gibt zurück, ob er Beute aus dem Dungeon trug. */
    public static boolean claim(ServerPlayer player) {
        boolean any = false;
        Inventory inventory = player.getInventory();
        for (int k = 0; k < inventory.getContainerSize(); k++) {
            ItemStack stack = inventory.getItem(k);
            if (marked(stack)) {
                stack.remove(Dungeons.DUNGEON_LOOT.get());
                any = true;
            }
        }
        ItemStack carried = player.containerMenu.getCarried();
        if (marked(carried)) {
            carried.remove(Dungeons.DUNGEON_LOOT.get());
            any = true;
        }
        return any;
    }

    /**
     * Die Abrechnung beim Tod: Beute fort, vom Mitgebrachten die Hälfte ({@code mercy}: nichts davon). Gibt zurück, was bleibt, und
     * leert das Gepäck (damit nichts im Dungeon liegen bleibt).
     */
    public static List<Slot> settle(ServerPlayer player, RandomSource random, boolean mercy) {
        Inventory inventory = player.getInventory();
        List<Slot> kept = new ArrayList<>();
        for (int k = 0; k < inventory.getContainerSize(); k++) {
            ItemStack stack = inventory.getItem(k);
            if (stack.isEmpty()) {
                continue;
            }
            inventory.setItem(k, ItemStack.EMPTY);
            // Grabesruhe (seit 3.2.5, ein Buch der Tiefe): bleibt ganz – auch Beute aus den Truhen
            if (io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.graveRest(stack)) {
                kept.add(new Slot(k, stack));
                continue;
            }
            if (marked(stack)) {
                continue;
            }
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
        return kept;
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
        DungeonBane bane = DungeonBane.byId(dungeon.bane());
        List<Slot> kept = settle(player, player.getRandom(), bane == DungeonBane.MERCY);
        player.setData(ModAttachments.DUNGEON_KEEP, new Keep(dungeon.index(), kept));
        if (bane != null) {
            bane.leave(player);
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
