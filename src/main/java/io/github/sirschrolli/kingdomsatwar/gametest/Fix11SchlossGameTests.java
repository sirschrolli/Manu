package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.enchant.ExactIngredients;
import io.github.sirschrolli.kingdomsatwar.lock.BarrelLock;
import io.github.sirschrolli.kingdomsatwar.lock.BarrelLocks;
import io.github.sirschrolli.kingdomsatwar.registry.Locks;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.sky.BloodMoon;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Tests zu Version 1.1: seltenere Blutmondsplitter, das Leere verzauberte Buch, das Fassschloss. */
final class Fix11SchlossGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARDS =
            ModGameTests.TEST_FUNCTIONS.register("fix11_blood_moon_shards", () -> Fix11SchlossGameTests::shards);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENDING_COPY =
            ModGameTests.TEST_FUNCTIONS.register("fix11_mending_copy", () -> Fix11SchlossGameTests::mendingCopy);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECIPE_BOOK =
            ModGameTests.TEST_FUNCTIONS.register("fix11_mending_recipe_book", () -> Fix11SchlossGameTests::recipeBook);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BARREL_LOCK =
            ModGameTests.TEST_FUNCTIONS.register("fix11_barrel_lock", () -> Fix11SchlossGameTests::barrelLock);

    private Fix11SchlossGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SHARDS, MENDING_COPY, RECIPE_BOOK, BARREL_LOCK)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein Splitter ist selten, aber zu finden: Für das Amulett (vier Stück) genügen ein paar hundert Monster. */
    private static void shards(GameTestHelper helper) {
        helper.assertTrue(BloodMoon.SHARD_CHANCE > 0.005f && BloodMoon.SHARD_CHANCE < 0.025f, "Blutmondsplitter: " + BloodMoon.SHARD_CHANCE);
        helper.succeed();
    }

    // =====================================================================================
    // Reparatur verdoppeln
    // =====================================================================================

    /** Ein verzaubertes Buch mit genau diesen Verzauberungen (je Stufe 1). */
    @SafeVarargs
    private static ItemStack book(ServerLevel level, ResourceKey<Enchantment>... enchantments) {
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (ResourceKey<Enchantment> enchantment : enchantments) {
            stored.set(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), 1);
        }
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        return book;
    }

    /** Neun Felder: {@code above} oben in der Mitte, {@code middle} in der Mitte, sonst überall {@code around}. */
    private static CraftingInput grid(ItemStack above, ItemStack middle, ItemStack around) {
        List<ItemStack> slots = new ArrayList<>();
        for (int slot = 0; slot < 9; slot++) {
            slots.add(slot == 1 ? above.copy() : slot == 4 ? middle.copy() : around.copy());
        }
        return CraftingInput.of(3, 3, slots);
    }

    private static Optional<RecipeHolder<CraftingRecipe>> recipe(ServerLevel level, CraftingInput input) {
        return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level);
    }

    /** Buch in acht Goldmünzen = leeres verzaubertes Buch; damit entsteht ein zweites Buch mit Reparatur, und das erste bleibt liegen. */
    private static void mendingCopy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack gold = new ItemStack(ModItems.GOLD_COIN.get());
        CraftingInput coins = grid(gold, new ItemStack(Items.BOOK), gold);
        ItemStack blank = recipe(level, coins).map(r -> r.value().assemble(coins)).orElse(ItemStack.EMPTY);
        helper.assertTrue(blank.is(Locks.BLANK_ENCHANTED_BOOK.get()) && blank.getCount() == 1, "Buch in acht Goldmünzen ergibt " + blank);

        ItemStack mending = book(level, Enchantments.MENDING);
        ItemStack bottle = new ItemStack(Items.EXPERIENCE_BOTTLE);
        CraftingInput copy = grid(mending, blank, bottle);
        var found = recipe(level, copy);
        helper.assertTrue(found.isPresent(), "Reparatur lässt sich nicht abschreiben");
        ItemStack made = found.get().value().assemble(copy);
        helper.assertTrue(made.getCount() == 1 && ItemStack.isSameItemSameComponents(made, mending), "Heraus kommt " + made);
        var left = found.get().value().getRemainingItems(copy);
        for (int slot = 0; slot < 9; slot++) {
            boolean original = slot == 1;
            helper.assertTrue(original ? ItemStack.isSameItemSameComponents(left.get(slot), mending) : left.get(slot).isEmpty(),
                    "Feld " + slot + " danach: " + left.get(slot));
        }

        helper.assertTrue(recipe(level, grid(book(level, Enchantments.SHARPNESS), blank, bottle)).isEmpty(), "Schärfe lässt sich abschreiben");
        helper.assertTrue(recipe(level, grid(book(level, Enchantments.MENDING, Enchantments.UNBREAKING), blank, bottle)).isEmpty(),
                "Ein Buch mit Reparatur und Haltbarkeit lässt sich abschreiben");
        helper.assertTrue(recipe(level, grid(mending, new ItemStack(Items.BOOK), bottle)).isEmpty(), "Es geht auch mit einem gewöhnlichen Buch");
        helper.succeed();
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameComponents(a, b);
    }

    /**
     * „Reparatur abschreiben“ aus dem Rezeptbuch (1.1.5): Wer nur ein Buch mit Schutz hat, für den ist es nicht machbar, und ins Feld kommt
     * nichts (gezeigt wird, was fehlt). Hat er beide, nimmt es das mit Reparatur, auch wenn das andere weiter vorn liegt, und heraus kommt
     * ein zweites. Andere Rezepte nehmen verzauberte Bücher wie bisher.
     */
    private static void recipeBook(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, "Abschreiber", 2.5, 2.5);
        Inventory bag = player.getInventory();
        bag.clearContent();
        ItemStack wrong = book(level, Enchantments.PROTECTION);
        ItemStack mending = book(level, Enchantments.MENDING);
        bag.setItem(0, wrong.copy());
        bag.setItem(1, new ItemStack(Locks.BLANK_ENCHANTED_BOOK.get()));
        bag.setItem(2, new ItemStack(Items.EXPERIENCE_BOTTLE, 64));
        RecipeHolder<?> recipe = level.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, KingdomsAtWar.id("mending_book_copy"))).orElseThrow();
        Optional<List<Ingredient>> needs = Optional.of(recipe.value().placementInfo().ingredients());
        CraftingMenu menu = new CraftingMenu(1, bag, ContainerLevelAccess.create(level, helper.absolutePos(new BlockPos(2, 1, 2))));

        helper.assertTrue(!ExactIngredients.available(needs, bag::getNonEquipmentItems), "Mit einem Buch „Schutz“ gilt das Rezept als machbar");
        var action = menu.handlePlacement(false, false, recipe, level, bag);
        helper.assertTrue(action == RecipeBookMenu.PostPlaceAction.PLACE_GHOST_RECIPE, "Statt zu zeigen, was fehlt: " + action);
        helper.assertTrue(menu.getInputGridSlots().stream().allMatch(slot -> slot.getItem().isEmpty()) && same(bag.getItem(0), wrong),
                "Das falsche Buch liegt im Feld: " + menu.getInputGridSlots().get(1).getItem());

        bag.setItem(3, mending.copy());
        helper.assertTrue(ExactIngredients.available(needs, bag::getNonEquipmentItems), "Mit dem Buch „Reparatur“ gilt es nicht als machbar");
        action = menu.handlePlacement(false, false, recipe, level, bag);
        helper.assertTrue(action == RecipeBookMenu.PostPlaceAction.NOTHING, "Ausgelegt wird es nicht: " + action);
        helper.assertTrue(same(menu.getInputGridSlots().get(1).getItem(), mending), "Oben liegt " + menu.getInputGridSlots().get(1).getItem());
        helper.assertTrue(same(menu.getResultSlot().getItem(), mending), "Heraus kommt " + menu.getResultSlot().getItem());
        helper.assertTrue(same(bag.getItem(0), wrong) && bag.getItem(3).isEmpty() && bag.getItem(2).getCount() == 57, "Aus dem Inventar fehlt etwas anderes");
        // sonst zählt jedes Buch wie bisher
        helper.assertTrue(Inventory.isUsableForCrafting(wrong) && ExactIngredients.fits(wrong), "Außerhalb dieses Rezepts zählt ein verzaubertes Buch nicht mehr");
        level.getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    // =====================================================================================
    // Fassschloss
    // =====================================================================================

    private static final int PIN = 407;

    private static ServerPlayer player(GameTestHelper helper, String name, double x, double z) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new EmbeddedChannel[1], 0);
        DungeonGameTests.vulnerable(player);
        player.getAbilities().invulnerable = true;   // (gleich geht neben ihm etwas hoch)
        Vec3 at = helper.absoluteVec(new Vec3(x, 1.0, z));
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        return player;
    }

    private static void click(ServerPlayer player, ServerLevel level, BlockPos pos) {
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
    }

    private static boolean looksInside(ServerPlayer player) {
        return player.containerMenu instanceof ChestMenu;
    }

    private static int dropped(ServerLevel level, BlockPos at, Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3.0), e -> e.getItem().is(item)).stream()
                .mapToInt(e -> e.getItem().getCount()).sum();
    }

    /**
     * Verschließen, falsche und richtige PIN, die Sperre nach fünf Fehlern; dann versuchen es ein Fremder mit der Hand, eine Explosion und
     * zwei Trichter; am Ende baut es ab, wer es verschlossen hat, und Inhalt und Schloss fallen heraus.
     */
    private static void barrelLock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(4, 3, 4));
        level.setBlock(at, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        ServerPlayer owner = player(helper, "fass-besitzer", 4.5, 2.5);
        ServerPlayer friend = player(helper, "fass-freund", 5.5, 2.5);
        Runnable cleanup = () -> {
            level.getServer().getPlayerList().remove(owner);
            level.getServer().getPlayerList().remove(friend);
        };
        if (!(level.getBlockEntity(at) instanceof BarrelBlockEntity barrel)) {
            cleanup.run();
            helper.fail("Hier steht kein Fass");
            return;
        }
        barrel.setItem(0, new ItemStack(Items.DIAMOND, 5));

        // verschließen: Der Klick mit dem Schloss öffnet das Fass nicht, und eines wird verbraucht
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Locks.BARREL_LOCK.get(), 2));
        click(owner, level, at);
        DungeonGameTests.check(helper, cleanup, !looksInside(owner), "Mit dem Schloss in der Hand geht das Fass auf");
        owner.getAbilities().mayBuild = false;
        BarrelLocks.handle(owner, at, BarrelLocks.Action.LOCK, PIN);
        owner.getAbilities().mayBuild = true;
        DungeonGameTests.check(helper, cleanup, !BarrelLocks.locked(barrel), "Im Abenteuermodus lässt sich ein Fass verschließen");
        BarrelLocks.handle(owner, at, BarrelLocks.Action.LOCK, PIN);
        DungeonGameTests.check(helper, cleanup, BarrelLocks.locked(barrel) && owner.getMainHandItem().getCount() == 1,
                "Verschlossen: " + BarrelLocks.locked(barrel) + ", übrige Schlösser: " + owner.getMainHandItem().getCount());
        BarrelLock lock = BarrelLocks.of(barrel);

        // die PIN bleibt auf dem Server, und das Schloss wird mit dem Fass gespeichert
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
        BarrelLock.STREAM_CODEC.encode(buffer, lock);
        BarrelLock seen = BarrelLock.STREAM_CODEC.decode(buffer);
        buffer.release();
        DungeonGameTests.check(helper, cleanup, seen.owner().equals(owner.getUUID()) && seen.pin() != PIN, "Der Client erfährt die PIN");
        DungeonGameTests.check(helper, cleanup, barrel.saveWithoutMetadata(level.registryAccess()).toString().contains(String.valueOf(PIN)),
                "Das Schloss wird nicht mit dem Fass gespeichert");

        // auch wer es im Kreativmodus samt Inhalt aufnimmt (Strg und Mitteltaste), erfährt weder die PIN noch den Inhalt
        TagValueOutput copied = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        barrel.saveCustomOnly(copied);
        barrel.removeComponentsFromTag(copied);
        CompoundTag tag = copied.buildResult();
        DungeonGameTests.check(helper, cleanup, !tag.contains("neoforge:attachments") && !tag.contains("Items")
                && !barrel.collectComponents().getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItems().iterator().hasNext(),
                "Das aufgenommene Fass verrät PIN oder Inhalt: " + tag.keySet());

        // jeder Klick fragt nach der PIN, auch beim Besitzer; mit der falschen bleibt es zu, mit der richtigen geht es auf
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(owner, level, at);
        click(friend, level, at);
        DungeonGameTests.check(helper, cleanup, !looksInside(owner) && !looksInside(friend), "Ein Klick öffnet das verschlossene Fass");
        BarrelLocks.handle(friend, at, BarrelLocks.Action.OPEN, PIN + 1);
        DungeonGameTests.check(helper, cleanup, !looksInside(friend), "Die falsche PIN öffnet das Fass");
        BarrelLocks.handle(friend, at, BarrelLocks.Action.OPEN, PIN);
        DungeonGameTests.check(helper, cleanup, looksInside(friend), "Die richtige PIN öffnet das Fass nicht");
        friend.closeContainer();

        // fünfmal falsch: Pause – für den, der falsch lag, nicht für die anderen; und es hilft ihm nichts, dazwischen sein eigenes Fass zu öffnen
        BlockPos own = helper.absolutePos(new BlockPos(6, 3, 4));
        level.setBlock(own, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        friend.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Locks.BARREL_LOCK.get()));
        BarrelLocks.handle(friend, own, BarrelLocks.Action.LOCK, 2);
        for (int i = 0; i < BarrelLocks.TRIES; i++) {
            BarrelLocks.handle(friend, own, BarrelLocks.Action.OPEN, 2);
            DungeonGameTests.check(helper, cleanup, looksInside(friend), "Nach " + i + " Fehlern geht das eigene Fass nicht auf");
            friend.closeContainer();
            BarrelLocks.handle(friend, at, BarrelLocks.Action.CHECK, 1);
        }
        BarrelLocks.handle(friend, at, BarrelLocks.Action.OPEN, PIN);
        DungeonGameTests.check(helper, cleanup, !looksInside(friend), "Nach fünf Fehlern gibt es keine Pause");
        level.setBlock(own, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        BarrelLocks.handle(owner, at, BarrelLocks.Action.OPEN, PIN);
        DungeonGameTests.check(helper, cleanup, looksInside(owner), "Die Pause des einen sperrt auch den anderen aus");
        owner.closeContainer();

        // niemand bricht es auf, und für Bürger und Plünderer ist es keine Truhe
        DungeonGameTests.check(helper, cleanup, !friend.gameMode.destroyBlock(at) && level.getBlockState(at).is(Blocks.BARREL),
                "Ein Fremder baut das verschlossene Fass ab");
        level.explode(null, at.getX() + 0.5, at.getY() + 1.6, at.getZ() + 0.5, 3.0f, Level.ExplosionInteraction.BLOCK);
        DungeonGameTests.check(helper, cleanup, level.getBlockEntity(at) == barrel && barrel.getItem(0).getCount() == 5,
                "Die Explosion hat das verschlossene Fass zerstört");
        DungeonGameTests.check(helper, cleanup, BarrelLocks.container(barrel) == null, "Bürger und Plünderer dürfen an das verschlossene Fass");

        // ein Trichter darunter, einer darüber (mit einem Stein)
        level.setBlock(at.below(), Blocks.HOPPER.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(at.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN), Block.UPDATE_ALL);
        ((Container) level.getBlockEntity(at.above())).setItem(0, new ItemStack(Items.STONE));
        helper.runAfterDelay(40, () -> {
            Container below = (Container) level.getBlockEntity(at.below());
            Container above = (Container) level.getBlockEntity(at.above());
            DungeonGameTests.check(helper, cleanup, below != null && below.isEmpty() && barrel.getItem(0).getCount() == 5,
                    "Der Trichter zieht aus dem verschlossenen Fass");
            DungeonGameTests.check(helper, cleanup, above != null && !above.isEmpty() && barrel.getItem(1).isEmpty(),
                    "Der Trichter schiebt in das verschlossene Fass");
            level.setBlock(at.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(at.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

            // das Schloss abnehmen und wieder anbringen
            owner.getInventory().clearContent();
            BarrelLocks.handle(owner, at, BarrelLocks.Action.REMOVE, PIN);
            DungeonGameTests.check(helper, cleanup, !BarrelLocks.locked(barrel) && owner.getInventory().countItem(Locks.BARREL_LOCK.get()) == 1,
                    "Das Schloss lässt sich nicht abnehmen");
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Locks.BARREL_LOCK.get()));
            BarrelLocks.handle(owner, at, BarrelLocks.Action.LOCK, PIN);

            // wer es verschlossen hat, baut es ab – auch ohne die PIN zu kennen
            boolean broken = owner.gameMode.destroyBlock(at);
            DungeonGameTests.check(helper, cleanup, broken && level.getBlockState(at).isAir(), "Der Besitzer kann sein Fass nicht abbauen");
            int diamonds = dropped(level, at, Items.DIAMOND);
            int locks = dropped(level, at, Locks.BARREL_LOCK.get());
            DungeonGameTests.check(helper, cleanup, diamonds == 5 && locks == 1, "Heraus fallen " + diamonds + " Diamanten und " + locks + " Schlösser");
            level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4.0)).forEach(ItemEntity::discard);
            cleanup.run();
            helper.succeed();
        });
    }
}
