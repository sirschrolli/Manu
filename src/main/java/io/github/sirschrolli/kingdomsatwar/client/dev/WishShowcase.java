package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildWolf;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.StarWeaver;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Vorführung ({@code wuensche}, seit 1.0 Beta 5): die Wünsche aus dem Test. Ein Monster-Spawner in einem verfallenen Verlies, abgebaut
 * – über der Schnellleiste die 1000 Heldenerfahrung; ein Gang voller Spinnweben und Sternenspinnweben, mit der Gruftklinge
 * durchschnitten (die Klinge in der Hand), der Faden am Boden; ein Wolf, der Knochen frisst – erst Rauch, beim letzten Herzen.
 */
final class WishShowcase {
    private WishShowcase() {}

    private static ServerPlayer self(ServerLevel level) {
        return GreatTreeShowcase.self(level);
    }

    private static void hand(ServerLevel level, ItemStack stack) {
        self(level).setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    static void wishes(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
            minecraft.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            ShowcaseRunner.hideHand = false;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "gamerule advance_weather false",
                "difficulty peaceful", "time set 4000", "weather clear", "gamemode survival", "effect give @s minecraft:resistance infinite 4 true",
                "clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(Showcase.tp(0.5, 0.0, 0.5, 180.0f, 10.0f));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.server(GreatTreeShowcase::meadow));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> {
            ServerPlayer player = self(level);
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(42) + (HeroLevel.total(43) - HeroLevel.total(42)) / 3, List.of(), 0));
            player.setHealth(player.getMaxHealth());
        }));

        // ---- der Spawner im verfallenen Verlies: vorher, und abgebaut mit der Heldenerfahrung über der Schnellleiste
        if (Step.wanted("wu_spawner")) {
            steps.add(Step.server(level -> {
                dungeon(level, new BlockPos(0, Showcase.ground, -5));
                hand(level, new ItemStack(Items.DIAMOND_PICKAXE));
            }));
            steps.add(Showcase.tp(0.5, 0.0, -1.2, 180.0f, 24.0f));
            steps.add(Step.waitTicks(60));
            steps.add(Step.screenshot("wu_spawner_vorher"));
            steps.add(Step.hud(true));
            steps.add(Step.waitTicks(10));
            steps.add(Step.server(level -> self(level).gameMode.destroyBlock(new BlockPos(0, Showcase.ground, -5))));
            steps.add(Step.waitTicks(12));
            steps.add(GreatTreeShowcase.clear());
            steps.add(Step.screenshot("wu_spawner"));
            steps.add(Step.hud(false));
        }
        // ---- ein Gang voller Spinnweben (links Spinnweben, rechts Sternenspinnweben), mit der Gruftklinge durchschnitten
        if (Step.wanted("wu_netze")) {
            steps.add(Step.server(level -> {
                tunnel(level, 20, -2);
                hand(level, new ItemStack(BuiltInRegistries.ITEM.getValue(KingdomsAtWar.id("crypt_blade"))));
            }));
            steps.add(Showcase.tp(20.5, 0.0, 1.6, 180.0f, 7.0f));
            steps.add(Step.waitTicks(50));
            steps.add(Step.screenshot("wu_netze_vorher"));
            // mit der Leiste: nur dann zeichnet das Spiel die Hand mit der Klinge
            steps.add(Step.hud(true));
            steps.add(Step.server(level -> {
                ServerPlayer player = self(level);
                for (int z = -2; z >= -7; z--) {
                    for (int y = 0; y < 2; y++) {
                        player.gameMode.destroyBlock(new BlockPos(20, Showcase.ground + y, z));
                    }
                }
            }));
            steps.add(Step.waitTicks(25));
            steps.add(GreatTreeShowcase.clear());
            steps.add(Step.screenshot("wu_netze"));
            steps.add(Step.hud(false));
        }
        // ---- der Wolf: Knochen für Knochen – Rauch, und beim letzten Herzen
        if (Step.wanted("wu_wolf")) {
            steps.add(Step.server(level -> {
                AABB box = new AABB(32, Showcase.ground - 2, -12, 50, Showcase.ground + 6, 6);
                level.getEntitiesOfClass(Mob.class, box).forEach(Entity::discard);
                WildWolf wolf = ModEntities.WOLF.get().create(level, EntitySpawnReason.COMMAND);
                if (wolf != null) {
                    wolf.snapTo(40.5, Showcase.ground, -1.6, 0.0f, 0.0f);
                    wolf.setYHeadRot(0.0f);
                    wolf.setYBodyRot(0.0f);
                    wolf.setNoAi(true);
                    wolf.setBreed(WildWolf.Breed.TIMBER);
                    level.addFreshEntity(wolf);
                }
                hand(level, new ItemStack(Items.BONE, 12));
            }));
            steps.add(Showcase.tp(40.5, 0.0, 1.3, 180.0f, 22.0f));
            steps.add(Step.waitTicks(50));
            frozen(steps, level -> feed(level, 2), 3, "wu_wolf_rauch");
            frozen(steps, level -> feed(level, 10), 4, "wu_wolf_herz");
            steps.add(Step.server(level -> LOGGER.info("[Showcase] Wolf: {}", level.getEntitiesOfClass(WildWolf.class,
                    new AABB(36, Showcase.ground - 1, -6, 45, Showcase.ground + 3, 2)).stream()
                    .map(w -> (w.isTame() ? "zahm nach " : "wild nach ") + w.bonesFed() + " von " + w.bonesNeeded()).toList())));
        }
        steps.add(Step.server(level -> hand(level, ItemStack.EMPTY)));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = true;
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
        steps.add(Step.quit());
    }

    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    /** Knochen geben – höchstens so viele, bis der Wolf zahm ist. */
    private static void feed(ServerLevel level, int bones) {
        ServerPlayer player = self(level);
        for (WildWolf wolf : level.getEntitiesOfClass(WildWolf.class, new AABB(36, Showcase.ground - 1, -6, 45, Showcase.ground + 3, 2))) {
            for (int i = 0; i < bones && !wolf.isTame(); i++) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE, 12));
                wolf.mobInteract(player, InteractionHand.MAIN_HAND);
            }
        }
    }

    /** Bei stehender Zeit: auslösen, so viele Ticks laufen lassen, Bild. */
    private static void frozen(Deque<Step> steps, Consumer<ServerLevel> action, int ticks, String shot) {
        steps.add(Step.command("tick freeze"));
        steps.add(Step.waitTicks(3));
        steps.add(Step.server(action));
        steps.add(Step.waitTicks(2));
        steps.add(Step.command("tick step " + ticks));
        steps.add(Step.waitTicks(ticks + 6));
        steps.add(GreatTreeShowcase.clear());
        steps.add(Step.screenshot(shot));
        steps.add(Step.command("tick unfreeze"));
        steps.add(Step.waitTicks(2));
    }

    /** Ein verfallenes Verlies aus Bruchstein und bemoostem Bruchstein, oben offen, in der Mitte der Spawner mit einem Zombie. */
    private static void dungeon(ServerLevel level, BlockPos spawner) {
        RandomSource random = RandomSource.create(5150L);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                BlockPos floor = spawner.offset(dx, -1, dz);
                level.setBlock(floor, (random.nextInt(3) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState(), Block.UPDATE_CLIENTS);
                boolean wall = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                // vorn (zum Betrachter) und an den Ecken verfallen
                int height = !wall ? 0 : dz == 3 ? (Math.abs(dx) == 3 ? 1 : 0) : 2 + random.nextInt(2);
                for (int dy = 0; dy < 4; dy++) {
                    BlockPos at = spawner.offset(dx, dy, dz);
                    BlockState state = dy < height ? (random.nextInt(3) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState()
                            : Blocks.AIR.defaultBlockState();
                    level.setBlock(at, state, Block.UPDATE_CLIENTS);
                }
            }
        }
        level.setBlock(spawner, Blocks.SPAWNER.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(spawner) instanceof SpawnerBlockEntity entity) {
            entity.setEntityId(ModEntities.ZOMBIE.get(), RandomSource.create(spawner.asLong()));
        }
        level.setBlock(spawner.offset(-2, 0, -2), Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(spawner.offset(2, 0, -2), Blocks.COBWEB.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /**
     * Ein Gang aus Stein, drei breit und zwei hoch, sieben tief, voller Spinnweben: links Spinnweben, rechts Sternenspinnweben, in der
     * Mitte erst Spinnweben, hinten Sternenspinnweben.
     */
    private static void tunnel(ServerLevel level, int cx, int z0) {
        BlockState stone = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState web = Blocks.COBWEB.defaultBlockState();
        BlockState star = StarWeaver.STAR_WEB.get().defaultBlockState();
        for (int z = z0; z >= z0 - 6; z--) {
            for (int dx = -2; dx <= 2; dx++) {
                level.setBlock(new BlockPos(cx + dx, Showcase.ground - 1, z), stone, Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(cx + dx, Showcase.ground + 2, z), Math.abs(dx) <= 1 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : stone,
                        Block.UPDATE_CLIENTS);
                for (int y = 0; y < 2; y++) {
                    BlockState fill = Math.abs(dx) == 2 ? stone : dx < 0 ? web : dx > 0 ? star : z > z0 - 3 ? web : star;
                    level.setBlock(new BlockPos(cx + dx, Showcase.ground + y, z), fill, Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int y = -1; y < 3; y++) {
                level.setBlock(new BlockPos(cx + dx, Showcase.ground + y, z0 - 7), stone, Block.UPDATE_CLIENTS);
            }
        }
    }
}
