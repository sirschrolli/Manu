package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.pigeon.CarrierPigeon;
import io.github.sirschrolli.kingdomsatwar.entity.creature.pigeon.PigeonPost;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jspecify.annotations.Nullable;

/**
 * Die Brieftaube (3.4.9): Mit Körnern zähmt man sie (geduckt – aufrecht flattert sie auf). Zahm trägt sie Briefe und Bündel zu
 * Mitspielern: Sie fliegt davon, kommt beim Empfänger an, gibt ihm die Post und fliegt heim; ist er nicht da, bringt sie die Post
 * nach einer Weile zurück. Unterwegs ist sie unverwundbar und wird nicht gespeichert. Sie lebt auf den Ebenen und Bergwiesen.
 */
final class PigeonGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAME =
            ModGameTests.TEST_FUNCTIONS.register("pigeon_tame", () -> PigeonGameTests::tame);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MAIL =
            ModGameTests.TEST_FUNCTIONS.register("pigeon_mail", () -> PigeonGameTests::mail);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DELIVER =
            ModGameTests.TEST_FUNCTIONS.register("pigeon_deliver", () -> PigeonGameTests::deliver);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RETURN =
            ModGameTests.TEST_FUNCTIONS.register("pigeon_return", () -> PigeonGameTests::comeBack);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLAINS =
            ModGameTests.TEST_FUNCTIONS.register("pigeon_plains", () -> PigeonGameTests::plains);

    private PigeonGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(TAME, MAIL, PLAINS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        for (var test : List.of(DELIVER, RETURN)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 1400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(GameTestHelper helper, String name, Vec3 at) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.teleportTo(player.level(), at.x, at.y, at.z, java.util.Set.of(), 0.0f, 0.0f, true);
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

    private static CarrierPigeon pigeon(GameTestHelper helper, Vec3 rel) {
        ServerLevel level = helper.getLevel();
        CarrierPigeon pigeon = Legends.CARRIER_PIGEON.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        Vec3 at = helper.absoluteVec(rel);
        pigeon.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        pigeon.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), EntitySpawnReason.SPAWN_ITEM_USE, null);
        pigeon.setPersistenceRequired();
        level.addFreshEntity(pigeon);
        return pigeon;
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static PigeonPost.@Nullable Flight flight(ServerLevel level, int id) {
        return PigeonPost.of(level.getServer()).get(id);
    }

    /** Die Reise ist sofort an der Reihe (statt erst nach dem langen Flug). */
    private static void hurry(ServerLevel level, int id) {
        PigeonPost post = PigeonPost.of(level.getServer());
        PigeonPost.Flight f = post.get(id);
        if (f != null) {
            post.put(f.withDue(level.getGameTime()));
            post.save(level.getServer());
            PigeonPost.tick(level);
        }
    }

    /** Wie {@link #hurry}, und die Taube hat die Geduld verloren (sie sucht den Empfänger nicht länger). */
    private static void giveUp(ServerLevel level, int id) {
        PigeonPost post = PigeonPost.of(level.getServer());
        PigeonPost.Flight f = post.get(id);
        if (f != null) {
            long now = level.getGameTime();
            post.put(new PigeonPost.Flight(f.id(), f.owner(), f.ownerName(), f.recipient(), f.recipientName(), f.variant(), f.name(), f.cargo(),
                    f.stage(), now, now, f.fromX(), f.fromZ(), java.util.Optional.empty()));
            post.save(level.getServer());
            PigeonPost.tick(level);
        }
    }

    private static @Nullable CarrierPigeon carrier(ServerLevel level, PigeonPost.@Nullable Flight f) {
        Entity e = f == null || f.carrier().isEmpty() ? null : level.getEntity(f.carrier().get());
        return e instanceof CarrierPigeon pigeon ? pigeon : null;
    }

    private static boolean holds(ServerPlayer player, net.minecraft.world.item.Item item) {
        return player.getInventory().contains(stack -> stack.is(item));
    }

    // =====================================================================================
    // Tests
    // =====================================================================================

    /**
     * Mit Körnern zähmt man sie: aufrecht flattert sie auf (die Körner bleiben in der Hand), geduckt frisst sie und nimmt den Spender bald
     * als Herrn an – mit mehr Leben, Fußring, und sie setzt sich (Erfolg „Gurr!“). Brot ist kein Taubenfutter.
     */
    private static void tame(GameTestHelper helper) {
        CarrierPigeon pigeon = pigeon(helper, new Vec3(4.5, 1, 5.5));
        pigeon.setNoAi(true);
        ServerPlayer player = player(helper, "test-pigeon-tame", helper.absoluteVec(new Vec3(4.5, 1, 3.5)));
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            helper.assertTrue(!pigeon.isTame(), "Wild schon zahm");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 4));
            pigeon.mobInteract(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getMainHandItem().getCount() == 4 && !pigeon.isTame(), "Brot zähmt sie");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT_SEEDS, 4));
            pigeon.mobInteract(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getMainHandItem().getCount() == 4, "Aufrecht frisst sie doch aus der Hand");
            helper.assertTrue(pigeon.isFlying(), "Aufrecht flattert sie nicht auf");
            pigeon.land();
            player.setShiftKeyDown(true);
            int tries = 0;
            while (!pigeon.isTame() && tries++ < 60) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT_SEEDS, 4));
                pigeon.mobInteract(player, InteractionHand.MAIN_HAND);
                helper.assertTrue(player.getMainHandItem().getCount() == 3, "Geduckt frisst sie nicht aus der Hand");
            }
            helper.assertTrue(pigeon.isTame() && pigeon.isOwnedBy(player), "Nach " + tries + " Handvoll Körnern nicht zahm");
            helper.assertTrue(done(player, "adventure/carrier_pigeon"), "Kein Erfolg „Gurr!“");
            helper.assertTrue(pigeon.getAttributeBaseValue(Attributes.MAX_HEALTH) == 10.0, "Zahm nicht kräftiger");
            helper.assertTrue(pigeon.isOrderedToSit(), "Frisch gezähmt bleibt sie nicht sitzen");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            pigeon.mobInteract(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(!pigeon.isOrderedToSit(), "Sie steht nicht auf");
            helper.assertTrue(!pigeon.wantsToAttack(player, player), "Eine Taube greift an");
            leave(player);
            pigeon.discard();
        }).thenSucceed();
    }

    /**
     * Was sie trägt: Papier, Bücher und Karten im Briefröhrchen, Bündel im Beutel – sonst nichts. Der Flug dauert je nach Weg gut einen
     * Block je Takt, wenigstens fünf Sekunden und höchstens fünf Minuten.
     */
    private static void mail(GameTestHelper helper) {
        for (var item : List.of(Items.PAPER, Items.WRITABLE_BOOK, Items.WRITTEN_BOOK, Items.FILLED_MAP)) {
            ItemStack stack = new ItemStack(item);
            helper.assertTrue(PigeonPost.isMail(stack), item + " ist keine Post");
            helper.assertTrue(PigeonPost.kindOf(stack) == CarrierPigeon.CARGO_LETTER, item + " kommt nicht ins Röhrchen");
        }
        for (var item : List.of(Items.BUNDLE, Items.DYED_BUNDLE.red())) {
            ItemStack stack = new ItemStack(item);
            helper.assertTrue(PigeonPost.isMail(stack), item + " ist keine Post");
            helper.assertTrue(PigeonPost.kindOf(stack) == CarrierPigeon.CARGO_PACKAGE, item + " kommt nicht in den Beutel");
        }
        for (var item : List.of(Items.DIAMOND, Items.DIRT, Items.BOOK, Items.MAP)) {
            helper.assertTrue(!PigeonPost.isMail(new ItemStack(item)), item + " ist Post");
        }
        helper.assertTrue(!PigeonPost.isMail(ItemStack.EMPTY), "Nichts ist Post");
        helper.assertTrue(PigeonPost.travel(0.0) == PigeonPost.MIN_TRAVEL && PigeonPost.travel(50.0) == PigeonPost.MIN_TRAVEL, "Zu schnell");
        helper.assertTrue(PigeonPost.travel(1100.0) == 1000, "Falsche Flugzeit: " + PigeonPost.travel(1100.0));
        helper.assertTrue(PigeonPost.travel(1.0e6) == PigeonPost.MAX_TRAVEL, "Zu lange unterwegs");
        helper.succeed();
    }

    /**
     * Die Post kommt an: Der Herr schickt sie mit einem Buch los (es verschwindet aus der Hand, Erfolg „Flieg, kleine Taube!“); sie trägt
     * das Röhrchen, ist unverwundbar und wird nicht gespeichert, steigt auf und ist fort. Ist der Flug vorbei, flattert sie beim Empfänger
     * heran und gibt ihm das Buch (Erfolg „Post für dich!“), fliegt heim und kommt bei ihrem Herrn wieder an – eine gewöhnliche Taube.
     */
    private static void deliver(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer sender = player(helper, "test-pigeon-sender", helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
        ServerPlayer recipient = player(helper, "test-pigeon-recipient", helper.absoluteVec(new Vec3(7.5, 1, 7.5)));
        CarrierPigeon pigeon = pigeon(helper, new Vec3(2.5, 1, 2.5));
        int[] id = {-1};
        int variant = pigeon.getVariant();
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            pigeon.tame(sender);
            pigeon.setOrderedToSit(false);
            sender.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WRITABLE_BOOK));
            helper.assertTrue(PigeonPost.send(sender, pigeon, InteractionHand.MAIN_HAND, recipient.getUUID()), "Die Taube fliegt nicht los");
            helper.assertTrue(sender.getMainHandItem().isEmpty(), "Das Buch bleibt in der Hand");
            helper.assertTrue(pigeon.errand() == CarrierPigeon.Errand.DEPART, "Sie fliegt nicht ab");
            helper.assertTrue(pigeon.cargoKind() == CarrierPigeon.CARGO_LETTER, "Kein Briefröhrchen am Bein");
            helper.assertTrue(!pigeon.shouldBeSaved(), "Unterwegs wird sie gespeichert");
            float health = pigeon.getHealth();
            pigeon.hurtServer(level, level.damageSources().generic(), 4.0f);
            helper.assertTrue(pigeon.getHealth() == health, "Unterwegs nimmt sie Schaden");
            id[0] = pigeon.flight();
            PigeonPost.Flight f = flight(level, id[0]);
            helper.assertTrue(f != null && f.stage() == PigeonPost.OUTBOUND && f.cargo().is(Items.WRITABLE_BOOK), "Keine Reise in der Taubenpost");
            helper.assertTrue(f.recipient().equals(recipient.getUUID()) && f.owner().equals(sender.getUUID()), "Falscher Absender oder Empfänger");
            helper.assertTrue(done(sender, "adventure/pigeon_send"), "Kein Erfolg „Flieg, kleine Taube!“");
            helper.assertTrue(PigeonPost.recipients(sender).stream().anyMatch(r -> r.id().equals(recipient.getUUID())), "Der Empfänger fehlt in der Liste");
            helper.assertTrue(PigeonPost.recipients(sender).stream().noneMatch(r -> r.id().equals(sender.getUUID())), "Man kann sich selbst schreiben");
        }).thenWaitUntil(() -> helper.assertTrue(pigeon.isRemoved(), "Sie fliegt nicht davon"))
                .thenExecute(() -> hurry(level, id[0]))
                .thenWaitUntil(() -> {
                    CarrierPigeon c = carrier(level, flight(level, id[0]));
                    helper.assertTrue(c != null, "Sie fliegt nicht beim Empfänger ein");
                    helper.assertTrue(c.cargoKind() == CarrierPigeon.CARGO_LETTER && c.isOwnedBy(sender) && c.getVariant() == variant,
                            "Eine andere Taube kommt an");
                })
                .thenWaitUntil(() -> helper.assertTrue(holds(recipient, Items.WRITABLE_BOOK), "Die Post kommt nicht an"))
                .thenExecute(() -> {
                    PigeonPost.Flight f = flight(level, id[0]);
                    helper.assertTrue(f != null && f.stage() == PigeonPost.HOMEWARD && f.cargo().isEmpty(), "Sie fliegt nicht leer heim");
                    helper.assertTrue(done(recipient, "adventure/pigeon_receive"), "Kein Erfolg „Post für dich!“");
                    helper.assertTrue(!holds(sender, Items.WRITABLE_BOOK), "Der Absender hat das Buch noch");
                })
                .thenWaitUntil(() -> helper.assertTrue(level.getEntitiesOfClass(CarrierPigeon.class, new AABB(recipient.blockPosition()).inflate(40.0),
                        p -> p.isOwnedBy(sender)).isEmpty(), "Sie fliegt nicht heim"))
                .thenExecute(() -> hurry(level, id[0]))
                .thenWaitUntil(() -> helper.assertTrue(flight(level, id[0]) == null, "Sie kommt nicht heim"))
                .thenExecute(() -> {
                    List<CarrierPigeon> home = level.getEntitiesOfClass(CarrierPigeon.class, new AABB(sender.blockPosition()).inflate(8.0),
                            p -> p.isOwnedBy(sender));
                    helper.assertTrue(home.size() == 1, "Keine Taube bei ihrem Herrn: " + home.size());
                    CarrierPigeon back = home.getFirst();
                    helper.assertTrue(!back.onErrand() && back.shouldBeSaved() && back.cargoKind() == CarrierPigeon.CARGO_NONE,
                            "Daheim ist sie keine gewöhnliche Taube");
                    helper.assertTrue(back.getVariant() == variant, "Daheim hat sie eine andere Farbe");
                    back.discard();
                    leave(sender);
                    leave(recipient);
                }).thenSucceed();
    }

    /**
     * Niemand da: Der Empfänger geht, bevor die Taube ankommt – sie wartet, und hat sie die Geduld verloren, bringt sie die Post zurück
     * (der Absender bekommt sein Bündel wieder).
     */
    private static void comeBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer sender = player(helper, "test-pigeon-back", helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
        ServerPlayer recipient = player(helper, "test-pigeon-away", helper.absoluteVec(new Vec3(7.5, 1, 7.5)));
        CarrierPigeon pigeon = pigeon(helper, new Vec3(2.5, 1, 2.5));
        int[] id = {-1};
        UUID away = recipient.getUUID();
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            pigeon.tame(sender);
            pigeon.setOrderedToSit(false);
            sender.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUNDLE));
            helper.assertTrue(PigeonPost.send(sender, pigeon, InteractionHand.MAIN_HAND, away), "Die Taube fliegt nicht los");
            helper.assertTrue(pigeon.cargoKind() == CarrierPigeon.CARGO_PACKAGE, "Kein Beutel am Bein");
            id[0] = pigeon.flight();
            leave(recipient);
        }).thenWaitUntil(() -> helper.assertTrue(pigeon.isRemoved(), "Sie fliegt nicht davon"))
                .thenExecute(() -> {
                    hurry(level, id[0]);
                    PigeonPost.Flight f = flight(level, id[0]);
                    helper.assertTrue(f != null && f.stage() == PigeonPost.OUTBOUND && f.due() > level.getGameTime(),
                            "Sie wartet nicht auf den Empfänger");
                    giveUp(level, id[0]);
                })
                .thenWaitUntil(() -> {
                    PigeonPost.Flight f = flight(level, id[0]);
                    helper.assertTrue(f != null && (f.stage() == PigeonPost.HOMEWARD || f.stage() == PigeonPost.HOMECOMING), "Sie kehrt nicht um");
                    helper.assertTrue(f.cargo().is(Items.BUNDLE), "Das Bündel ist fort");
                })
                .thenExecute(() -> hurry(level, id[0]))
                .thenWaitUntil(() -> helper.assertTrue(holds(sender, Items.BUNDLE), "Das Bündel kommt nicht zurück"))
                .thenExecute(() -> {
                    helper.assertTrue(flight(level, id[0]) == null, "Die Reise bleibt in der Taubenpost");
                    for (CarrierPigeon p : level.getEntitiesOfClass(CarrierPigeon.class, new AABB(sender.blockPosition()).inflate(20.0),
                            p -> p.isOwnedBy(sender))) {
                        p.discard();
                    }
                    leave(sender);
                }).thenSucceed();
    }

    /** Auf den Ebenen und Bergwiesen lebt sie (als Kreatur), nicht in der Taiga; jedes Mal eine der drei Färbungen. */
    private static void plains(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(Legends.CARRIER_PIGEON.get().getCategory() == MobCategory.CREATURE, "Falsche Gruppe");
        for (ResourceKey<Biome> key : List.of(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW)) {
            Biome biome = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key).value();
            MobSpawnSettings spawns = biome.getAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY);
            helper.assertTrue(spawns.getMobsToSpawn(MobCategory.CREATURE).unwrap().stream()
                    .anyMatch(entry -> entry.value().type() == Legends.CARRIER_PIGEON.get()), key.identifier() + " ohne Brieftauben");
        }
        Biome taiga = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.TAIGA).value();
        helper.assertTrue(taiga.getAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY)
                .getMobsToSpawn(MobCategory.CREATURE).unwrap().stream().noneMatch(entry -> entry.value().type() == Legends.CARRIER_PIGEON.get()),
                "Brieftauben in der Taiga");
        CarrierPigeon pigeon = pigeon(helper, new Vec3(4.5, 1, 4.5));
        pigeon.setNoAi(true);
        helper.assertTrue(pigeon.getVariant() >= 0 && pigeon.getVariant() < CarrierPigeon.VARIANTS, "Unbekannte Färbung");
        helper.assertTrue(!pigeon.onErrand() && pigeon.flight() == -1 && pigeon.cargoKind() == CarrierPigeon.CARGO_NONE, "Wild schon unterwegs");
        helper.assertTrue(Legends.CARRIER_PIGEON_SPAWN_EGG.get() != null, "Kein Spawn-Ei");
        pigeon.discard();
        helper.succeed();
    }
}
