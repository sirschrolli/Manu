package io.github.sirschrolli.kingdomsatwar.client.arms;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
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
    private static final int W = 64;
    private static final int H = 32;
    private static final Identifier MASK = KingdomsAtWar.id("textures/misc/armor_damage.png");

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
        Key key = new Key(texture, stage, stack.has(DataComponents.TRIM));
        Entry entry = KNOWN.computeIfAbsent(key, k -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            return new Entry(CompletableFuture.supplyAsync(() -> paint(resources, k), Util.backgroundExecutor()));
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

    private static @Nullable NativeImage paint(ResourceManager resources, Key key) {
        NativeImage image = read(resources, key.texture);
        NativeImage mask = read(resources, MASK);
        if (image == null || mask == null || mask.getWidth() != W || mask.getHeight() != H * 3 || image.getWidth() < W) {
            if (image != null) {
                image.close();
            }
            if (mask != null) {
                mask.close();
            }
            return null;
        }
        try (mask) {
            int row = H * (key.stage - 1);
            int f = image.getWidth() / W;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int p = image.getPixel(x, y);
                    if (p >>> 24 == 0) {
                        continue;
                    }
                    int u = x / f % W;
                    int v = y / f % H;
                    int m = mask.getPixel(u, row + v);
                    boolean gone = (m >> 8 & 255) > 127;
                    if (gone && !key.whole) {
                        image.setPixel(x, y, 0);
                        continue;
                    }
                    float light = gone ? 0.42f : (m >> 16 & 255) > 127 ? 0.34f : rim(mask, u, v, row) ? 0.55f : (m & 255) > 127 ? 1.28f : 1.0f;
                    if (light != 1.0f) {
                        image.setPixel(x, y, p & 0xFF000000 | shade(p >> 16 & 255, light) << 16 | shade(p >> 8 & 255, light) << 8 | shade(p & 255, light));
                    }
                }
            }
        }
        return image;
    }

    /** Liegt daneben eine Lücke? */
    private static boolean rim(NativeImage mask, int u, int v, int row) {
        return gone(mask, u + 1, v, row) || gone(mask, u - 1, v, row) || gone(mask, u, v + 1, row) || gone(mask, u, v - 1, row);
    }

    private static boolean gone(NativeImage mask, int u, int v, int row) {
        return (mask.getPixel(Math.floorMod(u, W), row + Math.floorMod(v, H)) >> 8 & 255) > 127;
    }

    private static int shade(int c, float light) {
        return Math.clamp(Math.round(c * light), 0, 255);
    }
}
