package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Schattenbibliothek (seit 2.0): ein achteckiger Kuppelbau der Umbrer, verlassen und still. Die Wände sind innen ganz
 * mit Büchern ausgekleidet, eine Galerie läuft auf halber Höhe rings um den Lichthof, eine Treppe führt hinauf. In der
 * Mitte steht ein Zaubertisch im Kreis der Regale, darüber hängt an einer langen Kette der Leuchter aus der gestuften
 * Kuppel, durch deren Auge violettes Licht fällt. Hohe blaue Fenster, ein Säulenportal im Süden, Glimmerranken unter der
 * Kuppel, Spinnweben auf der Galerie. Ein Schattenpirscher hat sich hier eingenistet, Seelenlichter schweben im Hof; am
 * Zaubertisch wacht der Archivar (ein Mini-Boss, seit 2.0).
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden (Fußboden y = -1); das Portal liegt im Süden (+z).
 */
final class ShadowLibrary {
    /** Halbmesser des Achtecks (Außenwand). */
    static final int R = 9;
    /** Die Galerie (Fußboden). */
    static final int GALLERY = 5;
    /** Die Oberkante der Mauer; darüber die Kuppel. */
    static final int WALL = 11;
    static final BlockPos CHEST = new BlockPos(0, GALLERY + 1, -7);
    /** Hier wacht der Archivar: vor dem Kreis der Regale um den Zaubertisch, den Blick zum Portal. */
    static final BlockPos ARCHIVIST = new BlockPos(0, 0, 3);
    static final double PAD = 14.5;

    private ShadowLibrary() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.SHADOW_LIBRARY, "schattenbibliothek", "Shadow Library", "Schattenbibliothek", 3, Wonders.Ground.LAND,
                true, ShadowLibrary::plan, ShadowLibrary::build, origin -> piece(origin, Rotation.NONE, 0x5A51L),
                new double[][] {Wonders.view(-15, 12, 19, 0, 6, 0), Wonders.view(0.5, 1.7, 7.5, 0, 4, -3), Wonders.view(5.5, GALLERY + 2.7, 5.5, -3, 3, -3),
                        Wonders.view(0.5, 1.2, 2.5, 0, 12, 0), Wonders.view(6, 2, 17, 0, 3, 10)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 12, 4);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        // (seit 1.0 Beta 17 höher: über dem Auge der Kuppel steht eine Laterne)
        return new SitePiece(SiteKind.SHADOW_LIBRARY, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, -6, -r, r, WALL + 24, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Library(b).build();
    }

    private static final class Library {
        private final VillageBuilder b;
        private final Kit.Wood shadow = Kit.Wood.mod("shadow", Kit.darkOak());

        Library(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.pad(this.b, PAD, Kit.s(ShadowBlocks.SHADOW_GRASS.get()), Kit.s(ShadowBlocks.SHADOW_SOIL.get()), WALL + 12);
            this.shell();
            this.gallery();
            this.stairs();
            this.windows();
            this.dome();
            this.atrium();
            this.relief();
            this.portal();
            this.decay();
            this.surroundings();
            Kit.mob(this.b, ModEntities.SHADE_STALKER.get(), -6, GALLERY + 1, 4, Direction.EAST);
            Kit.mob(this.b, ModEntities.GLIMMER_MOTH.get(), 2, 4, -2, Direction.SOUTH);
            Kit.mob(this.b, ModEntities.GLIMMER_MOTH.get(), -3, 7, 2, Direction.NORTH);
            DeepLair.boss(this.b, ModEntities.SHADOW_ARCHIVIST.get(), ARCHIVIST.getX(), ARCHIVIST.getY(), ARCHIVIST.getZ(), 0.0, Direction.SOUTH);
        }

        /** Gehört (x, z) zum Achteck mit Halbmesser r? */
        private static boolean in(int x, int z, int r) {
            return Math.abs(x) <= r && Math.abs(z) <= r && Math.abs(x) + Math.abs(z) <= r * 3 / 2;
        }

        private final Zier.Stoff mauer = Zier.verlauf(Zier.mischung(161, ShadowBlocks.SHADOW_STONE_BRICKS.base().get(),
                Zier.teil(ShadowBlocks.COBBLED_SHADOW_STONE.base().get(), 0.26f), Zier.teil(ShadowBlocks.CRACKED_SHADOW_STONE_BRICKS.get(), 0.14f)),
                Zier.mischung(163, ShadowBlocks.SHADOW_STONE_BRICKS.base().get(), Zier.teil(ShadowBlocks.CRACKED_SHADOW_STONE_BRICKS.get(), 0.14f),
                        Zier.teil(ShadowBlocks.POLISHED_SHADOW_STONE.base().get(), 0.12f)), 0, 6);

        private BlockState bricks(int x, int y, int z) {
            return this.mauer.at(this.b, x, y, z);
        }

        private BlockState polished() {
            return Kit.s(ShadowBlocks.POLISHED_SHADOW_STONE.base().get());
        }

        private BlockState pillar() {
            return ShadowBlocks.DEEP_SHADOW_STONE.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        }

        private static Direction outward(int x, int z) {
            if (Math.abs(x) >= Math.abs(z)) {
                return x >= 0 ? Direction.EAST : Direction.WEST;
            }
            return z >= 0 ? Direction.SOUTH : Direction.NORTH;
        }

        /** Die Hülle: außen Ziegel mit Ecksäulen und einem Sockel, innen eine Schicht Bücherregale, der Boden poliert. */
        private void shell() {
            for (int x = -R; x <= R; x++) {
                for (int z = -R; z <= R; z++) {
                    if (!in(x, z, R)) {
                        continue;
                    }
                    boolean outer = !in(x, z, R - 1);
                    boolean lining = !outer && !in(x, z, R - 2);
                    this.b.set(x, -1, z, outer ? this.polished() : (x + z & 1) == 0 ? this.polished() : this.bricks(x, -1, z));
                    for (int y = 0; y <= WALL; y++) {
                        BlockState state = Kit.s(Blocks.AIR);
                        if (outer) {
                            boolean corner = Math.abs(x) + Math.abs(z) == R * 3 / 2 && (Math.abs(x) == R || Math.abs(z) == R)
                                    || Math.abs(x) == R && Math.abs(z) == R / 2 || Math.abs(z) == R && Math.abs(x) == R / 2;
                            state = y == 0 || y == WALL ? this.polished() : corner ? this.pillar() : y == GALLERY ? Kit.s(ShadowBlocks.CHISELED_SHADOW_STONE.get())
                                    : this.bricks(x, y, z);
                        } else if (lining && y <= WALL - 1) {
                            state = y == GALLERY ? this.polished() : Kit.s(Blocks.BOOKSHELF);
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
        }

        /** Die Galerie auf halber Höhe: ein Ring aus Brettern über Säulen, ein Geländer zum Lichthof. */
        private void gallery() {
            for (int x = -R; x <= R; x++) {
                for (int z = -R; z <= R; z++) {
                    if (!in(x, z, R - 2) || in(x, z, 4)) {
                        continue;
                    }
                    this.b.set(x, GALLERY, z, Kit.s(ShadowBlocks.SHADOW_PLANKS.base().get()));
                    boolean edge = false;
                    for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        edge |= in(x + d[0], z + d[1], 4);
                    }
                    if (edge) {
                        this.b.set(x, GALLERY, z, this.polished());
                        this.b.set(x, GALLERY + 1, z, this.shadow.fence().defaultBlockState());
                    }
                }
            }
            // Säulen unter der Galerie
            for (int[] p : new int[][] {{5, 2}, {5, -2}, {-5, 2}, {-5, -2}, {2, 5}, {-2, 5}, {2, -5}, {-2, -5}}) {
                for (int y = 0; y < GALLERY; y++) {
                    this.b.set(p[0], y, p[1], this.pillar());
                }
            }
            // die Truhe und Lesepulte oben
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("shadow_library"));
            Kit.facing(this.b, 5, GALLERY + 1, -5, Blocks.LECTERN, Direction.NORTH);
            Kit.facing(this.b, -5, GALLERY + 1, -5, Blocks.LECTERN, Direction.NORTH);
            Kit.candles(this.b, 1, GALLERY + 1, -7, Blocks.DYED_CANDLE.pick(DyeColor.PURPLE), 3, true);
        }

        /** Die Treppe im Westen unter der Galerie hinauf, darüber ein Loch in der Galerie mit Geländer. */
        private void stairs() {
            for (int i = 0; i <= GALLERY; i++) {
                int z = 3 - i;
                this.b.set(-6, i, z, VillageBuilder.stairs(this.shadow.stairs(), Direction.NORTH, Half.BOTTOM));
                for (int y = i + 1; y <= i + 3 && y <= GALLERY + 2; y++) {
                    if (y != GALLERY || z >= -1) {
                        this.b.set(-6, y, z, Kit.s(Blocks.AIR));
                    }
                }
                if (i < GALLERY) {
                    for (int y = 0; y < i; y++) {
                        this.b.set(-6, y, z, Kit.s(ShadowBlocks.SHADOW_PLANKS.base().get()));
                    }
                }
            }
            for (int z = 0; z <= 3; z++) {
                this.b.set(-6, GALLERY, z, Kit.s(Blocks.AIR));
            }
            for (int z = 1; z <= 3; z++) {
                this.b.set(-5, GALLERY + 1, z, this.shadow.fence().defaultBlockState());
            }
            // das Fass in der Ecke daneben (vor der untersten Stufe bleibt der Weg frei: sonst käme man nur mit einem Sprung hinauf)
            Kit.lootBarrel(this.b, -5, 0, 5, Kit.loot("shadow_library_desk"));
        }

        /** Hohe Fenster aus blauem Glas auf vier Seiten, unten und auf der Galerie. */
        private void windows() {
            BlockState blue = Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.BLUE));
            for (int[] f : new int[][] {{1, 0}, {-1, 0}, {0, -1}}) {
                for (int w = -1; w <= 1; w++) {
                    for (int y : new int[] {1, 2, 3, GALLERY + 2, GALLERY + 3, GALLERY + 4}) {
                        if (w != 0 && (y == 3 || y == GALLERY + 4)) {
                            continue;
                        }
                        int x = f[0] != 0 ? f[0] * R : w;
                        int z = f[1] != 0 ? f[1] * R : w;
                        int lx = f[0] != 0 ? f[0] * (R - 1) : w;
                        int lz = f[1] != 0 ? f[1] * (R - 1) : w;
                        this.b.set(x, y, z, blue);
                        this.b.set(lx, y, lz, Kit.s(Blocks.AIR));
                    }
                }
            }
            // die Tür im Süden und das Fenster darüber
            this.b.door(0, 0, R, this.shadow.door(), Direction.NORTH);
            for (int y = 0; y <= 2; y++) {
                this.b.set(0, y, R - 1, Kit.s(Blocks.AIR));
            }
            for (int w = -1; w <= 1; w++) {
                for (int y = GALLERY + 2; y <= GALLERY + 3; y++) {
                    this.b.set(w, y, R, blue);
                    this.b.set(w, y, R - 1, Kit.s(Blocks.AIR));
                }
            }
        }

        /**
         * Das Äußere (seit 1.0 Beta 17): Sockel und Gesimse laufen um das ganze Achteck, an seinen acht Ecken stehen Strebepfeiler, die über der
         * Traufe in Fialen mit Mondlaternen enden; die Fenster liegen zurück zwischen Pilastern unter spitzen Bögen.
         */
        private void relief() {
            Block treppe = ShadowBlocks.SHADOW_STONE_BRICKS.stairs().get();
            for (int x = -R - 1; x <= R + 1; x++) {
                for (int z = -R - 1; z <= R + 1; z++) {
                    if (!in(x, z, R + 1) || in(x, z, R) || z > R && Math.abs(x) <= 3) {
                        continue;
                    }
                    Direction innen = outward(x, z).getOpposite();
                    Zier.fuss(this.b, x, -1, z, 8, this.mauer);
                    this.b.set(x, 0, z, VillageBuilder.stairs(treppe, innen, Half.BOTTOM));
                    this.b.set(x, GALLERY, z, VillageBuilder.stairs(treppe, innen, Half.TOP));
                    this.b.set(x, WALL, z, VillageBuilder.stairs(treppe, innen, Half.TOP));
                }
            }
            for (int s = -1; s <= 1; s += 2) {
                for (int t = -1; t <= 1; t += 2) {
                    this.buttress(s * R, t * 4, s < 0 ? Direction.WEST : Direction.EAST);
                    this.buttress(s * 4, t * R, t < 0 ? Direction.NORTH : Direction.SOUTH);
                }
            }
            // Pilaster und Bögen um die Fenster (Osten, Westen, Norden)
            for (Direction d : new Direction[] {Direction.EAST, Direction.WEST, Direction.NORTH}) {
                Direction quer = d.getClockWise();
                int cx = d.getStepX() * (R + 1);
                int cz = d.getStepZ() * (R + 1);
                for (int s = -1; s <= 1; s += 2) {
                    int x = cx + quer.getStepX() * 2 * s;
                    int z = cz + quer.getStepZ() * 2 * s;
                    for (int y = 0; y <= WALL; y++) {
                        this.b.set(x, y, z, y == 0 || y == GALLERY || y == WALL ? Kit.s(ShadowBlocks.CHISELED_SHADOW_STONE.get()) : this.pillar());
                    }
                    for (int y : new int[] {4, WALL - 1}) {
                        this.b.set(cx + quer.getStepX() * s, y, cz + quer.getStepZ() * s, VillageBuilder.stairs(treppe, s < 0 ? quer.getOpposite() : quer, Half.TOP));
                    }
                }
                this.b.set(cx, WALL - 1, cz, ShadowBlocks.MOON_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }

        private void buttress(int x, int z, Direction aus) {
            Block treppe = ShadowBlocks.SHADOW_STONE_BRICKS.stairs().get();
            Zier.strebeGross(this.b, x, z, aus, 0, 6, WALL, this.mauer, treppe);
            int px = x + aus.getStepX();
            int pz = z + aus.getStepZ();
            for (int y = WALL; y <= WALL + 3; y++) {
                this.b.set(px, y, pz, y == WALL || y == WALL + 3 ? Kit.s(ShadowBlocks.CHISELED_SHADOW_STONE.get()) : this.pillar());
            }
            this.b.set(px, WALL + 4, pz, ShadowBlocks.MOON_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, false));
        }

        /**
         * Die Laterne über dem Auge der Kuppel (seit 1.0 Beta 17, das Wahrzeichen): acht Säulen um einen Kern aus Nachtkristall, der bei Nacht weithin
         * leuchtet, darüber eine spitze Haube.
         */
        private void beacon(int top) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    int a = Math.max(Math.abs(x), Math.abs(z));
                    int summe = Math.abs(x) + Math.abs(z);
                    if (a == 2 && summe <= 3) {
                        this.b.set(x, top + 1, z, this.polished());
                        for (int y = top + 2; y <= top + 5; y++) {
                            this.b.set(x, y, z, summe == 3 ? this.pillar() : Kit.s(Blocks.AIR));
                        }
                        this.b.set(x, top + 6, z, this.polished());
                    } else if (a <= 1) {
                        for (int y = top + 2; y <= top + 5; y++) {
                            this.b.set(x, y, z, x == 0 && z == 0 || (y == top + 3 || y == top + 4) ? Kit.s(ShadowBlocks.NIGHT_CRYSTAL.get()) : Kit.s(Blocks.AIR));
                        }
                        this.b.set(x, top + 6, z, this.polished());
                    }
                    if (summe <= 4 && (a == 3 || summe == 4)) {
                        this.b.set(x, top + 6, z, VillageBuilder.stairs(ShadowBlocks.SHADOW_STONE_BRICKS.stairs().get(), outward(x, z).getOpposite(), Half.TOP));
                    }
                }
            }
            int peak = this.b.cone(0, 0, top + 7, 3.0, Kit.s(Blocks.DEEPSLATE_TILES), Blocks.DEEPSLATE_TILE_STAIRS);
            this.b.set(0, peak + 1, 0, Kit.s(ShadowBlocks.MOONSILVER_BLOCK.get()));
            this.b.set(0, peak + 2, 0, ShadowBlocks.MOON_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, false));
        }

        /** Vor dem Haus (seit 1.0 Beta 17): der Weg, zwei Stapel steinerner Bücher, groß wie Hütten, alte Schattenbäume, Farne und Sternblüten. */
        private void surroundings() {
            this.tome(8, 0, 12, 6, 4, DyeColor.PURPLE);
            this.tome(9, 3, 12, 5, 4, DyeColor.BLUE);
            this.b.set(11, 6, 14, ShadowBlocks.MOON_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, false));
            this.tome(-13, 0, 11, 5, 4, DyeColor.CYAN);
            BlockState belag = this.polished();
            Zier.weg(this.b, 3.0, Zier.mischung(165, ShadowBlocks.SHADOW_STONE_BRICKS.base().get(), Zier.teil(ShadowBlocks.COBBLED_SHADOW_STONE.base().get(), 0.35f),
                    new Zier.Teil(belag, 0.2f)), 0, 14, 0, 19);
            Zier.Stoff holz = Zier.rein(ShadowBlocks.SHADOW_WOOD.get());
            Zier.Stoff laub = Zier.rein(Zier.laub(ShadowBlocks.SHADOW_LEAVES.get()));
            Zier.altbaum(this.b, -15, 0, -4, 8, 4.4, holz, laub, null, 167);
            Zier.altbaum(this.b, 14, 0, -8, 7, 4.2, holz, laub, null, 169);
            Zier.flecken(this.b, 11.0, 19.5, 0.3f, 171, (x, z) -> Math.abs(x) <= 2 && z > 0, Zier.rein(ShadowBlocks.GLIMMER_MOSS.get()));
            for (int x = -19; x <= 19; x++) {
                for (int z = -19; z <= 19; z++) {
                    if (in(x, z, R + 2) || Math.abs(x) <= 3 && z > 0 || !this.b.here(x, 0, z) || !this.b.chance(x, 173, z, 0.26f)) {
                        continue;
                    }
                    int y = Kit.groundAt(this.b, x, z, 6);
                    if (y == Integer.MIN_VALUE || !this.b.get(x, y, z).isAir()) {
                        continue;
                    }
                    float p = Zier.fleck(this.b, x, 0, z, 3.6, 175);
                    BlockState plant = Kit.s(p < 0.25f ? ShadowBlocks.STAR_BLOSSOM.get() : p < 0.5f ? ShadowBlocks.PALE_GRASS.get() : ShadowBlocks.SHADOW_SPROUTS.get());
                    if (plant.canSurvive(this.b.level, this.b.world(x, y, z))) {
                        this.b.set(x, y, z, plant);
                    }
                }
            }
        }

        /** Ein liegendes steinernes Buch (drei hoch): Deckel in {@code farbe}, dazwischen eingerückt die Seiten, der Rücken hinten bei z0. */
        private void tome(int x0, int y0, int z0, int breit, int tief, DyeColor farbe) {
            Block deckel = Blocks.CONCRETE.pick(farbe);
            for (int x = x0; x < x0 + breit; x++) {
                for (int z = z0; z < z0 + tief; z++) {
                    if (y0 == 0) {
                        Zier.fuss(this.b, x, -1, z, 9, this.mauer);
                    }
                    boolean ruecken = z == z0;
                    boolean band = ruecken && (x == x0 + 1 || x == x0 + breit - 2);
                    boolean ueberstand = !ruecken && (x == x0 || x == x0 + breit - 1 || z == z0 + tief - 1);
                    this.b.set(x, y0, z, Kit.s(deckel));
                    if (!ueberstand) {
                        this.b.set(x, y0 + 1, z, band ? Kit.s(ShadowBlocks.MOONSILVER_BLOCK.get()) : ruecken ? Kit.s(deckel)
                                : Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, z == z0 + tief - 2 ? Direction.Axis.X : Direction.Axis.Z));
                    }
                    this.b.set(x, y0 + 2, z, Kit.s(deckel));
                }
            }
        }

        /** Die Kuppel: Ring um Ring aus Schieferziegeln nach innen gestuft, oben das Auge aus violettem Glas. */
        private void dome() {
            int top = WALL + 1;
            for (int k = 0; k <= R - 2; k++) {
                int r = R - k;
                int y = WALL + 1 + k;
                for (int x = -r; x <= r; x++) {
                    for (int z = -r; z <= r; z++) {
                        if (!in(x, z, r) || in(x, z, r - 1)) {
                            continue;
                        }
                        this.b.set(x, y, z, r <= 2 ? Kit.s(Blocks.DEEPSLATE_TILES)
                                : VillageBuilder.stairs(Zier.fleck(this.b, x, y, z, 2.6, 177) < 0.2f ? Blocks.COBBLED_DEEPSLATE_STAIRS : Blocks.DEEPSLATE_TILE_STAIRS,
                                        outward(x, z).getOpposite(), Half.BOTTOM));
                    }
                }
                top = y;
            }
            // das Auge: drei mal drei Scheiben (früher fehlten die Ecken – von unten sah es wie ein Kreuz aus)
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    this.b.set(x, top, z, Kit.s(Blocks.STAINED_GLASS.pick(DyeColor.PURPLE)));
                    this.b.set(x, top + 1, z, Kit.s(Blocks.AIR));
                }
            }
            this.beacon(top);
            // der große Leuchter an langer Kette
            this.b.hang(0, WALL - 1, 0, ShadowBlocks.MOON_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, true));
        }

        /** Der Lichthof: ein Zaubertisch im Kreis der Regale, Lesepulte, Kerzen, ein Teppich. */
        private void atrium() {
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    if (in(x, z, 4)) {
                        this.b.set(x, -1, z, Math.max(Math.abs(x), Math.abs(z)) <= 1 ? Kit.s(ShadowBlocks.CHISELED_SHADOW_STONE.get()) : this.polished());
                    }
                }
            }
            this.b.set(0, 0, 0, Kit.s(Blocks.ENCHANTING_TABLE));
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == 2 && x != 0 && z != 0) {
                        this.b.set(x, 0, z, Kit.s(Blocks.BOOKSHELF));
                    }
                }
            }
            for (int[] c : new int[][] {{2, 2}, {-2, -2}, {2, -1}, {-1, 2}}) {
                Kit.candles(this.b, c[0], 1, c[1], Blocks.DYED_CANDLE.pick(DyeColor.PURPLE), 1 + (c[0] + 4) % 3, true);
            }
            for (int[] l : new int[][] {{3, 3, 0}, {-3, 3, 1}, {3, -3, 2}, {-3, -3, 3}}) {
                Kit.facing(this.b, l[0], 0, l[1], Blocks.LECTERN, l[1] > 0 ? Direction.NORTH : Direction.SOUTH);
            }
            for (int z = 3; z <= 7; z++) {
                this.b.set(0, 0, z, Kit.s(Blocks.CARPET.pick(DyeColor.PURPLE)));
            }
        }

        /** Das Portal im Süden: Stufen, zwei Säulen, ein Giebel darüber, Laternen. */
        private void portal() {
            int z0 = R + 1;
            for (int x = -3; x <= 3; x++) {
                for (int z = z0; z <= z0 + 2; z++) {
                    this.b.set(x, -1, z, this.polished());
                    for (int y = 0; y <= 7; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                }
                this.b.set(x, -1, z0 + 3, VillageBuilder.stairs(ShadowBlocks.POLISHED_SHADOW_STONE.stairs().get(), Direction.NORTH, Half.BOTTOM));
            }
            for (int x : new int[] {-2, 2}) {
                for (int y = 0; y <= 4; y++) {
                    this.b.set(x, y, z0 + 1, y == 0 ? Kit.s(ShadowBlocks.CHISELED_SHADOW_STONE.get()) : this.pillar());
                }
            }
            for (int x = -3; x <= 3; x++) {
                for (int z = z0; z <= z0 + 2; z++) {
                    this.b.set(x, 5, z, this.polished());
                }
            }
            // der Giebel: ein Dreieck aus Treppen über dem Gebälk
            for (int i = 0; i <= 3; i++) {
                for (int z = z0; z <= z0 + 2; z++) {
                    if (i == 3) {
                        this.b.set(0, 6 + i, z, VillageBuilder.slab(ShadowBlocks.SHADOW_STONE_BRICKS.slab().get(), SlabType.BOTTOM));
                    } else {
                        this.b.set(-3 + i, 6 + i, z, VillageBuilder.stairs(ShadowBlocks.SHADOW_STONE_BRICKS.stairs().get(), Direction.EAST, Half.BOTTOM));
                        this.b.set(3 - i, 6 + i, z, VillageBuilder.stairs(ShadowBlocks.SHADOW_STONE_BRICKS.stairs().get(), Direction.WEST, Half.BOTTOM));
                        for (int x = -2 + i; x <= 2 - i; x++) {
                            this.b.set(x, 6 + i, z, this.bricks(x, 6 + i, z));
                        }
                    }
                }
            }
            this.b.set(0, 7, z0 + 2, Kit.s(ShadowBlocks.MOONSILVER_BLOCK.get()));
            for (int x : new int[] {-1, 1}) {
                this.b.set(x, 4, z0 + 2, ShadowBlocks.MOON_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }

        /** Verfall: Spinnweben auf der Galerie, Glimmerranken unter der Kuppel, ein paar herausgefallene Bücher. */
        private void decay() {
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    if (!in(x, z, R - 2) || in(x, z, R - 3)) {
                        continue;
                    }
                    for (int y = GALLERY + 1; y <= GALLERY + 4; y++) {
                        if (this.b.get(x, y, z).isAir() && this.b.chance(x, y + 300, z, y == GALLERY + 1 ? 0.03f : 0.08f)) {
                            this.b.set(x, y, z, Kit.s(Blocks.COBWEB));
                        }
                    }
                }
            }
            for (int[] v : new int[][] {{5, 3}, {-4, -5}, {3, -6}, {-6, -2}, {6, -3}}) {
                for (int y = WALL + 8; y > WALL; y--) {
                    if (!this.b.get(v[0], y, v[1]).isAir()) {
                        int len = 2 + Math.floorMod(v[0] * 7 + v[1], 4);
                        for (int i = 1; i <= len && this.b.get(v[0], y - i, v[1]).isAir(); i++) {
                            this.b.set(v[0], y - i, v[1], i == len ? Kit.s(ShadowBlocks.GLIMMER_VINES.get()) : Kit.s(ShadowBlocks.GLIMMER_VINES_PLANT.get()));
                        }
                        break;
                    }
                }
            }
            for (int[] p : new int[][] {{4, 5}, {-3, -6}, {6, 1}}) {
                if (this.b.get(p[0], 0, p[1]).isAir()) {
                    this.b.set(p[0], 0, p[1], Kit.s(Blocks.CHISELED_BOOKSHELF));
                }
            }
        }
    }
}
