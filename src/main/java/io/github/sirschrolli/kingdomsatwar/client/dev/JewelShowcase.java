package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.hero.TalentTreeScreen;
import io.github.sirschrolli.kingdomsatwar.hero.HeroCrowns;
import io.github.sirschrolli.kingdomsatwar.hero.HeroJewels;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung ({@code kleinode}, seit 1.0 Beta 4): die Kleinode des Talentbaums. Im Baum: der ganze Baum mit den Kleinoden am Ende der
 * Seitenstränge, das Handwerk aus der Nähe, der Hinweis des Sternenkranzes und das Jagdfieber, das eben errungen wird. Draußen auf der
 * Wiese (ein Held nur mit dem einen Kleinod, damit keine Krone ins Bild funkt): der Sternenkranz bei Nacht, der Schattentanz, das
 * Runenmal (die Rune und wie sie zerbirst), der Sturmstoß, der Wurzelgriff, der Felsbrecher und Neues Grün nach dem Baumfäller.
 */
final class JewelShowcase {
    /** Die Kleinode des Helden im Baum, das Wichtigste zuerst (reichen die Punkte nicht, fallen die letzten weg). */
    private static final List<HeroSkill> LEARNED = List.of(HeroSkill.STAR_WREATH, HeroSkill.ROCK_BREAKER, HeroSkill.REGROWTH,
            HeroSkill.RUNE_MARK, HeroSkill.STORM_BURST, HeroSkill.GOLDEN_HARVEST, HeroSkill.SHADOW_DANCE, HeroSkill.ROOT_GRASP);

    private JewelShowcase() {}

    /** Der gewachsene Held der Kronen ({@link HugeTreeShowcase#grown}) mit Kleinoden – das Jagdfieber wartet darauf, errungen zu werden. */
    static HeroLevel.Hero hero() {
        Map<HeroSkill, Integer> ranks = HugeTreeShowcase.grownRanks();
        HeroSkill fever = HeroSkill.HUNTING_FEVER;
        ranks.put(java.util.Objects.requireNonNull(fever.parent()), fever.need());
        List<HeroSkill> jewels = new ArrayList<>(LEARNED);
        while (true) {
            Map<HeroSkill, Integer> r = new EnumMap<>(ranks);
            jewels.forEach(jewel -> r.put(jewel, 1));
            try {
                return HugeTreeShowcase.hero(820, r);
            } catch (IllegalStateException e) {
                if (jewels.isEmpty()) {
                    throw e;
                }
                jewels.removeLast();
            }
        }
    }

    /** Ein Held nur mit diesen Kleinoden (und Kronen) – für die Bilder draußen. */
    private static void only(ServerLevel level, HeroSkill... skills) {
        HeroLevel.Hero hero = new HeroLevel.Hero(HeroLevel.total(820), List.of(), 0);
        for (HeroSkill skill : skills) {
            hero = hero.with(skill, 1);
        }
        HeroLevel.set(GreatTreeShowcase.self(level), hero);
    }

    /** Ein Zombie ohne Willen mit Helm (er brennt nicht in der Sonne), den Blick nach {@code yaw}. */
    private static Mob zombie(ServerLevel level, double x, double z, float yaw) {
        Mob zombie = ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.COMMAND);
        if (zombie == null) {
            throw new IllegalStateException("kein Zombie");
        }
        zombie.snapTo(x, Showcase.ground, z, yaw, 0.0f);
        zombie.setYHeadRot(yaw);
        zombie.setYBodyRot(yaw);
        zombie.setNoAi(true);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        level.addFreshEntity(zombie);
        return zombie;
    }

    /** Alle Wesen und alles Liegengebliebene um diese Stelle fort. */
    private static void tidy(ServerLevel level, double x, double z) {
        AABB box = new AABB(x - 12, Showcase.ground - 2, z - 12, x + 12, Showcase.ground + 12, z + 12);
        level.getEntitiesOfClass(Mob.class, box).forEach(Entity::discard);
        level.getEntitiesOfClass(ItemEntity.class, box).forEach(Entity::discard);
    }

    private static List<Mob> mobs(ServerLevel level, double x, double z) {
        return level.getEntitiesOfClass(Mob.class, new AABB(x - 8, Showcase.ground - 2, z - 8, x + 8, Showcase.ground + 6, z + 8));
    }

    private static void hit(ServerLevel level, Mob target) {
        target.damageCooldownTime = 0;
        target.hurtServer(level, level.damageSources().playerAttack(GreatTreeShowcase.self(level)), 1.0f);
    }

    static void jewels(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
            minecraft.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "gamerule advance_weather false",
                "difficulty normal", "time set 1200", "weather clear", "gamemode survival", "effect give @s minecraft:resistance infinite 4 true",
                "clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(Showcase.tp(0.5, 0.0, 0.5, 200.0f, -4.0f));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.server(GreatTreeShowcase::meadow));
        steps.add(Step.waitTicks(30));
        steps.add(Showcase.tp(0.5, 0.0, 0.5, 200.0f, -4.0f));
        steps.add(Step.server(level -> HeroLevel.set(GreatTreeShowcase.self(level), hero())));
        steps.add(Step.waitTicks(40));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(2);
            minecraft.resizeGui();
        }));
        steps.add(Step.waitTicks(5));

        // ---- im Baum: der ganze Baum, das Handwerk aus der Nähe (größer gezeichnet, damit die Kleinode gut zu sehen sind)
        shot(steps, "kl_ganz", TalentTreeScreen::devWhole, null);
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
        }));
        shot(steps, "kl_handwerk", screen -> {
            float[] a = TalentTreeScreen.devPos(HeroSkill.ROCK_BREAKER);
            float[] b = TalentTreeScreen.devPos(HeroSkill.REGROWTH);
            screen.devView(0.9f, (a[0] + b[0]) * 0.5f + 10.0f, (a[1] + b[1]) * 0.5f + 12.0f);
        }, null);
        // ---- der Hinweis eines Kleinods
        shot(steps, "kl_hinweis", screen -> {
            float[] p = TalentTreeScreen.devPos(HeroSkill.STAR_WREATH);
            screen.devView(1.2f, p[0] + 75.0f, p[1] + 40.0f);
        }, HeroSkill.STAR_WREATH);
        // ---- ein Kleinod wird errungen: das Jagdfieber, während der Baum offen ist
        if (Step.wanted("kl_feier")) {
            steps.add(Step.screen(minecraft -> new TalentTreeScreen()));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(60));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(GreatTreeShowcase.dev(screen -> {
                float[] p = TalentTreeScreen.devPos(HeroSkill.HUNTING_FEVER);
                screen.devView(1.0f, p[0], p[1] + 20.0f);
            }));
            steps.add(Step.waitTicks(10));
            steps.add(Step.server(level -> HeroLevel.spend(GreatTreeShowcase.self(level), HeroSkill.HUNTING_FEVER)));
            steps.add(Step.waitTicks(9));
            steps.add(GreatTreeShowcase.clear());
            steps.add(Step.screenshot("kl_feier"));
            steps.add(Step.screen(minecraft -> null));
        }
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(2);
            minecraft.resizeGui();
        }));

        // ---- draußen
        steps.add(Step.server(level -> HeroJewels.devAlways = true));
        world(steps);
        steps.add(Step.server(level -> {
            HeroJewels.devAlways = false;
            HeroCrowns.devSelf = false;
        }));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
        steps.add(Step.quit());
    }

    private static void world(Deque<Step> steps) {
        // der Sternenkranz um Mitternacht, von vorn (wie die anderen ihn sehen)
        if (Step.wanted("kl_sterne")) {
            steps.add(Step.server(level -> only(level, HeroSkill.STAR_WREATH)));
            steps.add(Step.command("time set 18000"));
            // der Held schaut etwas nach oben – so blickt die Kamera vor ihm von oben auf den Kranz
            steps.add(Showcase.tp(0.5, 0.0, 0.5, 200.0f, -24.0f));
            steps.add(Step.server(level -> HeroCrowns.devSelf = true));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(60));
            steps.add(GreatTreeShowcase.clear());
            steps.add(Step.screenshot("kl_sterne"));
            steps.add(Step.server(level -> HeroCrowns.devSelf = false));
            steps.add(Step.command("time set 1200"));
        }
        // der Schattentanz: der Zombie schlägt zu, der Held gleitet zur Seite, ein Schatten bleibt zurück (von vorn gesehen)
        if (Step.wanted("kl_schatten")) {
            steps.add(Step.server(level -> {
                only(level, HeroSkill.SHADOW_DANCE);
                tidy(level, 20.5, 0.5);
            }));
            steps.add(Showcase.tp(20.5, 0.0, 0.5, 0.0f, 6.0f));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.server(level -> zombie(level, 19.3, -0.5, -50.0f)));
            steps.add(Step.waitTicks(40));
            frozen(steps, level -> {
                ServerPlayer player = GreatTreeShowcase.self(level);
                for (Mob mob : mobs(level, 20.5, 0.5)) {
                    player.damageCooldownTime = 0;
                    player.hurtServer(level, level.damageSources().mobAttack(mob), 2.0f);
                    mob.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                }
            }, 6, "kl_schatten");
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        }
        // das Runenmal: fünf Hiebe, die Rune brennt sich ein – und zerbirst
        if (Step.wanted("kl_rune")) {
            steps.add(Step.server(level -> {
                only(level, HeroSkill.RUNE_MARK);
                tidy(level, 40.5, 0.5);
            }));
            steps.add(Showcase.tp(40.5, 0.0, 4.2, 180.0f, 24.0f));
            steps.add(Step.server(level -> {
                zombie(level, 40.5, -0.5, 0.0f);
                zombie(level, 42.4, -1.4, -30.0f);
            }));
            steps.add(Step.waitTicks(40));
            freeze(steps, level -> {
                Mob first = nearest(level, 40.5, -0.5);
                for (int i = 0; i < HeroJewels.RUNE_EVERY; i++) {
                    hit(level, first);
                }
            });
            step(steps, HeroJewels.RUNE_DELAY - 2, "kl_rune");
            step(steps, 3, "kl_rune_birst");
            thaw(steps);
        }
        // der Sturmstoß: ein Hieb aus dem Sprint, drei Zombies fliegen zurück
        if (Step.wanted("kl_sturm")) {
            steps.add(Step.server(level -> {
                only(level, HeroSkill.STORM_BURST);
                tidy(level, 60.5, 0.5);
            }));
            steps.add(Showcase.tp(60.5, 0.0, 5.0, 180.0f, 10.0f));
            steps.add(Step.server(level -> {
                zombie(level, 60.5, 1.8, 0.0f);
                zombie(level, 59.1, 0.7, 20.0f);
                zombie(level, 61.9, 0.9, -20.0f);
            }));
            steps.add(Step.waitTicks(40));
            frozen(steps, level -> {
                ServerPlayer player = GreatTreeShowcase.self(level);
                mobs(level, 60.5, 1.8).forEach(mob -> mob.setNoAi(false));
                Mob first = nearest(level, 60.5, 1.8);
                player.setSprinting(true);
                hit(level, first);
                player.setSprinting(false);
            }, 4, "kl_sturm");
            steps.add(Step.server(level -> tidy(level, 60.5, 0.5)));
        }
        // der Wurzelgriff: der Zombie schlägt zu – Ranken packen ihn
        if (Step.wanted("kl_wurzel")) {
            steps.add(Step.server(level -> {
                only(level, HeroSkill.ROOT_GRASP);
                tidy(level, -20.5, 0.5);
            }));
            steps.add(Showcase.tp(-20.5, 0.0, 3.4, 180.0f, 16.0f));
            steps.add(Step.server(level -> zombie(level, -20.5, 0.8, 0.0f)));
            steps.add(Step.waitTicks(40));
            frozen(steps, level -> {
                ServerPlayer player = GreatTreeShowcase.self(level);
                for (Mob mob : mobs(level, -20.5, 0.8)) {
                    player.damageCooldownTime = 0;
                    player.hurtServer(level, level.damageSources().mobAttack(mob), 2.0f);
                    mob.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                }
            }, 11, "kl_wurzel");
        }
        // Unzertrennlich: der eigene Wolf übersteht einen tödlichen Schlag – Herzen und Funken wie von einem Totem
        if (Step.wanted("kl_bund")) {
            steps.add(Step.server(level -> {
                only(level, HeroSkill.INSEPARABLE);
                tidy(level, 80.5, 0.5);
                net.minecraft.world.entity.TamableAnimal wolf = ModEntities.WOLF.get().create(level, EntitySpawnReason.COMMAND);
                if (wolf != null) {
                    wolf.snapTo(80.5, Showcase.ground, 0.8, 20.0f, 0.0f);
                    wolf.setYHeadRot(20.0f);
                    wolf.setYBodyRot(20.0f);
                    wolf.setNoAi(true);
                    wolf.tame(GreatTreeShowcase.self(level));
                    level.addFreshEntity(wolf);
                }
            }));
            steps.add(Showcase.tp(80.5, 0.0, 3.4, 180.0f, 20.0f));
            steps.add(Step.waitTicks(40));
            frozen(steps, level -> mobs(level, 80.5, 0.8).forEach(mob -> mob.hurtServer(level, level.damageSources().generic(), 1000.0f)), 6,
                    "kl_bund");
        }
        // Glückstreffer: Goldfunken und ein Glöckchen
        if (Step.wanted("kl_glueck")) {
            steps.add(Step.server(level -> {
                only(level, HeroSkill.LUCKY_STRIKE);
                tidy(level, 80.5, 0.5);
                zombie(level, 80.5, 0.8, 0.0f);
            }));
            steps.add(Showcase.tp(80.5, 0.0, 3.4, 180.0f, 12.0f));
            steps.add(Step.waitTicks(40));
            frozen(steps, level -> hit(level, nearest(level, 80.5, 0.8)), 3, "kl_glueck");
            steps.add(Step.server(level -> tidy(level, 80.5, 0.5)));
        }
        // der Felsbrecher: zweimal in eine Felswand – ein Stollen drei mal drei
        if (Step.wanted("kl_fels")) {
            steps.add(Step.server(level -> {
                only(level, HeroSkill.ROCK_BREAKER);
                tidy(level, -40.5, 0.5);
                rock(level, -40, -3);
                ServerPlayer player = GreatTreeShowcase.self(level);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            }));
            steps.add(Showcase.tp(-39.5, 0.0, 3.2, 180.0f, 4.0f));
            steps.add(Step.waitTicks(30));
            steps.add(Step.server(level -> {
                ServerPlayer player = GreatTreeShowcase.self(level);
                player.gameMode.destroyBlock(new BlockPos(-40, Showcase.ground + 1, -3));
            }));
            steps.add(Step.waitTicks(4));
            steps.add(Step.server(level -> GreatTreeShowcase.self(level).gameMode.destroyBlock(new BlockPos(-40, Showcase.ground + 1, -4))));
            steps.add(Step.waitTicks(3));
            steps.add(GreatTreeShowcase.clear());
            steps.add(Step.screenshot("kl_fels"));
            steps.add(Step.server(level -> {
                GreatTreeShowcase.self(level).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                tidy(level, -40.5, 0.5);
            }));
        }
        // Neues Grün: der Baumfäller fällt die Eiche, an ihrem Fuß keimt gleich ein Setzling
        if (Step.wanted("kl_gruen")) {
            steps.add(Step.server(level -> {
                only(level, HeroSkill.REGROWTH, HeroSkill.TIMBER);
                tidy(level, -60.5, 0.5);
                oak(level, new BlockPos(-60, Showcase.ground, -2));
                GreatTreeShowcase.self(level).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_AXE));
            }));
            steps.add(Showcase.tp(-59.5, 0.0, 2.2, 180.0f, 22.0f));
            steps.add(Step.waitTicks(30));
            frozen(steps, level -> GreatTreeShowcase.self(level).gameMode.destroyBlock(new BlockPos(-60, Showcase.ground, -2)), 8, "kl_gruen");
            steps.add(Step.server(level -> {
                LOGGER.info("[Showcase] Neues Grün: am Fuß steht {}", level.getBlockState(new BlockPos(-60, Showcase.ground, -2)));
                GreatTreeShowcase.self(level).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }));
        }
    }

    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    /**
     * Was nur einen Augenblick zu sehen ist, bei stehender Zeit: anhalten, auslösen, genau so viele Ticks laufen lassen, Bild – und
     * weiter. So ist es im Bild, egal wie langsam der Rechner zeichnet.
     */
    private static void frozen(Deque<Step> steps, Consumer<ServerLevel> action, int ticks, String shot) {
        freeze(steps, action);
        step(steps, ticks, shot);
        thaw(steps);
    }

    private static void freeze(Deque<Step> steps, Consumer<ServerLevel> action) {
        steps.add(Step.command("tick freeze"));
        steps.add(Step.waitTicks(3));
        steps.add(Step.server(action));
        steps.add(Step.waitTicks(2));
    }

    /** Bei stehender Zeit so viele Ticks weiter, dann ein Bild. */
    private static void step(Deque<Step> steps, int ticks, String shot) {
        steps.add(Step.command("tick step " + ticks));
        steps.add(Step.waitTicks(ticks + 6));
        steps.add(GreatTreeShowcase.clear());
        steps.add(Step.screenshot(shot));
    }

    private static void thaw(Deque<Step> steps) {
        steps.add(Step.command("tick unfreeze"));
        steps.add(Step.waitTicks(2));
    }

    private static Mob nearest(ServerLevel level, double x, double z) {
        return mobs(level, x, z).stream().min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(x, m.getY(), z))).orElseThrow();
    }

    /** Eine Felswand aus Stein mit Andesit, Tuff und etwas Erz, neun breit, sechs hoch und drei tief, die Vorderseite bei {@code z}. */
    private static void rock(ServerLevel level, int cx, int z) {
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(4242L);
        for (int x = cx - 4; x <= cx + 4; x++) {
            for (int y = 0; y < 6; y++) {
                for (int d = 0; d < 3; d++) {
                    float roll = random.nextFloat();
                    BlockState state = roll < 0.06f ? Blocks.COAL_ORE.defaultBlockState() : roll < 0.09f ? Blocks.IRON_ORE.defaultBlockState()
                            : roll < 0.24f ? Blocks.ANDESITE.defaultBlockState() : roll < 0.32f ? Blocks.TUFF.defaultBlockState()
                            : Blocks.STONE.defaultBlockState();
                    // oben abgerundet: die Ecken der obersten Reihe bleiben frei
                    if (y == 5 && (x == cx - 4 || x == cx + 4)) {
                        continue;
                    }
                    level.setBlock(new BlockPos(x, Showcase.ground + y, z - d), state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Eine Eiche: fünf Stämme auf Gras, eine runde Krone aus Laub. */
    private static void oak(ServerLevel level, BlockPos base) {
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 3; dy <= 6; dy++) {
                    int r = dy >= 5 ? 1 : 2;
                    if (Math.abs(dx) > r || Math.abs(dz) > r || Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                        continue;
                    }
                    level.setBlock(base.offset(dx, dy, dz), leaves, Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int dy = 0; dy < 5; dy++) {
            level.setBlock(base.above(dy), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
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
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(GreatTreeShowcase.dev(view));
        if (hover != null) {
            steps.add(GreatTreeShowcase.dev(screen -> screen.devHover(hover)));
        }
        steps.add(Step.waitTicks(8));
        steps.add(GreatTreeShowcase.clear());
        steps.add(Step.screenshot(name));
        steps.add(Step.screen(minecraft -> null));
    }
}
