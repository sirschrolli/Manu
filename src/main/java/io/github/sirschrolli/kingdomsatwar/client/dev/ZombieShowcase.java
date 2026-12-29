package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Style;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Temper;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.DrownedCorpse;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Mummy;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Revenant;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.UndeadVillager;
import io.github.sirschrolli.kingdomsatwar.entity.creature.nether.RottenBristling;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.Shambler;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieBody;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieClip;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Vorführung der Zombies von 2.0: alle Arten mit ihren Gelenken, in Rüstung, als Kinder und verstümmelt; dazu Filme von Gang, Attacken, Treffern und Toden. */
final class ZombieShowcase {
    private ZombieShowcase() {}

    /** Eine Art mit einer Gestalt: 0–2 Wiedergänger, 3–4 Mumien, 5–6 Wasserleichen, 7–11 untote Dorfbewohner, 12–13 Moderborstlinge. */
    private static Zombie make(ServerLevel level, int look) {
        if (look < 3) {
            Revenant revenant = ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.COMMAND);
            revenant.setLook(Revenant.Look.values()[look]);
            return revenant;
        }
        if (look < 5) {
            Mummy mummy = ModEntities.HUSK.get().create(level, EntitySpawnReason.COMMAND);
            mummy.setLook(Mummy.Look.values()[look - 3]);
            return mummy;
        }
        if (look < 7) {
            DrownedCorpse corpse = ModEntities.DROWNED.get().create(level, EntitySpawnReason.COMMAND);
            corpse.setLook(DrownedCorpse.Look.values()[look - 5]);
            return corpse;
        }
        if (look < 12) {
            UndeadVillager villager = ModEntities.ZOMBIE_VILLAGER.get().create(level, EntitySpawnReason.COMMAND);
            VillageProfession[] all = VillageProfession.values();
            villager.setProfession(all[(look - 7) * 3 % all.length]);
            villager.setVariant(look % 3);
            return villager;
        }
        RottenBristling rotten = ModEntities.ZOMBIFIED_PIGLIN.get().create(level, EntitySpawnReason.COMMAND);
        rotten.setLook(RottenBristling.Look.values()[look - 12]);
        return rotten;
    }

    private static Zombie put(ServerLevel level, Stage stage, int look, double x, double z, float yaw, boolean still) {
        Zombie zombie = make(level, look);
        zombie.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        RulerShowcase.place(level, zombie, new Vec3(OX + x, stage.y, OZ + z), yaw, still);
        return zombie;
    }

    private static void wear(Mob mob, Item... items) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < items.length; i++) {
            mob.setItemSlot(slots[i], new ItemStack(items[i]));
        }
    }

    /** Für die Vorführung am hellen Tag: Die Sonne steckt keinen von ihnen an. */
    private static void shade(Deque<Step> steps) {
        steps.add(Step.once(minecraft -> NeoForge.EVENT_BUS.addListener(EntityTickEvent.Post.class, event -> {
            if (event.getEntity() instanceof Zombie zombie && zombie.isOnFire()) {
                zombie.clearFire();
            }
        })));
    }

    /** Einer, der alles aushält und nur dasteht. */
    private static LivingEntity dummy(ServerLevel level, Stage stage, double x, double z, float yaw) {
        Mob knight = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(level, EntitySpawnReason.COMMAND);
        RulerShowcase.place(level, knight, new Vec3(OX + x, stage.y, OZ + z), yaw, false);
        knight.removeFreeWill();
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(800.0);
        knight.setHealth(800.0f);
        knight.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.6);
        return knight;
    }

    // =====================================================================================
    // Bilder
    // =====================================================================================

    static void portraits(Deque<Step> steps) {
        Stage stage = new Stage();
        shade(steps);
        RulerShowcase.prepare(steps, stage);
        row(steps, stage, "zombies_reihe", 7, 0.0f, (level, i) -> put(level, stage, i, i * 1.5 - 4.5, 0.0, i * -4.0f + 12.0f, true));
        row(steps, stage, "zombies_reihe_seite", 7, 0.0f, (level, i) -> put(level, stage, i, i * 1.5 - 4.5, 0.0, 78.0f, true));
        row(steps, stage, "zombies_volk", 7, 0.0f, (level, i) -> put(level, stage, i + 7, i * 1.5 - 4.5, 0.0, i % 3 == 1 ? 80.0f : 10.0f, true));
        row(steps, stage, "zombies_ruestung", 7, 0.0f, (level, i) -> {
            Zombie z = put(level, stage, new int[] {0, 1, 3, 5, 7, 12, 13}[i], i * 1.5 - 4.5, 0.0, i % 2 == 0 ? 20.0f : -65.0f, true);
            switch (i) {
                case 0 -> wear(z, Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS);
                case 1 -> wear(z, Items.AIR, Items.CHAINMAIL_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.GOLDEN_BOOTS);
                case 2 -> wear(z, Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS);
                case 4 -> wear(z, Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS);
                case 5 -> wear(z, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);
                default -> {
                }
            }
            Item[] held = {Items.IRON_SWORD, Items.IRON_SHOVEL, Items.AIR, Items.TRIDENT, Items.IRON_AXE, Items.GOLDEN_SWORD, Items.IRON_SPEAR};
            z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(held[i]));
        });
        row(steps, stage, "zombies_kinder", 7, 0.0f, (level, i) -> {
            Zombie z = make(level, new int[] {0, 1, 3, 6, 8, 12, 13}[i]);
            z.setBaby(true);
            RulerShowcase.place(level, z, new Vec3(OX + i * 1.2 - 3.6, stage.y, OZ), i % 2 == 0 ? 20.0f : -60.0f, true);
            if (i == 0) {
                wear(z, Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS);
                z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            }
            if (i == 5) {
                z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
            }
        });
        row(steps, stage, "zombies_verloren", 7, 0.0f, (level, i) -> {
            Zombie z = put(level, stage, new int[] {0, 1, 4, 5, 2, 9, 12}[i], i * 1.6 - 4.8, i % 2 * 0.6, i % 2 == 0 ? 25.0f : -40.0f, true);
            var motor = ((Shambler) z).motor();
            motor.lose(level, i < 3 ? i == 1 ? ZombieBody.RIGHT_ARM : ZombieBody.LEFT_ARM : ZombieBody.LEGS, z.position().add(0.0, 0.0, 3.0));
            if (i == 6) {
                motor.lose(level, ZombieBody.LEFT_ARM, null);
            }
        });
    }

    private interface Place {
        void at(ServerLevel level, int index);
    }

    /** Eine Reihe: das Ganze, dann drei nahe Bilder. */
    private static void row(Deque<Step> steps, Stage stage, String name, int count, float turn, Place place) {
        if (!Step.wanted(name)) {
            return;
        }
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (int i = 0; i < count; i++) {
                place.at(level, i);
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 1.9, 8.8, 0.0, 0.95, 0.0));
        steps.add(Step.waitTicks(70));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot(name));
        for (int i = 0; i < 3; i++) {
            double x = (i - 1) * 3.2;
            steps.add(RulerShowcase.at(stage, x + 0.5, 1.7, 3.4, x, 0.95, 0.0));
            steps.add(Step.waitTicks(14));
            steps.add(Step.screenshot(name + "_" + (char) ('a' + i)));
        }
    }

    // =====================================================================================
    // Filme (jeder in einem eigenen Lauf)
    // =====================================================================================

    static void film(Deque<Step> steps, String scene) {
        Stage stage = new Stage();
        shade(steps);
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
        switch (scene) {
            case "film_zombies_gang" -> walk(steps, stage);
            case "film_zombies_attacken" -> attacks(steps, stage, List.of(MoveKind.TOPPLE, MoveKind.BILE), 190);
            case "film_zombies_attacken2" -> attacks(steps, stage, List.of(MoveKind.ARM_THROW, MoveKind.GRAVE_HANDS), 200);
            case "film_zombies_horde" -> horde(steps, stage);
            case "film_zombies_treffer" -> hits(steps, stage);
            case "film_zombies_tode" -> deaths(steps, stage);
            default -> throw new IllegalArgumentException(scene);
        }
    }

    /** Was in welchem Bild der Folge geschieht (auf dem Server). */
    private record Cue(int frame, Consumer<ServerLevel> action) {}

    private static void record(Deque<Step> steps, String name, int frames, List<Cue> cues, Consumer<Minecraft> camera) {
        steps.add(Step.waitTicks(50));
        steps.add(Step.waitForChunks(800));
        int[] frame = {0};
        steps.add(Step.record(name, frames, minecraft -> {
            int now = frame[0]++;
            for (Cue cue : cues) {
                if (cue.frame == now) {
                    var server = minecraft.getSingleplayerServer();
                    server.execute(() -> cue.action.accept(server.overworld()));
                }
            }
            camera.accept(minecraft);
        }));
    }

    private static Consumer<Minecraft> still() {
        return minecraft -> { };
    }

    /** Fünf Zombies schlurfen auf ihr Ziel zu. */
    private static void walk(Deque<Step> steps, Stage stage) {
        List<Zombie> all = new ArrayList<>();
        LivingEntity[] target = {null};
        steps.add(Step.server(level -> {
            target[0] = dummy(level, stage, 11.5, 1.0, 90.0f);
            int[] looks = {1, 3, 5, 9, 12, 0};
            for (int i = 0; i < looks.length; i++) {
                all.add(put(level, stage, looks[i], -11.0 - i % 3 * 1.4, i * 1.25 - 2.6, -90.0f, true));
            }
        }));
        steps.add(RulerShowcase.at(stage, -2.0, 1.9, 9.6, -3.0, 0.9, 0.0));
        List<Cue> cues = new ArrayList<>();
        cues.add(new Cue(6, level -> all.forEach(z -> {
            z.setNoAi(false);
            Combat.pause(z, 100000);
            z.setTarget(target[0]);
        })));
        record(steps, "film_zombies_gang", 200, cues, minecraft -> {
            if (!all.isEmpty()) {
                Vec3 middle = all.getFirst().position();
                RulerShowcase.look(minecraft, new Vec3(middle.x + 3.4, stage.y + 1.7, OZ + 7.0), new Vec3(middle.x + 1.2, stage.y + 0.9, OZ + 0.6));
            }
        });
    }

    /** Je zwei Attacken nacheinander gegen einen, der stehen bleibt. */
    private static void attacks(Deque<Step> steps, Stage stage, List<MoveKind> moves, int frames) {
        List<Zombie> all = new ArrayList<>();
        LivingEntity[] target = {null, null};
        int half = frames / 2;
        steps.add(Step.server(level -> {
            for (int i = 0; i < 2; i++) {
                double x = i * 14.0 - 7.0;
                double gap = switch (moves.get(i)) {
                    case TOPPLE -> 2.3;
                    case ARM_THROW -> 6.5;
                    default -> 5.0;
                };
                target[i] = dummy(level, stage, x + gap / 2.0, 0.0, 90.0f);
                Zombie z = put(level, stage, i == 0 ? 0 : 3, x - gap / 2.0, 0.0, -90.0f, false);
                Combat.setStyle(z, new Style(Temper.ZAEH, List.of(moves.get(i)), 1.0f));
                Combat.pause(z, 100000);
                z.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
                all.add(z);
            }
        }));
        steps.add(RulerShowcase.at(stage, -6.0, 1.9, 6.6, -7.0, 0.95, 0.0));
        List<Cue> cues = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            int index = i;
            cues.add(new Cue(8 + i * half, level -> {
                all.get(index).setTarget(target[index]);
                Combat.force(all.get(index), moves.get(index), target[index]);
            }));
        }
        int[] frame = {0};
        record(steps, "film_zombies_" + moves.getFirst().getSerializedName(), frames, cues, minecraft -> {
            double x = frame[0]++ < half ? -7.0 : 7.0;
            RulerShowcase.look(minecraft, new Vec3(OX + x + 0.8, stage.y + 1.7, OZ + 4.8), new Vec3(OX + x + 0.1, stage.y + 0.85, OZ));
        });
    }

    /** Einer ruft, die anderen kommen. */
    private static void horde(Deque<Step> steps, Stage stage) {
        List<Zombie> all = new ArrayList<>();
        LivingEntity[] target = {null};
        steps.add(Step.server(level -> {
            target[0] = dummy(level, stage, 6.0, 0.0, 90.0f);
            int[] looks = {4, 0, 2, 6, 8, 1};
            double[][] at = {{0.0, 0.0}, {-9.0, -3.0}, {-11.0, 2.5}, {-13.0, -0.5}, {-9.5, 4.0}, {-14.0, 3.5}};
            for (int i = 0; i < looks.length; i++) {
                Zombie z = put(level, stage, looks[i], at[i][0], at[i][1], i == 0 ? -90.0f : i * 60.0f, false);
                Combat.setStyle(z, new Style(Temper.ZAEH, List.of(MoveKind.HORDE), 1.0f));
                Combat.pause(z, 100000);
                all.add(z);
            }
        }));
        steps.add(RulerShowcase.at(stage, 1.5, 2.4, 8.4, -2.0, 0.9, 0.0));
        record(steps, "film_zombies_horde", 170, List.of(new Cue(8, level -> {
            all.getFirst().setTarget(target[0]);
            Combat.force(all.getFirst(), MoveKind.HORDE, target[0]);
        })), still());
    }

    /** Schläge auf sie: Sie taumeln, ihnen fällt etwas ab, einer kriecht weiter. */
    private static void hits(Deque<Step> steps, Stage stage) {
        List<Zombie> all = new ArrayList<>();
        LivingEntity[] target = {null};
        steps.add(Step.server(level -> {
            target[0] = dummy(level, stage, -3.4, 2.4, 180.0f);
            for (int i = 0; i < 4; i++) {
                Zombie z = put(level, stage, new int[] {0, 3, 5, 12}[i], i * 2.0 - 3.0, -1.0, 0.0f, i == 3);
                Combat.pause(z, 100000);
                z.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(i == 3 ? 0.1992 : 0.02);
                all.add(z);
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.6, 1.7, 5.2, 0.0, 0.7, 0.0));
        List<Cue> cues = new ArrayList<>();
        cues.add(new Cue(8, level -> hit(level, all.get(0), 0.0f)));
        cues.add(new Cue(26, level -> hit(level, all.get(1), 90.0f)));
        cues.add(new Cue(44, level -> hit(level, all.get(2), 180.0f)));
        cues.add(new Cue(66, level -> ((Shambler) all.get(0)).motor().lose(level, ZombieBody.LEFT_ARM, all.get(0).position().add(-2.0, 0.0, 2.0))));
        cues.add(new Cue(92, level -> ((Shambler) all.get(1)).motor().lose(level, ZombieBody.RIGHT_ARM, all.get(1).position().add(1.0, 0.0, 2.0))));
        cues.add(new Cue(112, level -> {
            all.get(3).setNoAi(false);
            ((Shambler) all.get(3)).motor().lose(level, ZombieBody.LEGS, all.get(3).position().add(0.0, 0.0, 3.0));
            all.get(3).setTarget(target[0]);
        }));
        for (int frame = 120; frame < 300; frame += 10) {
            cues.add(new Cue(frame, level -> all.get(3).setTarget(target[0])));
        }
        record(steps, "film_zombies_treffer", 300, cues, still());
    }

    private static void hit(ServerLevel level, Zombie zombie, float from) {
        Vec3 at = zombie.position().add(Vec3.directionFromRotation(0.0f, zombie.yBodyRot + from).scale(2.0));
        Mob striker = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(level, EntitySpawnReason.COMMAND);
        striker.setPos(at.x, at.y, at.z);
        zombie.hurtServer(level, level.damageSources().mobAttack(striker), 6.0f);
    }

    /** Alle Arten zu fallen. */
    private static void deaths(Deque<Step> steps, Stage stage) {
        List<Zombie> all = new ArrayList<>();
        ZombieClip[] ends = {ZombieClip.TOD_VORN, ZombieClip.TOD_KNIE, ZombieClip.TOD_KOPF, ZombieClip.TOD_DREH, ZombieClip.TOD_HINTEN};
        steps.add(Step.server(level -> {
            for (int i = 0; i < ends.length; i++) {
                all.add(put(level, stage, new int[] {1, 6, 0, 3, 8}[i], i * 2.4 - 4.8, 0.0, 0.0f, true));
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.6, 2.0, 6.6, 0.0, 0.7, 0.0));
        List<Cue> cues = new ArrayList<>();
        for (int i = 0; i < ends.length; i++) {
            int index = i;
            cues.add(new Cue(8 + i * 16, level -> {
                Zombie z = all.get(index);
                z.hurtServer(level, level.damageSources().generic(), 1000.0f);
                ((Shambler) z).motor().fall(level, ends[index]);
            }));
        }
        record(steps, "film_zombies_tode", 140, cues, still());
    }
}
