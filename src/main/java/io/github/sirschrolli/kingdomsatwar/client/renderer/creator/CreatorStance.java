package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Wo jeder Knochen eines geformten Dings ({@link CreatorShape}) gerade liegt: Ort, Drehung mit und ohne Maßstab, und ob man ihn sieht. */
class CreatorStance {
    final CreatorShape shape;
    final Vector3f[] place;
    final boolean[] shown;
    /** Welche Gestalt leuchtet (1 bis 3; je Viereck steht, in welcher es leuchtet). */
    int form = 1;
    /** Kleinere Vierecke werden weggelassen (Modelleinheiten). */
    float smallest;
    /** Darf weggelassen werden, was dem Auge abgewandt ist? */
    boolean cull;
    protected final Matrix3f[] shapes;
    protected final Matrix3f[] turns;
    protected final Quaternionf q = new Quaternionf();
    protected final Matrix3f local = new Matrix3f();

    CreatorStance(CreatorShape shape) {
        this.shape = shape;
        int n = shape.bones.length;
        this.place = new Vector3f[n];
        this.shown = new boolean[n];
        this.shapes = new Matrix3f[n];
        this.turns = new Matrix3f[n];
        for (int i = 0; i < n; i++) {
            this.place[i] = new Vector3f();
            this.shapes[i] = new Matrix3f();
            this.turns[i] = new Matrix3f();
            this.shown[i] = true;
        }
    }

    /** Was ein Knochen zu seiner Ruhelage dazubekommt. */
    interface Mover {
        /** {@code turn}: seine Ruhedrehung, hier weiterdrehen; zurück kommt seine Größe (0: nicht zu sehen). */
        float move(int bone, String name, Quaternionf turn, Vector3f place);
    }

    /** Rechnet alle Knochen aus der Ruhelage und dem, was {@code mover} dazutut. */
    void pose(@Nullable Mover mover) {
        for (int b = 0; b < this.shape.bones.length; b++) {
            CreatorShape.Bone bone = this.shape.bones[b];
            int p = bone.parent();
            Vector3f at = this.place[b].set(bone.x(), bone.y(), bone.z());
            this.q.set(bone.qx(), bone.qy(), bone.qz(), bone.qw());
            float size = mover == null ? 1.0f : mover.move(b, bone.name(), this.q, at);
            this.shown[b] = size > 0.001f && (p < 0 || this.shown[p]);
            if (p >= 0) {
                this.shapes[p].transform(at).add(this.place[p]);
            }
            this.set(b, p, size, size, size);
        }
    }

    /** Setzt den Knochen {@code b} mit der Drehung {@link #q} unter seinen Elternknochen {@code p}. */
    protected final void set(int b, int p, float sx, float sy, float sz) {
        this.local.set(this.q);
        if (p >= 0) {
            this.turns[p].mul(this.local, this.turns[b]);
            this.shapes[p].mul(this.local, this.shapes[b]);
        } else {
            this.turns[b].set(this.local);
            this.shapes[b].set(this.local);
        }
        if (sx != 1.0f || sy != 1.0f || sz != 1.0f) {
            this.shapes[b].scale(sx, sy, sz);
        }
    }

    /** Die Drehung eines Knochens im Modell, mit seinem Maßstab. */
    Matrix3f shape(int bone) {
        return this.shapes[bone];
    }

    /** … und ohne ihn. */
    Matrix3f turn(int bone) {
        return this.turns[bone];
    }

    /** Wo eine Stelle an einem Knochen gerade ist (Modelleinheiten); {@code null}, wenn er nicht zu sehen ist. */
    @Nullable Vector3f where(int bone, float x, float y, float z) {
        return bone < 0 || !this.shown[bone] ? null : this.shapes[bone].transform(new Vector3f(x, y, z)).add(this.place[bone]);
    }
}
