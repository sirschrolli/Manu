package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Tailoring;
import io.github.sirschrolli.kingdomsatwar.tailoring.Garment;
import io.github.sirschrolli.kingdomsatwar.tailoring.TailorTableMenu;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Disguise;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Verkleidung (3.7.7): Wappenrock und Umhang in Farbe und Wappen eines Reichs sind seine Farben (nur die Farbe, eine Kapuze
 * oder ein anderes Reich nicht); eine Wache greift den Eindringling in der Burg an – in den Farben ihres Reichs nicht („Unter falscher
 * Flagge“), enttarnt wieder, nach einem Tag nicht mehr; Misstrauen wächst bei einer Wache aus der Nähe bis zur Enttarnung (beim Ritter
 * doppelt so schnell, von fern gar nicht), vor dem Herrscher steht man „Bis vor den Thron“; wer einen der Ihren schlägt, ist enttarnt; der
 * Hauptmann lässt das Banner seines Reichs fallen.
 */
final class DisguiseGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COLORS =
            ModGameTests.TEST_FUNCTIONS.register("disguise_colors", () -> DisguiseGameTests::colors);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GUARD =
            ModGameTests.TEST_FUNCTIONS.register("disguise_guard", () -> DisguiseGameTests::guard);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SUSPICION =
            ModGameTests.TEST_FUNCTIONS.register("disguise_suspicion", () -> DisguiseGameTests::suspicion);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STRIKE =
            ModGameTests.TEST_FUNCTIONS.register("disguise_strike", () -> DisguiseGameTests::strike);

    private DisguiseGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(COLORS, GUARD, SUSPICION, STRIKE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Kleidungsstück in Farbe und Wappen des Banners (wie vom Schneidertisch). */
    private static ItemStack garment(Garment garment, ItemStack banner) {
        return TailorTableMenu.tailor(new ItemStack(Tailoring.get(garment).get()), banner);
    }

    private static void wear(ServerPlayer player, AccessorySlot slot, ItemStack stack) {
        WornAccessories.set(player, WornAccessories.of(player).with(slot.first(), stack));
    }

    private static RealmWarriorEntity warrior(GameTestHelper helper, WarriorRole role, Realm realm, BlockPos relative) {
        ServerLevel level = helper.getLevel();
        RealmWarriorEntity warrior = ModEntities.REALM_WARRIORS.get(role).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        helper.assertTrue(warrior != null, "Kein Krieger: " + role);
        warrior.setRealm(realm);
        BlockPos at = helper.absolutePos(relative);
        warrior.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        warrior.setNoAi(true);
        level.addFreshEntity(warrior);
        return warrior;
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    // =====================================================================================

    /**
     * Die Farben: Ein Wappenrock mit dem Banner von Rabenstein trägt dessen Farben – nicht die von Eisenmark; nur in der Farbe (ein schlichtes
     * Banner) nicht, eine Kapuze mit dem Wappen auch nicht; der Umhang mit dem Wappen schon.
     */
    private static void colors(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(2, 1, 2), 0.0f);
        try {
            ItemStack banner = Realm.RABENSTEIN.banner(level.registryAccess());
            wear(player, AccessorySlot.TABARD, garment(Garment.TABARD, banner));
            helper.assertTrue(Disguise.wears(level, player, Realm.RABENSTEIN), "Der Wappenrock mit dem Banner von Rabenstein ist nicht dessen Farbe");
            helper.assertFalse(Disguise.wears(level, player, Realm.EISENMARK), "Der Wappenrock von Rabenstein gilt für Eisenmark");
            wear(player, AccessorySlot.TABARD, garment(Garment.TABARD, new ItemStack(Blocks.BANNER.pick(Realm.RABENSTEIN.field()).asItem())));
            helper.assertFalse(Disguise.wears(level, player, Realm.RABENSTEIN), "Nur die Farbe reicht schon");
            wear(player, AccessorySlot.TABARD, ItemStack.EMPTY);
            wear(player, AccessorySlot.HOOD, garment(Garment.HOOD, banner));
            helper.assertFalse(Disguise.wears(level, player, Realm.RABENSTEIN), "Die Kapuze reicht schon");
            wear(player, AccessorySlot.CLOAK, garment(Garment.CLOAK, banner));
            helper.assertTrue(Disguise.wears(level, player, Realm.RABENSTEIN), "Der Umhang mit dem Wappen zählt nicht");
            BannerPatternLayers arms = Realm.RABENSTEIN.heraldry(level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN));
            helper.assertTrue(!arms.layers().isEmpty() && arms.equals(banner.get(DataComponents.BANNER_PATTERNS)), "Das Banner hat nicht das Wappen");
            helper.succeed();
        } finally {
            leave(player);
        }
    }

    /**
     * Die Wache: In der Burg greift sie den Eindringling an; in den Farben ihres Reichs nicht (und „Unter falscher Flagge“); enttarnt wieder;
     * ist der Tag vorbei, täuscht die Verkleidung sie wieder.
     */
    private static void guard(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos home = helper.absolutePos(new BlockPos(4, 1, 4));
        RealmWarriorEntity guard = warrior(helper, WarriorRole.FOOTMAN, Realm.SILBERAU, new BlockPos(4, 1, 4));
        guard.setPost(home, home);
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(7, 1, 4), 90.0f);
        try {
            helper.assertTrue(guard.isIntruder(player), "Die Wache greift den Eindringling nicht an");
            wear(player, AccessorySlot.TABARD, garment(Garment.TABARD, Realm.SILBERAU.banner(level.registryAccess())));
            helper.assertFalse(guard.isIntruder(player), "Die Wache erkennt ihn in den Farben ihres Reichs");
            helper.assertTrue(done(player, "kingdoms/false_colors"), "Kein „Unter falscher Flagge“");
            Disguise.unmask(level, player, Realm.SILBERAU);
            helper.assertTrue(Disguise.burnt(level, player, Realm.SILBERAU), "Nicht enttarnt");
            helper.assertTrue(guard.isIntruder(player), "Enttarnt lässt ihn die Wache in Ruhe");
            Map<String, Long> burnt = new HashMap<>(player.getData(ModAttachments.DISGUISE_BURNT));
            burnt.put(Realm.SILBERAU.id(), level.getGameTime() - 1L);
            player.setData(ModAttachments.DISGUISE_BURNT, burnt);
            helper.assertFalse(guard.isIntruder(player), "Nach dem Tag erkennt ihn die Wache noch immer");
            guard.discard();
            helper.succeed();
        } finally {
            leave(player);
        }
    }

    /**
     * Das Misstrauen: Neben einem Fußknecht reichen elf Sekunden nicht, die zwölfte enttarnt; beim Ritter schon die sechste; von fern
     * wächst es nicht. Vor dem Herrscher eines Reichs im Krieg steht man „Bis vor den Thron“.
     */
    private static void suspicion(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RealmWarriorEntity footman = warrior(helper, WarriorRole.FOOTMAN, Realm.DORNFELS, new BlockPos(1, 1, 1));
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(1, 1, 3), 180.0f);
        try {
            wear(player, AccessorySlot.TABARD, garment(Garment.TABARD, Realm.DORNFELS.banner(level.registryAccess())));
            for (int i = 0; i < Disguise.LIMIT - 1; i++) {
                Disguise.watch(level, player);
            }
            helper.assertTrue(Disguise.suspicion(player) == Disguise.LIMIT - 1, "Misstrauen nach elf Sekunden: " + Disguise.suspicion(player));
            helper.assertFalse(Disguise.burnt(level, player, Realm.DORNFELS), "Schon nach elf Sekunden enttarnt");
            Disguise.watch(level, player);
            helper.assertTrue(Disguise.burnt(level, player, Realm.DORNFELS), "Nach zwölf Sekunden nicht enttarnt");
            helper.assertTrue(Disguise.suspicion(player) == 0, "Das Misstrauen bleibt nach der Enttarnung");
            footman.discard();

            // der Ritter schaut genauer hin
            RealmWarriorEntity knight = warrior(helper, WarriorRole.KNIGHT, Realm.EISENMARK, new BlockPos(1, 1, 1));
            wear(player, AccessorySlot.TABARD, garment(Garment.TABARD, Realm.EISENMARK.banner(level.registryAccess())));
            for (int i = 0; i < Disguise.LIMIT / 2 - 1; i++) {
                Disguise.watch(level, player);
            }
            helper.assertFalse(Disguise.burnt(level, player, Realm.EISENMARK), "Der Ritter enttarnt zu früh");
            Disguise.watch(level, player);
            helper.assertTrue(Disguise.burnt(level, player, Realm.EISENMARK), "Der Ritter enttarnt nicht nach sechs Sekunden");
            knight.discard();

            // seit 2.0: Der Hund riecht ihn – außer er bekommt ein Stück Fleisch
            io.github.sirschrolli.kingdomsatwar.entity.realm.WarHoundEntity hound =
                    (io.github.sirschrolli.kingdomsatwar.entity.realm.WarHoundEntity) warrior(helper, WarriorRole.HOUND, Realm.DORNFELS, new BlockPos(1, 1, 1));
            player.setData(ModAttachments.DISGUISE_BURNT, new HashMap<>());
            wear(player, AccessorySlot.TABARD, garment(Garment.TABARD, Realm.DORNFELS.banner(level.registryAccess())));
            helper.assertTrue(hound.suspects(level, player), "Der Hund riecht nichts");
            Disguise.watch(level, player);
            helper.assertTrue(Disguise.suspicion(player) == 3, "Misstrauen neben dem Hund: " + Disguise.suspicion(player));
            player.getAbilities().instabuild = false;
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.BEEF, 2));
            Object fed = hound.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND, hound.position());
            helper.assertTrue(player.getMainHandItem().getCount() == 1 && hound.befriended(player) && !hound.suspects(level, player), "Das Fleisch besticht den Hund nicht ("
                    + fed + ", noch " + player.getMainHandItem().getCount() + " Stück, Ziel " + hound.getTarget() + ", gefüttert " + hound.befriended(player) + ")");
            Disguise.calm(player);
            Disguise.watch(level, player);
            helper.assertTrue(Disguise.suspicion(player) == 0, "Der satte Hund bellt immer noch: " + Disguise.suspicion(player));
            hound.discard();

            // von fern: kein Misstrauen
            RealmWarriorEntity far = warrior(helper, WarriorRole.KNIGHT, Realm.RABENSTEIN, new BlockPos(8, 1, 8));
            wear(player, AccessorySlot.TABARD, garment(Garment.TABARD, Realm.RABENSTEIN.banner(level.registryAccess())));
            for (int i = 0; i < 3; i++) {
                Disguise.watch(level, player);
            }
            helper.assertTrue(Disguise.suspicion(player) == 0, "Misstrauen von fern: " + Disguise.suspicion(player));
            far.discard();

            // vor dem Thron
            helper.assertFalse(done(player, "kingdoms/throne_spy"), "„Bis vor den Thron“ ohne Thron");
            Diplomacy.war(level, Realm.SILBERAU, player.getUUID());
            RealmWarriorEntity lord = warrior(helper, WarriorRole.LORD, Realm.SILBERAU, new BlockPos(1, 1, 1));
            wear(player, AccessorySlot.TABARD, garment(Garment.TABARD, Realm.SILBERAU.banner(level.registryAccess())));
            Disguise.watch(level, player);
            helper.assertTrue(done(player, "kingdoms/throne_spy"), "Kein „Bis vor den Thron“");
            lord.discard();
            helper.succeed();
        } finally {
            leave(player);
        }
    }

    /** Wer in den Farben eines Reichs einen der Ihren schlägt, ist enttarnt; der Hauptmann lässt das Banner seines Reichs fallen. */
    private static void strike(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RealmWarriorEntity footman = warrior(helper, WarriorRole.FOOTMAN, Realm.RABENSTEIN, new BlockPos(2, 1, 2));
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(2, 1, 5), 180.0f);
        try {
            wear(player, AccessorySlot.TABARD, garment(Garment.TABARD, Realm.RABENSTEIN.banner(level.registryAccess())));
            footman.hurtServer(level, player.damageSources().playerAttack(player), 1.0f);
            helper.assertTrue(Disguise.burnt(level, player, Realm.RABENSTEIN), "Wer zuschlägt, bleibt unerkannt");
            footman.discard();

            // ein Hauptmann ergibt sich mitunter, statt zu fallen (Diplomacy.CAPTAIN_YIELDS) – dann der nächste
            RealmWarriorEntity captain = null;
            boolean hit = false;
            for (int i = 0; i < 12 && (captain == null || captain.hasYielded()); i++) {
                if (captain != null) {
                    captain.discard();   // wer sich ergibt, lässt nichts fallen (Waffe und Schild bleiben beim Reich)
                }
                captain = warrior(helper, WarriorRole.CAPTAIN, Realm.EISENMARK, new BlockPos(6, 1, 6));
                hit = captain.hurtServer(level, player.damageSources().playerAttack(player), 1000.0f);
            }
            helper.assertTrue(captain.isDeadOrDying(), "Der Hauptmann lebt noch (" + captain.getHealth() + " von " + captain.getMaxHealth()
                    + ", getroffen: " + hit + ", ergeben: " + captain.hasYielded() + ")");
            BannerPatternLayers arms = Realm.EISENMARK.heraldry(level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN));
            List<ItemEntity> banners = level.getEntitiesOfClass(ItemEntity.class, new AABB(captain.blockPosition()).inflate(3.0),
                    item -> arms.equals(item.getItem().get(DataComponents.BANNER_PATTERNS)));
            helper.assertTrue(banners.size() == 1, "Der Hauptmann lässt nicht das Banner seines Reichs fallen: " + banners.size());
            banners.forEach(ItemEntity::discard);
            helper.succeed();
        } finally {
            leave(player);
        }
    }
}
