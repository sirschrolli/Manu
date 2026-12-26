package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.group.GroupScreen;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.group.Combos;
import io.github.sirschrolli.kingdomsatwar.group.Downed;
import io.github.sirschrolli.kingdomsatwar.group.Groups;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung des gemeinsamen Spielens (seit 1.0 Beta 17): die Einladung, das Gruppenfenster, die Truppenleihe, die Anzeige der Freunde am
 * linken Rand, ein Freund am Boden und wie man ihm aufhilft, man selbst am Boden, die Kombo und ihr Schlag.
 */
final class GroupShowcase {
    private static final int OZ = -40;

    private GroupShowcase() {}

    static void together(Deque<Step> steps) {
        ServerPlayer[] guests = new ServerPlayer[3];
        List<SoldierEntity> soldiers = new ArrayList<>();
        Mob[] foe = new Mob[1];
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(2);
            minecraft.resizeGui();
        }));
        steps.add(Step.server(level -> {
            int ground = Showcase.ground;
            Showcase.fill(level, new BlockPos(-14, ground - 1, OZ - 18), new BlockPos(14, ground - 1, OZ + 10), Blocks.GRASS_BLOCK.defaultBlockState());
            Showcase.fill(level, new BlockPos(-14, ground, OZ - 18), new BlockPos(14, ground + 10, OZ + 10), Blocks.AIR.defaultBlockState());
        }));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.command("item replace entity @s weapon.mainhand with minecraft:diamond_sword"));
        steps.add(Step.command("time set 1000"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.hud(true));
        steps.add(Showcase.tp(0.5, 0.0, OZ + 0.5, 180, 8));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> {
            int ground = Showcase.ground;
            ServerPlayer me = first(level);
            String[] names = {"Alina", "Bruno", "Cedric"};
            double[][] at = {{-2.6, OZ - 3.0, 30.0}, {0.6, OZ - 4.2, 0.0}, {3.4, OZ - 3.2, -30.0}};
            for (int i = 0; i < names.length; i++) {
                guests[i] = ShowcaseGuest.join(level, names[i], new Vec3(at[i][0], ground, at[i][1]), (float) at[i][2],
                        new ItemStack(i == 0 ? Items.BOW : Items.IRON_SWORD), GameType.SURVIVAL);
                guests[i].connection.markClientLoaded();
                HeroLevel.set(guests[i], new HeroLevel.Hero(HeroLevel.total(23 + 19 * i), List.of(), 0));
            }
            SoldierType[] types = {SoldierType.SWORDSMAN, SoldierType.SWORDSMAN, SoldierType.SWORDSMAN, SoldierType.ARCHER, SoldierType.ARCHER,
                    SoldierType.SPEARMAN};
            for (int i = 0; i < types.length; i++) {
                SoldierEntity soldier = ModEntities.SOLDIERS.get(types[i]).get().create(level, EntitySpawnReason.COMMAND);
                if (soldier != null) {
                    soldier.snapTo(-4.0 + 1.7 * i, ground, OZ + 3.0, 180.0f, 0.0f);
                    soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(soldier.blockPosition()), EntitySpawnReason.COMMAND, null);
                    level.addFreshEntity(soldier);
                    soldier.recruitIntoField(me);
                    soldiers.add(soldier);
                }
            }
        }));
        steps.add(Step.waitTicks(30));

        // die Einladung und das Fenster
        steps.add(Step.server(level -> Groups.invite(guests[0], first(level))));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("gruppe_1_einladung"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new GroupScreen())));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("gruppe_2_fenster_allein"));
        steps.add(Step.server(level -> {
            ServerPlayer me = first(level);
            Groups.accept(me, guests[0].getUUID());
            for (int i = 1; i < 3; i++) {
                Groups.invite(guests[0], guests[i]);
                Groups.accept(guests[i], guests[0].getUUID());
            }
            Groups.lead(guests[0], me.getUUID());
            guests[1].setHealth(9.0f);
        }));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("gruppe_3_fenster"));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof GroupScreen screen) {
                screen.open(guests[1].getUUID());
            }
        }));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("gruppe_4_truppen"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));

        // die Anzeige am Rand: einer verletzt, einer im Nether
        steps.add(Step.server(level -> {
            ServerLevel nether = level.getServer().getLevel(Level.NETHER);
            if (nether != null) {
                guests[2].teleportTo(nether, 0.5, 80.0, 0.5, Set.of(), 0.0f, 0.0f, true);
            }
        }));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.once(minecraft -> minecraft.gui.toastManager().clear()));
        steps.add(Step.screenshot("gruppe_5_anzeige"));

        // Bruno fällt; man hilft ihm auf
        steps.add(Step.server(level -> {
            soldiers.forEach(SoldierEntity::discard);   // sonst erschlagen sie ihn, bevor die Kombo beginnt
            foe[0] = ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.COMMAND);
            if (foe[0] != null) {
                foe[0].setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));   // gegen die Sonne
                foe[0].snapTo(4.5, Showcase.ground, OZ - 8.0, 20.0f, 0.0f);
                foe[0].setNoAi(true);
                level.addFreshEntity(foe[0]);
                guests[1].getAbilities().invulnerable = false;
                guests[1].damageCooldownTime = 0;
                guests[1].hurtServer(level, level.damageSources().mobAttack(foe[0]), 1000.0f);
            }
        }));
        steps.add(Showcase.tp(0.6, 0.0, OZ - 1.9, 180, 32));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("gruppe_6_am_boden"));
        for (int i = 0; i < 10; i++) {
            steps.add(Step.server(level -> {
                Downed.touch(first(level), guests[1]);
                for (int tick = 0; tick < 3; tick++) {
                    guests[1].doTick();
                }
            }));
            steps.add(Step.waitTicks(3));
        }
        steps.add(Step.screenshot("gruppe_7_aufhelfen"));
        steps.add(Step.server(level -> {
            if (Downed.is(guests[1])) {
                Downed.revive(guests[1], first(level));
            }
        }));
        steps.add(Step.waitTicks(10));

        // man selbst am Boden
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.server(level -> {
            ServerPlayer me = first(level);
            me.damageCooldownTime = 0;
            me.hurtServer(level, level.damageSources().mobAttack(foe[0]), 1000.0f);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("gruppe_8_ich"));
        steps.add(Step.server(level -> {
            if (Downed.is(first(level))) {
                Downed.revive(first(level), guests[0]);
            }
        }));
        steps.add(Step.waitTicks(10));

        // die Kombo
        steps.add(Showcase.tp(0.5, 0.0, OZ - 5.4, 180, 10));
        steps.add(Step.server(level -> {
            foe[0].snapTo(0.5, Showcase.ground, OZ - 8.0, 0.0f, 0.0f);
            foe[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(500.0);
            foe[0].setHealth(500.0f);
            guests[0].teleportTo(level, -1.6, Showcase.ground, OZ - 7.0, Set.of(), 240.0f, 0.0f, true);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.getChat().clearMessages(false);
        }));
        for (int hit = 1; hit <= Combos.BURST; hit++) {
            boolean mine = hit % 2 == 1;
            if (mine) {
                steps.add(Step.once(minecraft -> minecraft.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false)));
            }
            steps.add(Step.server(level -> {
                ServerPlayer striker = mine ? first(level) : guests[0];
                if (!mine) {
                    striker.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
                }
                foe[0].hurtServer(level, level.damageSources().playerAttack(striker), 6.0f);
            }));
            steps.add(Step.waitTicks(7));
            if (hit == 5) {
                steps.add(Step.screenshot("gruppe_9_kombo"));
            }
        }
        steps.add(Step.screenshot("gruppe_10_kombo_schlag"));
        steps.add(Step.server(level -> {
            foe[0].discard();
            soldiers.forEach(SoldierEntity::discard);
            for (ServerPlayer guest : guests) {
                Groups.leave(guest);
                ShowcaseGuest.leave(level, guest);
            }
        }));
    }

    private static ServerPlayer first(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }
}
