package io.github.sirschrolli.kingdomsatwar.client.vampire;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroButton;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import io.github.sirschrolli.kingdomsatwar.network.BloodSkillPayload;
import io.github.sirschrolli.kingdomsatwar.vampire.BloodPath;
import io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Skill;
import io.github.sirschrolli.kingdomsatwar.vampire.Vampirism;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Der Blutpfad (seit 2.3.1; seit 3.9.1 über den Knopf „Blutpfad“ unten im Talentbaum, den die Taste K öffnet – bis dahin öffnete K
 * für Vampire gleich den Blutpfad): oben die Fledermaus, die Blutstufe und wie viele Tropfen bis zur nächsten
 * fehlen; darunter die fünf Fähigkeiten als kleiner Baum in drei Reihen (ab Stufe 1, 5 und 10), jede mit drei Rängen und dem
 * Plus-Knopf, solange ein Punkt frei ist. Unter der Maus steht, was jeder Rang bringt. Von hier geht es zurück zum Talentbaum; K
 * schließt das Fenster wie den Baum.
 */
public class BloodPathScreen extends Screen {
    private static final int W = 300;
    private static final int H = 228;
    /** Die drei Reihen (Mitte, Pixel im Fenster) und ab welcher Stufe sie offen sind. */
    private static final int[] ROW_Y = {78, 126, 174};
    private static final int[] ROW_LEVEL = {1, 5, 10};
    private static final int COL_A = 118;
    private static final int COL_B = 222;
    private static final int COL_MID = 170;
    private static final int CARD = 28;
    private static final int CRIMSON = 0xFFC0182A;
    private static final int CRIMSON_LIGHT = 0xFFFF6A7A;
    private static final Identifier EMBLEM = KingdomsAtWar.id("vampire/emblem");
    /** Reihe und Spalte (Mitte, Pixel im Fenster) jeder Fähigkeit. */
    private static final Map<Skill, int[]> POS = new EnumMap<>(Skill.class);

    static {
        POS.put(Skill.BLOODTHIRST, new int[] {COL_A, ROW_Y[0]});
        POS.put(Skill.SUNSKIN, new int[] {COL_B, ROW_Y[0]});
        POS.put(Skill.NIGHT_HUNTER, new int[] {COL_A, ROW_Y[1]});
        POS.put(Skill.LIFE_DRAIN, new int[] {COL_B, ROW_Y[1]});
        POS.put(Skill.SHADOW_WINGS, new int[] {COL_MID, ROW_Y[2]});
    }

    private final Map<Skill, HeroButton> plus = new EnumMap<>(Skill.class);
    private int left;
    private int top;

    public BloodPathScreen() {
        super(Component.translatable("gui.kingdomsatwar.blood_path.title"));
    }

    @Override
    protected void init() {
        this.left = (this.width - W) / 2;
        this.top = (this.height - H) / 2;
        this.plus.clear();
        for (Skill skill : Skill.values()) {
            int[] p = POS.get(skill);
            HeroButton button = this.addRenderableWidget(HeroButton.plus(this.left + p[0] + CARD / 2 + 4, this.top + p[1] - 7,
                    Component.translatable(skill.translationKey()), b -> ClientPacketDistributor.sendToServer(new BloodSkillPayload(skill.ordinal()))));
            this.plus.put(skill, button);
        }
        this.addRenderableWidget(HeroButton.text(this.left + 12, this.top + H - 26, 96, Component.translatable("gui.kingdomsatwar.blood_path.hero_path"),
                b -> this.minecraft.gui.setScreen(new io.github.sirschrolli.kingdomsatwar.client.hero.TalentTreeScreen())));
        this.addRenderableWidget(HeroButton.text(this.left + W - 12 - 76, this.top + H - 26, 76, Component.translatable("gui.done"),
                b -> this.onClose()));
    }

    @Override
    public void tick() {
        Player player = this.minecraft.player;
        if (player == null || !Vampirism.isVampire(player)) {
            this.onClose();
            return;
        }
        BloodPath.Path path = BloodPath.of(player);
        for (Map.Entry<Skill, HeroButton> entry : this.plus.entrySet()) {
            entry.getValue().active = path.canLearn(entry.getKey());
            entry.getValue().visible = path.level() >= entry.getKey().level() && path.rank(entry.getKey()) < Skill.MAX_RANK;
        }
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        // K (die Taste des Talentbaums) und die Inventartaste schließen das Fenster wie den Baum
        if (this.minecraft.options.keyInventory.matches(event)
                || io.github.sirschrolli.kingdomsatwar.client.ModKeyMappings.CHARACTER.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        int x = this.left;
        int y = this.top;
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.PANEL, x, y, W, H);
        // ein Hauch Blut von oben, unten dunkler
        g.fillGradient(x + 10, y + 10, x + W - 10, y + 60, 0x30B0142A, 0x00B0142A);
        g.fillGradient(x + 10, y + H - 70, x + W - 10, y + H - 10, 0x00000000, 0x40000000);
        // die Trennlinie unter dem Kopf
        g.fillGradient(x + 16, y + 52, x + W / 2, y + 53, 0x00C0182A, 0xFFC0182A);
        g.fillGradient(x + W / 2, y + 52, x + W - 16, y + 53, 0xFFC0182A, 0x00C0182A);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        Player player = this.minecraft.player;
        if (player == null) {
            return;
        }
        BloodPath.Path path = BloodPath.of(player);
        int x = this.left;
        int y = this.top;
        float time = HeroGui.seconds();
        // der Kopf: die Fledermaus im Glühen, Titel, Stufe, Leiste
        float pulse = 0.8f + 0.2f * Mth.sin(time * 2.0f);
        HeroGui.light(g, HeroGui.GLOW, x + 28.0f, y + 27.0f, 52.0f, 0.0f, CRIMSON, 0.55f * pulse);
        g.pose().pushMatrix();
        g.pose().translate(x + 28.0f, y + 27.0f);
        g.pose().scale(2.0f, 2.0f);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, EMBLEM, -8, -6, 16, 13);
        g.pose().popMatrix();
        g.pose().pushMatrix();
        g.pose().translate(x + 50, y + 11);
        g.pose().scale(1.4f, 1.4f);
        g.text(this.font, this.title, 1, 1, 0xFF0B0910, false);
        g.text(this.font, this.title, 0, 0, 0xFFFF8A96, false);
        g.pose().popMatrix();
        int level = path.level();
        Component stage = Component.translatable("gui.kingdomsatwar.blood_path.level", level, BloodPath.MAX_LEVEL);
        HeroGui.text(g, this.font, stage, x + 50, y + 26, HeroGui.TEXT);
        int bx = x + 50;
        int bw = 140;
        HeroGui.bar(g, bx, y + 37, bw, 6, BloodPath.progress(path.essence()), 1.0f, 0.0f, CRIMSON);
        Component drops = level >= BloodPath.MAX_LEVEL ? Component.translatable("gui.kingdomsatwar.blood_path.max")
                : Component.translatable("gui.kingdomsatwar.blood_path.drops", path.essence() - BloodPath.total(level),
                        BloodPath.total(level + 1) - BloodPath.total(level));
        this.small(g, drops, bx + bw + 6, y + 37, HeroGui.MUTED);
        // freie Punkte oben rechts
        int unspent = path.unspent();
        Component points = unspent > 0 ? Component.translatable(unspent == 1 ? "gui.kingdomsatwar.blood_path.point"
                : "gui.kingdomsatwar.blood_path.points", unspent) : Component.translatable("gui.kingdomsatwar.blood_path.none");
        int pw = this.font.width(points);
        HeroGui.text(g, this.font, points, x + W - 14 - pw, y + 12, unspent > 0 ? HeroGui.GOLD : HeroGui.MUTED);

        // die Reihen: links die Stufe, die sie verlangt; Verbindungen zwischen den Karten
        for (int r = 0; r < 3; r++) {
            boolean open = level >= ROW_LEVEL[r];
            Component roman = Component.literal(r == 0 ? "I" : r == 1 ? "II" : "III");
            g.pose().pushMatrix();
            g.pose().translate(x + 34, y + ROW_Y[r] - 10);
            g.pose().scale(1.5f, 1.5f);
            g.text(this.font, roman, -this.font.width(roman) / 2, 0, open ? CRIMSON_LIGHT : 0xFF5A4A5E, true);
            g.pose().popMatrix();
            Component tier = Component.translatable("gui.kingdomsatwar.blood_path.tier", ROW_LEVEL[r]);
            this.small(g, tier, x + 34 - Math.round(this.font.width(tier) * 0.3f), y + ROW_Y[r] + 5, open ? HeroGui.MUTED : 0xFF5A4A5E, 0.6f);
        }
        int lineOff = 0xFF3A1A22;
        int lineOn = 0xFF9A1424;
        int below = CARD / 2 + 13;   // unter Karte, Name und Rängen
        // I → II (senkrecht)
        for (int cx : new int[] {COL_A, COL_B}) {
            g.fill(x + cx - 1, y + ROW_Y[0] + below, x + cx + 1, y + ROW_Y[1] - CARD / 2, level >= ROW_LEVEL[1] ? lineOn : lineOff);
        }
        // II → III (über eine Querlinie)
        int mid = y + (ROW_Y[1] + below + ROW_Y[2] - CARD / 2) / 2;
        int c3 = level >= ROW_LEVEL[2] ? lineOn : lineOff;
        g.fill(x + COL_A - 1, y + ROW_Y[1] + below, x + COL_A + 1, mid + 1, c3);
        g.fill(x + COL_B - 1, y + ROW_Y[1] + below, x + COL_B + 1, mid + 1, c3);
        g.fill(x + COL_A - 1, mid - 1, x + COL_B + 1, mid + 1, c3);
        g.fill(x + COL_MID - 1, mid, x + COL_MID + 1, y + ROW_Y[2] - CARD / 2, c3);

        // die Karten
        Skill hovered = null;
        for (Skill skill : Skill.values()) {
            int[] p = POS.get(skill);
            int cx = x + p[0];
            int cy = y + p[1];
            boolean open = level >= skill.level();
            int rank = path.rank(skill);
            boolean hover = mouseX >= cx - CARD / 2 && mouseX < cx + CARD / 2 && mouseY >= cy - CARD / 2 && mouseY < cy + CARD / 2;
            if (hover) {
                hovered = skill;
            }
            if (rank > 0) {
                HeroGui.light(g, HeroGui.GLOW, cx, cy, 40.0f + 6.0f * rank, 0.0f, CRIMSON, 0.25f + 0.12f * rank);
            }
            g.blitSprite(RenderPipelines.GUI_TEXTURED, hover && open ? HeroGui.CARD_HOVER : HeroGui.CARD, cx - CARD / 2, cy - CARD / 2, CARD, CARD,
                    open ? -1 : ARGB.color(255, 0x70, 0x60, 0x78));
            this.icon(g, skill, cx, cy, open);
            // Name und Ränge darunter
            Component name = Component.translatable(skill.translationKey());
            this.small(g, name, cx - Math.round(this.font.width(name) * 0.35f), cy + CARD / 2 + 1, open ? HeroGui.TEXT : 0xFF6E6880, 0.7f);
            for (int i = 0; i < Skill.MAX_RANK; i++) {
                int px = cx - 8 + i * 6;
                int py = cy + CARD / 2 + 8;
                g.fill(px, py, px + 4, py + 3, i < rank ? CRIMSON_LIGHT : 0xFF3A2A40);
            }
        }
        if (hovered != null) {
            g.setTooltipForNextFrame(this.font, this.tooltip(hovered, path), mouseX, mouseY);
        }
    }

    /** Das Bild einer Fähigkeit in ihrer Karte. */
    private void icon(GuiGraphicsExtractor g, Skill skill, int cx, int cy, boolean open) {
        Identifier sprite = switch (skill) {
            case BLOODTHIRST -> KingdomsAtWar.id("vampire/drop_full");
            case SUNSKIN -> KingdomsAtWar.id("vampire/sun");
            case NIGHT_HUNTER -> KingdomsAtWar.id("vampire/moon");
            case LIFE_DRAIN -> Identifier.withDefaultNamespace("hud/heart/full");
            case SHADOW_WINGS -> EMBLEM;
        };
        int tint = open ? -1 : ARGB.color(255, 0x60, 0x58, 0x68);
        switch (skill) {
            case BLOODTHIRST -> g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, cx - 6, cy - 8, 12, 17, tint);
            case SHADOW_WINGS -> g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, cx - 8, cy - 6, 16, 13, tint);
            default -> g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, cx - 7, cy - 7, 14, 14, tint);
        }
    }

    /** Was die Fähigkeit tut und was jeder Rang bringt (der erreichte hell, der nächste golden). */
    private List<FormattedCharSequence> tooltip(Skill skill, BloodPath.Path path) {
        List<Component> lines = new ArrayList<>();
        int rank = path.rank(skill);
        lines.add(Component.translatable(skill.translationKey()).withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                .append(Component.literal("  " + rank + "/" + Skill.MAX_RANK).withStyle(ChatFormatting.GRAY)));
        lines.add(Component.translatable(skill.translationKey() + ".desc").withStyle(ChatFormatting.GRAY));
        for (int r = 1; r <= Skill.MAX_RANK; r++) {
            ChatFormatting style = r <= rank ? ChatFormatting.WHITE : r == rank + 1 ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY;
            lines.add(Component.translatable("gui.kingdomsatwar.blood_path.rank", r, effect(skill, r)).withStyle(style));
        }
        if (path.level() < skill.level()) {
            lines.add(Component.translatable("gui.kingdomsatwar.blood_path.locked", skill.level()).withStyle(ChatFormatting.DARK_RED));
        } else if (path.canLearn(skill)) {
            lines.add(Component.translatable("gui.kingdomsatwar.blood_path.learn").withStyle(ChatFormatting.YELLOW));
        }
        return lines.stream().flatMap(c -> this.font.split(c, 220).stream()).toList();
    }

    /** Was Rang {@code rank} bringt (in Worten). */
    static Component effect(Skill skill, int rank) {
        return switch (skill) {
            case BLOODTHIRST -> {
                int seconds = (Vampirism.BLOOD_TICKS + 600 * rank) / 20;
                yield Component.translatable("vampire.kingdomsatwar.skill.bloodthirst.rank", String.format("%d:%02d", seconds / 60, seconds % 60));
            }
            case SUNSKIN -> Component.translatable("vampire.kingdomsatwar.skill.sunskin.rank", 25 * rank);
            case NIGHT_HUNTER -> Component.translatable("vampire.kingdomsatwar.skill.night_hunter.rank", 25 + 5 * rank, 25 - 5 * rank);
            case LIFE_DRAIN -> Component.translatable("vampire.kingdomsatwar.skill.life_drain.rank", 3 * rank);
            case SHADOW_WINGS -> Component.translatable("vampire.kingdomsatwar.skill.shadow_wings.rank", 20 + 10 * rank);
        };
    }

    private void small(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
        this.small(g, text, x, y, color, 0.75f);
    }

    private void small(GuiGraphicsExtractor g, Component text, int x, int y, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(this.font, text, 0, 0, color, true);
        g.pose().popMatrix();
    }
}
