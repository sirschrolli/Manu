package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRanks;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.GoblinTrader;
import io.github.sirschrolli.kingdomsatwar.entity.shadow.ShadeStalkerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Neues in der Tiefe im Bild ({@code tiefe}, 3.3.2): ein Dungeon der Gruft, die oberen zwei Ebenen gebaut. Unten am Fuß der Treppe der
 * Goblin-Händler hinter seinem Tresen – von weitem, von nah, und sein Handelsfenster; in der Dunkelkammer der Schattenpirscher, der erst
 * sichtbar wird, wenn man ihn ansieht; und ein neuer Dungeonrang – groß auf dem Bildschirm und in der Spielerliste, mit Brunhild und Falko.
 */
final class DepthsShowcase {
    private static final int INDEX = 998;

    private DepthsShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile DungeonWorlds.Dungeon dungeon;
        volatile GoblinTrader goblin;
        volatile ShadeStalkerEntity stalker;
        volatile Room dark;
        volatile java.util.UUID self;
        volatile ServerPlayer brunhild;
        volatile ServerPlayer falko;
    }

    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    static void tiefe(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "time set 6000", "weather clear",
                "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(level -> {
            try {
                build(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Tiefe: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 12000));
        steps.add(Step.until(() -> stage.lit, 6000));
        steps.add(Step.waitTicks(20));

        // ---- der Goblin-Händler: sein Stand am Fuß der Treppe, dann von nah
        steps.add(Step.server(level -> {
            GoblinTrader goblin = stage.goblin;
            if (goblin != null) {
                Vec3 at = goblin.position();
                Vec3 forward = Vec3.directionFromRotation(0.0f, goblin.getYRot());
                Vec3 side = new Vec3(forward.z, 0.0, -forward.x);
                tp(level, self(level, stage), at.add(forward.scale(5.2)).add(side.scale(1.8)).add(0.0, 2.6, 0.0), at.add(0.0, 0.8, 0.0));
            }
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("tiefe_goblin_stand"));
        steps.add(Step.server(level -> {
            GoblinTrader goblin = stage.goblin;
            if (goblin != null) {
                // von der Seite des Tresens ohne Laterne, über das Fass hinweg
                Vec3 at = goblin.position();
                Vec3 forward = Vec3.directionFromRotation(0.0f, goblin.getYRot());
                Vec3 axis = new Vec3(Math.signum(forward.x), 0.0, 0.0);
                tp(level, self(level, stage), at.add(axis.scale(2.5)).add(0.0, 1.9, 0.0), at.add(0.0, 0.95, 0.0));
            }
        }));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("tiefe_goblin_nah"));
        // sein Handelsfenster (mit ein paar Münzen im Beutel)
        steps.add(Step.server(level -> {
            ServerPlayer self = self(level, stage);
            GoblinTrader goblin = stage.goblin;
            if (goblin == null) {
                return;
            }
            self.setGameMode(GameType.SURVIVAL);
            self.getInventory().clearContent();
            self.getInventory().add(new ItemStack(ModItems.SILVER_COIN.get(), 3));
            self.getInventory().add(new ItemStack(ModItems.BRONZE_COIN.get(), 24));
            self.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 600, 4, false, false));
            Vec3 at = goblin.position();
            Vec3 forward = Vec3.directionFromRotation(0.0f, goblin.getYRot());
            tp(level, self, at.add(forward.scale(2.2)).add(0.0, 1.62, 0.0), at.add(0.0, 1.0, 0.0));
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.server(level -> {
            if (stage.goblin != null) {
                Trading.open(self(level, stage), stage.goblin);
            }
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("tiefe_goblin_handel"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(10));

        // ---- der Schattenpirscher in der Dunkelkammer: angesehen wird er sichtbar
        steps.add(Step.server(level -> {
            ServerPlayer self = self(level, stage);
            ShadeStalkerEntity stalker = stage.stalker;
            if (stalker == null) {
                return;
            }
            self.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 120, 0, false, false));
            Vec3 at = stalker.position();
            Vec3 center = Vec3.atBottomCenterOf(DungeonRealm.cellCenter(stage.dungeon.index(), stage.dark.floor, stage.dark.i0, stage.dark.j0));
            Vec3 dir = center.subtract(at).multiply(1.0, 0.0, 1.0);
            dir = dir.lengthSqr() < 0.5 ? new Vec3(0.0, 0.0, 1.0) : dir.normalize();
            stalker.setNoAi(true);
            tp(level, self, at.add(dir.scale(3.6)).add(0.0, 1.62, 0.0), at.add(0.0, 1.5, 0.0));
            stalker.setTarget(self);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.waitTicks(40));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.screenshot("tiefe_pirscher"));

        // ---- ein neuer Dungeonrang: groß auf dem Bildschirm, dann die Spielerliste
        steps.add(Step.server(level -> {
            ServerPlayer self = self(level, stage);
            self.removeAllEffects();
            self.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 600, 4, false, false));
            // (schwebend – sonst verschiebt ihn bis zur Spielerliste etwas)
            self.getAbilities().mayfly = true;
            self.getAbilities().flying = true;
            self.onUpdateAbilities();
            GoblinTrader goblin = stage.goblin;
            if (goblin != null) {
                Vec3 at = goblin.position();
                Vec3 forward = Vec3.directionFromRotation(0.0f, goblin.getYRot());
                tp(level, self, at.add(forward.scale(4.0)).add(0.0, 1.62, 0.0), at.add(0.0, 1.2, 0.0));
            }
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.server(level -> {
            ServerPlayer self = self(level, stage);
            self.setData(ModAttachments.DUNGEON_RANK, 10);
            DungeonRanks.add(self, 2);
        }));
        steps.add(Step.waitTicks(22));
        steps.add(Step.screenshot("tiefe_rang"));
        steps.add(Step.waitTicks(90));
        steps.add(Step.once(minecraft -> minecraft.options.keyPlayerList.setDown(true)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("tiefe_rangliste"));
        steps.add(Step.once(minecraft -> minecraft.options.keyPlayerList.setDown(false)));

        // ---- die Sanduhr am Bildschirmrand: oben in der Ankunft bei Brunhild und Falko, noch 27 Minuten – dann die letzten
        // Augenblicke nach dem Sieg (roter Sand, es bebt). (Schwebend, damit ihn nichts verschiebt.)
        steps.add(Step.server(level -> {
            ServerPlayer self = self(level, stage);
            ServerLevel realm = realm(level);
            if (stage.dungeon == null || realm == null) {
                return;
            }
            Vec3 at = Vec3.atBottomCenterOf(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder.arrival(stage.dungeon.index(), stage.dungeon.plan()));
            // (weit genug auseinander, dass sich ihre Namen nicht überdecken)
            place(realm, stage.brunhild, at.add(1.8, 0.0, 4.5), 165.0f);
            place(realm, stage.falko, at.add(-1.8, 0.0, 4.7), 195.0f);
            self.getAbilities().mayfly = true;
            self.getAbilities().flying = true;
            self.onUpdateAbilities();
            self.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            tp(level, self, at.add(0.2, 1.62, 0.0), at.add(0.0, 1.15, 4.6));
            stage.dungeon.setClock(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonCollapse.HOURGLASS_TICKS - 32400L);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.screenshot("tiefe_sanduhr"));
        steps.add(Step.server(level -> {
            ServerLevel realm = realm(level);
            if (stage.dungeon == null || realm == null) {
                return;
            }
            io.github.sirschrolli.kingdomsatwar.dungeon.DungeonCollapse.conquered(realm, stage.dungeon);
            stage.dungeon.setDoom(level.getServer().overworld().getGameTime() + 880L);
            // (schräg von der anderen Seite und etwas erhöht: die beiden am Schrein, darüber rieselt es von der Decke)
            Vec3 at = Vec3.atBottomCenterOf(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder.arrival(stage.dungeon.index(), stage.dungeon.plan()));
            tp(level, self(level, stage), at.add(2.3, 2.3, 0.6), at.add(-0.4, 1.0, 4.6));
        }));
        steps.add(Step.waitTicks(25));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.screenshot("tiefe_sanduhr_sieg"));
        steps.add(Step.server(level -> {
            for (ServerPlayer guest : new ServerPlayer[] {stage.brunhild, stage.falko}) {
                if (guest != null) {
                    ShowcaseGuest.leave(level, guest);
                }
            }
        }));
        steps.add(Step.quit());
    }

    private static ServerLevel realm(ServerLevel level) {
        return DungeonWorlds.realm(level.getServer(), DungeonTheme.CRYPT);
    }

    /** Stellt einen Gast an eine andere Stelle, mit Blick nach {@code yaw}. */
    private static void place(ServerLevel realm, ServerPlayer guest, Vec3 pos, float yaw) {
        if (guest == null) {
            return;
        }
        guest.teleportTo(realm, pos.x, pos.y, pos.z, java.util.Set.of(), yaw, 0.0f, true);
        guest.setYHeadRot(yaw);
        guest.setYBodyRot(yaw);
    }

    private static void tp(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        String command = String.format(Locale.ROOT, "execute in %s run tp %s %.2f %.2f %.2f %.1f %.1f", DungeonTheme.CRYPT.level().identifier(),
                player.getScoreboardName(), eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }

    /** Ein Samen mit mindestens zwei Ebenen und einer Dunkelkammer auf einer der beiden oberen. */
    private static long pick() {
        for (int k = 0; k < 4000; k++) {
            long seed = 0x3320_0000L + k * 7919L;
            DungeonPlan plan = DungeonPlan.of(seed);
            if (plan.grid > 12 || plan.floors < 2) {
                continue;
            }
            for (int f = 0; f < 2; f++) {
                for (Room room : plan.rooms(f)) {
                    if (room.kind == Kind.DARK) {
                        return seed;
                    }
                }
            }
        }
        return 0x3320_0000L;
    }

    private static void build(ServerLevel overworld, Stage stage) {
        ServerLevel realm = realm(overworld);
        if (realm == null) {
            stage.lit = true;
            return;
        }
        DungeonWorlds worlds = DungeonWorlds.of(overworld.getServer());
        // (mit dem Fluch Sanduhr: ihre Uhr läuft, solange man darin ist – am Bildschirmrand die Sanduhr)
        DungeonWorlds.Dungeon dungeon = worlds.createAt(INDEX, overworld.dimension(), new BlockPos(6100, 120, -8300), DungeonTheme.CRYPT, pick(),
                DungeonBane.HOURGLASS);
        stage.dungeon = dungeon;
        DungeonWorlds.build(realm, dungeon, 1);
        worlds.save(overworld.getServer());
        DungeonPlan plan = dungeon.plan();
        for (int f = 0; f < 2 && stage.dark == null; f++) {
            for (Room room : plan.rooms(f)) {
                if (room.kind == Kind.DARK) {
                    stage.dark = room;
                    break;
                }
            }
        }
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int size = plan.grid * DungeonRealm.CELL;
        AABB all = new AABB(corner.getX(), DungeonRealm.floorY(1) - 6, corner.getZ(), corner.getX() + size + 1, DungeonRealm.floorY(0) + 16,
                corner.getZ() + size + 1);
        // der Goblin und der Pirscher in der Dunkelkammer bleiben, die anderen Gegner gehen
        AABB dark = stage.dark == null ? null : new AABB(DungeonRealm.cellCenter(dungeon.index(), stage.dark.floor, stage.dark.i0, stage.dark.j0))
                .inflate(7, 6, 7);
        for (Mob mob : realm.getEntitiesOfClass(Mob.class, all)) {
            if (mob instanceof GoblinTrader goblin) {
                stage.goblin = goblin;
            } else if (mob instanceof ShadeStalkerEntity stalker && dark != null && dark.contains(stalker.position()) && stage.stalker == null) {
                stage.stalker = stalker;
            } else if (mob.entityTags().contains(DungeonFurnisher.MOB_TAG)) {
                mob.discard();
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Tiefe: Goblin {}, Pirscher {}, Dunkelkammer {}", stage.goblin, stage.stalker, stage.dark);
        // zwei Gefährten mit Rängen für die Spielerliste (weit weg, am Fuß der Treppe der oberen Ebene)
        if (stage.goblin != null) {
            // (in der Ankunft oben – weit weg vom Stand, sie sollen nur in der Spielerliste stehen)
            Vec3 at = Vec3.atBottomCenterOf(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder.arrival(dungeon.index(), plan));
            stage.brunhild = ShowcaseGuest.join(realm, "Brunhild", at.add(1.5, 0.0, 2.0), 0.0f, new ItemStack(Items.IRON_SWORD), GameType.SURVIVAL);
            stage.brunhild.setData(ModAttachments.DUNGEON_RANK, 52);
            stage.falko = ShowcaseGuest.join(realm, "Falko", at.add(-1.5, 0.0, 2.0), 0.0f, new ItemStack(Items.BOW), GameType.SURVIVAL);
            stage.falko.setData(ModAttachments.DUNGEON_RANK, 6);
            for (ServerPlayer guest : new ServerPlayer[] {stage.brunhild, stage.falko}) {
                guest.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 600, 4, false, false));
                guest.refreshTabListName();
            }
        }
        List<CompletableFuture<?>> pending = new ArrayList<>();
        var light = realm.getChunkSource().getLightEngine();
        for (int cx = (corner.getX() - 8) >> 4; cx <= (corner.getX() + size + 8) >> 4; cx++) {
            for (int cz = (corner.getZ() - 8) >> 4; cz <= (corner.getZ() + size + 8) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    @SuppressWarnings("unused")
    private static void hand(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }
}
