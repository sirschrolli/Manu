package io.github.sirschrolli.kingdomsatwar.client.beast;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Eine Spinne oder Echse für das Bild: dazu, wie sie auf ihrer Fläche liegt. */
public class CrawlerState extends BeastState {
    /** Sie liegt nicht gewöhnlich am Boden: Dann gelten diese Achsen und dieser Punkt der Fläche (vom Ort des Wesens aus). */
    public boolean leans;
    public final Quaternionf basis = new Quaternionf();
    public Vec3 ground = Vec3.ZERO;
    /** So lang ist ihr Faden nach oben (Blöcke; 0: keiner), und wo er an ihr beginnt (vom Ort des Wesens aus). */
    public float thread;
    public Vec3 spinner = Vec3.ZERO;
}
