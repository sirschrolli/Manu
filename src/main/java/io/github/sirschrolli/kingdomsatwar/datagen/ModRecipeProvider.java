package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.registry.HeroArms;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowItems;
import io.github.sirschrolli.kingdomsatwar.registry.StoneChains;
import java.util.List;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeBuilder;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.data.recipes.SingleItemRecipeBuilder;
import net.minecraft.data.recipes.SmithingTransformRecipeBuilder;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;

/**
 * Alle Rezepte der Mod.
 *
 * <p>Jedes Rezept bekommt ausdrücklich einen Namen im Namensraum {@code kingdomsatwar},
 * damit nichts versehentlich im {@code minecraft}-Namensraum landet.
 */
public class ModRecipeProvider extends RecipeProvider {
    public ModRecipeProvider(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements) {
        super(recipes, advancements);
    }

    @Override
    protected void buildRecipes() {
        this.minerals();
        this.backpacks();
        this.accessories();
        new ModBrewing(this.output).buildRecipes();   // seit 2.0: die eigenen Tränke
        buildingRecipes();
        decorRecipes();
        resourceRecipes();
        dragonRecipes();
        foodRecipes();
        cuisine();
        armyRecipes();
        siegeRecipes();
        equipmentRecipes();
        magicRecipes();
        cookVenison();
        sea();
        fishing();
        relics();
        shadowRecipes();
        voidRecipes();
        shadowTreasureRecipes();
        faeRecipes();
        monsterGearRecipes();
        armoryRecipes();
        heroArmsRecipes();
        creatorRecipes();
        iridiaRecipes();
        naturalChains();
        mirrorRecipes();
        secretRecipes();
        jailRecipes();
        lockRecipes();
    }

    /**
     * Wünsche zu 1.1: das Leere verzauberte Buch, ein Buch in acht Goldmünzen. Damit schreibt man „Reparatur“ ab: das leere Buch in die Mitte,
     * das Buch mit Reparatur (und mit nichts sonst) darüber, auf die sieben übrigen Felder Erfahrungsfläschchen – die Vorlage bleibt liegen.
     */
    private void lockRecipes() {
        Item blank = io.github.sirschrolli.kingdomsatwar.registry.Locks.BLANK_ENCHANTED_BOOK.get();
        Item gold = ModItems.GOLD_COIN.get();
        shaped(RecipeCategory.MISC, blank)
                .pattern("GGG").pattern("GBG").pattern("GGG")
                .define('G', gold)
                .define('B', Items.BOOK)
                .unlockedBy(getHasName(gold), has(gold))
                .save(output, key("blank_enchanted_book"));
        // die Diebesgilde (seit 2.0): Rauchkugeln aus Ton, Pulver und Federn; Glöckchen an einer Schnur; Tand aus Gold und Kupfer
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.SMOKE_BALL.get(), 4)
                .pattern(" S ").pattern("CGC").pattern(" F ")
                .define('S', Items.STRING).define('C', Items.CLAY_BALL).define('G', Items.GUNPOWDER).define('F', Items.FEATHER)
                .unlockedBy(getHasName(Items.GUNPOWDER), has(Items.GUNPOWDER))
                .save(output, key("smoke_ball"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.BELL_STRING.get(), 3)
                .pattern("SSS").pattern("IGC")
                .define('S', Items.STRING).define('I', Items.IRON_NUGGET).define('G', Items.GOLD_NUGGET).define('C', Items.COPPER_INGOT)
                .unlockedBy(getHasName(Items.STRING), has(Items.STRING))
                .save(output, key("bell_string"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.TRINKET.get(), 4)
                .pattern("S").pattern("G").pattern("C")
                .define('S', Items.STRING).define('G', Items.GOLD_NUGGET).define('C', Items.COPPER_INGOT)
                .unlockedBy(getHasName(Items.GOLD_NUGGET), has(Items.GOLD_NUGGET))
                .save(output, key("trinket"));
        // das Fassschloss: der Bügel aus einer Kette, das Gehäuse aus Eisen, darin das Werk aus Redstone
        shaped(RecipeCategory.MISC, io.github.sirschrolli.kingdomsatwar.registry.Locks.BARREL_LOCK.get())
                .pattern(" C ").pattern("IRI")
                .define('C', Items.IRON_CHAIN)
                .define('I', Items.IRON_INGOT)
                .define('R', Items.REDSTONE)
                .unlockedBy(getHasName(Items.BARREL), has(Items.BARREL))
                .unlockedBy(getHasName(Items.IRON_CHAIN), has(Items.IRON_CHAIN))
                .save(output, key("barrel_lock"));

        var enchantments = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
        enchantments.set(this.output.lookup(Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.MENDING), 1);
        var mending = enchantments.toImmutable();
        var stored = net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS;
        Ingredient original = net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(false, stored, mending, Items.ENCHANTED_BOOK);
        var pattern = net.minecraft.world.item.crafting.ShapedRecipePattern.of(java.util.Map.of('M', original, 'B', Ingredient.of(blank),
                'X', Ingredient.of(Items.EXPERIENCE_BOTTLE)), "XMX", "XBX", "XXX");
        var result = new net.minecraft.world.item.ItemStackTemplate(Items.ENCHANTED_BOOK,
                net.minecraft.core.component.DataComponentPatch.builder().set(stored, mending).build());
        var unlock = new net.minecraft.data.recipes.RecipeUnlockAdvancementBuilder();
        unlock.unlockedBy(getHasName(blank), has(blank));
        ResourceKey<Recipe<?>> id = key("mending_book_copy");
        this.output.accept(id, new io.github.sirschrolli.kingdomsatwar.enchant.CopyingRecipe(new Recipe.CommonInfo(true),
                new net.minecraft.world.item.crafting.CraftingRecipe.CraftingBookInfo(net.minecraft.world.item.crafting.CraftingBookCategory.MISC, ""),
                pattern, original, result), unlock.build(this.output, id, RecipeCategory.MISC));
    }

    /**
     * Kerker und Lösegeld (3.2.4): Fesseln aus zwei Eisenbarren und einer Kette; das Pult des Kerkermeisters aus einem Buch auf einer
     * Platte aus Holzstufen, einem Eisenbarren (die Schlüssel) und zwei Stöcken; zwei Pritschen aus einem Heuballen auf drei Holzstufen.
     */
    private void jailRecipes() {
        shaped(RecipeCategory.TOOLS, io.github.sirschrolli.kingdomsatwar.registry.Jails.SHACKLES.get())
                .pattern("ICI")
                .define('I', Items.IRON_INGOT)
                .define('C', Items.IRON_CHAIN)
                .unlockedBy(getHasName(Items.IRON_CHAIN), has(Items.IRON_CHAIN))
                .save(output, key("shackles"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Jails.JAIL_LEDGER.get())
                .pattern(" B ").pattern("SIS").pattern("T T")
                .define('B', Items.BOOK)
                .define('S', net.minecraft.tags.ItemTags.WOODEN_SLABS)
                .define('I', Items.IRON_INGOT)
                .define('T', Items.STICK)
                .unlockedBy(getHasName(Items.BOOK), has(Items.BOOK))
                .save(output, key("jail_ledger"));
        // das Gästebuch (3.2.6): ein Buch und eine Feder auf dem Pult, in der Mitte ein Goldbarren (die Glocke)
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Inns.INN_REGISTER.get())
                .pattern("BF ").pattern("SGS").pattern("T T")
                .define('B', Items.BOOK)
                .define('F', Items.FEATHER)
                .define('S', net.minecraft.tags.ItemTags.WOODEN_SLABS)
                .define('G', Items.GOLD_INGOT)
                .define('T', Items.STICK)
                .unlockedBy(getHasName(Items.BOOK), has(Items.BOOK))
                .save(output, key("inn_register"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Jails.PRISON_BUNK.get(), 2)
                .pattern(" H ").pattern("SSS")
                .define('H', Items.HAY_BLOCK)
                .define('S', net.minecraft.tags.ItemTags.WOODEN_SLABS)
                .unlockedBy(getHasName(Items.HAY_BLOCK), has(Items.HAY_BLOCK))
                .save(output, key("prison_bunk"));
    }

    /**
     * Geheimgänge (3.2.3): das Drehregal aus zwei Bücherregalen um Redstone; vier Steine Mauerwerk und Redstone ergeben vier
     * Geheimsteine derselben Art; zwei Steinziegel und ein Kolben zwei Stufensteine; die Schalter aus Kerze, Fackel oder Buch mit Eisen
     * bzw. einem Bücherregal und Redstone.
     */
    private void secretRecipes() {
        Item redstone = Items.REDSTONE;
        shaped(RecipeCategory.REDSTONE, io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_SHELF.get())
                .pattern("B").pattern("R").pattern("B")
                .define('B', Items.BOOKSHELF)
                .define('R', redstone)
                .unlockedBy(getHasName(Items.BOOKSHELF), has(Items.BOOKSHELF))
                .save(output, key("secret_shelf"));
        net.minecraft.world.level.block.Block[] looks = {net.minecraft.world.level.block.Blocks.STONE_BRICKS,
                net.minecraft.world.level.block.Blocks.MOSSY_STONE_BRICKS, net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS,
                net.minecraft.world.level.block.Blocks.BRICKS};
        for (int i = 0; i < looks.length; i++) {
            var secret = io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_STONES.get(i);
            shapeless(RecipeCategory.REDSTONE, secret.get(), 4)
                    .requires(looks[i], 4)
                    .requires(redstone)
                    .unlockedBy(getHasName(redstone), has(redstone))
                    .save(output, key(secret.getId().getPath()));
        }
        shapeless(RecipeCategory.REDSTONE, io.github.sirschrolli.kingdomsatwar.registry.Secrets.STEP_STONE.get(), 2)
                .requires(net.minecraft.world.level.block.Blocks.STONE_BRICKS, 2)
                .requires(Items.PISTON)
                .unlockedBy(getHasName(Items.PISTON), has(Items.PISTON))
                .save(output, key("step_stone"));
        shapeless(RecipeCategory.REDSTONE, io.github.sirschrolli.kingdomsatwar.registry.Secrets.CANDLE_SCONCE.get())
                .requires(Items.CANDLE).requires(Items.IRON_INGOT).requires(redstone)
                .unlockedBy(getHasName(redstone), has(redstone))
                .save(output, key("candle_sconce"));
        shapeless(RecipeCategory.REDSTONE, io.github.sirschrolli.kingdomsatwar.registry.Secrets.TORCH_SCONCE.get())
                .requires(Items.TORCH).requires(Items.IRON_INGOT).requires(redstone)
                .unlockedBy(getHasName(redstone), has(redstone))
                .save(output, key("torch_sconce"));
        shapeless(RecipeCategory.REDSTONE, io.github.sirschrolli.kingdomsatwar.registry.Secrets.LOOSE_BOOK.get())
                .requires(Items.BOOKSHELF).requires(Items.BOOK).requires(redstone)
                .unlockedBy(getHasName(Items.BOOKSHELF), has(Items.BOOKSHELF))
                .save(output, key("loose_book"));
    }

    /** Die Spiegelwelt (3.2.2): vier Spiegelscherben ergeben eine Tafel Spiegelglas (die Spiegel selbst gibt es nur in der Welt). */
    private void mirrorRecipes() {
        Item shard = io.github.sirschrolli.kingdomsatwar.registry.Mirrors.MIRROR_SHARD.get();
        shaped(RecipeCategory.BUILDING_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.Mirrors.MIRROR_GLASS.get())
                .pattern("##")
                .pattern("##")
                .define('#', shard)
                .unlockedBy(getHasName(shard), has(shard))
                .save(output, key("mirror_glass"));
    }

    // =====================================================================================
    // Schrolli der Schöpfer (0.75)
    // =====================================================================================

    /** Aus Iridias Schuppen (2.0): ihre Klinge um einen Kern aus Netherit, ihre Flügel an einem Gerüst aus Wyvernit. */
    private void iridiaRecipes() {
        Item scale = io.github.sirschrolli.kingdomsatwar.registry.Iridia.SCALE.get();
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Iridia.BLADE.get())
                .pattern("SSS").pattern("SNS").pattern("SHS")
                .define('S', scale).define('N', Items.NETHERITE_INGOT).define('H', ModItems.REINFORCED_HANDLE.get())
                .unlockedBy(getHasName(scale), has(scale)).save(output, key("iridia_blade"));
        shaped(RecipeCategory.TRANSPORTATION, io.github.sirschrolli.kingdomsatwar.registry.Iridia.WINGS.get())
                .pattern("SWS").pattern("SSS").pattern("S S")
                .define('S', scale).define('W', ModItems.WYVERNIT.get())
                .unlockedBy(getHasName(scale), has(scale)).save(output, key("iridia_wings"));
    }

    private void creatorRecipes() {
        Item spark = io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks.CREATOR_SPARK.get();
        // der Schöpferfunke: aus den Trophäen aller großen Gegner um einen Netherstern
        Item heart = ModItems.HEART_CRYSTAL.get();
        shaped(RecipeCategory.MISC, spark)
                .pattern("HSH").pattern("GNV").pattern("FWM")
                .define('H', heart)
                .define('S', io.github.sirschrolli.kingdomsatwar.registry.StarBlocks.STAR_SHARD.get())
                .define('G', io.github.sirschrolli.kingdomsatwar.registry.AnniBlocks.GLITCH_SHARD.get())
                .define('N', Items.NETHER_STAR)
                .define('V', io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get())
                .define('F', io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_DUST.get())
                .define('W', io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.WORLD_SEAM.get())
                .define('M', io.github.sirschrolli.kingdomsatwar.registry.ForgeBlocks.MOLTEN_GLOB.get())
                .unlockedBy(getHasName(Items.NETHER_STAR), has(Items.NETHER_STAR)).save(output, key("creator_spark"));
        // der Altar: Gold, Quarz, ein Diamantblock und ein Totem
        shaped(RecipeCategory.MISC, io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks.CREATOR_ALTAR.get())
                .pattern("GTG").pattern("QDQ").pattern("QQQ")
                .define('G', Items.GOLD_BLOCK).define('T', Items.TOTEM_OF_UNDYING).define('D', Items.DIAMOND_BLOCK)
                .define('Q', Items.CHISELED_QUARTZ_BLOCK)
                .unlockedBy(getHasName(spark), has(spark)).save(output, key("creator_altar"));
    }

    // =====================================================================================
    // Waffen und Rüstungen aus Monsterteilen (0.70)
    // =====================================================================================

    // =====================================================================================
    // Die Waffenkammer (0.84)
    // =====================================================================================

    /** Die neuen Waffen von 2.0: Rapier, Kampfstab, Blasrohr und Donnerbüchse samt ihren Geschossen, und was sich aus Drachenknochen machen lässt. */
    private void heroArmsRecipes() {
        Item steel = ModItems.STEEL_INGOT.get();
        Item dart = HeroArms.BLOW_DART.get();
        // Stahlrapier: eine lange, schmale Klinge, ein goldener Korb, ein Lederheft
        shaped(RecipeCategory.COMBAT, HeroArms.STEEL_RAPIER.get())
                .pattern("  S").pattern("GS ").pattern("LG ")
                .define('S', steel).define('G', Items.GOLD_INGOT).define('L', Items.LEATHER)
                .unlockedBy(getHasName(steel), has(steel)).save(output, key("steel_rapier"));
        // Kampfstab: ein Stamm mit zwei Kappen aus Stahl und einer Lederwicklung
        shaped(RecipeCategory.COMBAT, HeroArms.BATTLE_STAFF.get())
                .pattern("  S").pattern("LW ").pattern("S  ")
                .define('S', steel).define('L', Items.LEATHER).define('W', ItemTags.LOGS)
                .unlockedBy(getHasName(steel), has(steel)).save(output, key("battle_staff"));
        // Blasrohr: ein langes Bambusrohr mit einer Feder als Schmuck
        shaped(RecipeCategory.COMBAT, HeroArms.BLOWGUN.get())
                .pattern("  B").pattern(" BF").pattern("BL ")
                .define('B', Items.BAMBOO).define('F', Items.FEATHER).define('L', Items.LEATHER)
                .unlockedBy(getHasName(Items.BAMBOO), has(Items.BAMBOO)).save(output, key("blowgun"));
        shaped(RecipeCategory.COMBAT, dart, 8)
                .pattern("N").pattern("B").pattern("F")
                .define('N', Items.IRON_NUGGET).define('B', Items.BAMBOO).define('F', Items.FEATHER)
                .unlockedBy(getHasName(HeroArms.BLOWGUN.get()), has(HeroArms.BLOWGUN.get())).save(output, key("blow_dart"));
        shaped(RecipeCategory.COMBAT, HeroArms.POISON_DART.get(), 8)
                .pattern("DDD").pattern("DED").pattern("DDD")
                .define('D', dart).define('E', Items.SPIDER_EYE)
                .unlockedBy(getHasName(dart), has(dart)).save(output, key("poison_dart"));
        shapeless(RecipeCategory.COMBAT, HeroArms.SLEEP_DART.get(), 4)
                .requires(dart, 4).requires(Items.POPPY).requires(Items.FERMENTED_SPIDER_EYE)
                .unlockedBy(getHasName(dart), has(dart)).save(output, key("sleep_dart"));
        // Donnerbüchse: Schaft aus Holz, Lauf aus Stahl, der Trichter aus Kupfer, dazu Feuerstein und Stahl fürs Schloss
        shaped(RecipeCategory.COMBAT, HeroArms.BLUNDERBUSS.get())
                .pattern("SSC").pattern("WFS").pattern("W  ")
                .define('S', steel).define('C', Items.COPPER_INGOT).define('W', ItemTags.LOGS).define('F', Items.FLINT_AND_STEEL)
                .unlockedBy(getHasName(steel), has(steel)).save(output, key("blunderbuss"));
        shapeless(RecipeCategory.COMBAT, HeroArms.POWDER_CHARGE.get(), 3)
                .requires(Items.PAPER).requires(Items.GUNPOWDER).requires(Items.IRON_NUGGET, 3)
                .unlockedBy(getHasName(HeroArms.BLUNDERBUSS.get()), has(HeroArms.BLUNDERBUSS.get())).save(output, key("powder_charge"));
        // Drachenknochen: Klinge, Blatt und Bogenarme aus Knochen, dazu Schuppen desselben Drachen
        Item draconium = ModItems.DRACONIUM.get();
        for (DragonType type : DragonType.values()) {
            Item bone = HeroArms.DRAGON_BONES.get(type).get();
            Item scale = ModItems.DRAGON_SCALES.get(type).get();
            String name = type.id() + "_dragonbone_";
            shaped(RecipeCategory.COMBAT, HeroArms.DRAGONBONE_SWORDS.get(type).get())
                    .pattern(" B ").pattern(" B ").pattern("SDS")
                    .define('B', bone).define('S', scale).define('D', draconium)
                    .unlockedBy(getHasName(bone), has(bone)).save(output, key(name + "sword"));
            shaped(RecipeCategory.COMBAT, HeroArms.DRAGONBONE_AXES.get(type).get())
                    .pattern("BB ").pattern("BR ").pattern("SR ")
                    .define('B', bone).define('S', scale).define('R', Items.STICK)
                    .unlockedBy(getHasName(bone), has(bone)).save(output, key(name + "axe"));
            shaped(RecipeCategory.COMBAT, HeroArms.DRAGONBONE_SPEARS.get(type).get())
                    .pattern("  B").pattern(" DS").pattern("R  ")
                    .define('B', bone).define('S', scale).define('D', draconium).define('R', Items.STICK)
                    .unlockedBy(getHasName(bone), has(bone)).save(output, key(name + "spear"));
            shaped(RecipeCategory.COMBAT, HeroArms.DRAGONBONE_BOWS.get(type).get())
                    .pattern(" BT").pattern("S T").pattern(" BT")
                    .define('B', bone).define('S', scale).define('T', Items.STRING)
                    .unlockedBy(getHasName(bone), has(bone)).save(output, key(name + "bow"));
        }
    }

    private void armoryRecipes() {
        Item steel = ModItems.STEEL_INGOT.get();
        Item steelBlock = ModBlocks.STEEL_BLOCK.get().asItem();
        Item draconium = ModItems.DRACONIUM.get();
        Item nightsteel = io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.NIGHTSTEEL_INGOT.get();
        Item abyssite = io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.ABYSSITE_INGOT.get();
        // Stahl-Hellebarde: Axtblatt und Stoßklinge aus Stahl an einer langen Stange
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Armory.STEEL_HALBERD.get())
                .pattern(" SS").pattern(" RS").pattern("R  ")
                .define('S', steel).define('R', Items.STICK)
                .unlockedBy(getHasName(steel), has(steel)).save(output, key("steel_halberd"));
        // Draconium-Kriegshammer: ein Draconiumblock mit Goldkappen auf Lohenruten
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Armory.DRACONIUM_WARHAMMER.get())
                .pattern("DGD").pattern("DBD").pattern(" B ")
                .define('D', draconium).define('G', Items.GOLD_INGOT).define('B', Items.BLAZE_ROD)
                .unlockedBy(getHasName(draconium), has(draconium)).save(output, key("draconium_warhammer"));
        // Nachtstahl-Dolch: eine kurze Klinge, ein Lederheft
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Armory.NIGHTSTEEL_DAGGER.get())
                .pattern(" N").pattern("L ")
                .define('N', nightsteel).define('L', Items.LEATHER)
                .unlockedBy(getHasName(nightsteel), has(nightsteel)).save(output, key("nightsteel_dagger"));
        // Abyssit-Großschwert: eine Klinge aus Abyssit, die Parierstange aus Nachtstahl
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Armory.ABYSSITE_GREATSWORD.get())
                .pattern(" A ").pattern(" A ").pattern("NRN")
                .define('A', abyssite).define('N', nightsteel).define('R', Items.STICK)
                .unlockedBy(getHasName(abyssite), has(abyssite)).save(output, key("abyssite_greatsword"));
        // Stahl-Doppelaxt: zwei Blätter beiderseits des Stiels
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Armory.STEEL_DOUBLE_AXE.get())
                .pattern("SRS").pattern("SRS").pattern(" R ")
                .define('S', steel).define('R', Items.STICK)
                .unlockedBy(getHasName(steel), has(steel)).save(output, key("steel_double_axe"));
        // Bergmannshammer: ein Stahlblock zwischen zwei Barren, auf einem kräftigen Stiel
        shaped(RecipeCategory.TOOLS, io.github.sirschrolli.kingdomsatwar.registry.Armory.MINER_HAMMER.get())
                .pattern("SBS").pattern(" R ").pattern(" R ")
                .define('S', steel).define('B', steelBlock).define('R', Items.STICK)
                .unlockedBy(getHasName(steel), has(steel)).save(output, key("miner_hammer"));
        // Glutspitzhacke: eine Draconium-Picke auf Lohenruten
        shaped(RecipeCategory.TOOLS, io.github.sirschrolli.kingdomsatwar.registry.Armory.EMBER_PICKAXE.get())
                .pattern("DDD").pattern(" B ").pattern(" B ")
                .define('D', draconium).define('B', Items.BLAZE_ROD)
                .unlockedBy(getHasName(draconium), has(draconium)).save(output, key("ember_pickaxe"));
        // Adernbrecher: Nachtstahl mit Amethyst, der den Adern folgt
        shaped(RecipeCategory.TOOLS, io.github.sirschrolli.kingdomsatwar.registry.Armory.VEIN_BREAKER.get())
                .pattern("NNN").pattern("ARA").pattern(" R ")
                .define('N', nightsteel).define('A', Items.AMETHYST_SHARD).define('R', Items.STICK)
                .unlockedBy(getHasName(nightsteel), has(nightsteel)).save(output, key("vein_breaker"));
        // Erzspürer: Abyssit um ein Enderauge
        shaped(RecipeCategory.TOOLS, io.github.sirschrolli.kingdomsatwar.registry.Armory.ORE_SEEKER.get())
                .pattern("AEA").pattern(" R ").pattern(" R ")
                .define('A', abyssite).define('E', Items.ENDER_EYE).define('R', Items.STICK)
                .unlockedBy(getHasName(abyssite), has(abyssite)).save(output, key("ore_seeker"));
        // Stahl-Rundschild: Stahl um eine Holzscheibe
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Armory.STEEL_BUCKLER.get())
                .pattern(" S ").pattern("SPS").pattern(" S ")
                .define('S', steel).define('P', net.minecraft.tags.ItemTags.PLANKS)
                .unlockedBy(getHasName(steel), has(steel)).save(output, key("steel_buckler"));
        // Drachenschild: ein Schild, mit Draconium beschlagen, die Maske aus Gold
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Armory.DRAGON_SHIELD.get())
                .pattern("DGD").pattern("DSD").pattern(" D ")
                .define('D', draconium).define('G', Items.GOLD_INGOT).define('S', Items.SHIELD)
                .unlockedBy(getHasName(draconium), has(draconium)).save(output, key("dragon_shield"));
        // Turmschild: ein Schild, mit Nachtstahl verlängert und beschlagen
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Armory.TOWER_SHIELD.get())
                .pattern("NNN").pattern("NSN").pattern(" N ")
                .define('N', nightsteel).define('S', Items.SHIELD)
                .unlockedBy(getHasName(nightsteel), has(nightsteel)).save(output, key("tower_shield"));
        // Spiegelschild: poliertes Abyssit (getöntes Glas) auf einem Schild
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Armory.MIRROR_SHIELD.get())
                .pattern("AGA").pattern("ASA").pattern(" A ")
                .define('A', abyssite).define('G', Items.TINTED_GLASS).define('S', Items.SHIELD)
                .unlockedBy(getHasName(abyssite), has(abyssite)).save(output, key("mirror_shield"));
    }

    private void monsterGearRecipes() {
        Item claw = io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.WEREWOLF_CLAW.get();
        Item pelt = io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.WEREWOLF_PELT.get();
        Item root = io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.BOG_ROOT.get();
        Item heart = io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.BOG_HEART.get();
        Item scale = io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.EMBER_SCALE.get();
        Item fang = io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.EMBER_FANG.get();
        Item ash = io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.SOUL_ASH.get();
        Item veil = io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.ASH_VEIL.get();
        // Krallenklinge: drei Klauen, mit Pelz an einen eisernen Faustgriff gebunden
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.CLAW_BLADE.get())
                .pattern("CCC").pattern(" P ").pattern(" I ")
                .define('C', claw).define('P', pelt).define('I', Items.IRON_INGOT)
                .unlockedBy(getHasName(claw), has(claw)).save(output, key("claw_blade"));
        // Moorkeule: Wurzeln um ein Moorherz geflochten
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.BOG_CLUB.get())
                .pattern(" HR").pattern(" RR").pattern("R  ")
                .define('H', heart).define('R', root)
                .unlockedBy(getHasName(heart), has(heart)).save(output, key("bog_club"));
        // Glutzahn-Klinge: zwei Fangzähne, Schuppen als Parierstange, eine Lohenrute als Griff
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.EMBER_FANG_BLADE.get())
                .pattern(" F ").pattern("SFS").pattern(" B ")
                .define('F', fang).define('S', scale).define('B', Items.BLAZE_ROD)
                .unlockedBy(getHasName(fang), has(fang)).save(output, key("ember_fang_blade"));
        // Seelensense: Seelenasche als Klinge, ein Aschenschleier, Knochen als Schaft
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.SOUL_SCYTHE.get())
                .pattern("AAV").pattern(" BA").pattern("B  ")
                .define('A', ash).define('V', veil).define('B', Items.BONE)
                .unlockedBy(getHasName(veil), has(veil)).save(output, key("soul_scythe"));
        // Werwolfspelz-Rüstung: Pelz auf Leder
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.PELT_HELMET.get()).pattern("LPL").pattern("L L")
                .define('P', pelt).define('L', Items.LEATHER).unlockedBy(getHasName(pelt), has(pelt)).save(output, key("werewolf_pelt_helmet"));
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.PELT_CHESTPLATE.get()).pattern("P P").pattern("LPL").pattern("LLL")
                .define('P', pelt).define('L', Items.LEATHER).unlockedBy(getHasName(pelt), has(pelt)).save(output, key("werewolf_pelt_chestplate"));
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.PELT_LEGGINGS.get()).pattern("LPL").pattern("L L").pattern("L L")
                .define('P', pelt).define('L', Items.LEATHER).unlockedBy(getHasName(pelt), has(pelt)).save(output, key("werewolf_pelt_leggings"));
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.PELT_BOOTS.get()).pattern("P P").pattern("L L")
                .define('P', pelt).define('L', Items.LEATHER).unlockedBy(getHasName(pelt), has(pelt)).save(output, key("werewolf_pelt_boots"));
        // Glutwurm-Panzer: Schuppen wie bei jeder Rüstung
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.EMBER_HELMET.get()).pattern("SSS").pattern("S S")
                .define('S', scale).unlockedBy(getHasName(scale), has(scale)).save(output, key("ember_scale_helmet"));
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.EMBER_CHESTPLATE.get()).pattern("S S").pattern("SSS").pattern("SSS")
                .define('S', scale).unlockedBy(getHasName(scale), has(scale)).save(output, key("ember_scale_chestplate"));
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.EMBER_LEGGINGS.get()).pattern("SSS").pattern("S S").pattern("S S")
                .define('S', scale).unlockedBy(getHasName(scale), has(scale)).save(output, key("ember_scale_leggings"));
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.EMBER_BOOTS.get()).pattern("S S").pattern("S S")
                .define('S', scale).unlockedBy(getHasName(scale), has(scale)).save(output, key("ember_scale_boots"));
    }

    // =====================================================================================
    // Natürliche Stoffe: dieselben Ketten wie in Vanilla
    // =====================================================================================

    /**
     * Bruchstein wird im Ofen wieder zu glattem Fels (die Werkzeuge, Öfen und Braustände kommen über die Vanilla-Tags
     * dazu), Blumen geben Farbstoff, Leuchtpilze kommen in die Pilzsuppe, Bernsteindrusen ergeben Bernsteinblöcke,
     * Sturmkristalle laden Sturmstein auf, Magmacreme bringt Vulkangestein zum Glühen, Schilf gibt Papier und Fulgurit
     * schmilzt zu Glas.
     */
    private void naturalChains() {
        for (StoneChains.Chain chain : StoneChains.all()) {
            ItemLike cobble = chain.cobble().base().get();
            ItemLike stone = chain.stone().get();
            save(SimpleCookingRecipeBuilder.smelting(Ingredient.of(cobble), RecipeCategory.BUILDING_BLOCKS, CookingBookCategory.BLOCKS, stone,
                    0.1f, 200).unlockedBy(getHasName(cobble), has(cobble)), getItemName(stone) + "_from_smelting");
        }
        dye(ModBlocks.LAVENDER.get(), Items.DYE.pick(net.minecraft.world.item.DyeColor.PURPLE), 1);
        dye(ModBlocks.GARDEN_ROSE.get(), Items.DYE.pick(net.minecraft.world.item.DyeColor.RED), 1);
        dye(ModBlocks.FIRE_LILY.get(), Items.DYE.pick(net.minecraft.world.item.DyeColor.ORANGE), 1);
        dye(ModBlocks.FROST_FLOWER.get(), Items.DYE.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE), 1);
        dye(ModBlocks.MOONFLOWER.get(), Items.DYE.pick(net.minecraft.world.item.DyeColor.WHITE), 1);
        dye(ModBlocks.GROVE_BELL.get(), Items.DYE.pick(net.minecraft.world.item.DyeColor.BLUE), 1);
        dye(ModBlocks.LIFE_BLOSSOM.get(), Items.DYE.pick(net.minecraft.world.item.DyeColor.PINK), 1);
        dye(ModBlocks.FIREWEED.get(), Items.DYE.pick(net.minecraft.world.item.DyeColor.MAGENTA), 1);   // seit 3.7.4: das Weidenröschen
        dye(ModBlocks.GLOW_CORAL.get(), Items.DYE.pick(net.minecraft.world.item.DyeColor.CYAN), 2);
        dye(io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.STAR_BLOSSOM.get(), Items.DYE.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE), 2);
        // Pilzsuppe auch mit Leuchtpilzen (einer davon muss ein Leuchtpilz sein)
        ItemLike glowcap = ModBlocks.GLOWCAP.get();
        ItemLike ghostcap = ShadowBlocks.GHOSTCAP.get();
        shapeless(RecipeCategory.FOOD, Items.MUSHROOM_STEW)
                .requires(Ingredient.of(glowcap, ghostcap))
                .requires(Ingredient.of(glowcap, ghostcap, Items.BROWN_MUSHROOM, Items.RED_MUSHROOM))
                .requires(Items.BOWL)
                .unlockedBy(getHasName(glowcap), has(glowcap))
                .save(output, key("mushroom_stew_from_glowcaps"));
        // Sprungfeder (3.3.6): Kupferplatte über einer Feder aus Eisen und Schleim; zwei Stück
        ItemLike springPlate = io.github.sirschrolli.kingdomsatwar.registry.ClockworkGear.SPRING_PLATE.get();
        shaped(RecipeCategory.REDSTONE, springPlate, 2)
                .pattern("CCC")
                .pattern("ISI")
                .define('C', Items.COPPER_INGOT)
                .define('I', Items.IRON_INGOT)
                .define('S', Items.SLIME_BALL)
                .unlockedBy(getHasName(Items.SLIME_BALL), has(Items.SLIME_BALL))
                .save(output, key("spring_plate"));
        // vier Bernsteindrusen zu einem Bernsteinblock (wie Amethystsplitter)
        shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.AMBER_CRYSTAL.get())
                .pattern("AA")
                .pattern("AA")
                .define('A', ModBlocks.AMBER_CLUSTER.get())
                .unlockedBy(getHasName(ModBlocks.AMBER_CLUSTER.get()), has(ModBlocks.AMBER_CLUSTER.get()))
                .save(output, key("amber_crystal"));
        // geladener Sturmstein: Sturmstein und ein Sturmkristall
        shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.CHARGED_STORMSTONE.get())
                .requires(ModBlocks.STORMSTONE.base().get())
                .requires(ModBlocks.STORM_CRYSTAL.get())
                .unlockedBy(getHasName(ModBlocks.STORM_CRYSTAL.get()), has(ModBlocks.STORM_CRYSTAL.get()))
                .save(output, key("charged_stormstone"));
        // glühendes Vulkangestein: Vulkangestein und Magmacreme (wie der Magmablock)
        shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.GLOWING_VOLCANIC_ROCK.get())
                .requires(ModBlocks.VOLCANIC_ROCK.base().get())
                .requires(Items.MAGMA_CREAM)
                .unlockedBy(getHasName(Items.MAGMA_CREAM), has(Items.MAGMA_CREAM))
                .save(output, key("glowing_volcanic_rock"));
        // Schilf gibt Papier (wie Zuckerrohr)
        shaped(RecipeCategory.MISC, Items.PAPER, 3)
                .pattern("RRR")
                .define('R', ModBlocks.REEDS.get())
                .group("paper")
                .unlockedBy(getHasName(ModBlocks.REEDS.get()), has(ModBlocks.REEDS.get()))
                .save(output, key("paper_from_reeds"));
        // Fulgurit ist vom Blitz geschmolzener Sand: im Ofen wird er zu Glas
        save(SimpleCookingRecipeBuilder.smelting(Ingredient.of(ModBlocks.FULGURITE.get()), RecipeCategory.BUILDING_BLOCKS,
                CookingBookCategory.BLOCKS, Blocks.GLASS, 0.1f, 200).unlockedBy(getHasName(ModBlocks.FULGURITE.get()),
                has(ModBlocks.FULGURITE.get())), "glass_from_fulgurite");
    }

    /** Farbstoff aus einer Blume (oder Koralle). */
    private void dye(ItemLike source, Item dye, int count) {
        shapeless(RecipeCategory.MISC, dye, count)
                .requires(source)
                .group(getItemName(dye))
                .unlockedBy(getHasName(source), has(source))
                .save(output, key(getItemName(dye) + "_from_" + getItemName(source)));
    }

    // =====================================================================================
    // Werkzeuge, Waffen und Rüstungen
    // =====================================================================================

    private void equipmentRecipes() {
        // Beschlagener Griff: zwei Stöcke, mit Leder umwickelt und mit einer eisernen Zwinge beschlagen
        Item handle = ModItems.REINFORCED_HANDLE.get();
        shapeless(RecipeCategory.MISC, handle)
                .requires(Items.STICK, 2)
                .requires(Items.LEATHER)
                .requires(Items.IRON_NUGGET)
                .unlockedBy("has_leather", has(Items.LEATHER))
                .save(output, key("reinforced_handle"));
        // Stahl: Klingen und Köpfe aus Stahlbarren am beschlagenen Griff; Rüstung mit Lederpolster
        Item steel = ModItems.STEEL_INGOT.get();
        tools(steel, ModItems.STEEL_SWORD.get(), ModItems.STEEL_PICKAXE.get(), ModItems.STEEL_AXE.get(),
                ModItems.STEEL_SHOVEL.get(), ModItems.STEEL_HOE.get());
        armorSet(steel, ModItems.STEEL_HELMET.get(), ModItems.STEEL_CHESTPLATE.get(), ModItems.STEEL_LEGGINGS.get(),
                ModItems.STEEL_BOOTS.get());
        // Konterit: leichte Rüstung, ebenfalls gepolstert
        armorSet(ModItems.KONTERIT.get(), ModItems.KONTERIT_HELMET.get(), ModItems.KONTERIT_CHESTPLATE.get(),
                ModItems.KONTERIT_LEGGINGS.get(), ModItems.KONTERIT_BOOTS.get());
        // Drachenschuppen: auf die Stahlrüstung genietet – je Art ein Satz
        ModItems.DRAGON_SCALE_ARMOR.forEach((type, set) -> scaleArmor(ModItems.DRAGON_SCALES.get(type).get(),
                set.get(0).get(), set.get(1).get(), set.get(2).get(), set.get(3).get()));

        // Draconium-Waffen: Lohenrute als Griff, Parierstange bzw. Beschlag aus Stahl
        Item draconium = ModItems.DRACONIUM.get();
        shaped(RecipeCategory.COMBAT, ModItems.DRACONIUM_SWORD.get())
                .pattern(" D ")
                .pattern(" D ")
                .pattern("SBS")
                .define('D', draconium)
                .define('S', steel)
                .define('B', Items.BLAZE_ROD)
                .unlockedBy(getHasName(draconium), has(draconium))
                .save(output, key("draconium_sword"));
        shaped(RecipeCategory.COMBAT, ModItems.DRACONIUM_AXE.get())
                .pattern("DDS")
                .pattern("DB ")
                .pattern(" B ")
                .define('D', draconium)
                .define('S', steel)
                .define('B', Items.BLAZE_ROD)
                .unlockedBy(getHasName(draconium), has(draconium))
                .save(output, key("draconium_axe"));

        // Wyvernit-Gleiter: Stahlrahmen, Wyvernit-Streben, Phantomhaut als Bespannung, Ledergurt
        shaped(RecipeCategory.TRANSPORTATION, ModItems.WYVERNIT_GLIDER.get())
                .pattern("WSW")
                .pattern("MLM")
                .pattern("M M")
                .define('W', ModItems.WYVERNIT.get())
                .define('S', steel)
                .define('L', Items.LEATHER)
                .define('M', Items.PHANTOM_MEMBRANE)
                .unlockedBy(getHasName(ModItems.WYVERNIT.get()), has(ModItems.WYVERNIT.get()))
                .save(output, key("wyvernit_glider"));

        // Königskrone: Edelsteine auf einem Reif aus Gold
        shaped(RecipeCategory.COMBAT, ModItems.GEMSTONE_CROWN.get())
                .pattern("EGE")
                .pattern("GBG")
                .define('E', ModItems.GEMSTONE.get())
                .define('G', Items.GOLD_INGOT)
                .define('B', Items.GOLD_BLOCK)
                .unlockedBy(getHasName(ModItems.GEMSTONE.get()), has(ModItems.GEMSTONE.get()))
                .save(output, key("gemstone_crown"));

        // Drachenpanzer: Stahl (mit Stahlblock), Draconium als Aufwertung des Stahlpanzers
        shaped(RecipeCategory.COMBAT, ModItems.STEEL_DRAGON_ARMOR.get())
                .pattern("S S")
                .pattern("SBS")
                .pattern("SSS")
                .define('S', steel)
                .define('B', ModBlocks.STEEL_BLOCK.get())
                .unlockedBy(getHasName(steel), has(steel))
                .save(output, key("steel_dragon_armor"));
        shaped(RecipeCategory.COMBAT, ModItems.DRACONIUM_DRAGON_ARMOR.get())
                .pattern("D D")
                .pattern("DAD")
                .pattern("DDD")
                .define('D', draconium)
                .define('A', ModItems.STEEL_DRAGON_ARMOR.get())
                .unlockedBy(getHasName(ModItems.STEEL_DRAGON_ARMOR.get()), has(ModItems.STEEL_DRAGON_ARMOR.get()))
                .save(output, key("draconium_dragon_armor"));
        // Eier der seltenen Drachen: Aus dem Ei eines Elementdrachen wird ein anderes; das Zwergei braucht nur Schuppen
        ItemLike iceEgg = ModBlocks.DRAGON_EGGS.get(DragonType.ICE).get();
        ItemLike fireEgg = ModBlocks.DRAGON_EGGS.get(DragonType.FIRE).get();
        ItemLike earthEgg = ModBlocks.DRAGON_EGGS.get(DragonType.EARTH).get();
        shaped(RecipeCategory.MISC, ModBlocks.RARE_DRAGON_EGGS.get(DragonBreed.CRYSTAL).get())
                .pattern("AGA")
                .pattern("GEG")
                .pattern("AGA")
                .define('A', Items.AMETHYST_BLOCK)
                .define('G', ModItems.GEMSTONE.get())
                .define('E', iceEgg)
                .unlockedBy(getHasName(iceEgg), has(iceEgg))
                .save(output, key("crystal_dragon_egg"));
        shaped(RecipeCategory.MISC, ModBlocks.RARE_DRAGON_EGGS.get(DragonBreed.BONE).get())
                .pattern("BSB")
                .pattern("SES")
                .pattern("BSB")
                .define('B', Items.BONE_BLOCK)
                .define('S', Items.SOUL_LANTERN)
                .define('E', earthEgg)
                .unlockedBy(getHasName(earthEgg), has(earthEgg))
                .save(output, key("bone_dragon_egg"));
        shaped(RecipeCategory.MISC, ModBlocks.RARE_DRAGON_EGGS.get(DragonBreed.TWIN).get())
                .pattern(" G ")
                .pattern("FDI")
                .pattern(" G ")
                .define('G', ModItems.GEMSTONE.get())
                .define('F', fireEgg)
                .define('D', draconium)
                .define('I', iceEgg)
                .unlockedBy(getHasName(fireEgg), has(fireEgg))
                .save(output, key("twin_dragon_egg"));
        shaped(RecipeCategory.MISC, ModBlocks.RARE_DRAGON_EGGS.get(DragonBreed.PYGMY).get())
                .pattern("HSH")
                .pattern("SES")
                .pattern("HSH")
                .define('H', Items.HONEYCOMB)
                .define('S', ModTags.Items.DRAGON_SCALES)
                .define('E', net.neoforged.neoforge.common.Tags.Items.EGGS)
                .unlockedBy("has_dragon_scales", has(ModTags.Items.DRAGON_SCALES))
                .save(output, key("pygmy_dragon_egg"));
        // Sattel für zwei und die Taschen dazu
        shaped(RecipeCategory.TRANSPORTATION, ModItems.DRAGON_SADDLE.get())
                .pattern("LDL")
                .pattern("RSR")
                .pattern("I I")
                .define('L', Items.LEATHER)
                .define('D', ModTags.Items.DRAGON_SCALES)
                .define('R', Items.LEAD)
                .define('S', Items.SADDLE)
                .define('I', steel)
                .unlockedBy(getHasName(Items.SADDLE), has(Items.SADDLE))
                .save(output, key("dragon_saddle"));
        shaped(RecipeCategory.TRANSPORTATION, ModItems.DRAGON_SADDLEBAGS.get())
                .pattern("LGL")
                .pattern("CLC")
                .pattern("LWL")
                .define('L', Items.LEATHER)
                .define('G', Items.GOLD_INGOT)
                .define('C', net.neoforged.neoforge.common.Tags.Items.CHESTS_WOODEN)
                .define('W', ItemTags.WOOL)
                .unlockedBy(getHasName(ModItems.DRAGON_SADDLE.get()), has(ModItems.DRAGON_SADDLE.get()))
                .save(output, key("dragon_saddlebags"));
    }

    // =====================================================================================
    // Magie
    // =====================================================================================

    private void magicRecipes() {
        Item aetherit = ModItems.AETHERIT.get();
        Item dust = ModItems.WISP_DUST.get();
        // Aetherkern: Aetherit und Irrlichtstaub um die Essenz eines Drachen (Draconium) – das Herz des Stabs
        Item draconium = ModItems.DRACONIUM.get();
        shaped(RecipeCategory.MISC, ModItems.AETHER_CORE.get())
                .pattern("WAW")
                .pattern("ADA")
                .pattern("WAW")
                .define('A', aetherit)
                .define('W', dust)
                .define('D', draconium)
                .unlockedBy(getHasName(draconium), has(draconium))
                .save(output, key("aether_core"));
        // Aetherit-Stab: der Kern in einer Fassung aus Stahl auf zwei beschlagenen Griffen (nur so zu bekommen)
        Item core = ModItems.AETHER_CORE.get();
        shaped(RecipeCategory.COMBAT, ModItems.AETHERIT_STAFF.get())
                .pattern(" SK")
                .pattern(" HS")
                .pattern("H  ")
                .define('K', core)
                .define('S', ModItems.STEEL_INGOT.get())
                .define('H', ModItems.REINFORCED_HANDLE.get())
                .unlockedBy(getHasName(core), has(core))
                .save(output, key("aetherit_staff"));
        // Magietisch: Buch und Aetherit auf Gold und Obsidian, darunter polierter Tiefenschiefer (wie ein Zaubertisch der Erzmagier)
        shaped(RecipeCategory.DECORATIONS, ModBlocks.MAGIC_TABLE.get())
                .pattern("ABA")
                .pattern("GOG")
                .pattern("DDD")
                .define('A', aetherit)
                .define('B', Items.BOOK)
                .define('G', Items.GOLD_INGOT)
                .define('O', Items.OBSIDIAN)
                .define('D', Items.POLISHED_DEEPSLATE)
                .unlockedBy(getHasName(aetherit), has(aetherit))
                .save(output, key("magic_table"));
        // Drachenkompass: Kompass, gefasst in Edelsteine, mit Draconium (Essenz der Drachen) und Aetherit (Magie)
        shaped(RecipeCategory.TOOLS, ModItems.DRAGON_COMPASS.get())
                .pattern(" D ")
                .pattern("GCG")
                .pattern(" A ")
                .define('D', ModItems.DRACONIUM.get())
                .define('G', ModItems.GEMSTONE.get())
                // seit 1.0 Beta 13 nur noch der Wegkompass (den Kompass von Minecraft gibt es nicht mehr)
                .define('C', ModItems.WAYSTONE_COMPASS.get())
                .define('A', aetherit)
                .unlockedBy(getHasName(ModItems.DRACONIUM.get()), has(ModItems.DRACONIUM.get()))
                .save(output, key("dragon_compass"));
        // Wegkompass (seit 1.12; der Kompass von Minecraft lässt sich nicht mehr herstellen): Gehäuse aus Kupfer, Redstone für
        // die Nadel, eine Goldöse
        shaped(RecipeCategory.TOOLS, ModItems.WAYSTONE_COMPASS.get())
                .pattern(" N ")
                .pattern("CRC")
                .pattern(" C ")
                .define('N', Items.GOLD_NUGGET)
                .define('C', Items.COPPER_INGOT)
                .define('R', Items.REDSTONE)
                .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT))
                .save(output, key("waystone_compass"));
        // Wegstein: Steinziegel, ein Kupferband und Aetherit als leuchtender Kristall
        shaped(RecipeCategory.DECORATIONS, ModBlocks.WAYSTONE.get())
                .pattern(" A ")
                .pattern("SCS")
                .pattern("SSS")
                .define('A', aetherit)
                .define('S', Items.STONE_BRICKS)
                .define('C', Items.COPPER_INGOT)
                .unlockedBy(getHasName(aetherit), has(aetherit))
                .save(output, key("waystone"));
        // ohne Kompass: eine leere Karte aus neun Blatt Papier, der Bergungskompass aus dem Wegkompass
        shaped(RecipeCategory.MISC, Items.MAP)
                .pattern("PPP")
                .pattern("PPP")
                .pattern("PPP")
                .define('P', Items.PAPER)
                .unlockedBy(getHasName(Items.PAPER), has(Items.PAPER))
                .save(output, key("map_from_paper"));
        shaped(RecipeCategory.TOOLS, Items.RECOVERY_COMPASS)
                .pattern("EEE")
                .pattern("ECE")
                .pattern("EEE")
                .define('E', Items.ECHO_SHARD)
                .define('C', ModItems.WAYSTONE_COMPASS.get())
                .unlockedBy(getHasName(Items.ECHO_SHARD), has(Items.ECHO_SHARD))
                .save(output, key("recovery_compass_from_waystone_compass"));
        // Chronik des Siegels (falls verloren): Buch und Gold
        shapeless(RecipeCategory.MISC, ModItems.CHRONICLE.get())
                .requires(Items.BOOK)
                .requires(Items.GOLD_INGOT)
                .unlockedBy("has_book", has(Items.BOOK))
                .save(output, key("chronicle"));
        sealstoneRecipes();
        goldLeafRecipe();
        // Runen werden nicht mehr hergestellt: Zauber lehren jetzt die Zaubertafeln der Erzmagier (am Magietisch)
    }

    /**
     * Siegelstein: aus Tiefenschiefer-Bruchstein und einer Amethystscherbe (die Hüter mischten Kristallstaub in ihren
     * Stein); poliert, als Ziegel, gemeißelt, rissig (im Ofen) und bemoost.
     */
    /** Blattgold: acht Stein um einen Goldbarren (ein Barren reicht für acht Blöcke – nur zur Zierde, kein Gold zurück). */
    private void goldLeafRecipe() {
        shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.GOLD_LEAF_BLOCK.get(), 8)
                .pattern("SSS")
                .pattern("SGS")
                .pattern("SSS")
                .define('S', Items.STONE)
                .define('G', Items.GOLD_INGOT)
                .unlockedBy("has_gold_ingot", has(Items.GOLD_INGOT))
                .save(output, key("gold_leaf_block"));
    }

    private void sealstoneRecipes() {
        ItemLike sealstone = ModBlocks.SEALSTONE.base().get();
        ItemLike bricks = ModBlocks.SEALSTONE_BRICKS.base().get();
        ItemLike polished = ModBlocks.POLISHED_SEALSTONE.get();
        shaped(RecipeCategory.BUILDING_BLOCKS, sealstone, 8)
                .pattern("DDD")
                .pattern("DAD")
                .pattern("DDD")
                .define('D', Items.COBBLED_DEEPSLATE)
                .define('A', Items.AMETHYST_SHARD)
                .unlockedBy("has_amethyst_shard", has(Items.AMETHYST_SHARD))
                .save(output, key("sealstone"));
        shaped(RecipeCategory.BUILDING_BLOCKS, polished, 4)
                .pattern("SS")
                .pattern("SS")
                .define('S', sealstone)
                .unlockedBy(getHasName(sealstone), has(sealstone))
                .save(output, key("polished_sealstone"));
        shaped(RecipeCategory.BUILDING_BLOCKS, bricks, 4)
                .pattern("PP")
                .pattern("PP")
                .define('P', polished)
                .unlockedBy(getHasName(polished), has(polished))
                .save(output, key("sealstone_bricks"));
        shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.CHISELED_SEALSTONE.get())
                .pattern("S")
                .pattern("S")
                .define('S', ModBlocks.SEALSTONE_BRICKS.slab().get())
                .unlockedBy(getHasName(bricks), has(bricks))
                .save(output, key("chiseled_sealstone"));
        save(SimpleCookingRecipeBuilder.smelting(Ingredient.of(bricks), RecipeCategory.BUILDING_BLOCKS, CookingBookCategory.BLOCKS,
                ModBlocks.CRACKED_SEALSTONE_BRICKS.get(), 0.1f, 200).unlockedBy(getHasName(bricks), has(bricks)), "cracked_sealstone_bricks");
        shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.MOSSY_SEALSTONE_BRICKS.get())
                .requires(bricks)
                .requires(Items.MOSS_BLOCK)
                .unlockedBy(getHasName(bricks), has(bricks))
                .save(output, key("mossy_sealstone_bricks"));
        stonecut(polished, 1, sealstone);
        stonecut(bricks, 1, sealstone, polished);
        stonecut(ModBlocks.CHISELED_SEALSTONE.get(), 1, sealstone, polished);
    }

    // =====================================================================================
    // Schattenwelt
    // =====================================================================================

    // =====================================================================================
    // Die Leere
    // =====================================================================================

    private void voidRecipes() {
        ItemLike stone = io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_STONE.base().get();
        ItemLike polished = io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.POLISHED_VOID_STONE.base().get();
        ItemLike bricks = io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_STONE_BRICKS.base().get();
        ItemLike chiseled = io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.CHISELED_VOID_STONE.get();
        shaped(RecipeCategory.BUILDING_BLOCKS, polished, 4).pattern("SS").pattern("SS").define('S', stone)
                .unlockedBy(getHasName(stone), has(stone)).save(output, key("polished_void_stone"));
        shaped(RecipeCategory.BUILDING_BLOCKS, bricks, 4).pattern("PP").pattern("PP").define('P', polished)
                .unlockedBy(getHasName(polished), has(polished)).save(output, key("void_stone_bricks"));
        shaped(RecipeCategory.BUILDING_BLOCKS, chiseled).pattern("S").pattern("S")
                .define('S', io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_STONE_BRICKS.slab().get())
                .unlockedBy(getHasName(bricks), has(bricks)).save(output, key("chiseled_void_stone"));
        save(SimpleCookingRecipeBuilder.smelting(Ingredient.of(bricks), RecipeCategory.BUILDING_BLOCKS, CookingBookCategory.BLOCKS,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.CRACKED_VOID_STONE_BRICKS.get(), 0.1f, 200)
                .unlockedBy(getHasName(bricks), has(bricks)), "cracked_void_stone_bricks");
        stonecut(polished, 1, stone);
        stonecut(bricks, 1, stone, polished);
        stonecut(chiseled, 1, stone, polished, bricks);
        for (BuildingSet set : List.of(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.POLISHED_VOID_STONE,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_STONE_BRICKS)) {
            stonecut(set.stairs().get(), 1, stone);
            stonecut(set.slab().get(), 2, stone);
            if (set.wall() != null) {
                stonecut(set.wall().get(), 1, stone);
            }
        }
        // Sternenmarmor (nur aus den Ruinen der Alten)
        ItemLike marble = io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.ASTRAL_MARBLE.base().get();
        ItemLike marbleBricks = io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.ASTRAL_MARBLE_BRICKS.base().get();
        ItemLike pillar = io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.ASTRAL_PILLAR.get();
        ItemLike chiseledMarble = io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.CHISELED_ASTRAL_MARBLE.get();
        shaped(RecipeCategory.BUILDING_BLOCKS, marbleBricks, 4).pattern("MM").pattern("MM").define('M', marble)
                .unlockedBy(getHasName(marble), has(marble)).save(output, key("astral_marble_bricks"));
        shaped(RecipeCategory.BUILDING_BLOCKS, pillar, 2).pattern("M").pattern("M").define('M', marble)
                .unlockedBy(getHasName(marble), has(marble)).save(output, key("astral_pillar"));
        shaped(RecipeCategory.BUILDING_BLOCKS, chiseledMarble).pattern("S").pattern("S")
                .define('S', io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.ASTRAL_MARBLE_BRICKS.slab().get())
                .unlockedBy(getHasName(marbleBricks), has(marbleBricks)).save(output, key("chiseled_astral_marble"));
        stonecut(marbleBricks, 1, marble);
        stonecut(pillar, 1, marble);
        stonecut(chiseledMarble, 1, marble, marbleBricks);
        // Leerenkristall aus vier Splittern
        ItemLike shard = io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get();
        shaped(RecipeCategory.BUILDING_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_CRYSTAL.get())
                .pattern("SS").pattern("SS").define('S', shard)
                .unlockedBy(getHasName(shard), has(shard)).save(output, key("void_crystal"));
    }

    private void shadowRecipes() {
        ItemLike stone = ShadowBlocks.SHADOW_STONE.base().get();
        ItemLike polished = ShadowBlocks.POLISHED_SHADOW_STONE.base().get();
        ItemLike bricks = ShadowBlocks.SHADOW_STONE_BRICKS.base().get();
        shaped(RecipeCategory.BUILDING_BLOCKS, polished, 4)
                .pattern("SS")
                .pattern("SS")
                .define('S', stone)
                .unlockedBy(getHasName(stone), has(stone))
                .save(output, key("polished_shadow_stone"));
        shaped(RecipeCategory.BUILDING_BLOCKS, bricks, 4)
                .pattern("PP")
                .pattern("PP")
                .define('P', polished)
                .unlockedBy(getHasName(polished), has(polished))
                .save(output, key("shadow_stone_bricks"));
        shaped(RecipeCategory.BUILDING_BLOCKS, ShadowBlocks.CHISELED_SHADOW_STONE.get())
                .pattern("S")
                .pattern("S")
                .define('S', ShadowBlocks.SHADOW_STONE_BRICKS.slab().get())
                .unlockedBy(getHasName(bricks), has(bricks))
                .save(output, key("chiseled_shadow_stone"));
        save(SimpleCookingRecipeBuilder.smelting(Ingredient.of(bricks), RecipeCategory.BUILDING_BLOCKS, CookingBookCategory.BLOCKS,
                ShadowBlocks.CRACKED_SHADOW_STONE_BRICKS.get(), 0.1f, 200).unlockedBy(getHasName(bricks), has(bricks)),
                "cracked_shadow_stone_bricks");
        stonecut(polished, 1, stone);
        stonecut(bricks, 1, stone, polished);
        stonecut(ShadowBlocks.CHISELED_SHADOW_STONE.get(), 1, stone, polished, bricks);
        for (BuildingSet set : List.of(ShadowBlocks.POLISHED_SHADOW_STONE, ShadowBlocks.SHADOW_STONE_BRICKS)) {
            stonecut(set.stairs().get(), 1, stone);
            stonecut(set.slab().get(), 2, stone);
            if (set.wall() != null) {
                stonecut(set.wall().get(), 1, stone);
            }
        }
        // Tiefschattenstein lässt sich zu Schattenstein zerschlagen (für alle, die Ziegel brauchen)
        stonecut(stone, 1, ShadowBlocks.DEEP_SHADOW_STONE.get());

        // Schattenholz
        ItemLike planks = ShadowBlocks.SHADOW_PLANKS.base().get();
        shapeless(RecipeCategory.BUILDING_BLOCKS, planks, 4)
                .requires(ModTags.Items.SHADOW_LOGS)
                .unlockedBy("has_shadow_log", has(ModTags.Items.SHADOW_LOGS))
                .save(output, key("shadow_planks"));
        wood(ShadowBlocks.SHADOW_WOOD.get(), ShadowBlocks.SHADOW_LOG.get(), "shadow_wood");
        wood(ShadowBlocks.STRIPPED_SHADOW_WOOD.get(), ShadowBlocks.STRIPPED_SHADOW_LOG.get(), "stripped_shadow_wood");
        Ingredient shadowPlanks = Ingredient.of(planks);
        doorBuilder(ShadowBlocks.SHADOW_DOOR.get(), shadowPlanks).unlockedBy(getHasName(planks), has(planks))
                .save(output, key("shadow_door"));
        trapdoorBuilder(ShadowBlocks.SHADOW_TRAPDOOR.get(), shadowPlanks).unlockedBy(getHasName(planks), has(planks))
                .save(output, key("shadow_trapdoor"));
        fenceBuilder(ShadowBlocks.SHADOW_FENCE.get(), shadowPlanks).unlockedBy(getHasName(planks), has(planks))
                .save(output, key("shadow_fence"));
        fenceGateBuilder(ShadowBlocks.SHADOW_FENCE_GATE.get(), shadowPlanks).unlockedBy(getHasName(planks), has(planks))
                .save(output, key("shadow_fence_gate"));

        // Dämmerbrot: drei Ähren Dämmerkorn
        Item duskgrain = ShadowItems.DUSKGRAIN.get();
        shaped(RecipeCategory.FOOD, ShadowItems.DUSK_BREAD.get())
                .pattern("###")
                .define('#', duskgrain)
                .unlockedBy(getHasName(duskgrain), has(duskgrain))
                .save(output, key("dusk_bread"));

        // Aschschnee: drei Blöcke ergeben sechs Schichten, vier Schichten wieder einen Block
        shaped(RecipeCategory.BUILDING_BLOCKS, ShadowBlocks.ASH_SNOW.get(), 6)
                .pattern("###")
                .define('#', ShadowBlocks.ASH_SNOW_BLOCK.get())
                .unlockedBy(getHasName(ShadowBlocks.ASH_SNOW_BLOCK.get()), has(ShadowBlocks.ASH_SNOW_BLOCK.get()))
                .save(output, key("ash_snow"));
        shaped(RecipeCategory.BUILDING_BLOCKS, ShadowBlocks.ASH_SNOW_BLOCK.get())
                .pattern("##")
                .pattern("##")
                .define('#', ShadowBlocks.ASH_SNOW.get())
                .unlockedBy(getHasName(ShadowBlocks.ASH_SNOW.get()), has(ShadowBlocks.ASH_SNOW.get()))
                .save(output, key("ash_snow_block_from_layers"));
    }

    /**
     * Das Feenreich: Feenstein- und Mondsteinziegel, gemeißelter Mondstein, Glimmerholz – und der Feenstaub, der das Portal
     * entzündet (Amethyst, Leuchtbeeren und eine Blüte). Mondsteinziegel gibt es schon in der Oberwelt: vier Steinziegel um
     * einen Amethystsplitter.
     */
    private void faeRecipes() {
        Item amethyst = Items.AMETHYST_SHARD;
        shapeless(RecipeCategory.MISC, FaeBlocks.FAE_DUST.get(), 2)
                .requires(amethyst)
                .requires(Items.GLOW_BERRIES)
                .requires(net.minecraft.tags.BlockItemTags.SMALL_FLOWERS.item())
                .unlockedBy(getHasName(amethyst), has(amethyst))
                .save(output, key("fae_dust"));
        ItemLike moonstone = FaeBlocks.MOONSTONE_BRICKS.base().get();
        shaped(RecipeCategory.BUILDING_BLOCKS, moonstone, 4)
                .pattern(" B ")
                .pattern("BAB")
                .pattern(" B ")
                .define('B', Blocks.STONE_BRICKS)
                .define('A', amethyst)
                .unlockedBy(getHasName(amethyst), has(amethyst))
                .save(output, key("moonstone_bricks"));
        shaped(RecipeCategory.BUILDING_BLOCKS, FaeBlocks.CHISELED_MOONSTONE.get())
                .pattern("#")
                .pattern("#")
                .define('#', FaeBlocks.MOONSTONE_BRICKS.slab().get())
                .unlockedBy(getHasName(moonstone), has(moonstone))
                .save(output, key("chiseled_moonstone"));
        stonecut(FaeBlocks.CHISELED_MOONSTONE.get(), 1, moonstone);
        // Mondstein (0.96): der Stein aus dem Feenreich – Block, Ziegel aus Feensteinziegeln, die Rüstung der Zauberer
        Item gem = FaeBlocks.MOONSTONE.get();
        storage(gem, FaeBlocks.MOONSTONE_BLOCK.get());
        smeltOre(gem, 1.0f, FaeBlocks.MOONSTONE_ORE.get());
        shaped(RecipeCategory.BUILDING_BLOCKS, moonstone, 8)
                .pattern("BBB")
                .pattern("BMB")
                .pattern("BBB")
                .define('B', FaeBlocks.FAESTONE_BRICKS.base().get())
                .define('M', gem)
                .unlockedBy(getHasName(gem), has(gem))
                .save(output, key("moonstone_bricks_from_moonstone"));
        this.moonstoneArmor(gem);
        // Aquamarin (0.97): Block, Erz schmelzen, die Taucherrüstung
        Item aquamarine = io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE.get();
        storage(aquamarine, io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE_BLOCK.get());
        smeltOre(aquamarine, 1.0f, io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE_ORE.get(),
                io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks.DEEP_AQUAMARINE_ORE.get());
        this.aquamarineArmor(aquamarine);
        Item duskQuartz = io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ.get();
        storage(duskQuartz, io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ_BLOCK.get());
        smeltOre(duskQuartz, 1.0f, io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ_ORE.get(), io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DEEP_DUSK_QUARTZ_ORE.get());
        this.duskArmor(duskQuartz);
        // Himmelseisen und die Rüstung der Sternwandler (0.99)
        Item skyIron = io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_INGOT.get();
        storage(skyIron, io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_BLOCK.get());
        smeltOre(skyIron, 1.2f, io.github.sirschrolli.kingdomsatwar.registry.VoidGear.RAW_SKY_IRON.get(), io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_ORE.get());
        this.starwalkerArmor(skyIron);
        // Meteoreisen und die Meteorklinge (2.4.2): zwei Barren Meteoreisen, die Parierstange aus Gold, der Griff eine Lohenrute
        Item meteoricIron = io.github.sirschrolli.kingdomsatwar.registry.Sky.METEORIC_IRON_INGOT.get();
        storage(meteoricIron, io.github.sirschrolli.kingdomsatwar.registry.Sky.METEORIC_IRON_BLOCK.get());
        smeltOre(meteoricIron, 1.5f, io.github.sirschrolli.kingdomsatwar.registry.Sky.RAW_METEORIC_IRON.get());
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Sky.METEOR_BLADE.get())
                .pattern(" M ")
                .pattern(" M ")
                .pattern("GBG")
                .define('M', meteoricIron)
                .define('G', Items.GOLD_INGOT)
                .define('B', Items.BLAZE_ROD)
                .unlockedBy(getHasName(meteoricIron), has(meteoricIron))
                .save(output, key(getItemName(io.github.sirschrolli.kingdomsatwar.registry.Sky.METEOR_BLADE.get())));
        // die Meteorarmbrust (1.0 Beta 11): wie eine Armbrust, nur aus Meteoreisen und Lohenruten
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Sky.METEOR_CROSSBOW.get())
                .pattern("BMB")
                .pattern("STS")
                .pattern(" M ")
                .define('B', Items.BLAZE_ROD)
                .define('M', meteoricIron)
                .define('S', Items.STRING)
                .define('T', Items.TRIPWIRE_HOOK)
                .unlockedBy(getHasName(meteoricIron), has(meteoricIron))
                .save(output, key(getItemName(io.github.sirschrolli.kingdomsatwar.registry.Sky.METEOR_CROSSBOW.get())));
        // die Wurfwaffen (2.5.0): aus Stahl, mit Lederwicklung oder Holzstiel; die Bola aus Eisengewichten und Schnur
        Item steelIngot = ModItems.STEEL_INGOT.get();
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Knights.THROWING_KNIFE.get(), 6)
                .pattern("S")
                .pattern("S")
                .pattern("L")
                .define('S', steelIngot)
                .define('L', Items.LEATHER)
                .unlockedBy(getHasName(steelIngot), has(steelIngot))
                .save(output, key("throwing_knife"));
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Knights.THROWING_AXE.get(), 2)
                .pattern("SS")
                .pattern(" T")
                .define('S', steelIngot)
                .define('T', Items.STICK)
                .unlockedBy(getHasName(steelIngot), has(steelIngot))
                .save(output, key("throwing_axe"));
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Knights.JAVELIN.get(), 3)
                .pattern("  S")
                .pattern(" T ")
                .pattern("L  ")
                .define('S', steelIngot)
                .define('T', Items.STICK)
                .define('L', Items.LEATHER)
                .unlockedBy(getHasName(steelIngot), has(steelIngot))
                .save(output, key("javelin"));
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Knights.BOLA.get(), 2)
                .pattern("N N")
                .pattern(" W ")
                .pattern(" N ")
                .define('N', Items.IRON_NUGGET)
                .define('W', Items.STRING)
                .unlockedBy(getHasName(Items.STRING), has(Items.STRING))
                .save(output, key("bola"));
        // der Pfeilmacher (3.7.5): Spitzen aus Stahl oder Seesilber wie beim Pfeil aus Feuerstein (je vier); Widerhaken aus einem
        // Eisenbarren für vier Pfeile; der Brandsatz aus Kohle und Faden (Werg) für vier
        Item seaSilverIngot = io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_INGOT.get();
        for (Item[] head : new Item[][] {{io.github.sirschrolli.kingdomsatwar.registry.Fletching.STEEL_ARROW.get(), steelIngot},
                {io.github.sirschrolli.kingdomsatwar.registry.Fletching.SILVER_ARROW.get(), seaSilverIngot}}) {
            shaped(RecipeCategory.COMBAT, head[0], 4)
                    .pattern("X")
                    .pattern("#")
                    .pattern("Y")
                    .define('X', head[1])
                    .define('#', Items.STICK)
                    .define('Y', Items.FEATHER)
                    .unlockedBy(getHasName(head[1]), has(head[1]))
                    .save(output, key(getItemName(head[0])));
        }
        shapeless(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Fletching.BARBED_ARROW.get(), 4)
                .requires(Items.ARROW, 4)
                .requires(Items.IRON_INGOT)
                .unlockedBy(getHasName(Items.ARROW), has(Items.ARROW))
                .save(output, key("barbed_arrow"));
        shapeless(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Fletching.FIRE_ARROW.get(), 4)
                .requires(Items.ARROW, 4)
                .requires(this.tag(ItemTags.COALS))
                .requires(Items.STRING)
                .unlockedBy(getHasName(Items.ARROW), has(Items.ARROW))
                .save(output, key("fire_arrow"));
        // der Fallensteller (3.7.6): zwei Schlingen aus Schnur und einem Stock; die Kastenfalle aus Brettern, zwei Eisengittern und einem
        // Haken als Auslöser; ein Fellteppich aus einem Fell auf Leder
        Item snare = io.github.sirschrolli.kingdomsatwar.registry.Trapping.SNARE.get().asItem();
        Item animalTrap = io.github.sirschrolli.kingdomsatwar.registry.Trapping.ANIMAL_TRAP.get().asItem();
        shapeless(RecipeCategory.TOOLS, snare, 2)
                .requires(Items.STRING, 2)
                .requires(Items.STICK)
                .unlockedBy(getHasName(Items.STRING), has(Items.STRING))
                .save(output, key("snare"));
        shaped(RecipeCategory.TOOLS, animalTrap)
                .pattern("PPP")
                .pattern("BHB")
                .pattern("PPP")
                .define('P', this.tag(ItemTags.PLANKS))
                .define('B', Items.IRON_BARS)
                .define('H', Items.TRIPWIRE_HOOK)
                .unlockedBy(getHasName(Items.TRIPWIRE_HOOK), has(Items.TRIPWIRE_HOOK))
                .save(output, key("animal_trap"));
        for (int i = 0; i < 4; i++) {
            Item pelt = io.github.sirschrolli.kingdomsatwar.registry.Trapping.pelts().get(i).get();
            Item rug = io.github.sirschrolli.kingdomsatwar.registry.Trapping.rugs().get(i).get().asItem();
            shapeless(RecipeCategory.DECORATIONS, rug)
                    .requires(pelt)
                    .requires(Items.LEATHER)
                    .unlockedBy(getHasName(pelt), has(pelt))
                    .save(output, key(getItemName(rug)));
        }
        // die Rossharnische (2.5.1): aus Ketten oder Stahl mit einem Lederpolster; der Mithrilharnisch auf einem Stahlharnisch.
        // Gefärbt tragen sie eine Schabracke (im Kessel wieder abzuwaschen)
        Item chainBarding = io.github.sirschrolli.kingdomsatwar.registry.Knights.CHAIN_BARDING.get();
        Item steelBarding = io.github.sirschrolli.kingdomsatwar.registry.Knights.STEEL_BARDING.get();
        Item mithrilBarding = io.github.sirschrolli.kingdomsatwar.registry.Knights.MITHRIL_BARDING.get();
        Item mithril = io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_INGOT.get();
        shaped(RecipeCategory.COMBAT, chainBarding)
                .pattern("C C")
                .pattern("CCC")
                .pattern("CLC")
                .define('C', Items.IRON_CHAIN)
                .define('L', Items.LEATHER)
                .unlockedBy(getHasName(Items.IRON_CHAIN), has(Items.IRON_CHAIN))
                .save(output, key("chain_barding"));
        shaped(RecipeCategory.COMBAT, steelBarding)
                .pattern("S S")
                .pattern("SSS")
                .pattern("SLS")
                .define('S', steelIngot)
                .define('L', Items.LEATHER)
                .unlockedBy(getHasName(steelIngot), has(steelIngot))
                .save(output, key("steel_barding"));
        shaped(RecipeCategory.COMBAT, mithrilBarding)
                .pattern("M M")
                .pattern("MBM")
                .pattern("M M")
                .define('M', mithril)
                .define('B', steelBarding)
                .unlockedBy(getHasName(mithril), has(mithril))
                .save(output, key("mithril_barding"));
        for (Item barding : new Item[] {chainBarding, steelBarding, mithrilBarding}) {
            net.minecraft.data.recipes.CustomCraftingRecipeBuilder.customCrafting(RecipeCategory.MISC,
                            (common, book) -> new net.minecraft.world.item.crafting.DyeRecipe(common, book, Ingredient.of(barding), this.tag(ItemTags.DYES),
                                    new net.minecraft.world.item.ItemStackTemplate(barding)))
                    .unlockedBy(getHasName(barding), has(barding)).group("dyed_barding")
                    .save(output, key(getItemName(barding) + "_dyed"));
        }
        // der berittene Kampf (2.5.2): die Ritterlanze (Stahlspitze, Schaft, Brechscheibe aus Eisen um den Griff), gefärbt mit Wimpel;
        // die Stechpuppe aus Schild, Balken, Sandsack (Wolle), Pfosten (Zaun) und Füßen (Bretter)
        Item knightLance = io.github.sirschrolli.kingdomsatwar.registry.Knights.KNIGHT_LANCE.get();
        shaped(RecipeCategory.COMBAT, knightLance)
                .pattern("  S")
                .pattern("IT ")
                .pattern("TI ")
                .define('S', steelIngot)
                .define('T', Items.STICK)
                .define('I', Items.IRON_INGOT)
                .unlockedBy(getHasName(steelIngot), has(steelIngot))
                .save(output, key("knight_lance"));
        net.minecraft.data.recipes.CustomCraftingRecipeBuilder.customCrafting(RecipeCategory.MISC,
                        (common, book) -> new net.minecraft.world.item.crafting.DyeRecipe(common, book, Ingredient.of(knightLance), this.tag(ItemTags.DYES),
                                new net.minecraft.world.item.ItemStackTemplate(knightLance)))
                .unlockedBy(getHasName(knightLance), has(knightLance))
                .save(output, key("knight_lance_dyed"));
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Knights.QUINTAIN.get())
                .pattern("STW")
                .pattern(" F ")
                .pattern("PPP")
                .define('S', Items.SHIELD)
                .define('T', Items.STICK)
                .define('W', ItemTags.WOOL)
                .define('F', ItemTags.WOODEN_FENCES)
                .define('P', ItemTags.PLANKS)
                .unlockedBy(getHasName(Items.SHIELD), has(Items.SHIELD))
                .save(output, key("quintain"));
        // Chronit und die Rüstung der Zeitwächter (1.1)
        Item chronit = io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT.get();
        storage(chronit, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT_BLOCK.get());
        smeltOre(chronit, 1.4f, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT_ORE.get());
        this.timewardenArmor(chronit);
        // Feueropal und die Rüstung der Glutwandler (1.1.6)
        Item fireOpal = io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL.get();
        storage(fireOpal, io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL_BLOCK.get());
        smeltOre(fireOpal, 1.2f, io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL_ORE.get(),
                io.github.sirschrolli.kingdomsatwar.registry.FlameGear.BLACKSTONE_FIRE_OPAL_ORE.get());
        this.emberwalkerArmor(fireOpal);
        // Phasit (seit 1.4)
        Item phasit = io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT.get();
        storage(phasit, io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT_BLOCK.get());
        smeltOre(phasit, 1.2f, io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT_ORE.get());
        this.voidwalkerArmor(phasit);
        // Hallkristall (seit 1.6)
        Item echo = io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL.get();
        storage(echo, io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL_BLOCK.get());
        smeltOre(echo, 1.2f, io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL_ORE.get());
        this.listenerArmor(echo);
        // der Uhrturm (1.1): Uhrbronze aus Kupfer und Gold, Uhrwerk aus Uhrbronze und Chronit, Zifferblatt aus Kalzit und Knochenmehl
        ItemLike clockBronze = io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCK_BRONZE.base().get();
        shaped(RecipeCategory.BUILDING_BLOCKS, clockBronze, 4).pattern("CGC").pattern("GCG").pattern("CGC")
                .define('C', net.minecraft.world.item.Items.COPPER_INGOT).define('G', net.minecraft.world.item.Items.GOLD_NUGGET)
                .unlockedBy(getHasName(net.minecraft.world.item.Items.COPPER_INGOT), has(net.minecraft.world.item.Items.COPPER_INGOT))
                .save(output, key("clock_bronze"));
        shaped(RecipeCategory.BUILDING_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCKWORK.get(), 4).pattern(" B ").pattern("BCB")
                .pattern(" B ").define('B', clockBronze).define('C', chronit).unlockedBy(getHasName(chronit), has(chronit)).save(output, key("clockwork"));
        shaped(RecipeCategory.BUILDING_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCK_FACE.get(), 4).pattern(" K ").pattern("K K")
                .pattern(" K ")   // (vier im Quadrat wären polierter Kalzit)
                .define('K', net.minecraft.world.item.Items.CALCITE)
                .unlockedBy(getHasName(net.minecraft.world.item.Items.CALCITE), has(net.minecraft.world.item.Items.CALCITE))
                .save(output, key("clock_face"));
        ItemLike faestone = FaeBlocks.FAESTONE.base().get();
        ItemLike faeBricks = FaeBlocks.FAESTONE_BRICKS.base().get();
        shaped(RecipeCategory.BUILDING_BLOCKS, faeBricks, 4)
                .pattern("##")
                .pattern("##")
                .define('#', faestone)
                .unlockedBy(getHasName(faestone), has(faestone))
                .save(output, key("faestone_bricks"));
        stonecut(faeBricks, 1, faestone);
        for (ItemLike part : List.of(FaeBlocks.FAESTONE_BRICKS.stairs().get(), FaeBlocks.FAESTONE_BRICKS.wall().get())) {
            stonecut(part, 1, faestone);
        }
        stonecut(FaeBlocks.FAESTONE_BRICKS.slab().get(), 2, faestone);
        shapeless(RecipeCategory.BUILDING_BLOCKS, FaeBlocks.MOSSY_FAESTONE_BRICKS.get())
                .requires(faeBricks)
                .requires(FaeBlocks.FAE_MOSS.get())
                .unlockedBy(getHasName(FaeBlocks.FAE_MOSS.get()), has(FaeBlocks.FAE_MOSS.get()))
                .save(output, key("mossy_faestone_bricks"));

        // Glimmerholz
        ItemLike planks = FaeBlocks.GLIMMERWOOD_PLANKS.base().get();
        shapeless(RecipeCategory.BUILDING_BLOCKS, planks, 4)
                .requires(ModTags.Items.GLIMMERWOOD_LOGS)
                .unlockedBy("has_glimmerwood_log", has(ModTags.Items.GLIMMERWOOD_LOGS))
                .save(output, key("glimmerwood_planks"));
        wood(FaeBlocks.GLIMMERWOOD_WOOD.get(), FaeBlocks.GLIMMERWOOD_LOG.get(), "glimmerwood_wood");
        wood(FaeBlocks.STRIPPED_GLIMMERWOOD_WOOD.get(), FaeBlocks.STRIPPED_GLIMMERWOOD_LOG.get(), "stripped_glimmerwood_wood");
        Ingredient glimmerPlanks = Ingredient.of(planks);
        doorBuilder(FaeBlocks.GLIMMERWOOD_DOOR.get(), glimmerPlanks).unlockedBy(getHasName(planks), has(planks))
                .save(output, key("glimmerwood_door"));
        trapdoorBuilder(FaeBlocks.GLIMMERWOOD_TRAPDOOR.get(), glimmerPlanks).unlockedBy(getHasName(planks), has(planks))
                .save(output, key("glimmerwood_trapdoor"));
        fenceBuilder(FaeBlocks.GLIMMERWOOD_FENCE.get(), glimmerPlanks).unlockedBy(getHasName(planks), has(planks))
                .save(output, key("glimmerwood_fence"));
        fenceGateBuilder(FaeBlocks.GLIMMERWOOD_FENCE_GATE.get(), glimmerPlanks).unlockedBy(getHasName(planks), has(planks))
                .save(output, key("glimmerwood_fence_gate"));

        // Enderholz (2.0)
        ItemLike enderPlanks = io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_PLANKS.base().get();
        shapeless(RecipeCategory.BUILDING_BLOCKS, enderPlanks, 4)
                .requires(ModTags.Items.ENDERWOOD_LOGS)
                .unlockedBy("has_enderwood_log", has(ModTags.Items.ENDERWOOD_LOGS))
                .save(output, key("enderwood_planks"));
        wood(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_WOOD.get(), io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_LOG.get(), "enderwood_wood");
        wood(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STRIPPED_ENDERWOOD_WOOD.get(), io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STRIPPED_ENDERWOOD_LOG.get(), "stripped_enderwood_wood");
        Ingredient enderIngredient = Ingredient.of(enderPlanks);
        doorBuilder(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_DOOR.get(), enderIngredient).unlockedBy(getHasName(enderPlanks), has(enderPlanks))
                .save(output, key("enderwood_door"));
        trapdoorBuilder(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_TRAPDOOR.get(), enderIngredient).unlockedBy(getHasName(enderPlanks), has(enderPlanks))
                .save(output, key("enderwood_trapdoor"));
        fenceBuilder(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_FENCE.get(), enderIngredient).unlockedBy(getHasName(enderPlanks), has(enderPlanks))
                .save(output, key("enderwood_fence"));
        fenceGateBuilder(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_FENCE_GATE.get(), enderIngredient).unlockedBy(getHasName(enderPlanks), has(enderPlanks))
                .save(output, key("enderwood_fence_gate"));
        shapeless(RecipeCategory.MISC, Items.DYE.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE))
                .requires(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_BELL.get())
                .unlockedBy(getHasName(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_BELL.get()), has(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_BELL.get()))
                .save(output, key("light_blue_dye_from_ender_bell"));

        // die Meereshölzer (0.92): Bretter, Holz, Tür, Falltür, Zaun und Zauntor wie bei jedem Holz
        for (io.github.sirschrolli.kingdomsatwar.registry.SeaWoods.SeaWood sea : io.github.sirschrolli.kingdomsatwar.registry.SeaWoods.ALL) {
            ItemLike seaPlanks = sea.planks.base().get();
            shapeless(RecipeCategory.BUILDING_BLOCKS, seaPlanks, 4)
                    .requires(sea.logsItemTag)
                    .unlockedBy("has_" + sea.name + "_log", has(sea.logsItemTag))
                    .save(output, key(sea.name + "_planks"));
            wood(sea.wood.get(), sea.log.get(), sea.name + "_wood");
            wood(sea.strippedWood.get(), sea.strippedLog.get(), "stripped_" + sea.name + "_wood");
            Ingredient seaIngredient = Ingredient.of(seaPlanks);
            doorBuilder(sea.door.get(), seaIngredient).unlockedBy(getHasName(seaPlanks), has(seaPlanks)).save(output, key(sea.name + "_door"));
            trapdoorBuilder(sea.trapdoor.get(), seaIngredient).unlockedBy(getHasName(seaPlanks), has(seaPlanks))
                    .save(output, key(sea.name + "_trapdoor"));
            fenceBuilder(sea.fence.get(), seaIngredient).unlockedBy(getHasName(seaPlanks), has(seaPlanks)).save(output, key(sea.name + "_fence"));
            fenceGateBuilder(sea.fenceGate.get(), seaIngredient).unlockedBy(getHasName(seaPlanks), has(seaPlanks))
                    .save(output, key(sea.name + "_fence_gate"));
        }
    }

    /** Erze, Barren, Werkzeuge, Rüstungen und die Abyssit-Aufwertung der Schattenwelt. */
    private void shadowTreasureRecipes() {
        Item moonsilver = ShadowItems.MOONSILVER_INGOT.get();
        Item nightsteel = ShadowItems.NIGHTSTEEL_INGOT.get();
        Item soul = ShadowItems.SOUL_CRYSTAL.get();
        Item abyssite = ShadowItems.ABYSSITE_INGOT.get();
        smeltOre(moonsilver, 0.7f, ShadowItems.RAW_MOONSILVER.get(), ShadowBlocks.MOONSILVER_ORE.get(), ShadowBlocks.DEEP_MOONSILVER_ORE.get());
        smeltOre(nightsteel, 1.0f, ShadowItems.RAW_NIGHTSTEEL.get(), ShadowBlocks.NIGHTSTEEL_ORE.get(), ShadowBlocks.DEEP_NIGHTSTEEL_ORE.get());
        smeltOre(soul, 1.0f, ShadowBlocks.SOUL_CRYSTAL_ORE.get());
        smeltOre(ShadowItems.ABYSSITE_SHARD.get(), 2.0f, ShadowBlocks.ABYSSITE_ORE.get());
        storage(ShadowItems.MOONSILVER_NUGGET.get(), moonsilver);
        storage(moonsilver, ShadowBlocks.MOONSILVER_BLOCK.get());
        storage(nightsteel, ShadowBlocks.NIGHTSTEEL_BLOCK.get());
        storage(soul, ShadowBlocks.SOUL_CRYSTAL_BLOCK.get());
        storage(abyssite, ShadowBlocks.ABYSSITE_BLOCK.get());
        // Abyssit: vier Splitter, vier Nachtstahlbarren (wie Netherit)
        shapeless(RecipeCategory.MISC, abyssite)
                .requires(ShadowItems.ABYSSITE_SHARD.get(), 4)
                .requires(nightsteel, 4)
                .unlockedBy(getHasName(ShadowItems.ABYSSITE_SHARD.get()), has(ShadowItems.ABYSSITE_SHARD.get()))
                .save(output, key("abyssite_ingot"));
        // Nachtkristall aus Splittern
        shaped(RecipeCategory.BUILDING_BLOCKS, ShadowBlocks.NIGHT_CRYSTAL.get())
                .pattern("SS")
                .pattern("SS")
                .define('S', ShadowItems.NIGHT_CRYSTAL_SHARD.get())
                .unlockedBy(getHasName(ShadowItems.NIGHT_CRYSTAL_SHARD.get()), has(ShadowItems.NIGHT_CRYSTAL_SHARD.get()))
                .save(output, key("night_crystal"));
        // Mondlaterne: Mondsilber-Klümpchen um einen Nachtkristallsplitter
        shaped(RecipeCategory.DECORATIONS, ShadowBlocks.MOON_LANTERN.get())
                .pattern("NNN")
                .pattern("NSN")
                .pattern("NNN")
                .define('N', ShadowItems.MOONSILVER_NUGGET.get())
                .define('S', ShadowItems.NIGHT_CRYSTAL_SHARD.get())
                .unlockedBy(getHasName(ShadowItems.MOONSILVER_NUGGET.get()), has(ShadowItems.MOONSILVER_NUGGET.get()))
                .save(output, key("moon_lantern"));
        // Mondsilberklinge: Mondsilber-Klinge mit einer Parierstange aus Seelenkristallen
        shaped(RecipeCategory.COMBAT, ShadowItems.MOONSILVER_BLADE.get())
                .pattern(" M ")
                .pattern(" M ")
                .pattern("CSC")
                .define('M', moonsilver)
                .define('C', soul)
                .define('S', Items.STICK)
                .unlockedBy(getHasName(moonsilver), has(moonsilver))
                .save(output, key("moonsilver_blade"));
        // Nachtstahl
        tools(nightsteel, ShadowItems.NIGHTSTEEL_SWORD.get(), ShadowItems.NIGHTSTEEL_PICKAXE.get(), ShadowItems.NIGHTSTEEL_AXE.get(),
                ShadowItems.NIGHTSTEEL_SHOVEL.get(), ShadowItems.NIGHTSTEEL_HOE.get());
        armorSet(nightsteel, ShadowItems.NIGHTSTEEL_HELMET.get(), ShadowItems.NIGHTSTEEL_CHESTPLATE.get(),
                ShadowItems.NIGHTSTEEL_LEGGINGS.get(), ShadowItems.NIGHTSTEEL_BOOTS.get());
        // Abyssit: Nachtstahl im Schmiedetisch aufwerten
        Item template = ShadowItems.ABYSSITE_UPGRADE_SMITHING_TEMPLATE.get();
        List<List<Item>> upgrades = List.of(
                List.of(ShadowItems.NIGHTSTEEL_SWORD.get(), ShadowItems.ABYSSITE_SWORD.get()),
                List.of(ShadowItems.NIGHTSTEEL_PICKAXE.get(), ShadowItems.ABYSSITE_PICKAXE.get()),
                List.of(ShadowItems.NIGHTSTEEL_AXE.get(), ShadowItems.ABYSSITE_AXE.get()),
                List.of(ShadowItems.NIGHTSTEEL_SHOVEL.get(), ShadowItems.ABYSSITE_SHOVEL.get()),
                List.of(ShadowItems.NIGHTSTEEL_HOE.get(), ShadowItems.ABYSSITE_HOE.get()),
                List.of(ShadowItems.NIGHTSTEEL_HELMET.get(), ShadowItems.ABYSSITE_HELMET.get()),
                List.of(ShadowItems.NIGHTSTEEL_CHESTPLATE.get(), ShadowItems.ABYSSITE_CHESTPLATE.get()),
                List.of(ShadowItems.NIGHTSTEEL_LEGGINGS.get(), ShadowItems.ABYSSITE_LEGGINGS.get()),
                List.of(ShadowItems.NIGHTSTEEL_BOOTS.get(), ShadowItems.ABYSSITE_BOOTS.get()));
        for (List<Item> pair : upgrades) {
            Item result = pair.get(1);
            RecipeCategory category = result == ShadowItems.ABYSSITE_SWORD.get() || isArmor(result) ? RecipeCategory.COMBAT : RecipeCategory.TOOLS;
            SmithingTransformRecipeBuilder.smithing(Ingredient.of(template), Ingredient.of(pair.get(0)), Ingredient.of(abyssite), category, result)
                    .unlocks(getHasName(abyssite), has(abyssite))
                    .save(output, key(getItemName(result) + "_smithing"));
        }
        // Vorlage vervielfältigen: Vorlage, Tiefschattenstein und sieben Seelenkristalle ergeben zwei Vorlagen
        shaped(RecipeCategory.MISC, template, 2)
                .pattern("#S#")
                .pattern("#C#")
                .pattern("###")
                .define('#', soul)
                .define('C', ShadowBlocks.DEEP_SHADOW_STONE.get())
                .define('S', template)
                .unlockedBy(getHasName(template), has(template))
                .save(output, key("abyssite_upgrade_smithing_template"));
    }

    private static boolean isArmor(Item item) {
        return item == ShadowItems.ABYSSITE_HELMET.get() || item == ShadowItems.ABYSSITE_CHESTPLATE.get()
                || item == ShadowItems.ABYSSITE_LEGGINGS.get() || item == ShadowItems.ABYSSITE_BOOTS.get();
    }

    /** Holzblock (vier Seiten Rinde): vier Stämme im Quadrat ergeben drei Holzblöcke. */
    private void wood(ItemLike wood, ItemLike log, String name) {
        shaped(RecipeCategory.BUILDING_BLOCKS, wood, 3)
                .pattern("##")
                .pattern("##")
                .define('#', log)
                .unlockedBy(getHasName(log), has(log))
                .save(output, key(name));
    }

    private void planksFromLogs(ItemLike planks, ItemLike log, String name) {
        shapeless(RecipeCategory.BUILDING_BLOCKS, planks, 4)
                .requires(log)
                .unlockedBy(getHasName(log), has(log))
                .save(output, key(name));
    }

    /** Neun kleine Münzen ergeben eine große, eine große wieder neun kleine. */
    private void coins(Item small, Item large, String largeName, String smallName) {
        shaped(RecipeCategory.MISC, large)
                .pattern("###")
                .pattern("###")
                .pattern("###")
                .define('#', small)
                .unlockedBy(getHasName(small), has(small))
                .save(output, key(largeName + "_from_" + smallName));
        shapeless(RecipeCategory.MISC, small, 9)
                .requires(large)
                .unlockedBy(getHasName(large), has(large))
                .save(output, key(smallName + "_from_" + largeName));
    }

    /**
     * Die Küche der Welten (seit 1.16): Mehl aus Weizen oder Gerste, der Käselaib aus Milch, daraus Käse und Spätzle,
     * Brezeln, Bratwurst, Rum, die Gerichte der Glutschote, Zwieback (ein Brötchen, ein zweites Mal gebacken), Chorusmarmelade,
     * Dämmerbrei und Seelenbeerkuchen, Sternenkandis, Sturzkuchen, Pilgerration, Fischsuppe und Fischbrötchen, Lebkuchen,
     * Feentee und Glimmerküchlein. Eimer und Flaschen bleiben übrig (wie beim Kuchen).
     */
    private void cuisine() {
        Item flour = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.FLOUR.get();
        Item cheese = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.CHEESE.get();
        Item wheel = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.CHEESE_WHEEL.get().asItem();
        Item pepper = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.EMBER_PEPPER.get();
        shapeless(RecipeCategory.FOOD, flour).requires(Items.WHEAT)
                .unlockedBy("has_wheat", has(Items.WHEAT)).save(output, key("flour"));
        shapeless(RecipeCategory.FOOD, flour).requires(ModItems.BARLEY.get(), 2)
                .unlockedBy("has_barley", has(ModItems.BARLEY.get())).save(output, key("flour_from_barley"));
        shapeless(RecipeCategory.FOOD, wheel).requires(Items.MILK_BUCKET, 3)
                .unlockedBy("has_milk_bucket", has(Items.MILK_BUCKET)).save(output, key("cheese_wheel"));
        shapeless(RecipeCategory.FOOD, wheel).requires(cheese, 4)
                .unlockedBy(getHasName(cheese), has(cheese)).save(output, key("cheese_wheel_from_cheese"));
        shapeless(RecipeCategory.FOOD, cheese, 4).requires(wheel)
                .unlockedBy(getHasName(wheel), has(wheel)).save(output, key("cheese"));
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.CHEESE_SPAETZLE.get())
                .requires(flour).requires(ItemTags.EGGS).requires(cheese).requires(ModItems.ONION.get()).requires(Items.BOWL)
                .unlockedBy(getHasName(cheese), has(cheese)).save(output, key("cheese_spaetzle"));
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.PRETZEL.get(), 3)
                .requires(flour, 2).requires(Items.WATER_BUCKET)
                .unlockedBy(getHasName(flour), has(flour)).save(output, key("pretzel"));
        Item rawSausage = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.RAW_SAUSAGE.get();
        Item sausage = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SAUSAGE.get();
        shapeless(RecipeCategory.FOOD, rawSausage, 2).requires(Items.PORKCHOP).requires(ModItems.GARLIC.get())
                .unlockedBy("has_porkchop", has(Items.PORKCHOP)).save(output, key("raw_sausage"));
        save(SimpleCookingRecipeBuilder.smelting(Ingredient.of(rawSausage), RecipeCategory.FOOD, CookingBookCategory.FOOD, sausage, 0.35f, 200)
                .unlockedBy(getHasName(rawSausage), has(rawSausage)), "sausage");
        save(SimpleCookingRecipeBuilder.smoking(Ingredient.of(rawSausage), RecipeCategory.FOOD, sausage, 0.35f, 100)
                .unlockedBy(getHasName(rawSausage), has(rawSausage)), "sausage_from_smoking");
        save(SimpleCookingRecipeBuilder.campfireCooking(Ingredient.of(rawSausage), RecipeCategory.FOOD, sausage, 0.35f, 600)
                .unlockedBy(getHasName(rawSausage), has(rawSausage)), "sausage_from_campfire_cooking");
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.EMBER_CHILI.get())
                .requires(pepper, 2).requires(Items.COOKED_PORKCHOP).requires(ModItems.TOMATO.get()).requires(Items.BOWL)
                .unlockedBy(getHasName(pepper), has(pepper)).save(output, key("ember_chili"));
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.FUNGUS_SKEWER.get(), 2)
                .requires(Items.CRIMSON_FUNGUS).requires(Items.WARPED_FUNGUS).requires(Items.STICK, 2).requires(Items.BLAZE_POWDER)
                .unlockedBy("has_crimson_fungus", has(Items.CRIMSON_FUNGUS)).save(output, key("fungus_skewer"));
        Item roll = ModItems.BREAD_ROLL.get();
        Item hardtack = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.HARDTACK.get();
        save(SimpleCookingRecipeBuilder.smelting(Ingredient.of(roll), RecipeCategory.FOOD, CookingBookCategory.FOOD, hardtack, 0.1f, 200)
                .unlockedBy(getHasName(roll), has(roll)), "hardtack");
        save(SimpleCookingRecipeBuilder.smoking(Ingredient.of(roll), RecipeCategory.FOOD, hardtack, 0.1f, 100)
                .unlockedBy(getHasName(roll), has(roll)), "hardtack_from_smoking");
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.CHORUS_JAM.get())
                .requires(Items.CHORUS_FRUIT, 2).requires(Items.SUGAR).requires(Items.GLASS_BOTTLE)
                .unlockedBy("has_chorus_fruit", has(Items.CHORUS_FRUIT)).save(output, key("chorus_jam"));
        Item duskgrain = ShadowItems.DUSKGRAIN.get();
        Item berries = ShadowItems.SOUL_BERRIES.get();
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.DUSK_PORRIDGE.get())
                .requires(duskgrain, 2).requires(berries).requires(Items.MILK_BUCKET).requires(Items.BOWL)
                .unlockedBy(getHasName(duskgrain), has(duskgrain)).save(output, key("dusk_porridge"));
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SOUL_BERRY_PIE.get())
                .requires(berries, 2).requires(duskgrain).requires(Items.SUGAR).requires(ItemTags.EGGS)
                .unlockedBy(getHasName(berries), has(berries)).save(output, key("soul_berry_pie"));
        Item stardust = io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.STARDUST.get().asItem();
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.STAR_CANDY.get(), 4)
                .requires(Items.SUGAR, 2).requires(stardust).requires(Items.GLOWSTONE_DUST)
                .unlockedBy(getHasName(stardust), has(stardust)).save(output, key("star_candy"));
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.UPSIDE_DOWN_CAKE.get())
                .requires(flour).requires(Items.APPLE, 2).requires(Items.SUGAR).requires(ItemTags.EGGS)
                .unlockedBy(getHasName(flour), has(flour)).save(output, key("upside_down_cake"));
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.PILGRIM_RATION.get(), 2)
                .requires(Items.COOKED_BEEF).requires(Items.DRIED_KELP).requires(Items.SWEET_BERRIES).requires(Items.BREAD)
                .unlockedBy("has_dried_kelp", has(Items.DRIED_KELP)).save(output, key("pilgrim_ration"));
        Item soup = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.FISH_SOUP.get();
        Item fishRoll = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.FISH_ROLL.get();
        for (Item[] fish : new Item[][] {{Items.COD, Items.COOKED_COD}, {Items.SALMON, Items.COOKED_SALMON}}) {
            String name = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(fish[0]).getPath();
            shapeless(RecipeCategory.FOOD, soup).requires(fish[0]).requires(Items.POTATO).requires(ModItems.ONION.get()).requires(Items.BOWL)
                    .unlockedBy(getHasName(fish[0]), has(fish[0])).save(output, key("fish_soup_from_" + name));
            shapeless(RecipeCategory.FOOD, fishRoll).requires(roll).requires(fish[1])
                    .unlockedBy(getHasName(fish[1]), has(fish[1])).save(output, key("fish_roll_from_" + name));
        }
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.GINGERBREAD.get(), 4)
                .requires(flour, 2).requires(Items.HONEY_BOTTLE).requires(Items.SUGAR).requires(Items.COCOA_BEANS)
                .unlockedBy("has_honey_bottle", has(Items.HONEY_BOTTLE)).save(output, key("gingerbread"));
        Item moonbell = io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.MOONBELL.get().asItem();
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.FAE_TEA.get(), 3)
                .requires(moonbell, 2).requires(Items.SUGAR).requires(Items.WATER_BUCKET).requires(Items.GLASS_BOTTLE, 3)
                .unlockedBy(getHasName(moonbell), has(moonbell)).save(output, key("fae_tea"));
        Item dust = io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_DUST.get();
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.GLIMMER_CUPCAKE.get(), 3)
                .requires(flour).requires(ItemTags.EGGS).requires(Items.SUGAR).requires(dust)
                .unlockedBy(getHasName(dust), has(dust)).save(output, key("glimmer_cupcake"));
        this.harvest(flour);
    }

    /** Die Feldfrüchte der Welten (2.0): was man aus Reis, Meertrauben, Schwebebeeren, Schattenknollen, Sternfrüchten, Chaosbohnen und Feenbeeren kocht. */
    private void harvest(Item flour) {
        Item rice = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.RICE.get();
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.RICE_PUDDING.get())
                .requires(rice, 2).requires(Items.MILK_BUCKET).requires(Items.SUGAR).requires(Items.BOWL)
                .unlockedBy(getHasName(rice), has(rice)).save(output, key("rice_pudding"));
        for (Item fish : List.of(Items.COD, Items.SALMON)) {
            String name = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(fish).getPath();
            shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SUSHI.get(), 3)
                    .requires(rice, 2).requires(fish).requires(Items.DRIED_KELP)
                    .unlockedBy(getHasName(rice), has(rice)).save(output, key("sushi_from_" + name));
        }
        Item grapes = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SEA_GRAPES.get();
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SEA_GRAPE_SALAD.get())
                .requires(grapes, 3).requires(Items.KELP).requires(Items.COOKED_COD).requires(Items.BOWL)
                .unlockedBy(getHasName(grapes), has(grapes)).save(output, key("sea_grape_salad"));
        Item floatBerries = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.FLOAT_BERRIES.get();
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.FLOAT_BERRY_TART.get(), 2)
                .requires(floatBerries, 3).requires(flour).requires(Items.SUGAR).requires(ItemTags.EGGS)
                .unlockedBy(getHasName(floatBerries), has(floatBerries)).save(output, key("float_berry_tart"));
        Item tuber = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SHADOW_TUBER.get();
        Item roasted = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.ROASTED_SHADOW_TUBER.get();
        save(SimpleCookingRecipeBuilder.smelting(Ingredient.of(tuber), RecipeCategory.FOOD, CookingBookCategory.FOOD, roasted, 0.35f, 200)
                .unlockedBy(getHasName(tuber), has(tuber)), "roasted_shadow_tuber");
        save(SimpleCookingRecipeBuilder.smoking(Ingredient.of(tuber), RecipeCategory.FOOD, roasted, 0.35f, 100)
                .unlockedBy(getHasName(tuber), has(tuber)), "roasted_shadow_tuber_from_smoking");
        save(SimpleCookingRecipeBuilder.campfireCooking(Ingredient.of(tuber), RecipeCategory.FOOD, roasted, 0.35f, 600)
                .unlockedBy(getHasName(tuber), has(tuber)), "roasted_shadow_tuber_from_campfire_cooking");
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SHADOW_TUBER_STEW.get())
                .requires(roasted, 2).requires(Items.COOKED_MUTTON).requires(ShadowItems.DUSKGRAIN.get()).requires(Items.BOWL)
                .unlockedBy(getHasName(roasted), has(roasted)).save(output, key("shadow_tuber_stew"));
        Item starfruit = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.STARFRUIT.get();
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.STARFRUIT_JUICE.get(), 2)
                .requires(starfruit, 3).requires(Items.SUGAR).requires(Items.GLASS_BOTTLE, 2)
                .unlockedBy(getHasName(starfruit), has(starfruit)).save(output, key("starfruit_juice"));
        Item beans = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.CHAOS_BEANS.get();
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.CHAOS_BEAN_STEW.get())
                .requires(beans, 3).requires(ModItems.TOMATO.get()).requires(ModItems.ONION.get()).requires(Items.BOWL)
                .unlockedBy(getHasName(beans), has(beans)).save(output, key("chaos_bean_stew"));
        Item faeBerries = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.FAE_BERRIES.get();
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.FAE_PANCAKES.get(), 2)
                .requires(faeBerries, 2).requires(flour).requires(ItemTags.EGGS).requires(Items.MILK_BUCKET)
                .unlockedBy(getHasName(faeBerries), has(faeBerries)).save(output, key("fae_pancakes"));
    }

    private void cookVenison() {
        Item raw = ModItems.VENISON.get();
        Item cooked = ModItems.COOKED_VENISON.get();
        save(SimpleCookingRecipeBuilder.smelting(Ingredient.of(raw), RecipeCategory.FOOD, CookingBookCategory.FOOD, cooked, 0.35f, 200)
                .unlockedBy(getHasName(raw), has(raw)), "cooked_venison");
        save(SimpleCookingRecipeBuilder.smoking(Ingredient.of(raw), RecipeCategory.FOOD, cooked, 0.35f, 100)
                .unlockedBy(getHasName(raw), has(raw)), "cooked_venison_from_smoking");
        save(SimpleCookingRecipeBuilder.campfireCooking(Ingredient.of(raw), RecipeCategory.FOOD, cooked, 0.35f, 600)
                .unlockedBy(getHasName(raw), has(raw)), "cooked_venison_from_campfire_cooking");
    }

    /**
     * Totems und Äpfel der Macht (seit 0.80) – alle sehr teuer: Jedes Totem braucht ein Totem der Unsterblichkeit und Beute
     * eines Drachen oder einer fremden Welt, das Totem des Schöpfers die sechs Totems der Drachen und einen Schöpferfunken;
     * der Drachenapfel einen verzauberten goldenen Apfel und die Schuppen aller sechs Drachen, der Apfel der Unsterblichkeit
     * die drei anderen Äpfel.
     */
    private void relics() {
        java.util.function.Function<io.github.sirschrolli.kingdomsatwar.relic.TotemKind, Item> totem =
                io.github.sirschrolli.kingdomsatwar.registry.RelicItems::totem;
        java.util.function.Function<io.github.sirschrolli.kingdomsatwar.dragon.DragonType, Item> scale = type -> ModItems.DRAGON_SCALES.get(type).get();
        record Ring(io.github.sirschrolli.kingdomsatwar.relic.TotemKind kind, ItemLike edge, ItemLike corner) {}
        for (Ring ring : List.of(
                new Ring(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.EMBER, scale.apply(io.github.sirschrolli.kingdomsatwar.dragon.DragonType.FIRE), Items.BLAZE_ROD),
                new Ring(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.FROST, scale.apply(io.github.sirschrolli.kingdomsatwar.dragon.DragonType.ICE), ModBlocks.FROST_CRYSTAL.get()),
                new Ring(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.STORM, scale.apply(io.github.sirschrolli.kingdomsatwar.dragon.DragonType.LIGHTNING), ModBlocks.STORM_CRYSTAL.get()),
                new Ring(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.STONE, scale.apply(io.github.sirschrolli.kingdomsatwar.dragon.DragonType.EARTH), ModItems.GEMSTONE.get()),
                new Ring(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.GROVE, scale.apply(io.github.sirschrolli.kingdomsatwar.dragon.DragonType.NATURE), ModBlocks.AMBER_CRYSTAL.get()),
                new Ring(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.TIDE, scale.apply(io.github.sirschrolli.kingdomsatwar.dragon.DragonType.WATER), Items.NAUTILUS_SHELL),
                new Ring(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.SHADOW, ShadowItems.SHADOW_ESSENCE.get(), ShadowItems.NIGHT_CRYSTAL_SHARD.get()),
                new Ring(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.VOID, io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get(), Items.ENDER_PEARL))) {
            Item result = totem.apply(ring.kind());
            shaped(RecipeCategory.COMBAT, result)
                    .pattern("CEC").pattern("ETE").pattern("CEC")
                    .define('T', Items.TOTEM_OF_UNDYING).define('E', ring.edge()).define('C', ring.corner())
                    .unlockedBy(getHasName(ring.edge()), has(ring.edge())).save(output, key(ring.kind().itemName()));
        }
        Item heart = ModItems.HEART_CRYSTAL.get();
        Item spark = io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks.CREATOR_SPARK.get();
        // das Totem des Schöpfers: die sechs Totems der Drachen, vereint durch einen Schöpferfunken
        shaped(RecipeCategory.COMBAT, totem.apply(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.CREATOR))
                .pattern("EFS").pattern("HCH").pattern("RGT")
                .define('E', totem.apply(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.EMBER))
                .define('F', totem.apply(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.FROST))
                .define('S', totem.apply(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.STORM))
                .define('R', totem.apply(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.STONE))
                .define('G', totem.apply(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.GROVE))
                .define('T', totem.apply(io.github.sirschrolli.kingdomsatwar.relic.TotemKind.TIDE))
                .define('H', heart).define('C', spark)
                .unlockedBy(getHasName(spark), has(spark)).save(output, key("totem_creator"));

        java.util.function.Function<io.github.sirschrolli.kingdomsatwar.relic.PowerApple, Item> apple =
                io.github.sirschrolli.kingdomsatwar.registry.RelicItems::apple;
        // Drachenapfel: ein verzauberter goldener Apfel zwischen den Schuppen aller sechs Drachen
        shaped(RecipeCategory.FOOD, apple.apply(io.github.sirschrolli.kingdomsatwar.relic.PowerApple.DRAGON))
                .pattern("FGI").pattern("LAN").pattern("EGW")
                .define('A', Items.ENCHANTED_GOLDEN_APPLE).define('G', Items.GOLD_BLOCK)
                .define('F', scale.apply(io.github.sirschrolli.kingdomsatwar.dragon.DragonType.FIRE))
                .define('I', scale.apply(io.github.sirschrolli.kingdomsatwar.dragon.DragonType.ICE))
                .define('L', scale.apply(io.github.sirschrolli.kingdomsatwar.dragon.DragonType.LIGHTNING))
                .define('N', scale.apply(io.github.sirschrolli.kingdomsatwar.dragon.DragonType.NATURE))
                .define('E', scale.apply(io.github.sirschrolli.kingdomsatwar.dragon.DragonType.EARTH))
                .define('W', scale.apply(io.github.sirschrolli.kingdomsatwar.dragon.DragonType.WATER))
                .unlockedBy(getHasName(Items.ENCHANTED_GOLDEN_APPLE), has(Items.ENCHANTED_GOLDEN_APPLE)).save(output, key("dragon_apple"));
        // Sternenapfel: Sternsplitter der Sternenreiterin und Splitter der Leere
        Item star = io.github.sirschrolli.kingdomsatwar.registry.StarBlocks.STAR_SHARD.get();
        shaped(RecipeCategory.FOOD, apple.apply(io.github.sirschrolli.kingdomsatwar.relic.PowerApple.STAR))
                .pattern("VSV").pattern("SAS").pattern("VSV")
                .define('A', Items.ENCHANTED_GOLDEN_APPLE).define('S', star)
                .define('V', io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get())
                .unlockedBy(getHasName(star), has(star)).save(output, key("star_apple"));
        // Schattenapfel: Schattenessenz und Seelenkristalle
        Item essence = ShadowItems.SHADOW_ESSENCE.get();
        shaped(RecipeCategory.FOOD, apple.apply(io.github.sirschrolli.kingdomsatwar.relic.PowerApple.SHADOW))
                .pattern("KSK").pattern("SAS").pattern("KSK")
                .define('A', Items.ENCHANTED_GOLDEN_APPLE).define('S', essence).define('K', ShadowItems.SOUL_CRYSTAL.get())
                .unlockedBy(getHasName(essence), has(essence)).save(output, key("shadow_apple"));
        // Apfel der Unsterblichkeit: die drei Äpfel, ein Schöpferfunke, ein Netherstern, Herz- und Manakristalle
        shaped(RecipeCategory.FOOD, apple.apply(io.github.sirschrolli.kingdomsatwar.relic.PowerApple.IMMORTAL))
                .pattern("HDM").pattern("SCX").pattern("MNH")
                .define('D', apple.apply(io.github.sirschrolli.kingdomsatwar.relic.PowerApple.DRAGON))
                .define('S', apple.apply(io.github.sirschrolli.kingdomsatwar.relic.PowerApple.STAR))
                .define('X', apple.apply(io.github.sirschrolli.kingdomsatwar.relic.PowerApple.SHADOW))
                .define('C', spark).define('N', Items.NETHER_STAR).define('H', heart).define('M', ModItems.MANA_CRYSTAL.get())
                .unlockedBy(getHasName(spark), has(spark)).save(output, key("immortal_apple"));
    }

    /** Das Angeln (seit 0.79): aus jedem eigenen Fisch wird gebraten ein Filet; Köder zum Selbermachen. */
    private void fishing() {
        Item fillet = io.github.sirschrolli.kingdomsatwar.registry.FishingItems.COOKED_FILLET.get();
        net.minecraft.tags.TagKey<Item> fish = io.github.sirschrolli.kingdomsatwar.registry.ModTags.Items.FISH;
        save(SimpleCookingRecipeBuilder.smelting(tag(fish), RecipeCategory.FOOD, CookingBookCategory.FOOD, fillet, 0.35f, 200)
                .unlockedBy("has_fish", has(fish)), "fish_fillet_cooked");
        save(SimpleCookingRecipeBuilder.smoking(tag(fish), RecipeCategory.FOOD, fillet, 0.35f, 100)
                .unlockedBy("has_fish", has(fish)), "fish_fillet_cooked_from_smoking");
        save(SimpleCookingRecipeBuilder.campfireCooking(tag(fish), RecipeCategory.FOOD, fillet, 0.35f, 600)
                .unlockedBy("has_fish", has(fish)), "fish_fillet_cooked_from_campfire_cooking");
        // Fischbeutel: Leder, eine Truhe als Futter, oben die Zugschnur
        Item bag = io.github.sirschrolli.kingdomsatwar.registry.FishingItems.FISH_BAG.get();
        shaped(RecipeCategory.TOOLS, bag)
                .pattern("S S").pattern("LCL").pattern("LLL")
                .define('S', Items.STRING).define('L', Items.LEATHER).define('C', Items.CHEST)
                .unlockedBy(getHasName(Items.FISHING_ROD), has(Items.FISHING_ROD))
                .save(output, key("fish_bag"));
        // die Angeln (0.87): wie die Angel von Minecraft gebaut – oben der Werkstoff, unten der Griff, rechts die Schnur
        rod(io.github.sirschrolli.kingdomsatwar.fishing.RodType.IRON, Items.IRON_INGOT, Items.STICK);
        rod(io.github.sirschrolli.kingdomsatwar.fishing.RodType.GOLD, Items.GOLD_INGOT, Items.STICK);
        rod(io.github.sirschrolli.kingdomsatwar.fishing.RodType.SHADOW, io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.NIGHTSTEEL_INGOT.get(),
                io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.MOONSILVER_INGOT.get());
        rod(io.github.sirschrolli.kingdomsatwar.fishing.RodType.GLUT, Items.BLAZE_ROD, io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.EMBER_SCALE.get());
        rod(io.github.sirschrolli.kingdomsatwar.fishing.RodType.STAR, io.github.sirschrolli.kingdomsatwar.registry.StarBlocks.STAR_SHARD.get(), Items.STICK);
        // die Drachenangel: Draconium, der Griff eine Drachenschuppe
        shaped(RecipeCategory.TOOLS, io.github.sirschrolli.kingdomsatwar.registry.FishingItems.rod(io.github.sirschrolli.kingdomsatwar.fishing.RodType.DRAGON))
                .pattern("  M").pattern(" ML").pattern("G L")
                .define('M', ModItems.DRACONIUM.get()).define('G', ModTags.Items.DRAGON_SCALES).define('L', Items.STRING)
                .unlockedBy("has_draconium", has(ModItems.DRACONIUM.get()))
                .save(output, key(io.github.sirschrolli.kingdomsatwar.fishing.RodType.DRAGON.id()));
        // Köderwurm: was im Kompost kriecht – verrottetes Fleisch, Erde, Saat
        Item worm = io.github.sirschrolli.kingdomsatwar.registry.FishingItems.BAIT_WORM.get();
        shapeless(RecipeCategory.TOOLS, worm, 6)
                .requires(Items.ROTTEN_FLESH).requires(Items.DIRT).requires(Items.WHEAT_SEEDS)
                .unlockedBy(getHasName(Items.FISHING_ROD), has(Items.FISHING_ROD))
                .save(output, key("bait_worm"));
        // Glühköder: Würmer, in Leuchttinte und Glühbeeren getaucht
        shapeless(RecipeCategory.TOOLS, io.github.sirschrolli.kingdomsatwar.registry.FishingItems.BAIT_GLOW.get(), 4)
                .requires(worm, 4).requires(Items.GLOW_INK_SAC).requires(Items.GLOW_BERRIES)
                .unlockedBy(getHasName(worm), has(worm))
                .save(output, key("bait_glow"));
        shapeless(RecipeCategory.TOOLS, io.github.sirschrolli.kingdomsatwar.registry.FishingItems.BAIT_GLOW.get(), 4)
                .requires(worm, 4).requires(Items.GLOWSTONE_DUST).requires(Items.SPIDER_EYE)
                .unlockedBy(getHasName(worm), has(worm))
                .save(output, key("bait_glow_from_glowstone"));
    }

    /** Eine Angel der Mod: zweimal der Werkstoff schräg nach oben, unten links der Griff, rechts zwei Fäden Schnur. */
    private void rod(io.github.sirschrolli.kingdomsatwar.fishing.RodType type, Item material, Item grip) {
        shaped(RecipeCategory.TOOLS, io.github.sirschrolli.kingdomsatwar.registry.FishingItems.rod(type))
                .pattern("  M").pattern(" ML").pattern("G L")
                .define('M', material).define('G', grip).define('L', Items.STRING)
                .unlockedBy(getHasName(material), has(material))
                .save(output, key(type.id()));
    }

    /** Das Meer: Tiefseelaterne aus dem Leuchtköder, Pfeile mit Haizahnspitzen, gegartes Krabbenfleisch. */
    private void sea() {
        // das Urmeer (0.89): Gezeitenstein aus Stein und Prismarinscherben, daraus Ziegel und gemeißelter Gezeitenstein
        ItemLike tideStone = io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.TIDE_STONE.base().get();
        ItemLike tideBricks = io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.TIDE_STONE_BRICKS.base().get();
        ItemLike chiseledTide = io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.CHISELED_TIDE_STONE.get();
        shaped(RecipeCategory.BUILDING_BLOCKS, tideStone, 4)
                .pattern(" S ")
                .pattern("SPS")
                .pattern(" S ")
                .define('S', Blocks.STONE)
                .define('P', Items.PRISMARINE_SHARD)
                .unlockedBy(getHasName(Items.PRISMARINE_SHARD), has(Items.PRISMARINE_SHARD))
                .save(output, key("tide_stone"));
        shaped(RecipeCategory.BUILDING_BLOCKS, tideBricks, 4)
                .pattern("##")
                .pattern("##")
                .define('#', tideStone)
                .unlockedBy(getHasName(tideStone), has(tideStone))
                .save(output, key("tide_stone_bricks"));
        stonecut(tideBricks, 1, tideStone);
        shaped(RecipeCategory.BUILDING_BLOCKS, chiseledTide)
                .pattern("#")
                .pattern("#")
                .define('#', io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.TIDE_STONE_BRICKS.slab().get())
                .unlockedBy(getHasName(tideBricks), has(tideBricks))
                .save(output, key("chiseled_tide_stone"));
        stonecut(chiseledTide, 1, tideStone, tideBricks);
        // der Druckstein (2.0): Ziegel und gemeißelter Druckstein, und aus vier Drusen ein ganzer Kristallblock
        ItemLike pressure = io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks.PRESSURE_STONE.base().get();
        ItemLike pressureBricks = io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks.PRESSURE_STONE_BRICKS.base().get();
        ItemLike pressureEye = io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks.CHISELED_PRESSURE_STONE.get();
        shaped(RecipeCategory.BUILDING_BLOCKS, pressureBricks, 4)
                .pattern("##")
                .pattern("##")
                .define('#', pressure)
                .unlockedBy(getHasName(pressure), has(pressure))
                .save(output, key("pressure_stone_bricks"));
        stonecut(pressureBricks, 1, pressure);
        shaped(RecipeCategory.BUILDING_BLOCKS, pressureEye)
                .pattern("#")
                .pattern("#")
                .define('#', io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks.PRESSURE_STONE_BRICKS.slab().get())
                .unlockedBy(getHasName(pressureBricks), has(pressureBricks))
                .save(output, key("chiseled_pressure_stone"));
        stonecut(pressureEye, 1, pressure, pressureBricks);
        ItemLike druse = io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks.DEEP_CRYSTAL_CLUSTER.get();
        shaped(RecipeCategory.BUILDING_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks.DEEP_CRYSTAL.get())
                .pattern("##")
                .pattern("##")
                .define('#', druse)
                .unlockedBy(getHasName(druse), has(druse))
                .save(output, key("deep_crystal"));
        Item lure = io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.ANGLER_LURE.get();
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.DEEP_SEA_LANTERN.get())
                .pattern("NPN")
                .pattern("PLP")
                .pattern("NPN")
                .define('N', Items.IRON_NUGGET)
                .define('P', Items.PRISMARINE_SHARD)
                .define('L', lure)
                .unlockedBy(getHasName(lure), has(lure))
                .save(output, key("deep_sea_lantern"));
        Item tooth = io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.SHARK_TOOTH.get();
        shaped(RecipeCategory.COMBAT, Items.ARROW, 6)
                .pattern("T")
                .pattern("S")
                .pattern("F")
                .define('T', tooth)
                .define('S', Items.STICK)
                .define('F', Items.FEATHER)
                .unlockedBy(getHasName(tooth), has(tooth))
                .save(output, key("arrows_from_shark_tooth"));
        Item raw = io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.CRAB_MEAT.get();
        Item cooked = io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.COOKED_CRAB_MEAT.get();
        save(SimpleCookingRecipeBuilder.smelting(Ingredient.of(raw), RecipeCategory.FOOD, CookingBookCategory.FOOD, cooked, 0.35f, 200)
                .unlockedBy(getHasName(raw), has(raw)), "cooked_crab_meat");
        save(SimpleCookingRecipeBuilder.smoking(Ingredient.of(raw), RecipeCategory.FOOD, cooked, 0.35f, 100)
                .unlockedBy(getHasName(raw), has(raw)), "cooked_crab_meat_from_smoking");
        save(SimpleCookingRecipeBuilder.campfireCooking(Ingredient.of(raw), RecipeCategory.FOOD, cooked, 0.35f, 600)
                .unlockedBy(getHasName(raw), has(raw)), "cooked_crab_meat_from_campfire_cooking");
        // Gezeitenhorn: eine große Wellhornschnecke mit goldenem Mundstück und Prismarin
        Item whelk = io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.WHELK_SHELLS.get().asItem();
        shapeless(RecipeCategory.TOOLS, io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.TIDE_HORN.get())
                .requires(whelk).requires(whelk).requires(Items.GOLD_INGOT).requires(Items.PRISMARINE_CRYSTALS)
                .unlockedBy(getHasName(whelk), has(whelk))
                .save(output, key("tide_horn"));
        // Muscheln: zerstoßen zu Knochenmehl (Kalk)
        for (var shells : io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.shells()) {
            shapeless(RecipeCategory.MISC, Items.BONE_MEAL, 1).requires(shells.get())
                    .unlockedBy(getHasName(shells.get()), has(shells.get()))
                    .save(output, key("bone_meal_from_" + shells.getId().getPath()));
        }
        // (Leuchtgelee im seltsamen Trank ergibt den Trank des Tiefenatems: ModBrewing. Bis 1.0 stand hier daneben noch das ältere Rezept zur Nachtsicht – eine Zutat, zwei Tränke)
    }

    /** Werkzeug und Schwert: Kopf bzw. Klinge aus dem Stoff am beschlagenen Griff (unten ein einfacher Stock). */
    private void tools(Item material, Item sword, Item pickaxe, Item axe, Item shovel, Item hoe) {
        String has = getHasName(material);
        Item handle = ModItems.REINFORCED_HANDLE.get();
        shaped(RecipeCategory.COMBAT, sword).pattern("M").pattern("M").pattern("H")
                .define('M', material).define('H', handle).unlockedBy(has, has(material))
                .save(output, key(getItemName(sword)));
        shaped(RecipeCategory.TOOLS, pickaxe).pattern("MMM").pattern(" H ").pattern(" S ")
                .define('M', material).define('H', handle).define('S', Items.STICK).unlockedBy(has, has(material))
                .save(output, key(getItemName(pickaxe)));
        shaped(RecipeCategory.TOOLS, axe).pattern("MM").pattern("MH").pattern(" S")
                .define('M', material).define('H', handle).define('S', Items.STICK).unlockedBy(has, has(material))
                .save(output, key(getItemName(axe)));
        shaped(RecipeCategory.TOOLS, shovel).pattern("M").pattern("H").pattern("S")
                .define('M', material).define('H', handle).define('S', Items.STICK).unlockedBy(has, has(material))
                .save(output, key(getItemName(shovel)));
        shaped(RecipeCategory.TOOLS, hoe).pattern("MM").pattern(" H").pattern(" S")
                .define('M', material).define('H', handle).define('S', Items.STICK).unlockedBy(has, has(material))
                .save(output, key(getItemName(hoe)));
    }

    /** Rüstung aus Platten des Stoffs, innen mit Leder gepolstert. */
    private void armorSet(Item material, Item helmet, Item chestplate, Item leggings, Item boots) {
        String has = getHasName(material);
        shaped(RecipeCategory.COMBAT, helmet).pattern("MMM").pattern("MLM")
                .define('M', material).define('L', Items.LEATHER).unlockedBy(has, has(material)).save(output, key(getItemName(helmet)));
        shaped(RecipeCategory.COMBAT, chestplate).pattern("MLM").pattern("MMM").pattern("MMM")
                .define('M', material).define('L', Items.LEATHER).unlockedBy(has, has(material)).save(output, key(getItemName(chestplate)));
        shaped(RecipeCategory.COMBAT, leggings).pattern("MMM").pattern("MLM").pattern("M M")
                .define('M', material).define('L', Items.LEATHER).unlockedBy(has, has(material)).save(output, key(getItemName(leggings)));
        shaped(RecipeCategory.COMBAT, boots).pattern("MLM").pattern("M M")
                .define('M', material).define('L', Items.LEATHER).unlockedBy(has, has(material)).save(output, key(getItemName(boots)));
    }

    /** Mondsteinrüstung: Platten aus Mondstein, mit Feenstaub verbunden statt mit Leder gepolstert. */
    private void moonstoneArmor(Item gem) {
        String has = getHasName(gem);
        Item dust = FaeBlocks.FAE_DUST.get();
        var set = io.github.sirschrolli.kingdomsatwar.registry.FaeGear.moonstoneSet();
        shaped(RecipeCategory.COMBAT, set.get(0).get()).pattern("MMM").pattern("MDM")
                .define('M', gem).define('D', dust).unlockedBy(has, has(gem)).save(output, key("moonstone_helmet"));
        shaped(RecipeCategory.COMBAT, set.get(1).get()).pattern("MDM").pattern("MMM").pattern("MMM")
                .define('M', gem).define('D', dust).unlockedBy(has, has(gem)).save(output, key("moonstone_chestplate"));
        shaped(RecipeCategory.COMBAT, set.get(2).get()).pattern("MMM").pattern("MDM").pattern("M M")
                .define('M', gem).define('D', dust).unlockedBy(has, has(gem)).save(output, key("moonstone_leggings"));
        shaped(RecipeCategory.COMBAT, set.get(3).get()).pattern("MDM").pattern("M M")
                .define('M', gem).define('D', dust).unlockedBy(has, has(gem)).save(output, key("moonstone_boots"));
    }

    /** Die Taucherrüstung aus Aquamarin: der Helm mit Sichtfenster (Glasscheibe), der Harnisch mit Perle, Flossen mit Tang. */
    /** Die Rüstung der Sternwandler (0.99): Himmelseisen, in Helm und Harnisch ein Leerensplitter. */
    private void starwalkerArmor(Item ingot) {
        String has = getHasName(ingot);
        var set = io.github.sirschrolli.kingdomsatwar.registry.VoidGear.starwalkerSet();
        Item shard = io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get();
        shaped(RecipeCategory.COMBAT, set.get(0).get()).pattern("ISI").pattern("I I")
                .define('I', ingot).define('S', shard).unlockedBy(has, has(ingot)).save(output, key("starwalker_helmet"));
        shaped(RecipeCategory.COMBAT, set.get(1).get()).pattern("I I").pattern("ISI").pattern("III")
                .define('I', ingot).define('S', shard).unlockedBy(has, has(ingot)).save(output, key("starwalker_chestplate"));
        shaped(RecipeCategory.COMBAT, set.get(2).get()).pattern("III").pattern("I I").pattern("I I")
                .define('I', ingot).unlockedBy(has, has(ingot)).save(output, key("starwalker_leggings"));
        shaped(RecipeCategory.COMBAT, set.get(3).get()).pattern("I I").pattern("I I")
                .define('I', ingot).unlockedBy(has, has(ingot)).save(output, key("starwalker_boots"));
    }

    /** Die Rüstung der Zeitwächter (1.1): Chronit in Gold gefasst, im Harnisch das Herz der Uhr – eine Weltennaht. */
    private void timewardenArmor(Item gem) {
        String has = getHasName(gem);
        var set = io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.timewardenSet();
        Item gold = net.minecraft.world.item.Items.GOLD_INGOT;
        Item seam = io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.WORLD_SEAM.get().asItem();
        shaped(RecipeCategory.COMBAT, set.get(0).get()).pattern("CGC").pattern("C C")
                .define('C', gem).define('G', gold).unlockedBy(has, has(gem)).save(output, key("timewarden_helmet"));
        shaped(RecipeCategory.COMBAT, set.get(1).get()).pattern("C C").pattern("CSC").pattern("CGC")
                .define('C', gem).define('G', gold).define('S', seam).unlockedBy(has, has(gem)).save(output, key("timewarden_chestplate"));
        shaped(RecipeCategory.COMBAT, set.get(2).get()).pattern("CGC").pattern("C C").pattern("C C")
                .define('C', gem).define('G', gold).unlockedBy(has, has(gem)).save(output, key("timewarden_leggings"));
        shaped(RecipeCategory.COMBAT, set.get(3).get()).pattern("C C").pattern("G G")
                .define('C', gem).define('G', gold).unlockedBy(has, has(gem)).save(output, key("timewarden_boots"));
    }

    /** Die Rüstung der Glutwandler (1.1.6): Feueropal in Netheritschrott gefasst, in den Stiefeln Magmacreme für die Glutsohlen. */
    private void emberwalkerArmor(Item gem) {
        String has = getHasName(gem);
        var set = io.github.sirschrolli.kingdomsatwar.registry.FlameGear.emberwalkerSet();
        Item scrap = net.minecraft.world.item.Items.NETHERITE_SCRAP;
        Item magma = net.minecraft.world.item.Items.MAGMA_CREAM;
        shaped(RecipeCategory.COMBAT, set.get(0).get()).pattern("FSF").pattern("F F")
                .define('F', gem).define('S', scrap).unlockedBy(has, has(gem)).save(output, key("emberwalker_helmet"));
        shaped(RecipeCategory.COMBAT, set.get(1).get()).pattern("F F").pattern("FSF").pattern("FFF")
                .define('F', gem).define('S', scrap).unlockedBy(has, has(gem)).save(output, key("emberwalker_chestplate"));
        shaped(RecipeCategory.COMBAT, set.get(2).get()).pattern("FSF").pattern("F F").pattern("F F")
                .define('F', gem).define('S', scrap).unlockedBy(has, has(gem)).save(output, key("emberwalker_leggings"));
        shaped(RecipeCategory.COMBAT, set.get(3).get()).pattern("F F").pattern("M M")
                .define('F', gem).define('M', magma).unlockedBy(has, has(gem)).save(output, key("emberwalker_boots"));
    }

    /** Die Rüstung der Leerwandler (1.4): Phasit, in Kapuze, Mantel und Beinlingen eine Enderperle, in den Stiefeln Chorusfrüchte. */
    private void voidwalkerArmor(Item gem) {
        String has = getHasName(gem);
        var set = io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.voidwalkerSet();
        Item pearl = net.minecraft.world.item.Items.ENDER_PEARL;
        Item chorus = net.minecraft.world.item.Items.POPPED_CHORUS_FRUIT;
        shaped(RecipeCategory.COMBAT, set.get(0).get()).pattern("PEP").pattern("P P")
                .define('P', gem).define('E', pearl).unlockedBy(has, has(gem)).save(output, key("voidwalker_helmet"));
        shaped(RecipeCategory.COMBAT, set.get(1).get()).pattern("P P").pattern("PEP").pattern("PPP")
                .define('P', gem).define('E', pearl).unlockedBy(has, has(gem)).save(output, key("voidwalker_chestplate"));
        shaped(RecipeCategory.COMBAT, set.get(2).get()).pattern("PEP").pattern("P P").pattern("P P")
                .define('P', gem).define('E', pearl).unlockedBy(has, has(gem)).save(output, key("voidwalker_leggings"));
        shaped(RecipeCategory.COMBAT, set.get(3).get()).pattern("P P").pattern("C C")
                .define('P', gem).define('C', chorus).unlockedBy(has, has(gem)).save(output, key("voidwalker_boots"));
    }

    /**
     * Die Rüstung der Lauscher (1.6): Hallkristall, in Helm, Harnisch und Beinschienen ein Stück Sculk (er lauscht), in den
     * Stiefeln Wolle (sie verschluckt die Schritte).
     */
    private void listenerArmor(Item gem) {
        String has = getHasName(gem);
        var set = io.github.sirschrolli.kingdomsatwar.registry.EchoGear.listenerSet();
        Item sculk = net.minecraft.world.item.Items.SCULK;
        shaped(RecipeCategory.COMBAT, set.get(0).get()).pattern("PSP").pattern("P P")
                .define('P', gem).define('S', sculk).unlockedBy(has, has(gem)).save(output, key("listener_helmet"));
        shaped(RecipeCategory.COMBAT, set.get(1).get()).pattern("P P").pattern("PSP").pattern("PPP")
                .define('P', gem).define('S', sculk).unlockedBy(has, has(gem)).save(output, key("listener_chestplate"));
        shaped(RecipeCategory.COMBAT, set.get(2).get()).pattern("PSP").pattern("P P").pattern("P P")
                .define('P', gem).define('S', sculk).unlockedBy(has, has(gem)).save(output, key("listener_leggings"));
        shaped(RecipeCategory.COMBAT, set.get(3).get()).pattern("P P").pattern("W W")
                .define('P', gem).define('W', net.minecraft.tags.ItemTags.WOOL).unlockedBy(has, has(gem)).save(output, key("listener_boots"));
    }

    /** Die Dämmerrüstung (0.98): Dämmerquarz mit weichem Leder. */
    private void duskArmor(Item gem) {
        String has = getHasName(gem);
        var set = io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.duskSet();
        net.minecraft.world.item.Item leather = net.minecraft.world.item.Items.LEATHER;
        shaped(RecipeCategory.COMBAT, set.get(0).get()).pattern("LQL").pattern("Q Q")
                .define('Q', gem).define('L', leather).unlockedBy(has, has(gem)).save(output, key("dusk_hood"));
        shaped(RecipeCategory.COMBAT, set.get(1).get()).pattern("L L").pattern("QQQ").pattern("QLQ")
                .define('Q', gem).define('L', leather).unlockedBy(has, has(gem)).save(output, key("dusk_cloak"));
        shaped(RecipeCategory.COMBAT, set.get(2).get()).pattern("QLQ").pattern("Q Q").pattern("L L")
                .define('Q', gem).define('L', leather).unlockedBy(has, has(gem)).save(output, key("dusk_leggings"));
        shaped(RecipeCategory.COMBAT, set.get(3).get()).pattern("Q Q").pattern("L L")
                .define('Q', gem).define('L', leather).unlockedBy(has, has(gem)).save(output, key("dusk_boots"));
    }

    private void aquamarineArmor(Item gem) {
        String has = getHasName(gem);
        var set = io.github.sirschrolli.kingdomsatwar.registry.SeaGear.aquamarineSet();
        shaped(RecipeCategory.COMBAT, set.get(0).get()).pattern("AAA").pattern("AGA")
                .define('A', gem).define('G', net.minecraft.world.item.Items.GLASS_PANE).unlockedBy(has, has(gem)).save(output, key("aquamarine_helmet"));
        shaped(RecipeCategory.COMBAT, set.get(1).get()).pattern("APA").pattern("AAA").pattern("AAA")
                .define('A', gem).define('P', io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.PEARL.get()).unlockedBy(has, has(gem))
                .save(output, key("aquamarine_chestplate"));
        shaped(RecipeCategory.COMBAT, set.get(2).get()).pattern("AAA").pattern("A A").pattern("A A")
                .define('A', gem).unlockedBy(has, has(gem)).save(output, key("aquamarine_leggings"));
        shaped(RecipeCategory.COMBAT, set.get(3).get()).pattern("A A").pattern("K K").pattern("A A")
                .define('A', gem).define('K', net.minecraft.world.item.Items.DRIED_KELP).unlockedBy(has, has(gem)).save(output, key("aquamarine_boots"));
    }

    /** Drachenschuppen-Rüstung: Schuppen rund um das passende Stück Stahlrüstung genietet. */
    private void scaleArmor(Item scales, Item helmet, Item chestplate, Item leggings, Item boots) {
        String has = getHasName(scales);
        shaped(RecipeCategory.COMBAT, helmet).pattern("SSS").pattern("SAS")
                .define('S', scales).define('A', ModItems.STEEL_HELMET.get()).unlockedBy(has, has(scales))
                .save(output, key(getItemName(helmet)));
        shaped(RecipeCategory.COMBAT, chestplate).pattern("SAS").pattern("SSS").pattern("SSS")
                .define('S', scales).define('A', ModItems.STEEL_CHESTPLATE.get()).unlockedBy(has, has(scales))
                .save(output, key(getItemName(chestplate)));
        shaped(RecipeCategory.COMBAT, leggings).pattern("SSS").pattern("SAS").pattern("S S")
                .define('S', scales).define('A', ModItems.STEEL_LEGGINGS.get()).unlockedBy(has, has(scales))
                .save(output, key(getItemName(leggings)));
        shaped(RecipeCategory.COMBAT, boots).pattern("SAS").pattern("S S")
                .define('S', scales).define('A', ModItems.STEEL_BOOTS.get()).unlockedBy(has, has(scales))
                .save(output, key(getItemName(boots)));
    }

    // =====================================================================================
    // Armee
    // =====================================================================================

    /** Belagerungswaffen (Bausätze) und ihre Munition. */
    private void siegeRecipes() {
        // Steinkugeln: vier Bruchsteine werden zu zwei runden Kugeln behauen
        shaped(RecipeCategory.COMBAT, ModItems.SIEGE_STONE.get(), 2)
                .pattern("CC")
                .pattern("CC")
                .define('C', Blocks.COBBLESTONE)
                .unlockedBy("has_cobblestone", has(Blocks.COBBLESTONE))
                .save(output, key("siege_stone"));
        // Ballistenbolzen: eiserne Spitze, Schaft, Federn
        shaped(RecipeCategory.COMBAT, ModItems.BALLISTA_BOLT.get(), 4)
                .pattern(" I ")
                .pattern(" S ")
                .pattern("FSF")
                .define('I', Items.IRON_INGOT)
                .define('S', Items.STICK)
                .define('F', Items.FEATHER)
                .unlockedBy("has_iron_ingot", has(Items.IRON_INGOT))
                .save(output, key("ballista_bolt"));
        // Katapult: Wurfarm aus einem Stamm, Seile und eiserne Beschläge auf einem Gestell
        shaped(RecipeCategory.COMBAT, ModItems.CATAPULT_KIT.get())
                .pattern(" L ")
                .pattern("SIS")
                .pattern("PPP")
                .define('L', ItemTags.LOGS)
                .define('S', Items.STRING)
                .define('I', Items.IRON_INGOT)
                .define('P', ItemTags.PLANKS)
                .unlockedBy("has_iron_ingot", has(Items.IRON_INGOT))
                .save(output, key("catapult"));
        // Tribok: hohes Gerüst, Ketten und ein Gegengewicht aus Eisen
        shaped(RecipeCategory.COMBAT, ModItems.TREBUCHET_KIT.get())
                .pattern("LCL")
                .pattern("SBS")
                .pattern("PPP")
                .define('L', ItemTags.LOGS)
                .define('C', Items.IRON_CHAIN)
                .define('S', Items.STRING)
                .define('B', Items.IRON_BLOCK)
                .define('P', ItemTags.PLANKS)
                .unlockedBy("has_iron_block", has(Items.IRON_BLOCK))
                .save(output, key("trebuchet"));
        // Balliste: eine Armbrust als Herz, Sehnen, Beschläge und ein Dreibein
        shaped(RecipeCategory.COMBAT, ModItems.BALLISTA_KIT.get())
                .pattern("SXS")
                .pattern("PIP")
                .pattern("L L")
                .define('S', Items.STRING)
                .define('X', Items.CROSSBOW)
                .define('P', ItemTags.PLANKS)
                .define('I', Items.IRON_INGOT)
                .define('L', ItemTags.LOGS)
                .unlockedBy("has_crossbow", has(Items.CROSSBOW))
                .save(output, key("ballista"));
        // Drachenkanone: ein Rohr aus Bronze (Kupfer), eiserne Beschläge, eine Lafette aus Holz
        shaped(RecipeCategory.COMBAT, ModItems.CANNON_KIT.get())
                .pattern("CCB")
                .pattern("IGI")
                .pattern("LPL")
                .define('C', Items.COPPER_BLOCK.weathering().unaffected())
                .define('B', Items.BLAZE_POWDER)
                .define('I', Items.IRON_BLOCK)
                .define('G', Items.GUNPOWDER)
                .define('L', ItemTags.LOGS)
                .define('P', ItemTags.PLANKS)
                .unlockedBy("has_gunpowder", has(Items.GUNPOWDER))
                .save(output, key("cannon"));
        // Kanonenkugeln: Eisen mit einer Kartusche Pulver
        shaped(RecipeCategory.COMBAT, ModItems.CANNONBALL.get(), 4)
                .pattern(" I ")
                .pattern("IGI")
                .pattern(" I ")
                .define('I', Items.IRON_INGOT)
                .define('G', Items.GUNPOWDER)
                .unlockedBy("has_gunpowder", has(Items.GUNPOWDER))
                .save(output, key("cannonball"));
        // Pulverfass: ein Fass voll Pulver mit einer Lunte
        shaped(RecipeCategory.COMBAT, ModItems.POWDER_KEG.get())
                .pattern("GSG")
                .pattern("GBG")
                .pattern("GGG")
                .define('G', Items.GUNPOWDER)
                .define('S', Items.STRING)
                .define('B', Items.BARREL)
                .unlockedBy("has_gunpowder", has(Items.GUNPOWDER))
                .save(output, key("powder_keg"));
        // Rammbock: Schutzdach, ein an Ketten hängender Stamm mit Eisenkopf, Gestell
        shaped(RecipeCategory.COMBAT, ModItems.BATTERING_RAM_KIT.get())
                .pattern("PPP")
                .pattern("CLC")
                .pattern("LIL")
                .define('P', ItemTags.PLANKS)
                .define('C', Items.IRON_CHAIN)
                .define('L', ItemTags.LOGS)
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_iron_ingot", has(Items.IRON_INGOT))
                .save(output, key("battering_ram"));
        // Belagerungsturm: Balkengerüst, vorn Häute, innen eine Leiter, oben die Kette der Fallbrücke, eiserne Achsen
        shaped(RecipeCategory.COMBAT, ModItems.SIEGE_TOWER_KIT.get())
                .pattern("LCL")
                .pattern("HAH")
                .pattern("PIP")
                .define('L', ItemTags.LOGS)
                .define('C', Items.IRON_CHAIN)
                .define('H', Items.LEATHER)
                .define('A', Items.LADDER)
                .define('P', ItemTags.PLANKS)
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_leather", has(Items.LEATHER))
                .save(output, key("siege_tower"));
        // Planwagen: Leinenplane aus Wolle über dem Kasten mit einer Truhe, Räder mit eisernen Reifen
        shaped(RecipeCategory.TRANSPORTATION, ModItems.WAGON_KIT.get())
                .pattern("WWW")
                .pattern("PCP")
                .pattern("LIL")
                .define('W', ItemTags.WOOL)
                .define('P', ItemTags.PLANKS)
                .define('C', Items.CHEST)
                .define('L', ItemTags.LOGS)
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_chest", has(Items.CHEST))
                .save(output, key("wagon"));
    }

    private void armyRecipes() {
        // Feldherrentisch: Buch und Smaragde auf einem Holztisch
        shaped(RecipeCategory.DECORATIONS, ModBlocks.RECRUITMENT_TABLE.get())
                .pattern("EBE")
                .pattern("PPP")
                .pattern("S S")
                .define('E', Items.EMERALD)
                .define('B', Items.BOOK)
                .define('P', ItemTags.PLANKS)
                .define('S', Items.STICK)
                .unlockedBy("has_emerald", has(Items.EMERALD))
                .save(output, key("recruitment_table"));
        // Kommandostab: Goldknauf, blaues Band, Stab
        shaped(RecipeCategory.TOOLS, ModItems.COMMAND_BATON.get())
                .pattern(" G")
                .pattern("DS")
                .pattern("S ")
                .define('G', Items.GOLD_INGOT)
                .define('D', Items.DYE.blue())
                .define('S', Items.STICK)
                .unlockedBy("has_recruitment_table", has(ModBlocks.RECRUITMENT_TABLE.get()))
                .save(output, key("command_baton"));
        // Drachenhorn: ein Ziegenhorn mit Goldbeschlägen und zwei Drachenschuppen
        shaped(RecipeCategory.TOOLS, ModItems.DRAGON_HORN.get())
                .pattern(" G ")
                .pattern("SHS")
                .pattern(" G ")
                .define('G', Items.GOLD_INGOT)
                .define('S', ModTags.Items.DRAGON_SCALES)
                .define('H', Items.GOAT_HORN)
                .unlockedBy("has_dragon_scale", has(ModTags.Items.DRAGON_SCALES))
                .save(output, key("dragon_horn"));
        // Vermessungsstab (Dragon Architect): zwei Stöcke mit Messingring in der Mitte (schräg gelegt wäre es der Kupferspeer von Minecraft)
        shaped(RecipeCategory.TOOLS, ModItems.SURVEYORS_ROD.get())
                .pattern("S")
                .pattern("C")
                .pattern("S")
                .define('C', Items.COPPER_INGOT)
                .define('S', Items.STICK)
                .unlockedBy("has_copper_ingot", has(Items.COPPER_INGOT))
                .save(output, key("surveyors_rod"));
        // Stadtbanner: ein Banner (beliebige Farbe) mit Goldknauf an einem Mast auf einem Steinsockel
        shaped(RecipeCategory.DECORATIONS, ModBlocks.TOWN_BANNER.get())
                .pattern(" G ")
                .pattern("BSB")
                .pattern("CCC")
                .define('G', Items.GOLD_INGOT)
                .define('B', ItemTags.BANNERS)
                .define('S', Items.STICK)
                .define('C', Items.STONE_BRICKS)
                .unlockedBy("has_banner", has(ItemTags.BANNERS))
                .save(output, key("town_banner"));
        // der Grenzstein (3.0.1): oben der gemeißelte Kopf, darunter zwei Steinziegel
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Borders.BORDER_STONE.get())
                .pattern("C")
                .pattern("S")
                .pattern("S")
                .define('C', Items.CHISELED_STONE_BRICKS)
                .define('S', Items.STONE_BRICKS)
                .unlockedBy("has_stone_bricks", has(Items.STONE_BRICKS))
                .save(output, key("border_stone"));
        // Ritterturniere (3.0.5): die Schranke – ein Holm über rot-weißem Tuch –, die Tafel mit einem Banner unter dem Dach
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Tourneys.TILT.get(), 6)
                .pattern("LLL")
                .pattern("RWR")
                .pattern("RWR")
                .define('L', Items.STRIPPED_SPRUCE_LOG)
                .define('R', Items.WOOL.pick(net.minecraft.world.item.DyeColor.RED))
                .define('W', Items.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE))
                .unlockedBy("has_wool", has(ItemTags.WOOL))
                .save(output, key("tilt"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Tourneys.TOURNEY_BOARD.get())
                .pattern("PPP")
                .pattern("PBP")
                .pattern("S S")
                .define('P', Items.SPRUCE_PLANKS)
                .define('B', ItemTags.BANNERS)
                .define('S', Items.STICK)
                .unlockedBy("has_banner", has(ItemTags.BANNERS))
                .save(output, key("tourney_board"));
        // Heerlager (3.0.6): das Zelt aus Wolle über einem Stock, die Feldküche – Kessel am Galgen über einem Lagerfeuer –, Verbände
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Camps.TENT.get())
                .pattern(" S ")
                .pattern("WWW")
                .pattern("W W")
                .define('S', Items.STICK)
                .define('W', ItemTags.WOOL)
                .unlockedBy("has_wool", has(ItemTags.WOOL))
                .save(output, key("tent"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Camps.FIELD_KITCHEN.get())
                .pattern("SSS")
                .pattern(" C ")
                .pattern(" F ")
                .define('S', Items.STICK)
                .define('C', Items.CAULDRON)
                .define('F', Items.CAMPFIRE)
                .unlockedBy("has_cauldron", has(Items.CAULDRON))
                .save(output, key("field_kitchen"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Camps.WAR_DRUM.get())
                .pattern("LLL")
                .pattern("SRS")
                .pattern("PPP")
                .define('L', Items.LEATHER)
                .define('S', Items.STRING)
                .define('R', Items.DYE.pick(net.minecraft.world.item.DyeColor.RED))
                .define('P', ItemTags.PLANKS)
                .unlockedBy("has_leather", has(Items.LEATHER))
                .save(output, key("war_drum"));
        // Orden und Ehrenmal (2.0, Teil 10)
        shaped(RecipeCategory.MISC, io.github.sirschrolli.kingdomsatwar.registry.Honour.MEDAL.get())
                .pattern(" W ")
                .pattern("NGN")
                .pattern(" N ")
                .define('W', Items.WOOL.pick(net.minecraft.world.item.DyeColor.RED))
                .define('G', Items.GOLD_INGOT)
                .define('N', Items.GOLD_NUGGET)
                .unlockedBy("has_gold", has(Items.GOLD_INGOT))
                .save(output, key("medal_of_honour"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Honour.GUARDIAN_STATUE.get())
                .pattern("CHC")
                .pattern("CSC")
                .pattern("CBC")
                .define('C', Items.COPPER_INGOT)
                .define('H', Items.IRON_HELMET)
                .define('S', Items.IRON_SWORD)
                .define('B', Items.COPPER_BLOCK.weathering().unaffected())
                .unlockedBy("has_copper", has(Items.COPPER_INGOT))
                .save(output, key("guardian_statue"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Honour.MEMORIAL_TABLET.get(), 2)
                .pattern("SSS")
                .pattern("SCS")
                .pattern("SSS")
                .define('S', Items.STONE_BRICKS)
                .define('C', Items.COPPER_INGOT)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT))
                .save(output, key("memorial_tablet"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Honour.FIRE_BOWL.get())
                .pattern("CKC")
                .pattern("CCC")
                .pattern("C C")
                .define('C', Items.COPPER_INGOT)
                .define('K', ItemTags.COALS)
                .unlockedBy("has_copper", has(Items.COPPER_INGOT))
                .save(output, key("fire_bowl"));
        shapeless(RecipeCategory.MISC, io.github.sirschrolli.kingdomsatwar.registry.Camps.BANDAGE.get(), 3)
                .requires(ItemTags.WOOL)
                .requires(Items.STRING, 2)
                .unlockedBy("has_string", has(Items.STRING))
                .save(output, key("bandage"));
        // Abenteuer (3.1.0): das Wagenrad – Felgen aus Brettern, Speichen aus Stöcken, die Nabe beschlagen
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Adventures.WAGON_WHEEL.get())
                .pattern("PSP")
                .pattern("SIS")
                .pattern("PSP")
                .define('P', ItemTags.PLANKS)
                .define('S', Items.STICK)
                .define('I', Items.IRON_NUGGET)
                .unlockedBy("has_iron_nugget", has(Items.IRON_NUGGET))
                .save(output, key("wagon_wheel"));
        // Piraten (seit 1.0 Beta 11 auch selbst gemacht, beim Testen gewünscht): das Entermesser – die Klinge schräg aus zwei
        // Eisenbarren, der Korb um die Hand aus Gold, der Griff ein Stock
        shaped(RecipeCategory.COMBAT, io.github.sirschrolli.kingdomsatwar.registry.Adventures.CUTLASS.get())
                .pattern("  I")
                .pattern("GI ")
                .pattern("S  ")
                .define('I', Items.IRON_INGOT)
                .define('G', Items.GOLD_INGOT)
                .define('S', Items.STICK)
                .unlockedBy("has_iron_ingot", has(Items.IRON_INGOT))
                .save(output, key("cutlass"));
        gardens();
    }

    /**
     * Gärten und Statuen (3.2.1): der Sockel aus Steinziegeln mit glatten Gesimsen; Statuen aus Kalzit um das, was sie ausmacht
     * (Schwert, Gold für die Krone, eine Drachenschuppe, ein Goldklumpen für die Mähne); der Rosenbogen aus Zaun, Laub und einem
     * Rosenstrauch; Formschnitt aus Laub über einem Blumentopf.
     */
    private void gardens() {
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Gardens.STATUE_PEDESTAL.get())
                .pattern("SSS")
                .pattern(" B ")
                .pattern("SSS")
                .define('S', Items.SMOOTH_STONE_SLAB)
                .define('B', Items.STONE_BRICKS)
                .unlockedBy("has_stone_bricks", has(Items.STONE_BRICKS))
                .save(output, key("statue_pedestal"));
        this.statue(io.github.sirschrolli.kingdomsatwar.registry.Gardens.KNIGHT_STATUE.get(), Ingredient.of(Items.IRON_SWORD), "knight_statue");
        this.statue(io.github.sirschrolli.kingdomsatwar.registry.Gardens.KING_STATUE.get(), Ingredient.of(Items.GOLD_INGOT), "king_statue");
        this.statue(io.github.sirschrolli.kingdomsatwar.registry.Gardens.DRAGON_STATUE.get(), this.tag(ModTags.Items.DRAGON_SCALES),
                "dragon_statue");
        this.statue(io.github.sirschrolli.kingdomsatwar.registry.Gardens.LION_STATUE.get(), Ingredient.of(Items.GOLD_NUGGET), "lion_statue");
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Gardens.ROSE_ARCH.get())
                .pattern("LRL")
                .pattern("F F")
                .pattern("F F")
                .define('L', ItemTags.LEAVES)
                .define('R', Items.ROSE_BUSH)
                .define('F', Items.DARK_OAK_FENCE)
                .unlockedBy("has_rose_bush", has(Items.ROSE_BUSH))
                .save(output, key("rose_arch"));
        // die Blütenranken (2.0): gewöhnliche Ranken und die Farbe der Blüten
        net.minecraft.world.item.Item[] dyes = {Items.DYE.pick(net.minecraft.world.item.DyeColor.PURPLE), Items.DYE.pick(net.minecraft.world.item.DyeColor.PINK),
                Items.DYE.pick(net.minecraft.world.item.DyeColor.WHITE), Items.DYE.pick(net.minecraft.world.item.DyeColor.YELLOW)};
        for (int i = 0; i < dyes.length; i++) {
            var vine = io.github.sirschrolli.kingdomsatwar.registry.Gardens.BLOSSOM_VINES.get(i);
            shapeless(RecipeCategory.DECORATIONS, vine.get(), 4).requires(Items.VINE, 4).requires(dyes[i]).unlockedBy("has_vine", has(Items.VINE)).save(output, key(vine.getId().getPath()));
        }
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Gardens.TOPIARY_BALL.get())
                .pattern(" L ")
                .pattern("LLL")
                .pattern(" P ")
                .define('L', ItemTags.LEAVES)
                .define('P', Items.FLOWER_POT)
                .unlockedBy("has_flower_pot", has(Items.FLOWER_POT))
                .save(output, key("topiary_ball"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Gardens.TOPIARY_CONE.get())
                .pattern(" L ")
                .pattern("LLL")
                .pattern("LPL")
                .define('L', ItemTags.LEAVES)
                .define('P', Items.FLOWER_POT)
                .unlockedBy("has_flower_pot", has(Items.FLOWER_POT))
                .save(output, key("topiary_cone"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Gardens.TOPIARY_TIERS.get())
                .pattern("L L")
                .pattern(" S ")
                .pattern("LPL")
                .define('L', ItemTags.LEAVES)
                .define('S', Items.STICK)
                .define('P', Items.FLOWER_POT)
                .unlockedBy("has_flower_pot", has(Items.FLOWER_POT))
                .save(output, key("topiary_tiers"));
    }

    private void statue(net.minecraft.world.level.ItemLike result, Ingredient core, String name) {
        shaped(RecipeCategory.DECORATIONS, result)
                .pattern(" C ")
                .pattern("CXC")
                .pattern("C C")
                .define('C', Items.CALCITE)
                .define('X', core)
                .unlockedBy("has_calcite", has(Items.CALCITE))
                .save(output, key(name));
    }

    // =====================================================================================
    // Baublöcke
    // =====================================================================================

    private void buildingRecipes() {
        // Steinmetz: Vanilla-Gestein -> mittelalterliche Steine
        stonecut(ModBlocks.MEDIEVAL_STONE.base().get(), 1, Blocks.STONE, Blocks.COBBLESTONE);
        stonecut(ModBlocks.ROUGH_FIELDSTONE.base().get(), 1, Blocks.COBBLESTONE);
        stonecut(ModBlocks.HEWN_SANDSTONE.base().get(), 1, Blocks.SANDSTONE, Blocks.CUT_SANDSTONE);
        stonecut(ModBlocks.DARK_STONE_BRICKS.base().get(), 1, Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE);
        stonecut(ModBlocks.LIMESTONE_BRICKS.base().get(), 1, Blocks.CALCITE);
        stonecut(ModBlocks.WEATHERED_STONE_BRICKS.base().get(), 1, Blocks.STONE_BRICKS, Blocks.STONE);
        stonecut(ModBlocks.MOSSY_WALL_STONES.base().get(), 1, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE);
        stonecut(ModBlocks.CRACKED_STONE_BLOCKS.base().get(), 1, Blocks.CRACKED_STONE_BRICKS, Blocks.STONE);
        stonecut(ModBlocks.STONE_PILLAR.get(), 1, Blocks.STONE, ModBlocks.MEDIEVAL_STONE.base().get());

        // Grober Naturstein auch ohne Steinmetz: Bruchstein + Kies
        shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.ROUGH_FIELDSTONE.base().get(), 4)
                .pattern("CG")
                .pattern("GC")
                .define('C', Blocks.COBBLESTONE)
                .define('G', Blocks.GRAVEL)
                .unlockedBy("has_cobblestone", has(Blocks.COBBLESTONE))
                .save(output, key("rough_fieldstone_from_gravel"));
        // Steinpfeiler: zwei mittelalterliche Steine übereinander
        shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.STONE_PILLAR.get(), 2)
                .pattern("S")
                .pattern("S")
                .define('S', ModBlocks.MEDIEVAL_STONE.base().get())
                .unlockedBy("has_medieval_stone", has(ModBlocks.MEDIEVAL_STONE.base().get()))
                .save(output, key("stone_pillar"));

        // Dächer
        stonecut(ModBlocks.RED_ROOF_TILES.base().get(), 1, Blocks.DYED_TERRACOTTA.red(), Blocks.BRICKS);
        stonecut(ModBlocks.BROWN_ROOF_TILES.base().get(), 1, Blocks.DYED_TERRACOTTA.brown());
        stonecut(ModBlocks.LIGHT_ROOF_TILES.base().get(), 1, Blocks.DYED_TERRACOTTA.white(), Blocks.DYED_TERRACOTTA.lightGray());
        stonecut(ModBlocks.DARK_SLATE_SHINGLES.base().get(), 1, Blocks.DEEPSLATE_TILES, Blocks.COBBLED_DEEPSLATE);
        stonecut(ModBlocks.COPPER_ROOF.base().get(), 4, Blocks.COPPER_BLOCK.weathering().unaffected());
        shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.WOODEN_SHINGLES.base().get(), 4)
                .pattern("SS")
                .pattern("SS")
                .define('S', ItemTags.WOODEN_SLABS)
                .unlockedBy("has_wooden_slab", has(ItemTags.WOODEN_SLABS))
                .save(output, key("wooden_shingles"));
        shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.RED_ROOF_TILES.base().get(), 4)
                .pattern("B B")
                .pattern("BBB")
                .define('B', Items.BRICK)
                .unlockedBy("has_brick", has(Items.BRICK))
                .save(output, key("red_roof_tiles_from_bricks"));

        // Treppen, Stufen und Mauern für alle Baustoffe (Werkbank und Steinmetz)
        for (BuildingSet set : ModBlocks.BUILDING_SETS) {
            ItemLike base = set.base().get();
            RecipeCategory category = RecipeCategory.BUILDING_BLOCKS;
            save(stairBuilder(set.stairs().get(), Ingredient.of(base)).unlockedBy(getHasName(base), has(base)),
                    getItemName(set.stairs().get()));
            save(slabBuilder(category, set.slab().get(), Ingredient.of(base)).unlockedBy(getHasName(base), has(base)),
                    getItemName(set.slab().get()));
            if (set.wall() != null) {
                save(wallBuilder(RecipeCategory.DECORATIONS, set.wall().get(), Ingredient.of(base))
                        .unlockedBy(getHasName(base), has(base)), getItemName(set.wall().get()));
            }
            if (set.tool() == BuildingSet.Tool.PICKAXE) {
                stonecut(set.stairs().get(), 1, base);
                stonecut(set.slab().get(), 2, base);
                if (set.wall() != null) {
                    stonecut(set.wall().get(), 1, base);
                }
            }
        }

        // Fachwerk
        shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.TIMBER_BEAM.get(), 4)
                .pattern("L")
                .pattern("L")
                .define('L', ItemTags.LOGS)
                .unlockedBy("has_log", has(ItemTags.LOGS))
                .save(output, key("timber_beam"));
        shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.TIMBER_FRAME.get(), 2)
                .requires(ModBlocks.TIMBER_BEAM.get())
                .requires(Blocks.CALCITE)
                .unlockedBy("has_timber_beam", has(ModBlocks.TIMBER_BEAM.get()))
                .save(output, key("timber_frame"));
        // Fachwerk-Muster durchwechseln: gerade -> diagonal -> Kreuz -> gerade
        cycle(ModBlocks.TIMBER_FRAME.get(), ModBlocks.TIMBER_FRAME_DIAGONAL.get(), "timber_frame_diagonal");
        cycle(ModBlocks.TIMBER_FRAME_DIAGONAL.get(), ModBlocks.TIMBER_FRAME_CROSS.get(), "timber_frame_cross");
        cycle(ModBlocks.TIMBER_FRAME_CROSS.get(), ModBlocks.TIMBER_FRAME.get(), "timber_frame_from_cross");
        // dunkles Fachwerk (2.1): Balken und Tuffstein; die Muster wechseln wie beim hellen
        shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.DARK_TIMBER_FRAME.get(), 2)
                .requires(ModBlocks.TIMBER_BEAM.get())
                .requires(Blocks.TUFF)
                .unlockedBy("has_timber_beam", has(ModBlocks.TIMBER_BEAM.get()))
                .save(output, key("dark_timber_frame"));
        cycle(ModBlocks.DARK_TIMBER_FRAME.get(), ModBlocks.DARK_TIMBER_FRAME_DIAGONAL.get(), "dark_timber_frame_diagonal");
        cycle(ModBlocks.DARK_TIMBER_FRAME_DIAGONAL.get(), ModBlocks.DARK_TIMBER_FRAME_CROSS.get(), "dark_timber_frame_cross");
        cycle(ModBlocks.DARK_TIMBER_FRAME_CROSS.get(), ModBlocks.DARK_TIMBER_FRAME.get(), "dark_timber_frame_from_cross");
    }

    // =====================================================================================
    // Einrichtung: Putz, Fenster, Türen, Licht, Zinnen, Möbel
    // =====================================================================================

    private void decorRecipes() {
        // Putz: Kalkputz aus Sand, Ton und Knochenmehl (Kalk), Lehmputz aus Ton, Erde und Stroh
        shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.WHITE_PLASTER.base().get(), 4)
                .requires(Items.SAND, 2)
                .requires(Items.CLAY_BALL)
                .requires(Items.BONE_MEAL)
                .unlockedBy("has_clay_ball", has(Items.CLAY_BALL))
                .save(output, key("white_plaster"));
        stonecut(ModBlocks.WHITE_PLASTER.base().get(), 1, Blocks.CALCITE);
        shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.CLAY_PLASTER.base().get(), 4)
                .requires(Items.CLAY_BALL, 2)
                .requires(Items.DIRT)
                .requires(Items.WHEAT)
                .unlockedBy("has_clay_ball", has(Items.CLAY_BALL))
                .save(output, key("clay_plaster"));

        // Bleiglas: acht Glasblöcke mit Eisen als "Blei", daraus Scheiben
        Item leadedGlass = ModBlocks.LEADED_GLASS.get().asItem();
        shaped(RecipeCategory.BUILDING_BLOCKS, leadedGlass, 8)
                .pattern("GGG")
                .pattern("GNG")
                .pattern("GGG")
                .define('G', Items.GLASS)
                .define('N', Items.IRON_NUGGET)
                .unlockedBy("has_glass", has(Items.GLASS))
                .save(output, key("leaded_glass"));
        shaped(RecipeCategory.DECORATIONS, ModBlocks.LEADED_GLASS_PANE.get(), 16)
                .pattern("GGG")
                .pattern("GGG")
                .define('G', leadedGlass)
                .unlockedBy(getHasName(leadedGlass), has(leadedGlass))
                .save(output, key("leaded_glass_pane"));

        // Burgtür: Bretter mit einem eisernen Band
        shaped(RecipeCategory.REDSTONE, ModBlocks.CASTLE_DOOR.get(), 2)
                .pattern("PP")
                .pattern("II")
                .pattern("PP")
                .define('P', ItemTags.PLANKS)
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_iron_ingot", has(Items.IRON_INGOT))
                .save(output, key("castle_door"));
        // Fensterläden: wie eine Falltür, mit Farbstoff
        shutters(ModBlocks.GREEN_SHUTTERS.get(), Items.DYE.green());
        shutters(ModBlocks.RED_SHUTTERS.get(), Items.DYE.red());

        // Licht
        Item steel = ModItems.STEEL_INGOT.get();
        shaped(RecipeCategory.DECORATIONS, ModBlocks.STEEL_LANTERN.get())
                .pattern(" S ")
                .pattern("STS")
                .pattern(" S ")
                .define('S', steel)
                .define('T', Items.TORCH)
                .unlockedBy(getHasName(steel), has(steel))
                .save(output, key("steel_lantern"));
        Item aetherit = ModItems.AETHERIT.get();
        shaped(RecipeCategory.DECORATIONS, ModBlocks.AETHERIT_LANTERN.get())
                .pattern("NNN")
                .pattern("NAN")
                .pattern("NNN")
                .define('N', Items.IRON_NUGGET)
                .define('A', aetherit)
                .unlockedBy(getHasName(aetherit), has(aetherit))
                .save(output, key("aetherit_lantern"));
        shaped(RecipeCategory.DECORATIONS, ModBlocks.CHANDELIER.get())
                .pattern("CHC")
                .pattern("IGI")
                .define('C', Items.CANDLE)
                .define('H', Items.IRON_CHAIN)
                .define('I', Items.IRON_INGOT)
                .define('G', Items.GOLD_INGOT)
                .unlockedBy("has_candle", has(Items.CANDLE))
                .save(output, key("chandelier"));

        // Zinnen: im Steinmetz oder an der Werkbank aus dem Baustoff
        ModBlocks.BATTLEMENTS.forEach((battlement, material) -> {
            ItemLike stone = material.base().get();
            shaped(RecipeCategory.BUILDING_BLOCKS, battlement.get(), 4)
                    .pattern("S S")
                    .pattern("SSS")
                    .define('S', stone)
                    .unlockedBy(getHasName(stone), has(stone))
                    .save(output, key(getItemName(battlement.get())));
            stonecut(battlement.get(), 1, stone);
        });

        // Möbel
        shaped(RecipeCategory.DECORATIONS, ModBlocks.OAK_CHAIR.get(), 2)
                .pattern("P  ")
                .pattern("PPP")
                .pattern("S S")
                .define('P', Items.OAK_PLANKS)
                .define('S', Items.STICK)
                .unlockedBy("has_oak_planks", has(Items.OAK_PLANKS))
                .save(output, key("oak_chair"));
        shaped(RecipeCategory.DECORATIONS, ModBlocks.OAK_BENCH.get(), 2)
                .pattern("PPP")
                .pattern("PPP")
                .pattern("S S")
                .define('P', Items.OAK_PLANKS)
                .define('S', Items.STICK)
                .unlockedBy("has_oak_planks", has(Items.OAK_PLANKS))
                .save(output, key("oak_bench"));
        shaped(RecipeCategory.DECORATIONS, ModBlocks.OAK_TABLE.get())
                .pattern("PPP")
                .pattern("S S")
                .pattern("S S")
                .define('P', Items.OAK_PLANKS)
                .define('S', Items.STICK)
                .unlockedBy("has_oak_planks", has(Items.OAK_PLANKS))
                .save(output, key("oak_table"));
        shaped(RecipeCategory.DECORATIONS, ModBlocks.THRONE.get())
                .pattern("GWG")
                .pattern("PWP")
                .pattern("PPP")
                .define('G', Items.GOLD_INGOT)
                .define('W', Items.WOOL.red())
                .define('P', Items.DARK_OAK_PLANKS)
                .unlockedBy("has_gold_ingot", has(Items.GOLD_INGOT))
                .save(output, key("throne"));
        // der Sarg (2.0): dunkles Holz, innen roter Samt, Silbergriffe
        shaped(RecipeCategory.DECORATIONS, ModBlocks.COFFIN.get())
                .pattern("PWP")
                .pattern("PIP")
                .pattern("PPP")
                .define('P', Items.DARK_OAK_PLANKS)
                .define('W', Items.WOOL.red())
                .define('I', Items.IRON_NUGGET)
                .unlockedBy("has_dark_oak_planks", has(Items.DARK_OAK_PLANKS))
                .save(output, key("coffin"));
    }

    private void shutters(ItemLike shutters, ItemLike dye) {
        shaped(RecipeCategory.REDSTONE, shutters, 2)
                .pattern("PPP")
                .pattern("PDP")
                .define('P', ItemTags.PLANKS)
                .define('D', dye)
                .unlockedBy(getHasName(dye), has(dye))
                .save(output, key(getItemName(shutters)));
    }

    // =====================================================================================
    // Erze, Rohstoffe, Stahl
    // =====================================================================================

    private void resourceRecipes() {
        smeltOre(ModItems.CARBON.get(), 0.1f, ModBlocks.CARBON_ORE.get(), ModBlocks.DEEPSLATE_CARBON_ORE.get());
        smeltOre(ModItems.GEMSTONE.get(), 1.0f, ModBlocks.GEMSTONE_ORE.get(), ModBlocks.DEEPSLATE_GEMSTONE_ORE.get());
        smeltOre(ModItems.KONTERIT.get(), 0.7f, ModBlocks.KONTERIT_ORE.get(), ModBlocks.DEEPSLATE_KONTERIT_ORE.get());
        smeltOre(ModItems.AETHERIT.get(), 0.7f, ModBlocks.AETHERIT_ORE.get(), ModBlocks.DEEPSLATE_AETHERIT_ORE.get());
        smeltOre(ModItems.DRACONIUM.get(), 1.5f, ModBlocks.DRACONIUM_ORE.get(), ModBlocks.DEEPSLATE_DRACONIUM_ORE.get());
        smeltOre(ModItems.WYVERNIT.get(), 1.0f, ModBlocks.WYVERNIT_ORE.get());

        storage(ModItems.CARBON.get(), ModBlocks.CARBON_BLOCK.get());
        storage(ModItems.GEMSTONE.get(), ModBlocks.GEMSTONE_BLOCK.get());
        storage(ModItems.KONTERIT.get(), ModBlocks.KONTERIT_BLOCK.get());
        storage(ModItems.AETHERIT.get(), ModBlocks.AETHERIT_BLOCK.get());
        storage(ModItems.DRACONIUM.get(), ModBlocks.DRACONIUM_BLOCK.get());
        storage(ModItems.WYVERNIT.get(), ModBlocks.WYVERNIT_BLOCK.get());
        storage(ModItems.STEEL_INGOT.get(), ModBlocks.STEEL_BLOCK.get());

        // Stahl: zwei Eisenbarren mit Kohlenstoff mischen, dann im Hochofen härten
        shapeless(RecipeCategory.MISC, ModItems.STEEL_BLEND.get())
                .requires(Items.IRON_INGOT, 2)
                .requires(ModItems.CARBON.get(), 2)
                .unlockedBy("has_carbon", has(ModItems.CARBON.get()))
                .save(output, key("steel_blend"));
        save(SimpleCookingRecipeBuilder.blasting(Ingredient.of(ModItems.STEEL_BLEND.get()), RecipeCategory.MISC,
                        CookingBookCategory.MISC, ModItems.STEEL_INGOT.get(), 0.7f, 200)
                .unlockedBy("has_steel_blend", has(ModItems.STEEL_BLEND.get())), "steel_ingot_from_blasting");
        // Bretter aus den eigenen Stämmen (wie bei Vanilla vier je Stamm)
        planksFromLogs(ModBlocks.ANCIENT_PLANKS.base().get(), ModBlocks.ANCIENT_LOG.get(), "ancient_planks");
        planksFromLogs(ModBlocks.CHARRED_PLANKS.base().get(), ModBlocks.CHARRED_LOG.get(), "charred_planks");
        // Münzen zusammenlegen und wechseln: 9 Bronze = 1 Silber, 9 Silber = 1 Gold
        coins(ModItems.BRONZE_COIN.get(), ModItems.SILVER_COIN.get(), "silver_coin", "bronze_coins");
        coins(ModItems.SILVER_COIN.get(), ModItems.GOLD_COIN.get(), "gold_coin", "silver_coins");
        // Kohlenstoff auch aus Holzkohle (Köhlerei)
        save(SimpleCookingRecipeBuilder.blasting(Ingredient.of(Items.CHARCOAL), RecipeCategory.MISC,
                        CookingBookCategory.MISC, ModItems.CARBON.get(), 0.1f, 200)
                .unlockedBy("has_charcoal", has(Items.CHARCOAL)), "carbon_from_charcoal");
    }

    // =====================================================================================
    // Drachen
    // =====================================================================================

    private void dragonRecipes() {
        // Dracheneier lassen sich nicht herstellen: Es gibt sie nur auf dem Nest eines besiegten Drachen-Bosses.

        // Drachenfutter aus Fleisch und Beeren
        shapeless(RecipeCategory.FOOD, ModItems.DRAGON_FOOD.get(), 2)
                .requires(Items.BEEF)
                .requires(Items.PORKCHOP)
                .requires(Items.MUTTON)
                .requires(Items.SWEET_BERRIES)
                .unlockedBy("has_beef", has(Items.BEEF))
                .save(output, key("dragon_food"));
    }

    // =====================================================================================
    // Nahrung
    // =====================================================================================

    private void foodRecipes() {
        shapeless(RecipeCategory.FOOD, ModItems.TOMATO_SEEDS.get())
                .requires(ModItems.TOMATO.get())
                .unlockedBy("has_tomato", has(ModItems.TOMATO.get()))
                .save(output, key("tomato_seeds"));
        shapeless(RecipeCategory.FOOD, ModItems.CABBAGE_SEEDS.get())
                .requires(ModItems.CABBAGE.get())
                .unlockedBy("has_cabbage", has(ModItems.CABBAGE.get()))
                .save(output, key("cabbage_seeds"));

        shaped(RecipeCategory.FOOD, ModItems.BREAD_ROLL.get(), 2)
                .pattern("BB")
                .define('B', ModItems.BARLEY.get())
                .unlockedBy("has_barley", has(ModItems.BARLEY.get()))
                .save(output, key("bread_roll"));
        shapeless(RecipeCategory.FOOD, ModItems.VEGETABLE_STEW.get())
                .requires(ModItems.TOMATO.get())
                .requires(ModItems.CABBAGE.get())
                .requires(ModItems.ONION.get())
                .requires(Items.CARROT)
                .requires(Items.BOWL)
                .unlockedBy("has_tomato", has(ModItems.TOMATO.get()))
                .save(output, key("vegetable_stew"));
        // das Trüffelragout (3.4.7): Trüffel, Champignon und Ofenkartoffel in einer Schüssel
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Legends.TRUFFLE_RAGOUT.get())
                .requires(io.github.sirschrolli.kingdomsatwar.registry.Legends.TRUFFLE.get())
                .requires(Items.BROWN_MUSHROOM)
                .requires(Items.BAKED_POTATO)
                .requires(Items.BOWL)
                .unlockedBy("has_truffle", has(io.github.sirschrolli.kingdomsatwar.registry.Legends.TRUFFLE.get()))
                .save(output, key("truffle_ragout"));
        shapeless(RecipeCategory.FOOD, ModItems.MEAT_PIE.get())
                .requires(Items.COOKED_BEEF)
                .requires(ModItems.ONION.get())
                .requires(Items.WHEAT)
                .requires(ItemTags.EGGS) // alle Eier-Sorten, wie beim Vanilla-Kuchen
                .unlockedBy("has_onion", has(ModItems.ONION.get()))
                .save(output, key("meat_pie"));
        shapeless(RecipeCategory.FOOD, ModItems.APPLE_PIE.get())
                .requires(Items.APPLE, 2)
                .requires(Items.SUGAR)
                .requires(ItemTags.EGGS)
                .requires(Items.WHEAT)
                .unlockedBy("has_apple", has(Items.APPLE))
                .save(output, key("apple_pie"));

        // Knoblauchbrot, Ale, Wein und Met
        Item garlic = ModItems.GARLIC.get();
        Item hops = ModItems.HOPS.get();
        shapeless(RecipeCategory.FOOD, ModItems.GARLIC_BREAD.get())
                .requires(Items.BREAD)
                .requires(garlic)
                .unlockedBy(getHasName(garlic), has(garlic))
                .save(output, key("garlic_bread"));
        // Bier, Wein und Met gibt es seit 2.2 nur noch aus der Brauerei (Braukessel, Gärfass, Brennblase)
        Item barley = ModItems.BARLEY.get();
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Brewery.BREW_KETTLE.get())
                .pattern("C C").pattern("C C").pattern("CCC")
                .define('C', Items.COPPER_INGOT)
                .unlockedBy(getHasName(hops), has(hops))
                .save(output, key("brew_kettle"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Brewery.FERMENTING_BARREL.get())
                .pattern("PIP").pattern("PBP").pattern("PIP")
                .define('P', net.minecraft.tags.ItemTags.PLANKS).define('I', Items.IRON_INGOT).define('B', Items.BARREL)
                .unlockedBy("has_barrel", has(Items.BARREL))
                .save(output, key("fermenting_barrel"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Brewery.STILL.get())
                .pattern(" C ").pattern("CKC").pattern(" G ")
                .define('C', Items.COPPER_INGOT).define('K', io.github.sirschrolli.kingdomsatwar.registry.Brewery.BREW_KETTLE.get())
                .define('G', Items.GLASS_BOTTLE)
                .unlockedBy("has_brew_kettle", has(io.github.sirschrolli.kingdomsatwar.registry.Brewery.BREW_KETTLE.get()))
                .save(output, key("still"));
        Item roasted = io.github.sirschrolli.kingdomsatwar.registry.Brewery.ROASTED_BARLEY.get();
        save(SimpleCookingRecipeBuilder.smelting(Ingredient.of(barley), RecipeCategory.FOOD, CookingBookCategory.FOOD, roasted, 0.1f, 200)
                .unlockedBy(getHasName(barley), has(barley)), "roasted_barley");
        save(SimpleCookingRecipeBuilder.smoking(Ingredient.of(barley), RecipeCategory.FOOD, roasted, 0.1f, 100)
                .unlockedBy(getHasName(barley), has(barley)), "roasted_barley_from_smoking");
        save(SimpleCookingRecipeBuilder.campfireCooking(Ingredient.of(barley), RecipeCategory.FOOD, roasted, 0.1f, 600)
                .unlockedBy(getHasName(barley), has(barley)), "roasted_barley_from_campfire_cooking");

        // Räucherei und Vorrat (2.2): die Räucherkammer, Einmachgläser und Eingemachtes
        pantry(garlic);
        // die Schneiderei (2.2): Schneidertisch, Kapuze, Wappenrock, Umhang – gefärbt wie Leder
        tailoring();
        runes();
        glassworks();
        kitchen();
        templeTraps();
        trade();
        // der Schmiedeamboss (2.2): ein Amboss auf einem Klotz
        shapeless(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Smithing.SMITHING_ANVIL.get())
                .requires(Items.ANVIL).requires(ItemTags.LOGS)
                .unlockedBy("has_anvil", has(Items.ANVIL))
                .save(output, key("smithing_anvil"));

        // Festmahl: Braten, Geflügel und Wildbret mit Beilagen auf einem Holzbrett
        shapeless(RecipeCategory.FOOD, ModBlocks.FEAST.get())
                .requires(Items.COOKED_PORKCHOP)
                .requires(ModItems.COOKED_VENISON.get())
                .requires(Items.COOKED_CHICKEN)
                .requires(Items.BAKED_POTATO, 2)
                .requires(Items.CARROT)
                .requires(garlic)
                .requires(Items.APPLE)
                .requires(ItemTags.WOODEN_SLABS)
                .unlockedBy(getHasName(ModItems.COOKED_VENISON.get()), has(ModItems.COOKED_VENISON.get()))
                .save(output, key("feast"));
    }

    /**
     * Die Runenschmiede (3.6.0): die Schmiede aus Tiefenschiefer, Gold und Amethyst; der Rohling (polierter Tiefenschiefer, ein
     * Amethystsplitter, Goldnuggets); aus Rohling und Zutat einer der acht Runensteine.
     */
    private void runes() {
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Runes.RUNE_FORGE.get())
                .pattern("TTT").pattern("GAG").pattern("PPP")
                .define('T', Items.DEEPSLATE_TILES).define('G', Items.GOLD_INGOT).define('A', Items.AMETHYST_BLOCK)
                .define('P', Items.POLISHED_DEEPSLATE)
                .unlockedBy("has_amethyst_shard", has(Items.AMETHYST_SHARD))
                .save(output, key("rune_forge"));
        shaped(RecipeCategory.MISC, io.github.sirschrolli.kingdomsatwar.registry.Runes.BLANK.get())
                .pattern("NPN").pattern("PAP").pattern("NPN")
                .define('N', Items.GOLD_NUGGET).define('P', Items.POLISHED_DEEPSLATE).define('A', Items.AMETHYST_SHARD)
                .unlockedBy("has_rune_forge", has(io.github.sirschrolli.kingdomsatwar.registry.Runes.RUNE_FORGE.get()))
                .save(output, key("blank_rune_stone"));
        for (io.github.sirschrolli.kingdomsatwar.rune.Rune rune : io.github.sirschrolli.kingdomsatwar.rune.Rune.values()) {
            shapeless(RecipeCategory.MISC, io.github.sirschrolli.kingdomsatwar.registry.Runes.stone(rune).get())
                    .requires(io.github.sirschrolli.kingdomsatwar.registry.Runes.BLANK.get()).requires(rune.catalyst())
                    .unlockedBy("has_blank_rune_stone", has(io.github.sirschrolli.kingdomsatwar.registry.Runes.BLANK.get()))
                    .save(output, key(rune.id() + "_rune_stone"));
        }
        // die Kristallkugel (3.6.1): Glas zwischen drei Amethystsplittern auf einem goldenen Fuß
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Fortune.CRYSTAL_BALL.get())
                .pattern(" A ").pattern("AGA").pattern(" I ")
                .define('A', Items.AMETHYST_SHARD).define('G', Items.GLASS).define('I', Items.GOLD_INGOT)
                .unlockedBy("has_amethyst_shard", has(Items.AMETHYST_SHARD))
                .save(output, key("crystal_ball"));
        // die Sternkarte (3.6.4): Papier, mit leuchtender Tinte bemalt, ein Amethystsplitter für die Sterne
        shapeless(RecipeCategory.MISC, io.github.sirschrolli.kingdomsatwar.registry.Starlore.STAR_CHART.get())
                .requires(Items.PAPER).requires(Items.PAPER).requires(Items.GLOW_INK_SAC).requires(Items.AMETHYST_SHARD)
                .unlockedBy("has_spyglass", has(Items.SPYGLASS))
                .save(output, key("star_chart"));
    }

    /** Der Handel (2.3): der Marktstand – Markise aus Wolle, zwei Pfosten, Theke mit Fass; der Kartentisch (2.3.1). */
    private void trade() {
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Trade.MARKET_STALL.get())
                .pattern("WWW").pattern("S S").pattern("PBP")
                .define('W', ItemTags.WOOL).define('S', Items.STICK).define('P', ItemTags.PLANKS).define('B', Items.BARREL)
                .unlockedBy("has_coin", has(ModItems.BRONZE_COIN.get()))
                .save(output, key("market_stall"));
        // der Kartentisch (2.3.1): Karte und Kompass auf einem Tisch aus dunkler Eiche – seit 1.0 Beta 13 mit dem Wegkompass
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Trade.MAP_TABLE.get())
                .pattern("PMC").pattern("SSS").pattern("L L")
                .define('P', Items.PAPER).define('M', Items.MAP).define('C', ModItems.WAYSTONE_COMPASS.get()).define('S', Items.DARK_OAK_SLAB)
                .define('L', Items.STRIPPED_DARK_OAK_LOG)
                .unlockedBy("has_compass", has(ModItems.WAYSTONE_COMPASS.get()))
                .save(output, key("map_table"));
        // die Steckbrieftafel (2.3.2): drei Papiere auf Brettern, zwei Pfosten
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Bounty.WANTED_BOARD.get())
                .pattern("SPS").pattern("SWS").pattern("S S")
                .define('P', Items.PAPER).define('W', ItemTags.PLANKS).define('S', Items.STICK)
                .unlockedBy("has_paper", has(Items.PAPER))
                .save(output, key("wanted_board"));
    }

    /** Die Schneiderei (2.2): der Tisch und die drei Kleidungsstücke (aus Wolle, gefärbt wie Leder). */
    private void tailoring() {
        Item table = io.github.sirschrolli.kingdomsatwar.registry.Tailoring.TAILOR_TABLE.get().asItem();
        shaped(RecipeCategory.DECORATIONS, table)
                .pattern("SWT").pattern("PPP").pattern("L L")
                .define('S', Items.SHEARS).define('W', ItemTags.WOOL).define('T', Items.STRING).define('P', ItemTags.PLANKS).define('L', ItemTags.LOGS)
                .unlockedBy("has_wool", has(ItemTags.WOOL))
                .save(output, key("tailor_table"));
        Item hood = io.github.sirschrolli.kingdomsatwar.registry.Tailoring.get(io.github.sirschrolli.kingdomsatwar.tailoring.Garment.HOOD).get();
        Item tabard = io.github.sirschrolli.kingdomsatwar.registry.Tailoring.get(io.github.sirschrolli.kingdomsatwar.tailoring.Garment.TABARD).get();
        Item cloak = io.github.sirschrolli.kingdomsatwar.registry.Tailoring.get(io.github.sirschrolli.kingdomsatwar.tailoring.Garment.CLOAK).get();
        shaped(RecipeCategory.COMBAT, hood).pattern("WWW").pattern("W W")
                .define('W', ItemTags.WOOL).unlockedBy("has_wool", has(ItemTags.WOOL)).save(output, key("hood"));
        shaped(RecipeCategory.COMBAT, tabard).pattern("W W").pattern("WSW").pattern("WWW")
                .define('W', ItemTags.WOOL).define('S', Items.STRING).unlockedBy("has_wool", has(ItemTags.WOOL)).save(output, key("tabard"));
        shaped(RecipeCategory.COMBAT, cloak).pattern("SGS").pattern("WWW").pattern("WWW")
                .define('W', ItemTags.WOOL).define('S', Items.STRING).define('G', Items.GOLD_NUGGET)
                .unlockedBy("has_wool", has(ItemTags.WOOL)).save(output, key("cloak"));
        for (Item garment : new Item[] {hood, tabard, cloak}) {
            net.minecraft.data.recipes.CustomCraftingRecipeBuilder.customCrafting(RecipeCategory.MISC,
                            (common, book) -> new net.minecraft.world.item.crafting.DyeRecipe(common, book, Ingredient.of(garment), this.tag(ItemTags.DYES),
                                    new net.minecraft.world.item.ItemStackTemplate(garment)))
                    .unlockedBy(getHasName(garment), has(garment)).group("dyed_garment")
                    .save(output, key(getItemName(garment) + "_dyed"));
        }
    }

    /**
     * Die Glasbläserei (3.2.14): die Glasmacherpfeife (ein Eisenrohr mit hölzernem Mundstück) und der Glasbläsertisch – ein Ofen aus
     * Ziegeln unter einer Holzplatte, darauf Pfeife und Scheiben. Die Fenster selbst entstehen nur am Tisch.
     */
    /**
     * Die drei Kochstellen der großen Küche (1.0 Beta 9): der Küchenherd (ein Ofen in Bruchstein, unten das Holz), der Backofen (eine
     * Kuppel aus Bruchstein über einem Lagerfeuer) und das Schneidebrett (zwei Holzstufen, darauf ein Messer aus Eisen und Stock).
     * Seit 1.1 gibt es Essen nur noch hier – darum brauchen Herd und Backofen nichts, was man nicht am ersten Tag hat (vorher Eisen und
     * Ziegel). Die Gerichte selbst entstehen an den Kochstellen, nicht in der Werkbank.
     */
    private void kitchen() {
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.KITCHEN_STOVE.get())
                .pattern("CCC").pattern("CFC").pattern("LLL")
                .define('C', ItemTags.STONE_CRAFTING_MATERIALS).define('F', Items.FURNACE).define('L', ItemTags.LOGS)
                .unlockedBy("has_furnace", has(Items.FURNACE)).unlockedBy("has_meat", has(ItemTags.MEAT))
                .save(output, key("kitchen_stove"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.BAKE_OVEN.get())
                .pattern("CCC").pattern("CFC").pattern("CCC")
                .define('C', ItemTags.STONE_CRAFTING_MATERIALS).define('F', Items.CAMPFIRE)
                .unlockedBy("has_campfire", has(Items.CAMPFIRE)).unlockedBy("has_wheat", has(Items.WHEAT)).unlockedBy("has_potato", has(Items.POTATO))
                .save(output, key("bake_oven"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.CUTTING_BOARD.get())
                .pattern("IS").pattern("PP")
                .define('I', Items.IRON_INGOT).define('S', Items.STICK).define('P', ItemTags.WOODEN_SLABS)
                .unlockedBy("has_iron_ingot", has(Items.IRON_INGOT))
                .save(output, key("cutting_board"));
        this.castleKitchen();
    }

    /**
     * Die zwölf Tische der Burgküche (2.0): am Feuer ein Lagerfeuer in Stein mit etwas Eisen, die anderen aus Brettern und Stufen – jeder mit dem Ding, das man an ihm
     * sieht (Rost, Kessel, Ziegel, Mühlstein, Fass, Schraube, Kräuter). Dazu Holzkrug und Zinnkelch.
     */
    private void castleKitchen() {
        var campfire = has(Items.CAMPFIRE);
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.GRILL.get())
                .pattern("NNN").pattern("CFC").pattern("C C")
                .define('N', Items.IRON_NUGGET).define('C', ItemTags.STONE_CRAFTING_MATERIALS).define('F', Items.CAMPFIRE)
                .unlockedBy("has_campfire", campfire).unlockedBy("has_meat", has(ItemTags.MEAT))
                .save(output, key("grill"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.GREAT_CAULDRON.get())
                .pattern(" K ").pattern("LFL")
                .define('K', Items.CAULDRON).define('L', ItemTags.LOGS).define('F', Items.CAMPFIRE)
                .unlockedBy("has_cauldron", has(Items.CAULDRON))
                .save(output, key("great_cauldron"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.STONE_OVEN.get())
                .pattern(" B ").pattern("BFB").pattern("CCC")
                .define('B', Items.BRICKS).define('C', ItemTags.STONE_CRAFTING_MATERIALS).define('F', Items.CAMPFIRE)
                .unlockedBy("has_brick", has(Items.BRICK))
                .save(output, key("stone_oven"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.ROASTING_SPIT.get())
                .pattern("III").pattern("S S").pattern("CFC")
                .define('I', Items.IRON_INGOT).define('S', Items.STICK).define('C', ItemTags.STONE_CRAFTING_MATERIALS).define('F', Items.CAMPFIRE)
                .unlockedBy("has_campfire", campfire).unlockedBy("has_iron_ingot", has(Items.IRON_INGOT))
                .save(output, key("roasting_spit"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.DOUGH_TABLE.get())
                .pattern("SSS").pattern("PBP").pattern("P P")
                .define('S', ItemTags.WOODEN_SLABS).define('P', ItemTags.PLANKS).define('B', Items.BOWL)
                .unlockedBy("has_wheat", has(Items.WHEAT))
                .save(output, key("dough_table"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.HAND_MILL.get())
                .pattern(" T ").pattern("CCC").pattern("P P")
                .define('T', Items.STICK).define('C', ItemTags.STONE_CRAFTING_MATERIALS).define('P', ItemTags.PLANKS)
                .unlockedBy("has_wheat", has(Items.WHEAT)).unlockedBy("has_barley", has(ModItems.BARLEY.get()))
                .save(output, key("hand_mill"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.BUTTER_CHURN.get())
                .pattern(" T ").pattern("PIP").pattern("PPP")
                .define('T', Items.STICK).define('P', ItemTags.PLANKS).define('I', Items.IRON_INGOT)
                .unlockedBy("has_milk_bucket", has(Items.MILK_BUCKET))
                .save(output, key("butter_churn"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.FISH_TABLE.get())
                .pattern("CCC").pattern("PIP").pattern("P P")
                .define('C', ItemTags.STONE_CRAFTING_MATERIALS).define('P', ItemTags.PLANKS).define('I', Items.IRON_INGOT)
                .unlockedBy("has_fish", has(ItemTags.FISHES))
                .save(output, key("fish_table"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.CONFECTIONERY.get())
                .pattern("WWW").pattern("PZP").pattern("P P")
                .define('W', ItemTags.WOOL_CARPETS).define('P', ItemTags.PLANKS).define('Z', Items.SUGAR)
                .unlockedBy("has_sugar", has(Items.SUGAR))
                .save(output, key("confectionery"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.COOLING_BARREL.get())
                .pattern("EEE").pattern(" B ")
                .define('E', net.minecraft.world.item.crafting.Ingredient.of(Items.SNOWBALL, Items.ICE, Items.PACKED_ICE, Items.BLUE_ICE)).define('B', Items.BARREL)
                .unlockedBy("has_barrel", has(Items.BARREL))
                .save(output, key("cooling_barrel"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.JUICE_PRESS.get())
                .pattern("PIP").pattern("PBP").pattern("SSS")
                .define('P', ItemTags.PLANKS).define('I', Items.IRON_INGOT).define('B', Items.BOWL).define('S', ItemTags.WOODEN_SLABS)
                .unlockedBy("has_apple", has(Items.APPLE))
                .save(output, key("juice_press"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.HERB_TABLE.get())
                .pattern("HTH").pattern("SKS").pattern("P P")
                .define('H', net.minecraft.tags.BlockItemTags.SMALL_FLOWERS.item()).define('T', Items.STICK).define('K', Items.COPPER_INGOT)
                .define('S', ItemTags.WOODEN_SLABS).define('P', ItemTags.PLANKS)
                .unlockedBy("has_flower", has(net.minecraft.tags.BlockItemTags.SMALL_FLOWERS.item()))
                .save(output, key("herb_table"));
        // die Möbel
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.KITCHEN_COUNTER.get())
                .pattern("CCC").pattern("P P").pattern("PPP")
                .define('C', ItemTags.STONE_CRAFTING_MATERIALS).define('P', ItemTags.PLANKS)
                .unlockedBy("has_kitchen_stove", has(io.github.sirschrolli.kingdomsatwar.registry.Kitchen.KITCHEN_STOVE.get())).unlockedBy("has_chest", has(Items.CHEST))
                .save(output, key("kitchen_counter"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.WALL_CABINET.get())
                .pattern("PPP").pattern("P P").pattern("SSS")
                .define('S', ItemTags.WOODEN_SLABS).define('P', ItemTags.PLANKS)
                .unlockedBy("has_kitchen_counter", has(io.github.sirschrolli.kingdomsatwar.registry.Kitchen.KITCHEN_COUNTER.get()))
                .save(output, key("wall_cabinet"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.KITCHEN_SHELF.get(), 2)
                .pattern("SSS").pattern("T T").pattern("SSS")
                .define('S', ItemTags.WOODEN_SLABS).define('T', Items.STICK)
                .unlockedBy("has_kitchen_counter", has(io.github.sirschrolli.kingdomsatwar.registry.Kitchen.KITCHEN_COUNTER.get()))
                .save(output, key("kitchen_shelf"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.POT_RACK.get())
                .pattern("NIN").pattern("K K")
                .define('N', Items.IRON_NUGGET).define('I', Items.IRON_INGOT).define('K', Items.COPPER_INGOT)
                .unlockedBy("has_kitchen_counter", has(io.github.sirschrolli.kingdomsatwar.registry.Kitchen.KITCHEN_COUNTER.get()))
                .save(output, key("pot_rack"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.KITCHEN_SINK.get())
                .pattern("CEC").pattern("P P").pattern("PPP")
                .define('C', ItemTags.STONE_CRAFTING_MATERIALS).define('E', Items.BUCKET).define('P', ItemTags.PLANKS)
                .unlockedBy("has_kitchen_counter", has(io.github.sirschrolli.kingdomsatwar.registry.Kitchen.KITCHEN_COUNTER.get()))
                .save(output, key("kitchen_sink"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.ICE_CHEST.get())
                .pattern("EEE").pattern("NBN")
                .define('E', net.minecraft.world.item.crafting.Ingredient.of(Items.SNOWBALL, Items.ICE, Items.PACKED_ICE, Items.BLUE_ICE)).define('N', Items.IRON_NUGGET)
                .define('B', Items.CHEST)
                .unlockedBy("has_kitchen_counter", has(io.github.sirschrolli.kingdomsatwar.registry.Kitchen.KITCHEN_COUNTER.get()))
                .save(output, key("ice_chest"));
        // zum Tischdecken
        shapeless(RecipeCategory.MISC, io.github.sirschrolli.kingdomsatwar.registry.Provisions.WOODEN_PLATE.get(), 2)
                .requires(ItemTags.WOODEN_SLABS).requires(Items.STICK).requires(Items.IRON_NUGGET)
                .unlockedBy("has_oak_table", has(ModBlocks.OAK_TABLE.get()))
                .save(output, key("wooden_plate"));
        shapeless(RecipeCategory.MISC, io.github.sirschrolli.kingdomsatwar.registry.Provisions.PEWTER_PLATE.get(), 2)
                .requires(Items.IRON_INGOT).requires(Items.GOLD_NUGGET).requires(Items.STICK)
                .unlockedBy("has_oak_table", has(ModBlocks.OAK_TABLE.get()))
                .save(output, key("pewter_plate"));
        shaped(RecipeCategory.MISC, io.github.sirschrolli.kingdomsatwar.registry.Provisions.CANDLESTICK.get())
                .pattern("CCC").pattern("NGN").pattern(" G ")
                .define('C', Items.CANDLE).define('N', Items.GOLD_NUGGET).define('G', Items.COPPER_INGOT)
                .unlockedBy("has_candle", has(Items.CANDLE))
                .save(output, key("candlestick"));
        shapeless(RecipeCategory.MISC, io.github.sirschrolli.kingdomsatwar.registry.Provisions.WOODEN_MUG.get())
                .requires(Items.BOWL).requires(Items.STICK)
                .unlockedBy("has_bowl", has(Items.BOWL))
                .save(output, key("wooden_mug"));
        shaped(RecipeCategory.MISC, io.github.sirschrolli.kingdomsatwar.registry.Provisions.PEWTER_GOBLET.get(), 2)
                .pattern("N N").pattern(" K ").pattern(" N ")
                .define('N', Items.IRON_NUGGET).define('K', Items.COPPER_INGOT)
                .unlockedBy("has_copper_ingot", has(Items.COPPER_INGOT))
                .save(output, key("pewter_goblet"));
    }

    private void glassworks() {
        Item pipe = io.github.sirschrolli.kingdomsatwar.registry.Glassworks.GLASS_PIPE.get();
        shaped(RecipeCategory.TOOLS, pipe).pattern("  I").pattern(" I ").pattern("S  ")
                .define('I', Items.IRON_INGOT).define('S', Items.STICK)
                .unlockedBy("has_glass_pane", has(Items.GLASS_PANE))
                .save(output, key("glass_pipe"));
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Glassworks.GLASS_BENCH.get())
                .pattern("GPG").pattern("BFB").pattern("WWW")
                .define('G', Items.GLASS_PANE).define('P', pipe).define('B', Items.BRICKS).define('F', Items.FURNACE).define('W', ItemTags.PLANKS)
                .unlockedBy("has_glass_pipe", has(pipe))
                .save(output, key("glass_bench"));
    }

    /**
     * Die Fallen des Fallentempels (3.3.0), auch zum Selberbauen: Fallenplatte (Sandstein mit einer Druckplatte darunter), Pfeilwand
     * (Sandstein mit Pfeilen und Redstone), Bröckelplatten (Sandstein und Kies), Felsenfalle (Stein für den Felsen, ein Kolben) und
     * Pendelbeil (eine Eisenklinge an einer Kette).
     */
    private void templeTraps() {
        Item redstone = Items.REDSTONE;
        shapeless(RecipeCategory.REDSTONE, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.TRAP_PLATE.get(), 2)
                .requires(net.minecraft.world.level.block.Blocks.SMOOTH_SANDSTONE, 2).requires(Items.STONE_PRESSURE_PLATE)
                .unlockedBy(getHasName(Items.STONE_PRESSURE_PLATE), has(Items.STONE_PRESSURE_PLATE))
                .save(output, key("trap_plate"));
        shaped(RecipeCategory.REDSTONE, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.DART_WALL.get())
                .pattern("CCC").pattern("ARA").pattern("CCC")
                .define('C', net.minecraft.world.level.block.Blocks.CUT_SANDSTONE).define('A', Items.ARROW).define('R', redstone)
                .unlockedBy(getHasName(Items.ARROW), has(Items.ARROW))
                .save(output, key("dart_wall"));
        shapeless(RecipeCategory.REDSTONE, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.BRITTLE_TILE.get(), 4)
                .requires(net.minecraft.world.level.block.Blocks.SMOOTH_SANDSTONE, 4).requires(net.minecraft.world.level.block.Blocks.GRAVEL)
                .unlockedBy(getHasName(net.minecraft.world.level.block.Blocks.GRAVEL), has(net.minecraft.world.level.block.Blocks.GRAVEL))
                .save(output, key("brittle_tile"));
        shaped(RecipeCategory.REDSTONE, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.BOULDER_TRAP.get())
                .pattern("CCC").pattern("SPS").pattern("SSS")
                .define('C', net.minecraft.world.level.block.Blocks.CUT_SANDSTONE).define('S', net.minecraft.world.level.block.Blocks.COBBLESTONE)
                .define('P', Items.PISTON)
                .unlockedBy(getHasName(Items.PISTON), has(Items.PISTON))
                .save(output, key("boulder_trap"));
        shaped(RecipeCategory.REDSTONE, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.PENDULUM.get())
                .pattern("CCC").pattern(" H ").pattern("III")
                .define('C', net.minecraft.world.level.block.Blocks.CUT_SANDSTONE).define('H', Items.IRON_CHAIN).define('I', Items.IRON_INGOT)
                .unlockedBy(getHasName(Items.IRON_CHAIN), has(Items.IRON_CHAIN))
                .save(output, key("pendulum"));
        // seit 3.3.3: Treibsand – vier Sand mit einem Eimer Wasser verrührt (der Eimer bleibt)
        shapeless(RecipeCategory.BUILDING_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.QUICKSAND.get(), 4)
                .requires(net.minecraft.world.level.block.Blocks.SAND, 4).requires(Items.WATER_BUCKET)
                .unlockedBy(getHasName(net.minecraft.world.level.block.Blocks.SAND), has(net.minecraft.world.level.block.Blocks.SAND))
                .save(output, key("quicksand"));
        // seit 3.3.7: Morast – vier Schlamm mit einem Eimer Wasser verrührt (der Eimer bleibt)
        shapeless(RecipeCategory.BUILDING_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.QUAGMIRE.get(), 4)
                .requires(net.minecraft.world.level.block.Blocks.MUD, 4).requires(Items.WATER_BUCKET)
                .unlockedBy(getHasName(net.minecraft.world.level.block.Blocks.MUD), has(net.minecraft.world.level.block.Blocks.MUD))
                .save(output, key("quagmire"));
        // seit 3.3.9: die Krone der alten Könige – ihre vier Bruchstücke (aus den Ausgrabungen) wieder zusammengefügt
        Item circlet = io.github.sirschrolli.kingdomsatwar.registry.Archaeology.CROWN_CIRCLET.get();
        shapeless(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Archaeology.ANCIENT_CROWN.get())
                .requires(circlet).requires(io.github.sirschrolli.kingdomsatwar.registry.Archaeology.CROWN_SPIKE.get())
                .requires(io.github.sirschrolli.kingdomsatwar.registry.Archaeology.CROWN_GEM.get())
                .requires(io.github.sirschrolli.kingdomsatwar.registry.Archaeology.CROWN_LILY.get())
                .unlockedBy(getHasName(circlet), has(circlet))
                .save(output, key("ancient_crown"));
        // seit 3.3.4: Seide – neun Fäden zu einem Seidenblock (und zurück); ein Kokon aus zwei Seidenblöcken um einen Knochen
        Item silk = io.github.sirschrolli.kingdomsatwar.registry.NestGear.SILK_BLOCK.get().asItem();
        shaped(RecipeCategory.BUILDING_BLOCKS, silk)
                .pattern("SSS").pattern("SSS").pattern("SSS")
                .define('S', Items.STRING)
                .unlockedBy(getHasName(Items.STRING), has(Items.STRING))
                .save(output, key("silk_block"));
        shapeless(RecipeCategory.MISC, Items.STRING, 9)
                .requires(silk)
                .unlockedBy(getHasName(silk), has(silk))
                .save(output, key("string_from_silk_block"));
        // der Münzhaufen der wilden Drachen (2.0), zum Selberbauen
        shapeless(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.DragonWilds.COIN_PILE.get(), 4)
                .requires(Items.GOLD_NUGGET, 8).requires(ModItems.BRONZE_COIN.get())
                .unlockedBy(getHasName(ModItems.BRONZE_COIN.get()), has(ModItems.BRONZE_COIN.get()))
                .save(output, key("coin_pile"));
        shapeless(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.NestGear.SILK_COCOON.get())
                .requires(silk, 2).requires(Items.BONE)
                .unlockedBy(getHasName(silk), has(silk))
                .save(output, key("silk_cocoon"));
    }

    /** Räucherei und Vorrat (2.2): Räucherkammer, Einmachglas und was man darin einlegt. */
    private void pantry(Item garlic) {
        Item jar = io.github.sirschrolli.kingdomsatwar.registry.Pantry.GLASS_JAR.get();
        Item vinegar = io.github.sirschrolli.kingdomsatwar.registry.Pantry.VINEGAR.get();
        shaped(RecipeCategory.DECORATIONS, io.github.sirschrolli.kingdomsatwar.registry.Pantry.SMOKEHOUSE.get())
                .pattern("SSS").pattern("PIP").pattern("P P")
                .define('S', ItemTags.WOODEN_SLABS).define('P', ItemTags.PLANKS).define('I', Items.IRON_BARS)
                .unlockedBy("has_campfire", has(Items.CAMPFIRE))
                .save(output, key("smokehouse"));
        shaped(RecipeCategory.MISC, jar, 4)
                .pattern(" N ").pattern("G G").pattern("GGG")
                .define('N', Items.IRON_NUGGET).define('G', Items.GLASS)
                .unlockedBy("has_glass", has(Items.GLASS))
                .save(output, key("glass_jar"));
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Pantry.SAUERKRAUT.get())
                .requires(jar).requires(ModItems.CABBAGE.get(), 3).requires(io.github.sirschrolli.kingdomsatwar.registry.Minerals.SALT.get())
                .unlockedBy(getHasName(jar), has(jar)).save(output, key("sauerkraut"));
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Pantry.PICKLED_BEETS.get())
                .requires(jar).requires(Items.BEETROOT, 3).requires(vinegar)
                .unlockedBy(getHasName(vinegar), has(vinegar)).save(output, key("pickled_beets"));
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Pantry.PICKLED_ONIONS.get())
                .requires(jar).requires(ModItems.ONION.get(), 3).requires(vinegar)
                .unlockedBy(getHasName(vinegar), has(vinegar)).save(output, key("pickled_onions"));
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Pantry.PICKLED_GARLIC.get())
                .requires(jar).requires(garlic, 3).requires(vinegar)
                .unlockedBy(getHasName(vinegar), has(vinegar)).save(output, key("pickled_garlic"));
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Pantry.APPLE_SAUCE.get())
                .requires(jar).requires(Items.APPLE, 3).requires(Items.SUGAR)
                .unlockedBy(getHasName(jar), has(jar)).save(output, key("apple_sauce"));
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Pantry.PRESERVED_BERRIES.get())
                .requires(jar).requires(Items.SWEET_BERRIES, 4).requires(Items.SUGAR)
                .unlockedBy(getHasName(jar), has(jar)).save(output, key("preserved_berries"));
        shapeless(RecipeCategory.FOOD, io.github.sirschrolli.kingdomsatwar.registry.Pantry.ROLLMOPS.get())
                .requires(jar).requires(Items.COD, 2).requires(ModItems.ONION.get()).requires(vinegar)
                .unlockedBy(getHasName(vinegar), has(vinegar)).save(output, key("rollmops"));
    }

    // =====================================================================================
    // Hilfsmethoden
    // =====================================================================================

    private static ResourceKey<Recipe<?>> key(String name) {
        return ResourceKey.create(Registries.RECIPE, KingdomsAtWar.id(name));
    }

    private void save(RecipeBuilder builder, String name) {
        builder.save(output, key(name));
    }

    private void stonecut(ItemLike result, int count, ItemLike... sources) {
        for (ItemLike source : sources) {
            SingleItemRecipeBuilder.stonecutting(Ingredient.of(source), RecipeCategory.BUILDING_BLOCKS, result, count)
                    .unlockedBy(getHasName(source), has(source))
                    .save(output, key(getItemName(result) + "_from_" + getItemName(source) + "_stonecutting"));
        }
    }

    private void cycle(ItemLike from, ItemLike to, String name) {
        shapeless(RecipeCategory.BUILDING_BLOCKS, to)
                .requires(from)
                .unlockedBy(getHasName(from), has(from))
                .save(output, key(name));
    }

    private void smeltOre(ItemLike result, float experience, ItemLike... ores) {
        List<ItemLike> list = List.of(ores);
        for (ItemLike ore : list) {
            save(SimpleCookingRecipeBuilder.smelting(Ingredient.of(ore), RecipeCategory.MISC, CookingBookCategory.MISC,
                            result, experience, 200)
                    .group(getItemName(result))
                    .unlockedBy(getHasName(ore), has(ore)),
                    getItemName(result) + "_from_smelting_" + getItemName(ore));
            save(SimpleCookingRecipeBuilder.blasting(Ingredient.of(ore), RecipeCategory.MISC, CookingBookCategory.MISC,
                            result, experience, 100)
                    .group(getItemName(result))
                    .unlockedBy(getHasName(ore), has(ore)),
                    getItemName(result) + "_from_blasting_" + getItemName(ore));
        }
    }

    /** Die Erze von 2.0: Schmelzen, Blöcke, Mithrilwerkzeuge und die Speisen mit Salz. */
    private void minerals() {
        Item mithril = io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_INGOT.get();
        smeltOre(mithril, 1.0f, io.github.sirschrolli.kingdomsatwar.registry.Minerals.RAW_MITHRIL.get(),
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_ORE.get(), io.github.sirschrolli.kingdomsatwar.registry.Minerals.DEEPSLATE_MITHRIL_ORE.get());
        storage(mithril, io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_BLOCK.get());
        Item nugget = io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_NUGGET.get();
        shaped(RecipeCategory.MISC, mithril).pattern("###").pattern("###").pattern("###").define('#', nugget)
                .unlockedBy(getHasName(nugget), has(nugget)).save(output, key("mithril_ingot_from_nuggets"));
        shapeless(RecipeCategory.MISC, nugget, 9).requires(mithril).unlockedBy(getHasName(mithril), has(mithril))
                .save(output, key("mithril_nugget"));
        tools(mithril, io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_SWORD.get(),
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_PICKAXE.get(), io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_AXE.get(),
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_SHOVEL.get(), io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_HOE.get());
        Item salt = io.github.sirschrolli.kingdomsatwar.registry.Minerals.SALT.get();
        smeltOre(salt, 0.2f, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROCK_SALT_ORE.get(),
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.DEEPSLATE_ROCK_SALT_ORE.get());
        storage(salt, io.github.sirschrolli.kingdomsatwar.registry.Minerals.SALT_BLOCK.get());
        Item rose = io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ.get();
        smeltOre(rose, 1.0f, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ_ORE.get());
        storage(rose, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ_BLOCK.get());
        Item seaSilver = io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_INGOT.get();
        smeltOre(seaSilver, 1.0f, io.github.sirschrolli.kingdomsatwar.registry.Minerals.RAW_SEA_SILVER.get(),
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_ORE.get(),
                io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks.DEEP_SEA_SILVER_ORE.get());
        storage(seaSilver, io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_BLOCK.get());
        Item chaosIron = io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_INGOT.get();
        smeltOre(chaosIron, 1.5f, io.github.sirschrolli.kingdomsatwar.registry.Minerals.RAW_CHAOS_IRON.get(),
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_ORE.get());
        storage(chaosIron, io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_BLOCK.get());
        // die Speisen mit Salz
        Item fish = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SALTED_FISH.get();
        shapeless(RecipeCategory.FOOD, fish).requires(Items.COD).requires(salt).unlockedBy(getHasName(salt), has(salt))
                .save(output, key("salted_fish"));
        shapeless(RecipeCategory.FOOD, fish).requires(Items.SALMON).requires(salt).unlockedBy(getHasName(salt), has(salt))
                .save(output, key("salted_fish_from_salmon"));
        Item meat = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.CURED_MEAT.get();
        shapeless(RecipeCategory.FOOD, meat).requires(Items.BEEF).requires(salt).unlockedBy(getHasName(salt), has(salt))
                .save(output, key("cured_meat"));
        shapeless(RecipeCategory.FOOD, meat).requires(Items.PORKCHOP).requires(salt).unlockedBy(getHasName(salt), has(salt))
                .save(output, key("cured_meat_from_porkchop"));
        Item potatoes = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SALTED_POTATOES.get();
        shapeless(RecipeCategory.FOOD, potatoes).requires(Items.BAKED_POTATO).requires(Items.BAKED_POTATO).requires(salt).requires(Items.BOWL)
                .unlockedBy(getHasName(salt), has(salt)).save(output, key("salted_potatoes"));
    }

    /**
     * Der Rucksack: verstärktes Leder (Leder, Faden, Eisen), dann der Rucksack (verstärktes Leder, Mithril, Truhe); die
     * Erweiterung braucht Seesilber aus dem Urmeer und Chaoseisen aus dem Abgrund, der große Rucksack entsteht am Schmiedetisch
     * (der Inhalt bleibt erhalten).
     */
    private void backpacks() {
        Item leather = io.github.sirschrolli.kingdomsatwar.registry.Backpacks.REINFORCED_LEATHER.get();
        Item backpack = io.github.sirschrolli.kingdomsatwar.registry.Backpacks.BACKPACK.get();
        Item upgrade = io.github.sirschrolli.kingdomsatwar.registry.Backpacks.BACKPACK_UPGRADE.get();
        Item mithril = io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_INGOT.get();
        Item seaSilver = io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_INGOT.get();
        Item chaosIron = io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_INGOT.get();
        shaped(RecipeCategory.MISC, leather, 2)
                .pattern("SLS")
                .pattern("LIL")
                .pattern("SLS")
                .define('S', Items.STRING)
                .define('L', Items.LEATHER)
                .define('I', Items.IRON_INGOT)
                .unlockedBy(getHasName(Items.LEATHER), has(Items.LEATHER))
                .save(output, key("reinforced_leather"));
        shaped(RecipeCategory.TOOLS, backpack)
                .pattern("RMR")
                .pattern("RCR")
                .pattern("RMR")
                .define('R', leather)
                .define('M', mithril)
                .define('C', Items.CHEST)
                .unlockedBy(getHasName(leather), has(leather))
                .save(output, key("backpack"));
        shaped(RecipeCategory.MISC, upgrade)
                .pattern("SXS")
                .pattern("XRX")
                .pattern("SXS")
                .define('S', seaSilver)
                .define('X', chaosIron)
                .define('R', leather)
                .unlockedBy(getHasName(chaosIron), has(chaosIron))
                .save(output, key("backpack_upgrade"));
        SmithingTransformRecipeBuilder.smithing(Ingredient.of(upgrade), Ingredient.of(backpack), Ingredient.of(leather), RecipeCategory.TOOLS,
                        io.github.sirschrolli.kingdomsatwar.registry.Backpacks.LARGE_BACKPACK.get())
                .unlocks(getHasName(upgrade), has(upgrade))
                .save(output, key("large_backpack_smithing"));
    }

    /**
     * Das Zubehör (2.0): Ringe (drei Barren als Reif, oben der Stein), Amulette (zwei Ketten, eine Fassung, der Anhänger),
     * Armreife (fünf Barren und ein Stein) und Gürtel (verstärktes Leder, eine Schnalle, das Zeichen) – mit Stoffen aus allen
     * Welten: Feueropal und Glutwurmschuppen aus dem Nether, Phasit und Enderperlen aus dem End, Rosenquarz und Mondstein aus
     * dem Feenreich, Dämmerquarz, Nachtstahl und Mondsilber aus der Schattenwelt, Himmelseisen aus der Leere, Chaoseisen und
     * Chronit aus dem Abgrund, Aquamarin, Seesilber und Perlen aus dem Urmeer.
     */
    private void accessories() {
        java.util.function.Function<io.github.sirschrolli.kingdomsatwar.accessory.Accessory, Item> of =
                a -> io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems.get(a);
        Item mithril = io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_INGOT.get();
        Item seaSilver = io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_INGOT.get();
        Item chaosIron = io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_INGOT.get();
        Item roseQuartz = io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ.get();
        Item nightsteel = io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.NIGHTSTEEL_INGOT.get();
        Item moonsilver = io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.MOONSILVER_INGOT.get();
        Item skyIron = io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_INGOT.get();
        Item pearl = io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.PEARL.get();
        Item leather = io.github.sirschrolli.kingdomsatwar.registry.Backpacks.REINFORCED_LEATHER.get();
        // Ringe
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.STRENGTH_RING),
                io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL.get(), Items.GOLD_INGOT);
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.LIFE_RING), roseQuartz, Items.GOLD_INGOT);
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.SWIFTNESS_RING),
                io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT.get(), mithril);
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.WARDING_RING), Items.DIAMOND, Items.IRON_INGOT);
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.MINER_RING),
                io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL.get(), Items.IRON_INGOT);
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.FORTUNE_RING), Items.EMERALD, Items.GOLD_INGOT);
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.REACH_RING), Items.ENDER_PEARL, skyIron);
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.VAMPIRE_RING),
                io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ.get(), nightsteel);
        // Amulette
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.EMBER_AMULET),
                io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.EMBER_SCALE.get(), Items.GOLD_INGOT);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.TIDE_AMULET),
                io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE.get(), seaSilver);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.MOON_AMULET),
                io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.MOONSTONE.get(), moonsilver);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.HEART_AMULET), Items.GLISTERING_MELON_SLICE, Items.GOLD_INGOT);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.SUMMIT_AMULET), Items.AMETHYST_SHARD, Items.GOLD_INGOT);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.FEATHER_AMULET), Items.FEATHER, Items.GOLD_INGOT);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.CHAOS_AMULET),
                io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT.get(), chaosIron);
        // das Blutmondamulett (2.4.0): vier Splitter um einen Goldbarren, an einer Kette
        Item bloodMoonAmulet = of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.BLOOD_MOON_AMULET);
        Item shard = io.github.sirschrolli.kingdomsatwar.registry.Sky.BLOOD_MOON_SHARD.get();
        shaped(RecipeCategory.TOOLS, bloodMoonAmulet)
                .pattern("KSK")
                .pattern("SGS")
                .pattern(" S ")
                .define('K', Items.IRON_CHAIN)
                .define('S', shard)
                .define('G', Items.GOLD_INGOT)
                .unlockedBy(getHasName(shard), has(shard))
                .save(output, key(getItemName(bloodMoonAmulet)));
        // Armreife
        bracelet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.FORCE_BRACELET), Items.COPPER_BLOCK.weathering().unaffected(), Items.IRON_INGOT, null);
        bracelet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.STEADFAST_BRACELET), Items.OBSIDIAN, Items.IRON_INGOT, null);
        bracelet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.BULWARK_BRACELET), Items.DIAMOND, mithril, null);
        bracelet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.QUICK_BRACELET), pearl, seaSilver, null);
        bracelet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.MAGNET_BRACELET), Items.LODESTONE, Items.IRON_INGOT, null);
        bracelet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.THORN_BRACELET), Items.EMERALD, moonsilver, Items.CACTUS);
        // Gürtel
        belt(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.TRAVELER_BELT), Items.MAP, Items.IRON_INGOT, leather);
        belt(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.POWER_BELT), Items.BLAZE_ROD, Items.GOLD_INGOT, leather);
        belt(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.LEAPER_BELT), Items.SLIME_BALL, Items.GOLD_INGOT, leather);
        belt(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.SWIMMER_BELT), pearl, seaSilver, leather);
        belt(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.VITALITY_BELT), Items.GOLDEN_APPLE, Items.GOLD_INGOT, leather);
        jewelry(of, mithril, seaSilver, chaosIron, nightsteel, moonsilver, skyIron, leather);
    }

    /**
     * Das neue Zubehör von der Werkbank (1.0 Beta 11): je Welt ein Ring, ein Amulett, ein Armreif und ein Gürtel aus ihren Erzen und
     * Funden, dazu Meteorring und Meteoramulett aus Meteoreisen. (Die Funde aus den Truhen, die Beute der Bosse und die Ware des Händlers
     * haben kein Rezept.)
     */
    private void jewelry(java.util.function.Function<io.github.sirschrolli.kingdomsatwar.accessory.Accessory, Item> of, Item mithril, Item seaSilver,
            Item chaosIron, Item nightsteel, Item moonsilver, Item skyIron, Item leather) {
        Item gold = Items.GOLD_INGOT;
        Item rawMeteor = io.github.sirschrolli.kingdomsatwar.registry.Sky.RAW_METEORIC_IRON.get();
        Item meteor = io.github.sirschrolli.kingdomsatwar.registry.Sky.METEORIC_IRON_INGOT.get();
        Item voidShard = io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get();
        Item chronit = io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT.get();
        Item faeDust = io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_DUST.get();
        // Meteoreisen
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.METEOR_RING), rawMeteor, meteor);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.METEOR_AMULET), rawMeteor, meteor);
        // Oberwelt
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.HEWER_RING), Items.REDSTONE, Items.COPPER_INGOT);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.FENCER_AMULET), Items.FLINT, ModItems.STEEL_INGOT.get());
        bracelet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.HUNTER_BRACELET), Items.RABBIT_FOOT, Items.IRON_INGOT, null);
        belt(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.RANGER_BELT), ModItems.WAYSTONE_COMPASS.get(), Items.IRON_INGOT, leather);
        // Nether
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.CINDER_RING), Items.BLAZE_POWDER, gold);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.GHAST_AMULET), Items.GHAST_TEAR, gold);
        bracelet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.MAGMA_BRACELET), Items.MAGMA_CREAM, gold, null);
        belt(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.STRIDER_BELT), Items.WARPED_FUNGUS, gold, leather);
        // End
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.SHULKER_RING), Items.SHULKER_SHELL, gold);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.ENDER_AMULET), Items.ENDER_EYE, mithril);
        bracelet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.PHASIT_BRACELET),
                io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT.get(), mithril, null);
        belt(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.HOVER_BELT), Items.POPPED_CHORUS_FRUIT, gold, leather);
        // Feenreich
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.DEW_RING), faeDust, gold);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.MOTH_AMULET),
                io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.MOTH_SILK.get().asItem(), gold);
        bracelet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.ROSE_QUARTZ_BRACELET),
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ.get(), gold, null);
        belt(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.PIXIE_BELT), faeDust, gold, leather);
        // Schattenwelt
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.DUSK_RING),
                io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.NIGHT_CRYSTAL_SHARD.get(), moonsilver);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.UMBRA_AMULET),
                io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.SHADOW_ESSENCE.get(), nightsteel);
        bracelet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.SOUL_BRACELET),
                io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.SOUL_CRYSTAL.get(), moonsilver, null);
        belt(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.NIGHTSTEEL_BELT),
                io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ.get(), nightsteel, leather);
        // Leere
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.SKY_IRON_RING), voidShard, skyIron);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.VOID_AMULET), voidShard, skyIron);
        // (der Stein sitzt unten: andersherum wäre es der Helm der Sternwandler)
        shaped(RecipeCategory.TOOLS, of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.COMET_BRACELET))
                .pattern("B B")
                .pattern("BGB")
                .define('G', voidShard)
                .define('B', skyIron)
                .unlockedBy(getHasName(voidShard), has(voidShard))
                .save(output, key("comet_bracelet"));
        belt(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.ORBIT_BELT), voidShard, skyIron, leather);
        // Abgrund
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.CHAOS_RING), chronit, chaosIron);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.HOURGLASS_AMULET), Items.CLOCK, chaosIron);
        bracelet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.RIFT_BRACELET),
                io.github.sirschrolli.kingdomsatwar.registry.AnniBlocks.GLITCH_SHARD.get(), chaosIron, null);
        belt(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.CHRONIT_BELT), chronit, chaosIron, leather);
        // Urmeer
        ring(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.CORAL_RING), Items.BRAIN_CORAL, seaSilver);
        amulet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.NAUTILUS_AMULET), Items.NAUTILUS_SHELL, seaSilver);
        bracelet(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.PEARL_BRACELET),
                io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.PEARL.get(), gold, null);
        belt(of.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.CRAB_BELT),
                io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.CRAB_CLAW.get(), seaSilver, leather);
    }

    /** Ring: oben der Stein, darunter drei Barren als Reif. */
    private void ring(Item ring, Item gem, Item band) {
        shaped(RecipeCategory.TOOLS, ring)
                .pattern(" G ")
                .pattern("B B")
                .pattern(" B ")
                .define('G', gem)
                .define('B', band)
                .unlockedBy(getHasName(gem), has(gem))
                .save(output, key(getItemName(ring)));
    }

    /** Amulett: zwei Ketten, die Fassung, darunter der Anhänger. */
    private void amulet(Item amulet, Item pendant, Item setting) {
        shaped(RecipeCategory.TOOLS, amulet)
                .pattern("K K")
                .pattern(" S ")
                .pattern(" G ")
                .define('K', Items.IRON_CHAIN)
                .define('S', setting)
                .define('G', pendant)
                .unlockedBy(getHasName(pendant), has(pendant))
                .save(output, key(getItemName(amulet)));
    }

    /** Armreif: fünf Barren im Bogen, oben der Stein (beim Dornenreif unten ein Kaktus). */
    private void bracelet(Item bracelet, Item gem, Item band, @org.jspecify.annotations.Nullable Item extra) {
        var recipe = shaped(RecipeCategory.TOOLS, bracelet)
                .pattern("BGB")
                .pattern(extra == null ? "B B" : "BXB")
                .define('G', gem)
                .define('B', band);
        if (extra != null) {
            recipe.define('X', extra);
        }
        recipe.unlockedBy(getHasName(gem), has(gem)).save(output, key(getItemName(bracelet)));
    }

    /** Gürtel: verstärktes Leder links und rechts der Schnalle, darunter das Zeichen. */
    private void belt(Item belt, Item emblem, Item buckle, Item leather) {
        shaped(RecipeCategory.TOOLS, belt)
                .pattern("LBL")
                .pattern(" G ")
                .define('L', leather)
                .define('B', buckle)
                .define('G', emblem)
                .unlockedBy(getHasName(leather), has(leather))
                .save(output, key(getItemName(belt)));
    }

    private void storage(ItemLike item, ItemLike block) {
        shaped(RecipeCategory.BUILDING_BLOCKS, block)
                .pattern("###")
                .pattern("###")
                .pattern("###")
                .define('#', item)
                .unlockedBy(getHasName(item), has(item))
                .save(output, key(getItemName(block)));
        shapeless(RecipeCategory.MISC, item, 9)
                .requires(block)
                .unlockedBy(getHasName(block), has(block))
                .save(output, key(getItemName(item) + "_from_" + getItemName(block)));
    }
}
