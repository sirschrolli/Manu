package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModPotions;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.BrewingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Tränke von 2.0: Jede Zutat macht aus einem seltsamen Trank den richtigen Trank, Redstone und Glowstone verlängern und
 * verstärken, Schießpulver und Drachenatem machen Wurf- und Verweiltränke; die Wirkungen tun, was sie sollen (Steinhaut gibt
 * Rüstung, Gluthaut hält Feuer ab, Läuterung vertreibt Gift, Sternenschritt hebt die Schritthöhe, Feenglück gibt Glück).
 */
final class PotionGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();

    static {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("potion_brewing", () -> PotionGameTests::brewing));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("potion_effects", () -> PotionGameTests::effects));
    }

    private PotionGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static ItemStack potion(Item container, Holder<Potion> potion) {
        return PotionContents.createItemStack(container, potion);
    }

    private static Optional<Holder<Potion>> brew(ServerLevel level, ItemStack input, Item reagent, Item expectContainer) {
        RecipeManager.CachedCheck<BrewingInput, BrewingRecipe> check = RecipeManager.createCheck(RecipeType.BREWING);
        BrewingInput brewing = new BrewingInput(input, new ItemStack(reagent));
        Optional<RecipeHolder<BrewingRecipe>> recipe = check.getRecipeFor(brewing, level);
        if (recipe.isEmpty()) {
            return Optional.empty();
        }
        ItemStack out = recipe.get().value().assemble(brewing);
        if (!out.is(expectContainer)) {
            return Optional.empty();
        }
        PotionContents contents = out.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
        return contents == null ? Optional.empty() : contents.potion();
    }

    private static void expect(GameTestHelper helper, ServerLevel level, Item container, Holder<Potion> from, Item reagent, Holder<Potion> to,
            Item outContainer) {
        Optional<Holder<Potion>> result = brew(level, potion(container, from), reagent, outContainer);
        helper.assertTrue(result.isPresent() && result.get().is(to.unwrapKey().orElseThrow()),
                container + " " + from.getRegisteredName() + " + " + reagent + " ergibt nicht " + to.getRegisteredName() + " (" + result + ")");
    }

    private static void brewing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Object[][] mixes = {
                {io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.GLOW_JELLY.get(), ModPotions.DEEP_BREATH, ModPotions.LONG_DEEP_BREATH,
                        ModPotions.STRONG_DEEP_BREATH},
                {io.github.sirschrolli.kingdomsatwar.registry.Minerals.SALT.get(), ModPotions.STONE_SKIN, ModPotions.LONG_STONE_SKIN, ModPotions.STRONG_STONE_SKIN},
                {io.github.sirschrolli.kingdomsatwar.registry.Cuisine.CHAOS_BEANS.get(), ModPotions.CHAOS_FRENZY, ModPotions.LONG_CHAOS_FRENZY,
                        ModPotions.STRONG_CHAOS_FRENZY},
                {io.github.sirschrolli.kingdomsatwar.registry.Cuisine.STARFRUIT.get(), ModPotions.STAR_STRIDE, ModPotions.LONG_STAR_STRIDE,
                        ModPotions.STRONG_STAR_STRIDE},
                {io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_DUST.get(), ModPotions.FAE_FORTUNE, ModPotions.LONG_FAE_FORTUNE,
                        ModPotions.STRONG_FAE_FORTUNE},
                {io.github.sirschrolli.kingdomsatwar.registry.Cuisine.EMBER_PEPPER.get(), ModPotions.EMBER_SKIN, ModPotions.LONG_EMBER_SKIN,
                        ModPotions.STRONG_EMBER_SKIN},
                {io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ.get(), ModPotions.PURIFICATION, ModPotions.LONG_PURIFICATION,
                        ModPotions.STRONG_PURIFICATION},
        };
        for (Object[] mix : mixes) {
            Item reagent = (Item) mix[0];
            @SuppressWarnings("unchecked") Holder<Potion> base = (Holder<Potion>) mix[1];
            @SuppressWarnings("unchecked") Holder<Potion> longer = (Holder<Potion>) mix[2];
            @SuppressWarnings("unchecked") Holder<Potion> stronger = (Holder<Potion>) mix[3];
            for (Item container : List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION)) {
                expect(helper, level, container, Potions.AWKWARD, reagent, base, container);
                expect(helper, level, container, base, Items.REDSTONE, longer, container);
                expect(helper, level, container, base, Items.GLOWSTONE_DUST, stronger, container);
            }
            expect(helper, level, Items.POTION, base, Items.GUNPOWDER, base, Items.SPLASH_POTION);
            expect(helper, level, Items.SPLASH_POTION, stronger, Items.DRAGON_BREATH, stronger, Items.LINGERING_POTION);
        }
        helper.succeed();
    }

    private static void effects(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        Mob mob = ModEntities.FARM_PIG.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        helper.assertTrue(mob != null, "kein Testtier");
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        mob.setNoAi(true);
        level.addFreshEntity(mob);
        double armor = mob.getAttributeValue(Attributes.ARMOR);
        mob.addEffect(new MobEffectInstance(ModEffects.STONE_SKIN, 200, 0));
        helper.assertTrue(mob.getAttributeValue(Attributes.ARMOR) >= armor + 4.0, "Steinhaut gibt keine Rüstung");
        double step = mob.getAttributeValue(Attributes.STEP_HEIGHT);
        mob.addEffect(new MobEffectInstance(ModEffects.STAR_STRIDE, 200, 0));
        helper.assertTrue(mob.getAttributeValue(Attributes.STEP_HEIGHT) >= step + 0.5, "Sternenschritt hebt die Schritthöhe nicht");
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.addEffect(new MobEffectInstance(ModEffects.FAE_FORTUNE, 200, 1));
        helper.assertTrue(player.getAttributeValue(Attributes.LUCK) >= 3.0, "Feenglück gibt kein Glück");
        mob.addEffect(new MobEffectInstance(ModEffects.EMBER_SKIN, 200, 0));
        float health = mob.getHealth();
        mob.hurtServer(level, level.damageSources().inFire(), 4.0f);
        helper.assertTrue(mob.getHealth() >= health, "Gluthaut hält Feuer nicht ab");
        mob.addEffect(new MobEffectInstance(MobEffects.POISON, 400, 0));
        mob.addEffect(new MobEffectInstance(ModEffects.PURIFICATION, 400, 1));
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(!mob.hasEffect(MobEffects.POISON), "Läuterung vertreibt das Gift nicht");
            mob.discard();
            helper.succeed();
        });
    }
}
