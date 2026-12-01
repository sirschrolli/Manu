package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.WagonWheelBlock;
import io.github.sirschrolli.kingdomsatwar.bounty.BanditCaptain;
import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import io.github.sirschrolli.kingdomsatwar.bounty.Gang;
import io.github.sirschrolli.kingdomsatwar.bounty.Gangs;
import io.github.sirschrolli.kingdomsatwar.bounty.Hideout;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.quest.QuestScreen;
import io.github.sirschrolli.kingdomsatwar.entity.villager.GuildHerald;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.quest.AmbushSite;
import io.github.sirschrolli.kingdomsatwar.quest.ChainLog;
import io.github.sirschrolli.kingdomsatwar.quest.QuestChain;
import io.github.sirschrolli.kingdomsatwar.quest.QuestChains;
import io.github.sirschrolli.kingdomsatwar.quest.QuestSites;
import io.github.sirschrolli.kingdomsatwar.quest.Quests;
import io.github.sirschrolli.kingdomsatwar.registry.Adventures;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung „Questreihen“ (3.1.0, {@code questreihen}): in einem Fachwerkdorf beim Gildenherold die Tafel mit dem Reiter
 * „Questreihen“ (die Karawane geschafft, die Unruhe der Toten im zweiten Kapitel; die Meister mit dem Lohn am Ende), draußen die
 * überfallene Karawane, im Chat das nächste Kapitel, das Lager der Bande mit ihrem Hauptmann, die Schatulle beim Herold, die Reihe
 * geschafft, ein Stellmacherwinkel mit Wagenrädern und nachts die Totenwache. Dazu Prüfbilder: das Wagenrad in der Hand.
 */
final class QuestChainShowcase {
    private QuestChainShowcase() {}

    /** Das Dorf: Mitte (x, z, Höhe), 3 gefunden. */
    private static final double[] V = new double[4];
    /** 0..2 die Spur (Mitte auf dem Boden), 3..5 der Platz für das Lager, 6..8 der Stellmacherwinkel, 9 fertig. */
    private static final double[] S = new double[10];
    /** Wo der Herold stand, ehe er für die Schatulle auf den Dorfplatz kam. */
    private static final double[] H = new double[3];
    /** Wer für die Bilder beim Herold stillsteht. */
    private static final List<net.minecraft.world.entity.Mob> STILL = new ArrayList<>();

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static @Nullable GuildHerald herald(ServerLevel level) {
        AABB box = new AABB(V[0] - 48, V[2] - 24, V[1] - 48, V[0] + 48, V[2] + 24, V[1] + 48);
        List<GuildHerald> found = level.getEntitiesOfClass(GuildHerald.class, box);
        return found.isEmpty() ? null : found.getFirst();
    }

    /** Die Kamera (im Zuschauermodus frei) mit dem Auge bei {@code eye} (Index in S) + (dx, dy, dz), Blick auf (tx, ty, tz) von dort. */
    private static Step eye(int at, double dx, double dy, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> DiplomacyShowcase.look(minecraft, S[at] + dx, S[at + 1] + dy, S[at + 2] + dz, S[at] + tx, S[at + 1] + ty,
                S[at + 2] + tz));
    }

    /** Das Auge bei (ex, ey, ez); der Punkt (tx, ty, tz) erscheint {@code right}° rechts und {@code up}° über der Bildmitte. */
    private static void aside(Minecraft minecraft, double ex, double ey, double ez, double tx, double ty, double tz, double right, double up) {
        double lx = tx - ex;
        double ly = ty - ey;
        double lz = tz - ez;
        double yaw = Math.toRadians(-Math.toDegrees(Math.atan2(lx, lz)) - right);
        double pitch = Math.toRadians(-Math.toDegrees(Math.atan2(ly, Math.sqrt(lx * lx + lz * lz))) + up);
        DiplomacyShowcase.look(minecraft, ex, ey, ez, ex - Math.sin(yaw) * Math.cos(pitch), ey - Math.sin(pitch), ez + Math.cos(yaw) * Math.cos(pitch));
    }

    private static Step quiet() {
        return Step.once(minecraft -> {
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
        });
    }

    /**
     * Stellt den Spieler {@code distance} Blöcke vor den Herold und dreht beide zueinander – zuerst vom Dorfplatz her (dort ist es
     * offen), dann immer weiter herum; neben und hinter dem Spieler muss in Augenhöhe Luft sein (keine Wand halb im Bild).
     */
    private static void face(ServerLevel level, ServerPlayer player, GuildHerald herald, double distance, float pitch) {
        Vec3 hp = herald.position();
        double base = Math.atan2(V[0] - hp.x, V[1] - hp.z);
        for (int k = 0; k < 24; k++) {
            double a = base + Math.toRadians((k + 1) / 2 * 15.0 * (k % 2 == 0 ? 1 : -1));
            Vec3 at = new Vec3(hp.x + Math.sin(a) * distance, hp.y, hp.z + Math.cos(a) * distance);
            BlockPos foot = BlockPos.containing(at);
            if (!level.getBlockState(foot).isAir() || !level.getBlockState(foot.above()).isAir()) {
                continue;
            }
            // seitlich (links, rechts) und dahinter in Augenhöhe frei
            Vec3 side = new Vec3(Math.cos(a), 0.0, -Math.sin(a));
            Vec3 behind = new Vec3(Math.sin(a), 0.0, Math.cos(a));
            Vec3 eye = at.add(0.0, 1.6, 0.0);
            if (!level.getBlockState(BlockPos.containing(eye.add(side.scale(1.5)))).isAir()
                    || !level.getBlockState(BlockPos.containing(eye.add(side.scale(-1.5)))).isAir()
                    || !level.getBlockState(BlockPos.containing(eye.add(behind.scale(1.2)))).isAir()) {
                continue;
            }
            float yaw = (float) Math.toDegrees(Math.atan2(-(hp.x - at.x), hp.z - at.z));
            player.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, pitch, true);
            float back = yaw + 180.0f;
            herald.setYRot(back);
            herald.setYHeadRot(back);
            herald.setYBodyRot(back);
            return;
        }
    }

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

    static void chains(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.fov().set(70);
            // kein Weiten des Blicks beim Fliegen (sonst wäre jedes Bild ein wenig anders weit)
            minecraft.options.fovEffectScale().set(0.0);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 4000", "gamerule advance_time false", "gamerule advance_weather false", "weather clear",
                "gamerule spawn_mobs false", "difficulty easy", "gamemode creative", "gamerule show_advancement_messages false"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(level -> VillageShowcase.locate(level, VillageStyle.TIMBER, V)));
        steps.add(Step.until(() -> V[3] != 0, 4000));
        steps.add(Step.once(minecraft -> {
            if (V[3] > 0 && minecraft.player != null) {
                minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.1f %.1f %.1f 0 30", V[0], V[2] + 12, V[1] - 12));
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(QuestChainShowcase::prepare));
        steps.add(Step.until(() -> S[9] != 0, 2000));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.waitTicks(40));

        // 1. die Tafel: die Karawane geschafft, die Unruhe der Toten im zweiten Kapitel (der Gruftkönig – wohin?)
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(41) + 1200, player.getData(ModAttachments.HERO).talents(), 0));
            GuildHerald herald = herald(level);
            if (herald == null) {
                KingdomsAtWar.LOGGER.info("[Showcase] Kein Gildenherold im Dorf");
                return;
            }
            herald.setNoAi(true);
            player.setData(ModAttachments.QUEST_CHAINS, new ChainLog(QuestChain.CRYPT.id(), 1, 0,
                    Optional.of(herald.blockPosition().offset(-452, 0, 455)), 0, List.of(QuestChain.CARAVAN.id())));
            face(level, player, herald, 2.6, 4.0f);
            Quests.open(player, herald);
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof QuestScreen, 200));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof QuestScreen screen) {
                screen.chains(QuestChain.CRYPT);
            }
            hover(minecraft, 0, 150);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("questreihen_1_tafel"));
        // 2. der Ruf der Meister: der Lohn am Ende (mit einem Geschenk der Gilde)
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof QuestScreen screen) {
                screen.chains(QuestChain.MASTERS);
            }
            hover(minecraft, 22, 95);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("questreihen_2_meister"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.waitTicks(5));

        // 3. die Spur: die überfallene Karawane (von Süden: die Räder am Wagen, die Deichsel, das abgebrochene Rad im Gras)
        steps.add(eye(0, -6.5, 3.0, 5.5, 0.5, 0.6, 0.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.screenshot("questreihen_3_spur"));
        steps.add(eye(0, 6.0, 3.4, -6.5, 0.5, 0.4, -0.3));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("x_spur_nord"));

        // 4. an der Spur: im Chat das geschaffte Kapitel und das nächste (der Hauptmann der Bande, wohin)
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            player.setData(ModAttachments.QUEST_CHAINS, ChainLog.EMPTY);
            player.getInventory().clearContent();
            // erst weg von der Spur (sonst wäre das Kapitel schon erfüllt, bevor der Chat leer ist)
            player.teleportTo(level, V[0] + 0.5, V[2] + 6.0, V[1] + 0.5, Set.of(), 0.0f, 10.0f, true);
            QuestChains.start(player, QuestChain.CARAVAN);
            // die Spur der Vorführung liegt beim Dorf (und steht schon)
            ChainLog log = QuestChains.of(player);
            QuestSites sites = QuestSites.of(level);
            for (QuestSites.Site site : sites.pending()) {
                sites.remove(site);
            }
            sites.save(level);
            player.setData(ModAttachments.QUEST_CHAINS, log.withTarget(BlockPos.containing(S[0], S[1], S[2]), 0));
            // fliegend über dem hohen Gras (die Spur zählt nur waagerecht)
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }));
        // erst den Chat leeren, dann zur Spur: Dort erfüllt sich das Kapitel von selbst (jede Sekunde wird nachgesehen). Der Wagen
        // oben rechts, links unten der Chat (hoch genug für das geschaffte Kapitel und das nächste)
        steps.add(Step.once(minecraft -> minecraft.options.chatHeightUnfocused().set(0.52)));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(10));
        steps.add(quiet());
        steps.add(Step.waitTicks(3));
        steps.add(Step.once(minecraft -> aside(minecraft, S[0] + 5.0, S[1] + 3.4, S[2] + 6.2, S[0] + 0.5, S[1] + 1.0, S[2] + 0.5, 28.0, 13.0)));
        steps.add(Step.waitTicks(45));
        steps.add(Step.waitForChunks(400));
        // (ohne die Meldung über der Leiste – „Neues Biom entdeckt“ läge über dem Chat)
        steps.add(Step.once(minecraft -> {
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
        }));
        steps.add(Step.waitTicks(2));
        steps.add(Step.screenshot("questreihen_4_kapitel"));
        steps.add(Step.once(minecraft -> minecraft.options.chatHeightUnfocused().set(0.4436619718309859)));

        // 5. das Lager der Bande: der Hauptmann mit Namen, seine Leute am Feuer
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            ChainLog log = QuestChains.of(player);
            Gangs gangs = Gangs.of(level.getServer());
            Gang gang = gangs.get(log.gang());
            if (gang == null) {
                KingdomsAtWar.LOGGER.info("[Showcase] Keine Bande in der Reihe: {}", log);
                return;
            }
            BlockPos camp = BlockPos.containing(S[3], S[4], S[5]);
            Gang near = new Gang(gang.id(), gang.first(), gang.epithet(), gang.face(), camp, gang.reward(), gang.loot(), gang.issued(), Gang.WAITING,
                    Optional.empty(), gang.offer(), gang.table());
            gangs.put(near);
            gangs.save(level.getServer());
            Bounties.materialize(level, near);
            Gang camped = gangs.get(gang.id());
            BlockPos built = camp;
            if (camped != null) {
                built = camped.camp();
                S[3] = built.getX() + 0.5;
                S[4] = built.getY();
                S[5] = built.getZ() + 0.5;
                // alle stehen still für das Bild
                for (var bandit : level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity.class,
                        new AABB(built).inflate(10))) {
                    bandit.setNoAi(true);
                }
                // der Hauptmann vorn am Feuer, zum Betrachter gewandt (über ihm sein Name)
                if (camped.captain().isPresent() && level.getEntity(camped.captain().get()) instanceof BanditCaptain captain) {
                    double cx = S[3] + 2.0;
                    double cz = S[5] + 1.6;
                    BlockPos stand = BlockPos.containing(cx, S[4], cz);
                    if (floor(level, cx, cz, S[4]) == built.getY() && !level.getBlockState(stand).isSolid()
                            && !level.getBlockState(stand.above()).isSolid()) {
                        float yaw = (float) Math.toDegrees(Math.atan2(-(4.6 - 2.0), 4.4 - 1.6));
                        captain.snapTo(cx, S[4], cz, yaw, 0.0f);
                        captain.setYHeadRot(yaw);
                        captain.setYBodyRot(yaw);
                    }
                }
            }
            player.setData(ModAttachments.QUEST_CHAINS, log.withTarget(built, log.gang()));
            S[9] = 0;
            afterLight(level, List.of(built), () -> S[9] = 1);
        }));
        steps.add(Step.until(() -> S[9] != 0, 1200));
        // (mit Anzeige, aber als Zuschauer ohne Leiste: über dem Hauptmann steht sein Name)
        steps.add(Step.command("gamemode spectator"));
        steps.add(eye(3, 4.6, 3.4, 4.4, 0.6, 0.9, 0.2));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(10));
        steps.add(quiet());
        steps.add(Step.screenshot("questreihen_5_lager"));
        steps.add(Step.hud(false));

        // 6. der Hauptmann fällt, die Schatulle zurück zum Herold
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            Gang gang = Gangs.of(level.getServer()).get(QuestChains.of(player).gang());
            if (gang != null && gang.captain().isPresent() && level.getEntity(gang.captain().get()) instanceof BanditCaptain captain) {
                captain.hurtServer(level, level.damageSources().playerAttack(player), 10000.0f);
            }
            for (var bandit : level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity.class,
                    new AABB(BlockPos.containing(S[3], S[4], S[5])).inflate(12))) {
                bandit.discard();
            }
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            QuestChains.check(player);
            for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new AABB(BlockPos.containing(S[3], S[4], S[5])).inflate(16))) {
                item.discard();
            }
            player.getInventory().clearContent();
            player.getInventory().setSelectedSlot(0);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Adventures.CARAVAN_CASKET.get()));
            // der Lohn kommt zu den Münzen rechts in der Leiste (sonst rückte er in die Hand, und sein Name stünde über dem Chat)
            player.getInventory().setItem(8, new ItemStack(io.github.sirschrolli.kingdomsatwar.economy.Coin.SILVER.item(), 2));
            // der Herold auf dem Dorfplatz vor dem Brunnen (wo er gerade stand, merken), der Spieler kommt von Süden
            GuildHerald herald = herald(level);
            if (herald != null) {
                H[0] = herald.getX();
                H[1] = herald.getY();
                H[2] = herald.getZ();
                double hx = V[0] + 0.5;
                double hz = V[1] + 4.5;
                int hy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(hx), (int) Math.floor(hz));
                herald.snapTo(hx, hy, hz, 0.0f, 0.0f);
                herald.setYHeadRot(0.0f);
                herald.setYBodyRot(0.0f);
                int py = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(hx), (int) Math.floor(hz + 3.6));
                player.teleportTo(level, hx, py, hz + 3.6, Set.of(), 180.0f, 2.0f, true);
                // wer sonst auf dem Platz herumläuft, tritt beiseite und bleibt stehen (sonst drängten sich Bürger ins Bild)
                for (var mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(hx - 16, hy - 4, hz - 16, hx + 16, hy + 8, hz + 16),
                        mob -> mob != herald && !mob.isNoAi())) {
                    if (Math.abs(mob.getX() - hx) < 9 && mob.getZ() - hz > -10 && mob.getZ() - hz < 8) {
                        double nx = hx + (mob.getX() < hx ? -22 : 22);
                        int ny = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(nx), (int) Math.floor(mob.getZ()));
                        mob.snapTo(nx, ny, mob.getZ(), mob.getYRot(), 0.0f);
                    }
                    mob.setNoAi(true);
                    STILL.add(mob);
                }
            }
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(70));
        steps.add(quiet());
        steps.add(Step.waitTicks(3));
        steps.add(quiet());
        steps.add(Step.screenshot("questreihen_6_schatulle"));

        // 7. abgegeben: die Reihe ist geschafft (im Chat der Lohn, oben der Fortschritt)
        steps.add(Step.server(any -> QuestChains.turnIn(player(any))));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("questreihen_7_geschafft"));
        // der Herold zurück an seinen Platz (später, bei der Totenwache, stünde er sonst im Bild)
        steps.add(Step.server(any -> {
            GuildHerald herald = herald(any.getServer().overworld());
            if (herald != null && H[1] != 0) {
                herald.snapTo(H[0], H[1], H[2], 0.0f, 0.0f);
            }
            for (var mob : STILL) {
                mob.setNoAi(false);
            }
            STILL.clear();
        }));

        // 8. ein Stellmacherwinkel: Wagenräder an der Wand, eins liegt, eins hängt
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.command("gamemode spectator"));
        steps.add(eye(6, 2.0, 2.6, 6.4, 0.2, 0.6, 0.8));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("questreihen_8_rad"));
        // Prüfbilder: das Rad in der Hand (eigene Sicht, F5 von vorn)
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Adventures.WAGON_WHEEL.get()));
            player.teleportTo(any.getServer().overworld(), S[6] + 0.5, S[7], S[8] + 5.5, Set.of(), 180.0f, 10.0f, true);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(60));
        steps.add(quiet());
        steps.add(Step.screenshot("x_rad_hand"));
        // von hinten (F5), dann von vorn – vor der Wand des Stellmachers
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("x_rad_f5_hinten"));
        steps.add(Step.server(any -> player(any).teleportTo(any.getServer().overworld(), S[6] + 0.5, S[7], S[8] + 2.5, Set.of(), 0.0f, 5.0f, true)));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("x_rad_f5"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));

        // 9. nachts: Totenwache im Dorf (die Anzeige über der Leiste)
        steps.add(Step.command("time set 18000"));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            player.setData(ModAttachments.QUEST_CHAINS, new ChainLog(QuestChain.CRYPT.id(), 0, 6, Optional.empty(), 0,
                    List.of(QuestChain.CARAVAN.id())));
            // auf dem Dorfplatz vor dem Brunnen (unter dem Marktdach): die Toten kommen über das Pflaster
            double x = V[0] + 0.5;
            double z = V[1] + 7.5;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
            player.teleportTo(level, x, y, z, Set.of(), 180.0f, 8.0f, true);
            for (double[] at : new double[][] {{-2.9, -3.3}, {0.7, -4.0}, {3.4, -5.0}}) {
                var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
                if (zombie == null) {
                    continue;
                }
                int zy = floor(level, x + at[0], z + at[1], y);
                float yaw = (float) Math.toDegrees(Math.atan2(at[0], -at[1]));
                zombie.snapTo(x + at[0], zy, z + at[1], yaw, 0.0f);
                zombie.setYHeadRot(yaw);
                zombie.setYBodyRot(yaw);
                zombie.setNoAi(true);
                zombie.setPersistenceRequired();
                level.addFreshEntity(zombie);
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(quiet());
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            var victim = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            if (victim != null) {
                victim.snapTo(V[0], V[2], V[1], 0.0f, 0.0f);
                QuestChains.hunted(player(any), victim);
                victim.discard();
            }
        }));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("questreihen_9_totenwache"));
        steps.add(Step.command("time set 4000"));
        steps.add(Step.waitTicks(5));
    }

    // =====================================================================================
    // Aufbau
    // =====================================================================================

    /** Drei ebene Plätze beim Dorf: die Spur der Karawane (gleich gebaut), das Lager der Bande (später), der Stellmacherwinkel. */
    private static void prepare(ServerLevel level) {
        ServerPlayer player = player(level);
        // die Reiche ringsum gelten als gesehen (sonst käme ihr großer Titel mitten in ein Bild)
        List<String> seen = new ArrayList<>(player.getData(ModAttachments.REALMS_SEEN));
        for (int dx = -96; dx <= 96; dx += 16) {
            for (int dz = -96; dz <= 96; dz += 16) {
                var realm = io.github.sirschrolli.kingdomsatwar.war.RealmMap.owner(level, BlockPos.containing(V[0] + dx, V[2], V[1] + dz));
                if (realm != null && !seen.contains(realm.id())) {
                    seen.add(realm.id());
                }
            }
        }
        player.setData(ModAttachments.REALMS_SEEN, List.copyOf(seen));
        // das Land ringsum ganz laden (sonst hinge die Wahl davon ab, wie weit der Server gerade ist)
        int cx = (int) Math.floor(V[0]) >> 4;
        int cz = (int) Math.floor(V[1]) >> 4;
        for (int x = cx - 9; x <= cx + 9; x++) {
            for (int z = cz - 9; z <= cz + 9; z++) {
                level.getChunk(x, z);
            }
        }
        List<BlockPos> spots = new ArrayList<>();
        for (int pass = 0; pass < 2 && spots.size() < 3; pass++) {
            for (int distance : new int[] {44, 56, 68, 80, 92}) {
                for (int k = 0; k < 16 && spots.size() < 3; k++) {
                    double angle = Math.toRadians(k * 22.5);
                    int x = (int) Math.round(V[0] + Math.sin(angle) * distance);
                    int z = (int) Math.round(V[1] - Math.cos(angle) * distance);
                    BlockPos ground = Hideout.ground(level, new BlockPos(x, (int) V[2], z));
                    BlockPos spot = Hideout.find(level, ground);
                    if (spot == null || Hideout.obstacles(level, spot) != 0 || spots.stream().anyMatch(other -> other.distSqr(spot) < 26 * 26)) {
                        continue;
                    }
                    // der Stellmacherwinkel braucht freie Sicht ringsum (sonst stünde er in einer Senke zwischen Erdwänden oder im Wald)
                    if (spots.size() == 2 && pass == 0 && !open(level, spot)) {
                        continue;
                    }
                    spots.add(spot);
                }
            }
        }
        if (spots.size() < 3) {
            KingdomsAtWar.LOGGER.info("[Showcase] Nur {} ebene Plätze beim Dorf", spots.size());
            while (spots.size() < 3) {
                spots.add(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(V[0] + 40 + 30 * spots.size(), V[2], V[1])));
            }
        }
        BlockPos site = AmbushSite.build(level, spots.get(0), 31L);
        S[0] = site.getX() + 0.5;
        S[1] = site.getY();
        S[2] = site.getZ() + 0.5;
        S[3] = spots.get(1).getX() + 0.5;
        S[4] = spots.get(1).getY();
        S[5] = spots.get(1).getZ() + 0.5;
        BlockPos corner = spots.get(2);
        if (!Hideout.free(level, corner)) {
            Hideout.fell(level, corner);
        }
        Hideout.clear(level, corner, 5L);
        wheelwright(level, corner);
        S[6] = corner.getX() + 0.5;
        S[7] = corner.getY();
        S[8] = corner.getZ() + 0.5;
        KingdomsAtWar.LOGGER.info("[Showcase] Questreihen: Spur {}, Lager {}, Stellmacher {}", site, spots.get(1), corner);
        afterLight(level, List.of(site, corner), () -> S[9] = 1);
    }

    /** Ist es ringsum offen (kein Hang, keine Erdwand, kein Haus und kein Wald dicht dabei, die die Sicht verstellen)? */
    private static boolean open(ServerLevel level, BlockPos spot) {
        for (int radius : new int[] {7, 10, 13}) {
            for (int k = 0; k < 16; k++) {
                double a = Math.toRadians(k * 22.5);
                int x = spot.getX() + (int) Math.round(Math.sin(a) * radius);
                int z = spot.getZ() + (int) Math.round(Math.cos(a) * radius);
                if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) > spot.getY() + 3) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Ruft {@code done}, wenn das Licht um die Plätze nachgezogen ist (sonst blieben Trampelpfade und Rinnen schwarz). */
    private static void afterLight(ServerLevel level, List<BlockPos> places, Runnable done) {
        var light = level.getChunkSource().getLightEngine();
        List<java.util.concurrent.CompletableFuture<?>> pending = new ArrayList<>();
        for (BlockPos place : places) {
            for (int x = (place.getX() - 16) >> 4; x <= (place.getX() + 16) >> 4; x++) {
                for (int z = (place.getZ() - 16) >> 4; z <= (place.getZ() + 16) >> 4; z++) {
                    pending.add(light.waitForPendingTasks(x, z));
                }
            }
        }
        java.util.concurrent.CompletableFuture.allOf(pending.toArray(java.util.concurrent.CompletableFuture[]::new)).thenRun(done);
    }

    /**
     * Der Boden in der Spalte (x, z) nahe der Höhe {@code near}: über dem obersten festen Block höchstens eine Stufe darüber (Dächer
     * und Vordächer zählen nicht, Gras und Blumen auch nicht).
     */
    private static int floor(ServerLevel level, double x, double z, double near) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos((int) Math.floor(x), (int) Math.floor(near) + 1, (int) Math.floor(z));
        for (int i = 0; i < 12; i++) {
            if (level.getBlockState(pos).isSolid()) {
                return pos.getY() + 1;
            }
            pos.move(Direction.DOWN);
        }
        return (int) Math.floor(near);
    }

    /**
     * Ein Stellmacherwinkel: eine helle Bretterwand zwischen dunklen Pfosten (davor heben sich die Räder ab) mit zwei Rädern davor
     * und einem darüber, ein liegendes Rad, ein Hackklotz, ein Fass.
     */
    private static void wheelwright(ServerLevel level, BlockPos at) {
        BlockState wall = Blocks.BIRCH_PLANKS.defaultBlockState();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 0; dy <= 2; dy++) {
                level.setBlock(at.offset(dx, dy, 0), dy == 2 ? Blocks.DARK_OAK_SLAB.defaultBlockState() : wall, Block.UPDATE_ALL);
            }
        }
        for (int dx : new int[] {-3, 3}) {
            for (int dy = 0; dy <= 2; dy++) {
                level.setBlock(at.offset(dx, dy, 0), Blocks.DARK_OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        BlockState wheel = Adventures.WAGON_WHEEL.get().defaultBlockState();
        BlockState leaning = wheel.setValue(WagonWheelBlock.FACE, AttachFace.WALL).setValue(WagonWheelBlock.FACING, Direction.SOUTH);
        level.setBlock(at.offset(-1, 0, 1), leaning, Block.UPDATE_ALL);
        level.setBlock(at.offset(1, 0, 1), leaning, Block.UPDATE_ALL);
        level.setBlock(at.offset(0, 1, 1), leaning, Block.UPDATE_ALL);
        level.setBlock(at.offset(2, 0, 3), wheel.setValue(WagonWheelBlock.FACE, AttachFace.FLOOR), Block.UPDATE_ALL);
        level.setBlock(at.offset(-2, 0, 2), Blocks.STRIPPED_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y), Block.UPDATE_ALL);
        level.setBlock(at.offset(-3, 0, 2), Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        // der Schleifstein für die Reifen, auf dem rechten Pfosten eine Laterne
        level.setBlock(at.offset(2, 0, 2), Blocks.GRINDSTONE.defaultBlockState().setValue(GrindstoneBlock.FACE, AttachFace.FLOOR)
                .setValue(GrindstoneBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
        level.setBlock(at.offset(3, 3, 0), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
        // der Boden: vor der Wand ein Streifen festgetretene Erde, sonst Gras (ohne die Trampelpfade des Lagerplatzes)
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -2; dz <= 5; dz++) {
                BlockPos ground = at.offset(dx, -1, dz);
                BlockState state = level.getBlockState(ground);
                boolean floor = dz >= 1 && dz <= 2 && Math.abs(dx) <= 3;
                if (state.is(Blocks.DIRT_PATH) || state.is(Blocks.COARSE_DIRT) || floor && state.is(Blocks.GRASS_BLOCK)) {
                    level.setBlock(ground, floor ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
    }
}
