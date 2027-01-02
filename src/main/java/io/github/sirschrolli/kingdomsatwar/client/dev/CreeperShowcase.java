package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.beast.CreeperHide;
import io.github.sirschrolli.kingdomsatwar.client.boss.BossBarRenderer;
import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Family;
import io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Style;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Temper;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper.Look;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.UrkriecherEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Vorführung der Kriecher von 2.0: alle elf Arten aus der Nähe, getarnt, vom Blitz getroffen; dazu Filme von Gang, Attacken, Explosion und Tod. */
final class CreeperShowcase {
    private CreeperShowcase() {}

    private static Block ground(Look look) {
        return switch (look) {
            case WALD, DSCHUNGEL -> Blocks.GRASS_BLOCK;
            case WUESTE -> Blocks.SAND;
            case SCHNEE -> Blocks.SNOW_BLOCK;
            case HOEHLE -> Blocks.STONE;
            case SUMPF -> Blocks.MUD;
            case KUESTE -> Blocks.SAND;
            case BERG -> Blocks.COARSE_DIRT;
            case TIEFE -> Blocks.DEEPSLATE;
            case GLUT -> Blocks.NETHERRACK;
            case LEERE -> Blocks.END_STONE;
        };
    }

    /** Der Boden, auf dem diese Art zu Hause ist: {@code x0} bis {@code x1}, über die ganze Tiefe. */
    private static void floor(ServerLevel level, Stage stage, Look look, int x0, int x1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = -10; z <= 12; z++) {
                level.setBlock(new BlockPos(OX + x, stage.y - 1, OZ + z), ground(look).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static PlantCreeper put(ServerLevel level, Stage stage, Look look, double x, double z, float yaw, boolean still) {
        PlantCreeper mob = ModEntities.CREEPER.get().create(level, EntitySpawnReason.COMMAND);
        mob.setLook(look);
        RulerShowcase.place(level, mob, new Vec3(OX + x, stage.y, OZ + z), yaw, still);
        Combat.pause(mob, 100000);
        return mob;
    }

    private static UrkriecherEntity giant(ServerLevel level, Stage stage, double x, double z, float yaw, boolean still) {
        UrkriecherEntity giant = CreeperEntities.URKRIECHER.get().create(level, EntitySpawnReason.COMMAND);
        RulerShowcase.place(level, giant, new Vec3(OX + x, stage.y, OZ + z), yaw, still);
        return giant;
    }

    /** Einer, der alles aushält und nur dasteht. */
    private static LivingEntity dummy(ServerLevel level, Stage stage, double x, double z, float yaw) {
        Mob knight = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(level, EntitySpawnReason.COMMAND);
        RulerShowcase.place(level, knight, new Vec3(OX + x, stage.y, OZ + z), yaw, false);
        knight.removeFreeWill();
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(800.0);
        knight.setHealth(800.0f);
        knight.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.5);
        return knight;
    }

    // =====================================================================================
    // Bilder
    // =====================================================================================

    static void portraits(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        Look[] all = Look.values();
        steps.add(Step.once(minecraft -> tailor()));
        for (int row = 0; row < 3; row++) {
            int from = row * 4;
            int count = Math.min(4, all.length - from);
            for (String what : new String[] {"kriecher_reihe", "kriecher_tarnung"}) {
                String name = what + (row + 1);
                if (!Step.wanted(name)) {
                    continue;
                }
                boolean hidden = what.endsWith("tarnung");
                steps.add(Step.server(level -> {
                    RulerShowcase.clear(level, stage);
                    for (int i = 0; i < count; i++) {
                        floor(level, stage, all[from + i], i * 4 - 8, i * 4 - 5);
                        PlantCreeper mob = put(level, stage, all[from + i], i * 4 - 6, 0.0, 22.0f, true);
                        if (hidden) {
                            mob.motor().hide(true);
                        }
                    }
                }));
                steps.add(RulerShowcase.at(stage, 0.0, 2.6, 11.5, 0.0, 0.9, 0.0));
                steps.add(Step.waitTicks(70));
                steps.add(Step.waitForChunks(800));
                steps.add(Step.screenshot(name));
                for (int i = 0; i < count; i++) {
                    double x = i * 4 - 6;
                    steps.add(RulerShowcase.at(stage, x + 0.3, 1.7, 2.75, x, 0.98, 0.0));
                    steps.add(Step.waitTicks(14));
                    steps.add(Step.screenshot(name + "_" + all[from + i].id()));
                    if (!hidden) {
                        steps.add(RulerShowcase.at(stage, x - 0.3, 1.8, -2.75, x, 0.98, 0.0));
                        steps.add(Step.waitTicks(14));
                        steps.add(Step.screenshot(name + "_" + all[from + i].id() + "_hinten"));
                    }
                }
            }
        }
        if (Step.wanted("kriecher_aura")) {
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, Look.WALD, -10, 10);
                for (int i = 0; i < 4; i++) {
                    PlantCreeper mob = put(level, stage, new Look[] {Look.WALD, Look.TIEFE, Look.SUMPF, Look.GLUT}[i], i * 2.6 - 3.9, 0.0, 16.0f, true);
                    net.minecraft.world.entity.LightningBolt bolt = net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
                    mob.thunderHit(level, bolt);
                    mob.setHealth(mob.getMaxHealth());
                    mob.clearFire();
                }
            }));
            steps.add(RulerShowcase.at(stage, 0.0, 1.9, 7.0, 0.0, 0.9, 0.0));
            steps.add(Step.waitTicks(50));
            steps.add(Step.screenshot("kriecher_aura"));
        }
    }

    /** Misst, wie lange der erste Anblick jeder Art dauert (die Haut wird dann geschneidert). */
    private static void tailor() {
        CreeperHide.reset();
        for (int round = 0; round < 2; round++) {
            StringBuilder line = new StringBuilder();
            long all = System.nanoTime();
            for (Look look : Look.values()) {
                long from = System.nanoTime();
                CreeperHide.of(look.id());
                line.append(' ').append(look.id()).append(String.format(java.util.Locale.ROOT, " %.1f", (System.nanoTime() - from) / 1.0e6));
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Creeperhaut, Durchgang {}: zusammen {} ms;{}", round + 1, String.format(java.util.Locale.ROOT, "%.1f", (System.nanoTime() - all) / 1.0e6), line);
            CreeperHide.reset();
        }
    }

    /** Der Urkriecher wach und schlafend, daneben ein Mensch und ein Waldkriecher; dazu der Kopf als Block und auf dem Kopf und seine Lebensleiste. */
    static void giants(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        for (String what : new String[] {"kriecher_riese", "kriecher_riese_schlaf"}) {
            boolean sleeps = what.endsWith("schlaf");
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, Look.WALD, -14, 14);
                UrkriecherEntity giant = giant(level, stage, 0.0, 0.0, 24.0f, true);
                if (!sleeps) {
                    giant.setAwake(true);
                }
                put(level, stage, Look.WALD, -4.2, 1.0, 10.0f, true);
                dummy(level, stage, 3.9, 1.4, 20.0f).setNoGravity(false);
            }));
            steps.add(RulerShowcase.at(stage, 1.2, 2.6, 10.0, 0.0, 2.0, 0.0));
            steps.add(Step.waitTicks(60));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot(what));
            steps.add(RulerShowcase.at(stage, 2.4, 2.8, 5.8, 0.2, 2.4, 0.0));
            steps.add(Step.waitTicks(14));
            steps.add(Step.screenshot(what + "_nah"));
        }
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (int i = 0; i < 3; i++) {
                level.setBlock(new BlockPos(OX + i * 2 - 2, stage.y, OZ), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(OX + i * 2 - 2, stage.y + 1, OZ), (i == 1 ? Blocks.ZOMBIE_HEAD : Blocks.CREEPER_HEAD).defaultBlockState()
                        .setValue(net.minecraft.world.level.block.SkullBlock.ROTATION, i == 2 ? 6 : 0), Block.UPDATE_CLIENTS);
            }
            LivingEntity wearer = dummy(level, stage, 3.6, 0.0, 20.0f);
            wearer.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CREEPER_HEAD));
        }));
        steps.add(RulerShowcase.at(stage, 0.6, 1.9, 4.6, 0.6, 1.2, 0.0));
        steps.add(Step.waitTicks(50));
        steps.add(Step.screenshot("kriecher_kopf"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(4);
            minecraft.resizeGui();
            BossBarRenderer.devReset();
            minecraft.gui.setScreen(new BossBarGalleryScreen(new String[] {"urkriecher", "urkriecher"}, new float[] {0.86f, 0.34f}, 1, 30));
        }));
        steps.add(Step.waitTicks(70));
        steps.add(Step.screenshot("kriecher_leiste"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
    }

    // =====================================================================================
    // Filme (jeder in einem eigenen Lauf)
    // =====================================================================================

    static void film(Deque<Step> steps, String scene) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
        switch (scene) {
            case "film_kriecher_angriff1" -> attacks(steps, stage, scene, Look.WALD, Look.WUESTE, Look.SCHNEE);
            case "film_kriecher_angriff2" -> attacks(steps, stage, scene, Look.HOEHLE, Look.DSCHUNGEL, Look.SUMPF);
            case "film_kriecher_angriff3" -> attacks(steps, stage, scene, Look.KUESTE, Look.BERG, Look.TIEFE);
            case "film_kriecher_angriff4" -> attacks(steps, stage, scene, Look.LEERE, Look.GLUT);
            case "film_kriecher_knall1" -> bursts(steps, stage, scene, Look.WALD, Look.WUESTE, Look.SCHNEE, Look.HOEHLE);
            case "film_kriecher_knall2" -> bursts(steps, stage, scene, Look.DSCHUNGEL, Look.SUMPF, Look.KUESTE, Look.BERG);
            case "film_kriecher_knall3" -> bursts(steps, stage, scene, Look.TIEFE, Look.GLUT, Look.LEERE);
            case "film_kriecher_riese" -> giant(steps, stage, scene);
            case "film_kriecher_gang" -> walk(steps, stage, scene);
            case "film_kriecher_tarnung" -> ambush(steps, stage, scene);
            case "film_kriecher_spaehen" -> peek(steps, stage, scene);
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

    /** Wie weit weg ihr Ziel bei dieser Attacke stehen soll, und wie lange sie dauert (Bilder). */
    private static double gap(Look look) {
        return switch (look) {
            case HOEHLE -> 3.0;
            case SUMPF, LEERE -> 5.0;
            case SCHNEE, GLUT, BERG -> 7.5;
            default -> 6.0;
        };
    }

    private static int lasts(Look look) {
        return switch (look) {
            case WUESTE -> 56;
            case SUMPF, KUESTE, LEERE -> 92;
            case SCHNEE, BERG, DSCHUNGEL -> 86;
            default -> 80;
        };
    }

    private static void attacks(Deque<Step> steps, Stage stage, String name, Look... looks) {
        List<PlantCreeper> mobs = new ArrayList<>();
        List<LivingEntity> targets = new ArrayList<>();
        int[] starts = new int[looks.length + 1];
        for (int i = 0; i < looks.length; i++) {
            starts[i + 1] = starts[i] + lasts(looks[i]);
        }
        steps.add(Step.server(level -> {
            for (int i = 0; i < looks.length; i++) {
                double x = (i - 1) * 12.0;
                floor(level, stage, looks[i], (i - 1) * 12 - 6, (i - 1) * 12 + 5);
                double gap = gap(looks[i]);
                targets.add(dummy(level, stage, x + gap / 2.0, 0.0, 90.0f));
                PlantCreeper mob = put(level, stage, looks[i], x - gap / 2.0, 0.0, -90.0f, false);
                mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
                Combat.setStyle(mob, new Style(Temper.ZAEH, Family.of(mob).pool(false), 1.0f));
                mob.motor().settle(100000);
                mobs.add(mob);
            }
        }));
        steps.add(RulerShowcase.at(stage, -12.0, 2.3, 8.0, -12.0, 0.95, 0.0));
        List<Cue> cues = new ArrayList<>();
        for (int i = 0; i < looks.length; i++) {
            int index = i;
            cues.add(new Cue(starts[i] + 6, level -> {
                MoveKind kind = Family.of(mobs.get(index)).pool(false).getFirst();
                mobs.get(index).setTarget(targets.get(index));
                Combat.force(mobs.get(index), kind, targets.get(index));
            }));
            // (danach soll keiner mehr hinlaufen oder zünden)
            cues.add(new Cue(starts[i + 1] - 1, level -> {
                mobs.get(index).setTarget(null);
                mobs.get(index).discard();
            }));
        }
        int[] frame = {0};
        record(steps, name, starts[looks.length], cues, minecraft -> {
            int now = frame[0]++;
            int i = 0;
            while (i < looks.length - 1 && now >= starts[i + 1]) {
                i++;
            }
            // (die Kamera geht mit, wenn einer losstürmt)
            double from = mobs.get(i).getX();
            double to = targets.get(i).getX();
            double x = (from + to) / 2.0;
            double far = Math.max(4.3, 2.5 + Math.abs(to - from) * 0.42);
            RulerShowcase.look(minecraft, new Vec3(x + 1.7, stage.y + 1.1 + far * 0.18, OZ + far), new Vec3(x + 0.1, stage.y + 0.95, OZ));
        });
    }

    /** Sie zünden, zerplatzen, und was bleibt, wächst aus dem Boden. */
    private static void bursts(Deque<Step> steps, Stage stage, String name, Look... looks) {
        List<PlantCreeper> mobs = new ArrayList<>();
        int each = 78;
        steps.add(Step.server(level -> {
            for (int i = 0; i < looks.length; i++) {
                int x = i * 9 - 14;
                floor(level, stage, looks[i], x - 4, x + 4);
                mobs.add(put(level, stage, looks[i], x + 0.5, 0.0, 20.0f, false));
                mobs.get(i).getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
                mobs.get(i).motor().settle(100000);
            }
        }));
        steps.add(RulerShowcase.at(stage, -13.5, 3.0, 7.5, -13.5, 0.6, 0.0));
        List<Cue> cues = new ArrayList<>();
        for (int i = 0; i < looks.length; i++) {
            int index = i;
            cues.add(new Cue(i * each + 4, level -> mobs.get(index).ignite()));
        }
        int[] frame = {0};
        record(steps, name, looks.length * each, cues, minecraft -> {
            int i = Math.min(looks.length - 1, frame[0]++ / each);
            double x = i * 9 - 13.5;
            RulerShowcase.look(minecraft, new Vec3(OX + x + 1.0, stage.y + 3.2, OZ + 6.4), new Vec3(OX + x, stage.y + 0.7, OZ));
        });
    }

    /** Der Urkriecher steht auf und zeigt seine vier Künste. */
    private static void giant(Deque<Step> steps, Stage stage, String name) {
        UrkriecherEntity[] giant = {null};
        LivingEntity[] target = {null};
        steps.add(Step.server(level -> {
            floor(level, stage, Look.WALD, -18, 18);
            giant[0] = giant(level, stage, -3.0, 0.0, -90.0f, false);
            giant[0].getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
            target[0] = dummy(level, stage, 1.8, 0.0, 90.0f);
        }));
        steps.add(RulerShowcase.at(stage, 3.6, 2.7, 7.0, -0.3, 1.75, 0.0));
        List<Cue> cues = new ArrayList<>();
        cues.add(new Cue(14, level -> giant[0].miniBoss().wake(level, null)));
        String[] arts = {"stomp", "roar", "roots", "seeds"};
        for (int i = 0; i < arts.length; i++) {
            int index = i;
            cues.add(new Cue(80 + i * 68, level -> {
                double x = OX + (index == 0 ? 0.6 : index == 3 ? 6.5 : 4.0);
                target[0].snapTo(x, stage.y, OZ, 90.0f, 0.0f);
                giant[0].miniBoss().force(level, arts[index], target[0]);
            }));
        }
        // (am Ende sinkt er um und wird wieder ein Hügel)
        cues.add(new Cue(80 + 4 * 68, level -> {
            target[0].discard();
            giant[0].hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
        }));
        record(steps, name, 80 + 4 * 68 + 90, cues, minecraft -> { });
    }

    /** Einer nach dem anderen läuft vorbei: Jeder geht anders. */
    private static void walk(Deque<Step> steps, Stage stage, String name) {
        List<PlantCreeper> mobs = new ArrayList<>();
        steps.add(Step.server(level -> {
            floor(level, stage, Look.WALD, -18, 18);
            for (Look look : Look.values()) {
                PlantCreeper mob = put(level, stage, look, -3.4 - look.ordinal() * 2.3, 0.0, -90.0f, true);
                mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.24);
                mob.motor().settle(100000);
                mob.removeAllGoals(goal -> true);
                mobs.add(mob);
            }
        }));
        steps.add(RulerShowcase.at(stage, 1.3, 1.5, 3.3, 0.2, 0.95, 0.0));
        List<Cue> cues = new ArrayList<>();
        for (int frame = 4; frame < 300; frame += 8) {
            cues.add(new Cue(frame, level -> mobs.forEach(m -> {
                m.setNoAi(false);
                Combat.pause(m, 100000);
                m.getNavigation().moveTo(m.getX() + 7.0, m.getY(), OZ, 1.0);
            })));
        }
        record(steps, name, 300, cues, minecraft -> { });
    }

    /** Alle elf liegen in der Tarnung; ab und zu glimmen darin zwei Augen. */
    private static void peek(Deque<Step> steps, Stage stage, String name) {
        steps.add(Step.server(level -> {
            floor(level, stage, Look.WALD, -18, 18);
            Look[] looks = {Look.WALD, Look.WUESTE, Look.BERG, Look.DSCHUNGEL};
            for (int i = 0; i < looks.length; i++) {
                put(level, stage, looks[i], i * 1.7 - 2.55, 0.0, 0.0f, true).motor().hide(true);
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 1.0, 3.1, 0.0, 0.55, 0.0));
        record(steps, name, 180, new ArrayList<>(), minecraft -> { });
    }

    /** Sechs liegen in der Tarnung und brechen nacheinander hervor. */
    private static void ambush(Deque<Step> steps, Stage stage, String name) {
        Look[] looks = {Look.WALD, Look.WUESTE, Look.SCHNEE, Look.BERG, Look.HOEHLE, Look.TIEFE};
        List<PlantCreeper> mobs = new ArrayList<>();
        steps.add(Step.server(level -> {
            for (int i = 0; i < looks.length; i++) {
                floor(level, stage, looks[i], i * 3 - 9, i * 3 - 7);
                PlantCreeper mob = put(level, stage, looks[i], i * 3 - 7.5, 0.0, 10.0f, false);
                mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
                mob.motor().hide(true);
                mobs.add(mob);
            }
        }));
        steps.add(RulerShowcase.at(stage, -7.2, 1.6, 3.6, -7.5, 0.8, 0.0));
        // (zu Beginn der Aufnahme glimmen gerade die Augen auf)
        int each = 46;
        List<Cue> cues = new ArrayList<>();
        for (int i = 0; i < looks.length; i++) {
            int index = i;
            cues.add(new Cue(i * each + 20, level -> mobs.get(index).motor().rise(null)));
        }
        int[] frame = {0};
        record(steps, name, looks.length * each, cues, minecraft -> {
            double x = Math.min(looks.length - 1, frame[0]++ / each) * 3 - 7.5;
            RulerShowcase.look(minecraft, new Vec3(OX + x + 0.3, stage.y + 1.6, OZ + 3.6), new Vec3(OX + x, stage.y + 0.8, OZ));
        });
    }
}
