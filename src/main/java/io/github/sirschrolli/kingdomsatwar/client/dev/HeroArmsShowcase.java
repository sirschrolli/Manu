package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.HeroMovesShowcase.item;
import static io.github.sirschrolli.kingdomsatwar.client.dev.HeroMovesShowcase.swing;

import io.github.sirschrolli.kingdomsatwar.client.dev.HeroMovesShowcase.Puppet;
import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.phys.Vec3;

/** Vorführung der neuen Waffen (2.0): wie sie in der Hand liegen, was man mit ihnen tut, und wie beides aus der eigenen Sicht aussieht. */
final class HeroArmsShowcase {
    private HeroArmsShowcase() {}

    static ItemStack loaded() {
        ItemStack gun = item("blunderbuss");
        gun.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(List.of(item("powder_charge"))));
        return gun;
    }

    /** Jede neue Waffe ruhig, kampfbereit und im Gehen, von vorn und von hinten. */
    static void holding(Deque<Step> steps) {
        Stage stage = new Stage();
        List<Puppet> cast = new ArrayList<>();
        HeroMovesShowcase.enter(steps, stage);
        String[][] sets = {
                {"steel_rapier", "battle_staff", "blowgun", "blunderbuss", "fire_dragonbone_sword", "ice_dragonbone_axe", "lightning_dragonbone_spear", "nature_dragonbone_bow"},
                {"earth_dragonbone_sword", "water_dragonbone_axe", "fire_dragonbone_spear", "ice_dragonbone_bow", "nature_dragonbone_sword", "earth_dragonbone_axe",
                        "water_dragonbone_spear", "fire_dragonbone_bow"}};
        for (int set = 0; set < sets.length; set++) {
            String[] items = sets[set];
            int number = set;
            steps.add(Step.once(minecraft -> {
                for (int i = 0; i < items.length; i++) {
                    HeroMovesShowcase.add(minecraft, cast, stage, (i * 5 + number * 3) % 18, i * 1.9 - 6.65, 0.0, 20.0f).hold(item(items[i]), 1.6f);
                }
            }));
            for (int look = 0; look < (set == 0 ? 3 : 2); look++) {
                int kind = look;
                String what = look == 0 ? "steht" : look == 1 ? "wacht" : "laeuft";
                IntConsumer script = f -> {
                    for (Puppet p : cast) {
                        p.way = kind == 2 ? HeroMovesShowcase.along(20.0f, 0.0f, 0.216) : Vec3.ZERO;
                        if (kind == 1 && f == 0) {
                            swing(p);
                        }
                    }
                };
                steps.add(RulerShowcase.at(stage, 0.0, 1.6, 9.6, 0.0, 0.95, 0.0));
                HeroMovesShowcase.run(steps, kind == 1 ? 26 : 14, cast, script);
                steps.add(Step.screenshot("waffen_" + (number + 1) + "_" + what));
                if (look < 2) {
                    steps.add(RulerShowcase.at(stage, 0.0, 1.6, -9.6, 0.0, 0.95, 0.0));
                    steps.add(Step.waitTicks(4));
                    steps.add(Step.screenshot("waffen_" + (number + 1) + "_" + what + "_hinten"));
                }
            }
            HeroMovesShowcase.leave(steps, cast);
        }
    }

    /** Vier Puppen, jede tut etwas anderes; danach zwei weitere Augenblicke ({@code more} Ticks später). */
    @SafeVarargs
    private static void four(Deque<Step> steps, Stage stage, List<Puppet> cast, String name, int before, Consumer<Puppet> each, int[] more, Consumer<Puppet>... looks) {
        steps.add(Step.once(minecraft -> {
            for (int i = 0; i < looks.length; i++) {
                looks[i].accept(HeroMovesShowcase.add(minecraft, cast, stage, (i * 7 + name.length() * 5) % 18, i * 2.3 - 3.45, 0.0, 40.0f));
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 1.6, 6.4, 0.0, 1.05, 0.0));
        HeroMovesShowcase.run(steps, before, cast, f -> { });
        if (each != null) {
            steps.add(Step.once(minecraft -> cast.forEach(each)));
        }
        for (int i = 0; i < more.length; i++) {
            HeroMovesShowcase.run(steps, more[i], cast, f -> { });
            steps.add(Step.screenshot(name + "_" + (i + 1)));
        }
        HeroMovesShowcase.leave(steps, cast);
    }

    static void doing(Deque<Step> steps) {
        Stage stage = new Stage();
        List<Puppet> cast = new ArrayList<>();
        HeroMovesShowcase.enter(steps, stage);
        // der Stab wirbelt, das Blasrohr ist am Mund, die Büchse wird geladen, die geladene liegt an der Schulter
        four(steps, stage, cast, "tut_1", 16, null, new int[] {1, 2, 2}, p -> {
            p.hold(item("battle_staff"), 1.4f);
            p.use(InteractionHand.MAIN_HAND, 20);
        }, p -> {
            p.hold(item("blowgun"), 1.6f);
            p.use(InteractionHand.MAIN_HAND, 20);
        }, p -> {
            p.hold(item("blunderbuss"), 1.6f);
            p.use(InteractionHand.MAIN_HAND, 14);
        }, p -> p.hold(loaded(), 1.6f));
        // laden in vier Augenblicken
        four(steps, stage, cast, "tut_2", 16, null, new int[] {1}, p -> load(p, 8), p -> load(p, 16), p -> load(p, 26), p -> load(p, 43));
        // Parade, Schuss, Blasrohr, Bogen
        four(steps, stage, cast, "tut_3", 16, p -> {
            String[] moves = {"rapier_parade", "buechse_los", "rohr_los", ""};
            String move = moves[cast.indexOf(p)];
            if (!move.isEmpty()) {
                HeroMoves.gesture(p, move);
            }
        }, new int[] {2, 2, 3}, p -> p.hold(item("steel_rapier"), 1.6f), p -> p.hold(item("blunderbuss"), 1.6f), p -> p.hold(item("blowgun"), 1.6f), p -> {
            p.hold(item("lightning_dragonbone_bow"), 1.6f);
            p.use(InteractionHand.MAIN_HAND, 24);
        });
        // mit einem Schild in der Linken, im Sattel zu sehen wäre dasselbe
        four(steps, stage, cast, "tut_4", 16, null, new int[] {1}, p -> {
            p.hold(item("steel_rapier"), 1.6f);
            p.setItemSlot(EquipmentSlot.OFFHAND, item("steel_buckler"));
        }, p -> {
            p.hold(item("blowgun"), 1.6f);
            p.setItemSlot(EquipmentSlot.OFFHAND, item("steel_buckler"));
            p.use(InteractionHand.MAIN_HAND, 20);
        }, p -> {
            p.hold(item("fire_dragonbone_bow"), 1.6f);
            p.use(InteractionHand.MAIN_HAND, 6);
        }, p -> {
            p.hold(item("battle_staff"), 1.6f);
            p.setItemSlot(EquipmentSlot.OFFHAND, item("minecraft:torch"));
        });
    }

    private static void load(Puppet p, int ticks) {
        p.hold(item("blunderbuss"), 1.6f);
        p.use(InteractionHand.MAIN_HAND, ticks);
    }

    // =====================================================================================
    // Aus der eigenen Sicht
    // =====================================================================================

    /** Drückt die rechte Taste (wirklich: Der Server spielt mit) oder lässt sie los. */
    static Step press(boolean down) {
        return Step.once(minecraft -> minecraft.options.keyUse.setDown(down));
    }

    private static void give(Deque<Step> steps, ItemStack stack) {
        steps.add(Step.server(level -> level.players().getFirst().setItemSlot(EquipmentSlot.MAINHAND, stack.copy())));
        steps.add(Step.waitTicks(18));
    }

    static void own(Deque<Step> steps) {
        Stage stage = new Stage();
        HeroMovesShowcase.eyes(steps, stage);
        steps.add(Step.once(minecraft -> HeroMoves.devClock = Float.NaN));
        for (String id : new String[] {"steel_rapier", "battle_staff", "blowgun", "blunderbuss", "fire_dragonbone_sword", "ice_dragonbone_axe", "lightning_dragonbone_spear",
                "nature_dragonbone_bow", "water_dragonbone_bow"}) {
            give(steps, item(id));
            steps.add(Step.screenshot("neu_ich_" + id));
            if (!id.contains("dragonbone")) {
                steps.add(press(true));
                steps.add(Step.waitTicks(id.equals("steel_rapier") ? 2 : 9));
                steps.add(Step.screenshot("neu_ich_" + id + "_rechts"));
                if (id.equals("blunderbuss")) {
                    steps.add(Step.waitTicks(12));
                    steps.add(Step.screenshot("neu_ich_" + id + "_rechts2"));
                    steps.add(Step.waitTicks(14));
                    steps.add(Step.screenshot("neu_ich_" + id + "_rechts3"));
                    steps.add(Step.waitTicks(16));
                } else {
                    steps.add(Step.waitTicks(3));
                    steps.add(Step.screenshot("neu_ich_" + id + "_rechts2"));
                }
                steps.add(press(false));
                steps.add(Step.waitTicks(2));
                steps.add(Step.screenshot("neu_ich_" + id + "_los"));
                steps.add(Step.waitTicks(16));
                if (id.equals("blunderbuss")) {
                    steps.add(Step.screenshot("neu_ich_" + id + "_geladen"));
                    steps.add(press(true));
                    steps.add(Step.waitTicks(1));
                    steps.add(press(false));
                    steps.add(Step.waitTicks(1));
                    steps.add(Step.screenshot("neu_ich_" + id + "_schuss"));
                    steps.add(Step.waitTicks(4));
                    steps.add(Step.screenshot("neu_ich_" + id + "_schuss2"));
                    steps.add(Step.waitTicks(20));
                }
            } else if (id.endsWith("bow")) {
                steps.add(press(true));
                steps.add(Step.waitTicks(24));
                steps.add(Step.screenshot("neu_ich_" + id + "_rechts"));
                steps.add(press(false));
                steps.add(Step.waitTicks(3));
                steps.add(Step.screenshot("neu_ich_" + id + "_los"));
                steps.add(Step.waitTicks(10));
            } else {
                steps.add(Step.once(minecraft -> swing(minecraft.player)));
                steps.add(Step.waitTicks(3));
                steps.add(Step.screenshot("neu_ich_" + id + "_hieb"));
                steps.add(Step.waitTicks(16));
            }
        }
    }
}
