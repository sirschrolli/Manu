package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.quest.QuestScreen;
import io.github.sirschrolli.kingdomsatwar.entity.villager.GuildHerald;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.quest.Quest;
import io.github.sirschrolli.kingdomsatwar.quest.QuestLog;
import io.github.sirschrolli.kingdomsatwar.quest.QuestTemplate;
import io.github.sirschrolli.kingdomsatwar.quest.Quests;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.EndBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Der Gildenherold ({@code herold}, 2.0): in einem echten Dorf gesucht (er steht auf dem Platz), aus der Nähe und von weiter weg,
 * dann seine Auftragstafel (Angebote mit Belohnung und Schmuckstück, eigene Aufträge mit Fortschritt), ein Tooltip, die
 * Anzeige beim Jagen und die Nachricht nach dem Abgeben.
 */
final class HeraldShowcase {
    private HeraldShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static GuildHerald herald(ServerLevel level, double[] c) {
        AABB box = new AABB(c[0] - 48, c[2] - 24, c[1] - 48, c[0] + 48, c[2] + 24, c[1] + 48);
        List<GuildHerald> found = level.getEntitiesOfClass(GuildHerald.class, box);
        return found.isEmpty() ? null : found.getFirst();
    }

    /** Stellt den Spieler {@code distance} Blöcke vor den Herold (wo frei ist und man ihn sieht) und dreht beide zueinander. */
    private static boolean face(ServerLevel level, ServerPlayer player, GuildHerald herald, double distance, double up, float pitch) {
        Vec3 hp = herald.position();
        Vec3 eye = hp.add(0, 1.5, 0);
        for (int k = 0; k < 24; k++) {
            double a = Math.toRadians(180.0 + k * 15.0);
            double dx = -Math.sin(a);
            double dz = Math.cos(a);
            Vec3 at = new Vec3(hp.x + dx * distance, hp.y + up, hp.z + dz * distance);
            BlockPos foot = BlockPos.containing(at);
            if (!level.getBlockState(foot).isAir() || !level.getBlockState(foot.above()).isAir()) {
                continue;
            }
            Vec3 from = at.add(0, 1.62, 0);
            if (level.clip(new ClipContext(from, eye, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) {
                continue;
            }
            float yaw = (float) Math.toDegrees(Math.atan2(-(hp.x - at.x), hp.z - at.z));
            player.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, pitch, true);
            float back = yaw + 180.0f;
            herald.setYRot(back);
            herald.setYHeadRot(back);
            herald.setYBodyRot(back);
            return true;
        }
        return false;
    }

    /** Setzt die Maus (in Oberflächen-Einheiten, vom Bildschirmmittelpunkt aus). */
    private static void hover(Minecraft minecraft, double fromCenterX, double fromCenterY) {
        double scale = minecraft.getWindow().getGuiScale();
        double x = (minecraft.getWindow().getGuiScaledWidth() / 2.0 + fromCenterX) * scale;
        double y = (minecraft.getWindow().getGuiScaledHeight() / 2.0 + fromCenterY) * scale;
        try {
            for (String name : new String[] {"xpos", "ypos"}) {
                java.lang.reflect.Field field = minecraft.mouseHandler.getClass().getDeclaredField(name);
                field.setAccessible(true);
                field.setDouble(minecraft.mouseHandler, name.equals("xpos") ? x : y);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Quest quest(QuestTemplate template, int amount, int progress, int coins, int experience, int reputation, ItemStack bonus) {
        return new Quest(template.id(), amount, progress, coins, experience, reputation, bonus);
    }

    static void herald(Deque<Step> steps) {
        double[] c = new double[6];
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(10)));
        for (String command : new String[] {"time set 5200", "gamerule advance_time false", "weather clear", "gamerule spawn_mobs false",
                "gamemode survival", "effect give @s minecraft:resistance infinite 4 true"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(level -> VillageShowcase.locate(level, VillageStyle.TIMBER, c)));
        steps.add(Step.until(() -> c[3] != 0, 4000));
        steps.add(Step.once(minecraft -> {
            if (c[3] > 0 && minecraft.player != null) {
                minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.1f %.1f %.1f 0 30", c[0], c[2] + 12, c[1] - 12));
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.waitTicks(40));
        // der Herold auf dem Platz: von weiter weg, dann aus der Nähe
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            GuildHerald herald = herald(level, c);
            if (herald == null) {
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Kein Gildenherold im Dorf gefunden");
                return;
            }
            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Gildenherold {} bei {} (Platz {} {})", herald.title().getString(),
                    herald.blockPosition(), c[0], c[1]);
            herald.setNoAi(true);
            face(level, player(any), herald, 7.5, 1.5, 12.0f);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.screenshot("herold_1platz"));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            GuildHerald herald = herald(level, c);
            if (herald != null) {
                face(level, player(any), herald, 2.6, 0.0, 4.0f);
            }
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("herold_2nah"));

        // die Auftragstafel: Heldenstufe 40 (Aufträge der zweiten und dritten Stufe), drei eigene Aufträge
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = any.getServer().overworld();
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(41) + 1200, player.getData(ModAttachments.HERO).talents(), 0));
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.WHEAT, 26));
            player.getInventory().setItem(1, new ItemStack(EndBlocks.ENDERWOOD_LOG.get(), 16));
            player.getInventory().setItem(2, new ItemStack(Items.IRON_SWORD));
            player.getInventory().setSelectedSlot(2);
            List<Quest> offers = List.of(
                    quest(QuestTemplate.CROWN_JEWELS, 4, 0, 117, 520, 8, ItemStack.EMPTY),
                    quest(QuestTemplate.BOUNTY, 1, 0, 270, 1400, 16, new ItemStack(AccessoryItems.get(Accessory.VAMPIRE_RING))),
                    quest(QuestTemplate.SKY_IRON, 6, 0, 252, 1330, 16, ItemStack.EMPTY));
            List<Quest> active = List.of(
                    quest(QuestTemplate.NIGHT_WATCH, 14, 14, 36, 150, 4, ItemStack.EMPTY),
                    quest(QuestTemplate.HARVEST, 40, 0, 45, 160, 4, ItemStack.EMPTY),
                    quest(QuestTemplate.ENDERWOOD, 16, 0, 108, 470, 8, ItemStack.EMPTY));
            player.setData(ModAttachments.QUEST_LOG, new QuestLog(offers, active, Quests.day(level), 7));
            GuildHerald herald = herald(level, c);
            if (herald != null) {
                Quests.open(player, herald);
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof QuestScreen, 100));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> hover(minecraft, 0, 140)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("herold_3tafel"));
        // Tooltip über dem Ring des Vampirs (Belohnung des Kopfgelds)
        steps.add(Step.once(minecraft -> hover(minecraft, -85, 35)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("herold_4tooltip"));
        // über „Abgeben“ der Nachtwache
        steps.add(Step.once(minecraft -> hover(minecraft, 128, -24)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("herold_5abgeben"));
        // abgeben (wie mit dem Knopf) – die Tafel frischt sich auf, im Chat die Nachricht
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            GuildHerald herald = herald(any.getServer().overworld(), c);
            if (herald != null) {
                Quests.act(player, herald, Quests.TURN_IN, 0);
            }
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> hover(minecraft, 0, 140)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("herold_6danach"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(6));
        // beim Jagen: die Anzeige über der Schnellleiste
        steps.add(Step.hud(true));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = any.getServer().overworld();
            QuestLog log = Quests.of(player);
            List<Quest> active = new java.util.ArrayList<>(log.active());
            active.add(quest(QuestTemplate.REST_FOR_THE_DEAD, 10, 6, 36, 150, 4, ItemStack.EMPTY));
            player.setData(ModAttachments.QUEST_LOG, log.withActive(active));
            var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            if (zombie != null) {
                zombie.snapTo(player.getX(), player.getY(), player.getZ() + 40, 0.0f, 0.0f);
                Quests.hunted(player, zombie);
                zombie.discard();
            }
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("herold_7jagd"));
    }
}
