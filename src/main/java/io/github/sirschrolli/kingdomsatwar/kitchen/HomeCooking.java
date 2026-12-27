package io.github.sirschrolli.kingdomsatwar.kitchen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowItems;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.UseRemainder;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die einfache Küche (seit 1.1, gewünscht: „alle Essenssachen, die man kochen muss oder herstellen kann, über Kochblöcke“): Kein Rezept
 * der Werkbank, der Öfen und des Lagerfeuers ergibt mehr Essen. Statt Listen von Hand zu führen, sortiert {@link #sort} beim Laden alle
 * solchen Rezepte aus – Minecrafts, unsere und die anderer Mods und Datenpakete – und macht aus jedem ein {@link HomeDish} an Herd,
 * Backofen oder Schneidebrett, mit denselben Zutaten und demselben Ergebnis.
 *
 * <p>Umpacken bleibt, wo es war (Seetangblock und Seetang, Honigblock und Flaschen, Kisten und Säcke): Lässt sich das Ergebnis wieder
 * genau in die eine Zutat packen, ist es kein Kochen.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class HomeCooking {
    /** Woraus Essen verschwindet – in dieser Reihenfolge, damit von Ofen, Räucherofen und Lagerfeuer eines übrig bleibt. */
    private static final List<RecipeType<?>> PLACES = List.of(RecipeType.SMELTING, RecipeType.SMOKING, RecipeType.CAMPFIRE_COOKING,
            RecipeType.BLASTING, RecipeType.CRAFTING);
    private static final ContextMap NOWHERE = ContextMap.builder().buildAndValidate(SlotDisplayContext.CONTEXT);

    private static volatile List<HomeDish> dishes = List.of();
    private static volatile List<RecipeHolder<?>> moved = List.of();

    private HomeCooking() {}

    /** Die einfachen Gerichte dieses Servers. */
    public static List<HomeDish> all() {
        return dishes;
    }

    /** Die einfachen Gerichte einer Kochstelle (höchstens so viele, wie {@code KitchenOpenPayload} überträgt – mehr hat nur ein riesiges Modpaket). */
    public static List<HomeDish> of(Station station) {
        return dishes.stream().filter(dish -> dish.station() == station).limit(1024).toList();
    }

    public static @Nullable HomeDish byId(String id) {
        for (HomeDish dish : dishes) {
            if (dish.id().equals(id)) {
                return dish;
            }
        }
        return null;
    }

    /** Die Rezepte, die an die Kochstellen gewandert sind (für Spieltests). */
    public static List<RecipeHolder<?>> moved() {
        return moved;
    }

    /** Gibt es das Rezept {@code key} – geblieben oder an eine Kochstelle gewandert (für Spieltests)? */
    public static boolean exists(RecipeMap recipes, ResourceKey<Recipe<?>> key) {
        return recipes.byKey(key) != null || moved.stream().anyMatch(holder -> holder.id().equals(key));
    }

    /** Essen – dazu Kuchen und Festmahl, die man als Block hinstellt und die darum keinen Nährwert nennen. */
    public static boolean isFood(ItemStack stack) {
        return !stack.isEmpty() && (stack.has(DataComponents.FOOD) || stack.is(Items.CAKE) || stack.is(ModBlocks.FEAST.asItem()));
    }

    /** Darf man am Lagerfeuer noch Essen garen (Einstellung {@code campfireCooksFood}, von Haus aus nicht)? */
    public static boolean campfire() {
        return ModServerConfig.SPEC.isLoaded() ? ModServerConfig.CAMPFIRE_COOKS_FOOD.get() : ModServerConfig.CAMPFIRE_COOKS_FOOD.getDefault();
    }

    // =====================================================================================
    // Aussortieren
    // =====================================================================================

    /** Nimmt alle Rezepte heraus, die Essen ergeben, und macht sie zu Gerichten der einfachen Küche. Gibt die übrigen zurück. */
    public static RecipeMap sort(RecipeMap all) {
        // was sich woraus packen lässt (Seetangblock aus neunmal Seetang)
        Map<Item, List<List<Ingredient>>> packs = new HashMap<>();
        Map<RecipeHolder<?>, ItemStack> made = new LinkedHashMap<>();
        for (RecipeHolder<?> holder : all.values()) {
            Recipe<?> recipe = holder.value();
            // (besondere Rezepte rechnen ihr Ergebnis erst aus dem Eingelegten aus – die kann keine Liste von Zutaten ersetzen)
            ItemStack output = PLACES.contains(recipe.getType()) && !recipe.isSpecial() ? output(recipe) : ItemStack.EMPTY;
            made.put(holder, output);
            if (recipe.getType() == RecipeType.CRAFTING && !output.isEmpty()) {
                packs.computeIfAbsent(output.getItem(), item -> new ArrayList<>()).add(recipe.placementInfo().ingredients());
            }
        }
        boolean campfire = campfire();
        List<RecipeHolder<?>> stay = new ArrayList<>();
        List<RecipeHolder<?>> gone = new ArrayList<>();
        made.forEach((holder, output) -> {
            List<Ingredient> parts = isFood(output) ? holder.value().placementInfo().ingredients() : List.of();
            if (parts.isEmpty() || unpacks(output, parts, packs) || givesBack(holder.value())) {
                stay.add(holder);
                return;
            }
            gone.add(holder);
            if (campfire && holder.value().getType() == RecipeType.CAMPFIRE_COOKING) {
                stay.add(holder);
            }
        });
        moved = List.copyOf(gone);
        dishes = dishes(gone);
        KingdomsAtWar.LOGGER.info("Einfache Küche: {} Rezepte mit Essen aus Werkbank und Öfen genommen, {} Gerichte an den Kochstellen", gone.size(),
                dishes.size());
        return RecipeMap.createClient(stay);
    }

    /** Was ein Rezept ergibt (leer, wenn es das nicht verrät – Karten, Feuerwerk, Färben …). */
    private static ItemStack output(Recipe<?> recipe) {
        try {
            for (RecipeDisplay display : recipe.display()) {
                ItemStack stack = display.result().resolveForFirstStack(NOWHERE);
                if (!stack.isEmpty()) {
                    return stack;
                }
            }
        } catch (RuntimeException e) {
            // ein Rezept einer anderen Mod, das zum Anzeigen mehr wissen will: Das lassen wir, wo es ist
            KingdomsAtWar.LOGGER.debug("Rezept ohne lesbares Ergebnis: {}", recipe, e);
        }
        return ItemStack.EMPTY;
    }

    /** Ist das bloßes Umpacken? Aus einer einzigen Sache (Flaschen zählen nicht), die man aus genau diesem Essen packt. */
    private static boolean unpacks(ItemStack food, List<Ingredient> parts, Map<Item, List<List<Ingredient>>> packs) {
        UseRemainder left = food.get(DataComponents.USE_REMAINDER);
        Holder<Item> vessel = left == null ? null : left.convertInto().item();
        Ingredient pack = null;
        for (Ingredient part : parts) {
            if (vessel != null && part.acceptsItem(vessel)) {
                continue;
            }
            if (pack != null || part.items().limit(2).count() != 1) {
                return false;
            }
            pack = part;
        }
        if (pack == null) {
            return false;
        }
        for (List<Ingredient> wrapped : packs.getOrDefault(pack.items().findFirst().orElseThrow().value(), List.of())) {
            if (!wrapped.isEmpty() && wrapped.stream().allMatch(part -> part.test(food))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Bestimmt das Rezept selbst, was im Gitter übrig bleibt (das abgenutzte Messer einer anderen Mod)? Die Kochstelle wüsste das nicht und
     * nähme das Messer ganz weg – also bleibt so ein Rezept an der Werkbank. Minecrafts und unsere Essensrezepte tun das nie.
     */
    private static boolean givesBack(Recipe<?> recipe) {
        if (!(recipe instanceof CraftingRecipe)) {
            return false;
        }
        try {
            return recipe.getClass().getMethod("getRemainingItems", CraftingInput.class).getDeclaringClass() != CraftingRecipe.class;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    // =====================================================================================
    // Gerichte daraus machen
    // =====================================================================================

    private static List<HomeDish> dishes(List<RecipeHolder<?>> recipes) {
        List<RecipeHolder<?>> order = new ArrayList<>(recipes);
        order.sort(Comparator.comparingInt((RecipeHolder<?> holder) -> PLACES.indexOf(holder.value().getType()))
                .thenComparing(holder -> !holder.id().identifier().getNamespace().equals(Identifier.DEFAULT_NAMESPACE))
                .thenComparing(holder -> holder.id().identifier().toString()));
        List<HomeDish> list = new ArrayList<>();
        for (RecipeHolder<?> holder : order) {
            HomeDish dish = dish(holder.id().identifier().toString(), holder.value());
            if (!merge(list, dish)) {
                list.add(dish);
            }
        }
        return List.copyOf(list);
    }

    private static HomeDish dish(String id, Recipe<?> recipe) {
        Map<Ingredient, Integer> counts = new LinkedHashMap<>();
        for (Ingredient part : recipe.placementInfo().ingredients()) {
            counts.merge(part, 1, Integer::sum);
        }
        List<Dish.Need> needs = new ArrayList<>();
        counts.forEach((part, count) -> needs.add(Dish.Need.of(part, count)));
        // was am wenigsten Auswahl lässt, zuerst – sonst nähme „irgendein Pilz“ den einen weg, den das Rezept genau verlangt
        needs.sort(Comparator.comparingLong(need -> need.ingredient().items().count()));
        ItemStack result = output(recipe);
        String name = BuiltInRegistries.ITEM.getKey(result.getItem()).getPath();
        boolean dough = name.contains("bread") || uses(needs, Items.WHEAT) || uses(needs, Cuisine.FLOUR.get()) || uses(needs, ShadowItems.DUSKGRAIN.get())
                || uses(needs, Items.EGG);
        Station station;
        CookGame game;
        if (recipe instanceof AbstractCookingRecipe) {
            // Kartoffeln, Knollen, Seetang und Zwieback kommen in den Backofen, Fleisch und Fisch in die Pfanne
            boolean baked = Stream.of("potato", "tuber", "kelp", "hardtack", "bread").anyMatch(name::contains);
            station = baked ? Station.OVEN : Station.STOVE;
            game = baked ? CookGame.HEAT : CookGame.FLIP;
        } else if (uses(needs, Items.BOWL) && !name.contains("salad")) {
            station = Station.STOVE;
            game = CookGame.STIR;
        } else if (uses(needs, Items.STICK) || name.contains("pancake")) {
            station = Station.STOVE;
            game = CookGame.FLIP;
        } else if (dough) {
            station = Station.OVEN;
            game = CookGame.HEAT;
        } else if (uses(needs, Items.SUGAR) && !name.contains("juice")) {
            // Marmelade, Tee und Bonbons: im Topf
            station = Station.STOVE;
            game = CookGame.STIR;
        } else {
            station = Station.BOARD;
            game = CookGame.CHOP;
        }
        return new HomeDish(id, station, game, List.copyOf(needs), result, recipe instanceof AbstractCookingRecipe cooking ? cooking.experience() : 0.0f);
    }

    private static boolean uses(List<Dish.Need> needs, Item item) {
        ItemStack stack = new ItemStack(item);
        return needs.stream().anyMatch(need -> need.matches(stack));
    }

    /**
     * Gibt es das Gericht schon? Dasselbe aus Ofen, Räucherofen und Lagerfeuer wird eines; und unterscheiden sich zwei nur in einer Zutat
     * (Kaninchenragout mit braunem, rotem oder Holzpilz), wird daraus eines, in das jede davon passt.
     */
    private static boolean merge(List<HomeDish> list, HomeDish dish) {
        for (int i = 0; i < list.size(); i++) {
            HomeDish other = list.get(i);
            if (other.portions() != dish.portions() || !ItemStack.isSameItemSameComponents(other.result(), dish.result())
                    || other.needs().size() != dish.needs().size()) {
                continue;
            }
            int differs = -1;
            int differences = 0;
            for (int n = 0; n < dish.needs().size(); n++) {
                if (!other.needs().get(n).equals(dish.needs().get(n))) {
                    differs = n;
                    differences++;
                }
            }
            if (differences == 0) {
                return true;
            }
            if (differences > 1) {
                continue;
            }
            Dish.Need a = other.needs().get(differs);
            Dish.Need b = dish.needs().get(differs);
            if (a.count() != b.count() || a.ingredient().isCustom() || b.ingredient().isCustom()) {
                continue;
            }
            List<Dish.Need> needs = new ArrayList<>(other.needs());
            needs.set(differs, Dish.Need.of(Ingredient.of(Stream.concat(a.ingredient().items(), b.ingredient().items()).map(Holder::value).distinct()), a.count()));
            list.set(i, new HomeDish(other.id(), other.station(), other.game(), List.copyOf(needs), other.result(),
                    Math.max(other.experience(), dish.experience())));
            return true;
        }
        return false;
    }

    /**
     * Was aus {@code full} Stück wird: Misslingt es, geht ein Teil verloren (höchstens ein Viertel, ein einzelnes nie), gelingt es
     * meisterhaft, kommt eins von acht dazu – außer bei Goldenem, das wäre geschenktes Gold.
     */
    public static int yield(HomeDish dish, int full, int score) {
        if (score < DishQuality.GOOD_FROM) {
            return full - full * (DishQuality.GOOD_FROM - Math.max(0, score)) / (4 * DishQuality.GOOD_FROM);
        }
        boolean gold = uses(dish.needs(), Items.GOLD_INGOT) || uses(dish.needs(), Items.GOLD_NUGGET);
        return score >= DishQuality.MASTERFUL_FROM && !gold ? full + full / 8 : full;
    }

    // =====================================================================================
    // Ereignisse
    // =====================================================================================

    /** Die Rezepte sind schon sortiert, ehe die Einstellungen der Welt gelesen sind: Erlauben sie das Lagerfeuer, wird neu sortiert. */
    @SubscribeEvent
    static void onServerAboutToStart(ServerAboutToStartEvent event) {
        if (campfire()) {
            MinecraftServer server = event.getServer();
            server.getRecipeManager().finalizeRecipeLoading(server.getWorldData().enabledFeatures());
        }
    }

    /** Wer die Zutaten eines Essens in die Werkbank legt, erfährt, an welcher Kochstelle es jetzt entsteht (statt dass wortlos nichts geschieht). */
    public static void hint(ServerPlayer player, CraftingInput grid) {
        for (RecipeHolder<?> holder : moved) {
            if (holder.value() instanceof CraftingRecipe recipe && recipe.matches(grid, player.level())) {
                ItemStack made = output(recipe);
                for (HomeDish dish : dishes) {
                    if (ItemStack.isSameItemSameComponents(dish.result(), made)) {
                        player.sendOverlayMessage(Component.translatable("kitchen.kingdomsatwar.home.instead", made.getHoverName(),
                                Component.translatable(dish.station().translationKey())).withStyle(ChatFormatting.GOLD));
                        return;
                    }
                }
            }
        }
    }

    /** Wer rohes Essen an einen Ofen oder ein Lagerfeuer trägt, erfährt, wo es jetzt gar wird. */
    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getItemStack().isEmpty()) {
            return;
        }
        BlockState state = event.getLevel().getBlockState(event.getPos());
        boolean fire = state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE);
        if (!(fire && !campfire()) && !state.is(Blocks.FURNACE) && !state.is(Blocks.SMOKER)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        for (HomeDish dish : dishes) {
            if (dish.experience() > 0.0f && dish.needs().size() == 1 && dish.needs().get(0).matches(stack)) {
                player.sendOverlayMessage(Component.translatable("kitchen.kingdomsatwar.home.elsewhere",
                        Component.translatable(dish.station().translationKey())).withStyle(ChatFormatting.GOLD));
                return;
            }
        }
    }
}
