package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessoryOrigin;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.item.sky.MeteorBladeItem;
import io.github.sirschrolli.kingdomsatwar.item.sky.MeteorCrossbowItem;
import io.github.sirschrolli.kingdomsatwar.item.sky.MeteorGear;
import io.github.sirschrolli.kingdomsatwar.kitchen.Cooking;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenRecipes;
import io.github.sirschrolli.kingdomsatwar.kitchen.RecipeCardItem;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import io.github.sirschrolli.kingdomsatwar.loot.RealmJewelLootModifier;
import io.github.sirschrolli.kingdomsatwar.loot.RecipeCardLootModifier;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Was die 1.0 Beta 11 bringt: das neue Zubehör (sechzig Teile aus allen Welten, ihre Herkunft, die neuen Werte), Meteorring,
 * Meteoramulett und Meteorarmbrust, die Rezeptkarten der Küche und die Heldenstufe ab 0.
 */
final class Beta11GameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> JEWELRY_SET =
            ModGameTests.TEST_FUNCTIONS.register("jewelry_set", () -> Beta11GameTests::jewelrySet);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> JEWELRY_STATS =
            ModGameTests.TEST_FUNCTIONS.register("jewelry_stats", () -> Beta11GameTests::jewelryStats);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> JEWELRY_SOURCES =
            ModGameTests.TEST_FUNCTIONS.register("jewelry_sources", () -> Beta11GameTests::jewelrySources);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> METEOR_GEAR =
            ModGameTests.TEST_FUNCTIONS.register("meteor_gear", () -> Beta11GameTests::meteorGear);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> METEOR_CROSSBOW =
            ModGameTests.TEST_FUNCTIONS.register("meteor_crossbow", () -> Beta11GameTests::meteorCrossbow);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KITCHEN_RECIPES =
            ModGameTests.TEST_FUNCTIONS.register("kitchen_recipes", () -> Beta11GameTests::kitchenRecipes);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HERO_LEVEL_ZERO =
            ModGameTests.TEST_FUNCTIONS.register("hero_level_zero", () -> Beta11GameTests::heroLevelZero);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BETA11_RECIPES =
            ModGameTests.TEST_FUNCTIONS.register("beta11_recipes", () -> Beta11GameTests::recipes);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CASTLE_ROOFS =
            ModGameTests.TEST_FUNCTIONS.register("castle_roofs", () -> Beta11GameTests::castleRoofs);

    private Beta11GameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(JEWELRY_SET, JEWELRY_STATS, JEWELRY_SOURCES, METEOR_GEAR, METEOR_CROSSBOW, KITCHEN_RECIPES, HERO_LEVEL_ZERO,
                BETA11_RECIPES, CASTLE_ROOFS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, test == CASTLE_ROOFS ? 1200 : 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.connection.markClientLoaded();
        BlockPos at = helper.absolutePos(new BlockPos(4, 2, 4));
        player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return player;
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    /** Die neuen Teile (die mit ausdrücklicher Herkunft). */
    private static List<Accessory> jewelry() {
        return java.util.Arrays.stream(Accessory.values()).filter(a -> a.world() != null).toList();
    }

    // =====================================================================================
    // Zubehör
    // =====================================================================================

    /**
     * Sechzig Teile aus acht Welten, dazu Meteorring und Meteoramulett: je Welt vier von der Werkbank (einer je Platz), zwei Funde
     * und ein Stück eines Bosses; vier beim Händler (Oberwelt). Funde, Beute und Ware haben kein Rezept, sind keine Relikte und keine
     * Dungeonbeute. Die Bossbeute ist episch, die Funde selten.
     */
    private static void jewelrySet(GameTestHelper helper) {
        List<Accessory> jewelry = jewelry();
        helper.assertValueEqual(jewelry.size(), 62, "neue Teile");
        Map<SiteKind.World, int[]> perWorld = new EnumMap<>(SiteKind.World.class);
        for (Accessory a : jewelry) {
            int[] count = perWorld.computeIfAbsent(a.world(), w -> new int[AccessoryOrigin.values().length]);
            count[a.origin().ordinal()]++;
            helper.assertFalse(a.relic() || a.dungeon(), a.id() + " gilt als Relikt oder Dungeonbeute");
            helper.assertTrue(a.special() == (a.origin() != AccessoryOrigin.CRAFTED), a.id() + ": special");
            if (a.origin() == AccessoryOrigin.BOSS) {
                helper.assertTrue(a.rarity() == net.minecraft.world.item.Rarity.EPIC, a.id() + " ist Bossbeute, aber nicht episch");
            }
            if (a.origin() == AccessoryOrigin.FOUND) {
                helper.assertTrue(a.rarity() == net.minecraft.world.item.Rarity.RARE, a.id() + " ist ein Fund, aber nicht selten");
            }
            helper.assertFalse(a.stats().isEmpty(), a.id() + " hat keine Werte");
        }
        for (SiteKind.World world : SiteKind.World.values()) {
            int[] count = perWorld.get(world);
            helper.assertTrue(count != null, "keine Teile aus " + world);
            int crafted = world == SiteKind.World.OVERWORLD ? 6 : 4;
            helper.assertValueEqual(count[AccessoryOrigin.CRAFTED.ordinal()], crafted, "von der Werkbank in " + world);
            helper.assertValueEqual(count[AccessoryOrigin.FOUND.ordinal()], 2, "Funde in " + world);
            helper.assertValueEqual(count[AccessoryOrigin.BOSS.ordinal()], 1, "Bossbeute in " + world);
            helper.assertValueEqual(count[AccessoryOrigin.MERCHANT.ordinal()], world == SiteKind.World.OVERWORLD ? 4 : 0, "beim Händler aus " + world);
            // je Platz ein Teil von der Werkbank
            for (AccessorySlot slot : List.of(AccessorySlot.RING, AccessorySlot.NECKLACE, AccessorySlot.BRACELET, AccessorySlot.BELT)) {
                helper.assertTrue(jewelry.stream().anyMatch(a -> a.world() == world && a.slot() == slot && a.origin() == AccessoryOrigin.CRAFTED
                        && a != Accessory.METEOR_RING && a != Accessory.METEOR_AMULET), "kein " + slot.id() + " von der Werkbank aus " + world);
            }
        }
        helper.succeed();
    }

    private static double modifier(ServerPlayer player, AccessoryStat stat) {
        AttributeModifier modifier = player.getAttribute(stat.attribute()).getModifier(stat.modifierId());
        return modifier == null ? 0.0 : modifier.amount();
    }

    /** Die sechs neuen Werte wirken, wenn man das Teil trägt, und verschwinden beim Abnehmen. */
    private static void jewelryStats(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            ItemStack fencer = new ItemStack(AccessoryItems.get(Accessory.FENCER_AMULET));
            ItemStack hewer = new ItemStack(AccessoryItems.get(Accessory.HEWER_RING));
            ItemStack hunter = new ItemStack(AccessoryItems.get(Accessory.HUNTER_BRACELET));
            ItemStack ranger = new ItemStack(AccessoryItems.get(Accessory.RANGER_BELT));
            WornAccessories.set(player, Worn.EMPTY.with(1, fencer).with(3, hewer).with(5, hunter).with(7, ranger));
            helper.assertTrue(Math.abs(modifier(player, AccessoryStat.SWEEPING) - 0.25) < 1e-6, "Schwungschaden");
            helper.assertTrue(Math.abs(modifier(player, AccessoryStat.MINING_EFFICIENCY) - 2.0) < 1e-6, "Abbaugeschick");
            helper.assertTrue(Math.abs(modifier(player, AccessoryStat.SNEAKING_SPEED) - 0.3) < 1e-6, "Schleichtempo");
            helper.assertTrue(Math.abs(modifier(player, AccessoryStat.SURE_FOOTED) - 0.4) < 1e-6, "Trittsicherheit");
            helper.assertTrue(Math.abs(modifier(player, AccessoryStat.MOVEMENT_SPEED) - 0.09) < 1e-6, "Lauftempo (Jägerreif und Waldläufergürtel)");
            WornAccessories.set(player, Worn.EMPTY.with(7, new ItemStack(AccessoryItems.get(Accessory.ORBIT_BELT)))
                    .with(1, new ItemStack(AccessoryItems.get(Accessory.GHAST_AMULET))));
            helper.assertTrue(Math.abs(modifier(player, AccessoryStat.GRAVITY) + 0.12) < 1e-6, "Schwerkraft");
            helper.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY) < 0.08, "leichter");
            helper.assertTrue(Math.abs(modifier(player, AccessoryStat.BLAST_STEADY) - 0.5) < 1e-6, "Halt gegen Explosionen");
            helper.assertTrue(AccessoryStat.GRAVITY.good(-0.1) && !AccessoryStat.GRAVITY.good(0.1), "weniger Schwerkraft ist gut");
            WornAccessories.set(player, Worn.EMPTY);
            for (AccessoryStat stat : List.of(AccessoryStat.SWEEPING, AccessoryStat.MINING_EFFICIENCY, AccessoryStat.SNEAKING_SPEED,
                    AccessoryStat.SURE_FOOTED, AccessoryStat.GRAVITY, AccessoryStat.BLAST_STEADY)) {
                helper.assertTrue(modifier(player, stat) == 0.0, "Übrig nach dem Abnehmen: " + stat.key());
            }
            helper.succeed();
        } finally {
            done(helper, player);
        }
    }

    /**
     * Woher die Teile kommen: Jeder Boss hat sein Stück in der Beute-Tabelle, der Händler verkauft die vier der Oberwelt, und jede
     * Dimension einer Welt kennt ihre zwei Funde.
     */
    private static void jewelrySources(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Map<Accessory, EntityType<?>> bosses = Map.of(
                Accessory.RAVEN_SIGNET, io.github.sirschrolli.kingdomsatwar.registry.ModEntities.ROBBER_KNIGHT.get(),
                Accessory.GLUTSMITH_BRACELET, io.github.sirschrolli.kingdomsatwar.registry.ModEntities.GLUTSCHMIED.get(),
                Accessory.PHASMOR_RING, io.github.sirschrolli.kingdomsatwar.registry.ModEntities.PHASMOR.get(),
                Accessory.MOTH_QUEEN_BRACELET, io.github.sirschrolli.kingdomsatwar.registry.ModEntities.MOTH_QUEEN.get(),
                Accessory.SHEPHERD_RING, io.github.sirschrolli.kingdomsatwar.registry.ModEntities.SOUL_SHEPHERD.get(),
                Accessory.STAR_WEAVER_BRACELET, io.github.sirschrolli.kingdomsatwar.registry.ModEntities.STAR_WEAVER.get(),
                Accessory.HOUR_WARDEN_BELT, io.github.sirschrolli.kingdomsatwar.registry.ModEntities.HOUR_WARDEN.get(),
                Accessory.SEA_WITCH_BRACELET, io.github.sirschrolli.kingdomsatwar.registry.ModEntities.SEA_WITCH.get());
        for (var entry : bosses.entrySet()) {
            ResourceKey<LootTable> key = entry.getValue().getDefaultLootTable().orElseThrow();
            LootTable table = server.reloadableRegistries().getLootTable(key);
            // (mit den Registern des Servers – die Tabellen nennen Verzauberungen)
            String json = LootTable.DIRECT_CODEC.encodeStart(server.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),
                    table).getOrThrow().toString();
            helper.assertTrue(json.contains("kingdomsatwar:" + entry.getKey().id()), entry.getKey().id() + " fehlt in der Beute von " + key.identifier());
        }
        helper.assertValueEqual(bosses.size(), (int) jewelry().stream().filter(a -> a.origin() == AccessoryOrigin.BOSS).count(), "Bosse");
        // der Händler
        List<Trading.Offer> offers = Trading.baseOffers(Profession.MERCHANT);
        for (Accessory a : jewelry()) {
            if (a.origin() == AccessoryOrigin.MERCHANT) {
                helper.assertTrue(offers.stream().anyMatch(o -> o.get().is(AccessoryItems.get(a)) && o.giveCoins() >= 100), a.id() + " fehlt beim Händler");
            }
        }
        // die Funde: jede Welt hat ihre Dimension und zwei Funde
        Map<ResourceKey<Level>, SiteKind.World> dimensions = Map.of(Level.OVERWORLD, SiteKind.World.OVERWORLD, Level.NETHER, SiteKind.World.NETHER,
                Level.END, SiteKind.World.END, io.github.sirschrolli.kingdomsatwar.world.ShadowGate.SHADOW_WORLD, SiteKind.World.SHADOW,
                io.github.sirschrolli.kingdomsatwar.voidrealm.VoidGate.THE_VOID, SiteKind.World.VOID,
                io.github.sirschrolli.kingdomsatwar.abyss.AbyssGate.THE_ABYSS, SiteKind.World.ABYSS,
                io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension.LEVEL, SiteKind.World.URMEER,
                io.github.sirschrolli.kingdomsatwar.fae.FaeGate.FAE_REALM, SiteKind.World.FAE);
        for (var entry : dimensions.entrySet()) {
            helper.assertTrue(RealmJewelLootModifier.worldOf(entry.getKey()) == entry.getValue(), "Welt von " + entry.getKey().identifier());
            helper.assertValueEqual(RealmJewelLootModifier.finds(entry.getValue()).size(), 2, "Funde in " + entry.getValue());
        }
        helper.assertTrue(RealmJewelLootModifier.worldOf(ResourceKey.create(Registries.DIMENSION, KingdomsAtWar.id("arcane_sphere"))) == null,
                "Die Arena gehört zu keiner Welt");
        helper.succeed();
    }

    // =====================================================================================
    // Meteoreisen
    // =====================================================================================

    /**
     * Der Meteorring: Landet sein Träger, wirft eine Druckwelle den Zombie daneben zurück (4 Schaden); Stürze schaden ein Viertel weniger.
     * Das Meteoramulett: unter vier Herzen vier Herzen Absorption, dann ruht es.
     */
    private static void meteorGear(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        try {
            // (der Wiedergänger der Mod – einen Zombie von Minecraft tauscht die Mod beim Erscheinen gegen ihn aus)
            var zombie = helper.spawnWithNoFreeWill(io.github.sirschrolli.kingdomsatwar.registry.ModEntities.ZOMBIE.get(), new BlockPos(5, 2, 4));
            float before = zombie.getHealth();
            // (seine Rüstung mindert den Schaden etwas)
            helper.assertTrue(MeteorGear.impact(level, player) >= 1 && zombie.getHealth() <= before - MeteorGear.RING_DAMAGE * 0.5f,
                    "Der Einschlag trifft den Wiedergänger nicht: " + zombie.getHealth() + " von " + before);
            WornAccessories.set(player, Worn.EMPTY.with(3, new ItemStack(AccessoryItems.get(Accessory.METEOR_RING))));
            helper.assertTrue(Math.abs(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FALL_DAMAGE_MULTIPLIER) - 0.75) < 1e-6,
                    "Fallschaden mit dem Meteorring");
            // das Amulett
            WornAccessories.set(player, Worn.EMPTY.with(1, new ItemStack(AccessoryItems.get(Accessory.METEOR_AMULET))));
            MeteorGear.readyAmulet(player);
            player.setHealth(6.0f);
            helper.assertTrue(MeteorGear.starShield(level, player), "Das Sternenschild legt sich nicht");
            var absorption = player.getEffect(MobEffects.ABSORPTION);
            helper.assertTrue(absorption != null && absorption.getAmplifier() == MeteorGear.AMULET_AMPLIFIER, "Absorption II fehlt: " + absorption);
            helper.assertFalse(MeteorGear.starShield(level, player), "Das Amulett ruht nicht");
            MeteorGear.readyAmulet(player);
            zombie.discard();
            helper.succeed();
        } finally {
            done(helper, player);
        }
    }

    /**
     * Die Meteorarmbrust: doppelt so haltbar, spannt länger als eine gewöhnliche Armbrust; ihre Bolzen brennen und tragen die Marke des
     * Einschlags; der Einschlag trifft, was daneben steht, aber nicht den Schützen. Verzauberbar wie eine Armbrust.
     */
    private static void meteorCrossbow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        try {
            ItemStack crossbow = new ItemStack(Sky.METEOR_CROSSBOW.get());
            helper.assertValueEqual(crossbow.getMaxDamage(), 930, "Haltbarkeit");
            helper.assertTrue(MeteorCrossbowItem.chargeDuration(crossbow, player) > CrossbowItem.getChargeDuration(crossbow, player), "spannt nicht länger");
            helper.assertTrue(crossbow.is(net.minecraft.tags.ItemTags.CROSSBOW_ENCHANTABLE), "nicht wie eine Armbrust verzauberbar");
            // laden und schießen
            player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
            player.getInventory().add(new ItemStack(Items.ARROW, 4));
            crossbow.set(net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES,
                    net.minecraft.world.item.component.ChargedProjectiles.ofNonEmpty(List.of(new ItemStack(Items.ARROW))));
            ((MeteorCrossbowItem) crossbow.getItem()).performShooting(level, player, InteractionHand.MAIN_HAND, crossbow, 3.15f, 1.0f, null);
            List<AbstractArrow> bolts = level.getEntitiesOfClass(AbstractArrow.class, player.getBoundingBox().inflate(4.0), a -> a.getOwner() == player);
            helper.assertTrue(!bolts.isEmpty(), "Kein Bolzen geflogen");
            AbstractArrow bolt = bolts.get(0);
            helper.assertTrue(bolt.isOnFire() && bolt.entityTags().contains(MeteorCrossbowItem.BOLT), "Der Bolzen glüht nicht");
            helper.assertTrue(bolt.getDeltaMovement().length() > 3.15 * 1.1, "Der Bolzen fliegt nicht schneller: " + bolt.getDeltaMovement().length());
            bolt.discard();
            // der Einschlag
            var zombie = helper.spawnWithNoFreeWill(io.github.sirschrolli.kingdomsatwar.registry.ModEntities.ZOMBIE.get(), new BlockPos(5, 2, 5));
            float before = zombie.getHealth();
            int hit = MeteorBladeItem.blast(level, player, null, zombie.position(), MeteorCrossbowItem.BLAST_DAMAGE, MeteorCrossbowItem.BLAST_RADIUS, 0.45);
            helper.assertTrue(hit >= 1 && zombie.getHealth() < before, "Der Einschlag trifft nicht");
            helper.assertTrue(player.getHealth() == player.getMaxHealth(), "Der Einschlag trifft den Schützen");
            zombie.discard();
            helper.succeed();
        } finally {
            done(helper, player);
        }
    }

    private static ItemStack craft(GameTestHelper helper, net.minecraft.world.item.Item... items) {
        List<ItemStack> grid = new java.util.ArrayList<>();
        for (net.minecraft.world.item.Item item : items) {
            grid.add(item == null ? ItemStack.EMPTY : new ItemStack(item));
        }
        net.minecraft.world.item.crafting.CraftingInput input = net.minecraft.world.item.crafting.CraftingInput.of(3, items.length / 3, grid);
        return helper.getLevel().getServer().getRecipeManager()
                .getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, helper.getLevel())
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    /**
     * Was man in der 1.0 Beta 11 an der Werkbank macht: das Entermesser (zwei Eisenbarren schräg, ein Goldbarren als Korb, ein Stock),
     * die Meteorarmbrust, Meteorring und Meteoramulett und ein Teil von der Werkbank jeder Art; Funde haben kein Rezept.
     */
    private static void recipes(GameTestHelper helper) {
        net.minecraft.world.item.Item iron = Items.IRON_INGOT;
        net.minecraft.world.item.Item gold = Items.GOLD_INGOT;
        net.minecraft.world.item.Item stick = Items.STICK;
        ItemStack cutlass = craft(helper, null, null, iron, gold, iron, null, stick, null, null);
        helper.assertTrue(cutlass.is(io.github.sirschrolli.kingdomsatwar.registry.Adventures.CUTLASS.get()), "Entermesser: " + cutlass);
        net.minecraft.world.item.Item meteor = Sky.METEORIC_IRON_INGOT.get();
        net.minecraft.world.item.Item rawMeteor = Sky.RAW_METEORIC_IRON.get();
        net.minecraft.world.item.Item blaze = Items.BLAZE_ROD;
        ItemStack crossbow = craft(helper, blaze, meteor, blaze, Items.STRING, Items.TRIPWIRE_HOOK, Items.STRING, null, meteor, null);
        helper.assertTrue(crossbow.is(Sky.METEOR_CROSSBOW.get()), "Meteorarmbrust: " + crossbow);
        ItemStack ring = craft(helper, null, rawMeteor, null, meteor, null, meteor, null, meteor, null);
        helper.assertTrue(ring.is(AccessoryItems.get(Accessory.METEOR_RING)), "Meteorring: " + ring);
        net.minecraft.world.item.Item chain = Items.IRON_CHAIN;
        ItemStack amulet = craft(helper, chain, null, chain, null, meteor, null, null, rawMeteor, null);
        helper.assertTrue(amulet.is(AccessoryItems.get(Accessory.METEOR_AMULET)), "Meteoramulett: " + amulet);
        // jedes Teil von der Werkbank hat sein Rezept, kein Fund, keine Bossbeute und keine Ware
        var manager = helper.getLevel().getServer().getRecipeManager();
        for (Accessory a : jewelry()) {
            ResourceKey<net.minecraft.world.item.crafting.Recipe<?>> key = ResourceKey.create(Registries.RECIPE, KingdomsAtWar.id(a.id()));
            helper.assertTrue(manager.byKey(key).isPresent() == (a.origin() == AccessoryOrigin.CRAFTED),
                    (a.origin() == AccessoryOrigin.CRAFTED ? "Kein Rezept für " : "Rezept für ") + a.id());
        }
        helper.succeed();
    }

    // =====================================================================================
    // Dächer
    // =====================================================================================

    /**
     * Keine Lücke zwischen Mauer und Dach (beim Testen gefunden: In den Burgen der Reiche saßen die Dächer von Kaserne, Kapelle,
     * Ecktürmchen und Flankentürmen einen Block zu hoch). Gebaut werden die Burgen der vier großen Reiche (gedreht) und Burgen
     * kleinerer Reiche in allen drei Größen und Klimas – Chunk für Chunk wie in der Welt –, dann sucht die Bauprüfung nach Luft
     * auf einer Mauerkrone unter dem Dach neben der Traufe.
     */
    private static void castleRoofs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new java.util.ArrayList<>();
        List<io.github.sirschrolli.kingdomsatwar.war.Realm> realms = new java.util.ArrayList<>(List.of(
                io.github.sirschrolli.kingdomsatwar.war.Realm.EISENMARK, io.github.sirschrolli.kingdomsatwar.war.Realm.RABENSTEIN,
                io.github.sirschrolli.kingdomsatwar.war.Realm.DORNFELS, io.github.sirschrolli.kingdomsatwar.war.Realm.SILBERAU));
        // kleinere Reiche: je Größe zwei
        java.util.Map<io.github.sirschrolli.kingdomsatwar.war.Realm.Seat, Integer> seats = new EnumMap<>(io.github.sirschrolli.kingdomsatwar.war.Realm.Seat.class);
        for (long s = 1; s < 5000 && realms.size() < 10; s++) {
            var realm = io.github.sirschrolli.kingdomsatwar.war.Realm.lesser(900 + (int) (s % 7), 900 - (int) (s % 5), s * 0x5DEECE66DL);
            if (seats.merge(realm.seat(), 1, Integer::sum) <= 2) {
                realms.add(realm);
            }
        }
        // die vier großen noch einmal anders zu den Chunkgrenzen gelegen (das Abdichten entscheidet je Chunk)
        realms.addAll(List.copyOf(realms.subList(0, 4)));
        var climates = io.github.sirschrolli.kingdomsatwar.war.CastleStyle.Climate.values();
        // zur Probe zuerst Silberau wie bis 1.0 Beta 10 (ohne das Abdichten): Da muss die Prüfung die Lücken finden
        int control;
        io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder.sealRoofs = false;
        try {
            control = roofGaps(helper, io.github.sirschrolli.kingdomsatwar.war.Realm.SILBERAU, Rotation.NONE,
                    io.github.sirschrolli.kingdomsatwar.war.CastleStyle.Climate.TEMPERATE, -1).size();
        } finally {
            io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder.sealRoofs = true;
        }
        helper.assertTrue(control >= 2, "Ohne Abdichten findet die Prüfung die Lücken unter den Dächern nicht (" + control + ")");
        for (int i = 0; i < realms.size(); i++) {
            var realm = realms.get(i);
            Rotation rotation = Rotation.values()[i % 4];
            var climate = climates[i % climates.length];
            for (String problem : roofGaps(helper, realm, rotation, climate, i)) {
                problems.add(realm.id() + " (" + realm.seat() + ", " + climate + ", " + rotation + "): " + problem);
                KingdomsAtWar.LOGGER.warn("[Dachprüfung] {}", problems.getLast());
            }
        }
        helper.assertTrue(problems.isEmpty(), problems.size() + " Lücken unter Dächern: " + problems.subList(0, Math.min(6, problems.size())));
        helper.succeed();
    }

    /** Wo im Chunk die Mitte der {@code i}-ten Burg liegt (die erste so, wie die Kapelle von Eisenmark einmal undicht blieb). */
    private static final int[] ALIGN_X = {2, 7, 11, 14, 0, 5, 9, 13, 3, 8, 15, 1, 6, 12};
    private static final int[] ALIGN_Z = {15, 14, 1, 6, 10, 4, 8, 12, 0, 11, 2, 13, 7, 3};

    /** Baut die Burg des Reichs (Nummer {@code i} in der Reihe weit draußen) und gibt die Lücken unter ihren Dächern zurück. */
    private static List<String> roofGaps(GameTestHelper helper, io.github.sirschrolli.kingdomsatwar.war.Realm realm, Rotation rotation,
            io.github.sirschrolli.kingdomsatwar.war.CastleStyle.Climate climate, int i) {
        ServerLevel level = helper.getLevel();
        List<String> gaps = new java.util.ArrayList<>();
        {
            // fest zu den Chunkgrenzen gelegt (sonst hinge das Ergebnis davon ab, wohin der Testlauf seine Tests zufällig setzt)
            BlockPos base = helper.absolutePos(BlockPos.ZERO);
            int a = Math.floorMod(i, ALIGN_X.length);
            BlockPos center = new BlockPos(((base.getX() + 6000 + i * 420) & ~15) + ALIGN_X[a], level.getSeaLevel() + 20,
                    ((base.getZ() + 6000) & ~15) + ALIGN_Z[a]);
            var piece = new io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece(realm, center, rotation, 4242L + i, climate);
            net.minecraft.world.level.levelgen.structure.BoundingBox box = piece.getBoundingBox();
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    level.getChunk(cx, cz, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, true);
                }
            }
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    var chunkBox = new net.minecraft.world.level.levelgen.structure.BoundingBox(cx << 4, level.getMinY(), cz << 4, (cx << 4) + 15,
                            level.getMaxY(), (cz << 4) + 15);
                    piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), net.minecraft.util.RandomSource.create(1),
                            chunkBox, new net.minecraft.world.level.ChunkPos(cx, cz), center);
                }
            }
            for (String problem : BuildAudit.blocks(level, box, pos -> pos.subtract(center).toShortString())) {
                if (problem.startsWith("Lücke zwischen Mauer und Dach")) {
                    gaps.add(problem);
                }
            }
            // die Wesen der Burg wieder fort (sonst laufen sie weiter durch den Testlauf)
            for (var mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, net.minecraft.world.phys.AABB.of(box).inflate(4.0))) {
                mob.discard();
            }
        }
        return gaps;
    }

    // =====================================================================================
    // Küche
    // =====================================================================================

    /**
     * Rezepte lernen: Die Grundgerichte kann man von Anfang an, alles andere nicht – auch nicht kochen; eine Rezeptkarte lehrt es allen,
     * und ein zweites Lesen verbraucht die Karte nicht. Der Wirt verkauft, was man noch nicht kann; die Truhen einer Welt geben ihre
     * Rezepte (am liebsten unbekannte).
     */
    private static void kitchenRecipes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        // (ein echter Spieler im Überlebensmodus – der Testspieler von Minecraft gilt als Kreativspieler, und der kann alles kochen)
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-recipes", new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(new BlockPos(4, 2, 4));
        player.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 0.0f, 0.0f, true);
        try {
            KitchenRecipes.forgetAll(server);
            // (sieben seit Beta 11, dazu neun an den Tischen der Burgküche, 2.0)
            helper.assertValueEqual(KitchenRecipes.STARTERS.size(), 16, "Grundgerichte");
            for (String id : KitchenRecipes.STARTERS) {
                Dish dish = Dishes.byId(id);
                helper.assertTrue(dish != null && dish.world() == Dish.World.OVERWORLD && KitchenRecipes.knows(server, dish), "Grundgericht " + id);
            }
            for (Station station : Station.values()) {
                long count = KitchenRecipes.STARTERS.stream().filter(id -> Dishes.byId(id).station() == station).count();
                helper.assertTrue(count >= (station.ordinal() <= Station.BOARD.ordinal() ? 2 : 0) && count <= 3, "Grundgerichte am " + station + ": " + count);
                // an jedem Tisch geht von Anfang an etwas: ein Grundgericht oder einfache Kost
                helper.assertTrue(Dishes.of(station).stream().anyMatch(dish -> KitchenRecipes.knows(server, dish))
                        || !io.github.sirschrolli.kingdomsatwar.kitchen.HomeCooking.of(station).isEmpty(), "Am " + station + " kann man anfangs nichts kochen");
            }
            Dish schnitzel = Dishes.SCHNITZEL;
            helper.assertFalse(KitchenRecipes.knows(server, schnitzel), "Schnitzel von Anfang an");
            helper.assertFalse(KitchenRecipes.mayCook(player, schnitzel), "Ohne Rezept gekocht");
            // am Herd: abgelehnt, ohne etwas zu verbrauchen
            BlockPos stove = helper.absolutePos(new BlockPos(5, 1, 4));
            level.setBlockAndUpdate(stove, Kitchen.block(Station.STOVE).defaultBlockState());
            helper.assertTrue(Cooking.request(player, stove, schnitzel.id(), List.of()) < 0, "Ohne Rezept gekocht (am Herd)");
            // der Wirt
            List<Trading.Offer> innkeeper = Trading.recipeOffers(server, Dish.World.OVERWORLD, Dish.World.realms(), 30, 70);
            helper.assertTrue(innkeeper.stream().anyMatch(o -> o.special().equals(Trading.RECIPE_OFFER + schnitzel.id())), "Der Wirt hat kein Schnitzel");
            helper.assertFalse(innkeeper.stream().anyMatch(o -> o.special().equals(Trading.RECIPE_OFFER + "potato_soup")), "Der Wirt verkauft ein Grundgericht");
            for (Dish.World world : Dish.World.realms()) {
                if (world != Dish.World.OVERWORLD) {
                    helper.assertValueEqual((int) innkeeper.stream().filter(o -> {
                        Dish d = Dishes.byId(o.special().substring(Trading.RECIPE_OFFER.length()));
                        return d != null && d.world() == world;
                    }).count(), 1, "Rezepte aus " + world + " beim Wirt");
                }
            }
            // die Karte lesen
            ItemStack card = RecipeCardItem.of(schnitzel);
            helper.assertTrue(RecipeCardItem.dish(card) == schnitzel && card.getHoverName().getString().contains(
                    net.minecraft.network.chat.Component.translatable(schnitzel.translationKey()).getString()), "Name der Karte: " + card.getHoverName().getString());
            player.setItemInHand(InteractionHand.MAIN_HAND, card);
            card.getItem().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(KitchenRecipes.knows(server, schnitzel) && player.getMainHandItem().isEmpty(), "Die Karte lehrt nichts");
            helper.assertTrue(KitchenRecipes.mayCook(player, schnitzel), "Gelernt, aber nicht kochbar");
            ItemStack again = RecipeCardItem.of(schnitzel);
            player.setItemInHand(InteractionHand.MAIN_HAND, again);
            again.getItem().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "Eine bekannte Karte wurde verbraucht");
            helper.assertFalse(Trading.recipeOffers(server, Dish.World.OVERWORLD, List.of(), 30, 70).stream()
                    .anyMatch(o -> o.special().equals(Trading.RECIPE_OFFER + schnitzel.id())), "Der Wirt verkauft Gelerntes");
            // Truhen: am liebsten ein unbekanntes Rezept der Welt
            for (int i = 0; i < 20; i++) {
                Dish pick = KitchenRecipes.pick(server, Dish.World.NETHER, level.getRandom());
                helper.assertTrue(pick != null && pick.world() == Dish.World.NETHER && !KitchenRecipes.knows(server, pick), "Truhe im Nether: " + pick);
            }
            helper.assertTrue(RecipeCardLootModifier.kitchenOf(SiteKind.World.URMEER) == Dish.World.SEA
                    && RecipeCardLootModifier.kitchenOf(SiteKind.World.VOID) == null, "Küchen der Welten");
            helper.succeed();
        } finally {
            KitchenRecipes.forgetAll(server);
            done(helper, player);
        }
    }

    // =====================================================================================
    // Heldenstufe
    // =====================================================================================

    /**
     * Die Heldenstufe beginnt bei 0: Stufe 0 ohne Erfahrung, Stufe 1 nach 170, jede Stufe zählt so viele Punkte wie ihre Zahl, oben steht
     * Stufe 1000. Ein Held von davor behält die Zahl seiner Stufe und bekommt einen Punkt dazu. Der Ruhm „noch nicht bekannt“ ist −1.
     */
    private static void heroLevelZero(GameTestHelper helper) {
        helper.assertValueEqual(HeroLevel.levelFor(0), 0, "Stufe ohne Erfahrung");
        helper.assertValueEqual(HeroLevel.total(1), 170, "Erfahrung für Stufe 1");
        helper.assertValueEqual(HeroLevel.levelFor(169), 0, "knapp unter Stufe 1");
        helper.assertValueEqual(HeroLevel.levelFor(170), 1, "Stufe 1");
        helper.assertValueEqual(HeroLevel.pointsFor(0), 0, "Punkte auf Stufe 0");
        helper.assertValueEqual(HeroLevel.pointsFor(37), 37, "Punkte auf Stufe 37");
        helper.assertValueEqual(HeroLevel.levelFor(Integer.MAX_VALUE / 2), HeroLevel.MAX_LEVEL, "höchste Stufe");
        helper.assertValueEqual(HeroLevel.pointsFor(HeroLevel.MAX_LEVEL), HeroLevel.MAX_LEVEL, "Punkte auf der höchsten Stufe");
        for (int level = 1; level < HeroLevel.MAX_LEVEL; level += 37) {
            helper.assertTrue(HeroLevel.total(level + 1) > HeroLevel.total(level), "Die Kurve steigt nicht bei " + level);
            // von davor: dieselbe Zahl, ein Punkt mehr
            int before = HeroLevel.totalV6(level) + (HeroLevel.totalV6(level + 1) - HeroLevel.totalV6(level)) / 3;
            int after = HeroLevel.zeroBased(before);
            helper.assertValueEqual(HeroLevel.levelFor(after), level, "Stufe " + level + " nach dem Umrechnen");
            helper.assertValueEqual(HeroLevel.pointsFor(HeroLevel.levelFor(after)), level, "Punkte nach dem Umrechnen (Stufe " + level + ")");
        }
        helper.assertValueEqual(HeroLevel.levelFor(HeroLevel.zeroBased(HeroLevel.totalV6(HeroLevel.MAX_LEVEL))), HeroLevel.MAX_LEVEL,
                "die alte höchste Stufe");
        ServerPlayer player = player(helper);
        try {
            helper.assertTrue(player.getData(ModAttachments.HERO_FAME) <= 0, "Ruhm eines neuen Spielers: " + player.getData(ModAttachments.HERO_FAME));
            helper.succeed();
        } finally {
            done(helper, player);
        }
    }
}
