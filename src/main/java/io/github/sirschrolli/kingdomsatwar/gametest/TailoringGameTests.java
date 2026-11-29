package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.registry.Tailoring;
import io.github.sirschrolli.kingdomsatwar.tailoring.Garment;
import io.github.sirschrolli.kingdomsatwar.tailoring.GarmentItem;
import io.github.sirschrolli.kingdomsatwar.tailoring.TailorTableMenu;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Schneiderei (2.2): Der Schneidertisch gibt einem Kleidungsstück Farbe und Wappen eines Banners (das Banner bleibt,
 * ein schlichtes Banner nimmt das Wappen ab); die Kleidung gehört auf ihren Zubehörplatz und lässt sich mit Rechtsklick
 * anlegen; färben wie Leder; die Rezepte gibt es.
 */
final class TailoringGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLE =
            ModGameTests.TEST_FUNCTIONS.register("tailoring_table", () -> TailoringGameTests::table);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WEAR =
            ModGameTests.TEST_FUNCTIONS.register("tailoring_wear", () -> TailoringGameTests::wear);

    private TailoringGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(TABLE, WEAR)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static ItemStack garment(Garment garment) {
        return new ItemStack(Tailoring.get(garment).get());
    }

    /** Ein Banner: blauer Grund mit gelbem Kreuz und rotem Rand. */
    private static ItemStack banner(ServerLevel level) {
        var patterns = level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
        Holder<BannerPattern> cross = patterns.getOrThrow(BannerPatterns.STRAIGHT_CROSS);
        Holder<BannerPattern> border = patterns.getOrThrow(BannerPatterns.BORDER);
        ItemStack banner = new ItemStack(Items.BANNER.pick(DyeColor.BLUE));
        banner.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers.Builder().add(cross, DyeColor.YELLOW).add(border, DyeColor.RED).build());
        return banner;
    }

    /** Der Schneidertisch: Farbe und Wappen vom Banner, das Banner bleibt, ein schlichtes Banner nimmt das Wappen ab. */
    private static void table(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack banner = banner(level);
        ItemStack cloak = TailorTableMenu.tailor(garment(Garment.CLOAK), banner);
        helper.assertTrue(cloak.getItem() instanceof GarmentItem, "Kein Umhang aus dem Schneidertisch");
        helper.assertTrue(GarmentItem.color(cloak) == GarmentItem.rgb(DyeColor.BLUE), "Der Umhang hat nicht die Farbe des Banners");
        helper.assertTrue(GarmentItem.patterns(cloak).layers().size() == 2, "Der Umhang trägt das Wappen nicht: " + GarmentItem.patterns(cloak));
        ItemStack plain = TailorTableMenu.tailor(cloak, new ItemStack(Items.BANNER.pick(DyeColor.WHITE)));
        helper.assertTrue(GarmentItem.patterns(plain).layers().isEmpty() && GarmentItem.color(plain) == GarmentItem.rgb(DyeColor.WHITE),
                "Ein schlichtes Banner nimmt das Wappen nicht ab");
        helper.assertTrue(TailorTableMenu.tailor(new ItemStack(Items.LEATHER_CHESTPLATE), banner).isEmpty(), "Der Schneidertisch nimmt Lederrüstung");
        // im Fenster: Ergebnis nehmen kostet das Stück, nicht das Banner
        helper.setBlock(4, 1, 4, Tailoring.TAILOR_TABLE.get());
        ServerPlayer player = VampireGameTests.survivor(helper, new Vec3(4.5, 1, 3.0));
        try {
            TailorTableMenu menu = new TailorTableMenu(1, player.getInventory(), ContainerLevelAccess.create(level, helper.absolutePos(new BlockPos(4, 1, 4))));
            menu.getSlot(TailorTableMenu.GARMENT).set(garment(Garment.TABARD));
            menu.getSlot(TailorTableMenu.BANNER).set(banner.copy());
            ItemStack result = menu.getSlot(TailorTableMenu.RESULT).getItem();
            helper.assertTrue(result.getItem() instanceof GarmentItem && GarmentItem.patterns(result).layers().size() == 2,
                    "Im Fenster entsteht kein Wappenrock mit Wappen: " + result);
            ItemStack taken = menu.getSlot(TailorTableMenu.RESULT).remove(1);
            menu.getSlot(TailorTableMenu.RESULT).onTake(player, taken);
            helper.assertTrue(menu.getSlot(TailorTableMenu.GARMENT).getItem().isEmpty(), "Der Wappenrock bleibt im Tisch liegen");
            helper.assertTrue(menu.getSlot(TailorTableMenu.BANNER).getItem().is(Items.BANNER.pick(DyeColor.BLUE)), "Das Banner ist verbraucht");
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /** Anziehen: jedes Stück auf seinen Platz, mit Rechtsklick; färben wie Leder; die Rezepte. */
    private static void wear(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        ServerLevel level = helper.getLevel();
        helper.assertTrue(AccessorySlot.of(garment(Garment.HOOD)) == AccessorySlot.HOOD && AccessorySlot.of(garment(Garment.TABARD)) == AccessorySlot.TABARD
                && AccessorySlot.of(garment(Garment.CLOAK)) == AccessorySlot.CLOAK, "Die Kleidung gehört nicht auf ihre Plätze");
        helper.assertFalse(AccessorySlot.RING.accepts(garment(Garment.CLOAK)), "Ein Umhang passt auf einen Ringplatz");
        ServerPlayer player = VampireGameTests.survivor(helper, new Vec3(4.5, 1, 4.5));
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, garment(Garment.CLOAK));
            player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(WornAccessories.of(player).get(AccessorySlot.CLOAK.first()).getItem() instanceof GarmentItem, "Der Umhang lässt sich nicht anziehen");
            helper.assertTrue(player.getMainHandItem().isEmpty(), "Der Umhang bleibt in der Hand");
            player.setItemInHand(InteractionHand.MAIN_HAND, garment(Garment.CLOAK));
            player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getMainHandItem().getCount() == 1, "Ein zweiter Umhang verschwindet");
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        // färben wie Leder
        var recipes = level.getServer().getRecipeManager();
        CraftingInput input = CraftingInput.of(2, 1, List.of(garment(Garment.TABARD), new ItemStack(Items.DYE.pick(DyeColor.RED))));
        var dyed = recipes.getRecipeFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(dyed.isPresent(), "Der Wappenrock lässt sich nicht färben");
        ItemStack red = dyed.get().value().assemble(input);
        helper.assertTrue(red.has(DataComponents.DYED_COLOR) && GarmentItem.color(red) != Garment.TABARD.defaultColor(), "Gefärbt hat er keine neue Farbe");
        for (String made : List.of("tailor_table", "hood", "tabard", "cloak", "cloak_dyed", "hood_dyed")) {
            ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, KingdomsAtWar.id(made));
            helper.assertTrue(recipes.recipeMap().byKey(key) != null, "Rezept fehlt: " + made);
        }
        helper.succeed();
    }
}
