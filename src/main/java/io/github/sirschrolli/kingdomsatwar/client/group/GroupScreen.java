package io.github.sirschrolli.kingdomsatwar.client.group;

import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroButton;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.group.Groups;
import io.github.sirschrolli.kingdomsatwar.group.Lobby;
import io.github.sirschrolli.kingdomsatwar.group.TroopLoans;
import io.github.sirschrolli.kingdomsatwar.network.GroupActionPayload;
import io.github.sirschrolli.kingdomsatwar.network.GroupActionPayload.Action;
import io.github.sirschrolli.kingdomsatwar.network.GroupPayload;
import io.github.sirschrolli.kingdomsatwar.network.LobbyActionPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Das Gruppenfenster (seit 1.0 Beta 17, Taste O): links die Mitglieder mit Gesicht, Stufe und Leben; rechts die Mitspieler, die man
 * einladen kann. Ein Klick auf ein Mitglied zeigt rechts, wo es gerade ist, und lässt Truppen verleihen oder zurückrufen; der Anführer
 * kann es zum Anführer machen oder entfernen. Unten: die Gruppe verlassen und umschalten, ob der Chat nur an sie geht.
 */
public final class GroupScreen extends Screen {
    private static final int WIDTH = 336;
    private static final int HEIGHT = 234;
    private static final int LEFT_X = 13;
    private static final int LIST_Y = 36;
    private static final int COLUMN = 150;
    private static final int RIGHT_X = WIDTH - 13 - COLUMN;
    private static final int ROW = 18;
    private static final int GAP = 2;
    private static final int ROWS = 8;
    private static final int TROOP_ROWS = 6;

    private int left;
    private int top;
    private float fit = 1.0f;
    private long openedAt;
    /** Welches Mitglied rechts gezeigt wird ({@code null}: die Mitspieler zum Einladen). */
    private @Nullable UUID selected;
    private int scroll;
    /** Wen man eben eingeladen hat (Zeitpunkt), damit niemand zweimal klickt. */
    private final Map<UUID, Long> invited = new HashMap<>();
    /** So viele je Gattung will man verleihen. */
    private final int[] lend = new int[SoldierType.values().length];
    private String structure = "";

    public GroupScreen() {
        super(Component.translatable("gui.kingdomsatwar.group.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // =====================================================================================
    // Aufbau
    // =====================================================================================

    @Override
    protected void init() {
        this.fit = HeroGui.fit(WIDTH + 6, HEIGHT + 6);
        this.left = (Mth.floor(this.width / this.fit) - WIDTH) / 2;
        this.top = (Mth.floor(this.height / this.fit) - HEIGHT) / 2;
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.structure = this.structure();
        GroupPayload group = GroupClient.group();
        boolean grouped = !group.members().isEmpty();
        int y = this.top + HEIGHT - 32;
        if (grouped) {
            this.addRenderableWidget(HeroButton.small(this.left + LEFT_X, y, 72, 18, Component.translatable("gui.kingdomsatwar.group.leave"),
                    button -> send(Action.LEAVE, self())));
            this.addRenderableWidget(HeroButton.small(this.left + LEFT_X + 75, y, 75, 18,
                    Component.translatable(group.chat() ? "gui.kingdomsatwar.group.chat.group" : "gui.kingdomsatwar.group.chat.all"),
                    button -> send(Action.CHAT, self())));
        }
        GroupPayload.Entry entry = this.entry();
        if (entry != null) {
            this.addRenderableWidget(HeroButton.small(this.left + RIGHT_X + COLUMN - 46, this.top + LIST_Y - 17, 46, 14,
                    Component.translatable("gui.kingdomsatwar.group.back"), button -> this.select(null)));
            if (GroupClient.leads()) {
                this.addRenderableWidget(HeroButton.small(this.left + RIGHT_X, y, 73, 18, Component.translatable("gui.kingdomsatwar.group.lead"),
                        button -> send(Action.LEAD, entry.id())));
                this.addRenderableWidget(HeroButton.small(this.left + RIGHT_X + 76, y, 74, 18, Component.translatable("gui.kingdomsatwar.group.kick"),
                        button -> {
                            send(Action.KICK, entry.id());
                            this.select(null);
                        }));
            }
            int by = this.top + LIST_Y + 132;
            HeroButton give = HeroButton.small(this.left + RIGHT_X, by, entry.lent() > 0 ? 73 : COLUMN, 18,
                    Component.translatable("gui.kingdomsatwar.group.lend"), button -> {
                        List<Integer> counts = new ArrayList<>();
                        for (int n : this.lend) {
                            counts.add(n);
                        }
                        ClientPacketDistributor.sendToServer(new GroupActionPayload(Action.LEND, entry.id(), counts));
                        java.util.Arrays.fill(this.lend, 0);
                    });
            this.giveButton = this.addRenderableWidget(give);
            if (entry.lent() > 0) {
                this.addRenderableWidget(HeroButton.small(this.left + RIGHT_X + 76, by, 74, 18,
                        Component.translatable("gui.kingdomsatwar.group.recall", entry.lent()), button -> send(Action.RECALL, entry.id())));
            }
        } else {
            this.giveButton = null;
            if (LobbyClient.lobby().owner()) {
                // in der eigenen Welt: ob sie beim Betreten fragt, wie man spielen will, oder es sich gemerkt hat
                String remembered = LobbyClient.lobby().remembered();
                String key = remembered.isEmpty() ? "ask" : remembered;
                HeroButton begin = HeroButton.small(this.left + RIGHT_X, y, COLUMN, 18, Component.translatable("gui.kingdomsatwar.group.start." + key),
                        button -> LobbyClient.send(switch (key) {
                            case "ask" -> LobbyActionPayload.Action.REMEMBER_ALONE;
                            case Lobby.ALONE -> LobbyActionPayload.Action.REMEMBER_TOGETHER;
                            default -> LobbyActionPayload.Action.REMEMBER_NOTHING;
                        }, false));
                begin.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.group.start.hint")));
                this.addRenderableWidget(begin);
            }
        }
        // Einladungen an mich: ja oder nein
        if (!grouped) {
            int iy = this.top + LIST_Y;
            for (GroupPayload.Invitation invitation : group.invitations().stream().limit(4).toList()) {
                this.addRenderableWidget(HeroButton.small(this.left + LEFT_X + 4, iy + 20, 69, 16, Component.translatable("gui.kingdomsatwar.group.accept"),
                        button -> send(Action.ACCEPT, invitation.from())));
                this.addRenderableWidget(HeroButton.small(this.left + LEFT_X + 77, iy + 20, 69, 16, Component.translatable("gui.kingdomsatwar.group.decline"),
                        button -> send(Action.DECLINE, invitation.from())));
                iy += 42;
            }
        }
    }

    private @Nullable HeroButton giveButton;

    /** Woran man sieht, dass die Knöpfe neu gesetzt werden müssen. */
    private String structure() {
        GroupPayload group = GroupClient.group();
        StringBuilder text = new StringBuilder().append(group.leader()).append(group.chat()).append(this.selected);
        group.members().forEach(member -> text.append(member.id()).append(member.lent()));
        group.invitations().forEach(invitation -> text.append(invitation.from()));
        return text.append(LobbyClient.lobby().remembered()).toString();
    }

    /** Vom Server kam ein neuer Stand. */
    void changed() {
        if (this.selected != null && this.entry() == null) {
            this.selected = null;
        }
        if (!this.structure().equals(this.structure)) {
            this.rebuildWidgets();
        }
    }

    private void select(@Nullable UUID member) {
        this.selected = member;
        this.scroll = 0;
        java.util.Arrays.fill(this.lend, 0);
        this.rebuildWidgets();
    }

    private UUID self() {
        return this.minecraft.player == null ? new UUID(0L, 0L) : this.minecraft.player.getUUID();
    }

    private static void send(Action action, UUID target) {
        ClientPacketDistributor.sendToServer(new GroupActionPayload(action, target));
    }

    private GroupPayload.@Nullable Entry entry() {
        for (GroupPayload.Entry entry : GroupClient.group().members()) {
            if (entry.id().equals(this.selected) && !entry.id().equals(this.self())) {
                return entry;
            }
        }
        return null;
    }

    /** Mitspieler auf dem Server, die noch nicht zur Gruppe gehören. */
    private List<PlayerInfo> others() {
        var connection = this.minecraft.getConnection();
        if (connection == null) {
            return List.of();
        }
        List<PlayerInfo> others = new ArrayList<>(connection.getOnlinePlayers());
        others.removeIf(info -> info.getProfile().id().equals(this.self()) || GroupClient.isMember(info.getProfile().id()));
        others.sort(Comparator.comparing(info -> info.getProfile().name(), String.CASE_INSENSITIVE_ORDER));
        return others;
    }

    /** Eigene Soldaten, die mir gerade folgen und in der Nähe sind, je Gattung. */
    private int[] following() {
        int[] counts = new int[SoldierType.values().length];
        if (this.minecraft.level != null && this.minecraft.player != null) {
            for (Entity entity : this.minecraft.level.entitiesForRendering()) {
                if (entity instanceof SoldierEntity soldier && soldier.isAlive() && soldier.isOwnedBy(this.minecraft.player)
                        && soldier.getMode() == SoldierEntity.MODE_FOLLOW && soldier.distanceToSqr(this.minecraft.player) <= TroopLoans.RANGE * TroopLoans.RANGE) {
                    counts[soldier.getSoldierType().ordinal()]++;
                }
            }
        }
        return counts;
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    private int virtual(double screen) {
        return Mth.floor(screen / this.fit);
    }

    private MouseButtonEvent virtual(MouseButtonEvent event) {
        return this.fit >= 1.0f ? event : new MouseButtonEvent(event.x() / this.fit, event.y() / this.fit, event.buttonInfo());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        g.pose().pushMatrix();
        g.pose().scale(this.fit, this.fit);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.PANEL, this.left, this.top, WIDTH, HEIGHT);
        g.fillGradient(this.left + 10, this.top + 10, this.left + WIDTH - 10, this.top + 60, 0x1AE2B24A, 0x00E2B24A);
        g.fillGradient(this.left + 10, this.top + HEIGHT - 80, this.left + WIDTH - 10, this.top + HEIGHT - 10, 0x00000000, 0x38000000);
        // die goldene Trennlinie zwischen den Spalten
        int lx = this.left + WIDTH / 2;
        g.fillGradient(lx, this.top + 36, lx + 1, this.top + HEIGHT / 2, 0x00B5832C, 0xFFB5832C);
        g.fillGradient(lx, this.top + HEIGHT / 2, lx + 1, this.top + HEIGHT - 16, 0xFFB5832C, 0x00B5832C);
        g.fill(lx - 1, this.top + HEIGHT / 2 - 1, lx + 2, this.top + HEIGHT / 2 + 2, 0xFFFFE7A0);
        g.pose().popMatrix();
        UiMotion.end(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int realX, int realY, float a) {
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        try {
            int mouseX = this.virtual(realX);
            int mouseY = this.virtual(realY);
            g.pose().pushMatrix();
            g.pose().scale(this.fit, this.fit);
            HeroGui.centered(g, this.font, this.title, this.left + WIDTH / 2.0f, this.top + 11, HeroGui.GOLD, 1.25f);
            this.members(g, mouseX, mouseY);
            GroupPayload.Entry entry = this.entry();
            if (entry != null) {
                this.details(g, entry, mouseX, mouseY);
            } else {
                this.others(g, mouseX, mouseY);
            }
            super.extractRenderState(g, mouseX, mouseY, a);
            if (this.fit < 1.0f) {
                g.extractDeferredElements(mouseX, mouseY, a);
            }
            g.pose().popMatrix();
        } finally {
            UiMotion.end(g);
        }
    }

    private void heading(GuiGraphicsExtractor g, Component text, int x) {
        GroupHud.small(g, this.font, text, x, this.top + LIST_Y - 10, 0.75f, HeroGui.MUTED);
    }

    private boolean over(int mouseX, int mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private void members(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        GroupPayload group = GroupClient.group();
        int x = this.left + LEFT_X;
        int y = this.top + LIST_Y;
        if (group.members().isEmpty()) {
            if (!group.invitations().isEmpty()) {
                this.heading(g, Component.translatable("gui.kingdomsatwar.group.invitations"), x);
                for (GroupPayload.Invitation invitation : group.invitations().stream().limit(4).toList()) {
                    g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.CARD, x, y, COLUMN, 39);
                    PlayerFaceExtractor.extractRenderState(g, GroupClient.skin(invitation.from()), x + 4, y + 4, 12);
                    GroupHud.small(g, this.font, Component.translatable("gui.kingdomsatwar.group.invites_you", invitation.name()), x + 20, y + 7, 0.75f,
                            HeroGui.TEXT);
                    y += 42;
                }
            } else {
                this.heading(g, Component.translatable("gui.kingdomsatwar.group.alone"), x);
                this.paragraph(g, Component.translatable("gui.kingdomsatwar.group.explain", Groups.MAX), x, y, COLUMN);
            }
            return;
        }
        this.heading(g, Component.translatable("gui.kingdomsatwar.group.members", group.members().size(), Groups.MAX), x);
        for (GroupPayload.Entry entry : group.members()) {
            boolean own = entry.id().equals(this.self());
            boolean hover = !own && this.over(mouseX, mouseY, x, y, COLUMN, ROW);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, hover || entry.id().equals(this.selected) ? HeroGui.CARD_HOVER : HeroGui.CARD, x, y, COLUMN, ROW);
            PlayerFaceExtractor.extractRenderState(g, GroupClient.skin(entry.id()), x + 3, y + 3, 12, entry.online() ? -1 : 0xFF6A6670);
            int nx = x + 19;
            if (entry.id().equals(group.leader())) {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, GroupClient.sprite("crown"), nx, y + 3, 9, 7);
                nx += 11;
            }
            GroupHud.small(g, this.font, Component.literal(entry.name()), nx, y + 3.5f, 0.8f, entry.online() ? HeroGui.TEXT : HeroGui.MUTED);
            if (entry.online()) {
                Component level = Component.translatable("gui.kingdomsatwar.group.level", entry.level());
                GroupHud.small(g, this.font, level, x + COLUMN - 5 - this.font.width(level) * 0.75f, y + 3.5f, 0.75f, HeroGui.GOLD);
                float share = Mth.clamp(entry.health() / Math.max(1.0f, entry.maxHealth()), 0.0f, 1.0f);
                int width = COLUMN - 24;
                g.fill(x + 19, y + 12, x + 19 + width, y + 14, 0xFF1A1020);
                g.fill(x + 19, y + 12, x + 19 + Math.round(width * share), y + 14, entry.downed() > 0 ? 0xFF8A7888 : 0xFFD83A3C);
                g.fill(x + 19, y + 12, x + 19 + Math.round(width * share), y + 13, entry.downed() > 0 ? 0xFFA898A8 : 0xFFFF7A68);
            } else {
                Component offline = Component.translatable("hud.kingdomsatwar.group.offline");
                GroupHud.small(g, this.font, offline, x + COLUMN - 5 - this.font.width(offline) * 0.75f, y + 6, 0.75f, HeroGui.MUTED);
            }
            y += ROW + GAP;
        }
    }

    /** Hat man ihn eben erst eingeladen? (Die Uhr des Rechners beginnt irgendwo – „nie“ ist deshalb nicht die Null.) */
    private boolean waiting(UUID id) {
        Long at = this.invited.get(id);
        return at != null && Util.getMillis() - at < Groups.INVITE_TICKS * 50L;
    }

    private void others(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = this.left + RIGHT_X;
        int y = this.top + LIST_Y;
        this.heading(g, Component.translatable("gui.kingdomsatwar.group.invite"), x);
        List<PlayerInfo> others = this.others();
        if (others.isEmpty()) {
            this.paragraph(g, Component.translatable("gui.kingdomsatwar.group.nobody"), x, y, COLUMN);
            return;
        }
        GroupPayload group = GroupClient.group();
        boolean full = group.members().size() >= Groups.MAX;
        this.scroll = Mth.clamp(this.scroll, 0, Math.max(0, others.size() - ROWS));
        for (PlayerInfo info : others.subList(this.scroll, Math.min(others.size(), this.scroll + ROWS))) {
            UUID id = info.getProfile().id();
            boolean waiting = this.waiting(id);
            boolean hover = !waiting && !full && this.over(mouseX, mouseY, x, y, COLUMN, ROW);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, hover ? HeroGui.CARD_HOVER : HeroGui.CARD, x, y, COLUMN, ROW);
            PlayerFaceExtractor.extractRenderState(g, info.getSkin(), x + 3, y + 3, 12);
            GroupHud.small(g, this.font, Component.literal(info.getProfile().name()), x + 19, y + 6, 0.8f, HeroGui.TEXT);
            if (waiting) {
                Component text = Component.translatable("gui.kingdomsatwar.group.waiting");
                GroupHud.small(g, this.font, text, x + COLUMN - 5 - this.font.width(text) * 0.7f, y + 6, 0.7f, HeroGui.MUTED);
            } else {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, full ? HeroGui.PLUS_DISABLED : hover ? HeroGui.PLUS_HIGHLIGHTED : HeroGui.PLUS, x + COLUMN - 16, y + 2,
                        13, 13);
            }
            y += ROW + GAP;
        }
        if (others.size() > ROWS) {
            int track = ROWS * (ROW + GAP) - GAP;
            int bar = Math.max(10, track * ROWS / others.size());
            int at = (track - bar) * this.scroll / (others.size() - ROWS);
            g.fill(x + COLUMN + 2, this.top + LIST_Y, x + COLUMN + 4, this.top + LIST_Y + track, 0x40F2C14E);
            g.fill(x + COLUMN + 2, this.top + LIST_Y + at, x + COLUMN + 4, this.top + LIST_Y + at + bar, 0xC0F2C14E);
        }
    }

    private void details(GuiGraphicsExtractor g, GroupPayload.Entry entry, int mouseX, int mouseY) {
        int x = this.left + RIGHT_X;
        int y = this.top + LIST_Y;
        this.heading(g, Component.translatable("gui.kingdomsatwar.group.member"), x);
        PlayerFaceExtractor.extractRenderState(g, GroupClient.skin(entry.id()), x + 3, y + 3, 24, entry.online() ? -1 : 0xFF6A6670);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(1.5f, 1.5f);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, entry.id().equals(GroupClient.group().leader()) ? GroupHud.FRAME_LEADER : GroupHud.FRAME, 0, 0, 20, 20);
        g.pose().popMatrix();
        HeroGui.text(g, this.font, Component.literal(entry.name()), x + 36, y + 2, HeroGui.TEXT);
        if (entry.online()) {
            GroupHud.small(g, this.font, Component.translatable("hud.kingdomsatwar.hero.level", entry.level()), x + 36, y + 13, 0.75f, HeroGui.GOLD);
            GroupHud.small(g, this.font, this.where(entry), x + 36, y + 21, 0.75f, HeroGui.MUTED);
        } else {
            GroupHud.small(g, this.font, Component.translatable("hud.kingdomsatwar.group.offline"), x + 36, y + 13, 0.75f, HeroGui.MUTED);
        }

        GroupHud.small(g, this.font, Component.translatable("gui.kingdomsatwar.group.troops"), x, y + 38, 0.75f, HeroGui.MUTED);
        int[] near = this.following();
        int ty = y + 47;
        int rows = 0;
        int chosen = 0;
        for (SoldierType type : SoldierType.values()) {
            int have = near[type.ordinal()];
            this.lend[type.ordinal()] = Math.min(this.lend[type.ordinal()], have);
            chosen += this.lend[type.ordinal()];
            if (have == 0 || rows >= TROOP_ROWS) {
                continue;
            }
            g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.CARD, x, ty, COLUMN, 13);
            GroupHud.small(g, this.font, Component.translatable(type.translationKey()), x + 5, ty + 4, 0.75f, HeroGui.TEXT);
            this.stepper(g, x + COLUMN - 50, ty, this.lend[type.ordinal()], have, mouseX, mouseY);
            ty += 14;
            rows++;
        }
        if (rows == 0) {
            this.paragraph(g, Component.translatable("gui.kingdomsatwar.group.no_troops"), x, ty, COLUMN);
        }
        if (this.giveButton != null) {
            this.giveButton.active = chosen > 0 && entry.online();
        }
    }

    /** „− 2/5 +“ */
    private void stepper(GuiGraphicsExtractor g, int x, int y, int value, int max, int mouseX, int mouseY) {
        boolean minus = value > 0;
        boolean plus = value < max;
        GroupHud.small(g, this.font, Component.literal("−"), x + 3, y + 2.5f, 1.0f,
                !minus ? 0xFF4A4454 : this.over(mouseX, mouseY, x, y, 12, 13) ? HeroGui.GOLD : HeroGui.TEXT);
        String text = value + "/" + max;
        GroupHud.small(g, this.font, Component.literal(text), x + 24 - this.font.width(text) * 0.375f, y + 4, 0.75f, value > 0 ? HeroGui.GOLD : HeroGui.MUTED);
        GroupHud.small(g, this.font, Component.literal("+"), x + 38, y + 2.5f, 1.0f,
                !plus ? 0xFF4A4454 : this.over(mouseX, mouseY, x + 35, y, 13, 13) ? HeroGui.GOLD : HeroGui.TEXT);
    }

    private Component where(GroupPayload.Entry entry) {
        if (this.minecraft.level == null || this.minecraft.player == null) {
            return Component.empty();
        }
        if (!entry.dimension().equals(this.minecraft.level.dimension().identifier())) {
            return GroupHud.dimension(entry.dimension());
        }
        double dx = entry.x() - this.minecraft.player.getX();
        double dy = entry.y() - this.minecraft.player.getY();
        double dz = entry.z() - this.minecraft.player.getZ();
        return Component.translatable("gui.kingdomsatwar.group.away", HeroGui.number(Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz))));
    }

    private void paragraph(GuiGraphicsExtractor g, Component text, int x, int y, int width) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.8f, 0.8f);
        int line = 0;
        for (FormattedCharSequence part : this.font.split(text, Math.round(width / 0.8f))) {
            g.text(this.font, part, 1, line + 1, 0xFF0B0910, false);
            g.text(this.font, part, 0, line, ARGB.color(255, HeroGui.MUTED & 0xFFFFFF), false);
            line += 11;
        }
        g.pose().popMatrix();
    }

    // =====================================================================================
    // Klicken
    // =====================================================================================

    @Override
    public boolean mouseClicked(MouseButtonEvent real, boolean doubleClick) {
        MouseButtonEvent event = this.virtual(real);
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        int mx = Mth.floor(event.x());
        int my = Mth.floor(event.y());
        int y = this.top + LIST_Y;
        for (GroupPayload.Entry entry : GroupClient.group().members()) {
            if (!entry.id().equals(this.self()) && this.over(mx, my, this.left + LEFT_X, y, COLUMN, ROW)) {
                this.click();
                this.select(entry.id().equals(this.selected) ? null : entry.id());
                return true;
            }
            y += ROW + GAP;
        }
        GroupPayload.Entry entry = this.entry();
        int x = this.left + RIGHT_X;
        if (entry != null) {
            int[] near = this.following();
            int ty = this.top + LIST_Y + 47;
            int rows = 0;
            for (SoldierType type : SoldierType.values()) {
                int have = near[type.ordinal()];
                if (have == 0 || rows++ >= TROOP_ROWS) {
                    continue;
                }
                int step = this.over(mx, my, x + COLUMN - 50, ty, 12, 13) ? -1 : this.over(mx, my, x + COLUMN - 15, ty, 13, 13) ? 1 : 0;
                if (step != 0) {
                    // mit der Umschalttaste gleich alle oder keinen
                    int next = this.minecraft.hasShiftDown() ? (step > 0 ? have : 0) : this.lend[type.ordinal()] + step;
                    this.lend[type.ordinal()] = Mth.clamp(next, 0, have);
                    this.click();
                    return true;
                }
                ty += 14;
            }
            return false;
        }
        List<PlayerInfo> others = this.others();
        y = this.top + LIST_Y;
        for (int i = this.scroll; i < Math.min(others.size(), this.scroll + ROWS); i++) {
            UUID id = others.get(i).getProfile().id();
            if (this.over(mx, my, x, y, COLUMN, ROW) && GroupClient.group().members().size() < Groups.MAX && !this.waiting(id)) {
                this.click();
                this.invited.put(id, Util.getMillis());
                send(Action.INVITE, id);
                return true;
            }
            y += ROW + GAP;
        }
        return false;
    }

    private void click() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return super.mouseReleased(this.virtual(event));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.scroll = Math.max(0, this.scroll - (int) Math.signum(scrollY));
        return true;
    }

    /** Für die Vorführung: gleich ein Mitglied zeigen. */
    public void open(UUID member) {
        this.select(member);
    }
}
