package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityType;

/**
 * Tags der Lebewesen: die feindlichen Schattenwesen (gegen die die Mondsilberklinge besonders hart trifft), der
 * Kristallkriecher als Gliederfüßer (Nemesis der Gliederfüßer wirkt).
 */
public class ModEntityTypeTagsProvider extends TagsProvider<EntityType<?>> {
    public ModEntityTypeTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, Registries.ENTITY_TYPE, lookupProvider, KingdomsAtWar.MODID);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        // vor diesen flieht das Meervolk, die Tritonwachen jagen sie aus dem Dorf (seit 0.93)
        this.tag(ModTags.EntityTypes.MERFOLK_THREATS)
                .add(ModEntities.SHARK.key())
                .add(ModEntities.ANGLERFISH.key())
                .add(io.github.sirschrolli.kingdomsatwar.registry.DeepFish.GULPER.key())
                .add(io.github.sirschrolli.kingdomsatwar.registry.DeepFish.STORM_EEL.key())
                .add(net.minecraft.world.entity.EntityTypes.DROWNED.builtInRegistryHolder().key())
                .add(net.minecraft.world.entity.EntityTypes.GUARDIAN.builtInRegistryHolder().key())
                .add(net.minecraft.world.entity.EntityTypes.ELDER_GUARDIAN.builtInRegistryHolder().key())
                // die Wesen der Mod, die die von Minecraft ersetzen
                .add(ModEntities.DROWNED.key())
                .add(ModEntities.GUARDIAN.key())
                .add(ModEntities.ELDER_GUARDIAN.key());
        // die bösen Fische der Tiefsee (seit 2.0): Der Dreizack mit Harpune trifft sie härter, sie ertrinken nicht und springen in kein Boot
        for (var fish : java.util.List.of(io.github.sirschrolli.kingdomsatwar.registry.DeepFish.GULPER, io.github.sirschrolli.kingdomsatwar.registry.DeepFish.STORM_EEL)) {
            this.tag(EntityTypeTags.AQUATIC).add(fish.key());
            this.tag(EntityTypeTags.CAN_BREATHE_UNDER_WATER).add(fish.key());
            this.tag(EntityTypeTags.CANNOT_BE_PUSHED_ONTO_BOATS).add(fish.key());
        }
        // Werwesen: Mondsilber trifft sie besonders hart
        this.tag(ModTags.EntityTypes.WEREBEASTS).add(ModEntities.WEREWOLF.key());
        // ohne Blut (3.7.5): Widerhaken lassen sie nicht bluten – Golems, Schleime, Glutgeister, Windgeister, Knorze, Schreinlinge,
        // Plagegeister und Wichtel (die der Mod und die von Minecraft, die sie ersetzen), dazu die Golems der Dungeons und der Messingwächter
        for (net.minecraft.world.entity.EntityType<?> type : java.util.List.of(net.minecraft.world.entity.EntityTypes.IRON_GOLEM,
                net.minecraft.world.entity.EntityTypes.SNOW_GOLEM, net.minecraft.world.entity.EntityTypes.COPPER_GOLEM,
                net.minecraft.world.entity.EntityTypes.SLIME, net.minecraft.world.entity.EntityTypes.MAGMA_CUBE,
                net.minecraft.world.entity.EntityTypes.BLAZE, net.minecraft.world.entity.EntityTypes.BREEZE,
                net.minecraft.world.entity.EntityTypes.CREAKING, net.minecraft.world.entity.EntityTypes.SHULKER,
                net.minecraft.world.entity.EntityTypes.VEX, net.minecraft.world.entity.EntityTypes.ALLAY)) {
            this.tag(ModTags.EntityTypes.BLOODLESS).add(type.builtInRegistryHolder().key());
        }
        this.tag(ModTags.EntityTypes.BLOODLESS).add(ModEntities.IRON_GOLEM.key()).add(ModEntities.SNOW_GOLEM.key())
                .add(ModEntities.COPPER_GOLEM.key()).add(ModEntities.SLIME.key()).add(ModEntities.MAGMA_CUBE.key())
                .add(ModEntities.BLAZE.key()).add(ModEntities.BREEZE.key()).add(ModEntities.CREAKING.key()).add(ModEntities.SHULKER.key())
                .add(ModEntities.VEX.key()).add(ModEntities.ALLAY.key()).add(ModEntities.SLAG_GOLEM.key()).add(ModEntities.CORAL_GOLEM.key())
                .add(ModEntities.BRASS_SENTINEL.key());
        this.tag(ModTags.EntityTypes.SHADOW_CREATURES)
                .add(ModEntities.SHADE_STALKER.key())
                .add(ModEntities.CRYSTAL_CRAWLER.key())
                .add(ModEntities.NIGHT_WING.key());
        // Wesen des Feenreichs (werden mit den Wesen ergänzt)
        this.tag(ModTags.EntityTypes.FAE_CREATURES)
                .add(ModEntities.FAIRY.key())
                .add(ModEntities.FAE_WISP.key())
                .add(ModEntities.MUSHROOMLING.key())
                .add(ModEntities.THORN_WIGHT.key())
                .add(ModEntities.MOTH_QUEEN.key())
                .add(ModEntities.MOON_MOTH.key())
                .add(ModEntities.MISS_MYSTIK.key())
                .add(ModEntities.MYSTIK_IMAGE.key());
        this.tag(ModTags.EntityTypes.THORN_IMMUNE)
                .add(ModEntities.THORN_WIGHT.key())
                .add(ModEntities.MOTH_QUEEN.key())
                .add(ModEntities.MOON_MOTH.key())
                .add(ModEntities.MISS_MYSTIK.key())
                .add(ModEntities.MYSTIK_IMAGE.key());
        // Münzen: alle Monster der Oberwelt, des Nethers und des Ends, dazu die feindseligen Wesen der Mod
        var coins = this.tag(ModTags.EntityTypes.DROPS_COINS);
        for (String name : java.util.List.of("zombie", "husk", "drowned", "zombie_villager", "skeleton", "stray", "bogged", "creeper",
                "spider", "cave_spider", "witch", "slime", "phantom", "pillager", "vindicator", "evoker", "ravager", "vex", "illusioner",
                "silverfish", "endermite", "enderman", "guardian", "elder_guardian", "shulker", "breeze", "blaze", "ghast",
                "magma_cube", "wither_skeleton", "piglin_brute", "zombified_piglin", "hoglin", "zoglin", "creaking", "parched",
                "camel_husk")) {
            coins.addOptional(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
                    net.minecraft.resources.Identifier.withDefaultNamespace(name)));
        }
        coins.add(ModEntities.WEREWOLF.key()).add(ModEntities.MIRE_SHAMBLER.key()).add(ModEntities.EMBER_WYRM.key()).add(ModEntities.ASH_WRAITH.key());
        coins.add(ModEntities.SOUL_HERON.key()).add(ModEntities.NIGHT_RAM.key()).add(ModEntities.RIFT_HOUND.key()).add(ModEntities.CHORUS_MAW.key());
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.SOUL_HERON.key());
        // seit 3.0.5: Aus dem Sattel hebt einen Turnierritter nur der Herold (nach einem Meisterstoß), nicht jeder Lanzenstoß
        this.tag(EntityTypeTags.CANNOT_BE_DISMOUNTED_BY_ITEM_USAGE).add(io.github.sirschrolli.kingdomsatwar.registry.Tourneys.TOURNEY_KNIGHT.key());
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.ASH_WRAITH.key());
        coins.add(ModEntities.CAVE_TROLL.key()).add(ModEntities.LINDWORM.key()).add(ModEntities.SHADE_STALKER.key())
                .add(ModEntities.CRYSTAL_CRAWLER.key()).add(ModEntities.NIGHT_WING.key());
        // der Basilisk (3.4.0): Münzen wie die anderen großen Wesen
        coins.add(io.github.sirschrolli.kingdomsatwar.registry.Legends.BASILISK.key());
        // der Yeti (3.4.3): Münzen wie die anderen großen Wesen; er friert nicht und sinkt im Pulverschnee nicht ein
        coins.add(io.github.sirschrolli.kingdomsatwar.registry.Legends.YETI.key());
        this.tag(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES).add(io.github.sirschrolli.kingdomsatwar.registry.Legends.YETI.key());
        this.tag(EntityTypeTags.POWDER_SNOW_WALKABLE_MOBS).add(io.github.sirschrolli.kingdomsatwar.registry.Legends.YETI.key());
        // das Mammut (3.4.4): trägt einen Sattel, friert nicht und stapft über den Pulverschnee
        this.tag(EntityTypeTags.CAN_EQUIP_SADDLE).add(io.github.sirschrolli.kingdomsatwar.registry.Legends.MAMMOTH.key());
        this.tag(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES).add(io.github.sirschrolli.kingdomsatwar.registry.Legends.MAMMOTH.key());
        this.tag(EntityTypeTags.POWDER_SNOW_WALKABLE_MOBS).add(io.github.sirschrolli.kingdomsatwar.registry.Legends.MAMMOTH.key());
        // die Riesenschildkröte (3.4.5): trägt einen Sattel; ein Wesen des Wassers (Wasserwesen-Schaden, keine Atemnot)
        this.tag(EntityTypeTags.CAN_EQUIP_SADDLE).add(io.github.sirschrolli.kingdomsatwar.registry.Legends.GIANT_TURTLE.key());
        this.tag(EntityTypeTags.AQUATIC).add(io.github.sirschrolli.kingdomsatwar.registry.Legends.GIANT_TURTLE.key());
        this.tag(EntityTypeTags.ARTHROPOD).add(ModEntities.CRYSTAL_CRAWLER.key());
        // Wesen der Leere: Münzen von den feindseligen, kein Fallschaden für die Schwebenden und den Wächter aus Marmor
        coins.add(ModEntities.VOID_MAW.key()).add(ModEntities.SHARD_WARDEN.key()).add(ModEntities.DISTORTLING.key());
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.VOID_MAW.key()).add(ModEntities.STAR_RAY.key())
                .add(ModEntities.SHARD_WARDEN.key()).add(ModEntities.SHATTERED_KING.key());
        // der Zerbrochene König: ein Boss (nicht von Tränken der Schwäche und dergleichen zu stark beeinflusst)
        this.tag(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES).add(ModEntities.SHATTERED_KING.key());
        this.tag(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES).add(ModEntities.SHATTERED_KING.key());
        this.tag(EntityTypeTags.IMPACT_PROJECTILES).add(ModEntities.WARDEN_SHARD.key());
        // (seit 1.1: Ein Schlag wirft ihn zurück, wie den Feuerball eines Ghasts)
        this.tag(EntityTypeTags.REDIRECTABLE_PROJECTILE).add(ModEntities.WARDEN_SHARD.key());
        // Eigene Hof- und Weidetiere verhalten sich wie die Vanilla-Tiere, die sie ersetzen
        this.tag(EntityTypeTags.CAN_EQUIP_SADDLE).add(ModEntities.FARM_HORSE.key()).add(ModEntities.FARM_DONKEY.key())
                .add(ModEntities.FARM_MULE.key()).add(ModEntities.FARM_PIG.key());
        this.tag(EntityTypeTags.CAN_WEAR_HORSE_ARMOR).add(ModEntities.FARM_HORSE.key()).add(ModEntities.WARHORSE.key());
        // das Schlachtross der Lanzenreiter: Sattel, Rossharnisch, schwimmt mit dem Reiter, der unter Wasser absteigt
        this.tag(EntityTypeTags.CAN_EQUIP_SADDLE).add(ModEntities.WARHORSE.key());
        this.tag(EntityTypeTags.CAN_FLOAT_WHILE_RIDDEN).add(ModEntities.WARHORSE.key());
        this.tag(EntityTypeTags.DISMOUNTS_UNDERWATER).add(ModEntities.WARHORSE.key());
        this.tag(EntityTypeTags.CAN_FLOAT_WHILE_RIDDEN).add(ModEntities.FARM_HORSE.key()).add(ModEntities.FARM_DONKEY.key())
                .add(ModEntities.FARM_MULE.key());
        this.tag(EntityTypeTags.DISMOUNTS_UNDERWATER).add(ModEntities.FARM_HORSE.key()).add(ModEntities.FARM_DONKEY.key())
                .add(ModEntities.FARM_MULE.key()).add(ModEntities.FARM_PIG.key()).add(ModEntities.FARM_CHICKEN.key());
        this.tag(EntityTypeTags.FOLLOWABLE_FRIENDLY_MOBS).add(ModEntities.CATTLE.key()).add(ModEntities.FARM_PIG.key())
                .add(ModEntities.FARM_SHEEP.key()).add(ModEntities.FARM_CHICKEN.key()).add(ModEntities.FARM_HORSE.key())
                .add(ModEntities.FARM_DONKEY.key()).add(ModEntities.FARM_MULE.key()).add(ModEntities.FARM_GOAT.key())
                .add(ModEntities.HARE.key());
        this.tag(EntityTypeTags.POWDER_SNOW_WALKABLE_MOBS).add(ModEntities.HARE.key());
        // der Schneeleopard läuft über Pulverschnee, ohne einzusinken (0.85)
        this.tag(EntityTypeTags.POWDER_SNOW_WALKABLE_MOBS).add(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.SNOW_LEOPARD.key());
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.FARM_CHICKEN.key());
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.NIGHT_WING.key()).add(ModEntities.GLIMMER_MOTH.key());
        // Eigene Wildtiere verhalten sich wie die Vanilla-Wildtiere, die sie ersetzen
        this.tag(EntityTypeTags.FOLLOWABLE_FRIENDLY_MOBS).add(ModEntities.WOLF.key()).add(ModEntities.FOX.key()).add(ModEntities.BEAR.key())
                .add(ModEntities.PANDA.key()).add(ModEntities.CAT.key()).add(ModEntities.WILDCAT.key()).add(ModEntities.PARROT.key())
                .add(ModEntities.BEE.key()).add(ModEntities.ARMADILLO.key()).add(ModEntities.CAMEL.key()).add(ModEntities.LLAMA.key());
        this.tag(EntityTypeTags.POWDER_SNOW_WALKABLE_MOBS).add(ModEntities.FOX.key());
        this.tag(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES).add(ModEntities.BEAR.key());
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.CAT.key()).add(ModEntities.WILDCAT.key()).add(ModEntities.PARROT.key())
                .add(ModEntities.BEE.key()).add(ModEntities.BAT.key());
        this.tag(EntityTypeTags.ARTHROPOD).add(ModEntities.BEE.key());
        this.tag(EntityTypeTags.BEEHIVE_INHABITORS).add(ModEntities.BEE.key());
        this.tag(EntityTypeTags.CAN_EQUIP_SADDLE).add(ModEntities.CAMEL.key());
        // der Urelch trägt einen Sattel (0.85)
        this.tag(EntityTypeTags.CAN_EQUIP_SADDLE).add(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.PRIMEVAL_ELK.key());
        // gezähmt trägt auch der Greif einen Sattel (2.5.3)
        this.tag(EntityTypeTags.CAN_EQUIP_SADDLE).add(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.GRIFFIN.key());
        this.tag(EntityTypeTags.CAN_FLOAT_WHILE_RIDDEN).add(ModEntities.CAMEL.key());
        this.tag(EntityTypeTags.DISMOUNTS_UNDERWATER).add(ModEntities.CAMEL.key()).add(ModEntities.LLAMA.key())
                .add(ModEntities.TRADER_LLAMA.key());
        // Eigene Monster (E4a): in denselben Vanilla-Tags wie die Monster, die sie ersetzen (Untote: Bann wirkt, Heilen schadet,
        // Wither verschont sie; Gliederfüßer: Nemesis der Gliederfüßer; Plünderer: Hexe im Überfall)
        this.tag(EntityTypeTags.ZOMBIES).add(ModEntities.ZOMBIE.key()).add(ModEntities.HUSK.key()).add(ModEntities.DROWNED.key())
                .add(ModEntities.ZOMBIE_VILLAGER.key()).add(ModEntities.ZOMBIE_HORSE.key()).add(ModEntities.CAMEL_HUSK.key());
        this.tag(EntityTypeTags.SKELETONS).add(ModEntities.SKELETON.key()).add(ModEntities.STRAY.key()).add(ModEntities.BOGGED.key())
                .add(ModEntities.PARCHED.key()).add(ModEntities.SKELETON_HORSE.key());
        this.tag(EntityTypeTags.UNDEAD).add(ModEntities.PHANTOM.key());
        this.tag(EntityTypeTags.BURN_IN_DAYLIGHT).add(ModEntities.ZOMBIE.key()).add(ModEntities.DROWNED.key())
                .add(ModEntities.ZOMBIE_VILLAGER.key()).add(ModEntities.SKELETON.key()).add(ModEntities.STRAY.key())
                .add(ModEntities.BOGGED.key()).add(ModEntities.PHANTOM.key()).add(ModEntities.ZOMBIE_HORSE.key());
        this.tag(EntityTypeTags.NO_ANGER_FROM_WIND_CHARGE).add(ModEntities.ZOMBIE.key()).add(ModEntities.HUSK.key())
                .add(ModEntities.SKELETON.key()).add(ModEntities.STRAY.key()).add(ModEntities.BOGGED.key()).add(ModEntities.SPIDER.key())
                .add(ModEntities.CAVE_SPIDER.key()).add(ModEntities.SLIME.key());
        this.tag(EntityTypeTags.AXOLOTL_ALWAYS_HOSTILES).add(ModEntities.DROWNED.key());
        this.tag(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES).add(ModEntities.STRAY.key());
        this.tag(EntityTypeTags.ARTHROPOD).add(ModEntities.SPIDER.key()).add(ModEntities.CAVE_SPIDER.key()).add(ModEntities.SILVERFISH.key());
        this.tag(EntityTypeTags.ARTHROPOD).add(io.github.sirschrolli.kingdomsatwar.registry.SpiderEntities.BROODLING.key());
        // die Sternenweberin und ihre Brut (0.99): Spinnen – Nemesis der Gliederfüßer wirkt
        this.tag(EntityTypeTags.ARTHROPOD).add(ModEntities.STAR_WEAVER.key()).add(ModEntities.STAR_SPIDERLING.key());
        // die Mini-Bosse der Hallen der Tiefe (1.15) – NICHT in c:bosses: die Brutmutter ist eine Spinne, der Gruftkönig ein
        // Untoter (der Frost seiner Gruft ficht ihn nicht an), der Runenwächter fällt ohne Schaden
        this.tag(EntityTypeTags.ARTHROPOD).add(ModEntities.BROOD_MOTHER.key());
        this.tag(EntityTypeTags.UNDEAD).add(ModEntities.CRYPT_KING.key());
        this.tag(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES).add(ModEntities.CRYPT_KING.key());
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.RUNE_WARDEN.key());
        // die Hüter der Wunder der Dimensionen (2.0) – auch NICHT in c:bosses: der Kettenfürst und der Geisterkapitän sind
        // Untote, der Schattenarchivar ein Schattenwesen (Mondsilber trifft ihn, die Umbrer meiden ihn), die Dornenkönigin
        // gehört zum Feenvolk (Dornenhecken ritzen sie nicht)
        this.tag(EntityTypeTags.UNDEAD).add(ModEntities.CHAIN_LORD.key()).add(ModEntities.GHOST_CAPTAIN.key());
        // das Sandgrab (3.3.3): die Mumie von einem Pharao und die Sandgeister sind Untote
        this.tag(EntityTypeTags.UNDEAD).add(ModEntities.SAND_PHARAOH.key()).add(ModEntities.SAND_WRAITH.key());
        // das Spinnennest (3.3.4): Spinnlinge, Netzweberinnen, der Spinnenritter (halb Spinne) und die Königin sind Gliederfüßer
        // (Nemesis der Gliederfüßer wirkt) – auch sie NICHT in c:bosses
        this.tag(EntityTypeTags.ARTHROPOD).add(ModEntities.SPIDERLING.key()).add(ModEntities.WEB_WEAVER.key())
                .add(ModEntities.SPIDER_KNIGHT.key()).add(ModEntities.SPIDER_QUEEN.key());
        // die Gegner der Dungeons (3.2.11) – auch NICHT in c:bosses: die der Gruft sind Untote, die Eisspinne ein Gliederfüßer,
        // Aal, Krake und Muschelkrieger Wasserwesen (Harpune wirkt), die Fliegenden fallen ohne Schaden
        this.tag(EntityTypeTags.UNDEAD).add(ModEntities.GRAVE_WARDEN.key()).add(ModEntities.CRYPT_CRAWLER.key())
                .add(ModEntities.BONE_CALLER.key()).add(ModEntities.WAILING_SPIRIT.key());
        // der Nekromant (3.5.0): halb schon selbst ein Toter – Bann wirkt, Heiltränke schaden ihm (auch er NICHT in c:bosses)
        this.tag(EntityTypeTags.UNDEAD).add(io.github.sirschrolli.kingdomsatwar.registry.Foes.NECROMANCER.key());
        // die Wilde Jagd (3.5.2): Geister – Bann wirkt (auch der Jäger NICHT in c:bosses)
        this.tag(EntityTypeTags.UNDEAD).add(io.github.sirschrolli.kingdomsatwar.registry.Foes.WILD_HUNTSMAN.key())
                .add(io.github.sirschrolli.kingdomsatwar.registry.Foes.GHOST_RIDER.key())
                .add(io.github.sirschrolli.kingdomsatwar.registry.Foes.GHOST_HOUND.key());
        this.tag(EntityTypeTags.ARTHROPOD).add(ModEntities.ICE_SPIDER.key());
        this.tag(EntityTypeTags.AQUATIC).add(ModEntities.DEEP_EEL.key()).add(ModEntities.SILT_KRAKEN.key()).add(ModEntities.SHELL_WARRIOR.key());
        this.tag(EntityTypeTags.CAN_BREATHE_UNDER_WATER).add(ModEntities.SHELL_WARRIOR.key()).add(ModEntities.DEEP_EEL.key())
                .add(ModEntities.CORAL_GOLEM.key()).add(ModEntities.SILT_KRAKEN.key());
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.WAILING_SPIRIT.key()).add(ModEntities.FROST_SPIRIT.key())
                .add(ModEntities.SOOT_WING.key());
        this.tag(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES).add(ModEntities.FROST_SPIRIT.key()).add(ModEntities.ICE_SPIDER.key())
                .add(ModEntities.RIME_WOLF.key()).add(ModEntities.FROST_TORTOISE.key());
        // der Vampir (2.0): ein Untoter, den die Sonne verbrennt; er trägt Münzen bei sich
        this.tag(EntityTypeTags.UNDEAD).add(ModEntities.VAMPIRE.key());
        this.tag(EntityTypeTags.BURN_IN_DAYLIGHT).add(ModEntities.VAMPIRE.key());
        this.tag(ModTags.EntityTypes.DROPS_COINS).add(ModEntities.VAMPIRE.key());
        this.tag(EntityTypeTags.AXOLOTL_ALWAYS_HOSTILES).add(ModEntities.GHOST_CAPTAIN.key());
        this.tag(ModTags.EntityTypes.SHADOW_CREATURES).add(ModEntities.SHADOW_ARCHIVIST.key());
        this.tag(ModTags.EntityTypes.FAE_CREATURES).add(ModEntities.THORN_QUEEN.key());
        this.tag(ModTags.EntityTypes.THORN_IMMUNE).add(ModEntities.THORN_QUEEN.key());
        // der Urkriecher (2.0) ist selbst halb Dornenbusch
        this.tag(ModTags.EntityTypes.THORN_IMMUNE).add(io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities.URKRIECHER.key());
        this.tag(EntityTypeTags.DISMOUNTS_UNDERWATER).add(ModEntities.SPIDER.key()).add(ModEntities.ZOMBIE_HORSE.key());
        this.tag(EntityTypeTags.FROG_FOOD).add(ModEntities.SLIME.key());
        this.tag(EntityTypeTags.IMMUNE_TO_OOZING).add(ModEntities.SLIME.key());
        this.tag(EntityTypeTags.NON_CONTROLLING_RIDER).add(ModEntities.SLIME.key()).add(ModEntities.SULFUR_CUBE.key());
        this.tag(EntityTypeTags.CANNOT_BE_PUSHED_ONTO_BOATS).add(ModEntities.SULFUR_CUBE.key());
        this.tag(EntityTypeTags.NOT_SCARY_FOR_PUFFERFISH).add(ModEntities.SULFUR_CUBE.key());
        this.tag(EntityTypeTags.RAIDERS).add(ModEntities.WITCH.key());
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.PHANTOM.key());
        this.tag(EntityTypeTags.IMMUNE_TO_INFESTED).add(ModEntities.SILVERFISH.key());
        this.tag(EntityTypeTags.POWDER_SNOW_WALKABLE_MOBS).add(ModEntities.SILVERFISH.key());
        this.tag(EntityTypeTags.CAN_EQUIP_SADDLE).add(ModEntities.ZOMBIE_HORSE.key()).add(ModEntities.SKELETON_HORSE.key())
                .add(ModEntities.CAMEL_HUSK.key());
        this.tag(EntityTypeTags.CAN_FLOAT_WHILE_RIDDEN).add(ModEntities.ZOMBIE_HORSE.key()).add(ModEntities.CAMEL_HUSK.key());
        this.tag(EntityTypeTags.CAN_WEAR_HORSE_ARMOR).add(ModEntities.ZOMBIE_HORSE.key());
        this.tag(EntityTypeTags.CANNOT_BE_AGE_LOCKED).add(ModEntities.ZOMBIE_HORSE.key()).add(ModEntities.SKELETON_HORSE.key());
        this.tag(EntityTypeTags.FOLLOWABLE_FRIENDLY_MOBS).add(ModEntities.SKELETON_HORSE.key());
        // übrige Monster (E4b): Illager (Überfälle, Bann der Illager-Freunde), Wasserwesen, Windgeist
        this.tag(EntityTypeTags.ILLAGER).add(ModEntities.PILLAGER.key()).add(ModEntities.VINDICATOR.key()).add(ModEntities.EVOKER.key())
                .add(ModEntities.ILLUSIONER.key());
        this.tag(EntityTypeTags.RAIDERS).add(ModEntities.PILLAGER.key()).add(ModEntities.VINDICATOR.key()).add(ModEntities.EVOKER.key())
                .add(ModEntities.ILLUSIONER.key()).add(ModEntities.RAVAGER.key());
        this.tag(EntityTypeTags.DISMOUNTS_UNDERWATER).add(ModEntities.RAVAGER.key());
        this.tag(EntityTypeTags.AQUATIC).add(ModEntities.GUARDIAN.key()).add(ModEntities.ELDER_GUARDIAN.key());
        this.tag(EntityTypeTags.AXOLOTL_ALWAYS_HOSTILES).add(ModEntities.GUARDIAN.key()).add(ModEntities.ELDER_GUARDIAN.key());
        this.tag(EntityTypeTags.CAN_BREATHE_UNDER_WATER).add(ModEntities.GUARDIAN.key()).add(ModEntities.ELDER_GUARDIAN.key());
        this.tag(EntityTypeTags.NOT_SCARY_FOR_PUFFERFISH).add(ModEntities.GUARDIAN.key()).add(ModEntities.ELDER_GUARDIAN.key());
        this.tag(EntityTypeTags.CANNOT_BE_PUSHED_ONTO_BOATS).add(ModEntities.ELDER_GUARDIAN.key()).add(ModEntities.CREAKING.key());
        this.tag(EntityTypeTags.CAN_TURN_IN_BOATS).add(ModEntities.BREEZE.key());
        this.tag(EntityTypeTags.DEFLECTS_PROJECTILES).add(ModEntities.BREEZE.key());
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.BREEZE.key());
        this.tag(EntityTypeTags.NO_ANGER_FROM_WIND_CHARGE).add(ModEntities.BREEZE.key());
        // Wassertiere (E4c): Wasserwesen (Fluch des Meeres, Harpune), Beute der Molche, Atmen unter Wasser
        this.tag(EntityTypeTags.AQUATIC).add(ModEntities.COD.key()).add(ModEntities.SALMON.key()).add(ModEntities.PUFFERFISH.key())
                .add(ModEntities.TROPICAL_FISH.key()).add(ModEntities.SQUID.key()).add(ModEntities.GLOW_SQUID.key()).add(ModEntities.DOLPHIN.key())
                .add(ModEntities.TURTLE.key()).add(ModEntities.AXOLOTL.key()).add(ModEntities.TADPOLE.key()).add(ModEntities.NAUTILUS.key())
                .add(ModEntities.ZOMBIE_NAUTILUS.key());
        this.tag(EntityTypeTags.AXOLOTL_HUNT_TARGETS).add(ModEntities.COD.key()).add(ModEntities.SALMON.key()).add(ModEntities.PUFFERFISH.key())
                .add(ModEntities.TROPICAL_FISH.key()).add(ModEntities.SQUID.key()).add(ModEntities.GLOW_SQUID.key()).add(ModEntities.TADPOLE.key());
        this.tag(EntityTypeTags.CAN_BREATHE_UNDER_WATER).add(ModEntities.COD.key()).add(ModEntities.SALMON.key())
                .add(ModEntities.PUFFERFISH.key()).add(ModEntities.TROPICAL_FISH.key()).add(ModEntities.SQUID.key()).add(ModEntities.GLOW_SQUID.key())
                .add(ModEntities.TURTLE.key()).add(ModEntities.AXOLOTL.key()).add(ModEntities.FROG.key()).add(ModEntities.TADPOLE.key())
                .add(ModEntities.NAUTILUS.key());
        this.tag(EntityTypeTags.CANNOT_BE_PUSHED_ONTO_BOATS).add(ModEntities.COD.key()).add(ModEntities.SALMON.key())
                .add(ModEntities.PUFFERFISH.key()).add(ModEntities.TROPICAL_FISH.key()).add(ModEntities.SQUID.key()).add(ModEntities.GLOW_SQUID.key())
                .add(ModEntities.DOLPHIN.key()).add(ModEntities.TADPOLE.key()).add(ModEntities.NAUTILUS.key()).add(ModEntities.ZOMBIE_NAUTILUS.key());
        this.tag(EntityTypeTags.NOT_SCARY_FOR_PUFFERFISH).add(ModEntities.COD.key()).add(ModEntities.SALMON.key())
                .add(ModEntities.PUFFERFISH.key()).add(ModEntities.TROPICAL_FISH.key()).add(ModEntities.SQUID.key()).add(ModEntities.GLOW_SQUID.key())
                .add(ModEntities.DOLPHIN.key()).add(ModEntities.TURTLE.key()).add(ModEntities.TADPOLE.key()).add(ModEntities.NAUTILUS.key())
                .add(ModEntities.ZOMBIE_NAUTILUS.key());
        this.tag(EntityTypeTags.NAUTILUS_HOSTILES).add(ModEntities.PUFFERFISH.key());
        this.tag(EntityTypeTags.CAN_EQUIP_SADDLE).add(ModEntities.NAUTILUS.key()).add(ModEntities.ZOMBIE_NAUTILUS.key());
        this.tag(EntityTypeTags.CAN_WEAR_NAUTILUS_ARMOR).add(ModEntities.NAUTILUS.key()).add(ModEntities.ZOMBIE_NAUTILUS.key());
        this.tag(EntityTypeTags.BURN_IN_DAYLIGHT).add(ModEntities.ZOMBIE_NAUTILUS.key());
        this.tag(EntityTypeTags.ZOMBIES).add(ModEntities.ZOMBIE_NAUTILUS.key());
        var monsterCoins = this.tag(ModTags.EntityTypes.DROPS_COINS);
        for (var monster : java.util.List.of(ModEntities.ZOMBIE, ModEntities.HUSK, ModEntities.DROWNED, ModEntities.ZOMBIE_VILLAGER,
                ModEntities.SKELETON, ModEntities.STRAY, ModEntities.BOGGED, ModEntities.PARCHED, ModEntities.CREEPER, ModEntities.SPIDER,
                ModEntities.CAVE_SPIDER, ModEntities.SLIME, ModEntities.WITCH, ModEntities.PHANTOM, ModEntities.SILVERFISH,
                ModEntities.CAMEL_HUSK, ModEntities.PILLAGER, ModEntities.VINDICATOR, ModEntities.EVOKER, ModEntities.ILLUSIONER,
                ModEntities.VEX, ModEntities.RAVAGER, ModEntities.GUARDIAN, ModEntities.ELDER_GUARDIAN, ModEntities.BREEZE,
                ModEntities.CREAKING)) {
            monsterCoins.add(monster.key());
        }
        // Golems und Wichtel (E4d): in denselben Vanilla-Tags wie ihre Gegenstücke; Eisenwächter schenken den eigenen
        // Dorfbewohnern Mohn und setzen den Kupferknechten eine Blume auf den Blitzableiter
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.IRON_GOLEM.key()).add(ModEntities.SNOW_GOLEM.key())
                .add(ModEntities.COPPER_GOLEM.key()).add(ModEntities.ALLAY.key());
        this.tag(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES).add(ModEntities.SNOW_GOLEM.key());
        this.tag(EntityTypeTags.CAN_BREATHE_UNDER_WATER).add(ModEntities.COPPER_GOLEM.key());
        this.tag(EntityTypeTags.ACCEPTS_IRON_GOLEM_GIFT).add(ModEntities.COPPER_GOLEM.key());
        this.tag(EntityTypeTags.CANDIDATE_FOR_IRON_GOLEM_GIFT).add(ModEntities.VILLAGER.key());
        // seltene Wesen (E4d-2): Geschirr nur für die Wolkenqualle, sie fällt nicht und wirft unter Wasser ihre Reiter ab
        this.tag(EntityTypeTags.CAN_EQUIP_HARNESS).add(ModEntities.HAPPY_GHAST.key());
        this.tag(EntityTypeTags.DISMOUNTS_UNDERWATER).add(ModEntities.HAPPY_GHAST.key());
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.HAPPY_GHAST.key());
        this.tag(EntityTypeTags.FOLLOWABLE_FRIENDLY_MOBS).add(ModEntities.HAPPY_GHAST.key()).add(ModEntities.SNIFFER.key());
        // Nether-Volk (E5a): der Moderborstling zählt zu den Zombies (Bann wirkt)
        this.tag(EntityTypeTags.ZOMBIES).add(ModEntities.ZOMBIFIED_PIGLIN.key());
        this.tag(ModTags.EntityTypes.DROPS_COINS).add(ModEntities.PIGLIN_BRUTE.key()).add(ModEntities.ZOMBIFIED_PIGLIN.key());
        // Tiere des Nethers (E5a-2): der Moderkeiler zählt zu den Zombies, den Lavastelzer kann man satteln und ihm folgen
        this.tag(EntityTypeTags.ZOMBIES).add(ModEntities.ZOGLIN.key());
        this.tag(ModTags.EntityTypes.DROPS_COINS).add(ModEntities.HOGLIN.key()).add(ModEntities.ZOGLIN.key());
        this.tag(EntityTypeTags.CAN_EQUIP_SADDLE).add(ModEntities.STRIDER.key());
        this.tag(EntityTypeTags.DISMOUNTS_UNDERWATER).add(ModEntities.STRIDER.key());
        this.tag(EntityTypeTags.FOLLOWABLE_FRIENDLY_MOBS).add(ModEntities.STRIDER.key());
        this.tag(EntityTypeTags.FREEZE_HURTS_EXTRA_TYPES).add(ModEntities.STRIDER.key());
        // übrige Nether-Wesen (E5b): kein Fallschaden, Kälte schadet Glutgeist und Glutschleim mehr, Frösche fressen kleine
        // Glutschleime (und lassen Froschlicht fallen), Glutschleime reiten nicht als Lenker
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.GHAST.key()).add(ModEntities.BLAZE.key()).add(ModEntities.MAGMA_CUBE.key());
        this.tag(EntityTypeTags.FREEZE_HURTS_EXTRA_TYPES).add(ModEntities.BLAZE.key()).add(ModEntities.MAGMA_CUBE.key());
        this.tag(EntityTypeTags.FROG_FOOD).add(ModEntities.MAGMA_CUBE.key());
        this.tag(EntityTypeTags.NON_CONTROLLING_RIDER).add(ModEntities.MAGMA_CUBE.key());
        this.tag(ModTags.EntityTypes.DROPS_COINS).add(ModEntities.GHAST.key()).add(ModEntities.BLAZE.key()).add(ModEntities.MAGMA_CUBE.key());
        // Brandgebein und Aschenkönig (E5b-2): Gebeine und Untote wie Witherskelett und Wither (beide damit auch Freunde des
        // Aschenkönigs); der Aschenkönig ist ein Boss, fällt nicht und friert nicht
        this.tag(EntityTypeTags.SKELETONS).add(ModEntities.WITHER_SKELETON.key());
        this.tag(EntityTypeTags.BURN_IN_DAYLIGHT).add(ModEntities.WITHER_SKELETON.key());
        this.tag(ModTags.EntityTypes.DROPS_COINS).add(ModEntities.WITHER_SKELETON.key());
        this.tag(EntityTypeTags.UNDEAD).add(ModEntities.WITHER.key());
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.WITHER.key());
        this.tag(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES).add(ModEntities.WITHER.key());
        this.tag(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES).add(ModEntities.WITHER.key());
        // Drachen aller Art (Drachentöter, Drachenschuppe); der Herrscher eines Reichs zählt als Boss
        var dragons = this.tag(io.github.sirschrolli.kingdomsatwar.registry.ModTags.EntityTypes.DRAGONS);
        ModEntities.allDragons().forEach(type -> dragons.add(type.key()));
        dragons.add(ModEntities.PYRRHON.key()).add(ModEntities.GLACIARA.key()).add(ModEntities.VERDANTIS.key()).add(ModEntities.TERRAGON.key())
                .add(ModEntities.VOLTARION.key()).add(ModEntities.THALASSA.key()).add(ModEntities.NYXAR.key()).add(ModEntities.LINDWORM.key())
                .add(net.minecraft.resources.ResourceKey.create(Registries.ENTITY_TYPE, net.minecraft.resources.Identifier.withDefaultNamespace("ender_dragon")));
        this.tag(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES).add(
                ModEntities.REALM_WARRIORS.get(io.github.sirschrolli.kingdomsatwar.war.WarriorRole.LORD).key());
        // Wesen des Ends (E5c): die Leermilbe ist ein Gliederfüßer (Nemesis der Gliederfüßer wirkt) und läuft über Pulverschnee
        this.tag(EntityTypeTags.ARTHROPOD).add(ModEntities.ENDERMITE.key());
        this.tag(EntityTypeTags.POWDER_SNOW_WALKABLE_MOBS).add(ModEntities.ENDERMITE.key());
        this.tag(ModTags.EntityTypes.DROPS_COINS).add(ModEntities.ENDERMAN.key()).add(ModEntities.ENDERMITE.key());
        // der Schreinling fällt nicht (er klammert sich fest und schwebt)
        this.tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(ModEntities.SHULKER.key());
        this.tag(ModTags.EntityTypes.DROPS_COINS).add(ModEntities.SHULKER.key());
    }
}
