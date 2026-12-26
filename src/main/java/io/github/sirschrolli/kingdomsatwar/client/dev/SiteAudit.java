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
    /** So viele Chunks rings um das Bauwerk werden mit erzeugt (und müssen beim Rechner sein, bevor das Bild entsteht). */
    private static final int MARGIN = 3;

    private record Target(Holder<Structure> structure, String name) {}

    /** Ein Blickpunkt: wo die Kamera steht, wohin sie schaut ({@code tx}, {@code tz}: der Chunk, der geladen sein muss). */
    private record View(ResourceKey<Level> dim, double x, double y, double z, float yaw, float pitch, String name, double tx, double tz) {}

    private SiteAudit() {}

    static void audit(Deque<Step> steps, String filter) {
        List<Target> targets = new ArrayList<>();
        List<View> views = new java.util.concurrent.CopyOnWriteArrayList<>();
        java.util.concurrent.atomic.AtomicInteger slotDone = new java.util.concurrent.atomic.AtomicInteger(-1);
        steps.add(Step.hud(false));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.command("effect give @s minecraft:night_vision infinite 0 true"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            AuditFog.clear = true;
        }));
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
                // erst wenn die Welt dort angekommen ist: die richtige Welt, der Chunk des Ziels geladen, alles gebaut (sonst
                // zeigte das Bild nach einem weiten Sprung nur Himmel)
                int[] complete = {-1};
                steps.add((minecraft, ticks) -> slot >= targets.size() || index >= views.size() || arrived(minecraft, views.get(index), ticks, complete));
                // der Schritt für das Bild einmal anlegen und behalten: er zählt die gezeichneten Bilder seit seinem Beginn (neu
                // angelegt in jedem Tick käme er nie dazu – so hing die Prüfung seit dem Warten auf zwei Bilder beim ersten Bauwerk)
                Step[] shot = {null};
                steps.add((minecraft, ticks) -> {
                    if (slot >= targets.size() || index >= views.size()) {
                        return true;
                    }
                    if (shot[0] == null) {
                        shot[0] = Step.screenshot(String.format(Locale.ROOT, "audit_%03d_%s_%d", slot, views.get(index).name(), index));
                    }
                    return shot[0].run(minecraft, ticks);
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
            // das Bauwerk und ein Ring Gelände darum ganz erzeugen – sonst zeigt das Bild von außen nur das Bauwerk im Nichts
            for (int cx = (box.minX() >> 4) - MARGIN; cx <= (box.maxX() >> 4) + MARGIN; cx++) {
                for (int cz = (box.minZ() >> 4) - MARGIN; cz <= (box.maxZ() >> 4) + MARGIN; cz++) {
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
            double cx = box.getCenter().getX() + 0.5;
            double cz = box.getCenter().getZ() + 0.5;
            double size = Math.max(16, Math.max(box.getXSpan(), box.getZSpan()));
            // unter einer Decke (Unterwelt): die Kamera unter dem Felsdach, sonst sähe sie nur roten Nebel; die Oberfläche ist
            // dort die Decke und taugt nicht als Blickziel
            boolean ceiling = level.dimensionType().hasCeiling();
            int roof = level.getMinY() + level.getLogicalHeight() - 6;
            int ground = ceiling ? box.maxY() : surface;
            double look = Math.max(box.minY(), Math.min(box.maxY(), ground)) - 2;
            // näher heran als zuerst (beim Durchsehen waren die Bauwerke zu klein im Bild): halb so weit wie das Bauwerk breit ist
            double ey = Math.max(box.maxY(), ground) + size * 0.32 + 4;
            if (ceiling) {
                ey = Math.min(ey, roof);
            }
            double off = size * 0.42 + 4;
            boolean buried = !ceiling && box.maxY() < surface - 3;
            if (!buried) {
                // von außen schräg von oben, von Nordwesten und von Südosten
                views.add(view(level.dimension(), cx - off, ey, cz - off, cx, look, cz, target.name()));
                views.add(view(level.dimension(), cx + off, ey, cz + off, cx, look, cz, target.name()));
            }
            // von innen: die Luft nahe der Mitte (bei Bauwerken unter der Erde zeigt erst das etwas), der Blick dorthin, wo am meisten
            // Raum ist – unter der Erde dazu ein zweiter Platz nahe einer Ecke, der zur Mitte schaut
            BlockPos inside = air(level, box, box.getCenter());
            if (inside != null) {
                double[] wide = widest(level, inside);
                views.add(view(level.dimension(), inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5, inside.getX() + 0.5 + wide[0],
                        inside.getY() + 0.6, inside.getZ() + 0.5 + wide[1], target.name()));
            }
            if (buried) {
                BlockPos corner = air(level, box, new BlockPos(box.minX() + Math.min(6, box.getXSpan() / 4), box.getCenter().getY(),
                        box.minZ() + Math.min(6, box.getZSpan() / 4)));
                if (corner != null && (inside == null || corner.distManhattan(inside) > 6)) {
                    views.add(view(level.dimension(), corner.getX() + 0.5, corner.getY(), corner.getZ() + 0.5, cx, corner.getY() + 1.0, cz,
                            target.name()));
                }
            }
            // die ersten Funde der Begehbarkeit aus der Nähe
            for (int i = 0; i < Math.min(Integer.getInteger("kingdomsatwar.auditviews", 0), walk.size()); i++) {
                BlockPos p = walk.get(i).pos();
                views.add(view(level.dimension(), p.getX() + 3.5, p.getY() + 1.5, p.getZ() + 3.5, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                        target.name() + "_weg" + i));
            }
            // (seit 1.0 Beta 11) dasselbe für die Baufehler: die Stelle steht in der Meldung („… bei x, y, z“)
            int blockViews = 0;
            java.util.regex.Pattern at = java.util.regex.Pattern.compile("bei (-?\\d+), (-?\\d+), (-?\\d+)");
            for (String problem : problems) {
                if (blockViews >= Integer.getInteger("kingdomsatwar.auditviews", 0)) {
                    break;
                }
                java.util.regex.Matcher m = at.matcher(problem);
                if (m.find() && !problem.contains("erreichbar") && !problem.contains("Sprung") && !problem.contains("Weg von außen")) {
                    BlockPos p = new BlockPos(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
                    views.add(view(level.dimension(), p.getX() + 3.5, p.getY() + 1.5, p.getZ() + 3.5, p.getX() + 0.5, p.getY() + 0.5,
                            p.getZ() + 0.5, target.name() + "_bau" + blockViews));
                    blockViews++;
                }
            }
            return;
        }
        KingdomsAtWar.LOGGER.info("[Audit] {} nicht gefunden ({} ms)", target.name(), System.currentTimeMillis() - started);
    }

    /**
     * Wohin man von {@code feet} aus (in Augenhöhe) am weitesten sieht – eine von 16 Richtungen, höchstens 24 Blöcke: der Vektor bis
     * zu einem Punkt etwa drei Viertel so weit (mindestens drei Blöcke).
     */
    private static double[] widest(ServerLevel level, BlockPos feet) {
        double best = -1.0;
        double[] out = {6.0, 9.0};
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI * 2.0 / 16.0;
            double dx = Math.cos(a);
            double dz = Math.sin(a);
            double reach = 0.0;
            for (double d = 1.0; d <= 24.0; d += 0.5) {
                at.set(net.minecraft.util.Mth.floor(feet.getX() + 0.5 + dx * d), feet.getY() + 1, net.minecraft.util.Mth.floor(feet.getZ() + 0.5 + dz * d));
                if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                    break;
                }
                reach = d;
            }
            if (reach > best) {
                best = reach;
                double go = Math.max(3.0, reach * 0.75);
                out = new double[] {dx * go, dz * go};
            }
        }
        return out;
    }

    private static View view(ResourceKey<Level> dim, double x, double y, double z, double tx, double ty, double tz, String name) {
        double lx = tx - x;
        double ly = ty - (y + 1.62);
        double lz = tz - z;
        float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
        return new View(dim, x, y, z, yaw, pitch, name, tx, tz);
    }

    /**
     * Ist die Kamera angekommen: in der richtigen Welt, alle Chunks rings um das Ziel beim Rechner – und danach noch zwei Sekunden,
     * bis alles gebaut ist? (Höchstens 75 Sekunden.) {@code complete}: seit wann alle Chunks da sind.
     */
    private static boolean arrived(net.minecraft.client.Minecraft minecraft, View view, int ticks, int[] complete) {
        if (ticks > 1500) {
            return true;
        }
        if (ticks < 40 || minecraft.level == null || !minecraft.level.dimension().equals(view.dim())) {
            return false;
        }
        if (complete[0] < 0) {
            int cx = net.minecraft.util.Mth.floor(view.tx()) >> 4;
            int cz = net.minecraft.util.Mth.floor(view.tz()) >> 4;
            for (int dx = -MARGIN; dx <= MARGIN; dx++) {
                for (int dz = -MARGIN; dz <= MARGIN; dz++) {
                    if (!minecraft.level.getChunkSource().hasChunk(cx + dx, cz + dz)) {
                        return false;
                    }
                }
            }
            complete[0] = ticks;
        }
        return ticks - complete[0] >= 40 && minecraft.levelRenderer.hasRenderedAllSections();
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

    /** Ein Platz zum Stehen (zwei Blöcke Luft über festem Boden) im Bauwerk, möglichst nahe {@code center}. */
    private static BlockPos air(ServerLevel level, BoundingBox box, BlockPos center) {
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
