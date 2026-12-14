package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.hero.CharacterScreen;
import io.github.sirschrolli.kingdomsatwar.client.hero.TalentTreeScreen;
import io.github.sirschrolli.kingdomsatwar.hero.HeroAbilities;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung ({@code grosser_baum}, seit 3.8.0): der große Talentbaum. Ein Held auf Stufe 45 (in der Mitte des Baums, die ersten Siegel
 * „ab 50“, „ab 80“, „ab 100“), ein Held auf Stufe 640 mit weit gewachsenem Baum (der ganze Baum, der lange Weg des Kampfs, die Hinweise
 * eines versiegelten Knotens, einer Großmeisterschaft und des Lichts der Unsterblichkeit), das Charakterfenster mit seinen beiden
 * Reitern und ein Aufstieg auf Stufe 850, mit dem sich der Berserker und das Letzte Gefecht öffnen – auf einer Wiese am Waldrand.
 */
final class GreatTreeShowcase {
    private GreatTreeShowcase() {}

    /** Ein Held auf Stufe 45: der Anfang des Baums, die ersten Fähigkeiten offen, dahinter die ersten Siegel. */
    private static HeroLevel.Hero young() {
        Map<HeroSkill, Integer> ranks = new EnumMap<>(HeroSkill.class);
        ranks.put(HeroSkill.STRENGTH, 10);
        ranks.put(HeroSkill.VITALITY, 8);
        ranks.put(HeroSkill.AGILITY, 6);
        ranks.put(HeroSkill.SPRINT, 1);
        ranks.put(HeroSkill.ARCANA, 5);
        ranks.put(HeroSkill.FORTUNE, 5);
        ranks.put(HeroSkill.FARMING, 3);
        ranks.put(HeroSkill.MINING, 5);
        return hero(45, ranks);
    }

    /** Ein Held auf Stufe 640: ein weit gewachsener Baum, vier Punkte noch frei. */
    private static HeroLevel.Hero grown(int level) {
        Map<HeroSkill, Integer> ranks = new EnumMap<>(HeroSkill.class);
        // Krieger
        ranks.put(HeroSkill.STRENGTH, 20);
        ranks.put(HeroSkill.STRENGTH_MASTERY, 20);
        ranks.put(HeroSkill.CRITICAL, 10);
        ranks.put(HeroSkill.BLOODLUST, 5);
        ranks.put(HeroSkill.EXECUTIONER, 5);
        ranks.put(HeroSkill.WAR_CRY, 3);
        ranks.put(HeroSkill.FRENZY, 10);
        ranks.put(HeroSkill.SWEEP, 5);
        ranks.put(HeroSkill.HERO_MIGHT, 34);
        ranks.put(HeroSkill.REACH, 6);
        ranks.put(HeroSkill.STRENGTH_GRAND, 16);
        ranks.put(HeroSkill.WHIRLWIND, 5);
        ranks.put(HeroSkill.DRAGONSLAYER, 12);
        // Wächter
        ranks.put(HeroSkill.VITALITY, 20);
        ranks.put(HeroSkill.VITALITY_MASTERY, 20);
        ranks.put(HeroSkill.TOUGHNESS, 20);
        ranks.put(HeroSkill.TOUGHNESS_MASTERY, 14);
        ranks.put(HeroSkill.STEADFAST, 10);
        ranks.put(HeroSkill.IRON_SKIN, 2);
        ranks.put(HeroSkill.FIREPROOF, 4);
        ranks.put(HeroSkill.BULWARK, 5);
        ranks.put(HeroSkill.HERO_HEART, 24);
        ranks.put(HeroSkill.HERO_HIDE, 12);
        ranks.put(HeroSkill.VITALITY_GRAND, 10);
        ranks.put(HeroSkill.IMMORTAL, 1);
        ranks.put(HeroSkill.TOUGHNESS_GRAND, 6);
        // Waldläufer
        ranks.put(HeroSkill.AGILITY, 20);
        ranks.put(HeroSkill.AGILITY_MASTERY, 10);
        ranks.put(HeroSkill.ARCHERY, 20);
        ranks.put(HeroSkill.ARCHERY_MASTERY, 10);
        ranks.put(HeroSkill.FEATHERFALL, 6);
        ranks.put(HeroSkill.SPRINT, 3);
        ranks.put(HeroSkill.LEAP, 6);
        ranks.put(HeroSkill.STALKER, 5);
        ranks.put(HeroSkill.SURE_FOOT, 5);
        ranks.put(HeroSkill.ARCHERY_GRAND, 4);
        ranks.put(HeroSkill.EAGLE_EYE, 1);
        // Mystiker
        ranks.put(HeroSkill.ARCANA, 20);
        ranks.put(HeroSkill.ARCANA_MASTERY, 12);
        ranks.put(HeroSkill.MANA_FLOW, 10);
        ranks.put(HeroSkill.RUNE_LORE, 3);
        ranks.put(HeroSkill.WELLSPRING, 6);
        ranks.put(HeroSkill.CLARITY, 6);
        ranks.put(HeroSkill.SECOND_WIND, 2);
        ranks.put(HeroSkill.HERO_SPIRIT, 12);
        ranks.put(HeroSkill.MANA_SHIELD, 4);
        // Glücksritter
        ranks.put(HeroSkill.FORTUNE, 20);
        ranks.put(HeroSkill.FORTUNE_MASTERY, 10);
        ranks.put(HeroSkill.BLESSED, 10);
        ranks.put(HeroSkill.HAGGLER, 6);
        ranks.put(HeroSkill.TREASURE_HUNTER, 5);
        ranks.put(HeroSkill.LEARNER, 5);
        // Schmied, Holzfäller, Bauer, Angler
        ranks.put(HeroSkill.MINING, 20);
        ranks.put(HeroSkill.MINING_MASTERY, 10);
        ranks.put(HeroSkill.SMITHING, 10);
        ranks.put(HeroSkill.MASTER_SMITH, 5);
        ranks.put(HeroSkill.TOOLCRAFT, 4);
        ranks.put(HeroSkill.WOODCUTTING, 12);
        ranks.put(HeroSkill.FORESTER, 3);
        ranks.put(HeroSkill.BUILDER, 4);
        ranks.put(HeroSkill.FARMING, 10);
        ranks.put(HeroSkill.PAT, 1);
        ranks.put(HeroSkill.COOKING, 5);
        ranks.put(HeroSkill.FISHING, 20);
        ranks.put(HeroSkill.FISHING_MASTERY, 4);
        ranks.put(HeroSkill.SEAFARER, 3);
        ranks.put(HeroSkill.SWIMMER, 4);
        return hero(level, ranks);
    }

    private static HeroLevel.Hero hero(int level, Map<HeroSkill, Integer> ranks) {
        HeroLevel.Hero hero = new HeroLevel.Hero(HeroLevel.total(level) + (HeroLevel.total(level + 1) - HeroLevel.total(level)) * 2 / 5, List.of(), 38);
        for (Map.Entry<HeroSkill, Integer> entry : ranks.entrySet()) {
            hero = hero.with(entry.getKey(), entry.getValue());
        }
        if (!hero.valid() || hero.spent() > hero.earned()) {
            throw new IllegalStateException("Der Held der Vorführung ist nicht richtig verteilt: " + hero.spent() + " von " + hero.earned());
        }
        return hero;
    }

    static void tree(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
            minecraft.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "gamerule advance_weather false",
                "difficulty peaceful", "time set 1200", "weather clear", "gamemode survival", "effect give @s minecraft:resistance infinite 4 true",
                "clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(Showcase.tp(0.5, 0.0, 0.5, 200.0f, -4.0f));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.server(GreatTreeShowcase::meadow));
        steps.add(Step.waitTicks(30));
        steps.add(Showcase.tp(0.5, 0.0, 0.5, 200.0f, -4.0f));
        steps.add(Step.command("item replace entity @s weapon.mainhand with minecraft:diamond_sword"));
        steps.add(Step.command("item replace entity @s armor.chest with minecraft:iron_chestplate"));
        steps.add(Step.command("item replace entity @s armor.head with minecraft:iron_helmet"));
        steps.add(Step.waitTicks(40));

        // ---- ein junger Held: die Mitte des Baums mit den ersten Siegeln (etwas kleinere Oberfläche, damit alle vier Wege zu sehen sind)
        steps.add(Step.server(level -> HeroLevel.set(self(level), young())));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(2);
            minecraft.resizeGui();
        }));
        steps.add(Step.waitTicks(5));
        shot(steps, "gb_neu", screen -> screen.devView(1.0f, 0.0f, -25.0f), null);

        // ---- der weit gewachsene Baum: ganz und der lange Weg des Kampfs
        steps.add(Step.server(level -> HeroLevel.set(self(level), grown(640))));
        steps.add(Step.waitTicks(5));
        shot(steps, "gb_ganz", TalentTreeScreen::devWhole, null);
        shot(steps, "gb_kampf", screen -> {
            float[] p = TalentTreeScreen.devPos(HeroSkill.HERO_MIGHT);
            screen.devView(0.86f, 0.0f, p[1] - 14.0f);
        }, null);
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
        }));
        // ---- die Hinweise: ein versiegelter Knoten, eine Großmeisterschaft, das Licht der Unsterblichkeit
        shot(steps, "gb_siegel", screen -> {
            float[] p = TalentTreeScreen.devPos(HeroSkill.BERSERKER);
            screen.devView(1.2f, p[0] + 70.0f, p[1] + 55.0f);
        }, HeroSkill.BERSERKER);
        shot(steps, "gb_gross", screen -> {
            float[] p = TalentTreeScreen.devPos(HeroSkill.STRENGTH_GRAND);
            screen.devView(1.2f, p[0] + 70.0f, p[1] + 40.0f);
        }, HeroSkill.STRENGTH_GRAND);
        shot(steps, "gb_unsterblich", screen -> {
            float[] p = TalentTreeScreen.devPos(HeroSkill.IMMORTAL);
            screen.devView(1.2f, p[0] + 70.0f, p[1] + 40.0f);
        }, HeroSkill.IMMORTAL);

        // ---- das Charakterfenster: der Talentbaum und die Fähigkeiten (der Wirbelschlag ruht noch)
        steps.add(Step.server(level -> {
            ServerPlayer player = self(level);
            HeroAbilities.refresh(player);
            HeroAbilities.select(player, io.github.sirschrolli.kingdomsatwar.hero.HeroAbility.WHIRLWIND);
            HeroAbilities.use(player, io.github.sirschrolli.kingdomsatwar.hero.HeroAbility.WAR_CRY);
            player.removeAllEffects();
            player.setHealth(player.getMaxHealth());
        }));
        steps.add(Step.command("effect give @s minecraft:resistance infinite 4 true"));
        character(steps, "gb_charakter", 0);
        character(steps, "gb_faehigkeiten", 1);

        // ---- ein Aufstieg auf Stufe 850: der Berserker und das Letzte Gefecht öffnen sich
        if (Step.wanted("gb_aufstieg")) {
            steps.add(Step.screen(minecraft -> null));
            steps.add(Step.hud(true));
            steps.add(Step.command("time set 10400"));
            steps.add(Showcase.tp(0.5, 0.0, 0.5, 205.0f, -14.0f));
            steps.add(Step.server(level -> {
                HeroLevel.Hero hero = grown(640);
                HeroLevel.set(self(level), new HeroLevel.Hero(HeroLevel.total(850) - 30, hero.skills(), hero.discoveries()));
            }));
            // (die Anzeige der Heldenerfahrung über der Schnellleiste soll erst verblassen)
            steps.add(Step.waitTicks(140));
            steps.add(clear());
            steps.add(Step.server(level -> HeroLevel.award(self(level), 45)));
            steps.add(Step.waitTicks(46));
            steps.add(clear());
            steps.add(Step.screenshot("gb_aufstieg"));
            steps.add(Step.waitTicks(80));
            steps.add(Step.hud(false));
        }
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
        steps.add(Step.quit());
    }

    /** Eine Wiese am Waldrand: Gras und Blumen, ringsum Birken und Eichen (in der flachen Welt der Vorführungen). */
    private static void meadow(ServerLevel level) {
        int y = Showcase.ground;
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(-90, y - 4, -90), new BlockPos(90, y - 1, 90))) {
            level.setBlock(pos, pos.getY() == y - 1 ? grass : dirt, Block.UPDATE_CLIENTS);
        }
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(-90, y, -90), new BlockPos(90, y + 30, 90))) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput(),
                String.format(Locale.ROOT, "fillbiome -90 %d -90 90 %d 90 minecraft:birch_forest", level.getMinY(), y + 40));
        RandomSource random = RandomSource.create(380L);
        Block[] flowers = {Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.DANDELION, Blocks.POPPY, Blocks.OXEYE_DAISY,
            Blocks.CORNFLOWER, Blocks.AZURE_BLUET, Blocks.FERN};
        for (int i = 0; i < 1400; i++) {
            int x = random.nextInt(161) - 80;
            int z = random.nextInt(161) - 80;
            // (dicht vor dem Helden keine Blumen: Sie stünden mitten im Bild)
            if (x * x + z * z < 64) {
                continue;
            }
            level.setBlock(new BlockPos(x, y, z), flowers[random.nextInt(flowers.length)].defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // ein Kranz aus Bäumen, vor dem Helden (Blick nach Süden-Südwesten) etwas lichter
        for (int i = 0; i < 70; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = 18.0 + random.nextDouble() * 50.0;
            int x = (int) Math.round(Math.cos(angle) * radius);
            int z = (int) Math.round(Math.sin(angle) * radius);
            tree(level, random.nextInt(3) == 0 ? "oak" : "birch", new BlockPos(x, y, z), 3800L + i * 31L);
        }
    }

    private static void tree(ServerLevel level, String name, BlockPos at, long seed) {
        Feature feature = level.registryAccess().lookupOrThrow(Registries.FEATURE)
                .getOrThrow(ResourceKey.create(Registries.FEATURE, Identifier.withDefaultNamespace(name))).value();
        for (int attempt = 0; attempt < 4; attempt++) {
            if (feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed + attempt * 97L), at)) {
                return;
            }
        }
    }

    /** Ein Bild des Baums: geöffnet, gewachsen, dann die Ansicht und der Hinweis eines Knotens. */
    private static void shot(Deque<Step> steps, String name, Consumer<TalentTreeScreen> view, @Nullable HeroSkill hover) {
        if (!Step.wanted(name)) {
            return;
        }
        steps.add(Step.screen(minecraft -> new TalentTreeScreen()));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(60));
        // das Schließen und Öffnen der Fenster stellt die Maus in die Mitte (das Ereignis kommt einen Moment später): noch einmal in die Ecke
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(dev(view));
        if (hover != null) {
            steps.add(dev(screen -> screen.devHover(hover)));
        }
        steps.add(Step.waitTicks(8));
        steps.add(clear());
        steps.add(Step.screenshot(name));
        steps.add(Step.screen(minecraft -> null));
    }

    /** Das Charakterfenster mit dem Reiter {@code tab} (0 Talentbaum, 1 Fähigkeiten). */
    private static void character(Deque<Step> steps, String name, int tab) {
        if (!Step.wanted(name)) {
            return;
        }
        steps.add(Step.screen(minecraft -> new CharacterScreen()));
        steps.add(Step.waitTicks(4));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof CharacterScreen screen) {
                screen.devTab(tab);
            }
        }));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(45));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(2));
        steps.add(clear());
        steps.add(Step.screenshot(name));
        steps.add(Step.screen(minecraft -> null));
    }

    private static ServerPlayer self(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static Step dev(Consumer<TalentTreeScreen> action) {
        return Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof TalentTreeScreen screen) {
                action.accept(screen);
            }
        });
    }

    private static Step clear() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }
}
