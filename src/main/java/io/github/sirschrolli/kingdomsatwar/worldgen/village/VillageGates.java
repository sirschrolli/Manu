package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Die Tore an den Dorfeingängen (seit 1.0 Beta 17): ein Bogen über dem Weg mit dem Namen des Dorfs, Laternen und Blumen – im Fachwerkland ein
 * überdachtes Holztor auf Steinsockeln, im Norden zwei hohe Pfosten mit geschnitzten Enden, im Süden ein Bogen aus Sandstein mit bunten
 * Tüchern, im Moor ein Tor aus Pfählen, im Vampirdorf dunkler Stein mit Ketten und Seelenlaternen.
 */
final class VillageGates {
    private VillageGates() {}

    /** Setzt mit Koordinaten entlang des Tors: w quer zum Weg, h über dem Weg, d in Richtung des Wegs. */
    private record Frame(VillageBuilder b, BlockPos base, Direction dir) {
        void set(int w, int h, int d, BlockState state) {
            this.b.setWorld(this.at(w, h, d), state);
        }

        BlockPos at(int w, int h, int d) {
            return this.base.relative(this.dir.getClockWise(), w).relative(this.dir, d).above(h);
        }

        Direction.Axis across() {
            return this.dir.getClockWise().getAxis();
        }

        /** Setzt nur, wo Platz ist: Ein Blumenkübel soll kein Haus anknabbern. */
        void soft(int w, int h, int d, BlockState state) {
            BlockPos pos = this.at(w, h, d);
            if (this.b.inside(pos) && this.b.level.getBlockState(pos).canBeReplaced()) {
                this.b.setWorld(pos, state);
            }
        }
    }

    static void build(VillageBuilder b, VillagePalette p, String name, BlockPos base, Direction dir, long seed) {
        Frame f = new Frame(b, base, dir);
        // Platz schaffen und beiden Füßen festen Stand geben
        for (int w = -3; w <= 3; w++) {
            for (int d = -1; d <= 1; d++) {
                BlockPos foot = f.at(w, 0, d);
                if (Math.abs(w) >= 2) {
                    if (p.style == VillageStyle.STILT) {
                        if (Math.abs(w) == 2 && d == 0) {
                            b.setWorld(foot, p.trimPlanks());
                            VillageRoads.post(b, p, foot.getX(), foot.getY() - 1, foot.getZ());
                        }
                    } else {
                        VillageRoads.fillBelow(b, p, foot.getX(), foot.getY() - 1, foot.getZ(), 6);
                        BlockState turf = b.inside(foot) ? b.level.getBlockState(foot) : Blocks.AIR.defaultBlockState();
                        if (!VillageBuilder.isSolidGround(turf)) {
                            b.setWorld(foot, p.style == VillageStyle.CLAY ? Blocks.SAND.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
                        }
                    }
                }
                VillageRoads.clearAbove(b, foot.getX(), foot.getY(), foot.getZ(), 8);
            }
        }
        if (p.night) {
            dark(f, p);
        } else {
            switch (p.style) {
                case TIMBER -> timber(f, p);
                case NORDIC -> nordic(f, p, seed);
                case CLAY -> clay(f, p, seed);
                case STILT -> stilt(f, p);
            }
        }
        // das Schild am Querbalken, zu beiden Seiten lesbar
        for (Direction out : new Direction[] {dir, dir.getOpposite()}) {
            sign(b, p, name, f.at(0, 5, 0).relative(out), out);
        }
    }

    /** Ein Schild mit dem Namen des Dorfs bei {@code pos} an der Wand dahinter; {@code out}: wohin es schaut. */
    static void sign(VillageBuilder b, VillagePalette p, String name, BlockPos pos, Direction out) {
        if (!b.inside(pos)) {
            return;
        }
        Block board = p.night ? Blocks.DARK_OAK_WALL_SIGN : switch (p.style) {
            case TIMBER, NORDIC -> Blocks.SPRUCE_WALL_SIGN;
            case CLAY -> Blocks.ACACIA_WALL_SIGN;
            case STILT -> Blocks.DARK_OAK_WALL_SIGN;
        };
        b.setWorld(pos, board.defaultBlockState().setValue(WallSignBlock.FACING, out));
        if (b.level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            SignText.Mutable text = SignText.EMPTY.withColor(p.night ? DyeColor.RED : DyeColor.WHITE).withGlowingText(true).asMutable();
            text.setLine(1, Component.literal(name));
            sign.setText(text.asImmutable(), SignTextSlot.FRONT);
            sign.setWaxed(true);
        }
    }

    private static BlockState hanging(Block lantern) {
        return lantern.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    private static BlockState flowers(VillagePalette p, int i) {
        Block[] pots = switch (p.style) {
            case TIMBER -> new Block[] {Blocks.POTTED_RED_TULIP, Blocks.POTTED_OXEYE_DAISY, Blocks.POTTED_CORNFLOWER, Blocks.POTTED_POPPY};
            case NORDIC -> new Block[] {Blocks.POTTED_SPRUCE_SAPLING, Blocks.POTTED_FERN};
            case CLAY -> new Block[] {Blocks.POTTED_CACTUS, Blocks.POTTED_ACACIA_SAPLING};
            case STILT -> new Block[] {Blocks.POTTED_BLUE_ORCHID, Blocks.POTTED_FERN};
        };
        return pots[Math.floorMod(i, pots.length)].defaultBlockState();
    }

    /** Holztor auf Steinsockeln unter einem kleinen Ziegeldach. */
    private static void timber(Frame f, VillagePalette p) {
        for (int s = -1; s <= 1; s += 2) {
            f.set(2 * s, 1, 0, p.stone());
            for (int h = 2; h <= 4; h++) {
                f.set(2 * s, h, 0, p.beam(Direction.Axis.Y));
            }
            // Kopfbänder zur Mitte und nach außen
            Direction in = s < 0 ? f.dir().getClockWise() : f.dir().getCounterClockWise();
            f.set(s, 4, 0, Arch.stairs(p.trim.stairs(), in.getOpposite(), Half.TOP));
            f.set(3 * s, 4, 0, hanging(p.lantern));
            f.soft(3 * s, 1, 0, Blocks.BARREL.defaultBlockState());
            f.soft(3 * s, 2, 0, flowers(p, s));
        }
        for (int w = -3; w <= 3; w++) {
            f.set(w, 5, 0, p.beam(f.across()));
            f.set(w, 6, 0, p.roofBlock(p.roof));
            f.set(w, 6, 1, Arch.stairs(p.roof.stairs().get(), f.dir().getOpposite(), Half.BOTTOM));
            f.set(w, 6, -1, Arch.stairs(p.roof.stairs().get(), f.dir(), Half.BOTTOM));
            f.set(w, 7, 0, Arch.slab(p.roof.slab().get(), SlabType.BOTTOM));
        }
    }

    /** Zwei hohe Pfosten, ein durchgesteckter Balken mit aufgebogenen Enden, dazwischen eine Kette mit Laterne. */
    private static void nordic(Frame f, VillagePalette p, long seed) {
        for (int s = -1; s <= 1; s += 2) {
            Direction out = s < 0 ? f.dir().getCounterClockWise() : f.dir().getClockWise();
            f.set(2 * s, 1, 0, p.stone());
            for (int h = 2; h <= 7; h++) {
                f.set(2 * s, h, 0, h == 5 ? p.beam(f.across()) : p.post(Direction.Axis.Y));
            }
            f.set(2 * s, 8, 0, Arch.slab(p.trim.slab(), SlabType.BOTTOM));
            f.set(3 * s, 5, 0, p.beam(f.across()));
            f.set(4 * s, 5, 0, Arch.stairs(p.trim.stairs(), out, Half.TOP));
            f.set(4 * s, 6, 0, Arch.stairs(p.trim.stairs(), out.getOpposite(), Half.BOTTOM));
            f.set(3 * s, 4, 0, hanging(p.lantern));
            f.set(s, 4, 0, Arch.stairs(p.trim.stairs(), out, Half.TOP));
            Block cloth = (seed & 1) == 0 ? Blocks.WALL_BANNER.red() : Blocks.WALL_BANNER.blue();
            f.set(2 * s, 7, 1, banner(cloth, f.dir()));
            f.set(2 * s, 7, -1, banner(cloth, f.dir().getOpposite()));
        }
        for (int w = -1; w <= 1; w++) {
            f.set(w, 5, 0, p.beam(f.across()));
        }
    }

    private static BlockState banner(Block banner, Direction facing) {
        return banner.defaultBlockState().setValue(net.minecraft.world.level.block.WallBannerBlock.FACING, facing);
    }

    /** Ein gemauerter Bogen mit Zinnen, daran bunte Tücher. */
    private static void clay(Frame f, VillagePalette p, long seed) {
        Block[][] cloths = {{Blocks.WOOL.orange(), Blocks.WOOL.white()}, {Blocks.WOOL.cyan(), Blocks.WOOL.white()}, {Blocks.WOOL.red(), Blocks.WOOL.yellow()}};
        Block[] cloth = cloths[(int) Math.floorMod(seed, 3L)];
        for (int s = -1; s <= 1; s += 2) {
            Direction in = s < 0 ? f.dir().getClockWise() : f.dir().getCounterClockWise();
            for (int d = -1; d <= 1; d++) {
                f.set(3 * s, 1, d, p.stone());
            }
            for (int h = 1; h <= 5; h++) {
                f.set(2 * s, h, 0, h == 1 ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : p.stone());
                f.set(3 * s, h, 0, p.stone());
            }
            f.set(s, 4, 0, Arch.stairs(p.stoneStairs(), in.getOpposite(), Half.TOP));
            f.set(3 * s, 2, 1, flowers(p, s));
            f.set(3 * s, 2, -1, flowers(p, s + 1));
            f.set(3 * s, 6, 0, p.stone());
            f.set(3 * s, 7, 0, p.lantern.defaultBlockState());
        }
        for (int w = -2; w <= 2; w++) {
            f.set(w, 5, 0, Blocks.CUT_SANDSTONE.defaultBlockState());
            f.set(w, 6, 0, (w & 1) == 0 ? p.stone() : Arch.slab(p.stoneSlab(), SlabType.BOTTOM));
            // die Tücher hängen vorn und hinten über den Rand
            if (w != 0) {
                f.set(w, 5, 1, cloth[w & 1].defaultBlockState());
                f.set(w, 5, -1, cloth[w & 1].defaultBlockState());
            }
        }
    }

    /** Ein Tor aus Pfählen mit einem Schindeldach und Laternen an Ketten. */
    private static void stilt(Frame f, VillagePalette p) {
        for (int s = -1; s <= 1; s += 2) {
            for (int h = 1; h <= 4; h++) {
                f.set(2 * s, h, 0, p.post(Direction.Axis.Y));
            }
            Direction in = s < 0 ? f.dir().getClockWise() : f.dir().getCounterClockWise();
            f.set(s, 4, 0, Arch.stairs(p.trim.stairs(), in.getOpposite(), Half.TOP));
            f.set(3 * s, 4, 0, hanging(p.lantern));
        }
        for (int w = -3; w <= 3; w++) {
            f.set(w, 5, 0, p.post(f.across()));
            f.set(w, 6, 0, Arch.slab(p.roof.slab().get(), SlabType.BOTTOM));
        }
    }

    /** Der Eingang ins Vampirdorf: zwei dunkle Pfeiler, ein Balken, von dem Ketten und Seelenlaternen hängen. */
    private static void dark(Frame f, VillagePalette p) {
        for (int s = -1; s <= 1; s += 2) {
            for (int h = 1; h <= 5; h++) {
                f.set(2 * s, h, 0, h == 3 ? p.stoneAlt() : p.stone());
            }
            f.set(2 * s, 6, 0, p.stoneWall());
            f.set(2 * s, 7, 0, p.lantern.defaultBlockState());
            f.set(3 * s, 1, 0, p.stone());
            f.set(3 * s, 2, 0, p.stoneWall());
            Direction in = s < 0 ? f.dir().getClockWise() : f.dir().getCounterClockWise();
            f.set(s, 4, 0, Arch.stairs(p.stoneStairs(), in.getOpposite(), Half.TOP));
        }
        for (int w = -1; w <= 1; w++) {
            f.set(w, 5, 0, p.stone());
            f.set(w, 6, 0, w == 0 ? p.stoneWall() : Blocks.IRON_BARS.defaultBlockState());
        }
    }
}
