package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.curse.Curse;
import io.github.sirschrolli.kingdomsatwar.curse.CurseEffects;
import io.github.sirschrolli.kingdomsatwar.curse.CursedItem;
import io.github.sirschrolli.kingdomsatwar.curse.Curses;
import io.github.sirschrolli.kingdomsatwar.curse.PriestEntity;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Cursed;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Runes;
import io.github.sirschrolli.kingdomsatwar.rune.Rune;
import io.github.sirschrolli.kingdomsatwar.rune.RuneForgeMenu;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillagePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der verfluchten Gegenstände (3.6.3): welche Flüche woran haften, die Kraft (bleibt auch gelöst), die Bindung, die Preise, keine
 * Rune auf Verfluchtem; der Blutzoll; Nimmersatt, Finsternis, Ruhelos; der Priester (mit zu wenig und genug Münzen, eine gebundene Rüstung
 * am Leib, nur im Gepäck); die Truhen der Grüfte; der Priester in der Kapelle (nicht im Vampirdorf).
 */
final class CurseGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ITEMS =
            ModGameTests.TEST_FUNCTIONS.register("curse_items", () -> CurseGameTests::items);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOLL =
            ModGameTests.TEST_FUNCTIONS.register("curse_toll", () -> CurseGameTests::toll);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BURDENS =
            ModGameTests.TEST_FUNCTIONS.register("curse_burdens", () -> CurseGameTests::burdens);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRIEST =
            ModGameTests.TEST_FUNCTIONS.register("curse_priest", () -> CurseGameTests::priest);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOOT =
            ModGameTests.TEST_FUNCTIONS.register("curse_loot", () -> CurseGameTests::loot);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAPEL =
            ModGameTests.TEST_FUNCTIONS.register("curse_chapel", () -> CurseGameTests::chapel);

    private CurseGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(ITEMS, TOLL, BURDENS, PRIEST, LOOT)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        event.registerTest(CHAPEL.getId(), new FunctionGameTestInstance(CHAPEL.key(),
                new TestData<>(environment, Level.OVERWORLD, TOWN, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
    }

    private static ItemStack cursed(GameTestHelper helper, net.minecraft.world.item.Item item, Curse curse) {
        return Curses.curse(new ItemStack(item), curse, helper.getLevel().registryAccess());
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.001;
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static boolean bound(ItemStack stack) {
        return EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }

    // =====================================================================================

    /** Welche Flüche woran haften, die Kraft am Stück (auch gelöst), die Bindung, die Preise; auf Verfluchtem hält keine Rune. */
    private static void items(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        helper.assertTrue(Curses.choices(sword).equals(List.of(Curse.BLOOD, Curse.HUNGER, Curse.RESTLESS, Curse.DARKNESS)),
                "Falsche Flüche für ein Schwert: " + Curses.choices(sword));
        helper.assertTrue(Curses.choices(chest).equals(List.of(Curse.BINDING, Curse.HUNGER, Curse.RESTLESS, Curse.DARKNESS)),
                "Falsche Flüche für einen Harnisch: " + Curses.choices(chest));
        helper.assertTrue(Curses.choices(new ItemStack(Items.IRON_PICKAXE)).isEmpty() && Curses.choices(new ItemStack(Items.ELYTRA)).isEmpty()
                && Curses.choices(new ItemStack(Items.BREAD)).isEmpty(), "Eine Spitzhacke, ein Elytra oder Brot lassen sich verfluchen");

        // eine verfluchte Waffe: +3 Schaden in der Haupthand
        ItemStack blood = Curses.curse(sword, Curse.BLOOD, registries);
        helper.assertTrue(Curses.cursed(blood) && !Curses.cursed(sword), "Der Fluch sitzt nicht am Schwert");
        double gain = blood.getAttributeModifiers().compute(Attributes.ATTACK_DAMAGE, 0.0, EquipmentSlot.MAINHAND)
                - sword.getAttributeModifiers().compute(Attributes.ATTACK_DAMAGE, 0.0, EquipmentSlot.MAINHAND);
        helper.assertTrue(near(gain, Curses.WEAPON_DAMAGE), "Die verfluchte Waffe trifft nicht +3: " + gain);
        helper.assertTrue(blood.getAttributeModifiers().compute(Attributes.ATTACK_DAMAGE, 0.0, EquipmentSlot.OFFHAND) == 0.0,
                "Die verfluchte Waffe wirkt in der Nebenhand");
        // ein verfluchtes Rüstungsteil: +2 Rüstung, +1 Härte; die Bindung hält es am Leib
        ItemStack bound = Curses.curse(chest, Curse.BINDING, registries);
        double armor = bound.getAttributeModifiers().compute(Attributes.ARMOR, 0.0, EquipmentSlot.CHEST)
                - chest.getAttributeModifiers().compute(Attributes.ARMOR, 0.0, EquipmentSlot.CHEST);
        double tough = bound.getAttributeModifiers().compute(Attributes.ARMOR_TOUGHNESS, 0.0, EquipmentSlot.CHEST)
                - chest.getAttributeModifiers().compute(Attributes.ARMOR_TOUGHNESS, 0.0, EquipmentSlot.CHEST);
        helper.assertTrue(near(armor, Curses.ARMOR) && near(tough, Curses.TOUGHNESS), "Der verfluchte Harnisch schützt nicht mehr: " + armor + "/" + tough);
        helper.assertTrue(bound(bound) && !bound(Curses.curse(chest, Curse.HUNGER, registries)), "Die Bindung hält nicht (oder jeder Fluch bindet)");
        // gelöst: kein Fluch mehr, keine Bindung, die Kraft bleibt
        ItemStack freed = Curses.lift(bound);
        CursedItem state = Curses.of(freed);
        helper.assertTrue(state != null && state.lifted() && state.curse() == Curse.BINDING && !Curses.cursed(freed), "Der Fluch ist nicht gelöst");
        helper.assertFalse(bound(freed), "Die Bindung bleibt nach dem Lösen");
        double kept = freed.getAttributeModifiers().compute(Attributes.ARMOR, 0.0, EquipmentSlot.CHEST)
                - chest.getAttributeModifiers().compute(Attributes.ARMOR, 0.0, EquipmentSlot.CHEST);
        helper.assertTrue(near(kept, Curses.ARMOR), "Die Kraft geht mit dem Fluch: " + kept);
        helper.assertTrue(Curses.lift(freed) == freed, "Ein gelöster Fluch wird noch einmal gelöst");
        // die Preise: eine Goldmünze, für Diamant zwei, für Netherit drei
        helper.assertTrue(Curses.price(blood) == 81 && Curses.price(new ItemStack(Items.DIAMOND_SWORD)) == 162
                && Curses.price(new ItemStack(Items.NETHERITE_CHESTPLATE)) == 243 && Curses.price(new ItemStack(ModItems.STEEL_SWORD.get())) == 81,
                "Falsche Preise: " + Curses.price(blood));
        // die Runenschmiede: auf Verfluchtem hält keine Rune – nach dem Lösen schon
        ItemStack stone = new ItemStack(Runes.stone(Rune.THURISAZ).get());
        helper.assertTrue(RuneForgeMenu.forge(blood, stone).isEmpty(), "Eine Rune hält auf einer verfluchten Waffe");
        helper.assertFalse(RuneForgeMenu.forge(Curses.lift(blood), stone).isEmpty(), "Auf einer geläuterten Waffe hält keine Rune");
        helper.succeed();
    }

    /** Der Blutzoll: jeder Treffer kostet einen halben Herzpunkt, nie unter einen Lebenspunkt; gelöst oder mit anderem Fluch nicht. */
    private static void toll(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(4, 1, 2), 0.0f);
        player.setGameMode(GameType.SURVIVAL);
        Mob husk = helper.spawnWithNoFreeWill(ModEntities.HUSK.get(), new BlockPos(4, 1, 5));
        ItemStack blade = cursed(helper, Items.IRON_SWORD, Curse.BLOOD);
        helper.runAfterDelay(2, () -> {
            try {
                ServerLevel level = helper.getLevel();
                player.setItemSlot(EquipmentSlot.MAINHAND, blade.copy());
                player.setHealth(20.0f);
                husk.hurtServer(level, level.damageSources().playerAttack(player), 2.0f);
                helper.assertTrue(near(player.getHealth(), 20.0f - Curses.BLOOD_TOLL), "Der Blutzoll fehlt: " + player.getHealth());
                // nie unter einen Lebenspunkt
                player.setHealth(1.0f);
                husk.setInvulnerableTime(0);
                husk.hurtServer(level, level.damageSources().playerAttack(player), 2.0f);
                helper.assertTrue(near(player.getHealth(), 1.0f), "Der Blutzoll tötet: " + player.getHealth());
                // gelöst: kein Zoll
                player.setHealth(20.0f);
                player.setItemSlot(EquipmentSlot.MAINHAND, Curses.lift(blade));
                husk.setInvulnerableTime(0);
                husk.hurtServer(level, level.damageSources().playerAttack(player), 2.0f);
                helper.assertTrue(near(player.getHealth(), 20.0f), "Eine geläuterte Klinge nimmt Blut: " + player.getHealth());
                // ein anderer Fluch: kein Zoll
                player.setItemSlot(EquipmentSlot.MAINHAND, cursed(helper, Items.IRON_SWORD, Curse.HUNGER));
                husk.setInvulnerableTime(0);
                husk.hurtServer(level, level.damageSources().playerAttack(player), 2.0f);
                helper.assertTrue(near(player.getHealth(), 20.0f), "Nimmersatt nimmt Blut: " + player.getHealth());
            } finally {
                leave(player);
            }
            helper.succeed();
        });
    }

    /** Nimmersatt (Erschöpfung, nur am Leib bzw. als Waffe in der Hand), Finsternis, Ruhelos (überall im Gepäck), die Bindung. */
    private static void burdens(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(4, 1, 2), 0.0f);
        player.setGameMode(GameType.SURVIVAL);
        try {
            // Nimmersatt am Leib: 45 Sekunden – 4,5 Erschöpfung – kosten einen Punkt Sättigung
            player.setItemSlot(EquipmentSlot.CHEST, cursed(helper, Items.IRON_CHESTPLATE, Curse.HUNGER));
            helper.assertTrue(Curses.worn(player, Curse.HUNGER) == 1, "Der Harnisch am Leib zählt nicht");
            FoodData food = player.getFoodData();
            food.setFoodLevel(20);
            food.setSaturation(5.0f);
            for (int i = 0; i < 45; i++) {
                CurseEffects.tick(player);
            }
            food.tick(player);
            helper.assertTrue(near(food.getSaturationLevel(), 4.0f), "Nimmersatt macht nicht hungrig: " + food.getSaturationLevel());
            // ein verfluchter Harnisch in der Hand ist keine Waffe – er wirkt nur am Leib
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.MAINHAND, cursed(helper, Items.IRON_CHESTPLATE, Curse.HUNGER));
            helper.assertTrue(Curses.worn(player, Curse.HUNGER) == 0, "Ein Harnisch in der Hand zählt");
            player.setItemSlot(EquipmentSlot.MAINHAND, cursed(helper, Items.IRON_AXE, Curse.HUNGER));
            helper.assertTrue(Curses.worn(player, Curse.HUNGER) == 1, "Eine Axt in der Hand zählt nicht");
            player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            // Finsternis
            player.setItemSlot(EquipmentSlot.HEAD, cursed(helper, Items.IRON_HELMET, Curse.DARKNESS));
            helper.assertTrue(Curses.worn(player, Curse.DARKNESS) == 1, "Der Helm zählt nicht");
            CurseEffects.darken(player);
            helper.assertTrue(player.hasEffect(MobEffects.DARKNESS), "Keine Dunkelheit");
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            // Ruhelos: auch tief im Gepäck kein Schlaf – gelöst wieder
            BlockPos bed = helper.absolutePos(new BlockPos(4, 1, 4));
            ItemStack restless = cursed(helper, Items.IRON_AXE, Curse.RESTLESS);
            player.getInventory().setItem(20, restless);
            CanPlayerSleepEvent sleep = NeoForge.EVENT_BUS.post(new CanPlayerSleepEvent(player, bed, null));
            helper.assertTrue(sleep.getProblem() != null && sleep.getProblem().message() != null, "Ruhelos lässt schlafen");
            player.getInventory().setItem(20, Curses.lift(restless));
            sleep = NeoForge.EVENT_BUS.post(new CanPlayerSleepEvent(player, bed, null));
            helper.assertTrue(sleep.getProblem() == null, "Gelöst lässt Ruhelos nicht schlafen");
            // Bindung: der Fluch der Bindung von Minecraft
            helper.assertTrue(bound(cursed(helper, Items.IRON_BOOTS, Curse.BINDING)), "Die Bindung fehlt an den Stiefeln");
        } finally {
            leave(player);
        }
        helper.succeed();
    }

    /** Der Priester: ohne Münzen nichts, mit zwei Goldmünzen löst er den Fluch einer Diamantklinge; eine gebundene Rüstung am Leib. */
    private static void priest(GameTestHelper helper) {
        floor(helper);
        PriestEntity priest = helper.spawn(Cursed.PRIEST.get(), new BlockPos(4, 1, 6));
        priest.setup(0, "Anselm", helper.absolutePos(new BlockPos(4, 1, 6)));
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(4, 1, 3), 0.0f);
        player.setGameMode(GameType.SURVIVAL);
        try {
            player.setItemSlot(EquipmentSlot.MAINHAND, cursed(helper, Items.DIAMOND_SWORD, Curse.DARKNESS));
            helper.assertFalse(Curses.visit(player, priest), "Der Priester löst ohne Münzen");
            helper.assertTrue(Curses.cursed(player.getMainHandItem()), "Der Fluch ist fort, obwohl nicht gezahlt wurde");
            player.getInventory().add(new ItemStack(ModItems.GOLD_COIN.get(), 2));
            helper.assertTrue(Curses.visit(player, priest), "Der Priester löst den Fluch nicht");
            ItemStack sword = player.getMainHandItem();
            helper.assertTrue(sword.is(Items.DIAMOND_SWORD) && Curses.of(sword) != null && Curses.of(sword).lifted(), "Die Klinge ist nicht geläutert");
            helper.assertTrue(Coins.total(player) == 0, "Es kostete nicht zwei Goldmünzen: " + Coins.total(player));
            helper.assertTrue(priest.isBlessing(), "Der Priester hebt nicht die Hände");
            // eine gebundene Rüstung am Leib, die Hand leer: er löst sie (eine Goldmünze)
            player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.CHEST, cursed(helper, Items.IRON_CHESTPLATE, Curse.BINDING));
            player.getInventory().add(new ItemStack(ModItems.GOLD_COIN.get(), 1));
            helper.assertTrue(Curses.visit(player, priest), "Die gebundene Rüstung wird nicht gelöst");
            ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
            helper.assertTrue(chest.is(Items.IRON_CHESTPLATE) && !Curses.cursed(chest) && !bound(chest), "Die Rüstung ist noch gebunden");
            helper.assertTrue(Coins.total(player) == 0, "Die Rüstung kostete nicht eine Goldmünze");
            // nur im Gepäck: er spürt es, löst aber nichts
            player.getInventory().setItem(20, cursed(helper, Items.IRON_AXE, Curse.HUNGER));
            player.getInventory().add(new ItemStack(ModItems.GOLD_COIN.get(), 1));
            helper.assertFalse(Curses.visit(player, priest), "Der Priester löst, was im Gepäck liegt");
            helper.assertTrue(Curses.carries(player, Curse.HUNGER) && Coins.total(player) == 81, "Er nahm etwas, ohne zu lösen");
        } finally {
            leave(player);
        }
        helper.succeed();
    }

    /** Die Truhen der Grüfte: verfluchte Stücke, alt und abgenutzt, jeder Fluch an der passenden Art. */
    private static void loot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 at = helper.absoluteVec(new Vec3(4.5, 1.0, 4.5));
        List<String> problems = new ArrayList<>();
        int[] found = new int[2];
        List<ResourceKey<LootTable>> tables = List.of(ModLootTables.SITE_GRAVEYARD_CRYPT, ModLootTables.SITE_CRYPT_HOARD);
        for (int t = 0; t < tables.size(); t++) {
            LootTable table = level.getServer().reloadableRegistries().getLootTable(tables.get(t));
            for (long seed = 0; seed < 400; seed++) {
                LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, at).create(LootContextParamSets.CHEST);
                for (ItemStack stack : table.getRandomItems(params, seed)) {
                    CursedItem curse = Curses.of(stack);
                    if (curse == null) {
                        continue;
                    }
                    found[t]++;
                    if (!curse.active() || !curse.curse().fits(Curses.weapon(stack)) || (!Curses.weapon(stack) && !Curses.armor(stack))) {
                        problems.add(stack + ": " + curse);
                    }
                    if ((curse.curse() == Curse.BINDING) != bound(stack)) {
                        problems.add(stack + ": Bindung " + bound(stack));
                    }
                    if (!stack.isDamaged()) {
                        problems.add(stack + ": nicht abgenutzt");
                    }
                }
            }
        }
        // die Gruft des Totenackers: 60 %, der Hort der Krypta: 45 % – davon lässt die Kargheit gut ein Viertel liegen (je 400 Truhen)
        helper.assertTrue(found[0] > 40 && found[0] < 100 && found[1] > 28 && found[1] < 80,
                "Verfluchte Stücke: Totenacker " + found[0] + ", Krypta " + found[1]);
        helper.assertTrue(problems.isEmpty(), "Falsch verflucht: " + problems.subList(0, Math.min(4, problems.size())));
        helper.succeed();
    }

    /** In jeder Kapelle steht ein Priester vor dem Pult (in jeder Bauweise) – in der Gruftkapelle des Vampirdorfs keiner. */
    private static void chapel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        for (VillageStyle style : VillageStyle.values()) {
            for (boolean night : new boolean[] {false, true}) {
                VillageGameTests.clear(helper);
                BlockPos origin = helper.absolutePos(new BlockPos(24 - VillageBuilding.CHAPEL.width / 2, 0, 14));
                KingdomVillagePiece piece = KingdomVillagePiece.single(style, night ? VillageStyle.NIGHT : 0, VillageBuilding.CHAPEL, origin,
                        Rotation.NONE, 31L * style.ordinal() + (night ? 7 : 0));
                BoundingBox box = piece.getBoundingBox();
                BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
                piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                        ChunkPos.containing(origin), origin);
                List<PriestEntity> priests = level.getEntitiesOfClass(PriestEntity.class, AABB.of(box).inflate(2.0));
                String name = style.id() + (night ? "/Nacht" : "");
                if (night) {
                    if (!priests.isEmpty()) {
                        problems.add(name + ": ein Priester in der Gruftkapelle");
                    }
                    continue;
                }
                if (priests.size() != 1) {
                    problems.add(name + ": " + priests.size() + " Priester");
                    continue;
                }
                PriestEntity priest = priests.getFirst();
                BlockPos at = priest.blockPosition();
                if (!at.equals(priest.home()) || !level.getBlockState(at.above()).isAir()
                        || !level.getBlockState(at.north()).is(Blocks.LECTERN) && !level.getBlockState(at.south()).is(Blocks.LECTERN)
                        && !level.getBlockState(at.east()).is(Blocks.LECTERN) && !level.getBlockState(at.west()).is(Blocks.LECTERN)) {
                    problems.add(name + ": der Priester steht nicht vor dem Pult (" + helper.relativePos(at) + ")");
                }
            }
        }
        VillageGameTests.clear(helper);
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }
}
