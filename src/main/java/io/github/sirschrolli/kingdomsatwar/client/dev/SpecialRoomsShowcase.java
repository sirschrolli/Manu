package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.SacrificeAltarBlock;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.WishingWellBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.SecretMechanisms;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Secrets;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Die besonderen Räume im Bild ({@code raeume}, 3.3.1): ein Dungeon der Gruft, seine oberen drei Ebenen gebaut. Die Bibliothek der Tiefe
 * mit ihrem Bücherschrank – das lockere Buch dreht das Regal auf, dahinter die Truhe; der Opferaltar, dann ein Blutopfer aus eigener
 * Sicht (drei Herzen weniger, Stärke und Widerstand); der Wunschbrunnen, eine Goldmünze in der Hand; die Dunkelkammer – erst in der
 * Finsternis, dann mit Nachtsicht.
 */
final class SpecialRoomsShowcase {
    /** Die Nummer des vorgeführten Dungeons. */
    private static final int INDEX = 997;

    private SpecialRoomsShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile DungeonWorlds.Dungeon dungeon;
        final Map<Kind, Room> rooms = new EnumMap<>(Kind.class);
        final Map<Kind, BlockPos> marks = new EnumMap<>(Kind.class);
        volatile java.util.UUID self;
    }

    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    static void raeume(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(75);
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
                KingdomsAtWar.LOGGER.error("[Showcase] Räume: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 12000));
        steps.add(Step.until(() -> stage.lit, 6000));
        steps.add(Step.waitTicks(20));

        // ---- die Bibliothek der Tiefe: zu, dann das lockere Buch – das Regal dreht sich, dahinter die Truhe
        shot(steps, stage, Kind.LIBRARY, "raeume_bibliothek", 3.2, 1.6, 1.9);
        steps.add(Step.server(level -> {
            ServerLevel realm = realm(level);
            BlockPos book = find(realm, stage, Kind.LIBRARY, s -> s.is(Secrets.LOOSE_BOOK.get()));
            if (realm != null && book != null) {
                SecretMechanisms.trigger(realm, book);
            }
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("raeume_bibliothek_offen"));

        // ---- der Opferaltar: das Blut in der Mulde – dann ein Blutopfer aus eigener Sicht
        shot(steps, stage, Kind.ALTAR, "raeume_altar", 4.4, 0.0, 2.2);
        firstPerson(steps, stage, Kind.ALTAR, ItemStack.EMPTY);
        steps.add(Step.server(level -> {
            ServerLevel realm = realm(level);
            BlockPos altar = stage.marks.get(Kind.ALTAR);
            if (realm != null && altar != null) {
                SacrificeAltarBlock.offer(realm, altar, realm.getBlockState(altar), self(level, stage), ItemStack.EMPTY);
            }
        }));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("raeume_altar_opfer"));
        spectator(steps);

        // ---- der Wunschbrunnen: von der Seite, dann eine Goldmünze in der Hand
        shot(steps, stage, Kind.WELL, "raeume_brunnen", 4.6, 0.0, 2.6);
        firstPerson(steps, stage, Kind.WELL, new ItemStack(ModItems.GOLD_COIN.get(), 3));
        steps.add(Step.screenshot("raeume_brunnen_muenze"));
        steps.add(Step.server(level -> {
            ServerLevel realm = realm(level);
            BlockPos well = stage.marks.get(Kind.WELL);
            ServerPlayer self = self(level, stage);
            if (realm != null && well != null) {
                WishingWellBlock.wish(realm, well, realm.getBlockState(well), self, self.getMainHandItem(), net.minecraft.util.RandomSource.create(77L));
            }
        }));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("raeume_brunnen_wunsch"));
        spectator(steps);

        // ---- die Dunkelkammer: in der Finsternis – und mit Nachtsicht
        firstPerson(steps, stage, Kind.DARK, ItemStack.EMPTY);
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("raeume_dunkel"));
        steps.add(Step.server(level -> self(level, stage).addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 60, 0, false, false))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("raeume_dunkel_nachtsicht"));
        steps.add(Step.quit());
    }

    private static ServerLevel realm(ServerLevel level) {
        return DungeonWorlds.realm(level.getServer(), DungeonTheme.CRYPT);
    }

    /** Von der Mitte des Raums weg zu dem, worum es geht – waagrecht (steht es in der Mitte: schräg zur Ecke). */
    private static Vec3 away(BlockPos center, BlockPos mark, Vec3 fallback) {
        Vec3 away = new Vec3(center.getX() - mark.getX(), 0.0, center.getZ() - mark.getZ());
        return away.lengthSqr() < 1.0 ? fallback.normalize() : away.normalize();
    }

    /**
     * Ein Bild des Raums dieser Art (als Zuschauer, ohne Anzeige): {@code dist} Schritte von dem, worum es geht, zur Raummitte hin, um
     * {@code side} zur Seite und {@code up} über seinem Fuß.
     */
    private static void shot(Deque<Step> steps, Stage stage, Kind kind, String name, double dist, double side, double up) {
        steps.add(Step.server(level -> {
            clear(level, stage);
            BlockPos mark = stage.marks.get(kind);
            Room room = stage.rooms.get(kind);
            if (mark == null || room == null) {
                return;
            }
            BlockPos center = DungeonRealm.cellCenter(stage.dungeon.index(), room.floor, room.i0, room.j0);
            Vec3 dir = away(center, mark, new Vec3(-0.7, 0.0, -0.7));
            Vec3 foot = Vec3.atBottomCenterOf(mark);
            Vec3 eye = foot.add(dir.scale(dist)).add(new Vec3(dir.z, 0.0, -dir.x).scale(side)).add(0.0, up, 0.0);
            tp(level, self(level, stage), eye, foot.add(0.0, 0.8, 0.0));
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot(name));
    }

    /** Selbst im Überlebensmodus vor dem Raum dieser Art (zwei Schritte davor, den Blick darauf), mit {@code hand} in der Hand. */
    private static void firstPerson(Deque<Step> steps, Stage stage, Kind kind, ItemStack hand) {
        steps.add(Step.server(level -> {
            clear(level, stage);
            BlockPos mark = stage.marks.get(kind);
            Room room = stage.rooms.get(kind);
            if (mark == null || room == null) {
                return;
            }
            ServerPlayer self = self(level, stage);
            self.setGameMode(GameType.SURVIVAL);
            self.getInventory().clearContent();
            self.setItemInHand(InteractionHand.MAIN_HAND, hand.copy());
            self.removeAllEffects();
            self.setHealth(self.getMaxHealth());
            self.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 600, 4, false, false));
            BlockPos center = DungeonRealm.cellCenter(stage.dungeon.index(), room.floor, room.i0, room.j0);
            Vec3 dir = away(center, mark, new Vec3(0.0, 0.0, -1.0));
            double dist = kind == Kind.DARK ? 4.5 : kind == Kind.ALTAR ? 3.4 : 2.1;
            Vec3 feet = new Vec3(mark.getX() + 0.5, center.getY(), mark.getZ() + 0.5).add(dir.scale(dist));
            double look = kind == Kind.DARK ? 0.6 : kind == Kind.WELL ? 0.1 : 0.7;
            tp(level, self, feet.add(0.0, 1.62, 0.0), Vec3.atBottomCenterOf(mark).add(0.0, look, 0.0));
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.waitTicks(10));
    }

    private static void spectator(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.waitTicks(5));
    }

    /** Dorthin, den Blick auf {@code target} – mit dem Befehl, wie in den anderen Vorführungen (das setzt auch den Blick verlässlich). */
    private static void tp(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        String command = String.format(Locale.ROOT, "execute in %s run tp %s %.2f %.2f %.2f %.1f %.1f", DungeonTheme.CRYPT.level().identifier(),
                player.getScoreboardName(), eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }

    /** Die erwachten Gegner fort (sie sollen nicht ins Bild laufen). */
    private static void clear(ServerLevel level, Stage stage) {
        ServerLevel realm = realm(level);
        if (realm == null || stage.dungeon == null) {
            return;
        }
        BlockPos corner = DungeonRealm.corner(stage.dungeon.index());
        int size = stage.dungeon.plan().grid * DungeonRealm.CELL;
        for (Mob mob : realm.getEntitiesOfClass(Mob.class, new AABB(corner.getX(), DungeonRealm.floorY(3) - 12, corner.getZ(), corner.getX() + size + 1,
                DungeonRealm.floorY(0) + 16, corner.getZ() + size + 1), m -> m.entityTags().contains(DungeonFurnisher.MOB_TAG))) {
            mob.discard();
        }
    }

    private static BlockPos find(ServerLevel realm, Stage stage, Kind kind, Predicate<BlockState> wanted) {
        Room room = stage.rooms.get(kind);
        if (realm == null || room == null) {
            return null;
        }
        BlockPos center = DungeonRealm.cellCenter(stage.dungeon.index(), room.floor, room.i0, room.j0);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-7, -1, -7), center.offset(7, 6, 7))) {
            if (wanted.test(realm.getBlockState(pos))) {
                return pos.immutable();
            }
        }
        return null;
    }

    /** Ein Samen, dessen obere drei Ebenen alle vier besonderen Räume haben (die Bibliothek mit einer stillen Mauer). */
    private static long pick() {
        for (int k = 0; k < 4000; k++) {
            long seed = 0x3310_0000L + k * 7919L;
            DungeonPlan plan = DungeonPlan.of(seed);
            if (plan.grid > 12 || plan.floors < 3) {
                continue;
            }
            Map<Kind, Room> found = new EnumMap<>(Kind.class);
            for (int f = 0; f < 3; f++) {
                for (Room room : plan.rooms(f)) {
                    if (DungeonPlan.SPECIAL.contains(room.kind)) {
                        found.putIfAbsent(room.kind, room);
                    }
                }
            }
            Room library = found.get(Kind.LIBRARY);
            if (found.size() == 4 && library != null) {
                for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    if (plan.link(library.floor, library.i0, library.j0, dir) == null) {
                        return seed;
                    }
                }
            }
        }
        return 0x3310_0000L;
    }

    private static void build(ServerLevel overworld, Stage stage) {
        ServerLevel realm = realm(overworld);
        if (realm == null) {
            stage.lit = true;
            return;
        }
        DungeonWorlds worlds = DungeonWorlds.of(overworld.getServer());
        BlockPos gate = new BlockPos(5900, 120, -8100);
        DungeonWorlds.Dungeon dungeon = worlds.createAt(INDEX, overworld.dimension(), gate, DungeonTheme.CRYPT, pick(), DungeonBane.CAT_EYES);
        stage.dungeon = dungeon;
        DungeonWorlds.buildBare(realm, dungeon, 2);
        worlds.save(overworld.getServer());
        DungeonPlan plan = dungeon.plan();
        for (int f = 0; f < Math.min(3, plan.floors); f++) {
            for (Room room : plan.rooms(f)) {
                if (DungeonPlan.SPECIAL.contains(room.kind)) {
                    stage.rooms.putIfAbsent(room.kind, room);
                }
            }
        }
        BlockPos door = find(realm, stage, Kind.LIBRARY, s -> s.is(Secrets.SECRET_SHELF.get()));
        if (door != null) {
            stage.marks.put(Kind.LIBRARY, door);
        }
        BlockPos altar = find(realm, stage, Kind.ALTAR, s -> s.is(Dungeons.SACRIFICE_ALTAR.get()));
        if (altar != null) {
            stage.marks.put(Kind.ALTAR, altar);
        }
        BlockPos well = find(realm, stage, Kind.WELL, s -> s.is(Dungeons.WISHING_WELL.get()));
        if (well != null) {
            stage.marks.put(Kind.WELL, well);
        }
        BlockPos chest = find(realm, stage, Kind.DARK, s -> s.is(Blocks.CHEST));
        if (chest != null) {
            stage.marks.put(Kind.DARK, chest);
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Räume: {} – {}", stage.rooms.keySet(), stage.marks);
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int size = plan.grid * DungeonRealm.CELL;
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
    private static String fmt(Vec3 v) {
        return String.format(Locale.ROOT, "%.1f %.1f %.1f", v.x, v.y, v.z);
    }
}
