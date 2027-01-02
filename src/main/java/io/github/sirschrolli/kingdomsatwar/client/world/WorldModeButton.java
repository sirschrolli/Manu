package io.github.sirschrolli.kingdomsatwar.client.world;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.rules.WorldModes;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Weltmodi im Fenster „Welt erstellen“ (seit 2.0, siehe {@link WorldModes}): Statt Überleben/Hardcore/Kreativ wählt man
 * zwischen <b>Standard</b>, <b>Hardcore</b>, <b>Kreativ</b> und <b>Vampir</b> – jeder mit einer Erklärung im Tooltip. Die
 * Schwierigkeit steht fest auf „Schwer“ (Kingdoms at War ist immer schwer) und lässt sich nicht umstellen.
 *
 * <p>Der Knopf des Spiels bleibt unsichtbar an seinem Platz (der Reiter fügt ihn beim Wechsel wieder ein); der eigene Knopf
 * liegt darüber, nur solange der Reiter „Spiel“ offen ist. Vampir ist der Spielmodus Überleben mit der Spielregel
 * {@code kingdomsatwar:vampire_mode}; stellt man die Spielregel in „Spielregeln bearbeiten“ um, folgt der Knopf.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class WorldModeButton {
    /** Die vier Modi. */
    public enum Mode {
        STANDARD("standard", WorldCreationUiState.SelectedGameMode.SURVIVAL, false, 0xFFFFFF),
        HARDCORE("hardcore", WorldCreationUiState.SelectedGameMode.HARDCORE, false, 0xFFB040),
        CREATIVE("creative", WorldCreationUiState.SelectedGameMode.CREATIVE, false, 0x7AE8FF),
        VAMPIRE("vampire", WorldCreationUiState.SelectedGameMode.SURVIVAL, true, 0xFF5A70);

        final String id;
        final WorldCreationUiState.SelectedGameMode gameMode;
        final boolean vampire;
        /** Die Farbe des Namens (hell genug für den grauen Knopf). */
        final int color;

        Mode(String id, WorldCreationUiState.SelectedGameMode gameMode, boolean vampire, int color) {
            this.id = id;
            this.gameMode = gameMode;
            this.vampire = vampire;
            this.color = color;
        }

        Component label() {
            return Component.translatable("worldmode.kingdomsatwar." + this.id).withColor(this.color);
        }

        Component info() {
            return Component.translatable("worldmode.kingdomsatwar." + this.id + ".info");
        }
    }

    /** Die Knöpfe eines offenen Fensters. */
    private record Ui(AbstractWidget original, @Nullable AbstractWidget difficulty, CycleButton<Mode> mode) {}

    private static final Map<CreateWorldScreen, Ui> OPEN = new WeakHashMap<>();
    /** Gerade wird der eigene Knopf aus dem Zustand nachgeführt (dann nichts zurückschreiben). */
    private static boolean syncing;

    private WorldModeButton() {}

    /** Welcher Modus zum Zustand des Fensters passt. */
    static Mode of(WorldCreationUiState state) {
        return switch (state.getGameMode()) {
            case HARDCORE -> Mode.HARDCORE;
            case CREATIVE -> Mode.CREATIVE;
            default -> vampireRule(state) ? Mode.VAMPIRE : Mode.STANDARD;
        };
    }

    private static boolean vampireRule(WorldCreationUiState state) {
        try {
            return state.getGameRules().get(WorldModes.VAMPIRE_MODE.get());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Stellt das Fenster auf diesen Modus: Spielmodus des Spiels und die Spielregel des Vampir-Modus. */
    static void apply(WorldCreationUiState state, Mode mode) {
        GameRules rules = state.getGameRules();
        try {
            rules.set(WorldModes.VAMPIRE_MODE.get(), mode.vampire, null);
        } catch (IllegalArgumentException e) {
            KingdomsAtWar.LOGGER.warn("Spielregel des Vampir-Modus fehlt im Fenster „Welt erstellen“");
        }
        state.setGameRules(rules);
        state.setGameMode(mode.gameMode);
    }

    /** Für die Vorführung: stellt das Fenster auf diesen Modus (wie ein Klick auf den Knopf). */
    public static void select(CreateWorldScreen screen, Mode mode) {
        apply(screen.getUiState(), mode);
        Ui ui = OPEN.get(screen);
        if (ui != null) {
            syncing = true;
            try {
                ui.mode().setValue(mode);
            } finally {
                syncing = false;
            }
        }
    }

    @SubscribeEvent
    static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof CreateWorldScreen screen)) {
            return;
        }
        WorldCreationUiState state = screen.getUiState();
        AbstractWidget original = null;
        AbstractWidget difficulty = null;
        for (GuiEventListener child : event.getListenersList()) {
            if (child instanceof CycleButton<?> button) {
                Object value = button.getValue();
                if (value instanceof WorldCreationUiState.SelectedGameMode) {
                    original = button;
                } else if (value instanceof Difficulty) {
                    difficulty = button;
                }
            }
        }
        if (original == null) {
            return;
        }
        // Kingdoms at War ist immer schwer
        if (state.getDifficulty() != Difficulty.HARD) {
            state.setDifficulty(Difficulty.HARD);
        }
        CycleButton<Mode> mode = CycleButton.builder(Mode::label, of(state))
                .withValues(Mode.values())
                .withTooltip(value -> Tooltip.create(value.info()))
                .create(original.getX(), original.getY(), original.getWidth(), original.getHeight(),
                        Component.translatable("selectWorld.gameMode"), (button, value) -> {
                            if (!syncing) {
                                apply(state, value);
                            }
                        });
        event.addListener(mode);
        state.addListener(changed -> {
            syncing = true;
            try {
                mode.setValue(of(changed));
            } finally {
                syncing = false;
            }
        });
        OPEN.put(screen, new Ui(original, difficulty, mode));
        hideOriginals(screen, OPEN.get(screen));
    }

    @SubscribeEvent
    static void onRender(ScreenEvent.Render.Pre event) {
        if (event.getScreen() instanceof CreateWorldScreen screen) {
            Ui ui = OPEN.get(screen);
            if (ui != null) {
                hideOriginals(screen, ui);
            }
        }
    }

    /**
     * Der Knopf des Spiels bleibt verborgen (der Reiter fügt ihn bei jedem Wechsel wieder ein), der eigene liegt an seinem
     * Platz – nur, solange der Reiter „Spiel“ offen ist. Die Schwierigkeit steht fest auf „Schwer“.
     */
    private static void hideOriginals(CreateWorldScreen screen, Ui ui) {
        boolean gameTab = screen.children().contains(ui.original());
        ui.original().visible = false;
        ui.original().active = false;
        ui.mode().visible = gameTab;
        ui.mode().active = gameTab && !screen.getUiState().isDebug();
        ui.mode().setPosition(ui.original().getX(), ui.original().getY());
        ui.mode().setWidth(ui.original().getWidth());
        if (ui.difficulty() != null) {
            ui.difficulty().active = false;
            ui.difficulty().setTooltip(Tooltip.create(Component.translatable("worldmode.kingdomsatwar.difficulty")));
        }
    }
}
