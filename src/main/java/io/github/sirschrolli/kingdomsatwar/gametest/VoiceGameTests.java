package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der eigenen Stimmen (4.0.2): Die Wesen der Dungeons und Kerker – Spinnen, Knochen, Pilze, Uhrwerk, Schlacke, Runen,
 * Hammerknecht, Gorrak, Manuel – klingen bei Schmerz und Tod nach sich selbst (Klänge der Mod, „entity.&lt;wesen&gt;.hurt/death“),
 * die gewöhnlichen auch in Ruhe; keiner leiht sich mehr einen Klang von Minecraft.
 */
final class VoiceGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OWN =
            ModGameTests.TEST_FUNCTIONS.register("voices_dungeon", () -> VoiceGameTests::own);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WILD =
            ModGameTests.TEST_FUNCTIONS.register("voices_wild", () -> VoiceGameTests::wild);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FOLK =
            ModGameTests.TEST_FUNCTIONS.register("voices_folk", () -> VoiceGameTests::folk);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRAGONS =
            ModGameTests.TEST_FUNCTIONS.register("voices_dragons", () -> VoiceGameTests::dragons);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MAGES =
            ModGameTests.TEST_FUNCTIONS.register("voices_mages", () -> VoiceGameTests::mages);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FURY =
            ModGameTests.TEST_FUNCTIONS.register("voices_fury", () -> VoiceGameTests::fury);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MONSTERS =
            ModGameTests.TEST_FUNCTIONS.register("voices_monsters", () -> VoiceGameTests::monsters);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPELLS =
            ModGameTests.TEST_FUNCTIONS.register("voices_spells", () -> VoiceGameTests::spells);

    private VoiceGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(OWN, WILD, FOLK, DRAGONS, MAGES, FURY, MONSTERS, SPELLS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 100, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Wesen, Name der Stimme, ob es schon ohne Kampf ruft (Bosse rufen erst, wenn sie erwacht sind). */
    private record Fall(DeferredHolder<EntityType<?>, ? extends EntityType<?>> type, String voice, boolean ruft) {}

    /**
     * Seit 4.0.3: Wildnis, Wüste und Meer – Asterion (schlafend schnarcht er), Sandpharao, Sandgeist, Skarabäus,
     * Schakalwächter, Eisspinne, Frostgeist, Frostpanzer, Korallengolem, Muschelkrieger, Tiefenaal, Schlickkrake, Mondfalter,
     * Nachtschwinge, Rußschwinge, Funkenkobold, Rankling, Kristallkriecher, Gartenhüter, Sternspinnling (seine Ruhe ist die der
     * Sternenweberin).
     */
    private static void wild(GameTestHelper helper) {
        pruefeAlle(helper, List.of(
                new Fall(ModEntities.MINOTAUR, "minotaur", false), new Fall(ModEntities.SAND_PHARAOH, "sand_pharaoh", false),
                new Fall(ModEntities.SAND_WRAITH, "sand_wraith", true), new Fall(ModEntities.SCARAB, "scarab", true),
                new Fall(ModEntities.JACKAL_WARDEN, "jackal_warden", false), new Fall(ModEntities.ICE_SPIDER, "ice_spider", true),
                new Fall(ModEntities.FROST_SPIRIT, "frost_spirit", true), new Fall(ModEntities.FROST_TORTOISE, "frost_tortoise", true),
                new Fall(ModEntities.CORAL_GOLEM, "coral_golem", true), new Fall(ModEntities.SHELL_WARRIOR, "shell_warrior", true),
                new Fall(ModEntities.DEEP_EEL, "deep_eel", true), new Fall(ModEntities.SILT_KRAKEN, "silt_kraken", true),
                new Fall(ModEntities.MOON_MOTH, "moon_moth", true), new Fall(ModEntities.NIGHT_WING, "night_wing", true),
                new Fall(ModEntities.SOOT_WING, "soot_wing", true), new Fall(ModEntities.SPARK_IMP, "spark_imp", true),
                new Fall(ModEntities.VINELING, "vineling", true), new Fall(ModEntities.CRYSTAL_CRAWLER, "crystal_crawler", true),
                new Fall(ModEntities.CHORUS_WARDEN, "chorus_warden", false), new Fall(ModEntities.STAR_SPIDERLING, "star_spiderling", false)));
    }

    /**
     * Seit 4.0.4: die Menschen (Mann oder Frau, je nach Gesicht) – Dorfbewohner, Bürger, fahrender Händler, Priester,
     * Wahrsagerin, Reisende, Gildenherold, Gesandter, Archäologe, Kerkerhändler –, Soldaten und Banditen, und die Wesen der Nacht:
     * Vampir, Malachor, Schattenarchivar, Schattenpirscher, Klagegeist, Kapitän Schwarzflut, Umbrer, Goblin-Händler, Spiegelbild.
     */
    private static void folk(GameTestHelper helper) {
        String mensch = "human_male|human_female";
        pruefeAlle(helper, List.of(
                new Fall(ModEntities.VILLAGER, mensch, true), new Fall(ModEntities.CITIZEN, mensch, true),
                new Fall(ModEntities.WANDERING_TRADER, mensch, true), new Fall(io.github.sirschrolli.kingdomsatwar.registry.Cursed.PRIEST, mensch, false),
                new Fall(io.github.sirschrolli.kingdomsatwar.registry.Fortune.FORTUNE_TELLER, "human_female", true),
                new Fall(io.github.sirschrolli.kingdomsatwar.registry.Inns.TRAVELER, mensch, false), new Fall(ModEntities.GUILD_HERALD, mensch, false),
                new Fall(io.github.sirschrolli.kingdomsatwar.registry.Envoys.REALM_ENVOY, "human_male", false),
                new Fall(io.github.sirschrolli.kingdomsatwar.registry.Archaeology.ARCHAEOLOGIST, mensch, false),
                new Fall(ModEntities.DUNGEON_TRADER, mensch, false),
                new Fall(ModEntities.SOLDIERS.values().iterator().next(), "soldier|human_female", false), new Fall(ModEntities.BANDIT, "bandit", true),
                new Fall(ModEntities.VAMPIRE, "vampire", true), new Fall(io.github.sirschrolli.kingdomsatwar.registry.Foes.NECROMANCER, "necromancer", false),
                new Fall(ModEntities.SHADOW_ARCHIVIST, "shadow_archivist", false), new Fall(ModEntities.SHADE_STALKER, "shade_stalker", true),
                new Fall(ModEntities.WAILING_SPIRIT, "wailing_spirit", true), new Fall(ModEntities.GHOST_CAPTAIN, "ghost_captain", false),
                new Fall(ModEntities.UMBRER, "umbrer", true), new Fall(ModEntities.UMBRER_GUARD, "umbrer", true),
                new Fall(ModEntities.GOBLIN_TRADER, "goblin", true), new Fall(ModEntities.MIRROR_IMAGE, "mirror_image", false),
                // seit 4.0.5 auch der Karawanenführer, die Turnierritter und die Wanderer am Lagerfeuer
                new Fall(io.github.sirschrolli.kingdomsatwar.registry.Trade.CARAVAN_LEADER, "human_male", false),
                new Fall(io.github.sirschrolli.kingdomsatwar.registry.Tourneys.TOURNEY_KNIGHT, "soldier", false),
                new Fall(ModEntities.WANDERER, mensch, true)));
    }

    /**
     * Seit 4.0.5: Jeder Drache klingt nach seinem Element – die sechs Elementardrachen (Schmerz statt des „Uff“ des Spielers,
     * Gebrüll; den Todesschrei spielt die Todesanimation, nicht schon der letzte Treffer), Nyxar mit der Stimme des Schattens und
     * die eigenen Drachen des Spielers jeder Art (Schmerz, Tod, Gebrüll).
     */
    private static void dragons(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        try {
            Method hurt = LivingEntity.class.getDeclaredMethod("getHurtSound", DamageSource.class);
            Method death = LivingEntity.class.getDeclaredMethod("getDeathSound");
            hurt.setAccessible(true);
            death.setAccessible(true);
            for (io.github.sirschrolli.kingdomsatwar.dragon.DragonType type : io.github.sirschrolli.kingdomsatwar.dragon.DragonType.values()) {
                String voice = type.id() + "_dragon";
                Entity boss = ModEntities.bossType(type).create(level, EntitySpawnReason.COMMAND);
                helper.assertTrue(boss instanceof io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity, "kein Drachenboss: " + type);
                pruefe(helper, (SoundEvent) hurt.invoke(boss, level.damageSources().generic()), voice, "hurt");
                helper.assertTrue(death.invoke(boss) == null, voice + ": der Boss schreit schon beim letzten Treffer");
                pruefe(helper, ((io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity) boss).voice().roar(), voice, "roar");
                boss.discard();
                Entity own = ModEntities.DRAGONS.get(type).get().create(level, EntitySpawnReason.COMMAND);
                helper.assertTrue(own instanceof LivingEntity, "kein Drache: " + type);
                pruefe(helper, (SoundEvent) hurt.invoke(own, level.damageSources().generic()), voice, "hurt");
                pruefe(helper, (SoundEvent) death.invoke(own), voice, "death");
                own.discard();
            }
            Entity nyxar = ModEntities.NYXAR.get().create(level, EntitySpawnReason.COMMAND);
            pruefe(helper, (SoundEvent) hurt.invoke(nyxar, level.damageSources().generic()), "shadow_dragon", "hurt");
            pruefe(helper, ((io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity) nyxar).voice().roar(), "shadow_dragon", "roar");
            nyxar.discard();
        } catch (ReflectiveOperationException ex) {
            helper.fail("Stimmen nicht prüfbar: " + ex);
        }
        helper.succeed();
    }

    /**
     * Seit 4.0.6: die sechs Erzmagier mit eigener Stimme – Ruhe (solange sie meditieren), Schmerz statt des „Uff“ des Spielers,
     * kein Schrei schon beim letzten Treffer (den Todesschrei spielt das Sterben), Zauberruf und Beschwörung.
     */
    private static void mages(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        try {
            Method hurt = LivingEntity.class.getDeclaredMethod("getHurtSound", DamageSource.class);
            Method death = LivingEntity.class.getDeclaredMethod("getDeathSound");
            Method ambient = net.minecraft.world.entity.Mob.class.getDeclaredMethod("getAmbientSound");
            hurt.setAccessible(true);
            death.setAccessible(true);
            ambient.setAccessible(true);
            for (io.github.sirschrolli.kingdomsatwar.dragon.DragonType type : io.github.sirschrolli.kingdomsatwar.dragon.DragonType.values()) {
                String voice = type.id() + "_mage";
                Entity e = ModEntities.MAGES.get(type).get().create(level, EntitySpawnReason.COMMAND);
                helper.assertTrue(e instanceof io.github.sirschrolli.kingdomsatwar.entity.boss.mage.MageBossEntity, "kein Erzmagier: " + type);
                var mage = (io.github.sirschrolli.kingdomsatwar.entity.boss.mage.MageBossEntity) e;
                pruefe(helper, (SoundEvent) hurt.invoke(mage, level.damageSources().generic()), voice, "hurt");
                helper.assertTrue(death.invoke(mage) == null, voice + ": der Magier schreit schon beim letzten Treffer");
                pruefe(helper, (SoundEvent) ambient.invoke(mage), voice, "ambient");
                pruefe(helper, mage.voice().death(), voice, "death");
                pruefe(helper, mage.voice().cast(), voice, "cast");
                pruefe(helper, mage.voice().chant(), voice, "chant");
                e.discard();
            }
        } catch (ReflectiveOperationException ex) {
            helper.fail("Stimmen nicht prüfbar: " + ex);
        }
        helper.succeed();
    }

    /**
     * Seit 4.0.6: Jeder Boss mit Zornangriffen gerät mit seiner eigenen Stimme in Zorn (bis 4.0.5 alle mit Verwüster und
     * Enderdrache) – die Drachen mit ihrem Gebrüll, die Erzmagier mit ihrem Zauberruf, der Fürst eines Reichs mit einem Kampfschrei.
     */
    private static void fury(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int bosse = 0;
        for (EntityType<?> type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
            Identifier id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (!KingdomsAtWar.MODID.equals(id.getNamespace())) {
                continue;
            }
            Entity e;
            try {
                e = type.create(level, EntitySpawnReason.COMMAND);
            } catch (RuntimeException ex) {
                continue;
            }
            if (e instanceof LivingEntity living && io.github.sirschrolli.kingdomsatwar.entity.boss.fury.FuryProfile.of(living) != null) {
                bosse++;
                SoundEvent sound = io.github.sirschrolli.kingdomsatwar.entity.boss.fury.FuryVoice.of(living).sound().get();
                helper.assertTrue(sound != null && KingdomsAtWar.MODID.equals(sound.location().getNamespace()),
                        id + " gerät mit " + (sound == null ? "nichts" : sound.location()) + " in Zorn statt mit seiner eigenen Stimme");
                if (living instanceof io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity dragon) {
                    helper.assertTrue(sound == dragon.voice().roar(), id + ": der Drache brüllt im Zorn nicht mit seiner Stimme");
                } else if (living instanceof io.github.sirschrolli.kingdomsatwar.entity.boss.mage.MageBossEntity mage) {
                    helper.assertTrue(sound == mage.voice().cast(), id + ": der Erzmagier ruft im Zorn nicht mit seiner Stimme");
                } else if (living instanceof io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity) {
                    helper.assertTrue(sound == io.github.sirschrolli.kingdomsatwar.registry.ModSounds.SOLDIER_WARCRY.get(),
                            id + ": der Fürst stößt keinen Kampfschrei aus");
                }
            }
            if (e != null) {
                e.discard();
            }
        }
        helper.assertTrue(bosse >= 30, "nur " + bosse + " Bosse mit Zornangriffen gefunden");
        helper.succeed();
    }

    /** Ein Ungeheuer, der Name seiner Stimme und ob es schon beim letzten Treffer schreit (die großen erst im Sterben). */
    private record Ungeheuer(DeferredHolder<EntityType<?>, ? extends EntityType<?>> type, String voice, boolean todesschrei) {}

    /**
     * Seit 4.0.8: die Ungeheuer – Mottenkönigin, Quetzara, Steinhüter, Yeti, Basilisk, Sternenweberin, Weltenfresser, Riffkoloss,
     * Kraken, Höhlentroll, Scherbenwächter, Irrlicht – klingen nach sich selbst (ihre Klänge sind neu, beim Scherbenwächter und
     * beim Irrlicht statt Amethyst, Eisengolem und Hilfsgeist von Minecraft); der Trollvater schnarcht im Schlaf selbst (bis
     * 4.0.7 wie ein Fuchs).
     */
    private static void monsters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        try {
            Method hurt = LivingEntity.class.getDeclaredMethod("getHurtSound", DamageSource.class);
            Method death = LivingEntity.class.getDeclaredMethod("getDeathSound");
            Method ambient = net.minecraft.world.entity.Mob.class.getDeclaredMethod("getAmbientSound");
            hurt.setAccessible(true);
            death.setAccessible(true);
            ambient.setAccessible(true);
            for (Ungeheuer u : List.of(
                    new Ungeheuer(ModEntities.MOTH_QUEEN, "moth_queen", true), new Ungeheuer(ModEntities.QUETZARA, "quetzara", true),
                    new Ungeheuer(ModEntities.STONE_KEEPER, "stone_keeper", true),
                    new Ungeheuer(io.github.sirschrolli.kingdomsatwar.registry.Legends.YETI, "yeti", true),
                    new Ungeheuer(io.github.sirschrolli.kingdomsatwar.registry.Legends.BASILISK, "basilisk", true),
                    new Ungeheuer(ModEntities.STAR_WEAVER, "star_weaver", true), new Ungeheuer(ModEntities.WORLD_EATER, "world_eater", false),
                    new Ungeheuer(ModEntities.REEF_COLOSSUS, "reef_colossus", false), new Ungeheuer(ModEntities.KRAKEN, "kraken", false),
                    new Ungeheuer(ModEntities.CAVE_TROLL, "cave_troll", true), new Ungeheuer(ModEntities.SHARD_WARDEN, "shard_warden", true),
                    new Ungeheuer(ModEntities.WILL_O_WISP, "will_o_wisp", true))) {
                Entity e = u.type().get().create(level, EntitySpawnReason.COMMAND);
                helper.assertTrue(e instanceof LivingEntity, "kein Lebewesen: " + u.voice());
                pruefe(helper, (SoundEvent) hurt.invoke(e, level.damageSources().generic()), u.voice(), "hurt");
                if (u.todesschrei()) {
                    pruefe(helper, (SoundEvent) death.invoke(e), u.voice(), "death");
                }
                e.discard();
            }
            Entity troll = ModEntities.TROLL_FATHER.get().create(level, EntitySpawnReason.COMMAND);
            helper.assertTrue(troll instanceof io.github.sirschrolli.kingdomsatwar.entity.miniboss.TrollFatherEntity father && !father.isAwake(),
                    "der Trollvater schläft nicht");
            pruefe(helper, (SoundEvent) ambient.invoke(troll), "cave_troll", "snore");
            troll.discard();
        } catch (ReflectiveOperationException ex) {
            helper.fail("Stimmen nicht prüfbar: " + ex);
        }
        helper.succeed();
    }

    private static void own(GameTestHelper helper) {
        pruefeAlle(helper, List.of(
                new Fall(ModEntities.SPIDERLING, "spiderling", true), new Fall(ModEntities.WEB_WEAVER, "web_weaver", true),
                new Fall(ModEntities.SPIDER_KNIGHT, "spider_knight", false), new Fall(ModEntities.BROOD_MOTHER, "brood_mother", false),
                new Fall(ModEntities.SPIDER_QUEEN, "spider_queen", false), new Fall(ModEntities.CRYPT_KING, "crypt_king", false),
                new Fall(ModEntities.CHAIN_LORD, "chain_lord", false), new Fall(ModEntities.GRAVE_WARDEN, "grave_warden", true),
                new Fall(ModEntities.BONE_CALLER, "bone_caller", true), new Fall(ModEntities.CRYPT_CRAWLER, "crypt_crawler", true),
                new Fall(ModEntities.THORN_WIGHT, "thorn_wight", true), new Fall(ModEntities.THORN_QUEEN, "thorn_wight", false),
                new Fall(ModEntities.MYCELIUM_MOTHER, "mycelium_mother", false), new Fall(ModEntities.FUNGAL_COLOSSUS, "fungal_colossus", false),
                new Fall(ModEntities.SHROOM_WALKER, "shroom_walker", true), new Fall(ModEntities.SPORE_PUFFER, "spore_puffer", true),
                new Fall(ModEntities.GEAR_ROLLER, "gear_roller", true), new Fall(ModEntities.CLOCKWORK_SOLDIER, "clockwork_soldier", true),
                new Fall(ModEntities.BRASS_SENTINEL, "brass_sentinel", false), new Fall(ModEntities.SLAG_GOLEM, "slag_golem", true),
                new Fall(ModEntities.RUNE_WARDEN, "rune_warden", false), new Fall(ModEntities.HAMMER_THRALL, "hammer_thrall", true),
                new Fall(ModEntities.GORRAK, "gorrak", false), new Fall(ModEntities.DUNGEON_MASTER, "dungeon_master", false)));
    }

    /**
     * Seit 4.0.9: Wer bis dahin mit der Stimme des Illager-Magiers zauberte – Malachor, Manuel, der Knochenrufer, der Gruftkönig,
     * der Sandpharao, der Schattenarchivar –, ruft und beschwört mit seiner eigenen („entity.&lt;wesen&gt;.cast“, „.chant“); die
     * eigenen Monster der Mod rufen im Kampf mit ihrer eigenen Stimme, die übrigen Familien (sie treten an die Stelle der Wesen
     * von Minecraft) behalten deren Laute.
     */
    private static void spells(GameTestHelper helper) {
        for (var sound : List.of(io.github.sirschrolli.kingdomsatwar.registry.ModSounds.NECROMANCER_CAST,
                io.github.sirschrolli.kingdomsatwar.registry.ModSounds.NECROMANCER_CHANT,
                io.github.sirschrolli.kingdomsatwar.registry.ModSounds.DUNGEON_MASTER_CAST,
                io.github.sirschrolli.kingdomsatwar.registry.ModSounds.DUNGEON_MASTER_CHANT,
                io.github.sirschrolli.kingdomsatwar.registry.ModSounds.BONE_CALLER_CAST,
                io.github.sirschrolli.kingdomsatwar.registry.ModSounds.BONE_CALLER_CHANT,
                io.github.sirschrolli.kingdomsatwar.registry.ModSounds.CRYPT_KING_CHANT,
                io.github.sirschrolli.kingdomsatwar.registry.ModSounds.SAND_PHARAOH_CAST,
                io.github.sirschrolli.kingdomsatwar.registry.ModSounds.SAND_PHARAOH_CHANT,
                io.github.sirschrolli.kingdomsatwar.registry.ModSounds.SHADOW_ARCHIVIST_CAST,
                io.github.sirschrolli.kingdomsatwar.registry.ModSounds.SHADOW_ARCHIVIST_CHANT)) {
            SoundEvent event = sound.get();
            helper.assertTrue(KingdomsAtWar.MODID.equals(event.location().getNamespace()), "kein eigener Zauberklang: " + event.location());
            helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.containsKey(event.location()),
                    "Zauberklang nicht angemeldet: " + event.location());
        }
        var families = io.github.sirschrolli.kingdomsatwar.entity.combat.Family.values();
        for (var family : families) {
            boolean eigen = family.ordinal() >= io.github.sirschrolli.kingdomsatwar.entity.combat.Family.WERWOLF.ordinal();
            helper.assertTrue(family.own() == eigen, family + ": eigene Stimme falsch zugeordnet");
        }
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.entity.combat.Family.BANDIT.own()
                && !io.github.sirschrolli.kingdomsatwar.entity.combat.Family.UNTOTE.own(), "Banditen und Wiedergänger falsch zugeordnet");
        helper.succeed();
    }

    private static void pruefeAlle(GameTestHelper helper, List<Fall> faelle) {
        ServerLevel level = helper.getLevel();
        try {
            Method hurt = LivingEntity.class.getDeclaredMethod("getHurtSound", DamageSource.class);
            Method death = LivingEntity.class.getDeclaredMethod("getDeathSound");
            Method ambient = net.minecraft.world.entity.Mob.class.getDeclaredMethod("getAmbientSound");
            hurt.setAccessible(true);
            death.setAccessible(true);
            ambient.setAccessible(true);
            for (Fall f : faelle) {
                Entity e = f.type().get().create(level, EntitySpawnReason.COMMAND);
                helper.assertTrue(e instanceof LivingEntity, "kein Lebewesen: " + f.voice());
                LivingEntity living = (LivingEntity) e;
                pruefe(helper, (SoundEvent) hurt.invoke(living, level.damageSources().generic()), f.voice(), "hurt");
                pruefe(helper, (SoundEvent) death.invoke(living), f.voice(), "death");
                if (f.ruft()) {
                    pruefe(helper, (SoundEvent) ambient.invoke(living), f.voice(), "ambient");
                }
                e.discard();
            }
        } catch (ReflectiveOperationException ex) {
            helper.fail("Stimmen nicht prüfbar: " + ex);
        }
        helper.succeed();
    }

    /** voice darf mehrere Stimmen nennen („human_male|human_female“): dann passt jede davon. */
    private static void pruefe(GameTestHelper helper, SoundEvent sound, String voice, String art) {
        helper.assertTrue(sound != null, voice + ": kein Klang für " + art);
        Identifier id = sound.location();
        boolean eigen = false;
        for (String v : voice.split("\\|")) {
            eigen |= id.getPath().equals("entity." + v + "." + art);
        }
        helper.assertTrue(KingdomsAtWar.MODID.equals(id.getNamespace()) && eigen,
                voice + ": " + art + " klingt nach " + id + " statt nach seiner eigenen Stimme");
    }
}
