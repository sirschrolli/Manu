package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.block.garden.RoseArchBlock;
import io.github.sirschrolli.kingdomsatwar.block.garden.TallDecorBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Gardens;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der Gärten (seit 3.2.1): Statuensockel, die vier Statuen aus weißem Kalzit, der Rosenbogen (drei Teile) und die drei
 * Formschnitte. Alles schaut mit der Vorderseite nach Norden (−z) und dreht sich über den Blockzustand. Hohe Stücke tragen ihr ganzes
 * Modell in der unteren Hälfte (bis 32 Pixel hoch); die obere Hälfte hat ein leeres Modell. Im Inventar und in der Hand zeigen
 * sie sich verkleinert wie der Thron.
 */
final class GardenModels {
    /** Kalzit der Statuen. */
    static final TextureSlot MARBLE = TextureSlot.create("marble");
    /** Sockel: Schaft und Gesimse. */
    static final TextureSlot SHAFT = TextureSlot.create("shaft");
    static final TextureSlot LEDGE = TextureSlot.create("ledge");
    /** Rosenbogen und Formschnitt. */
    static final TextureSlot WOOD = TextureSlot.create("wood");
    static final TextureSlot LEAVES = TextureSlot.create("leaves");
    static final TextureSlot ROSES = TextureSlot.create("roses");
    static final TextureSlot BLOSSOM = TextureSlot.create("blossom");
    static final TextureSlot POT = TextureSlot.create("pot");
    static final TextureSlot SOIL = TextureSlot.create("soil");
    static final TextureSlot TRUNK = TextureSlot.create("trunk");

    private GardenModels() {}

    // =====================================================================================
    // Bausteine eines Modells
    // =====================================================================================

    /** Ein Quader (oder eine flache Ebene, wenn {@code z1 == z2}), wahlweise um die Hochachse gedreht. */
    private record Cube(float x1, float y1, float z1, float x2, float y2, float z2, TextureSlot slot, float angle, float ox, float oz) {
        Cube moved(float dy, float scale) {
            return new Cube(8 + (this.x1 - 8) * scale, (this.y1 + dy) * scale, 8 + (this.z1 - 8) * scale, 8 + (this.x2 - 8) * scale,
                    (this.y2 + dy) * scale, 8 + (this.z2 - 8) * scale, this.slot, this.angle, 8 + (this.ox - 8) * scale,
                    8 + (this.oz - 8) * scale);
        }

        boolean plane() {
            return this.z1 == this.z2;
        }
    }

    /** Sammelt die Quader eines Modells. */
    private static final class Shape {
        final List<Cube> cubes = new ArrayList<>();

        Shape box(float x1, float y1, float z1, float x2, float y2, float z2, TextureSlot slot) {
            this.cubes.add(new Cube(x1, y1, z1, x2, y2, z2, slot, 0, 0, 0));
            return this;
        }

        /** Ein Quader und sein Spiegelbild (an x = 8): linke und rechte Seite einer Figur. */
        Shape pair(float x1, float y1, float z1, float x2, float y2, float z2, TextureSlot slot) {
            this.box(x1, y1, z1, x2, y2, z2, slot);
            return this.box(16 - x2, y1, z1, 16 - x1, y2, z2, slot);
        }

        /** Ein Quader, um die Hochachse durch seine Mitte gedreht (für runde Formen: achteckig statt eckig). */
        Shape turned(float x1, float y1, float z1, float x2, float y2, float z2, TextureSlot slot, float angle) {
            this.cubes.add(new Cube(x1, y1, z1, x2, y2, z2, slot, angle, (x1 + x2) / 2, (z1 + z2) / 2));
            return this;
        }

        /** Eine flache Ebene (Ranken, Blüten), {@code width} breit um ({@code cx}, {@code cz}), gedreht um {@code angle}. */
        Shape plane(float cx, float cz, float width, float y1, float y2, TextureSlot slot, float angle) {
            this.cubes.add(new Cube(cx - width / 2, y1, cz, cx + width / 2, y2, cz, slot, angle, cx, cz));
            return this;
        }

        /** Ein kleiner Würfel (eine Rosenblüte) um ({@code x}, {@code y}, {@code z}). */
        Shape bud(float x, float y, float z) {
            return this.box(x - 0.75f, y - 0.75f, z - 0.75f, x + 0.75f, y + 0.75f, z + 0.75f, BLOSSOM);
        }

        Shape add(Shape other, float dy, float scale) {
            for (Cube c : other.cubes) {
                this.cubes.add(c.moved(dy, scale));
            }
            return this;
        }
    }

    private static ModelTemplate template(Shape shape, boolean tall, TextureSlot... slots) {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(slots);
        if (tall) {
            // zwei Blöcke hoch: im Inventar, in der Hand und am Boden kleiner zeigen (wie den Thron)
            b.transform(ItemDisplayContext.GUI, t -> t.rotation(30, 225, 0).translation(0, -3, 0).scale(0.4f))
                    .transform(ItemDisplayContext.FIXED, t -> t.translation(0, -3, 0).scale(0.36f))
                    .transform(ItemDisplayContext.GROUND, t -> t.translation(0, 2, 0).scale(0.2f))
                    // aufrecht in der Hand, die Vorderseite schräg zum Betrachter (ohne Drehung sähe man den Rücken)
                    .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(75, 225, 0).translation(0, 1.5f, 0).scale(0.25f))
                    .transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(75, 135, 0).translation(0, 1.5f, 0).scale(0.25f))
                    .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(0, 225, 0).translation(0, 2.5f, 0).scale(0.17f))
                    .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(0, 135, 0).translation(0, 2.5f, 0).scale(0.17f));
        }
        for (Cube c : shape.cubes) {
            if (c.plane()) {
                b.element(e -> {
                    e.from(c.x1(), c.y1(), c.z1()).to(c.x2(), c.y2(), c.z2());
                    float w = c.x2() - c.x1();
                    float[] u = uv(8 - w / 2, 8 + w / 2);
                    float[] v = uv(16 - (c.y2() - c.y1()), 16);
                    e.face(Direction.NORTH, f -> f.uvs(u[0], v[0], u[1], v[1]).texture(c.slot()));
                    e.face(Direction.SOUTH, f -> f.uvs(u[0], v[0], u[1], v[1]).texture(c.slot()));
                    if (c.angle() != 0) {
                        e.rotation(r -> r.origin(c.ox(), c.y1(), c.oz()).singleAxis(Direction.Axis.Y, c.angle()));
                    }
                });
                continue;
            }
            b.element(e -> {
                e.from(c.x1(), c.y1(), c.z1()).to(c.x2(), c.y2(), c.z2()).allFaces((direction, face) -> {
                    float[] r = switch (direction) {
                        case DOWN -> new float[] {c.x1(), 16 - c.z2(), c.x2(), 16 - c.z1()};
                        case UP -> new float[] {c.x1(), c.z1(), c.x2(), c.z2()};
                        case NORTH -> new float[] {16 - c.x2(), 16 - c.y2(), 16 - c.x1(), 16 - c.y1()};
                        case SOUTH -> new float[] {c.x1(), 16 - c.y2(), c.x2(), 16 - c.y1()};
                        case WEST -> new float[] {c.z1(), 16 - c.y2(), c.z2(), 16 - c.y1()};
                        case EAST -> new float[] {16 - c.z2(), 16 - c.y2(), 16 - c.z1(), 16 - c.y1()};
                    };
                    float[] u = uv(r[0], r[2]);
                    float[] v = uv(r[1], r[3]);
                    face.uvs(u[0], v[0], u[1], v[1]).texture(c.slot());
                });
                if (c.angle() != 0) {
                    e.rotation(r -> r.origin(c.ox(), (c.y1() + c.y2()) / 2, c.oz()).singleAxis(Direction.Axis.Y, c.angle()));
                }
            });
        }
        return b.build();
    }

    /** Ausschnitt in der Textur; größere Seiten werden gestreckt (Stein und Laub sehen gleichmäßig aus). */
    private static float[] uv(float lo, float hi) {
        return hi - lo > 16.0f ? new float[] {0, 16} : BreweryModels.fit(lo, hi);
    }

    /** Das leere Modell der oberen Hälfte (nur Bruchstücke beim Abbauen). */
    private static ModelTemplate empty() {
        return BreweryModels.builder().build();
    }

    // =====================================================================================
    // Sockel und Statuen
    // =====================================================================================

    static ModelTemplate pedestal() {
        Shape s = new Shape()
                .box(0, 0, 0, 16, 2.5f, 16, LEDGE)
                .box(0.75f, 2.5f, 0.75f, 15.25f, 3.5f, 15.25f, LEDGE)
                .box(1.5f, 3.5f, 1.5f, 14.5f, 12.5f, 14.5f, SHAFT)
                .box(0.75f, 12.5f, 0.75f, 15.25f, 13.5f, 15.25f, LEDGE)
                .box(0, 13.5f, 0, 16, 16, 16, LEDGE);
        return template(s, false, SHAFT, LEDGE);
    }

    /** Die Standplatte unter Ritter und König. */
    private static Shape plinth() {
        return new Shape().box(3, 0, 2, 13, 1.5f, 14, MARBLE).box(2, 0, 3, 14, 1.5f, 13, MARBLE);
    }

    /** Ein Ritter im Topfhelm, beide Hände auf dem Knauf des Schwerts, dessen Spitze vor ihm auf der Platte steht; der Schild auf dem Rücken. */
    static ModelTemplate knight() {
        Shape s = plinth()
                .pair(4.5f, 1.5f, 5, 7.5f, 3, 9.5f, MARBLE)              // Eisenschuhe
                .pair(4.75f, 3, 6.25f, 7.25f, 8, 9.25f, MARBLE)          // Beinschienen
                .pair(4.5f, 7.5f, 6, 7.5f, 9, 9, MARBLE)                 // Kniekacheln
                .box(4, 8.5f, 5.5f, 12, 14, 10.5f, MARBLE)               // Wappenrock
                .box(3.75f, 13.5f, 5.25f, 12.25f, 14.75f, 10.75f, MARBLE) // Gürtel
                .box(4.25f, 14.5f, 5.75f, 11.75f, 21, 10.25f, MARBLE)    // Brust
                .pair(2.5f, 19, 5.5f, 5.5f, 21.5f, 10.5f, MARBLE)        // Schulterstücke
                .pair(2.75f, 15, 6.5f, 5, 19.5f, 9.5f, MARBLE)           // Oberarme
                .pair(4, 13.75f, 4, 7, 15.75f, 8, MARBLE)                // Unterarme
                .box(6.25f, 13.75f, 2.6f, 9.75f, 16.25f, 4.9f, MARBLE)   // Hände am Griff
                .box(7.4f, 1.5f, 3.25f, 8.6f, 12.5f, 4.25f, MARBLE)      // Klinge
                .box(5, 12.5f, 3, 11, 13.25f, 4.5f, MARBLE)              // Parierstange
                .box(7.25f, 16.25f, 3, 8.75f, 17.5f, 4.5f, MARBLE)       // Knauf
                .box(4.5f, 14, 10.25f, 11.5f, 19.5f, 11.5f, MARBLE)      // Schild auf dem Rücken
                .box(5.5f, 12, 10.25f, 10.5f, 14, 11.5f, MARBLE)
                .box(6.5f, 10.5f, 10.25f, 9.5f, 12, 11.5f, MARBLE)
                .box(7.5f, 11, 11.5f, 8.5f, 19, 12, MARBLE)              // Kreuz auf dem Schild
                .box(5.5f, 16, 11.5f, 10.5f, 17, 12, MARBLE)
                .box(6, 21, 6.5f, 10, 22, 9.5f, MARBLE)                  // Halsberge
                .box(5.25f, 22, 5.5f, 10.75f, 25, 10.75f, MARBLE)        // Topfhelm, darin der Sehschlitz
                .box(5.5f, 25, 5.75f, 10.5f, 25.75f, 10.5f, MARBLE)
                .box(5.25f, 25.75f, 5.5f, 10.75f, 28, 10.75f, MARBLE)
                .box(7.5f, 28, 6, 8.5f, 28.75f, 10.5f, MARBLE);          // Grat
        return template(s, true, MARBLE);
    }

    /** Ein König im langen Gewand mit Hermelinkragen und Mantel, Krone, Zepter in der Rechten und Reichsapfel in der Linken. */
    static ModelTemplate king() {
        Shape s = plinth()
                .box(3.75f, 1.5f, 4.75f, 12.25f, 8, 11.25f, MARBLE)      // Gewand, unten weit
                .box(4.25f, 8, 5.25f, 11.75f, 14, 10.75f, MARBLE)
                .box(3.5f, 1.5f, 10.5f, 12.5f, 12, 12, MARBLE)           // Mantel hinten bis zum Boden
                .box(3.5f, 12, 10.5f, 12.5f, 20.5f, 12, MARBLE)
                .box(4.1f, 13.5f, 5.1f, 11.9f, 14.5f, 10.9f, MARBLE)     // Gürtel
                .box(4.5f, 14, 5.5f, 11.5f, 20.5f, 10.5f, MARBLE)        // Oberkörper
                .box(3.25f, 19, 4.75f, 12.75f, 21.25f, 11.25f, MARBLE)   // Hermelinkragen
                .pair(2.5f, 14.5f, 6.5f, 4.75f, 19.5f, 9.5f, MARBLE)     // Oberarme
                .pair(2.5f, 13, 4, 4.75f, 15, 8, MARBLE)                 // Unterarme
                .pair(2.5f, 13, 3, 4.75f, 15.5f, 5, MARBLE)              // Hände
                .box(12, 9.5f, 3.6f, 12.75f, 24, 4.35f, MARBLE)          // Zepter
                .box(11.6f, 24, 3.2f, 13.15f, 25.5f, 4.75f, MARBLE)
                .box(12.15f, 25.5f, 3.75f, 12.6f, 26.75f, 4.2f, MARBLE)
                .box(2.4f, 15.5f, 3.15f, 4.85f, 17.75f, 5.6f, MARBLE)    // Reichsapfel mit Kreuz
                .box(3.4f, 17.75f, 4.15f, 3.85f, 19.25f, 4.6f, MARBLE)
                .box(2.9f, 18.25f, 4.15f, 4.35f, 18.7f, 4.6f, MARBLE)
                .box(6.5f, 21, 6.75f, 9.5f, 22, 9.25f, MARBLE)           // Hals
                .box(5.5f, 22, 5.75f, 10.5f, 27, 10.25f, MARBLE)         // Kopf
                .box(6, 20.5f, 5.25f, 10, 23.5f, 6, MARBLE)              // Bart
                .box(5.25f, 22, 9.5f, 10.75f, 26.5f, 10.75f, MARBLE)     // Haar
                .box(5.25f, 26.25f, 5.5f, 10.75f, 27.75f, 10.5f, MARBLE); // Kronreif
        // Zacken der Krone: an den Ecken und in der Mitte jeder Seite
        for (float[] p : new float[][] {{5.25f, 5.5f}, {9.75f, 5.5f}, {5.25f, 9.5f}, {9.75f, 9.5f}}) {
            s.box(p[0], 27.75f, p[1], p[0] + 1, 29.25f, p[1] + 1, MARBLE);
        }
        s.box(7.5f, 27.75f, 5.5f, 8.5f, 29.5f, 6.25f, MARBLE).box(7.5f, 27.75f, 9.75f, 8.5f, 29.5f, 10.5f, MARBLE)
                .box(5.25f, 27.75f, 7.5f, 6, 29.5f, 8.5f, MARBLE).box(10, 27.75f, 7.5f, 10.75f, 29.5f, 8.5f, MARBLE);
        return template(s, true, MARBLE);
    }

    /** Ein sitzender Drache auf einem Felsen: gefaltete Schwingen, der Hals aufgerichtet, Hörner, der Schwanz um die Füße gelegt. */
    static ModelTemplate dragon() {
        Shape s = new Shape()
                .box(1.5f, 0, 1.5f, 14.5f, 2, 14.5f, MARBLE)             // Fels
                .box(3, 2, 9, 13, 3.5f, 14, MARBLE)
                .pair(2.75f, 2, 7.5f, 6.75f, 9, 13.5f, MARBLE)           // Keulen
                .pair(2.5f, 2, 4.5f, 6, 3.5f, 8, MARBLE)                 // Hinterfüße
                .box(4.5f, 6, 6, 11.5f, 16, 13, MARBLE)                  // Leib
                .box(5, 8, 4, 11, 16.5f, 8, MARBLE)                      // Brust
                .pair(4.75f, 2, 3.5f, 6.75f, 10, 6, MARBLE)              // Vorderbeine
                .pair(4.5f, 2, 2.25f, 7, 3.25f, 4.25f, MARBLE)           // Krallen
                .box(6, 15, 5, 10, 20, 9, MARBLE)                        // Hals
                .box(6.25f, 19, 3.5f, 9.75f, 23, 7, MARBLE)
                .box(5.75f, 22, 1.5f, 10.25f, 26, 6.5f, MARBLE)          // Schädel
                .box(6.5f, 22.5f, -1, 9.5f, 25, 2, MARBLE)               // Schnauze
                .box(6.75f, 21.25f, -0.5f, 9.25f, 22.5f, 2.5f, MARBLE)   // Unterkiefer
                .box(5.5f, 25.5f, 1.75f, 10.5f, 26.5f, 3, MARBLE)        // Brauen
                .pair(5.5f, 25.5f, 5.5f, 6.75f, 27.5f, 6.75f, MARBLE)    // Hörner
                .pair(5.25f, 27, 6.5f, 6.25f, 28.75f, 8, MARBLE)
                .pair(2.5f, 13, 8.5f, 4, 25, 10, MARBLE)                 // Schwingen: Knochen, Haut, Spitzen
                .pair(1.75f, 9, 10, 3, 24, 15, MARBLE)
                .pair(2.25f, 25, 8.5f, 3.5f, 27, 9.5f, MARBLE)
                .box(7.5f, 20, 7, 8.5f, 21.5f, 8, MARBLE)                // Rückenzacken
                .box(7.5f, 16, 10.5f, 8.5f, 17.5f, 11.5f, MARBLE)
                .box(7.5f, 13, 12.5f, 8.5f, 14.5f, 13.5f, MARBLE)
                .box(10.5f, 2, 12.5f, 14.5f, 4.5f, 15, MARBLE)           // Schwanz um die rechte Seite nach vorn
                .box(12.5f, 2, 6, 14.75f, 4, 12.5f, MARBLE)
                .box(12.75f, 2, 2.5f, 14.5f, 3.5f, 6, MARBLE)
                .box(11.75f, 2, 0.75f, 14.25f, 3.5f, 2.5f, MARBLE);
        return template(s, true, MARBLE);
    }

    /** Ein sitzender Löwe wie vor einem Tor: aufgerichtet auf den Vorderbeinen, die Mähne, der Schwanz um die Pfoten gelegt. */
    static ModelTemplate lion() {
        Shape s = new Shape()
                .box(2.5f, 0, 1.5f, 13.5f, 1.5f, 14.5f, MARBLE)          // Platte
                .box(2, 0, 2, 14, 1.5f, 14, MARBLE)
                .pair(3.25f, 1.5f, 8, 7, 7.5f, 14, MARBLE)               // Keulen
                .pair(3, 1.5f, 6, 6, 3, 9, MARBLE)                       // Hinterpfoten
                .box(4.25f, 4, 6.5f, 11.75f, 13.5f, 13, MARBLE)          // Leib
                .box(4.75f, 6, 4.5f, 11.25f, 13.5f, 8, MARBLE)           // Brust
                .pair(4.5f, 1.5f, 4, 6.75f, 10, 6.5f, MARBLE)            // Vorderbeine
                .pair(4.25f, 1.5f, 2.5f, 7, 3, 6, MARBLE)                // Vorderpfoten
                .box(3.5f, 11, 5.5f, 12.5f, 20, 10.5f, MARBLE)           // Mähne
                .box(4, 10.5f, 4, 12, 19, 6, MARBLE)
                .box(3, 12.5f, 5, 13, 18.5f, 9.5f, MARBLE)
                .box(5.25f, 12.5f, 2.75f, 10.75f, 18, 4.5f, MARBLE)      // Gesicht
                .box(6.25f, 12.5f, 1.5f, 9.75f, 15.5f, 3, MARBLE)        // Schnauze
                .box(7.25f, 14.75f, 1.25f, 8.75f, 15.75f, 2, MARBLE)     // Nase
                .box(6.75f, 12, 2, 9.25f, 12.75f, 3.5f, MARBLE)          // Kinn
                .box(5.5f, 16.75f, 2.5f, 10.5f, 17.75f, 3, MARBLE)       // Stirn
                .pair(4.75f, 18, 3.75f, 6.25f, 19.5f, 5, MARBLE)         // Ohren
                .box(12.25f, 1.5f, 9, 13.75f, 3, 14, MARBLE)             // Schwanz mit Quaste
                .box(12.5f, 1.5f, 4.5f, 14, 3, 9, MARBLE)
                .box(11.75f, 1.5f, 2.5f, 14.25f, 3.75f, 5, MARBLE);
        return template(s, true, MARBLE);
    }

    // =====================================================================================
    // Rosenbogen
    // =====================================================================================

    /** Pfosten aus dunklem Holz mit Rankrosen über Kreuz. */
    private static Shape posts(float top) {
        Shape s = new Shape().box(0, 0, 6.5f, 2, top, 9.5f, WOOD).box(14, 0, 6.5f, 16, top, 9.5f, WOOD);
        for (float cx : new float[] {1, 15}) {
            s.plane(cx, 8, 6, 0, top, ROSES, 45).plane(cx, 8, 6, 0, top, ROSES, -45);
        }
        return s;
    }

    private static Shape archLower() {
        Shape s = posts(16).box(0, 0, 6, 2.5f, 1, 10, WOOD).box(13.5f, 0, 6, 16, 1, 10, WOOD)
                .box(-0.75f, 4, 5.75f, 3, 7.5f, 10.25f, LEAVES)
                .box(13, 9, 5.75f, 16.75f, 12.5f, 10.25f, LEAVES);
        s.bud(2.9f, 6.5f, 6).bud(-0.8f, 5.5f, 9.2f).bud(2.8f, 4.8f, 10.1f).bud(13, 11.5f, 6.2f).bud(16.7f, 10, 7.4f).bud(14.2f, 12.4f, 10.2f)
                .bud(2.2f, 12, 8.8f).bud(13.8f, 3.5f, 7);
        return s;
    }

    private static Shape archMiddle() {
        Shape s = posts(16)
                .box(-0.75f, 8.5f, 5.5f, 3.25f, 13.5f, 10.5f, LEAVES)
                .box(12.75f, 1.5f, 5.5f, 16.75f, 6.5f, 10.5f, LEAVES)
                .box(12.75f, 12, 5.5f, 16.75f, 16, 10.5f, LEAVES)
                .box(-0.75f, 0.5f, 6, 2.75f, 3.5f, 10, LEAVES);
        s.bud(3.2f, 10.5f, 6.4f).bud(-0.8f, 12.4f, 7.8f).bud(1.6f, 13.4f, 10.4f).bud(2.9f, 2.5f, 9.8f).bud(12.7f, 4.5f, 6)
                .bud(16.7f, 2.5f, 8.6f).bud(14.6f, 6.4f, 10.4f).bud(12.6f, 14.5f, 9.5f).bud(16.6f, 13.6f, 6.4f).bud(15, 15.8f, 5.6f);
        return s;
    }

    private static Shape archUpper() {
        Shape s = new Shape()
                .box(0, 0, 6.5f, 2, 5, 9.5f, WOOD).box(14, 0, 6.5f, 16, 5, 9.5f, WOOD)          // Pfostenenden
                .box(0, 4, 6.5f, 3.5f, 6.5f, 9.5f, WOOD).box(2.5f, 6, 6.5f, 5.5f, 8.5f, 9.5f, WOOD)   // der Bogen
                .box(5, 8, 6.5f, 11, 10, 9.5f, WOOD)
                .box(10.5f, 6, 6.5f, 13.5f, 8.5f, 9.5f, WOOD).box(12.5f, 4, 6.5f, 16, 6.5f, 9.5f, WOOD)
                .box(-0.75f, 2.5f, 5, 4.5f, 8, 11, LEAVES).box(2.5f, 5.5f, 5, 7, 10.5f, 11, LEAVES)    // Laub darüber
                .box(5.5f, 7.5f, 5, 10.5f, 12, 11, LEAVES)
                .box(9, 5.5f, 5, 13.5f, 10.5f, 11, LEAVES).box(11.5f, 2.5f, 5, 16.75f, 8, 11, LEAVES)
                .plane(8, 4.9f, 16, 2, 12.5f, ROSES, 0).plane(8, 11.1f, 16, 2, 12.5f, ROSES, 0);  // Rosen vorn und hinten
        for (float z : new float[] {4.8f, 11.2f}) {
            s.bud(0.5f, 6.5f, z).bud(3, 8.8f, z).bud(5.5f, 10.6f, z).bud(8.2f, 11.6f, z).bud(10.8f, 10.2f, z).bud(13.2f, 8.4f, z)
                    .bud(15.6f, 6, z).bud(1.8f, 3.4f, z).bud(14.4f, 3.6f, z);
        }
        s.bud(4, 10.6f, 8).bud(8, 12.2f, 7).bud(12, 10.8f, 9);
        return s;
    }

    static ModelTemplate arch(RoseArchBlock.Part part) {
        Shape s = switch (part) {
            case LOWER -> archLower();
            case MIDDLE -> archMiddle();
            case UPPER -> archUpper();
        };
        return template(s, false, WOOD, LEAVES, ROSES, BLOSSOM);
    }

    /** Der ganze Bogen für das Inventar: alle drei Teile übereinander, auf zwei Drittel verkleinert (32 Pixel hoch). */
    static ModelTemplate archItem() {
        float k = 2.0f / 3.0f;
        Shape s = new Shape().add(archLower(), 0, k).add(archMiddle(), 16, k).add(archUpper(), 32, k);
        return template(s, true, WOOD, LEAVES, ROSES, BLOSSOM);
    }

    // =====================================================================================
    // Formschnitt
    // =====================================================================================

    /** Der Tontopf mit Rand und Erde. */
    private static Shape pot() {
        return new Shape()
                .box(4.5f, 0, 4.5f, 11.5f, 4, 11.5f, POT)
                .box(4, 4, 4, 12, 5.25f, 5, POT).box(4, 4, 11, 12, 5.25f, 12, POT)
                .box(4, 4, 5, 5, 5.25f, 11, POT).box(11, 4, 5, 12, 5.25f, 11, POT)
                .box(5, 4, 5, 11, 4.75f, 11, SOIL);
    }

    /**
     * Eine Laubkugel um ({@code cy}) mit Halbmesser {@code r}: drei Scheiben übereinander (die mittlere breit und dazu um 45° gedreht,
     * also achteckig) – geschichtet statt ineinander gesteckt, sonst sähe man durch die Lücken im Laub die inneren Flächen.
     */
    private static void ball(Shape s, float cy, float r) {
        float m = r * 0.55f;
        float k = r * 0.7f;
        s.box(8 - k, cy - r, 8 - k, 8 + k, cy - m, 8 + k, LEAVES)
                .box(8 - r, cy - m, 8 - r, 8 + r, cy + m, 8 + r, LEAVES)
                .turned(8 - r * 0.9f, cy - m + 0.25f, 8 - r * 0.9f, 8 + r * 0.9f, cy + m - 0.25f, 8 + r * 0.9f, LEAVES, 45)
                .box(8 - k, cy + m, 8 - k, 8 + k, cy + r, 8 + k, LEAVES);
    }

    static ModelTemplate topiaryBall() {
        Shape s = pot().box(7.25f, 4.75f, 7.25f, 8.75f, 7.5f, 8.75f, TRUNK);
        ball(s, 11.25f, 4.5f);
        return template(s, false, POT, SOIL, TRUNK, LEAVES);
    }

    /** Ein Kegel in Stufen, jede Stufe achteckig (ein gerader und ein gedrehter Quader). */
    static ModelTemplate topiaryCone() {
        Shape s = pot().box(7.25f, 4.75f, 7.25f, 8.75f, 6.5f, 8.75f, TRUNK);
        float[][] tiers = {{5.5f, 6, 11}, {4.5f, 11, 16}, {3.5f, 16, 20.5f}, {2.5f, 20.5f, 24.5f}, {1.5f, 24.5f, 27.5f}, {0.75f, 27.5f, 29.5f}};
        for (float[] t : tiers) {
            s.box(8 - t[0], t[1], 8 - t[0], 8 + t[0], t[2], 8 + t[0], LEAVES);
            if (t[0] > 1) {
                float h = t[0] * 0.92f;
                s.turned(8 - h, t[1] + 0.25f, 8 - h, 8 + h, t[2] - 0.25f, 8 + h, LEAVES, 45);
            }
        }
        return template(s, true, POT, SOIL, TRUNK, LEAVES);
    }

    /** Drei Kugeln übereinander am Stamm, unten die größte. */
    static ModelTemplate topiaryTiers() {
        Shape s = pot().box(7.4f, 4.75f, 7.4f, 8.6f, 26, 8.6f, TRUNK);
        ball(s, 10, 4);
        ball(s, 18.5f, 3);
        ball(s, 25.5f, 2);
        return template(s, true, POT, SOIL, TRUNK, LEAVES);
    }

    // =====================================================================================
    // Anmelden
    // =====================================================================================

    static void register(BlockModelGenerators blocks) {
        // glatter weißer Stein: auf dem rauschigen Kalzit verschwämmen die Formen, auf dem glatten zeichnet sie das Licht
        Material white = vanilla("quartz_block_bottom");
        TextureMapping marble = new TextureMapping().put(MARBLE, white).put(TextureSlot.PARTICLE, vanilla("calcite"));
        TextureMapping marbleEmpty = new TextureMapping().put(TextureSlot.PARTICLE, vanilla("calcite"));

        Block pedestal = Gardens.STATUE_PEDESTAL.get();
        Identifier pedestalModel = pedestal().create(pedestal, new TextureMapping().put(SHAFT, vanilla("stone_bricks"))
                .put(LEDGE, vanilla("smooth_stone")).put(TextureSlot.PARTICLE, vanilla("stone_bricks")), blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(pedestal, BlockModelGenerators.plainVariant(pedestalModel)));
        blocks.registerSimpleItemModel(pedestal, pedestalModel);

        tall(blocks, Gardens.KNIGHT_STATUE.get(), knight(), marble, marbleEmpty);
        tall(blocks, Gardens.KING_STATUE.get(), king(), marble, marbleEmpty);
        tall(blocks, Gardens.DRAGON_STATUE.get(), dragon(), marble, marbleEmpty);
        tall(blocks, Gardens.LION_STATUE.get(), lion(), marble, marbleEmpty);

        // dicht geschnittener Buchs: Moos statt Laub (durch Laub sähe man die inneren Flächen)
        Material leaves = vanilla("moss_block");
        TextureMapping green = new TextureMapping().put(POT, vanilla("terracotta")).put(SOIL, vanilla("rooted_dirt"))
                .put(TRUNK, vanilla("oak_log")).put(LEAVES, leaves).put(TextureSlot.PARTICLE, leaves);
        TextureMapping greenEmpty = new TextureMapping().put(TextureSlot.PARTICLE, leaves);
        Block ball = Gardens.TOPIARY_BALL.get();
        Identifier ballModel = topiaryBall().create(ball, green, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(ball, BlockModelGenerators.plainVariant(ballModel)));
        blocks.registerSimpleItemModel(ball, ballModel);
        tall(blocks, Gardens.TOPIARY_CONE.get(), topiaryCone(), green, greenEmpty);
        tall(blocks, Gardens.TOPIARY_TIERS.get(), topiaryTiers(), green, greenEmpty);

        // die Blütenranken (seit 2.0): je vier Fassungen, gewürfelt nach dem Ort; die Modelle rechnet tools/ranken.py
        for (var holder : Gardens.BLOSSOM_VINES) {
            Block vine = holder.get();
            String name = holder.getId().getPath();
            PropertyDispatch.C1<MultiVariant, Boolean> ends = PropertyDispatch.initial(io.github.sirschrolli.kingdomsatwar.block.garden.BlossomVineBlock.END);
            for (boolean end : new boolean[] {false, true}) {
                net.minecraft.client.renderer.block.dispatch.Variant[] some = new net.minecraft.client.renderer.block.dispatch.Variant[4];
                for (int i = 0; i < some.length; i++) {
                    some[i] = BlockModelGenerators.plainModel(io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("block/garden/" + name + "_" + (end ? "end_" : "") + "abcd".charAt(i)));
                }
                ends.select(end, BlockModelGenerators.variants(some));
            }
            blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(vine).with(ends).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
            String color = name.substring(0, name.indexOf('_'));
            blocks.registerSimpleItemModel(vine, net.minecraft.client.data.models.model.ModelTemplates.FLAT_ITEM.create(net.minecraft.client.data.models.model.ModelLocationUtils.getModelLocation(vine.asItem()),
                    TextureMapping.layer0(new Material(io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("block/garden/blossom_vine_" + color + "_end1"))), blocks.modelOutput));
        }

        Block arch = Gardens.ROSE_ARCH.get();
        TextureMapping archTextures = new TextureMapping().put(WOOD, vanilla("stripped_dark_oak_log")).put(LEAVES, vanilla("flowering_azalea_leaves"))
                .put(ROSES, vanilla("rose_bush_top")).put(BLOSSOM, vanilla("red_wool")).put(TextureSlot.PARTICLE, vanilla("flowering_azalea_leaves"));
        PropertyDispatch.C1<MultiVariant, RoseArchBlock.Part> parts = PropertyDispatch.initial(RoseArchBlock.PART);
        for (RoseArchBlock.Part part : RoseArchBlock.Part.values()) {
            parts.select(part, BlockModelGenerators.plainVariant(arch(part).createWithSuffix(arch, "_" + part.getSerializedName(), archTextures,
                    blocks.modelOutput)));
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(arch).with(parts).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(arch.asItem(), ItemModelUtils.plainModel(archItem().createWithSuffix(arch, "_item", archTextures,
                blocks.modelOutput)));
    }

    /** Ein hoher Block: unten das ganze Modell, oben ein leeres; der Gegenstand zeigt das ganze Modell. */
    private static void tall(BlockModelGenerators blocks, Block block, ModelTemplate template, TextureMapping textures, TextureMapping empty) {
        Identifier full = template.create(block, textures, blocks.modelOutput);
        Identifier top = empty().createWithSuffix(block, "_top", empty, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(TallDecorBlock.HALF)
                        .select(DoubleBlockHalf.LOWER, BlockModelGenerators.plainVariant(full))
                        .select(DoubleBlockHalf.UPPER, BlockModelGenerators.plainVariant(top)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleItemModel(block, full);
    }

    private static Material vanilla(String name) {
        return new Material(Identifier.withDefaultNamespace("block/" + name));
    }
}
