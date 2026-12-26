package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Jagdhütte (seit 2.0, neu gebaut mit 1.0 Beta 17): Im Wald, auf einer Lichtung aus Moos und Nadelstreu, ein Blockhaus aus
 * Fichtenstämmen auf einem Sockel aus Feldsteinen; das tiefe Dach zieht sich vorn über die Veranda herab, über der Tür sitzt eine Gaube.
 * Drinnen der Kamin mit einem Schädel darüber und Fellen zu beiden Seiten, ein Bärenfell auf dem Boden, Tisch, Strohlager, der
 * Pfeilmacher-Tisch und die Truhe des Jägers. Daneben die Räucherkammer aus Bruchstein (sie raucht noch), ein Holzstoß mit Hackklotz,
 * ein Gestell mit Fellen, die Feuerstelle und, am Rand der Lichtung, der Hochsitz zwischen jungen Tannen.
 *
 * <p>Eigene Koordinaten: Mitte der Hütte bei (0, 0, 0), y = 0 ist der Fußboden; vorn (+z) Tür und Veranda.
 */
final class HuntingLodge {
    static final int X0 = -4, X1 = 4, Z0 = -3, Z1 = 3;
    static final BlockPos CHEST = new BlockPos(3, 0, -2);

    private HuntingLodge() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.HUNTING_LODGE, "jagdhuette", "Hunting Lodge", "Jagdhütte", 3, Wonders.Ground.LAND, false,
                HuntingLodge::plan, HuntingLodge::build, origin -> piece(origin, Rotation.NONE, 0x7A6DL),
                new double[][] {Wonders.view(-12, 7, 15, 0, 2, 0), Wonders.view(14, 5, -8, 5, 1, -3), Wonders.view(-2, 1.6, 2, 0, 1.5, -3),
                        Wonders.view(-4, 6.6, -2, -8, 5.5, -6)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 10, 4);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.HUNTING_LODGE, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -17, -4, -17, 17, 14, 17));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Lodge(b).build();
    }

    private static final class Lodge {
        private final VillageBuilder b;
        private final Kit.Wood spruce = Kit.spruce();
        private final Kit.Wood dark = Kit.darkOak();
        private final Zier.Stoff stone = Zier.bruchstein(3);
        private final Zier.Dach roof = Zier.Dach.holz(this.dark, this.spruce, 0.22f, this.spruce);

        Lodge(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.pad(this.b, 11.5, Kit.s(Blocks.GRASS_BLOCK), Kit.s(Blocks.DIRT), 16);
            this.floorCover();
            this.cabin();
            this.inside();
            this.porch();
            this.smokehouse();
            this.hide();
            this.yard();
            this.clearing();
        }

        /** Der Waldboden der Lichtung: Gras, Moos, Nadelstreu. */
        private void floorCover() {
            for (int x = -11; x <= 11; x++) {
                for (int z = -11; z <= 11; z++) {
                    if (x * x + z * z > 121 || !this.b.here(x, -1, z)) {
                        continue;
                    }
                    if (Zier.fleck(this.b, x, 0, z, 3.4, 33) < 0.24f) {
                        this.b.set(x, -1, z, Kit.s(Blocks.PODZOL));
                    } else if (Zier.fleck(this.b, x, 0, z, 2.8, 34) < 0.12f) {
                        this.b.set(x, -1, z, Kit.s(Blocks.COARSE_DIRT));
                    } else if (Zier.fleck(this.b, x, 0, z, 3.0, 35) < 0.12f) {
                        this.b.set(x, -1, z, Kit.s(Blocks.MOSS_BLOCK));
                    }
                }
            }
        }

        /** Das Blockhaus: ein Sockel aus Feldsteinen, liegende Stämme, an den Ecken überkämmt, ein tiefes Dach mit Gaube und Kamin. */
        private void cabin() {
            Kit.rect(this.b, X0, Z0, X1, Z1, Kit.s(Blocks.COBBLESTONE), Kit.s(Blocks.COBBLESTONE), 12);
            Zier.waende(this.b, X0, Z0, X1, Z1, 0, 0, this.stone, this.stone);
            Zier.Stoff logs = (b, x, y, z) -> z == Z0 || z == Z1 ? this.spruce.log(Direction.Axis.X) : this.spruce.log(Direction.Axis.Z);
            Zier.waende(this.b, X0, Z0, X1, Z1, 1, 3, logs, (b, x, y, z) -> this.spruce.log(y % 2 == 0 ? Direction.Axis.X : Direction.Axis.Z));
            for (int[] c : new int[][] {{X0, Z0}, {X1, Z0}, {X0, Z1}, {X1, Z1}}) {
                int sx = Integer.signum(c[0]);
                int sz = Integer.signum(c[1]);
                // große Feldsteine tragen die Ecken, darüber stehen die Stämme abwechselnd über
                Zier.fuss(this.b, c[0] + sx, 0, c[1], 6, this.stone);
                Zier.fuss(this.b, c[0], 0, c[1] + sz, 6, this.stone);
                this.b.set(c[0] + sx, 2, c[1], this.spruce.log(Direction.Axis.X));
                this.b.set(c[0], 1, c[1] + sz, this.spruce.log(Direction.Axis.Z));
                this.b.set(c[0], 3, c[1] + sz, this.spruce.log(Direction.Axis.Z));
            }
            Kit.floor(this.b, X0 + 1, Z0 + 1, X1 - 1, Z1 - 1, -1, Kit.s(Blocks.SPRUCE_PLANKS));
            // das Dach: Dunkeleiche mit Fichte geflickt, der Ortgang aus Fichte; im Giebel ein Querbalken und eine Luke
            Zier.sattel(this.b, false, Z0, Z1, X0, X1, 4, this.roof, 2, (b, x, y, z) -> y == 5 ? this.dark.log(Direction.Axis.Z)
                    : Kit.s(Blocks.SPRUCE_PLANKS));
            for (int x : new int[] {X0, X1}) {
                this.b.set(x, 6, 0, Kit.s(Blocks.GLASS_PANE));
            }
            Zier.gaube(this.b, 0, 5, Z1, Direction.SOUTH, 4, Zier.rein(Blocks.STRIPPED_SPRUCE_LOG), Kit.s(Blocks.GLASS_PANE), this.roof);
            // Tür und Fenster mit Läden, davor Bänke mit Töpfen
            this.b.door(0, 0, Z1, Blocks.SPRUCE_DOOR, Direction.NORTH);
            for (int x : new int[] {-2, 2}) {
                Kit.window(this.b, x, 1, Z1, 2, Kit.s(Blocks.GLASS_PANE));
                Zier.laeden(this.b, x, 1, Z1, 2, Direction.SOUTH, Direction.EAST, 1, Blocks.DARK_OAK_TRAPDOOR);
            }
            for (int x : new int[] {X0, X1}) {
                Direction out = x < 0 ? Direction.WEST : Direction.EAST;
                Kit.window(this.b, x, 1, 0, 2, Kit.s(Blocks.GLASS_PANE));
                Zier.laeden(this.b, x, 1, 0, 2, out, Direction.SOUTH, 1, Blocks.DARK_OAK_TRAPDOOR);
                Zier.fensterbank(this.b, x, 1, 0, out, Blocks.SPRUCE_TRAPDOOR, null);
            }
            // der Kamin an der Rückwand: unten breit, über der Schulter schmal, bis über den First
            for (int x = -1; x <= 1; x++) {
                Zier.fuss(this.b, x, -1, Z0 - 1, 6, this.stone);
                for (int y = 0; y <= 4; y++) {
                    Zier.set(this.b, x, y, Z0 - 1, this.stone);
                }
            }
            this.b.set(-1, 5, Z0 - 1, VillageBuilder.stairs(Blocks.COBBLESTONE_STAIRS, Direction.EAST, Half.BOTTOM));
            this.b.set(1, 5, Z0 - 1, VillageBuilder.stairs(Blocks.COBBLESTONE_STAIRS, Direction.WEST, Half.BOTTOM));
            Zier.schlot(this.b, 0, Z0 - 1, 5, 9, this.stone, Blocks.SPRUCE_TRAPDOOR, true);
        }

        /** Drinnen: der Kamin mit Schädel und Fellen, Bärenfell, Tisch, Strohlager, Pfeilmacher-Tisch, Truhe, Fässer. */
        private void inside() {
            // der Kamin: ein Feuer in der Rückwand
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, 0, Z0, Kit.s(Blocks.COBBLESTONE));
                this.b.set(x, 1, Z0, x == 0 ? Kit.s(Blocks.AIR) : Kit.s(Blocks.COBBLESTONE));
                this.b.set(x, 2, Z0, Kit.s(Blocks.STONE_BRICKS));
            }
            this.b.set(0, 0, Z0, Kit.s(Blocks.CAMPFIRE));
            this.b.set(0, 1, Z0, Kit.s(Blocks.AIR));
            this.b.set(0, 3, Z0 + 1, Blocks.SKELETON_WALL_SKULL.defaultBlockState().setValue(WallSkullBlock.FACING, Direction.SOUTH));
            for (int x : new int[] {-2, 2}) {
                this.b.set(x, 2, Z0 + 1, Blocks.WALL_BANNER.pick(DyeColor.BROWN).defaultBlockState().setValue(WallBannerBlock.FACING, Direction.SOUTH));
            }
            // das Bärenfell vor dem Kamin
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 0; z++) {
                    this.b.set(x, 0, z, Kit.s(Blocks.CARPET.pick(DyeColor.BROWN)));
                }
            }
            this.b.set(0, 0, 1, Kit.s(Blocks.CARPET.pick(DyeColor.BLACK)));
            // Tisch und Stühle, Strohlager, Pfeilmacher-Tisch, die Truhe
            Kit.table(this.b, -3, 0, 1, this.spruce);
            Kit.chair(this.b, -3, 0, 2, this.spruce, Direction.NORTH);
            Kit.chair(this.b, -2, 0, 1, this.spruce, Direction.WEST);
            this.b.bed(-3, 0, -1, Blocks.STRAW_BED, Direction.NORTH);
            this.b.bed(3, 0, 0, Blocks.STRAW_BED, Direction.SOUTH);
            this.b.set(3, 0, 2, Kit.s(Blocks.FLETCHING_TABLE));
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.WEST, Kit.loot("hunting_lodge"));
            Kit.barrel(this.b, 2, 0, -2, Direction.UP);
            // Dachboden: ein paar Bretter mit Heu
            for (int x = X0 + 1; x <= X1 - 1; x++) {
                this.b.set(x, 4, -1, this.spruce.slab(SlabType.TOP));
                this.b.set(x, 4, 0, this.spruce.slab(SlabType.TOP));
            }
            this.b.set(-2, 5, 0, Kit.s(Blocks.HAY_BLOCK));
            this.b.set(2, 5, -1, Kit.s(Blocks.HAY_BLOCK));
            this.b.hangingLantern(0, 3, 1, Blocks.LANTERN);
        }

        /** Die Veranda: Bretterboden, das herabgezogene Dach auf Pfosten mit Kopfbändern, ein Geländer, eine Bank, Laternen. */
        private void porch() {
            int front = Z1 + 2;
            for (int x = X0; x <= X1; x++) {
                for (int z = Z1 + 1; z <= front; z++) {
                    Zier.fuss(this.b, x, -2, z, 5, this.stone);
                    this.b.set(x, -1, z, Kit.s(Blocks.SPRUCE_PLANKS));
                }
                this.b.set(x, 3, front, this.spruce.log(Direction.Axis.X));
            }
            for (int x = X0 - 1; x <= X1 + 1; x++) {
                boolean edge = x < X0 || x > X1;
                this.b.set(x, 4, front, VillageBuilder.stairs(edge ? this.spruce.stairs() : this.roof.treppe(this.b, x, 4, front), Direction.NORTH, Half.BOTTOM));
                this.b.set(x, 3, front + 1, VillageBuilder.stairs(edge ? this.spruce.stairs() : this.roof.treppe(this.b, x, 3, front + 1), Direction.NORTH,
                        Half.BOTTOM));
                // das Hauptdach und die Veranda gehen ohne Fuge ineinander über
                this.b.set(x, 4, Z1 + 1, Kit.s(edge ? Blocks.SPRUCE_PLANKS : Blocks.DARK_OAK_PLANKS));
                this.b.set(x, 5, Z1 + 1, this.dark.slab(SlabType.BOTTOM));
            }
            for (int x : new int[] {X0, -1, 1, X1}) {
                for (int y = 0; y <= 2; y++) {
                    this.b.set(x, y, front, Kit.s(Blocks.STRIPPED_SPRUCE_LOG));
                }
            }
            for (int[] k : new int[][] {{X0 + 1, 1}, {X1 - 1, -1}, {-2, -1}, {2, 1}}) {
                this.b.set(k[0], 2, front, VillageBuilder.stairs(this.spruce.stairs(), k[1] > 0 ? Direction.WEST : Direction.EAST, Half.TOP));
            }
            for (int x : new int[] {-3, -2, 2, 3}) {
                this.b.set(x, 0, front, this.dark.fence());
            }
            this.b.set(-2, 0, Z1 + 1, VillageBuilder.stairs(this.spruce.stairs(), Direction.NORTH, Half.BOTTOM));
            this.b.set(-3, 0, Z1 + 1, VillageBuilder.stairs(this.spruce.stairs(), Direction.NORTH, Half.BOTTOM));
            this.b.set(3, 0, Z1 + 1, Kit.s(Blocks.BARREL));
            this.b.set(3, 1, Z1 + 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            this.b.hangingLantern(0, 2, front, Blocks.LANTERN);
        }

        /** Die Räucherkammer: Bruchstein mit Eckpfosten, ein Dach mit rauchendem Schlot, darin Räucheröfen und Fässer. */
        private void smokehouse() {
            int x0 = 7;
            int x1 = 11;
            int z0 = -5;
            int z1 = -2;
            Kit.rect(this.b, x0, z0, x1, z1, Kit.s(Blocks.COBBLESTONE), Kit.s(Blocks.COBBLESTONE), 7);
            this.b.air(x0 + 1, 0, z0 + 1, x1 - 1, 2, z1 - 1);
            Zier.waende(this.b, x0, z0, x1, z1, 0, 2, this.stone, Zier.rein(Blocks.SPRUCE_LOG));
            Zier.sattel(this.b, false, z0, z1, x0, x1, 3, this.roof, 1, Zier.rein(Blocks.SPRUCE_PLANKS));
            // Lüftungsklappen, damit der Rauch abzieht
            Kit.shutter(this.b, x1 + 1, 1, -4, Blocks.SPRUCE_TRAPDOOR, Direction.EAST);
            Kit.shutter(this.b, x1 + 1, 1, -3, Blocks.SPRUCE_TRAPDOOR, Direction.EAST);
            Zier.schlot(this.b, 10, -4, 3, 6, this.stone, Blocks.SPRUCE_TRAPDOOR, true);
            this.b.door(9, 0, z1, Blocks.SPRUCE_DOOR, Direction.NORTH);
            this.b.set(8, 1, z1 + 1, Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, Direction.SOUTH));
            Kit.facing(this.b, 8, 0, -4, Blocks.SMOKER, Direction.SOUTH);
            Kit.facing(this.b, 10, 0, -3, Blocks.SMOKER, Direction.WEST);      // schaut in den Raum (nicht auf das Fass)
            this.b.set(9, 0, -4, Kit.s(Blocks.CAMPFIRE));
            Kit.lootBarrel(this.b, 10, 0, -4, Kit.loot("hunting_lodge_smokehouse"));
            this.b.hangingLantern(8, 2, -3, Blocks.LANTERN);
        }

        /**
         * Der Hochsitz am Rand der Lichtung: vier Pfosten auf Steinen, in der Mitte der Leiterbaum, eine Kanzel mit Brüstung aus Klappen,
         * Eckpfosten und einem Pultdach, mit Zweigen getarnt.
         */
        private void hide() {
            int cx = -8;
            int cz = -6;
            for (int[] c : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
                this.b.set(cx + c[0], 0, cz + c[1], Kit.s(Blocks.STRIPPED_SPRUCE_LOG));
                for (int y = 1; y <= 3; y++) {
                    this.b.set(cx + c[0], y, cz + c[1], this.spruce.fence());
                }
                for (int y = 5; y <= 6; y++) {
                    this.b.set(cx + c[0], y, cz + c[1], this.spruce.fence());
                }
                Kit.plant(this.b, cx + c[0] * 2, 4, cz + c[1], Zier.laub(Blocks.SPRUCE_LEAVES));
                Kit.plant(this.b, cx + c[0], 4, cz + c[1] * 2, Zier.laub(Blocks.SPRUCE_LEAVES));
            }
            for (int y = 0; y <= 3; y++) {
                this.b.set(cx, y, cz + 1, this.spruce.log(Direction.Axis.Y));
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    this.b.set(cx + dx, 4, cz + dz, Kit.s(Blocks.SPRUCE_PLANKS));
                }
                this.b.set(cx + dx, 7, cz - 2, VillageBuilder.stairs(this.dark.stairs(), Direction.SOUTH, Half.BOTTOM));
                this.b.set(cx + dx, 7, cz - 1, this.spruce.slab(SlabType.TOP));
                this.b.set(cx + dx, 7, cz, this.spruce.slab(SlabType.TOP));
                this.b.set(cx + dx, 7, cz + 1, this.spruce.slab(SlabType.BOTTOM));
                this.b.set(cx + dx, 7, cz + 2, VillageBuilder.stairs(this.dark.stairs(), Direction.NORTH, Half.BOTTOM));
            }
            Kit.plant(this.b, cx - 1, 8, cz, Zier.laub(Blocks.SPRUCE_LEAVES));
            Kit.plant(this.b, cx, 8, cz - 1, Zier.laub(Blocks.SPRUCE_LEAVES));
            // die Brüstung: Klappen zwischen den Eckpfosten, vorn (Süden) offen
            Kit.shutter(this.b, cx, 5, cz - 1, Blocks.SPRUCE_TRAPDOOR, Direction.SOUTH);
            Kit.shutter(this.b, cx - 1, 5, cz, Blocks.SPRUCE_TRAPDOOR, Direction.EAST);
            Kit.shutter(this.b, cx + 1, 5, cz, Blocks.SPRUCE_TRAPDOOR, Direction.WEST);
            for (int y = 0; y <= 4; y++) {
                this.b.set(cx, y, cz + 2, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.SOUTH));
            }
            Kit.chair(this.b, cx, 5, cz, this.spruce, Direction.NORTH);
        }

        /** Holzstoß unter einem Schutzdach und Hackklotz, ein Gestell mit Fellen, eine Feuerstelle mit Stammbänken. */
        private void yard() {
            for (int z = 1; z <= 4; z++) {
                for (int y = 0; y <= 1; y++) {
                    this.b.set(7, y, z, this.spruce.log(Direction.Axis.X));
                    this.b.set(8, y, z, y == 1 && z == 4 ? Kit.s(Blocks.AIR) : this.spruce.log(Direction.Axis.X));
                }
                this.b.set(6, 3, z, VillageBuilder.stairs(this.dark.stairs(), Direction.EAST, Half.BOTTOM));
                this.b.set(7, 3, z, Kit.s(Blocks.DARK_OAK_PLANKS));
                this.b.set(8, 3, z, VillageBuilder.stairs(this.dark.stairs(), Direction.WEST, Half.BOTTOM));
            }
            for (int[] p : new int[][] {{7, 0}, {7, 5}}) {
                for (int y = 0; y <= 2; y++) {
                    this.b.set(p[0], y, p[1], this.spruce.fence());
                }
                this.b.set(p[0], 3, p[1], this.dark.slab(SlabType.BOTTOM));
            }
            this.b.set(10, 0, 3, Kit.s(Blocks.STRIPPED_SPRUCE_LOG));
            this.b.set(10, 1, 3, Blocks.LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE,
                    net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));       // die Axt steckt im Klotz
            // das Fellgestell
            for (int x : new int[] {-8, -5}) {
                for (int y = 0; y <= 2; y++) {
                    this.b.set(x, y, 5, this.dark.fence());
                }
            }
            for (int x = -7; x <= -6; x++) {
                this.b.set(x, 2, 5, this.dark.fence());
                this.b.set(x, 1, 5, Kit.s(Blocks.WOOL.pick(x == -7 ? DyeColor.BROWN : DyeColor.LIGHT_GRAY)));
            }
            // die Feuerstelle mit Stammbänken
            for (Direction d : Direction.Plane.HORIZONTAL) {
                this.b.set(-6 + d.getStepX(), -1, 9 + d.getStepZ(), Kit.s(Blocks.GRAVEL));
            }
            this.b.set(-6, -1, 9, Kit.s(Blocks.COBBLESTONE));
            this.b.set(-6, 0, 9, Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
            this.b.set(-8, 0, 9, this.spruce.log(Direction.Axis.Z));
            this.b.set(-6, 0, 7, this.spruce.log(Direction.Axis.X));
            this.b.set(-4, 0, 9, this.spruce.log(Direction.Axis.Z));
            Zier.weg(this.b, 1.8, Zier.trampelpfad(), 0, Z1 + 3, 0, 9, 2, 15);
            Zier.weg(this.b, 1.2, Zier.trampelpfad(), 1, 7, 6, 2, 9, 0, 9, -1);
            Zier.weg(this.b, 1.2, Zier.trampelpfad(), -1, 8, -5, 8);
        }

        /** Der Rand der Lichtung: junge Tannen, Findlinge, ein umgestürzter Stamm, Farn und Beeren. */
        private void clearing() {
            Zier.tanne(this.b, -11, 0, 1, 6, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES);
            Zier.tanne(this.b, -5, 0, -10, 7, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES);
            Zier.tanne(this.b, 6, 0, -9, 5, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES);
            Zier.tanne(this.b, 8, 0, 9, 6, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES);
            Zier.findling(this.b, 11, 5, 1.9, 1.8, this.stone);
            Zier.findling(this.b, -10, 5, 1.6, 1.4, this.stone);
            Zier.stamm(this.b, -2, -8, Direction.EAST, 5, Kit.s(Blocks.SPRUCE_LOG));
            Zier.kraut(this.b, 5.5, 14.5, 0.3f, 1, (x, z) -> Math.abs(x) <= 1 && z > 3 || x >= 6 && x <= 12 && z >= -6 && z <= 0 || x >= -9 && x <= -3 && z >= 6 && z <= 11,
                    Blocks.FERN, Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.SWEET_BERRY_BUSH, Blocks.FERN, Blocks.BROWN_MUSHROOM);
        }
    }
}
