package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.datagen.ModItemTagsProvider;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMastery;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildWolf;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import io.github.sirschrolli.kingdomsatwar.item.Blades;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import io.github.sirschrolli.kingdomsatwar.registry.StarWeaver;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Wünsche aus dem Test der 1.0 Beta (seit 1.0 Beta 5): Ein Monster-Spawner bringt 1000 Heldenerfahrung (nicht im
 * Kreativmodus); alles mit Klinge zerschneidet Spinnweben und Sternenspinnweben schnell und mit Faden (Hämmer und Keulen gehören
 * nicht dazu); ein Wolf braucht 5 bis 10 Knochen, jeder zählt, und gespeichert vergisst er nicht, wie viele er schon bekam. Seit 1.0
 * Beta 6: Der große Schaden im Talentbaum kommt spät, und Manuels Stufen machen die Gegner zäher und härter, mit mehr Flüchen.
 */
final class WishGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPAWNER =
            ModGameTests.TEST_FUNCTIONS.register("wish_spawner", () -> WishGameTests::spawner);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLADES =
            ModGameTests.TEST_FUNCTIONS.register("wish_blades", () -> WishGameTests::blades);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WOLF =
            ModGameTests.TEST_FUNCTIONS.register("wish_wolf", () -> WishGameTests::wolf);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BAN =
            ModGameTests.TEST_FUNCTIONS.register("wish_ban", () -> WishGameTests::ban);
    // 1.0 Beta 6: der große Schaden kommt spät, Manuel macht es härter
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LATE =
            ModGameTests.TEST_FUNCTIONS.register("wish_late_damage", () -> WishGameTests::late);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REFUND =
            ModGameTests.TEST_FUNCTIONS.register("wish_late_refund", () -> WishGameTests::refund);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MANUEL_HITS =
            ModGameTests.TEST_FUNCTIONS.register("wish_manuel_hits", () -> WishGameTests::manuelHits);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MANUEL_CURSES =
            ModGameTests.TEST_FUNCTIONS.register("wish_manuel_curses", () -> WishGameTests::manuelCurses);
    // 1.0 Beta 7: richtig stark erst ab 800 – der ganze Baum gestaffelt, die Legende in der Mitte
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALL_LATE =
            ModGameTests.TEST_FUNCTIONS.register("wish_all_late", () -> WishGameTests::allLate);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEGEND_ROOM =
            ModGameTests.TEST_FUNCTIONS.register("wish_legend_room", () -> WishGameTests::legendRoom);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEGEND_POWER =
            ModGameTests.TEST_FUNCTIONS.register("wish_legend_power", () -> WishGameTests::legendPower);

    private WishGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SPAWNER, BLADES, WOLF, BAN, LATE, REFUND, MANUEL_HITS, MANUEL_CURSES, ALL_LATE, LEGEND_ROOM, LEGEND_POWER)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(KingdomsAtWar.id(id));
    }

    /** Ein Monster-Spawner bringt im Überlebensmodus 1000 Heldenerfahrung, im Kreativmodus nichts; Stein bringt nichts. */
    private static void spawner(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(10), List.of(), 0));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            helper.setBlock(2, 1, 2, Blocks.SPAWNER);
            int before = HeroLevel.of(player).experience();
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(2, 1, 2)));
            helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(2, 1, 2))).isAir(), "Der Spawner steht noch");
            helper.assertValueEqual(HeroLevel.of(player).experience() - before, HeroLevel.SPAWNER_EXPERIENCE, "Heldenerfahrung für den Spawner");
            // Stein bringt nichts
            helper.setBlock(4, 1, 2, Blocks.STONE);
            before = HeroLevel.of(player).experience();
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 1, 2)));
            helper.assertValueEqual(HeroLevel.of(player).experience(), before, "Heldenerfahrung für Stein");
            // im Kreativmodus nichts
            player.setGameMode(GameType.CREATIVE);
            helper.setBlock(6, 1, 2, Blocks.SPAWNER);
            before = HeroLevel.of(player).experience();
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(6, 1, 2)));
            helper.assertValueEqual(HeroLevel.of(player).experience(), before, "Heldenerfahrung im Kreativmodus");
            helper.succeed();
        } finally {
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            level.getServer().getPlayerList().remove(player);
        }
    }

    private static float speed(GameTestHelper helper, ServerPlayer player, BlockState state, BlockPos pos) {
        float own = player.getMainHandItem().getDestroySpeed(state);
        return NeoForge.EVENT_BUS.post(new PlayerEvent.BreakSpeed(player, state, own, helper.absolutePos(pos))).getNewSpeed();
    }

    /**
     * Alles mit Klinge: Jede Klinge im Tag zerschneidet Spinnweben und Sternenspinnweben mindestens so schnell wie ein Schwert eine
     * Spinnwebe; die Phasenklinge (kein Schwert von Minecraft) und die Grabsichel bekommen beim Abbauen den Faden; Hämmer, Keulen,
     * Speere und Stäbe gehören nicht dazu, und ein Stock zerschneidet nichts schneller.
     */
    private static void blades(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            BlockState cobweb = Blocks.COBWEB.defaultBlockState();
            BlockState starWeb = StarWeaver.STAR_WEB.get().defaultBlockState();
            helper.assertTrue(cobweb.is(ModTags.Blocks.WEBS) && starWeb.is(ModTags.Blocks.WEBS), "Spinnweben fehlen im Tag");
            // alle Klingen der Mod und die Schwerter von Minecraft stehen im Tag
            int blades = 0;
            for (String id : ModItemTagsProvider.BLADES) {
                helper.assertTrue(new ItemStack(item(id)).is(ModTags.Items.BLADES), "keine Klinge: " + id);
                blades++;
            }
            helper.assertTrue(new ItemStack(Items.IRON_SWORD).is(ModTags.Items.BLADES) && new ItemStack(Items.NETHERITE_SWORD).is(ModTags.Items.BLADES),
                    "die Schwerter von Minecraft sind keine Klingen");
            for (String id : List.of("draconium_warhammer", "bog_club", "steel_halberd", "keeper_maul", "shepherd_crook", "frost_spear")) {
                helper.assertTrue(!new ItemStack(item(id)).is(ModTags.Items.BLADES), "keine Klinge, aber im Tag: " + id);
            }
            // jede Klinge: schnell wie ein Schwert
            for (Holder<Item> blade : BuiltInRegistries.ITEM.getTagOrEmpty(ModTags.Items.BLADES)) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(blade));
                helper.assertTrue(Blades.cutsWeb(player, cobweb) && Blades.cutsWeb(player, starWeb), "zerschneidet nicht: " + blade.getRegisteredName());
                float web = speed(helper, player, cobweb, new BlockPos(2, 1, 2));
                float star = speed(helper, player, starWeb, new BlockPos(2, 1, 2));
                helper.assertTrue(web >= Blades.WEB_SPEED - 0.01f && star >= Blades.WEB_SPEED - 0.01f, blade.getRegisteredName() + " zu langsam: "
                        + web + " / " + star);
            }
            helper.assertTrue(blades == 21, "Klingen der Mod: " + blades);
            // ein Stock: nichts
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            helper.assertTrue(!Blades.cutsWeb(player, cobweb) && speed(helper, player, cobweb, new BlockPos(2, 1, 2)) < 2.0f, "ein Stock zerschneidet");
            // abgebaut gibt es den Faden – auch mit Klingen, die keine Schwerter von Minecraft sind
            for (String id : List.of("phase_blade", "grave_sickle")) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item(id)));
                BlockPos at = new BlockPos(id.equals("phase_blade") ? 2 : 5, 1, 5);
                helper.setBlock(at, Blocks.COBWEB);
                player.gameMode.destroyBlock(helper.absolutePos(at));
                helper.assertTrue(level.getBlockState(helper.absolutePos(at)).isAir(), id + ": die Spinnwebe hängt noch");
                List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(at)).inflate(1.5));
                helper.assertTrue(drops.stream().anyMatch(e -> e.getItem().is(Items.STRING)), id + ": kein Faden");
                drops.forEach(ItemEntity::discard);
            }
            helper.succeed();
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
    }

    /**
     * Wo das Bauverbot gilt (in den Dungeons, den Kampfdimensionen, der Sphäre und im Spiegelreich – auf dem Testserver gibt es diese
     * Welten nicht, geprüft wird die Regel): Eine Klinge zerschneidet die Spinnwebe und die Sternenspinnwebe trotzdem, Stein bleibt
     * stehen, mit einem Stock bleibt auch die Spinnwebe hängen; in der Oberwelt hält nichts auf.
     */
    private static void ban(GameTestHelper helper) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-web-cutter", new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        try {
            BlockState cobweb = Blocks.COBWEB.defaultBlockState();
            BlockState starWeb = StarWeaver.STAR_WEB.get().defaultBlockState();
            BlockState stone = Blocks.STONE.defaultBlockState();
            List<net.minecraft.resources.ResourceKey<Level>> banned = List.of(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme.CRYPT.level(),
                    io.github.sirschrolli.kingdomsatwar.mirror.MirrorRealm.LEVEL, io.github.sirschrolli.kingdomsatwar.arena.ArcaneSphere.LEVEL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item("crypt_blade")));
            for (var dimension : banned) {
                helper.assertTrue(io.github.sirschrolli.kingdomsatwar.arena.MageArena.forbidden(player, dimension), "kein Bauverbot in " + dimension);
                helper.assertTrue(!io.github.sirschrolli.kingdomsatwar.arena.MageArena.refusesBreak(player, dimension, cobweb)
                        && !io.github.sirschrolli.kingdomsatwar.arena.MageArena.refusesBreak(player, dimension, starWeb),
                        "Die Gruftklinge zerschneidet in " + dimension.identifier() + " keine Spinnwebe");
                helper.assertTrue(io.github.sirschrolli.kingdomsatwar.arena.MageArena.refusesBreak(player, dimension, stone), "In "
                        + dimension.identifier() + " lässt sich Stein abbauen");
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.arena.MageArena.refusesBreak(player, banned.getFirst(), cobweb),
                    "Im Bauverbot zerreißt ein Stock die Spinnwebe");
            helper.assertTrue(!io.github.sirschrolli.kingdomsatwar.arena.MageArena.refusesBreak(player, Level.OVERWORLD, stone),
                    "In der Oberwelt hält das Bauverbot auf");
            helper.succeed();
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    /**
     * Der Wolf braucht 10 bis 20 Knochen (bis 1.0: 5 bis 10): Acht Wölfe, Knochen für Knochen gefüttert – keiner ist vor dem zehnten zahm,
     * jeder nach spätestens zwanzig, nicht alle brauchen gleich viele. Gespeichert und geladen weiß ein Wolf noch, wie viele er schon bekam.
     */
    private static void wolf(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            Set<Integer> counts = new HashSet<>();
            for (int i = 0; i < 8; i++) {
                WildWolf wolf = helper.spawn(ModEntities.WOLF.get(), new BlockPos(1 + i % 4 * 2, 1, 2 + i / 4 * 3));
                wolf.setNoAi(true);
                int bones = 0;
                while (!wolf.isTame() && bones < WildWolf.MAX_BONES + 2) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE, 16));
                    wolf.mobInteract(player, InteractionHand.MAIN_HAND);
                    bones++;
                    helper.assertTrue(wolf.isTame() || bones < WildWolf.MAX_BONES, "Nach " + bones + " Knochen noch wild");
                }
                helper.assertTrue(wolf.isTame() && wolf.isOwnedBy(player), "Der Wolf wird nicht zahm");
                helper.assertTrue(bones >= WildWolf.MIN_BONES && bones <= WildWolf.MAX_BONES && bones == wolf.bonesNeeded(), "Knochen: " + bones);
                counts.add(bones);
            }
            helper.assertTrue(counts.size() > 1, "Alle Wölfe brauchen gleich viele Knochen: " + counts);
            // gespeichert und geladen: zwei Knochen bleiben gezählt
            WildWolf wild = helper.spawn(ModEntities.WOLF.get(), new BlockPos(2, 1, 8));
            wild.setNoAi(true);
            for (int i = 0; i < 2; i++) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE, 16));
                wild.mobInteract(player, InteractionHand.MAIN_HAND);
            }
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            wild.saveWithoutId(out);
            CompoundTag tag = out.buildResult();
            WildWolf loaded = ModEntities.WOLF.get().create(level, EntitySpawnReason.LOAD);
            helper.assertTrue(loaded != null, "kein Wolf");
            loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
            helper.assertTrue(loaded.bonesFed() == 2 && loaded.bonesNeeded() == wild.bonesNeeded() && !loaded.isTame(), "Gespeichert: "
                    + loaded.bonesFed() + " von " + loaded.bonesNeeded());
            helper.succeed();
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
    }

    // =====================================================================================
    // 1.0 Beta 6: der große Schaden kommt spät
    // =====================================================================================

    /** Ein Held dieser Stufe, der alles, was er lernen kann, in diese Äste steckt – Knoten für Knoten in der Reihenfolge des Baums. */
    static HeroLevel.Hero greedy(int level, HeroSkill.Branch... branches) {
        HeroLevel.Hero hero = new HeroLevel.Hero(HeroLevel.total(level), List.of(), 0);
        Set<HeroSkill.Branch> wanted = Set.of(branches);
        for (HeroSkill skill : HeroSkill.values()) {
            if (wanted.contains(skill.branch())) {
                while (HeroLevel.blocked(hero, skill) == null) {
                    hero = hero.with(skill, hero.rank(skill) + 1);
                }
            }
        }
        return hero;
    }

    /** Was der Held an festem Schaden mehr hat: Stärke (mit Meisterschaft und Großmeisterschaft), Heldenhand und die Knoten der Schärfe. */
    static double flatDamage(HeroLevel.Hero hero) {
        return HeroLevel.Talent.STRENGTH.value(hero.points(HeroLevel.Talent.STRENGTH)) + HeroLevel.mightDamage(hero)
                + HeroLevel.stat(hero, HeroSkill.Stat.DAMAGE);
    }

    /**
     * Seit 1.0 Beta 6: Wer auf Stufe 240 alles in den Krieger steckt, hat höchstens +10 Schaden (bis Beta 5: +22) – auf Stufe 800 mehr als
     * dreimal so viel. Die Meisterschaften der Stärke und des Bogens öffnen sich ab 300, die Heldenhand ab 500, die Großmeisterschaften
     * und der Berserker ab 800 – eine Stufe davor bleiben sie leer, auf ihrer Stufe füllt sie ein gieriger Held ganz.
     */
    private static void late(GameTestHelper helper) {
        HeroSkill.Branch trunk = HeroSkill.Branch.TRUNK_COMBAT;
        HeroLevel.Hero early = greedy(240, trunk, HeroSkill.Branch.WARRIOR);
        HeroLevel.Hero master = greedy(800, trunk, HeroSkill.Branch.WARRIOR);
        double low = flatDamage(early);
        double high = flatDamage(master);
        KingdomsAtWar.LOGGER.info("[Test] Krieger: Stufe 240 +{} Schaden, Stufe 800 +{}", low, high);
        helper.assertTrue(low <= 10.0, "Auf Stufe 240 schon +" + low + " Schaden");
        helper.assertTrue(high >= 3.0 * low, "Auf Stufe 800 nur +" + high + " Schaden (Stufe 240: +" + low + ")");
        record Gate(HeroSkill skill, int level, HeroSkill.Branch branch) {}
        for (Gate gate : List.of(new Gate(HeroSkill.STRENGTH_MASTERY, 300, HeroSkill.Branch.WARRIOR),
                new Gate(HeroSkill.HERO_MIGHT, 500, HeroSkill.Branch.WARRIOR), new Gate(HeroSkill.STRENGTH_GRAND, 800, HeroSkill.Branch.WARRIOR),
                new Gate(HeroSkill.BERSERKER, 800, HeroSkill.Branch.WARRIOR), new Gate(HeroSkill.ARCHERY_MASTERY, 300, HeroSkill.Branch.RANGER),
                new Gate(HeroSkill.ARCHERY_GRAND, 800, HeroSkill.Branch.RANGER))) {
            helper.assertValueEqual(gate.skill().level(), gate.level(), "Stufe von " + gate.skill());
            HeroLevel.Hero before = greedy(gate.level() - 1, trunk, gate.branch());
            HeroLevel.Hero at = greedy(gate.level(), trunk, gate.branch());
            helper.assertValueEqual(before.rank(gate.skill()), 0, gate.skill() + " eine Stufe zu früh");
            helper.assertValueEqual(at.rank(gate.skill()), gate.skill().max(), gate.skill() + " auf Stufe " + gate.level());
        }
        helper.succeed();
    }

    /**
     * Wer schon Punkte in Knoten hat, die sich auf seiner Stufe nicht mehr öffnen (die Meisterschaft der Stärke auf Stufe 240), bekommt
     * beim Einloggen alle zurück und verteilt kostenlos neu; wer nur Offenes hat, behält alles.
     */
    private static void refund(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            HeroLevel.Hero base = new HeroLevel.Hero(HeroLevel.total(240), List.of(), 0).withTrunk(HeroSkill.Arm.COMBAT)
                    .with(HeroSkill.STRENGTH, 20);
            HeroLevel.Hero old = base.with(HeroSkill.STRENGTH_MASTERY, 20);
            helper.assertTrue(base.valid() && !old.valid(), "Gültig: " + base.valid() + " / " + old.valid());
            HeroLevel.set(player, old);
            helper.assertTrue(HeroLevel.settle(player), "Die alten Punkte bleiben stecken");
            HeroLevel.Hero now = HeroLevel.of(player);
            helper.assertTrue(now.spent() == 0 && now.level() == 240 && now.unspent() == now.earned(), "Nach dem Zurückgeben: " + now.spent()
                    + " verteilt, Stufe " + now.level());
            HeroLevel.set(player, base);
            helper.assertTrue(!HeroLevel.settle(player) && HeroLevel.of(player).rank(HeroSkill.STRENGTH) == 20, "Offene Punkte gingen verloren");
            helper.succeed();
        } finally {
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    // =====================================================================================
    // 1.0 Beta 6: Manuel macht es härter
    // =====================================================================================

    /** So viel Leben verliert der Spieler durch diesen Treffer (voll geheilt, ohne Schonzeit davor). */
    private static float hit(ServerPlayer player, net.minecraft.world.damagesource.DamageSource source) {
        player.setHealth(player.getMaxHealth());
        player.setInvulnerableTime(0);
        player.damageCooldownTime = 0;
        float before = player.getHealth();
        player.hurtServer(player.level(), source, 4.0f);
        return before - player.getHealth();
    }

    /**
     * Gegner von Manuels Stufe 2 treffen ein Viertel härter, von Stufe 3 die Hälfte – mit der Waffe wie mit dem Pfeil; auf Stufe 1 und
     * ohne Manuel wie gewohnt (verglichen mit demselben Treffer eines gewöhnlichen Gegners).
     */
    private static void manuelHits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.HARD, true);   // (auf „Friedlich“ schmerzt nichts)
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-manuel-hits", new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.getAbilities().invulnerable = false;
        try {
            var arrow = net.minecraft.world.entity.EntityTypes.ARROW.create(level, EntitySpawnReason.TRIGGERED);
            float plainMelee = 0.0f;
            float plainArrow = 0.0f;
            for (int stage = 0; stage <= DungeonMastery.MAX; stage++) {
                // (nicht in die Welt gesetzt: dort würde die Mod ihn gegen einen eigenen Untoten tauschen)
                var zombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, EntitySpawnReason.TRIGGERED);
                helper.assertTrue(zombie != null && arrow != null, "kein Zombie oder Pfeil");
                DungeonMastery.toughen(zombie, stage);
                float melee = hit(player, level.damageSources().mobAttack(zombie));
                float shot = hit(player, level.damageSources().arrow(arrow, zombie));
                if (stage == 0) {
                    plainMelee = melee;
                    plainArrow = shot;
                    helper.assertTrue(melee > 0.5f && shot > 0.5f, "Der gewöhnliche Treffer schmerzt nicht: " + melee + " / " + shot);
                    continue;
                }
                float factor = 1.0f + DungeonMastery.damage(stage);
                helper.assertTrue(Math.abs(melee - plainMelee * factor) < 0.05f, "Stufe " + stage + ", Hieb: " + melee + " statt "
                        + plainMelee * factor);
                helper.assertTrue(Math.abs(shot - plainArrow * factor) < 0.05f, "Stufe " + stage + ", Pfeil: " + shot + " statt "
                        + plainArrow * factor);
            }
            helper.succeed();
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
    }

    /**
     * Manuels Extra-Würfe: auf Stufe 1 einer, auf Stufe 2 drei, auf Stufe 3 vier – und je höher die Stufe, desto öfter ein Fluch (etwa drei
     * von vier, vier von fünf, fünf von sechs).
     */
    private static void manuelCurses(GameTestHelper helper) {
        float[] share = new float[DungeonMastery.MAX + 1];
        for (int stage = 1; stage <= DungeonMastery.MAX; stage++) {
            int curses = 0;
            int total = 0;
            for (long seed = 0; seed < 600; seed++) {
                DungeonBane main = DungeonBane.roll(seed, false);
                List<DungeonBane> extra = DungeonBane.rollExtra(seed, List.of(main), DungeonMastery.extraBanes(stage), false, null,
                        DungeonMastery.blessingOdds(stage));
                helper.assertValueEqual(extra.size(), DungeonMastery.extraBanes(stage), "Extra-Würfe auf Stufe " + stage + " (Samen " + seed + ")");
                for (DungeonBane bane : extra) {
                    total++;
                    if (bane.curse()) {
                        curses++;
                    }
                }
            }
            share[stage] = curses / (float) total;
        }
        float[] expected = {0.0f, 0.75f, 0.8f, 5.0f / 6.0f};
        for (int stage = 1; stage <= DungeonMastery.MAX; stage++) {
            helper.assertTrue(Math.abs(share[stage] - expected[stage]) < 0.06f, "Stufe " + stage + ": Anteil der Flüche " + share[stage]);
        }
        helper.assertTrue(share[3] > share[1], "Auf Stufe 3 nicht öfter Flüche als auf Stufe 1: " + share[1] + " / " + share[3]);
        helper.succeed();
    }

    // =====================================================================================
    // 1.0 Beta 7: richtig stark erst ab 800
    // =====================================================================================

    /**
     * Der ganze Baum gestaffelt: alle elf Meisterschaften ab Stufe 300, die Heldenkraft (Hand, Herz, Haut, Geist) ab 500, alle elf
     * Großmeisterschaften ab 800; ein gieriger Held eine Stufe davor hat darin nichts, auf der Stufe den ganzen Knoten – im Kampf, in der
     * Mystik und im Handwerk.
     */
    private static void allLate(GameTestHelper helper) {
        for (HeroLevel.Talent talent : HeroLevel.Talent.values()) {
            helper.assertValueEqual(HeroSkill.mastery(talent).level(), 300, "Meisterschaft von " + talent);
            helper.assertValueEqual(HeroSkill.grand(talent).level(), 800, "Großmeisterschaft von " + talent);
        }
        for (HeroSkill might : List.of(HeroSkill.HERO_MIGHT, HeroSkill.HERO_HEART, HeroSkill.HERO_HIDE, HeroSkill.HERO_SPIRIT)) {
            helper.assertValueEqual(might.level(), 500, "Heldenkraft " + might);
        }
        record Gate(HeroSkill skill, int level, HeroSkill.Branch trunk, HeroSkill.Branch branch) {}
        for (Gate gate : List.of(new Gate(HeroSkill.VITALITY_MASTERY, 300, HeroSkill.Branch.TRUNK_COMBAT, HeroSkill.Branch.GUARDIAN),
                new Gate(HeroSkill.HERO_HEART, 500, HeroSkill.Branch.TRUNK_COMBAT, HeroSkill.Branch.GUARDIAN),
                new Gate(HeroSkill.TOUGHNESS_GRAND, 800, HeroSkill.Branch.TRUNK_COMBAT, HeroSkill.Branch.GUARDIAN),
                new Gate(HeroSkill.ARCANA_MASTERY, 300, HeroSkill.Branch.TRUNK_MYSTIC, HeroSkill.Branch.MYSTIC),
                new Gate(HeroSkill.HERO_SPIRIT, 500, HeroSkill.Branch.TRUNK_MYSTIC, HeroSkill.Branch.MYSTIC),
                new Gate(HeroSkill.ARCANA_GRAND, 800, HeroSkill.Branch.TRUNK_MYSTIC, HeroSkill.Branch.MYSTIC),
                new Gate(HeroSkill.MINING_MASTERY, 300, HeroSkill.Branch.TRUNK_CRAFT, HeroSkill.Branch.MINER),
                new Gate(HeroSkill.MINING_GRAND, 800, HeroSkill.Branch.TRUNK_CRAFT, HeroSkill.Branch.MINER))) {
            HeroLevel.Hero before = greedy(gate.level() - 1, gate.trunk(), gate.branch());
            HeroLevel.Hero at = greedy(gate.level(), gate.trunk(), gate.branch());
            helper.assertValueEqual(before.rank(gate.skill()), 0, gate.skill() + " eine Stufe zu früh");
            helper.assertValueEqual(at.rank(gate.skill()), gate.skill().max(), gate.skill() + " auf Stufe " + gate.level());
        }
        helper.succeed();
    }

    /**
     * Die Legende in der Mitte: unter Stufe 800 versiegelt, auf 800 fasst sie einen Punkt, mit jeder Stufe einen mehr, auf 1000 alle 200;
     * wer mehr darin hat, als seine Stufe erlaubt, bekommt beim Einloggen alle Punkte zurück. In keinem Weg zählt sie mit.
     */
    private static void legendRoom(GameTestHelper helper) {
        HeroSkill legend = HeroSkill.LEGEND;
        int[][] rooms = {{1, 0}, {799, 0}, {800, 1}, {850, 51}, {999, 200}, {HeroLevel.MAX_LEVEL, 200}};
        for (int[] room : rooms) {
            helper.assertValueEqual(HeroSkill.legendRoom(room[0]), room[1], "Platz der Legende auf Stufe " + room[0]);
        }
        HeroLevel.Hero low = new HeroLevel.Hero(HeroLevel.total(799), List.of(), 0);
        helper.assertValueEqual(HeroLevel.blocked(low, legend), "level", "Legende auf Stufe 799");
        HeroLevel.Hero fresh = new HeroLevel.Hero(HeroLevel.total(800), List.of(), 0);
        helper.assertTrue(HeroLevel.blocked(fresh, legend) == null, "Auf Stufe 800 nimmt die Legende keinen Punkt");
        helper.assertValueEqual(HeroLevel.blocked(fresh.with(legend, 1), legend), "room", "Zweiter Punkt auf Stufe 800");
        HeroLevel.Hero mid = new HeroLevel.Hero(HeroLevel.total(850), List.of(), 0);
        helper.assertTrue(mid.with(legend, 51).valid() && !mid.with(legend, 52).valid(), "Stufe 850: 51 Punkte gültig, 52 nicht");
        HeroLevel.Hero top = new HeroLevel.Hero(HeroLevel.total(HeroLevel.MAX_LEVEL), List.of(), 0).with(legend, 200);
        helper.assertTrue(top.valid() && "full".equals(HeroLevel.blocked(top, legend)), "Stufe 1000 mit 200 Punkten");
        helper.assertTrue(top.points(HeroSkill.Arm.COMBAT) == 0 && top.points(HeroSkill.Branch.TRUNK_COMBAT) == 0, "Die Legende zählt im Kampf mit");
        // zu viele Punkte (etwa nach einem Befehl, der die Stufe senkte): alle zurück
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            HeroLevel.set(player, mid.with(legend, 60));
            helper.assertTrue(HeroLevel.settle(player) && HeroLevel.of(player).spent() == 0, "Zu viele Punkte in der Legende bleiben stecken");
            helper.succeed();
        } finally {
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    /** So viel Leben verliert dieses Ziel durch den Treffer (voll geheilt, ohne Schonzeit davor). */
    private static float hit(net.minecraft.world.entity.LivingEntity target, net.minecraft.world.damagesource.DamageSource source, float amount) {
        target.setHealth(target.getMaxHealth());
        target.setInvulnerableTime(0);
        target.damageCooldownTime = 0;
        float before = target.getHealth();
        target.hurtServer((ServerLevel) target.level(), source, amount);
        return before - target.getHealth();
    }

    /**
     * Was die Legende bringt: mit allen 200 Punkten doppelt so viel Leben und doppelt so viel Schaden – mit dem Hieb wie mit dem Pfeil;
     * mit 100 Punkten anderthalbfach.
     */
    private static void legendPower(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            HeroLevel.Hero base = new HeroLevel.Hero(HeroLevel.total(HeroLevel.MAX_LEVEL), List.of(), 0);
            HeroLevel.set(player, base);
            float health = player.getMaxHealth();
            // (ein Schwein: ohne Rüstung, die bei kleinen Treffern anders abfängt als bei großen)
            var dummy = helper.spawn(ModEntities.FARM_PIG.get(), new BlockPos(2, 1, 2));
            dummy.setNoAi(true);
            var arrow = net.minecraft.world.entity.EntityTypes.ARROW.create(level, EntitySpawnReason.TRIGGERED);
            helper.assertTrue(arrow != null, "kein Pfeil");
            float melee = hit(dummy, level.damageSources().playerAttack(player), 4.0f);
            float shot = hit(dummy, level.damageSources().arrow(arrow, player), 4.0f);
            helper.assertTrue(melee > 0.5f && shot > 0.5f, "Ohne Legende schmerzt nichts: " + melee + " / " + shot);
            for (int points : new int[] {100, 200}) {
                HeroLevel.set(player, base.with(HeroSkill.LEGEND, points));
                float factor = 1.0f + points * HeroSkill.LEGEND_BONUS;
                helper.assertTrue(Math.abs(player.getMaxHealth() - health * factor) < 0.01f, points + " Punkte: Leben " + player.getMaxHealth()
                        + " statt " + health * factor);
                float strong = hit(dummy, level.damageSources().playerAttack(player), 4.0f);
                float strongShot = hit(dummy, level.damageSources().arrow(arrow, player), 4.0f);
                helper.assertTrue(Math.abs(strong - melee * factor) < 0.05f, points + " Punkte, Hieb: " + strong + " statt " + melee * factor);
                helper.assertTrue(Math.abs(strongShot - shot * factor) < 0.05f, points + " Punkte, Pfeil: " + strongShot + " statt " + shot * factor);
            }
            helper.succeed();
        } finally {
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            level.getServer().getPlayerList().remove(player);
        }
    }
}
