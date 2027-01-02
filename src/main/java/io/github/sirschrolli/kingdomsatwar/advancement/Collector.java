package io.github.sirschrolli.kingdomsatwar.advancement;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Entry;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Goal;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Index;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Mark;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Tab;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.Mimic;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatType;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.StatAwardEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Sammelt für jeden Spieler ein, was er im {@link Catalogue} erreicht hat (seit 1.0 Beta 17): Er sieht nach, welche Wesen vor ihm stehen,
 * wo er ist, was er bei sich trägt, und hört auf die Statistik von Minecraft. Damit das nichts kostet, sieht er nur alle zwei Sekunden
 * nach (die Spieler reihum) und fragt nie nach etwas, das schon erreicht ist.
 *
 * <p>In einer älteren Welt holt er beim Betreten nach, was schon geschafft ist – still, noch bevor das Spiel die erste Liste bekommt: ohne
 * eine Flut von Meldungen, nur mit einer Zeile im Chat. Der Chat aller Spieler meldet später nur ganze Gruppen und Reiter.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Collector {
    /** Alle so viele Ticks sieht er nach, wer und was um den Spieler ist; die Zahlen liest er seltener ab. */
    public static final int EVERY = 40;
    public static final int GAUGE_EVERY = 120;
    /** So nah muss man einem Wesen sein (dazu kommt, wie groß es ist) – und es ansehen. */
    public static final double SIGHT = 16.0;
    private static final double SIGHT_ANGLE = 0.35;
    /** So weit reicht der Suchkasten: Sichtweite und das größte Wesen; die eigenen Soldaten stehen oft etwas weiter weg. */
    private static final double SEARCH = 40.0;
    /** So oft prüft er je Blick höchstens, ob eine Wand dazwischen steht. */
    private static final int MAX_LOOKS = 8;
    /** Der weiteste Ritt zwischen zwei Blicken (Blöcke). */
    private static final double LONGEST_RIDE = 200.0;
    /** Zwischen zwei Meldungen im Chat aller Spieler liegt mindestens so viel Zeit (Ticks). */
    private static final int ANNOUNCE_GAP = 100;
    /** Ab so vielen nachgeholten Fortschritten sagt er beim Betreten Bescheid. */
    public static final int TELL_FROM = 5;

    /** Was er über einen Spieler weiß (nur, solange der da ist). */
    private static final class State {
        final Set<Entry> done = Collections.newSetFromMap(new IdentityHashMap<>());
        /** Erreichte Fortschritte der ganzen Mod (-1: neu zählen). */
        int total = -1;
        boolean quiet;
        int caughtUp;
        int announcedAt = -ANNOUNCE_GAP;
        /** Das Reittier beim letzten Blick (Kennung, -1 = keines) und wo es war – für Wege, die Minecraft nicht zählt. */
        int mount = -1;
        Vec3 mountAt = Vec3.ZERO;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private Collector() {}

    // =====================================================================================
    // Vergeben
    // =====================================================================================

    private static State state(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null) {
            state = new State();
            for (Entry entry : Catalogue.index().entries()) {
                if (Meters.isDone(player, entry)) {
                    state.done.add(entry);
                }
            }
            STATES.put(player.getUUID(), state);
        }
        return state;
    }

    /** Hat der Spieler diesen Eintrag schon? */
    public static boolean has(ServerPlayer player, String id) {
        Entry entry = Catalogue.index().entry(id);
        return entry != null && state(player).done.contains(entry);
    }

    /** Vergibt einen Eintrag des Verzeichnisses (wenn er noch fehlt). */
    public static void give(ServerPlayer player, String id) {
        Entry entry = Catalogue.index().entry(id);
        if (entry != null) {
            give(player, state(player), entry);
        }
    }

    private static void give(ServerPlayer player, State state, Entry entry) {
        if (state.done.contains(entry) || player.isFakePlayer()) {
            return;
        }
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(entry.identifier());
        if (holder == null) {
            return;   // ein Datenpaket hat ihn entfernt
        }
        List<String> remaining = new ArrayList<>();
        player.getAdvancements().getOrStartProgress(holder).getRemainingCriteria().forEach(remaining::add);
        for (String criterion : remaining) {
            player.getAdvancements().award(holder, criterion);
        }
        state.done.add(entry);
    }

    private static void criterion(ServerPlayer player, Entry entry, String criterion) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(entry.identifier());
        if (holder != null) {
            player.getAdvancements().award(holder, criterion);
        }
    }

    /** Erreicht: Der Kopf der Gruppe rückt einen Schritt weiter, eine volle Gruppe bringt den Reiter voran. */
    @SubscribeEvent
    static void onEarn(AdvancementEvent.AdvancementEarnEvent event) {
        Identifier id = event.getAdvancement().id();
        if (!id.getNamespace().equals(KingdomsAtWar.MODID) || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        State state = state(player);
        if (state.total >= 0) {
            state.total++;
        }
        Entry entry = Catalogue.index().entry(id.getPath());
        if (entry == null) {
            return;
        }
        state.done.add(entry);
        Group group = Catalogue.index().group(entry.id());
        if (group != null && entry != group.head()) {
            state.caughtUp++;
            criterion(player, group.head(), entry.name());
            return;
        }
        if (group != null) {
            criterion(player, group.tab().complete(), entry.name());
        }
        Tab tab = Catalogue.index().tab(entry.id());
        if (group != null || tab != null && entry == tab.complete()) {
            announce(player, state, event.getAdvancement());
        }
    }

    /** Wird ein Fortschritt genommen (Befehl), kann man ihn wieder erreichen. */
    @SubscribeEvent
    static void onProgress(AdvancementEvent.AdvancementProgressEvent event) {
        if (event.getProgressType() == AdvancementEvent.AdvancementProgressEvent.ProgressType.REVOKE && !event.getAdvancementProgress().isDone()
                && event.getEntity() instanceof ServerPlayer player) {
            State state = STATES.get(player.getUUID());
            if (state != null) {
                state.total = -1;
                Entry entry = Catalogue.index().entry(event.getAdvancement().id().getPath());
                if (entry != null && event.getAdvancement().id().equals(entry.identifier())) {
                    state.done.remove(entry);
                }
            }
        }
    }

    private static void announce(ServerPlayer player, State state, AdvancementHolder holder) {
        MinecraftServer server = player.level().getServer();
        int now = server.getTickCount();
        if (state.quiet || now - state.announcedAt < ANNOUNCE_GAP || !player.level().getGameRules().get(GameRules.SHOW_ADVANCEMENT_MESSAGES)) {
            return;
        }
        state.announcedAt = now;
        holder.value().display().ifPresent(display ->
                server.getPlayerList().broadcastSystemMessage(display.type().createAnnouncement(holder, player), false));
    }

    /** Wie viele Fortschritte dieser Mod der Spieler hat. */
    static long count(ServerPlayer player) {
        State state = state(player);
        if (state.total < 0) {
            int total = 0;
            for (AdvancementHolder holder : player.level().getServer().getAdvancements().getAllAdvancements()) {
                if (holder.id().getNamespace().equals(KingdomsAtWar.MODID) && player.getAdvancements().getOrStartProgress(holder).isDone()) {
                    total++;
                }
            }
            state.total = total;
        }
        return state.total;
    }

    /** Wie viele Einträge, auf die das zutrifft, der Spieler hat. */
    static int count(ServerPlayer player, Predicate<Entry> which) {
        int count = 0;
        for (Entry entry : state(player).done) {
            if (which.test(entry)) {
                count++;
            }
        }
        return count;
    }

    // =====================================================================================
    // Umsehen
    // =====================================================================================

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        int beat = Math.floorMod(player.tickCount + player.getId() * 7, GAUGE_EVERY);
        switch (beat % EVERY) {
            case 0 -> look(player);
            case 10 -> place(player);
            case 20 -> pockets(player);
            default -> { }
        }
        if (beat == 30) {
            gauge(player);
        }
        Feats.tick(player);
    }

    /** Wen der Spieler vor sich hat: neue Wesen, dazu die eigenen Soldaten und Tiere. */
    public static void look(ServerPlayer player) {
        State state = state(player);
        Index index = Catalogue.index();
        Vec3 eye = player.getEyePosition();
        Vec3 view = player.getViewVector(1.0f);
        List<Entity> ahead = new ArrayList<>();
        for (Entity entity : player.level().getEntities(player, player.getBoundingBox().inflate(SEARCH, 32.0, SEARCH), Entity::isAlive)) {
            if (entity instanceof OwnableEntity ownable && owned(ownable, player)) {
                Entry tame = index.tames.get(entity.getType());
                if (tame != null) {
                    give(player, state, tame);
                }
                if (entity instanceof SoldierEntity soldier) {
                    give(player, "settlement/soldier_" + soldier.getSoldierType().id());
                    for (int rank = 1; rank <= soldier.getRank(); rank++) {
                        give(player, "settlement/rank_" + rank);
                    }
                }
            }
            Entry entry = index.seen.get(entity.getType());
            if (entry == null || state.done.contains(entry) || entity.isInvisible() || entity instanceof Mimic mimic && mimic.isDisguised()) {
                continue;
            }
            double reach = SIGHT + 2.0 * entity.getBbWidth();
            if (entity == player.getVehicle()) {
                give(player, state, entry);
            } else if (entity.distanceToSqr(player) <= reach * reach
                    && entity.getBoundingBox().getCenter().subtract(eye).normalize().dot(view) >= SIGHT_ANGLE) {
                ahead.add(entity);
            }
        }
        // die Sichtlinie kostet am meisten: höchstens acht je Blick, bei mehr Wesen jedes Mal andere (sonst käme eines hinter der Wand nie dran)
        int first = ahead.size() > MAX_LOOKS ? player.getRandom().nextInt(ahead.size()) : 0;
        for (int i = 0; i < Math.min(MAX_LOOKS, ahead.size()); i++) {
            Entity entity = ahead.get((first + i) % ahead.size());
            Entry entry = index.seen.get(entity.getType());
            if (entry != null && !state.done.contains(entry) && player.hasLineOfSight(entity)) {
                give(player, state, entry);
            }
        }
        if (player.getVehicle() != null) {
            Entry ride = index.rides.get(player.getVehicle().getType());
            if (ride != null) {
                give(player, state, ride);
            }
        }
        ride(player, state);
    }

    /** Misst den Weg auf Drachen, Greifen und Sternenrochen (von Blick zu Blick, geradeaus): Minecraft zählt nur Pferde und Ähnliches. */
    private static void ride(ServerPlayer player, State state) {
        Entity mount = player.getVehicle();
        if (!(mount instanceof LivingEntity) || mount instanceof AbstractHorse || mount instanceof Pig || mount instanceof Strider
                || mount instanceof HappyGhast || mount instanceof AbstractNautilus) {
            state.mount = -1;
            return;
        }
        if (state.mount == mount.getId()) {
            double way = state.mountAt.distanceTo(player.position());
            if (way < LONGEST_RIDE) {   // weiter kommt keiner in zwei Sekunden: Dann hat ihn etwas versetzt
                Tally.add(player, Meters.WINGED, (int) Math.round(way));
            }
        }
        state.mount = mount.getId();
        state.mountAt = player.position();
    }

    private static boolean owned(OwnableEntity entity, ServerPlayer player) {
        EntityReference<LivingEntity> owner = entity.getOwnerReference();
        return owner != null && owner.getUUID().equals(player.getUUID());
    }

    /** Wo der Spieler ist: Landschaft und Bauwerk, dazu die Enden der Welt. */
    public static void place(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos pos = player.blockPosition();
        if (!level.isLoaded(pos)) {
            return;
        }
        State state = state(player);
        Index index = Catalogue.index();
        level.getBiome(pos).unwrapKey().ifPresent(key -> all(player, state, index.lands.get(key)));
        Map<Structure, LongSet> near = level.structureManager().getAllStructuresAt(pos);
        if (!near.isEmpty()) {
            var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
            for (Structure structure : near.keySet()) {
                List<Entry> entries = registry.getResourceKey(structure).map(index.places::get).orElse(null);
                if (entries != null && !state.done.containsAll(entries) && level.structureManager().getStructureAt(pos, structure).isValid()) {
                    all(player, state, entries);
                }
            }
        }
        Feats.travel(player);
    }

    private static void all(ServerPlayer player, State state, @Nullable List<Entry> entries) {
        if (entries != null) {
            for (Entry entry : entries) {
                give(player, state, entry);
            }
        }
    }

    /** Was der Spieler bei sich hat und trägt. */
    public static void pockets(ServerPlayer player) {
        State state = state(player);
        Worn worn = player.getData(ModAttachments.ACCESSORIES);
        for (ItemStack stack : player.getInventory()) {
            hold(player, state, stack);
        }
        for (ItemStack stack : worn.stacks()) {
            hold(player, state, stack);
        }
        hold(player, state, player.containerMenu.getCarried());
        dress(player, state, worn);
    }

    private static void hold(ServerPlayer player, State state, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        Index index = Catalogue.index();
        all(player, state, index.holds.get(stack.getItem()));
        enchanted(player, state, stack.get(DataComponents.ENCHANTMENTS));
        enchanted(player, state, stack.get(DataComponents.STORED_ENCHANTMENTS));
    }

    private static void enchanted(ServerPlayer player, State state, @Nullable ItemEnchantments enchantments) {
        if (enchantments != null && !enchantments.isEmpty()) {
            for (Holder<Enchantment> enchantment : enchantments.keySet()) {
                Entry entry = enchantment.unwrapKey().map(Catalogue.index().enchanted::get).orElse(null);
                if (entry != null) {
                    give(player, state, entry);
                }
            }
        }
    }

    private static void dress(ServerPlayer player, State state, Worn worn) {
        Set<Item> dressed = new HashSet<>();
        int armor = 0;
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND)) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                dressed.add(stack.getItem());
                armor += slot == EquipmentSlot.OFFHAND ? 0 : 1;
            }
        }
        for (ItemStack stack : worn.stacks()) {
            if (!stack.isEmpty()) {
                dressed.add(stack.getItem());
            }
        }
        if (dressed.isEmpty()) {
            return;
        }
        for (Entry entry : Catalogue.index().wears) {
            if (entry.goal() instanceof Goal.Wears wears && !state.done.contains(entry) && dressed.containsAll(wears.items())) {
                give(player, state, entry);
            }
        }
        if (armor == 4 && Meters.jewels(worn) >= 4 && player.getOffhandItem().has(DataComponents.BLOCKS_ATTACKS) && player.getMainHandItem().has(DataComponents.WEAPON)) {
            give(player, "armoury/full_kit");
        }
    }

    /** Die Zahlen. */
    public static void gauge(ServerPlayer player) {
        State state = state(player);
        for (Map.Entry<Meter, List<Mark>> row : Catalogue.index().meters.entrySet()) {
            boolean open = false;
            for (Mark mark : row.getValue()) {
                open |= !state.done.contains(mark.entry());
            }
            if (open) {
                long value = row.getKey().read(player);
                for (Mark mark : row.getValue()) {
                    if (value >= mark.amount()) {
                        give(player, state, mark.entry());
                    }
                }
            }
        }
    }

    // =====================================================================================
    // Die Statistik hört mit
    // =====================================================================================

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onStat(StatAwardEvent event) {
        Stat<?> stat = event.getStat();
        StatType<?> type = stat.getType();
        if (type == Stats.CUSTOM || event.getValue() <= 0 || !(event.getEntity() instanceof ServerPlayer player)) {
            return;   // die Wege und Zeiten meldet sie in jedem Tick
        }
        State state = state(player);
        Index index = Catalogue.index();
        if (type == Stats.ENTITY_KILLED && stat.getValue() instanceof EntityType<?> foe) {
            known(player, state, foe);
            List<Entry> entries = index.kills.get(foe);
            if (entries != null) {
                for (Entry entry : entries) {
                    if (entry.goal() instanceof Goal.Kills kills && !state.done.contains(entry)
                            && Meter.sum(player, Stats.ENTITY_KILLED, kills.types()) + event.getValue() >= kills.count()) {
                        give(player, state, entry);
                    }
                }
            }
        } else if (type == Stats.ENTITY_KILLED_BY && stat.getValue() instanceof EntityType<?> foe) {
            known(player, state, foe);
        } else if (type == Stats.ITEM_USED && stat.getValue() instanceof Item item) {
            if (eatenOnly(item)) {
                used(player, state, item, player.getStats().getValue(stat) + event.getValue());
            }
        } else if (type == Stats.BLOCK_MINED && stat.getValue() instanceof Block block) {
            List<Entry> entries = index.mines.get(block);
            if (entries != null) {
                for (Entry entry : entries) {
                    if (entry.goal() instanceof Goal.Mines mines && !state.done.contains(entry)
                            && Meter.sum(player, Stats.BLOCK_MINED, mines.blocks()) + event.getValue() >= mines.count()) {
                        give(player, state, entry);
                    }
                }
            }
        } else if ((type == Stats.ITEM_PICKED_UP || type == Stats.ITEM_CRAFTED) && stat.getValue() instanceof Item item) {
            all(player, state, index.holds.get(item));   // auch, was er gleich wieder weglegt
        }
    }

    /** Beeren und Knollen kann man auch pflanzen; die Statistik „benutzt“ sagt dann nicht, ob er sie gegessen hat. */
    private static boolean eatenOnly(Item item) {
        return !(item instanceof BlockItem);
    }

    private static void known(ServerPlayer player, State state, EntityType<?> type) {
        Entry seen = Catalogue.index().seen.get(type);
        if (seen != null) {
            give(player, state, seen);
        }
    }

    private static void used(ServerPlayer player, State state, Item item, int count) {
        List<Mark> marks = Catalogue.index().uses.get(item);
        if (marks != null) {
            for (Mark mark : marks) {
                if (count >= mark.amount()) {
                    give(player, state, mark.entry());
                }
            }
        }
    }

    /** Gegessen und getrunken – auch, was die Statistik nicht mitschreibt. */
    @SubscribeEvent
    static void onFinish(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Item item = event.getItem().getItem();
            used(player, state(player), item, Math.max(1, player.getStats().getValue(Stats.ITEM_USED, item)));
        }
    }

    // =====================================================================================
    // Kommen und Gehen
    // =====================================================================================

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            STATES.remove(player.getUUID());
            int found = catchUp(player);
            if (found >= TELL_FROM) {
                player.sendSystemMessage(Component.translatable("message.kingdomsatwar.advancements.caught_up", found, Component.keybind("key.advancements"))
                        .withStyle(ChatFormatting.GOLD));
            }
        }
    }

    /** Holt still nach, was der Spieler schon geschafft hat. Gibt zurück, wie viele Einträge dazukamen. */
    public static int catchUp(ServerPlayer player) {
        State state = state(player);
        state.quiet = true;
        state.caughtUp = 0;
        try {
            heal(player, state);
            history(player, state);
            for (ItemStack stack : player.getEnderChestInventory()) {
                unpack(player, state, stack);
            }
            for (ItemStack stack : player.getInventory()) {
                unpack(player, state, stack);
            }
            for (ItemStack stack : player.getData(ModAttachments.ACCESSORIES).stacks()) {
                unpack(player, state, stack);   // auch der Rucksack auf dem Rücken
            }
            witnesses(player);
            pockets(player);
            gauge(player);
        } finally {
            state.quiet = false;
        }
        return state.caughtUp;
    }

    /** Ein Gegenstand – und, wenn es ein Rucksack oder eine Kiste ist, was darin steckt. */
    private static void unpack(ServerPlayer player, State state, ItemStack stack) {
        hold(player, state, stack);
        ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
        if (contents != null) {
            contents.nonEmptyItemCopyStream().forEach(inside -> hold(player, state, inside));
        }
    }

    /** Köpfe und Reiter, denen ein Schritt fehlt, der längst getan ist (etwa nach einem Befehl). */
    private static void heal(ServerPlayer player, State state) {
        for (Tab tab : Catalogue.tabs()) {
            for (Group group : tab.groups()) {
                for (Entry entry : group.entries()) {
                    if (state.done.contains(entry) && !state.done.contains(group.head())) {
                        criterion(player, group.head(), entry.name());
                    }
                }
                if (state.done.contains(group.head()) && !state.done.contains(tab.complete())) {
                    criterion(player, tab.complete(), group.head().name());
                }
            }
        }
    }

    /** Was in der Statistik und in den Entdeckungen des Helden steht. */
    private static void history(ServerPlayer player, State state) {
        Index index = Catalogue.index();
        for (Map.Entry<EntityType<?>, Entry> seen : index.seen.entrySet()) {
            if (player.getStats().getValue(Stats.ENTITY_KILLED, seen.getKey()) > 0 || player.getStats().getValue(Stats.ENTITY_KILLED_BY, seen.getKey()) > 0) {
                give(player, state, seen.getValue());
            }
        }
        for (Entry entry : index.entries()) {
            if (state.done.contains(entry)) {
                continue;
            }
            boolean reached = switch (entry.goal()) {
                case Goal.Kills kills -> Meter.sum(player, Stats.ENTITY_KILLED, kills.types()) >= kills.count();
                case Goal.Uses uses -> eatenOnly(uses.item()) && player.getStats().getValue(Stats.ITEM_USED, uses.item()) >= uses.count();
                case Goal.Mines mines -> Meter.sum(player, Stats.BLOCK_MINED, mines.blocks()) >= mines.count();
                case Goal.Holds holds -> Meter.sum(player, Stats.ITEM_CRAFTED, holds.items()) + Meter.sum(player, Stats.ITEM_PICKED_UP, holds.items())
                        + Meter.sum(player, Stats.ITEM_USED, holds.items()) > 0;
                default -> false;
            };
            if (reached) {
                give(player, state, entry);
            }
        }
        for (String biome : player.getData(ModAttachments.HERO_BIOMES)) {
            Identifier id = Identifier.tryParse(biome);
            if (id != null) {
                all(player, state, index.lands.get(ResourceKey.create(Registries.BIOME, id)));
            }
        }
    }

    /** Gezähmtes und Geschlüpftes steht in keiner Statistik – dafür bürgen die Fortschritte, die es schon vorher gab. */
    private static void witnesses(ServerPlayer player) {
        for (String creature : List.of("griffin", "raven", "owl", "fox", "mammoth", "giant_turtle", "truffle_pig", "bloodhound", "carrier_pigeon")) {
            for (String ignored : achieved(player, "adventure/" + creature)) {
                give(player, "bestiary/tame_" + creature);
            }
        }
        for (String pack : List.of("adventure/companion", "adventure/companions_all", "adventure/wild_companions")) {
            for (String creature : achieved(player, pack)) {
                give(player, "bestiary/tame_" + creature);
            }
        }
        for (String ignored : achieved(player, "adventure/mimic_tame")) {
            give(player, "bestiary/tame_mimic");
        }
        for (String element : achieved(player, "dragons/keeper")) {
            give(player, "bestiary/seen_" + element + "_dragon");
        }
    }

    /** Die Bedingungen eines Fortschritts, die der Spieler schon erfüllt hat. */
    private static List<String> achieved(ServerPlayer player, String id) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(id));
        List<String> criteria = new ArrayList<>();
        if (holder != null) {
            player.getAdvancements().getOrStartProgress(holder).getCompletedCriteria().forEach(criteria::add);
        }
        return criteria;
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATES.remove(event.getEntity().getUUID());
        Feats.forget(event.getEntity().getUUID());
    }

    /** Neu geladene Datenpakete: Was erreicht ist, wird frisch nachgesehen. */
    @SubscribeEvent
    static void onReload(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            STATES.clear();
        }
    }
}
