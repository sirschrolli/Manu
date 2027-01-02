package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import io.github.sirschrolli.kingdomsatwar.bounty.Gang;
import io.github.sirschrolli.kingdomsatwar.bounty.Gangs;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.inn.Inn;
import io.github.sirschrolli.kingdomsatwar.inn.TravelerEntity;
import io.github.sirschrolli.kingdomsatwar.inn.Travelers;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung ({@code herberge}, seit 3.2.12): die Herberge der Siedlung auf einer Wiese. Bei Sonnenuntergang kommen drei Reisende die
 * Straße herauf – ein Pilger, ein Kaufmann und ein Söldner –, in der Schankstube stehen sie beim Gästebuch, nachts schläft einer in
 * seinem Gästezimmer. Dann erzählen sie ihre Neuigkeiten (im Chat), der Söldner öffnet seinen Laden (die Karte mit dem roten X, für
 * einen Tag anheuern), die Karte in der Hand, der angeheuerte Söldner mit dem Schwert gegen einen Banditen und zuletzt alle neun
 * Gesichter der Reisenden.
 */
final class InnShowcase {
    /** Der Ursprung der Herberge (Fußboden: y = 0; die Wiese liegt einen Block tiefer), hoch über dem Land. */
    private static final BlockPos INN = new BlockPos(5200, 180, -6400);
    /** Das Gästebuch (wie in der Bauvorlage: rechts neben der Tür). */
    private static final BlockPos REGISTER = INN.offset(3, 1, -3);

    private InnShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile int pilgrim = -1;
        volatile int merchant = -1;
        volatile int mercenary = -1;
        volatile int bandit = -1;
        final List<Integer> faces = new ArrayList<>();
        volatile @Nullable ServerPlayer guest;
    }

    static void herberge(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "difficulty normal", "gamerule advance_time false", "weather clear",
                "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(sync(level -> clock(level, 11600)));
        // gebaut wird, während der Spieler weit fort ist (dann kommen die fertigen Chunks samt Licht vom Server)
        steps.add(Step.command("tp @s " + (INN.getX() + 2000) + " " + (INN.getY() + 6) + " " + INN.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            long started = System.currentTimeMillis();
            try {
                build(level, stage);
                KingdomsAtWar.LOGGER.info("[Showcase] Herberge gebaut: {} ms", System.currentTimeMillis() - started);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Herberge: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 8000));
        steps.add(Step.until(() -> stage.lit, 4000));
        steps.add(Step.waitTicks(40));
        steps.add(Step.command("tp @s " + INN.getX() + " " + (INN.getY() + 6) + " " + (INN.getZ() - 22) + " 0 20"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));

        arrival(steps, stage);
        tavern(steps, stage);
        night(steps, stage);
        news(steps, stage);
        mercenary(steps, stage);
        faces(steps, stage);
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Bei Sonnenuntergang: drei Reisende kommen die Straße herauf
    // =====================================================================================

    private static void arrival(Deque<Step> steps, Stage stage) {
        steps.add(sync(level -> {
            clock(level, 12350);
            List<BlockPos> beds = Inn.beds(level, REGISTER);
            long departure = 24000L + 1200L;
            TravelerEntity pilgrim = Travelers.spawn(level, REGISTER, INN.offset(0, 0, -14), beds.isEmpty() ? null : beds.getFirst(),
                    TravelerEntity.Kind.PILGRIM, departure);
            TravelerEntity merchant = Travelers.spawn(level, REGISTER, INN.offset(1, 0, -17), beds.size() < 2 ? null : beds.get(1),
                    TravelerEntity.Kind.MERCHANT, departure);
            TravelerEntity mercenary = Travelers.spawn(level, REGISTER, INN.offset(-1, 0, -20), beds.size() < 3 ? null : beds.get(2),
                    TravelerEntity.Kind.MERCENARY, departure);
            stage.pilgrim = pilgrim == null ? -1 : pilgrim.getId();
            stage.merchant = merchant == null ? -1 : merchant.getId();
            stage.mercenary = mercenary == null ? -1 : mercenary.getId();
            KingdomsAtWar.LOGGER.info("[Showcase] Herberge: {} Gästebetten, Reisende {} / {} / {}", beds.size(), name(pilgrim), name(merchant),
                    name(mercenary));
        }));
        // von vorn: neben der Straße – die Reisenden kommen auf einen zu
        steps.add(at(2.9, 1.75, -9.8, -0.2, 1.3, -16.0));
        steps.add(Step.waitTicks(8));
        steps.add(Step.command("tick freeze"));
        steps.add(Step.frozen());
        steps.add(Step.screenshot("herberge_strasse"));
        steps.add(Step.thaw());
        // von hinten die Straße hinauf zur Herberge (die Laternen an der Tür brennen schon)
        steps.add(at(2.4, 2.6, -25.5, 0.0, 2.8, -6.0));
        steps.add(Step.waitTicks(12));
        steps.add(Step.command("tick freeze"));
        steps.add(Step.frozen());
        steps.add(Step.screenshot("herberge_ankunft"));
        steps.add(Step.thaw());
    }

    // =====================================================================================
    // In der Schankstube
    // =====================================================================================

    private static void tavern(Deque<Step> steps, Stage stage) {
        steps.add(sync(level -> {
            clock(level, 12600);
            // vom Kamin den Gang zwischen den Tafeln hinunter: hinten vor der Theke erzählt der Pilger, Kaufmann und Söldner hören zu
            Vec3 eye = local(-4.7, 2.25, 0.0);
            Vec3 pilgrim = local(1.6, 1.0, 0.3);
            place(level, stage.pilgrim, pilgrim, eye);
            place(level, stage.merchant, local(0.4, 1.0, -1.3), pilgrim.add(0.0, 1.6, 0.0));
            place(level, stage.mercenary, local(0.0, 1.0, 1.2), pilgrim.add(0.0, 1.6, 0.0));
            aim(level, eye, local(1.0, 1.35, 0.0));
        }));
        // (enger Blickwinkel: die drei hinten größer, die Tafeln vorn als Rahmen)
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(54)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.screenshot("herberge_schankstube"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));
        // das Gästebuch: der Kaufmann trägt sich ein
        steps.add(sync(level -> {
            place(level, stage.merchant, local(2.0, 1.0, -3.0), local(3.0, 1.2, -3.0));
            aim(level, local(3.4, 2.4, 0.2), local(2.6, 1.2, -3.0));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("herberge_gaestebuch"));
    }

    // =====================================================================================
    // Nachts im Gästezimmer
    // =====================================================================================

    private static void night(Deque<Step> steps, Stage stage) {
        steps.add(sync(level -> {
            clock(level, 17000);
            List<BlockPos> beds = Inn.beds(level, REGISTER);
            if (beds.isEmpty() || !(level.getEntity(stage.pilgrim) instanceof TravelerEntity pilgrim)) {
                return;
            }
            BlockPos bed = beds.getFirst();
            pilgrim.setNoAi(true);
            pilgrim.snapTo(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5, 0.0f, 0.0f);
            pilgrim.startSleeping(bed);
            KingdomsAtWar.LOGGER.info("[Showcase] Herberge: der Pilger schläft in {}", bed);
            // die Kamera neben dem Bett (zwischen Bett und Truhe), der Blick schräg hinab aufs Gesicht im Kissen
            Vec3 pillow = Vec3.atBottomCenterOf(bed).add(0.0, 0.55, 0.0);
            Vec3 eye = Vec3.atBottomCenterOf(bed).add(1.25, 1.85, 1.1);
            aim(level, eye, pillow.add(0.0, -0.05, 0.45));
        }));
        steps.add(Step.once(minecraft -> minecraft.options.gamma().set(0.9)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("herberge_nacht"));
        steps.add(Step.once(minecraft -> minecraft.options.gamma().set(1.0)));
        steps.add(sync(level -> {
            clock(level, 12300);
            if (level.getEntity(stage.pilgrim) instanceof TravelerEntity pilgrim) {
                pilgrim.stopSleeping();
            }
        }));
    }

    // =====================================================================================
    // Neuigkeiten, der Laden des Söldners, die Karte
    // =====================================================================================

    private static void news(Deque<Step> steps, Stage stage) {
        // eine Bande, die ein Stück weiter östlich lagert (davon weiß der Söldner)
        steps.add(sync(level -> {
            Gangs gangs = Gangs.of(level.getServer());
            Gang gang = new Gang(gangs.nextId(), "Ulf", 2, 1, INN.offset(460, 0, -230), 38, 12, Bounties.day(level), Gang.CAMPED,
                    Optional.empty(), Optional.empty(), Optional.empty());
            gangs.put(gang);
            gangs.save(level.getServer());
            // die Welt der Vorführung ist flach: Heiligtümer gibt es nicht, und die Reiche sind weit. Pilger und Kaufmann erzählen
            // darum mit denselben Sätzen von einer Kathedrale in der Ferne und vom nächsten großen Reich (wo es wirklich liegt)
            if (level.getEntity(stage.pilgrim) instanceof TravelerEntity pilgrim) {
                io.github.sirschrolli.kingdomsatwar.command.KawPlaces.Site site =
                        io.github.sirschrolli.kingdomsatwar.command.KawPlaces.site("stille_kathedrale");
                BlockPos target = INN.offset(-860, 0, 1310);
                if (site != null) {
                    pilgrim.learn(new io.github.sirschrolli.kingdomsatwar.inn.TravelerNews.News(net.minecraft.network.chat.Component.translatable(
                            "traveler.kingdomsatwar.news.pilgrim.1", site.name(),
                            io.github.sirschrolli.kingdomsatwar.entity.villager.VillageRumors.direction(REGISTER, target),
                            io.github.sirschrolli.kingdomsatwar.entity.villager.VillageRumors.distance(REGISTER, target)), target, site.name()));
                }
            }
            if (level.getEntity(stage.merchant) instanceof TravelerEntity merchant) {
                io.github.sirschrolli.kingdomsatwar.war.Realm best = null;
                BlockPos seat = null;
                for (var entry : io.github.sirschrolli.kingdomsatwar.war.RealmLocator.all(level).entrySet()) {
                    BlockPos pos = new BlockPos(entry.getValue().getMiddleBlockX(), level.getSeaLevel(), entry.getValue().getMiddleBlockZ());
                    if (seat == null || pos.distSqr(REGISTER) < seat.distSqr(REGISTER)) {
                        best = entry.getKey();
                        seat = pos;
                    }
                }
                if (best != null) {
                    merchant.learn(new io.github.sirschrolli.kingdomsatwar.inn.TravelerNews.News(net.minecraft.network.chat.Component.translatable(
                            "traveler.kingdomsatwar.news.merchant.ruler", best.ruler(), best.displayName(),
                            io.github.sirschrolli.kingdomsatwar.entity.villager.VillageRumors.direction(REGISTER, seat),
                            io.github.sirschrolli.kingdomsatwar.entity.villager.VillageRumors.distance(REGISTER, seat),
                            best.strength().displayName()), seat, best.displayName()));
                }
            }
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            player.getAbilities().invulnerable = true;
            player.onUpdateAbilities();
            player.getInventory().clearContent();
            Coins.give(player, 3 * 81 + 40);
            // alle drei in der Schankstube, der Spieler vor ihnen
            Vec3 at = local(-1.0, 1.0, -3.6);
            place(level, stage.pilgrim, local(0.6, 1.0, -0.8), at.add(0.0, 1.6, 0.0));
            place(level, stage.merchant, local(2.0, 1.0, -3.0), at.add(0.0, 1.6, 0.0));
            place(level, stage.mercenary, local(1.6, 1.0, -1.6), at.add(0.0, 1.6, 0.0));
            look(player, at.x, at.y, at.z, INN.getX() + 2.0, INN.getY() + 1.9, INN.getZ() - 1.4);
        }));
        steps.add(Step.hud(true));
        // (große Schrift: Chat, Laden und Karte sollen auch auf der Bildtafel lesbar sein)
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(4);
            minecraft.resizeGui();
        }));
        // (wer als Spieler in die Welt kommt, bekommt erst die Grenze des Reichs gemeldet, in dem die Herberge steht – abwarten)
        steps.add(Step.waitTicks(160));
        steps.add(clearHud());
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.waitTicks(4));
        // nacheinander mit allen dreien sprechen (jeder erzählt, was er gehört hat, und öffnet seinen Laden – der gleich wieder zugeht)
        for (int k = 0; k < 3; k++) {
            int which = k;
            steps.add(sync(level -> {
                int id = which == 0 ? stage.pilgrim : which == 1 ? stage.merchant : stage.mercenary;
                if (level.getEntity(id) instanceof TravelerEntity traveler) {
                    traveler.mobInteract(player(level), InteractionHand.MAIN_HAND);
                    KingdomsAtWar.LOGGER.info("[Showcase] Herberge: {} erzählt: {} (Karte nach {})", name(traveler),
                            traveler.news() == null ? "-" : traveler.news().getString(), traveler.newsTarget());
                }
            }));
            steps.add(Step.waitTicks(10));
            steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
            steps.add(Step.waitTicks(6));
        }
        steps.add(Step.once(minecraft -> {
            minecraft.player.getInventory().setSelectedSlot(8);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("herberge_neuigkeiten"));

        // der Laden des Söldners: die Maus auf „für einen Tag anheuern“
        steps.add(sync(level -> {
            if (level.getEntity(stage.mercenary) instanceof TravelerEntity mercenary) {
                Trading.open(player(level), mercenary);
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof io.github.sirschrolli.kingdomsatwar.client.town.TradeScreen, 100));
        for (int k = 0; k < 4; k++) {
            steps.add(Step.waitTicks(5));
            steps.add(Step.once(minecraft -> hover(minecraft, -27, -31)));
        }
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("herberge_handel"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(clearHud());

        // die Karte mit dem roten X kaufen und ansehen
        steps.add(sync(level -> {
            if (!(level.getEntity(stage.mercenary) instanceof TravelerEntity mercenary)) {
                return;
            }
            ServerPlayer player = player(level);
            List<Trading.Offer> offers = Trading.offers(player, mercenary);
            for (int i = 0; i < offers.size(); i++) {
                if (offers.get(i).special().equals(TravelerEntity.RUMOR_MAP)) {
                    Trading.Result result = Trading.trade(player, mercenary.getId(), i);
                    KingdomsAtWar.LOGGER.info("[Showcase] Herberge: Karte gekauft: {}", result);
                    break;
                }
            }
            ItemStack map = ItemStack.EMPTY;
            for (ItemStack stack : player.getInventory()) {
                if (stack.is(Items.FILLED_MAP)) {
                    map = stack.copy();
                    stack.setCount(0);
                }
            }
            player.getInventory().setSelectedSlot(0);
            player.setItemInHand(InteractionHand.MAIN_HAND, map);
            player.teleportTo(level, player.getX(), player.getY(), player.getZ(), Set.of(), player.getYRot(), 40.0f, true);
        }));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(0)));
        steps.add(Step.waitTicks(60));
        steps.add(clearHud());
        // (die Meldungen – auch die des Reichs, in dem die Herberge steht – verdeckten die Karte)
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("herberge_karte"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = true;
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
    }

    // =====================================================================================
    // Der Söldner für einen Tag
    // =====================================================================================

    private static void mercenary(Deque<Step> steps, Stage stage) {
        steps.add(sync(level -> {
            clock(level, 11000);
            player(level).setGameMode(GameType.SPECTATOR);
            ServerPlayer guest = ShowcaseGuest.join(level, "Gero", local(-7.2, 0.0, -15.8), 0.0f, ItemStack.EMPTY, GameType.SURVIVAL);
            guest.getAbilities().invulnerable = true;
            guest.onUpdateAbilities();
            stage.guest = guest;
            if (!(level.getEntity(stage.mercenary) instanceof TravelerEntity mercenary)) {
                return;
            }
            mercenary.setNoAi(false);
            mercenary.hire(guest);
            // er steht zwischen seinem Herrn und dem Banditen, das Schwert zum Schlag erhoben
            Vec3 at = local(-5.0, 0.0, -11.6);
            Vec3 foe = local(-4.0, 0.0, -9.4);
            mercenary.teleportTo(at.x, at.y, at.z);
            BanditEntity bandit = ModEntities.BANDIT.get().create(level, EntitySpawnReason.EVENT);
            if (bandit != null) {
                bandit.setVariant(1);
                bandit.snapTo(foe.x, foe.y, foe.z, 0.0f, 0.0f);
                bandit.setPersistenceRequired();
                level.addFreshEntity(bandit);
                bandit.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                face(bandit, at.add(0.0, 1.5, 0.0));
                stage.bandit = bandit.getId();
            }
            face(mercenary, foe.add(0.0, 1.4, 0.0));
            face(guest, foe.add(0.0, 1.2, 0.0));
        }));
        // von der Seite, nah dran (der Söldner links, der Bandit rechts, dahinter Gero)
        steps.add(at(-8.3, 1.45, -10.2, -4.5, 1.2, -10.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        // der Schlag: drei Ticks nach dem Ausholen angehalten
        steps.add(sync(level -> {
            if (level.getEntity(stage.mercenary) instanceof TravelerEntity mercenary) {
                mercenary.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT);
            }
        }));
        steps.add(Step.waitTicks(2));
        steps.add(Step.command("tick freeze"));
        steps.add(Step.frozen());
        steps.add(Step.screenshot("herberge_soeldner"));
        steps.add(Step.thaw());
        // in Ruhe: das Schwert in der Hand, der goldene Name über ihm
        steps.add(sync(level -> {
            if (level.getEntity(stage.bandit) instanceof Mob bandit) {
                bandit.discard();
            }
            if (level.getEntity(stage.mercenary) instanceof TravelerEntity mercenary) {
                face(mercenary, local(-8.0, 1.6, -5.0));
            }
        }));
        steps.add(at(-6.2, 1.65, -8.7, -5.0, 1.35, -11.6));
        // (mit eingeblendeter Anzeige: sonst zeigt das Spiel keine Namen über den Köpfen)
        steps.add(Step.hud(true));
        steps.add(clearHud());
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("herberge_soeldner_ruhe"));
        steps.add(Step.hud(false));
        steps.add(sync(level -> {
            if (stage.guest != null) {
                ShowcaseGuest.leave(level, stage.guest);
            }
        }));
    }

    // =====================================================================================
    // Die neun Gesichter
    // =====================================================================================

    private static void faces(Deque<Step> steps, Stage stage) {
        steps.add(sync(level -> {
            clock(level, 6000);
            for (int id : new int[] {stage.pilgrim, stage.merchant, stage.mercenary}) {
                if (level.getEntity(id) != null) {
                    level.getEntity(id).discard();
                }
            }
            // je Art drei nebeneinander (das dritte Gesicht ist eine Frau), die Gruppen weit auseinander auf der Wiese
            String[] names = {"Konrad", "Benedikt", "Hedwig", "Jakob", "Ortwin", "Mathilde", "Ulf", "Gernot", "Brunhild"};
            int i = 0;
            for (TravelerEntity.Kind kind : TravelerEntity.Kind.values()) {
                double gx = GROUPS[kind.ordinal()];
                Vec3 eye = local(gx, 1.75, -19.4);
                for (int variant = 0; variant < TravelerEntity.VARIANTS; variant++) {
                    TravelerEntity traveler = io.github.sirschrolli.kingdomsatwar.registry.Inns.TRAVELER.get().create(level, EntitySpawnReason.EVENT);
                    if (traveler == null) {
                        continue;
                    }
                    traveler.setup(kind, variant, names[i++], null, null, 0L);
                    // (der Blick geht nach Süden: Osten ist links – so stehen die Gesichter von links nach rechts in ihrer Reihenfolge)
                    // (weit genug auseinander, dass sich die Namen über den Köpfen nicht decken; der mittlere einen halben Schritt zurück)
                    Vec3 at = local(gx - (variant - 1) * 2.0, 0.0, -15.0 + (variant == 1 ? 0.6 : 0.0));
                    traveler.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
                    level.addFreshEntity(traveler);
                    face(traveler, eye);
                    traveler.setCustomNameVisible(true);
                    stage.faces.add(traveler.getId());
                }
            }
        }));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(50)));
        steps.add(Step.hud(true));
        steps.add(clearHud());
        String[] shots = {"herberge_gesichter_pilger", "herberge_gesichter_kaufleute", "herberge_gesichter_soeldner"};
        for (TravelerEntity.Kind kind : TravelerEntity.Kind.values()) {
            double gx = GROUPS[kind.ordinal()];
            steps.add(sync(level -> aim(level, local(gx, 1.75, -19.4), local(gx, 1.25, -15.0))));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot(shots[kind.ordinal()]));
        }
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));
    }

    /** Wo die drei Gruppen der Gesichter stehen (x, je Art). */
    private static final double[] GROUPS = {-9.0, 0.0, 9.0};

    // =====================================================================================
    // Die Herberge auf der Wiese
    // =====================================================================================

    private static void build(ServerLevel level, Stage stage) {
        force(level, INN, 44);
        fill(level, -36, -5, -36, 36, -2, 36, Blocks.DIRT.defaultBlockState());
        fill(level, -36, -1, -36, 36, -1, 36, Blocks.GRASS_BLOCK.defaultBlockState());
        fill(level, -36, 0, -36, 36, 20, 36, Blocks.AIR.defaultBlockState());
        BuildingType.INN.blueprint().placeAll(level, INN, Rotation.NONE);
        meadow(level);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(INN).inflate(48))) {
            mob.discard();
        }
        // heute Abend kehrt niemand von selbst ein: die Reisenden der Vorführung kommen von Hand
        Travelers.forget(level, REGISTER);
        Travelers.arrive(level, REGISTER, 0, true, false);
        var light = level.getChunkSource().getLightEngine();
        List<java.util.concurrent.CompletableFuture<?>> pending = new ArrayList<>();
        for (int cx = (INN.getX() - 40) >> 4; cx <= (INN.getX() + 40) >> 4; cx++) {
            for (int cz = (INN.getZ() - 40) >> 4; cz <= (INN.getZ() + 40) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
        java.util.concurrent.CompletableFuture.allOf(pending.toArray(java.util.concurrent.CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    /** Die Straße zur Tür (ein ausgefranster Feldweg), Büsche, ein Wegweiser aus Zaun und Laterne, Gras und Blumen auf der Wiese. */
    private static void meadow(ServerLevel level) {
        for (int z = -7; z >= -34; z--) {
            for (int x = -1; x <= 1; x++) {
                set(level, x, -1, z, Blocks.DIRT_PATH.defaultBlockState());
            }
            int edge = hash(z, 7) % 5;
            if (edge == 0) {
                set(level, -2, -1, z, Blocks.DIRT_PATH.defaultBlockState());
            } else if (edge == 1) {
                set(level, 2, -1, z, Blocks.DIRT_PATH.defaultBlockState());
            }
        }
        // ein Pfosten mit Laterne am Weg
        set(level, 3, 0, -9, Blocks.SPRUCE_FENCE.defaultBlockState());
        set(level, 3, 1, -9, Blocks.SPRUCE_FENCE.defaultBlockState());
        set(level, 3, 2, -9, Blocks.LANTERN.defaultBlockState());
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int[] bush : new int[][] {{-10, -7}, {13, 7}, {-10, 6}, {6, -9}, {-6, -20}, {7, -24}}) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) < 2 || hash(bush[0] + dx, bush[1] + dz) % 3 == 0) {
                        set(level, bush[0] + dx, 0, bush[1] + dz, leaves);
                    }
                }
            }
            set(level, bush[0], 1, bush[1], leaves);
        }
        for (int x = -36; x <= 36; x++) {
            for (int z = -36; z <= 36; z++) {
                boolean house = x >= -9 && x <= 13 && z >= -7 && z <= 7;
                boolean path = Math.abs(x) <= 2 && z < -6;
                if (house || path || !level.getBlockState(INN.offset(x, 0, z)).isAir()) {
                    continue;
                }
                int h = hash(x, z) % 100;
                if (h < 14) {
                    set(level, x, 0, z, Blocks.SHORT_GRASS.defaultBlockState());
                } else if (h < 17) {
                    Block flower = h == 14 ? Blocks.DANDELION : h == 15 ? Blocks.POPPY : Blocks.CORNFLOWER;
                    set(level, x, 0, z, flower.defaultBlockState());
                }
            }
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static String name(@Nullable Entity entity) {
        return entity == null ? "-" : entity.getName().getString();
    }

    /** Stellt den Reisenden still an {@code at}, mit Blick auf {@code target}. */
    private static void place(ServerLevel level, int id, Vec3 at, Vec3 target) {
        if (level.getEntity(id) instanceof TravelerEntity traveler) {
            traveler.setNoAi(true);
            traveler.getNavigation().stop();
            traveler.teleportTo(at.x, at.y, at.z);
            face(traveler, target);
        }
    }

    /** Das Wesen blickt nach {@code target} (Kopf, Körper und Blick) – und steht still. */
    private static void face(Entity entity, Vec3 target) {
        if (entity instanceof Mob mob) {
            mob.setNoAi(true);
        }
        Vec3 d = target.subtract(entity.getEyePosition());
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        entity.setYRot(yaw);
        entity.setYHeadRot(yaw);
        entity.setXRot(pitch);
        if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
            living.setYBodyRot(yaw);
            living.yBodyRotO = yaw;
            living.yHeadRotO = yaw;
        }
    }

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static int hash(int x, int z) {
        int h = x * 73856093 ^ z * 19349663;
        return Math.floorMod(h ^ h >>> 13, 1 << 20);
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
        });
    }

    /** Stellt die Uhr dieser Welt (seit 26.x hat jede Welt ihre Uhren). */
    private static void clock(ServerLevel level, int ticks) {
        level.dimensionTypeRegistration().value().defaultClock().ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, ticks));
    }

    /** Die Kamera (Augen) nach {@code eye}, Blick auf {@code focus}. */
    private static void aim(ServerLevel level, Vec3 eye, Vec3 focus) {
        Vec3 d = focus.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        player(level).teleportTo(level, eye.x, eye.y - 1.62, eye.z, Set.of(), yaw, pitch, true);
    }

    /** Der Spieler bei ({@code x}, {@code y}, {@code z}), der Blick auf ({@code tx}, {@code ty}, {@code tz}). */
    private static void look(ServerPlayer player, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x;
        double dy = ty - (y + 1.62);
        double dz = tz - z;
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        player.teleportTo(player.level(), x, y, z, Set.of(), yaw, pitch, true);
    }

    /** Die Maus auf eine Stelle im Fenster ({@code fromCenterX}, {@code fromCenterY} in GUI-Punkten von der Mitte). */
    private static void hover(Minecraft minecraft, int fromCenterX, int fromCenterY) {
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

    /** Wie {@code Step.server}, aber der Ablauf wartet, bis der Server es getan hat. */
    private static Step sync(java.util.function.Consumer<ServerLevel> action) {
        java.util.concurrent.atomic.AtomicBoolean queued = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Herberge: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 2400;
        };
    }

    /** Hält die Chunks ringsum geladen. */
    private static void force(ServerLevel level, BlockPos at, int r) {
        for (int cx = (at.getX() - r) >> 4; cx <= (at.getX() + r) >> 4; cx++) {
            for (int cz = (at.getZ() - r) >> 4; cz <= (at.getZ() + r) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
            }
        }
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(INN.offset(x, y, z), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static void fill(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    set(level, x, y, z, state);
                }
            }
        }
    }

    /** Die Mitte des Blocks (x, z) über dem Ursprung, auf Höhe y. */
    private static Vec3 local(double x, double y, double z) {
        return new Vec3(INN.getX() + x + 0.5, INN.getY() + y, INN.getZ() + z + 0.5);
    }

    /** Kamera (Augenhöhe) am Punkt (dx, dy, dz), Blick auf (tx, ty, tz). */
    private static Step at(double dx, double dy, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            Vec3 eye = local(dx, dy, dz);
            Vec3 look = local(tx, ty, tz).subtract(eye);
            float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw,
                    pitch));
        });
    }
}
