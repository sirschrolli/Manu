package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.secret.SecretShelfBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.SecretStoneBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.SecretSwitchBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Secrets;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der Geheimgänge (seit 3.2.3). Alle Modelle zeigen mit der Vorderseite nach Norden (die Wandleuchter hängen an der Südseite
 * ihres Blocks) und drehen sich über den Blockzustand.
 *
 * <ul>
 *   <li>Das Drehregal: geschlossen ein Bücherregal wie jedes andere (Bücher ringsum, oben und unten Bretter), gedreht eine vier Pixel
 *   dicke Tafel an der Seite, auf beiden großen Flächen Bücher.</li>
 *   <li>Die Geheimsteine: geschlossen ihr Mauerwerk (die Texturen von Minecraft), offen gar nichts.</li>
 *   <li>Der Stufenstein: ein Steinziegel; die ausgefahrene Stufe nimmt die Treppenmodelle der Steinziegeltreppe.</li>
 *   <li>Der Kerzenleuchter: Wandplatte, Arm, Tropfschale, Kerze mit Docht; gezogen neigen sich Arm, Schale und Kerze nach unten.</li>
 *   <li>Der Fackelhalter: Wandplatte, Arm, ein Ring, darin schräg die Fackel; gezogen kippt die Fackel weiter nach vorn.</li>
 *   <li>Das lockere Buch: ein Bücherregal, aus dessen oberer Reihe ein rotes Buch ein Stück vorsteht; gezogen kippt es heraus.</li>
 * </ul>
 */
final class SecretModels {
    static final TextureSlot IRON = TextureSlot.create("iron");
    static final TextureSlot LIGHT = TextureSlot.create("light");
    static final TextureSlot BOOK = TextureSlot.create("book");

    private SecretModels() {}

    static void register(BlockModelGenerators blocks) {
        shelf(blocks);
        for (var stone : Secrets.SECRET_STONES) {
            stone(blocks, stone.get());
        }
        Identifier stepStone = ModelTemplates.CUBE_ALL.create(Secrets.STEP_STONE.get(), TextureMapping.cube(vanilla("stone_bricks")),
                blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(Secrets.STEP_STONE.get(), BlockModelGenerators.plainVariant(stepStone)));
        blocks.registerSimpleItemModel(Secrets.STEP_STONE.get(), stepStone);
        blocks.blockStateOutput.accept(BlockModelGenerators.createStairs(Secrets.SECRET_STEP.get(),
                BlockModelGenerators.plainVariant(Identifier.withDefaultNamespace("block/stone_brick_stairs_inner")),
                BlockModelGenerators.plainVariant(Identifier.withDefaultNamespace("block/stone_brick_stairs")),
                BlockModelGenerators.plainVariant(Identifier.withDefaultNamespace("block/stone_brick_stairs_outer"))));
        sconce(blocks, Secrets.CANDLE_SCONCE.get(), candle(false), candle(true), vanilla("candle_lit"));
        sconce(blocks, Secrets.TORCH_SCONCE.get(), torch(false), torch(true), vanilla("torch"));
        looseBook(blocks);
    }

    // =====================================================================================
    // Drehregal
    // =====================================================================================

    /** Die gedrehte Tafel (Vorderseite Norden: sie liegt an der Südseite, z 12–16). */
    static ModelTemplate panel() {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(TextureSlot.SIDE, TextureSlot.END);
        b.element(e -> e.from(0, 0, 12).to(16, 16, 16)
                .face(Direction.NORTH, f -> f.uvs(0, 0, 16, 16).texture(TextureSlot.SIDE))
                .face(Direction.SOUTH, f -> f.uvs(0, 0, 16, 16).texture(TextureSlot.SIDE))
                .face(Direction.WEST, f -> f.uvs(12, 0, 16, 16).texture(TextureSlot.END))
                .face(Direction.EAST, f -> f.uvs(0, 0, 4, 16).texture(TextureSlot.END))
                .face(Direction.UP, f -> f.uvs(0, 12, 16, 16).texture(TextureSlot.END))
                .face(Direction.DOWN, f -> f.uvs(0, 0, 16, 4).texture(TextureSlot.END)));
        return b.build();
    }

    private static void shelf(BlockModelGenerators blocks) {
        Block block = Secrets.SECRET_SHELF.get();
        TextureMapping textures = TextureMapping.column(vanilla("bookshelf"), vanilla("oak_planks"))
                .put(TextureSlot.PARTICLE, vanilla("bookshelf"));
        Identifier closed = ModelTemplates.CUBE_COLUMN.create(block, textures, blocks.modelOutput);
        Identifier open = panel().createWithSuffix(block, "_open", textures, blocks.modelOutput);
        PropertyDispatch.C3<MultiVariant, Direction, DoorHingeSide, Boolean> dispatch = PropertyDispatch.initial(DoorBlock.FACING, DoorBlock.HINGE,
                DoorBlock.OPEN);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (DoorHingeSide hinge : DoorHingeSide.values()) {
                Direction panel = SecretShelfBlock.panel(Secrets.SECRET_SHELF.get().defaultBlockState().setValue(DoorBlock.FACING, facing)
                        .setValue(DoorBlock.HINGE, hinge));
                dispatch.select(facing, hinge, false, BlockModelGenerators.plainVariant(closed));
                dispatch.select(facing, hinge, true, BlockModelGenerators.plainVariant(open).with(rotation(panel)));
            }
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        blocks.registerSimpleFlatItemModel(block.asItem());
    }

    // =====================================================================================
    // Geheimsteine
    // =====================================================================================

    private static void stone(BlockModelGenerators blocks, SecretStoneBlock block) {
        Material look = new Material(Identifier.withDefaultNamespace("block/" + net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .getKey(block.look()).getPath()));
        Identifier closed = ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(look), blocks.modelOutput);
        Identifier open = BreweryModels.builder().build().createWithSuffix(block, "_open",
                new TextureMapping().put(TextureSlot.PARTICLE, look), blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(SecretStoneBlock.OPEN)
                .select(false, BlockModelGenerators.plainVariant(closed))
                .select(true, BlockModelGenerators.plainVariant(open))));
        blocks.registerSimpleItemModel(block, closed);
    }

    // =====================================================================================
    // Wandleuchter
    // =====================================================================================

    /** Der Kerzenleuchter; {@code pulled}: Arm, Schale und Kerze um die Wandachse nach unten geneigt. */
    static ModelTemplate candle(boolean pulled) {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(IRON, LIGHT);
        float angle = pulled ? -22.5f : 0.0f;
        b.element(e -> box(e, 6.5f, 3, 15, 9.5f, 9, 16, all(IRON)));
        b.element(e -> tilt(box(e, 7.5f, 4.5f, 10, 8.5f, 5.5f, 15, all(IRON)), angle, 8, 5, 15));
        b.element(e -> tilt(box(e, 6, 5.5f, 8, 10, 6.5f, 12, all(IRON)), angle, 8, 5, 15));
        b.element(e -> tilt(e.from(7, 6.5f, 9).to(9, 12.5f, 11).ambientOcclusion(false)
                .face(Direction.NORTH, f -> f.uvs(0, 8, 2, 14).texture(LIGHT))
                .face(Direction.EAST, f -> f.uvs(0, 8, 2, 14).texture(LIGHT))
                .face(Direction.SOUTH, f -> f.uvs(0, 8, 2, 14).texture(LIGHT))
                .face(Direction.WEST, f -> f.uvs(0, 8, 2, 14).texture(LIGHT))
                .face(Direction.UP, f -> f.uvs(0, 6, 2, 8).texture(LIGHT))
                .face(Direction.DOWN, f -> f.uvs(0, 14, 2, 16).texture(LIGHT)), angle, 8, 5, 15));
        b.element(e -> tilt(e.from(7.75f, 12.5f, 9.75f).to(8.25f, 13.5f, 10.25f).ambientOcclusion(false)
                .allFaces((d, f) -> f.uvs(0, 5, 0.5f, 6).texture(LIGHT)), angle, 8, 5, 15));
        return b.build();
    }

    /** Der Fackelhalter; {@code pulled}: die Fackel steht schräger (nach vorn gekippt). */
    static ModelTemplate torch(boolean pulled) {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(IRON, LIGHT);
        b.element(e -> box(e, 6.5f, 2, 15, 9.5f, 8, 16, all(IRON)));
        b.element(e -> box(e, 7.5f, 4, 12.5f, 8.5f, 5, 15, all(IRON)));
        b.element(e -> box(e, 6.5f, 4, 9.5f, 9.5f, 5, 10, all(IRON)));
        b.element(e -> box(e, 6.5f, 4, 12, 9.5f, 5, 12.5f, all(IRON)));
        b.element(e -> box(e, 6.5f, 4, 10, 7, 5, 12, all(IRON)));
        b.element(e -> box(e, 9, 4, 10, 9.5f, 5, 12, all(IRON)));
        float angle = pulled ? -45.0f : -22.5f;
        b.element(e -> tilt(e.from(7, 1, 10).to(9, 11, 12).ambientOcclusion(false)
                .face(Direction.NORTH, f -> f.uvs(7, 6, 9, 16).texture(LIGHT))
                .face(Direction.EAST, f -> f.uvs(7, 6, 9, 16).texture(LIGHT))
                .face(Direction.SOUTH, f -> f.uvs(7, 6, 9, 16).texture(LIGHT))
                .face(Direction.WEST, f -> f.uvs(7, 6, 9, 16).texture(LIGHT))
                .face(Direction.UP, f -> f.uvs(7, 6, 9, 8).texture(LIGHT))
                .face(Direction.DOWN, f -> f.uvs(7, 13, 9, 15).texture(LIGHT)), angle, 8, 4.5f, 11));
        return b.build();
    }

    private static void sconce(BlockModelGenerators blocks, Block block, ModelTemplate normal, ModelTemplate pulled, Material light) {
        TextureMapping textures = new TextureMapping().put(IRON, own("secret_iron")).put(LIGHT, light).put(TextureSlot.PARTICLE, own("secret_iron"));
        Identifier rest = normal.create(block, textures, blocks.modelOutput);
        Identifier tilted = pulled.createWithSuffix(block, "_pulled", textures, blocks.modelOutput);
        switchState(blocks, block, rest, tilted);
        blocks.registerSimpleFlatItemModel(block.asItem());
    }

    // =====================================================================================
    // Das lockere Buch
    // =====================================================================================

    /** Ein Bücherregal mit einem Buch, das vorn aus der oberen Reihe vorsteht; {@code pulled}: das Buch kippt heraus. */
    static ModelTemplate looseBook(boolean pulled) {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(TextureSlot.SIDE, TextureSlot.END, BOOK);
        b.element(e -> e.from(0, 0, 0).to(16, 16, 16)
                .face(Direction.NORTH, f -> f.uvs(0, 0, 16, 16).texture(TextureSlot.SIDE).cullface(Direction.NORTH))
                .face(Direction.EAST, f -> f.uvs(0, 0, 16, 16).texture(TextureSlot.SIDE).cullface(Direction.EAST))
                .face(Direction.SOUTH, f -> f.uvs(0, 0, 16, 16).texture(TextureSlot.SIDE).cullface(Direction.SOUTH))
                .face(Direction.WEST, f -> f.uvs(0, 0, 16, 16).texture(TextureSlot.SIDE).cullface(Direction.WEST))
                .face(Direction.UP, f -> f.uvs(0, 0, 16, 16).texture(TextureSlot.END).cullface(Direction.UP))
                .face(Direction.DOWN, f -> f.uvs(0, 0, 16, 16).texture(TextureSlot.END).cullface(Direction.DOWN)));
        float z1 = pulled ? -2.5f : -1.5f;
        float z2 = pulled ? 0.0f : 1.0f;
        b.element(e -> tilt(e.from(10, 9, z1).to(12, 14.5f, z2)
                .face(Direction.NORTH, f -> f.uvs(0, 1, 2, 6.5f).texture(BOOK))
                .face(Direction.EAST, f -> f.uvs(4, 1, 6.5f, 6.5f).texture(BOOK))
                .face(Direction.WEST, f -> f.uvs(4, 1, 6.5f, 6.5f).texture(BOOK))
                .face(Direction.UP, f -> f.uvs(10, 0, 12, 2.5f).texture(BOOK))
                .face(Direction.DOWN, f -> f.uvs(10, 0, 12, 2.5f).texture(BOOK)), pulled ? -22.5f : 0.0f, 11, 9, z2));
        return b.build();
    }

    private static void looseBook(BlockModelGenerators blocks) {
        Block block = Secrets.LOOSE_BOOK.get();
        TextureMapping textures = TextureMapping.column(vanilla("bookshelf"), vanilla("oak_planks")).put(BOOK, own("secret_book"))
                .put(TextureSlot.PARTICLE, vanilla("bookshelf"));
        Identifier rest = looseBook(false).create(block, textures, blocks.modelOutput);
        Identifier tilted = looseBook(true).createWithSuffix(block, "_pulled", textures, blocks.modelOutput);
        switchState(blocks, block, rest, tilted);
        blocks.registerSimpleItemModel(block, rest);
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static void switchState(BlockModelGenerators blocks, Block block, Identifier rest, Identifier pulled) {
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(SecretSwitchBlock.PULLED)
                        .select(false, BlockModelGenerators.plainVariant(rest))
                        .select(true, BlockModelGenerators.plainVariant(pulled)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
    }

    /** Neigt ein Teil um die x-Achse (negativ: das obere Ende nach Norden, vom Halt weg). */
    private static net.neoforged.neoforge.client.model.generators.template.ElementBuilder tilt(
            net.neoforged.neoforge.client.model.generators.template.ElementBuilder e, float angle, float x, float y, float z) {
        return angle == 0.0f ? e : e.rotation(r -> r.origin(x, y, z).singleAxis(Direction.Axis.X, angle));
    }

    /** Die Drehung, die ein nach Norden gebautes Modell in diese Richtung bringt. */
    private static VariantMutator rotation(Direction direction) {
        return switch (direction) {
            case EAST -> BlockModelGenerators.Y_ROT_90;
            case SOUTH -> BlockModelGenerators.Y_ROT_180;
            case WEST -> BlockModelGenerators.Y_ROT_270;
            default -> BlockModelGenerators.NOP;
        };
    }

    private static Material own(String name) {
        return new Material(KingdomsAtWar.id("block/" + name));
    }

    private static Material vanilla(String name) {
        return new Material(Identifier.withDefaultNamespace("block/" + name));
    }
}
