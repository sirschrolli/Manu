package io.github.sirschrolli.kingdomsatwar.client.beast;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * Die Haut der Creeper (seit 2.0). Form, Gesicht und Bild stehen nicht in der Mod: Beim ersten Anblick holt sie sich Modell und Textur aus dem Minecraft des
 * Spielers (auch aus seinem Ressourcenpaket), lässt helle Bildpunkte ein wenig vorstehen und Augen und Maul einsinken, färbt sie nach der Gegend um
 * ({@link CreeperTint}) und legt sie um die Knochen aus {@code beast/creeper_<art>.beast}. Dort stehen nur die Einzelheiten – Moos, Stacheln, Eiszapfen – und
 * die Bewegungen.
 */
public final class CreeperHide {
    private static final Identifier SKIN = Identifier.withDefaultNamespace("textures/entity/creeper/creeper.png");
    /** Wie weit die Bildpunkte vorstehen (Modelleinheiten), nach ihrer Helligkeit. */
    private static final float[] LIFT = {0.0f, 0.22f, 0.44f, 0.68f};
    /** So tief liegen Augen und Maul. */
    private static final float SUNK = -0.62f;
    /** … und das Leuchten darin. */
    private static final float EMBER = -0.40f;
    /** So weit steckt ein Stück Leib im nächsten, damit beim Biegen keine Lücke klafft. */
    private static final float NECK = 1.4f;
    private static final float INSET = 0.36f;
    private static final String[] SPINE = {"brust", "bauch", "taille", "huefte"};

    private static final Map<String, BeastShape> DRESSED = new HashMap<>();
    private static final List<Identifier> TEXTURES = new ArrayList<>();
    private static int counter;

    private CreeperHide() {}

    /** Der Creeper dieser Art („wald“, „riese“ …) mit der Haut aus dem Spiel. */
    public static BeastShape of(String kind) {
        BeastShape shape = DRESSED.get(kind);
        if (shape == null) {
            shape = dress(kind);
            DRESSED.put(kind, shape);
        }
        return shape;
    }

    /** Neue Ressourcen: Beim nächsten Anblick wird alles neu geschneidert. */
    public static void reset() {
        for (Identifier texture : TEXTURES) {
            Minecraft.getInstance().getTextureManager().release(texture);
        }
        TEXTURES.clear();
        DRESSED.clear();
    }

    private static BeastShape dress(String kind) {
        BeastShape bare = BeastShape.of("creeper_" + kind);
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        try (NativeImage skin = read(resources, SKIN)) {
            List<Patch> patches = new Tailor(bare, skin, CreeperTint.of(kind)).cut();
            int count = bare.details.length;
            BeastShape.Detail[] details = new BeastShape.Detail[count];
            Identifier[] textures = new Identifier[count];
            Identifier[] glows = new Identifier[count];
            for (int d = 0; d < count; d++) {
                try (NativeImage own = read(resources, bare.texture(d)); NativeImage shine = read(resources, bare.glow(d))) {
                    Sheet sheet = new Sheet(bare, d, own.getWidth(), own.getHeight());
                    for (Patch patch : patches) {
                        sheet.sew(patch, d);
                    }
                    details[d] = sheet.detail();
                    textures[d] = register(kind + "_" + d, sheet.paint(own, false));
                    glows[d] = register(kind + "_" + d + "_glow", sheet.paint(shine, true));
                }
            }
            return new BeastShape(bare, bare.name + "+", details, textures, glows);
        } catch (IOException | RuntimeException error) {
            KingdomsAtWar.LOGGER.error("Der Creeper {} bekommt keine Haut", kind, error);
            return bare;
        }
    }

    private static NativeImage read(ResourceManager resources, Identifier id) throws IOException {
        try (InputStream in = resources.open(id)) {
            return NativeImage.read(in);
        }
    }

    private static Identifier register(String name, NativeImage image) {
        Identifier id = KingdomsAtWar.id("dynamic/creeper_" + counter++);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "kingdomsatwar creeper " + name, image));
        TEXTURES.add(id);
        return id;
    }

    // =====================================================================================
    // Zuschneiden: aus dem Modell des Spiels werden Flicken für die Knochen
    // =====================================================================================

    /**
     * Ein rechteckiger Flicken: an welchem Knochen, auf welcher Seite (−x, +x, −y, +y, −z, +z), wo er liegt (Modelleinheiten; a und b sind die beiden Achsen in
     * der Fläche) und je Bildpunkt Farbe, Leuchten und Höhe.
     */
    private static final class Patch {
        final int bone;
        final int side;
        final float plane;
        final float a0;
        final float b0;
        final float cellA;
        final float cellB;
        final int na;
        final int nb;
        final int[] color;
        final float[] glow;
        final float[] lift;
        /** Nur nah zu sehen (Hälse und Deckel). */
        boolean flat;
        /** Das Leuchten in Augen und Maul. */
        boolean ember;

        Patch(int bone, int side, float plane, float a0, float b0, float cellA, float cellB, int na, int nb) {
            this.bone = bone;
            this.side = side;
            this.plane = plane;
            this.a0 = a0;
            this.b0 = b0;
            this.cellA = cellA;
            this.cellB = cellB;
            this.na = na;
            this.nb = nb;
            this.color = new int[na * nb];
            this.glow = new float[na * nb];
            this.lift = new float[na * nb];
        }

        float way() {
            return (this.side & 1) == 0 ? -1.0f : 1.0f;
        }

        int axis() {
            return this.side >> 1;
        }
    }

    /** Eine Seite eines Quaders, wie Minecraft sie zeichnet. */
    private static final class Face {
        String part = "";
        int side;
        float plane;
        float a0;
        float b0;
        float cellA;
        float cellB;
        int na;
        int nb;
        int[] color = new int[0];
        float[] light = new float[0];
        boolean[] dark = new boolean[0];
        float midX;
        float midZ;

        /** Läuft die Höhe (y) entlang der ersten Achse der Fläche? */
        boolean upright() {
            return this.side >> 1 == 0;
        }
    }

    private static final class Tailor {
        private final BeastShape bare;
        private final NativeImage skin;
        private final CreeperTint tint;
        private final List<Face> faces = new ArrayList<>();
        private float[] ranks = new float[0];

        Tailor(BeastShape bare, NativeImage skin, CreeperTint tint) {
            this.bare = bare;
            this.skin = skin;
            this.tint = tint;
        }

        List<Patch> cut() {
            ModelPart root = Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.CREEPER);
            root.visit(new PoseStack(), (pose, path, index, cube) -> {
                Vector3f at = new Vector3f();
                for (ModelPart.Polygon polygon : cube.polygons) {
                    ModelPart.Vertex[] corners = polygon.vertices();
                    if (corners.length != 4) {
                        continue;
                    }
                    float[][] c = new float[4][];
                    for (int i = 0; i < 4; i++) {
                        pose.pose().transformPosition(corners[i].worldX(), corners[i].worldY(), corners[i].worldZ(), at);
                        c[i] = new float[] {at.x * 16.0f, at.y * 16.0f, at.z * 16.0f, corners[i].u(), corners[i].v()};
                    }
                    Face face = this.face(path, c, pose.transformNormal(polygon.normal().x(), polygon.normal().y(), polygon.normal().z(), new Vector3f()));
                    if (face != null) {
                        this.faces.add(face);
                    }
                }
            });
            if (this.faces.isEmpty()) {
                throw new IllegalStateException("kein Creeper im Spiel gefunden");
            }
            this.judge();
            List<Patch> out = new ArrayList<>();
            for (Face face : this.faces) {
                this.lay(face, out);
            }
            return out;
        }

        /** Liest eine Seite: wo sie liegt und welche Farbe jeder Bildpunkt hat (bei feinen Paketen höchstens zwei Punkte je Modelleinheit). */
        private Face face(String path, float[][] c, Vector3f normal) {
            int axis = Math.abs(normal.x) > 0.7f ? 0 : Math.abs(normal.y) > 0.7f ? 1 : 2;
            int one = axis == 0 ? 1 : 0;
            int two = axis == 2 ? 1 : 2;
            float[] low = {1.0e9f, 1.0e9f, 1.0e9f};
            float[] high = {-1.0e9f, -1.0e9f, -1.0e9f};
            for (float[] corner : c) {
                for (int i = 0; i < 3; i++) {
                    low[i] = Math.min(low[i], corner[i]);
                    high[i] = Math.max(high[i], corner[i]);
                }
            }
            float la = high[one] - low[one];
            float lb = high[two] - low[two];
            if (la < 0.5f || lb < 0.5f) {
                return null;
            }
            float[] origin = nearest(c, one, two, low[one], low[two]);
            float[] alongA = nearest(c, one, two, high[one], low[two]);
            float[] alongB = nearest(c, one, two, low[one], high[two]);
            int width = this.skin.getWidth();
            int height = this.skin.getHeight();
            float texels = (Math.abs(alongA[3] - origin[3]) * width + Math.abs(alongA[4] - origin[4]) * height) / la;
            int fine = texels > 1.5f ? 2 : 1;
            Face face = new Face();
            face.part = path;
            face.side = axis * 2 + (normal.get(axis) > 0.0f ? 1 : 0);
            face.plane = (low[axis] + high[axis]) * 0.5f;
            face.a0 = low[one];
            face.b0 = low[two];
            face.na = Math.max(1, Math.round(la)) * fine;
            face.nb = Math.max(1, Math.round(lb)) * fine;
            face.cellA = la / face.na;
            face.cellB = lb / face.nb;
            face.midX = (low[0] + high[0]) * 0.5f;
            face.midZ = (low[2] + high[2]) * 0.5f;
            face.color = new int[face.na * face.nb];
            face.light = new float[face.color.length];
            face.dark = new boolean[face.color.length];
            int samples = Math.max(1, Math.min(8, Math.round(texels / fine)));
            for (int i = 0; i < face.na; i++) {
                for (int j = 0; j < face.nb; j++) {
                    float r = 0.0f;
                    float g = 0.0f;
                    float b = 0.0f;
                    float n = 0.0f;
                    for (int s = 0; s < samples * samples; s++) {
                        float fa = (i + (s / samples + 0.5f) / samples) / face.na;
                        float fb = (j + (s % samples + 0.5f) / samples) / face.nb;
                        float u = origin[3] + (alongA[3] - origin[3]) * fa + (alongB[3] - origin[3]) * fb;
                        float v = origin[4] + (alongA[4] - origin[4]) * fa + (alongB[4] - origin[4]) * fb;
                        int argb = this.skin.getPixel(Mth.clamp((int) (u * width), 0, width - 1), Mth.clamp((int) (v * height), 0, height - 1));
                        if (argb >>> 24 > 25) {
                            r += argb >> 16 & 255;
                            g += argb >> 8 & 255;
                            b += argb & 255;
                            n++;
                        }
                    }
                    int at = i * face.nb + j;
                    if (n > 0.0f) {
                        face.color[at] = Math.round(r / n) << 16 | Math.round(g / n) << 8 | Math.round(b / n);
                    }
                    face.light[at] = light(face.color[at]);
                }
            }
            return face;
        }

        private static float[] nearest(float[][] corners, int one, int two, float a, float b) {
            float[] best = corners[0];
            float least = Float.MAX_VALUE;
            for (float[] corner : corners) {
                float d = Math.abs(corner[one] - a) + Math.abs(corner[two] - b);
                if (d < least) {
                    least = d;
                    best = corner;
                }
            }
            return best;
        }

        /** Findet Augen und Maul (die dunklen Punkte vorn am Kopf) und ordnet alle übrigen nach ihrer Helligkeit. */
        private void judge() {
            float[] all = this.sorted(false);
            float middle = all[all.length / 2];
            for (Face face : this.faces) {
                if (face.side == 4 && face.part.contains("head")) {
                    for (int i = 0; i < face.light.length; i++) {
                        face.dark[i] = face.light[i] < middle * 0.42f;
                    }
                }
            }
            this.ranks = this.sorted(true);
        }

        private float[] sorted(boolean withoutDark) {
            int n = 0;
            float[] all = new float[this.faces.stream().mapToInt(face -> face.light.length).sum()];
            for (Face face : this.faces) {
                for (int i = 0; i < face.light.length; i++) {
                    if (!withoutDark || !face.dark[i]) {
                        all[n++] = face.light[i];
                    }
                }
            }
            all = Arrays.copyOf(all, Math.max(1, n));
            Arrays.sort(all);
            return all;
        }

        /** Der wievielte Anteil aller Bildpunkte dunkler ist (0 bis 1). */
        private float rank(float light) {
            int low = Arrays.binarySearch(this.ranks, light);
            int at = low < 0 ? -low - 1 : low;
            int end = at;
            while (at > 0 && this.ranks[at - 1] == light) {
                at--;
            }
            while (end < this.ranks.length && this.ranks[end] == light) {
                end++;
            }
            return Mth.clamp((at + end) * 0.5f / this.ranks.length, 0.0f, 1.0f);
        }

        // ---------------------------------------------------------------- auf die Knochen legen

        private int bone(String name) {
            int bone = this.bare.bone(name);
            if (bone < 0) {
                throw new IllegalStateException(this.bare.name + " hat keinen Knochen " + name);
            }
            return bone;
        }

        private void lay(Face face, List<Patch> out) {
            boolean lying = face.side >> 1 == 1;
            if (face.part.contains("head")) {
                Patch patch = this.patch(face, this.bone("kopf"), 0, face.na, 0, face.nb);
                out.add(patch);
                if (face.side == 4) {
                    this.ember(face, true, out);
                    this.ember(face, false, out);
                }
                return;
            }
            String[] bones = SPINE;
            if (face.part.contains("leg")) {
                String leg = (face.midZ < 0.0f ? "v" : "h") + (face.midX > 0.0f ? "l" : "r");
                bones = new String[] {"ober_" + leg, "unter_" + leg};
            }
            if (lying) {
                out.add(this.patch(face, this.bone(bones[face.side == 2 ? 0 : bones.length - 1]), 0, face.na, 0, face.nb));
                return;
            }
            // von oben nach unten auf die Knochen verteilt (y zeigt nach unten)
            int rows = face.upright() ? face.na : face.nb;
            for (int k = 0; k < bones.length; k++) {
                int from = Math.round(rows * k / (float) bones.length);
                int to = Math.round(rows * (k + 1) / (float) bones.length);
                if (to <= from) {
                    continue;
                }
                int bone = this.bone(bones[k]);
                out.add(face.upright() ? this.patch(face, bone, from, to, 0, face.nb) : this.patch(face, bone, 0, face.na, from, to));
                if (k > 0) {
                    out.add(this.neck(face, bone, from));
                }
                if (face.side == 4 || face.side == 5) {
                    this.lids(face, bone, from, to, k > 0, k < bones.length - 1, out);
                }
            }
        }

        private Patch patch(Face face, int bone, int i0, int i1, int j0, int j1) {
            Patch patch = new Patch(bone, face.side, face.plane, face.a0 + i0 * face.cellA, face.b0 + j0 * face.cellB, face.cellA, face.cellB, i1 - i0, j1 - j0);
            CreeperTint.Dab dab = new CreeperTint.Dab();
            for (int i = i0; i < i1; i++) {
                for (int j = j0; j < j1; j++) {
                    int from = i * face.nb + j;
                    int to = (i - i0) * patch.nb + j - j0;
                    if (face.dark[from]) {
                        patch.color[to] = this.tint.dark(face.color[from], face.light[from]);
                        patch.lift[to] = SUNK;
                        continue;
                    }
                    float rank = this.rank(face.light[from]);
                    float[] at = place(face, i, j);
                    dab.set(face.color[from], rank);
                    this.tint.paint(dab, at[0], at[1], at[2], face.side);
                    float level = this.smooth(face, i, j, rank);
                    boolean edge = i == 0 || j == 0 || i == face.na - 1 || j == face.nb - 1;
                    float lift = LIFT[level < 0.30f ? 0 : level < 0.60f ? 1 : level < 0.84f ? 2 : 3] + dab.lift;
                    patch.color[to] = dab.color;
                    patch.glow[to] = dab.glow;
                    patch.lift[to] = edge ? Mth.clamp(lift, 0.0f, 0.44f) : Mth.clamp(lift, -0.4f, 0.9f);
                }
            }
            return patch;
        }

        /** Etwas von den Nachbarn: Es sollen kleine Schollen vorstehen, nicht lauter einzelne Nadeln. */
        private float smooth(Face face, int i, int j, float rank) {
            float sum = 0.0f;
            int n = 0;
            for (int k = 0; k < 4; k++) {
                int x = i + (k == 0 ? 1 : k == 1 ? -1 : 0);
                int y = j + (k == 2 ? 1 : k == 3 ? -1 : 0);
                if (x >= 0 && y >= 0 && x < face.na && y < face.nb && !face.dark[x * face.nb + y]) {
                    sum += this.rank(face.light[x * face.nb + y]);
                    n++;
                }
            }
            return n == 0 ? rank : rank * 0.72f + sum / n * 0.28f;
        }

        /** Wo ein Bildpunkt im ganzen Creeper liegt (Modelleinheiten). */
        private static float[] place(Face face, float i, float j) {
            float a = face.a0 + (i + 0.5f) * face.cellA;
            float b = face.b0 + (j + 0.5f) * face.cellB;
            return switch (face.side >> 1) {
                case 0 -> new float[] {face.plane, a, b};
                case 1 -> new float[] {a, face.plane, b};
                default -> new float[] {a, b, face.plane};
            };
        }

        /** Der Hals eines Stücks: etwas schmaler steckt es im nächsten darüber. */
        private Patch neck(Face face, int bone, int row) {
            boolean upright = face.upright();
            float top = upright ? face.a0 + row * face.cellA : face.b0 + row * face.cellB;
            int across = upright ? face.nb : face.na;
            float width = across * (upright ? face.cellB : face.cellA) - 2.0f * INSET;
            float start = (upright ? face.b0 : face.a0) + INSET;
            float plane = face.plane - ((face.side & 1) == 0 ? -INSET : INSET);
            float high = NECK + 0.3f;
            Patch patch = upright ? new Patch(bone, face.side, plane, top - NECK, start, high, width / across, 1, across) : new Patch(bone, face.side, plane, start, top - NECK, width / across, high, across, 1);
            for (int c = 0; c < across; c++) {
                int from = upright ? row * face.nb + c : c * face.nb + row;
                patch.color[c] = shade(this.plain(face, from), 0.62f);
            }
            patch.flat = true;
            return patch;
        }

        /** Boden und Deckel eines Stücks (bläht sich eines auf, sieht man seinen Rand). */
        private void lids(Face face, int bone, int from, int to, boolean top, boolean bottom, List<Patch> out) {
            // (nur einmal je Quader: die vordere Seite weiß, wie breit er ist; die Tiefe kennt die Nachbarseite)
            if (face.side != 4) {
                return;
            }
            Face next = null;
            for (Face other : this.faces) {
                if (other.side == 1 && other.part.equals(face.part)) {
                    next = other;
                }
            }
            if (next == null) {
                return;
            }
            float depth = next.nb * next.cellB;
            float width = face.na * face.cellA;
            for (int k = 0; k < 2; k++) {
                if (k == 0 ? !top : !bottom) {
                    continue;
                }
                int row = k == 0 ? from : to - 1;
                Patch lid = new Patch(bone, 2 + k, face.b0 + (k == 0 ? from : to) * face.cellB, face.a0, next.b0, width / face.na, depth, face.na, 1);
                for (int c = 0; c < face.na; c++) {
                    lid.color[c] = shade(this.plain(face, c * face.nb + row), 0.74f);
                }
                lid.flat = true;
                out.add(lid);
            }
        }

        private int plain(Face face, int at) {
            CreeperTint.Dab dab = new CreeperTint.Dab();
            dab.set(face.color[at], this.rank(face.light[at]) * 0.6f);
            this.tint.ramp(dab);
            return dab.color;
        }

        /** Das Leuchten in den Augen ({@code eyes}) oder im Maul: Es liegt auf eigenen Knochen und geht mit ihnen an und aus. */
        private void ember(Face face, boolean eyes, List<Patch> out) {
            int bone = this.bare.bone(eyes ? "augen" : "rachen");
            if (bone < 0) {
                return;
            }
            Patch patch = new Patch(bone, face.side, face.plane, face.a0, face.b0, face.cellA, face.cellB, face.na, face.nb);
            float middle = (face.na - 1) * 0.5f;
            boolean any = false;
            Arrays.fill(patch.lift, Float.NaN);
            for (int i = 0; i < face.na; i++) {
                for (int j = 0; j < face.nb; j++) {
                    int at = i * face.nb + j;
                    if (!face.dark[at] || j < face.nb / 2 != eyes) {
                        continue;
                    }
                    any = true;
                    // zur Mitte hin am hellsten
                    float hot = eyes ? 1.0f - Math.min(1.0f, Math.abs(Math.abs(i - middle) - face.na * 0.19f) / (face.na * 0.25f)) : 1.0f - Math.abs(i - middle) / (face.na * 0.5f);
                    patch.color[at] = this.tint.ember(eyes, hot * (eyes ? 1.0f : 0.9f));
                    patch.glow[at] = eyes ? 1.0f : 0.55f + 0.45f * hot;
                    patch.lift[at] = EMBER;
                }
            }
            if (any) {
                patch.ember = true;
                out.add(patch);
            }
        }
    }

    private static float light(int rgb) {
        return (0.30f * (rgb >> 16 & 255) + 0.59f * (rgb >> 8 & 255) + 0.11f * (rgb & 255)) / 255.0f;
    }

    static int shade(int rgb, float k) {
        return Math.clamp(Math.round((rgb >> 16 & 255) * k), 0, 255) << 16 | Math.clamp(Math.round((rgb >> 8 & 255) * k), 0, 255) << 8 | Math.clamp(Math.round((rgb & 255) * k), 0, 255);
    }

    // =====================================================================================
    // Nähen: aus Flicken werden Vierecke, und alle Farben kommen in ein Bild mit den Einzelheiten
    // =====================================================================================

    /** Ein Stück des neuen Bilds. */
    private record Block(int x, int y, int width, int height, int[] color, float[] glow) {}

    private static final class Sheet {
        private final BeastShape bare;
        private final BeastShape.Detail from;
        private final int ownWidth;
        private final int ownHeight;
        private final int width;
        private final float[] rest;
        private final List<Block> blocks = new ArrayList<>();
        private final Growing[][] quads;
        private final Growing[][] lit;
        private int shelfX;
        private int shelfY;
        private int shelfHeight;

        Sheet(BeastShape bare, int detail, int ownWidth, int ownHeight) {
            this.bare = bare;
            this.from = bare.details[detail];
            this.ownWidth = ownWidth;
            this.ownHeight = ownHeight;
            this.width = Math.max(ownWidth, 128);
            this.shelfY = ownHeight;
            int count = bare.bones.length;
            this.rest = new float[count * 3];
            this.quads = new Growing[count][6];
            this.lit = new Growing[count][6];
            for (int i = 0; i < count; i++) {
                BeastShape.Bone bone = bare.bones[i];
                int p = bone.parent() * 3;
                this.rest[i * 3] = bone.x() + (p < 0 ? 0.0f : this.rest[p]);
                this.rest[i * 3 + 1] = bone.y() + (p < 0 ? 0.0f : this.rest[p + 1]);
                this.rest[i * 3 + 2] = bone.z() + (p < 0 ? 0.0f : this.rest[p + 2]);
                for (int s = 0; s < 6; s++) {
                    this.quads[i][s] = new Growing();
                    this.lit[i][s] = new Growing();
                }
            }
        }

        /** Legt ein Stück Bild in die nächste freie Reihe. */
        private Block block(int width, int height) {
            if (this.shelfX + width > this.width) {
                this.shelfX = 0;
                this.shelfY += this.shelfHeight;
                this.shelfHeight = 0;
            }
            Block block = new Block(this.shelfX, this.shelfY, width, height, new int[width * height], new float[width * height]);
            this.shelfX += width;
            this.shelfHeight = Math.max(this.shelfHeight, height);
            this.blocks.add(block);
            return block;
        }

        void sew(Patch patch, int detail) {
            int na = patch.na;
            int nb = patch.nb;
            if (patch.flat && detail > 1) {
                return;
            }
            float[] lift = patch.lift.clone();
            for (int i = 0; i < lift.length; i++) {
                if (patch.ember) {
                    lift[i] = detail > 1 && !Float.isNaN(lift[i]) ? 0.06f : lift[i];               // (aus der Ferne ist das Gesicht glatt)
                } else if (detail == 1 && !patch.flat) {
                    lift[i] = lift[i] < -0.5f ? lift[i] : lift[i] > 0.35f ? 0.5f : 0.0f;
                } else if (detail > 1) {
                    lift[i] = 0.0f;
                }
            }
            Block top = this.block(nb, na);
            for (int i = 0; i < na; i++) {
                for (int j = 0; j < nb; j++) {
                    int at = i * nb + j;
                    float dim = patch.glow[at] > 0.0f || patch.flat || patch.ember ? 1.0f : 1.0f - this.pit(lift, na, nb, i, j) * 0.34f;
                    top.color()[at] = shade(patch.color[at], dim);
                    top.glow()[at] = patch.glow[at];
                }
            }
            this.tops(patch, lift, top);
            if (!patch.flat && !patch.ember && detail < 2) {
                this.walls(patch, lift);
            }
        }

        /** Wie tief ein Bildpunkt zwischen höheren Nachbarn liegt. */
        private float pit(float[] lift, int na, int nb, int i, int j) {
            float sum = 0.0f;
            for (int k = 0; k < 8; k++) {
                int x = i + (k < 3 ? -1 : k < 6 ? 1 : 0);
                int y = j + (k == 0 || k == 3 || k == 6 ? -1 : k == 2 || k == 5 || k == 7 ? 1 : 0);
                if (x >= 0 && y >= 0 && x < na && y < nb) {
                    sum += Math.max(0.0f, lift[x * nb + y] - lift[i * nb + j]) * (k == 0 || k == 2 || k == 3 || k == 5 ? 0.09f : 0.16f);
                }
            }
            return Math.min(1.0f, sum);
        }

        /** Die Oberseiten: gleich hohe Nachbarn werden zu einem Viereck. */
        private void tops(Patch patch, float[] lift, Block block) {
            int na = patch.na;
            int nb = patch.nb;
            boolean[] done = new boolean[na * nb];
            for (int i = 0; i < na; i++) {
                for (int j = 0; j < nb; j++) {
                    int at = i * nb + j;
                    if (done[at] || Float.isNaN(lift[at])) {
                        continue;
                    }
                    int wide = 1;
                    while (j + wide < nb && this.same(patch, lift, done, at, at + wide)) {
                        wide++;
                    }
                    int high = 1;
                    grow:
                    while (i + high < na) {
                        for (int k = 0; k < wide; k++) {
                            if (!this.same(patch, lift, done, at, at + high * nb + k)) {
                                break grow;
                            }
                        }
                        high++;
                    }
                    for (int x = 0; x < high; x++) {
                        Arrays.fill(done, at + x * nb, at + x * nb + wide, true);
                    }
                    this.quad(patch.bone, patch.side, patch.plane + patch.way() * lift[at], patch.a0 + i * patch.cellA, patch.b0 + j * patch.cellB, high * patch.cellA, wide * patch.cellB,
                            block.x() + j, block.y() + i, wide, high, patch.glow[at] > 0.0f);
                }
            }
        }

        private boolean same(Patch patch, float[] lift, boolean[] done, int a, int b) {
            return !done[b] && lift[a] == lift[b] && patch.glow[a] > 0.0f == patch.glow[b] > 0.0f;
        }

        /** Die Seitenwände zwischen verschieden hohen Nachbarn und am Rand. */
        private void walls(Patch patch, float[] lift) {
            int na = patch.na;
            int nb = patch.nb;
            // dieselben Farben zweimal: einmal längs, einmal quer – je nachdem, wie das Bild auf der Wand laufen muss
            Block along = this.block(nb, na);
            Block across = this.block(na, nb);
            for (int i = 0; i < na; i++) {
                for (int j = 0; j < nb; j++) {
                    int at = i * nb + j;
                    int color = shade(patch.color[at], patch.glow[at] > 0.0f ? 0.8f : 0.76f);
                    along.color()[at] = color;
                    across.color()[j * na + i] = color;
                }
            }
            int axis = patch.axis();
            int axisA = axis == 0 ? 1 : 0;
            int axisB = axis == 2 ? 1 : 2;
            // Wände quer zu a, sie laufen entlang b
            for (int i = 0; i <= na; i++) {
                for (int j = 0; j < nb; ) {
                    float low = i == 0 ? 0.0f : lift[(i - 1) * nb + j];
                    float high = i == na ? 0.0f : lift[i * nb + j];
                    int end = j + 1;
                    while (end < nb && (i == 0 ? 0.0f : lift[(i - 1) * nb + end]) == low && (i == na ? 0.0f : lift[i * nb + end]) == high) {
                        end++;
                    }
                    // am Rand zählt nur, was vorsteht
                    if (low != high && !(i == 0 && high < 0.0f) && !(i == na && low < 0.0f)) {
                        int row = low > high ? i - 1 : i;
                        boolean turned = axisB < axis;
                        float run = patch.b0 + j * patch.cellB;
                        float length = (end - j) * patch.cellB;
                        this.wall(patch, axisA, low > high, patch.a0 + i * patch.cellA, axisB, run, length, Math.min(low, high), Math.max(low, high),
                                turned ? across.x() + row : along.x() + j, turned ? across.y() + j : along.y() + row, turned ? 1 : end - j, turned ? end - j : 1);
                    }
                    j = end;
                }
            }
            // Wände quer zu b, sie laufen entlang a
            for (int j = 0; j <= nb; j++) {
                for (int i = 0; i < na; ) {
                    float low = j == 0 ? 0.0f : lift[i * nb + j - 1];
                    float high = j == nb ? 0.0f : lift[i * nb + j];
                    int end = i + 1;
                    while (end < na && (j == 0 ? 0.0f : lift[end * nb + j - 1]) == low && (j == nb ? 0.0f : lift[end * nb + j]) == high) {
                        end++;
                    }
                    if (low != high && !(j == 0 && high < 0.0f) && !(j == nb && low < 0.0f)) {
                        int column = low > high ? j - 1 : j;
                        boolean turned = axisA > axis;
                        float run = patch.a0 + i * patch.cellA;
                        float length = (end - i) * patch.cellA;
                        this.wall(patch, axisB, low > high, patch.b0 + j * patch.cellB, axisA, run, length, Math.min(low, high), Math.max(low, high),
                                turned ? across.x() + i : along.x() + column, turned ? across.y() + column : along.y() + i, turned ? end - i : 1, turned ? 1 : end - i);
                    }
                    i = end;
                }
            }
        }

        /** Eine Wand: quer zu {@code wall}, sie läuft entlang {@code run} und reicht in die Tiefe von {@code low} bis {@code high}. */
        private void wall(Patch patch, int wall, boolean positive, float at, int run, float start, float length, float low, float high, int u, int v, int w, int h) {
            float e0 = patch.way() > 0.0f ? patch.plane + low : patch.plane - high;
            float deep = high - low;
            if (run < patch.axis()) {
                this.quad(patch.bone, wall * 2 + (positive ? 1 : 0), at, start, e0, length, deep, u, v, w, h, false);
            } else {
                this.quad(patch.bone, wall * 2 + (positive ? 1 : 0), at, e0, start, deep, length, u, v, w, h, false);
            }
        }

        /** Ein Viereck: Ebene, Anfang und Länge entlang der beiden Achsen (Modelleinheiten im ganzen Creeper), sein Stück im Bild (Bildpunkte). */
        private void quad(int bone, int side, float plane, float a, float b, float la, float lb, int u, int v, int w, int h, boolean glows) {
            int axis = side >> 1;
            int one = axis == 0 ? 1 : 0;
            int two = axis == 2 ? 1 : 2;
            float[] q = {(plane - this.rest[bone * 3 + axis]) / 16.0f, (a - this.rest[bone * 3 + one]) / 16.0f, (b - this.rest[bone * 3 + two]) / 16.0f, la / 16.0f, lb / 16.0f,
                    u + 0.02f, v + 0.02f, u + w - 0.02f, v + h - 0.02f};
            this.quads[bone][side].add(q);
            if (glows) {
                this.lit[bone][side].add(q);
            }
        }

        private int height() {
            return this.shelfY + this.shelfHeight;
        }

        /** Alles zusammen: die Einzelheiten aus der Datei und die Haut. */
        BeastShape.Detail detail() {
            int height = this.height();
            int count = this.bare.bones.length;
            float[][][] all = new float[count][6][];
            float[][][] glow = new float[count][6][];
            int total = 0;
            for (int i = 0; i < count; i++) {
                for (int s = 0; s < 6; s++) {
                    all[i][s] = this.join(this.from.quads()[i][s], this.quads[i][s], height);
                    glow[i][s] = this.join(this.from.glow()[i][s], this.lit[i][s], height);
                    total += all[i][s].length / 9;
                }
            }
            return new BeastShape.Detail(this.width, height, all, glow, total);
        }

        private float[] join(float[] own, Growing hide, int height) {
            float[] out = new float[own.length + hide.size];
            float u = this.ownWidth / (float) this.width;
            float v = this.ownHeight / (float) height;
            for (int i = 0; i < own.length; i += 9) {
                System.arraycopy(own, i, out, i, 5);
                out[i + 5] = own[i + 5] * u;
                out[i + 6] = own[i + 6] * v;
                out[i + 7] = own[i + 7] * u;
                out[i + 8] = own[i + 8] * v;
            }
            for (int i = 0; i < hide.size; i += 9) {
                int o = own.length + i;
                System.arraycopy(hide.data, i, out, o, 5);
                out[o + 5] = hide.data[i + 5] / this.width;
                out[o + 6] = hide.data[i + 6] / height;
                out[o + 7] = hide.data[i + 7] / this.width;
                out[o + 8] = hide.data[i + 8] / height;
            }
            return out;
        }

        NativeImage paint(NativeImage own, boolean glow) {
            NativeImage image = new NativeImage(this.width, Math.max(1, this.height()), true);
            for (int y = 0; y < own.getHeight(); y++) {
                for (int x = 0; x < own.getWidth(); x++) {
                    image.setPixel(x, y, own.getPixel(x, y));
                }
            }
            for (Block block : this.blocks) {
                for (int i = 0; i < block.color().length; i++) {
                    int alpha = glow ? Math.clamp(Math.round(block.glow()[i] * 255.0f), 0, 255) : 255;
                    image.setPixel(block.x() + i % block.width(), block.y() + i / block.width(), alpha == 0 ? 0 : alpha << 24 | block.color()[i]);
                }
            }
            return image;
        }
    }

    /** Eine wachsende Reihe von Vierecken. */
    private static final class Growing {
        float[] data = new float[90];
        int size;

        void add(float[] quad) {
            if (this.size + quad.length > this.data.length) {
                this.data = Arrays.copyOf(this.data, this.data.length * 2);
            }
            System.arraycopy(quad, 0, this.data, this.size, quad.length);
            this.size += quad.length;
        }
    }
}
