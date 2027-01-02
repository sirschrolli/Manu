package io.github.sirschrolli.kingdomsatwar.client.model;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Die beiden Modelle der Truppen (seit 2.0): {@code gear} – ein ganzer Kleiderschrank voller Rüstungen, Helme und Waffen – und
 * {@code folk} – Köpfe, Haar, Bärte, bloße Haut. Zusammen sind das zweitausend Quader; darum stehen sie nicht als Quelltext da, sondern als
 * kleine Datei in {@code assets/kingdomsatwar/troop} (erzeugt von tools/entitygen/rulers/truppen_export.py).
 */
public final class TroopGeometry {
    private static final int MAGIC = 0x4B474531;

    private TroopGeometry() {}

    public static LayerDefinition gear() {
        return load("gear");
    }

    public static LayerDefinition folk() {
        return load("folk");
    }

    /** Was nur die eigenen Soldaten tragen: Spieß, Streitkolben, Hammer, Werkzeug und die Rangzeichen (tools/entitygen/rulers/truppen_eigen.py). */
    public static LayerDefinition own() {
        return load("own");
    }

    /** Was nur Räuber und Piraten tragen: Bartaxt, Entermesser, Kopftuch, Schlapphut, Ringelhemd, Beutesack, Eisen (tools/entitygen/rulers/truppen_raeuber.py). */
    public static LayerDefinition rogue() {
        return load("rogue");
    }

    /** Was Bürger, Dorfbewohner und Händler tragen: Kittel, Mieder, lange Röcke, Strohhut, Kopftuch, Schürzen, ihr Werkzeug (tools/entitygen/rulers/truppen_volk.py). */
    public static LayerDefinition civil() {
        return load("civil");
    }

    /** Was nur die Kämpfer der Großen Arena tragen (tools/entitygen/rulers/truppen_arena.py). */
    public static LayerDefinition arena() {
        return load("arena");
    }

    private static LayerDefinition load(String name) {
        String path = "/assets/kingdomsatwar/troop/" + name + ".geo";
        try (InputStream raw = TroopGeometry.class.getResourceAsStream(path)) {
            if (raw == null) {
                throw new IOException("fehlt: " + path);
            }
            DataInputStream in = new DataInputStream(new BufferedInputStream(raw, 1 << 16));
            if (in.readInt() != MAGIC) {
                throw new IOException("kein Modell: " + path);
            }
            int width = in.readUnsignedShort();
            int height = in.readUnsignedShort();
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition[] parts = new PartDefinition[in.readUnsignedShort()];
            for (int i = 0; i < parts.length; i++) {
                String bone = in.readUTF();
                int parent = in.readShort();
                PartPose pose = PartPose.offsetAndRotation(in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat());
                CubeListBuilder cubes = CubeListBuilder.create();
                int count = in.readUnsignedShort();
                for (int c = 0; c < count; c++) {
                    int u = in.readUnsignedShort();
                    int v = in.readUnsignedShort();
                    float x = in.readFloat();
                    float y = in.readFloat();
                    float z = in.readFloat();
                    int w = in.readUnsignedShort();
                    int h = in.readUnsignedShort();
                    int d = in.readUnsignedShort();
                    cubes.texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(in.readFloat(), in.readFloat(), in.readFloat()));
                }
                parts[i] = (parent < 0 ? mesh.getRoot() : parts[parent]).addOrReplaceChild(bone, cubes, pose);
            }
            return LayerDefinition.create(mesh, width, height);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
