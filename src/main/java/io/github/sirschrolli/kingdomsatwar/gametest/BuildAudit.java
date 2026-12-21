package io.github.sirschrolli.kingdomsatwar.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Bauprüfung: sucht in einem fertig gebauten Gebäude nach handwerklichen Fehlern, die man beim Hineingehen sofort sieht –
 * Betten, die halb in der Wand stecken, nach draußen ragen oder unter der Decke klemmen, halbe Betten und Türen,
 * zugestellte Türen, Truhen, die sich nicht öffnen lassen, Öfen, die in die Wand schauen, und alles, was keinen Halt hat
 * (Fackeln, Laternen, Teppiche …).
 */
final class BuildAudit {
    private BuildAudit() {}

    /**
     * Prüft alles in {@code box}, auch die Begehbarkeit ({@link WalkAudit}); {@code where} beschreibt eine Weltposition für die
     * Meldung (z. B. in Gebäude-Koordinaten).
     */
    static List<String> check(ServerLevel level, BoundingBox box, Function<BlockPos, String> where) {
        List<String> problems = blocks(level, box, where);
        for (WalkAudit.Finding f : WalkAudit.check(level, box, where)) {
            problems.add(f.text());
        }
        return problems;
    }

    /** Wie {@link #check}, ohne die Begehbarkeit. */
    static List<String> blocks(ServerLevel level, BoundingBox box, Function<BlockPos, String> where) {
        List<String> problems = new ArrayList<>();
        BoundingBox outer = box.inflatedBy(1);
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockPos pos = p.immutable();
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                String gap = roofGap(level, pos);
                if (gap != null) {
                    problems.add(gap + " bei " + where.apply(pos));
                }
                continue;
            }
            if (state.getBlock() instanceof AbstractBedBlock) {
                bed(level, pos, state, outer, where, problems);
            } else if (state.getBlock() instanceof DoorBlock) {
                door(level, pos, state, where, problems);
            } else if (state.getBlock() instanceof ChestBlock && ChestBlock.isChestBlockedAt(level, pos) && !buried(level.getBlockState(pos.above()))) {
                problems.add("Truhe lässt sich nicht öffnen (darüber " + name(level.getBlockState(pos.above())) + ") bei " + where.apply(pos));
            } else if (state.getBlock() instanceof AbstractFurnaceBlock) {
                BlockPos front = pos.relative(state.getValue(HorizontalDirectionalBlock.FACING));
                if (level.getBlockState(front).isCollisionShapeFullBlock(level, front)) {
                    problems.add(name(state) + " schaut in die Wand bei " + where.apply(pos));
                }
            }
            if (!(state.getBlock() instanceof CropBlock) && !(state.getBlock() instanceof LiquidBlock) && !state.canSurvive(level, pos)) {
                problems.add(name(state) + " ohne Halt bei " + where.apply(pos) + " (darüber " + name(level.getBlockState(pos.above()))
                        + ", darunter " + name(level.getBlockState(pos.below())) + faces(level, pos, state) + ")");
            }
        }
        return problems;
    }

    /**
     * Die Lücke zwischen Mauer und Dach (seit 1.0 Beta 11, beim Testen gefunden – in den Burgen der Reiche saß das Dach mancher
     * Gebäude einen Block zu hoch): Luft auf einer Mauerkrone (darunter ein voller Block), darüber das Dach (eine Dachstufe oder
     * ein voller Block) und daneben die Traufe – die unterste Dachstufe, die zu dieser Stelle ansteigt und unter der nichts ist. Gemeldet
     * wird der Anfang einer solchen Reihe mit ihrer Länge (sonst {@code null}).
     */
    static @org.jspecify.annotations.Nullable String roofGap(ServerLevel level, BlockPos pos) {
        Direction eave = eave(level, pos);
        if (eave == null) {
            return null;
        }
        Direction along = eave.getClockWise();
        if (eave(level, pos.relative(along.getOpposite())) == eave) {
            return null;        // nicht der Anfang der Reihe
        }
        int length = 1;
        BlockPos.MutableBlockPos cursor = pos.mutable();
        while (length < 64) {
            cursor.move(along);
            if (eave(level, cursor) != eave) {
                break;
            }
            length++;
        }
        return "Lücke zwischen Mauer und Dach (" + length + (length == 1 ? " Block" : " Blöcke") + ", Traufe " + eave.getSerializedName() + ")";
    }

    /** Ist {@code pos} eine Lücke unter dem Dach – und auf welcher Seite liegt die Traufe? */
    private static @org.jspecify.annotations.Nullable Direction eave(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).isAir()) {
            return null;
        }
        BlockPos below = pos.below();
        if (!level.getBlockState(below).isCollisionShapeFullBlock(level, below)) {
            return null;
        }
        BlockPos above = pos.above();
        BlockState roof = level.getBlockState(above);
        boolean covered = roof.getBlock() instanceof net.minecraft.world.level.block.StairBlock
                && roof.getValue(net.minecraft.world.level.block.StairBlock.HALF) == net.minecraft.world.level.block.state.properties.Half.BOTTOM
                || roof.isCollisionShapeFullBlock(level, above);
        if (!covered) {
            return null;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos eave = pos.relative(side);
            BlockState s = level.getBlockState(eave);
            if (rising(s, side.getOpposite()) && level.getBlockState(eave.below()).getCollisionShape(level, eave.below()).isEmpty()
                    && !rising(level.getBlockState(eave.relative(side).below()), side.getOpposite())) {
                // die unterste Reihe des Dachs: schräg darunter keine weitere Dachstufe (sonst ist es das Innere des Dachs,
                // etwa Heu unter der Dachschräge, ein Balken unter dem Zeltdach oder eine Treppe im Haus)
                return side;
            }
        }
        return null;
    }

    /** Eine untere Treppenstufe, die nach {@code facing} ansteigt. */
    private static boolean rising(BlockState state, Direction facing) {
        return state.getBlock() instanceof net.minecraft.world.level.block.StairBlock
                && state.getValue(net.minecraft.world.level.block.StairBlock.HALF) == net.minecraft.world.level.block.state.properties.Half.BOTTOM
                && state.getValue(net.minecraft.world.level.block.StairBlock.FACING) == facing;
    }

    /** Bei Ranken: an welchen Seiten sie hängen und was dort ist (zum Aufspüren, wer ihnen die Wand genommen hat). */
    private static String faces(ServerLevel level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof net.minecraft.world.level.block.VineBlock)) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (Direction dir : Direction.values()) {
            if (dir != Direction.DOWN && state.getValue(net.minecraft.world.level.block.VineBlock.getPropertyForFace(dir))) {
                out.append(", ").append(dir.getSerializedName()).append(": ").append(name(level.getBlockState(pos.relative(dir))));
            }
        }
        return out.toString();
    }

    private static void bed(ServerLevel level, BlockPos pos, BlockState state, BoundingBox outer, Function<BlockPos, String> where,
            List<String> problems) {
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        BedPart part = state.getValue(AbstractBedBlock.PART);
        BlockPos partner = pos.relative(part == BedPart.FOOT ? facing : facing.getOpposite());
        BlockState other = level.getBlockState(partner);
        if (!other.is(state.getBlock()) || other.getValue(AbstractBedBlock.PART) == part || other.getValue(HorizontalDirectionalBlock.FACING) != facing) {
            problems.add("halbes Bett (" + (part == BedPart.FOOT ? "Kopfende" : "Fußende") + " fehlt) bei " + where.apply(pos));
            return;
        }
        if (level.getBlockState(pos.above()).isSuffocating(level, pos.above())) {
            problems.add("Bett unter der Decke eingeklemmt (" + (part == BedPart.HEAD ? "Kopfende" : "Fußende") + ") bei " + where.apply(pos));
        }
        // nach draußen offen? Von jeder Seite (außer zur anderen Hälfte) geradeaus: trifft man auf nichts, bevor man das
        // Gebäude verlässt, steckt das Bett in der Außenwand (oder steht im Freien)
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos n = pos.relative(side);
            if (n.equals(partner)) {
                continue;
            }
            if (openToOutside(level, n, side, outer) && !underRock(level, n)) {
                problems.add("Bett ragt nach draußen (" + (part == BedPart.HEAD ? "Kopfende" : "Fußende") + ", Seite " + side.getSerializedName()
                        + ") bei " + where.apply(pos));
                break;
            }
        }
    }

    /** Liegt über der Stelle gewachsener Fels (eine Höhle, kein Haus)? Dort führt eine offene Seite in die Höhle, nicht hinaus. */
    private static boolean underRock(ServerLevel level, BlockPos pos) {
        BlockPos.MutableBlockPos cursor = pos.mutable();
        for (int i = 1; i <= 12; i++) {
            cursor.move(Direction.UP);
            BlockState s = level.getBlockState(cursor);
            if (!s.getCollisionShape(level, cursor).isEmpty()) {
                return s.is(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Blocks.ARCHITECT_TERRAIN);
            }
        }
        return false;
    }

    /** Geradeaus von {@code start} in Richtung {@code dir}: nur Luft (ohne Kollision) bis aus dem Gebäude heraus? */
    private static boolean openToOutside(ServerLevel level, BlockPos start, Direction dir, BoundingBox outer) {
        BlockPos.MutableBlockPos cursor = start.mutable();
        for (int i = 0; i < 64; i++) {
            if (!outer.isInside(cursor)) {
                return true;
            }
            BlockState s = level.getBlockState(cursor);
            if (!s.getCollisionShape(level, cursor).isEmpty()) {
                return false;
            }
            cursor.move(dir);
        }
        return false;
    }

    private static void door(ServerLevel level, BlockPos pos, BlockState state, Function<BlockPos, String> where, List<String> problems) {
        if (state.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) {
            BlockState below = level.getBlockState(pos.below());
            if (!below.is(state.getBlock()) || below.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) {
                problems.add("halbe Tür (unten fehlt) bei " + where.apply(pos));
            }
            return;
        }
        BlockState above = level.getBlockState(pos.above());
        if (!above.is(state.getBlock()) || above.getValue(DoorBlock.HALF) != DoubleBlockHalf.UPPER) {
            problems.add("halbe Tür (oben fehlt) bei " + where.apply(pos));
            return;
        }
        Direction facing = state.getValue(DoorBlock.FACING);
        for (Direction side : new Direction[] {facing, facing.getOpposite()}) {
            for (int dy = 0; dy <= 1; dy++) {
                BlockPos n = pos.relative(side).above(dy);
                BlockState s = level.getBlockState(n);
                var shape = s.getCollisionShape(level, n);
                // Teppich, Druckplatte, Schneeschicht stören nicht; alles Höhere schon (außer einer Truhe hinter der Tür eines
                // Käfigs oder Schranks: zu ihr führt die Tür)
                boolean blocked = !shape.isEmpty() && (dy == 1 || shape.max(Direction.Axis.Y) > 0.2) && s.getMenuProvider(level, n) == null;
                if (blocked) {
                    problems.add("Tür zugestellt (Seite " + side.getSerializedName() + ": " + name(s) + ") bei " + where.apply(pos));
                    return;
                }
            }
        }
    }

    /**
     * Prüft {@code box} und schreibt jeden Fehler ins Protokoll (Stellen relativ zu {@code origin}); gibt die Fehler zurück.
     * Kommt man von außen nicht hinein (schwebend, verborgen), wird die Begehbarkeit ab {@code origin} geprüft.
     */
    static List<String> log(ServerLevel level, BoundingBox box, BlockPos origin, String name) {
        Function<BlockPos, String> where = pos -> {
            BlockPos l = pos.subtract(origin);
            return "(" + l.getX() + ", " + l.getY() + ", " + l.getZ() + ")";
        };
        List<String> problems = blocks(level, box, where);
        for (WalkAudit.Finding f : WalkAudit.checkWithin(level, box, where, List.of(origin, origin.above(), origin.above(2)))) {
            problems.add(f.text());
        }
        for (String p : problems) {
            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.warn("[Bauprüfung] {}: {}", name, p);
        }
        return problems;
    }

    /** Eine vergrabene Truhe (Erde, Sand oder Kies darüber) ist Absicht: Der Schatz will ausgegraben werden. */
    private static boolean buried(BlockState above) {
        return above.is(net.minecraft.tags.BlockTags.DIRT) || above.is(net.minecraft.tags.BlockTags.SAND) || above.is(net.minecraft.world.level.block.Blocks.GRAVEL)
                || above.is(net.minecraft.world.level.block.Blocks.COARSE_DIRT);
    }

    static String name(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
    }
}
