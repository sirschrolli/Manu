package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.registry.ShadowItems;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.stream.Stream;
import net.minecraft.data.loot.EntityLootSubProvider;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.EnchantedCountIncreaseFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.functions.SmeltItemFunction;
import net.minecraft.advancements.predicates.entity.EntityPredicate;
import net.minecraft.advancements.predicates.MinMaxBounds;
import net.minecraft.advancements.predicates.entity.PlayerPredicate;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemEntityPropertyCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceWithEnchantedBonusCondition;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.level.storage.loot.providers.number.floats.ContextFloatProviders;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Beute der Lebewesen. Drachen lassen ihre Schuppen über eigenen Code fallen (je nach Wachstumsstufe),
 * Soldaten nur die Ausrüstung, die ihnen der Spieler gegeben hat. Banditen tragen erbeutete Smaragde bei sich –
 * die fallen auch, wenn ein Soldat den Banditen besiegt. Wilde Kreaturen geben Fleisch, Leder, Federn,
 * Irrlichtstaub, Erddrachen-Schuppen und (selten) Edelsteine, Draconium oder eine Trollkeule.
 */
public class ModEntityLootProvider extends EntityLootSubProvider {
    public ModEntityLootProvider(LootTableSubProvider.Context output) {
        super(FeatureFlags.REGISTRY.allFlags(), output);
    }

    @Override
    public void generate() {
        ModEntities.allDragons().forEach(type -> this.add(type.get(), LootTable.lootTable()));
        ModEntities.SOLDIERS.values().forEach(type -> this.add(type.get(), LootTable.lootTable()));
        // Bürger lassen nichts fallen (was sie tragen, liegt in der Truhe ihrer Werkstatt)
        this.add(ModEntities.CITIZEN.get(), LootTable.lootTable());
        // Dorfbewohner lassen nichts fallen (wer sie umbringt, gewinnt nichts außer schlechtem Ruf)
        this.add(ModEntities.VILLAGER.get(), LootTable.lootTable());
        this.add(ModEntities.GUILD_HERALD.get(), LootTable.lootTable());
        this.add(ModEntities.DUNGEON_TRADER.get(), LootTable.lootTable());
        // die Reisenden der Herbergen (3.2.12): bei ihnen ist nichts zu holen
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Inns.TRAVELER.get(), LootTable.lootTable());
        // der Wanderer am Lagerfeuer (3.7.9): was er hat, sind seine Sagen
        this.add(ModEntities.WANDERER.get(), LootTable.lootTable());
        // der Archäologe (3.3.9): seine Funde verkauft er nur
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Archaeology.ARCHAEOLOGIST.get(), LootTable.lootTable());
        // die Geister des Geisterdorfs (3.3.11): sie hinterlassen nichts (beim Abschied ein wenig Erfahrung)
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Ghosts.VILLAGE_GHOST.get(), LootTable.lootTable());
        // der Basilisk (3.4.0): immer sein Auge (dreimal noch blickt es), dazu Knochen; die Steinbilder zerfallen nur zu Schutt (das
        // tun sie selbst)
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Legends.BASILISK.get(), LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(io.github.sirschrolli.kingdomsatwar.registry.Legends.BASILISK_EYE.get())))
                .withPool(drop(Items.BONE, 1, 3)));
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Legends.STONE_STATUE.get(), LootTable.lootTable());
        // die Mimik (3.4.1): was sie so im Bauch hat – Goldkörner, Silbermünzen, oft ein Goldbarren, selten ein Edelstein (eine, die
        // eine verfluchte Dungeontruhe war, gibt stattdessen deren Beute her; eine zahme nur, was man ihr anvertraut hat)
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Legends.MIMIC.get(), LootTable.lootTable()
                .withPool(drop(Items.GOLD_NUGGET, 3, 8))
                .withPool(drop(ModItems.SILVER_COIN.get(), 2, 5))
                .withPool(chance(Items.GOLD_INGOT, 0.5f))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.2f, 0.05f)));
        // der Kobold (3.4.2): ein paar Goldkörner, selten eine Silbermünze – vor allem aber fällt heraus, was in seinem Sack steckt (das
        // tut er selbst)
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Legends.KOBOLD.get(), LootTable.lootTable()
                .withPool(drop(Items.GOLD_NUGGET, 0, 3))
                .withPool(chance(ModItems.SILVER_COIN.get(), 0.25f)));
        // der Yeti (3.4.3): ein paar seiner Eisbrocken (zum Zurückwerfen) und Schneebälle; die Münzen bringt das Merkmal der Monster
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Legends.YETI.get(), LootTable.lootTable()
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.Legends.ICE_CHUNK_ITEM.get(), 1, 3))
                .withPool(drop(Items.SNOWBALL, 0, 4)));
        this.dungeonMonsters();
        // der Gesandte eines Reichs (3.0.2): bei ihm ist nichts zu holen
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Envoys.REALM_ENVOY.get(), LootTable.lootTable());
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Envoys.MESSENGER.get(), LootTable.lootTable());
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Envoys.STEWARD.get(), LootTable.lootTable());
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Envoys.INSURGENT.get(), LootTable.lootTable());
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Uprooted.DISPLACED.get(), LootTable.lootTable());
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Courtiers.COURTIER.get(), LootTable.lootTable());
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Fairground.REVELLER.get(), LootTable.lootTable());
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Fairground.KEEPER.get(), LootTable.lootTable());
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Trade.CARAVAN_LEADER.get(), LootTable.lootTable());   // ein Bild der Fahrt (2.3.1)
        // Drachen-Bosse: viele Schuppen, Draconium und Edelsteine (das Ei erscheint gesondert auf dem Nest)
        this.add(ModEntities.PYRRHON.get(), LootTable.lootTable()
                .withPool(this.modBook(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Enchantments.LOOT_DRAGON, 100))
                .withPool(heartsOnce(1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 8, 14))
                .withPool(drop(ModItems.DRAGON_SCALES.get(DragonType.FIRE).get(), 18, 26))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.HeroArms.DRAGON_BONES.get(DragonType.FIRE).get(), 3, 5))
                .withPool(drop(ModItems.DRACONIUM.get(), 3, 6))
                .withPool(drop(ModItems.GEMSTONE.get(), 2, 4)));
        this.add(ModEntities.GLACIARA.get(), LootTable.lootTable()
                .withPool(this.modBook(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Enchantments.LOOT_DRAGON, 100))
                .withPool(heartsOnce(1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 8, 14))
                .withPool(drop(ModItems.DRAGON_SCALES.get(DragonType.ICE).get(), 18, 26))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.HeroArms.DRAGON_BONES.get(DragonType.ICE).get(), 3, 5))
                .withPool(drop(ModItems.DRACONIUM.get(), 3, 6))
                .withPool(drop(ModItems.GEMSTONE.get(), 2, 4)));
        this.add(ModEntities.VERDANTIS.get(), LootTable.lootTable()
                .withPool(this.modBook(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Enchantments.LOOT_DRAGON, 100))
                .withPool(heartsOnce(1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 8, 14))
                .withPool(drop(ModItems.DRAGON_SCALES.get(DragonType.NATURE).get(), 18, 26))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.HeroArms.DRAGON_BONES.get(DragonType.NATURE).get(), 3, 5))
                .withPool(drop(ModItems.DRACONIUM.get(), 3, 6))
                .withPool(drop(ModItems.GEMSTONE.get(), 2, 4))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.LIFE_BLOSSOM.get(), 2, 4)));
        this.add(ModEntities.TERRAGON.get(), LootTable.lootTable()
                .withPool(this.modBook(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Enchantments.LOOT_DRAGON, 100))
                .withPool(heartsOnce(1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 8, 14))
                .withPool(drop(ModItems.DRAGON_SCALES.get(DragonType.EARTH).get(), 18, 26))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.HeroArms.DRAGON_BONES.get(DragonType.EARTH).get(), 3, 5))
                .withPool(drop(ModItems.DRACONIUM.get(), 3, 6))
                .withPool(drop(ModItems.GEMSTONE.get(), 3, 6))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.AMBER_CRYSTAL.get(), 4, 8)));
        this.add(ModEntities.VOLTARION.get(), LootTable.lootTable()
                .withPool(this.modBook(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Enchantments.LOOT_DRAGON, 100))
                .withPool(heartsOnce(1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 8, 14))
                .withPool(drop(ModItems.DRAGON_SCALES.get(DragonType.LIGHTNING).get(), 18, 26))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.HeroArms.DRAGON_BONES.get(DragonType.LIGHTNING).get(), 3, 5))
                .withPool(drop(ModItems.DRACONIUM.get(), 3, 6))
                .withPool(drop(ModItems.GEMSTONE.get(), 2, 4))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.STORM_CRYSTAL.get(), 3, 6)));
        this.add(ModEntities.THALASSA.get(), LootTable.lootTable()
                .withPool(this.modBook(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Enchantments.LOOT_DRAGON, 100))
                .withPool(heartsOnce(1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 8, 14))
                .withPool(drop(ModItems.DRAGON_SCALES.get(DragonType.WATER).get(), 18, 26))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.HeroArms.DRAGON_BONES.get(DragonType.WATER).get(), 3, 5))
                .withPool(drop(ModItems.DRACONIUM.get(), 3, 6))
                .withPool(drop(ModItems.GEMSTONE.get(), 2, 4))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.NACRE_BLOCK.get(), 3, 6))
                .withPool(drop(net.minecraft.world.item.Items.PRISMARINE_SHARD, 6, 12)));
        // Nyxar: Abyssit, Seelenkristalle und Schattenessenz (das Herz der Schatten erscheint gesondert)
        this.add(ModEntities.NYXAR.get(), LootTable.lootTable()
                .withPool(this.modBook(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Enchantments.LOOT_DRAGON, 100))
                .withPool(heartsOnce(2))
                .withPool(exactly(ModItems.MANA_CRYSTAL.get(), 1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 20, 32))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.ABYSSITE_SHARD.get(), 6, 10))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.SOUL_CRYSTAL.get(), 8, 14))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.SHADOW_ESSENCE.get(), 10, 16))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.ABYSSITE_UPGRADE_SMITHING_TEMPLATE.get(), 1, 2))
                .withPool(drop(ModItems.GEMSTONE.get(), 4, 8)));
        // Erzmagier (in jedem ihrer Türme einer): die Zaubertafel selten (auch beim ersten Sieg); der Manakristall nur beim
        // ersten eigenen Sieg; dazu ein wenig Gold, Aetherit und vielleicht ein verzaubertes Buch
        for (DragonType type : DragonType.values()) {
            EntityType<?> mage = ModEntities.MAGES.get(type).get();
            this.add(mage, signature(LootTable.lootTable(), mage,
                    ModItems.SPELL_TABLETS.get(io.github.sirschrolli.kingdomsatwar.magic.Spell.of(type)).get())
                    .withPool(firstOnly(mage, ModItems.MANA_CRYSTAL.get(), 1))
                    .withPool(drop(ModItems.GOLD_COIN.get(), 1, 2))
                    .withPool(drop(ModItems.AETHERIT.get(), 1, 2))
                    .withPool(this.modBook(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Enchantments.LOOT_ARCANE, 15))
                    .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                            .add(LootItem.lootTableItem(net.minecraft.world.item.Items.BOOK)
                                    .apply(net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction
                                            .randomApplicableEnchantment(this.enchantments)))
                            .when(LootItemRandomChanceCondition.randomChance(0.3f))));
        }
        this.add(ModEntities.VINELING.get(), LootTable.lootTable()
                .withPool(drop(Items.VINE, 0, 2))
                .withPool(rare(io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.GLOWCAP.get(), 0.25f, 0.05f)));
        this.add(ModEntities.BANDIT.get(), banditLoot(false));
        ModEntities.REALM_WARRIORS.forEach((role, type) -> this.add(type.get(), this.warriorLoot(role)));
        this.add(ModEntities.BANDIT_ARCHER.get(), banditLoot(true));
        // der Hauptmann einer gesuchten Bande (2.3.2): wie seine Leute – den Siegelring lässt er immer fallen (im Code)
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Bounty.BANDIT_CAPTAIN.get(), banditLoot(false));
        // die Elstern (2.0): ein paar Münzen, manchmal eine Rauchkugel; ihre Anführerin fällt nicht
        this.add(io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.THIEF.get(), banditLoot(false)
                .withPool(rare(io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.SMOKE_BALL.get(), 0.3f, 0.05f)));
        this.add(io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.MAGPIE.get(), LootTable.lootTable());
        // Piraten (3.1.3): ein paar Münzen, Rum, Fisch oder Pulver; der Kapitän Gold und Silber – und manchmal die Schatzkarte
        // (das Entermesser fällt über die Ausrüstung, selten)
        this.add(ModEntities.PIRATE.get(), LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(ModItems.BRONZE_COIN.get())
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.between(0, 3)))
                                .apply(EnchantedCountIncreaseFunction.lootingMultiplier(this.enchantments, ContextFloatProviders.between(0.0f, 1.0f)))))
                .withPool(LootPool.lootPool()
                        .setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(io.github.sirschrolli.kingdomsatwar.registry.Cuisine.RUM.get()).setWeight(2))
                        .add(LootItem.lootTableItem(Items.COD).setWeight(3)
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 2))))
                        .add(LootItem.lootTableItem(Items.GUNPOWDER).setWeight(2)
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 2))))
                        .add(LootItem.lootTableItem(Items.GOLD_NUGGET).setWeight(2)
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 3))))
                        .add(EmptyLootItem.emptyItem().setWeight(6))));
        this.add(ModEntities.PIRATE_CAPTAIN.get(), LootTable.lootTable()
                .withPool(material(ModItems.SILVER_COIN.get(), 1, 3))
                .withPool(rare(ModItems.GOLD_COIN.get(), 0.25f, 0.05f))
                .withPool(chance(io.github.sirschrolli.kingdomsatwar.registry.Cuisine.RUM.get(), 0.5f))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.2f, 0.03f))
                .withPool(ModChestLootProvider.pirateMap(this.output.lookup(net.minecraft.core.registries.Registries.STRUCTURE), 0.23f)));

        // Eigene Hof- und Weidetiere: dieselbe Beute wie die Vanilla-Tiere (Wolle nach Farbe, Braten im Feuer …)
        this.add(ModEntities.CATTLE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.COW));
        this.add(ModEntities.FARM_PIG.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.PIG));
        this.add(ModEntities.FARM_SHEEP.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.SHEEP));
        this.add(ModEntities.FARM_CHICKEN.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.CHICKEN));
        this.add(ModEntities.FARM_HORSE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.HORSE));
        this.add(ModEntities.WARHORSE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.HORSE));
        this.add(ModEntities.FARM_DONKEY.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.DONKEY));
        this.add(ModEntities.FARM_MULE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.MULE));
        this.add(ModEntities.FARM_GOAT.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.GOAT));
        this.add(ModEntities.HARE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.RABBIT));
        // Eigene Wildtiere: Beute wie die Vanilla-Tiere, die sie ersetzen
        this.add(ModEntities.WOLF.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.WOLF));
        this.add(ModEntities.FOX.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.FOX));
        this.add(ModEntities.BEAR.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.POLAR_BEAR));
        this.add(ModEntities.PANDA.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.PANDA));
        this.add(ModEntities.CAT.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.CAT));
        this.add(ModEntities.WILDCAT.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.OCELOT));
        this.add(ModEntities.PARROT.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.PARROT));
        this.add(ModEntities.BEE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.BEE));
        this.add(ModEntities.BAT.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.BAT));
        this.add(ModEntities.ARMADILLO.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.ARMADILLO));
        this.add(ModEntities.CAMEL.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.CAMEL));
        this.add(ModEntities.LLAMA.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.LLAMA));
        this.add(ModEntities.TRADER_LLAMA.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.TRADER_LLAMA));
        // Eigene Monster (E4a): Beute wie bei Vanilla (Bedingungen wie aufgeladener Kriecher, Plattenspieler-Disc greifen mit)
        this.add(ModEntities.ZOMBIE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.ZOMBIE));
        this.add(ModEntities.HUSK.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.HUSK));
        this.add(ModEntities.DROWNED.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.DROWNED));
        this.add(ModEntities.ZOMBIE_VILLAGER.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.ZOMBIE_VILLAGER));
        this.add(ModEntities.SKELETON.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.SKELETON));
        this.add(ModEntities.STRAY.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.STRAY));
        this.add(ModEntities.BOGGED.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.BOGGED));
        this.add(ModEntities.PARCHED.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.PARCHED));
        this.add(ModEntities.CREEPER.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.CREEPER));
        this.add(ModEntities.SPIDER.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.SPIDER));
        this.add(ModEntities.CAVE_SPIDER.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.CAVE_SPIDER));
        this.add(ModEntities.SLIME.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.SLIME));
        this.add(ModEntities.SULFUR_CUBE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.SULFUR_CUBE));
        this.add(ModEntities.WITCH.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.WITCH));
        this.add(ModEntities.PHANTOM.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.PHANTOM));
        this.add(ModEntities.SILVERFISH.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.SILVERFISH));
        this.add(ModEntities.ZOMBIE_HORSE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.ZOMBIE_HORSE));
        this.add(ModEntities.SKELETON_HORSE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.SKELETON_HORSE));
        this.add(ModEntities.CAMEL_HUSK.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.CAMEL_HUSK));
        // übrige Monster (E4b): Beute wie bei Vanilla (Totem, Banner des Hauptmanns, Schwämme, Windruten, Katalysator …)
        this.add(ModEntities.PILLAGER.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.PILLAGER));
        this.add(ModEntities.VINDICATOR.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.VINDICATOR));
        this.add(ModEntities.EVOKER.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.EVOKER));
        this.add(ModEntities.ILLUSIONER.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.ILLUSIONER));
        this.add(ModEntities.VEX.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.VEX));
        this.add(ModEntities.RAVAGER.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.RAVAGER));
        this.add(ModEntities.GUARDIAN.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.GUARDIAN));
        this.add(ModEntities.ELDER_GUARDIAN.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.ELDER_GUARDIAN));
        this.add(ModEntities.BREEZE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.BREEZE));
        this.add(ModEntities.CREAKING.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.CREAKING));
        this.add(ModEntities.WARDEN.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.WARDEN));
        // Wassertiere (E4c): Beute wie bei Vanilla (Fische, Knochenmehl, Tinte, Schuppen …)
        this.add(ModEntities.COD.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.COD));
        this.add(ModEntities.SALMON.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.SALMON));
        this.add(ModEntities.PUFFERFISH.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.PUFFERFISH));
        this.add(ModEntities.TROPICAL_FISH.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.TROPICAL_FISH));
        this.add(ModEntities.SQUID.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.SQUID));
        this.add(ModEntities.GLOW_SQUID.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.GLOW_SQUID));
        this.add(ModEntities.DOLPHIN.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.DOLPHIN));
        // Golems und Wichtel (E4d): Eisen und Mohn, Schneebälle, Kupfer – wie bei Vanilla
        this.add(ModEntities.IRON_GOLEM.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.IRON_GOLEM));
        this.add(ModEntities.SNOW_GOLEM.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.SNOW_GOLEM));
        this.add(ModEntities.COPPER_GOLEM.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.COPPER_GOLEM));
        this.add(ModEntities.ALLAY.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.ALLAY));
        this.add(ModEntities.SNIFFER.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.SNIFFER));
        this.add(ModEntities.HAPPY_GHAST.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.HAPPY_GHAST));
        this.add(ModEntities.WANDERING_TRADER.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.WANDERING_TRADER));
        this.add(ModEntities.PIGLIN.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.PIGLIN));
        this.add(ModEntities.PIGLIN_BRUTE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.PIGLIN_BRUTE));
        this.add(ModEntities.ZOMBIFIED_PIGLIN.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.ZOMBIFIED_PIGLIN));
        this.add(ModEntities.HOGLIN.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.HOGLIN));
        this.add(ModEntities.ZOGLIN.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.ZOGLIN));
        this.add(ModEntities.STRIDER.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.STRIDER));
        this.add(ModEntities.GHAST.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.GHAST));
        this.add(ModEntities.BLAZE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.BLAZE));
        this.add(ModEntities.MAGMA_CUBE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.MAGMA_CUBE));
        // Brandgebein: Kohle, Knochen und selten sein Schädel; den Netherstern lässt der Aschenkönig selbst fallen (wie der Wither)
        this.add(ModEntities.WITHER_SKELETON.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.WITHER_SKELETON));
        this.add(ModEntities.WITHER.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.WITHER));
        // Wesen des Ends (E5c): Enderperlen wie gewohnt
        this.add(ModEntities.ENDERMAN.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.ENDERMAN));
        this.add(ModEntities.ENDERMITE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.ENDERMITE));
        this.add(ModEntities.SHULKER.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.SHULKER));
        this.add(ModEntities.TURTLE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.TURTLE));
        this.add(ModEntities.AXOLOTL.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.AXOLOTL));
        this.add(ModEntities.FROG.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.FROG));
        this.add(ModEntities.TADPOLE.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.TADPOLE));
        this.add(ModEntities.NAUTILUS.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.NAUTILUS));
        this.add(ModEntities.ZOMBIE_NAUTILUS.get(), vanillaLoot(net.minecraft.world.entity.EntityTypes.ZOMBIE_NAUTILUS));

        // Tiere der eigenen Biome (0.85): der Schneeleopard lässt nichts zurück
        this.add(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.SNOW_LEOPARD.get(), LootTable.lootTable());
        this.add(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.PRIMEVAL_ELK.get(), LootTable.lootTable()
                .withPool(meat(ModItems.VENISON.get(), 2, 4))
                .withPool(drop(Items.LEATHER, 1, 3)));
        // das Mammut (3.4.4): viel Fleisch und Leder, dazu manchmal ein Knochen
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Legends.MAMMOTH.get(), LootTable.lootTable()
                .withPool(meat(Items.BEEF, 3, 5))
                .withPool(drop(Items.LEATHER, 2, 5))
                .withPool(drop(Items.BONE, 0, 2)));
        // die Riesenschildkröte (3.4.5): Seegras aus dem Maul, selten ein Schildkrötenschild (nur, wenn ein Spieler sie besiegt)
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Legends.GIANT_TURTLE.get(), LootTable.lootTable()
                .withPool(drop(Items.SEAGRASS, 1, 3))
                .withPool(rare(Items.TURTLE_SCUTE, 0.35f, 0.1f)));
        // die Zentauren (3.4.6): ein paar Pfeile aus dem Köcher und Leder (den Bogen selten, wie bei Skeletten)
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Legends.CENTAUR.get(), LootTable.lootTable()
                .withPool(drop(Items.ARROW, 0, 2))
                .withPool(drop(Items.LEATHER, 0, 2)));
        // das Trüffelschwein (3.4.7): ein schlankes Schwein, also etwas weniger Fleisch als ein gewöhnliches
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Legends.TRUFFLE_PIG.get(), LootTable.lootTable()
                .withPool(meat(Items.PORKCHOP, 1, 2)));
        // der Bluthund (3.4.8): wie ein Wolf ohne Beute
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Legends.BLOODHOUND.get(), LootTable.lootTable());
        // die Brieftaube (3.4.9): eine Feder
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Legends.CARRIER_PIGEON.get(), LootTable.lootTable()
                .withPool(drop(Items.FEATHER, 0, 1)));
        this.add(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.STORM_GULL.get(), LootTable.lootTable()
                .withPool(drop(Items.FEATHER, 0, 2)));
        this.add(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.GRIFFIN.get(), LootTable.lootTable()
                .withPool(drop(Items.FEATHER, 2, 5))
                .withPool(drop(Items.LEATHER, 0, 2)));
        // 0.86
        this.add(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.EMBER_SALAMANDER.get(), LootTable.lootTable()
                .withPool(drop(Items.MAGMA_CREAM, 0, 1)));
        this.add(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.MIRE_SNAPPER.get(), LootTable.lootTable()
                .withPool(drop(Items.TURTLE_SCUTE, 0, 1)));
        this.add(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.FLAMINGO.get(), LootTable.lootTable()
                .withPool(drop(Items.FEATHER, 0, 2)));
        this.add(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.BUTTERFLY.get(), LootTable.lootTable());
        // 2.5.4: Rabe und Eule – ein paar Federn
        this.add(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.RAVEN.get(), LootTable.lootTable()
                .withPool(drop(Items.FEATHER, 0, 1)));
        this.add(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.OWL.get(), LootTable.lootTable()
                .withPool(drop(Items.FEATHER, 0, 2)));

        // Wilde Kreaturen
        this.add(ModEntities.WILD_BOAR.get(), LootTable.lootTable()
                .withPool(meat(Items.PORKCHOP, 1, 3))
                .withPool(drop(Items.LEATHER, 0, 2)));
        this.add(ModEntities.DEER.get(), LootTable.lootTable()
                .withPool(meat(ModItems.VENISON.get(), 1, 3))
                .withPool(drop(Items.LEATHER, 0, 2)));
        this.add(ModEntities.GOOSE.get(), LootTable.lootTable()
                .withPool(drop(Items.FEATHER, 1, 3))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.Provisions.RAW_GOOSE.get(), 1, 1)));   // seit 2.0 (vorher ein rohes Huhn)
        this.add(ModEntities.WILL_O_WISP.get(), LootTable.lootTable()
                .withPool(drop(ModItems.WISP_DUST.get(), 1, 2)));
        this.add(ModEntities.CAVE_TROLL.get(), LootTable.lootTable()
                .withPool(drop(Items.LEATHER, 1, 3))
                .withPool(drop(Items.IRON_NUGGET, 3, 8))
                .withPool(drop(Items.BONE, 0, 2))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.12f, 0.04f))
                .withPool(rare(ModItems.TROLL_CLUB.get(), 0.08f, 0.03f)));
        this.add(ModEntities.LINDWORM.get(), LootTable.lootTable()
                .withPool(drop(ModItems.DRAGON_SCALES.get(DragonType.EARTH).get(), 1, 3))
                .withPool(drop(Items.BONE, 1, 3))
                .withPool(rare(ModItems.DRACONIUM.get(), 0.1f, 0.03f)));

        // Neue Monster (0.69) – seit 1.3 (seltenere Monsterbeute) geben sie ihre Teile nur noch halb so oft
        this.add(ModEntities.WEREWOLF.get(), LootTable.lootTable()
                .withPool(drop(Items.LEATHER, 1, 3))
                .withPool(drop(Items.BONE, 0, 2))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.06f, 0.02f))
                .withPool(rare(io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.WEREWOLF_PELT.get(), 0.3f, 0.06f))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.WEREWOLF_CLAW.get(), 0, 1)));
        // der Vampir (2.0): der Schmuck eines Edelmanns, ein Edelstein, selten ein Fläschchen Blut
        this.add(ModEntities.VAMPIRE.get(), LootTable.lootTable()
                .withPool(drop(Items.GOLD_NUGGET, 1, 4))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.08f, 0.03f))
                .withPool(rare(io.github.sirschrolli.kingdomsatwar.registry.ModItems.BLOOD_VIAL.get(), 0.3f, 0.06f)));
        this.add(ModEntities.MIRE_SHAMBLER.get(), LootTable.lootTable()
                .withPool(drop(Items.CLAY_BALL, 1, 3))
                .withPool(drop(Items.MUD, 0, 2))
                .withPool(drop(Items.SLIME_BALL, 0, 1))
                .withPool(rare(Items.LILY_PAD, 0.25f, 0.05f))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.BOG_ROOT.get(), 0, 1))
                .withPool(rare(io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.BOG_HEART.get(), 0.15f, 0.04f)));
        this.add(ModEntities.EMBER_WYRM.get(), LootTable.lootTable()
                .withPool(drop(Items.MAGMA_CREAM, 1, 3))
                .withPool(rare(Items.BLAZE_POWDER, 0.3f, 0.08f))
                .withPool(rare(ModItems.DRAGON_SCALES.get(DragonType.FIRE).get(), 0.08f, 0.03f))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.EMBER_SCALE.get(), 0, 2))
                .withPool(rare(io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.EMBER_FANG.get(), 0.2f, 0.05f)));
        this.add(ModEntities.ASH_WRAITH.get(), LootTable.lootTable()
                .withPool(drop(Items.GUNPOWDER, 0, 2))
                .withPool(drop(Items.BONE, 0, 1))
                .withPool(rare(Items.GHAST_TEAR, 0.08f, 0.03f))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.SOUL_ASH.get(), 0, 1))
                .withPool(rare(io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.ASH_VEIL.get(), 0.15f, 0.04f)));
        // Monster der Schattenwelt und des Ends (0.71)
        this.add(ModEntities.SOUL_HERON.get(), LootTable.lootTable()
                .withPool(drop(Items.FEATHER, 1, 3))
                .withPool(drop(Items.BONE, 0, 1))
                .withPool(rare(ShadowItems.SOUL_CRYSTAL.get(), 0.1f, 0.03f)));
        this.add(ModEntities.NIGHT_RAM.get(), LootTable.lootTable()
                .withPool(drop(Items.MUTTON, 1, 3))
                .withPool(drop(Items.WOOL.pick(net.minecraft.world.item.DyeColor.BLACK), 0, 2))
                .withPool(drop(ShadowItems.NIGHT_CRYSTAL_SHARD.get(), 1, 3)));
        this.add(ModEntities.RIFT_HOUND.get(), LootTable.lootTable()
                .withPool(rare(Items.ENDER_PEARL, 0.35f, 0.08f))
                .withPool(drop(Items.AMETHYST_SHARD, 0, 2))
                .withPool(rare(ShadowItems.SHADOW_ESSENCE.get(), 0.15f, 0.04f)));
        this.add(ModEntities.CHORUS_MAW.get(), LootTable.lootTable()
                .withPool(drop(Items.CHORUS_FRUIT, 1, 3))
                .withPool(drop(Items.POPPED_CHORUS_FRUIT, 0, 1))
                .withPool(rare(Items.CHORUS_FLOWER, 0.2f, 0.05f)));

        // Kreaturen der Schattenwelt
        this.add(ModEntities.SHADE_STALKER.get(), LootTable.lootTable()
                .withPool(drop(ShadowItems.SHADOW_ESSENCE.get(), 0, 2))
                .withPool(rare(ShadowItems.SOUL_CRYSTAL.get(), 0.05f, 0.02f)));
        this.add(ModEntities.CRYSTAL_CRAWLER.get(), LootTable.lootTable()
                .withPool(drop(ShadowItems.NIGHT_CRYSTAL_SHARD.get(), 1, 3))
                .withPool(rare(ShadowItems.SOUL_CRYSTAL.get(), 0.04f, 0.02f)));
        this.add(ModEntities.NIGHT_WING.get(), LootTable.lootTable()
                .withPool(drop(Items.PHANTOM_MEMBRANE, 0, 2))
                .withPool(drop(ShadowItems.SHADOW_ESSENCE.get(), 0, 1)));
        this.add(ModEntities.MOON_STAG.get(), LootTable.lootTable()
                .withPool(meat(ModItems.VENISON.get(), 1, 3))
                .withPool(drop(Items.LEATHER, 0, 2))
                .withPool(drop(ShadowItems.NIGHT_CRYSTAL_SHARD.get(), 0, 1)));
        this.add(ModEntities.GLIMMER_MOTH.get(), LootTable.lootTable()
                .withPool(drop(Items.GLOWSTONE_DUST, 0, 1)));
        // Wesen der Leere
        this.add(ModEntities.VOID_MAW.get(), LootTable.lootTable()
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get(), 1, 2))
                .withPool(drop(Items.ENDER_PEARL, 0, 1))
                .withPool(rare(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_BLOOM.get(), 0.2f, 0.05f)));
        this.add(ModEntities.SHARD_WARDEN.get(), LootTable.lootTable()
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get(), 3, 6))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.ASTRAL_MARBLE.base().get(), 2, 5))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_CRYSTAL.get(), 1, 2))
                .withPool(rare(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.CHISELED_ASTRAL_MARBLE.get(), 0.25f, 0.05f)));
        this.add(ModEntities.DISTORTLING.get(), LootTable.lootTable()
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get(), 0, 2))
                .withPool(rare(Items.ENDER_PEARL, 0.3f, 0.05f)));
        // der Zerbrochene König: immer seine Krone und der Rissschlüssel (der Weg in den Abgrund), dazu Kristalle und Schätze
        // der Alten
        this.add(ModEntities.SHATTERED_KING.get(), LootTable.lootTable()
                .withPool(exactly(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.SHATTERED_CROWN.get(), 1))
                .withPool(exactly(io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.RIFT_KEY.get(), 1))
                .withPool(this.modBook(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Enchantments.LOOT_ARCANE, 100))
                .withPool(heartsOnce(1))
                .withPool(exactly(ModItems.MANA_CRYSTAL.get(), 1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 10, 18))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get(), 10, 16))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_CRYSTAL.get(), 4, 8))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.CHISELED_ASTRAL_MARBLE.get(), 2, 4))
                .withPool(drop(ModItems.GEMSTONE.get(), 3, 6)));
        // der Weltenfresser: die Beute des stärksten Wesens der Mod (liegt nach dem Sieg auf dem Ring im Norden)
        this.add(ModEntities.WORLD_EATER.get(), LootTable.lootTable()
                .withPool(exactly(io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.WORLD_SPEAR.get(), 1))
                .withPool(exactly(io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.WORLD_EATER_TROPHY.get(), 1))
                .withPool(exactly(io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks.CREATOR_SPARK.get(), 1))
                .withPool(heartsOnce(2))
                .withPool(exactly(ModItems.MANA_CRYSTAL.get(), 2))
                .withPool(this.modBook(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Enchantments.LOOT_ARCANE, 100))
                .withPool(drop(ModItems.GOLD_COIN.get(), 20, 32))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.WORLD_SEAM.get(), 6, 12))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.CHISELED_CHAOS_STONE.get(), 4, 8))
                .withPool(drop(ModItems.GEMSTONE.get(), 6, 10)));
        this.add(ModEntities.STAR_RAY.get(), LootTable.lootTable()
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.STARDUST.get(), 1, 3))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_BLOOM.get(), 0, 1)));
        // die Wale lassen nichts fallen: Niemand soll sie jagen
        for (var kind : io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleKind.values()) {
            this.add(io.github.sirschrolli.kingdomsatwar.registry.Whales.type(kind), LootTable.lootTable());
        }
        // Wesen des Meeres
        this.add(ModEntities.MANTA_RAY.get(), LootTable.lootTable()
                .withPool(drop(net.minecraft.world.item.Items.PRISMARINE_CRYSTALS, 0, 2)));
        this.add(ModEntities.GLOW_JELLYFISH.get(), LootTable.lootTable()
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.GLOW_JELLY.get(), 0, 1)));
        this.add(ModEntities.SHARK.get(), LootTable.lootTable()
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.SHARK_TOOTH.get(), 1, 3))
                .withPool(meat(net.minecraft.world.item.Items.COD, 0, 2)));
        this.add(ModEntities.ANGLERFISH.get(), LootTable.lootTable()
                .withPool(rare(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.ANGLER_LURE.get(), 0.6f, 0.1f))
                .withPool(drop(net.minecraft.world.item.Items.PRISMARINE_SHARD, 0, 2)));
        // die bösen Fische der Tiefe (2.0)
        this.add(io.github.sirschrolli.kingdomsatwar.registry.DeepFish.GULPER.get(), LootTable.lootTable()
                .withPool(rare(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.ANGLER_LURE.get(), 0.9f, 0.05f))
                .withPool(drop(net.minecraft.world.item.Items.BONE, 2, 5))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.PEARL.get(), 1, 3))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE.get(), 0, 2)));
        this.add(io.github.sirschrolli.kingdomsatwar.registry.DeepFish.STORM_EEL.get(), LootTable.lootTable()
                .withPool(drop(net.minecraft.world.item.Items.PRISMARINE_CRYSTALS, 1, 3))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.GLOW_JELLY.get(), 0, 1)));
        this.add(ModEntities.GIANT_CRAB.get(), LootTable.lootTable()
                .withPool(meat(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.CRAB_MEAT.get(), 1, 2))
                .withPool(rare(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.CRAB_CLAW.get(), 0.2f, 0.05f)));
        // Karkinos (mit dem Gezeitenhorn zurückzurufen): der Gezeiten-Speer bricht im Tod aus seiner Kuppel (nicht in der
        // Beute – selten, sonst zerspringt er); Gezeitenhorn und Herz des Meeres selten; der Herzkristall auch nur
        // selten; sonst wenig
        EntityType<?> karkinos = ModEntities.REEF_COLOSSUS.get();
        this.add(karkinos, LootTable.lootTable()
                .withPool(chance(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.TIDE_HORN.get(), RARE))
                .withPool(chance(net.minecraft.world.item.Items.HEART_OF_THE_SEA, RARE))
                .withPool(hearts(1))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.CRAB_CLAW.get(), 0, 1))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.CRAB_MEAT.get(), 1, 3))
                .withPool(drop(net.minecraft.world.item.Items.PRISMARINE_CRYSTALS, 2, 4))
                .withPool(drop(net.minecraft.world.item.Items.NAUTILUS_SHELL, 0, 1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 1, 2))
                .withPool(drop(ModItems.GEMSTONE.get(), 0, 1)));
        // der Kraken (0.91, mit dem Gezeitenhorn zurückzurufen): die Krakenangel selten (auch beim ersten Sieg), das Herz des
        // Meeres selten; der Herzkristall nur selten; Tinte, ein Nautilus und wenig aus den Wracks
        EntityType<?> kraken = ModEntities.KRAKEN.get();
        this.add(kraken, signature(LootTable.lootTable(), kraken,
                io.github.sirschrolli.kingdomsatwar.registry.FishingItems.rod(io.github.sirschrolli.kingdomsatwar.fishing.RodType.KRAKEN))
                .withPool(hearts(1))
                .withPool(chance(net.minecraft.world.item.Items.HEART_OF_THE_SEA, RARE))
                .withPool(drop(net.minecraft.world.item.Items.INK_SAC, 3, 6))
                .withPool(drop(net.minecraft.world.item.Items.GLOW_INK_SAC, 1, 3))
                .withPool(drop(net.minecraft.world.item.Items.NAUTILUS_SHELL, 0, 1))
                .withPool(drop(net.minecraft.world.item.Items.PRISMARINE_CRYSTALS, 2, 5))
                .withPool(drop(net.minecraft.world.item.Items.DIAMOND, 0, 1))
                .withPool(drop(ModItems.GEMSTONE.get(), 0, 1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 2, 3)));
        // Wesen des Feenreichs: Feen lassen beim Sterben Feenstaub, Pilzlinge Laternenpilze, Dornwichte Stöcke und Dornen
        this.add(ModEntities.FAIRY.get(), LootTable.lootTable()
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_DUST.get(), 0, 1)));
        this.add(ModEntities.FAE_WISP.get(), LootTable.lootTable()
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_DUST.get(), 0, 1))
                .withPool(drop(ModItems.WISP_DUST.get(), 1, 2)));
        this.add(ModEntities.MUSHROOMLING.get(), LootTable.lootTable()
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.LANTERN_MUSHROOM.get(), 0, 2)));
        this.add(ModEntities.THORN_WIGHT.get(), LootTable.lootTable()
                .withPool(drop(net.minecraft.world.item.Items.STICK, 1, 3))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.THORNBRIAR.get(), 0, 2))
                .withPool(rare(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_DUST.get(), 0.25f, 0.05f))
                .withPool(drop(ModItems.SILVER_COIN.get(), 0, 2)));
        // Noctua, die Mottenkönigin (auf dem Altar spinnt sich nach jedem Sieg ein neuer Kokon): die Feen-Elytren selten (auch
        // beim ersten Sieg); der Herzkristall nur selten; Feenstaub, Mottenseide und ein wenig Gold; ihre
        // Mondfalter verglimmen ohne Beute
        EntityType<?> noctua = ModEntities.MOTH_QUEEN.get();
        this.add(noctua, jewel(signature(LootTable.lootTable(), noctua, io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_ELYTRA.get()),
                io.github.sirschrolli.kingdomsatwar.accessory.Accessory.MOTH_QUEEN_BRACELET)
                .withPool(hearts(1))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_DUST.get(), 2, 4))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.MOTH_SILK.get(), 1, 2))
                .withPool(drop(ModItems.GEMSTONE.get(), 0, 1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 1, 2)));
        this.add(ModEntities.MOON_MOTH.get(), LootTable.lootTable());
        // Iridia, der Schmetterlings-Boss (2.0): ihre Flügel, ihre Klinge und das Ei der kleinen Raupe selten (wie jedes Sonderstück); sicher sind die Schillerschuppen: Aus ihnen schmiedet man nach zwei
        // Siegen, was das Glück einem nicht gab
        EntityType<?> iridia = io.github.sirschrolli.kingdomsatwar.registry.Iridia.IRIDIA.get();
        this.add(iridia, signature(signature(signature(LootTable.lootTable(), iridia, io.github.sirschrolli.kingdomsatwar.registry.Iridia.WINGS.get()),
                iridia, io.github.sirschrolli.kingdomsatwar.registry.Iridia.BLADE.get()), iridia, io.github.sirschrolli.kingdomsatwar.registry.Iridia.LITTLE.get())
                .withPool(hearts(1))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.Iridia.SCALE.get(), 4, 6))
                .withPool(drop(ModItems.GOLD_COIN.get(), 2, 4)));
        // der Steinhüter (mit Mondstein neu zu wecken) – seine Rüstung ist die Mondsteinrüstung: der Hüterhammer selten (auch beim
        // ersten Sieg); der Herzkristall nur selten; sonst nur Werkstoff der Rüstung, maßvoll
        // (Mondstein für etwa ein Teil, Feenstaub); seine Felsbrocken zerschellen ohne Beute
        EntityType<?> keeper = ModEntities.STONE_KEEPER.get();
        this.add(keeper, signature(LootTable.lootTable(), keeper, io.github.sirschrolli.kingdomsatwar.registry.FaeGear.KEEPER_MAUL.get())
                .withPool(hearts(1))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.MOONSTONE.get(), 3, 5))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_DUST.get(), 1, 2)));
        // die Meerhexe (0.97, mit einer Perle neu zu wecken) – ihre Rüstung ist die Aquamarinrüstung: der Hexenstab selten
        // (auch beim ersten Sieg); der Herzkristall nur selten; sonst nur Werkstoff der Rüstung,
        // maßvoll (Aquamarin für etwa ein Teil, manchmal eine Perle); ihre Tinte hinterlässt nichts
        EntityType<?> witch = ModEntities.SEA_WITCH.get();
        this.add(witch, jewel(signature(LootTable.lootTable(), witch, io.github.sirschrolli.kingdomsatwar.registry.SeaWitch.WITCH_STAFF.get()),
                io.github.sirschrolli.kingdomsatwar.accessory.Accessory.SEA_WITCH_BRACELET)
                .withPool(hearts(1))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE.get(), 3, 5))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.PEARL.get(), 0, 1)));
        // der Seelenhirte (0.98, mit einem Seelenkristall neu zu wecken) – seine Rüstung ist die Dämmerrüstung: der Hirtenstab
        // selten (auch beim ersten Sieg); der Herzkristall nur selten; sonst nur Werkstoff der
        // Rüstung, maßvoll (Dämmerquarz für etwa ein Teil); seine Irrlichter hinterlassen nichts
        EntityType<?> shepherd = ModEntities.SOUL_SHEPHERD.get();
        this.add(shepherd, jewel(signature(LootTable.lootTable(), shepherd, io.github.sirschrolli.kingdomsatwar.registry.SoulShepherd.CROOK.get()),
                io.github.sirschrolli.kingdomsatwar.accessory.Accessory.SHEPHERD_RING)
                .withPool(hearts(1))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ.get(), 2, 4)));
        // die Sternenweberin (0.99, mit Himmelseisen neu zu wecken) – ihre Rüstung ist die Sternenwandlerrüstung: der
        // Sternenbogen selten (auch beim ersten Sieg); der Herzkristall nur selten; sonst nur Werkstoff
        // der Rüstung, maßvoll (Himmelseisen für etwa ein Teil, manchmal ein Leerensplitter); ihre Brut, ihre Netzballen und
        // Pfeile hinterlassen nichts
        EntityType<?> weaver = ModEntities.STAR_WEAVER.get();
        this.add(weaver, jewel(signature(LootTable.lootTable(), weaver, io.github.sirschrolli.kingdomsatwar.registry.StarWeaver.STAR_BOW.get()),
                io.github.sirschrolli.kingdomsatwar.accessory.Accessory.STAR_WEAVER_BRACELET)
                .withPool(hearts(1))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_INGOT.get(), 3, 5))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get(), 0, 1)));
        // der Stundenwächter (1.1, mit Chronit neu zu wecken) – seine Rüstung ist die Zeitwächterrüstung: der Minutenzeiger selten
        // (auch beim ersten Sieg); der Herzkristall nur selten; sonst nur Werkstoff der Rüstung,
        // maßvoll (Chronit für etwa ein Teil); seine Zahnräder und das Pendel hinterlassen nichts
        EntityType<?> warden = ModEntities.HOUR_WARDEN.get();
        this.add(warden, jewel(signature(LootTable.lootTable(), warden, io.github.sirschrolli.kingdomsatwar.registry.ClockTower.MINUTE_HAND.get()),
                io.github.sirschrolli.kingdomsatwar.accessory.Accessory.HOUR_WARDEN_BELT)
                .withPool(hearts(1))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT.get(), 3, 5)));
        // Malleus, der Glutschmied (ein Netheritbarren facht den Amboss wieder an): der Glutspeer selten (auch beim ersten
        // Sieg); der Herzkristall nur selten; Glutklumpen, ein wenig Gold und selten Netheritschrott; seine
        // Glutklumpen zerplatzen ohne Beute
        EntityType<?> malleus = ModEntities.GLUTSCHMIED.get();
        this.add(malleus, jewel(signature(LootTable.lootTable(), malleus, io.github.sirschrolli.kingdomsatwar.registry.ForgeBlocks.GLUT_SPEAR.get()),
                io.github.sirschrolli.kingdomsatwar.accessory.Accessory.GLUTSMITH_BRACELET)
                .withPool(hearts(1))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.ForgeBlocks.MOLTEN_GLOB.get(), 1, 2))
                .withPool(rare(net.minecraft.world.item.Items.NETHERITE_SCRAP, 0.15f, 0.03f))
                .withPool(drop(net.minecraft.world.item.Items.GOLD_INGOT, 1, 2))
                .withPool(drop(ModItems.GEMSTONE.get(), 0, 1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 1, 2)));
        // Ignara, die Flammenpriesterin (ein Feueropal entzündet den Flammenaltar neu): die Flammenpeitsche selten (auch beim
        // ersten Sieg); der Herzkristall nur selten; sonst nur Feueropale – der Werkstoff der Glutwandler-
        // Rüstung – in maßvoller Menge; ihre Opalsplitter zerspringen ohne Beute
        EntityType<?> ignara = ModEntities.IGNARA.get();
        this.add(ignara, signature(LootTable.lootTable(), ignara, io.github.sirschrolli.kingdomsatwar.registry.FlameSanctuary.FLAME_WHIP.get())
                .withPool(hearts(1))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL.get(), 2, 4)));
        // Phasmor, der Leerwandlerkönig (ein Phasit entzündet den Leerenthron neu): die Phasenklinge selten (auch beim ersten
        // Sieg); der Herzkristall nur selten; sonst nur Phasit – der Werkstoff der Rüstung der Leerwandler – in maßvoller Menge;
        // seine Trugbilder zerfallen ohne Beute
        EntityType<?> phasmor = ModEntities.PHASMOR.get();
        this.add(phasmor, jewel(signature(LootTable.lootTable(), phasmor, io.github.sirschrolli.kingdomsatwar.registry.PhaseSanctuary.PHASE_BLADE.get()),
                io.github.sirschrolli.kingdomsatwar.accessory.Accessory.PHASMOR_RING)
                .withPool(hearts(1))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT.get(), 2, 4)));
        // Sordin, der Kantor der Stille (ein Hallkristall weckt das Orgelpult neu): die Stimmgabel selten (auch beim ersten Sieg);
        // der Herzkristall nur selten; sonst nur Hallkristall – der Werkstoff der Rüstung der Lauscher – in maßvoller Menge
        EntityType<?> sordin = ModEntities.SORDIN.get();
        this.add(sordin, signature(LootTable.lootTable(), sordin, io.github.sirschrolli.kingdomsatwar.registry.CathedralGear.TUNING_FORK.get())
                .withPool(hearts(1))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL.get(), 2, 4)));
        // Kuno von Rabenfels, der Raubritter (ein schwarzes Banner am leeren Pfahl ruft ihn zurück): der Morgenstern selten (auch
        // beim ersten Sieg); der Herzkristall nur selten; sonst ein wenig Raubgut – Stahl, etwas Gold und wenige Münzen
        EntityType<?> robberKnight = ModEntities.ROBBER_KNIGHT.get();
        this.add(robberKnight, jewel(signature(LootTable.lootTable(), robberKnight,
                io.github.sirschrolli.kingdomsatwar.registry.CastleGear.MORNING_STAR.get()), io.github.sirschrolli.kingdomsatwar.accessory.Accessory.RAVEN_SIGNET)
                .withPool(hearts(1))
                .withPool(drop(ModItems.STEEL_INGOT.get(), 1, 3))
                .withPool(drop(net.minecraft.world.item.Items.GOLD_INGOT, 1, 2))
                .withPool(drop(ModItems.GOLD_COIN.get(), 1, 3))
                .withPool(drop(net.minecraft.world.item.Items.SADDLE, 0, 1)));
        // Ventor, der Gladiator der Winde (wer die Käfige der Arena erneut bezwingt, fordert ihn wieder): der Sturmdreizack selten
        // (auch beim ersten Sieg); der Herzkristall nur selten; dazu seine Wurfnetze, Böenruten und Windkugeln, etwas Kupfer und
        // wenige Münzen
        EntityType<?> ventor = ModEntities.VENTOR.get();
        this.add(ventor, signature(LootTable.lootTable(), ventor, io.github.sirschrolli.kingdomsatwar.registry.ArenaGear.STORM_TRIDENT.get())
                .withPool(hearts(1))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.ArenaGear.GLADIATOR_NET.get(), 1, 3))
                .withPool(drop(net.minecraft.world.item.Items.BREEZE_ROD, 1, 3))
                .withPool(drop(net.minecraft.world.item.Items.WIND_CHARGE, 2, 6))
                .withPool(drop(net.minecraft.world.item.Items.COPPER_INGOT, 2, 5))
                .withPool(drop(ModItems.GOLD_COIN.get(), 1, 3)));
        // Quetzara, die Gefiederte Schlange (ein Goldblock auf dem leeren Altar ruft sie zurück): der Schlangenzahn selten (auch beim
        // ersten Sieg); der Herzkristall nur selten; dazu Quetzalfedern, Smaragde, etwas Gold und wenige Münzen
        EntityType<?> quetzara = ModEntities.QUETZARA.get();
        this.add(quetzara, signature(LootTable.lootTable(), quetzara, io.github.sirschrolli.kingdomsatwar.registry.SerpentGear.SERPENT_FANG.get())
                .withPool(hearts(1))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.SerpentGear.QUETZAL_FEATHER.get(), 1, 3))
                .withPool(drop(net.minecraft.world.item.Items.EMERALD, 1, 3))
                .withPool(drop(net.minecraft.world.item.Items.GOLD_INGOT, 1, 2))
                .withPool(drop(ModItems.GOLD_COIN.get(), 1, 3)));
        // Asteria, die Sternenreiterin (ein Endkristall entzündet den Sternstein neu): Lanze und Schwingen ihres Rochens selten
        // (auch beim ersten Sieg); der Herzkristall nur selten; Sternsplitter und ein wenig aus dem End
        EntityType<?> asteria = ModEntities.ASTERIA.get();
        LootTable.Builder asteriaLoot = signature(LootTable.lootTable(), asteria, io.github.sirschrolli.kingdomsatwar.registry.StarBlocks.STAR_LANCE.get());
        this.add(asteria, signature(asteriaLoot, asteria, io.github.sirschrolli.kingdomsatwar.registry.StarBlocks.STAR_WINGS.get())
                .withPool(hearts(1))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.StarBlocks.STAR_SHARD.get(), 1, 2))
                .withPool(drop(net.minecraft.world.item.Items.ENDER_PEARL, 0, 1))
                .withPool(drop(net.minecraft.world.item.Items.CHORUS_FRUIT, 0, 2))
                .withPool(drop(net.minecraft.world.item.Items.GOLD_INGOT, 1, 2))
                .withPool(drop(ModItems.GEMSTONE.get(), 0, 1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 1, 3)));
        // MissMystik, die Feen-Zauberkünstlerin (Feenstaub in den Zylinder ruft sie zurück): Kartendeck und Zylinder selten
        // (auch beim ersten Sieg); der Herzkristall nur selten; Feenstaub, Amethyst und ein wenig Gold
        EntityType<?> mystik = ModEntities.MISS_MYSTIK.get();
        LootTable.Builder mystikLoot = signature(LootTable.lootTable(), mystik, io.github.sirschrolli.kingdomsatwar.registry.MystikBlocks.MYSTIC_DECK.get());
        this.add(mystik, signature(mystikLoot, mystik, io.github.sirschrolli.kingdomsatwar.registry.MystikBlocks.MYSTIC_TOP_HAT.get())
                .withPool(hearts(1))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_DUST.get(), 1, 2))
                .withPool(drop(net.minecraft.world.item.Items.AMETHYST_SHARD, 1, 2))
                .withPool(drop(net.minecraft.world.item.Items.GOLD_INGOT, 0, 2))
                .withPool(drop(ModItems.GEMSTONE.get(), 0, 1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 1, 2)));
        // Schrolli der Schöpfer (ein neuer Schöpferfunke ruft ihn erneut): Zepter, Schwingen, Heiligenschein und Ringe selten
        // (auch beim ersten Sieg); Herz- und Manakristalle nur beim ersten eigenen Sieg; Goldapfel und Totem selten; dazu ein
        // Netherstern, ein Buch des Arkanen und Schätze, maßvoll (liegen vor seinem Thron)
        EntityType<?> schrolli = ModEntities.SCHROLLI.get();
        LootTable.Builder schrolliLoot = LootTable.lootTable();
        for (ItemLike gear : new ItemLike[] {io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks.CREATOR_SCEPTER.get(),
                io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks.CREATOR_WINGS.get(),
                io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks.CREATOR_HALO.get(),
                io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks.CREATOR_RINGS.get()}) {
            schrolliLoot = signature(schrolliLoot, schrolli, gear);
        }
        this.add(schrolli, schrolliLoot
                .withPool(hearts(3))
                .withPool(firstOnly(schrolli, ModItems.MANA_CRYSTAL.get(), 3))
                .withPool(chance(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE, 0.25f))
                .withPool(chance(net.minecraft.world.item.Items.TOTEM_OF_UNDYING, RARE))
                .withPool(exactly(net.minecraft.world.item.Items.NETHER_STAR, 1))
                .withPool(this.modBook(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Enchantments.LOOT_ARCANE, 100))
                .withPool(exactly(net.minecraft.world.item.Items.NETHERITE_INGOT, 1))
                .withPool(exactly(net.minecraft.world.item.Items.DIAMOND_BLOCK, 1))
                .withPool(drop(net.minecraft.world.item.Items.GOLD_BLOCK, 1, 3))
                .withPool(drop(ModItems.GEMSTONE.get(), 2, 4))
                .withPool(drop(ModItems.GOLD_COIN.get(), 6, 12)));
        // Anni der Troll (ein Redstoneblock startet den Fehlerkern neu): Bannhammer und Fehlerflügel selten (auch beim ersten
        // Sieg); der Herzkristall nur selten; ein paar Fehlersplitter und Redstone aus der kaputten Welt
        EntityType<?> anni = ModEntities.ANNI_TROLL.get();
        LootTable.Builder anniLoot = signature(LootTable.lootTable(), anni, io.github.sirschrolli.kingdomsatwar.registry.AnniBlocks.BANNHAMMER.get());
        this.add(anni, signature(anniLoot, anni, io.github.sirschrolli.kingdomsatwar.registry.AnniBlocks.GLITCH_WINGS.get())
                .withPool(hearts(1))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.AnniBlocks.GLITCH_SHARD.get(), 1, 2))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.AnniBlocks.MISSING_BLOCK.get(), 0, 1))
                .withPool(drop(net.minecraft.world.item.Items.REDSTONE, 2, 4))
                .withPool(drop(net.minecraft.world.item.Items.DIAMOND, 0, 1))
                .withPool(drop(ModItems.GEMSTONE.get(), 0, 1))
                .withPool(drop(ModItems.GOLD_COIN.get(), 2, 3)));
        // Umbrer lassen nichts fallen (wie Dorfbewohner), Wächter ein wenig Mondsilber
        this.add(ModEntities.UMBRER.get(), LootTable.lootTable());
        this.add(ModEntities.UMBRER_GUARD.get(), LootTable.lootTable()
                .withPool(drop(ShadowItems.MOONSILVER_NUGGET.get(), 0, 3)));
        // das Meervolk (0.93): Meerjungfrauen lassen nichts fallen, Tritonwachen ein paar Prismarinscherben
        this.add(ModEntities.MERMAID.get(), LootTable.lootTable());
        this.add(ModEntities.TRITON.get(), LootTable.lootTable()
                .withPool(drop(net.minecraft.world.item.Items.PRISMARINE_SHARD, 0, 3)));
        // die Mini-Bosse der Hallen der Tiefe (1.15): je ein paar Münzen und Edelsteine, ihr Sonderstück nicht immer, der
        // Herzkristall nur selten (die Mod soll schwer sein)
        this.add(ModEntities.BROOD_MOTHER.get(), LootTable.lootTable()
                .withPool(drop(Items.STRING, 4, 8))
                .withPool(drop(Items.SPIDER_EYE, 1, 3))
                .withPool(drop(Items.FERMENTED_SPIDER_EYE, 0, 1))
                .withPool(material(ModItems.SILVER_COIN.get(), 2, 4))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.4f, 0.05f))
                .withPool(hearts(1)));
        this.add(ModEntities.CRYPT_KING.get(), LootTable.lootTable()
                .withPool(drop(Items.BONE, 3, 6))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 3))
                .withPool(material(ModItems.GEMSTONE.get(), 1, 2))
                .withPool(chance(ModItems.GEMSTONE_CROWN.get(), 0.2f))
                .withPool(hearts(1)));
        this.add(ModEntities.RUNE_WARDEN.get(), LootTable.lootTable()
                .withPool(drop(Items.IRON_INGOT, 3, 6))
                .withPool(drop(Items.AMETHYST_SHARD, 2, 5))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 2))
                .withPool(material(ModItems.GEMSTONE.get(), 1, 2))
                .withPool(chance(ModItems.RUNES.get(DragonType.EARTH).get(), 0.35f))
                .withPool(ModChestLootProvider.runeStone(0.5f))   // seit 3.6.0: ein Runenstein der Runenschmiede
                .withPool(hearts(1)));
        this.add(ModEntities.TROLL_FATHER.get(), LootTable.lootTable()
                .withPool(drop(Items.LEATHER, 2, 5))
                .withPool(drop(Items.IRON_NUGGET, 6, 12))
                .withPool(drop(Items.GOLD_INGOT, 1, 2))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 2))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.5f, 0.05f))
                .withPool(chance(ModItems.TROLL_CLUB.get(), 0.35f))
                .withPool(hearts(1)));
        // die Herren des Sandgrabs (3.3.3): karg wie die anderen – ein wenig Lapis und Gold, Münzen, selten ein Edelstein
        this.add(ModEntities.JACKAL_WARDEN.get(), LootTable.lootTable()
                .withPool(drop(Items.BONE, 1, 3))
                .withPool(drop(Items.LAPIS_LAZULI, 1, 3))
                .withPool(material(ModItems.SILVER_COIN.get(), 2, 4))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.4f, 0.05f))
                .withPool(hearts(1)));
        this.add(ModEntities.SAND_PHARAOH.get(), LootTable.lootTable()
                .withPool(drop(Items.GOLD_NUGGET, 4, 10))
                .withPool(drop(Items.LAPIS_LAZULI, 2, 4))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 3))
                .withPool(material(ModItems.GEMSTONE.get(), 1, 2))
                .withPool(hearts(1)));
        // die Herren des Spinnennests (3.3.4): Fäden und Spinnenaugen, Münzen, selten ein Edelstein
        this.add(ModEntities.SPIDER_KNIGHT.get(), LootTable.lootTable()
                .withPool(drop(Items.STRING, 2, 4))
                .withPool(drop(Items.SPIDER_EYE, 1, 2))
                .withPool(material(ModItems.SILVER_COIN.get(), 2, 4))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.4f, 0.05f))
                .withPool(hearts(1)));
        this.add(ModEntities.SPIDER_QUEEN.get(), LootTable.lootTable()
                .withPool(drop(Items.STRING, 3, 6))
                .withPool(drop(Items.FERMENTED_SPIDER_EYE, 1, 2))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 3))
                .withPool(material(ModItems.GEMSTONE.get(), 1, 2))
                .withPool(hearts(1)));
        // die Herren der Pilzhöhle (3.3.5): Pilze und Pilzlicht, Münzen, selten ein Edelstein
        this.add(ModEntities.FUNGAL_COLOSSUS.get(), LootTable.lootTable()
                .withPool(drop(Items.BROWN_MUSHROOM, 2, 4))
                .withPool(drop(Items.MOSS_BLOCK, 1, 2))
                .withPool(material(ModItems.SILVER_COIN.get(), 2, 4))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.4f, 0.05f))
                .withPool(hearts(1)));
        this.add(ModEntities.MYCELIUM_MOTHER.get(), LootTable.lootTable()
                .withPool(drop(Items.SHROOMLIGHT, 1, 3))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.GLOWCAP.get().asItem(), 2, 4))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 3))
                .withPool(material(ModItems.GEMSTONE.get(), 1, 2))
                .withPool(hearts(1)));
        // die Herren des Uhrwerks (3.3.6): Kupfer, Messingteile (Uhrwerk) und Münzen, selten ein Edelstein
        this.add(ModEntities.BRASS_SENTINEL.get(), LootTable.lootTable()
                .withPool(drop(Items.COPPER_INGOT, 3, 6))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCKWORK.get().asItem(), 0, 1))
                .withPool(material(ModItems.SILVER_COIN.get(), 2, 4))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.4f, 0.05f))
                .withPool(hearts(1)));
        this.add(ModEntities.CLOCKMAKER.get(), LootTable.lootTable()
                .withPool(drop(Items.CLOCK, 1, 1))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCKWORK.get().asItem(), 1, 2))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 3))
                .withPool(material(ModItems.GEMSTONE.get(), 1, 2))
                .withPool(hearts(1)));
        // Asterion, der Minotaurus (3.1.1): Leder, Knochen seiner Opfer, Bronze und ein wenig Gold, die Labrys nicht immer
        this.add(ModEntities.MINOTAUR.get(), LootTable.lootTable()
                .withPool(drop(Items.LEATHER, 2, 4))
                .withPool(drop(Items.BONE, 2, 5))
                .withPool(drop(Items.COPPER_INGOT, 2, 4))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 2))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.4f, 0.05f))
                .withPool(chance(io.github.sirschrolli.kingdomsatwar.registry.Adventures.LABRYS.get(), 0.35f))
                .withPool(hearts(1)));
        // Malachor, der Nekromant (3.5.0): Knochen und Kerzen, ein wenig Gold, manchmal ein Schädel und selten ein Edelstein
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Foes.NECROMANCER.get(), LootTable.lootTable()
                .withPool(drop(Items.BONE, 2, 5))
                .withPool(drop(Items.DYED_CANDLE.green(), 0, 2))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 2))
                .withPool(chance(Items.SKELETON_SKULL, 0.25f))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.4f, 0.05f))
                .withPool(hearts(1)));
        // Polyphem, der Zyklop (3.5.1): Hammelfleisch und Wolle seiner Herde, Leder, ein wenig Gold, selten ein Edelstein
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Foes.CYCLOPS.get(), LootTable.lootTable()
                .withPool(drop(Items.MUTTON, 2, 4))
                .withPool(drop(Items.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE), 1, 3))
                .withPool(drop(Items.LEATHER, 1, 3))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 2))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.4f, 0.05f))
                .withPool(hearts(1)));
        // der Wilde Jäger (3.5.2): Leder und Felle seiner Jagd, Phantomhaut, ein wenig Gold, selten ein Edelstein; seine Reiter und
        // Hunde sind nur Geister und lassen nichts zurück
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Foes.WILD_HUNTSMAN.get(), LootTable.lootTable()
                .withPool(drop(Items.LEATHER, 2, 4))
                .withPool(drop(Items.RABBIT_HIDE, 1, 3))
                .withPool(drop(Items.PHANTOM_MEMBRANE, 1, 2))
                .withPool(material(ModItems.GOLD_COIN.get(), 2, 3))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.4f, 0.05f))
                .withPool(hearts(1)));
        // der Urkriecher (2.0): reichlich Schwarzpulver, was auf ihm wuchs, und was sich in hundert Jahren unter ihm sammelt
        this.add(io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities.URKRIECHER.get(), LootTable.lootTable()
                .withPool(drop(Items.GUNPOWDER, 8, 16))
                .withPool(drop(Items.TNT, 1, 3))
                .withPool(drop(Items.OAK_SAPLING, 2, 4))
                .withPool(drop(Items.MOSS_BLOCK, 3, 7))
                .withPool(drop(Items.EMERALD, 2, 5))
                .withPool(drop(Items.DIAMOND, 1, 3))
                .withPool(material(ModItems.GOLD_COIN.get(), 3, 6))
                .withPool(chance(Items.CREEPER_HEAD, 0.5f))
                .withPool(chance(Items.GOLDEN_APPLE, 0.5f))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.6f, 0.05f))
                .withPool(hearts(1)));
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Foes.GHOST_RIDER.get(), LootTable.lootTable());
        this.add(io.github.sirschrolli.kingdomsatwar.registry.Foes.GHOST_HOUND.get(), LootTable.lootTable());
        // das Spiegelbild (3.2.2): was es führt, ist nur eine Abschrift und zerspringt mit ihm; manchmal bleibt eine Scherbe
        this.add(ModEntities.MIRROR_IMAGE.get(), LootTable.lootTable()
                .withPool(chance(io.github.sirschrolli.kingdomsatwar.registry.Mirrors.MIRROR_SHARD.get(), 0.5f)));
        // Manuel der Dungeon Master (3.2.8, nur auf der höchsten Stufe): sein Würfel immer (es gibt ihn nur bei ihm), dazu Gold und
        // Edelsteine; der Herzkristall nur selten
        this.add(ModEntities.DUNGEON_MASTER.get(), LootTable.lootTable()
                .withPool(exactly(io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.MASTER_DIE.get(), 1))
                .withPool(material(ModItems.GOLD_COIN.get(), 3, 6))
                .withPool(material(ModItems.GEMSTONE.get(), 1, 3))
                .withPool(hearts(1)));
        this.realmLords();
    }

    /**
     * Die Hüter der Wunder der Dimensionen (2.0): Stoffe ihrer Welt, Münzen und Edelsteine, ihr Relikt (ein episches Zubehör)
     * nicht immer – nur, wenn ein Spieler sie besiegt, mit Plünderung etwas öfter –, der Herzkristall nur selten.
     */
    private void realmLords() {
        java.util.function.Function<io.github.sirschrolli.kingdomsatwar.accessory.Accessory, LootPool.Builder> relic =
                accessory -> this.rare(io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems.get(accessory), RELIC_CHANCE, 0.05f);
        // Gorrak, der Kerkermeister (Nether)
        this.add(ModEntities.GORRAK.get(), LootTable.lootTable()
                .withPool(drop(Items.GOLD_INGOT, 2, 4))
                .withPool(drop(Items.IRON_CHAIN, 1, 3))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL.get(), 1, 2))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 3))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.5f, 0.05f))
                .withPool(relic.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.JAILER_BRACELET))
                .withPool(hearts(1)));
        // der Gartenhüter (End)
        this.add(ModEntities.CHORUS_WARDEN.get(), LootTable.lootTable()
                .withPool(drop(Items.CHORUS_FRUIT, 3, 6))
                .withPool(drop(Items.ENDER_PEARL, 1, 3))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT.get(), 1, 2))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 3))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.5f, 0.05f))
                .withPool(relic.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.CHORUS_RING))
                .withPool(hearts(1)));
        // der Archivar (Schattenwelt): Bücher, manchmal mit einer Verzauberung der Mod
        this.add(ModEntities.SHADOW_ARCHIVIST.get(), LootTable.lootTable()
                .withPool(drop(Items.BOOK, 2, 4))
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.MOONSILVER_NUGGET.get(), 3, 6))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ.get(), 1, 2))
                .withPool(this.modBook(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Enchantments.LOOT_ARCANE, 30))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 3))
                .withPool(relic.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.ARCHIVIST_AMULET))
                .withPool(hearts(1)));
        // der verzerrte Wärter (Leere)
        this.add(ModEntities.VOID_KEEPER.get(), LootTable.lootTable()
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get(), 2, 4))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_INGOT.get(), 1, 2))
                .withPool(drop(Items.GLOWSTONE_DUST, 2, 5))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 3))
                .withPool(rare(ModItems.GEMSTONE.get(), 0.5f, 0.05f))
                .withPool(relic.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.BEACON_RING))
                .withPool(hearts(1)));
        // der Kettenfürst (Abgrund)
        this.add(ModEntities.CHAIN_LORD.get(), LootTable.lootTable()
                .withPool(drop(Items.BONE, 3, 6))
                .withPool(drop(Items.IRON_CHAIN, 2, 4))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_INGOT.get(), 1, 1))
                .withPool(rare(io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT.get(), 0.4f, 0.05f))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 3))
                .withPool(relic.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.CHAIN_BELT))
                .withPool(hearts(1)));
        // Kapitän Schwarzflut (Urmeer): der Schatz eines Kapitäns
        this.add(ModEntities.GHOST_CAPTAIN.get(), LootTable.lootTable()
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.PEARL.get(), 1, 3))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE.get(), 1, 2))
                .withPool(drop(Items.GOLD_NUGGET, 6, 12))
                .withPool(chance(Items.NAUTILUS_SHELL, 0.5f))
                .withPool(material(ModItems.GOLD_COIN.get(), 2, 4))
                .withPool(relic.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.CAPTAIN_AMULET))
                .withPool(hearts(1)));
        // die Dornenkönigin (Feenreich)
        this.add(ModEntities.THORN_QUEEN.get(), LootTable.lootTable()
                .withPool(drop(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_DUST.get(), 2, 4))
                .withPool(drop(Items.ROSE_BUSH, 1, 2))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ.get(), 1, 2))
                .withPool(material(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.MOONSTONE.get(), 1, 2))
                .withPool(material(ModItems.GOLD_COIN.get(), 1, 3))
                .withPool(relic.apply(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.ROSE_BRACELET))
                .withPool(hearts(1)));
    }

    /** Fleisch: wird gebraten, wenn das Tier brennend stirbt; Plünderung bringt mehr. */
    private LootPool.Builder meat(ItemLike item, int min, int max) {
        return LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(item)
                        .apply(SetItemCountFunction.setCount(ContextIntProviders.between(min, max)))
                        .apply(SmeltItemFunction.smelted().when(this.shouldSmeltLoot()))
                        .apply(EnchantedCountIncreaseFunction.lootingMultiplier(this.enchantments, ContextFloatProviders.between(0.0f, 1.0f))));
    }

    /** Ein Buch mit einer Verzauberung dieser Mod (aus der Beute-Gruppe {@code tag}), mit {@code chance} Prozent. */
    private LootPool.Builder modBook(net.minecraft.tags.TagKey<net.minecraft.world.item.enchantment.Enchantment> tag, int chance) {
        LootPool.Builder pool = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(Items.BOOK).setWeight(chance)
                        .apply(net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction.randomEnchantment()
                                .withOneOf(this.enchantments.getOrThrow(tag))));
        if (chance < 100) {
            pool.add(net.minecraft.world.level.storage.loot.entries.EmptyLootItem.emptyItem().setWeight(100 - chance));
        }
        return pool;
    }

    /**
     * Der erste eigene Sieg über diesen Boss: Der Spieler, der ihn zuletzt getroffen hat, hat ihn genau einmal besiegt – eben
     * jetzt (die Statistik „getötet“ zählt den Sieg schon mit, wenn die Beute fällt – auch für die Mitstreiter, die ihre
     * eigene Beute würfeln). Siehe {@link io.github.sirschrolli.kingdomsatwar.entity.boss.BossLoot}.
     */
    private static LootItemCondition.Builder firstVictory(EntityType<?> boss) {
        return LootItemEntityPropertyCondition.hasProperties(LootContext.EntityTarget.ATTACKING_PLAYER,
                EntityPredicate.Builder.entity().player(PlayerPredicate.Builder.player()
                        .addStat(Stats.ENTITY_KILLED, boss.builtInRegistryHolder(), MinMaxBounds.Ints.exactly(1)).build()));
    }

    /**
     * Die Gegner der Dungeons (3.2.11): maßvolle Beute, die zu ihnen passt – das Wertvolle bringen die Champions (eine Ziehung aus
     * den Dungeontruhen, siehe {@link io.github.sirschrolli.kingdomsatwar.dungeon.DungeonChampions}).
     */
    private void dungeonMonsters() {
        // Gruft
        this.add(ModEntities.GRAVE_WARDEN.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.BONE, 1, 3))
                .withPool(this.drop(net.minecraft.world.item.Items.IRON_NUGGET, 1, 4))
                .withPool(this.rare(net.minecraft.world.item.Items.IRON_INGOT, 0.12f, 0.03f)));
        this.add(ModEntities.CRYPT_CRAWLER.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.ROTTEN_FLESH, 1, 3))
                .withPool(this.drop(net.minecraft.world.item.Items.BONE, 0, 2)));
        this.add(ModEntities.BONE_CALLER.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.BONE, 2, 4))
                .withPool(this.drop(net.minecraft.world.item.Items.BONE_MEAL, 0, 3))
                .withPool(this.rare(net.minecraft.world.item.Items.SOUL_TORCH, 0.25f, 0.05f)));
        this.add(ModEntities.WAILING_SPIRIT.get(), LootTable.lootTable()
                .withPool(this.rare(net.minecraft.world.item.Items.PHANTOM_MEMBRANE, 0.35f, 0.05f))
                .withPool(this.drop(net.minecraft.world.item.Items.STRING, 0, 2)));
        // Schmiede
        this.add(ModEntities.SLAG_GOLEM.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.MAGMA_CREAM, 1, 2))
                .withPool(this.drop(net.minecraft.world.item.Items.IRON_INGOT, 1, 3))
                .withPool(this.rare(net.minecraft.world.item.Items.GOLD_INGOT, 0.15f, 0.04f)));
        this.add(ModEntities.SPARK_IMP.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.BLAZE_POWDER, 0, 2))
                .withPool(this.drop(net.minecraft.world.item.Items.GOLD_NUGGET, 1, 3)));
        this.add(ModEntities.HAMMER_THRALL.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.COAL, 1, 3))
                .withPool(this.drop(net.minecraft.world.item.Items.IRON_NUGGET, 2, 5))
                .withPool(this.rare(net.minecraft.world.item.Items.IRON_INGOT, 0.2f, 0.05f)));
        this.add(ModEntities.SOOT_WING.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.LEATHER, 0, 2))
                .withPool(this.drop(net.minecraft.world.item.Items.CHARCOAL, 0, 2)));
        // Eis
        this.add(ModEntities.FROST_SPIRIT.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.SNOWBALL, 1, 3))
                .withPool(this.drop(net.minecraft.world.item.Items.ICE, 0, 2))
                .withPool(this.rare(net.minecraft.world.item.Items.BLUE_ICE, 0.1f, 0.03f)));
        this.add(ModEntities.ICE_SPIDER.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.STRING, 1, 3))
                .withPool(this.rare(net.minecraft.world.item.Items.SPIDER_EYE, 0.4f, 0.1f))
                .withPool(this.drop(net.minecraft.world.item.Items.SNOWBALL, 0, 2)));
        this.add(ModEntities.RIME_WOLF.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.LEATHER, 0, 2))
                .withPool(this.drop(net.minecraft.world.item.Items.BONE, 0, 2)));
        this.add(ModEntities.FROST_TORTOISE.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.PACKED_ICE, 1, 2))
                .withPool(this.rare(net.minecraft.world.item.Items.TURTLE_SCUTE, 0.25f, 0.05f))
                .withPool(this.rare(net.minecraft.world.item.Items.BLUE_ICE, 0.2f, 0.05f)));
        // Versunken
        this.add(ModEntities.SHELL_WARRIOR.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.PRISMARINE_SHARD, 1, 2))
                .withPool(this.drop(net.minecraft.world.item.Items.COD, 0, 2))
                .withPool(this.rare(net.minecraft.world.item.Items.NAUTILUS_SHELL, 0.12f, 0.03f)));
        this.add(ModEntities.DEEP_EEL.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.SALMON, 1, 2))
                .withPool(this.rare(net.minecraft.world.item.Items.GLOW_INK_SAC, 0.3f, 0.05f)));
        this.add(ModEntities.CORAL_GOLEM.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.PRISMARINE_CRYSTALS, 1, 2))
                .withPool(this.drop(net.minecraft.world.item.Items.BRAIN_CORAL, 0, 2))
                .withPool(this.drop(net.minecraft.world.item.Items.TUBE_CORAL, 0, 2))
                .withPool(this.rare(net.minecraft.world.item.Items.NAUTILUS_SHELL, 0.15f, 0.04f)));
        this.add(ModEntities.SILT_KRAKEN.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.INK_SAC, 1, 3))
                .withPool(this.rare(net.minecraft.world.item.Items.GLOW_INK_SAC, 0.2f, 0.05f)));
        // Sandgrab (seit 3.3.3): karg – Käferschalen sind nichts wert, nur selten ein Splitter Lapis oder ein Goldkorn
        this.add(ModEntities.SCARAB.get(), LootTable.lootTable()
                .withPool(this.rare(net.minecraft.world.item.Items.LAPIS_LAZULI, 0.12f, 0.03f))
                .withPool(this.rare(net.minecraft.world.item.Items.GOLD_NUGGET, 0.25f, 0.05f)));
        this.add(ModEntities.SAND_WRAITH.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.SAND, 1, 2))
                .withPool(this.drop(net.minecraft.world.item.Items.STRING, 0, 2))
                .withPool(this.rare(net.minecraft.world.item.Items.GOLD_NUGGET, 0.3f, 0.05f)));
        // Spinnennest (seit 3.3.4): Spinnlinge sind zu klein für mehr als einen Faden; die Weberinnen tragen Seide
        this.add(ModEntities.SPIDERLING.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.STRING, 0, 1))
                .withPool(this.rare(net.minecraft.world.item.Items.SPIDER_EYE, 0.08f, 0.03f)));
        this.add(ModEntities.WEB_WEAVER.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.STRING, 1, 3))
                .withPool(this.rare(net.minecraft.world.item.Items.SPIDER_EYE, 0.25f, 0.05f))
                .withPool(this.rare(io.github.sirschrolli.kingdomsatwar.registry.NestGear.SILK_BLOCK.get(), 0.08f, 0.03f)));
        // Pilzhöhle (seit 3.3.5): ein Bovist gibt einen braunen Pilz, ein Schreitpilz einen roten – selten ein Stück Pilzlicht
        this.add(ModEntities.SPORE_PUFFER.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.BROWN_MUSHROOM, 0, 1)));
        this.add(ModEntities.SHROOM_WALKER.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.RED_MUSHROOM, 0, 2))
                .withPool(this.rare(net.minecraft.world.item.Items.SHROOMLIGHT, 0.06f, 0.03f)));
        // Uhrwerk (seit 3.3.6): ein Soldat aus Blech gibt ein paar Kupferklumpen, ein Roller etwas Kupfer und selten eine Feder
        this.add(ModEntities.CLOCKWORK_SOLDIER.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.COPPER_NUGGET, 1, 4))
                .withPool(this.rare(net.minecraft.world.item.Items.IRON_NUGGET, 0.25f, 0.05f)));
        this.add(ModEntities.GEAR_ROLLER.get(), LootTable.lootTable()
                .withPool(this.drop(net.minecraft.world.item.Items.COPPER_INGOT, 0, 1))
                .withPool(this.rare(io.github.sirschrolli.kingdomsatwar.registry.ClockworkGear.SPRING_PLATE.get().asItem(), 0.05f, 0.02f)));
    }

    /** So selten fällt das Sonderstück eines Bosses, der mehrfach kommt (und anderes Wertvolle). */
    private static final float RARE = io.github.sirschrolli.kingdomsatwar.entity.boss.BossLoot.SIGNATURE_CHANCE;
    /** So oft lässt ein Hüter eines Wunders sein Relikt fallen (ohne Plünderung). */
    static final float RELIC_CHANCE = 0.35f;

    /** Das Sonderstück eines Bosses, der mehrfach kommt: bei jedem Sieg selten – auch beim ersten (seit 1.1.5). */
    private static LootTable.Builder signature(LootTable.Builder table, EntityType<?> boss, ItemLike item) {
        return table.withPool(chance(item, RARE));
    }

    /**
     * Seit 1.0 Beta 11: das Zubehör, das dieser Boss trägt – so selten wie sein Sonderstück (bei jedem Sieg, auch beim ersten), siehe
     * {@link io.github.sirschrolli.kingdomsatwar.accessory.AccessoryOrigin#BOSS}.
     */
    private static LootTable.Builder jewel(LootTable.Builder table, io.github.sirschrolli.kingdomsatwar.accessory.Accessory accessory) {
        return table.withPool(chance(io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems.get(accessory), RARE));
    }

    /** Ein Stück mit dieser Wahrscheinlichkeit, ohne Plünderung. */
    private static LootPool.Builder chance(ItemLike item, float probability) {
        return LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).add(LootItem.lootTableItem(item))
                .when(LootItemRandomChanceCondition.randomChance(probability));
    }

    /**
     * Herzkristalle eines Bosses, der mehrfach kommt (seit 1.2): bei jedem Sieg eines Spielers, aber jeder nur mit
     * {@link io.github.sirschrolli.kingdomsatwar.entity.boss.BossLoot#HEART_CHANCE} – die Mod soll schwer sein.
     */
    private static LootPool.Builder hearts(int count) {
        return LootPool.lootPool().setRolls(ContextIntProviders.exactly(count))
                .add(LootItem.lootTableItem(ModItems.HEART_CRYSTAL.get())
                        .when(LootItemRandomChanceCondition.randomChance(io.github.sirschrolli.kingdomsatwar.entity.boss.BossLoot.HEART_CHANCE)))
                .when(LootItemKilledByPlayerCondition.killedByPlayer());
    }

    /**
     * Herzkristalle eines Bosses, der nur einmal kommt: jeder mit
     * {@link io.github.sirschrolli.kingdomsatwar.entity.boss.BossLoot#HEART_CHANCE_ONCE} (auch ohne Spieler am Ende einer
     * langen Todesfolge).
     */
    private static LootPool.Builder heartsOnce(int count) {
        return LootPool.lootPool().setRolls(ContextIntProviders.exactly(count))
                .add(LootItem.lootTableItem(ModItems.HEART_CRYSTAL.get()).when(LootItemRandomChanceCondition.randomChance(
                        io.github.sirschrolli.kingdomsatwar.entity.boss.BossLoot.HEART_CHANCE_ONCE)));
    }

    /** Nur beim ersten eigenen Sieg (Manakristalle). */
    private static LootPool.Builder firstOnly(EntityType<?> boss, ItemLike item, int count) {
        return exactly(item, count).when(firstVictory(boss));
    }

    /** Werkstoff einer Rüstung, die zu einem Boss gehört: eine maßvolle Menge, ohne Plünderung. */
    private static LootPool.Builder material(ItemLike item, int min, int max) {
        return LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(item).apply(SetItemCountFunction.setCount(ContextIntProviders.between(min, max))));
    }

    /** Genau so viele – ohne Plünderung (Herz- und Manakristalle sollen sich nicht vermehren lassen). */
    private static LootPool.Builder exactly(ItemLike item, int count) {
        return LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(item).apply(SetItemCountFunction.setCount(ContextIntProviders.exactly(count))));
    }

    private LootPool.Builder drop(ItemLike item, int min, int max) {
        return LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(item)
                        .apply(SetItemCountFunction.setCount(ContextIntProviders.between(min, max)))
                        .apply(EnchantedCountIncreaseFunction.lootingMultiplier(this.enchantments, ContextFloatProviders.between(0.0f, 1.0f))));
    }

    /** Seltene Beute – nur, wenn ein Spieler das Lebewesen besiegt. */
    private LootPool.Builder rare(ItemLike item, float chance, float lootingBonus) {
        return LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(item))
                .when(LootItemKilledByPlayerCondition.killedByPlayer())
                .when(LootItemRandomChanceWithEnchantedBonusCondition.randomChanceAndLootingBoost(this.enchantments, chance, lootingBonus));
    }

    /**
     * Beute der Krieger der fremden Reiche: ein paar Bronzemünzen (Ritter und Hauptmann mehr), Pfeile bei den Schützen,
     * Eisen und Stahl bei den Gerüsteten; der Herrscher hat Gold, Edelsteine und manchmal einen Diamanten bei sich.
     */
    private LootTable.Builder warriorLoot(io.github.sirschrolli.kingdomsatwar.war.WarriorRole role) {
        if (role == io.github.sirschrolli.kingdomsatwar.war.WarriorRole.CHARIOT) {
            // der Streitwagen: Leder vom Geschirr, Eisen und Holz vom Wagen, manchmal das Zaumzeug der Rosse
            return LootTable.lootTable()
                    .withPool(this.drop(Items.LEATHER, 2, 5)).withPool(this.drop(Items.IRON_INGOT, 1, 4)).withPool(this.drop(Items.STICK, 2, 6))
                    .withPool(this.drop(ModItems.BRONZE_COIN.get(), 4, 9)).withPool(this.rare(Items.SADDLE, 0.25f, 0.05f))
                    .withPool(this.rare(Items.IRON_HORSE_ARMOR, 0.12f, 0.03f));
        }
        if (role.beast()) {
            // der Kriegshund: Leder und Eisen von seinem Harnisch
            return LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                            .add(LootItem.lootTableItem(Items.LEATHER).apply(SetItemCountFunction.setCount(ContextIntProviders.between(0, 2)))))
                    .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                            .add(LootItem.lootTableItem(Items.IRON_NUGGET).apply(SetItemCountFunction.setCount(ContextIntProviders.between(0, 3)))));
        }
        int coins = switch (role) {
            case KNIGHT, GREATSWORD, BATTLEMAGE, ASSASSIN, BANNERMAN -> 5;
            case GUARD, DRAGONHUNTER, LANCER -> 6;
            case DRAGON_RIDER -> 9;
            case CAPTAIN -> 8;
            case LORD -> 24;
            default -> 3;
        };
        LootTable.Builder table = LootTable.lootTable()
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(ModItems.BRONZE_COIN.get())
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.between(Math.max(1, coins / 2), coins)))
                                .apply(EnchantedCountIncreaseFunction.lootingMultiplier(this.enchantments,
                                        ContextFloatProviders.between(0.0f, 1.0f)))));
        switch (role) {
            case ARCHER, CROSSBOWMAN, LONGBOWMAN, PAVISIER, DRAGONHUNTER, HORSE_ARCHER, DRAGON_RIDER -> table.withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                    .add(LootItem.lootTableItem(Items.ARROW).apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 5)))));
            // seit 2.0: Heiler haben Verbandszeug und Arznei bei sich, Feuertopfwerfer Pulver und Ton, Kampfmagier Glutstaub, Meuchler Wurfmesser
            case HEALER -> table.withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                    .add(LootItem.lootTableItem(Items.HONEY_BOTTLE).setWeight(3))
                    .add(LootItem.lootTableItem(Items.GOLDEN_CARROT).setWeight(2))
                    .add(LootItem.lootTableItem(Items.STRING).setWeight(3).apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 3))))
                    .add(net.minecraft.world.level.storage.loot.entries.EmptyLootItem.emptyItem().setWeight(4)));
            case FIREPOT -> table.withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                    .add(LootItem.lootTableItem(Items.GUNPOWDER).setWeight(3).apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 2))))
                    .add(LootItem.lootTableItem(Items.CLAY_BALL).setWeight(3).apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 3))))
                    .add(net.minecraft.world.level.storage.loot.entries.EmptyLootItem.emptyItem().setWeight(4)));
            case BATTLEMAGE -> table.withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                    .add(LootItem.lootTableItem(Items.BLAZE_POWDER).setWeight(3).apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 2))))
                    .add(LootItem.lootTableItem(Items.LAPIS_LAZULI).setWeight(3).apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 3))))
                    .add(net.minecraft.world.level.storage.loot.entries.EmptyLootItem.emptyItem().setWeight(4)));
            case ASSASSIN -> table.withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                    .add(LootItem.lootTableItem(io.github.sirschrolli.kingdomsatwar.registry.Knights.THROWING_KNIFE.get()).setWeight(4)
                            .apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 3))))
                    .add(net.minecraft.world.level.storage.loot.entries.EmptyLootItem.emptyItem().setWeight(5)));
            case KNIGHT, CAPTAIN, GUARD, GREATSWORD, HALBERDIER, LANCER, BANNERMAN -> table.withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                    .add(LootItem.lootTableItem(ModItems.STEEL_INGOT.get()).setWeight(2))
                    .add(LootItem.lootTableItem(Items.IRON_INGOT).setWeight(4))
                    .add(net.minecraft.world.level.storage.loot.entries.EmptyLootItem.emptyItem().setWeight(6)));
            case LORD -> table.withPool(LootPool.lootPool().setRolls(ContextIntProviders.between(2, 4))
                    .add(LootItem.lootTableItem(Items.GOLD_INGOT).setWeight(5).apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 3))))
                    .add(LootItem.lootTableItem(ModItems.GEMSTONE.get()).setWeight(3))
                    .add(LootItem.lootTableItem(Items.EMERALD).setWeight(3).apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 3))))
                    .add(LootItem.lootTableItem(Items.DIAMOND).setWeight(1)))
                    .withPool(this.modBook(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Enchantments.LOOT_REALM, 100));
            default -> table.withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                    .add(LootItem.lootTableItem(Items.BREAD).setWeight(2))
                    .add(LootItem.lootTableItem(Items.IRON_NUGGET).setWeight(3).apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 4))))
                    .add(net.minecraft.world.level.storage.loot.entries.EmptyLootItem.emptyItem().setWeight(5)));
        }
        return table;
    }

    private LootTable.Builder banditLoot(boolean archer) {
        LootTable.Builder table = LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(ModItems.BRONZE_COIN.get())
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 4)))
                                .apply(EnchantedCountIncreaseFunction.lootingMultiplier(this.enchantments, ContextFloatProviders.between(0.0f, 1.0f)))))
                .withPool(LootPool.lootPool()
                        .setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(Items.GOLD_NUGGET).setWeight(3)
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 4))))
                        .add(LootItem.lootTableItem(Items.IRON_NUGGET).setWeight(3)
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 5))))
                        .add(LootItem.lootTableItem(Items.BREAD).setWeight(2))
                        .add(LootItem.lootTableItem(Items.LEATHER).setWeight(2))
                        .add(EmptyLootItem.emptyItem().setWeight(4)));
        if (archer) {
            table.withPool(LootPool.lootPool()
                    .setRolls(ContextIntProviders.exactly(1))
                    .add(LootItem.lootTableItem(Items.ARROW)
                            .apply(SetItemCountFunction.setCount(ContextIntProviders.between(0, 3)))
                            .apply(EnchantedCountIncreaseFunction.lootingMultiplier(this.enchantments, ContextFloatProviders.between(0.0f, 1.0f)))));
        }
        table.withPool(this.rare(ModItems.SILVER_COIN.get(), 0.1f, 0.03f));
        return table;
    }

    @Override
    protected Stream<EntityType<?>> getKnownEntityTypes() {
        return ModEntities.ENTITIES.getEntries().stream().map(DeferredHolder::value);
    }

    /** Verweist auf die Beute-Tabelle eines Vanilla-Tiers (die Bedingungen darin greifen auch bei den eigenen Tieren). */
    private LootTable.Builder vanillaLoot(net.minecraft.world.entity.EntityType<?> vanilla) {
        return LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(net.minecraft.world.level.storage.loot.entries.NestedLootTable.lootTableReference(
                        this.lootTables.getOrThrow(vanilla.getDefaultLootTable().orElseThrow()))));
    }
}
