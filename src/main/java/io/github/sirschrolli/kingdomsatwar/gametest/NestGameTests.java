package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.Spiderling;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.WebWeaver;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.nest.CocoonBlock;
import io.github.sirschrolli.kingdomsatwar.nest.SpiderEggsBlock;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.NestGear;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Das Spinnennest (3.3.4): Das Gelege schlüpft erst, wenn ein Spieler im Überlebensmodus nahe kommt – zwei, drei Spinnlinge fallen über
 * ihn her, zurück bleibt die Hülle – und braucht festen Boden. Der Kokon hängt nur unter etwas, das ihn trägt (Stein oder ein Netz),
 * liegt quer, wenn man ihn dreht, und gibt her, was vom Opfer blieb (mit Behutsamkeit sich selbst). Die Weberin spannt Netze um ihr
 * Ziel, die nach ein paar Augenblicken vergehen; ihr und den Spinnlingen schadet kein Gift.
 */
final class NestGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EGGS =
            ModGameTests.TEST_FUNCTIONS.register("nest_eggs", () -> NestGameTests::eggs);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COCOON =
            ModGameTests.TEST_FUNCTIONS.register("nest_cocoon", () -> NestGameTests::cocoon);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WEAVER =
            ModGameTests.TEST_FUNCTIONS.register("nest_weaver", () -> NestGameTests::weaver);

    private NestGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(EGGS, COCOON, WEAVER)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 240, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein Boden aus Stein (y = 0), darüber frei; keine Wesen außer Spielern. */
    private static void floor(GameTestHelper helper, int height) {
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                for (int y = 1; y <= height; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        for (Entity e : helper.getLevel().getEntities((Entity) null, new AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(9.0, 9.0, 9.0),
                e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
    }

    private static void finish(GameTestHelper helper, List<String> problems) {
        if (problems.isEmpty()) {
            helper.succeed();
        } else {
            helper.fail(String.join("; ", problems));
        }
    }

    // =====================================================================================
    // das Gelege
    // =====================================================================================

    private static void eggs(GameTestHelper helper) {
        floor(helper, 5);
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        BlockPos eggs = new BlockPos(4, 1, 4);
        helper.setBlock(eggs, NestGear.SPIDER_EGGS.get().defaultBlockState());
        // ein zweites Gelege verliert seinen Boden: Es zerfällt
        BlockPos loose = new BlockPos(1, 1, 7);
        helper.setBlock(loose, NestGear.SPIDER_EGGS.get().defaultBlockState());
        helper.setBlock(loose.below(), Blocks.AIR);
        if (!helper.getBlockState(loose).isAir()) {
            problems.add("Ein Gelege ohne Boden blieb liegen");
        }
        // die Beute: mit Behutsamkeit das Gelege (geschlüpft nichts), sonst Fäden
        BlockState fresh = NestGear.SPIDER_EGGS.get().defaultBlockState();
        ItemStack careful = silkTouch(level, Items.SHEARS);
        BlockPos at = helper.absolutePos(eggs);
        if (Block.getDrops(fresh, level, at, null, null, careful).stream().noneMatch(s -> s.is(NestGear.SPIDER_EGGS.get().asItem()))) {
            problems.add("Mit Behutsamkeit gibt das Gelege sich nicht selbst");
        }
        if (Block.getDrops(fresh.setValue(SpiderEggsBlock.HATCHED, true), level, at, null, null, careful).stream()
                .anyMatch(s -> s.is(NestGear.SPIDER_EGGS.get().asItem()))) {
            problems.add("Ein geschlüpftes Gelege gibt mit Behutsamkeit ein frisches");
        }
        if (Block.getDrops(fresh, level, at, null).stream().noneMatch(s -> s.is(Items.STRING))) {
            problems.add("Ohne Behutsamkeit gibt das Gelege keine Fäden");
        }

        ServerPlayer hero = MageGameTests.survivalPlayer(helper, "Eiersammler", new EmbeddedChannel[1], 0);
        DungeonGameTests.vulnerable(hero);
        // erst weit weg (mehr als drei Blöcke): nichts geschieht
        DungeonGameTests.teleport(hero, helper.absolutePos(new BlockPos(8, 1, 8)));
        helper.runAfterDelay(30, () -> {
            if (helper.getBlockState(eggs).getValue(SpiderEggsBlock.HATCHED)) {
                problems.add("Das Gelege schlüpfte, obwohl niemand nahe war");
            }
            // dann nahe heran
            DungeonGameTests.teleport(hero, helper.absolutePos(new BlockPos(6, 1, 4)));
        });
        helper.runAfterDelay(60, () -> {
            BlockState state = helper.getBlockState(eggs);
            if (!state.is(NestGear.SPIDER_EGGS.get()) || !state.getValue(SpiderEggsBlock.HATCHED)) {
                problems.add("Das Gelege schlüpfte nicht (" + state + ")");
            }
            List<Spiderling> brood = level.getEntitiesOfClass(Spiderling.class, new AABB(helper.absolutePos(eggs)).inflate(8.0));
            if (brood.size() < 2 || brood.size() > 3) {
                problems.add(brood.size() + " Spinnlinge statt zwei oder drei");
            }
            if (brood.stream().noneMatch(s -> s.getTarget() == hero)) {
                problems.add("Die Spinnlinge fallen nicht über den Spieler her");
            }
            brood.forEach(Entity::discard);
            level.getServer().getPlayerList().remove(hero);
            finish(helper, problems);
        });
    }

    private static ItemStack silkTouch(ServerLevel level, net.minecraft.world.item.Item item) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
        return stack;
    }

    // =====================================================================================
    // der Kokon
    // =====================================================================================

    private static void cocoon(GameTestHelper helper) {
        floor(helper, 6);
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        Block cocoon = NestGear.SILK_COCOON.get();
        BlockState hanging = cocoon.defaultBlockState().setValue(CocoonBlock.HANGING, true);
        // unter Stein und unter einem Netz hängt er; in der Luft nicht
        BlockPos ceiling = new BlockPos(2, 4, 2);
        helper.setBlock(ceiling, Blocks.STONE);
        helper.setBlock(ceiling.below(), hanging);
        BlockPos web = new BlockPos(6, 4, 2);
        helper.setBlock(web, Blocks.COBWEB);
        helper.setBlock(web.below(), hanging);
        if (hanging.canSurvive(level, helper.absolutePos(new BlockPos(4, 2, 6)))) {
            problems.add("Ein Kokon hängt in der Luft");
        }
        if (!helper.getBlockState(ceiling.below()).is(cocoon) || !helper.getBlockState(web.below()).is(cocoon)) {
            problems.add("Unter Stein oder Netz hält kein Kokon");
        }
        helper.setBlock(ceiling, Blocks.AIR);
        if (!helper.getBlockState(ceiling.below()).isAir()) {
            problems.add("Der Kokon hängt weiter, obwohl ihm die Decke fehlt");
        }
        // liegend: quer zur Achse, gedreht um 90 Grad längs der anderen
        BlockState lying = cocoon.defaultBlockState().setValue(CocoonBlock.HANGING, false).setValue(CocoonBlock.AXIS, Direction.Axis.X);
        BlockPos floor = new BlockPos(4, 1, 6);
        helper.setBlock(floor, lying);
        AABB box = helper.getBlockState(floor).getShape(level, helper.absolutePos(floor)).bounds();
        if (box.getXsize() <= box.getZsize() || box.maxY > 0.5) {
            problems.add("Der liegende Kokon liegt nicht längs der Achse X (" + box + ")");
        }
        if (lying.rotate(Rotation.CLOCKWISE_90).getValue(CocoonBlock.AXIS) != Direction.Axis.Z) {
            problems.add("Gedreht liegt der Kokon nicht längs der Achse Z");
        }
        if (!lying.canSurvive(level, helper.absolutePos(floor)) || lying.canSurvive(level, helper.absolutePos(new BlockPos(4, 3, 6)))) {
            problems.add("Der liegende Kokon braucht keinen Boden");
        }
        // die Beute: mit Behutsamkeit sich selbst, sonst ein, zwei Dinge, die vom Opfer blieben
        BlockPos at = helper.absolutePos(floor);
        if (Block.getDrops(lying, level, at, null, null, silkTouch(level, Items.SHEARS)).stream().noneMatch(s -> s.is(cocoon.asItem()))) {
            problems.add("Mit Behutsamkeit gibt der Kokon sich nicht selbst");
        }
        int found = 0;
        for (int k = 0; k < 20; k++) {
            List<ItemStack> drops = Block.getDrops(lying, level, at, null);
            if (drops.stream().anyMatch(s -> s.is(cocoon.asItem()))) {
                problems.add("Ohne Behutsamkeit gibt der Kokon sich selbst");
                break;
            }
            found += drops.isEmpty() ? 0 : 1;
        }
        if (found < 20) {
            problems.add("Ein aufgeschnittener Kokon gab nichts her (" + (20 - found) + " von 20 Mal)");
        }
        finish(helper, problems);
    }

    // =====================================================================================
    // die Weberin
    // =====================================================================================

    private static void weaver(GameTestHelper helper) {
        floor(helper, 5);
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        WebWeaver weaver = (WebWeaver) helper.spawn(ModEntities.WEB_WEAVER.get(), new BlockPos(2, 1, 4));
        weaver.setPersistenceRequired();
        Mob target = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos(6, 1, 4));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
        target.setHealth(400.0f);
        Spiderling spiderling = (Spiderling) helper.spawnWithNoFreeWill(ModEntities.SPIDERLING.get(), new BlockPos(2, 1, 1));
        BlockPos center = helper.absolutePos(new BlockPos(6, 1, 4));
        helper.runAfterDelay(2, () -> {
            weaver.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
            spiderling.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
            if (weaver.hasEffect(MobEffects.POISON) || spiderling.hasEffect(MobEffects.POISON)) {
                problems.add("Gift schadet Weberin oder Spinnling");
            }
            weaver.resetCooldowns();
            weaver.force(1, target);
        });
        helper.runAfterDelay(50, () -> {
            int webs = webs(level, center);
            if (webs < 1) {
                problems.add("Die Netzfalle spannte keine Netze um das Ziel");
            }
            // (danach spuckt sie nicht weiter – ihr Spucknetz bliebe sonst kurz unter dem Ziel liegen)
            weaver.discard();
            level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.entity.monster.MonsterShot.class,
                    new AABB(center).inflate(12.0)).forEach(Entity::discard);
        });
        helper.runAfterDelay(60 + WebWeaver.TRAP_TICKS + 20, () -> {
            int webs = webs(level, center);
            if (webs > 0) {
                problems.add(webs + " Netze der Falle vergingen nicht");
            }
            weaver.discard();
            target.discard();
            spiderling.discard();
            finish(helper, problems);
        });
    }

    /** Wie viele Netze rings um diese Stelle (drei mal drei, zwei hoch) gespannt sind. */
    private static int webs(ServerLevel level, BlockPos center) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 1, 1))) {
            if (level.getBlockState(pos).is(Blocks.COBWEB)) {
                count++;
            }
        }
        return count;
    }
}
