package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Die vier Bauweisen der Dünenruine ({@link DuneRuin}, seit 1.0 Beta 17 neu und bunt): die Säulenhalle mit der geflügelten Sonne, das
 * Lehmgehöft mit seinem Windturm, das Pylontor mit Obelisk und Sphingen, der Brunnenkiosk mit der halb eingestürzten grünen Kuppel über der
 * Zisterne. Nichts davon darf sich ersetzen lassen wie Gras oder Ranken – die Dünen decken nur Luft und Kraut zu.
 */
final class DuneRuinBuild {
    /** Eine Säule in voller Höhe (y = 1 bis 7 auf dem Sockel). */
    private static final int FULL = 7;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private final VillageBuilder b;
    private final Zier.Stoff mauer = Altreich.mauer(13);
    private final Zier.Stoff boden = Altreich.boden(14);
    private final Zier.Stoff lehm = Altreich.lehm(21);

    DuneRuinBuild(VillageBuilder b) {
        this.b = b;
    }

    // ---------------------------------------------------------------- Säulenhalle

    /** Die Säulenhalle: ein Sockel mit Stufen ringsum, ein Sonnenmosaik, zwei Reihen Säulen (manche gestürzt), hinten Altar und bemalte Wand. */
    void hall() {
        for (int x = -6; x <= 6; x++) {
            for (int z = -7; z <= 7; z++) {
                boolean edge = Math.abs(x) == 6 || Math.abs(z) == 7;
                if (edge && Math.abs(x) + Math.abs(z) > 4 && this.b.chance(x, 0, z, 0.1f)) {
                    continue;       // hier ist ein Kantenstein ausgebrochen
                }
                this.b.set(x, 0, z, edge ? Altreich.GESCHNITTEN : this.mosaic(x, z + 1));
            }
        }
        Zier.ring(this.b, -7, -8, 7, 8, 0, Blocks.SANDSTONE_STAIRS, Half.BOTTOM, (x, z) -> Math.abs(x) > 2 && this.b.chance(x, 3, z, 0.2f));
        // die beiden Säulenreihen: was steht, was fiel, darüber Balken, wo zwei Nachbarn noch stehen
        int[] zs = {-6, -3, 0, 3, 6};
        for (int side : new int[] {-5, 5}) {
            int[] height = new int[zs.length];
            boolean pair = false;
            for (int i = 0; i < zs.length; i++) {
                height[i] = this.b.noise(side, 40 + i, 3) < 0.45f ? FULL : 2 + (int) (this.b.noise(side, 50 + i, 5) * 3.5f);
                pair |= i > 0 && height[i] == FULL && height[i - 1] == FULL;
            }
            if (!pair) {
                int i = side < 0 ? 1 : 2;
                height[i] = FULL;
                height[i + 1] = FULL;
            }
            for (int i = 0; i < zs.length; i++) {
                Altreich.saeule(this.b, side, 1, zs[i], height[i], height[i] == FULL, i % 2 == 0 ? Altreich.ROT : Altreich.TUERKIS);
                if (height[i] < FULL - 1) {
                    this.fallen(side, zs[i], Integer.signum(side), FULL - height[i]);
                }
            }
            for (int i = 0; i + 1 < zs.length; i++) {
                if (height[i] == FULL && height[i + 1] == FULL && this.b.noise(side, 60 + i, 7) < 0.85f) {
                    Altreich.balken(this.b, side, FULL + 1, zs[i], Direction.SOUTH, zs[i + 1] - zs[i] + 1, side < 0 ? Direction.WEST : Direction.EAST);
                }
            }
        }
        this.sunWall();
        // eine Stufe, der Altar mit Kerzen, daneben die Truhe; links und rechts Feuerschalen, längst kalt
        for (int x = -2; x <= 2; x++) {
            for (int z = 4; z <= 6; z++) {
                this.b.set(x, 1, z, VillageBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
            }
        }
        this.b.set(0, 1, 5, Altreich.SCHRIFT);
        this.b.set(-1, 1, 5, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.EAST, Half.BOTTOM));
        this.b.set(1, 1, 5, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.WEST, Half.BOTTOM));
        Kit.candles(this.b, 0, 2, 5, Blocks.CANDLE, 3, false);
        Kit.chest(this.b, 2, 1, 5, Direction.NORTH, ModLootTables.SITE_DUNE_RUIN);
        for (int x : new int[] {-3, 3}) {
            this.b.set(x, 1, 3, Altreich.GESCHNITTEN);
            this.b.set(x, 2, 3, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        }
        this.pot(-2, 1, 5);
        this.pot(-4, 1, -5);
        this.pot(4, 1, -1);
        this.skull(-3, 1, 1);
        this.bone(2, 1, -5, Direction.Axis.X);
        Altreich.truemmer(this.b, 7, -7, 3, 0.2f, 1);
        Altreich.truemmer(this.b, -8, 3, 2, 0.2f, 2);
    }

    /** Der Boden der Halle: Platten, in der Mitte (um z = 0) ein Sonnenmosaik, davor ein bemalter Läufer bis zur Freitreppe. */
    private BlockState mosaic(int x, int z) {
        double d = Math.sqrt(x * x + z * z);
        if (this.b.chance(x, 7, z, 0.12f)) {
            return Altreich.GLATT;
        }
        if (d < 0.6) {
            return Altreich.GELB;
        }
        if (d < 1.7) {
            return Altreich.OCKER;
        }
        if (d < 2.6) {
            return (x + z) % 2 == 0 ? Altreich.TUERKIS : Altreich.SCHRIFT;
        }
        if (d < 3.4) {
            return Altreich.GESCHNITTEN;
        }
        if (Math.abs(x) == 1 && z < 0) {
            return z % 2 == 0 ? Altreich.ROT : Altreich.GESCHNITTEN;
        }
        return this.boden.at(this.b, x, 0, z);
    }

    /** Die Rückwand: eine blinde Tür, darüber breitet die geflügelte Sonne ihre Schwingen aus; nach Osten hin ist die Wand eingestürzt. */
    private void sunWall() {
        for (int x = -4; x <= 4; x++) {
            int h = x <= 1 ? 8 : Math.max(2, 10 - 2 * x + (this.b.chance(x, 8, 7, 0.5f) ? 1 : 0));
            int ax = Math.abs(x);
            for (int y = 1; y <= h; y++) {
                BlockState state = this.mauer.at(this.b, x, y, 7);
                if (y == 1) {
                    state = ax % 2 == 0 ? Altreich.SCHRIFT : Altreich.GESCHNITTEN;
                } else if (y <= 4 && ax <= 1) {
                    state = ax == 0 && y < 4 ? Altreich.ROT : Altreich.SCHRIFT;
                } else if (y >= 5 && y <= 7) {
                    BlockState bild = Altreich.sonne(x, y - 6, Altreich.GELB);
                    state = bild != null ? bild : state;
                } else if (y == 8) {
                    state = Altreich.GLATT;
                }
                this.b.set(x, y, 7, state);
            }
            if (x <= 1) {
                this.b.set(x, 8, 6, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.SOUTH, Half.TOP));
                this.b.set(x, 9, 7, VillageBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
            } else {
                this.b.set(x, h + 1, 7, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, Direction.WEST, Half.BOTTOM));
            }
        }
    }

    /** Was von einer Säule fiel: Trommeln in einer Reihe nach außen, am Ende das Kapitell (auf dem Sockel oder im Sand). */
    private void fallen(int x, int z, int dir, int length) {
        int n = Math.max(2, Math.min(3, length));
        for (int k = 2; k <= n + 2; k++) {
            int fx = x + dir * k;
            int y = Kit.groundAt(this.b, fx, z, 5);       // jenseits des ebenen Platzes liegt sie auf dem Hang
            if (y != Integer.MIN_VALUE) {
                this.b.set(fx, y, z, k == n + 2 ? VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, dir > 0 ? Direction.WEST : Direction.EAST, Half.BOTTOM)
                        : k == n + 1 ? Altreich.SCHRIFT : k == n ? Altreich.ROT : Altreich.GESCHNITTEN);
            }
        }
    }

    // ---------------------------------------------------------------- Gehöft

    /**
     * Das Gehöft aus verputztem Lehm: Hofmauer mit Tor, hinten zwei Kammern unter Balken (eine noch gedeckt, die andere eingestürzt), über dem
     * Herd ein Windturm; im Hof eine Palme, ein Sonnensegel über der Tür und ein Ziehbrunnen.
     */
    void farmstead() {
        int x0 = -7;
        int x1 = 7;
        int z0 = -6;
        int z1 = 6;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean outer = x == x0 || x == x1 || z == z0 || z == z1;
                boolean inner = z == 1 || x == 0 && z > 1;
                if (!outer && !inner || z == z0 && Math.abs(x) <= 1) {
                    continue;
                }
                boolean doorway = z == 1 && Math.abs(x) == 4;
                int height = outer && z < 1 ? 3 : 4;
                for (int y = doorway ? 2 : 0; y < height; y++) {
                    // unten eine Lage Sandstein gegen den Flugsand, darüber Lehm
                    this.b.set(x, y, z, (y == 0 ? this.mauer : this.lehm).at(this.b, x, y, z));
                }
            }
        }
        // die Hofmauer bröckelt; das Haus hält sich besser
        Kit.crumble(this.b, x0, z0, x1, 0, 1, 2, 0.75f);
        // das Tor: zwei Pfeiler, darüber ein Balken, von dem nur noch die Hälfte liegt
        for (int x : new int[] {-2, 2}) {
            for (int y = 0; y <= 3; y++) {
                this.b.set(x, y, z0, y == 0 ? Altreich.SCHRIFT : this.lehm.at(this.b, x, y, z0));
            }
            this.b.set(x, 4, z0, VillageBuilder.slab(ModBlocks.CLAY_PLASTER.slab().get(), SlabType.BOTTOM));
        }
        for (int x = -3; x <= 0; x++) {
            Altreich.balkenkopf(this.b, x, 3, z0, Direction.Axis.X);
        }
        // Fenster zum Hof: Holzgitter
        for (int x : new int[] {-2, 2, 6}) {
            this.b.set(x, 1, 1, Kit.s(Blocks.OAK_FENCE));
        }
        // die Kammern: Boden aus Platten (ausgetreten, hier und da Sand)
        for (int x = x0 + 1; x <= x1 - 1; x++) {
            for (int z = 2; z <= z1 - 1; z++) {
                if (x != 0 && !this.b.chance(x, -1, z, 0.2f)) {
                    this.b.set(x, -1, z, this.boden.at(this.b, x, -1, z));
                }
            }
        }
        this.beams();
        this.windTower();
        // westliche Kammer: die Truhe, Krüge, ein Tisch, ein Teppich, ein Schädel
        Kit.chest(this.b, -6, 0, 5, Direction.EAST, ModLootTables.SITE_DUNE_RUIN);
        this.pot(-6, 0, 2);
        this.pot(-2, 0, 5);
        this.pot(-1, 0, 5);
        this.b.set(-3, 0, 3, VillageBuilder.slab(Blocks.OAK_SLAB, SlabType.TOP));
        Kit.candles(this.b, -3, 1, 3, Blocks.CANDLE, 2, false);
        this.skull(-5, 0, 3);
        for (int z = 3; z <= 4; z++) {
            this.b.set(-4, 0, z, Kit.s(Blocks.CARPET.pick(DyeColor.RED)));
        }
        // östliche Kammer: die kalte Feuerstelle unter dem Windturm, ein Knochen, ein Krug, ein herabgestürzter Balken
        this.b.set(5, 0, 5, Altreich.GESCHNITTEN);
        this.b.set(4, 0, 5, VillageBuilder.slab(Blocks.SANDSTONE_SLAB, SlabType.BOTTOM));
        this.b.set(6, 0, 5, VillageBuilder.slab(Blocks.SANDSTONE_SLAB, SlabType.BOTTOM));
        this.b.set(5, 0, 4, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        this.bone(2, 0, 3, Direction.Axis.Z);
        this.pot(6, 0, 2);
        for (int x = 1; x <= 2; x++) {
            Altreich.balkenkopf(this.b, x, 0, 5, Direction.Axis.X);
        }
        this.courtyard();
    }

    /** Deckenbalken, deren Köpfe vorn und hinten aus der Wand ragen; im Westen liegt das Dach noch darauf, mit Brüstung und Eckzinnen. */
    private void beams() {
        for (int x : new int[] {-6, -4, -2, 2, 5}) {
            for (int z = 0; z <= 7; z++) {
                Altreich.balkenkopf(this.b, x, 3, z, Direction.Axis.Z);
            }
        }
        for (int x = -7; x <= 0; x++) {
            for (int z = 1; z <= 6; z++) {
                boolean rand = x == -7 || x == 0 || z == 1 || z == 6;
                boolean loch = x <= -5 && z >= 5 || !rand && this.b.chance(x, 4, z, 0.16f);
                if (rand) {
                    Zier.set(this.b, x, 4, z, this.lehm);
                    if ((x == -7 || x == 0) && (z == 1 || z == 6) || this.b.chance(x, 5, z, 0.2f)) {
                        this.b.set(x, 5, z, VillageBuilder.slab(ModBlocks.CLAY_PLASTER.slab().get(), SlabType.BOTTOM));
                    }
                } else if (!loch) {
                    this.b.set(x, 4, z, VillageBuilder.slab(Blocks.MUD_BRICK_SLAB, SlabType.BOTTOM));
                }
            }
        }
    }

    /** Der Windturm: hohe Schlitze nach allen Seiten fangen den Wind; Balkenköpfe ragen heraus, oben ein flacher Hut. */
    private void windTower() {
        for (int x = 1; x <= 7; x++) {
            Altreich.balkenkopf(this.b, x, 3, 4, Direction.Axis.X);
        }
        for (int y = 3; y <= 9; y++) {
            for (int x = 5; x <= 7; x++) {
                for (int z = 4; z <= 6; z++) {
                    boolean mitte = x == 6 && z == 5;
                    boolean ecke = x != 6 && z != 5;
                    if (y == 3 && z == 4) {
                        continue;
                    }
                    if (mitte) {
                        this.b.set(x, y, z, AIR);
                    } else if (!ecke && (y == 6 || y == 7)) {
                        this.b.set(x, y, z, Kit.s(y == 6 ? Blocks.OAK_FENCE : Blocks.AIR));
                    } else {
                        Zier.set(this.b, x, y, z, this.lehm);
                    }
                }
            }
        }
        for (int y : new int[] {5, 8}) {
            Altreich.balkenkopf(this.b, 4, y, 5, Direction.Axis.X);
            Altreich.balkenkopf(this.b, 8, y, 5, Direction.Axis.X);
            Altreich.balkenkopf(this.b, 6, y, 3, Direction.Axis.Z);
            Altreich.balkenkopf(this.b, 6, y, 7, Direction.Axis.Z);
        }
        Zier.ring(this.b, 4, 3, 8, 7, 9, ModBlocks.CLAY_PLASTER.stairs().get(), Half.TOP, null);
        for (int x = 5; x <= 7; x++) {
            for (int z = 4; z <= 6; z++) {
                this.b.set(x, 10, z, VillageBuilder.slab(ModBlocks.CLAY_PLASTER.slab().get(), SlabType.BOTTOM));
            }
        }
    }

    /** Im Hof: die Palme, ein zerschlissenes Sonnensegel, der Ziehbrunnen (tief unten Wasser), ein verdorrtes Beet. */
    private void courtyard() {
        Kit.palm(this.b, -4, 0, -3, Direction.EAST, 7);
        for (int x = -6; x <= -2; x++) {
            for (int z = -1; z <= 0; z++) {
                if (z == 0 || !this.b.chance(x, 9, z, 0.3f)) {
                    this.b.set(x, 2, z, VillageBuilder.slab(Blocks.WOOL_SLAB.pick(x % 2 == 0 ? DyeColor.ORANGE : DyeColor.WHITE), SlabType.TOP));
                }
            }
        }
        for (int x : new int[] {-6, -2}) {
            this.b.set(x, 0, -1, Kit.s(Blocks.OAK_FENCE));
            this.b.set(x, 1, -1, Kit.s(Blocks.OAK_FENCE));
            this.b.set(x, 2, -1, VillageBuilder.slab(Blocks.WOOL_SLAB.pick(DyeColor.ORANGE), SlabType.TOP));
        }
        for (int x = 2; x <= 4; x++) {
            for (int z = -4; z <= -2; z++) {
                this.b.set(x, 0, z, x == 3 && z == -3 ? Blocks.IRON_BARS.defaultBlockState() : (x + z) % 2 == 0 ? Altreich.SCHRIFT : Altreich.GESCHNITTEN);
            }
        }
        for (int y = -5; y <= -1; y++) {
            this.b.set(3, y, -3, y == -5 ? Blocks.WATER.defaultBlockState() : AIR);
        }
        this.b.set(3, -6, -3, Altreich.GLATT);
        // das Gestell mit Rolle und Kette
        for (int x : new int[] {2, 4}) {
            for (int y = 1; y <= 3; y++) {
                this.b.set(x, y, -3, Kit.s(Blocks.OAK_FENCE));
            }
        }
        for (int x = 2; x <= 4; x++) {
            Altreich.balkenkopf(this.b, x, 4, -3, Direction.Axis.X);
        }
        this.b.set(3, 3, -3, Kit.s(Blocks.IRON_CHAIN));
        this.b.set(3, 2, -3, Kit.s(Blocks.IRON_CHAIN));
        this.b.set(5, 0, -1, Blocks.CAULDRON.defaultBlockState());
        for (int z = -5; z <= -3; z++) {
            this.b.set(-6, -1, z, Kit.s(Blocks.COARSE_DIRT));
            this.b.set(-6, 0, z, Kit.s(Blocks.DEAD_BUSH));
        }
    }

    // ---------------------------------------------------------------- Obelisk

    /** Das Pylontor mit der geflügelten Sonne (halb eingestürzt), davor Sphingen und eine Fahne am Weg, dahinter der Obelisk und ein Schrein. */
    void obelisk() {
        // der Prozessionsweg von Norden: Platten, an den Rändern Schriftsteine, halb im Sand
        for (int z = -10; z <= 2; z++) {
            for (int x = -1; x <= 1; x++) {
                if (!this.b.chance(x, -1, z, 0.18f)) {
                    this.b.set(x, -1, z, x == 0 ? this.boden.at(this.b, x, -1, z) : z % 3 == 0 ? Altreich.OCKER : Altreich.GESCHNITTEN);
                }
            }
        }
        this.pylons();
        Altreich.sphinx(this.b, -5, -10, this.mauer);
        Altreich.sphinx(this.b, 3, -10, this.mauer);
        // der Obelisk: ein Sockel aus zwei Lagen, der Schaft mit farbigen Bändern, die Spitze wie vergoldet
        int oz = 4;
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean rand = Math.abs(x) == 2 || Math.abs(z) == 2;
                if (!rand) {
                    this.b.set(x, 0, oz + z, Altreich.GLATT);
                    this.b.set(x, 1, oz + z, Math.abs(x) == 1 && Math.abs(z) == 1 ? Altreich.SCHRIFT : Altreich.TUERKIS);
                }
            }
        }
        Zier.ring(this.b, -2, oz - 2, 2, oz + 2, 0, Blocks.SANDSTONE_STAIRS, Half.BOTTOM, (x, z) -> this.b.chance(x, 6, z, 0.12f));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            this.b.set(d.getStepX(), 2, oz + d.getStepZ(), VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, d.getOpposite(), Half.BOTTOM));
        }
        for (int y = 2; y < DuneRuin.TOP; y++) {
            this.b.set(0, y, oz, y == 4 || y == 8 ? Altreich.SCHRIFT : y == 6 ? Altreich.OCKER : Altreich.GESCHNITTEN);
        }
        this.b.set(0, DuneRuin.TOP, oz, Altreich.GELB);
        // sein Zwilling ist gestürzt: Er liegt in drei Stücken im Sand
        for (int x = 3; x <= 8; x++) {
            if (x != 5) {
                this.b.set(x, 0, oz + 2, x == 8 ? Altreich.GELB : x == 6 ? Altreich.SCHRIFT : Altreich.GESCHNITTEN);
            }
        }
        this.b.set(5, 0, oz + 1, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, Direction.EAST, Half.BOTTOM));
        // der kleine Schrein dahinter mit der Truhe: Wände, Hohlkehle, flaches Dach
        for (int y = 0; y <= 2; y++) {
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, y, 9, y == 2 ? Altreich.band(this.b, x + 1, x, y, 9, 0.0f) : Altreich.GESCHNITTEN);
            }
            this.b.set(-1, y, 8, y == 2 ? Altreich.OCKER : Altreich.GESCHNITTEN);
            this.b.set(1, y, 8, y == 2 ? Altreich.OCKER : Altreich.GESCHNITTEN);
        }
        this.b.set(0, 2, 8, Altreich.GELB);
        for (int x = -1; x <= 1; x++) {
            this.b.set(x, 3, 9, VillageBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
            this.b.set(x, 3, 8, VillageBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
            this.b.set(x, 2, 7, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.SOUTH, Half.TOP));
        }
        Kit.chest(this.b, 0, 0, 8, Direction.NORTH, ModLootTables.SITE_DUNE_RUIN);
        this.pot(-3, 0, 2);
        this.pot(3, 0, 3);
        this.pot(-2, 0, 8);
        this.skull(2, 0, 1);
        this.bone(-4, 0, 6, Direction.Axis.X);
        Altreich.truemmer(this.b, 6, -6, 3, 0.3f, 3);
        Altreich.truemmer(this.b, -6, 5, 3, 0.12f, 4);
    }

    /**
     * Die beiden Türme des Tors: unten ausgestellt, nach oben schmaler, vorn bemalte Felder, oben ein buntes Band und die Hohlkehle; dazwischen
     * der Sturz mit der Sonnenscheibe. Der östliche Turm ist halb eingestürzt.
     */
    private void pylons() {
        for (int side : new int[] {-1, 1}) {
            for (int y = 0; y <= 7; y++) {
                int outer = y <= 1 ? 6 : 5;
                for (int ax = 2; ax <= outer; ax++) {
                    for (int z = y <= 1 ? -4 : -3; z <= -1; z++) {
                        BlockState state = this.mauer.at(this.b, side * ax, y, z);
                        boolean front = z == -3 && y >= 2;
                        if (y == 6) {
                            state = Altreich.band(this.b, ax + z + 8, side * ax, y, z, 0.12f);
                        } else if (y == 7) {
                            state = Altreich.GLATT;
                        } else if (front && y <= 4 && ax >= 3 && ax <= 4) {
                            state = y == 4 ? Altreich.GELB : ax == 3 ? Altreich.TUERKIS : Altreich.ROT;
                        }
                        this.b.set(side * ax, y, z, state);
                    }
                }
                if (y == 0) {
                    this.b.set(side * 7, 0, -3, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, side < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM));
                }
            }
            // die Schräge vom ausgestellten Fuß zum Schaft
            for (int ax = 2; ax <= 5; ax++) {
                this.b.set(side * ax, 2, -4, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, Direction.SOUTH, Half.BOTTOM));
                this.b.set(side * ax, 7, -4, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.SOUTH, Half.TOP));
                this.b.set(side * ax, 7, 0, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.NORTH, Half.TOP));
            }
            for (int z = -4; z <= -1; z++) {
                Direction in = side < 0 ? Direction.EAST : Direction.WEST;
                this.b.set(side * 6, 2, z, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, in, Half.BOTTOM));
                if (z > -4) {
                    this.b.set(side * 6, 7, z, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, in, Half.TOP));
                }
            }
        }
        // der Sturz über dem Tor, vorn die Sonnenscheibe
        for (int x = -1; x <= 1; x++) {
            for (int z = -3; z <= -1; z++) {
                this.b.set(x, 5, z, z == -3 ? x == 0 ? Altreich.GELB : Altreich.TUERKIS : Altreich.GESCHNITTEN);
                this.b.set(x, 6, z, z == -3 ? x == 0 ? Altreich.GELB : Altreich.ROT : Altreich.GESCHNITTEN);
                this.b.set(x, 7, z, Altreich.GLATT);
            }
            this.b.set(x, 7, -4, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.SOUTH, Half.TOP));
        }
        // eingestürzt: der Osten des Turms bröckelt, ein Stück des Sturzes liegt vor dem Tor im Sand
        Kit.crumble(this.b, 3, -4, 7, 0, 3, 7, 0.95f);
        Kit.crumble(this.b, 2, -4, 2, 0, 5, 7, 0.8f);
        for (int z = -4; z <= 0; z++) {
            for (int y = 5; y <= 7; y++) {
                this.b.set(1, y, z, AIR);
            }
        }
        this.b.set(1, 0, -6, Altreich.GELB);
        this.b.set(2, 0, -5, Altreich.TUERKIS);
        this.b.set(1, 0, -5, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.EAST, Half.TOP));
        // am stehenden Turm noch ein Fahnenmast, am anderen nur der Stumpf
        for (int y = 0; y <= 9; y++) {
            this.b.set(-4, y, -5, Kit.s(Blocks.ACACIA_FENCE));
        }
        this.b.set(-4, 10, -5, Blocks.BANNER.pick(DyeColor.ORANGE).defaultBlockState());
        this.b.set(4, 0, -5, Kit.s(Blocks.ACACIA_FENCE));
        this.b.set(4, 1, -5, Kit.s(Blocks.ACACIA_FENCE));
    }

    // ---------------------------------------------------------------- Zisterne

    /** Ein Brunnenkiosk mit grüner Kuppel (halb eingestürzt) in einem Geviert aus Säulen; eine Treppe führt hinab in die gewölbte Zisterne. */
    void cistern() {
        this.vault();
        // oben: der Brunnenkopf aus Platten, das Gitter über dem Schacht
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean rand = Math.abs(x) == 2 || Math.abs(z) == 2;
                if (rand) {
                    this.b.set(x, -1, z, (x + z) % 2 == 0 ? Altreich.TUERKIS : Altreich.GLATT);
                } else {
                    this.b.set(x, 0, z, x == 0 && z == 0 ? Blocks.IRON_BARS.defaultBlockState() : x == 0 || z == 0 ? Altreich.SCHRIFT : Altreich.GLATT);
                }
            }
        }
        this.kiosk();
        // das Geviert: Säulen ringsum, im Norden stehen noch zwei mit Balken; dazwischen niedrige Mäuerchen (offen zur Treppe)
        int[][] pillars = {{-7, -7, 5}, {-2, -7, 5}, {3, -7, 2}, {7, -7, 1}, {-7, -2, 3}, {-7, 3, 1}, {-7, 7, 4}, {7, -2, 2}, {7, 3, 4}, {7, 7, 2}, {-4, 7, 2}, {4, 7, 3}};
        for (int[] p : pillars) {
            Altreich.saeule(this.b, p[0], 0, p[1], p[2], p[2] == 5, p[0] == -2 ? Altreich.TUERKIS : Altreich.ROT);
        }
        Altreich.balken(this.b, -7, 5, -7, Direction.EAST, 6, Direction.NORTH);
        for (int t = -6; t <= 6; t++) {
            for (int[] p : new int[][] {{t, -7}, {-7, t}, {7, t}}) {
                if (this.b.get(p[0], 0, p[1]).isAir() && this.b.chance(p[0], 0, p[1], 0.55f)) {
                    this.b.set(p[0], 0, p[1], Kit.s(Blocks.SANDSTONE_WALL));
                }
            }
        }
        for (int x : new int[] {3, 5}) {
            this.b.set(x, 0, -9, x == 3 ? Altreich.ROT : Altreich.GESCHNITTEN);
        }
        Kit.palm(this.b, 8, 0, 0, Direction.SOUTH, 6);
        Altreich.truemmer(this.b, 4, 3, 2, 0.35f, 5);
        Altreich.truemmer(this.b, 5, -8, 2, 0.3f, 6);
    }

    /** Der Kiosk über dem Brunnen: acht Säulen, ein bemalter Ring, darauf die Kuppel aus grün angelaufenem Kupfer; der Südosten ist eingestürzt. */
    private void kiosk() {
        java.util.function.BiPredicate<Integer, Integer> gone = (x, z) -> x > 0 && z > 0 && x + z >= 2;
        for (int[] c : new int[][] {{3, 1}, {3, -1}, {-3, 1}, {-3, -1}, {1, 3}, {-1, 3}, {1, -3}, {-1, -3}}) {
            boolean fallen = gone.test(c[0], c[1]);
            int h = fallen ? 1 + (c[0] == 3 ? 1 : 0) : 4;
            for (int y = 0; y < h; y++) {
                this.b.set(c[0], y, c[1], y == 0 ? Altreich.SCHRIFT : y == 3 ? Altreich.GLATT : Altreich.GESCHNITTEN);
            }
        }
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > 2.4 && d <= 3.7 && !gone.test(x, z)) {
                    this.b.set(x, 4, z, Altreich.band(this.b, x + z + 8, x, 4, z, 0.0f));
                } else if (d > 3.7 && d <= 4.5 && !gone.test(x, z)) {
                    this.b.set(x, 4, z, VillageBuilder.ringStair(Blocks.SMOOTH_SANDSTONE_STAIRS, Half.TOP, x, z, 4.5));
                }
            }
        }
        Block tiles = Blocks.CUT_COPPER.waxed().oxidized();
        int top = Zier.kuppel(this.b, 0, 5, 0, 3.6, 4, Zier.mischung(27, tiles, Zier.teil(Blocks.CUT_COPPER.waxed().weathered(), 0.2f)),
                Blocks.CUT_COPPER_STAIRS.waxed().oxidized(), gone);
        this.b.set(0, top + 1, 0, Kit.s(Blocks.CHISELED_COPPER.waxed().unaffected()));
        this.b.set(0, top + 2, 0, Kit.s(Blocks.LIGHTNING_ROD.waxed().unaffected()));
        // was von der Kuppel herunterkam
        this.b.set(3, 0, 3, VillageBuilder.stairs(Blocks.CUT_COPPER_STAIRS.waxed().oxidized(), Direction.EAST, Half.TOP));
        this.b.set(4, 0, 2, Kit.s(tiles));
        this.b.set(2, 0, 2, VillageBuilder.slab(Blocks.CUT_COPPER_SLAB.waxed().oxidized(), SlabType.BOTTOM));
    }

    /** Die Kammer unter dem Platz: frei von y = -6 bis -3, bemaltes Band an den Wänden, zwei Pfeiler mit Kapitell, ein Kegel aus hereingerieseltem Sand. */
    private void vault() {
        for (int x = -5; x <= 5; x++) {
            for (int z = -4; z <= 4; z++) {
                for (int y = -7; y <= -2; y++) {
                    boolean shell = Math.abs(x) == 5 || Math.abs(z) == 4 || y == -7 || y == -2;
                    this.b.set(x, y, z, !shell ? AIR : y == -7 ? this.boden.at(this.b, x, y, z) : y == -2 ? Altreich.GLATT
                            : y == -4 ? Altreich.band(this.b, Math.abs(x) == 5 ? z + 8 : x + 8, x, y, z, 0.2f) : this.mauer.at(this.b, x, y, z));
                }
            }
        }
        for (int x : new int[] {-2, 2}) {
            Altreich.saeule(this.b, x, -6, 0, 4, true, x < 0 ? Altreich.ROT : Altreich.TUERKIS);
        }
        // der Schacht unter dem Gitter, darunter der Sand
        this.b.set(0, -2, 0, AIR);
        this.b.set(0, -1, 0, AIR);
        this.b.set(0, -6, 0, Kit.s(Blocks.SAND));
        this.b.set(0, -5, 0, Kit.s(Blocks.SAND));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            this.b.set(d.getStepX(), -6, d.getStepZ(), Kit.s(Blocks.SAND));
        }
        // die Treppe von Süden hinab (drei breit), mit Wänden zu beiden Seiten und einer niedrigen Brüstung oben
        for (int x = -1; x <= 1; x++) {
            // (seit 1.0 Beta 17 liegt die oberste Stufe bündig mit dem Sand – vorher musste man über die Kante springen)
            for (int k = -1; k <= 4; k++) {
                int z = 9 - k;
                int y = -2 - k;
                this.b.set(x, y, z, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, Direction.SOUTH, Half.BOTTOM));
                for (int h = 1; h <= 3; h++) {
                    if (y + h <= -1) {
                        this.b.set(x, y + h, z, AIR);
                    }
                }
            }
            for (int y = -6; y <= -4; y++) {
                this.b.set(x, y, 4, AIR);
            }
        }
        for (int side : new int[] {-2, 2}) {
            for (int z = 4; z <= 9; z++) {
                for (int y = -6; y <= -1; y++) {
                    this.b.set(side, y, z, this.mauer.at(this.b, side, y, z));
                }
            }
            for (int z = 5; z <= 9; z++) {
                this.b.set(side, 0, z, z == 9 ? Altreich.SCHRIFT : Kit.s(Blocks.SANDSTONE_WALL));
            }
        }
        // unten: die Truhe, Krüge, Gebeine, Spinnweben – und zwei Kerzen, die jemand brennen ließ
        Kit.chest(this.b, -4, -6, 0, Direction.EAST, ModLootTables.SITE_DUNE_RUIN);
        this.pot(4, -6, -2);
        this.pot(4, -6, 2);
        this.pot(-4, -6, -3);
        Kit.candles(this.b, -4, -6, 1, Blocks.CANDLE, 3, true);
        Kit.candles(this.b, 4, -6, 0, Blocks.CANDLE, 2, true);
        this.skull(3, -6, -3);
        this.bone(-3, -6, 3, Direction.Axis.X);
        Kit.cobwebs(this.b, -4, -6, -3, 4, -3, 3, 0.04f);
    }

    // ---------------------------------------------------------------- Kleinigkeiten

    /** Ein Krug (manchmal mit ein paar Goldkrümeln). */
    private void pot(int x, int y, int z) {
        Direction facing = Direction.from2DDataValue((int) (this.b.noise(x, y + 11, z) * 4.0f));
        this.b.chest(x, y, z, Blocks.DECORATED_POT.defaultBlockState().setValue(DecoratedPotBlock.HORIZONTAL_FACING, facing),
                ModLootTables.SITE_DUNE_RUIN_POT);
    }

    private void skull(int x, int y, int z) {
        this.b.set(x, y, z, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, (int) (this.b.noise(x, y + 13, z) * 16.0f)));
    }

    private void bone(int x, int y, int z, Direction.Axis axis) {
        this.b.set(x, y, z, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
    }
}
