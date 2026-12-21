package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.CryptBladeItem;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.DepthCompassItem;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.DungeonTrophyBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.DungeonTrophyBlockEntity;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.EmberHammerItem;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.FrostSpearItem;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.GraveSickleItem;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.LockedChestBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.ReturnScrollItem;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.RimeBowItem;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SoulChimeItem;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.TideAnchorItem;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.TideDaggerItem;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.TreasureBlock;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Beute der Dungeons (seit 3.2.5) – es gibt sie nur dort: keine Rezepte, kein Händler verkauft sie, keine andere Truhe enthält sie.
 * <ul>
 *   <li><b>Waffen:</b> die Gruftklinge (Untote nehmen mehr Schaden, jeder Treffer heilt ein wenig), der Frostspeer (ein Wurfspeer, der
 *   verlangsamt und jeden dritten Treffer einfriert) und der Gezeitenanker (schwer; auf Rechtsklick fliegt er an der Kette und reißt einen
 *   Gegner heran, im Wasser und im Regen stärker).</li>
 *   <li><b>Die Wächterrüstung:</b> je Teil weniger Schaden durch Fallen, ganz angelegt keinen mehr.</li>
 *   <li><b>Zauber:</b> die Schriftrolle der Heimkehr (aus dem Dungeon hinaus, mit aller Beute), der Gewölbeschlüssel (die Wächter lassen
 *   ihn fallen; er öffnet die verschlossenen Schatztruhen) und das Seelenglöckchen (Monster und Fallen ringsum leuchten auf).</li>
 *   <li><b>Schätze:</b> die Trophäen der vier Endgegner (ihr Bild im Kleinen auf einem Sockel), Goldkelch, Juwelenkrone und
 *   Edelsteinschatulle – zum Aufstellen, und der Händler am Markt kauft sie teuer.</li>
 * </ul>
 * Das Zubehör (Fallenfinder-Amulett, Ring der Spiegelbilder, Talisman der Wahrheit) steht bei
 * {@link io.github.sirschrolli.kingdomsatwar.accessory.Accessory}, die Bücher der Tiefe (vier Verzauberungen) bei
 * {@link io.github.sirschrolli.kingdomsatwar.dungeon.spoils.DungeonEnchantments}; was sie bewirken, bei
 * {@link io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents}.
 */
public final class DungeonSpoils {
    private DungeonSpoils() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    // =====================================================================================
    // Werkstoffe
    // =====================================================================================

    /** Der Stahl der Gruftklinge: wie Diamant, schärfer und zäher. */
    public static final ToolMaterial CRYPT_MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1800, 8.0f, 3.5f, 15,
            ItemTags.DIAMOND_TOOL_MATERIALS);
    /** Das Eis des Frostspeers schmilzt nicht. */
    public static final ToolMaterial FROST_MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1400, 8.0f, 3.0f, 15,
            ItemTags.DIAMOND_TOOL_MATERIALS);
    /** Das Erz des Gezeitenankers: schwer wie Blei, hart wie Diamant. */
    public static final ToolMaterial ANCHOR_MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1700, 6.0f, 3.0f, 12,
            ItemTags.DIAMOND_TOOL_MATERIALS);
    /** Seit 3.2.7: der fahle Seelenstahl der Grabsichel. */
    public static final ToolMaterial SICKLE_MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1600, 8.0f, 3.0f, 15,
            ItemTags.DIAMOND_TOOL_MATERIALS);
    /** Seit 3.2.7: das Schwarzeisen des Glutkernhammers – schwer und kaum zu zerstören. */
    public static final ToolMaterial EMBER_MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 2000, 6.0f, 3.5f, 10,
            ItemTags.DIAMOND_TOOL_MATERIALS);
    /** Seit 3.2.7: das Meersilber des Gezeitendolchs – leicht und scharf. */
    public static final ToolMaterial DAGGER_MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1500, 8.0f, 2.5f, 18,
            ItemTags.DIAMOND_TOOL_MATERIALS);
    /** Seit 3.3.3: die Sonnenbronze des Chepesch – gehärtet in den Gräbern der Wüste. */
    public static final ToolMaterial KHOPESH_MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1600, 8.0f, 3.0f, 15,
            ItemTags.DIAMOND_TOOL_MATERIALS);
    /** Seit 3.3.6: das Uhrmachermessing des Aufziehschlüssels – zäh und fein gearbeitet. */
    public static final ToolMaterial BRASS_MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1700, 8.0f, 3.0f, 16,
            ItemTags.DIAMOND_TOOL_MATERIALS);

    public static final ResourceKey<EquipmentAsset> WARDEN_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, KingdomsAtWar.id("dungeon_warden"));
    /** Die Wächterrüstung: so fest wie Diamant, etwas zäher. */
    public static final ArmorMaterial WARDEN_ARMOR = ModEquipment.material(35, 3, 6, 8, 3, 11, 12, SoundEvents.ARMOR_EQUIP_IRON, 2.5f, 0.05f,
            ItemTags.REPAIRS_DIAMOND_ARMOR, WARDEN_ASSET);

    // =====================================================================================
    // Waffen
    // =====================================================================================

    /** Gruftklinge: dunkler Stahl mit Knochenparierstange; Untote nehmen die Hälfte mehr Schaden, jeder Treffer heilt ein wenig. */
    public static final DeferredItem<CryptBladeItem> CRYPT_BLADE = weapon("crypt_blade", CryptBladeItem::new,
            p -> p.sword(CRYPT_MATERIAL, 3.0f, -2.4f).rarity(Rarity.EPIC));
    /**
     * Frostspeer: ausholen und werfen; verlangsamt, jeder dritte Treffer friert ein. Er zerbricht nie. Er sticht zu wie die Speere
     * von Minecraft (seit 1.0 Beta 12; vorher schlug er wie ein Schwert).
     */
    public static final DeferredItem<FrostSpearItem> FROST_SPEAR = weapon("frost_spear", FrostSpearItem::new,
            p -> p.sword(FROST_MATERIAL, 3.0f, -2.9f).rarity(Rarity.EPIC).component(DataComponents.ATTACK_ANIMATION,
                    new net.minecraft.world.item.component.SwingAnimation(net.minecraft.world.item.SwingAnimationType.STAB, 18)));
    /** Gezeitenanker: schwer und langsam; Rechtsklick wirft ihn an der Kette und reißt einen Gegner heran. */
    public static final DeferredItem<TideAnchorItem> TIDE_ANCHOR = weapon("tide_anchor", TideAnchorItem::new,
            p -> p.sword(ANCHOR_MATERIAL, 5.5f, -3.2f).rarity(Rarity.EPIC));

    // seit 3.2.7: je Dungeonart eine eigene Waffe
    /** Grabsichel (Gruft): fängt die Seelen der Gefallenen; Rechtsklick lässt sie in alle Feinde ringsum fahren. */
    public static final DeferredItem<GraveSickleItem> GRAVE_SICKLE = weapon("grave_sickle", GraveSickleItem::new,
            p -> p.sword(SICKLE_MATERIAL, 2.5f, -2.2f).rarity(Rarity.EPIC));
    /** Glutkernhammer (Schmiede): setzt in Brand; ein Sprungschlag schickt eine Glutwelle über den Boden. */
    public static final DeferredItem<EmberHammerItem> EMBER_HAMMER = weapon("ember_hammer", EmberHammerItem::new,
            p -> p.sword(EMBER_MATERIAL, 5.0f, -3.2f).rarity(Rarity.EPIC).fireResistant());
    /** Raureifbogen (Eis): seine Pfeile verlangsamen, jeder dritte Treffer friert ein. */
    public static final DeferredItem<RimeBowItem> RIME_BOW = weapon("rime_bow", RimeBowItem::new,
            p -> p.durability(900).enchantable(15).rarity(Rarity.EPIC));
    /** Gezeitendolch (Versunkenes): schnell; von hinten, im Wasser und im Regen härter. */
    public static final DeferredItem<TideDaggerItem> TIDE_DAGGER = weapon("tide_dagger", TideDaggerItem::new,
            p -> p.sword(DAGGER_MATERIAL, 1.5f, -1.6f).rarity(Rarity.EPIC));
    /**
     * Seit 3.3.3: Chepesch (Sandgrab) – ein Sichelschwert. Sein Bogen trifft die Gegner neben dem Ziel mit halber Wucht (der Schwunghieb
     * eines Schwerts mit eingebauter Schwungkraft I), und sein Haken reißt Schilde für fünf Sekunden beiseite (wie eine Axt).
     */
    public static final DeferredItem<Item> KHOPESH = weapon("khopesh", Item::new,
            p -> p.sword(KHOPESH_MATERIAL, DungeonSpoils.KHOPESH_DAMAGE, DungeonSpoils.KHOPESH_SPEED).attributes(khopeshAttributes())
                    .component(DataComponents.WEAPON, new net.minecraft.world.item.component.Weapon(1,
                            net.minecraft.world.item.component.Weapon.AXE_DISABLES_BLOCKING_FOR_SECONDS))
                    .rarity(Rarity.EPIC));
    /**
     * Seit 3.3.4: Giftzahn (Spinnennest) – ein Dolch aus dem Fangzahn einer Riesenspinne: schnell, jeder Stich vergiftet, und Vergiftete
     * trifft er härter.
     */
    public static final DeferredItem<io.github.sirschrolli.kingdomsatwar.dungeon.spoils.VenomFangItem> VENOM_FANG = weapon("venom_fang",
            io.github.sirschrolli.kingdomsatwar.dungeon.spoils.VenomFangItem::new, p -> p.sword(DAGGER_MATERIAL, 1.5f, -1.6f).rarity(Rarity.EPIC));
    /**
     * Seit 3.3.5: Sporenkeule (Pilzhöhle) – eine schwere Keule aus versteinertem Pilzstiel mit einem harten Hut als Kopf: Sporen schwächen,
     * wen sie trifft, und wer unter ihr fällt, dessen Sporen heilen den Träger und die Gefährten ringsum.
     */
    public static final DeferredItem<io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SporeClubItem> SPORE_CLUB = weapon("spore_club",
            io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SporeClubItem::new, p -> p.sword(DAGGER_MATERIAL, 4.5f, -3.0f).rarity(Rarity.EPIC));
    /**
     * Seit 3.3.6: Aufziehschlüssel (Uhrwerk) – ein Schlüssel aus Messing, so lang wie ein Schwert: Jeder Treffer zieht ihn auf, beim
     * vierten schnellt die Feder los (mehr Schaden, der Gegner fliegt fort und ist kurz gelähmt).
     */
    public static final DeferredItem<io.github.sirschrolli.kingdomsatwar.dungeon.spoils.WindKeyItem> WIND_KEY = weapon("wind_key",
            io.github.sirschrolli.kingdomsatwar.dungeon.spoils.WindKeyItem::new, p -> p.sword(BRASS_MATERIAL, 3.5f, -2.6f).rarity(Rarity.EPIC));

    public static List<DeferredItem<? extends Item>> weapons() {
        return List.of(CRYPT_BLADE, FROST_SPEAR, TIDE_ANCHOR, GRAVE_SICKLE, EMBER_HAMMER, RIME_BOW, TIDE_DAGGER, KHOPESH, VENOM_FANG, SPORE_CLUB,
                WIND_KEY);
    }

    /** Der Chepesch: Schaden und Tempo wie ein Schwert (etwas langsamer), dazu der halbe Schwunghieb. */
    public static final float KHOPESH_DAMAGE = 3.5f;
    public static final float KHOPESH_SPEED = -2.5f;
    public static final double KHOPESH_SWEEP = 0.5;

    private static net.minecraft.world.item.component.ItemAttributeModifiers khopeshAttributes() {
        var hand = net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND;
        var add = net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE;
        return net.minecraft.world.item.component.ItemAttributeModifiers.builder()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                        Item.BASE_ATTACK_DAMAGE_ID, KHOPESH_DAMAGE + KHOPESH_MATERIAL.attackDamageBonus(), add), hand)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                        Item.BASE_ATTACK_SPEED_ID, KHOPESH_SPEED, add), hand)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.SWEEPING_DAMAGE_RATIO, new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                        KingdomsAtWar.id("khopesh_sweep"), KHOPESH_SWEEP, add), hand)
                .build();
    }

    /** Seit 3.2.7: die Seelen, die eine Grabsichel gefangen hat (0–5). */
    public static final DeferredHolder<net.minecraft.core.component.DataComponentType<?>, net.minecraft.core.component.DataComponentType<Integer>> SOULS =
            ModDataComponents.COMPONENTS.registerComponentType("harvested_souls", builder -> builder
                    .persistent(com.mojang.serialization.Codec.intRange(0, GraveSickleItem.MAX_SOULS))
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));
    /** Seit 3.3.6: wie weit ein Aufziehschlüssel aufgezogen ist (0–3). */
    public static final DeferredHolder<net.minecraft.core.component.DataComponentType<?>, net.minecraft.core.component.DataComponentType<Integer>> WIND =
            ModDataComponents.COMPONENTS.registerComponentType("wind_up", builder -> builder
                    .persistent(com.mojang.serialization.Codec.intRange(0, io.github.sirschrolli.kingdomsatwar.dungeon.spoils.WindKeyItem.WINDS))
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /**
     * Seit 3.2.7: was es nur in den Dungeons einer Art gibt – die Waffen (die drei alten in ihrer Heimat und je eine neue) und das
     * Kleinod der Art.
     */
    public static List<Item> themed(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme theme) {
        return switch (theme) {
            case CRYPT -> List.of(CRYPT_BLADE.get(), GRAVE_SICKLE.get(), AccessoryItems.get(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.DEATHWATCH_RING));
            case FORGE -> List.of(EMBER_HAMMER.get(), AccessoryItems.get(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.FORGE_HEART));
            case ICE -> List.of(FROST_SPEAR.get(), RIME_BOW.get(), AccessoryItems.get(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.FROST_HEART));
            case SUNKEN -> List.of(TIDE_ANCHOR.get(), TIDE_DAGGER.get(), AccessoryItems.get(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.ABYSS_PEARL));
            // seit 3.3.3: der Chepesch und das Skarabäus-Amulett
            case TOMB -> List.of(KHOPESH.get(), AccessoryItems.get(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.SCARAB_AMULET));
            // seit 3.3.4: der Giftzahn und der Ring der Weberin
            case NEST -> List.of(VENOM_FANG.get(), AccessoryItems.get(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.WEAVER_RING));
            // seit 3.3.5: die Sporenkeule und das Myzelamulett
            case FUNGAL -> List.of(SPORE_CLUB.get(), AccessoryItems.get(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.MYCEL_AMULET));
            // seit 3.3.6: der Aufziehschlüssel und die Taschenuhr
            case CLOCKWORK -> List.of(WIND_KEY.get(), AccessoryItems.get(io.github.sirschrolli.kingdomsatwar.accessory.Accessory.POCKET_WATCH));
        };
    }

    // =====================================================================================
    // Die Wächterrüstung
    // =====================================================================================

    public static final DeferredItem<Item> WARDEN_HELMET = armor("dungeon_warden_helmet", ArmorType.HELMET);
    public static final DeferredItem<Item> WARDEN_CHESTPLATE = armor("dungeon_warden_chestplate", ArmorType.CHESTPLATE);
    public static final DeferredItem<Item> WARDEN_LEGGINGS = armor("dungeon_warden_leggings", ArmorType.LEGGINGS);
    public static final DeferredItem<Item> WARDEN_BOOTS = armor("dungeon_warden_boots", ArmorType.BOOTS);

    public static List<DeferredItem<Item>> wardenSet() {
        return List.of(WARDEN_HELMET, WARDEN_CHESTPLATE, WARDEN_LEGGINGS, WARDEN_BOOTS);
    }

    // =====================================================================================
    // Zauber und Schlüssel
    // =====================================================================================

    /** Schriftrolle der Heimkehr: zwei Atemzüge lesen, dann aus dem Dungeon hinaus – mit aller Beute. */
    public static final DeferredItem<ReturnScrollItem> RETURN_SCROLL = item("return_scroll", ReturnScrollItem::new,
            p -> p.stacksTo(4).rarity(Rarity.EPIC), 2);
    /** Gewölbeschlüssel: die Wächter der Dungeons tragen ihn; er öffnet eine verschlossene Schatztruhe (und zerbricht dabei). */
    public static final DeferredItem<Item> VAULT_KEY = item("vault_key", Item::new, p -> p.stacksTo(16).rarity(Rarity.RARE), 2);
    /** Seelenglöckchen: läuten, und alle Monster und Fallen ringsum leuchten auf. */
    public static final DeferredItem<SoulChimeItem> SOUL_CHIME = item("soul_chime", SoulChimeItem::new, p -> p.stacksTo(1).rarity(Rarity.RARE), 2);
    /** Seit 3.2.7: Kompass der Tiefe – zeigt im Dungeon zum Tor des Wächters, danach zur Treppe hinab. */
    public static final DeferredItem<DepthCompassItem> DEPTH_COMPASS = item("depth_compass", DepthCompassItem::new,
            p -> p.stacksTo(1).rarity(Rarity.RARE), 2);
    /** Seit 3.2.8: Manuels Würfel – nur Manuel der Dungeon Master lässt ihn fallen; geworfen bringt er Glück (oder einen Patzer). */
    public static final DeferredItem<io.github.sirschrolli.kingdomsatwar.dungeon.spoils.MasterDieItem> MASTER_DIE = item("master_die",
            io.github.sirschrolli.kingdomsatwar.dungeon.spoils.MasterDieItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC), 3);

    // =====================================================================================
    // Truhen, Trophäen, Schätze
    // =====================================================================================

    /** Die verschlossene Schatztruhe: nur ein Gewölbeschlüssel öffnet sie (dann wird sie eine Truhe mit der besten Beute). */
    public static final DeferredBlock<LockedChestBlock> LOCKED_CHEST = ModBlocks.blockWithItem("dungeon_locked_chest", LockedChestBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(-1.0f, 3600000.0f).noLootTable().noOcclusion().sound(SoundType.WOOD)
                    .pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("dungeon_locked_chest", 2)), ModItems.KINGDOM_TAB);

    public static final DeferredBlock<DungeonTrophyBlock> CRYPT_KING_TROPHY = trophy("crypt_king_trophy",
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.CRYPT_KING.get());
    public static final DeferredBlock<DungeonTrophyBlock> RUNE_WARDEN_TROPHY = trophy("rune_warden_trophy",
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.RUNE_WARDEN.get());
    public static final DeferredBlock<DungeonTrophyBlock> TROLL_FATHER_TROPHY = trophy("troll_father_trophy",
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.TROLL_FATHER.get());
    public static final DeferredBlock<DungeonTrophyBlock> GHOST_CAPTAIN_TROPHY = trophy("ghost_captain_trophy",
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.GHOST_CAPTAIN.get());
    /** Seit 3.3.3: der Sandpharao, Endgegner des Sandgrabs. */
    public static final DeferredBlock<DungeonTrophyBlock> SAND_PHARAOH_TROPHY = trophy("sand_pharaoh_trophy",
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.SAND_PHARAOH.get());
    /** Seit 3.3.4: die Spinnenkönigin, Endgegner des Spinnennests. */
    public static final DeferredBlock<DungeonTrophyBlock> SPIDER_QUEEN_TROPHY = trophy("spider_queen_trophy",
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.SPIDER_QUEEN.get());
    /** Seit 3.3.5: die Myzelmutter, Endgegnerin der Pilzhöhle. */
    public static final DeferredBlock<DungeonTrophyBlock> MYCELIUM_MOTHER_TROPHY = trophy("mycelium_mother_trophy",
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.MYCELIUM_MOTHER.get());
    /** Seit 3.3.6: der Uhrmacher, Endgegner des Uhrwerks. */
    public static final DeferredBlock<DungeonTrophyBlock> CLOCKMAKER_TROPHY = trophy("clockmaker_trophy",
            () -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.CLOCKMAKER.get());

    public static List<DeferredBlock<DungeonTrophyBlock>> trophies() {
        return List.of(CRYPT_KING_TROPHY, RUNE_WARDEN_TROPHY, TROLL_FATHER_TROPHY, GHOST_CAPTAIN_TROPHY, SAND_PHARAOH_TROPHY, SPIDER_QUEEN_TROPHY,
                MYCELIUM_MOTHER_TROPHY, CLOCKMAKER_TROPHY);
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DungeonTrophyBlockEntity>> TROPHY_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("dungeon_trophy", () -> new BlockEntityType<>(DungeonTrophyBlockEntity::new,
                    CRYPT_KING_TROPHY.get(), RUNE_WARDEN_TROPHY.get(), TROLL_FATHER_TROPHY.get(), GHOST_CAPTAIN_TROPHY.get(),
                    SAND_PHARAOH_TROPHY.get(), SPIDER_QUEEN_TROPHY.get(), MYCELIUM_MOTHER_TROPHY.get(), CLOCKMAKER_TROPHY.get()));

    /** Goldkelch: ein schwerer Kelch mit Rubinen. */
    public static final DeferredBlock<TreasureBlock> GOLDEN_CHALICE = treasure("golden_chalice", TreasureBlock.Kind.CHALICE);
    /** Juwelenkrone: eine Krone mit Zacken und Edelsteinen. */
    public static final DeferredBlock<TreasureBlock> JEWELED_CROWN = treasure("jeweled_crown", TreasureBlock.Kind.CROWN);
    /** Edelsteinschatulle: ein Kästchen mit Goldbeschlägen, der Deckel einen Spalt offen, darin funkelt es. */
    public static final DeferredBlock<TreasureBlock> GEM_CASKET = treasure("gem_casket", TreasureBlock.Kind.CASKET);

    public static List<DeferredBlock<TreasureBlock>> treasures() {
        return List.of(GOLDEN_CHALICE, JEWELED_CROWN, GEM_CASKET);
    }

    /** Alle Gegenstände der Dungeonbeute (ohne das Zubehör und die Bücher der Tiefe). */
    public static List<Item> items() {
        List<Item> all = new java.util.ArrayList<>();
        weapons().forEach(item -> all.add(item.get()));
        wardenSet().forEach(item -> all.add(item.get()));
        all.add(RETURN_SCROLL.get());
        all.add(VAULT_KEY.get());
        all.add(SOUL_CHIME.get());
        all.add(DEPTH_COMPASS.get());
        trophies().forEach(block -> all.add(block.get().asItem()));
        treasures().forEach(block -> all.add(block.get().asItem()));
        all.add(LOCKED_CHEST.get().asItem());
        return all;
    }

    /** Ist das Dungeonbeute – ein Gegenstand von hier, ein Zubehör der Dungeons oder ein Buch der Tiefe? */
    public static boolean isSpoil(net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof io.github.sirschrolli.kingdomsatwar.accessory.AccessoryItem accessory && accessory.accessory().dungeon()) {
            return true;
        }
        var stored = stack.get(DataComponents.STORED_ENCHANTMENTS);
        if (stored != null) {
            for (var entry : stored.entrySet()) {
                for (var key : io.github.sirschrolli.kingdomsatwar.dungeon.spoils.DungeonEnchantments.ALL) {
                    if (entry.getKey().is(key)) {
                        return true;
                    }
                }
            }
        }
        return items().contains(stack.getItem());
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static <T extends Item> DeferredItem<T> weapon(String name, Function<Item.Properties, T> factory,
            UnaryOperator<Item.Properties> properties) {
        DeferredItem<T> item = ModItems.ITEMS.registerItem(name, factory,
                () -> properties.apply(new Item.Properties()).component(DataComponents.LORE, ModItems.lore(name, 2)));
        ModItems.EQUIPMENT_TAB.add(item);
        return item;
    }

    private static <T extends Item> DeferredItem<T> item(String name, Function<Item.Properties, T> factory,
            UnaryOperator<Item.Properties> properties, int lore) {
        DeferredItem<T> item = ModItems.ITEMS.registerItem(name, factory,
                () -> properties.apply(new Item.Properties()).component(DataComponents.LORE, ModItems.lore(name, lore)));
        ModItems.EQUIPMENT_TAB.add(item);
        return item;
    }

    private static DeferredItem<Item> armor(String name, ArmorType type) {
        DeferredItem<Item> item = ModItems.ITEMS.registerSimpleItem(name, p -> p.humanoidArmor(WARDEN_ARMOR, type).rarity(Rarity.EPIC)
                .component(DataComponents.LORE, ModItems.lore("dungeon_warden_armor", 2)));
        ModItems.EQUIPMENT_TAB.add(item);
        return item;
    }

    private static DeferredBlock<DungeonTrophyBlock> trophy(String name, Supplier<? extends EntityType<?>> boss) {
        return ModBlocks.blockWithItem(name, p -> new DungeonTrophyBlock(boss, p),
                p -> p.mapColor(MapColor.COLOR_BLACK).strength(2.0f, 6.0f).sound(SoundType.POLISHED_DEEPSLATE).noOcclusion()
                        .pushReaction(PushReaction.POPPED),
                ip -> ip.rarity(Rarity.EPIC).component(DataComponents.LORE, ModItems.lore(name, 1)), ModItems.KINGDOM_TAB);
    }

    private static DeferredBlock<TreasureBlock> treasure(String name, TreasureBlock.Kind kind) {
        return ModBlocks.blockWithItem(name, p -> new TreasureBlock(kind, p),
                p -> p.mapColor(MapColor.GOLD).strength(1.0f, 3.0f).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.POPPED),
                ip -> ip.rarity(Rarity.RARE).component(DataComponents.LORE, ModItems.lore(name, 1)), ModItems.KINGDOM_TAB);
    }
}
