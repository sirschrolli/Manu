package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Prüfung aller eigenen Bauwerke in echtem Gelände ({@code worldsiteaudit[_<filter>]}): jedes Bauwerk der Mod wird in seiner
 * Welt gesucht (wie /locate), ganz erzeugt und geprüft – Wesen, die in Blöcken stecken, und die Fehler der Bauprüfung
 * (halbe Betten und Türen, Truhen, die nicht aufgehen, Dinge ohne Halt) –, dann von außen schräg von oben und von innen
 * fotografiert. Alles steht im Protokoll unter „[Audit]“. {@code filter}: ein Teil des Namens (z. B. „thorn“) oder leer.
 */
final class SiteAudit {
    /** Höchstens so viele Bauwerke je Lauf. */
    private static final int SLOTS = 160;

    private record Target(Holder<Structure> structure, String name) {}

    private record View(ResourceKey<Level> dim, double x, double y, double z, float yaw, float pitch, String name) {}

    private SiteAudit() {}

    static void audit(Deque<Step> steps, String filter) {
        List<Target> targets = new ArrayList<>();
        List<View> views = new java.util.concurrent.CopyOnWriteArrayList<>();
        java.util.concurrent.atomic.AtomicInteger slotDone = new java.util.concurrent.atomic.AtomicInteger(-1);
        steps.add(Step.hud(false));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.command("effect give @s minecraft:night_vision infinite 0 true"));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(10)));
        steps.add(Step.server(level -> {
            var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
            registry.listElements().forEach(holder -> {
                Identifier id = holder.key().identifier();
                // mehrere Bauwerke mit „+“: worldsiteaudit_village+end_quarry
                if (id.getNamespace().equals(KingdomsAtWar.MODID) && (filter.isEmpty()
                        || java.util.Arrays.stream(filter.split("\\+")).anyMatch(part -> id.getPath().contains(part)))) {
                    targets.add(new Target(holder, id.getPath()));
                }
            });
            targets.sort(java.util.Comparator.comparing(Target::name));
            KingdomsAtWar.LOGGER.info("[Audit] {} Bauwerke zu prüfen", targets.size());
        }));
        // der Bericht über die Wesen eines Bauwerks, wenn sie beim Prüfen noch nicht geladen waren (siehe check)
        java.util.concurrent.atomic.AtomicReference<Runnable> later = new java.util.concurrent.atomic.AtomicReference<>();
        for (int n = 0; n < SLOTS; n++) {
            int slot = n;
            steps.add(Step.server(level -> {
                views.clear();
                if (slot < targets.size()) {
                    check(level, targets.get(slot), views, later);
                }
                slotDone.set(slot);
            }));
            // die Prüfung läuft auf dem Server: erst weiter, wenn sie fertig ist (sonst fehlen die Blickpunkte)
            steps.add((minecraft, ticks) -> slotDone.get() >= slot);
            for (int v = 0; v < 5; v++) {
                int index = v;
                steps.add(Step.once(minecraft -> {
                    if (slot < targets.size() && index < views.size()) {
                        View view = views.get(index);
                        minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "execute in %s run tp @s %.2f %.2f %.2f %.1f %.1f",
                                view.dim().identifier(), view.x(), view.y(), view.z(), view.yaw(), view.pitch()));
                    }
                }));
                steps.add((minecraft, ticks) -> slot >= targets.size() || index >= views.size() || ticks > (index == 0 ? 80 : 40));
                steps.add((minecraft, ticks) -> slot >= targets.size() || index >= views.size() || Step.waitForChunks(1500).run(minecraft, ticks));
                steps.add((minecraft, ticks) -> {
                    if (slot >= targets.size() || index >= views.size()) {
                        return true;
                    }
                    return Step.screenshot(String.format(Locale.ROOT, "audit_%03d_%s_%d", slot, views.get(index).name(), index)).run(minecraft, ticks);
                });
            }
            steps.add(Step.server(level -> {
                Runnable report = later.getAndSet(null);
                if (report != null) {
                    report.run();
                }
            }));
        }
        steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Audit] fertig")));
    }

    /** Sucht das Bauwerk in allen Welten, erzeugt es ganz, prüft es und legt zwei Blickpunkte fest. */
    private static void check(ServerLevel any, Target target, List<View> views, java.util.concurrent.atomic.AtomicReference<Runnable> later) {
        long started = System.currentTimeMillis();
        for (ServerLevel level : any.getServer().getAllLevels()) {
            var generator = level.getChunkSource().getGenerator();
            var found = generator.findNearestMapStructure(level, HolderSet.direct(target.structure()), new BlockPos(0, 80, 0), 120, false);
            if (found == null) {
                continue;
            }
            ChunkPos chunk = ChunkPos.containing(found.getFirst());
            StructureStart start = level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS, true).getStartForStructure(target.structure().value());
            if (start == null || !start.isValid()) {
                continue;
            }
            BoundingBox box = start.getBoundingBox();
            for (int cx = (box.minX() >> 4) - 1; cx <= (box.maxX() >> 4) + 1; cx++) {
                for (int cz = (box.minZ() >> 4) - 1; cz <= (box.maxZ() >> 4) + 1; cz++) {
                    level.getChunk(cx, cz, ChunkStatus.FULL, true);
                }
            }
            List<String> problems = new ArrayList<>(io.github.sirschrolli.kingdomsatwar.gametest.SiteAuditChecks.blocks(level, box));
            long walkStarted = System.currentTimeMillis();
            List<io.github.sirschrolli.kingdomsatwar.gametest.WalkAudit.Finding> walk = io.github.sirschrolli.kingdomsatwar.gametest.SiteAuditChecks
                    .walk(level, box, pos -> pos.toShortString() + local(start, pos), inside(start));
            long walkTook = System.currentTimeMillis() - walkStarted;
            for (var finding : walk) {
                problems.add(finding.text());
            }
            // zur Fehlersuche: die Karte der Begehbarkeit (-Dkingdomsatwar.auditmap=name1,name2)
            if (java.util.List.of(System.getProperty("kingdomsatwar.auditmap", "").split(",")).contains(target.name())) {
                List<String> rows = io.github.sirschrolli.kingdomsatwar.gametest.WalkAudit.map(level, box);
                KingdomsAtWar.LOGGER.info("[Audit] Karte {} (x {}..{}, z {}..{}, y ab {}{}):", target.name(), box.minX(), box.maxX(), box.minZ(),
                        box.maxZ(), box.minY(), local(start, new BlockPos(box.minX(), box.minY(), box.minZ())));
                for (int i = 0; i < rows.size(); i++) {
                    KingdomsAtWar.LOGGER.info("[Audit] Karte {} z={} {}", target.name(), box.minZ() + i, rows.get(i));
                }
            }
            int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, box.getCenter().getX(), box.getCenter().getZ());
            long took = System.currentTimeMillis() - started;
            Runnable report = () -> {
                int mobs = 0;
                for (Mob mob : level.getEntitiesOfClass(Mob.class, AABB.of(box).inflate(2.0))) {
                    mobs++;
                    String stuck = stuck(level, mob);
                    if (stuck != null) {
                        problems.add("Wesen steckt fest: " + BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath() + " bei "
                                + mob.blockPosition().toShortString() + local(start, mob.blockPosition()) + " in " + stuck);
                    }
                }
                KingdomsAtWar.LOGGER.info("[Audit] {} in {} bei {} ({}×{}×{}, y {}..{}, Oberfläche {}), {} Wesen, {} Probleme, {} ms", target.name(),
                        level.dimension().identifier().getPath(), box.getCenter().toShortString(), box.getXSpan(), box.getYSpan(), box.getZSpan(),
                        box.minY(), box.maxY(), surface, mobs, problems.size(), took);
                KingdomsAtWar.LOGGER.info("[Audit]   {}: Begehbarkeit in {} ms, {} Funde", target.name(), walkTook, walk.size());
                for (String p : problems.subList(0, Math.min(problems.size(), 25))) {
                    KingdomsAtWar.LOGGER.info("[Audit]   {}: {}", target.name(), p);
                }
                if (problems.size() > 25) {
                    KingdomsAtWar.LOGGER.info("[Audit]   {}: … und {} weitere", target.name(), problems.size() - 25);
                    // dann wenigstens, welcher Art sie sind (ohne die Stellen)
                    java.util.Map<String, Integer> kinds = new java.util.TreeMap<>();
                    for (String p : problems) {
                        kinds.merge(p.replaceAll("-?\\d+, -?\\d+, -?\\d+", "…"), 1, Integer::sum);
                    }
                    kinds.entrySet().stream().sorted(java.util.Map.Entry.<String, Integer>comparingByValue().reversed()).limit(15)
                            .forEach(e -> KingdomsAtWar.LOGGER.info("[Audit]   {}: {}× {}", target.name(), e.getValue(), e.getKey()));
                }
            };
            // Wesen von Chunks, die schon einmal erzeugt und wieder entladen wurden (etwa beim Bauwerk davor), lädt das Spiel
            // erst nach und nach von der Platte – dann erst zählen, wenn die Kamera dort war
            boolean loaded = true;
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    loaded &= level.areEntitiesLoaded(ChunkPos.pack(cx, cz));
                }
            }
            if (loaded) {
                report.run();
            } else {
                later.set(report);
            }
            // von außen schräg von oben
            double cx = box.getCenter().getX() + 0.5;
            double cz = box.getCenter().getZ() + 0.5;
            double size = Math.max(16, Math.max(box.getXSpan(), box.getZSpan()));
            double look = Math.max(box.minY(), Math.min(box.maxY(), surface)) - 2;
            double ex = cx - size * 0.72;
            double ez = cz - size * 0.72;
            double ey = Math.max(box.maxY(), surface) + size * 0.45 + 4;
            views.add(view(level.dimension(), ex, ey, ez, cx, look, cz, target.name()));
            // von innen: die Luft nahe der Mitte (bei Bauwerken unter der Erde zeigt erst das etwas)
            BlockPos inside = air(level, box);
            if (inside != null) {
                views.add(view(level.dimension(), inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5, cx + 6, inside.getY() + 1.2, cz + 9,
                        target.name()));
            }
            // die ersten Funde der Begehbarkeit aus der Nähe
            for (int i = 0; i < Math.min(Integer.getInteger("kingdomsatwar.auditviews", 0), walk.size()); i++) {
                BlockPos p = walk.get(i).pos();
                views.add(view(level.dimension(), p.getX() + 3.5, p.getY() + 1.5, p.getZ() + 3.5, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                        target.name() + "_weg" + i));
            }
            return;
        }
        KingdomsAtWar.LOGGER.info("[Audit] {} nicht gefunden ({} ms)", target.name(), System.currentTimeMillis() - started);
    }

    private static View view(ResourceKey<Level> dim, double x, double y, double z, double tx, double ty, double tz, String name) {
        double lx = tx - x;
        double ly = ty - (y + 1.62);
        double lz = tz - z;
        float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
        return new View(dim, x, y, z, yaw, pitch, name);
    }

    /**
     * Wo man drinnen zu prüfen beginnt, wenn man von außen nicht hineinkommt: am Ursprung des ersten Bauteils (dort, wo
     * die Baumeister ihren Boden haben – auf ihm oder eine Schicht darüber).
     */
    private static List<BlockPos> inside(StructureStart start) {
        for (var piece : start.getPieces()) {
            if (piece instanceof io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece site) {
                return List.of(site.origin(), site.origin().above(), site.origin().above(2));
            }
            if (piece instanceof io.github.sirschrolli.kingdomsatwar.worldgen.clock.ClockTowerPiece clock) {
                return List.of(clock.center());        // auf dem Zifferblatt (dort kommt man im Abgrund an)
            }
            if (piece instanceof io.github.sirschrolli.kingdomsatwar.worldgen.weaver.StarWebPiece web) {
                return List.of(web.center(), web.center().above());      // auf der Netzplatte
            }
        }
        return List.of();
    }

    /** Die Stelle in Bauwerks-Koordinaten (wie der Baumeister sie schreibt), wenn das Bauwerk eins der Wunder ist. */
    private static String local(StructureStart start, BlockPos pos) {
        for (var piece : start.getPieces()) {
            if (piece instanceof io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece site) {
                BlockPos d = pos.subtract(site.origin());
                // die Drehung rückgängig machen
                BlockPos l = d.rotate(switch (site.rotation()) {
                    case CLOCKWISE_90 -> net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90;
                    case COUNTERCLOCKWISE_90 -> net.minecraft.world.level.block.Rotation.CLOCKWISE_90;
                    default -> site.rotation();
                });
                return " [im Bauwerk " + l.getX() + ", " + l.getY() + ", " + l.getZ() + "]";
            }
            // im Dorf: welches Gebäude, und wo darin (vorn ist z = 0)
            if (piece instanceof io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillagePiece village && village.building() != null
                    && village.getBoundingBox().isInside(pos)) {
                BlockPos d = pos.subtract(village.origin());
                BlockPos l = d.rotate(switch (village.rotation()) {
                    case CLOCKWISE_90 -> net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90;
                    case COUNTERCLOCKWISE_90 -> net.minecraft.world.level.block.Rotation.CLOCKWISE_90;
                    default -> village.rotation();
                });
                return " [" + village.building().id() + " " + l.getX() + ", " + l.getY() + ", " + l.getZ() + "]";
            }
        }
        return "";
    }

    /** Woran ein Wesen festhängt (oder {@code null}). */
    private static String stuck(ServerLevel level, Mob mob) {
        if (mob.noPhysics) {
            return null;        // Plagegeister fliegen durch Wände
        }
        AABB box = mob.getBoundingBox().deflate(0.08);
        for (VoxelShape shape : level.getBlockCollisions(mob, box)) {
            if (!shape.isEmpty()) {
                AABB b = shape.bounds();
                BlockPos at = BlockPos.containing(b.getCenter());
                return BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).getPath();
            }
        }
        return null;
    }

    /** Ein Platz zum Stehen (zwei Blöcke Luft über festem Boden) möglichst nahe der Mitte des Bauwerks. */
    private static BlockPos air(ServerLevel level, BoundingBox box) {
        BlockPos center = box.getCenter();
        for (int r = 0; r < 24; r++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx += Math.max(1, r)) {
                    for (int dz = -r; dz <= r; dz += Math.max(1, r)) {
                        BlockPos p = center.offset(dx, dy, dz);
                        if (!box.isInside(p)) {
                            continue;
                        }
                        BlockState feet = level.getBlockState(p);
                        BlockState head = level.getBlockState(p.above());
                        BlockState floor = level.getBlockState(p.below());
                        if (feet.isAir() && head.isAir() && floor.isSolid() && level.getHeight(Heightmap.Types.WORLD_SURFACE, p.getX(), p.getZ()) > p.getY() + 2) {
                            return p;
                        }
                    }
                }
            }
        }
        return null;
    }
}
