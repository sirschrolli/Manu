package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.datagen.ModItemTagsProvider;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildWolf;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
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
 * nicht dazu); ein Wolf braucht 5 bis 10 Knochen, jeder zählt, und gespeichert vergisst er nicht, wie viele er schon bekam.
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

    private WishGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SPAWNER, BLADES, WOLF, BAN)) {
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
     * Der Wolf braucht 5 bis 10 Knochen: Acht Wölfe, Knochen für Knochen gefüttert – keiner ist vor dem fünften zahm, jeder nach
     * spätestens zehn, nicht alle brauchen gleich viele. Gespeichert und geladen weiß ein Wolf noch, wie viele er schon bekam.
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
                while (!wolf.isTame() && bones < 12) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE, 16));
                    wolf.mobInteract(player, InteractionHand.MAIN_HAND);
                    bones++;
                    helper.assertTrue(wolf.isTame() || bones < WildWolf.MAX_BONES, "Nach zehn Knochen noch wild");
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
}
