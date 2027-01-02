package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.shadow.CrystalCrawlerEntity;
import io.github.sirschrolli.kingdomsatwar.entity.shadow.GlimmerMothEntity;
import io.github.sirschrolli.kingdomsatwar.entity.shadow.MoonStagEntity;
import io.github.sirschrolli.kingdomsatwar.entity.shadow.NightWingEntity;
import io.github.sirschrolli.kingdomsatwar.entity.shadow.ShadeStalkerEntity;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossProjectile;
import io.github.sirschrolli.kingdomsatwar.entity.boss.fire.PyrrhonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.CaveTrollEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.DeerEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.GooseEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.LindwormEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.WildBoarEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.WillOWispEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.Cattle;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmChicken;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmDonkey;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmGoat;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmHorse;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmMule;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmPig;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmSheep;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.Hare;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.Bear;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.HouseCat;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildAnimals;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildArmadillo;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildBat;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildBee;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildCamel;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildFox;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildLlama;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildPanda;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildParrot;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildTraderLlama;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildWolf;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.Wildcat;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieMotor;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.entity.voidrealm.DistortlingEntity;
import io.github.sirschrolli.kingdomsatwar.entity.voidrealm.ShardWardenEntity;
import io.github.sirschrolli.kingdomsatwar.entity.voidrealm.ShatteredKingEntity;
import io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarRayEntity;
import io.github.sirschrolli.kingdomsatwar.entity.voidrealm.VoidMawEntity;
import io.github.sirschrolli.kingdomsatwar.entity.voidrealm.WardenShardEntity;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.polarbear.PolarBear;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Alle Lebewesen der Mod.
 */
public final class ModEntities {
    /**
     * So hoch sind Menschen (seit 2.0; vorher 1,95): Hinter den Toren der Thronsäle und Burgen liegt ein Teppich, und wer 1,95 hoch ist, kommt unter dem Türsturz nicht auf ihn hinauf – Gäste,
     * Bürger und Soldaten blieben im Tor stehen.
     */
    public static final float PERSON = 1.85f;

    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(KingdomsAtWar.MODID);

    /** Ein Drachen-Typ je Drachenart (gleiche Klasse, eigene Texturen und Fähigkeiten). */
    public static final Map<DragonType, DeferredHolder<EntityType<?>, EntityType<DragonEntity>>> DRAGONS = new EnumMap<>(DragonType.class);

    /** Ein Typ je Soldatenart (gleiche Klasse, eigene Werte, Ausrüstung und Aussehen). */
    public static final Map<SoldierType, DeferredHolder<EntityType<?>, EntityType<SoldierEntity>>> SOLDIERS = new EnumMap<>(SoldierType.class);

    /** Die vier seltenen Drachen (seit 2.0): Kristall-, Knochen-, Zwerg- und zweiköpfiger Drache. */
    public static final Map<DragonBreed, DeferredHolder<EntityType<?>, EntityType<DragonEntity>>> RARE_DRAGONS = new EnumMap<>(DragonBreed.class);

    private static DeferredHolder<EntityType<?>, EntityType<DragonEntity>> dragon(DragonBreed breed) {
        return ENTITIES.registerEntityType(breed.id() + "_dragon", (entityType, level) -> new DragonEntity(entityType, level, breed), MobCategory.CREATURE,
                builder -> {
                    if (breed == DragonBreed.PYGMY) {
                        builder.sized(5.6f, 5.6f).eyeHeight(4.8f).clientTrackingRange(8);          // (er wird auf ein Zehntel verkleinert)
                    } else {
                        builder.sized(2.2f, 2.1f).eyeHeight(1.9f).clientTrackingRange(12);
                    }
                    return breed == DragonBreed.FIRE || breed == DragonBreed.TWIN ? builder.fireImmune() : builder;
                });
    }

    /** Alle Drachen, die man zähmen kann, der Reihe nach. */
    public static List<DeferredHolder<EntityType<?>, EntityType<DragonEntity>>> allDragons() {
        List<DeferredHolder<EntityType<?>, EntityType<DragonEntity>>> all = new java.util.ArrayList<>(DRAGONS.values());
        all.addAll(RARE_DRAGONS.values());
        return all;
    }

    public static EntityType<DragonEntity> dragonType(DragonBreed breed) {
        return breed.rare() ? RARE_DRAGONS.get(breed).get() : DRAGONS.get(breed.element()).get();
    }

    static {
        for (DragonType type : DragonType.values()) {
            DRAGONS.put(type, dragon(DragonBreed.of(type)));
        }
        for (DragonBreed breed : DragonBreed.values()) {
            if (breed.rare()) {
                RARE_DRAGONS.put(breed, dragon(breed));
            }
        }
        for (SoldierType type : SoldierType.values()) {
            SOLDIERS.put(type, ENTITIES.registerEntityType(type.id(),
                    (entityType, level) -> new SoldierEntity(entityType, level, type), MobCategory.MISC,
                    builder -> builder.sized(0.6f, PERSON).eyeHeight(1.62f).ridingOffset(-0.7f).clientTrackingRange(10)));
        }
    }

    /** Die Krieger der vier fremden Reiche: ein Typ je Rang (gleiche Klasse; das Reich steht im Lebewesen). */
    public static final Map<io.github.sirschrolli.kingdomsatwar.war.WarriorRole,
            DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity>>> REALM_WARRIORS =
            new EnumMap<>(io.github.sirschrolli.kingdomsatwar.war.WarriorRole.class);

    static {
        for (var role : io.github.sirschrolli.kingdomsatwar.war.WarriorRole.values()) {
            if (role == io.github.sirschrolli.kingdomsatwar.war.WarriorRole.LORD) {
                // seit 2.0: der Herrscher mit eigener Gestalt und Kampfkunst (derselbe Name in alten Welten)
                REALM_WARRIORS.put(role, ENTITIES.registerEntityType(role.entityId(),
                        (entityType, level) -> new io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity(entityType, level),
                        MobCategory.MONSTER, builder -> builder.sized(0.75f, 2.2f).eyeHeight(1.95f).ridingOffset(-0.7f).clientTrackingRange(12)
                                .updateInterval(1)));
                continue;
            }
            if (role == io.github.sirschrolli.kingdomsatwar.war.WarriorRole.CHARIOT) {
                // seit 2.0: der Streitwagen mit seinen beiden Rossen (Lenker und Schütze fahren mit)
                REALM_WARRIORS.put(role, ENTITIES.registerEntityType(role.entityId(),
                        (entityType, level) -> new io.github.sirschrolli.kingdomsatwar.entity.realm.WarChariotEntity(entityType, level),
                        MobCategory.MONSTER, builder -> builder.sized(2.5f, 2.1f).eyeHeight(1.7f).clientTrackingRange(12).updateInterval(1)));
                continue;
            }
            if (role.beast()) {
                // seit 2.0: der Kriegshund läuft mit den Kriegern (und zählt zu ihnen)
                REALM_WARRIORS.put(role, ENTITIES.registerEntityType(role.entityId(),
                        (entityType, level) -> new io.github.sirschrolli.kingdomsatwar.entity.realm.WarHoundEntity(entityType, level),
                        MobCategory.MONSTER, builder -> builder.sized(0.85f, 1.1f).eyeHeight(0.95f).clientTrackingRange(10)));
                continue;
            }
            REALM_WARRIORS.put(role, ENTITIES.registerEntityType(role.entityId(),
                    (entityType, level) -> new io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity(entityType, level, role),
                    MobCategory.MONSTER, builder -> builder.sized(0.6f, PERSON).eyeHeight(1.62f).ridingOffset(-0.7f).clientTrackingRange(10)));
        }
    }

    public static final DeferredHolder<EntityType<?>, EntityType<BanditEntity>> BANDIT = ENTITIES.registerEntityType("bandit",
            (entityType, level) -> new BanditEntity(entityType, level, false), MobCategory.MONSTER,
            builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.62f).ridingOffset(-0.7f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<BanditEntity>> BANDIT_ARCHER = ENTITIES.registerEntityType("bandit_archer",
            (entityType, level) -> new BanditEntity(entityType, level, true), MobCategory.MONSTER,
            builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.62f).ridingOffset(-0.7f).clientTrackingRange(8));

    // ---------------------------------------------------------------- Bürger der eigenen Siedlung
    /** Bürger: am Stadtbanner angeheuert, mit Beruf, Bett und Werkstatt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity>> CITIZEN =
            ENTITIES.registerEntityType("citizen", io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.6f, PERSON).eyeHeight(1.62f).ridingOffset(-0.7f).clientTrackingRange(10));
    /** Dorfbewohner: leben in den Dörfern der Welt, mit Beruf, Bett, Arbeitsplatz und Tagesablauf. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity>> VILLAGER =
            ENTITIES.registerEntityType("villager", io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.6f, PERSON).eyeHeight(1.62f).ridingOffset(-0.7f).clientTrackingRange(10));
    /** Ein Wanderer (seit 3.7.9): lagert nachts an einem Lagerfeuer und erzählt Sagen von Orten, die es wirklich gibt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.campfire.WandererEntity>> WANDERER =
            ENTITIES.registerEntityType("wanderer", io.github.sirschrolli.kingdomsatwar.campfire.WandererEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.6f, PERSON).eyeHeight(1.62f).ridingOffset(-0.7f).clientTrackingRange(10));

    // ---------------------------------------------------------------- Eigene Hof- und Weidetiere (ersetzen Vanilla)
    public static final DeferredHolder<EntityType<?>, EntityType<Cattle>> CATTLE = ENTITIES.registerEntityType("cattle",
            Cattle::new, MobCategory.CREATURE,
            builder -> builder.sized(0.9f, 1.4f).eyeHeight(1.3f).passengerAttachments(1.36875f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<FarmPig>> FARM_PIG = ENTITIES.registerEntityType("pig",
            FarmPig::new, MobCategory.CREATURE, builder -> builder.sized(0.9f, 0.9f).passengerAttachments(0.86875f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<FarmSheep>> FARM_SHEEP = ENTITIES.registerEntityType("sheep",
            FarmSheep::new, MobCategory.CREATURE,
            builder -> builder.sized(0.9f, 1.3f).eyeHeight(1.235f).passengerAttachments(1.2375f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<FarmChicken>> FARM_CHICKEN = ENTITIES.registerEntityType("chicken",
            FarmChicken::new, MobCategory.CREATURE,
            builder -> builder.sized(0.4f, 0.7f).eyeHeight(0.644f).passengerAttachments(new Vec3(0.0, 0.7, -0.1)).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<FarmHorse>> FARM_HORSE = ENTITIES.registerEntityType("horse",
            FarmHorse::new, MobCategory.CREATURE,
            builder -> builder.sized(1.3964844f, 1.6f).eyeHeight(1.52f).passengerAttachments(1.44375f).clientTrackingRange(10));
    /** Das Schlachtross der Lanzenreiter (ein schweres Pferd aus den Ställen des Heeres). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.soldier.Warhorse>> WARHORSE =
            ENTITIES.registerEntityType("warhorse", io.github.sirschrolli.kingdomsatwar.entity.soldier.Warhorse::new, MobCategory.CREATURE,
                    builder -> builder.sized(1.3964844f, 1.6f).eyeHeight(1.52f).passengerAttachments(1.44375f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<FarmDonkey>> FARM_DONKEY = ENTITIES.registerEntityType("donkey",
            FarmDonkey::new, MobCategory.CREATURE,
            builder -> builder.sized(1.3964844f, 1.5f).eyeHeight(1.425f).passengerAttachments(1.1125f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<FarmMule>> FARM_MULE = ENTITIES.registerEntityType("mule",
            FarmMule::new, MobCategory.CREATURE,
            builder -> builder.sized(1.3964844f, 1.6f).eyeHeight(1.52f).passengerAttachments(1.2125f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<FarmGoat>> FARM_GOAT = ENTITIES.registerEntityType("goat",
            FarmGoat::new, MobCategory.CREATURE, builder -> builder.sized(0.9f, 1.3f).passengerAttachments(1.1125f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Hare>> HARE = ENTITIES.registerEntityType("hare",
            Hare::new, MobCategory.CREATURE, builder -> builder.sized(0.5f, 0.6f).eyeHeight(0.59f).clientTrackingRange(8));

    // ---------------------------------------------------------------- Eigene Wildtiere (ersetzen die Vanilla-Wildtiere)
    public static final DeferredHolder<EntityType<?>, EntityType<WildWolf>> WOLF = ENTITIES.registerEntityType("wolf",
            WildWolf::new, MobCategory.CREATURE,
            builder -> builder.sized(0.6f, 0.85f).eyeHeight(0.68f).passengerAttachments(new Vec3(0.0, 0.81875, -0.0625)).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<WildFox>> FOX = ENTITIES.registerEntityType("fox",
            WildFox::new, MobCategory.CREATURE, builder -> builder.sized(0.6f, 0.7f).eyeHeight(0.4f)
                    .passengerAttachments(new Vec3(0.0, 0.6375, -0.25)).clientTrackingRange(8).immuneTo(BlockTags.FOX_IMMUNE_TO));
    public static final DeferredHolder<EntityType<?>, EntityType<Bear>> BEAR = ENTITIES.registerEntityType("bear",
            Bear::new, MobCategory.CREATURE, builder -> builder.immuneTo(BlockTags.POLAR_BEAR_IMMUNE_TO).sized(1.4f, 1.4f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<WildPanda>> PANDA = ENTITIES.registerEntityType("panda",
            WildPanda::new, MobCategory.CREATURE, builder -> builder.sized(1.3f, 1.25f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<HouseCat>> CAT = ENTITIES.registerEntityType("cat",
            HouseCat::new, MobCategory.CREATURE,
            builder -> builder.sized(0.6f, 0.7f).eyeHeight(0.35f).passengerAttachments(0.5125f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<Wildcat>> WILDCAT = ENTITIES.registerEntityType("wildcat",
            Wildcat::new, MobCategory.CREATURE, builder -> builder.sized(0.6f, 0.7f).passengerAttachments(0.6375f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<WildParrot>> PARROT = ENTITIES.registerEntityType("parrot",
            WildParrot::new, MobCategory.CREATURE,
            builder -> builder.sized(0.5f, 0.9f).eyeHeight(0.54f).passengerAttachments(0.4625f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<WildBee>> BEE = ENTITIES.registerEntityType("bee",
            WildBee::new, MobCategory.CREATURE, builder -> builder.sized(0.55f, 0.5f).eyeHeight(0.3f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<WildBat>> BAT = ENTITIES.registerEntityType("bat",
            WildBat::new, MobCategory.AMBIENT, builder -> builder.sized(0.5f, 0.9f).eyeHeight(0.45f).clientTrackingRange(5).dontTrackDeltas());
    public static final DeferredHolder<EntityType<?>, EntityType<WildArmadillo>> ARMADILLO = ENTITIES.registerEntityType("armadillo",
            WildArmadillo::new, MobCategory.CREATURE, builder -> builder.sized(0.7f, 0.65f).eyeHeight(0.26f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<WildCamel>> CAMEL = ENTITIES.registerEntityType("camel",
            WildCamel::new, MobCategory.CREATURE, builder -> builder.sized(1.7f, 2.375f).eyeHeight(2.275f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<WildLlama>> LLAMA = ENTITIES.registerEntityType("llama",
            WildLlama::new, MobCategory.CREATURE, builder -> builder.sized(0.9f, 1.87f).eyeHeight(1.7765f)
                    .passengerAttachments(new Vec3(0.0, 1.37, -0.3)).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<WildTraderLlama>> TRADER_LLAMA = ENTITIES.registerEntityType("trader_llama",
            WildTraderLlama::new, MobCategory.CREATURE, builder -> builder.sized(0.9f, 1.87f).eyeHeight(1.7765f)
                    .passengerAttachments(new Vec3(0.0, 1.37, -0.3)).clientTrackingRange(10));

    // ---------------------------------------------------------------- Eigene Monster (ersetzen die Vanilla-Monster, E4a)
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Revenant>> ZOMBIE = ENTITIES.registerEntityType("zombie",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Revenant::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.74f).passengerAttachments(2.0125f)
                    .ridingOffset(-0.7f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Mummy>> HUSK = ENTITIES.registerEntityType("husk",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Mummy::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.74f).passengerAttachments(2.075f)
                    .ridingOffset(-0.7f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.DrownedCorpse>> DROWNED = ENTITIES.registerEntityType("drowned",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.DrownedCorpse::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.74f).passengerAttachments(2.0125f)
                    .ridingOffset(-0.7f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.UndeadVillager>> ZOMBIE_VILLAGER = ENTITIES.registerEntityType(
            "zombie_villager", io.github.sirschrolli.kingdomsatwar.entity.creature.monster.UndeadVillager::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.95f).passengerAttachments(2.125f)
                    .ridingOffset(-0.7f).eyeHeight(1.74f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Boneman>> SKELETON = ENTITIES.registerEntityType("skeleton",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Boneman::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.99f).eyeHeight(1.74f).ridingOffset(-0.7f)
                    .clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.FrostBones>> STRAY = ENTITIES.registerEntityType("stray",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.FrostBones::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.99f).eyeHeight(1.74f).ridingOffset(-0.7f)
                    .immuneTo(BlockTags.STRAY_IMMUNE_TO).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.BogBones>> BOGGED = ENTITIES.registerEntityType("bogged",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.BogBones::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.99f).eyeHeight(1.74f).ridingOffset(-0.7f)
                    .clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.DryBones>> PARCHED = ENTITIES.registerEntityType("parched",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.DryBones::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.99f).eyeHeight(1.74f).ridingOffset(-0.7f)
                    .clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper>> CREEPER = ENTITIES.registerEntityType("creeper",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.7f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildSpider>> SPIDER = ENTITIES.registerEntityType("spider",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildSpider::new, MobCategory.MONSTER, builder -> builder.sized(1.4f, 0.9f).eyeHeight(0.65f).passengerAttachments(0.765f)
                    .clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildCaveSpider>> CAVE_SPIDER = ENTITIES.registerEntityType(
            "cave_spider", io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildCaveSpider::new, MobCategory.MONSTER, builder -> builder.sized(0.7f, 0.5f).eyeHeight(0.45f)
                    .clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Ooze>> SLIME = ENTITIES.registerEntityType("slime",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Ooze::new, MobCategory.MONSTER, builder -> builder.sized(0.52f, 0.52f).eyeHeight(0.325f).spawnDimensionsScale(4.0f)
                    .clientTrackingRange(10).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.BrimstoneCube>> SULFUR_CUBE = ENTITIES.registerEntityType(
            "sulfur_cube", io.github.sirschrolli.kingdomsatwar.entity.creature.monster.BrimstoneCube::new, MobCategory.MONSTER, builder -> builder.sized(0.49f, 0.49f).eyeHeight(0.175f)
                    .spawnDimensionsScale(2.0f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Hag>> WITCH = ENTITIES.registerEntityType("witch",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Hag::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.62f).passengerAttachments(2.2625f)
                    .clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Nightmare>> PHANTOM = ENTITIES.registerEntityType("phantom",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Nightmare::new, MobCategory.MONSTER, builder -> builder.sized(0.9f, 0.5f).eyeHeight(0.175f).passengerAttachments(0.3375f)
                    .ridingOffset(-0.125f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Silverling>> SILVERFISH = ENTITIES.registerEntityType("silverfish",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Silverling::new, MobCategory.MONSTER, builder -> builder.sized(0.4f, 0.3f).eyeHeight(0.13f).passengerAttachments(0.2375f)
                    .clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.UndeadHorse>> ZOMBIE_HORSE = ENTITIES.registerEntityType("zombie_horse",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.UndeadHorse::new, MobCategory.MONSTER, builder -> builder.sized(1.3964844f, 1.6f).eyeHeight(1.52f).passengerAttachments(1.31875f)
                    .clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.BoneHorse>> SKELETON_HORSE = ENTITIES.registerEntityType(
            "skeleton_horse", io.github.sirschrolli.kingdomsatwar.entity.creature.monster.BoneHorse::new, MobCategory.CREATURE, builder -> builder.sized(1.3964844f, 1.6f).eyeHeight(1.52f)
                    .passengerAttachments(1.31875f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.DryCamel>> CAMEL_HUSK = ENTITIES.registerEntityType("camel_husk",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.DryCamel::new, MobCategory.MONSTER, builder -> builder.sized(1.7f, 2.375f).eyeHeight(2.275f).clientTrackingRange(10));

    // ---------------------------------------------------------------- Übrige Monster (E4b): Gesetzlose, Verwüster, Wächter, Windgeist, Knorz, Tiefenhüter
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Highwayman>> PILLAGER = ENTITIES.registerEntityType("pillager",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Highwayman::new, MobCategory.MONSTER, builder -> builder.canSpawnFarFromPlayer().sized(0.6f, 1.95f)
                    .passengerAttachments(2.0f).ridingOffset(-0.6f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Butcher>> VINDICATOR = ENTITIES.registerEntityType("vindicator",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Butcher::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.95f).passengerAttachments(2.0f).ridingOffset(-0.6f)
                    .clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Conjurer>> EVOKER = ENTITIES.registerEntityType("evoker",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Conjurer::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.95f).passengerAttachments(2.0f).ridingOffset(-0.6f)
                    .clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Trickster>> ILLUSIONER = ENTITIES.registerEntityType("illusioner",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Trickster::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.95f).passengerAttachments(2.0f).ridingOffset(-0.6f)
                    .clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Tormentor>> VEX = ENTITIES.registerEntityType("vex",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Tormentor::new, MobCategory.MONSTER, builder -> builder.fireImmune().sized(0.4f, 0.8f).eyeHeight(0.51875f)
                    .passengerAttachments(0.7375f).ridingOffset(0.04f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Devastator>> RAVAGER = ENTITIES.registerEntityType("ravager",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Devastator::new, MobCategory.MONSTER, builder -> builder.sized(1.95f, 2.2f)
                    .passengerAttachments(new net.minecraft.world.phys.Vec3(0.0, 2.2625, -0.0625)).clientTrackingRange(10).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.ReefGuardian>> GUARDIAN = ENTITIES.registerEntityType("guardian",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.ReefGuardian::new, MobCategory.MONSTER, builder -> builder.sized(0.85f, 0.85f).eyeHeight(0.425f).passengerAttachments(0.975f)
                    .clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.ElderReefGuardian>> ELDER_GUARDIAN = ENTITIES.registerEntityType(
            "elder_guardian", io.github.sirschrolli.kingdomsatwar.entity.creature.monster.ElderReefGuardian::new, MobCategory.MONSTER, builder -> builder.sized(1.9975f, 1.9975f)
                    .eyeHeight(0.99875f).passengerAttachments(2.350625f).clientTrackingRange(10).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WindSpirit>> BREEZE = ENTITIES.registerEntityType("breeze",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WindSpirit::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.77f).eyeHeight(1.3452f).clientTrackingRange(10)
                    .notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Gnarl>> CREAKING = ENTITIES.registerEntityType("creaking",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Gnarl::new, MobCategory.MONSTER, builder -> builder.sized(0.9f, 2.7f).eyeHeight(2.3f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.monster.DeepWarden>> WARDEN = ENTITIES.registerEntityType("warden",
            io.github.sirschrolli.kingdomsatwar.entity.creature.monster.DeepWarden::new, MobCategory.MONSTER, builder -> builder.sized(0.9f, 2.9f).passengerAttachments(3.15f)
                    .attach(net.minecraft.world.entity.EntityAttachment.WARDEN_CHEST, 0.0f, 1.6f, 0.0f).clientTrackingRange(16).fireImmune()
                    .notInPeaceful());

    // ---------------------------------------------------------------- Wassertiere (E4c)
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.water.Codfish>> COD = ENTITIES.registerEntityType("cod",
            io.github.sirschrolli.kingdomsatwar.entity.creature.water.Codfish::new, MobCategory.WATER_AMBIENT, builder -> builder.sized(0.5f, 0.3f).eyeHeight(0.195f).clientTrackingRange(4));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.water.Salmonid>> SALMON = ENTITIES.registerEntityType("salmon",
            io.github.sirschrolli.kingdomsatwar.entity.creature.water.Salmonid::new, MobCategory.WATER_AMBIENT, builder -> builder.sized(0.7f, 0.4f).eyeHeight(0.26f).clientTrackingRange(4));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.water.Puffer>> PUFFERFISH = ENTITIES.registerEntityType("pufferfish",
            io.github.sirschrolli.kingdomsatwar.entity.creature.water.Puffer::new, MobCategory.WATER_AMBIENT, builder -> builder.sized(0.7f, 0.7f).eyeHeight(0.455f).clientTrackingRange(4));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.water.ReefFish>> TROPICAL_FISH = ENTITIES.registerEntityType("tropical_fish",
            io.github.sirschrolli.kingdomsatwar.entity.creature.water.ReefFish::new, MobCategory.WATER_AMBIENT, builder -> builder.sized(0.5f, 0.4f).eyeHeight(0.26f).clientTrackingRange(4));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.water.Inkfish>> SQUID = ENTITIES.registerEntityType("squid",
            io.github.sirschrolli.kingdomsatwar.entity.creature.water.Inkfish::new, MobCategory.WATER_CREATURE, builder -> builder.sized(0.8f, 0.8f).eyeHeight(0.4f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.water.DeepKraken>> GLOW_SQUID = ENTITIES.registerEntityType("glow_squid",
            io.github.sirschrolli.kingdomsatwar.entity.creature.water.DeepKraken::new, MobCategory.UNDERGROUND_WATER_CREATURE, builder -> builder.sized(0.8f, 0.8f).eyeHeight(0.4f)
                    .clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.water.SeaDolphin>> DOLPHIN = ENTITIES.registerEntityType("dolphin",
            io.github.sirschrolli.kingdomsatwar.entity.creature.water.SeaDolphin::new, MobCategory.WATER_CREATURE, builder -> builder.sized(0.9f, 0.6f).eyeHeight(0.3f));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.water.SeaTurtle>> TURTLE = ENTITIES.registerEntityType("turtle",
            io.github.sirschrolli.kingdomsatwar.entity.creature.water.SeaTurtle::new, MobCategory.CREATURE, builder -> builder.sized(1.2f, 0.4f)
                    .passengerAttachments(new net.minecraft.world.phys.Vec3(0.0, 0.55625, -0.25)).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.water.Newt>> AXOLOTL = ENTITIES.registerEntityType("axolotl",
            io.github.sirschrolli.kingdomsatwar.entity.creature.water.Newt::new, MobCategory.AXOLOTLS, builder -> builder.sized(0.75f, 0.42f).eyeHeight(0.2751f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.water.Toad>> FROG = ENTITIES.registerEntityType("frog",
            io.github.sirschrolli.kingdomsatwar.entity.creature.water.Toad::new, MobCategory.CREATURE, builder -> builder.sized(0.5f, 0.5f)
                    .passengerAttachments(new net.minecraft.world.phys.Vec3(0.0, 0.375, -0.25)).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.water.Polliwog>> TADPOLE = ENTITIES.registerEntityType("tadpole",
            io.github.sirschrolli.kingdomsatwar.entity.creature.water.Polliwog::new, MobCategory.CREATURE, builder -> builder.sized(0.4f, 0.3f).eyeHeight(0.19500001f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.water.SeaNautilus>> NAUTILUS = ENTITIES.registerEntityType("nautilus",
            io.github.sirschrolli.kingdomsatwar.entity.creature.water.SeaNautilus::new, MobCategory.WATER_CREATURE, builder -> builder.sized(0.875f, 0.95f).passengerAttachments(1.1375f)
                    .eyeHeight(0.2751f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.water.GhostNautilus>> ZOMBIE_NAUTILUS = ENTITIES.registerEntityType(
            "zombie_nautilus", io.github.sirschrolli.kingdomsatwar.entity.creature.water.GhostNautilus::new, MobCategory.MONSTER, builder -> builder.sized(0.875f, 0.95f).passengerAttachments(1.1375f)
                    .eyeHeight(0.2751f).clientTrackingRange(10));

    // ---------------------------------------------------------------- Golems und Wichtel (E4d)
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.golem.IronSentinel>> IRON_GOLEM = ENTITIES.registerEntityType(
            "iron_golem", io.github.sirschrolli.kingdomsatwar.entity.creature.golem.IronSentinel::new, MobCategory.MISC, builder -> builder.sized(1.4f, 2.7f)
                    .clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.golem.Snowman>> SNOW_GOLEM = ENTITIES.registerEntityType(
            "snow_golem", io.github.sirschrolli.kingdomsatwar.entity.creature.golem.Snowman::new, MobCategory.MISC, builder -> builder
                    .immuneTo(net.minecraft.tags.BlockTags.SNOW_GOLEM_IMMUNE_TO).sized(0.7f, 1.9f).eyeHeight(1.7f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.golem.CopperServant>> COPPER_GOLEM = ENTITIES.registerEntityType(
            "copper_golem", io.github.sirschrolli.kingdomsatwar.entity.creature.golem.CopperServant::new, MobCategory.MISC, builder -> builder.sized(0.49f, 0.98f)
                    .eyeHeight(0.8125f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.golem.HouseSprite>> ALLAY = ENTITIES.registerEntityType(
            "allay", io.github.sirschrolli.kingdomsatwar.entity.creature.golem.HouseSprite::new, MobCategory.CREATURE, builder -> builder.sized(0.35f, 0.6f)
                    .eyeHeight(0.36f).ridingOffset(0.04f).clientTrackingRange(8).updateInterval(2));

    // ---------------------------------------------------------------- Seltene Wesen und der fahrende Händler (E4d-2)
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.rare.PrimevalDigger>> SNIFFER = ENTITIES.registerEntityType(
            "sniffer", io.github.sirschrolli.kingdomsatwar.entity.creature.rare.PrimevalDigger::new, MobCategory.CREATURE, builder -> builder
                    .sized(1.9f, 1.75f).eyeHeight(1.05f).passengerAttachments(2.09375f).nameTagOffset(2.05f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.rare.CloudJelly>> HAPPY_GHAST = ENTITIES.registerEntityType(
            "happy_ghast", io.github.sirschrolli.kingdomsatwar.entity.creature.rare.CloudJelly::new, MobCategory.CREATURE, builder -> builder
                    .sized(4.0f, 4.0f).eyeHeight(2.6f)
                    .passengerAttachments(new net.minecraft.world.phys.Vec3(0.0, 4.0, 1.7), new net.minecraft.world.phys.Vec3(-1.7, 4.0, 0.0),
                            new net.minecraft.world.phys.Vec3(0.0, 4.0, -1.7), new net.minecraft.world.phys.Vec3(1.7, 4.0, 0.0))
                    .ridingOffset(0.5f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.villager.TravelingMerchant>> WANDERING_TRADER = ENTITIES.registerEntityType(
            "wandering_trader", io.github.sirschrolli.kingdomsatwar.entity.villager.TravelingMerchant::new, MobCategory.CREATURE, builder -> builder
                    .sized(0.6f, PERSON).eyeHeight(1.62f).clientTrackingRange(10));
    /** Der Gildenherold auf dem Dorfplatz: gibt Aufträge (seit 2.0). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.villager.GuildHerald>> GUILD_HERALD = ENTITIES.registerEntityType(
            "guild_herald", io.github.sirschrolli.kingdomsatwar.entity.villager.GuildHerald::new, MobCategory.MISC, builder -> builder
                    .sized(0.6f, PERSON).eyeHeight(1.62f).clientTrackingRange(10));

    // ---------------------------------------------------------------- Nether-Volk (E5a)
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Borstling>> PIGLIN = ENTITIES.registerEntityType(
            "piglin", io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Borstling::new, MobCategory.MONSTER, builder -> builder
                    .sized(0.6f, 1.95f).eyeHeight(1.79f).passengerAttachments(2.0125f).ridingOffset(-0.7f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.nether.BristleGiant>> PIGLIN_BRUTE = ENTITIES.registerEntityType(
            "piglin_brute", io.github.sirschrolli.kingdomsatwar.entity.creature.nether.BristleGiant::new, MobCategory.MONSTER, builder -> builder
                    .sized(0.6f, 1.95f).eyeHeight(1.79f).passengerAttachments(2.0125f).ridingOffset(-0.7f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.nether.RottenBristling>> ZOMBIFIED_PIGLIN = ENTITIES.registerEntityType(
            "zombified_piglin", io.github.sirschrolli.kingdomsatwar.entity.creature.nether.RottenBristling::new, MobCategory.MONSTER, builder -> builder
                    .fireImmune().sized(0.6f, 1.95f).eyeHeight(1.79f).passengerAttachments(2.0f).ridingOffset(-0.7f).clientTrackingRange(8));
    // Tiere des Nethers (E5a-2): Maße wie bei Vanilla
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Glutkeiler>> HOGLIN = ENTITIES.registerEntityType(
            "hoglin", io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Glutkeiler::new, MobCategory.MONSTER, builder -> builder
                    .sized(1.3964844f, 1.4f).passengerAttachments(1.49375f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Moderkeiler>> ZOGLIN = ENTITIES.registerEntityType(
            "zoglin", io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Moderkeiler::new, MobCategory.MONSTER, builder -> builder
                    .fireImmune().sized(1.3964844f, 1.4f).passengerAttachments(1.49375f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Lavastelzer>> STRIDER = ENTITIES.registerEntityType(
            "strider", io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Lavastelzer::new, MobCategory.CREATURE, builder -> builder
                    .fireImmune().sized(0.9f, 1.7f).clientTrackingRange(10));
    // übrige Nether-Wesen (E5b): Maße wie bei Vanilla
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Rauchqualle>> GHAST = ENTITIES.registerEntityType(
            "ghast", io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Rauchqualle::new, MobCategory.MONSTER, builder -> builder
                    .fireImmune().sized(4.0f, 4.0f).eyeHeight(2.6f).passengerAttachments(4.0625f).ridingOffset(0.5f).clientTrackingRange(10)
                    .notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Glutgeist>> BLAZE = ENTITIES.registerEntityType(
            "blaze", io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Glutgeist::new, MobCategory.MONSTER, builder -> builder
                    .fireImmune().sized(0.6f, 1.8f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Glutschleim>> MAGMA_CUBE = ENTITIES.registerEntityType(
            "magma_cube", io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Glutschleim::new, MobCategory.MONSTER, builder -> builder
                    .fireImmune().sized(0.52f, 0.52f).eyeHeight(0.325f).spawnDimensionsScale(4.0f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Brandgebein>> WITHER_SKELETON = ENTITIES.registerEntityType(
            "wither_skeleton", io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Brandgebein::new, MobCategory.MONSTER, builder -> builder
                    .fireImmune().immuneTo(BlockTags.WITHER_SKELETON_IMMUNE_TO).sized(0.7f, 2.4f).eyeHeight(2.1f).ridingOffset(-0.875f)
                    .clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Aschenkoenig>> WITHER = ENTITIES.registerEntityType(
            "wither", io.github.sirschrolli.kingdomsatwar.entity.creature.nether.Aschenkoenig::new, MobCategory.MONSTER, builder -> builder
                    .fireImmune().immuneTo(BlockTags.WITHER_IMMUNE_TO).sized(0.9f, 3.5f).clientTrackingRange(10).notInPeaceful()
                    .dontTrackDeltas());

    // ---------------------------------------------------------------- Wesen des Ends (E5c)
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.end.Leerwandler>> ENDERMAN = ENTITIES.registerEntityType(
            "enderman", io.github.sirschrolli.kingdomsatwar.entity.creature.end.Leerwandler::new, MobCategory.MONSTER, builder -> builder
                    .sized(0.6f, 2.9f).eyeHeight(2.55f).passengerAttachments(2.80625f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.end.Leermilbe>> ENDERMITE = ENTITIES.registerEntityType(
            "endermite", io.github.sirschrolli.kingdomsatwar.entity.creature.end.Leermilbe::new, MobCategory.MONSTER, builder -> builder
                    .sized(0.4f, 0.3f).eyeHeight(0.13f).passengerAttachments(0.2375f).clientTrackingRange(8).notInPeaceful());
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creature.end.Schreinling>> SHULKER = ENTITIES.registerEntityType(
            "shulker", io.github.sirschrolli.kingdomsatwar.entity.creature.end.Schreinling::new, MobCategory.MONSTER, builder -> builder
                    .fireImmune().canSpawnFarFromPlayer().sized(1.0f, 1.0f).eyeHeight(0.5f).clientTrackingRange(10));

    // ---------------------------------------------------------------- Wilde Kreaturen
    public static final DeferredHolder<EntityType<?>, EntityType<WildBoarEntity>> WILD_BOAR = ENTITIES.registerEntityType("wild_boar",
            WildBoarEntity::new, MobCategory.CREATURE, builder -> builder.sized(0.9f, 0.9f).eyeHeight(0.6f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<DeerEntity>> DEER = ENTITIES.registerEntityType("deer",
            DeerEntity::new, MobCategory.CREATURE, builder -> builder.sized(0.9f, 1.4f).eyeHeight(1.3f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<GooseEntity>> GOOSE = ENTITIES.registerEntityType("goose",
            GooseEntity::new, MobCategory.CREATURE, builder -> builder.sized(0.5f, 0.9f).eyeHeight(0.8f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<WillOWispEntity>> WILL_O_WISP = ENTITIES.registerEntityType("will_o_wisp",
            WillOWispEntity::new, MobCategory.AMBIENT,
            builder -> builder.sized(0.45f, 0.45f).eyeHeight(0.22f).fireImmune().clientTrackingRange(8));
    // ---------------------------------------------------------------- Wesen des Feenreichs
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.FairyEntity>> FAIRY =
            ENTITIES.registerEntityType("fairy", io.github.sirschrolli.kingdomsatwar.entity.fae.FairyEntity::new, MobCategory.CREATURE,
                    builder -> builder.sized(0.4f, 0.65f).eyeHeight(0.5f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.FaeWispEntity>> FAE_WISP =
            ENTITIES.registerEntityType("fae_wisp", io.github.sirschrolli.kingdomsatwar.entity.fae.FaeWispEntity::new, MobCategory.AMBIENT,
                    builder -> builder.sized(0.45f, 0.45f).eyeHeight(0.22f).fireImmune().clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.MushroomlingEntity>> MUSHROOMLING =
            ENTITIES.registerEntityType("mushroomling", io.github.sirschrolli.kingdomsatwar.entity.fae.MushroomlingEntity::new,
                    MobCategory.CREATURE, builder -> builder.sized(0.6f, 0.95f).eyeHeight(0.55f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.ThornWightEntity>> THORN_WIGHT =
            ENTITIES.registerEntityType("thorn_wight", io.github.sirschrolli.kingdomsatwar.entity.fae.ThornWightEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.8f, 2.3f).eyeHeight(2.0f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.ThornProjectile>> THORN =
            ENTITIES.registerEntityType("thorn", io.github.sirschrolli.kingdomsatwar.entity.fae.ThornProjectile::new, MobCategory.MISC,
                    builder -> builder.sized(0.4f, 0.4f).eyeHeight(0.13f).noLootTable().clientTrackingRange(4).updateInterval(20));
    /** Noctua, die Mottenkönigin: Herrin des Mondhains im Feenreich, schläft in einem Kokon, bis man ihn mit Feenstaub weckt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.MothQueenEntity>> MOTH_QUEEN =
            ENTITIES.registerEntityType("moth_queen", io.github.sirschrolli.kingdomsatwar.entity.fae.MothQueenEntity::new, MobCategory.MONSTER,
                    builder -> builder.sized(3.2f, 2.6f).eyeHeight(2.0f).fireImmune().notInPeaceful().clientTrackingRange(16).updateInterval(2));
    /** Die Meerhexe (0.97): schwebt in Trance über ihrem Kessel in der Hexengrotte am Grund des Urmeers. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.sea.SeaWitchEntity>> SEA_WITCH =
            ENTITIES.registerEntityType("sea_witch", io.github.sirschrolli.kingdomsatwar.entity.sea.SeaWitchEntity::new, MobCategory.MONSTER,
                    builder -> builder.sized(1.4f, 3.2f).eyeHeight(2.85f).notInPeaceful().clientTrackingRange(16).updateInterval(2));
    /** Eine Kugel aus Hexentinte (die Meerhexe, der Hexenstab). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.sea.InkBoltEntity>> INK_BOLT =
            ENTITIES.registerEntityType("ink_bolt", io.github.sirschrolli.kingdomsatwar.entity.sea.InkBoltEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.5f, 0.5f).noLootTable().clientTrackingRange(8).updateInterval(1));
    /** Der Seelenhirte (0.98): steht in Andacht unter seiner Seelenglocke im Seelenpferch des Seelensumpfs (Schattenwelt). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.shadow.SoulShepherdEntity>> SOUL_SHEPHERD =
            ENTITIES.registerEntityType("soul_shepherd", io.github.sirschrolli.kingdomsatwar.entity.shadow.SoulShepherdEntity::new, MobCategory.MONSTER,
                    builder -> builder.sized(1.4f, 3.8f).eyeHeight(3.25f).fireImmune().notInPeaceful().clientTrackingRange(16).updateInterval(2));
    /** Die Sternenweberin (0.99): hängt in Andacht über ihrem Gelege in der Mitte des Sternennetzes (Leere). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarWeaverEntity>> STAR_WEAVER =
            ENTITIES.registerEntityType("star_weaver", io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarWeaverEntity::new, MobCategory.MONSTER,
                    builder -> builder.sized(3.0f, 2.1f).eyeHeight(1.5f).fireImmune().notInPeaceful().clientTrackingRange(16).updateInterval(2));
    /** Ein Sternspinnling (die Brut der Sternenweberin). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarSpiderlingEntity>> STAR_SPIDERLING =
            ENTITIES.registerEntityType("star_spiderling", io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarSpiderlingEntity::new, MobCategory.MONSTER,
                    builder -> builder.sized(0.9f, 0.5f).eyeHeight(0.35f).noLootTable().clientTrackingRange(10));
    /** Der Stundenwächter (1.1): steht erstarrt über dem Uhrwerkherz in der Mitte des großen Zifferblatts am Uhrturm (Abgrund). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.abyss.HourWardenEntity>> HOUR_WARDEN =
            ENTITIES.registerEntityType("hour_warden", io.github.sirschrolli.kingdomsatwar.entity.abyss.HourWardenEntity::new, MobCategory.MONSTER,
                    builder -> builder.sized(1.6f, 4.3f).eyeHeight(3.8f).fireImmune().notInPeaceful().clientTrackingRange(16).updateInterval(2));
    /** Ein Zahnrad des Stundenwächters (rollt über das Zifferblatt). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.abyss.ClockGearEntity>> CLOCK_GEAR =
            ENTITIES.registerEntityType("clock_gear", io.github.sirschrolli.kingdomsatwar.entity.abyss.ClockGearEntity::new, MobCategory.MISC,
                    builder -> builder.sized(1.3f, 1.3f).noLootTable().fireImmune().clientTrackingRange(10).updateInterval(1));
    /** Das Pendel des Stundenwächters (schwingt aus der Höhe über das Zifferblatt). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.abyss.ClockPendulumEntity>> CLOCK_PENDULUM =
            ENTITIES.registerEntityType("clock_pendulum", io.github.sirschrolli.kingdomsatwar.entity.abyss.ClockPendulumEntity::new, MobCategory.MISC,
                    builder -> builder.sized(1.0f, 1.0f).noLootTable().fireImmune().clientTrackingRange(12).updateInterval(1));
    /** Ein Ballen Sternennetz (gespuckt von der Sternenweberin). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarWebShotEntity>> STAR_WEB_SHOT =
            ENTITIES.registerEntityType("star_web_shot", io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarWebShotEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.5f, 0.5f).noLootTable().clientTrackingRange(8).updateInterval(1));
    /** Ein Sternenpfeil (vom Sternenbogen). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarArrowEntity>> STAR_ARROW =
            ENTITIES.registerEntityType("star_arrow", io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarArrowEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.5f, 0.5f).eyeHeight(0.13f).noLootTable().clientTrackingRange(4).updateInterval(20));
    /** Ein Irrlicht (der Seelenhirte). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.shadow.SoulWispEntity>> SOUL_WISP =
            ENTITIES.registerEntityType("soul_wisp", io.github.sirschrolli.kingdomsatwar.entity.shadow.SoulWispEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.5f, 0.5f).noLootTable().clientTrackingRange(8).updateInterval(1));
    /** Der Steinhüter (0.96): kniet am Grund des alten Mondsteinbruchs im Feenreich, bis jemand an den Grund tritt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.StoneKeeperEntity>> STONE_KEEPER =
            ENTITIES.registerEntityType("stone_keeper", io.github.sirschrolli.kingdomsatwar.entity.fae.StoneKeeperEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(2.4f, 3.6f).eyeHeight(3.0f).fireImmune().notInPeaceful()
                            .clientTrackingRange(16).updateInterval(2));
    /** Ein Felsbrocken, den der Steinhüter aus dem Boden reißt und schleudert. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.KeeperBoulderEntity>> KEEPER_BOULDER =
            ENTITIES.registerEntityType("keeper_boulder", io.github.sirschrolli.kingdomsatwar.entity.fae.KeeperBoulderEntity::new,
                    MobCategory.MISC, builder -> builder.sized(1.2f, 1.2f).noLootTable().clientTrackingRange(8).updateInterval(2));
    /** Malleus, der Glutschmied: kniet auf dem Dach der Aschenesse an seinem Amboss, bis jemand ihm zu nahe kommt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.nether.GlutschmiedEntity>> GLUTSCHMIED =
            ENTITIES.registerEntityType("glutschmied", io.github.sirschrolli.kingdomsatwar.entity.nether.GlutschmiedEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.9f, 3.9f).eyeHeight(3.4f).fireImmune().notInPeaceful()
                            .clientTrackingRange(16).updateInterval(2));
    /** Glutklumpen: geschmolzenes Metall, das Malleus im Bogen schleudert. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.nether.GlutklumpenEntity>> GLUTKLUMPEN =
            ENTITIES.registerEntityType("molten_glob", io.github.sirschrolli.kingdomsatwar.entity.nether.GlutklumpenEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.5f, 0.5f).fireImmune().noLootTable().clientTrackingRange(8).updateInterval(2));
    /** Ignara, die Flammenpriesterin (1.2): schwebt betend vor dem Flammenaltar im Flammenheiligtum, bis jemand ihr zu nahe kommt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.nether.IgnaraEntity>> IGNARA =
            ENTITIES.registerEntityType("ignara", io.github.sirschrolli.kingdomsatwar.entity.nether.IgnaraEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.2f, 3.2f).eyeHeight(2.7f).fireImmune().notInPeaceful()
                            .clientTrackingRange(16).updateInterval(2));
    /** Ein Splitter aus Feueropal, den Ignara im Opalregen herabstürzen lässt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.nether.OpalShardEntity>> OPAL_SHARD =
            ENTITIES.registerEntityType("opal_shard", io.github.sirschrolli.kingdomsatwar.entity.nether.OpalShardEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.4f, 0.4f).fireImmune().noLootTable().clientTrackingRange(8).updateInterval(2));
    /** Phasmor, der Leerwandlerkönig (1.5): kniet vor dem Leerenthron im Phasenheiligtum und hält Wache, bis jemand näher kommt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.end.PhasmorEntity>> PHASMOR =
            ENTITIES.registerEntityType("phasmor", io.github.sirschrolli.kingdomsatwar.entity.end.PhasmorEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.0f, 4.1f).eyeHeight(3.7f).notInPeaceful()
                            .clientTrackingRange(16).updateInterval(2));
    /** Ein Trugbild Phasmors: sieht aus wie er, zerfällt beim ersten Treffer. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.end.PhasmorIllusion>> PHASMOR_ILLUSION =
            ENTITIES.registerEntityType("phasmor_illusion", io.github.sirschrolli.kingdomsatwar.entity.end.PhasmorIllusion::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.0f, 4.1f).eyeHeight(3.7f).notInPeaceful().noLootTable()
                            .clientTrackingRange(12).updateInterval(2));
    /** Sordin, der Kantor der Stille (1.7): steht an der Orgel der Stillen Kathedrale und spielt, bis er etwas hört. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.castle.RobberKnightEntity>> ROBBER_KNIGHT =
            ENTITIES.registerEntityType("robber_knight", io.github.sirschrolli.kingdomsatwar.entity.castle.RobberKnightEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.7f, 3.3f).eyeHeight(2.95f).notInPeaceful()
                            .clientTrackingRange(16).updateInterval(2));
    /** Ventor, der Gladiator der Winde (1.9): steigt aus dem Spawner der Böen, sobald alle Käfige der Arena bezwungen sind. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.arena.VentorEntity>> VENTOR =
            ENTITIES.registerEntityType("ventor", io.github.sirschrolli.kingdomsatwar.entity.arena.VentorEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.4f, 3.3f).eyeHeight(2.9f).notInPeaceful()
                            .clientTrackingRange(16).updateInterval(2));
    /** Ventors Sturmdreizack im Flug (auch der des Spielers): Böe beim Aufschlag, kehrt in die Hand zurück. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.arena.StormTridentEntity>> STORM_TRIDENT =
            ENTITIES.registerEntityType("storm_trident", io.github.sirschrolli.kingdomsatwar.entity.arena.StormTridentEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.5f, 0.5f).eyeHeight(0.13f).noLootTable().clientTrackingRange(8).updateInterval(20));
    /** Ein geworfenes Wurfnetz (Ventors oder eines Spielers). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.arena.GladiatorNetEntity>> GLADIATOR_NET =
            ENTITIES.registerEntityType("gladiator_net", io.github.sirschrolli.kingdomsatwar.entity.arena.GladiatorNetEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.5f, 0.5f).noLootTable().clientTrackingRange(8).updateInterval(1));
    /** Quetzara, die Gefiederte Schlange (1.10): schläft eingerollt um den Schlangenaltar in der Grube des Schlangentempels. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.serpent.QuetzaraEntity>> QUETZARA =
            ENTITIES.registerEntityType("quetzara", io.github.sirschrolli.kingdomsatwar.entity.serpent.QuetzaraEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.4f, 1.3f).eyeHeight(0.9f).notInPeaceful()
                            .clientTrackingRange(16).updateInterval(1));
    /** Eine vergiftete Feder aus Quetzaras Krause. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.serpent.QuetzaraFeatherEntity>> QUETZARA_FEATHER =
            ENTITIES.registerEntityType("quetzara_feather", io.github.sirschrolli.kingdomsatwar.entity.serpent.QuetzaraFeatherEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.4f, 0.4f).eyeHeight(0.1f).noLootTable().noSave().clientTrackingRange(8)
                            .updateInterval(20));
    /** Ein Klumpen Gift, den Quetzara spuckt (zerplatzt zu einer Giftwolke). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.serpent.VenomGlobEntity>> VENOM_GLOB =
            ENTITIES.registerEntityType("venom_glob", io.github.sirschrolli.kingdomsatwar.entity.serpent.VenomGlobEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.5f, 0.5f).noLootTable().noSave().clientTrackingRange(8).updateInterval(2));
    /** Quetzaras abgestreifte Haut: eine Täuschung, die als Giftwolke platzt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.serpent.ShedSkinEntity>> SHED_SKIN =
            ENTITIES.registerEntityType("shed_skin", io.github.sirschrolli.kingdomsatwar.entity.serpent.ShedSkinEntity::new,
                    MobCategory.MISC, builder -> builder.sized(1.0f, 1.0f).noLootTable().clientTrackingRange(12).updateInterval(20));
    /** Eine Windhose, die Ventor ruft. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.arena.WindVortexEntity>> WIND_VORTEX =
            ENTITIES.registerEntityType("wind_vortex", io.github.sirschrolli.kingdomsatwar.entity.arena.WindVortexEntity::new,
                    MobCategory.MISC, builder -> builder.sized(1.2f, 3.2f).noLootTable().noSave().clientTrackingRange(10).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.deep.SordinEntity>> SORDIN =
            ENTITIES.registerEntityType("sordin", io.github.sirschrolli.kingdomsatwar.entity.deep.SordinEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.1f, 3.6f).eyeHeight(3.2f).notInPeaceful()
                            .clientTrackingRange(16).updateInterval(2));
    /** Ein Phasenbrocken: ein Block, den Phasmor um sich kreisen lässt und schleudert. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.end.PhaseBoulderEntity>> PHASE_BOULDER =
            ENTITIES.registerEntityType("phase_boulder", io.github.sirschrolli.kingdomsatwar.entity.end.PhaseBoulderEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.9f, 0.9f).fireImmune().noLootTable().clientTrackingRange(10).updateInterval(1));
    /** Asteria, die Sternenreiterin: stößt vom Himmel herab, wenn jemand an den Sternstein der Sternwarte tritt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.end.AsteriaEntity>> ASTERIA =
            ENTITIES.registerEntityType("asteria", io.github.sirschrolli.kingdomsatwar.entity.end.AsteriaEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(3.6f, 2.7f).eyeHeight(2.3f).fireImmune().notInPeaceful()
                            .clientTrackingRange(16).updateInterval(2));
    /** Ein fallender Stern (Asterias Sternenregen, die kleinen Sterne der Sternenlanze). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.end.StarfallEntity>> STARFALL =
            ENTITIES.registerEntityType("starfall", io.github.sirschrolli.kingdomsatwar.entity.end.StarfallEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.5f, 0.5f).fireImmune().noLootTable().clientTrackingRange(10).updateInterval(1));
    /** Asterias Komet: die als Komet geschleuderte Sternenlanze. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.end.CometLanceEntity>> COMET_LANCE =
            ENTITIES.registerEntityType("comet_lance", io.github.sirschrolli.kingdomsatwar.entity.end.CometLanceEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.6f, 0.6f).fireImmune().noLootTable().clientTrackingRange(10).updateInterval(1));
    /** MissMystik, die Feen-Zauberkünstlerin: springt aus dem großen Zylinder der Zauberbühne im Feenreich. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.MissMystikEntity>> MISS_MYSTIK =
            ENTITIES.registerEntityType("miss_mystik", io.github.sirschrolli.kingdomsatwar.entity.fae.MissMystikEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.9f, 2.8f).eyeHeight(2.3f).notInPeaceful()
                            .clientTrackingRange(16).updateInterval(2));
    /** Anni der Troll (0.67): der glitchende Boss der Fehlerzone. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.glitch.AnniTrollEntity>> ANNI_TROLL =
            ENTITIES.registerEntityType("anni_troll", io.github.sirschrolli.kingdomsatwar.entity.glitch.AnniTrollEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(2.2f, 3.8f).eyeHeight(3.2f).notInPeaceful().fireImmune()
                            .clientTrackingRange(16).updateInterval(2));
    /** Ein Fehler-Klon Annis. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.glitch.GlitchCloneEntity>> GLITCH_CLONE =
            ENTITIES.registerEntityType("glitch_clone", io.github.sirschrolli.kingdomsatwar.entity.glitch.GlitchCloneEntity::new,
                    MobCategory.MISC, builder -> builder.sized(1.8f, 3.0f).eyeHeight(2.5f).noLootTable().noSave().clientTrackingRange(12)
                            .updateInterval(2));
    /** Ein Pixel aus Annis Pixelregen. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.glitch.PixelCubeEntity>> PIXEL_CUBE =
            ENTITIES.registerEntityType("pixel_cube", io.github.sirschrolli.kingdomsatwar.entity.glitch.PixelCubeEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.6f, 0.6f).noLootTable().noSave().clientTrackingRange(10).updateInterval(1));
    /** Ein Feld fehlender Textur (Anni). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.glitch.MissingZoneEntity>> MISSING_ZONE =
            ENTITIES.registerEntityType("missing_zone", io.github.sirschrolli.kingdomsatwar.entity.glitch.MissingZoneEntity::new,
                    MobCategory.MISC, builder -> builder.sized(1.0f, 0.1f).noLootTable().noSave().clientTrackingRange(10).updateInterval(20));
    /** Ein Zeilenfehler (Anni): eine leuchtende Zeile, die um sie herumfegt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.glitch.ScanlineEntity>> SCANLINE =
            ENTITIES.registerEntityType("scanline", io.github.sirschrolli.kingdomsatwar.entity.glitch.ScanlineEntity::new,
                    MobCategory.MISC, builder -> builder.sized(1.0f, 0.2f).noLootTable().noSave().clientTrackingRange(10).updateInterval(20));
    /** Ein Nachbild (Anni beim Springen, die Stellen beim Rückruck). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.glitch.AfterimageEntity>> AFTERIMAGE =
            ENTITIES.registerEntityType("afterimage", io.github.sirschrolli.kingdomsatwar.entity.glitch.AfterimageEntity::new,
                    MobCategory.MISC, builder -> builder.sized(1.0f, 1.0f).noLootTable().noSave().clientTrackingRange(10).updateInterval(20));
    /** Ein Spiegelbild MissMystiks (Spiegelkabinett). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.MystikImageEntity>> MYSTIK_IMAGE =
            ENTITIES.registerEntityType("mystik_image", io.github.sirschrolli.kingdomsatwar.entity.fae.MystikImageEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.9f, 2.8f).eyeHeight(2.3f).noLootTable().noSave().clientTrackingRange(12)
                            .updateInterval(2));
    /** Eine Zauberkarte (MissMystiks Kartenfächer, das Kartendeck der Mystik) – oder die riesige Karte von „Zieh eine Karte!“. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.MagicCardEntity>> MAGIC_CARD =
            ENTITIES.registerEntityType("magic_card", io.github.sirschrolli.kingdomsatwar.entity.fae.MagicCardEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.4f, 0.25f).noLootTable().clientTrackingRange(8).updateInterval(1));
    /** Eine Lichttaube (MissMystik). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.LightDoveEntity>> LIGHT_DOVE =
            ENTITIES.registerEntityType("light_dove", io.github.sirschrolli.kingdomsatwar.entity.fae.LightDoveEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.4f, 0.35f).noLootTable().clientTrackingRange(8).updateInterval(1));
    /** MissMystiks Zylinder beim Hut-Trick. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.MagicHatEntity>> MAGIC_HAT =
            ENTITIES.registerEntityType("magic_hat", io.github.sirschrolli.kingdomsatwar.entity.fae.MagicHatEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.7f, 0.6f).noLootTable().noSave().clientTrackingRange(10).updateInterval(1));
    /** Ein Schwert der Schwerterkiste (MissMystik). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.MagicSwordEntity>> MAGIC_SWORD =
            ENTITIES.registerEntityType("magic_sword", io.github.sirschrolli.kingdomsatwar.entity.fae.MagicSwordEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.3f, 0.3f).noLootTable().noSave().clientTrackingRange(10).updateInterval(2));
    /** Mondfalter: die kleinen Diener der Mottenkönigin (verglimmen nach einer halben Minute). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.fae.MoonMothEntity>> MOON_MOTH =
            ENTITIES.registerEntityType("moon_moth", io.github.sirschrolli.kingdomsatwar.entity.fae.MoonMothEntity::new, MobCategory.MONSTER,
                    builder -> builder.sized(0.6f, 0.5f).eyeHeight(0.25f).notInPeaceful().clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<CaveTrollEntity>> CAVE_TROLL = ENTITIES.registerEntityType("cave_troll",
            CaveTrollEntity::new, MobCategory.MONSTER, builder -> builder.sized(1.4f, 2.9f).eyeHeight(2.45f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<LindwormEntity>> LINDWORM = ENTITIES.registerEntityType("lindworm",
            LindwormEntity::new, MobCategory.MONSTER, builder -> builder.sized(1.6f, 1.3f).eyeHeight(1.1f).clientTrackingRange(10));

    // ---------------------------------------------------------------- Neue Monster (0.69)
    /** Werwolf: nachts in den Wäldern, bei Vollmond besonders oft. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.monster.WerewolfEntity>> WEREWOLF = ENTITIES.registerEntityType(
            "werewolf", io.github.sirschrolli.kingdomsatwar.entity.monster.WerewolfEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(1.0f, 2.35f).eyeHeight(2.05f).clientTrackingRange(10));
    /** Vampir (2.0): nur im Vampir-Modus, nachts – wen er tötet, der wird selbst einer. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.monster.VampireEntity>> VAMPIRE = ENTITIES.registerEntityType(
            "vampire", io.github.sirschrolli.kingdomsatwar.entity.monster.VampireEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10));
    /** Moorschlurfer: lauert halb versunken in Sümpfen und Mooren. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.monster.MireShamblerEntity>> MIRE_SHAMBLER = ENTITIES.registerEntityType(
            "mire_shambler", io.github.sirschrolli.kingdomsatwar.entity.monster.MireShamblerEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(1.4f, 2.1f).eyeHeight(1.75f).clientTrackingRange(10));
    /** Glutwurm: schwimmt in den Lavaseen des Nethers. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.monster.EmberWyrmEntity>> EMBER_WYRM = ENTITIES.registerEntityType(
            "ember_wyrm", io.github.sirschrolli.kingdomsatwar.entity.monster.EmberWyrmEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(1.8f, 1.3f).eyeHeight(1.0f).fireImmune().clientTrackingRange(12));
    /** Aschengeist: schwebt durch Seelensandtäler und Basaltdeltas. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.monster.AshWraithEntity>> ASH_WRAITH = ENTITIES.registerEntityType(
            "ash_wraith", io.github.sirschrolli.kingdomsatwar.entity.monster.AshWraithEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(0.9f, 2.2f).eyeHeight(1.9f).fireImmune().clientTrackingRange(10));
    // ---------------------------------------------------------------- Monster der Schattenwelt und des Ends (0.71)
    /** Seelenreiher: watet durch die Seelensümpfe der Schattenwelt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.monster.SoulHeronEntity>> SOUL_HERON = ENTITIES.registerEntityType(
            "soul_heron", io.github.sirschrolli.kingdomsatwar.entity.monster.SoulHeronEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(0.9f, 2.4f).eyeHeight(2.15f).clientTrackingRange(10));
    /** Nachtwidder: stürmt über die Schattengipfel und die Bleiche Öde. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.monster.NightRamEntity>> NIGHT_RAM = ENTITIES.registerEntityType(
            "night_ram", io.github.sirschrolli.kingdomsatwar.entity.monster.NightRamEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(1.3f, 1.6f).eyeHeight(1.3f).clientTrackingRange(10));
    /** Rissjäger: jagt zu zweit auf den äußeren End-Inseln. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.monster.RiftHoundEntity>> RIFT_HOUND = ENTITIES.registerEntityType(
            "rift_hound", io.github.sirschrolli.kingdomsatwar.entity.monster.RiftHoundEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(0.9f, 1.3f).eyeHeight(1.1f).clientTrackingRange(10));
    /** Chorusschlund: eine fleischfressende Choruspflanze der äußeren End-Inseln. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.monster.ChorusMawEntity>> CHORUS_MAW = ENTITIES.registerEntityType(
            "chorus_maw", io.github.sirschrolli.kingdomsatwar.entity.monster.ChorusMawEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(1.0f, 2.3f).eyeHeight(1.9f).clientTrackingRange(10));
    /** Geschosse der neuen Monster: Schlammklumpen, Magmabatzen, Seelenfeuer, Chorussamen. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.monster.MonsterShot>> MONSTER_SHOT = ENTITIES.registerEntityType(
            "monster_shot", io.github.sirschrolli.kingdomsatwar.entity.monster.MonsterShot::new, MobCategory.MISC,
            builder -> builder.sized(0.4f, 0.4f).noLootTable().clientTrackingRange(6).updateInterval(10));

    // ---------------------------------------------------------------- Kreaturen der Schattenwelt
    /** Schattenpirscher: unsichtbar, solange man ihn nicht ansieht. */
    public static final DeferredHolder<EntityType<?>, EntityType<ShadeStalkerEntity>> SHADE_STALKER = ENTITIES.registerEntityType("shade_stalker",
            ShadeStalkerEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(0.7f, 2.5f).eyeHeight(2.2f).notInPeaceful().clientTrackingRange(10));
    /** Kristallkriecher: klettert an Wänden, Kristallsplitter auf dem Rücken. */
    public static final DeferredHolder<EntityType<?>, EntityType<CrystalCrawlerEntity>> CRYSTAL_CRAWLER = ENTITIES.registerEntityType(
            "crystal_crawler", CrystalCrawlerEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(1.2f, 0.65f).eyeHeight(0.45f).notInPeaceful().clientTrackingRange(8));
    /** Nachtschwinge: Flugjäger über den Gipfeln und Inseln. */
    public static final DeferredHolder<EntityType<?>, EntityType<NightWingEntity>> NIGHT_WING = ENTITIES.registerEntityType("night_wing",
            NightWingEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(1.0f, 0.55f).eyeHeight(0.2f).passengerAttachments(0.35f).ridingOffset(-0.125f).notInPeaceful()
                    .clientTrackingRange(10));
    /** Mondhirsch: friedlich, mit leuchtendem Kristallgeweih. */
    public static final DeferredHolder<EntityType<?>, EntityType<MoonStagEntity>> MOON_STAG = ENTITIES.registerEntityType("moon_stag",
            MoonStagEntity::new, MobCategory.CREATURE, builder -> builder.sized(0.9f, 1.4f).eyeHeight(1.3f).clientTrackingRange(10));
    /** Glimmerfalter: leuchtende Nachtfalter über den Wiesen. */
    public static final DeferredHolder<EntityType<?>, EntityType<GlimmerMothEntity>> GLIMMER_MOTH = ENTITIES.registerEntityType("glimmer_moth",
            GlimmerMothEntity::new, MobCategory.AMBIENT, builder -> builder.sized(0.5f, 0.4f).eyeHeight(0.2f).clientTrackingRange(8));

    // ---------------------------------------------------------------- Wesen der Leere
    /** Leerenschlund: schwebender Räuber, saugt seine Beute an. */
    public static final DeferredHolder<EntityType<?>, EntityType<VoidMawEntity>> VOID_MAW = ENTITIES.registerEntityType("void_maw",
            VoidMawEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(1.4f, 2.3f).eyeHeight(1.6f).notInPeaceful().clientTrackingRange(10));
    /** Splitterwächter: ruhender Wächter der Ruinen aus Sternenmarmor. */
    public static final DeferredHolder<EntityType<?>, EntityType<ShardWardenEntity>> SHARD_WARDEN = ENTITIES.registerEntityType("shard_warden",
            ShardWardenEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(1.5f, 2.9f).eyeHeight(2.7f).notInPeaceful().clientTrackingRange(10));
    /** Zerrling: verzerrtes Wesen, springt durch den Raum. */
    public static final DeferredHolder<EntityType<?>, EntityType<DistortlingEntity>> DISTORTLING = ENTITIES.registerEntityType("distortling",
            DistortlingEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(0.7f, 2.3f).eyeHeight(2.0f).notInPeaceful().clientTrackingRange(10));
    /** Sternenrochen: friedlicher Riese der Leere, mit Leerenblüten zu zähmen und zu reiten. */
    public static final DeferredHolder<EntityType<?>, EntityType<StarRayEntity>> STAR_RAY = ENTITIES.registerEntityType("star_ray",
            StarRayEntity::new, MobCategory.CREATURE,
            builder -> builder.sized(2.4f, 0.8f).eyeHeight(0.5f).passengerAttachments(0.72f).clientTrackingRange(12));
    /** Der Zerbrochene König: Boss der Leere, schwebt über seinem Thron der Alten. */
    public static final DeferredHolder<EntityType<?>, EntityType<ShatteredKingEntity>> SHATTERED_KING = ENTITIES.registerEntityType(
            "shattered_king", ShatteredKingEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(3.2f, 6.0f).eyeHeight(5.2f).fireImmune().notInPeaceful().clientTrackingRange(16).updateInterval(2));
    // ---------------------------------------------------------------- der Weltenfresser (0.73)
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.abyss.WorldEaterEntity>> WORLD_EATER =
            ENTITIES.registerEntityType("world_eater", io.github.sirschrolli.kingdomsatwar.entity.abyss.WorldEaterEntity::new, MobCategory.MONSTER,
                    builder -> builder.sized(5.0f, 4.5f).eyeHeight(2.6f).fireImmune().notInPeaceful().clientTrackingRange(24).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.abyss.WorldChunkEntity>> WORLD_CHUNK =
            ENTITIES.registerEntityType("world_chunk", io.github.sirschrolli.kingdomsatwar.entity.abyss.WorldChunkEntity::new, MobCategory.MISC,
                    builder -> builder.sized(1.0f, 1.0f).noLootTable().clientTrackingRange(10).updateInterval(2));
    // ---------------------------------------------------------------- Schrolli der Schöpfer (0.75)
    /** Schrolli der Schöpfer: der stärkste Boss der Mod (zwei Gestalten), gerufen am Altar des Schöpfers. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity>> SCHROLLI =
            ENTITIES.registerEntityType("schrolli", io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity::new, MobCategory.MONSTER,
                    builder -> builder.sized(2.4f, 5.8f).eyeHeight(4.9f).fireImmune().notInPeaceful().clientTrackingRange(24).updateInterval(1));
    /** Ein Trugbild Schrollis (seit 2.0): Es sieht aus wie er und zerspringt beim ersten Treffer. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliMirage>> SCHROLLI_MIRAGE =
            ENTITIES.registerEntityType("schrolli_mirage", io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliMirage::new, MobCategory.MONSTER,
                    builder -> builder.sized(2.4f, 5.8f).eyeHeight(4.9f).fireImmune().noLootTable().noSave().notInPeaceful().clientTrackingRange(24).updateInterval(1));
    /** Was Schrolli im Kampf aus Licht formt (seit 2.0): riesige Hände, die rollende Welt, Abbilder alter Bosse. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorWorkEntity>> CREATOR_WORK =
            // (ohne noSave: Auf etwas, das sich nicht speichern lässt, setzt Minecraft niemanden – die Hände könnten nicht packen; siehe CreatorWorkEntity.shouldBeSaved)
            ENTITIES.registerEntityType("creator_work", io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorWorkEntity::new, MobCategory.MISC,
                    builder -> builder.sized(1.0f, 1.0f).fireImmune().noLootTable().noSummon().clientTrackingRange(16).updateInterval(1));
    /** Was Spieler mit seiner Beute werfen (seit 2.0): der Himmelsspeer, die Lichtsichel, die kleinen Welten der Weltkugel. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorShotEntity>> CREATOR_SHOT =
            ENTITIES.registerEntityType("creator_shot", io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorShotEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.5f, 0.5f).fireImmune().noLootTable().noSave().noSummon().clientTrackingRange(8).updateInterval(1));
    /** Die Weltkugel an der Seite eines Spielers (seit 2.0). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creator.WorldOrbEntity>> WORLD_ORB =
            ENTITIES.registerEntityType("world_orb", io.github.sirschrolli.kingdomsatwar.entity.creator.WorldOrbEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.6f, 0.6f).fireImmune().noLootTable().noSave().noSummon().clientTrackingRange(8).updateInterval(1));
    /** Ein Koloss am Rand seines Hofs (seit 2.0): vierzig Blöcke hoch, aus Stein, bis er erwacht. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorColossusEntity>> CREATOR_COLOSSUS =
            ENTITIES.registerEntityType("creator_colossus", io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorColossusEntity::new, MobCategory.MISC,
                    builder -> builder.sized(4.0f, 8.0f).fireImmune().noLootTable().noSave().noSummon().clientTrackingRange(24).updateInterval(4));
    /** Was um seinen Hof treibt (seit 2.0): die Weltenschlange, Augen am Himmel, ferne Welten, die Räder des Himmels – nur ein Bild. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorVistaEntity>> CREATOR_VISTA =
            ENTITIES.registerEntityType("creator_vista", io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorVistaEntity::new, MobCategory.MISC,
                    builder -> builder.sized(1.0f, 1.0f).fireImmune().noLootTable().noSave().noSummon().clientTrackingRange(24).updateInterval(20));
    /** Seraphling: ein kleiner Lichtbote Schrollis. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creator.SeraphlingEntity>> SERAPHLING =
            ENTITIES.registerEntityType("seraphling", io.github.sirschrolli.kingdomsatwar.entity.creator.SeraphlingEntity::new, MobCategory.MONSTER,
                    builder -> builder.sized(0.8f, 1.2f).eyeHeight(0.85f).fireImmune().noLootTable().notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Die Geschosse Schrollis: Lichtspeere, Federn, Lichtpfeile, Sterne, Heiligenscheine, die Weltkugel, Welten und die Sonne. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.creator.DivineShotEntity>> DIVINE_SHOT =
            ENTITIES.registerEntityType("divine_shot", io.github.sirschrolli.kingdomsatwar.entity.creator.DivineShotEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.7f, 0.7f).fireImmune().noLootTable().noSave().clientTrackingRange(16).updateInterval(1));
    // ---------------------------------------------------------------- Wesen des Meeres
    /** Mantarochen: friedlicher Riese der warmen und tiefen Meere, springt aus dem Wasser. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.sea.MantaRayEntity>> MANTA_RAY =
            ENTITIES.registerEntityType("manta_ray", io.github.sirschrolli.kingdomsatwar.entity.sea.MantaRayEntity::new,
                    MobCategory.WATER_CREATURE, builder -> builder.sized(2.2f, 0.7f).eyeHeight(0.35f).clientTrackingRange(12));
    /** Leuchtqualle: treibt in leuchtenden Schwärmen, nesselt bei Berührung; lässt sich im Eimer fangen. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.sea.GlowJellyfishEntity>> GLOW_JELLYFISH =
            ENTITIES.registerEntityType("glow_jellyfish", io.github.sirschrolli.kingdomsatwar.entity.sea.GlowJellyfishEntity::new,
                    MobCategory.WATER_AMBIENT, builder -> builder.sized(0.7f, 0.9f).eyeHeight(0.45f).clientTrackingRange(8));
    /** Hai: Jäger der warmen und tiefen Meere – kreist um Schwimmer und stößt dann zu. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.sea.SharkEntity>> SHARK =
            ENTITIES.registerEntityType("shark", io.github.sirschrolli.kingdomsatwar.entity.sea.SharkEntity::new,
                    MobCategory.WATER_CREATURE, builder -> builder.sized(1.3f, 0.85f).eyeHeight(0.45f).clientTrackingRange(10));
    /** Anglerfisch: lauert in der dunklen Tiefsee hinter seinem leuchtenden Köder. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.sea.AnglerfishEntity>> ANGLERFISH =
            ENTITIES.registerEntityType("anglerfish", io.github.sirschrolli.kingdomsatwar.entity.sea.AnglerfishEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.0f, 0.9f).eyeHeight(0.55f).notInPeaceful().clientTrackingRange(10));
    /** Riesenkrabbe: läuft seitwärts über Strände und flachen Meeresgrund, kneift zu, wenn man sie reizt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.sea.GiantCrabEntity>> GIANT_CRAB =
            ENTITIES.registerEntityType("giant_crab", io.github.sirschrolli.kingdomsatwar.entity.sea.GiantCrabEntity::new,
                    MobCategory.CREATURE, builder -> builder.sized(1.1f, 0.6f).eyeHeight(0.5f).clientTrackingRange(10));
    /** Karkinos, der Riffkoloss: Boss des Versunkenen Atolls – ein riesiger Einsiedler mit einer Tempelkuppel als Gehäuse. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.sea.ReefColossusEntity>> REEF_COLOSSUS =
            ENTITIES.registerEntityType("reef_colossus", io.github.sirschrolli.kingdomsatwar.entity.sea.ReefColossusEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(5.2f, 4.2f).eyeHeight(3.2f).notInPeaceful().clientTrackingRange(16)
                            .updateInterval(2));
    /** Der Kraken (seit 0.91): Herr des Urmeers, Boss des Krakenschlunds – ragt turmhoch aus dem Wasser, seine Arme reichen weit. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.sea.KrakenEntity>> KRAKEN =
            ENTITIES.registerEntityType("kraken", io.github.sirschrolli.kingdomsatwar.entity.sea.KrakenEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(10.0f, 15.0f).eyeHeight(3.5f).notInPeaceful().fireImmune()
                            .clientTrackingRange(20).updateInterval(2));
    /** Ein Arm des Kraken, der beim Tentakelkäfig aus dem Wasser bricht (seit 1.00). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.sea.KrakenTentacleEntity>> KRAKEN_TENTACLE =
            ENTITIES.registerEntityType("kraken_tentacle", io.github.sirschrolli.kingdomsatwar.entity.sea.KrakenTentacleEntity::new,
                    MobCategory.MISC, builder -> builder.sized(1.4f, 7.0f).noLootTable().fireImmune().clientTrackingRange(10).updateInterval(1));
    /** Kristallsplitter: Geschoss des Splitterwächters. */
    public static final DeferredHolder<EntityType<?>, EntityType<WardenShardEntity>> WARDEN_SHARD = ENTITIES.registerEntityType("warden_shard",
            WardenShardEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.4f, 0.4f).noLootTable().clientTrackingRange(8).updateInterval(1));

    /** Goblin-Händler (seit 3.3.2): hat am Fuß der Wendeltreppe mancher Dungeonebene seinen Stand, handelt gegen Münzen. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.GoblinTrader>> GOBLIN_TRADER =
            ENTITIES.registerEntityType("goblin_trader", io.github.sirschrolli.kingdomsatwar.entity.dungeon.GoblinTrader::new, MobCategory.MISC,
                    builder -> builder.sized(0.6f, 1.25f).eyeHeight(1.0f).noLootTable().clientTrackingRange(10));

    // ---------------------------------------------------------------- Das Meervolk (seit 0.93)
    /** Meerjungfrau: Bewohnerin der Meeresdörfer im Urmeer, tauscht gegen Perlen (Beruf und Gestalt je Tier). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.merfolk.MermaidEntity>> MERMAID =
            ENTITIES.registerEntityType("mermaid", io.github.sirschrolli.kingdomsatwar.entity.merfolk.MermaidEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.75f, 2.0f).eyeHeight(1.75f).clientTrackingRange(10));
    /** Tritonwache: schützt die Meeresdörfer mit dem Dreizack. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.merfolk.TritonEntity>> TRITON =
            ENTITIES.registerEntityType("triton", io.github.sirschrolli.kingdomsatwar.entity.merfolk.TritonEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.75f, 2.0f).eyeHeight(1.75f).clientTrackingRange(10));

    // ---------------------------------------------------------------- Die Umbrer (Volk der Schattenwelt)
    /** Umbrer: Bewohner der Dörfer, tauschen gegen Mondsilber (Beruf je Tier). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.umbrer.UmbrerEntity>> UMBRER =
            ENTITIES.registerEntityType("umbrer", io.github.sirschrolli.kingdomsatwar.entity.umbrer.UmbrerEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.6f, 2.15f).eyeHeight(1.9f).clientTrackingRange(10));
    /** Wächter der Umbrer: schützen die Dörfer. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.umbrer.UmbrerGuardEntity>> UMBRER_GUARD =
            ENTITIES.registerEntityType("umbrer_guard", io.github.sirschrolli.kingdomsatwar.entity.umbrer.UmbrerGuardEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.6f, 2.15f).eyeHeight(1.9f).clientTrackingRange(10));

    // ---------------------------------------------------------------- Drachen-Bosse
    /** Pyrrhon, der Aschenfürst (Feuer). */
    public static final DeferredHolder<EntityType<?>, EntityType<PyrrhonEntity>> PYRRHON = ENTITIES.registerEntityType("fire_dragon_boss",
            PyrrhonEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(6.0f, 6.0f).eyeHeight(7.0f).fireImmune().clientTrackingRange(16).updateInterval(2));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.boss.ice.GlaciaraEntity>> GLACIARA =
            ENTITIES.registerEntityType("ice_dragon_boss", io.github.sirschrolli.kingdomsatwar.entity.boss.ice.GlaciaraEntity::new, MobCategory.MONSTER,
                    builder -> builder.sized(5.0f, 6.0f).eyeHeight(8.0f).fireImmune()
                            .clientTrackingRange(16).updateInterval(2));
    /** Verdantis, die Hüterin des Hains (Natur). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.boss.nature.VerdantisEntity>> VERDANTIS =
            ENTITIES.registerEntityType("nature_dragon_boss", io.github.sirschrolli.kingdomsatwar.entity.boss.nature.VerdantisEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(6.0f, 5.5f).eyeHeight(6.5f).clientTrackingRange(16).updateInterval(2));
    /** Terragon, der Bergbrecher (Erde). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.boss.earth.TerragonEntity>> TERRAGON =
            ENTITIES.registerEntityType("earth_dragon_boss", io.github.sirschrolli.kingdomsatwar.entity.boss.earth.TerragonEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(6.5f, 5.0f).eyeHeight(5.5f).clientTrackingRange(16).updateInterval(2));
    /** Voltarion, der Sturmbringer (Blitz). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.boss.lightning.VoltarionEntity>> VOLTARION =
            ENTITIES.registerEntityType("lightning_dragon_boss", io.github.sirschrolli.kingdomsatwar.entity.boss.lightning.VoltarionEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(5.0f, 6.0f).eyeHeight(7.5f).fireImmune().clientTrackingRange(16).updateInterval(2));
    /** Thalassa, die Herrin der Tiefe (Wasser). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.boss.water.ThalassaEntity>> THALASSA =
            ENTITIES.registerEntityType("water_dragon_boss", io.github.sirschrolli.kingdomsatwar.entity.boss.water.ThalassaEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(4.5f, 3.5f).eyeHeight(3.0f).clientTrackingRange(16).updateInterval(2));
    /** Nyxar, der Schattendrache – Endgegner der Schattenwelt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.boss.shadow.NyxarEntity>> NYXAR =
            ENTITIES.registerEntityType("shadow_dragon_boss", io.github.sirschrolli.kingdomsatwar.entity.boss.shadow.NyxarEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(6.0f, 6.5f).eyeHeight(8.0f).fireImmune().clientTrackingRange(16).updateInterval(2));
    /** Rankling: Diener von Verdantis (wird nicht gespeichert). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.boss.nature.VinelingEntity>> VINELING =
            ENTITIES.registerEntityType("vineling", io.github.sirschrolli.kingdomsatwar.entity.boss.nature.VinelingEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.8f, 1.6f).eyeHeight(1.35f).noSave().clientTrackingRange(10));
    /** Geschosse der Bosse (Feuerbälle, Meteore …). */
    public static final DeferredHolder<EntityType<?>, EntityType<BossProjectile>> BOSS_PROJECTILE = ENTITIES.registerEntityType("boss_projectile",
            BossProjectile::new, MobCategory.MISC,
            builder -> builder.sized(1.0f, 1.0f).fireImmune().noLootTable().clientTrackingRange(10).updateInterval(1));

    /** Bannpfeil der Himmelswacht (0.82): lädt als Siegel über dem Boss und jagt dann einem Flieger nach. Wird nicht gespeichert. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.boss.sky.SkyBoltEntity>> SKY_BOLT =
            ENTITIES.registerEntityType("sky_bolt", io.github.sirschrolli.kingdomsatwar.entity.boss.sky.SkyBoltEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.6f, 0.6f).fireImmune().noLootTable().noSave().clientTrackingRange(16).updateInterval(1));

    // ---------------------------------------------------------------- Erzmagier
    /** Ein Erzmagier je Element (wacht in der Spitze seines Turms). */
    public static final Map<DragonType, DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.boss.mage.MageBossEntity>>>
            MAGES = new EnumMap<>(DragonType.class);

    static {
        for (DragonType type : DragonType.values()) {
            MAGES.put(type, ENTITIES.registerEntityType(type.id() + "_mage",
                    (entityType, level) -> new io.github.sirschrolli.kingdomsatwar.entity.boss.mage.MageBossEntity(entityType, level, type),
                    MobCategory.MONSTER, builder -> {
                        builder.sized(0.9f, 2.6f).eyeHeight(2.3f).clientTrackingRange(12).updateInterval(2);
                        return type == DragonType.FIRE ? builder.fireImmune() : builder;
                    }));
        }
    }

    /** Spiegelbild eines Erzmagiers (wird nicht gespeichert). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.boss.mage.MageImageEntity>> MAGE_IMAGE =
            ENTITIES.registerEntityType("mage_image", io.github.sirschrolli.kingdomsatwar.entity.boss.mage.MageImageEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.9f, 2.6f).eyeHeight(2.3f).noSave().noLootTable().clientTrackingRange(10));

    /** Magisches Geschoss der Erzmagier. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.boss.mage.MagicMissile>> MAGIC_MISSILE =
            ENTITIES.registerEntityType("magic_missile", io.github.sirschrolli.kingdomsatwar.entity.boss.mage.MagicMissile::new,
                    MobCategory.MISC, builder -> builder.sized(0.5f, 0.5f).fireImmune().noLootTable().clientTrackingRange(10).updateInterval(1));

    /** Sichtbare Zauberwirkungen: Runenkreise, Strahlen, Säulen, Felsspitzen, Ranken, Eiskerker, Wellen (wird nicht gespeichert). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity>> SPELL_FX =
            ENTITIES.registerEntityType("spell_fx", io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.5f, 0.5f).fireImmune().noLootTable().noSave().noSummon().clientTrackingRange(10)
                            .updateInterval(2));

    /** Zaubergeschosse mit eigener Gestalt: Feuerblitz, Phönix, Frostlanze. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.magic.fx.SpellProjectile>> SPELL_PROJECTILE =
            ENTITIES.registerEntityType("spell_projectile", io.github.sirschrolli.kingdomsatwar.magic.fx.SpellProjectile::new, MobCategory.MISC,
                    builder -> builder.sized(0.6f, 0.6f).fireImmune().noLootTable().noSummon().clientTrackingRange(10).updateInterval(1));

    // =====================================================================================
    // Belagerungswaffen
    // =====================================================================================

    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity>> CATAPULT =
            siege("catapult", io.github.sirschrolli.kingdomsatwar.siege.SiegeType.CATAPULT);
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity>> TREBUCHET =
            siege("trebuchet", io.github.sirschrolli.kingdomsatwar.siege.SiegeType.TREBUCHET);
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity>> BALLISTA =
            siege("ballista", io.github.sirschrolli.kingdomsatwar.siege.SiegeType.BALLISTA);
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity>> BATTERING_RAM =
            siege("battering_ram", io.github.sirschrolli.kingdomsatwar.siege.SiegeType.RAM);
    /** Belagerungsturm (mit Fallbrücke) und Planwagen – Fahrzeuge derselben Art. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity>> SIEGE_TOWER =
            siege("siege_tower", io.github.sirschrolli.kingdomsatwar.siege.SiegeType.SIEGE_TOWER);
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity>> WAGON =
            siege("wagon", io.github.sirschrolli.kingdomsatwar.siege.SiegeType.WAGON);
    /** Kanone und Pulverfass (seit 2.0, Teil 10). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity>> CANNON =
            siege("cannon", io.github.sirschrolli.kingdomsatwar.siege.SiegeType.CANNON);
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.siege.PowderKegEntity>> POWDER_KEG =
            ENTITIES.registerEntityType("powder_keg", io.github.sirschrolli.kingdomsatwar.siege.PowderKegEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.74f, 0.9f).noLootTable().clientTrackingRange(10).updateInterval(1));

    /** Steinkugeln, Brocken und Ballistenbolzen. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.siege.SiegeProjectile>> SIEGE_PROJECTILE =
            ENTITIES.registerEntityType("siege_projectile", io.github.sirschrolli.kingdomsatwar.siege.SiegeProjectile::new, MobCategory.MISC,
                    builder -> builder.sized(0.6f, 0.6f).noLootTable().clientTrackingRange(12).updateInterval(2));

    private static DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity>> siege(String name,
            io.github.sirschrolli.kingdomsatwar.siege.SiegeType type) {
        return ENTITIES.registerEntityType(name, (entityType, level) -> switch (type) {
            case SIEGE_TOWER -> new io.github.sirschrolli.kingdomsatwar.siege.SiegeTowerEntity(entityType, level);
            case WAGON -> new io.github.sirschrolli.kingdomsatwar.siege.SiegeWagonEntity(entityType, level);
            default -> new io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity(entityType, level, type);
        }, MobCategory.MISC, builder -> builder.sized(type.width(), type.height()).noLootTable().clientTrackingRange(10).updateInterval(1));
    }

    /** Der Wesenstyp einer Belagerungswaffe. */
    public static EntityType<io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity> siegeWeapon(
            io.github.sirschrolli.kingdomsatwar.siege.SiegeType type) {
        return switch (type) {
            case CATAPULT -> CATAPULT.get();
            case TREBUCHET -> TREBUCHET.get();
            case BALLISTA -> BALLISTA.get();
            case RAM -> BATTERING_RAM.get();
            case SIEGE_TOWER -> SIEGE_TOWER.get();
            case WAGON -> WAGON.get();
            case CANNON -> CANNON.get();
        };
    }

    /** Unsichtbarer Träger der Lichteffekte beim Siegelbruch. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.SealBreakEntity>> SEAL_BREAK =
            ENTITIES.registerEntityType("seal_break", io.github.sirschrolli.kingdomsatwar.entity.SealBreakEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.5f, 0.5f).fireImmune().noLootTable().noSave().clientTrackingRange(16).updateInterval(1));

    /** Träger der Lichteffekte im Erzähl-Intro (nur auf dem eigenen Bildschirm, nie auf dem Server). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.IntroVisionEntity>> INTRO_VISION =
            ENTITIES.registerEntityType("intro_vision", io.github.sirschrolli.kingdomsatwar.entity.IntroVisionEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.5f, 0.5f).fireImmune().noLootTable().noSave().noSummon().clientTrackingRange(16));

    /** Der Boss einer Drachenart (null, solange er noch nicht gebaut ist). */
    public static @org.jspecify.annotations.Nullable EntityType<? extends io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity> bossType(
            DragonType element) {
        return switch (element) {
            case FIRE -> PYRRHON.get();
            case ICE -> GLACIARA.get();
            case NATURE -> VERDANTIS.get();
            case EARTH -> TERRAGON.get();
            case LIGHTNING -> VOLTARION.get();
            case WATER -> THALASSA.get();
            default -> null;
        };
    }

    // ---------------------------------------------------------------- Möbel
    /** Unsichtbarer Sitz auf Stühlen, Bänken und dem Thron. */
    public static final DeferredHolder<EntityType<?>, EntityType<SeatEntity>> SEAT = ENTITIES.registerEntityType("seat",
            SeatEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.001f, 0.001f).noLootTable().noSummon().clientTrackingRange(10).updateInterval(20));

    // ---------------------------------------------------------------- Mini-Bosse der Tiefe (1.15)
    /** Die Brutmutter: wacht in der Brutgrotte über ihre Eiersäcke. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.BroodMotherEntity>> BROOD_MOTHER =
            ENTITIES.registerEntityType("brood_mother", io.github.sirschrolli.kingdomsatwar.entity.miniboss.BroodMotherEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.4f, 0.9f).eyeHeight(0.65f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Morvan, der Gruftkönig: sitzt am Ende der Gruft der Vergessenen auf seinem Thron. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.CryptKingEntity>> CRYPT_KING =
            ENTITIES.registerEntityType("crypt_king", io.github.sirschrolli.kingdomsatwar.entity.miniboss.CryptKingEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.99f).eyeHeight(1.74f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Der Runenwächter: steht reglos am Ende der Zwergenhalle. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.RuneWardenEntity>> RUNE_WARDEN =
            ENTITIES.registerEntityType("rune_warden", io.github.sirschrolli.kingdomsatwar.entity.miniboss.RuneWardenEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.4f, 2.7f).eyeHeight(2.35f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Grumbold, der Trollvater: schläft in der Trollhöhle auf seinem Knochenhaufen. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.TrollFatherEntity>> TROLL_FATHER =
            ENTITIES.registerEntityType("troll_father", io.github.sirschrolli.kingdomsatwar.entity.miniboss.TrollFatherEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.4f, 2.9f).eyeHeight(2.45f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Asterion, der Minotaurus (3.1.1): schläft in der Arena in der Mitte des Labyrinths. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.MinotaurEntity>> MINOTAUR =
            ENTITIES.registerEntityType("minotaur", io.github.sirschrolli.kingdomsatwar.entity.miniboss.MinotaurEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.4f, 2.95f).eyeHeight(2.5f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Manuel der Dungeon Master (3.2.8): vor den Schlünden der Dungeons, auf der höchsten Stufe am Ende als Gegner. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterEntity>> DUNGEON_MASTER =
            ENTITIES.registerEntityType("dungeon_master", io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.8f, 2.25f).eyeHeight(1.95f).nameTagOffset(3.05f).fireImmune()
                            .clientTrackingRange(12).updateInterval(2));
    /** Manuels Zwanzigseiter (3.2.8): springt, zeigt seine Zahl und platzt. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.MasterDieEntity>> MASTER_DIE =
            ENTITIES.registerEntityType("master_die", io.github.sirschrolli.kingdomsatwar.entity.dungeon.MasterDieEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.6f, 0.6f).noLootTable().noSave().clientTrackingRange(10).updateInterval(1));
    /** Der Dungeonhändler (3.2.9): an seinem dunklen Stand am Dorfplatz, verkauft (sehr teuer) alles für die Dungeons. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.villager.DungeonTrader>> DUNGEON_TRADER =
            ENTITIES.registerEntityType("dungeon_trader", io.github.sirschrolli.kingdomsatwar.entity.villager.DungeonTrader::new,
                    MobCategory.MISC, builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10));
    // ---- die Gegner der Dungeons (3.2.11): je Dungeonart vier
    /** Grabwächter (Gruft): untoter Ritter mit Grabstein und Streitkolben. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.GraveWarden>> GRAVE_WARDEN =
            ENTITIES.registerEntityType("grave_warden", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.GraveWarden::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.9f, 2.3f).eyeHeight(2.0f).clientTrackingRange(10));
    /** Gruftkriecher (Gruft): Ghul auf allen vieren, klettert an Wänden, springt an. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.CryptCrawler>> CRYPT_CRAWLER =
            ENTITIES.registerEntityType("crypt_crawler", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.CryptCrawler::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.9f, 0.95f).eyeHeight(0.75f).clientTrackingRange(10));
    /** Knochenrufer (Gruft): Gerippe in Kutte, Knochensplitter, ruft Gebeine. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.BoneCaller>> BONE_CALLER =
            ENTITIES.registerEntityType("bone_caller", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.BoneCaller::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.7f, 2.2f).eyeHeight(1.95f).clientTrackingRange(10));
    /** Klagegeist (Gruft): schwebender, durchscheinender Geist; Klageschrei und Lebensentzug. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.WailingSpirit>> WAILING_SPIRIT =
            ENTITIES.registerEntityType("wailing_spirit", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.WailingSpirit::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.7f, 1.9f).eyeHeight(1.65f).clientTrackingRange(10));
    /** Schlackengolem (Schmiede): Koloss aus Schlacke mit Glutkern; Hammerfaust und Glutbrocken. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SlagGolem>> SLAG_GOLEM =
            ENTITIES.registerEntityType("slag_golem", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SlagGolem::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.3f, 2.2f).eyeHeight(1.9f).fireImmune().clientTrackingRange(10));
    /** Funkenkobold (Schmiede): kleiner, flinker Kobold, wirft Funken und springt zurück. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SparkImp>> SPARK_IMP =
            ENTITIES.registerEntityType("spark_imp", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SparkImp::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.3f).eyeHeight(1.0f).fireImmune().clientTrackingRange(10));
    /** Hammerknecht (Schmiede): gebeugter Schmiedeknecht mit Hammer; der Rüstungsbrecher beschädigt Rüstung. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.HammerThrall>> HAMMER_THRALL =
            ENTITIES.registerEntityType("hammer_thrall", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.HammerThrall::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.0f, 2.0f).eyeHeight(1.7f).fireImmune().clientTrackingRange(10));
    /** Rußschwinge (Schmiede): große Fledermaus aus den Schloten; Biss und Sturzflug. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SootWing>> SOOT_WING =
            ENTITIES.registerEntityType("soot_wing", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SootWing::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.9f, 0.8f).eyeHeight(0.5f).fireImmune().clientTrackingRange(10));
    /** Frostgeist (Eis): schwebender Geist aus Eis; Eissplitter und Frostatem. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.FrostSpirit>> FROST_SPIRIT =
            ENTITIES.registerEntityType("frost_spirit", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.FrostSpirit::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.8f, 1.9f).eyeHeight(1.6f).clientTrackingRange(10));
    /** Eisspinne (Eis): große Spinne, klettert, schießt ein Frostnetz. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.IceSpider>> ICE_SPIDER =
            ENTITIES.registerEntityType("ice_spider", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.IceSpider::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.7f, 1.1f).eyeHeight(0.75f).clientTrackingRange(10));
    /** Raureifwolf (Eis): Eiswolf im Rudel; Heulen und Ansprung. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.RimeWolf>> RIME_WOLF =
            ENTITIES.registerEntityType("rime_wolf", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.RimeWolf::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.8f, 1.1f).eyeHeight(0.9f).clientTrackingRange(10));
    /** Frostpanzer (Eis): Schildkröte mit Eisstacheln; Stachelhagel und Einigeln. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.FrostTortoise>> FROST_TORTOISE =
            ENTITIES.registerEntityType("frost_tortoise", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.FrostTortoise::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.5f, 1.4f).eyeHeight(0.9f).clientTrackingRange(10));
    /** Muschelkrieger (Versunken): Fischmensch mit Dreizack und Muschelschild. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.ShellWarrior>> SHELL_WARRIOR =
            ENTITIES.registerEntityType("shell_warrior", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.ShellWarrior::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.7f, 2.0f).eyeHeight(1.75f).clientTrackingRange(10));
    /** Tiefenaal (Versunken): langer Aal, schwimmt, Stromschlag. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.DeepEel>> DEEP_EEL =
            ENTITIES.registerEntityType("deep_eel", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.DeepEel::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.9f, 0.5f).eyeHeight(0.3f).clientTrackingRange(10));
    /** Korallengolem (Versunken): Riese aus Korallenstein; Korallenhagel und Flutwelle. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.CoralGolem>> CORAL_GOLEM =
            ENTITIES.registerEntityType("coral_golem", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.CoralGolem::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.3f, 2.1f).eyeHeight(1.6f).clientTrackingRange(10));
    /** Schlickkrake (Versunken): kleiner Krake; Tinte und Griff. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SiltKraken>> SILT_KRAKEN =
            ENTITIES.registerEntityType("silt_kraken", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SiltKraken::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.9f, 0.9f).eyeHeight(0.6f).clientTrackingRange(10));
    /** Skarabäus (Sandgrab, seit 3.3.3): Käfer aus Lapis und Gold, im Schwarm; Flugsprung und Schwarmruf. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.Scarab>> SCARAB =
            ENTITIES.registerEntityType("scarab", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.Scarab::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.8f, 0.55f).eyeHeight(0.35f).clientTrackingRange(10));
    /** Sandgeist (Sandgrab, seit 3.3.3): Gestalt in Binden über einem Sandwirbel; Sandstoß und Zerrinnen. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SandWraith>> SAND_WRAITH =
            ENTITIES.registerEntityType("sand_wraith", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SandWraith::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.8f, 2.0f).eyeHeight(1.75f).clientTrackingRange(10));
    /** Spinnling (Spinnennest, seit 3.3.4): junge Spinne im Schwarm, aus den Eiersäcken; Sprung, Brutruf, Giftbiss. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.Spiderling>> SPIDERLING =
            ENTITIES.registerEntityType("spiderling", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.Spiderling::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.6f, 0.35f).eyeHeight(0.25f).clientTrackingRange(10));
    /** Netzweberin (Spinnennest, seit 3.3.4): bleiche Spinne mit Seidenleib, hält Abstand; Netzball und Netzfalle. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.WebWeaver>> WEB_WEAVER =
            ENTITIES.registerEntityType("web_weaver", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.WebWeaver::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.3f, 0.85f).eyeHeight(0.6f).clientTrackingRange(10));
    /** Sporenbovist (Pilzhöhle, seit 3.3.5): ein watschelnder Bovist; Sporenwolke und Sporenstoß. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SporePuffer>> SPORE_PUFFER =
            ENTITIES.registerEntityType("spore_puffer", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SporePuffer::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.9f, 0.9f).eyeHeight(0.6f).clientTrackingRange(10));
    /** Schreitpilz (Pilzhöhle, seit 3.3.5): ein wandelnder Pilz mit breitem Hut; Hutschlag und Wurzelgriff. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.ShroomWalker>> SHROOM_WALKER =
            ENTITIES.registerEntityType("shroom_walker", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.ShroomWalker::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.9f, 2.2f).eyeHeight(1.6f).clientTrackingRange(10));
    /** Aufziehsoldat (Uhrwerk, seit 3.3.6): ein Zinnsoldat mit Schlüssel im Rücken; Federstoß und Wirbel – und manchmal läuft er ab. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.ClockworkSoldier>> CLOCKWORK_SOLDIER =
            ENTITIES.registerEntityType("clockwork_soldier", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.ClockworkSoldier::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.7f, 1.9f).eyeHeight(1.6f).clientTrackingRange(10));
    /** Zahnradroller (Uhrwerk, seit 3.3.6): eine Kugel aus Zahnrädern, die heranrollt; Anrollen und Funkenschlag. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.GearRoller>> GEAR_ROLLER =
            ENTITIES.registerEntityType("gear_roller", io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.GearRoller::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.9f, 0.9f).eyeHeight(0.5f).clientTrackingRange(10));
    /** Das Spiegelbild (3.2.2): die Gestalt des Spielers mit einem Gegenstand aus seinem Inventar, nur mit demselben zu treffen. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity>> MIRROR_IMAGE =
            ENTITIES.registerEntityType("mirror_image", io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.8f).eyeHeight(1.62f).fireImmune().clientTrackingRange(10));
    /** Piraten (3.1.3): die Mannschaften der Piratenschiffe und die Leute der Piratenbuchten. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateEntity>> PIRATE =
            ENTITIES.registerEntityType("pirate", io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateEntity::new, MobCategory.MONSTER,
                    builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.62f).ridingOffset(-0.7f).clientTrackingRange(8));
    /** Der Piratenkapitän (3.1.3): in der Kajüte seines Schiffs oder im Haus über der Bucht. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateCaptainEntity>> PIRATE_CAPTAIN =
            ENTITIES.registerEntityType("pirate_captain", io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateCaptainEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.62f).ridingOffset(-0.7f).clientTrackingRange(10));
    /** Ein Felsbrocken, den der Trollvater schleudert (oder der von der Decke fällt). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.TrollBoulderEntity>> TROLL_BOULDER =
            ENTITIES.registerEntityType("troll_boulder", io.github.sirschrolli.kingdomsatwar.entity.miniboss.TrollBoulderEntity::new,
                    MobCategory.MISC, builder -> builder.sized(0.9f, 0.9f).noLootTable().clientTrackingRange(10).updateInterval(1));

    // ---------------------------------------------------------------- Mini-Bosse der Dimensionen (2.0)
    /** Gorrak, der Kerkermeister: wacht in der Halle unter dem Glutkerker (Nether). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.GorrakEntity>> GORRAK =
            ENTITIES.registerEntityType("gorrak", io.github.sirschrolli.kingdomsatwar.entity.miniboss.GorrakEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.79f).fireImmune().notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Der Gartenhüter: schläft am Brunnen des Chorusgartens (End). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.ChorusWardenEntity>> CHORUS_WARDEN =
            ENTITIES.registerEntityType("chorus_warden", io.github.sirschrolli.kingdomsatwar.entity.miniboss.ChorusWardenEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.6f, 2.9f).eyeHeight(2.55f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Der Archivar: wacht unter der Kuppel der Schattenbibliothek (Schattenwelt). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.ShadowArchivistEntity>> SHADOW_ARCHIVIST =
            ENTITIES.registerEntityType("shadow_archivist", io.github.sirschrolli.kingdomsatwar.entity.miniboss.ShadowArchivistEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.6f, 2.15f).eyeHeight(1.9f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Der verzerrte Wärter: vor seinem Haus am Fuß des Leuchtfeuers (Leere). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.VoidKeeperEntity>> VOID_KEEPER =
            ENTITIES.registerEntityType("void_keeper", io.github.sirschrolli.kingdomsatwar.entity.miniboss.VoidKeeperEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.7f, 2.3f).eyeHeight(2.0f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Der Kettenfürst: auf seinem Thron oben im Bergfried der Kettenfeste (Abgrund). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.ChainLordEntity>> CHAIN_LORD =
            ENTITIES.registerEntityType("chain_lord", io.github.sirschrolli.kingdomsatwar.entity.miniboss.ChainLordEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.99f).eyeHeight(1.74f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Kapitän Schwarzflut: in seiner Kajüte im Heck der Galeone (Urmeer). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.GhostCaptainEntity>> GHOST_CAPTAIN =
            ENTITIES.registerEntityType("ghost_captain", io.github.sirschrolli.kingdomsatwar.entity.miniboss.GhostCaptainEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.74f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Die Dornenkönigin: auf ihrem Thron im Dornenschloss (Feenreich). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.ThornQueenEntity>> THORN_QUEEN =
            ENTITIES.registerEntityType("thorn_queen", io.github.sirschrolli.kingdomsatwar.entity.miniboss.ThornQueenEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.8f, 2.3f).eyeHeight(2.0f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Der Schakalwächter (3.3.3): Wächter im Sandgrab – Schakalkopf, Sichelschwert, Stab (im Spiel 1,3-mal so groß). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.JackalWardenEntity>> JACKAL_WARDEN =
            ENTITIES.registerEntityType("jackal_warden", io.github.sirschrolli.kingdomsatwar.entity.miniboss.JackalWardenEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.75f, 2.0f).eyeHeight(1.75f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Der Sandpharao (3.3.3): Endgegner des Sandgrabs – Mumie mit Totenmaske, Krummstab und Wedel (im Spiel 1,5-mal so groß). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.SandPharaohEntity>> SAND_PHARAOH =
            ENTITIES.registerEntityType("sand_pharaoh", io.github.sirschrolli.kingdomsatwar.entity.miniboss.SandPharaohEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.75f, 2.0f).eyeHeight(1.75f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Der Spinnenritter (3.3.4): Wächter im Spinnennest – Krieger auf dem Leib einer Spinne, Lanze und Schild (im Spiel 1,25-mal so groß). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.SpiderKnightEntity>> SPIDER_KNIGHT =
            ENTITIES.registerEntityType("spider_knight", io.github.sirschrolli.kingdomsatwar.entity.miniboss.SpiderKnightEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.3f, 1.9f).eyeHeight(1.65f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Die Spinnenkönigin (3.3.4): Endgegner des Spinnennests – riesige Spinne mit Dornenkrone (im Spiel 1,8-mal so groß). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.SpiderQueenEntity>> SPIDER_QUEEN =
            ENTITIES.registerEntityType("spider_queen", io.github.sirschrolli.kingdomsatwar.entity.miniboss.SpiderQueenEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.6f, 1.1f).eyeHeight(0.8f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Der Pilzkoloss (3.3.5): Wächter in der Pilzhöhle – ein Riese aus Pilzstiel und braunem Hut (im Spiel 1,5-mal so groß). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.FungalColossusEntity>> FUNGAL_COLOSSUS =
            ENTITIES.registerEntityType("fungal_colossus", io.github.sirschrolli.kingdomsatwar.entity.miniboss.FungalColossusEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.2f, 2.3f).eyeHeight(1.9f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Die Myzelmutter (3.3.5): Endgegnerin der Pilzhöhle – ein riesiges Geflecht mit leuchtenden Hüten (im Spiel 1,6-mal so groß). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.MyceliumMotherEntity>> MYCELIUM_MOTHER =
            ENTITIES.registerEntityType("mycelium_mother", io.github.sirschrolli.kingdomsatwar.entity.miniboss.MyceliumMotherEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.5f, 2.2f).eyeHeight(1.7f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Der Messingwächter (3.3.6): Wächter im Uhrwerk – ein Automat aus Messing mit einem Zifferblatt in der Brust (1,4-mal so groß). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.BrassSentinelEntity>> BRASS_SENTINEL =
            ENTITIES.registerEntityType("brass_sentinel", io.github.sirschrolli.kingdomsatwar.entity.miniboss.BrassSentinelEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(1.2f, 2.4f).eyeHeight(2.0f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));
    /** Der Uhrmacher (3.3.6): Endgegner des Uhrwerks – ein hagerer Meister mit vier Armen aus Messing (im Spiel 1,5-mal so groß). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.entity.miniboss.ClockmakerEntity>> CLOCKMAKER =
            ENTITIES.registerEntityType("clockmaker", io.github.sirschrolli.kingdomsatwar.entity.miniboss.ClockmakerEntity::new,
                    MobCategory.MONSTER, builder -> builder.sized(0.9f, 2.2f).eyeHeight(1.9f).notInPeaceful().clientTrackingRange(12)
                            .updateInterval(2));

    private ModEntities() {}

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(BROOD_MOTHER.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.BroodMotherEntity.createAttributes().build());
        event.put(CRYPT_KING.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.CryptKingEntity.createAttributes().build());
        event.put(RUNE_WARDEN.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.RuneWardenEntity.createAttributes().build());
        event.put(TROLL_FATHER.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.TrollFatherEntity.createAttributes().build());
        event.put(MINOTAUR.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.MinotaurEntity.createAttributes().build());
        event.put(DUNGEON_MASTER.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterEntity.createAttributes().build());
        event.put(DUNGEON_TRADER.get(), io.github.sirschrolli.kingdomsatwar.entity.villager.DungeonTrader.createAttributes().build());
        event.put(Inns.TRAVELER.get(), io.github.sirschrolli.kingdomsatwar.inn.TravelerEntity.createAttributes().build());
        event.put(WANDERER.get(), io.github.sirschrolli.kingdomsatwar.campfire.WandererEntity.createAttributes().build());
        event.put(Archaeology.ARCHAEOLOGIST.get(), io.github.sirschrolli.kingdomsatwar.entity.villager.Archaeologist.createAttributes().build());
        event.put(Ghosts.VILLAGE_GHOST.get(), io.github.sirschrolli.kingdomsatwar.entity.ghost.VillageGhost.createAttributes().build());
        event.put(GRAVE_WARDEN.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.GraveWarden.createAttributes().build());
        event.put(CRYPT_CRAWLER.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.CryptCrawler.createAttributes().build());
        event.put(BONE_CALLER.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.BoneCaller.createAttributes().build());
        event.put(WAILING_SPIRIT.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.WailingSpirit.createAttributes().build());
        event.put(SLAG_GOLEM.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SlagGolem.createAttributes().build());
        event.put(SPARK_IMP.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SparkImp.createAttributes().build());
        event.put(HAMMER_THRALL.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.HammerThrall.createAttributes().build());
        event.put(SOOT_WING.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SootWing.createAttributes().build());
        event.put(FROST_SPIRIT.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.FrostSpirit.createAttributes().build());
        event.put(ICE_SPIDER.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.IceSpider.createAttributes().build());
        event.put(RIME_WOLF.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.RimeWolf.createAttributes().build());
        event.put(FROST_TORTOISE.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.FrostTortoise.createAttributes().build());
        event.put(SHELL_WARRIOR.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.ShellWarrior.createAttributes().build());
        event.put(DEEP_EEL.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.DeepEel.createAttributes().build());
        event.put(CORAL_GOLEM.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.CoralGolem.createAttributes().build());
        event.put(SILT_KRAKEN.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SiltKraken.createAttributes().build());
        event.put(SCARAB.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.Scarab.createAttributes().build());
        event.put(SAND_WRAITH.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SandWraith.createAttributes().build());
        event.put(SPIDERLING.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.Spiderling.createAttributes().build());
        event.put(WEB_WEAVER.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.WebWeaver.createAttributes().build());
        event.put(SPORE_PUFFER.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SporePuffer.createAttributes().build());
        event.put(SHROOM_WALKER.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.ShroomWalker.createAttributes().build());
        event.put(CLOCKWORK_SOLDIER.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.ClockworkSoldier.createAttributes().build());
        event.put(GEAR_ROLLER.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.GearRoller.createAttributes().build());
        event.put(MIRROR_IMAGE.get(), io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity.createAttributes().build());
        event.put(PIRATE.get(), io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateEntity.createAttributes().build());
        event.put(PIRATE_CAPTAIN.get(), io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateCaptainEntity.createAttributes().build());
        event.put(GORRAK.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.GorrakEntity.createAttributes().build());
        event.put(CHORUS_WARDEN.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.ChorusWardenEntity.createAttributes().build());
        event.put(SHADOW_ARCHIVIST.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.ShadowArchivistEntity.createAttributes().build());
        event.put(VOID_KEEPER.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.VoidKeeperEntity.createAttributes().build());
        event.put(CHAIN_LORD.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.ChainLordEntity.createAttributes().build());
        event.put(GHOST_CAPTAIN.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.GhostCaptainEntity.createAttributes().build());
        event.put(THORN_QUEEN.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.ThornQueenEntity.createAttributes().build());
        event.put(JACKAL_WARDEN.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.JackalWardenEntity.createAttributes().build());
        event.put(SAND_PHARAOH.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.SandPharaohEntity.createAttributes().build());
        event.put(SPIDER_KNIGHT.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.SpiderKnightEntity.createAttributes().build());
        event.put(SPIDER_QUEEN.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.SpiderQueenEntity.createAttributes().build());
        event.put(FUNGAL_COLOSSUS.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.FungalColossusEntity.createAttributes().build());
        event.put(MYCELIUM_MOTHER.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.MyceliumMotherEntity.createAttributes().build());
        event.put(BRASS_SENTINEL.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.BrassSentinelEntity.createAttributes().build());
        event.put(CLOCKMAKER.get(), io.github.sirschrolli.kingdomsatwar.entity.miniboss.ClockmakerEntity.createAttributes().build());
        allDragons().forEach(type -> event.put(type.get(), DragonEntity.createAttributes().build()));
        SOLDIERS.values().forEach(type -> event.put(type.get(), SoldierEntity.createAttributes().build()));
        event.put(BANDIT.get(), BanditEntity.createAttributes().build());
        event.put(Bounty.BANDIT_CAPTAIN.get(), io.github.sirschrolli.kingdomsatwar.bounty.BanditCaptain.createAttributes().build());
        REALM_WARRIORS.values().forEach(type -> event.put(type.get(),
                io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity.createAttributes().build()));
        event.put(Envoys.REALM_ENVOY.get(), io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity.createAttributes().build());
        event.put(Envoys.MESSENGER.get(), io.github.sirschrolli.kingdomsatwar.war.feud.MessengerEntity.createAttributes()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE, 48.0).build());
        event.put(Envoys.STEWARD.get(), io.github.sirschrolli.kingdomsatwar.war.holding.StewardEntity.createAttributes().build());
        event.put(Envoys.INSURGENT.get(), io.github.sirschrolli.kingdomsatwar.war.holding.InsurgentEntity.createAttributes().build());
        event.put(Uprooted.DISPLACED.get(), io.github.sirschrolli.kingdomsatwar.war.ruin.DisplacedEntity.createAttributes().build());
        event.put(Courtiers.COURTIER.get(), io.github.sirschrolli.kingdomsatwar.court.CourtierEntity.createAttributes().build());
        event.put(Fairground.REVELLER.get(), io.github.sirschrolli.kingdomsatwar.court.CourtierEntity.createAttributes().build());
        event.put(Fairground.KEEPER.get(), io.github.sirschrolli.kingdomsatwar.court.CourtierEntity.createAttributes().build());
        event.put(Tourneys.TOURNEY_KNIGHT.get(), io.github.sirschrolli.kingdomsatwar.tourney.TourneyKnightEntity.createAttributes().build());
        event.put(CITIZEN.get(), io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity.createAttributes().build());
        event.put(VILLAGER.get(), io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity.createAttributes().build());
        event.put(BANDIT_ARCHER.get(), BanditEntity.createAttributes().build());
        event.put(CATTLE.get(), Cattle.createAttributes().build());
        event.put(FARM_PIG.get(), FarmPig.createAttributes().build());
        event.put(FARM_SHEEP.get(), FarmSheep.createAttributes().build());
        event.put(FARM_CHICKEN.get(), FarmChicken.createAttributes().build());
        event.put(FARM_HORSE.get(), FarmHorse.createAttributes().build());
        event.put(WARHORSE.get(), io.github.sirschrolli.kingdomsatwar.entity.soldier.Warhorse.createAttributes().build());
        event.put(FARM_DONKEY.get(), FarmDonkey.createAttributes().build());
        event.put(FARM_MULE.get(), FarmMule.createAttributes().build());
        event.put(FARM_GOAT.get(), FarmGoat.createAttributes().build());
        event.put(HARE.get(), Hare.createAttributes().build());
        // Eigene Monster (E4a): Werte wie bei Vanilla; die Zombies seit 2.0 mit doppeltem Leben und drei Vierteln des Tempos
        event.put(ZOMBIE.get(), ZombieMotor.attributes(net.minecraft.world.entity.monster.zombie.Zombie.createAttributes()).build());
        event.put(HUSK.get(), ZombieMotor.attributes(net.minecraft.world.entity.monster.zombie.Zombie.createAttributes()).build());
        event.put(DROWNED.get(), ZombieMotor.attributes(net.minecraft.world.entity.monster.zombie.Drowned.createAttributes()).build());
        event.put(ZOMBIE_VILLAGER.get(), ZombieMotor.attributes(net.minecraft.world.entity.monster.zombie.Zombie.createAttributes()).build());
        event.put(SKELETON.get(), net.minecraft.world.entity.monster.skeleton.AbstractSkeleton.createAttributes().build());
        event.put(STRAY.get(), net.minecraft.world.entity.monster.skeleton.AbstractSkeleton.createAttributes().build());
        event.put(BOGGED.get(), net.minecraft.world.entity.monster.skeleton.Bogged.createAttributes().build());
        event.put(PARCHED.get(), net.minecraft.world.entity.monster.skeleton.Parched.createAttributes().build());
        event.put(CREEPER.get(), io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper.attributes().build());
        event.put(SPIDER.get(), io.github.sirschrolli.kingdomsatwar.entity.creature.spider.CrawlingSpider.attributes(
                io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SpiderKind.WALD).build());
        event.put(CAVE_SPIDER.get(), io.github.sirschrolli.kingdomsatwar.entity.creature.spider.CrawlingSpider.attributes(
                io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SpiderKind.HOEHLE).build());
        event.put(SLIME.get(), net.minecraft.world.entity.monster.Monster.createMonsterAttributes().build());
        event.put(SULFUR_CUBE.get(), net.minecraft.world.entity.monster.cubemob.SulfurCube.createSulfurCubeAttributes().build());
        event.put(WITCH.get(), net.minecraft.world.entity.monster.Witch.createAttributes().build());
        event.put(PHANTOM.get(), net.minecraft.world.entity.monster.Monster.createMonsterAttributes().build());
        event.put(SILVERFISH.get(), net.minecraft.world.entity.monster.Silverfish.createAttributes().build());
        event.put(ZOMBIE_HORSE.get(), net.minecraft.world.entity.animal.equine.ZombieHorse.createAttributes().build());
        event.put(SKELETON_HORSE.get(), net.minecraft.world.entity.animal.equine.SkeletonHorse.createAttributes().build());
        event.put(CAMEL_HUSK.get(), net.minecraft.world.entity.animal.camel.Camel.createAttributes().build());
        event.put(PILLAGER.get(), net.minecraft.world.entity.monster.illager.Pillager.createAttributes().build());
        event.put(VINDICATOR.get(), net.minecraft.world.entity.monster.illager.Vindicator.createAttributes().build());
        event.put(EVOKER.get(), net.minecraft.world.entity.monster.illager.Evoker.createAttributes().build());
        event.put(ILLUSIONER.get(), net.minecraft.world.entity.monster.illager.Illusioner.createAttributes().build());
        event.put(VEX.get(), net.minecraft.world.entity.monster.Vex.createAttributes().build());
        event.put(RAVAGER.get(), net.minecraft.world.entity.monster.Ravager.createAttributes().build());
        event.put(GUARDIAN.get(), net.minecraft.world.entity.monster.Guardian.createAttributes().build());
        event.put(ELDER_GUARDIAN.get(), net.minecraft.world.entity.monster.ElderGuardian.createAttributes().build());
        event.put(BREEZE.get(), net.minecraft.world.entity.monster.breeze.Breeze.createAttributes().build());
        event.put(CREAKING.get(), net.minecraft.world.entity.monster.creaking.Creaking.createAttributes().build());
        event.put(WARDEN.get(), net.minecraft.world.entity.monster.warden.Warden.createAttributes().build());
        event.put(COD.get(), net.minecraft.world.entity.animal.fish.AbstractFish.createAttributes().build());
        event.put(SALMON.get(), net.minecraft.world.entity.animal.fish.AbstractFish.createAttributes().build());
        event.put(PUFFERFISH.get(), net.minecraft.world.entity.animal.fish.AbstractFish.createAttributes().build());
        event.put(TROPICAL_FISH.get(), net.minecraft.world.entity.animal.fish.AbstractFish.createAttributes().build());
        event.put(SQUID.get(), net.minecraft.world.entity.animal.squid.Squid.createAttributes().build());
        event.put(GLOW_SQUID.get(), net.minecraft.world.entity.animal.squid.Squid.createAttributes().build());
        event.put(DOLPHIN.get(), net.minecraft.world.entity.animal.dolphin.Dolphin.createAttributes().build());
        event.put(TURTLE.get(), net.minecraft.world.entity.animal.turtle.Turtle.createAttributes().build());
        event.put(AXOLOTL.get(), net.minecraft.world.entity.animal.axolotl.Axolotl.createAttributes().build());
        event.put(FROG.get(), net.minecraft.world.entity.animal.frog.Frog.createAttributes().build());
        event.put(TADPOLE.get(), net.minecraft.world.entity.animal.frog.Tadpole.createAttributes().build());
        event.put(NAUTILUS.get(), net.minecraft.world.entity.animal.nautilus.AbstractNautilus.createAttributes().build());
        event.put(ZOMBIE_NAUTILUS.get(), net.minecraft.world.entity.animal.nautilus.ZombieNautilus.createAttributes().build());
        event.put(IRON_GOLEM.get(), net.minecraft.world.entity.animal.golem.IronGolem.createAttributes().build());
        event.put(SNOW_GOLEM.get(), net.minecraft.world.entity.animal.golem.SnowGolem.createAttributes().build());
        event.put(COPPER_GOLEM.get(), net.minecraft.world.entity.animal.golem.CopperGolem.createAttributes().build());
        event.put(ALLAY.get(), net.minecraft.world.entity.animal.allay.Allay.createAttributes().build());
        event.put(SNIFFER.get(), net.minecraft.world.entity.animal.sniffer.Sniffer.createAttributes().build());
        event.put(HAPPY_GHAST.get(), net.minecraft.world.entity.animal.happyghast.HappyGhast.createAttributes().build());
        event.put(WANDERING_TRADER.get(), net.minecraft.world.entity.Mob.createMobAttributes().build());
        event.put(GUILD_HERALD.get(), io.github.sirschrolli.kingdomsatwar.entity.villager.GuildHerald.createAttributes().build());
        event.put(Trade.CARAVAN_LEADER.get(), io.github.sirschrolli.kingdomsatwar.trade.CaravanLeader.createAttributes().build());
        event.put(PIGLIN.get(), net.minecraft.world.entity.monster.piglin.Piglin.createAttributes().build());
        event.put(PIGLIN_BRUTE.get(), net.minecraft.world.entity.monster.piglin.PiglinBrute.createAttributes().build());
        event.put(ZOMBIFIED_PIGLIN.get(), ZombieMotor.attributes(net.minecraft.world.entity.monster.zombie.ZombifiedPiglin.createAttributes()).build());
        event.put(HOGLIN.get(), net.minecraft.world.entity.monster.hoglin.Hoglin.createAttributes().build());
        event.put(ZOGLIN.get(), net.minecraft.world.entity.monster.Zoglin.createAttributes().build());
        event.put(STRIDER.get(), net.minecraft.world.entity.monster.Strider.createAttributes().build());
        event.put(GHAST.get(), net.minecraft.world.entity.monster.Ghast.createAttributes().build());
        event.put(BLAZE.get(), net.minecraft.world.entity.monster.Blaze.createAttributes().build());
        event.put(MAGMA_CUBE.get(), net.minecraft.world.entity.monster.cubemob.MagmaCube.createAttributes().build());
        event.put(WITHER_SKELETON.get(), net.minecraft.world.entity.monster.skeleton.AbstractSkeleton.createAttributes().build());
        event.put(WITHER.get(), net.minecraft.world.entity.boss.wither.WitherBoss.createAttributes().build());
        event.put(ENDERMAN.get(), net.minecraft.world.entity.monster.Enderman.createAttributes().build());
        event.put(ENDERMITE.get(), net.minecraft.world.entity.monster.Endermite.createAttributes().build());
        event.put(SHULKER.get(), net.minecraft.world.entity.monster.Shulker.createAttributes().build());
        event.put(WOLF.get(), WildWolf.createAttributes().build());
        event.put(FOX.get(), WildFox.createAttributes().build());
        event.put(BEAR.get(), Bear.createAttributes().build());
        event.put(PANDA.get(), WildPanda.createAttributes().build());
        event.put(CAT.get(), HouseCat.createAttributes().build());
        event.put(WILDCAT.get(), Wildcat.createAttributes().build());
        event.put(PARROT.get(), WildParrot.createAttributes().build());
        event.put(BEE.get(), WildBee.createAttributes().build());
        event.put(BAT.get(), WildBat.createAttributes().build());
        event.put(ARMADILLO.get(), WildArmadillo.createAttributes().build());
        event.put(CAMEL.get(), WildCamel.createAttributes().build());
        event.put(LLAMA.get(), WildLlama.createAttributes().build());
        event.put(TRADER_LLAMA.get(), WildLlama.createAttributes().build());
        event.put(WILD_BOAR.get(), WildBoarEntity.createAttributes().build());
        event.put(DEER.get(), DeerEntity.createAttributes().build());
        event.put(GOOSE.get(), GooseEntity.createAttributes().build());
        event.put(WILL_O_WISP.get(), WillOWispEntity.createAttributes().build());
        event.put(FAE_WISP.get(), WillOWispEntity.createAttributes().build());
        event.put(FAIRY.get(), io.github.sirschrolli.kingdomsatwar.entity.fae.FairyEntity.createAttributes().build());
        event.put(MUSHROOMLING.get(), io.github.sirschrolli.kingdomsatwar.entity.fae.MushroomlingEntity.createAttributes().build());
        event.put(THORN_WIGHT.get(), io.github.sirschrolli.kingdomsatwar.entity.fae.ThornWightEntity.createAttributes().build());
        event.put(MOTH_QUEEN.get(), io.github.sirschrolli.kingdomsatwar.entity.fae.MothQueenEntity.createAttributes().build());
        event.put(STONE_KEEPER.get(), io.github.sirschrolli.kingdomsatwar.entity.fae.StoneKeeperEntity.createAttributes().build());
        event.put(SEA_WITCH.get(), io.github.sirschrolli.kingdomsatwar.entity.sea.SeaWitchEntity.createAttributes().build());
        event.put(SOUL_SHEPHERD.get(), io.github.sirschrolli.kingdomsatwar.entity.shadow.SoulShepherdEntity.createAttributes().build());
        event.put(STAR_WEAVER.get(), io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarWeaverEntity.createAttributes().build());
        event.put(HOUR_WARDEN.get(), io.github.sirschrolli.kingdomsatwar.entity.abyss.HourWardenEntity.createAttributes().build());
        event.put(STAR_SPIDERLING.get(), io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarSpiderlingEntity.createAttributes().build());
        event.put(MOON_MOTH.get(), io.github.sirschrolli.kingdomsatwar.entity.fae.MoonMothEntity.createAttributes().build());
        event.put(GLUTSCHMIED.get(), io.github.sirschrolli.kingdomsatwar.entity.nether.GlutschmiedEntity.createAttributes().build());
        event.put(IGNARA.get(), io.github.sirschrolli.kingdomsatwar.entity.nether.IgnaraEntity.createAttributes().build());
        event.put(ASTERIA.get(), io.github.sirschrolli.kingdomsatwar.entity.end.AsteriaEntity.createAttributes().build());
        event.put(PHASMOR.get(), io.github.sirschrolli.kingdomsatwar.entity.end.PhasmorEntity.createAttributes().build());
        event.put(SORDIN.get(), io.github.sirschrolli.kingdomsatwar.entity.deep.SordinEntity.createAttributes().build());
        event.put(ROBBER_KNIGHT.get(), io.github.sirschrolli.kingdomsatwar.entity.castle.RobberKnightEntity.createAttributes().build());
        event.put(VENTOR.get(), io.github.sirschrolli.kingdomsatwar.entity.arena.VentorEntity.createAttributes().build());
        event.put(QUETZARA.get(), io.github.sirschrolli.kingdomsatwar.entity.serpent.QuetzaraEntity.createAttributes().build());
        event.put(PHASMOR_ILLUSION.get(), io.github.sirschrolli.kingdomsatwar.entity.end.PhasmorIllusion.createAttributes().build());
        event.put(MISS_MYSTIK.get(), io.github.sirschrolli.kingdomsatwar.entity.fae.MissMystikEntity.createAttributes().build());
        event.put(MYSTIK_IMAGE.get(), io.github.sirschrolli.kingdomsatwar.entity.fae.MystikImageEntity.createAttributes().build());
        event.put(ANNI_TROLL.get(), io.github.sirschrolli.kingdomsatwar.entity.glitch.AnniTrollEntity.createAttributes().build());
        event.put(GLITCH_CLONE.get(), io.github.sirschrolli.kingdomsatwar.entity.glitch.GlitchCloneEntity.createAttributes().build());
        event.put(CAVE_TROLL.get(), CaveTrollEntity.createAttributes().build());
        event.put(LINDWORM.get(), LindwormEntity.createAttributes().build());
        event.put(WEREWOLF.get(), io.github.sirschrolli.kingdomsatwar.entity.monster.WerewolfEntity.createAttributes().build());
        event.put(VAMPIRE.get(), io.github.sirschrolli.kingdomsatwar.entity.monster.VampireEntity.createAttributes().build());
        event.put(MIRE_SHAMBLER.get(), io.github.sirschrolli.kingdomsatwar.entity.monster.MireShamblerEntity.createAttributes().build());
        event.put(EMBER_WYRM.get(), io.github.sirschrolli.kingdomsatwar.entity.monster.EmberWyrmEntity.createAttributes().build());
        event.put(ASH_WRAITH.get(), io.github.sirschrolli.kingdomsatwar.entity.monster.AshWraithEntity.createAttributes().build());
        event.put(SOUL_HERON.get(), io.github.sirschrolli.kingdomsatwar.entity.monster.SoulHeronEntity.createAttributes().build());
        event.put(NIGHT_RAM.get(), io.github.sirschrolli.kingdomsatwar.entity.monster.NightRamEntity.createAttributes().build());
        event.put(RIFT_HOUND.get(), io.github.sirschrolli.kingdomsatwar.entity.monster.RiftHoundEntity.createAttributes().build());
        event.put(CHORUS_MAW.get(), io.github.sirschrolli.kingdomsatwar.entity.monster.ChorusMawEntity.createAttributes().build());
        event.put(PYRRHON.get(), PyrrhonEntity.createAttributes().build());
        event.put(GLACIARA.get(), io.github.sirschrolli.kingdomsatwar.entity.boss.ice.GlaciaraEntity.createAttributes().build());
        event.put(VERDANTIS.get(), io.github.sirschrolli.kingdomsatwar.entity.boss.nature.VerdantisEntity.createAttributes().build());
        event.put(TERRAGON.get(), io.github.sirschrolli.kingdomsatwar.entity.boss.earth.TerragonEntity.createAttributes().build());
        event.put(VOLTARION.get(), io.github.sirschrolli.kingdomsatwar.entity.boss.lightning.VoltarionEntity.createAttributes().build());
        event.put(THALASSA.get(), io.github.sirschrolli.kingdomsatwar.entity.boss.water.ThalassaEntity.createAttributes().build());
        event.put(NYXAR.get(), io.github.sirschrolli.kingdomsatwar.entity.boss.shadow.NyxarEntity.createAttributes().build());
        event.put(VINELING.get(), io.github.sirschrolli.kingdomsatwar.entity.boss.nature.VinelingEntity.createAttributes().build());
        MAGES.values().forEach(type -> event.put(type.get(), io.github.sirschrolli.kingdomsatwar.entity.boss.mage.MageBossEntity.createAttributes().build()));
        event.put(MAGE_IMAGE.get(), io.github.sirschrolli.kingdomsatwar.entity.boss.mage.MageImageEntity.createAttributes().build());
        event.put(SHADE_STALKER.get(), ShadeStalkerEntity.createAttributes().build());
        event.put(CRYSTAL_CRAWLER.get(), CrystalCrawlerEntity.createAttributes().build());
        event.put(NIGHT_WING.get(), NightWingEntity.createAttributes().build());
        event.put(MOON_STAG.get(), DeerEntity.createAttributes().build());
        event.put(GLIMMER_MOTH.get(), GlimmerMothEntity.createAttributes().build());
        event.put(VOID_MAW.get(), VoidMawEntity.createAttributes().build());
        event.put(SHARD_WARDEN.get(), ShardWardenEntity.createAttributes().build());
        event.put(DISTORTLING.get(), DistortlingEntity.createAttributes().build());
        event.put(STAR_RAY.get(), StarRayEntity.createAttributes().build());
        event.put(SHATTERED_KING.get(), ShatteredKingEntity.createAttributes().build());
        event.put(WORLD_EATER.get(), io.github.sirschrolli.kingdomsatwar.entity.abyss.WorldEaterEntity.createAttributes().build());
        event.put(SCHROLLI.get(), io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity.createAttributes().build());
        event.put(SCHROLLI_MIRAGE.get(), io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity.createAttributes().build());
        event.put(SERAPHLING.get(), io.github.sirschrolli.kingdomsatwar.entity.creator.SeraphlingEntity.createAttributes().build());
        event.put(REEF_COLOSSUS.get(), io.github.sirschrolli.kingdomsatwar.entity.sea.ReefColossusEntity.createAttributes().build());
        event.put(KRAKEN.get(), io.github.sirschrolli.kingdomsatwar.entity.sea.KrakenEntity.createAttributes().build());
        event.put(MANTA_RAY.get(), io.github.sirschrolli.kingdomsatwar.entity.sea.MantaRayEntity.createAttributes().build());
        event.put(GLOW_JELLYFISH.get(), io.github.sirschrolli.kingdomsatwar.entity.sea.GlowJellyfishEntity.createAttributes().build());
        event.put(SHARK.get(), io.github.sirschrolli.kingdomsatwar.entity.sea.SharkEntity.createAttributes().build());
        event.put(ANGLERFISH.get(), io.github.sirschrolli.kingdomsatwar.entity.sea.AnglerfishEntity.createAttributes().build());
        event.put(GIANT_CRAB.get(), io.github.sirschrolli.kingdomsatwar.entity.sea.GiantCrabEntity.createAttributes().build());
        event.put(UMBRER.get(), io.github.sirschrolli.kingdomsatwar.entity.umbrer.UmbrerEntity.createAttributes().build());
        event.put(MERMAID.get(), io.github.sirschrolli.kingdomsatwar.entity.merfolk.MermaidEntity.createAttributes().build());
        event.put(GOBLIN_TRADER.get(), io.github.sirschrolli.kingdomsatwar.entity.dungeon.GoblinTrader.createAttributes().build());
        event.put(TRITON.get(), io.github.sirschrolli.kingdomsatwar.entity.merfolk.TritonEntity.createAttributes().build());
        event.put(UMBRER_GUARD.get(), io.github.sirschrolli.kingdomsatwar.entity.umbrer.UmbrerGuardEntity.createAttributes().build());
    }

    /**
     * Wo Lebewesen von selbst erscheinen dürfen: Banditen nachts unter freiem Himmel, Tiere auf Gras,
     * Irrlichter nachts im Dunkeln, Trolle tief unter der Erde, Lindwürmer unter freiem Himmel.
     */
    public static void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        var replace = RegisterSpawnPlacementsEvent.Operation.REPLACE;
        var ground = SpawnPlacementTypes.ON_GROUND;
        var surface = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        for (var bandit : java.util.List.of(BANDIT, BANDIT_ARCHER)) {
            event.register(bandit.get(), ground, surface, BanditEntity::checkBanditSpawnRules, replace);
        }
        // Piraten (3.1.3): nur an ihren Schiffen und Buchten (Bauwerk-Spawns), dort im Dunkeln wie andere Monster
        event.register(PIRATE.get(), ground, surface, io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateEntity::checkPirateSpawnRules,
                replace);
        // eigene Hof- und Weidetiere: wie die Vanilla-Tiere, die sie ersetzen
        event.register(CATTLE.get(), ground, surface, Cattle::checkCattleSpawnRules, replace);
        for (var animal : java.util.List.<java.util.function.Supplier<? extends EntityType<? extends Animal>>>of(FARM_PIG, FARM_SHEEP,
                FARM_CHICKEN, FARM_HORSE, FARM_DONKEY, FARM_MULE)) {
            registerAnimal(event, animal.get());
        }
        event.register(FARM_GOAT.get(), ground, surface, Goat::checkGoatSpawnRules, replace);
        event.register(HARE.get(), ground, surface, Rabbit::checkRabbitSpawnRules, replace);
        // eigene Wildtiere: wie die Vanilla-Tiere, die sie ersetzen (Fennek und Trampeltier auch auf Sand bzw. Gras)
        var noLeaves = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        var free = SpawnPlacementTypes.NO_RESTRICTIONS;
        // Eigene Monster (E4a): Regeln wie bei Vanilla
        event.register(ZOMBIE.get(), ground, surface, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(HUSK.get(), ground, surface, net.minecraft.world.entity.monster.Monster::checkSurfaceMonstersSpawnRules, replace);
        event.register(DROWNED.get(), SpawnPlacementTypes.IN_WATER, surface, net.minecraft.world.entity.monster.zombie.Drowned::checkDrownedSpawnRules, replace);
        event.register(ZOMBIE_VILLAGER.get(), ground, surface, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(SKELETON.get(), ground, surface, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(STRAY.get(), ground, surface, net.minecraft.world.entity.monster.skeleton.Stray::checkStraySpawnRules, replace);
        event.register(BOGGED.get(), ground, surface, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(PARCHED.get(), ground, surface, net.minecraft.world.entity.monster.Monster::checkSurfaceMonstersSpawnRules, replace);
        event.register(CREEPER.get(), ground, surface, io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper::mayAppear, replace);
        event.register(SPIDER.get(), ground, surface, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(CAVE_SPIDER.get(), ground, surface, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(SLIME.get(), ground, surface, net.minecraft.world.entity.monster.cubemob.Slime::checkSlimeSpawnRules, replace);
        event.register(SULFUR_CUBE.get(), ground, surface, net.minecraft.world.entity.monster.cubemob.SulfurCube::checkSulfurCubeSpawnRules, replace);
        event.register(WITCH.get(), ground, surface, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(PHANTOM.get(), SpawnPlacementTypes.NO_RESTRICTIONS, surface, net.minecraft.world.entity.Mob::checkMobSpawnRules, replace);
        event.register(SILVERFISH.get(), ground, surface, net.minecraft.world.entity.monster.Silverfish::checkSilverfishSpawnRules, replace);
        event.register(ZOMBIE_HORSE.get(), ground, surface, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(SKELETON_HORSE.get(), ground, surface, net.minecraft.world.entity.animal.equine.SkeletonHorse::checkSkeletonHorseSpawnRules, replace);
        event.register(CAMEL_HUSK.get(), ground, surface, net.minecraft.world.entity.monster.Monster::checkSurfaceMonstersSpawnRules, replace);
        // übrige Monster (E4b): Regeln wie bei Vanilla
        event.register(PILLAGER.get(), ground, noLeaves, net.minecraft.world.entity.monster.PatrollingMonster::checkPatrollingMonsterSpawnRules, replace);
        event.register(VINDICATOR.get(), free, noLeaves, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(EVOKER.get(), free, noLeaves, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(ILLUSIONER.get(), free, noLeaves, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(VEX.get(), free, noLeaves, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(RAVAGER.get(), ground, noLeaves, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(GUARDIAN.get(), SpawnPlacementTypes.IN_WATER, noLeaves, net.minecraft.world.entity.monster.Guardian::checkGuardianSpawnRules, replace);
        event.register(ELDER_GUARDIAN.get(), SpawnPlacementTypes.IN_WATER, noLeaves, net.minecraft.world.entity.monster.Guardian::checkGuardianSpawnRules,
                replace);
        event.register(BREEZE.get(), ground, noLeaves, net.minecraft.world.entity.monster.Monster::checkAnyLightMonsterSpawnRules, replace);
        event.register(CREAKING.get(), ground, noLeaves, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(WARDEN.get(), free, noLeaves, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        // Wassertiere (E4c): Regeln wie bei Vanilla
        var water = SpawnPlacementTypes.IN_WATER;
        event.register(COD.get(), water, noLeaves, net.minecraft.world.entity.animal.fish.WaterAnimal::checkSurfaceWaterAnimalSpawnRules, replace);
        event.register(SALMON.get(), water, noLeaves, net.minecraft.world.entity.animal.fish.WaterAnimal::checkSurfaceWaterAnimalSpawnRules, replace);
        event.register(PUFFERFISH.get(), water, noLeaves, net.minecraft.world.entity.animal.fish.WaterAnimal::checkSurfaceWaterAnimalSpawnRules,
                replace);
        event.register(TROPICAL_FISH.get(), water, noLeaves, net.minecraft.world.entity.animal.fish.TropicalFish::checkTropicalFishSpawnRules,
                replace);
        event.register(SQUID.get(), water, noLeaves, net.minecraft.world.entity.animal.AgeableWaterCreature::checkSurfaceAgeableWaterCreatureSpawnRules,
                replace);
        event.register(GLOW_SQUID.get(), water, noLeaves, net.minecraft.world.entity.animal.squid.GlowSquid::checkGlowSquidSpawnRules, replace);
        event.register(DOLPHIN.get(), water, noLeaves,
                net.minecraft.world.entity.animal.AgeableWaterCreature::checkSurfaceAgeableWaterCreatureSpawnRules, replace);
        event.register(TURTLE.get(), ground, noLeaves, net.minecraft.world.entity.animal.turtle.Turtle::checkTurtleSpawnRules, replace);
        event.register(AXOLOTL.get(), water, noLeaves, net.minecraft.world.entity.animal.axolotl.Axolotl::checkAxolotlSpawnRules, replace);
        event.register(FROG.get(), ground, noLeaves, net.minecraft.world.entity.animal.frog.Frog::checkFrogSpawnRules, replace);
        event.register(NAUTILUS.get(), water, noLeaves, net.minecraft.world.entity.animal.nautilus.AbstractNautilus::checkNautilusSpawnRules,
                replace);
        // Nether-Volk (E5a): Regeln wie bei Vanilla
        event.register(PIGLIN.get(), ground, noLeaves, net.minecraft.world.entity.monster.piglin.Piglin::checkPiglinSpawnRules, replace);
        event.register(ZOMBIFIED_PIGLIN.get(), ground, noLeaves,
                net.minecraft.world.entity.monster.zombie.ZombifiedPiglin::checkZombifiedPiglinSpawnRules, replace);
        event.register(HOGLIN.get(), ground, noLeaves, net.minecraft.world.entity.monster.hoglin.Hoglin::checkHoglinSpawnRules, replace);
        event.register(ZOGLIN.get(), ground, noLeaves, net.minecraft.world.entity.monster.Monster::checkAnyLightMonsterSpawnRules, replace);
        event.register(STRIDER.get(), SpawnPlacementTypes.IN_LAVA, noLeaves, net.minecraft.world.entity.monster.Strider::checkStriderSpawnRules,
                replace);
        event.register(GHAST.get(), ground, noLeaves, net.minecraft.world.entity.monster.Ghast::checkGhastSpawnRules, replace);
        event.register(BLAZE.get(), ground, noLeaves, net.minecraft.world.entity.monster.Monster::checkAnyLightMonsterSpawnRules, replace);
        event.register(MAGMA_CUBE.get(), ground, noLeaves, net.minecraft.world.entity.monster.cubemob.MagmaCube::checkMagmaCubeSpawnRules,
                replace);
        event.register(WITHER_SKELETON.get(), ground, noLeaves, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(WITHER.get(), ground, noLeaves, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(ENDERMAN.get(), ground, noLeaves, net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, replace);
        event.register(ENDERMITE.get(), ground, noLeaves, net.minecraft.world.entity.monster.Endermite::checkEndermiteSpawnRules, replace);
        event.register(SHULKER.get(), SpawnPlacementTypes.NO_RESTRICTIONS, noLeaves, net.minecraft.world.entity.Mob::checkMobSpawnRules, replace);
        event.register(WOLF.get(), ground, noLeaves, Wolf::checkWolfSpawnRules, replace);
        event.register(FOX.get(), free, noLeaves, WildAnimals::checkGrassOrSandSpawnRules, replace);
        event.register(BEAR.get(), ground, noLeaves, PolarBear::checkPolarBearSpawnRules, replace);
        event.register(PANDA.get(), free, noLeaves, Animal::checkAnimalSpawnRules, replace);
        event.register(CAT.get(), ground, noLeaves, Animal::checkAnimalSpawnRules, replace);
        event.register(WILDCAT.get(), ground, Heightmap.Types.MOTION_BLOCKING, Ocelot::checkOcelotSpawnRules, replace);
        event.register(PARROT.get(), ground, Heightmap.Types.MOTION_BLOCKING, Parrot::checkParrotSpawnRules, replace);
        event.register(BEE.get(), ground, noLeaves, Animal::checkAnimalSpawnRules, replace);
        event.register(BAT.get(), ground, noLeaves, Bat::checkBatSpawnRules, replace);
        event.register(ARMADILLO.get(), ground, noLeaves, Armadillo::checkArmadilloSpawnRules, replace);
        event.register(CAMEL.get(), ground, noLeaves, WildCamel::checkWildCamelSpawnRules, replace);
        event.register(LLAMA.get(), ground, noLeaves, Animal::checkAnimalSpawnRules, replace);
        event.register(TRADER_LLAMA.get(), free, noLeaves, Animal::checkAnimalSpawnRules, replace);
        event.register(WILD_BOAR.get(), ground, surface, Animal::checkAnimalSpawnRules, replace);
        event.register(DEER.get(), ground, surface, Animal::checkAnimalSpawnRules, replace);
        event.register(GOOSE.get(), ground, surface, Animal::checkAnimalSpawnRules, replace);
        event.register(WILL_O_WISP.get(), ground, surface, WillOWispEntity::checkWispSpawnRules, replace);
        // Feenreich: Feen und Irrlichter schweben über Gras und Moos, Pilzlinge tapsen am Boden, Dornwichte nur in der Wildnis
        event.register(FAIRY.get(), ground, surface, io.github.sirschrolli.kingdomsatwar.entity.fae.FairyEntity::checkFairySpawnRules, replace);
        event.register(FAE_WISP.get(), ground, surface, io.github.sirschrolli.kingdomsatwar.entity.fae.FaeWispEntity::checkFaeWispSpawnRules,
                replace);
        event.register(MUSHROOMLING.get(), ground, surface,
                io.github.sirschrolli.kingdomsatwar.entity.fae.MushroomlingEntity::checkMushroomlingSpawnRules, replace);
        event.register(THORN_WIGHT.get(), ground, surface, io.github.sirschrolli.kingdomsatwar.entity.fae.ThornWightEntity::checkWightSpawnRules,
                replace);
        event.register(CAVE_TROLL.get(), ground, surface, CaveTrollEntity::checkTrollSpawnRules, replace);
        event.register(LINDWORM.get(), ground, surface, LindwormEntity::checkLindwormSpawnRules, replace);
        // Neue Monster: Werwölfe in den Wäldern, Moorschlurfer in den Sümpfen, Glutwürmer in der Lava, Aschengeister im Nether
        event.register(WEREWOLF.get(), ground, surface, io.github.sirschrolli.kingdomsatwar.entity.monster.WerewolfEntity::checkWerewolfSpawnRules, replace);
        // Vampire (2.0): nur im Vampir-Modus, nachts
        event.register(VAMPIRE.get(), ground, surface, io.github.sirschrolli.kingdomsatwar.entity.monster.VampireEntity::checkVampireSpawnRules, replace);
        event.register(MIRE_SHAMBLER.get(), ground, surface, io.github.sirschrolli.kingdomsatwar.entity.monster.MireShamblerEntity::checkShamblerSpawnRules, replace);
        event.register(EMBER_WYRM.get(), SpawnPlacementTypes.IN_LAVA, surface, io.github.sirschrolli.kingdomsatwar.entity.monster.EmberWyrmEntity::checkWyrmSpawnRules, replace);
        event.register(ASH_WRAITH.get(), ground, surface, io.github.sirschrolli.kingdomsatwar.entity.monster.AshWraithEntity::checkWraithSpawnRules, replace);
        // Monster der Schattenwelt und des Ends (0.71)
        event.register(SOUL_HERON.get(), ground, surface, io.github.sirschrolli.kingdomsatwar.entity.monster.SoulHeronEntity::checkHeronSpawnRules, replace);
        event.register(NIGHT_RAM.get(), ground, surface, io.github.sirschrolli.kingdomsatwar.entity.monster.NightRamEntity::checkRamSpawnRules, replace);
        event.register(RIFT_HOUND.get(), ground, surface, io.github.sirschrolli.kingdomsatwar.entity.monster.RiftHoundEntity::checkHoundSpawnRules, replace);
        event.register(CHORUS_MAW.get(), ground, surface, io.github.sirschrolli.kingdomsatwar.entity.monster.ChorusMawEntity::checkMawSpawnRules, replace);
        // Schattenwelt: Pirscher überall im Dunkeln, Kriecher in Höhlen und Schluchten, Schwingen und Falter in der Luft
        event.register(SHADE_STALKER.get(), ground, surface, ShadeStalkerEntity::checkStalkerSpawnRules, replace);
        event.register(CRYSTAL_CRAWLER.get(), ground, surface, CrystalCrawlerEntity::checkCrawlerSpawnRules, replace);
        event.register(NIGHT_WING.get(), SpawnPlacementTypes.NO_RESTRICTIONS, surface, NightWingEntity::checkNightWingSpawnRules, replace);
        event.register(MOON_STAG.get(), ground, surface, Animal::checkAnimalSpawnRules, replace);
        event.register(GLIMMER_MOTH.get(), SpawnPlacementTypes.NO_RESTRICTIONS, surface, GlimmerMothEntity::checkMothSpawnRules, replace);
        // Leere: Schlund und Rochen frei in der Luft (unter und neben den Bruchstücken), Wächter und Zerrlinge auf festem Boden
        var anyHeight = Heightmap.Types.WORLD_SURFACE;
        event.register(VOID_MAW.get(), SpawnPlacementTypes.NO_RESTRICTIONS, anyHeight, VoidMawEntity::checkMawSpawnRules, replace);
        event.register(STAR_RAY.get(), SpawnPlacementTypes.NO_RESTRICTIONS, anyHeight, StarRayEntity::checkRaySpawnRules, replace);
        event.register(SHARD_WARDEN.get(), ground, surface, ShardWardenEntity::checkWardenSpawnRules, replace);
        event.register(DISTORTLING.get(), ground, surface, DistortlingEntity::checkDistortlingSpawnRules, replace);
        // Meer: Rochen, Haie und Quallen im offenen Wasser, Anglerfische in der dunklen Tiefe, Krabben am Ufer und auf flachem Grund
        event.register(MANTA_RAY.get(), water, noLeaves, io.github.sirschrolli.kingdomsatwar.entity.sea.MantaRayEntity::checkMantaSpawnRules, replace);
        event.register(GLOW_JELLYFISH.get(), water, noLeaves,
                io.github.sirschrolli.kingdomsatwar.entity.sea.GlowJellyfishEntity::checkJellyfishSpawnRules, replace);
        event.register(SHARK.get(), water, noLeaves, io.github.sirschrolli.kingdomsatwar.entity.sea.SharkEntity::checkSharkSpawnRules, replace);
        event.register(ANGLERFISH.get(), water, noLeaves, io.github.sirschrolli.kingdomsatwar.entity.sea.AnglerfishEntity::checkAnglerSpawnRules,
                replace);
        event.register(GIANT_CRAB.get(), SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.OCEAN_FLOOR,
                io.github.sirschrolli.kingdomsatwar.entity.sea.GiantCrabEntity::checkCrabSpawnRules, replace);
    }

    private static <T extends Animal> void registerAnimal(RegisterSpawnPlacementsEvent event, EntityType<T> type) {
        event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
