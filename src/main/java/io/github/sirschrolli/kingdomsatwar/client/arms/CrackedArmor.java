package io.github.sirschrolli.kingdomsatwar.client.arms;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Rüstung bekommt Risse (seit 2.0): Ist sie halb verbraucht, ziehen sich feine Risse durch das Metall, bei einem Viertel verzweigen sie sich, kurz vor dem Ende
 * brechen Stücke heraus. Das gilt für jede Rüstung, auch die von Minecraft und anderen Mods – aus ihrem Bild und den gezeichneten Rissen
 * ({@code textures/misc/armor_damage.png}, tools/ruestung_risse.py) entsteht nebenher ein neues.
 */
public final class CrackedArmor {
    /** Ab so viel Verbrauch gilt die erste, zweite, dritte Stufe. */
    private static final float[] STAGES = {0.50f, 0.75f, 0.90f};
    /** Die gezeichneten Risse: viermal so fein wie das Bild einer Rüstung von Minecraft, drei Stufen untereinander. */
    private static final int W = 256;
    private static final int H = 128;
    private static final Identifier MASK = KingdomsAtWar.id("textures/misc/armor_damage.png");
    /** Die 3D-Teile aller Rüstungen liegen auf einem Bogen: Er bekommt überall feine Kratzer. */
    private static final int PARTS = -1;

    private record Key(Identifier texture, int stage, boolean whole) {}

    private static final class Entry {
        final CompletableFuture<@Nullable NativeImage> work;
        @Nullable Identifier texture;
        boolean failed;

        Entry(CompletableFuture<@Nullable NativeImage> work) {
            this.work = work;
        }
    }

    private static final Map<Key, Entry> KNOWN = new HashMap<>();
    private static int counter;

    private CrackedArmor() {}

    /** Wie mitgenommen dieses Rüstungsteil aussieht: 0 (heil) bis 3. */
    public static int stage(ItemStack stack) {
        if (stack.isEmpty() || !stack.isDamageableItem()) {
            return 0;
        }
        float used = stack.getDamageValue() / (float) stack.getMaxDamage();
        return used >= STAGES[2] ? 3 : used >= STAGES[1] ? 2 : used >= STAGES[0] ? 1 : 0;
    }

    /** So viel verbraucht, dass es die Stufe {@code stage} zeigt (für die Rüstungen der Gegner: Da zählt ihr Leben). */
    static ItemStack worn(ItemStack stack, int stage) {
        if (stage <= 0 || stack.isEmpty() || !stack.isDamageableItem() || stage(stack) >= stage) {
            return stack;
        }
        ItemStack copy = stack.copy();
        copy.setDamageValue(Math.min(copy.getMaxDamage() - 1, (int) Math.ceil(copy.getMaxDamage() * (STAGES[stage - 1] + 0.02f))));
        return copy;
    }

    /** Das Bild mit Rissen – oder das heile, solange noch gerechnet wird (aufgerufen von EquipmentLayerRendererMixin). */
    public static Identifier texture(ItemStack stack, Identifier texture) {
        int stage = stage(stack);
        if (stage == 0 || !ModClientConfig.ARMOR_BREAKS.get()) {
            return texture;
        }
        // (Verzierungen liegen als eigene Schicht darüber: Über einem Loch schwebten sie in der Luft)
        return painted(new Key(texture, stage, stack.has(DataComponents.TRIM)));
    }

    /** Der Bogen mit den 3D-Teilen (Schulterstücke, Helmbusch, Hörner …), zerkratzt, sobald die Rüstung Risse hat. */
    public static Identifier parts(ItemStack stack, Identifier texture) {
        return stage(stack) == 0 || !ModClientConfig.ARMOR_BREAKS.get() ? texture : painted(new Key(texture, PARTS, true));
    }

    /** Ist dieses 3D-Teil schon abgebrochen? Bei der zweiten Stufe die linke Seite, bei der dritten auch die rechte und was der Helm trägt. */
    public static boolean gone(ItemStack stack, String bone) {
        return ModClientConfig.ARMOR_BREAKS.get() && gone(stage(stack), bone);
    }

    static boolean gone(int stage, String bone) {
        return stage >= 2 && bone.startsWith("left_") || stage >= 3 && (bone.startsWith("right_") || bone.equals("head"));
    }

    private static Identifier painted(Key key) {
        Identifier texture = key.texture;
        Entry entry = KNOWN.computeIfAbsent(key, k -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            return new Entry(CompletableFuture.supplyAsync(() -> k.stage == PARTS ? scratch(resources, k) : paint(resources, k), Util.backgroundExecutor()));
        });
        if (entry.texture == null && !entry.failed && entry.work.isDone()) {
            NativeImage image = entry.work.join();
            if (image == null) {
                entry.failed = true;
            } else {
                entry.texture = KingdomsAtWar.id("dynamic/cracked_" + counter++);
                Minecraft.getInstance().getTextureManager().register(entry.texture, new DynamicTexture(() -> "kingdomsatwar cracked armour", image));
            }
        }
        return entry.texture == null ? texture : entry.texture;
    }

    static void clear() {
        for (Entry entry : KNOWN.values()) {
            if (entry.texture != null) {
                Minecraft.getInstance().getTextureManager().release(entry.texture);
            } else {
                entry.work.thenAccept(image -> {
                    if (image != null) {
                        image.close();
                    }
                });
            }
        }
        KNOWN.clear();
    }

    private static @Nullable NativeImage read(ResourceManager resources, Identifier id) {
        try (InputStream in = resources.open(id)) {
            return NativeImage.read(in);
        } catch (IOException | RuntimeException error) {
            return null;                                                                // (ein Bild, das eine andere Mod erst im Spiel malt)
        }
    }

    /** Legt die Risse auf ein Rüstungsbild. Das grobe Bild von Minecraft wird dafür vierfach vergrößert, damit sie fein bleiben. */
    private static @Nullable NativeImage paint(ResourceManager resources, Key key) {
        NativeImage image = read(resources, key.texture);
        NativeImage mask = read(resources, MASK);
        if (image == null || mask == null || mask.getWidth() != W || mask.getHeight() != H * 3 || image.getWidth() < W / 4) {
            if (image != null) {
                image.close();
            }
            if (mask != null) {
                mask.close();
            }
            return null;
        }
        int times = Math.max(1, W / image.getWidth());
        int width = image.getWidth() * times;
        int height = image.getHeight() * times;
        NativeImage out = new NativeImage(width, height, true);
        try (image; mask) {
            int row = H * (key.stage - 1);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int p = image.getPixel(x / times, y / times);
                    if (p >>> 24 == 0) {
                        continue;
                    }
                    int m = mask.getPixel(x * W / width % W, row + y * W / width % H);
                    boolean gone = (m >> 8 & 255) > 127;
                    if (gone && !key.whole) {
                        continue;
                    }
                    int dark = m >> 16 & 255;
                    float light = gone || dark > 200 ? 0.30f : dark > 60 ? 0.48f : (m & 255) > 127 ? 1.30f : 1.0f;
                    out.setPixel(x, y, tint(p, light));
                }
            }
        }
        return out;
    }

    /** Feine Kratzer über einen ganzen Bogen, doppelt so fein wie er selbst. */
    private static @Nullable NativeImage scratch(ResourceManager resources, Key key) {
        NativeImage image = read(resources, key.texture);
        if (image == null) {
            return null;
        }
        int width = image.getWidth() * 2;
        int height = image.getHeight() * 2;
        byte[] cut = new byte[width * height];
        Random random = new Random(0x53434841L);
        for (int n = width * height / 150; n > 0; n--) {
            int x = random.nextInt(width);
            int y = random.nextInt(height);
            double way = random.nextDouble() * Math.PI * 2.0;
            for (int length = 3 + random.nextInt(6); length > 0; length--) {
                int at = Math.floorMod(y, height) * width + Math.floorMod(x, width);
                cut[at] = 1;
                int below = Math.floorMod(y + 1, height) * width + Math.floorMod(x + 1, width);
                cut[below] = cut[below] == 0 ? 2 : cut[below];
                way += (random.nextDouble() - 0.5) * 0.9;
                x += (int) Math.round(Math.cos(way));
                y += (int) Math.round(Math.sin(way));
            }
        }
        NativeImage out = new NativeImage(width, height, true);
        try (image) {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int p = image.getPixel(x / 2, y / 2);
                    if (p >>> 24 != 0) {
                        int mark = cut[y * width + x];
                        out.setPixel(x, y, tint(p, mark == 1 ? 0.45f : mark == 2 ? 1.25f : 0.96f));
                    }
                }
            }
        }
        return out;
    }

    private static int tint(int p, float light) {
        return light == 1.0f ? p : p & 0xFF000000 | shade(p >> 16 & 255, light) << 16 | shade(p >> 8 & 255, light) << 8 | shade(p & 255, light);
    }

    private static int shade(int c, float light) {
        return Math.clamp(Math.round(c * light), 0, 255);
    }
}
