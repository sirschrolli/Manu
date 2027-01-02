package io.github.sirschrolli.kingdomsatwar.client.beast;

/** Was von einem geformten Wesen in diesem Bild zu sehen ist: die Lage seiner Knochen, wie hell es leuchtet, wie genau es gezeichnet wird. */
public final class BeastPose {
    public final BeastShape shape;
    /** Je Knochen {@link BeastShape#STEP} Zahlen, wie in {@link BeastShape}. */
    public final float[] bones;
    /** Hängt nichts mehr zusammen? Dann stehen in {@link #bones} Orte im Modell statt Versätze am Elternknochen. */
    public boolean loose;
    public float glow = 1.0f;
    /** Nummer der Feinheit (0: die feinste). */
    public int detail;
    /** Darf weggelassen werden, was dem Auge abgewandt ist? */
    public boolean cull;

    public BeastPose(BeastShape shape) {
        this.shape = shape;
        this.bones = shape.rest();
    }

    /** Eine Haltung aus einer Bewegung, ohne Übergänge (Geschosse, Felder am Boden). */
    public BeastPose play(String clip, float t) {
        BeastShape.Clip found = this.shape.clip(clip, "ruhe");
        found.sample(t, this.bones);
        this.glow = found.glow(t);
        return this;
    }

    /** Wählt die Feinheit nach dem Abstand zum Auge ({@code size}: wie viel größer als ein gewöhnliches Wesen es ist). */
    public BeastPose detail(double distanceSq, float size) {
        double d = distanceSq / Math.max(0.05, size * size);
        int wanted = d < 13.0 * 13.0 ? 0 : d < 36.0 * 36.0 ? 1 : 2;
        this.detail = Math.min(wanted, this.shape.details.length - 1);
        return this;
    }
}
