package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.Kobold;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Der Kobold (3.4.2): Er holt sich die Fackeln, an die er herankommt (eine hoch an der Wand nicht), schlägt offenliegendes Erz heraus
 * (zurück bleibt Stein oder Tiefenschiefer, das Erz steckt in seinem Sack) und greift einem Spieler, der ihm den Rücken zukehrt, in die
 * Tasche – solange der ihn ansieht, nicht. Stirbt er, fällt alles aus seinem Sack; mit Beute verschwindet er nicht von selbst.
 */
final class KoboldGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TORCH =
            ModGameTests.TEST_FUNCTIONS.register("kobold_torch", () -> KoboldGameTests::torch);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORE =
            ModGameTests.TEST_FUNCTIONS.register("kobold_ore", () -> KoboldGameTests::ore);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICKPOCKET =
            ModGameTests.TEST_FUNCTIONS.register("kobold_pickpocket", () -> KoboldGameTests::pickpocket);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WATCH =
            ModGameTests.TEST_FUNCTIONS.register("kobold_watch", () -> KoboldGameTests::watch);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOOT =
            ModGameTests.TEST_FUNCTIONS.register("kobold_loot", () -> KoboldGameTests::loot);
    // seit 1.0 Beta 9: er gräbt sich mit der Beute ein, und er taucht unter Tage auf
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GETAWAY =
            ModGameTests.TEST_FUNCTIONS.register("kobold_getaway", () -> KoboldGameTests::getaway);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CAUGHT =
            ModGameTests.TEST_FUNCTIONS.register("kobold_caught", () -> KoboldGameTests::caught);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EMERGE =
            ModGameTests.TEST_FUNCTIONS.register("kobold_emerge", () -> KoboldGameTests::emerge);
    // was der Kobold beim ersten Mal falsch machte, darf keinem Wesen passieren: Ereignisse, die der Client vorher abfängt
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EVENTS =
            ModGameTests.TEST_FUNCTIONS.register("entity_events_safe", () -> KoboldGameTests::events);

    private KoboldGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(TORCH, ORE, PICKPOCKET, WATCH, LOOT, GETAWAY, CAUGHT, EMERGE, EVENTS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 700, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Testspieler im Überlebensmodus (der Testspieler von Minecraft ist immer im Kreativmodus – den bestiehlt er nicht). */
    private static ServerPlayer player(GameTestHelper helper, String name, Vec3 at, float yaw) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.teleportTo(player.level(), at.x, at.y, at.z, java.util.Set.of(), yaw, 0.0f, true);
        player.setHealth(player.getMaxHealth());
        player.getInventory().clearContent();
        player.level().getChunkSource().move(player);
        return player;
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static Kobold kobold(GameTestHelper helper, BlockPos rel) {
        ServerLevel level = helper.getLevel();
        Kobold kobold = Legends.KOBOLD.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        BlockPos at = helper.absolutePos(rel);
        kobold.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        kobold.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.SPAWN_ITEM_USE, null);
        level.addFreshEntity(kobold);
        return kobold;
    }

    /** Eine Mauer rings um die Arena (zwei Blöcke hoch), damit niemand davonläuft. */
    private static void walls(GameTestHelper helper) {
        for (int i = 0; i <= 8; i++) {
            for (int y = 1; y <= 2; y++) {
                helper.setBlock(new BlockPos(i, y, 0), Blocks.STONE);
                helper.setBlock(new BlockPos(i, y, 8), Blocks.STONE);
                helper.setBlock(new BlockPos(0, y, i), Blocks.STONE);
                helper.setBlock(new BlockPos(8, y, i), Blocks.STONE);
            }
        }
    }

    private static int count(ItemStack[] stacks, Item item) {
        int n = 0;
        for (ItemStack stack : stacks) {
            if (stack.is(item)) {
                n += stack.getCount();
            }
        }
        return n;
    }

    private static int sack(Kobold kobold, Item item) {
        return count(kobold.sack().getItems().toArray(new ItemStack[0]), item);
    }

    private static int pocket(ServerPlayer player, Item item) {
        int n = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) {
                n += stack.getCount();
            }
        }
        return n;
    }

    // =====================================================================================
    // Fackeln und Erz
    // =====================================================================================

    /** Die Fackel auf dem Boden holt er sich (und trägt sie in der Hand); die hoch oben auf dem Pfeiler erreicht er nicht. */
    private static void torch(GameTestHelper helper) {
        walls(helper);
        helper.setBlock(new BlockPos(6, 1, 3), Blocks.TORCH);
        for (int y = 1; y <= 3; y++) {
            helper.setBlock(new BlockPos(6, y, 6), Blocks.STONE);
        }
        helper.setBlock(new BlockPos(6, 4, 6), Blocks.SOUL_TORCH);
        Kobold kobold = kobold(helper, new BlockPos(2, 1, 4));
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(6, 1, 3));
            helper.assertTrue(sack(kobold, Items.TORCH) == 1, "Die Fackel steckt nicht in seinem Sack");
            helper.assertTrue(kobold.torchKind() == Kobold.TORCH_FIRE, "Er trägt die gestohlene Fackel nicht in der Hand");
            helper.assertBlockPresent(Blocks.SOUL_TORCH, new BlockPos(6, 4, 6));
            helper.assertTrue(kobold.isAlive() && kobold.requiresCustomPersistence(), "Mit Beute würde er verschwinden");
            kobold.discard();
        });
    }

    /** Offenliegendes Erz schlägt er heraus: Eisenerz wird Stein, Tiefenschiefer-Eisenerz Tiefenschiefer, das rohe Eisen ist im Sack. */
    private static void ore(GameTestHelper helper) {
        walls(helper);
        helper.setBlock(new BlockPos(6, 1, 3), Blocks.IRON_ORE);
        helper.setBlock(new BlockPos(6, 1, 6), Blocks.DEEPSLATE_IRON_ORE);
        Kobold kobold = kobold(helper, new BlockPos(2, 1, 4));
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(6, 1, 3));
            helper.assertBlockPresent(Blocks.DEEPSLATE, new BlockPos(6, 1, 6));
            helper.assertTrue(sack(kobold, Items.RAW_IRON) >= 2, "Das rohe Eisen steckt nicht in seinem Sack: " + kobold.sack());
            helper.assertTrue(!kobold.isDigging(), "Er gräbt weiter, obwohl das Erz heraus ist");
            kobold.discard();
        });
    }

    // =====================================================================================
    // Taschendiebstahl
    // =====================================================================================

    /**
     * Wer ihm den Rücken zukehrt, dem schleicht er nach (geduckt, lautlos) und greift ihm in die Tasche – zwickt ihn dabei um genau ein
     * halbes Herz, durch jede Rüstung – dann rennt er davon.
     */
    private static void pickpocket(GameTestHelper helper) {
        walls(helper);
        ServerPlayer player = player(helper, "test-kobold-pocket", helper.absoluteVec(new Vec3(6.5, 1, 4.5)), -90.0f);
        player.getInventory().setItem(0, new ItemStack(Items.TORCH, 16));
        // seit 1.0 Beta 9: Er zwickt dabei, immer ein halbes Herz – auch durch Diamant (satt, aber ohne Heilung: so zählt nur das Zwicken)
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        player.getFoodData().setFoodLevel(17);
        player.getFoodData().setSaturation(0.0f);
        float health = player.getHealth();
        Kobold kobold = kobold(helper, new BlockPos(2, 1, 4));
        helper.assertTrue(!kobold.isWatchedBy(player), "Er gilt als gesehen, obwohl der Spieler wegschaut");
        boolean[] sneaked = {false};
        helper.onEachTick(() -> sneaked[0] |= kobold.isProwling() && kobold.getDeltaMovement().horizontalDistanceSqr() > 1.0e-4);
        helper.succeedWhen(() -> {
            int left = pocket(player, Items.TORCH);
            helper.assertTrue(left < 16, "Er greift dem Spieler nicht in die Tasche");
            helper.assertTrue(left >= 10 && sack(kobold, Items.TORCH) == 16 - left,
                    "Er stiehlt zu viel oder es landet nicht in seinem Sack: " + left + " / " + kobold.sack());
            helper.assertTrue(kobold.shuns(player), "Nach dem Diebstahl läuft er nicht davon");
            helper.assertTrue(sneaked[0], "Er schleicht sich nicht an");
            helper.assertTrue(Math.abs(player.getHealth() - (health - Kobold.PINCH)) < 0.01f,
                    "Er zwickt nicht um ein halbes Herz: " + health + " → " + player.getHealth());
            var source = player.getLastDamageSource();
            helper.assertTrue(source != null && source.is(io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes.KOBOLD_PINCH)
                    && source.getEntity() == kobold, "Das Zwicken kommt nicht vom Kobold: " + source);
            kobold.discard();
            leave(player);
        });
    }

    /** Solange der Spieler ihn ansieht, stiehlt er nicht („Ochs am Berg“); kaum schaut er weg, greift der Kobold zu. */
    private static void watch(GameTestHelper helper) {
        walls(helper);
        ServerPlayer player = player(helper, "test-kobold-watch", helper.absoluteVec(new Vec3(6.5, 1, 4.5)), 90.0f);
        player.getInventory().setItem(0, new ItemStack(Items.RAW_GOLD, 8));
        Kobold kobold = kobold(helper, new BlockPos(2, 1, 4));
        helper.assertTrue(kobold.isWatchedBy(player), "Er gilt nicht als gesehen, obwohl der Spieler zu ihm hinschaut");
        helper.startSequence().thenIdle(120).thenExecute(() -> {
            helper.assertTrue(pocket(player, Items.RAW_GOLD) == 8, "Er stiehlt, obwohl der Spieler ihn ansieht");
            player.setYRot(-90.0f);
            player.setYHeadRot(-90.0f);
        }).thenWaitUntil(() -> helper.assertTrue(pocket(player, Items.RAW_GOLD) < 8, "Er stiehlt nicht, als der Spieler wegschaut"))
                .thenExecute(() -> {
                    helper.assertTrue(sack(kobold, Items.RAW_GOLD) == 8 - pocket(player, Items.RAW_GOLD), "Das Gold ist nicht in seinem Sack");
                    kobold.discard();
                    leave(player);
                }).thenSucceed();
    }

    // =====================================================================================
    // Beute
    // =====================================================================================

    /** Stirbt er, fällt alles aus seinem Sack; ohne Beute darf er verschwinden, mit Beute nicht. */
    private static void loot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Kobold kobold = kobold(helper, new BlockPos(4, 1, 4));
        kobold.setNoAi(true);
        helper.assertTrue(!kobold.requiresCustomPersistence(), "Ohne Beute verschwindet er nie");
        kobold.stash(new ItemStack(Items.TORCH, 5));
        kobold.stash(new ItemStack(Items.RAW_COPPER, 3));
        helper.assertTrue(kobold.lootCount() == 8 && kobold.torchKind() == Kobold.TORCH_FIRE, "Der Sack zählt falsch: " + kobold.lootCount());
        helper.assertTrue(kobold.requiresCustomPersistence(), "Mit Beute verschwindet er");
        AABB around = new AABB(helper.absolutePos(new BlockPos(4, 1, 4))).inflate(3.0);
        kobold.kill(level);
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, around);
        ItemStack[] stacks = drops.stream().map(ItemEntity::getItem).toArray(ItemStack[]::new);
        helper.assertTrue(count(stacks, Items.TORCH) == 5 && count(stacks, Items.RAW_COPPER) == 3,
                "Aus seinem Sack fällt nicht alles heraus: " + drops.stream().map(e -> e.getItem().toString()).toList());
        drops.forEach(net.minecraft.world.entity.Entity::discard);
        helper.succeed();
    }

    // =====================================================================================
    // Eingraben und Auftauchen (1.0 Beta 9)
    // =====================================================================================

    /** Zwanzig Sekunden nach dem Diebstahl gräbt er sich ein – und ist mit der Beute fort: nichts fällt heraus. */
    private static void getaway(GameTestHelper helper) {
        walls(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, "test-kobold-getaway", helper.absoluteVec(new Vec3(6.5, 1, 4.5)), -90.0f);
        player.getInventory().setItem(0, new ItemStack(Items.TORCH, 16));
        Kobold kobold = kobold(helper, new BlockPos(5, 1, 4));
        kobold.rob(level, player);
        int stolen = 16 - pocket(player, Items.TORCH);
        helper.assertTrue(stolen > 0 && sack(kobold, Items.TORCH) == stolen, "Er stiehlt nicht: " + stolen);
        helper.assertTrue(kobold.escaping() && kobold.getawayTicks() == Kobold.GETAWAY_TICKS, "Die Zeit bis zum Eingraben läuft nicht");
        helper.assertTrue(kobold.shuns(player), "Mit Beute läuft er nicht davon");
        AABB arena = new AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(9, 4, 9).inflate(2.0);
        helper.startSequence().thenIdle(300).thenExecute(() -> {
            helper.assertTrue(kobold.isAlive() && !kobold.isBurying(), "Er gräbt sich zu früh ein");
            helper.assertTrue(kobold.getawayTicks() > 0 && kobold.getawayTicks() <= 110, "Die Zeit läuft falsch: " + kobold.getawayTicks());
        }).thenWaitUntil(() -> helper.assertTrue(kobold.isRemoved(), "Er gräbt sich nicht ein"))
                .thenExecute(() -> {
                    helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, arena, e -> e.getItem().is(Items.TORCH)).isEmpty(),
                            "Die Beute ist nicht fort – es fällt etwas heraus");
                    helper.assertTrue(pocket(player, Items.TORCH) == 16 - stolen, "Die Fackeln sind wieder da");
                    leave(player);
                }).thenSucceed();
    }

    /** Wer ihn erwischt, während er sich eingräbt, bekommt die Beute zurück. */
    private static void caught(GameTestHelper helper) {
        walls(helper);
        ServerLevel level = helper.getLevel();
        Kobold kobold = kobold(helper, new BlockPos(4, 1, 4));
        kobold.stash(new ItemStack(Items.TORCH, 4));
        kobold.takeTorch(level, helper.absolutePos(new BlockPos(1, 5, 1)), Blocks.TORCH.defaultBlockState());
        helper.assertTrue(kobold.escaping(), "Nach dem Diebstahl läuft die Zeit nicht");
        AABB arena = new AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(9, 4, 9).inflate(2.0);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(kobold.isBurying(), "Er gräbt sich nicht ein"))
                .thenExecute(() -> {
                    kobold.kill(level);
                    List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, arena, e -> e.getItem().is(Items.TORCH));
                    ItemStack[] stacks = drops.stream().map(ItemEntity::getItem).toArray(ItemStack[]::new);
                    helper.assertTrue(count(stacks, Items.TORCH) == 5, "Die Beute fällt nicht heraus: " + count(stacks, Items.TORCH));
                    drops.forEach(net.minecraft.world.entity.Entity::discard);
                }).thenSucceed();
    }

    /**
     * Kein eigenes Wesen meldet dem Client ein Ereignis, das der schon vorher selbst behandelt – 21 (Wächterstrahl), 35 (Totem) und 63
     * (Schnüffler): Der Client nimmt dann ein anderes Wesen an, und die Verbindung bricht ab. Geprüft werden die Konstanten
     * {@code static final byte} aller eigenen Wesen (bis hinauf zur ersten Klasse des Spiels).
     */
    private static void events(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        java.util.Set<Byte> reserved = java.util.Set.of((byte) 21, (byte) 35, (byte) 63);
        java.util.Set<Class<?>> seen = new java.util.HashSet<>();
        List<String> problems = new java.util.ArrayList<>();
        int checked = 0;
        for (var type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
            Identifier id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (!id.getNamespace().equals(KingdomsAtWar.MODID)) {
                continue;
            }
            net.minecraft.world.entity.Entity entity = type.create(level, EntitySpawnReason.LOAD);
            if (entity == null) {
                continue;
            }
            for (Class<?> c = entity.getClass(); c != null && c.getName().startsWith("io.github.sirschrolli."); c = c.getSuperclass()) {
                if (!seen.add(c)) {
                    continue;
                }
                checked++;
                for (java.lang.reflect.Field field : c.getDeclaredFields()) {
                    int mod = field.getModifiers();
                    if (field.getType() != byte.class || !java.lang.reflect.Modifier.isStatic(mod) || !java.lang.reflect.Modifier.isFinal(mod)) {
                        continue;
                    }
                    try {
                        field.setAccessible(true);
                        byte value = field.getByte(null);
                        if (reserved.contains(value)) {
                            problems.add(c.getSimpleName() + "." + field.getName() + " = " + value);
                        }
                    } catch (ReflectiveOperationException | RuntimeException e) {
                        problems.add(c.getSimpleName() + "." + field.getName() + ": " + e);
                    }
                }
            }
            entity.discard();
        }
        helper.assertTrue(checked > 50, "Zu wenige Wesen geprüft: " + checked);
        helper.assertTrue(problems.isEmpty(), "Ereignisse, die der Client abfängt: " + problems);
        helper.succeed();
    }

    /**
     * Unter Tage, in einem Gang aus Stein (auch hell erleuchtet): Der Spieler gilt als unter Tage; hinter ihm findet sich ein Fleck, den
     * er nicht sieht, vor ihm keiner; dort wühlt sich ein Kobold aus dem Boden – und ist danach ganz heraus. Ist schon einer da, kommt
     * kein zweiter.
     */
    private static void emerge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.HARD, true);
        // ein geschlossener Gang (x 1 bis 7, z 4, zwei Blöcke hoch) in einem Block aus Stein, darin Fackeln wie in einem Stollen
        for (int x = 0; x <= 8; x++) {
            for (int z = 2; z <= 6; z++) {
                for (int y = 0; y <= 4; y++) {
                    boolean corridor = x >= 1 && x <= 7 && z == 4 && (y == 1 || y == 2);
                    helper.setBlock(new BlockPos(x, y, z), corridor ? Blocks.AIR : Blocks.STONE);
                }
            }
        }
        helper.setBlock(new BlockPos(3, 1, 4), Blocks.TORCH);
        ServerPlayer player = player(helper, "test-kobold-emerge", helper.absoluteVec(new Vec3(1.5, 1, 4.5)), 90.0f);
        // das Himmelslicht rechnet das Spiel nebenher nach: erst wenn es im Gang dunkel ist, gilt er als unter Tage
        BlockPos dark = helper.absolutePos(new BlockPos(6, 1, 4));
        helper.startSequence().thenIdle(20).thenWaitUntil(() -> helper.assertTrue(
                level.getBrightness(net.minecraft.world.level.LightLayer.SKY, dark) == 0, "Im Gang ist es noch hell")).thenExecute(() -> {
            BlockPos column = helper.absolutePos(new BlockPos(6, 1, 4));
            BlockPos spot = io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.KoboldBurrows.floor(level, column);
            helper.assertTrue(column.equals(spot), "Im Gang findet sich kein Fleck: " + spot + " statt " + column);
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.KoboldBurrows.floor(level,
                    helper.absolutePos(new BlockPos(6, 1, 2))) == null, "Im Fels findet sich ein Fleck");
            // die Testwelt lässt keine Wesen erscheinen – für diese Prüfung schon
            var rules = level.getGameRules();
            var mobs = net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS;
            var monsters = net.minecraft.world.level.gamerules.GameRules.SPAWN_MONSTERS;
            boolean spawning = rules.get(mobs);
            boolean spawningMonsters = rules.get(monsters);
            rules.set(mobs, true, level.getServer());
            rules.set(monsters, true, level.getServer());
            boolean underground;
            boolean withoutMonsters;
            try {
                underground = io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.KoboldBurrows.underground(player);
                // ohne Monster (Spielregel) taucht auch kein Kobold auf
                rules.set(monsters, false, level.getServer());
                withoutMonsters = io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.KoboldBurrows.underground(player);
            } finally {
                rules.set(mobs, spawning, level.getServer());
                rules.set(monsters, spawningMonsters, level.getServer());
            }
            helper.assertFalse(withoutMonsters, "Ohne Monster gilt der Spieler trotzdem als unter Tage");
            helper.assertTrue(column.getY() > 56 || underground, "Im Gang gilt der Spieler nicht als unter Tage (Höhe " + column.getY()
                    + ", Himmelslicht " + level.getBrightness(net.minecraft.world.level.LightLayer.SKY, BlockPos.containing(player.getEyePosition()))
                    + ", " + level.getDifficulty() + ", " + player.gameMode() + ")");
            helper.assertTrue(!io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.KoboldBurrows.seen(player, column),
                    "Der Fleck hinter dem Spieler gilt als gesehen");
            player.setYRot(-90.0f);
            player.setYHeadRot(-90.0f);
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.KoboldBurrows.seen(player, column),
                    "Der Fleck vor dem Spieler gilt nicht als gesehen");
            Kobold kobold = io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.KoboldBurrows.spawnAt(level, column, 90.0f);
            helper.assertTrue(kobold.isAlive() && kobold.isBurrowing() && !kobold.isBurying(), "Er taucht nicht auf");
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.KoboldBurrows.emerge(player, 8.0) == null,
                    "Es taucht ein zweiter auf, obwohl schon einer da ist");
        }).thenIdle(Kobold.EMERGE_TICKS + 5).thenExecute(() -> {
            List<Kobold> kobolds = level.getEntitiesOfClass(Kobold.class, new AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(9, 4, 9));
            helper.assertTrue(kobolds.size() == 1, "Es ist nicht genau ein Kobold da: " + kobolds.size());
            helper.assertTrue(!kobolds.get(0).isBurrowing(), "Er steckt noch im Boden");
            kobolds.forEach(net.minecraft.world.entity.Entity::discard);
            leave(player);
        }).thenSucceed();
    }
}
