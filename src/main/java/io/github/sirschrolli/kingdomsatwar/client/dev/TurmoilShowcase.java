package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Belastungsprobe ({@code tools/werkstatt/umzug/getuemmel.sh}): jedes Wesen und jedes Ding der Mod einmal vor der Kamera – erst reglos, dann wach und im Streit miteinander, zum Schluss alle
 * durcheinander; danach jeder Gegenstand am Boden. Wer dabei auf dem Server oder auf dem Bildschirm einen Fehler wirft, steht mit Bericht im Protokoll (das Spiel läuft weiter).
 */
final class TurmoilShowcase {
    private static final int BATCH = 110;
    private static final List<EntityType<?>> TYPES = new ArrayList<>();
    private static volatile int ground;
    private static volatile boolean ready;

    private TurmoilShowcase() {}

    static void scene(Deque<Step> steps) {
        TYPES.clear();
        BuiltInRegistries.ENTITY_TYPE.stream().filter(type -> BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(KingdomsAtWar.MODID)).forEach(TYPES::add);
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.command("gamerule mob_griefing false"));
        server(steps, level -> {
            ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, 0, 0);
            // wer einen Fehler wirft, fliegt mit Bericht aus der Welt, statt das Spiel anzuhalten
            net.neoforged.neoforge.common.config.NeoForgeSyncedConfig.INSTANCE.removeErroringEntities.set(true);
            net.neoforged.neoforge.common.config.NeoForgeSyncedConfig.INSTANCE.removeErroringBlockEntities.set(true);
        });
        steps.add(Step.hud(false));
        for (int i = 0; i * BATCH < TYPES.size(); i++) {
            int from = i * BATCH;
            int to = Math.min(TYPES.size(), from + BATCH);
            steps.add((minecraft, ticks) -> {
                minecraft.player.connection.sendCommand("tp @s 0 " + (ground + 24) + " 34 180 42");
                return true;
            });
            steps.add(Step.waitTicks(10));
            server(steps, level -> spawn(level, TYPES.subList(from, to), 11, 5.0, true));
            steps.add(Step.waitTicks(50));
            steps.add(Step.screenshot("getuemmel_" + (i + 1)));
            server(steps, level -> wake(level));
            steps.add(Step.waitTicks(180));
            steps.add(Step.screenshot("getuemmel_" + (i + 1) + "_wach"));
            server(steps, level -> clear(level, "Gruppe " + from + " bis " + to));
            steps.add(Step.waitTicks(10));
        }
        server(steps, level -> spawn(level, TYPES, 20, 3.4, false));
        steps.add(Step.waitTicks(300));
        steps.add(Step.screenshot("getuemmel_alle"));
        steps.add(Step.waitTicks(300));
        server(steps, level -> clear(level, "alle"));
        server(steps, level -> {
            int n = 0;
            for (Item item : BuiltInRegistries.ITEM) {
                if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(KingdomsAtWar.MODID)) {
                    ItemEntity there = new ItemEntity(level, (n % 46 - 23) * 1.1, ground + 0.5, (n / 46 - 20) * 1.1, new ItemStack(item), 0.0, 0.0, 0.0);
                    there.setNeverPickUp();
                    level.addFreshEntity(there);
                    n++;
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Getümmel: {} Gegenstände am Boden", n);
        });
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("getuemmel_dinge"));
        server(steps, level -> clear(level, "Gegenstände"));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] Getümmel überstanden")));
    }

    private static void spawn(ServerLevel level, List<EntityType<?>> types, int wide, double apart, boolean still) {
        int n = 0;
        int there = 0;
        for (EntityType<?> type : types) {
            double x = (n % wide - (wide - 1) * 0.5) * apart;
            double z = (n / wide - (types.size() / wide) * 0.5) * apart;
            n++;
            try {
                Entity entity = type.create(level, EntitySpawnReason.COMMAND);
                if (entity == null) {
                    continue;
                }
                entity.snapTo(x, ground, z, level.getRandom().nextFloat() * 360.0f, 0.0f);
                if (entity instanceof Mob mob) {
                    mob.setNoAi(still);
                    mob.setPersistenceRequired();
                }
                if (entity instanceof TamableAnimal pet && level.getRandom().nextBoolean()) {
                    pet.tame(level.players().getFirst());
                }
                if (level.addFreshEntity(entity)) {
                    there++;
                }
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Getümmel: {} ließ sich nicht setzen", BuiltInRegistries.ENTITY_TYPE.getKey(type), e);
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Getümmel: {} von {} da", there, types.size());
    }

    private static List<Entity> all(ServerLevel level) {
        List<Entity> out = new ArrayList<>();
        level.getAllEntities().forEach(e -> {
            if (!(e instanceof Player)) {
                out.add(e);
            }
        });
        return out;
    }

    private static void wake(ServerLevel level) {
        for (Entity entity : all(level)) {
            if (entity instanceof Mob mob) {
                mob.setNoAi(false);
            }
        }
    }

    private static void clear(ServerLevel level, String what) {
        List<Entity> left = all(level);
        KingdomsAtWar.LOGGER.info("[Showcase] Getümmel: {} – danach {} Wesen, {} ms je Tick", what, left.size(),
                String.format(java.util.Locale.ROOT, "%.1f", level.getServer().getAverageTickTimeNanos() / 1.0e6));
        left.forEach(Entity::discard);
    }

    private static void server(Deque<Step> steps, java.util.function.Consumer<ServerLevel> what) {
        steps.add(Step.once(minecraft -> ready = false));
        steps.add(Step.server(level -> {
            try {
                what.accept(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Getümmel: gescheitert", e);
            }
            ready = true;
        }));
        steps.add(Step.until(() -> ready, 3000));
    }
}
