package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.kitchen.KitchenScreen;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.util.Mth;

/**
 * Spielt die Minispiele der Tische von Hand (2.0, Vorführung {@code handspiel}): Er sieht in das laufende Spiel hinein, bewegt aber nur die Maus und drückt die Taste,
 * genau wie ein Mensch – so fällt auf, wenn ein Spiel auf Maus oder Taste nicht richtig hört. Einmal je Tick gerufen; die Punkte stehen im Protokoll.
 */
final class HandPlayer {
    private HandPlayer() {}

    /** Drückt gerade? */
    private static boolean down;
    private static float aimX;
    private static float aimY;
    /** So viele Ticks steht die Maus schon dort. */
    private static int still;

    static void reset() {
        down = false;
        still = 0;
        aimX = -99.0f;
        aimY = -99.0f;
    }

    /** Läuft gerade ein Spiel (keine Titelkarte, nicht zwischen zwei Spielen)? */
    private static Object running(KitchenScreen screen) {
        if (!get(screen, "mode").toString().equals("PLAYING") || number(screen, "intro") > 0.0f || number(screen, "between") >= 0.0f) {
            return null;
        }
        return ((List<?>) get(screen, "games")).get((int) number(screen, "gameIndex"));
    }

    static void tick(Minecraft minecraft) {
        if (!(minecraft.gui.screen() instanceof KitchenScreen screen)) {
            return;
        }
        Object game = running(screen);
        if (game == null) {
            hold(minecraft, screen, false);
            return;
        }
        float time = number(game, "time");
        switch (game.getClass().getSimpleName()) {
            case "GrillGame" -> {
                Object best = null;
                for (Object piece : (List<?>) get(game, "pieces")) {
                    if (!(boolean) get(piece, "gone") && number(piece, "moving") < 0.0f && (best == null || number(piece, "done") > number(best, "done"))) {
                        best = piece;
                    }
                }
                if (best != null) {
                    aim(minecraft, number(best, "x"), number(best, "y"));
                    click(minecraft, screen, still >= 2 && number(best, "done") >= 0.88f);
                }
            }
            case "SurgeGame" -> {
                Object big = null;
                for (Object bubble : (List<?>) get(game, "bubbles")) {
                    if (big == null || number(bubble, "age") / number(bubble, "life") > number(big, "age") / number(big, "life")) {
                        big = bubble;
                    }
                }
                aim(minecraft, 142.0f + (big == null ? 0.0f : number(big, "u") * 82.0f), 74.0f + (big == null ? 0.0f : number(big, "v") * 54.0f));
            }
            case "ShoveGame" -> {
                int next = (int) number(game, "next");
                float[][] targets = (float[][]) get(game, "targets");
                if (next < targets.length) {
                    aim(minecraft, targets[next][0], 120.0f);
                    boolean charging = (boolean) get(game, "charging");
                    boolean ready = Math.abs(number(game, "peelX") - targets[next][0]) < 1.5f && number(game, "wait") <= 0.0f && number(game, "sliding") < 0.0f
                            && number(game, "baking") < 0.0f;
                    hold(minecraft, screen, charging ? call(game, "reach") > targets[next][1] + 3.0f : ready && !down);
                } else {
                    hold(minecraft, screen, false);
                }
            }
            case "TurnGame" -> {
                float[] done = (float[]) get(game, "done");
                float below = 0.0f;
                for (int i = 0; i < done.length; i++) {
                    if (Math.abs(Mth.wrapDegrees(i * 360.0f / done.length + number(game, "angle"))) > 150.0f) {
                        below = Math.max(below, done[i]);
                    }
                }
                aim(minecraft, 142.0f, 70.0f);
                hold(minecraft, screen, below > 0.30f + 0.55f * Math.min(1.0f, time / 10.0f));
            }
            case "RollGame" -> {
                float[] goal = (float[]) get(game, "goal");
                float[] radius = (float[]) get(game, "radius");
                int worst = 0;
                for (int i = 0; i < goal.length; i++) {
                    if (goal[i] - radius[i] > goal[worst] - radius[worst]) {
                        worst = i;
                    }
                }
                float w = worst * Mth.TWO_PI / goal.length;
                float t = time * 1.6f % 1.0f;
                float r = Math.max(8.0f, radius[worst]) * (t < 0.7f ? t / 0.7f : 1.0f - (t - 0.7f) / 0.3f);
                aim(minecraft, number(game, "CX") + Mth.cos(w) * r, number(game, "CY") + Mth.sin(w) * r);
                hold(minecraft, screen, t < 0.7f && goal[worst] - radius[worst] > 0.0f);
            }
            case "GrindGame" -> {
                // im Kreis, so schnell wie das grüne Feld es will
                turned += call(game, "zone") * number(game, "FULL") / 20.0f;
                aim(minecraft, number(game, "CX") + Mth.cos(turned) * 42.0f, number(game, "CY") + Mth.sin(turned) * 42.0f);
            }
            case "ChurnGame" -> {
                float[] beats = (float[]) get(game, "beats");
                int[] hits = (int[]) get(game, "hits");
                boolean now = false;
                for (int i = 0; i < beats.length; i++) {
                    now |= hits[i] < 0 && time >= beats[i] - 0.02f && time < beats[i] + 0.1f;
                }
                aim(minecraft, 142.0f, 70.0f);
                click(minecraft, screen, now);
            }
            case "FilletGame" -> {
                float at = number(game, "at");
                float[] p = (float[]) call(game, "point", at + (at == 0.0f && !(boolean) get(game, "cutting") ? 0.0f : 0.05f));
                aim(minecraft, p[0], p[1]);
                float dx = number(game, "knifeX") - p[0];
                float dy = number(game, "knifeY") - p[1];
                hold(minecraft, screen, down ? number(game, "between") <= 0.0f : dx * dx + dy * dy < 36.0f && number(game, "between") <= 0.0f);
            }
            case "DecorateGame" -> {
                int[] order = (int[]) get(game, "order");
                int placed = (int) number(game, "placed");
                if (number(game, "turn") >= 0.0f && placed < order.length) {
                    float[] spot = ((float[][]) get(game, "SPOTS"))[order[placed]];
                    aim(minecraft, spot[0], spot[1]);
                    click(minecraft, screen, still >= 4);
                }
            }
            case "LayerGame" -> {
                int layer = (int) number(game, "layer");
                float[] made = (float[]) get(game, "made");
                float[] goal = (float[]) get(game, "goal");
                aim(minecraft, 142.0f, 40.0f);
                hold(minecraft, screen, layer < goal.length && made[layer] < goal[layer] - 0.8f && (down || number(game, "wait") <= 0.0f));
            }
            case "SortGame" -> {
                Object bad = null;
                for (Object thing : (List<?>) get(game, "things")) {
                    if ((boolean) get(thing, "bad") && number(thing, "gone") < 0.0f && time > number(thing, "start") && number(thing, "x") > 60.0f
                            && (bad == null || number(thing, "x") > number(bad, "x"))) {
                        bad = thing;
                    }
                }
                if (bad != null) {
                    aim(minecraft, number(bad, "x") + 3.0f, number(game, "Y"));
                    click(minecraft, screen, true);
                } else {
                    click(minecraft, screen, false);
                }
            }
            case "HerbsGame" -> {
                int[] order = (int[]) get(game, "order");
                int[] place = (int[]) get(game, "place");
                int done = (int) number(game, "done");
                if (done < order.length) {
                    for (int slot = 0; slot < place.length; slot++) {
                        if (place[slot] == order[done]) {
                            aim(minecraft, 27.0f + slot * 46.0f, 40.0f);
                        }
                    }
                    click(minecraft, screen, still >= 3 && number(game, "locked") <= 0.0f);
                }
            }
            default -> { }
        }
    }

    private static float turned;

    /** Die Punkte ins Protokoll. */
    static void report(Minecraft minecraft, String name) {
        KingdomsAtWar.LOGGER.info("[Handspiel] {}: {}", name, minecraft.gui.screen() instanceof KitchenScreen screen ? Arrays.toString((int[]) get(screen, "scores")) + " " + get(screen, "mode") : "kein Fenster");
    }

    // ------------------------------------------------------------------ Maus und Taste

    private static void aim(Minecraft minecraft, float x, float y) {
        still = Math.abs(x - aimX) + Math.abs(y - aimY) < 0.5f ? still + 1 : 0;
        aimX = x;
        aimY = y;
        // (das Fenster ist 316 × 222 groß und steht in der Mitte, die Bühne darin bei 16, 24)
        KitchenShowcase.hover(minecraft, x - 142.0f, y - 87.0f);
    }

    private static MouseButtonEvent event(Minecraft minecraft) {
        double x = minecraft.getWindow().getGuiScaledWidth() / 2.0 + aimX - 142.0f;
        double y = minecraft.getWindow().getGuiScaledHeight() / 2.0 + aimY - 87.0f;
        return new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
    }

    private static void hold(Minecraft minecraft, KitchenScreen screen, boolean want) {
        if (want && !down) {
            screen.mouseClicked(event(minecraft), false);
        } else if (!want && down) {
            screen.mouseReleased(event(minecraft));
        }
        down = want;
    }

    /** Ein kurzer Klick: drücken, beim nächsten Tick loslassen. */
    private static void click(Minecraft minecraft, KitchenScreen screen, boolean want) {
        hold(minecraft, screen, want && !down);
        if (want) {
            still = 0;
        }
    }

    // ------------------------------------------------------------------ Hineinsehen

    private static Field field(Class<?> type, String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (field.getName().equals(name)) {
                    field.setAccessible(true);
                    return field;
                }
            }
        }
        throw new IllegalStateException(type + " hat kein Feld " + name);
    }

    private static Object get(Object of, String name) {
        try {
            return field(of.getClass(), name).get(of);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static float number(Object of, String name) {
        return ((Number) get(of, name)).floatValue();
    }

    private static float call(Object of, String name) {
        return ((Number) call(of, name, new Object[0])).floatValue();
    }

    private static Object call(Object of, String name, Object... with) {
        try {
            for (Method method : of.getClass().getDeclaredMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == with.length) {
                    method.setAccessible(true);
                    return method.invoke(of, with);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        throw new IllegalStateException(of.getClass() + " hat keine Methode " + name);
    }
}
