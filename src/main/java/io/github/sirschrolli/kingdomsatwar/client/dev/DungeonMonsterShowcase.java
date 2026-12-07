package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonShape;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.DungeonMonster;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Die Gegner der Dungeons im Bild ({@code dungeon_gegner}, 3.2.11): jeder in einem großen Raum seiner Dungeonart, von vorn und schräg
 * von der Seite, dazu im gewöhnlichen Hieb und in seinen Künsten (ein Bild mitten in der Bewegung).
 */
final class DungeonMonsterShowcase {
    /** Die Nummern der vorgeführten Dungeons (je Dungeonart einer). */
    private static final int FIRST = 980;

    /**
     * Ein Gegner: seine Art, seine Dungeonart, wie weit die Kamera steht und wie hoch; {@code poses}: je Bewegung (0 der Hieb, 1.. die
     * Künste) nach wie vielen Ticks das Bild entsteht (-1: keins).
     */
    record Actor(String name, Supplier<? extends EntityType<? extends Mob>> type, DungeonTheme theme, double distance, double height, int[] poses) {
    }

    private static final List<Actor> ALL = List.of(
            new Actor("grave_warden", ModEntities.GRAVE_WARDEN, DungeonTheme.CRYPT, 3.8, 1.7, new int[] {4, 10, 15}),
            new Actor("crypt_crawler", ModEntities.CRYPT_CRAWLER, DungeonTheme.CRYPT, 2.8, 1.2, new int[] {3, 10}),
            new Actor("bone_caller", ModEntities.BONE_CALLER, DungeonTheme.CRYPT, 3.8, 1.7, new int[] {-1, 13, 24, 3}),
            new Actor("wailing_spirit", ModEntities.WAILING_SPIRIT, DungeonTheme.CRYPT, 3.4, 1.6, new int[] {-1, 21, 6}),
            new Actor("slag_golem", ModEntities.SLAG_GOLEM, DungeonTheme.FORGE, 4.6, 1.8, new int[] {5, 19, 21}),
            new Actor("spark_imp", ModEntities.SPARK_IMP, DungeonTheme.FORGE, 2.4, 1.1, new int[] {-1, 6, 3}),
            new Actor("hammer_thrall", ModEntities.HAMMER_THRALL, DungeonTheme.FORGE, 4.0, 1.7, new int[] {7, 23}),
            new Actor("soot_wing", ModEntities.SOOT_WING, DungeonTheme.FORGE, 3.2, 3.0, new int[] {3, 14}),
            new Actor("frost_spirit", ModEntities.FROST_SPIRIT, DungeonTheme.ICE, 3.6, 1.8, new int[] {-1, 9, 26}),
            new Actor("ice_spider", ModEntities.ICE_SPIDER, DungeonTheme.ICE, 3.4, 1.6, new int[] {4, 11}),
            new Actor("rime_wolf", ModEntities.RIME_WOLF, DungeonTheme.ICE, 3.0, 1.3, new int[] {4, 16, 10}),
            new Actor("frost_tortoise", ModEntities.FROST_TORTOISE, DungeonTheme.ICE, 3.6, 1.6, new int[] {5, 14}),
            new Actor("shell_warrior", ModEntities.SHELL_WARRIOR, DungeonTheme.SUNKEN, 3.6, 1.7, new int[] {7, 8, -1, 13}),
            new Actor("deep_eel", ModEntities.DEEP_EEL, DungeonTheme.SUNKEN, 3.4, 1.6, new int[] {4, 16, 10}),
            new Actor("coral_golem", ModEntities.CORAL_GOLEM, DungeonTheme.SUNKEN, 4.4, 1.8, new int[] {6, 15, 19}),
            new Actor("silt_kraken", ModEntities.SILT_KRAKEN, DungeonTheme.SUNKEN, 2.8, 1.3, new int[] {4, 9, 14}),
            // je Dungeonart ein Champion (mit der Aura seiner Art)
            new Actor("champion_grave_warden", ModEntities.GRAVE_WARDEN, DungeonTheme.CRYPT, 3.8, 1.7, new int[] {}),
            new Actor("champion_hammer_thrall", ModEntities.HAMMER_THRALL, DungeonTheme.FORGE, 4.0, 1.7, new int[] {}),
            new Actor("champion_ice_spider", ModEntities.ICE_SPIDER, DungeonTheme.ICE, 3.6, 1.7, new int[] {}),
            new Actor("champion_shell_warrior", ModEntities.SHELL_WARRIOR, DungeonTheme.SUNKEN, 3.6, 1.7, new int[] {}));

    /** Die vorgeführten Gegner; mit {@code -Dkingdomsatwar.gegner=forge,ice} nur die dieser Dungeonarten. */
    static final List<Actor> ACTORS = only(System.getProperty("kingdomsatwar.gegner", ""));

    private static List<Actor> only(String themes) {
        if (themes.isBlank()) {
            return ALL;
        }
        List<String> wanted = List.of(themes.toLowerCase(Locale.ROOT).split(","));
        return ALL.stream().filter(a -> wanted.contains(a.theme().name().toLowerCase(Locale.ROOT))).toList();
    }

    private DungeonMonsterShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        final Map<DungeonTheme, Room> rooms = new EnumMap<>(DungeonTheme.class);
        final Map<DungeonTheme, DungeonWorlds.Dungeon> dungeons = new EnumMap<>(DungeonTheme.class);
        /** Je Gegner: der Befehl, der die Kamera stellt (vorn und schräg). */
        final Map<String, String> cams = new ConcurrentHashMap<>();
        final Map<String, java.util.UUID> ids = new ConcurrentHashMap<>();
        final java.util.Set<String> placed = ConcurrentHashMap.newKeySet();
    }

    static void gegner(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(6);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(60);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "difficulty normal", "gamerule advance_time false", "time set 6000",
                "weather clear", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(level -> {
            try {
                build(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Dungeongegner: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 12000));
        steps.add(Step.until(() -> stage.lit, 6000));
        steps.add(Step.waitTicks(20));
        // (bis der Server wieder im Takt ist)
        steps.add((minecraft, ticks) -> {
            var server = minecraft.getSingleplayerServer();
            return ticks > 1200 || ticks > 40 && server != null && server.getAverageTickTimeNanos() < 40_000_000L;
        });
        for (Actor actor : ACTORS) {
            steps.add(Step.server(level -> {
                try {
                    place(level, stage, actor);
                } finally {
                    stage.placed.add(actor.name());
                }
            }));
            steps.add(Step.until(() -> stage.placed.contains(actor.name()), 400));
            for (String view : new String[] {"vorn", "schraeg"}) {
                String name = actor.name() + "_" + view;
                steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(stage.cams.getOrDefault(name, "say kein Bild " + name))));
                steps.add(Step.waitTicks(30));
                steps.add(Step.waitForChunks(1500));
                steps.add(Step.waitTicks(10));
                steps.add(Step.screenshot(name));
            }
            // die Bewegungen: das Ereignis an den Client, dann ein Bild mitten darin
            for (int i = 0; i < actor.poses().length; i++) {
                int ticks = actor.poses()[i];
                if (ticks < 0) {
                    continue;
                }
                byte event = i == 0 ? DungeonMonster.EVENT_ATTACK : (byte) (DungeonMonster.EVENT_SKILL + i - 1);
                // (gleich im Client: so liegt das Bild genau in der Bewegung, auch wenn der Server noch nachhinkt)
                steps.add(Step.once(minecraft -> {
                    // (nach der Kennung: wird der Chunk entladen und neu geladen, hat das Wesen eine neue Nummer)
                    java.util.UUID id = stage.ids.get(actor.name());
                    if (minecraft.level != null && id != null) {
                        for (var entity : minecraft.level.entitiesForRendering()) {
                            if (id.equals(entity.getUUID())) {
                                entity.handleEntityEvent(event);
                            }
                        }
                    }
                }));
                steps.add(Step.waitTicks(ticks));
                // (angehalten, damit das Bild genau diesen Augenblick zeigt – der Screenshot wartet noch ein paar gezeichnete Bilder)
                steps.add(Step.command("tick freeze"));
                steps.add(Step.screenshot(actor.name() + "_pose" + i));
                steps.add(Step.command("tick unfreeze"));
                steps.add(Step.waitTicks(30));
            }
            // der Darsteller geht, solange sein Raum noch geladen ist (sonst kehrte er beim nächsten Besuch zurück)
            steps.add(Step.server(level -> dismiss(level, stage, actor)));
        }
        steps.add(Step.quit());
    }

    /** Räumt den Raum eines Darstellers (ihn und was er gerufen hat). */
    private static void dismiss(ServerLevel overworld, Stage stage, Actor actor) {
        ServerLevel realm = DungeonWorlds.realm(overworld.getServer(), actor.theme());
        Room room = stage.rooms.get(actor.theme());
        DungeonWorlds.Dungeon dungeon = stage.dungeons.get(actor.theme());
        if (realm == null || room == null || dungeon == null) {
            return;
        }
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int y0 = DungeonRealm.floorY(0);
        for (Mob old : realm.getEntitiesOfClass(Mob.class, new AABB(corner.getX() + DungeonBuilder.x0(room), y0 - 2, corner.getZ() + DungeonBuilder.z0(room),
                corner.getX() + DungeonBuilder.x1(room) + 1, y0 + 12, corner.getZ() + DungeonBuilder.z1(room) + 1))) {
            old.discard();
        }
    }

    private static String cam(DungeonTheme theme, Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        return String.format(Locale.ROOT, "execute in %s run tp @s %.2f %.2f %.2f %.1f %.1f", theme.level().identifier(), eye.x, eye.y - 1.62, eye.z,
                yaw, pitch);
    }

    /** Je Dungeonart ein Dungeon; dort ein großer Raum der obersten Ebene, ohne Gegner. */
    private static void build(ServerLevel overworld, Stage stage) {
        DungeonWorlds worlds = DungeonWorlds.of(overworld.getServer());
        List<CompletableFuture<?>> pending = new ArrayList<>();
        int n = 0;
        for (DungeonTheme theme : DungeonTheme.values()) {
            if (ACTORS.stream().noneMatch(a -> a.theme() == theme)) {
                continue;
            }
            ServerLevel realm = DungeonWorlds.realm(overworld.getServer(), theme);
            if (realm == null) {
                continue;
            }
            DungeonWorlds.Dungeon dungeon = worlds.createAt(FIRST + n, overworld.dimension(), new BlockPos(n * 40, 100, 0), theme, pick(theme),
                    DungeonBane.MORTALITY);
            n++;
            DungeonWorlds.build(realm, dungeon, 0);
            DungeonPlan plan = dungeon.plan();
            BlockPos corner = DungeonRealm.corner(dungeon.index());
            int y0 = DungeonRealm.floorY(0);
            int size = plan.grid * DungeonRealm.CELL;
            for (Mob mob : realm.getEntitiesOfClass(Mob.class, new AABB(corner.getX(), y0 - 12, corner.getZ(), corner.getX() + size + 1, y0 + 16,
                    corner.getZ() + size + 1), m -> m.entityTags().contains(DungeonFurnisher.MOB_TAG))) {
                mob.discard();
            }
            Room room = plan.rooms(0).stream().filter(r -> r.kind == Kind.HALL || r.kind == Kind.CHAMBER)
                    .max(Comparator.comparingInt(r -> (r.i1 - r.i0 + 1) * (r.j1 - r.j0 + 1) * 10 + (r.kind == Kind.CHAMBER ? 1 : 0))).orElse(null);
            if (room != null) {
                stage.rooms.put(theme, room);
                stage.dungeons.put(theme, dungeon);
            }
            var light = realm.getChunkSource().getLightEngine();
            for (int cx = (corner.getX() - 8) >> 4; cx <= (corner.getX() + size + 8) >> 4; cx++) {
                for (int cz = (corner.getZ() - 8) >> 4; cz <= (corner.getZ() + size + 8) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
        }
        worlds.save(overworld.getServer());
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    private static long pick(DungeonTheme theme) {
        for (int k = 0; k < 5000; k++) {
            long seed = 0x3211A000L + theme.ordinal() * 1000003L + k * 7919L;
            DungeonPlan plan = DungeonPlan.of(seed);
            if (plan.shape != DungeonShape.ISLANDS && plan.rooms(0).stream().anyMatch(r -> r.kind == Kind.CHAMBER && r.i1 > r.i0)) {
                return seed;
            }
        }
        return 0x3211A000L;
    }

    /** Stellt den Gegner nahe der Raummitte auf, mit dem Blick zur Kamera; der vorige Darsteller geht. */
    private static void place(ServerLevel overworld, Stage stage, Actor actor) {
        ServerLevel realm = DungeonWorlds.realm(overworld.getServer(), actor.theme());
        Room room = stage.rooms.get(actor.theme());
        DungeonWorlds.Dungeon dungeon = stage.dungeons.get(actor.theme());
        if (realm == null || room == null || dungeon == null) {
            return;
        }
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int y0 = DungeonRealm.floorY(0);
        Vec3 middle = new Vec3(corner.getX() + (DungeonBuilder.x0(room) + DungeonBuilder.x1(room)) / 2.0 + 0.5, y0,
                corner.getZ() + (DungeonBuilder.z0(room) + DungeonBuilder.z1(room)) / 2.0 + 0.5);
        // die vorigen Darsteller gehen (alle Wesen im Raum außer Spielern)
        for (Mob old : realm.getEntitiesOfClass(Mob.class, new AABB(corner.getX() + DungeonBuilder.x0(room), y0 - 2, corner.getZ() + DungeonBuilder.z0(room),
                corner.getX() + DungeonBuilder.x1(room) + 1, y0 + 12, corner.getZ() + DungeonBuilder.z1(room) + 1))) {
            old.discard();
        }
        Vec3 spot = null;
        Vec3 front = null;
        search:
        for (int r = 0; r <= 4; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    Vec3 at = middle.add(dx, 0.0, dz);
                    if (!free(realm, at, 3)) {
                        continue;
                    }
                    for (int k = 0; k < 8; k++) {
                        double angle = Math.PI * k / 4.0;
                        Vec3 dir = new Vec3(Math.sin(angle), 0.0, Math.cos(angle));
                        Vec3 eye = at.add(dir.scale(actor.distance())).add(0.0, actor.height(), 0.0);
                        if (free(realm, eye.subtract(0.0, 1.0, 0.0), 2) && clear(realm, eye, at.add(0.0, 1.0, 0.0))) {
                            spot = at;
                            front = dir;
                            break search;
                        }
                    }
                }
            }
        }
        if (spot == null) {
            return;
        }
        Mob mob = actor.type().get().create(realm, EntitySpawnReason.COMMAND);
        if (mob == null) {
            return;
        }
        float yaw = (float) (-Math.atan2(front.x, front.z) * 180.0 / Math.PI);
        if (mob instanceof io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SootWing) {
            // (die Rußschwinge flattert in Kopfhöhe)
            spot = spot.add(0.0, 1.3, 0.0);
        } else if (mob instanceof io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.FrostSpirit) {
            // (der Frostgeist schwebt)
            spot = spot.add(0.0, 0.4, 0.0);
        }
        if (actor.name().startsWith("champion_")) {
            io.github.sirschrolli.kingdomsatwar.dungeon.DungeonChampions.crown(mob, actor.theme(), 3);
        }
        mob.snapTo(spot.x, spot.y, spot.z, yaw, 0.0f);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.setSilent(true);
        realm.addFreshEntity(mob);
        stage.ids.put(actor.name(), mob.getUUID());
        Vec3 chest = spot.add(0.0, mob.getBbHeight() * 0.55, 0.0);
        Vec3 eye = spot.add(front.scale(actor.distance())).add(0.0, actor.height(), 0.0);
        stage.cams.put(actor.name() + "_vorn", cam(actor.theme(), eye, chest));
        Vec3 side = front.yRot((float) Math.toRadians(40.0));
        Vec3 eye2 = spot.add(side.scale(actor.distance() * 0.95)).add(0.0, actor.height() + 0.3, 0.0);
        stage.cams.put(actor.name() + "_schraeg", cam(actor.theme(), clear(realm, eye2, chest) ? eye2 : eye, chest));
    }

    /** Ist hier Platz (so viele Blöcke hoch frei, darunter fester Boden)? */
    private static boolean free(ServerLevel level, Vec3 feet, int height) {
        BlockPos pos = BlockPos.containing(feet.x, feet.y + 0.1, feet.z);
        for (int k = 0; k < height; k++) {
            if (!level.getBlockState(pos.above(k)).getCollisionShape(level, pos.above(k)).isEmpty()) {
                return false;
            }
        }
        return height == 2 || !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
    }

    private static boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType()
                == HitResult.Type.MISS;
    }
}
