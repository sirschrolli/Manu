package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Vergessene Gewölbe (seit 2.0): das verschüttete Verlies einer Burg, die längst verschwunden ist – tief unter der Erde.
 * Eine Treppe, die oben im Geröll endet, führt hinab in den Wachgang; von dort öffnet sich die Halle mit ihren Pfeilern und
 * dem steinernen Sarg des Burgherrn, rechts und links die Zellen hinter rostigen Gittern (in manchen liegt noch, wer nie
 * herauskam). Hinter dem Sarg wacht ein Spawner. Im Norden versperrt eine brüchige Wand die Schatzkammer – wer sie einschlägt,
 * findet, was der Burgherr nicht mitnehmen konnte.
 *
 * <p>Eigene Koordinaten: Mitte der Halle bei (0, 0, 0); y = 0 ist der Boden (man steht auf y = 1); vorn (+z) der Wachgang und
 * die Treppe, hinten (−z) die Schatzkammer.
 */
final class ForgottenVault {
    /** Die Halle: x −6..6, z −7..7, Decke auf H. */
    static final int HW = 6;
    static final int HD = 7;
    static final int H = 6;
    /** Die Schatzkammer hinter der brüchigen Wand (z −9..−14). */
    static final int TREASURY = -9;
    static final BlockPos HOARD = new BlockPos(0, 1, -13);
    static final BlockPos SPAWNER = new BlockPos(0, 1, -5);

    private ForgottenVault() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.FORGOTTEN_VAULT, "vergessenes_gewoelbe", "Forgotten Vault", "Vergessenes Gewölbe", 3,
                Wonders.Ground.ROCK, true, ForgottenVault::plan, ForgottenVault::build, origin -> piece(origin, Rotation.NONE, 0xF0A7L),
                new double[][] {Wonders.view(0.5, 2, 6.5, 0.5, 1.5, -4), Wonders.view(4.5, 2, 3.5, -4, 1, -2), Wonders.view(9.5, 2, 2.5, 9.5, 1, -3),
                        Wonders.view(0.5, 2, -10.5, 0.5, 1, -13.5)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = DeepLair.origin(context, terrain, seed, -24, 40, 16, H + 22);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.FORGOTTEN_VAULT, 0, origin, rotation, seed, new int[0],
                SitePiece.box(origin, rotation, -HW - 8, -2, TREASURY - 8, HW + 8, H + 14, HD + 16));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Vault(b).build();
    }

    private static final class Vault {
        private final VillageBuilder b;

        Vault(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.hall();
            this.pillars();
            this.cells(1);
            this.cells(-1);
            this.tomb();
            this.treasury();
            this.passage();
            this.decay();
            this.dwellers();
        }

        private BlockState wall(int x, int y, int z) {
            return Kit.weathered(this.b, x, y, z, Kit.s(Blocks.STONE_BRICKS), Kit.s(Blocks.MOSSY_STONE_BRICKS), 0.25f,
                    Kit.s(Blocks.CRACKED_STONE_BRICKS), 0.22f);
        }

        private BlockState floor(int x, int z) {
            return this.b.chance(x, 1, z, 0.25f) ? Kit.s(Blocks.COBBLESTONE)
                    : ((x + z) & 1) == 0 ? Kit.s(Blocks.POLISHED_ANDESITE) : Kit.s(Blocks.STONE_BRICKS);
        }

        /** Ein Raum: Wände und Decke aus Stein, innen hohl (alles Gemäuer überschreibt Fels, Wasser und Lava). */
        private void room(int x0, int z0, int x1, int z1, int top) {
            for (int x = x0 - 1; x <= x1 + 1; x++) {
                for (int z = z0 - 1; z <= z1 + 1; z++) {
                    for (int y = -1; y <= top + 1; y++) {
                        boolean shell = x == x0 - 1 || x == x1 + 1 || z == z0 - 1 || z == z1 + 1 || y == top + 1 || y <= 0;
                        if (shell) {
                            if (!this.b.get(x, y, z).isAir() || y <= 0 || y == top + 1) {
                                this.b.set(x, y, z, y == 0 ? this.floor(x, z) : y < 0 ? Kit.s(Blocks.COBBLESTONE) : this.wall(x, y, z));
                            }
                        } else {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
        }

        /** Die Halle mit gewölbter Decke (Stufen am Rand der Decke). */
        private void hall() {
            this.room(-HW, -HD, HW, HD, H);
            for (int z = -HD; z <= HD; z++) {
                this.b.set(-HW, H, z, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, Direction.EAST, Half.TOP));
                this.b.set(HW, H, z, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, Direction.WEST, Half.TOP));
            }
        }

        /** Zwei Reihen Pfeiler, an jedem eine Kerze oder eine Kette mit Laterne dazwischen. */
        private void pillars() {
            for (int z : new int[] {-4, 0, 4}) {
                for (int x : new int[] {-3, 3}) {
                    for (int y = 1; y < H; y++) {
                        this.b.set(x, y, z, y == 1 || y == H - 1 ? Kit.s(Blocks.CHISELED_STONE_BRICKS) : this.wall(x, y, z));
                    }
                }
            }
            for (int z : new int[] {-2, 2}) {
                this.b.hangingLantern(0, H - 2, z, Blocks.SOUL_LANTERN);
            }
            Kit.candles(this.b, -3, 1, 2, Blocks.CANDLE, 2, false);
            Kit.cobwebs(this.b, -HW, H - 2, -HD, HW, H, HD, 0.08f);
        }

        /** Drei Zellen je Seite: hinter Gittern, in manchen Gebeine, Ketten und ein Fass. */
        private void cells(int side) {
            int x0 = side > 0 ? HW + 2 : -HW - 5;
            int x1 = side > 0 ? HW + 5 : -HW - 2;
            for (int c = 0; c < 3; c++) {
                int z0 = -HD + 1 + c * 5;
                int z1 = z0 + 3;
                this.room(x0, z0, x1, z1, 3);
                // die Gitterwand zur Halle (in der Hallenwand), mit einer Tür in der Mitte
                int wx = side > 0 ? HW + 1 : -HW - 1;
                for (int z = z0; z <= z1; z++) {
                    for (int y = 1; y <= 3; y++) {
                        boolean door = z == z0 + 1 && y <= 2;
                        this.b.set(wx, y, z, door && c == 1 ? Kit.s(Blocks.AIR) : y == 3 ? this.wall(wx, y, z)
                                : Blocks.IRON_BARS.defaultBlockState());
                    }
                }
                if (c != 1) {
                    // eine eiserne Zellentür; der Hebel davor in der Halle öffnet sie (die mittlere Zelle steht offen)
                    Direction out = side > 0 ? Direction.WEST : Direction.EAST;
                    this.b.door(wx, 1, z0 + 1, Blocks.IRON_DOOR, out);
                    this.b.set(wx - side, 1, z0 + 1, Blocks.LEVER.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR)
                            .setValue(net.minecraft.world.level.block.LeverBlock.FACING, out));
                }
                int inner = side > 0 ? x1 : x0;
                // was in der Zelle liegt
                if (c != 1) {
                    this.b.set(inner, 1, z0 + 2, Kit.s(Blocks.BONE_BLOCK));
                    this.b.set(inner, 2, z0 + 2, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, side > 0 ? 12 : 4));
                }
                this.b.hang(inner, 3, z0 + 1, Blocks.IRON_CHAIN.defaultBlockState());
                Kit.lootBarrel(this.b, inner, 1, z1, Kit.loot("forgotten_vault_cell"));
                this.b.set(inner - side, 1, z1, Kit.s(Blocks.HAY_BLOCK));
                Kit.cobwebs(this.b, x0, 2, z0, x1, 3, z1, 0.25f);
            }
        }

        /** Der Sarg des Burgherrn in der Mitte, dahinter der Spawner zwischen zwei Kohlenbecken. */
        private void tomb() {
            for (int z = -1; z <= 1; z++) {
                this.b.set(0, 1, z, Kit.s(Blocks.CHISELED_STONE_BRICKS));
                this.b.set(0, 2, z, VillageBuilder.slab(Blocks.SMOOTH_STONE_SLAB, SlabType.BOTTOM));
                this.b.set(-1, 1, z, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, Direction.EAST, Half.BOTTOM));
                this.b.set(1, 1, z, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, Direction.WEST, Half.BOTTOM));
            }
            this.b.set(0, 3, -1, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 8));
            Kit.candles(this.b, -1, 2, -1, Blocks.CANDLE, 3, true);
            Kit.candles(this.b, 1, 2, 1, Blocks.CANDLE, 2, true);
            BlockPos pos = this.b.world(SPAWNER.getX(), SPAWNER.getY(), SPAWNER.getZ());
            if (this.b.inside(pos)) {
                this.b.level.setBlock(pos, Blocks.SPAWNER.defaultBlockState(), Block.UPDATE_CLIENTS);
                if (this.b.level.getBlockEntity(pos) instanceof SpawnerBlockEntity spawner) {
                    spawner.setEntityId(ModEntities.SKELETON.get(), RandomSource.create(pos.asLong()));
                }
            }
            for (int x : new int[] {-2, 2}) {
                this.b.set(x, 1, -5, Kit.s(Blocks.POLISHED_ANDESITE));
                Kit.campfire(this.b, x, 2, -5, Blocks.SOUL_CAMPFIRE, true);
            }
        }

        /** Die Schatzkammer hinter einer brüchigen Wand (nur rissige Ziegel – mit der Spitzhacke schnell offen). */
        private void treasury() {
            this.room(-2, TREASURY - 5, 2, TREASURY - 1, 3);
            for (int x = -2; x <= 2; x++) {
                for (int y = 1; y <= 3; y++) {
                    this.b.set(x, y, -HD - 1, x == 0 && y <= 2 ? Kit.s(Blocks.CRACKED_STONE_BRICKS) : this.wall(x, y, -HD - 1));
                }
            }
            // ein kurzer Gang zwischen Halle und Kammer, zugemauert mit rissigen Ziegeln
            this.b.set(0, 1, TREASURY, Kit.s(Blocks.CRACKED_STONE_BRICKS));
            this.b.set(0, 2, TREASURY, Kit.s(Blocks.CRACKED_STONE_BRICKS));
            Kit.chest(this.b, HOARD.getX(), HOARD.getY(), HOARD.getZ(), Direction.SOUTH, Kit.loot("forgotten_vault"));
            this.b.set(-2, 1, TREASURY - 5, Kit.s(Blocks.GOLD_BLOCK));
            this.b.set(2, 1, TREASURY - 5, Kit.s(Blocks.RAW_GOLD_BLOCK));
            Kit.lootBarrel(this.b, -2, 1, TREASURY - 2, Kit.loot("forgotten_vault_cell"));
            Kit.candles(this.b, 2, 1, TREASURY - 2, Blocks.CANDLE, 4, false);
            this.b.set(1, 1, TREASURY - 5, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 0));
        }

        /** Der Wachgang nach Süden und die Treppe hinauf, die im Geröll endet. */
        private void passage() {
            for (int z = HD + 1; z <= HD + 6; z++) {
                for (int x = -2; x <= 2; x++) {
                    for (int y = -1; y <= 4; y++) {
                        boolean shell = x == -2 || x == 2 || y <= 0 || y == 4;
                        if (shell) {
                            if (!this.b.get(x, y, z).isAir() || y <= 0 || y == 4) {
                                this.b.set(x, y, z, y == 0 ? this.floor(x, z) : y < 0 ? Kit.s(Blocks.COBBLESTONE) : this.wall(x, y, z));
                            }
                        } else {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
            for (int y = 1; y <= 3; y++) {
                this.b.set(0, y, HD + 1, Kit.s(Blocks.AIR));
            }
            this.b.set(-1, 1, HD, Kit.s(Blocks.AIR));
            this.b.set(1, 1, HD, Kit.s(Blocks.AIR));
            this.b.set(0, 1, HD, Kit.s(Blocks.AIR));
            this.b.set(0, 2, HD, Kit.s(Blocks.AIR));
            this.b.hangingLantern(0, 3, HD + 3, Blocks.LANTERN);
            // die Treppe: zehn Stufen hinauf nach Süden, oben verschüttet
            for (int i = 0; i < 10; i++) {
                int z = HD + 7 + i;
                int y = 1 + i;
                for (int x = -1; x <= 1; x++) {
                    for (int dy = -1; dy <= 4; dy++) {
                        boolean side = x == -1 || x == 1;
                        BlockState state = dy == -1 ? Kit.s(Blocks.STONE_BRICKS)
                                : dy == 0 && !side ? VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, Half.BOTTOM)
                                : dy == 4 || side && dy <= 3 && x != 0 ? this.wall(x, y + dy, z) : Kit.s(Blocks.AIR);
                        if (i >= 7 && dy >= 0 && dy <= 3 && !side) {
                            // oben: Geröll
                            state = this.b.chance(x, y + dy, z, 0.5f) ? Kit.s(Blocks.GRAVEL) : Kit.s(Blocks.COBBLESTONE);
                        }
                        this.b.set(x, y + dy, z, state);
                    }
                }
            }
        }

        /** Verfall: hier und da fehlt ein Stein in der Decke, Ranken von oben, Spinnweben in den Ecken. */
        private void decay() {
            for (int x = -HW; x <= HW; x++) {
                for (int z = -HD; z <= HD; z++) {
                    if (this.b.noise(x * 3, 55, z * 3) < 0.04f && this.b.get(x, H + 1, z).is(Blocks.STONE_BRICKS)) {
                        this.b.set(x, H + 1, z, Kit.s(Blocks.COBBLESTONE));
                    }
                    if (this.b.noise(x, 56, z) < 0.03f && this.b.get(x, 1, z).isAir()) {
                        this.b.set(x, 1, z, Kit.s(Blocks.COBBLESTONE_SLAB));
                    }
                }
            }
            Kit.cobwebs(this.b, -HW, 1, -HD, HW, 2, HD, 0.02f);
        }

        /** Die Wächter: zwei Gerippe mit Bögen und ein Wiedergänger in rostiger Rüstung. */
        private void dwellers() {
            for (int[] p : new int[][] {{-4, -6}, {4, 6}}) {
                Mob guard = Kit.mob(this.b, ModEntities.SKELETON.get(), p[0], 1, p[1], Direction.SOUTH);
                if (guard != null) {
                    guard.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                }
            }
            Mob warden = Kit.mob(this.b, ModEntities.ZOMBIE.get(), 0, 1, 4, Direction.SOUTH);
            if (warden != null) {
                warden.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
                warden.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
                warden.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            }
        }
    }
}
