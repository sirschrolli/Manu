package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.block.WagonWheelBlock;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Adventures;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Piratenschiff (seit 3.1.3): eine Brigg vor Anker auf offenem Meer. Der Rumpf aus Schwarzeiche mit hellen Barkhölzern, zwei
 * Masten mit schwarzen Segeln – auf dem großen ein weißer Totenkopf –, oben im Großmast der Mastkorb und darüber die Piratenflagge.
 * Auf dem Hauptdeck je drei Kanonen an beiden Seiten, hinten das Achterdeck mit dem Steuerrad über der Kajüte des Kapitäns (Koje,
 * Kartentisch, Truhe, die Heckfenster), vorn das Vorderkastell mit der Schiffsglocke und der Bugspriet; durch eine Luke geht es hinab
 * in den Laderaum mit Rumfässern, Kojen und der Truhe der Mannschaft. An der Ankerkette liegt das Schiff still. An Bord die Mannschaft
 * und in der Kajüte der Kapitän.
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste Block über dem Wasser (der Wasserspiegel liegt bei y = −1); der Bug zeigt nach vorn
 * (+z), die Mitte des Schiffs liegt bei x = 0.
 */
final class PirateShip {
    /** Das Heck bei z = −STERN, der Bug bei z = BOW. */
    static final int STERN = 15;
    static final int BOW = 17;
    /** Die Decks: das Hauptdeck (Bretter bei y = DECK), das Vorderkastell, das Achterdeck über der Kajüte. */
    static final int DECK = 2;
    static final int FORE = 3;
    static final int POOP = 5;
    /** Der Boden des Laderaums und der Kiel. */
    static final int HOLD = -3;
    static final int KEEL = -5;
    /** Die Kajüte reicht vom Heck bis hierher (ihre Vorderwand), das Vorderkastell beginnt hier. */
    static final int CABIN_FRONT = -9;
    static final int FORECASTLE = 12;
    /** Wo die Masten stehen (x = 0) und wie hoch sie sind. */
    static final int MAIN_MAST = -2;
    static final int FORE_MAST = 8;
    static final int MAIN_TOP = 24;
    static final int FORE_TOP = 20;
    /** Der Kapitän in seiner Kajüte, seine Truhe am Heck; die Truhe der Mannschaft im Laderaum. */
    static final BlockPos CAPTAIN = new BlockPos(0, DECK + 1, -11);
    static final BlockPos CAPTAIN_CHEST = new BlockPos(0, DECK + 1, -14);
    static final BlockPos HOLD_CHEST = new BlockPos(-2, HOLD + 1, 10);
    /** Die Flagge oben auf dem Großmast. */
    static final BlockPos FLAG = new BlockPos(0, MAIN_TOP + 1, MAIN_MAST);
    /**
     * Die Kanonen (z) an beiden Seiten des Hauptdecks. (Seit 1.0 Beta 11 steht die hintere einen Block weiter vorn – vorher stand
     * ihr Rohr genau vor dem Fuß der Treppe aufs Achterdeck.)
     */
    static final int[] GUNS = {-3, 1, 6};
    /** Das Fallreep (z): die Leiter an Steuerbord, vom Wasser hinauf an Deck (seit 1.0 Beta 11). */
    static final int BOARDING = -1;
    /** Die Mannschaft: an Deck, auf dem Vorderkastell, am Steuer und im Laderaum. */
    static final int[][] CREW = {{2, DECK + 1, -4}, {-2, DECK + 1, 2}, {1, DECK + 1, 9}, {-1, FORE + 1, 14}, {0, POOP + 1, -12},
            {2, HOLD + 1, 0}};

    private PirateShip() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos water = Kit.openWater(context, terrain, 22, 9);
        return water == null ? Optional.empty() : Kit.stub(piece(water, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.PIRATE_SHIP, 0, origin, rotation, seed, new int[0], box(origin, rotation));
    }

    static BoundingBox box(BlockPos origin, Rotation rotation) {
        return SitePiece.box(origin, rotation, -10, -14, -20, 10, 28, 26);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Ship(b).build();
    }

    /** Halbe Breite des Rumpfs bei z (ganze Blöcke): am Heck schmaler und gerade, mittschiffs am breitesten, zum Bug spitz. */
    static int half(int z) {
        double w;
        if (z < -11) {
            w = 3.4;
        } else if (z < -7) {
            w = 3.4 + (z + 11) * 0.25;
        } else if (z <= 4) {
            w = 4.4;
        } else {
            double t = (z - 4) / 13.6;
            w = Math.max(0.6, 4.4 * Math.sqrt(Math.max(0.0, 1.0 - t * t)));
        }
        return (int) Math.round(w);
    }

    /** Der Boden des Rumpfs in der Spalte (x, z): ein spitzes V, zu Bug und Heck hin höher. */
    static int bottom(int x, int z) {
        int rise = z > 11 ? (z - 11) : z < -11 ? (-11 - z) : 0;
        return Math.min(DECK - 1, KEEL + (int) Math.round(Math.abs(x) * 0.6) + rise);
    }

    /** Wie hoch das Deck in dieser Reihe liegt: Achterdeck, Hauptdeck oder Vorderkastell. */
    static int deck(int z) {
        return z <= CABIN_FRONT ? POOP : z >= FORECASTLE ? FORE : DECK;
    }

    private static final class Ship {
        private final VillageBuilder b;

        Ship(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.hull();
            this.cabin();
            this.quarterdeck();
            this.forecastle();
            this.guns();
            this.boarding();
            this.hatch();
            this.hold();
            this.masts();
            this.sails();
            this.anchor();
            Kit.mob(this.b, ModEntities.PIRATE_CAPTAIN.get(), CAPTAIN.getX(), CAPTAIN.getY(), CAPTAIN.getZ(), Direction.SOUTH);
            for (int[] p : CREW) {
                Kit.mob(this.b, ModEntities.PIRATE.get(), p[0], p[1], p[2], Direction.SOUTH);
            }
        }

        private static BlockState log(Block log, Direction.Axis axis) {
            return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
        }

        /**
         * Der Rumpf: Planken aus Schwarzeiche, zwei helle Barkhölzer (y = −1 und y = 1), unter Wasser Fichte; innen der Laderaum
         * (zwischen Kajüte und Vorderkastell, Boden bei HOLD), oben das Deck aus Fichtenbrettern und ringsum die Reling (ein Brett hoch,
         * auf dem Achterdeck ein Geländer). Was im Rumpf Wasser war, wird Luft.
         */
        private void hull() {
            for (int z = -STERN; z <= BOW; z++) {
                int hw = half(z);
                int top = deck(z);
                boolean midship = z > CABIN_FRONT && z < FORECASTLE;
                for (int x = -hw; x <= hw; x++) {
                    int bottom = bottom(x, z);
                    boolean side = Math.abs(x) == hw || z == -STERN || z == BOW;
                    for (int y = bottom; y <= top; y++) {
                        BlockState state;
                        if (y == top) {
                            state = side ? Kit.s(Blocks.DARK_OAK_PLANKS) : Kit.s(Blocks.SPRUCE_PLANKS);
                        } else if (y == bottom || side) {
                            state = y == -1 || y == 1 ? Kit.s(Blocks.STRIPPED_DARK_OAK_WOOD) : y < -1 ? Kit.s(Blocks.SPRUCE_PLANKS)
                                    : Kit.s(Blocks.DARK_OAK_PLANKS);
                        } else if (midship ? y <= HOLD : y <= DECK) {
                            state = Kit.s(Blocks.SPRUCE_PLANKS);                // Boden des Laderaums, unter Kajüte und Kastell voll
                        } else {
                            state = Blocks.AIR.defaultBlockState();
                        }
                        this.b.set(x, y, z, state);
                    }
                    if (side) {
                        this.b.set(x, top + 1, z, top == POOP ? Kit.s(Blocks.DARK_OAK_FENCE) : Kit.s(Blocks.DARK_OAK_PLANKS));
                    }
                }
            }
            // der Kiel und das Ruder
            for (int z = -STERN; z <= BOW; z++) {
                this.b.set(0, bottom(0, z) - 1, z, Kit.wet(log(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Z)));
            }
            for (int y = bottom(0, -STERN) - 1; y <= 1; y++) {
                this.b.set(0, y, -STERN - 1, Kit.s(Blocks.DARK_OAK_PLANKS));
            }
            // der Bugspriet, schräg nach oben, darunter eine vergoldete Galionsfigur
            for (int i = 0; i <= 6; i++) {
                this.b.set(0, FORE + 1 + i / 2, BOW + i, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z));
            }
            this.b.set(0, FORE, BOW + 1, Kit.s(Blocks.GOLD_BLOCK));
        }

        /**
         * Die Kajüte des Kapitäns unter dem Achterdeck: Wände bis unter das Achterdeck, hinten die Heckfenster, vorn eine Tür und zwei
         * Fenster. Drinnen ein roter Teppich, die Koje, der Kartentisch mit Kerzen, ein Regal, ein Fass Rum, die Truhe und eine Laterne.
         */
        private void cabin() {
            for (int z = -STERN; z <= CABIN_FRONT; z++) {
                int hw = half(z);
                for (int x = -hw; x <= hw; x++) {
                    boolean wall = Math.abs(x) == hw || z == -STERN || z == CABIN_FRONT;
                    for (int y = DECK + 1; y < POOP; y++) {
                        this.b.set(x, y, z, wall ? Kit.s(Blocks.DARK_OAK_PLANKS) : Blocks.AIR.defaultBlockState());
                    }
                }
            }
            for (int x = -2; x <= 2; x += 2) {
                this.b.set(x, DECK + 2, -STERN, Kit.s(Blocks.GLASS_PANE));
            }
            this.b.set(-2, DECK + 2, CABIN_FRONT, Kit.s(Blocks.GLASS_PANE));
            this.b.set(2, DECK + 2, CABIN_FRONT, Kit.s(Blocks.GLASS_PANE));
            this.b.door(0, DECK + 1, CABIN_FRONT, Blocks.DARK_OAK_DOOR, Direction.SOUTH);
            for (int x = -1; x <= 1; x++) {
                for (int z = -13; z <= -11; z++) {
                    this.b.set(x, DECK + 1, z, Kit.s(Blocks.CARPET.pick(DyeColor.RED)));
                }
            }
            this.b.bed(-2, DECK + 1, -13, Blocks.BED.pick(DyeColor.RED), Direction.NORTH);
            this.b.set(2, DECK + 1, -13, Kit.s(Blocks.CARTOGRAPHY_TABLE));
            Kit.candles(this.b, 2, DECK + 2, -13, Blocks.CANDLE, 2, true);
            this.b.set(2, DECK + 1, -14, Kit.s(Blocks.BOOKSHELF));
            Kit.barrel(this.b, -2, DECK + 1, -11, Direction.UP);
            Kit.chest(this.b, CAPTAIN_CHEST.getX(), CAPTAIN_CHEST.getY(), CAPTAIN_CHEST.getZ(), Direction.SOUTH, ModLootTables.SITE_PIRATE_SHIP_CAPTAIN);
            this.b.hangingLantern(0, POOP - 1, -12, Blocks.LANTERN);
        }

        /** Das Achterdeck: das Steuerrad auf seinem Sockel, Laternen an den hinteren Ecken, an beiden Seiten eine Treppe hinauf. */
        private void quarterdeck() {
            this.b.set(0, POOP + 1, -10, log(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Y));
            this.b.set(0, POOP + 1, -11, Adventures.WAGON_WHEEL.get().defaultBlockState().setValue(WagonWheelBlock.FACE, AttachFace.WALL)
                    .setValue(WagonWheelBlock.FACING, Direction.NORTH));
            int hw = half(-STERN);
            for (int x : new int[] {-hw, hw}) {
                this.b.set(x, POOP + 2, -STERN, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            }
            // die Vorderkante: ein Geländer, an beiden Seiten drei Stufen hinauf
            int front = half(CABIN_FRONT);
            for (int x = -front + 1; x <= front - 1; x++) {
                this.b.set(x, POOP + 1, CABIN_FRONT, Kit.s(Blocks.DARK_OAK_FENCE));
            }
            for (int side : new int[] {-1, 1}) {
                int x = side * (front - 1);
                this.b.set(x, POOP + 1, CABIN_FRONT, Blocks.AIR.defaultBlockState());
                for (int step = 0; step < 3; step++) {
                    int z = CABIN_FRONT + 3 - step;
                    int y = DECK + 1 + step;
                    this.b.set(x, y, z, VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH, Half.BOTTOM));
                    for (int fill = DECK + 1; fill < y; fill++) {
                        this.b.set(x, fill, z, Kit.s(Blocks.DARK_OAK_PLANKS));
                    }
                }
            }
        }

        /** Das Vorderkastell: eine Stufe hinauf; vorn hängt die Schiffsglocke an einem kleinen Galgen. */
        private void forecastle() {
            int hw = half(FORECASTLE);
            for (int x = -hw + 1; x <= hw - 1; x++) {
                this.b.set(x, DECK + 1, FORECASTLE - 1, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH, Half.BOTTOM));
            }
            int z = FORECASTLE + 2;
            this.b.set(0, FORE + 1, z, log(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Y));
            this.b.set(0, FORE + 2, z, log(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Y));
            this.b.set(0, FORE + 3, z, log(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Z));
            this.b.set(0, FORE + 3, z + 1, VillageBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
            this.b.set(0, FORE + 2, z + 1, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
                    .setValue(BellBlock.FACING, Direction.EAST));
        }

        /** Die Kanonen: je drei an beiden Seiten des Hauptdecks; das Rohr ragt durch eine Pforte in der Reling, darunter die Klappe. */
        private void guns() {
            for (int z : GUNS) {
                int hw = half(z);
                for (int side : new int[] {-1, 1}) {
                    BlockState barrel = log(Blocks.POLISHED_BASALT, Direction.Axis.X);
                    this.b.set(side * hw, DECK + 1, z, barrel);
                    this.b.set(side * (hw - 1), DECK + 1, z, barrel);
                    this.b.set(side * (hw + 1), DECK, z, Blocks.DARK_OAK_TRAPDOOR.defaultBlockState()
                            .setValue(TrapDoorBlock.FACING, side > 0 ? Direction.EAST : Direction.WEST).setValue(TrapDoorBlock.OPEN, true)
                            .setValue(TrapDoorBlock.HALF, Half.TOP));
                }
            }
            this.b.set(-3, DECK + 1, 3, Kit.s(Blocks.COAL_BLOCK));               // ein Haufen Kugeln
        }

        /**
         * Das Fallreep (seit 1.0 Beta 11 – vorher kam man nur mit Bauen an Bord): An Steuerbord hängt eine Leiter vom Wasser bis an die
         * Kante des Decks, und die Reling hat dort eine Lücke. So kommt man vom Boot oder schwimmend hinauf.
         */
        private void boarding() {
            int hw = half(BOARDING);
            BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.EAST);
            for (int y = -3; y <= DECK; y++) {
                this.b.set(hw + 1, y, BOARDING, y < 0 ? Kit.wet(ladder) : ladder);
            }
            this.b.set(hw, DECK + 1, BOARDING, Blocks.AIR.defaultBlockState());
        }

        /**
         * Die Luke: eine Öffnung im Deck mit Geländer, darunter eine offene Treppe hinab in den Laderaum. (Seit 1.0 Beta 11 liegt die
         * oberste Stufe in der Ebene des Decks – vorher endete die Treppe einen Block darunter, und man musste aufs Deck springen –, und
         * unten endet sie vor dem Fockmast, nicht an ihm.)
         */
        private void hatch() {
            for (int x = 0; x <= 1; x++) {
                for (int z = 3; z <= 6; z++) {
                    this.b.set(x, DECK, z, Blocks.AIR.defaultBlockState());
                }
                for (int step = 0; step <= DECK - HOLD - 1; step++) {
                    this.b.set(x, DECK - step, 2 + step, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH, Half.BOTTOM));
                }
            }
            for (int z = 2; z <= 6; z++) {
                this.b.set(-1, DECK + 1, z, Kit.s(Blocks.SPRUCE_FENCE));
                this.b.set(2, DECK + 1, z, Kit.s(Blocks.SPRUCE_FENCE));
            }
            this.b.set(0, DECK + 1, 7, Kit.s(Blocks.SPRUCE_FENCE));
            this.b.set(1, DECK + 1, 7, Kit.s(Blocks.SPRUCE_FENCE));
        }

        /** Der Laderaum: Rumfässer an den Seiten, Kojen der Mannschaft, Kohle und Heu, ein Tisch, die Truhe, zwei Laternen. */
        private void hold() {
            int floor = HOLD + 1;
            for (int[] f : new int[][] {{-3, -7}, {-3, -6}, {3, -1}, {-3, 7}, {-3, 8}, {3, 9}, {3, 10}}) {
                Kit.barrel(this.b, f[0], floor, f[1], Direction.UP);
            }
            Kit.barrel(this.b, -3, floor + 1, -7, Direction.UP);
            Kit.barrel(this.b, -3, floor + 1, 7, Direction.UP);
            for (int z : new int[] {-7, -5}) {
                this.b.bed(3, floor, z, Blocks.BED.pick(DyeColor.WHITE), Direction.SOUTH);
            }
            this.b.bed(-3, floor, -4, Blocks.BED.pick(DyeColor.WHITE), Direction.SOUTH);
            this.b.set(3, floor, 2, Kit.s(Blocks.COAL_BLOCK));
            this.b.set(-3, floor, 1, Kit.s(Blocks.HAY_BLOCK));
            Kit.table(this.b, -1, floor, -6, Kit.spruce());
            Kit.chair(this.b, -2, floor, -6, Kit.spruce(), Direction.EAST);
            Kit.chest(this.b, HOLD_CHEST.getX(), HOLD_CHEST.getY(), HOLD_CHEST.getZ(), Direction.EAST, ModLootTables.SITE_PIRATE_SHIP);
            this.b.hangingLantern(0, DECK - 1, -5, Blocks.LANTERN);
            this.b.hangingLantern(-1, DECK - 1, 5, Blocks.LANTERN);
            this.b.hangingLantern(2, DECK - 1, 0, Blocks.LANTERN);
            this.b.hangingLantern(-2, DECK - 1, 9, Blocks.LANTERN);
            // noch ein paar Fässer, eines auf der Seite
            Kit.barrel(this.b, -3, floor, 3, Direction.EAST);
            Kit.barrel(this.b, -3, floor + 1, 3, Direction.UP);
            Kit.barrel(this.b, 3, floor, 4, Direction.WEST);
        }

        /** Großmast und Fockmast (vom Kiel bis hoch hinauf), die Rahen, der Mastkorb und obenauf die Piratenflagge. */
        private void masts() {
            for (int y = KEEL + 1; y <= MAIN_TOP; y++) {
                this.b.set(0, y, MAIN_MAST, log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
            }
            for (int y = KEEL + 1; y <= FORE_TOP; y++) {
                this.b.set(0, y, FORE_MAST, log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
            }
            this.yard(MAIN_MAST, 12, 5);
            this.yard(MAIN_MAST, 19, 4);
            this.yard(FORE_MAST, 10, 4);
            this.yard(FORE_MAST, 16, 3);
            // der Mastkorb: ein Boden aus Stufen rund um den Mast, ringsum ein Geländer
            for (int x = -2; x <= 2; x++) {
                for (int z = MAIN_MAST - 2; z <= MAIN_MAST + 2; z++) {
                    if (x == 0 && z == MAIN_MAST) {
                        continue;
                    }
                    this.b.set(x, 21, z, VillageBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
                    if (Math.abs(x) == 2 || Math.abs(z - MAIN_MAST) == 2) {
                        this.b.set(x, 22, z, Kit.s(Blocks.DARK_OAK_FENCE));
                    }
                }
            }
            this.flag(FLAG.getX(), FLAG.getY(), FLAG.getZ());
            this.b.set(0, FORE_TOP + 1, FORE_MAST, Kit.s(Blocks.DARK_OAK_FENCE));
        }

        private void yard(int mast, int y, int reach) {
            for (int x = -reach; x <= reach; x++) {
                if (x != 0) {
                    this.b.set(x, y, mast, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X));
                }
            }
        }

        /** Die Piratenflagge: ein schwarzes Banner mit weißem Totenkopf, zu den Seiten des Schiffs hin zu sehen. */
        private void flag(int x, int y, int z) {
            this.b.set(x, y, z, Blocks.BANNER.pick(DyeColor.BLACK).defaultBlockState().setValue(BannerBlock.ROTATION, 4));
            BlockPos pos = this.b.world(x, y, z);
            if (this.b.inside(pos) && this.b.level.getBlockEntity(pos) instanceof BannerBlockEntity banner) {
                var patterns = this.b.level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
                ItemStack stack = new ItemStack(Items.BANNER.pick(DyeColor.BLACK));
                stack.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers.Builder()
                        .add(patterns.getOrThrow(BannerPatterns.SKULL), DyeColor.WHITE).build());
                banner.applyComponentsFromItemStack(stack);
                banner.setChanged();
            }
        }

        /**
         * Die Segel: schwarze Wolle unter den Rahen (der untere Saum grau), in der Mitte vom Wind nach vorn gebläht; auf dem großen
         * Untersegel der weiße Totenkopf über gekreuzten Knochen.
         */
        private void sails() {
            this.sail(MAIN_MAST, 11, 7, 4);
            this.sail(MAIN_MAST, 18, 14, 3);
            this.sail(FORE_MAST, 9, 5, 3);
            this.sail(FORE_MAST, 15, 11, 2);
            String[] skull = {
                    "...WWW...",
                    "..WkWkW..",
                    "..WWWWW..",
                    "...WkW...",
                    ".W.....W."};
            for (int row = 0; row < skull.length; row++) {
                int y = 11 - row;
                for (int i = 0; i < 9; i++) {
                    char c = skull[row].charAt(i);
                    if (c == '.') {
                        continue;
                    }
                    int x = i - 4;
                    int z = MAIN_MAST + 1 + (bulge(x, y, 11, 7, 4) ? 1 : 0);
                    this.b.set(x, y, z, Kit.s(Blocks.WOOL.pick(c == 'W' ? DyeColor.WHITE : DyeColor.BLACK)));
                }
            }
        }

        /** Ein Segel unter der Rah: von {@code top} bis {@code low}, halbe Breite {@code reach}; die Mitte bläht sich nach vorn. */
        private void sail(int mast, int top, int low, int reach) {
            for (int y = low; y <= top; y++) {
                for (int x = -reach; x <= reach; x++) {
                    int z = mast + 1 + (bulge(x, y, top, low, reach) ? 1 : 0);
                    this.b.set(x, y, z, Kit.s(Blocks.WOOL.pick(y == low ? DyeColor.GRAY : DyeColor.BLACK)));
                }
            }
        }

        private static boolean bulge(int x, int y, int top, int low, int reach) {
            return y > low && y < top && Math.abs(x) < reach;
        }

        /** Die Ankerkette: aus der Klüse an der Bugseite schräg hinab ins Wasser. */
        private void anchor() {
            int x = half(14) + 1;
            for (int y = 1; y >= -8; y--) {
                BlockState chain = Kit.s(Blocks.IRON_CHAIN);
                this.b.set(x, y, 14 + (1 - y) / 3, y < 0 ? Kit.wet(chain) : chain);
            }
        }
    }
}
