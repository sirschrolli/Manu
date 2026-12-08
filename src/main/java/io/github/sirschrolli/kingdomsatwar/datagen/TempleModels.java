package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.builder;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.registry.TempleGear;
import io.github.sirschrolli.kingdomsatwar.temple.BoulderTrapBlock;
import io.github.sirschrolli.kingdomsatwar.temple.BrittleTileBlock;
import io.github.sirschrolli.kingdomsatwar.temple.Glyph;
import io.github.sirschrolli.kingdomsatwar.temple.PendulumBlock;
import io.github.sirschrolli.kingdomsatwar.temple.SymbolStoneBlock;
import io.github.sirschrolli.kingdomsatwar.temple.TempleDoorBlock;
import io.github.sirschrolli.kingdomsatwar.temple.TrapPlateBlock;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle des Fallentempels (3.3.0). Die Fallen sehen aus wie das Mauerwerk ringsum (die Flächen nehmen die Sandsteinbilder des
 * Spiels) und tragen darüber nur ein feines eigenes Bild: den Rand der Fallenplatte, die Risse der Bröckelplatte, die Löcher der
 * Pfeilwand, die runde Klappe der Felsenfalle. Dazu das Bronzelager des Pendelbeils, die Symbolsteine, die zwölf Stücke des Tempeltors
 * (ein Bild über drei mal vier Blöcke, von hinten in derselben Anordnung) und das goldene Idol.
 */
final class TempleModels {
    static final TextureSlot SIDE = TextureSlot.create("side");
    static final TextureSlot TOP = TextureSlot.create("top");
    static final TextureSlot BOTTOM = TextureSlot.create("bottom");
    static final TextureSlot OVERLAY = TextureSlot.create("overlay");
    static final TextureSlot FRONT = TextureSlot.create("front");
    static final TextureSlot BRONZE = TextureSlot.create("bronze");
    static final TextureSlot GOLD = TextureSlot.create("gold");
    static final TextureSlot FACE = TextureSlot.create("face");

    private TempleModels() {}

    static Material vanilla(String name) {
        return new Material(Identifier.withDefaultNamespace("block/" + name));
    }

    static Material temple(String name) {
        return tex("temple/" + name);
    }

    /** Ein Block aus Sandstein (oben {@code top}, unten {@code bottom}, ringsum {@code side}), {@code height} Pixel hoch. */
    private static void stone(ExtendedModelTemplateBuilder b, float height) {
        b.element(e -> e.from(0, 0, 0).to(16, height, 16)
                .face(Direction.UP, f -> {
                    f.uvs(0, 0, 16, 16).texture(TOP);
                    if (height >= 16) {
                        f.cullface(Direction.UP);
                    }
                })
                .face(Direction.DOWN, f -> f.uvs(0, 0, 16, 16).texture(BOTTOM).cullface(Direction.DOWN))
                .face(Direction.NORTH, f -> f.uvs(0, 16 - height, 16, 16).texture(SIDE).cullface(Direction.NORTH))
                .face(Direction.SOUTH, f -> f.uvs(0, 16 - height, 16, 16).texture(SIDE).cullface(Direction.SOUTH))
                .face(Direction.WEST, f -> f.uvs(0, 16 - height, 16, 16).texture(SIDE).cullface(Direction.WEST))
                .face(Direction.EAST, f -> f.uvs(0, 16 - height, 16, 16).texture(SIDE).cullface(Direction.EAST)));
    }

    /** Ein Block aus Sandstein mit einem feinen Bild über seiner Oberseite (Platte) – {@code height} Pixel hoch. */
    static ModelTemplate plate(float height) {
        ExtendedModelTemplateBuilder b = builder(SIDE, TOP, BOTTOM, OVERLAY);
        stone(b, height);
        float y = height + 0.02f;
        b.element(e -> e.from(0, y, 0).to(16, y, 16).face(Direction.UP, f -> {
            f.uvs(0, 0, 16, 16).texture(OVERLAY);
            if (height >= 16) {
                f.cullface(Direction.UP);
            }
        }));
        return b.build();
    }

    /** Ein Block aus Sandstein mit einem feinen Bild über seiner Vorderseite (Norden). */
    static ModelTemplate fronted() {
        ExtendedModelTemplateBuilder b = builder(SIDE, TOP, BOTTOM, OVERLAY);
        stone(b, 16);
        b.element(e -> e.from(0, 0, -0.02f).to(16, 16, -0.02f).face(Direction.NORTH, f -> f.uvs(0, 0, 16, 16).texture(OVERLAY)
                .cullface(Direction.NORTH)));
        return b.build();
    }

    /** Ein Block aus Sandstein mit einem feinen Bild unter seiner Unterseite (die Felsenfalle sitzt in der Decke). */
    static ModelTemplate hatched() {
        ExtendedModelTemplateBuilder b = builder(SIDE, TOP, BOTTOM, OVERLAY);
        stone(b, 16);
        b.element(e -> e.from(0, -0.02f, 0).to(16, -0.02f, 16).face(Direction.DOWN, f -> f.uvs(0, 0, 16, 16).texture(OVERLAY)
                .cullface(Direction.DOWN)));
        return b.build();
    }

    /** Das Pendelbeil: ein Deckenstein, darunter ein Bronzelager – eine Platte und zwei Wangen, zwischen denen die Stange hängt. */
    static ModelTemplate pendulum() {
        ExtendedModelTemplateBuilder b = builder(SIDE, TOP, BOTTOM, BRONZE);
        stone(b, 16);
        b.element(e -> box(e, 4, -1, 4, 12, 0, 12, d -> BRONZE));
        b.element(e -> box(e, 6, -5, 4.5f, 10, -1, 5.5f, d -> BRONZE));
        b.element(e -> box(e, 6, -5, 10.5f, 10, -1, 11.5f, d -> BRONZE));
        return b.build();
    }

    /** Ein Stein mit einem Bild auf der Vorderseite (Norden), ringsum Sandstein. */
    static ModelTemplate faced() {
        ExtendedModelTemplateBuilder b = builder(SIDE, TOP, BOTTOM, FRONT);
        b.element(e -> e.from(0, 0, 0).to(16, 16, 16)
                .face(Direction.UP, f -> f.uvs(0, 0, 16, 16).texture(TOP).cullface(Direction.UP))
                .face(Direction.DOWN, f -> f.uvs(0, 0, 16, 16).texture(BOTTOM).cullface(Direction.DOWN))
                .face(Direction.NORTH, f -> f.uvs(0, 0, 16, 16).texture(FRONT).cullface(Direction.NORTH))
                .face(Direction.SOUTH, f -> f.uvs(0, 0, 16, 16).texture(SIDE).cullface(Direction.SOUTH))
                .face(Direction.WEST, f -> f.uvs(0, 0, 16, 16).texture(SIDE).cullface(Direction.WEST))
                .face(Direction.EAST, f -> f.uvs(0, 0, 16, 16).texture(SIDE).cullface(Direction.EAST)));
        return b.build();
    }

    /**
     * Ein Stück des Tempeltors: vorn (Norden) der Ausschnitt (Spalte {@code column} von links, Reihe {@code row} von unten) des großen
     * Bildes, hinten (Süden) der Ausschnitt der gespiegelten Spalte – so zeigt das Tor auch von hinten das ganze Bild.
     */
    static ModelTemplate doorPiece(int column, int row) {
        ExtendedModelTemplateBuilder b = builder(SIDE, TOP, FRONT);
        float u0 = column * 16.0f / 3.0f;
        float u1 = u0 + 16.0f / 3.0f;
        float back0 = (2 - column) * 16.0f / 3.0f;
        float back1 = back0 + 16.0f / 3.0f;
        float v1 = 16.0f - row * 4.0f;
        float v0 = v1 - 4.0f;
        b.element(e -> e.from(0, 0, 0).to(16, 16, 16)
                .face(Direction.UP, f -> f.uvs(0, 0, 16, 16).texture(TOP).cullface(Direction.UP))
                .face(Direction.DOWN, f -> f.uvs(0, 0, 16, 16).texture(TOP).cullface(Direction.DOWN))
                .face(Direction.NORTH, f -> f.uvs(u0, v0, u1, v1).texture(FRONT).cullface(Direction.NORTH))
                .face(Direction.SOUTH, f -> f.uvs(back0, v0, back1, v1).texture(FRONT).cullface(Direction.SOUTH))
                .face(Direction.WEST, f -> f.uvs(0, 0, 16, 16).texture(SIDE).cullface(Direction.WEST))
                .face(Direction.EAST, f -> f.uvs(0, 0, 16, 16).texture(SIDE).cullface(Direction.EAST)));
        return b.build();
    }

    /**
     * Das goldene Idol (Blick nach Norden): ein Sockel, eine gedrungene Gestalt mit verschränkten Armen, ein Kopf mit hohem Kopfputz;
     * vorn das Gesicht mit Lapisaugen und auf der Brust ein Rubin.
     */
    static ModelTemplate idol() {
        ExtendedModelTemplateBuilder b = builder(GOLD, FACE);
        b.element(e -> box(e, 4, 0, 4, 12, 2, 12, d -> GOLD));
        b.element(e -> box(e, 5.5f, 2, 6, 10.5f, 6, 10, d -> d == Direction.NORTH ? FACE : GOLD));
        b.element(e -> box(e, 5, 6, 6, 11, 10, 10, d -> d == Direction.NORTH ? FACE : GOLD));
        b.element(e -> box(e, 4, 6.5f, 6.5f, 5, 9.5f, 9.5f, d -> GOLD));
        b.element(e -> box(e, 11, 6.5f, 6.5f, 12, 9.5f, 9.5f, d -> GOLD));
        b.element(e -> box(e, 5.5f, 10, 6, 10.5f, 13.5f, 10, d -> d == Direction.NORTH ? FACE : GOLD));
        b.element(e -> box(e, 5, 13.5f, 5.5f, 11, 14.5f, 10.5f, d -> GOLD));
        b.element(e -> box(e, 6.5f, 14.5f, 6.5f, 9.5f, 16, 9.5f, d -> GOLD));
        b.transform(ItemDisplayContext.GUI, t -> t.rotation(25, 200, 0).translation(0, 0.5f, 0).scale(0.95f));
        b.transform(ItemDisplayContext.GROUND, t -> t.rotation(0, 0, 0).translation(0, 3, 0).scale(0.5f));
        b.transform(ItemDisplayContext.FIXED, t -> t.rotation(0, 180, 0).translation(0, 0, 0).scale(0.9f));
        // (in der Hand zeigt „oben“ des Modells nach vorn: um 75 Grad aufgerichtet steht das Idol aufrecht, das Gesicht nach vorn)
        b.transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(75, 0, 0).translation(0, 2.0f, 3.5f).scale(0.6f));
        b.transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(75, 0, 0).translation(0, 2.0f, 3.5f).scale(0.6f));
        b.transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(0, 200, 0).translation(0, 2.5f, 0).scale(0.75f));
        b.transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(0, 160, 0).translation(0, 2.5f, 0).scale(0.75f));
        return b.build();
    }

    // =====================================================================================
    // Anmelden
    // =====================================================================================

    private static TextureMapping sandstone(Material side, Material overlay) {
        return new TextureMapping().put(SIDE, side).put(TOP, vanilla("sandstone_top")).put(BOTTOM, vanilla("sandstone_bottom"))
                .put(OVERLAY, overlay).put(TextureSlot.PARTICLE, vanilla("sandstone_top"));
    }

    static void register(BlockModelGenerators blocks) {
        // die Fallenplatte: oben ein feiner Rand; gedrückt einen Pixel tiefer
        Block plate = TempleGear.TRAP_PLATE.get();
        TextureMapping plateTextures = sandstone(vanilla("cut_sandstone"), temple("trap_plate"));
        Identifier plateUp = plate(16).create(plate, plateTextures, blocks.modelOutput);
        Identifier plateDown = plate(15).createWithSuffix(plate, "_pressed", plateTextures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(plate).with(PropertyDispatch.initial(TrapPlateBlock.PRESSED)
                .select(false, BlockModelGenerators.plainVariant(plateUp)).select(true, BlockModelGenerators.plainVariant(plateDown))));
        blocks.itemModelOutput.accept(plate.asItem(), ItemModelUtils.plainModel(plateUp));

        // die Bröckelplatte: feine Risse, beim Knirschen tiefe (gebrochen unsichtbar)
        Block tile = TempleGear.BRITTLE_TILE.get();
        Identifier tileIntact = plate(16).create(tile, sandstone(vanilla("cut_sandstone"), temple("brittle_tile")), blocks.modelOutput);
        Identifier tileCracking = plate(16).createWithSuffix(tile, "_cracking", sandstone(vanilla("cut_sandstone"), temple("brittle_tile_cracking")),
                blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(tile).with(PropertyDispatch.initial(BrittleTileBlock.STAGE)
                .select(BrittleTileBlock.Stage.INTACT, BlockModelGenerators.plainVariant(tileIntact))
                .select(BrittleTileBlock.Stage.CRACKING, BlockModelGenerators.plainVariant(tileCracking))
                .select(BrittleTileBlock.Stage.FALLEN, BlockModelGenerators.plainVariant(tileCracking))));
        blocks.itemModelOutput.accept(tile.asItem(), ItemModelUtils.plainModel(tileIntact));

        // die Pfeilwand: vorn die Löcher
        Block dart = TempleGear.DART_WALL.get();
        Identifier dartModel = fronted().create(dart, sandstone(vanilla("cut_sandstone"), temple("dart_wall")), blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(dart, BlockModelGenerators.plainVariant(dartModel))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(dart.asItem(), ItemModelUtils.plainModel(dartModel));

        // die Felsenfalle: unten die runde Klappe, leer ein dunkles Loch
        Block trap = TempleGear.BOULDER_TRAP.get();
        Identifier trapArmed = hatched().create(trap, sandstone(vanilla("cut_sandstone"), temple("boulder_trap")), blocks.modelOutput);
        Identifier trapEmpty = hatched().createWithSuffix(trap, "_empty", sandstone(vanilla("cut_sandstone"), temple("boulder_trap_empty")),
                blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(trap).with(PropertyDispatch.initial(BoulderTrapBlock.CHARGE)
                .select(BoulderTrapBlock.Charge.ARMED, BlockModelGenerators.plainVariant(trapArmed))
                .select(BoulderTrapBlock.Charge.PRIMED, BlockModelGenerators.plainVariant(trapArmed))
                .select(BoulderTrapBlock.Charge.EMPTY, BlockModelGenerators.plainVariant(trapEmpty))));
        blocks.itemModelOutput.accept(trap.asItem(), ItemModelUtils.plainModel(trapArmed));

        // das Pendelbeil: das Lager quer zum Schwung (für die Achse Z um 90° gedreht)
        Block pendulum = TempleGear.PENDULUM.get();
        Identifier pendulumModel = pendulum().create(pendulum, new TextureMapping().put(SIDE, vanilla("cut_sandstone")).put(TOP, vanilla("sandstone_top"))
                .put(BOTTOM, vanilla("sandstone_bottom")).put(BRONZE, temple("bronze")).put(TextureSlot.PARTICLE, vanilla("cut_sandstone")),
                blocks.modelOutput);
        MultiVariant pendulumPlain = BlockModelGenerators.plainVariant(pendulumModel);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(pendulum).with(PropertyDispatch.initial(PendulumBlock.AXIS)
                .select(Direction.Axis.X, pendulumPlain).select(Direction.Axis.Z, pendulumPlain.with(BlockModelGenerators.Y_ROT_90))));

        // die Symbolsteine: je Zeichen ein Modell, gedreht nach ihrer Blickrichtung
        Block symbol = TempleGear.SYMBOL_STONE.get();
        Map<Glyph, Identifier> glyphs = new EnumMap<>(Glyph.class);
        for (Glyph glyph : Glyph.values()) {
            glyphs.put(glyph, faced().createWithSuffix(symbol, "_" + glyph.id(), new TextureMapping().put(SIDE, vanilla("cut_sandstone"))
                    .put(TOP, vanilla("sandstone_top")).put(BOTTOM, vanilla("sandstone_bottom")).put(FRONT, temple("symbol_" + glyph.id()))
                    .put(TextureSlot.PARTICLE, vanilla("cut_sandstone")), blocks.modelOutput));
        }
        PropertyDispatch.C1<MultiVariant, Glyph> symbolStates = PropertyDispatch.initial(SymbolStoneBlock.GLYPH);
        for (Glyph glyph : Glyph.values()) {
            symbolStates.select(glyph, BlockModelGenerators.plainVariant(glyphs.get(glyph)));
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(symbol).with(symbolStates).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(symbol.asItem(), ItemModelUtils.plainModel(glyphs.get(Glyph.SUN)));

        // das Tempeltor: zwölf Stücke; ein Block zeigt das Stück STAGE Reihen über ihm (oder ist unsichtbar)
        Block door = TempleGear.TEMPLE_DOOR.get();
        Identifier[][] pieces = new Identifier[TempleDoorBlock.COLUMNS][TempleDoorBlock.ROWS];
        TextureMapping doorTextures = new TextureMapping().put(SIDE, vanilla("cut_sandstone")).put(TOP, vanilla("sandstone_top"))
                .put(FRONT, temple("temple_door")).put(TextureSlot.PARTICLE, vanilla("cut_sandstone"));
        for (int c = 0; c < TempleDoorBlock.COLUMNS; c++) {
            for (int r = 0; r < TempleDoorBlock.ROWS; r++) {
                pieces[c][r] = doorPiece(c, r).createWithSuffix(door, "_" + c + "_" + r, doorTextures, blocks.modelOutput);
            }
        }
        PropertyDispatch.C3<MultiVariant, Integer, Integer, Integer> doorStates = PropertyDispatch.initial(TempleDoorBlock.COLUMN, TempleDoorBlock.ROW,
                TempleDoorBlock.STAGE);
        for (int c = 0; c < TempleDoorBlock.COLUMNS; c++) {
            for (int r = 0; r < TempleDoorBlock.ROWS; r++) {
                for (int s = 0; s <= TempleDoorBlock.ROWS; s++) {
                    int shown = Math.min(TempleDoorBlock.ROWS - 1, r + s);
                    doorStates.select(c, r, s, BlockModelGenerators.plainVariant(pieces[c][shown]));
                }
            }
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(door).with(doorStates).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));

        // das goldene Idol
        Block idol = TempleGear.GOLDEN_IDOL.get();
        Identifier idolModel = idol().create(idol, new TextureMapping().put(GOLD, temple("idol_gold")).put(FACE, temple("idol_face"))
                .put(TextureSlot.PARTICLE, temple("idol_gold")), blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(idol, BlockModelGenerators.plainVariant(idolModel))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(idol.asItem(), ItemModelUtils.plainModel(idolModel));

        // seit 3.3.3: der Treibsand – ein Würfel mit dem eigenen, sich langsam regenden Sandbild
        blocks.createTrivialCube(TempleGear.QUICKSAND.get());
        // seit 3.3.7: der Morast – ebenso, mit dem eigenen, nass glänzenden Schlammbild
        blocks.createTrivialCube(TempleGear.QUAGMIRE.get());
        // seit 3.3.8: der Flugsand – genau wie Sand (dasselbe Modell, ebenso zufällig gedreht): Eine Düne sieht aus wie jede andere
        blocks.createRotatedVariantBlock(TempleGear.DRIFT_SAND.get(),
                net.minecraft.client.data.models.model.ModelLocationUtils.getModelLocation(net.minecraft.world.level.block.Blocks.SAND));
    }

    static void registerItems(ItemModelGenerators items) {
        // das Pendelbeil als Bild: die Sichel an ihrer Stange
        items.generateFlatItem(TempleGear.PENDULUM.get().asItem(), ModelTemplates.FLAT_ITEM);
    }
}
