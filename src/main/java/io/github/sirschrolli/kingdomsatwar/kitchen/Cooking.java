package io.github.sirschrolli.kingdomsatwar.kitchen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies;
import io.github.sirschrolli.kingdomsatwar.network.CookDonePayload;
import io.github.sirschrolli.kingdomsatwar.network.CookStartPayload;
import io.github.sirschrolli.kingdomsatwar.network.KitchenOpenPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.Provisions;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.UseRemainder;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jspecify.annotations.Nullable;

/**
 * Das Kochen auf dem Server (1.0 Beta 9). Ein Klick auf die Kochstelle öffnet ihre Küche; wählt man ein Gericht, prüft der Server,
 * ob alles da ist, und der Kochgang beginnt (das Feuer brennt). Das Spiel meldet, wie gut die Minispiele liefen – dann nimmt der
 * Server die Zutaten (Flaschen, Eimer und dergleichen kommen leer zurück), rechnet die Güte und gibt die Portionen. Wer abbricht,
 * dem kostet es nichts; wer schneller fertig ist, als man spielen kann, dem gelingt nichts.
 *
 * <p>Seit 2.0: Was gebraucht wird, darf auch in den Schränken der Küche liegen ({@link Larder}); eine Prise Gewürz verfeinert jedes Gericht; und am großen Kessel
 * rühren Freunde mit ({@link #stir}) – wer mitrührt, isst mit.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Cooking {
    /** So weit darf man sich von der Kochstelle entfernen. */
    public static final double REACH = 6.0;

    /** So viele Punkte bringt das Gewürz. */
    public static final int SPICE = 10;
    /** So oft muss man am Kessel mitgerührt haben, um mitzuessen, und so schnell (Ticks) zählt der nächste Schlag. */
    public static final int STIRS = 4;
    private static final int STIR_PAUSE = 9;

    /** Ein laufender Kochgang; {@code amount}: so viele Ladungen auf einmal. */
    private static final class Session {
        final int id;
        final net.minecraft.resources.ResourceKey<Level> dimension;
        final BlockPos pos;
        final Station station;
        final Meal meal;
        final int amount;
        final List<Item> fish;
        final boolean spice;
        final long seed;
        final long start;
        /** Wer mitrührt: wie oft, und wann zuletzt. */
        final Map<UUID, Integer> helpers = new java.util.LinkedHashMap<>();
        final Map<UUID, Long> lastStir = new HashMap<>();

        Session(int id, Level level, BlockPos pos, Station station, Meal meal, int amount, List<Item> fish, boolean spice, long seed) {
            this.id = id;
            this.dimension = level.dimension();
            this.pos = pos.immutable();
            this.station = station;
            this.meal = meal;
            this.amount = amount;
            this.fish = fish;
            this.spice = spice;
            this.seed = seed;
            this.start = level.getGameTime();
        }

        boolean at(Level level, BlockPos where) {
            return this.pos.equals(where) && this.dimension.equals(level.dimension());
        }
    }

    /** Was ein Kochgang aus der {@link Larder Vorratskammer} nimmt: je Fach eine Menge, dazu die verwendeten Fische. */
    public record Plan(List<Take> takes, List<Item> fish, FishSpecies.@Nullable Rarity rarest) {}

    /** {@code count} Stück aus dem Fach {@code slot}. */
    public record Take(int slot, int count) {}

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static int nextId = 1;

    private Cooking() {}

    /** Kochkunst (Talentbaum): um welchen Faktor die Minispiele gnädiger sind (je Punkt 3 % breitere Felder). */
    public static float leeway(Player player) {
        int rank = io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.of(player).rank(io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.COOKING);
        return 1.0f + io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.COOKING_LEEWAY * rank;
    }

    /** Die Plätze, aus denen gekocht wird: das ganze Inventar und die zweite Hand (nicht die Rüstung). */
    public static int[] slots() {
        int[] slots = new int[Inventory.INVENTORY_SIZE + 1];
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            slots[i] = i;
        }
        slots[Inventory.INVENTORY_SIZE] = Inventory.SLOT_OFFHAND;
        return slots;
    }

    // =====================================================================================
    // Was man braucht
    // =====================================================================================

    /**
     * Was das Gericht aus dem Inventar von {@code player} nähme – oder {@code null}, wenn etwas fehlt. {@code choice} nennt je
     * Fischzutat den gewünschten Fisch; fehlt er (oder ist er nicht da), nimmt die Küche den gewöhnlichsten passenden.
     */
    public static @Nullable Plan plan(Player player, Meal meal, List<Item> choice) {
        return plan(Larder.of(player), meal, choice, 1, false);
    }

    /** So viele Ladungen von {@code dish} geben die Zutaten von {@code player} her (0: nicht einmal eine; höchstens {@link HomeDish#most()}). */
    public static int most(Player player, HomeDish dish) {
        return most(Larder.of(player), dish, dish.most());
    }

    /** So viele Ladungen von {@code dish} gibt der Vorrat her (höchstens {@code limit}). */
    public static int most(Larder larder, Meal dish, int limit) {
        int low = 0;
        int high = limit;
        while (low < high) {
            int middle = (low + high + 1) / 2;
            if (plan(larder, dish, List.of(), middle, false) != null) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low;
    }

    /** Das Gewürz, das zu {@code meal} passt (oder nichts: In der einfachen Küche würzt man nicht). */
    public static @Nullable Item spice(Meal meal) {
        return meal instanceof Dish dish ? (dish.sweet() ? Provisions.GINGERBREAD_SPICE.get() : Provisions.CASTLE_SPICE.get()) : null;
    }

    /**
     * Wie {@link #plan(Player, Meal, List)}, aus dem ganzen Vorrat ({@link Larder}), für {@code amount} Ladungen auf einmal und auf Wunsch mit einer Prise Gewürz je
     * Ladung.
     */
    public static @Nullable Plan plan(Larder larder, Meal meal, List<Item> choice, int amount, boolean spiced) {
        int[] left = new int[larder.size()];
        for (int i = 0; i < left.length; i++) {
            left[i] = larder.get(i).getCount();
        }
        List<Take> takes = new ArrayList<>();
        List<Item> fish = new ArrayList<>();
        FishSpecies.Rarity rarest = null;
        int fishIndex = 0;
        for (Dish.Need need : meal.needs()) {
            if (need.fish() != null) {
                Item wanted = fishIndex < choice.size() ? choice.get(fishIndex) : null;
                fishIndex++;
                for (int n = 0; n < amount; n++) {
                    int slot = pickFish(larder, left, need.fish(), wanted);
                    if (slot < 0) {
                        return null;
                    }
                    left[slot]--;
                    takes.add(new Take(slot, 1));
                    ItemStack stack = larder.get(slot);
                    if (n == 0) {
                        fish.add(stack.getItem());
                    }
                    // (bei mehreren Ladungen zählt der gewöhnlichste – ein Prachtfisch macht nicht den ganzen Kessel besser)
                    FishSpecies species = FishGroup.species(stack);
                    if (species != null && (rarest == null || (amount == 1 ? species.rarity().ordinal() > rarest.ordinal() : species.rarity().ordinal() < rarest.ordinal()))) {
                        rarest = species.rarity();
                    }
                }
                continue;
            }
            if (!collect(larder, left, need, need.count() * amount, takes)) {
                return null;
            }
        }
        Item spice = spiced ? spice(meal) : null;
        if (spice != null && !collect(larder, left, new Dish.Need(List.of(() -> spice), null, amount), amount, takes)) {
            return null;
        }
        return new Plan(takes, fish, rarest);
    }

    private static boolean collect(Larder larder, int[] left, Dish.Need need, int missing, List<Take> takes) {
        for (int i = 0; i < left.length && missing > 0; i++) {
            if (left[i] > 0 && need.matches(larder.get(i))) {
                int take = Math.min(missing, left[i]);
                left[i] -= take;
                missing -= take;
                takes.add(new Take(i, take));
            }
        }
        return missing <= 0;
    }

    /** Das Fach eines passenden Fischs: der gewünschte, sonst der gewöhnlichste (oder -1). */
    private static int pickFish(Larder larder, int[] left, FishGroup group, @Nullable Item wanted) {
        int best = -1;
        int bestRank = Integer.MAX_VALUE;
        for (int i = 0; i < left.length; i++) {
            if (left[i] <= 0) {
                continue;
            }
            ItemStack stack = larder.get(i);
            FishSpecies species = FishGroup.species(stack);
            if (species == null || !group.test(species)) {
                continue;
            }
            if (wanted != null && stack.is(wanted)) {
                return i;
            }
            int rank = species.rarity().ordinal();
            if (rank < bestRank) {
                bestRank = rank;
                best = i;
            }
        }
        return best;
    }

    /** Wie viele passende Stücke {@code player} für eine Zutat dabeihat. */
    public static int count(Player player, Dish.Need need) {
        return count(Larder.of(player), need);
    }

    /** Wie viele passende Stücke für eine Zutat im Vorrat sind (für das Fenster). */
    public static int count(Larder larder, Dish.Need need) {
        int count = 0;
        for (int i = 0; i < larder.size(); i++) {
            ItemStack stack = larder.get(i);
            if (need.matches(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /** Die verschiedenen Fische, die {@code player} für eine Fischzutat dabeihat – die gewöhnlichsten zuerst (für die Auswahl). */
    public static List<Item> fishChoices(Player player, FishGroup group) {
        return fishChoices(Larder.of(player), group);
    }

    /** Wie oben, aus dem ganzen Vorrat. */
    public static List<Item> fishChoices(Larder larder, FishGroup group) {
        List<Item> items = new ArrayList<>();
        for (int i = 0; i < larder.size(); i++) {
            ItemStack stack = larder.get(i);
            if (group.test(stack) && !items.contains(stack.getItem())) {
                items.add(stack.getItem());
            }
        }
        items.sort(java.util.Comparator.comparingInt((Item item) -> {
            FishSpecies species = FishGroup.species(new ItemStack(item));
            return species == null ? 0 : species.rarity().ordinal();
        }));
        return items;
    }

    // =====================================================================================
    // Ablauf
    // =====================================================================================

    /** Öffnet die Küche der Kochstelle. */
    public static void open(ServerPlayer player, BlockPos pos, Station station) {
        ModNetwork.send(player, new KitchenOpenPayload(pos.immutable(), station.ordinal(),
                java.util.List.copyOf(KitchenRecipes.known(player.level().getServer())), player.isCreative(), HomeCooking.of(station), Larder.copy(player.level(), pos)));
    }

    /** Kocht gerade jemand an der Kochstelle bei {@code pos}? */
    public static boolean busy(Level level, BlockPos pos) {
        for (Session session : SESSIONS.values()) {
            if (session.at(level, pos)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Mitrühren (2.0): Kocht am großen Kessel bei {@code pos} gerade jemand anderes, hilft {@code helper} mit einem Schlag – beim Koch glättet sich die größte Blase.
     * Wer oft genug mitrührt, bekommt eine eigene Portion. {@code false}, wenn dort niemand kocht (oder man selbst).
     */
    public static boolean stir(ServerPlayer helper, BlockPos pos) {
        for (Map.Entry<UUID, Session> entry : SESSIONS.entrySet()) {
            Session session = entry.getValue();
            if (entry.getKey().equals(helper.getUUID()) || !session.at(helper.level(), pos) || session.station != Station.CAULDRON) {
                continue;
            }
            long now = helper.level().getGameTime();
            if (now - session.lastStir.getOrDefault(helper.getUUID(), -1000L) < STIR_PAUSE) {
                return true;
            }
            session.lastStir.put(helper.getUUID(), now);
            int stirs = session.helpers.merge(helper.getUUID(), 1, Integer::sum);
            if (helper.level().getBlockEntity(pos) instanceof KitchenStationBlockEntity table) {
                table.stir();
            }
            helper.level().playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.25f, 1.4f);
            helper.level().sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5, 8, 0.25, 0.02, 0.25, 0.0);
            if (helper.level().getServer().getPlayerList().getPlayer(entry.getKey()) instanceof ServerPlayer cook) {
                ModNetwork.send(cook, new io.github.sirschrolli.kingdomsatwar.network.CookHelpPayload(session.id, helper.getDisplayName()));
            }
            helper.sendOverlayMessage(Component.translatable(stirs >= STIRS ? "kitchen.kingdomsatwar.stir.enough" : "kitchen.kingdomsatwar.stir.more")
                    .withStyle(stirs >= STIRS ? ChatFormatting.GREEN : ChatFormatting.GOLD));
            return true;
        }
        return false;
    }

    /**
     * Steht {@code player} an einer passenden Kochstelle bei {@code pos}? Erst die Entfernung, dann der Block: Die Stelle nennt das Spiel des
     * Spielers, und für eine weit entfernte lüde (oder erzeugte) der Server sonst das Land dort.
     */
    private static @Nullable Station station(ServerPlayer player, BlockPos pos) {
        return player.distanceToSqr(Vec3.atCenterOf(pos)) <= REACH * REACH
                && player.level().getBlockState(pos).getBlock() instanceof KitchenStationBlock block ? block.station() : null;
    }

    /** Das Spiel will {@code dishId} kochen (mit diesen Fischen, je Kennung). Gibt die Nummer des Kochgangs zurück, oder -1. */
    public static int request(ServerPlayer player, BlockPos pos, String dishId, List<String> fishIds) {
        return request(player, pos, dishId, fishIds, 1, false);
    }

    /** Wie oben, dazu {@code amount}: so viele Ladungen auf einmal. */
    public static int request(ServerPlayer player, BlockPos pos, String dishId, List<String> fishIds, int amount) {
        return request(player, pos, dishId, fishIds, amount, false);
    }

    /** Wie oben, dazu {@code spice}: mit einer Prise Gewürz je Ladung (2.0). */
    public static int request(ServerPlayer player, BlockPos pos, String dishId, List<String> fishIds, int amount, boolean spice) {
        Station station = station(player, pos);
        if (station == null) {
            return -1;
        }
        Meal meal = Dishes.byId(dishId);
        if (meal == null) {
            meal = HomeCooking.byId(dishId, station);
        }
        if (meal == null || !meal.at(station)) {
            return -1;
        }
        // seit 1.0 Beta 11: nur, was man auf dieser Welt gelernt hat (Rezeptkarten), oder die Grundgerichte
        if (meal instanceof Dish dish && !KitchenRecipes.mayCook(player, dish)) {
            player.sendOverlayMessage(Component.translatable("kitchen.kingdomsatwar.unknown").withStyle(ChatFormatting.RED));
            return -1;
        }
        int loads = Math.clamp(amount, 1, meal.most(station));
        boolean spiced = spice && spice(meal) != null;
        List<Item> choice = new ArrayList<>();
        for (String id : fishIds) {
            Identifier key = Identifier.tryParse(id);
            choice.add(key == null ? net.minecraft.world.item.Items.AIR : BuiltInRegistries.ITEM.getValue(key));
        }
        ServerLevel level = player.level();
        Larder larder = Larder.of(player, level, pos);
        Plan plan = plan(larder, meal, choice, loads, spiced);
        if (plan == null) {
            player.sendOverlayMessage(Component.translatable("kitchen.kingdomsatwar.missing").withStyle(ChatFormatting.RED));
            return -1;
        }
        int id = nextId++;
        long seed = player.getRandom().nextLong();
        leave(player);
        SESSIONS.put(player.getUUID(), new Session(id, level, pos, station, meal, loads, plan.fish(), spiced, seed));
        KitchenStationBlock.kindle(level, pos);
        if (level.getBlockEntity(pos) instanceof KitchenStationBlockEntity table) {
            // was auf dem Tisch liegt: jede Zutat einmal, ohne das Geschirr
            List<ItemStack> things = new ArrayList<>();
            for (Take take : plan.takes()) {
                ItemStack stack = larder.get(take.slot());
                if (!vessel(stack) && things.stream().noneMatch(other -> ItemStack.isSameItem(other, stack))) {
                    things.add(stack.copyWithCount(1));
                }
            }
            float seconds = 0.0f;
            for (CookGame game : meal.games(station)) {
                seconds += (meal instanceof HomeDish ? game.seconds * 0.5f : game.seconds) + 2.0f;
            }
            table.begin(meal, things, Math.round(seconds * 20.0f));
        }
        level.playSound(null, pos, station == Station.OVEN ? SoundEvents.FURNACE_FIRE_CRACKLE : station.fire() ? SoundEvents.FIRECHARGE_USE : SoundEvents.WOOD_PLACE,
                SoundSource.BLOCKS, 0.6f, 1.1f);
        ModNetwork.send(player, new CookStartPayload(id, seed));
        return id;
    }

    /** Schüssel, Stock, Flasche, Krug und Kelch liegen nicht mit auf dem Tisch. */
    private static boolean vessel(ItemStack stack) {
        return stack.is(net.minecraft.world.item.Items.BOWL) || stack.is(net.minecraft.world.item.Items.STICK) || stack.is(net.minecraft.world.item.Items.GLASS_BOTTLE)
                || stack.is(Provisions.WOODEN_MUG.get()) || stack.is(Provisions.PEWTER_GOBLET.get());
    }

    /** {@code player} hört auf zu kochen: Der Tisch ist wieder leer. */
    private static void leave(ServerPlayer player) {
        Session session = SESSIONS.remove(player.getUUID());
        if (session != null && player.level().dimension().equals(session.dimension) && player.level().isLoaded(session.pos)
                && player.level().getBlockEntity(session.pos) instanceof KitchenStationBlockEntity table) {
            table.clear();
        }
    }

    /** Der Samen des laufenden Kochgangs (für Tests), oder 0. */
    public static long seed(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        return session == null ? 0L : session.seed;
    }

    /** Wie oft {@code helper} am Kessel von {@code cook} mitgerührt hat (für Tests). */
    public static int stirs(Player cook, Player helper) {
        Session session = SESSIONS.get(cook.getUUID());
        return session == null ? 0 : session.helpers.getOrDefault(helper.getUUID(), 0);
    }

    /** Die Minispiele sind gespielt ({@code scores} leer: abgebrochen). */
    public static void result(ServerPlayer player, int id, List<Integer> scores) {
        result(player, id, scores, player.level().getGameTime());
    }

    /** Wie {@link #result(ServerPlayer, int, List)}, mit der Uhrzeit (für Tests). Gibt die Güte zurück, wenn etwas gekocht wurde. */
    public static @Nullable DishQuality result(ServerPlayer player, int id, List<Integer> scores, long now) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || session.id != id) {
            return null;
        }
        Meal meal = session.meal;
        BlockPos pos = session.pos;
        leave(player);
        if (scores.isEmpty()) {
            return null;
        }
        if (station(player, pos) != session.station || scores.size() != meal.games(session.station).size()) {
            fail(player, id, "kitchen.kingdomsatwar.away");
            return null;
        }
        if (now - session.start < meal.minTicks(session.station)) {
            // schneller, als ein Mensch spielen kann: Es gelingt nichts
            fail(player, id, "kitchen.kingdomsatwar.rushed");
            return null;
        }
        ServerLevel level = player.level();
        Larder larder = Larder.of(player, level, pos);
        Plan plan = plan(larder, meal, session.fish, session.amount, session.spice);
        if (plan == null) {
            fail(player, id, "kitchen.kingdomsatwar.missing");
            return null;
        }
        int[] points = new int[scores.size()];
        for (int i = 0; i < points.length; i++) {
            points[i] = Math.clamp(scores.get(i), 0, 100);
        }
        int score = Math.min(100, DishQuality.score(points, plan.rarest()) + (session.spice ? SPICE : 0));
        DishQuality quality = DishQuality.of(score);
        consume(player, larder, plan);
        int count = meal.portions() * session.amount;
        switch (meal) {
            case Dish dish -> {
                give(player, dish.make(quality, count));
                celebrate(player, pos, dish, quality, count);
            }
            case HomeDish home -> count = serve(player, pos, home, session.amount, score);
        }
        if (level.getBlockEntity(pos) instanceof KitchenStationBlockEntity table) {
            table.show(meal);
        }
        share(player, session, meal, quality);
        Achievements.grantCriterion(player, "kingdoms/every_station", session.station.key());
        if (session.spice) {
            Achievements.grant(player, "kingdoms/well_seasoned");
        }
        ModNetwork.send(player, new CookDonePayload(id, quality.ordinal(), count, score, Larder.copy(level, pos)));
        return quality;
    }

    /** Wer am Kessel oft genug mitgerührt hat und noch da ist, bekommt eine Portion dazu. */
    private static void share(ServerPlayer cook, Session session, Meal meal, DishQuality quality) {
        for (Map.Entry<UUID, Integer> helper : session.helpers.entrySet()) {
            if (helper.getValue() < STIRS || !(cook.level().getServer().getPlayerList().getPlayer(helper.getKey()) instanceof ServerPlayer friend)
                    || friend.level() != cook.level() || friend.distanceToSqr(Vec3.atCenterOf(session.pos)) > 144.0) {
                continue;
            }
            give(friend, meal instanceof Dish dish ? dish.make(quality, 1) : meal.icon().copyWithCount(1));
            friend.sendOverlayMessage(Component.translatable("kitchen.kingdomsatwar.stir.shared", meal.title()).withStyle(ChatFormatting.GREEN));
            Achievements.grant(friend, "kingdoms/stirred_together");
            Achievements.grant(cook, "kingdoms/stirred_together");
        }
    }

    /** Legt {@code stack} ins Inventar, auch wenn es mehr ist, als aufeinanderpasst. */
    private static void give(ServerPlayer player, ItemStack stack) {
        while (!stack.isEmpty()) {
            player.getInventory().placeItemBackInInventory(stack.split(stack.getMaxStackSize()), Prediction.SERVER_ONLY);
        }
    }

    /**
     * Die einfache Küche (seit 1.1): gibt, was aus {@code amount} Ladungen wurde ({@link HomeCooking#yield}), und die Erfahrung, die es
     * dafür vorher am Ofen gab. Gibt die Stückzahl zurück.
     */
    private static int serve(ServerPlayer player, BlockPos pos, HomeDish dish, int amount, int score) {
        ServerLevel level = player.level();
        int count = HomeCooking.yield(dish, dish.portions() * amount, score);
        for (int left = count; left > 0; ) {
            ItemStack made = dish.result().copyWithCount(Math.min(left, dish.result().getMaxStackSize()));
            left -= made.getCount();
            made.onCraftedBy(player, made.getCount());
            player.getInventory().placeItemBackInInventory(made, Prediction.SERVER_ONLY);
        }
        float experience = dish.experience() * amount;
        int orbs = Mth.floor(experience) + (player.getRandom().nextFloat() < Mth.frac(experience) ? 1 : 0);
        Vec3 above = new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
        if (orbs > 0) {
            ExperienceOrb.award(level, above, orbs);
        }
        ready(level, pos, dish.station());
        level.sendParticles(ParticleTypes.WHITE_SMOKE, above.x, above.y, above.z, 6, 0.2, 0.1, 0.2, 0.01);
        player.sendOverlayMessage(Component.translatable("kitchen.kingdomsatwar.home.done", count, dish.title())
                .withStyle(count < dish.portions() * amount ? ChatFormatting.RED : ChatFormatting.GREEN));
        return count;
    }

    private static void fail(ServerPlayer player, int id, String key) {
        player.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.RED));
        ModNetwork.send(player, new CookDonePayload(id, -1, 0, 0, List.of()));
    }

    /** Nimmt, was der Plan verlangt; Flaschen, Eimer und dergleichen kommen leer zurück. */
    private static void consume(ServerPlayer player, Larder larder, Plan plan) {
        Inventory inventory = player.getInventory();
        List<ItemStack> back = new ArrayList<>();
        for (Take take : plan.takes()) {
            ItemStack taken = larder.take(take.slot(), take.count());
            if (taken.isEmpty()) {
                continue;
            }
            ItemStack rest = remainder(taken);
            if (!rest.isEmpty()) {
                for (int i = 0; i < taken.getCount(); i++) {
                    back.add(rest.copy());
                }
            }
        }
        for (ItemStack stack : back) {
            inventory.placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
        }
    }

    /**
     * Was von einer Zutat übrig bleibt (Milcheimer: Eimer, Honig und Wein: Flasche), sonst nichts. Gefragt wird der Stapel selbst, wie an
     * der Werkbank: So bleiben auch Pfannen und Messer anderer Mods erhalten, die sich beim Kochen nicht verbrauchen.
     */
    static ItemStack remainder(ItemStack stack) {
        ItemStackTemplate crafting = stack.getCraftingRemainder();
        if (crafting != null) {
            return crafting.create();
        }
        UseRemainder use = stack.get(DataComponents.USE_REMAINDER);
        return use == null ? ItemStack.EMPTY : use.convertInto().create();
    }

    /** Der Klang, wenn etwas fertig ist: Am Feuer knistert es noch einmal, an den anderen Tischen klappert das Geschirr. */
    private static void ready(ServerLevel level, BlockPos pos, Station planned) {
        Station here = level.getBlockState(pos).getBlock() instanceof KitchenStationBlock table ? table.station() : planned;
        level.playSound(null, pos, here.fire() ? SoundEvents.FURNACE_FIRE_CRACKLE : SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8f, 1.2f);
    }

    /** Es duftet: Klang und Rauch an der Kochstelle, ab köstlich funkelt es; dazu die Fortschritte. */
    private static void celebrate(ServerPlayer player, BlockPos pos, Dish dish, DishQuality quality, int count) {
        ServerLevel level = player.level();
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.0;
        double z = pos.getZ() + 0.5;
        ready(level, pos, dish.station());
        level.sendParticles(ParticleTypes.WHITE_SMOKE, x, y, z, 6, 0.2, 0.1, 0.2, 0.01);
        if (quality.ordinal() >= DishQuality.DELICIOUS.ordinal()) {
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y + 0.1, z, 8 + quality.ordinal() * 4, 0.35, 0.2, 0.35, 0.0);
            level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.4f, 1.4f);
        }
        // (was es wurde, steht groß im Fenster)
        Achievements.grant(player, "kingdoms/first_dish");
        if (dish.world() != Dish.World.LEGEND) {
            Achievements.grantCriterion(player, "kingdoms/world_kitchen", dish.world().key());
        }
        if (quality == DishQuality.MASTERFUL) {
            Achievements.grant(player, "kingdoms/masterful_dish");
        }
        if (dish == Dishes.ROYAL_FISH_FEAST) {
            Achievements.grant(player, "kingdoms/royal_feast");
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            leave(player);
        }
    }
}
