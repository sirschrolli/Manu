package io.github.sirschrolli.kingdomsatwar.kitchen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies;
import io.github.sirschrolli.kingdomsatwar.network.CookDonePayload;
import io.github.sirschrolli.kingdomsatwar.network.CookStartPayload;
import io.github.sirschrolli.kingdomsatwar.network.KitchenOpenPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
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
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Cooking {
    /** So weit darf man sich von der Kochstelle entfernen. */
    public static final double REACH = 6.0;

    /** {@code amount}: so viele Ladungen auf einmal (nur in der einfachen Küche mehr als eine). */
    private record Session(int id, BlockPos pos, Meal meal, int amount, List<Item> fish, long seed, long start) {}

    /** Was ein Kochgang aus dem Inventar nimmt: je Platz eine Menge, dazu die verwendeten Fische. */
    public record Plan(List<Take> takes, List<Item> fish, FishSpecies.@Nullable Rarity rarest) {}

    /** {@code count} Stück aus dem Inventarplatz {@code slot}. */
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
        return plan(player, meal, choice, 1);
    }

    /** So viele Ladungen von {@code dish} geben die Zutaten von {@code player} her (0: nicht einmal eine; höchstens {@link HomeDish#most()}). */
    public static int most(Player player, HomeDish dish) {
        int low = 0;
        int high = dish.most();
        while (low < high) {
            int middle = (low + high + 1) / 2;
            if (plan(player, dish, List.of(), middle) != null) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low;
    }

    /** Wie {@link #plan(Player, Meal, List)}, für {@code amount} Ladungen auf einmal (seit 1.1; mit Fischwahl nur eine). */
    public static @Nullable Plan plan(Player player, Meal meal, List<Item> choice, int amount) {
        Inventory inventory = player.getInventory();
        int[] slots = slots();
        int[] left = new int[slots.length];
        for (int i = 0; i < slots.length; i++) {
            left[i] = inventory.getItem(slots[i]).getCount();
        }
        List<Take> takes = new ArrayList<>();
        List<Item> fish = new ArrayList<>();
        FishSpecies.Rarity rarest = null;
        int fishIndex = 0;
        for (Dish.Need need : meal.needs()) {
            if (need.fish() != null) {
                Item wanted = fishIndex < choice.size() ? choice.get(fishIndex) : null;
                fishIndex++;
                int slot = pickFish(inventory, slots, left, need.fish(), wanted);
                if (slot < 0) {
                    return null;
                }
                left[slot]--;
                takes.add(new Take(slots[slot], 1));
                ItemStack stack = inventory.getItem(slots[slot]);
                fish.add(stack.getItem());
                FishSpecies species = FishGroup.species(stack);
                if (species != null && (rarest == null || species.rarity().ordinal() > rarest.ordinal())) {
                    rarest = species.rarity();
                }
                continue;
            }
            int missing = need.count() * amount;
            for (int i = 0; i < slots.length && missing > 0; i++) {
                if (left[i] > 0 && need.matches(inventory.getItem(slots[i]))) {
                    int take = Math.min(missing, left[i]);
                    left[i] -= take;
                    missing -= take;
                    takes.add(new Take(slots[i], take));
                }
            }
            if (missing > 0) {
                return null;
            }
        }
        return new Plan(takes, fish, rarest);
    }

    /** Der Platz eines passenden Fischs: der gewünschte, sonst der gewöhnlichste (oder -1). */
    private static int pickFish(Inventory inventory, int[] slots, int[] left, FishGroup group, @Nullable Item wanted) {
        int best = -1;
        int bestRank = Integer.MAX_VALUE;
        for (int i = 0; i < slots.length; i++) {
            if (left[i] <= 0) {
                continue;
            }
            ItemStack stack = inventory.getItem(slots[i]);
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

    /** Wie viele passende Stücke {@code player} für eine Zutat dabeihat (für das Fenster). */
    public static int count(Player player, Dish.Need need) {
        Inventory inventory = player.getInventory();
        int count = 0;
        for (int slot : slots()) {
            ItemStack stack = inventory.getItem(slot);
            if (need.matches(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /** Die verschiedenen Fische, die {@code player} für eine Fischzutat dabeihat – die gewöhnlichsten zuerst (für die Auswahl). */
    public static List<Item> fishChoices(Player player, FishGroup group) {
        List<Item> items = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (int slot : slots()) {
            ItemStack stack = inventory.getItem(slot);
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
                java.util.List.copyOf(KitchenRecipes.known(player.level().getServer())), player.isCreative(), HomeCooking.of(station)));
    }

    /** Kocht gerade jemand an der Kochstelle bei {@code pos}? */
    public static boolean busy(Level level, BlockPos pos) {
        for (Session session : SESSIONS.values()) {
            if (session.pos().equals(pos)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Steht {@code player} an einer passenden Kochstelle bei {@code pos}? Erst die Entfernung, dann der Block: Die Stelle nennt das Spiel des
     * Spielers, und für eine weit entfernte lüde (oder erzeugte) der Server sonst das Land dort.
     */
    private static boolean atStation(ServerPlayer player, BlockPos pos, Meal meal) {
        return player.distanceToSqr(Vec3.atCenterOf(pos)) <= REACH * REACH
                && player.level().getBlockState(pos).getBlock() instanceof KitchenStationBlock block && block.station() == meal.station();
    }

    /** Das Spiel will {@code dishId} kochen (mit diesen Fischen, je Kennung). Gibt die Nummer des Kochgangs zurück, oder -1. */
    public static int request(ServerPlayer player, BlockPos pos, String dishId, List<String> fishIds) {
        return request(player, pos, dishId, fishIds, 1);
    }

    /** Wie oben, dazu {@code amount}: so viele Ladungen auf einmal (seit 1.1, nur in der einfachen Küche – sonst zählt eine). */
    public static int request(ServerPlayer player, BlockPos pos, String dishId, List<String> fishIds, int amount) {
        Meal meal = Dishes.byId(dishId);
        if (meal == null) {
            meal = HomeCooking.byId(dishId);
        }
        if (meal == null || !atStation(player, pos, meal)) {
            return -1;
        }
        // seit 1.0 Beta 11: nur, was man auf dieser Welt gelernt hat (Rezeptkarten), oder die Grundgerichte
        if (meal instanceof Dish dish && !KitchenRecipes.mayCook(player, dish)) {
            player.sendOverlayMessage(Component.translatable("kitchen.kingdomsatwar.unknown").withStyle(ChatFormatting.RED));
            return -1;
        }
        int loads = meal instanceof HomeDish home ? Math.clamp(amount, 1, home.most()) : 1;
        List<Item> choice = new ArrayList<>();
        for (String id : fishIds) {
            Identifier key = Identifier.tryParse(id);
            choice.add(key == null ? net.minecraft.world.item.Items.AIR : BuiltInRegistries.ITEM.getValue(key));
        }
        Plan plan = plan(player, meal, choice, loads);
        if (plan == null) {
            player.sendOverlayMessage(Component.translatable("kitchen.kingdomsatwar.missing").withStyle(ChatFormatting.RED));
            return -1;
        }
        int id = nextId++;
        long seed = player.getRandom().nextLong();
        SESSIONS.put(player.getUUID(), new Session(id, pos.immutable(), meal, loads, plan.fish(), seed, player.level().getGameTime()));
        ServerLevel level = player.level();
        KitchenStationBlock.kindle(level, pos);
        level.playSound(null, pos, switch (meal.station()) {
            case STOVE -> SoundEvents.FIRECHARGE_USE;
            case OVEN -> SoundEvents.FURNACE_FIRE_CRACKLE;
            case BOARD -> SoundEvents.WOOD_PLACE;
        }, SoundSource.BLOCKS, 0.6f, 1.1f);
        ModNetwork.send(player, new CookStartPayload(id, seed));
        return id;
    }

    /** Der Samen des laufenden Kochgangs (für Tests), oder 0. */
    public static long seed(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        return session == null ? 0L : session.seed();
    }

    /** Die Minispiele sind gespielt ({@code scores} leer: abgebrochen). */
    public static void result(ServerPlayer player, int id, List<Integer> scores) {
        result(player, id, scores, player.level().getGameTime());
    }

    /** Wie {@link #result(ServerPlayer, int, List)}, mit der Uhrzeit (für Tests). Gibt die Güte zurück, wenn etwas gekocht wurde. */
    public static @Nullable DishQuality result(ServerPlayer player, int id, List<Integer> scores, long now) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || session.id() != id) {
            return null;
        }
        SESSIONS.remove(player.getUUID());
        if (scores.isEmpty()) {
            return null;
        }
        Meal meal = session.meal();
        if (!atStation(player, session.pos(), meal) || scores.size() != meal.games().size()) {
            fail(player, id, "kitchen.kingdomsatwar.away");
            return null;
        }
        if (now - session.start() < meal.minTicks()) {
            // schneller, als ein Mensch spielen kann: Es gelingt nichts
            fail(player, id, "kitchen.kingdomsatwar.rushed");
            return null;
        }
        Plan plan = plan(player, meal, session.fish(), session.amount());
        if (plan == null) {
            fail(player, id, "kitchen.kingdomsatwar.missing");
            return null;
        }
        int[] points = new int[scores.size()];
        for (int i = 0; i < points.length; i++) {
            points[i] = Math.clamp(scores.get(i), 0, 100);
        }
        int score = DishQuality.score(points, plan.rarest());
        DishQuality quality = DishQuality.of(score);
        consume(player, plan);
        int count = meal.portions();
        switch (meal) {
            case Dish dish -> {
                player.getInventory().placeItemBackInInventory(dish.make(quality, dish.portions()), Prediction.SERVER_ONLY);
                celebrate(player, session.pos(), dish, quality);
            }
            case HomeDish home -> count = serve(player, session.pos(), home, session.amount(), score);
        }
        ModNetwork.send(player, new CookDonePayload(id, quality.ordinal(), count, score));
        return quality;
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
        level.playSound(null, pos, dish.station() == Station.BOARD ? SoundEvents.ITEM_FRAME_ADD_ITEM : SoundEvents.FURNACE_FIRE_CRACKLE,
                SoundSource.BLOCKS, 0.8f, 1.2f);
        level.sendParticles(ParticleTypes.WHITE_SMOKE, above.x, above.y, above.z, 6, 0.2, 0.1, 0.2, 0.01);
        player.sendOverlayMessage(Component.translatable("kitchen.kingdomsatwar.home.done", count, dish.title())
                .withStyle(count < dish.portions() * amount ? ChatFormatting.RED : ChatFormatting.GREEN));
        return count;
    }

    private static void fail(ServerPlayer player, int id, String key) {
        player.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.RED));
        ModNetwork.send(player, new CookDonePayload(id, -1, 0, 0));
    }

    /** Nimmt, was der Plan verlangt; Flaschen, Eimer und dergleichen kommen leer zurück. */
    private static void consume(ServerPlayer player, Plan plan) {
        Inventory inventory = player.getInventory();
        List<ItemStack> back = new ArrayList<>();
        for (Take take : plan.takes()) {
            ItemStack taken = inventory.removeItem(take.slot(), take.count());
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

    /** Es duftet: Klang und Rauch an der Kochstelle, ab köstlich funkelt es; dazu die Fortschritte. */
    private static void celebrate(ServerPlayer player, BlockPos pos, Dish dish, DishQuality quality) {
        ServerLevel level = player.level();
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.0;
        double z = pos.getZ() + 0.5;
        level.playSound(null, pos, dish.station() == Station.BOARD ? SoundEvents.ITEM_FRAME_ADD_ITEM : SoundEvents.FURNACE_FIRE_CRACKLE,
                SoundSource.BLOCKS, 0.8f, 1.2f);
        level.sendParticles(ParticleTypes.WHITE_SMOKE, x, y, z, 6, 0.2, 0.1, 0.2, 0.01);
        if (quality.ordinal() >= DishQuality.DELICIOUS.ordinal()) {
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y + 0.1, z, 8 + quality.ordinal() * 4, 0.35, 0.2, 0.35, 0.0);
            level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.4f, 1.4f);
        }
        player.sendOverlayMessage(Component.translatable("kitchen.kingdomsatwar.done", dish.portions(), Component.translatable(dish.translationKey()),
                Component.translatable(quality.translationKey())).withStyle(quality.color));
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
        SESSIONS.remove(event.getEntity().getUUID());
    }
}
