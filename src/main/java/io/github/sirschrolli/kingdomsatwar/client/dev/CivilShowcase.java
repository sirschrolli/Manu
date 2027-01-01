package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.curse.PriestEntity;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Archaeology;
import io.github.sirschrolli.kingdomsatwar.registry.Cursed;
import io.github.sirschrolli.kingdomsatwar.registry.Inns;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import io.github.sirschrolli.kingdomsatwar.trade.CaravanLeader;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;

/** Bürger, Dorfbewohner und Reisende in 3D (seit 2.0): wie verschieden sie aussehen, wie sie herumstehen und reden, ihre Arbeit, Priester, Wanderer, Vampire, Aufruhr. */
final class CivilShowcase {
    private CivilShowcase() {}

    private static <T extends Mob> T person(ServerLevel level, Stage stage, EntityType<T> type, int number, double x, double z, float yaw, boolean still, Consumer<T> setup) {
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        mob.setUUID(new UUID(0x4C455554L, number * 7919L + 13));
        mob.snapTo(OX + x, stage.y, OZ + z, yaw, 0.0f);                                        // (wer sich sein Zuhause merkt, soll dieses nehmen)
        setup.accept(mob);
        RulerShowcase.place(level, mob, new Vec3(OX + x, stage.y, OZ + z), yaw, still);
        mob.setCustomNameVisible(false);
        return mob;
    }

    private static CitizenEntity citizen(ServerLevel level, Stage stage, Profession profession, boolean woman, int number, double x, double z, float yaw, boolean still) {
        return person(level, stage, ModEntities.CITIZEN.get(), number, x, z, yaw, still, c -> {
            c.setProfession(profession);
            c.setVariant(woman ? profession.variants() - 1 : 0);
        });
    }

    private static VillagerEntity villager(ServerLevel level, Stage stage, VillageProfession profession, boolean woman, int number, double x, double z, float yaw, boolean still) {
        return person(level, stage, ModEntities.VILLAGER.get(), number, x, z, yaw, still, v -> {
            v.setProfession(profession);
            v.setVariant(woman ? profession.variants() - 1 : 0);
        });
    }

    /** Wer durchs Land zieht, nebeneinander. */
    private static void travellers(ServerLevel level, Stage stage, double z, float yaw) {
        List<EntityType<? extends Mob>> types = List.of(ModEntities.WANDERING_TRADER.get(), Archaeology.ARCHAEOLOGIST.get(), Inns.TRAVELER.get(), Inns.TRAVELER.get(), Inns.TRAVELER.get(),
                ModEntities.GUILD_HERALD.get(), Cursed.PRIEST.get(), Trade.CARAVAN_LEADER.get(), ModEntities.DUNGEON_TRADER.get(), ModEntities.WANDERER.get());
        for (int i = 0; i < types.size(); i++) {
            double x = (i - (types.size() - 1) / 2.0) * 1.5;
            float turn = yaw - (float) x * 3.0f;
            if (types.get(i) == Trade.CARAVAN_LEADER.get()) {
                // er geht wieder, wenn er kein Ziel hat
                Vec3 at = new Vec3(OX + x, stage.y, OZ + z);
                CaravanLeader leader = CaravanLeader.spawn(level, at, at.add(600.0, 0.0, 0.0), null);
                if (leader != null) {
                    leader.pack().forEach(net.minecraft.world.entity.Entity::discard);
                    leader.setNoAi(true);
                    leader.addTag("kaw_showcase");
                    leader.snapTo(at.x, at.y, at.z, turn, 0.0f);
                    leader.setYBodyRot(turn);
                    leader.setYHeadRot(turn);
                }
                continue;
            }
            traveller(level, stage, types.get(i), i, x, z, turn);
        }
    }

    private static <T extends Mob> T traveller(ServerLevel level, Stage stage, EntityType<T> type, int number, double x, double z, float yaw) {
        return person(level, stage, type, 300 + number, x, z, yaw, true, mob -> {
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.COMMAND, null);
            if (mob instanceof io.github.sirschrolli.kingdomsatwar.inn.TravelerEntity traveler) {
                traveler.setup(io.github.sirschrolli.kingdomsatwar.inn.TravelerEntity.Kind.byIndex(number - 2), number % 3, "", null, null, Long.MAX_VALUE);
                if (number == 4) {
                    traveler.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                }
            }
        });
    }

    /** Alle Berufe, Männer und Frauen, von vorn; die Reisenden auch von hinten. */
    static void line(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderer.quiet = true));
        for (int sex = 0; sex < 2; sex++) {
            boolean woman = sex == 1;
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                Profession[] all = Profession.values();
                for (int i = 0; i < all.length; i++) {
                    double x = (i - (all.length - 1) / 2.0) * 1.5;
                    citizen(level, stage, all[i], woman, i + (woman ? 40 : 0), x, 0.0, (float) -x * 3.0f, true);
                }
            }));
            steps.add(RulerShowcase.at(stage, 0.0, 1.9, 9.6, 0.0, 1.0, 0.0));
            steps.add(Step.waitTicks(80));
            steps.add(Step.screenshot("alltag_buerger_" + sex));
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                VillageProfession[] all = VillageProfession.values();
                for (int i = 0; i < all.length; i++) {
                    int row = i % 2;
                    double x = (i / 2 - 4.0) * 1.7 + row * 0.85;
                    villager(level, stage, all[i], woman, 100 + i + (woman ? 40 : 0), x, row == 0 ? 0.8 : -1.2, (float) -x * 3.0f, true);
                }
            }));
            steps.add(RulerShowcase.at(stage, 0.0, 2.9, 9.8, 0.0, 0.9, -0.4));
            steps.add(Step.waitTicks(80));
            steps.add(Step.screenshot("alltag_dorf_" + sex));
        }
        for (int side = 0; side < 2; side++) {
            float yaw = side * 180.0f;
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                travellers(level, stage, 0.0, yaw);
            }));
            steps.add(RulerShowcase.at(stage, 0.0, 1.9, 9.6, 0.0, 1.0, 0.0));
            steps.add(Step.waitTicks(60));
            steps.add(Step.screenshot("alltag_reisende_" + side));
        }
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
    }

    private static void eye(Stage stage, Vec3 eye, Vec3 target) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vec3 to = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
        player.snapTo(OX + eye.x, stage.y + eye.y - player.getEyeHeight(), OZ + eye.z, yaw, pitch);
        player.setOldPosAndRot();
        player.yHeadRot = player.yHeadRotO = yaw;
    }

    private static Vec3 mix(Vec3 a, Vec3 b, double t) {
        double s = t * t * (3.0 - 2.0 * t);
        return a.add(b.subtract(a).scale(s));
    }

    private static void film(Deque<Step> steps, Stage stage, String name, int ticks, java.util.function.IntConsumer server, DoubleFunction<Vec3[]> path) {
        steps.add(Step.record(name, ticks, f -> Minecraft.getInstance().getSingleplayerServer().execute(() -> server.accept(f)), f -> 2, t -> {
            Vec3[] now = path.apply(Math.clamp(t / ticks, 0.0, 1.0));
            eye(stage, now[0], now[1]);
        }));
    }

    /** Für den Film: die Kamera geht an ihnen entlang – erst die Bürger, dann das Dorf, dann wer durchs Land zieht. */
    static void parade(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderer.quiet = true));
        for (int part = 0; part < 3; part++) {
            int which = part;
            int count = part == 0 ? Profession.values().length : part == 1 ? VillageProfession.values().length : 10;
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                if (which == 2) {
                    travellers(level, stage, 0.0, -12.0f);
                    return;
                }
                for (int i = 0; i < count; i++) {
                    double x = (i - (count - 1) / 2.0) * 1.5;
                    if (which == 0) {
                        citizen(level, stage, Profession.values()[i], i % 2 == 1, 200 + i, x, 0.0, -12.0f, true);
                    } else {
                        villager(level, stage, VillageProfession.values()[i], i % 2 == 0, 240 + i, x, 0.0, -12.0f, true);
                    }
                }
            }));
            double reach = (count - 1) * 0.75;
            steps.add(RulerShowcase.at(stage, -reach + 1.5, 1.7, 3.9, -reach + 2.2, 1.05, 0.0));
            steps.add(Step.waitTicks(70));
            film(steps, stage, "film_alltag_reihe" + (part + 1), part == 1 ? 170 : 110, f -> { },
                    t -> new Vec3[] {new Vec3(-reach + 1.5 + (2.0 * reach - 3.0) * t, 1.65, 3.7), new Vec3(-reach + 2.0 + (2.0 * reach - 3.0) * t, 1.08, 0.0)});
        }
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
    }

    /** Auf dem Platz: Sie stehen zu zweit und zu dritt beisammen und reden, einer wartet allein, zwei gehen vorbei, und einer rennt, weil ihm jemand wehgetan hat. */
    static void square(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderer.quiet = true));
        List<Mob> walkers = new ArrayList<>();
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            villager(level, stage, VillageProfession.BAKER, true, 1, -3.4, 0.2, -70.0f, true);
            villager(level, stage, VillageProfession.FISHER, false, 2, -1.9, 0.0, 80.0f, true);
            villager(level, stage, VillageProfession.PEASANT, true, 3, -2.7, -1.2, 10.0f, true);
            citizen(level, stage, Profession.MERCHANT, false, 4, 1.7, 0.4, -75.0f, true);
            citizen(level, stage, Profession.INNKEEPER, true, 5, 3.2, 0.2, 70.0f, true);
            villager(level, stage, VillageProfession.SCRIBE, false, 6, 0.0, -2.6, -6.0f, true);
            villager(level, stage, VillageProfession.SHEPHERD, false, 7, 5.3, -1.6, 24.0f, true);
            citizen(level, stage, Profession.SMITH, false, 8, -5.6, -1.6, -24.0f, true);
            walkers.clear();
            walkers.add(villager(level, stage, VillageProfession.FARMER, true, 9, -9.0, 2.0, -90.0f, false));
            walkers.add(citizen(level, stage, Profession.LUMBERJACK, false, 10, 9.5, -3.6, 90.0f, false));
            walkers.add(villager(level, stage, VillageProfession.PEASANT, false, 11, 11.0, 1.4, 90.0f, false));
            for (Mob walker : walkers) {
                walker.goalSelector.removeAllGoals(goal -> true);
                walker.targetSelector.removeAllGoals(goal -> true);
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 1.8, 6.4, 0.0, 1.1, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        film(steps, stage, "film_alltag_platz", 320, f -> {
            if (f % 10 == 0) {
                walkers.get(0).getNavigation().moveTo(OX + 12.0, stage.y, OZ + 2.0, 0.55);
                walkers.get(1).getNavigation().moveTo(OX - 12.0, stage.y, OZ - 3.6, 0.55);
                if (f > 400) {
                    walkers.get(2).getNavigation().moveTo(OX - 12.0, stage.y, OZ + 1.4, 1.25);
                }
            }
            if (f == 396) {
                walkers.get(2).hurtServer((ServerLevel) walkers.get(2).level(), walkers.get(2).damageSources().generic(), 1.0f);
            }
        }, t -> new Vec3[] {mix(new Vec3(-4.4, 1.75, 4.6), new Vec3(3.6, 1.8, 5.0), t), mix(new Vec3(-2.6, 1.15, -0.4), new Vec3(1.8, 1.1, -0.2), t)});
        steps.add(Step.screenshot("alltag_platz"));
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
    }

    /** Was jeder Beruf bei der Arbeit tut: erst die Bürger, dann die Dorfbewohner; die Kamera geht an ihnen entlang. */
    static void work(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderer.quiet = true));
        List<Mob> hands = new ArrayList<>();
        for (int half = 0; half < 2; half++) {
            boolean village = half == 1;
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                hands.clear();
                int count = village ? VillageProfession.values().length - 2 : Profession.values().length;
                for (int i = 0; i < count; i++) {
                    double x = (i - (count - 1) / 2.0) * 1.9;
                    if (village) {
                        VillagerEntity one = villager(level, stage, VillageProfession.values()[i < 1 ? 0 : i + 1], i % 2 == 1, 100 + i, x, 0.0, -18.0f, true);
                        one.setWorking(true);
                        hands.add(one);
                    } else {
                        CitizenEntity one = citizen(level, stage, Profession.values()[i], i % 3 == 1, i, x, 0.0, -18.0f, true);
                        one.setWorking(true);
                        hands.add(one);
                    }
                }
            }));
            double reach = village ? 13.0 : 8.4;
            steps.add(RulerShowcase.at(stage, -reach, 1.8, 4.4, -reach + 1.0, 1.0, 0.0));
            steps.add(Step.waitTicks(60));
            film(steps, stage, village ? "film_alltag_dorfarbeit" : "film_alltag_arbeit", village ? 380 : 260, f -> {
                for (int i = 0; i < hands.size(); i++) {
                    if ((f + i * 14) % 56 == 0) {
                        if (hands.get(i) instanceof CitizenEntity one) {
                            one.swingArm();
                        } else if (hands.get(i) instanceof VillagerEntity one) {
                            one.swingArm();
                        }
                    }
                }
            }, t -> new Vec3[] {new Vec3(-reach + 2.0 * reach * t, 1.7, 4.3), new Vec3(-reach + 1.2 + 2.0 * reach * t, 1.05, 0.0)});
            steps.add(Step.screenshot(village ? "alltag_dorfarbeit" : "alltag_arbeit"));
        }
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
    }

    /** Priester, Wanderer am Feuer, Aufruhr; zuletzt die Vampire in der Nacht. */
    static void special(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderer.quiet = true));
        steps.add(Step.command("time set 13300"));                                              // (am Tag packt der Wanderer zusammen)
        List<CitizenEntity> mob = new ArrayList<>();
        PriestEntity[] priest = new PriestEntity[1];
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            mob.clear();
            priest[0] = person(level, stage, Cursed.PRIEST.get(), 20, -5.6, 0.0, -12.0f, true, p -> { });
            level.setBlockAndUpdate(BlockPos.containing(OX - 2.6, stage.y, OZ + 1.2), Blocks.CAMPFIRE.defaultBlockState());
            person(level, stage, ModEntities.WANDERER.get(), 21, -2.6, -0.6, 0.0f, true, w -> w.camp(BlockPos.containing(OX - 2.6, stage.y, OZ + 1.2), List.of(), new Vec3(OX - 2.6, stage.y, OZ - 0.6)));
            villager(level, stage, VillageProfession.INNKEEPER, true, 22, 0.4, 0.0, 6.0f, true);
            for (int i = 0; i < 4; i++) {
                Profession profession = List.of(Profession.FARMER, Profession.SMITH, Profession.MERCHANT, Profession.LUMBERJACK).get(i);
                mob.add(citizen(level, stage, profession, i == 2, 30 + i, 3.0 + i * 1.5, i % 2 == 0 ? 0.2 : -0.7, 14.0f, true));
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.6, 1.9, 7.4, 0.6, 0.95, 0.0));
        steps.add(Step.waitTicks(50));
        film(steps, stage, "film_alltag_besonders", 240, f -> {
            for (int i = 0; i < mob.size(); i++) {
                CitizenEntity one = mob.get(i);
                if (f < 300 && f % 12 == 0 && !one.hasSurrendered()) {
                    one.rise();                                                                 // (ohne Siedlung käme er gleich wieder zur Ruhe)
                }
                if (f < 300 && (f + i * 24) % 90 == 0) {
                    one.swingArm();
                }
            }
        }, t -> new Vec3[] {mix(new Vec3(-5.0, 1.7, 4.6), new Vec3(5.0, 1.7, 4.8), t), mix(new Vec3(-4.0, 0.95, 0.0), new Vec3(4.6, 1.05, 0.0), t)});
        steps.add(Step.screenshot("alltag_besonders"));
        steps.add(Step.command("time set 18000"));
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            level.removeBlock(BlockPos.containing(OX - 2.6, stage.y, OZ + 1.2), false);
            for (int i = 0; i < 6; i++) {
                VillagerEntity one = villager(level, stage, VillageProfession.values()[i * 2], i % 2 == 1, 60 + i, (i - 2.5) * 1.5, 0.0, 0.0f, true);
                one.setVampire(true);
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 1.8, 6.0, 0.0, 1.1, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("alltag_vampire"));
        steps.add(Step.command("time set 2200"));
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
    }

    /** Nacht: Drei Leute und ein Ritter liegen im Bett, ohne Hut, Helm und Waffen; danach vier Gesichter aus der Nähe (sie blinzeln). */
    static void night(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderer.quiet = true));
        steps.add(Step.command("time set 1500"));
        List<DyeColor> colors = List.of(DyeColor.RED, DyeColor.GREEN, DyeColor.BLUE, DyeColor.ORANGE);
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (int i = 0; i < 4; i++) {
                BlockPos foot = BlockPos.containing(OX - 3.0 + i * 2, stage.y, OZ + 1.0);
                var bed = Blocks.BED.pick(colors.get(i)).defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
                level.setBlock(foot, bed.setValue(BedBlock.PART, BedPart.FOOT), 18);
                level.setBlock(foot.north(), bed.setValue(BedBlock.PART, BedPart.HEAD), 18);
                Mob sleeper = (i == 3 ? ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get() : i == 1 ? ModEntities.CITIZEN.get() : ModEntities.VILLAGER.get()).create(level, EntitySpawnReason.COMMAND);
                sleeper.setUUID(new UUID(0x4C455554L, (80L + i) * 7919L + 13));
                if (sleeper instanceof VillagerEntity villager) {
                    villager.setProfession(i == 0 ? VillageProfession.SHEPHERD : VillageProfession.SCRIBE);
                } else if (sleeper instanceof CitizenEntity citizen) {
                    citizen.setProfession(Profession.FARMER);
                    citizen.setVariant(Profession.FARMER.variants() - 1);
                }
                // (gleich dort, wo er liegen wird: sonst gleitet er noch hin)
                RulerShowcase.place(level, sleeper, new Vec3(foot.getX() + 0.5, stage.y + 0.6875, foot.getZ() - 0.5), 0.0f, true);
                sleeper.setCustomNameVisible(false);
                sleeper.startSleeping(foot.north());
            }
        }));
        steps.add(RulerShowcase.at(stage, 3.4, 3.0, 4.6, 0.4, 0.4, 0.6));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("alltag_schlaf"));
        steps.add(RulerShowcase.at(stage, 0.5, 2.3, 2.2, 0.0, 0.7, 0.5));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("alltag_schlaf_nah"));
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(OX - 5.0, stage.y, OZ - 1.0), BlockPos.containing(OX + 5.0, stage.y, OZ + 2.0))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 18);
            }
            citizen(level, stage, Profession.values()[1], true, 311, -1.35, 0.0, 0.0f, true);
            citizen(level, stage, Profession.values()[3], false, 312, -0.45, 0.0, 0.0f, true);
            villager(level, stage, VillageProfession.values()[4], true, 313, 0.45, 0.0, 0.0f, true);
            villager(level, stage, VillageProfession.values()[6], false, 314, 1.35, 0.0, 0.0f, true);
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 1.62, 2.4, 0.0, 1.5, 0.0));
        steps.add(Step.waitTicks(50));
        film(steps, stage, "film_alltag_blinzeln", 120, f -> { }, t -> new Vec3[] {new Vec3(0.0, 1.62, 2.4), new Vec3(0.0, 1.52, 0.0)});
        steps.add(Step.command("time set 2200"));
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
    }

    /** Feierabend: ein Tisch in der Schankstube, Stühle und eine Bank; sie setzen sich, trinken und essen. */
    static void tavern(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderer.quiet = true));
        List<Mob> guests = new ArrayList<>();
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            BlockPos middle = BlockPos.containing(OX, stage.y, OZ);
            for (int i = -1; i <= 1; i++) {
                level.setBlockAndUpdate(middle.offset(i, 0, 0), ModBlocks.OAK_TABLE.get().defaultBlockState());
                level.setBlockAndUpdate(middle.offset(i, 0, -1), ModBlocks.OAK_CHAIR.get().defaultBlockState().setValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING, net.minecraft.core.Direction.SOUTH));
            }
            level.setBlockAndUpdate(middle.offset(2, 0, 0), ModBlocks.OAK_CHAIR.get().defaultBlockState().setValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING, net.minecraft.core.Direction.WEST));
            level.setBlockAndUpdate(middle.offset(-2, 0, 0), ModBlocks.OAK_CHAIR.get().defaultBlockState().setValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING, net.minecraft.core.Direction.EAST));
            level.setBlockAndUpdate(middle.offset(4, 0, -1), ModBlocks.OAK_BENCH.get().defaultBlockState().setValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING, net.minecraft.core.Direction.SOUTH));
            level.setBlockAndUpdate(middle.offset(5, 0, -1), ModBlocks.OAK_BENCH.get().defaultBlockState().setValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING, net.minecraft.core.Direction.SOUTH));
            guests.clear();
            guests.add(villager(level, stage, VillageProfession.FISHER, false, 71, -6.0, -3.0, 0.0f, false));
            guests.add(villager(level, stage, VillageProfession.MASON, false, 72, 0.5, -5.0, 0.0f, false));
            guests.add(citizen(level, stage, Profession.LUMBERJACK, true, 73, 3.0, -4.0, 0.0f, false));
            guests.add(citizen(level, stage, Profession.MERCHANT, false, 74, 7.0, -3.0, 0.0f, false));
            guests.add(villager(level, stage, VillageProfession.PEASANT, true, 75, -3.0, -5.0, 0.0f, false));
            guests.add(villager(level, stage, VillageProfession.SCRIBE, false, 76, 5.0, -5.0, 0.0f, false));
            guests.add(citizen(level, stage, Profession.INNKEEPER, true, 77, -3.6, 1.6, -60.0f, true));
            for (Mob guest : guests) {
                guest.goalSelector.removeAllGoals(goal -> true);
                guest.targetSelector.removeAllGoals(goal -> true);
            }
            net.minecraft.world.level.levelgen.structure.BoundingBox room = net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(middle.offset(-6, -1, -6), middle.offset(8, 1, 6));
            for (int i = 0; i < 6; i++) {
                if (guests.get(i) instanceof VillagerEntity one) {
                    one.seating().choose(room, pos -> true);
                } else if (guests.get(i) instanceof CitizenEntity one) {
                    one.seating().choose(room, pos -> true);
                }
            }
        }));
        steps.add(RulerShowcase.at(stage, 1.0, 2.1, 6.2, 0.8, 0.8, -0.6));
        steps.add(Step.waitTicks(20));
        film(steps, stage, "film_alltag_taverne", 320, f -> {
            if (f % 2 == 0) {
                for (Mob guest : guests) {
                    if (guest instanceof VillagerEntity one) {
                        one.seating().tick();
                    } else if (guest instanceof CitizenEntity one) {
                        one.seating().tick();
                    }
                }
            }
        }, t -> new Vec3[] {mix(new Vec3(4.8, 2.2, 5.6), new Vec3(-2.6, 1.7, 3.9), t), mix(new Vec3(1.2, 0.9, -0.8), new Vec3(0.2, 0.85, -0.6), t)});
        steps.add(Step.screenshot("alltag_taverne"));
        steps.add(RulerShowcase.at(stage, 3.4, 1.5, 2.0, 0.4, 0.8, -0.8));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("alltag_taverne_nah"));
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            BlockPos middle = BlockPos.containing(OX, stage.y, OZ);
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-3, 0, -2), middle.offset(6, 0, 1))) {
                level.removeBlock(pos, false);
            }
        }));
    }

    /** Vierzig Leute auf einmal: Kostet das viel? */
    static void pace(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderer.quiet = true));
        steps.add(RulerShowcase.at(stage, 0.0, 3.4, 13.0, 0.0, 0.8, -3.0));
        steps.add(Step.waitTicks(60));
        RealmTroopShowcase.measure(steps, "niemand", 160);
        steps.add(Step.server(level -> {
            for (int i = 0; i < 40; i++) {
                double x = (i % 10 - 4.5) * 1.7;
                double z = -(i / 10) * 2.1;
                if (i % 2 == 0) {
                    citizen(level, stage, Profession.values()[i / 2 % Profession.values().length], i % 3 == 0, i, x, z, 0.0f, true).setWorking(i % 4 == 0);
                } else {
                    villager(level, stage, VillageProfession.values()[i / 2 % VillageProfession.values().length], i % 3 == 0, 100 + i, x, z, 0.0f, true).setWorking(i % 4 == 1);
                }
            }
        }));
        steps.add(Step.waitTicks(100));
        RealmTroopShowcase.measure(steps, "vierzig Leute", 160);
        steps.add(Step.screenshot("alltag_vierzig"));
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
    }
}
