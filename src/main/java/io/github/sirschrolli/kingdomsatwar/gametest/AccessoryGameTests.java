package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessoryMenu;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.backpack.BackpackContainer;
import io.github.sirschrolli.kingdomsatwar.backpack.BackpackMenu;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.Backpacks;
import io.github.sirschrolli.kingdomsatwar.registry.FlameGear;
import io.github.sirschrolli.kingdomsatwar.registry.SeaGear;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Zubehörs (2.0): Werte und Kombinationen (gleiche Teile wirken einmal), das Fenster (passende Plätze, Umschalt-Klick,
 * Anlegen per Rechtsklick mit Tauschen), Sonderwirkungen (Feuerschutz, Lebensraub, Dornen, Nachtsicht, Heilung, Magnet), der
 * Tod (alles fällt zu Boden), Speichern und Verschicken (ohne den Inhalt des Rucksacks), der getragene Rucksack und die Rezepte.
 */
final class AccessoryGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();

    static {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("accessory_stats", () -> AccessoryGameTests::stats));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("accessory_menu", () -> AccessoryGameTests::menu));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("accessory_effects", () -> AccessoryGameTests::effects));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("accessory_death", () -> AccessoryGameTests::death));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("accessory_backpack", () -> AccessoryGameTests::backpack));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("accessory_recipes", () -> AccessoryGameTests::recipes));
    }

    private AccessoryGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static ItemStack piece(Accessory accessory) {
        return new ItemStack(AccessoryItems.get(accessory));
    }

    private static double modifier(ServerPlayer player, Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, AccessoryStat stat) {
        AttributeModifier modifier = player.getAttribute(attribute).getModifier(stat.modifierId());
        return modifier == null ? 0.0 : modifier.amount();
    }

    /** Ein Spieler für den Test – am Ende wieder abmelden. */
    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.connection.markClientLoaded();   // sonst ist der Spieler unverwundbar
        BlockPos at = helper.absolutePos(new BlockPos(2, 2, 2));
        player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);   // in die Testfläche (sonst steht er bei 0, 0, 0)
        return player;
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    private static void stats(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            // Stärke + Leben + Chaos: Schaden 1,5 + 2, zwei Herzen mehr, drei Rüstung weniger
            Worn worn = Worn.EMPTY.with(3, piece(Accessory.STRENGTH_RING)).with(4, piece(Accessory.LIFE_RING))
                    .with(1, piece(Accessory.CHAOS_AMULET));
            WornAccessories.set(player, worn);
            helper.assertTrue(Math.abs(modifier(player, Attributes.ATTACK_DAMAGE, AccessoryStat.ATTACK_DAMAGE) - 3.5) < 1e-6,
                    "Angriffsschaden: " + modifier(player, Attributes.ATTACK_DAMAGE, AccessoryStat.ATTACK_DAMAGE) + " statt 3,5");
            helper.assertTrue(Math.abs(player.getMaxHealth() - 24.0f) < 1e-3, "Leben: " + player.getMaxHealth() + " statt 24");
            helper.assertTrue(Math.abs(modifier(player, Attributes.ARMOR, AccessoryStat.ARMOR) + 3.0) < 1e-6, "Das Chaosamulett nimmt keine Rüstung");
            helper.assertTrue(Math.abs(modifier(player, Attributes.ATTACK_SPEED, AccessoryStat.ATTACK_SPEED) - 0.1) < 1e-6,
                    "Angriffstempo des Chaosamuletts fehlt");
            // zwei gleiche Ringe wirken einmal
            WornAccessories.set(player, Worn.EMPTY.with(3, piece(Accessory.STRENGTH_RING)).with(4, piece(Accessory.STRENGTH_RING)));
            helper.assertTrue(Math.abs(modifier(player, Attributes.ATTACK_DAMAGE, AccessoryStat.ATTACK_DAMAGE) - 1.5) < 1e-6,
                    "Zwei Ringe der Stärke wirken doppelt: " + modifier(player, Attributes.ATTACK_DAMAGE, AccessoryStat.ATTACK_DAMAGE));
            helper.assertTrue(modifier(player, Attributes.MAX_HEALTH, AccessoryStat.MAX_HEALTH) == 0.0, "Das Leben blieb nach dem Abnehmen");
            // Leben: abnehmen kürzt die Herzen
            WornAccessories.set(player, Worn.EMPTY.with(7, piece(Accessory.VITALITY_BELT)));
            player.setHealth(player.getMaxHealth());
            helper.assertTrue(Math.abs(player.getHealth() - 26.0f) < 1e-3, "Lebensgürtel: " + player.getHealth() + " statt 26");
            WornAccessories.set(player, Worn.EMPTY);
            helper.assertTrue(player.getHealth() <= player.getMaxHealth() && player.getMaxHealth() == 20.0f,
                    "Nach dem Abnehmen: " + player.getHealth() + "/" + player.getMaxHealth());
            for (AccessoryStat stat : AccessoryStat.values()) {
                if (stat.attribute() != null) {
                    helper.assertTrue(player.getAttribute(stat.attribute()).getModifier(stat.modifierId()) == null, "Übrig: " + stat.key());
                }
            }
            // Summen über verschiedene Teile: Fallhöhe aus Federamulett, Wandergürtel
            Worn mix = Worn.EMPTY.with(1, piece(Accessory.FEATHER_AMULET)).with(7, piece(Accessory.TRAVELER_BELT));
            helper.assertTrue(Math.abs(mix.total(AccessoryStat.SAFE_FALL) - 6.0) < 1e-6, "Fallhöhe: " + mix.total(AccessoryStat.SAFE_FALL));
            // Beschreibung: Komma, Vorzeichen, Prozent
            helper.assertTrue(AccessoryStat.number(1.5, true).getString().replace(',', '.').equals("+1.5"), "Zahl: " + AccessoryStat.number(1.5, true).getString());
            helper.assertTrue(AccessoryStat.number(-3.0, true).getString().equals("-3"), "Zahl: " + AccessoryStat.number(-3.0, true).getString());
            helper.assertTrue(AccessoryStat.number(0.1 * 100.0, true).getString().equals("+10"), "Prozent: " + AccessoryStat.number(10.0, true).getString());
        } finally {
            done(helper, player);
        }
        helper.succeed();
    }

    private static void menu(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            WornAccessories.set(player, Worn.EMPTY);
            AccessoryMenu menu = new AccessoryMenu(1, player.getInventory(), AccessoryMenu.wornContainer(player));
            // jede Art nur auf ihren Platz
            helper.assertTrue(menu.getSlot(3).mayPlace(piece(Accessory.MINER_RING)), "Der Ringplatz nimmt keinen Ring");
            helper.assertFalse(menu.getSlot(3).mayPlace(piece(Accessory.MOON_AMULET)), "Der Ringplatz nimmt ein Amulett");
            helper.assertFalse(menu.getSlot(7).mayPlace(new ItemStack(Items.DIAMOND)), "Der Gürtelplatz nimmt einen Diamanten");
            helper.assertTrue(menu.getSlot(0).mayPlace(new ItemStack(Backpacks.BACKPACK.get())), "Der Rücken nimmt keinen Rucksack");
            helper.assertFalse(menu.getSlot(0).mayPlace(piece(Accessory.POWER_BELT)), "Der Rücken nimmt einen Gürtel");
            // Umschalt-Klick: drei Ringe – zwei kommen an die Finger, der dritte bleibt
            int inventory = AccessorySlot.SIZE;   // Fensterplatz des Inventarplatzes 9
            player.getInventory().setItem(9, piece(Accessory.MINER_RING));
            player.getInventory().setItem(10, piece(Accessory.LIFE_RING));
            player.getInventory().setItem(11, piece(Accessory.FORTUNE_RING));
            menu.clicked(inventory, 0, ContainerInput.QUICK_MOVE, player);
            menu.clicked(inventory + 1, 0, ContainerInput.QUICK_MOVE, player);
            Worn worn = WornAccessories.of(player);
            helper.assertTrue(worn.get(3).is(AccessoryItems.get(Accessory.MINER_RING)) && worn.get(4).is(AccessoryItems.get(Accessory.LIFE_RING)),
                    "Umschalt-Klick legt die Ringe nicht an: " + worn.stacks());
            menu.clicked(inventory + 2, 0, ContainerInput.QUICK_MOVE, player);
            helper.assertTrue(WornAccessories.of(player).get(3).is(AccessoryItems.get(Accessory.MINER_RING)), "Ein dritter Ring hat einen verdrängt");
            helper.assertTrue(anywhere(player, Accessory.FORTUNE_RING), "Der dritte Ring ist verschwunden");
            helper.assertTrue(Math.abs(player.getMaxHealth() - 24.0f) < 1e-3, "Der Ring des Lebens wirkt nicht über das Fenster: " + player.getMaxHealth());
            // abnehmen per Umschalt-Klick
            menu.clicked(4, 0, ContainerInput.QUICK_MOVE, player);
            helper.assertTrue(WornAccessories.of(player).get(4).isEmpty() && anywhere(player, Accessory.LIFE_RING), "Abnehmen klappt nicht");
            helper.assertTrue(player.getMaxHealth() == 20.0f, "Abgenommen wirkt der Ring weiter");
            // Rechtsklick: erst freie Plätze, dann Tausch mit dem ersten
            player.setItemInHand(InteractionHand.MAIN_HAND, piece(Accessory.STRENGTH_RING));
            WornAccessories.equipFromHand(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(WornAccessories.of(player).get(4).is(AccessoryItems.get(Accessory.STRENGTH_RING)) && player.getMainHandItem().isEmpty(),
                    "Rechtsklick legt nicht auf den freien Platz");
            player.setItemInHand(InteractionHand.MAIN_HAND, piece(Accessory.VAMPIRE_RING));
            WornAccessories.equipFromHand(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(WornAccessories.of(player).get(3).is(AccessoryItems.get(Accessory.VAMPIRE_RING))
                    && player.getMainHandItem().is(AccessoryItems.get(Accessory.MINER_RING)), "Rechtsklick tauscht nicht: " + player.getMainHandItem());
        } finally {
            done(helper, player);
        }
        helper.succeed();
    }

    private static boolean anywhere(ServerPlayer player, Accessory accessory) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(AccessoryItems.get(accessory))) {
                return true;
            }
        }
        return false;
    }

    private static void effects(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        try {
            // Feuerschutz: halber Schaden
            player.setHealth(20.0f);
            player.damageCooldownTime = 0;
            player.hurtServer(level, level.damageSources().inFire(), 4.0f);
            float plain = 20.0f - player.getHealth();
            WornAccessories.set(player, Worn.EMPTY.with(1, piece(Accessory.EMBER_AMULET)));
            player.setHealth(20.0f);
            player.damageCooldownTime = 0;
            boolean hit = player.hurtServer(level, level.damageSources().inFire(), 4.0f);
            float warded = 20.0f - player.getHealth();
            helper.assertTrue(plain > 0.0f && Math.abs(warded - plain * 0.5f) < 0.01f, "Feuer: " + warded + " statt der Hälfte von " + plain
                    + " (Treffer " + hit + ", Schutz " + WornAccessories.of(player).total(AccessoryStat.FIRE_DAMAGE) + ", Feuerschutz "
                    + player.hasEffect(MobEffects.FIRE_RESISTANCE) + ", Sperre " + player.getInvulnerableTime() + ")");
            // Lebensraub: 10 % des Nahkampfschadens
            WornAccessories.set(player, Worn.EMPTY.with(3, piece(Accessory.VAMPIRE_RING)));
            LivingEntity target = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(3, 1, 3));
            player.setHealth(10.0f);
            target.hurtServer(level, level.damageSources().playerAttack(player), 6.0f);
            helper.assertTrue(Math.abs(player.getHealth() - 10.6f) < 0.05f, "Lebensraub heilt " + (player.getHealth() - 10.0f) + " statt 0,6");
            // Dornen: der Angreifer bekommt ein Viertel zurück (mindestens 1)
            WornAccessories.set(player, Worn.EMPTY.with(5, piece(Accessory.THORN_BRACELET)));
            LivingEntity attacker = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(1, 1, 3));
            float before = attacker.getHealth();
            player.setHealth(20.0f);
            player.damageCooldownTime = 0;
            player.hurtServer(level, level.damageSources().mobAttack(attacker), 8.0f);
            helper.assertTrue(attacker.getHealth() < before, "Dornen: der Angreifer bleibt heil (" + attacker.getHealth() + ")");
            // Nachtsicht unsichtbar – und sie endet mit dem Abnehmen
            WornAccessories.set(player, Worn.EMPTY.with(2, piece(Accessory.MOON_AMULET)));
            player.tickCount = 7;
            WornAccessories.tick(player);
            var vision = player.getEffect(MobEffects.NIGHT_VISION);
            helper.assertTrue(vision != null && !vision.isVisible() && !vision.showIcon(), "Keine (unsichtbare) Nachtsicht: " + vision);
            WornAccessories.set(player, Worn.EMPTY);
            WornAccessories.tick(player);
            helper.assertTrue(player.getEffect(MobEffects.NIGHT_VISION) == null, "Die Nachtsicht bleibt nach dem Abnehmen");
            // Heilung: ein Herz alle acht Sekunden
            WornAccessories.set(player, Worn.EMPTY.with(1, piece(Accessory.HEART_AMULET)));
            player.setHealth(10.0f);
            player.tickCount = WornAccessories.REGENERATION_TICKS;
            WornAccessories.tick(player);
            helper.assertTrue(Math.abs(player.getHealth() - 12.0f) < 0.01f, "Herzamulett heilt " + (player.getHealth() - 10.0f));
            // Magnet: ein liegender Gegenstand fliegt auf den Spieler zu
            WornAccessories.set(player, Worn.EMPTY.with(6, piece(Accessory.MAGNET_BRACELET)));
            Vec3 at = player.position().add(4.0, 0.5, 0.0);
            ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.COBBLESTONE));
            item.setDeltaMovement(Vec3.ZERO);
            boolean added = level.addFreshEntity(item);
            player.tickCount = 1;
            WornAccessories.tick(player);
            Vec3 toPlayer = player.position().subtract(item.position());
            helper.assertTrue(item.getDeltaMovement().dot(toPlayer) > 0.0, "Der Magnet zieht nicht: " + item.getDeltaMovement() + " (hinzugefügt "
                    + added + ", lebt " + item.isAlive() + ", gefunden " + level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(7.0)).size()
                    + ", Spieler " + player.position() + ", Gegenstand " + item.position() + ", Magnet " + WornAccessories.of(player).total(AccessoryStat.MAGNET)
                    + ", schleicht " + player.isShiftKeyDown() + ")");
            item.discard();
            target.discard();
            attacker.discard();
        } finally {
            done(helper, player);
        }
        helper.succeed();
    }

    private static void death(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            ItemStack bag = new ItemStack(Backpacks.BACKPACK.get());
            new BackpackContainer(bag, 3).setItem(4, new ItemStack(Items.EMERALD, 7));
            WornAccessories.set(player, Worn.EMPTY.with(0, bag).with(3, piece(Accessory.WARDING_RING)).with(7, piece(Accessory.POWER_BELT)));
            helper.assertTrue(WornAccessories.keepsOnDeath(helper.getLevel())
                    == helper.getLevel().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY), "keepInventory wird übergangen");
            List<ItemEntity> drops = new ArrayList<>();
            WornAccessories.dropAll(player, drops);
            helper.assertTrue(drops.size() == 3, "Beim Tod fallen " + drops.size() + " statt 3 Teile");
            helper.assertTrue(WornAccessories.of(player).isEmpty(), "Nach dem Tod trägt er noch etwas");
            ItemStack dropped = drops.stream().map(ItemEntity::getItem).filter(s -> s.is(Backpacks.BACKPACK.get())).findFirst().orElse(ItemStack.EMPTY);
            helper.assertTrue(new BackpackContainer(dropped, 3).getItem(4).getCount() == 7, "Der fallende Rucksack ist leer");
            helper.assertTrue(player.getAttribute(Attributes.ARMOR).getModifier(AccessoryStat.ARMOR.modifierId()) == null, "Die Rüstung des Rings bleibt");
        } finally {
            done(helper, player);
        }
        helper.succeed();
    }

    private static void backpack(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            // auf den Rücken (wie Schleichen + Rechtsklick)
            ItemStack bag = new ItemStack(Backpacks.LARGE_BACKPACK.get());
            new BackpackContainer(bag, 6).setItem(30, new ItemStack(Items.GOLD_INGOT, 12));
            player.setItemInHand(InteractionHand.MAIN_HAND, bag);
            WornAccessories.equipFromHand(player, InteractionHand.MAIN_HAND);
            ItemStack back = WornAccessories.back(player);
            helper.assertTrue(back.is(Backpacks.LARGE_BACKPACK.get()) && player.getMainHandItem().isEmpty(), "Der Rucksack hängt nicht auf dem Rücken");
            // getragen öffnen: das Fenster gilt, solange er dort hängt, und schreibt in ihn hinein
            BackpackMenu menu = new BackpackMenu(1, player.getInventory(), back, null, -1, 6);
            helper.assertTrue(menu.stillValid(player), "Das Fenster des getragenen Rucksacks gilt nicht");
            helper.assertTrue(menu.getSlot(30).getItem().is(Items.GOLD_INGOT), "Der Inhalt fehlt im Fenster");
            player.getInventory().setItem(9, new ItemStack(Items.COAL, 20));
            menu.clicked(54, 0, ContainerInput.QUICK_MOVE, player);
            helper.assertTrue(new BackpackContainer(WornAccessories.back(player), 6).getItem(0).is(Items.COAL), "Kohle kommt nicht in den getragenen Rucksack");
            // speichern: der Inhalt bleibt; verschicken: ohne Inhalt
            Tag saved = Worn.CODEC.encodeStart(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), WornAccessories.of(player))
                    .getOrThrow();
            Worn loaded = Worn.CODEC.parse(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), saved).getOrThrow();
            helper.assertTrue(new BackpackContainer(loaded.get(0), 6).getItem(0).is(Items.COAL), "Gespeichert fehlt der Inhalt");
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess(),
                    net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            Worn.STREAM_CODEC.encode(buf, WornAccessories.of(player));
            Worn sent = Worn.STREAM_CODEC.decode(buf);
            helper.assertTrue(sent.get(0).is(Backpacks.LARGE_BACKPACK.get()) && new BackpackContainer(sent.get(0), 6).isEmpty(),
                    "Verschickt wird der Inhalt des Rucksacks mit");
            helper.assertTrue(new BackpackContainer(WornAccessories.back(player), 6).getItem(30).is(Items.GOLD_INGOT), "Das Verschicken leert den Rucksack");
            // nimmt man ihn ab, schließt sich das Fenster
            WornAccessories.set(player, Worn.EMPTY);
            helper.assertFalse(menu.stillValid(player), "Das Fenster bleibt offen, obwohl der Rucksack nicht mehr auf dem Rücken hängt");
        } finally {
            done(helper, player);
        }
        helper.succeed();
    }

    private static ItemStack craft(GameTestHelper helper, Item... items) {
        List<ItemStack> grid = new ArrayList<>();
        for (Item item : items) {
            grid.add(item == null ? ItemStack.EMPTY : new ItemStack(item));
        }
        CraftingInput input = CraftingInput.of(3, items.length / 3, grid);
        return helper.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    private static void recipes(GameTestHelper helper) {
        Item gold = Items.GOLD_INGOT;
        ItemStack ring = craft(helper, null, FlameGear.FIRE_OPAL.get(), null, gold, null, gold, null, gold, null);
        helper.assertTrue(ring.is(AccessoryItems.get(Accessory.STRENGTH_RING)), "Ring der Stärke: " + ring);
        Item chain = Items.IRON_CHAIN;
        Item silver = io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_INGOT.get();
        ItemStack amulet = craft(helper, chain, null, chain, null, silver, null, null, SeaGear.AQUAMARINE.get(), null);
        helper.assertTrue(amulet.is(AccessoryItems.get(Accessory.TIDE_AMULET)), "Gezeitenamulett: " + amulet);
        Item iron = Items.IRON_INGOT;
        ItemStack bracelet = craft(helper, iron, Items.LODESTONE, iron, iron, null, iron);
        helper.assertTrue(bracelet.is(AccessoryItems.get(Accessory.MAGNET_BRACELET)), "Magnetreif: " + bracelet);
        Item leather = Backpacks.REINFORCED_LEATHER.get();
        ItemStack belt = craft(helper, leather, gold, leather, null, Items.GOLDEN_APPLE, null);
        helper.assertTrue(belt.is(AccessoryItems.get(Accessory.VITALITY_BELT)), "Lebensgürtel: " + belt);
        // jedes Teil hat ein Rezept – nur die Relikte nicht (die tragen die Hüter der Wunder) und das Zubehör aus den Dungeons (nur dort)
        for (Accessory accessory : Accessory.values()) {
            Item item = AccessoryItems.get(accessory);
            boolean found = helper.getLevel().getServer().getRecipeManager().getRecipes().stream()
                    .anyMatch(holder -> holder.id().identifier().getPath().equals(accessory.id()));
            helper.assertTrue(found != accessory.special(), (accessory.relic() ? "Rezept für das Relikt " : accessory.dungeon()
                    ? "Rezept für Dungeonbeute: " : "Kein Rezept für ") + item);
        }
        helper.succeed();
    }
}
