package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowItems;
import io.github.sirschrolli.kingdomsatwar.registry.StoneChains;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.advancements.predicates.StatePropertiesPredicate;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.AlternativesEntry;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.level.storage.loot.predicates.BonusLevelTableCondition;
import net.minecraft.world.level.storage.loot.predicates.MatchBlock;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Loot-Tables aller Blöcke: was beim Abbauen fallen gelassen wird.
 */
public class ModBlockLootProvider extends BlockLootSubProvider {
    public ModBlockLootProvider(LootTableSubProvider.Context context) {
        // Dracheneier fallen auch nach einer Explosion immer als Gegenstand heraus (wie das Vanilla-Drachenei).
        super(explosionResistantItems(), FeatureFlags.REGISTRY.allFlags(), context);
    }

    private static Set<Item> explosionResistantItems() {
        return ModBlocks.allDragonEggs().stream()
                .map(egg -> egg.get().asItem())
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    protected void generate() {
        // die Erze von 2.0
        ore(io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.RAW_MITHRIL.get());
        ore(io.github.sirschrolli.kingdomsatwar.registry.Minerals.DEEPSLATE_MITHRIL_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.RAW_MITHRIL.get());
        for (var saltOre : java.util.List.of(io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROCK_SALT_ORE,
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.DEEPSLATE_ROCK_SALT_ORE)) {
            add(saltOre.get(), block -> createSilkTouchDispatchTable(block,
                    (net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer.Builder<?>) applyExplosionDecay(block,
                            LootItem.lootTableItem(io.github.sirschrolli.kingdomsatwar.registry.Minerals.SALT.get())
                                    .apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4)))
                                    .apply(ApplyBonusCount.addOreBonusCount(this.enchantments.getOrThrow(Enchantments.FORTUNE))))));
        }
        ore(io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ.get());
        ore(io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.RAW_SEA_SILVER.get());
        ore(io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.RAW_CHAOS_IRON.get());
        for (var storage : java.util.List.of(io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_BLOCK,
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.SALT_BLOCK, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ_BLOCK,
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_BLOCK, io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_BLOCK)) {
            dropSelf(storage.get());
        }
        // Baublöcke
        for (BuildingSet set : ModBlocks.BUILDING_SETS) {
            dropSelf(set.base().get());
            dropSelf(set.stairs().get());
            add(set.slab().get(), this::createSlabItemTable);
            if (set.wall() != null) {
                dropSelf(set.wall().get());
            }
        }
        dropSelf(ModBlocks.STONE_PILLAR.get());
        // Herz- und Manakristalle in den Höhlen geben den Kristall zum Aufnehmen
        dropOther(ModBlocks.HEART_CRYSTAL_FORMATION.get(), ModItems.HEART_CRYSTAL.get());
        dropOther(ModBlocks.MANA_CRYSTAL_FORMATION.get(), ModItems.MANA_CRYSTAL.get());
        dropSelf(ModBlocks.TIMBER_BEAM.get());
        dropSelf(ModBlocks.TIMBER_FRAME.get());
        dropSelf(ModBlocks.TIMBER_FRAME_DIAGONAL.get());
        dropSelf(ModBlocks.TIMBER_FRAME_CROSS.get());
        dropSelf(ModBlocks.DARK_TIMBER_FRAME.get());
        dropSelf(ModBlocks.DARK_TIMBER_FRAME_DIAGONAL.get());
        dropSelf(ModBlocks.DARK_TIMBER_FRAME_CROSS.get());
        dropSelf(ModBlocks.RECRUITMENT_TABLE.get());
        dropSelf(ModBlocks.MAGIC_TABLE.get());
        add(ModBlocks.WAYSTONE.get(), this::createNameableBlockEntityTable);
        add(ModBlocks.TOWN_BANNER.get(), this::createDoorTable);
        // die Söldnertafel hat keinen Gegenstand: abgebaut bleiben Stöcke und ein paar Anschläge
        add(ModBlocks.MERCENARY_BOARD.get(), block -> LootTable.lootTable()
                .withPool(applyExplosionCondition(block, LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(net.minecraft.world.item.Items.STICK)
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.exactly(3))))))
                .withPool(applyExplosionCondition(block, LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(net.minecraft.world.item.Items.PAPER)
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 3)))))));

        // Aschelande (eine Ascheschicht gibt so viele Schichten zurück, wie sie hoch ist)
        for (DeferredBlock<? extends Block> block : java.util.List.of(ModBlocks.ASH_BLOCK, ModBlocks.CINDER_SOIL,
                ModBlocks.GLOWING_VOLCANIC_ROCK, ModBlocks.CHARRED_LOG, ModBlocks.EMBER_VENT)) {
            dropSelf(block.get());
        }
        layers(ModBlocks.ASH_LAYER.get());

        // Schattenwelt
        for (DeferredBlock<? extends Block> block : java.util.List.of(ShadowBlocks.CRACKED_SHADOW_STONE_BRICKS,
                ShadowBlocks.CHISELED_SHADOW_STONE, ShadowBlocks.DEEP_SHADOW_STONE, ShadowBlocks.SHADOW_SOIL, ShadowBlocks.SHADOW_SAND,
                ShadowBlocks.ASH_SNOW_BLOCK, ShadowBlocks.SHADOW_LOG, ShadowBlocks.SHADOW_WOOD, ShadowBlocks.STRIPPED_SHADOW_LOG,
                ShadowBlocks.STRIPPED_SHADOW_WOOD, ShadowBlocks.NIGHT_CRYSTAL, ShadowBlocks.GLIMMER_MOSS, ShadowBlocks.GHOSTCAP)) {
            dropSelf(block.get());
        }
        layers(ShadowBlocks.ASH_SNOW.get());
        // der Münzhaufen (2.0): mit Behutsamkeit Lage für Lage, sonst findet man darin ab und zu ein Goldklümpchen, selten eine Münze
        Block pile = io.github.sirschrolli.kingdomsatwar.registry.DragonWilds.COIN_PILE.get();
        add(pile, LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).when(this.hasSilkTouch())
                        .add(AlternativesEntry.alternatives(SnowLayerBlock.LAYERS.getPossibleValues(), layers -> LootItem.lootTableItem(pile)
                                .when(MatchBlock.blockMatches(this.blocks, pile, StatePropertiesPredicate.Builder.properties().hasProperty(SnowLayerBlock.LAYERS, layers.intValue())))
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.exactly(layers))))))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).when(this.doesNotHaveSilkTouch())
                        .when(net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition.randomChance(0.34f))
                        .add(LootItem.lootTableItem(net.minecraft.world.item.Items.GOLD_NUGGET).setWeight(3))
                        .add(LootItem.lootTableItem(io.github.sirschrolli.kingdomsatwar.registry.ModItems.BRONZE_COIN.get()).setWeight(1))));
        add(ShadowBlocks.SHADOW_GRASS.get(), block -> createSingleItemTableWithSilkTouch(block, ShadowBlocks.SHADOW_SOIL.get()));
        add(ShadowBlocks.SHADOW_LEAVES.get(), block -> createLeavesDrops(block, ShadowBlocks.SHADOW_SAPLING.get(), NORMAL_LEAVES_SAPLING_CHANCES));
        // Schätze der Schattenwelt
        ore(ShadowBlocks.MOONSILVER_ORE, ShadowItems.RAW_MOONSILVER.get());
        ore(ShadowBlocks.DEEP_MOONSILVER_ORE, ShadowItems.RAW_MOONSILVER.get());
        ore(ShadowBlocks.NIGHTSTEEL_ORE, ShadowItems.RAW_NIGHTSTEEL.get());
        ore(ShadowBlocks.DEEP_NIGHTSTEEL_ORE, ShadowItems.RAW_NIGHTSTEEL.get());
        ore(ShadowBlocks.SOUL_CRYSTAL_ORE, ShadowItems.SOUL_CRYSTAL.get());
        ore(io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ_ORE, io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ.get());
        ore(io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DEEP_DUSK_QUARTZ_ORE, io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ_BLOCK.get());
        ore(io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_ORE, io.github.sirschrolli.kingdomsatwar.registry.VoidGear.RAW_SKY_IRON.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_BLOCK.get());
        ore(io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT_ORE, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT_BLOCK.get());
        // Feueropal (seit 1.1.6)
        ore(io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL_ORE, io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL.get());
        ore(io.github.sirschrolli.kingdomsatwar.registry.FlameGear.BLACKSTONE_FIRE_OPAL_ORE, io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL_BLOCK.get());
        // Phasit (seit 1.4)
        ore(io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT_ORE, io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT_BLOCK.get());
        // Hallkristall (seit 1.6)
        ore(io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL_ORE, io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL_BLOCK.get());
        // der Uhrturm (1.1)
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCKWORK.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCK_FACE.get());
        // das Sternennetz (0.99): Seide und Gewebe wie sie sind; das Netz nur mit Schere oder Behutsamkeit (sonst Faden), gespuckte
        // Netze zerfallen ohne Beute; der Kokon gibt frei, was darin steckt (mit Behutsamkeit sich selbst); das Gelege nichts
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.StarWeaver.STAR_SILK.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.StarWeaver.STAR_WEAVE.get());
        add(io.github.sirschrolli.kingdomsatwar.registry.StarWeaver.STAR_WEB.get(), block -> LootTable.lootTable().withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .when(MatchBlock.blockMatches(this.blocks, block, StatePropertiesPredicate.Builder.properties()
                        .hasProperty(io.github.sirschrolli.kingdomsatwar.block.voidrealm.StarWebBlock.TEMPORARY, false)))
                .add(LootItem.lootTableItem(block).when(net.minecraft.core.Holder.direct(new net.minecraft.world.level.storage.loot.predicates.AnyOfCondition.Builder()
                                .or(this.hasShears()).or(this.hasSilkTouch()).build()))
                        .otherwise(this.applyExplosionDecay(block, LootItem.lootTableItem(net.minecraft.world.item.Items.STRING))))));
        add(io.github.sirschrolli.kingdomsatwar.registry.StarWeaver.STAR_COCOON.get(), block -> LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).add(LootItem.lootTableItem(block).when(this.hasSilkTouch())))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.between(2, 3)).when(this.doesNotHaveSilkTouch())
                        .add(counted(net.minecraft.world.item.Items.BONE, 10, 2, 5))
                        .add(counted(net.minecraft.world.item.Items.STRING, 10, 2, 6))
                        .add(counted(io.github.sirschrolli.kingdomsatwar.registry.StarWeaver.STAR_SILK.get(), 8, 1, 3))
                        .add(counted(net.minecraft.world.item.Items.ROTTEN_FLESH, 6, 1, 3))
                        .add(counted(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get(), 6, 1, 2))
                        .add(counted(net.minecraft.world.item.Items.ARROW, 5, 2, 6))
                        .add(counted(ModItems.GOLD_COIN.get(), 3, 1, 3))
                        .add(counted(io.github.sirschrolli.kingdomsatwar.registry.VoidGear.RAW_SKY_IRON.get(), 3, 1, 2))
                        .add(counted(net.minecraft.world.item.Items.ENDER_PEARL, 2, 1, 1))));
        for (DeferredBlock<? extends Block> block : java.util.List.of(ShadowBlocks.ABYSSITE_ORE, ShadowBlocks.MOONSILVER_BLOCK,
                ShadowBlocks.NIGHTSTEEL_BLOCK, ShadowBlocks.SOUL_CRYSTAL_BLOCK, ShadowBlocks.ABYSSITE_BLOCK, ShadowBlocks.MOON_LANTERN,
                ShadowBlocks.SHADOW_SAPLING)) {
            dropSelf(block.get());
        }
        dropPottedContents(ShadowBlocks.POTTED_SHADOW_SAPLING.get());
        // Seelenbeerenstrauch: reif zwei bis drei Beeren, halbreif eine bis zwei, sonst eine (zum Umpflanzen)
        add(ShadowBlocks.SOUL_BERRY_BUSH.get(), block -> LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .add(AlternativesEntry.alternatives(io.github.sirschrolli.kingdomsatwar.block.SoulBerryBushBlock.AGE.getPossibleValues(),
                        age -> LootItem.lootTableItem(ShadowItems.SOUL_BERRIES.get())
                                .when(MatchBlock.blockMatches(this.blocks, block, StatePropertiesPredicate.Builder.properties()
                                        .hasProperty(io.github.sirschrolli.kingdomsatwar.block.SoulBerryBushBlock.AGE, age.intValue())))
                                .apply(SetItemCountFunction.setCount(age == 3 ? ContextIntProviders.between(2, 3)
                                        : age == 2 ? ContextIntProviders.between(1, 2) : ContextIntProviders.exactly(1))))))));
        // Glimmerranken: nur mit Schere oder Behutsamkeit (wie Trauerranken)
        add(ShadowBlocks.GLIMMER_VINES.get(), block -> createShearsOrSilkTouchOnlyDrop(block));
        add(ShadowBlocks.GLIMMER_VINES_PLANT.get(), block -> createShearsOrSilkTouchOnlyDrop(ShadowBlocks.GLIMMER_VINES.get()));
        // Drusen: mit Behutsamkeit die Druse, sonst zwei bis vier Splitter (Glück hilft)
        add(ShadowBlocks.NIGHT_CRYSTAL_CLUSTER.get(), block -> createSilkTouchDispatchTable(block,
                (net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer.Builder<?>) applyExplosionDecay(block,
                        LootItem.lootTableItem(ShadowItems.NIGHT_CRYSTAL_SHARD.get())
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4)))
                                .apply(ApplyBonusCount.addOreBonusCount(this.enchantments.getOrThrow(Enchantments.FORTUNE))))));
        // Schattenhalme: mit der Schere die Halme, sonst manchmal Dämmerkorn-Saat (wie Weizensaat aus Gras)
        add(ShadowBlocks.SHADOW_SPROUTS.get(), block -> this.createShearsDispatchTable(block,
                (net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer.Builder<?>) this.applyExplosionDecay(block,
                        LootItem.lootTableItem(ShadowItems.DUSKGRAIN_SEEDS.get())
                                .when(net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition.randomChance(0.125f))
                                .apply(ApplyBonusCount.addUniformBonusCount(this.enchantments.getOrThrow(Enchantments.FORTUNE), 2)))));
        add(ShadowBlocks.PALE_GRASS.get(), block -> this.createShearsOnlyDrop(block));
        // Mondfarn und Seelenschilf aus der unteren Hälfte (wie hohe Blumen und Schilf), Sternblüte immer
        for (DeferredBlock<? extends Block> tall : java.util.List.of(ShadowBlocks.MOON_FERN, ShadowBlocks.SOUL_REEDS)) {
            add(tall.get(), block -> this.createSinglePropConditionTable(block, net.minecraft.world.level.block.DoublePlantBlock.HALF,
                    net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
        }
        dropSelf(ShadowBlocks.STAR_BLOSSOM.get());

        // Die Leere
        // das Meer: die Tiefseelaterne fällt als sie selbst
        this.dropSelf(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.DEEP_SEA_LANTERN.get());
        this.dropSelf(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.CHISELED_TIDE_STONE.get());
        sea();
        fae();
        seaWoods();
        for (DeferredBlock<? extends Block> block : java.util.List.of(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.CRACKED_VOID_STONE_BRICKS,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.CHISELED_VOID_STONE,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.ASTRAL_PILLAR,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.CHISELED_ASTRAL_MARBLE,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.STARDUST,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_CRYSTAL,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_BLOOM)) {
            dropSelf(block.get());
        }
        // Der Abgrund
        for (DeferredBlock<? extends Block> block : java.util.List.of(io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.CRACKED_CHAOS_STONE_BRICKS,
                io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.CHISELED_CHAOS_STONE,
                io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.WORLD_SEAM,
                io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.FLOAT_CRYSTAL,
                io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.LIFT_CRYSTAL,
                io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.WORLD_EATER_TROPHY)) {
            dropSelf(block.get());
        }
        // die Beute der Dungeons (3.2.5): Trophäen und Schätze nimmt man wieder mit
        for (var block : io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.trophies()) {
            dropSelf(block.get());
        }
        for (var block : io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.treasures()) {
            dropSelf(block.get());
        }
        // Leerenmoos: mit Behutsamkeit das Moos, sonst der Stein darunter
        add(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_MOSS.get(), block -> createSingleItemTableWithSilkTouch(block,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_STONE.base().get()));
        // Kristalllaub: mit Schere oder Behutsamkeit das Laub, sonst manchmal ein Leerensplitter
        add(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.CRYSTAL_FOLIAGE.get(), block -> createSilkTouchOrShearsDispatchTable(block,
                (net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer.Builder<?>) applyExplosionDecay(block,
                        LootItem.lootTableItem(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get())
                                .when(net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition.randomChance(0.12f)))));
        add(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.STAR_VINES.get(), block -> createShearsOrSilkTouchOnlyDrop(block));
        add(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.STAR_VINES_PLANT.get(),
                block -> createShearsOrSilkTouchOnlyDrop(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.STAR_VINES.get()));
        add(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_CRYSTAL_CLUSTER.get(), block -> createSilkTouchDispatchTable(block,
                (net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer.Builder<?>) applyExplosionDecay(block,
                        LootItem.lootTableItem(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get())
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 3)))
                                .apply(ApplyBonusCount.addOreBonusCount(this.enchantments.getOrThrow(Enchantments.FORTUNE))))));
        // Schattenholz-Tür, -Falltür, -Zaun und -Zauntor
        add(ShadowBlocks.SHADOW_DOOR.get(), this::createDoorTable);
        for (DeferredBlock<? extends Block> block : java.util.List.of(ShadowBlocks.SHADOW_TRAPDOOR, ShadowBlocks.SHADOW_FENCE,
                ShadowBlocks.SHADOW_FENCE_GATE)) {
            dropSelf(block.get());
        }
        // Ackerland und Pfad geben Schattenerde zurück
        dropOther(ShadowBlocks.SHADOW_FARMLAND.get(), ShadowBlocks.SHADOW_SOIL.get());
        dropOther(ShadowBlocks.SHADOW_PATH.get(), ShadowBlocks.SHADOW_SOIL.get());
        // Dämmerkorn: reif Ähren und Saat (Glück bringt mehr Saat), sonst nur die Saat
        add(ShadowBlocks.DUSKGRAIN.get(), createCropDrops(ShadowBlocks.DUSKGRAIN.get(), ShadowItems.DUSKGRAIN.get(),
                ShadowItems.DUSKGRAIN_SEEDS.get(), MatchBlock.blockMatches(this.blocks, ShadowBlocks.DUSKGRAIN.get(),
                        StatePropertiesPredicate.Builder.properties().hasProperty(net.minecraft.world.level.block.CropBlock.AGE, 7))));

        // Frostkessel (Gletschereis nur mit Behutsamkeit, wie Blaueis)
        for (DeferredBlock<? extends Block> block : java.util.List.of(ModBlocks.FROST_CRYSTAL, ModBlocks.FROZEN_SOIL, ModBlocks.ICICLE)) {
            dropSelf(block.get());
        }
        dropWhenSilkTouch(ModBlocks.GLACIER_ICE.get());

        // Uralter Hain (Laub wie Mangrovenlaub: Stöcke, mit Schere oder Behutsamkeit das Laub selbst)
        for (DeferredBlock<? extends Block> block : java.util.List.of(ModBlocks.ANCIENT_LOG, ModBlocks.GLOWING_MOSS, ModBlocks.GLOWCAP,
                ModBlocks.GNARLED_ROOTS)) {
            dropSelf(block.get());
        }
        add(ModBlocks.ANCIENT_LEAVES.get(), this::createMangroveLeavesDrops);
        add(ModBlocks.BRAMBLE.get(), block -> this.createShearsOnlyDrop(block));

        // Zerklüftete Weiten
        for (DeferredBlock<? extends Block> block : java.util.List.of(ModBlocks.AMBER_CRYSTAL, ModBlocks.AMBER_CLUSTER, ModBlocks.RUBBLE,
                ModBlocks.RIFT_STONE, ModBlocks.CHARGED_STORMSTONE, ModBlocks.FULGURITE, ModBlocks.STORM_CRYSTAL, ModBlocks.ABYSSAL_SAND,
                ModBlocks.GLOW_CORAL, ModBlocks.NACRE_BLOCK)) {
            dropSelf(block.get());
        }

        // Eigene Oberwelt-Biome: Torf; Schilf nur aus der unteren Hälfte (wie hohe Blumen)
        dropSelf(ModBlocks.PEAT.get());
        dropSelf(ModBlocks.GOLD_LEAF_BLOCK.get());
        add(ModBlocks.REEDS.get(), block -> this.createSinglePropConditionTable(block, net.minecraft.world.level.block.DoublePlantBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));

        // Siegelstein (die heiligen Teile des Siegelkreises sind unzerstörbar und haben keine Beute)
        for (DeferredBlock<? extends Block> block : java.util.List.of(ModBlocks.CRACKED_SEALSTONE_BRICKS, ModBlocks.MOSSY_SEALSTONE_BRICKS,
                ModBlocks.POLISHED_SEALSTONE, ModBlocks.CHISELED_SEALSTONE)) {
            dropSelf(block.get());
        }

        // Einrichtung: Glas nur mit Behutsamkeit (wie Vanilla-Glas), Türen nur aus der unteren Hälfte
        dropWhenSilkTouch(ModBlocks.LEADED_GLASS.get());
        dropWhenSilkTouch(ModBlocks.LEADED_GLASS_PANE.get());
        add(ModBlocks.CASTLE_DOOR.get(), this::createDoorTable);
        // der Sarg (2.0): wie ein Bett nur aus dem Kopfteil
        add(ModBlocks.COFFIN.get(), block -> this.createSinglePropConditionTable(block,
                net.minecraft.world.level.block.AbstractBedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        for (DeferredBlock<? extends Block> block : java.util.List.of(ModBlocks.GREEN_SHUTTERS, ModBlocks.RED_SHUTTERS,
                ModBlocks.STEEL_LANTERN, ModBlocks.AETHERIT_LANTERN, ModBlocks.CHANDELIER, ModBlocks.OAK_CHAIR, ModBlocks.OAK_BENCH,
                ModBlocks.OAK_TABLE, ModBlocks.THRONE)) {
            dropSelf(block.get());
        }
        ModBlocks.BATTLEMENTS.keySet().forEach(battlement -> dropSelf(battlement.get()));

        // Erze: mit Behutsamkeit der Erzblock, sonst der Rohstoff (Glück erhöht die Menge)
        ore(ModBlocks.CARBON_ORE, ModItems.CARBON.get());
        ore(ModBlocks.DEEPSLATE_CARBON_ORE, ModItems.CARBON.get());
        ore(ModBlocks.GEMSTONE_ORE, ModItems.GEMSTONE.get());
        ore(ModBlocks.DEEPSLATE_GEMSTONE_ORE, ModItems.GEMSTONE.get());
        ore(ModBlocks.KONTERIT_ORE, ModItems.KONTERIT.get());
        ore(ModBlocks.DEEPSLATE_KONTERIT_ORE, ModItems.KONTERIT.get());
        ore(ModBlocks.AETHERIT_ORE, ModItems.AETHERIT.get());
        ore(ModBlocks.DEEPSLATE_AETHERIT_ORE, ModItems.AETHERIT.get());
        ore(ModBlocks.DRACONIUM_ORE, ModItems.DRACONIUM.get());
        ore(ModBlocks.DEEPSLATE_DRACONIUM_ORE, ModItems.DRACONIUM.get());
        ore(ModBlocks.WYVERNIT_ORE, ModItems.WYVERNIT.get());

        // Speicherblöcke
        dropSelf(ModBlocks.CARBON_BLOCK.get());
        dropSelf(ModBlocks.GEMSTONE_BLOCK.get());
        dropSelf(ModBlocks.KONTERIT_BLOCK.get());
        dropSelf(ModBlocks.AETHERIT_BLOCK.get());
        dropSelf(ModBlocks.DRACONIUM_BLOCK.get());
        dropSelf(ModBlocks.WYVERNIT_BLOCK.get());
        dropSelf(ModBlocks.STEEL_BLOCK.get());

        // Dracheneier
        ModBlocks.allDragonEggs().forEach(egg -> dropSelf(egg.get()));

        // Feldfrüchte: reif = Frucht + zusätzliche Samen, unreif = nur Samen
        crop(ModBlocks.TOMATOES, ModItems.TOMATO.get(), ModItems.TOMATO_SEEDS.get());
        crop(ModBlocks.CABBAGES, ModItems.CABBAGE.get(), ModItems.CABBAGE_SEEDS.get());
        crop(ModBlocks.ONIONS, ModItems.ONION.get(), ModItems.ONION.get());
        crop(ModBlocks.BARLEY, ModItems.BARLEY.get(), ModItems.BARLEY_SEEDS.get());
        crop(ModBlocks.HOPS, ModItems.HOPS.get(), ModItems.HOPS.get());
        crop(ModBlocks.GRAPES, ModItems.GRAPES.get(), ModItems.GRAPES.get());
        crop(ModBlocks.GARLIC_CROP, ModItems.GARLIC.get(), ModItems.GARLIC.get());
        // Das Festmahl isst man auf, abgebaut bleibt nichts übrig (wie beim Kuchen)
        add(ModBlocks.FEAST.get(), noDrop());
        // die Brauerei (2.2): Kessel, Fass und Brennblase geben sich selbst (der Inhalt des Fasses fällt heraus)
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Brewery.BREW_KETTLE.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Brewery.FERMENTING_BARREL.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Brewery.STILL.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Pantry.SMOKEHOUSE.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Smithing.SMITHING_ANVIL.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Runes.RUNE_FORGE.get());   // seit 3.6.0
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Fortune.CRYSTAL_BALL.get());   // seit 3.6.1
        // seit 3.7.1: frische Asche gibt jedes zweite Mal ein Häufchen Vulkanasche
        add(io.github.sirschrolli.kingdomsatwar.registry.Volcanic.FRESH_ASH.get(), block -> LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).add(
                        (net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer.Builder<?>) this.applyExplosionDecay(block,
                                LootItem.lootTableItem(io.github.sirschrolli.kingdomsatwar.registry.Volcanic.VOLCANIC_ASH.get())
                                        .when(net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition.randomChance(0.5f))))));
        // seit 3.7.4: der Brandboden gibt Erde (mit Behutsamkeit sich selbst); das Waldfeuer gibt nichts
        add(io.github.sirschrolli.kingdomsatwar.registry.Wildfire.BURNT_SOIL.get(),
                block -> createSingleItemTableWithSilkTouch(block, net.minecraft.world.level.block.Blocks.DIRT));
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Tailoring.TAILOR_TABLE.get());
        // seit 3.7.6: Schlinge, Kastenfalle und Fellteppiche geben sich selbst (den Fang gibt der Block beim Abbauen selbst heraus)
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Trapping.SNARE.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Trapping.ANIMAL_TRAP.get());
        for (var rug : io.github.sirschrolli.kingdomsatwar.registry.Trapping.rugs()) {
            dropSelf(rug.get());
        }
        // seit 3.7.8: die Angelpokale geben sich selbst
        for (var trophy : io.github.sirschrolli.kingdomsatwar.registry.Angling.trophies()) {
            dropSelf(trophy.get());
        }
        // die große Küche (1.0 Beta 9, seit 2.0 fünfzehn Tische): die Kochstellen geben sich selbst; Erbsen, Linsen und Hirse wie Kartoffeln
        // die Diebesgilde (seit 2.0)
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.TRINKET.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.BELL_STRING.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.NEST.get());
        io.github.sirschrolli.kingdomsatwar.registry.Kitchen.stations().forEach(this::dropSelf);
        io.github.sirschrolli.kingdomsatwar.registry.Kitchen.furniture().forEach(block -> dropSelf(block.get()));
        crop(io.github.sirschrolli.kingdomsatwar.registry.Provisions.PEA_PLANT, io.github.sirschrolli.kingdomsatwar.registry.Provisions.PEAS.get(),
                io.github.sirschrolli.kingdomsatwar.registry.Provisions.PEAS.get());
        crop(io.github.sirschrolli.kingdomsatwar.registry.Provisions.LENTIL_PLANT, io.github.sirschrolli.kingdomsatwar.registry.Provisions.LENTILS.get(),
                io.github.sirschrolli.kingdomsatwar.registry.Provisions.LENTILS.get());
        crop(io.github.sirschrolli.kingdomsatwar.registry.Provisions.MILLET_PLANT, io.github.sirschrolli.kingdomsatwar.registry.Provisions.MILLET.get(),
                io.github.sirschrolli.kingdomsatwar.registry.Provisions.MILLET.get());
        // die Glasbläserei (3.2.14): der Tisch gibt sich selbst, das Fenster sich selbst mit Muster und Farben
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Glassworks.GLASS_BENCH.get());
        Block window = io.github.sirschrolli.kingdomsatwar.registry.Glassworks.STAINED_WINDOW.get();
        add(window, LootTable.lootTable().withPool(this.applyExplosionCondition(window, LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(window).apply(net.minecraft.world.level.storage.loot.functions.CopyBlockState.copyState(window)
                        .copy(io.github.sirschrolli.kingdomsatwar.glass.StainedWindowBlock.PATTERN)
                        .copy(io.github.sirschrolli.kingdomsatwar.glass.StainedWindowBlock.GROUND)
                        .copy(io.github.sirschrolli.kingdomsatwar.glass.StainedWindowBlock.FIGURE))))));
        // der Fallentempel (3.3.0): die Fallen und das Idol geben sich selbst (Symbolsteine und Tempeltor sind unzerstörbar)
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.TempleGear.TRAP_PLATE.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.TempleGear.DART_WALL.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.TempleGear.BRITTLE_TILE.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.TempleGear.BOULDER_TRAP.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.TempleGear.PENDULUM.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.TempleGear.GOLDEN_IDOL.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.TempleGear.QUICKSAND.get());   // seit 3.3.3
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.TempleGear.QUAGMIRE.get());    // seit 3.3.7
        dropOther(io.github.sirschrolli.kingdomsatwar.registry.TempleGear.DRIFT_SAND.get(), net.minecraft.world.item.Items.SAND); // seit 3.3.8
        // seit 3.3.9: die Krone der alten Könige und die Statuette geben sich selbst
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Archaeology.ANCIENT_CROWN.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Archaeology.STATUETTE.get());
        // das Spinnennest (3.3.4): der Seidenblock gibt sich selbst; die Eier mit Behutsamkeit sich selbst (nur ungeschlüpft), sonst
        // Fäden; der Kokon mit Behutsamkeit sich selbst, sonst ein, zwei Dinge, die vom Opfer blieben – karg, selten Wertvolles
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.NestGear.SILK_BLOCK.get());
        add(io.github.sirschrolli.kingdomsatwar.registry.NestGear.SPIDER_EGGS.get(), block -> LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).add(LootItem.lootTableItem(block)
                        .when(this.hasSilkTouch())
                        .when(MatchBlock.blockMatches(this.blocks, block, StatePropertiesPredicate.Builder.properties()
                                .hasProperty(io.github.sirschrolli.kingdomsatwar.nest.SpiderEggsBlock.HATCHED, false)))))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).when(this.doesNotHaveSilkTouch())
                        .add((net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer.Builder<?>) this.applyExplosionDecay(block,
                                LootItem.lootTableItem(net.minecraft.world.item.Items.STRING)
                                        .apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 2)))))));
        add(io.github.sirschrolli.kingdomsatwar.registry.NestGear.SILK_COCOON.get(), block -> LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).add(LootItem.lootTableItem(block).when(this.hasSilkTouch())))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.between(1, 2)).when(this.doesNotHaveSilkTouch())
                        .add(counted(net.minecraft.world.item.Items.STRING, 12, 2, 4))
                        .add(counted(net.minecraft.world.item.Items.BONE, 10, 1, 3))
                        .add(counted(net.minecraft.world.item.Items.ROTTEN_FLESH, 6, 1, 2))
                        .add(counted(net.minecraft.world.item.Items.LEATHER, 4, 1, 1))
                        .add(counted(net.minecraft.world.item.Items.ARROW, 4, 2, 5))
                        .add(counted(net.minecraft.world.item.Items.IRON_NUGGET, 4, 1, 3))
                        .add(counted(net.minecraft.world.item.Items.GOLD_NUGGET, 2, 1, 3))
                        .add(counted(ModItems.SILVER_COIN.get(), 2, 1, 2))
                        .add(counted(net.minecraft.world.item.Items.EMERALD, 1, 1, 1))));
        // die Pilzhöhle (3.3.5): der Riesenbovist mit Behutsamkeit sich selbst, sonst ein brauner Pilz (oder nichts)
        add(io.github.sirschrolli.kingdomsatwar.registry.FungalGear.PUFFBALL.get(), block -> LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).add(LootItem.lootTableItem(block).when(this.hasSilkTouch())))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).when(this.doesNotHaveSilkTouch())
                        .add((net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer.Builder<?>) this.applyExplosionDecay(block,
                                LootItem.lootTableItem(net.minecraft.world.item.Items.BROWN_MUSHROOM)
                                        .apply(SetItemCountFunction.setCount(ContextIntProviders.between(0, 1)))))));
        // das Uhrwerk (3.3.6): die Sprungfeder gibt sich selbst
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.ClockworkGear.SPRING_PLATE.get());
        // der Marktstand (2.3): zwei Hälften wie eine Tür – nur die untere gibt den Stand
        add(io.github.sirschrolli.kingdomsatwar.registry.Trade.MARKET_STALL.get(), this::createDoorTable);
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Trade.MAP_TABLE.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Bounty.WANTED_BOARD.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Riddles.RIDDLE_STONE.get());
        // der Grenzstein (3.0.1): die eigenen kommen zurück; die der Reiche geben nichts her (das regelt der Block selbst)
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Borders.BORDER_STONE.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Tourneys.TILT.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Tourneys.TOURNEY_BOARD.get());
        // das Heerlager (3.0.6): das Zelt wie ein Bett nur aus dem Kopfteil, die Feldküche ganz
        add(io.github.sirschrolli.kingdomsatwar.registry.Camps.TENT.get(), block -> this.createSinglePropConditionTable(block,
                net.minecraft.world.level.block.AbstractBedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Camps.FIELD_KITCHEN.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Camps.WAR_DRUM.get());
        // das Ehrenmal (2.0, Teil 10): der Wächter nur aus seinem untersten Block
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Honour.MEMORIAL_TABLET.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Honour.FIRE_BOWL.get());
        add(io.github.sirschrolli.kingdomsatwar.registry.Honour.GUARDIAN_STATUE.get(), block -> this.createSinglePropConditionTable(block,
                io.github.sirschrolli.kingdomsatwar.war.honour.GuardianStatueBlock.PART, io.github.sirschrolli.kingdomsatwar.war.honour.GuardianStatueBlock.Part.LOWER));
        // Gärten und Statuen (3.2.1): hohe Stücke nur aus der unteren Hälfte, der Rosenbogen nur aus seinem Fuß
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Gardens.STATUE_PEDESTAL.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Gardens.TOPIARY_BALL.get());
        io.github.sirschrolli.kingdomsatwar.registry.Gardens.BLOSSOM_VINES.forEach(vine -> dropSelf(vine.get()));
        for (DeferredBlock<? extends Block> tall : java.util.List.of(io.github.sirschrolli.kingdomsatwar.registry.Gardens.KNIGHT_STATUE,
                io.github.sirschrolli.kingdomsatwar.registry.Gardens.KING_STATUE, io.github.sirschrolli.kingdomsatwar.registry.Gardens.DRAGON_STATUE,
                io.github.sirschrolli.kingdomsatwar.registry.Gardens.LION_STATUE, io.github.sirschrolli.kingdomsatwar.registry.Gardens.TOPIARY_CONE,
                io.github.sirschrolli.kingdomsatwar.registry.Gardens.TOPIARY_TIERS)) {
            add(tall.get(), this::createDoorTable);
        }
        add(io.github.sirschrolli.kingdomsatwar.registry.Gardens.ROSE_ARCH.get(), block -> this.createSinglePropConditionTable(block,
                io.github.sirschrolli.kingdomsatwar.block.garden.RoseArchBlock.PART,
                io.github.sirschrolli.kingdomsatwar.block.garden.RoseArchBlock.Part.LOWER));
        // die Spiegelwelt (3.2.2): der alte Spiegel (nur mit Sprung abbaubar) gibt aus seiner unteren Hälfte Scherben, der Rückspiegel
        // nichts, das Spiegelglas sich selbst
        add(io.github.sirschrolli.kingdomsatwar.registry.Mirrors.ANCIENT_MIRROR.get(), block -> LootTable.lootTable().withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(io.github.sirschrolli.kingdomsatwar.registry.Mirrors.MIRROR_SHARD.get())
                        .apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4))))
                .when(MatchBlock.blockMatches(this.blocks, block, StatePropertiesPredicate.Builder.properties().hasProperty(
                        io.github.sirschrolli.kingdomsatwar.block.mirror.MirrorBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)))));
        add(io.github.sirschrolli.kingdomsatwar.registry.Mirrors.RETURN_MIRROR.get(), noDrop());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Mirrors.MIRROR_GLASS.get());
        // Geheimgänge (3.2.3): alles gibt sich selbst (das Drehregal nur aus der unteren Hälfte, wie eine Tür); die ausgefahrene
        // Stufe hat keine Beute
        add(io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_SHELF.get(), this::createDoorTable);
        for (DeferredBlock<? extends Block> secret : io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_STONES) {
            dropSelf(secret.get());
        }
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Secrets.STEP_STONE.get());
        for (DeferredBlock<? extends Block> secret : io.github.sirschrolli.kingdomsatwar.registry.Secrets.SWITCHES) {
            dropSelf(secret.get());
        }
        // Kerker (3.2.4): Pult und Pritsche geben sich selbst
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Jails.JAIL_LEDGER.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Jails.PRISON_BUNK.get());
        // die Herberge (3.2.6): das Gästebuch gibt sich selbst
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Inns.INN_REGISTER.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Adventures.WAGON_WHEEL.get());
        // der Meteorit (2.4.2): ein Brocken Meteoreisen (mit Behutsamkeit der Block), das Glück hilft nicht
        add(io.github.sirschrolli.kingdomsatwar.registry.Sky.METEORITE.get(), block -> createSilkTouchDispatchTable(block,
                (net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer.Builder<?>) applyExplosionDecay(block,
                        LootItem.lootTableItem(io.github.sirschrolli.kingdomsatwar.registry.Sky.RAW_METEORIC_IRON.get()))));
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.Sky.METEORIC_IRON_BLOCK.get());
        // die Küche der Welten (1.16): der Käselaib gibt sich selbst, solange er nicht angeschnitten ist; die Glutschote wie
        // Netherwarze (reif zwei bis vier Schoten, mit Glück mehr – unreif nur die eine, aus der sie wuchs)
        Block wheel = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.CHEESE_WHEEL.get();
        add(wheel, LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(wheel))
                .when(MatchBlock.blockMatches(this.blocks, wheel, StatePropertiesPredicate.Builder.properties()
                        .hasProperty(io.github.sirschrolli.kingdomsatwar.block.CheeseWheelBlock.EATEN, 0)))));
        Block peppers = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.EMBER_PEPPERS.get();
        Item pepper = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.EMBER_PEPPER.get();
        add(peppers, LootTable.lootTable().withPool(this.applyExplosionDecay(peppers, LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(pepper)
                        .apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4))
                                .when(MatchBlock.blockMatches(this.blocks, peppers, StatePropertiesPredicate.Builder.properties()
                                        .hasProperty(net.minecraft.world.level.block.NetherWartBlock.AGE, 3))))
                        .apply(ApplyBonusCount.addUniformBonusCount(this.enchantments.getOrThrow(Enchantments.FORTUNE))
                                .when(MatchBlock.blockMatches(this.blocks, peppers, StatePropertiesPredicate.Builder.properties()
                                        .hasProperty(net.minecraft.world.level.block.NetherWartBlock.AGE, 3))))))));
        // die Feldfrüchte der Welten (2.0): Reis und Schattenknollen wie Kartoffeln (reif mehrere, unreif die eine), die Sträucher
        // und Meertrauben wie Seelenbeeren
        crop(io.github.sirschrolli.kingdomsatwar.registry.Cuisine.RICE_PLANT, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.RICE.get(),
                io.github.sirschrolli.kingdomsatwar.registry.Cuisine.RICE.get());
        crop(io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SHADOW_TUBERS, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SHADOW_TUBER.get(),
                io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SHADOW_TUBER.get());
        berries(io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SEA_GRAPE_PLANT.get(), io.github.sirschrolli.kingdomsatwar.block.crop.SeaGrapeBlock.AGE,
                io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SEA_GRAPES.get());
        for (var bush : io.github.sirschrolli.kingdomsatwar.registry.Cuisine.bushes()) {
            berries(bush.get(), io.github.sirschrolli.kingdomsatwar.block.crop.BerryBushBlock.AGE, bush.get().fruit().asItem());
        }
        berries(io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SEA_LETTUCE_PLANT.get(), io.github.sirschrolli.kingdomsatwar.block.crop.SeaGrapeBlock.AGE,
                io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SEA_LETTUCE.get());

        // Zierblumen und Blumentöpfe
        ModBlocks.FLOWERS.forEach((flower, pot) -> {
            dropSelf(flower.get());
            dropPottedContents(pot.get());
        });

        // Gestein gibt Bruchstein (mit Behutsamkeit sich selbst) – wie Stein und Bruchstein
        for (StoneChains.Chain chain : StoneChains.all()) {
            add(chain.stone().get(), block -> createSingleItemTableWithSilkTouch(block, chain.cobble().base().get()));
        }
        // Geröll gibt wie Kies manchmal Feuerstein
        add(ModBlocks.RUBBLE.get(), block -> createSilkTouchDispatchTable(block, applyExplosionCondition(block,
                LootItem.lootTableItem(net.minecraft.world.item.Items.FLINT)
                        .when(BonusLevelTableCondition.bonusLevelFlatChance(this.enchantments.getOrThrow(Enchantments.FORTUNE),
                                0.1f, 0.14285715f, 0.25f, 1.0f))
                        .otherwise(LootItem.lootTableItem(block)))));
    }

    /** Schichtblock (wie Schnee): so viele Schichten als Gegenstand, wie der Block hoch war. */
    private void layers(Block block) {
        add(block, LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .add(AlternativesEntry.alternatives(SnowLayerBlock.LAYERS.getPossibleValues(),
                        layers -> LootItem.lootTableItem(block)
                                .when(MatchBlock.blockMatches(this.blocks, block,
                                        StatePropertiesPredicate.Builder.properties().hasProperty(SnowLayerBlock.LAYERS, layers.intValue())))
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.exactly(layers))))))));
    }

    private void ore(DeferredBlock<? extends Block> ore, Item drop) {
        add(ore.get(), block -> createOreDrop(block, drop));
    }

    /** Ein Strauch mit vier Stufen: reif zwei bis drei Früchte, halbreif eine bis zwei, sonst eine (zum Umpflanzen). */
    private void berries(Block block, net.minecraft.world.level.block.state.properties.IntegerProperty age, Item fruit) {
        add(block, b -> LootTable.lootTable().withPool(applyExplosionCondition(b, LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .add(AlternativesEntry.alternatives(age.getPossibleValues(),
                        value -> LootItem.lootTableItem(fruit)
                                .when(MatchBlock.blockMatches(this.blocks, b, StatePropertiesPredicate.Builder.properties().hasProperty(age, value.intValue())))
                                .apply(SetItemCountFunction.setCount(value == 3 ? ContextIntProviders.between(2, 3)
                                        : value == 2 ? ContextIntProviders.between(1, 2) : ContextIntProviders.exactly(1))))))));
    }

    private void crop(DeferredBlock<? extends CropBlock> crop, Item produce, Item seeds) {
        add(crop.get(), createCropDrops(crop.get(), produce, seeds,
                MatchBlock.blockMatches(this.blocks, crop.get(),
                        StatePropertiesPredicate.Builder.properties().hasProperty(CropBlock.AGE, CropBlock.MAX_AGE))));
    }

    /**
     * Das Feenreich (0.63): Gestein, Holz, Pilze und Blumen wie gewohnt; Feengras gibt Feenerde, Laub manchmal Setzlinge,
     * Halme, Leuchtranken und Dornenhecken nur mit Schere oder Behutsamkeit; die Sternspitze aus der unteren Hälfte.
     */
    /** Die Meereshölzer (0.92): alles gibt sich selbst, das Laub manchmal einen Setzling, die Tür nur aus der unteren Hälfte. */
    private void seaWoods() {
        for (io.github.sirschrolli.kingdomsatwar.registry.SeaWoods.SeaWood wood : io.github.sirschrolli.kingdomsatwar.registry.SeaWoods.ALL) {
            for (DeferredBlock<? extends Block> block : java.util.List.of(wood.log, wood.wood, wood.strippedLog, wood.strippedWood, wood.trapdoor,
                    wood.fence, wood.fenceGate, wood.sapling)) {
                dropSelf(block.get());
            }
            add(wood.leaves.get(), block -> createLeavesDrops(block, wood.sapling.get(), NORMAL_LEAVES_SAPLING_CHANCES));
            dropPottedContents(wood.pottedSapling.get());
            add(wood.door.get(), this::createDoorTable);
        }
    }

    private void fae() {
        ore(FaeBlocks.MOONSTONE_ORE, FaeBlocks.MOONSTONE.get());
        // Aquamarin (0.97)
        ore(io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE_ORE, io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE_BLOCK.get());
        for (DeferredBlock<? extends Block> block : java.util.List.of(FaeBlocks.MOSSY_FAESTONE_BRICKS, FaeBlocks.CHISELED_MOONSTONE,
                FaeBlocks.MOONSTONE_BLOCK,
                FaeBlocks.FAE_SOIL, FaeBlocks.FAE_MOSS, FaeBlocks.GLIMMERWOOD_LOG, FaeBlocks.GLIMMERWOOD_WOOD,
                FaeBlocks.STRIPPED_GLIMMERWOOD_LOG, FaeBlocks.STRIPPED_GLIMMERWOOD_WOOD, FaeBlocks.GLIMMERWOOD_TRAPDOOR,
                FaeBlocks.GLIMMERWOOD_FENCE, FaeBlocks.GLIMMERWOOD_FENCE_GATE, FaeBlocks.GLIMMERWOOD_SAPLING, FaeBlocks.FAE_MUSHROOM_STEM,
                FaeBlocks.ROSE_MUSHROOM_CAP, FaeBlocks.AZURE_MUSHROOM_CAP, FaeBlocks.VIOLET_MUSHROOM_CAP, FaeBlocks.MOONBELL,
                FaeBlocks.FAE_ROSE, FaeBlocks.LANTERN_MUSHROOM, FaeBlocks.THORNBRIAR, FaeBlocks.MOON_LILY)) {
            dropSelf(block.get());
        }
        add(FaeBlocks.FAE_GRASS.get(), block -> createSingleItemTableWithSilkTouch(block, FaeBlocks.FAE_SOIL.get()));
        add(FaeBlocks.ROSE_GLIMMER_LEAVES.get(), block -> createLeavesDrops(block, FaeBlocks.GLIMMERWOOD_SAPLING.get(),
                NORMAL_LEAVES_SAPLING_CHANCES));
        add(FaeBlocks.AZURE_GLIMMER_LEAVES.get(), block -> createLeavesDrops(block, FaeBlocks.GLIMMERWOOD_SAPLING.get(),
                NORMAL_LEAVES_SAPLING_CHANCES));
        dropPottedContents(FaeBlocks.POTTED_GLIMMERWOOD_SAPLING.get());
        add(FaeBlocks.GLIMMERWOOD_DOOR.get(), this::createDoorTable);
        // die End-Biome (2.0): Enderholz, Moos (ohne Behutsamkeit nur der Endstein) und Pflanzen
        for (DeferredBlock<? extends Block> block : java.util.List.of(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_LOG,
                io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_WOOD, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STRIPPED_ENDERWOOD_LOG,
                io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STRIPPED_ENDERWOOD_WOOD, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_TRAPDOOR,
                io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_FENCE, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_FENCE_GATE,
                io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_SAPLING, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_BELL)) {
            dropSelf(block.get());
        }
        add(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_LEAVES.get(), block -> createLeavesDrops(block,
                io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_SAPLING.get(), NORMAL_LEAVES_SAPLING_CHANCES));
        add(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_DOOR.get(), this::createDoorTable);
        dropPottedContents(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.POTTED_ENDERWOOD_SAPLING.get());
        dropPottedContents(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.POTTED_ENDER_FERN.get());
        dropPottedContents(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.POTTED_ENDER_BELL.get());
        for (DeferredBlock<? extends Block> moss : java.util.List.of(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_MOSS,
                io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.CHORUS_MOSS)) {
            add(moss.get(), block -> createSingleItemTableWithSilkTouch(block, net.minecraft.world.level.block.Blocks.END_STONE));
        }
        add(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_FERN.get(), block -> this.createShearsOnlyDrop(block));
        // Sternquarzklüfte und Enderpilzwald (seit 2.0)
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STAR_QUARTZ.get());
        add(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STAR_QUARTZ_CLUSTER.get(), block -> createSilkTouchDispatchTable(block, this.applyExplosionDecay(block,
                net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STAR_QUARTZ.get())
                        .apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction.setCount(
                                net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders.exactly(1))))));
        add(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_MYCELIUM.get(), block -> createSingleItemTableWithSilkTouch(block, net.minecraft.world.level.block.Blocks.END_STONE));
        add(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_MUSHROOM_CAP.get(), block -> createMushroomBlockDrop(block, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_SHROOM.get()));
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_MUSHROOM_STEM.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_SHROOM.get());
        dropPottedContents(io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.POTTED_ENDER_SHROOM.get());
        add(FaeBlocks.FAE_SPROUTS.get(), block -> this.createShearsOnlyDrop(block));
        add(FaeBlocks.STARLACE.get(), block -> this.createSinglePropConditionTable(block, net.minecraft.world.level.block.DoublePlantBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
        add(FaeBlocks.GLOW_VINES.get(), block -> createShearsOrSilkTouchOnlyDrop(block));
        add(FaeBlocks.GLOW_VINES_PLANT.get(), block -> createShearsOrSilkTouchOnlyDrop(FaeBlocks.GLOW_VINES.get()));
        add(FaeBlocks.THORN_HEDGE.get(), block -> createShearsOrSilkTouchOnlyDrop(block));
        dropSelf(FaeBlocks.MOTH_SILK.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.MystikBlocks.VELVET_CURTAIN.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.MystikBlocks.VELVET_CURTAIN_FRINGE.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.AnniBlocks.MISSING_BLOCK.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks.CREATOR_ALTAR.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.AnniBlocks.STATIC_BLOCK.get());
        add(FaeBlocks.SILK_STRANDS.get(), block -> createSilkTouchOrShearsDispatchTable(block, this.applyExplosionDecay(block,
                LootItem.lootTableItem(net.minecraft.world.item.Items.STRING)
                        .apply(SetItemCountFunction.setCount(ContextIntProviders.between(0, 1))))));
    }

    /** Der Meeresgrund (0.62): Anemonen, Röhrenwürmer, Gestein; Muscheln so viele, wie liegen; Algen nur mit Schere. */
    private void sea() {
        for (var anemone : io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.anemones()) {
            dropSelf(anemone.get());
        }
        for (var shells : io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.shells()) {
            add(shells.get(), block -> LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                    .add(this.applyExplosionDecay(block, LootItem.lootTableItem(block)
                            .apply(java.util.List.of(2, 3), count -> SetItemCountFunction.setCount(ContextIntProviders.exactly(count))
                                    .when(MatchBlock.blockMatches(this.blocks, block, StatePropertiesPredicate.Builder.properties()
                                            .hasProperty(io.github.sirschrolli.kingdomsatwar.block.sea.SeashellBlock.SHELLS, count.intValue())))))))
                    // seit 0.93: in mancher Muschel steckt eine Perle (die Währung des Meervolks)
                    .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                            .add(LootItem.lootTableItem(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.PEARL.get()))
                            .when(net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition.randomChance(0.12f))));
        }
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.TUBE_WORMS.get());
        // der Grund des tiefen Urmeers (2.0)
        for (DeferredBlock<? extends Block> self : java.util.List.of(DeepBlocks.CHISELED_PRESSURE_STONE, DeepBlocks.BONE_SAND, DeepBlocks.LANTERN_SILT, DeepBlocks.DEEP_CRYSTAL,
                DeepBlocks.DEEP_CRYSTAL_CLUSTER, DeepBlocks.BONE_CORAL, DeepBlocks.GLOW_BELL, DeepBlocks.SPIRAL_FERN, DeepBlocks.GIANT_TUBE_WORMS, DeepBlocks.LANTERN_KELP)) {
            dropSelf(self.get());
        }
        dropOther(DeepBlocks.LANTERN_KELP_PLANT.get(), DeepBlocks.LANTERN_KELP.get());
        ore(DeepBlocks.DEEP_AQUAMARINE_ORE, io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE.get());
        ore(DeepBlocks.DEEP_SEA_SILVER_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.RAW_SEA_SILVER.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.VENT_ROCK.get());
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.SULFUR_CRUST.get());
        add(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.HYDROTHERMAL_VENT.get(), block -> this.createSingleItemTableWithSilkTouch(block,
                io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.VENT_ROCK.get()));
        add(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.GLOW_ALGAE.get(), block -> this.createShearsOrSilkTouchOnlyDrop(block));
        dropSelf(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.GIANT_KELP.get());
        dropOther(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.GIANT_KELP_PLANT.get(),
                io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.GIANT_KELP.get());
    }

    /** Ein Gegenstand mit Gewicht und zufälliger Anzahl (für die Kokons des Sternennetzes). */
    private static LootItem.Builder<?> counted(net.minecraft.world.level.ItemLike item, int weight, int min, int max) {
        return LootItem.lootTableItem(item).setWeight(weight).apply(SetItemCountFunction.setCount(ContextIntProviders.between(min, max)));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return ModBlocks.BLOCKS.getEntries().stream().map(DeferredHolder::value).map(Block.class::cast).toList();
    }
}
