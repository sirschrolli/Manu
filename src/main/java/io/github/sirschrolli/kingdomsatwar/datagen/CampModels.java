package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import com.mojang.math.Quadrant;
import com.mojang.math.Transformation;
import io.github.sirschrolli.kingdomsatwar.camp.FieldKitchenBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Camps;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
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
import net.minecraft.world.level.block.AbstractBedBlock;
import io.github.sirschrolli.kingdomsatwar.war.feud.BattleRelicBlock;
import io.github.sirschrolli.kingdomsatwar.war.feud.BattleWreckBlock;
import io.github.sirschrolli.kingdomsatwar.war.feud.WarGraveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;
import org.joml.Vector3f;

/**
 * Modelle des Heerlagers (seit 3.0.6), Blick nach Norden, gedreht über den Blockzustand:
 * <ul>
 *     <li><b>Zelt</b> (zwei Blöcke wie ein Bett, das Kopfteil im Norden): zwei schräge Bahnen Leinwand, die sich am First treffen
 *     (dort ein roter Firststreifen), hinten eine dreieckige Rückwand, vorn die Eingangswand mit zurückgebundenen Bahnen und
 *     dem Zeltpfosten, der oben einen Wimpel trägt; drinnen eine Schlafrolle mit Kissen, außen Heringe an den Rändern; schläft
 *     jemand darin, liegt die Decke über ihm;</li>
 *     <li><b>Feldküche</b>: zwei Astgabeln mit dem Querbalken darüber, daran am Haken der eiserne Kessel (mit Bügel und
 *     Schöpfkelle, mit Eintopf oder leer), darunter das Feuer aus Scheiten im Steinkreis.</li>
 * </ul>
 * Dreieckige Wände und der Wimpel sind Texturen mit durchsichtigen Pixeln – Minecraft legt sie dafür selbst ins
 * Ausschnitt-Rendern.
 */
final class CampModels {
    static final TextureSlot CANVAS = TextureSlot.create("canvas");
    static final TextureSlot INNER = TextureSlot.create("inner");
    static final TextureSlot TRIM = TextureSlot.create("trim");
    static final TextureSlot END = TextureSlot.create("end");
    static final TextureSlot END_INNER = TextureSlot.create("end_inner");
    static final TextureSlot DOOR = TextureSlot.create("door");
    static final TextureSlot DOOR_INNER = TextureSlot.create("door_inner");
    static final TextureSlot BEDROLL = TextureSlot.create("bedroll");
    static final TextureSlot BLANKET = TextureSlot.create("blanket");
    static final TextureSlot POLE = TextureSlot.create("pole");
    static final TextureSlot PENNANT = TextureSlot.create("pennant");
    static final TextureSlot GOLD = TextureSlot.create("gold");

    static final TextureSlot WOOD = TextureSlot.create("wood");
    static final TextureSlot WOOD_END = TextureSlot.create("wood_end");
    static final TextureSlot POT = TextureSlot.create("pot");
    static final TextureSlot POT_INNER = TextureSlot.create("pot_inner");
    static final TextureSlot STEW = TextureSlot.create("stew");
    static final TextureSlot IRON = TextureSlot.create("iron");
    static final TextureSlot LOG = TextureSlot.create("log");
    static final TextureSlot LIT = TextureSlot.create("lit");
    static final TextureSlot FIRE = TextureSlot.create("fire");
    static final TextureSlot STONE = TextureSlot.create("stone");

    /** Der First: innen, wo sich die Bahnen treffen (Pixel über dem Boden). */
    private static final float RIDGE = 15.5f;
    /** Die halbe Breite des Zelts innen am Boden. */
    private static final float BASE = 7.1f;
    /** Die Dicke der Leinwand. */
    private static final float T = 0.5f;
    /** Die Neigung der Bahnen gegen die Senkrechte (Grad). */
    private static final float TILT = (float) Math.toDegrees(Math.atan2(BASE, RIDGE));
    /** Die Länge einer Bahn vom First bis knapp in den Boden. */
    private static final float SLOPE = (float) Math.hypot(BASE, RIDGE) + 0.3f;

    private CampModels() {}

    // =====================================================================================
    // Zelt
    // =====================================================================================

    private static ExtendedModelTemplateBuilder tentBuilder(TextureSlot... more) {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(CANVAS, INNER, TRIM, BEDROLL, POLE);
        for (TextureSlot slot : more) {
            b.requiredTextureSlot(slot);
        }
        tentTransforms(b);
        return b;
    }

    /**
     * Kopfteil (Norden): Bahnen, Firststreifen, Rückwand, Schlafrolle mit Kissen, Heringe. {@code sleeper}: es schläft jemand
     * darin – die Decke liegt über ihm, bis über den Kopf gezogen (der Schläfer selbst wird nicht gezeichnet, siehe
     * {@code TentSleeper}); schmal genug, dass nichts an die Leinwand stößt.
     */
    static ModelTemplate tentHead(boolean sleeper) {
        ExtendedModelTemplateBuilder b = tentBuilder(END, END_INNER);
        canvas(b, true);
        canvas(b, false);
        b.element(e -> box(e, 7.25f, 15.3f, 0, 8.75f, 16.3f, 16, all(TRIM)));
        b.element(e -> e.from(0, 0, 0.5f).to(16, 16, 1)
                .face(Direction.NORTH, f -> f.uvs(0, 0, 16, 16).texture(END))
                .face(Direction.SOUTH, f -> f.uvs(0, 0, 16, 16).texture(END_INNER)));
        b.element(e -> box(e, 3.5f, 0, 2.5f, 12.5f, 1.5f, 16, all(BEDROLL)));
        b.element(e -> box(e, 4.5f, 1.5f, 2.75f, 11.5f, 3.25f, 5.25f, d -> d == Direction.UP || d == Direction.DOWN ? INNER : CANVAS));
        if (sleeper) {
            // unter der Decke: der Kopf auf dem Kissen, dann Schultern und Brust
            b.requiredTextureSlot(BLANKET);
            b.element(e -> box(e, 5.5f, 3, 3, 10.5f, 6, 6.75f, all(BLANKET)));
            b.element(e -> box(e, 4.25f, 1.5f, 6.25f, 11.75f, 5.25f, 16, all(BLANKET)));
        }
        pegs(b);
        return b.build();
    }

    /**
     * Fußteil (Süden) mit dem Eingang: Bahnen, Firststreifen, Eingangswand, Pfosten mit Wimpel, Schlafrolle, Heringe.
     * {@code sleeper}: die Schlafrolle ganz ausgebreitet, die Decke über den Beinen, am Ende heben die Füße sie an.
     */
    static ModelTemplate tentFoot(boolean sleeper) {
        ExtendedModelTemplateBuilder b = tentBuilder(DOOR, DOOR_INNER, PENNANT, GOLD);
        canvas(b, true);
        canvas(b, false);
        b.element(e -> box(e, 7.25f, 15.3f, 0, 8.75f, 16.3f, 16, all(TRIM)));
        b.element(e -> e.from(0, 0, 15).to(16, 16, 15.5f)
                .face(Direction.SOUTH, f -> f.uvs(0, 0, 16, 16).texture(DOOR))
                .face(Direction.NORTH, f -> f.uvs(0, 0, 16, 16).texture(DOOR_INNER)));
        // die zurückgebundenen Bahnen: zu beiden Seiten des Eingangs ein Wulst Leinwand mit einem roten Band
        for (float x : new float[] {4.0f, 10.5f}) {
            b.element(e -> box(e, x, 3.5f, 15.25f, x + 1.5f, 6.5f, 16.25f, all(CANVAS)));
            b.element(e -> box(e, x - 0.1f, 4.75f, 15.15f, x + 1.6f, 5.25f, 16.35f, all(TRIM)));
        }
        // der Zeltpfosten mit goldenem Knauf und Wimpel
        b.element(e -> e.from(7.5f, 0, 15.5f).to(8.5f, 21, 16.5f)
                .allFaces((d, f) -> {
                    if (d.getAxis() == Direction.Axis.Y) {
                        f.uvs(7, 7, 8, 8);
                    } else {
                        f.uvs(7, 0, 8, 16);
                    }
                    f.texture(POLE);
                }));
        b.element(e -> box(e, 7.25f, 21, 15.25f, 8.75f, 22, 16.75f, all(GOLD)));
        b.element(e -> e.from(8.5f, 16.5f, 15.95f).to(15.5f, 20.5f, 16.05f)
                .face(Direction.SOUTH, f -> f.uvs(0, 0, 7, 4).texture(PENNANT))
                .face(Direction.NORTH, f -> f.uvs(7, 0, 0, 4).texture(PENNANT)));
        if (sleeper) {
            b.requiredTextureSlot(BLANKET);
            b.element(e -> box(e, 3.5f, 0, 0, 12.5f, 1.5f, 13, all(BEDROLL)));
            b.element(e -> box(e, 4.5f, 1.5f, 0, 11.5f, 4.25f, 10.5f, all(BLANKET)));
            b.element(e -> box(e, 5, 1.5f, 10.5f, 11, 5, 12.5f, all(BLANKET)));
        } else {
            // die Schlafrolle reicht herüber, am Ende umgeschlagen
            b.element(e -> box(e, 3.5f, 0, 0, 12.5f, 1.5f, 9, all(BEDROLL)));
            b.element(e -> box(e, 3.5f, 1.5f, 6.5f, 12.5f, 2.25f, 9, all(BEDROLL)));
        }
        pegs(b);
        return b.build();
    }

    /**
     * Eine Bahn Leinwand (links/West oder rechts/Ost): vom First schräg bis in den Boden. Außen die Leinwand mit Nähten und Saum,
     * innen die vom Licht durchschienene Seite; die schmalen Kanten rot eingefasst.
     */
    private static void canvas(ExtendedModelTemplateBuilder b, boolean west) {
        float x1 = west ? 8 - T : 8;
        float x2 = west ? 8 : 8 + T;
        Direction out = west ? Direction.WEST : Direction.EAST;
        b.element(e -> e.from(x1, RIDGE - SLOPE, 0).to(x2, RIDGE, 16)
                .rotation(r -> r.origin(8, RIDGE, 8).eulerXYZ(0, 0, west ? -TILT : TILT))
                .face(out, f -> f.uvs(0, 0, 16, 16).texture(CANVAS))
                .face(out.getOpposite(), f -> f.uvs(0, 0, 16, 16).texture(INNER))
                .face(Direction.NORTH, f -> f.uvs(0, 0, 1, 16).texture(TRIM))
                .face(Direction.SOUTH, f -> f.uvs(0, 0, 1, 16).texture(TRIM))
                .face(Direction.UP, f -> f.uvs(0, 0, 1, 16).texture(TRIM))
                .face(Direction.DOWN, f -> f.uvs(0, 15, 16, 16).texture(CANVAS)));
    }

    /** Vier Heringe am unteren Rand der Bahnen (je Seite zwei). */
    private static void pegs(ExtendedModelTemplateBuilder b) {
        for (float x : new float[] {-0.5f, 15.5f}) {
            for (float z : new float[] {3, 11}) {
                b.element(e -> box(e, x, 0, z, x + 1, 1.5f, z + 1, all(POLE)));
            }
        }
    }

    /**
     * Wie das Zelt gehalten und gezeigt wird – für beide Teile gleich (der Gegenstand setzt sie zusammen, das Fußteil einen Block
     * dahinter): im Inventar schräg von vorn mit dem Eingang, in der Hand aufrecht und ganz im Bild.
     */
    private static void tentTransforms(ExtendedModelTemplateBuilder b) {
        // die Mitte des Zelts liegt einen halben Block hinter der des Kopfteils – darum die Verschiebungen
        b.transform(ItemDisplayContext.GUI, t -> t.rotation(25, 325, 0).translation(2.14f, 1.34f, 0).scale(0.465f));
        b.transform(ItemDisplayContext.GROUND, t -> t.rotation(0, 180, 0).translation(0, 2.5f, 2).scale(0.25f));
        // im Rahmen und auf dem Regal von der Seite, der Eingang rechts
        b.transform(ItemDisplayContext.FIXED, t -> t.rotation(0, 90, 0).translation(-3.7f, -1.3f, 0).scale(0.44f));
        b.transform(ItemDisplayContext.ON_SHELF, t -> t.rotation(0, 90, 0).translation(-3.7f, -1.3f, 0).scale(0.44f));
        b.transform(ItemDisplayContext.HEAD, t -> t.rotation(0, 90, 0).translation(-3.7f, 8, 0).scale(0.44f));
        // in der Hand (andere sehen es): aufrecht auf der Hand, der Eingang nach vorn – von vorn sieht man den Eingang mit dem
        // Wimpel, von der Seite die Bahn
        b.transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(75, 180, 0).translation(0, -2, 1.5f).scale(0.25f));
        b.transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(75, 180, 0).translation(0, -2, 1.5f).scale(0.25f));
        // aus eigener Sicht: rechts unten wie ein Block in der Hand (der Fuß unter dem Bildrand), Eingang und Wimpel zum Spieler
        // (links gespiegelt) – höher stünde es wie ein Zelt in der Landschaft
        b.transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(0, 300, 0).translation(2.5f, 2.5f, -1).scale(0.26f));
        b.transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(0, 300, 0).translation(2.5f, 2.5f, -1).scale(0.26f));
    }

    // =====================================================================================
    // Feldküche
    // =====================================================================================

    /** Die Feldküche, mit Eintopf im Kessel oder leer. */
    static ModelTemplate kitchen(boolean stew) {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(WOOD, WOOD_END, POT, POT_INNER, IRON, LOG, LIT, FIRE, STONE);
        if (stew) {
            b.requiredTextureSlot(STEW);
        }
        // die beiden Astgabeln (quer, von West nach Ost) und der Querbalken darin
        for (float x : new float[] {0.5f, 13.5f}) {
            b.element(e -> box(e, x, 0, 7, x + 2, 14, 9, d -> d.getAxis() == Direction.Axis.Y ? WOOD_END : WOOD));
            b.element(e -> box(e, x + 0.25f, 13.5f, 6.25f, x + 1.75f, 16, 7.25f, d -> d.getAxis() == Direction.Axis.Y ? WOOD_END : WOOD));
            b.element(e -> box(e, x + 0.25f, 13.5f, 8.75f, x + 1.75f, 16, 9.75f, d -> d.getAxis() == Direction.Axis.Y ? WOOD_END : WOOD));
        }
        // die Maserung des Querbalkens läuft längs (die Seiten gedreht)
        b.element(e -> e.from(0, 14, 7.25f).to(16, 15.5f, 8.75f).allFaces((d, f) -> {
            if (d.getAxis() == Direction.Axis.X) {
                f.uvs(7.25f, 7.25f, 8.75f, 8.75f).texture(WOOD_END);
            } else {
                f.uvs(6, 0, 7.5f, 16).rotation(Quadrant.R90).texture(WOOD);
            }
        }));
        // Haken, Bügel und Ösen
        b.element(e -> box(e, 7.75f, 12.75f, 7.75f, 8.25f, 14, 8.25f, all(IRON)));
        b.element(e -> box(e, 2.5f, 12.25f, 7.75f, 13.5f, 12.75f, 8.25f, all(IRON)));
        b.element(e -> box(e, 2.5f, 9.5f, 7.75f, 3, 12.75f, 8.25f, all(IRON)));
        b.element(e -> box(e, 13, 9.5f, 7.75f, 13.5f, 12.75f, 8.25f, all(IRON)));
        b.element(e -> box(e, 2.5f, 9.5f, 7.25f, 3.5f, 10.5f, 8.75f, all(IRON)));
        b.element(e -> box(e, 12.5f, 9.5f, 7.25f, 13.5f, 10.5f, 8.75f, all(IRON)));
        // der Kessel: Boden, vier Wände, gerollter Rand
        b.element(e -> box(e, 4.5f, 5.5f, 4.5f, 11.5f, 6.5f, 11.5f, d -> d == Direction.UP ? POT_INNER : POT));
        b.element(e -> box(e, 3.5f, 6.5f, 3.5f, 12.5f, 11.5f, 4.5f, d -> d == Direction.SOUTH ? POT_INNER : POT));
        b.element(e -> box(e, 3.5f, 6.5f, 11.5f, 12.5f, 11.5f, 12.5f, d -> d == Direction.NORTH ? POT_INNER : POT));
        b.element(e -> box(e, 3.5f, 6.5f, 4.5f, 4.5f, 11.5f, 11.5f, d -> d == Direction.EAST ? POT_INNER : POT));
        b.element(e -> box(e, 11.5f, 6.5f, 4.5f, 12.5f, 11.5f, 11.5f, d -> d == Direction.WEST ? POT_INNER : POT));
        b.element(e -> box(e, 3, 11.5f, 3, 13, 12.25f, 4, d -> d == Direction.SOUTH ? POT_INNER : POT));
        b.element(e -> box(e, 3, 11.5f, 12, 13, 12.25f, 13, d -> d == Direction.NORTH ? POT_INNER : POT));
        b.element(e -> box(e, 3, 11.5f, 4, 4, 12.25f, 12, d -> d == Direction.EAST ? POT_INNER : POT));
        b.element(e -> box(e, 12, 11.5f, 4, 13, 12.25f, 12, d -> d == Direction.WEST ? POT_INNER : POT));
        if (stew) {
            b.element(e -> e.from(4.5f, 6.5f, 4.5f).to(11.5f, 10.5f, 11.5f).face(Direction.UP, f -> f.uvs(4.5f, 4.5f, 11.5f, 11.5f).texture(STEW)));
        }
        // die Schöpfkelle lehnt im Kessel, der Stiel über dem vorderen Rand
        b.element(e -> box(e, 9.5f, 7, 5.25f, 10.25f, 15, 6, all(WOOD))
                .rotation(r -> r.origin(9.875f, 7, 5.625f).singleAxis(Direction.Axis.X, -22.5f)));
        // das Feuer: glühendes Bett, zwei Scheite längs, zwei quer darüber, die Flammen
        b.element(e -> e.from(3, 0, 3).to(13, 0.5f, 13).face(Direction.UP, f -> f.uvs(3, 8, 13, 14).texture(LIT)).lightEmission(15));
        for (float x : new float[] {3.5f, 10}) {
            boolean west = x < 8;
            b.element(e -> e.from(x, 0, 2).to(x + 2.5f, 2.5f, 14)
                    .face(Direction.UP, f -> f.uvs(0, 0, 12, 2.5f).rotation(Quadrant.R90).texture(LOG))
                    .face(Direction.NORTH, f -> f.uvs(0, 4, 2.5f, 6.5f).texture(LOG))
                    .face(Direction.SOUTH, f -> f.uvs(0, 4, 2.5f, 6.5f).texture(LOG))
                    .face(west ? Direction.WEST : Direction.EAST, f -> f.uvs(0, 0, 12, 2.5f).texture(LOG))
                    .face(west ? Direction.EAST : Direction.WEST, f -> f.uvs(0, 1, 12, 3.5f).texture(LIT)));
        }
        for (float z : new float[] {3.5f, 10}) {
            boolean north = z < 8;
            b.element(e -> e.from(2, 1.5f, z).to(14, 3.75f, z + 2.5f)
                    .face(Direction.UP, f -> f.uvs(0, 0, 12, 2.25f).texture(LOG))
                    .face(Direction.DOWN, f -> f.uvs(0, 1, 12, 3.25f).texture(LIT))
                    .face(Direction.WEST, f -> f.uvs(0, 4, 2.5f, 6.25f).texture(LOG))
                    .face(Direction.EAST, f -> f.uvs(0, 4, 2.5f, 6.25f).texture(LOG))
                    .face(north ? Direction.NORTH : Direction.SOUTH, f -> f.uvs(0, 0, 12, 2.25f).texture(LOG))
                    .face(north ? Direction.SOUTH : Direction.NORTH, f -> f.uvs(0, 1, 12, 3.25f).texture(LIT)));
        }
        // die Flammen: zwei gekreuzte Flächen über Eck, unter dem Kessel und an seinen Ecken vorbei
        b.element(e -> e.from(-0.5f, 0.5f, 8).to(16.5f, 6.5f, 8)
                .rotation(r -> r.origin(8, 8, 8).singleAxis(Direction.Axis.Y, 45))
                .face(Direction.NORTH, f -> f.uvs(0, 4, 16, 16).texture(FIRE))
                .face(Direction.SOUTH, f -> f.uvs(0, 4, 16, 16).texture(FIRE))
                .lightEmission(15));
        b.element(e -> e.from(8, 0.5f, -0.5f).to(8, 6.5f, 16.5f)
                .rotation(r -> r.origin(8, 8, 8).singleAxis(Direction.Axis.Y, 45))
                .face(Direction.WEST, f -> f.uvs(0, 4, 16, 16).texture(FIRE))
                .face(Direction.EAST, f -> f.uvs(0, 4, 16, 16).texture(FIRE))
                .lightEmission(15));
        // Steine im Kreis (nicht unter den Astgabeln)
        for (float[] s : new float[][] {{1.25f, 1.25f}, {12.75f, 1.25f}, {1.25f, 12.75f}, {12.75f, 12.75f}, {7, 0.75f}, {7, 13.25f}}) {
            b.element(e -> box(e, s[0], 0, s[1], s[0] + 2, 1.5f, s[1] + 2, all(STONE)));
        }
        kitchenTransforms(b);
        return b.build();
    }

    /** Aus eigener Sicht kleiner und höher als ein gewöhnlicher Block – sonst steckten Feuer und Steine unter dem Bildrand. */
    private static void kitchenTransforms(ExtendedModelTemplateBuilder b) {
        b.transform(ItemDisplayContext.GUI, t -> t.rotation(30, 200, 0).translation(0, 0, 0).scale(0.625f));
        b.transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(0, 200, 0).translation(0, 4.5f, 0).scale(0.34f));
        b.transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(0, 200, 0).translation(0, 4.5f, 0).scale(0.34f));
        b.transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(75, 200, 0).translation(0, 2.5f, 0).scale(0.375f));
        b.transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(75, 200, 0).translation(0, 2.5f, 0).scale(0.375f));
    }

    // =====================================================================================

    static void register(BlockModelGenerators blocks) {
        Block tent = Camps.TENT.get();
        Material canvas = tex("tent_canvas");
        TextureMapping head = new TextureMapping().put(CANVAS, canvas).put(INNER, tex("tent_canvas_inner")).put(TRIM, tex("tent_trim"))
                .put(BEDROLL, tex("tent_bedroll")).put(BLANKET, tex("tent_blanket")).put(POLE, vanilla("stripped_spruce_log"))
                .put(END, tex("tent_end")).put(END_INNER, tex("tent_end_inner")).put(TextureSlot.PARTICLE, canvas);
        TextureMapping foot = new TextureMapping().put(CANVAS, canvas).put(INNER, tex("tent_canvas_inner")).put(TRIM, tex("tent_trim"))
                .put(BEDROLL, tex("tent_bedroll")).put(BLANKET, tex("tent_blanket")).put(POLE, vanilla("stripped_spruce_log"))
                .put(DOOR, tex("tent_door"))
                .put(DOOR_INNER, tex("tent_door_inner")).put(PENNANT, tex("tent_pennant")).put(GOLD, vanilla("gold_block"))
                .put(TextureSlot.PARTICLE, canvas);
        Identifier headModel = tentHead(false).createWithSuffix(tent, "_head", head, blocks.modelOutput);
        Identifier footModel = tentFoot(false).createWithSuffix(tent, "_foot", foot, blocks.modelOutput);
        Identifier headOccupied = tentHead(true).createWithSuffix(tent, "_head_occupied", head, blocks.modelOutput);
        Identifier footOccupied = tentFoot(true).createWithSuffix(tent, "_foot_occupied", foot, blocks.modelOutput);
        // wie beim Bett (das Kopfteil im Norden ungedreht), dazu belegt: die Decke über dem Schläfer
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(tent)
                .with(PropertyDispatch.initial(AbstractBedBlock.PART, AbstractBedBlock.OCCUPIED)
                        .select(BedPart.HEAD, false, BlockModelGenerators.plainVariant(headModel))
                        .select(BedPart.HEAD, true, BlockModelGenerators.plainVariant(headOccupied))
                        .select(BedPart.FOOT, false, BlockModelGenerators.plainVariant(footModel))
                        .select(BedPart.FOOT, true, BlockModelGenerators.plainVariant(footOccupied)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        // der Gegenstand: beide Teile, das Fußteil einen Block dahinter (wie beim Bett)
        blocks.itemModelOutput.accept(tent.asItem(), ItemModelUtils.composite(ItemModelUtils.plainModel(headModel),
                ItemModelUtils.plainModel(footModel, new Transformation(new Vector3f(0, 0, 1), null, null, null))));

        Block kitchen = Camps.FIELD_KITCHEN.get();
        Material pot = tex("field_kitchen_pot");
        TextureMapping kitchenTextures = new TextureMapping().put(WOOD, vanilla("stripped_spruce_log")).put(WOOD_END, vanilla("stripped_spruce_log_top"))
                .put(POT, pot).put(POT_INNER, tex("field_kitchen_pot_inner")).put(STEW, tex("field_kitchen_stew")).put(IRON, vanilla("anvil"))
                .put(LOG, vanilla("campfire_log")).put(LIT, vanilla("campfire_log_lit")).put(FIRE, vanilla("campfire_fire"))
                .put(STONE, vanilla("cobblestone")).put(TextureSlot.PARTICLE, pot);
        Identifier empty = kitchen(false).create(kitchen, kitchenTextures, blocks.modelOutput);
        Identifier full = kitchen(true).createWithSuffix(kitchen, "_stew", kitchenTextures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(kitchen)
                .with(PropertyDispatch.initial(FieldKitchenBlock.STEW)
                        .select(false, BlockModelGenerators.plainVariant(empty))
                        .select(true, BlockModelGenerators.plainVariant(full)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(kitchen.asItem(), ItemModelUtils.plainModel(full));

        // die Kriegstrommel (seit 2.0): ihr Modell baut tools/kueche/trommel.py
        Block drum = Camps.WAR_DRUM.get();
        Identifier drumModel = io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("block/war_drum");
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(drum, BlockModelGenerators.plainVariant(drumModel)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(drum.asItem(), ItemModelUtils.plainModel(drumModel));

        fields(blocks);
        memorial(blocks);
    }

    /** Das Ehrenmal (seit 2.0, Teil 10): Die Modelle baut tools/kueche/ehrenmal.py. Der Wächter hängt ganz am mittleren seiner drei Blöcke. */
    private static void memorial(BlockModelGenerators blocks) {
        Block guardian = io.github.sirschrolli.kingdomsatwar.registry.Honour.GUARDIAN_STATUE.get();
        Block tablet = io.github.sirschrolli.kingdomsatwar.registry.Honour.MEMORIAL_TABLET.get();
        Block bowl = io.github.sirschrolli.kingdomsatwar.registry.Honour.FIRE_BOWL.get();
        var statue = net.minecraft.client.data.models.blockstates.MultiPartGenerator.multiPart(guardian);
        var plates = net.minecraft.client.data.models.blockstates.MultiPartGenerator.multiPart(tablet);
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            statue = statue.with(BlockModelGenerators.condition().term(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, side)
                    .term(io.github.sirschrolli.kingdomsatwar.war.honour.GuardianStatueBlock.PART, io.github.sirschrolli.kingdomsatwar.war.honour.GuardianStatueBlock.Part.MIDDLE),
                    turned("block/memorial/guardian", side));
            plates = plates.with(BlockModelGenerators.condition().term(io.github.sirschrolli.kingdomsatwar.war.honour.MemorialTabletBlock.FACING, side), turned("block/memorial/tablet", side));
        }
        blocks.blockStateOutput.accept(statue);
        blocks.blockStateOutput.accept(plates);
        blocks.blockStateOutput.accept(net.minecraft.client.data.models.blockstates.MultiPartGenerator.multiPart(bowl)
                .with(BlockModelGenerators.condition().term(io.github.sirschrolli.kingdomsatwar.war.honour.FireBowlBlock.LIT, true), turned("block/memorial/fire_bowl", net.minecraft.core.Direction.NORTH))
                .with(BlockModelGenerators.condition().term(io.github.sirschrolli.kingdomsatwar.war.honour.FireBowlBlock.LIT, true), turned("block/memorial/fire_bowl_flame", net.minecraft.core.Direction.NORTH))
                .with(BlockModelGenerators.condition().term(io.github.sirschrolli.kingdomsatwar.war.honour.FireBowlBlock.LIT, false),
                        turned("block/memorial/fire_bowl_cold", net.minecraft.core.Direction.NORTH)));
        blocks.itemModelOutput.accept(guardian.asItem(), ItemModelUtils.plainModel(io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("item/memorial/guardian_statue")));
        blocks.itemModelOutput.accept(tablet.asItem(), ItemModelUtils.plainModel(io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("block/memorial/tablet")));
        blocks.itemModelOutput.accept(bowl.asItem(), ItemModelUtils.plainModel(io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("item/memorial/fire_bowl")));
    }

    private static net.minecraft.client.data.models.MultiVariant turned(String model, net.minecraft.core.Direction side) {
        var plain = BlockModelGenerators.plainVariant(io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id(model));
        return switch (side) {
            case EAST -> plain.with(BlockModelGenerators.Y_ROT_90);
            case SOUTH -> plain.with(BlockModelGenerators.Y_ROT_180);
            case WEST -> plain.with(BlockModelGenerators.Y_ROT_270);
            default -> plain;
        };
    }

    /** Was nach einer Feldschlacht liegen bleibt (seit 2.0): Die Modelle baut tools/kueche/schlachtfeld.py. */
    private static void fields(BlockModelGenerators blocks) {
        Block relic = io.github.sirschrolli.kingdomsatwar.registry.Warfields.BATTLE_RELIC.get();
        var parts = net.minecraft.client.data.models.blockstates.MultiPartGenerator.multiPart(relic);
        Block grave = io.github.sirschrolli.kingdomsatwar.registry.Warfields.WAR_GRAVE.get();
        var hill = net.minecraft.client.data.models.blockstates.MultiPartGenerator.multiPart(grave);
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            for (BattleRelicBlock.Kind kind : BattleRelicBlock.Kind.values()) {
                if (kind == BattleRelicBlock.Kind.SHIELD || kind == BattleRelicBlock.Kind.BANNER) {
                    for (net.minecraft.world.item.DyeColor color : net.minecraft.world.item.DyeColor.values()) {
                        parts = parts.with(BlockModelGenerators.condition().term(BattleRelicBlock.FACING, side).term(BattleRelicBlock.KIND, kind).term(BattleRelicBlock.COLOR, color),
                                relic(kind.getSerializedName() + "_" + color.getSerializedName(), side));
                    }
                } else {
                    parts = parts.with(BlockModelGenerators.condition().term(BattleRelicBlock.FACING, side).term(BattleRelicBlock.KIND, kind), relic(kind.getSerializedName(), side));
                }
            }
            parts = parts.with(BlockModelGenerators.condition().term(BattleRelicBlock.FACING, side).term(BattleRelicBlock.GROWN, true), relic("growth", side));
            hill = hill.with(BlockModelGenerators.condition().term(WarGraveBlock.FACING, side).term(WarGraveBlock.OLD, false), relic("grave", side));
            hill = hill.with(BlockModelGenerators.condition().term(WarGraveBlock.FACING, side).term(WarGraveBlock.OLD, true), relic("grave_old", side));
            for (net.minecraft.world.item.DyeColor color : net.minecraft.world.item.DyeColor.values()) {
                hill = hill.with(BlockModelGenerators.condition().term(WarGraveBlock.FACING, side).term(WarGraveBlock.COLOR, color), relic("grave_shield_" + color.getSerializedName(), side));
            }
        }
        blocks.blockStateOutput.accept(parts);
        blocks.blockStateOutput.accept(hill);
        // die großen Trümmer: das Ding selbst, darüber die Tücher und Schilde in der Farbe des Reichs, später das Gras
        var wrecks = net.minecraft.client.data.models.blockstates.MultiPartGenerator.multiPart(io.github.sirschrolli.kingdomsatwar.registry.Warfields.BATTLE_WRECK.get());
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            for (BattleWreckBlock.Kind kind : BattleWreckBlock.Kind.values()) {
                String name = "wreck_" + kind.getSerializedName();
                if (kind == BattleWreckBlock.Kind.PYRE) {
                    for (boolean cold : new boolean[] {false, true}) {
                        wrecks = wrecks.with(BlockModelGenerators.condition().term(BattleWreckBlock.FACING, side).term(BattleWreckBlock.KIND, kind).term(BattleWreckBlock.GROWN, cold),
                                relic(cold ? name + "_cold" : name, side));
                    }
                    continue;
                }
                wrecks = wrecks.with(BlockModelGenerators.condition().term(BattleWreckBlock.FACING, side).term(BattleWreckBlock.KIND, kind), relic(name, side));
                if (kind.painted()) {
                    for (net.minecraft.world.item.DyeColor color : net.minecraft.world.item.DyeColor.values()) {
                        wrecks = wrecks.with(BlockModelGenerators.condition().term(BattleWreckBlock.FACING, side).term(BattleWreckBlock.KIND, kind).term(BattleWreckBlock.COLOR, color),
                                relic(name + "_cloth_" + color.getSerializedName(), side));
                    }
                }
            }
            wrecks = wrecks.with(BlockModelGenerators.condition().term(BattleWreckBlock.FACING, side).term(BattleWreckBlock.GROWN, true), relic("growth", side));
        }
        blocks.blockStateOutput.accept(wrecks);
    }

    private static net.minecraft.client.data.models.MultiVariant relic(String name, net.minecraft.core.Direction side) {
        var plain = BlockModelGenerators.plainVariant(io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("block/relic/" + name));
        return switch (side) {
            case EAST -> plain.with(BlockModelGenerators.Y_ROT_90);
            case SOUTH -> plain.with(BlockModelGenerators.Y_ROT_180);
            case WEST -> plain.with(BlockModelGenerators.Y_ROT_270);
            default -> plain;
        };
    }

    /** Verband und Feldeintopf: flach gezeichnet. */
    static void registerItems(ItemModelGenerators items) {
        items.generateFlatItem(Camps.BANDAGE.get(), ModelTemplates.FLAT_ITEM);
        ModModelProvider.flat(items, Camps.FIELD_STEW.get());
    }

    private static Material vanilla(String name) {
        return new Material(Identifier.withDefaultNamespace("block/" + name));
    }
}
