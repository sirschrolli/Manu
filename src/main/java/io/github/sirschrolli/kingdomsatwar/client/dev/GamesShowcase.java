package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.HonourShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.HonourShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.architect.WonderPlans;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.games.ArenaPlan;
import io.github.sirschrolli.kingdomsatwar.games.CrowdEntity;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownActions;
import io.github.sirschrolli.kingdomsatwar.games.Arena;
import io.github.sirschrolli.kingdomsatwar.games.ArenaTalk;
import io.github.sirschrolli.kingdomsatwar.games.ArenaTestAccess;
import io.github.sirschrolli.kingdomsatwar.games.Arenas;
import io.github.sirschrolli.kingdomsatwar.games.Fighter;
import io.github.sirschrolli.kingdomsatwar.games.GladiatorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ArenaGames;
import java.util.Deque;
import java.util.Optional;
import java.util.UUID;
import java.util.function.DoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Vorführung (nur Entwicklung): die Große Arena und was darin gespielt wird. */
final class GamesShowcase {
    private GamesShowcase() {}

    static void film(Deque<Step> steps, int[] y, String name, int ticks, DoubleFunction<Vec3[]> path) {
        HonourShowcase.film(steps, y, name, ticks, f -> { }, path);
    }

    static Vec3 mix(double ax, double ay, double az, double bx, double by, double bz, double t) {
        return HonourShowcase.mix(new Vec3(ax, ay, az), new Vec3(bx, by, bz), t);
    }

    /** Die fertige Arena auf einer Wiese; (0, 0, 0) ist für die Kamera die Mitte des Kampfplatzes. */
    static Town.Building[] arena(Deque<Step> steps, int[] y, int time, CrowdEntity[] crowd, int people) {
        Town.Building[] arena = {null};
        HonourShowcase.land(steps, y, time, false);
        steps.add(HonourShowcase.look(y, 0.0, 30.0, -60.0, 0.0, 6.0, 0.0));
        steps.add(Step.server(level -> {
            long started = System.nanoTime();
            BlockPos shift = WonderPlans.local(WonderPlans.ARENA, 0, 0, 0);
            arena[0] = new Town.Building(BuildingType.GRAND_ARENA, new BlockPos(OX - shift.getX(), y[0], OZ - shift.getZ()), Rotation.NONE, 0, Optional.of(WonderPlans.ARENA), 0);
            WonderPlans.blueprint(WonderPlans.ARENA).placeAll(level, arena[0].origin(), Rotation.NONE);
            KingdomsAtWar.LOGGER.info("[Showcase] Arena gebaut in {} ms, Mitte {}, {} Plätze", (System.nanoTime() - started) / 1_000_000L, ArenaPlan.block(arena[0], 0, 0, 0).toShortString(),
                    ArenaPlan.seats().size());
            level.getEntitiesOfClass(ItemEntity.class, new AABB(arena[0].origin()).inflate(60.0)).forEach(ItemEntity::discard);     // (die Blumen der Wiese)
            if (people > 0) {
                crowd[0] = CrowdEntity.gather(level, ArenaPlan.block(arena[0], 0, 0, 0), Rotation.NONE, people);
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1600));
        return arena;
    }

    /** Der Bau und die Menge. */
    static void crowd(Deque<Step> steps) {
        int[] y = new int[1];
        CrowdEntity[] crowd = {null};
        arena(steps, y, 9_400, crowd, CrowdEntity.MOST);
        film(steps, y, "film_aussen", 150, t -> {
            double a = -0.9 + 0.8 * t;
            return new Vec3[] {new Vec3(Math.sin(a) * 58.0, 15.0 + 9.0 * t, -Math.cos(a) * 58.0), new Vec3(0.0, 6.0, 0.0)};
        });
        steps.add(Step.screenshot("aussen"));
        film(steps, y, "film_tor", 90, t -> new Vec3[] {mix(0.0, 1.7, -40.0, 0.0, 1.7, -12.0, t), mix(0.0, 6.0, 0.0, 0.0, 5.0, 14.0, t)});
        steps.add(Step.screenshot("tor"));
        film(steps, y, "film_ruhig", 120, t -> new Vec3[] {mix(-4.0, 1.7, -5.0, 3.0, 1.7, -4.0, t), new Vec3(2.0, 5.5, 14.0)});
        steps.add(Step.screenshot("ruhig"));
        steps.add(Step.server(level -> crowd[0].react(CrowdEntity.Mood.CHEER, 1.0f)));
        film(steps, y, "film_jubel", 90, t -> new Vec3[] {mix(-3.0, 1.7, 2.0, -5.0, 1.8, 1.0, t), new Vec3(-14.0, 6.0, 9.0)});
        steps.add(Step.server(level -> crowd[0].react(CrowdEntity.Mood.CHEER, 1.0f)));
        steps.add(Step.waitTicks(24));
        steps.add(Step.screenshot("jubel"));
        steps.add(Step.server(level -> crowd[0].react(CrowdEntity.Mood.WAVE, 1.0f)));
        film(steps, y, "film_welle", 140, t -> new Vec3[] {mix(0.0, 11.5, -17.0, 3.0, 12.5, -16.0, t), new Vec3(0.0, 3.0, 4.0)});
        steps.add(Step.screenshot("welle"));
        steps.add(Step.server(level -> crowd[0].react(CrowdEntity.Mood.CLAP, 1.0f)));
        film(steps, y, "film_klatschen", 80, t -> new Vec3[] {mix(9.0, 5.4, 6.5, 8.0, 5.6, 7.6, t), new Vec3(14.0, 6.4, 9.5)});
        steps.add(Step.screenshot("klatschen"));
        steps.add(Step.server(level -> crowd[0].react(CrowdEntity.Mood.GASP, 1.0f)));
        film(steps, y, "film_staunen", 40, t -> new Vec3[] {mix(9.0, 5.4, 6.5, 8.0, 5.6, 7.6, t), new Vec3(14.0, 6.4, 9.5)});
        steps.add(Step.server(level -> crowd[0].react(CrowdEntity.Mood.STOMP, 1.0f)));
        film(steps, y, "film_stampfen", 100, t -> new Vec3[] {mix(0.0, 7.6, 12.4, 0.0, 7.4, 11.6, t), new Vec3(0.0, 2.0, -12.0)});
        steps.add(Step.screenshot("stampfen"));
    }

    private static final UUID ID = new UUID(35L, 35L);

    private static Arena open(net.minecraft.server.level.ServerLevel level, Town.Building[] building) {
        return Arenas.open(level, ID, building[0]);
    }

    /** Ein Spieler mit Schwert und Schild, den man kämpfen lässt. */
    private static ServerPlayer challenger(net.minecraft.server.level.ServerLevel level, int y, double x, double z, float yaw) {
        ServerPlayer guest = ShowcaseGuest.join(level, "Herausforderer", new Vec3(OX + 0.5 + x, y, OZ + 0.5 + z), yaw, new ItemStack(Items.DIAMOND_SWORD), GameType.SURVIVAL, player -> {
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        });
        guest.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400.0);
        guest.setHealth(400.0f);
        return guest;
    }

    /** Alle neun nebeneinander auf dem Sand, dann jeder aus der Nähe; dazu der Meister vor dem Tor, der Gong und die Tore. */
    static void fighters(Deque<Step> steps) {
        int[] y = new int[1];
        CrowdEntity[] crowd = {null};
        Town.Building[] building = arena(steps, y, 7_200, crowd, 0);
        GladiatorEntity[] men = new GladiatorEntity[10];
        ServerPlayer[] guest = {null};
        steps.add(Step.server(level -> {
            Arena arena = open(level, building);
            guest[0] = ShowcaseGuest.join(level, "Gast", new Vec3(OX + 0.5, y[0] + 6.0, OZ + 16.5), 180.0f, ItemStack.EMPTY, GameType.CREATIVE);
            for (int i = 0; i < 9; i++) {
                double a = Math.toRadians(-62.0 + i * 15.5);
                Vec3 at = arena.at(new Vec3(Math.sin(a) * 8.6, 0.0, 1.0 + Math.cos(a) * 4.6));
                float yaw = (float) Math.toDegrees(Math.atan2(at.x - (OX + 0.5), -(at.z - (OZ - 7.5)))) ;
                men[i] = GladiatorEntity.call(level, Fighter.LADDER.get(i), at, yaw, null);
                men[i].eyes(arena.at(new Vec3(0.0, 1.0, -8.0)));
            }
            arena.crowd().fill(CrowdEntity.MOST);
        }));
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> {
            ArenaTestAccess.tourney(open(level, building));                                    // (solange gewettet wird, bleiben die Ränge voll)
            open(level, building).crowd().fill(CrowdEntity.MOST);
        }));
        steps.add(Step.waitTicks(50));
        film(steps, y, "film_reihe", 130, t -> new Vec3[] {mix(-6.5, 1.9, -3.5, 6.5, 1.9, -3.5, t), mix(-6.0, 1.3, 3.5, 6.0, 1.3, 3.5, t)});
        steps.add(HonourShowcase.look(y, 0.0, 2.3, -6.6, 0.0, 1.5, 4.0));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("alle"));
        for (int i = 0; i < 9; i++) {
            int n = i;
            double a = Math.toRadians(-62.0 + i * 15.5);
            double x = Math.sin(a) * 8.6;
            double z = 1.0 + Math.cos(a) * 4.6;
            Vec3 dir = new Vec3(0.0 - x, 0.0, -8.0 - z).normalize();
            steps.add(HonourShowcase.look(y, x + dir.x * 2.7 + 0.8, 1.75, z + dir.z * 2.7, x, 1.15, z));
            steps.add(Step.waitTicks(4));
            steps.add(Step.screenshot("k" + (n + 1) + "_" + Fighter.LADDER.get(n).id));
        }
        steps.add(Step.server(level -> {
            for (int i = 0; i < 9; i++) {
                men[i].discard();
            }
        }));
        steps.add(HonourShowcase.look(y, -1.2, 1.8, -30.5, Arena.MASTER.x + 0.5, 1.4, Arena.MASTER.z));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("meister"));
        steps.add(Step.server(level -> ArenaTestAccess.gates(open(level, building), true)));
        film(steps, y, "film_zwinger", 50, t -> new Vec3[] {mix(-2.0, 1.7, 3.0, -1.0, 1.7, 5.0, t), new Vec3(0.3, 1.5, 12.0)});
        steps.add(Step.screenshot("zwinger"));
        film(steps, y, "film_tor", 40, t -> new Vec3[] {mix(2.0, 1.7, -2.0, 1.0, 1.7, -3.5, t), new Vec3(1.5, 2.2, -12.0)});
        steps.add(Step.server(level -> ArenaTestAccess.gates(open(level, building), false)));
        film(steps, y, "film_zu", 30, t -> new Vec3[] {new Vec3(1.0, 1.7, -3.5), new Vec3(1.5, 2.2, -12.0)});
        steps.add(Step.screenshot("tor_zu"));
    }

    /** Die neun Künste, eine nach der anderen, gegen einen Spieler, der stehen bleibt. */
    static void arts(Deque<Step> steps, int from, int to) {
        int[] y = new int[1];
        CrowdEntity[] crowd = {null};
        Town.Building[] building = arena(steps, y, 7_200, crowd, 0);
        ServerPlayer[] guest = {null};
        GladiatorEntity[] foe = {null};
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.server(level -> guest[0] = challenger(level, y[0], 0.0, -2.5, 0.0f)));
        steps.add(Step.waitTicks(20));
        for (int i = from; i < to; i++) {
            Fighter who = Fighter.LADDER.get(i);
            double far = who == Fighter.NET || who == Fighter.NORTH ? 7.0 : who == Fighter.FOX || who == Fighter.PLUME || who == Fighter.LION ? 5.5 : 3.2;
            steps.add(Step.server(level -> {
                Arena arena = open(level, building);
                guest[0].snapTo(OX + 0.5, y[0], OZ - 2.0, 0.0f, 0.0f);
                guest[0].setDeltaMovement(Vec3.ZERO);
                guest[0].setHealth(400.0f);
                guest[0].removeAllEffects();
                foe[0] = ArenaTestAccess.fight(arena, guest[0], who, new Vec3(OX + 0.5, y[0], OZ - 2.5 + far));
                arena.crowd().fill(CrowdEntity.MOST);
            }));
            steps.add(Step.waitTicks(3));
            steps.add(Step.server(level -> foe[0].swordplay().show(level, guest[0])));
            int ticks = who == Fighter.LION ? 150 : who == Fighter.NORTH || who == Fighter.BOAR ? 76 : 66;
            film(steps, y, "film_" + who.id, ticks, t -> new Vec3[] {new Vec3(7.2, 2.3, -4.6 + far * 0.3), new Vec3(0.0, 1.3, -2.0 + far * 0.5)});
            steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] {}: Leben {} von 400, Wirkungen {}", who.id, guest[0].getHealth(), guest[0].getActiveEffects().size())));
        }
    }

    /** Ein ganzer Zweikampf mit Einzug: der Spieler geht durch das Tor, der Gegner kommt aus dem Zwinger. */
    static void duel(Deque<Step> steps) {
        int[] y = new int[1];
        CrowdEntity[] crowd = {null};
        Town.Building[] building = arena(steps, y, 7_200, crowd, 0);
        ServerPlayer[] guest = {null};
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.server(level -> {
            Arena arena = open(level, building);
            guest[0] = challenger(level, y[0], 0.0, -20.0, 0.0f);
            ArenaTestAccess.duel(arena, guest[0], Fighter.LION);
        }));
        HonourShowcase.film(steps, y, "film_einzug", 120, f -> {
            if (f % 2 == 0 && guest[0] != null) {
                guest[0].level().getServer().execute(() -> guest[0].snapTo(OX + 0.5, y[0], OZ - 20.0 + Math.min(13.0, f * 0.12), 0.0f, 0.0f));
            }
        }, t -> new Vec3[] {mix(1.2, 2.2, -23.5, 2.4, 2.4, -12.0, t), mix(0.0, 2.2, -8.0, 0.0, 3.0, 6.0, t)});
        film(steps, y, "film_gegner", 170, t -> new Vec3[] {mix(3.4, 1.5, 3.0, 2.6, 1.9, -1.5, t), mix(0.0, 1.5, 11.0, 0.0, 1.5, 5.0, t)});
        film(steps, y, "film_gruss", 90, t -> new Vec3[] {mix(-3.0, 1.6, 0.5, -2.2, 1.7, 1.6, t), new Vec3(0.0, 1.4, 4.6)});
        steps.add(Step.waitTicks(20));
        film(steps, y, "film_kampf", 240, t -> {
            double a = -0.4 + 1.2 * t;
            return new Vec3[] {new Vec3(Math.sin(a) * 9.5, 3.6, -1.0 - Math.cos(a) * 7.5), new Vec3(0.0, 1.2, -2.0)};
        });
        steps.add(Step.screenshot("kampf"));
        steps.add(Step.server(level -> {
            GladiatorEntity foe = ArenaTestAccess.rival(open(level, building));
            if (foe != null) {
                foe.setHealth(3.0f);
                foe.damageCooldownTime = 0;
                foe.hurtServer(level, level.damageSources().playerAttack(guest[0]), 40.0f);
            }
        }));
        film(steps, y, "film_sieg", 120, t -> {
            double a = 2.2 + 0.6 * t;
            return new Vec3[] {new Vec3(Math.sin(a) * 6.5, 2.0, -2.0 - Math.cos(a) * 6.5), new Vec3(0.0, 1.6, -2.0)};
        });
        steps.add(Step.screenshot("sieg"));
    }

    /** Zwei Kämpfer gegeneinander, wie im Turnier. */
    static void tourney(Deque<Step> steps) {
        int[] y = new int[1];
        CrowdEntity[] crowd = {null};
        Town.Building[] building = arena(steps, y, 7_200, crowd, 0);
        steps.add(Step.server(level -> {
            ShowcaseGuest.join(level, "Gast", new Vec3(OX + 0.5, y[0] + 6.0, OZ + 16.5), 180.0f, ItemStack.EMPTY, GameType.CREATIVE);
            ArenaTestAccess.tourney(open(level, building));
        }));
        steps.add(Step.waitTicks(440));
        film(steps, y, "film_auftritt", 150, t -> new Vec3[] {mix(9.0, 4.0, -7.0, 7.5, 2.6, -2.5, t), new Vec3(0.0, 1.5, 0.5)});
        steps.add(Step.waitTicks(70));
        for (int i = 0; i < 4; i++) {
            double base = i * 1.5;
            film(steps, y, "film_runde" + i, 150, t -> {
                double a = base + 0.5 * t;
                return new Vec3[] {new Vec3(Math.sin(a) * 9.5, 3.2, -Math.cos(a) * 7.5), new Vec3(0.0, 1.2, 0.0)};
            });
        }
        steps.add(Step.screenshot("runde"));
    }

    /** Die Bestienhatz: Runde für Runde aus dem Zwinger. */
    static void hunt(Deque<Step> steps) {
        int[] y = new int[1];
        CrowdEntity[] crowd = {null};
        Town.Building[] building = arena(steps, y, 7_200, crowd, 0);
        ServerPlayer[] guest = {null};
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.server(level -> {
            guest[0] = challenger(level, y[0], 0.0, -4.0, 0.0f);
            ArenaTestAccess.hunt(open(level, building), guest[0]);
        }));
        steps.add(Step.waitTicks(95));
        for (int i = 1; i <= 5; i++) {
            film(steps, y, "film_runde" + i, 120, t -> new Vec3[] {mix(6.5, 2.6, -6.5, 5.0, 2.2, -3.0, t), mix(0.0, 1.4, 11.0, 0.0, 1.2, 2.0, t)});
            steps.add(Step.screenshot("runde" + i));
            steps.add(Step.server(level -> {
                if (open(level, building).bout() instanceof io.github.sirschrolli.kingdomsatwar.games.BeastHunt hunt) {
                    KingdomsAtWar.LOGGER.info("[Showcase] Runde {}: {} Bestien", hunt.round(), hunt.beasts().size());
                    java.util.List.copyOf(hunt.beasts()).forEach(beast -> beast.hurtServer(level, level.damageSources().playerAttack(guest[0]), 5_000.0f));
                }
            }));
            steps.add(Step.waitTicks(92));
        }
    }

    private static ServerPlayer me() {
        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        return minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID());
    }

    private static void say(Deque<Step> steps, String shot) {
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(70));                                                         // (bis der Satz ganz dasteht)
        steps.add(Step.screenshot(shot));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.hud(false));
    }

    /** Die Fenster des Meisters, die Wetten, und was der Kämpfer selbst sieht (Leiste und Gunst der Menge). */
    static void windows(Deque<Step> steps) {
        int[] y = new int[1];
        CrowdEntity[] crowd = {null};
        Town.Building[] building = arena(steps, y, 7_200, crowd, 0);
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.command("give @s minecraft:diamond_sword"));
        steps.add(HonourShowcase.look(y, -2.6, 2.1, -29.2, Arena.MASTER.x + 0.2, 1.5, Arena.MASTER.z));
        steps.add(Step.server(level -> {
            Coins.give(me(), 700);
            open(level, building);
        }));
        steps.add(Step.waitTicks(50));
        steps.add(Step.server(level -> ArenaTalk.open(me(), open(level, building).master())));
        say(steps, "fenster_meister");
        steps.add(Step.server(level -> {
            io.github.sirschrolli.kingdomsatwar.games.ArenaBook.of(level.getServer()).player(level.getServer(), me().getUUID(),
                    new io.github.sirschrolli.kingdomsatwar.games.ArenaBook.Record(5, 2, 1, 0, -1L, 0));
            ArenaTalk.open(me(), open(level, building).master());
            open(level, building).master().answered(me(), 0);
        }));
        say(steps, "fenster_leiter");
        steps.add(Step.server(level -> {
            ArenaTalk.open(me(), open(level, building).master());
            open(level, building).master().answered(me(), 4);
        }));
        say(steps, "fenster_regeln");
        steps.add(Step.server(level -> ArenaTestAccess.tourney(open(level, building))));
        say(steps, "fenster_wetten");
        steps.add(Step.server(level -> ArenaTestAccess.stop(open(level, building))));
        // was er sieht, wenn er selbst kämpft
        steps.add(HonourShowcase.look(y, 0.0, 1.62, -6.5, 0.0, 1.5, 3.0));
        steps.add(Step.server(level -> {
            Arena arena = open(level, building);
            arena.crowd().fill(CrowdEntity.MOST);
            ArenaTestAccess.fight(arena, me(), Fighter.LION, new Vec3(OX + 0.5, y[0], OZ + 1.5));
            ArenaTestAccess.favour(arena, 64.0f);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("kampf_sicht"));
        film(steps, y, "film_sicht", 120, t -> new Vec3[] {new Vec3(0.0, 1.62, -6.5), new Vec3(0.0, 1.5, 3.0)});
        steps.add(Step.hud(false));
        // der Siegerkranz auf dem Kopf
        steps.add(Step.server(level -> {
            ArenaTestAccess.stop(open(level, building));
            ShowcaseGuest.join(level, "SirSchrolli", new Vec3(OX + 0.5, y[0], OZ + 0.5), 180.0f, ItemStack.EMPTY, GameType.SURVIVAL,
                    player -> player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ArenaGames.LAUREL.get())));
        }));
        film(steps, y, "film_kranz", 90, t -> {
            double a = -0.9 + 1.8 * t;
            return new Vec3[] {new Vec3(Math.sin(a) * 1.9, 1.95, -Math.cos(a) * 1.9), new Vec3(0.0, 1.6, 0.0)};
        });
        steps.add(HonourShowcase.look(y, 0.7, 1.9, -1.4, 0.0, 1.66, 0.0));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("kranz"));
    }

    /** Die Arena als Wunder einer Stadt: von oben, und im Fenster der Siedlung. */
    static void city(Deque<Step> steps) {
        int[] y = new int[1];
        CourtShowcase.town(steps, y, true);
        steps.add(Step.command("gamemode creative"));
        steps.add(HonourShowcase.look(y, 0.6, 1.9, 4.4, 0.0, 1.4, 0.0));                       // (das Fenster geht nur auf, wenn man am Banner steht)
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> {
            Town town = io.github.sirschrolli.kingdomsatwar.economy.town.Towns.of(level.getServer()).byOwner(CourtShowcase.LORD[0].getUUID());
            for (int i = 0; i < 14; i++) {
                io.github.sirschrolli.kingdomsatwar.economy.town.TownManager.spawnCitizen(level, town, io.github.sirschrolli.kingdomsatwar.economy.town.Profession.FARMER);
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Stufe {} mit {} Leuten", town.tier(), town.residents().size());
            io.github.sirschrolli.kingdomsatwar.economy.town.TownManager.appoint(CourtShowcase.LORD[0], town, me());
            TownActions.open(me(), town, town.banner());
        }));
        steps.add(Step.until(() -> net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof io.github.sirschrolli.kingdomsatwar.client.town.TownScreen, 200));
        for (int page : new int[] {2, 1}) {
            steps.add(Step.once(minecraft -> {
                if (minecraft.gui.screen() instanceof io.github.sirschrolli.kingdomsatwar.client.town.TownScreen screen) {
                    io.github.sirschrolli.kingdomsatwar.client.town.TownScreen.selectBuildPage(page);
                    screen.selectTab(3);
                }
                Showcase.parkMouse(minecraft);
            }));
            steps.add(Step.hud(true));
            steps.add(Step.waitTicks(16));
            steps.add(Step.screenshot("fenster_bauen" + page));
        }
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.hud(false));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.server(level -> {
            Town town = io.github.sirschrolli.kingdomsatwar.economy.town.Towns.of(level.getServer()).byOwner(CourtShowcase.LORD[0].getUUID());
            BlockPos origin = new BlockPos(OX, y[0], OZ - 56);
            io.github.sirschrolli.kingdomsatwar.economy.town.TownManager.buildInstantly(level, town, io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType.GRAND_ARENA, origin,
                    Rotation.CLOCKWISE_180);
        }));
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> {
            Town town = io.github.sirschrolli.kingdomsatwar.economy.town.Towns.of(level.getServer()).byOwner(CourtShowcase.LORD[0].getUUID());
            Arena arena = Arenas.of(town.id());
            KingdomsAtWar.LOGGER.info("[Showcase] Arena der Stadt: {} Zuschauer kommen", arena == null ? -1 : arena.audience());
            if (arena != null) {
                ArenaTestAccess.tourney(arena);
            }
        }));
        steps.add(Step.waitTicks(60));
        film(steps, y, "film_stadt", 200, t -> new Vec3[] {mix(26.0, 13.0, 44.0, 16.0, 24.0, -6.0, t), mix(0.0, 4.0, 0.0, 0.0, 4.0, -52.0, t)});
        steps.add(Step.screenshot("stadt"));
        film(steps, y, "film_kreis", 160, t -> {
            double a = 0.5 + 0.9 * t;
            return new Vec3[] {new Vec3(Math.sin(a) * 44.0, 24.0 - 6.0 * t, -56.0 + Math.cos(a) * 44.0), new Vec3(0.0, 4.0, -56.0)};
        });
        steps.add(Step.screenshot("kreis"));
    }

    /** Mit den Augen des Herausforderers: Die Künste kommen auf einen zu. */
    static void eyes(Deque<Step> steps) {
        int[] y = new int[1];
        CrowdEntity[] crowd = {null};
        Town.Building[] building = arena(steps, y, 9_000, crowd, 0);
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("give @s minecraft:diamond_sword"));
        steps.add(HonourShowcase.look(y, 0.0, 1.62, -6.0, 0.0, 1.5, 3.0));
        steps.add(Step.server(level -> {
            me().getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(900.0);
            me().setHealth(900.0f);
            open(level, building);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(true));
        Fighter[] who = {Fighter.LION, Fighter.FOX, Fighter.BOAR, Fighter.BAKER, Fighter.PLUME};
        double[] far = {7.0, 6.5, 4.0, 3.6, 6.5};
        int[] ticks = {140, 60, 70, 60, 50};
        for (int i = 0; i < who.length; i++) {
            int n = i;
            GladiatorEntity[] foe = {null};
            steps.add(Step.server(level -> {
                Arena arena = open(level, building);
                me().setHealth(900.0f);
                me().removeAllEffects();
                foe[0] = ArenaTestAccess.fight(arena, me(), who[n], new Vec3(OX + 0.5, y[0], OZ - 5.5 + far[n]));
                arena.crowd().fill(CrowdEntity.MOST);
                ArenaTestAccess.favour(arena, 30.0f + n * 15.0f);
            }));
            steps.add(Step.waitTicks(16));
            steps.add(Step.server(level -> foe[0].swordplay().show(level, me())));
            film(steps, y, "film_" + who[i].id, ticks[i], t -> new Vec3[] {new Vec3(0.0, 1.62, -6.0), new Vec3(0.0, 1.55, 3.0)});
        }
        steps.add(Step.hud(false));
    }

    /** Dasselbe Rund bei Nacht: Feuer in den Schalen, und die Ränge sind voll. */
    static void night(Deque<Step> steps) {
        int[] y = new int[1];
        CrowdEntity[] crowd = {null};
        Town.Building[] building = arena(steps, y, 15_500, crowd, 0);
        ServerPlayer[] guest = {null};
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.server(level -> {
            guest[0] = challenger(level, y[0], 0.0, -2.5, 0.0f);
            ArenaTestAccess.fight(open(level, building), guest[0], Fighter.LION, new Vec3(OX + 0.5, y[0], OZ + 3.0));
            open(level, building).crowd().fill(CrowdEntity.MOST);
        }));
        steps.add(Step.waitTicks(60));
        film(steps, y, "film_oben", 150, t -> {
            double a = -0.7 + 0.9 * t;
            return new Vec3[] {new Vec3(Math.sin(a) * 44.0, 27.0 - 6.0 * t, -Math.cos(a) * 44.0), new Vec3(0.0, 3.0, 0.0)};
        });
        steps.add(Step.screenshot("oben"));
        film(steps, y, "film_unten", 150, t -> {
            double a = 0.4 + 1.0 * t;
            return new Vec3[] {new Vec3(Math.sin(a) * 9.5, 2.8, -Math.cos(a) * 7.5), new Vec3(0.0, 2.2, 0.0)};
        });
        steps.add(Step.screenshot("unten"));
        steps.add(HonourShowcase.look(y, 0.0, 2.2, -40.0, 0.0, 7.0, 0.0));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("front"));
    }

    /** Wo die beiden gerade sind (die Mitte zwischen ihnen), in den Maßen der Vorführung; weich nachgeführt. */
    private static Vec3 between(int[] y, int[] ids, Vec3[] last) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        var a = level.getEntity(ids[0]);
        var b = level.getEntity(ids[1]);
        if (a != null && b != null) {
            Vec3 now = a.position().add(b.position()).scale(0.5).subtract(OX + 0.5, y[0], OZ + 0.5);
            last[0] = last[0] == null ? now : last[0].lerp(now, 0.05);
        }
        return last[0] == null ? Vec3.ZERO : last[0];
    }

    /** Für den Film: jede Kunst im Kampf zweier Kämpfer, aus der Nähe. */
    static void duels(Deque<Step> steps, int from, int to) {
        int[] y = new int[1];
        CrowdEntity[] crowd = {null};
        Town.Building[] building = arena(steps, y, 7_800, crowd, 0);
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.server(level -> ShowcaseGuest.join(level, "Gast", new Vec3(OX + 0.5, y[0] + 6.0, OZ + 16.5), 180.0f, ItemStack.EMPTY, GameType.CREATIVE)));
        Fighter[][] pairs = {{Fighter.BAKER, Fighter.KETTLE}, {Fighter.KETTLE, Fighter.NET}, {Fighter.NET, Fighter.BOAR}, {Fighter.FOX, Fighter.BAKER}, {Fighter.BOAR, Fighter.PLUME},
                {Fighter.NORTH, Fighter.FENCER}, {Fighter.PLUME, Fighter.BOAR}, {Fighter.FENCER, Fighter.NORTH}, {Fighter.LION, Fighter.BOAR}};
        double[] far = {3.2, 3.0, 7.0, 6.0, 3.4, 7.5, 6.0, 2.8, 6.0};
        double[] near = {4.6, 5.6, 6.4, 5.6, 5.8, 7.0, 6.2, 4.2, 6.4};
        for (int i = from; i < to; i++) {
            int n = i;
            int[] ids = new int[2];
            Vec3[] last = {null};
            GladiatorEntity[][] both = {null};
            steps.add(Step.server(level -> {
                Arena arena = open(level, building);
                both[0] = ArenaTestAccess.match(arena, pairs[n][0], pairs[n][1], new Vec3(OX + 0.5, y[0], OZ + 0.5 - far[n] * 0.5), new Vec3(OX + 0.5, y[0], OZ + 0.5 + far[n] * 0.5));
                ids[0] = both[0][0].getId();
                ids[1] = both[0][1].getId();
                arena.crowd().fill(CrowdEntity.MOST);
            }));
            steps.add(Step.waitTicks(4));
            steps.add(Step.server(level -> both[0][0].swordplay().show(level, both[0][1])));
            film(steps, y, "film_" + pairs[i][0].id, i == 8 ? 170 : 130, t -> {
                Vec3 m = between(y, ids, last);
                double a = 1.15 + 0.75 * t;
                return new Vec3[] {new Vec3(m.x + Math.sin(a) * near[n], 1.75, m.z - Math.cos(a) * near[n]), new Vec3(m.x, 1.35, m.z)};
            });
        }
    }

    /** Für den Film: die Ränge aus der Nähe. */
    static void faces(Deque<Step> steps) {
        int[] y = new int[1];
        CrowdEntity[] crowd = {null};
        arena(steps, y, 8_600, crowd, CrowdEntity.MOST);
        film(steps, y, "film_aussen", 150, t -> {
            double a = -0.9 + 0.8 * t;
            return new Vec3[] {new Vec3(Math.sin(a) * 54.0, 14.0 + 11.0 * t, -Math.cos(a) * 54.0), new Vec3(0.0, 6.0, 0.0)};
        });
        steps.add(Step.screenshot("aussen"));
        film(steps, y, "film_nah", 90, t -> new Vec3[] {mix(8.0, 3.4, 5.4, 6.6, 3.6, 6.8, t), mix(14.5, 5.2, 9.0, 12.5, 5.2, 11.5, t)});
        steps.add(Step.screenshot("nah"));
        steps.add(Step.server(level -> crowd[0].react(CrowdEntity.Mood.CHEER, 1.0f)));
        film(steps, y, "film_jubel", 90, t -> new Vec3[] {mix(8.0, 3.4, 5.4, 6.8, 3.6, 6.4, t), new Vec3(14.0, 5.4, 10.0)});
        steps.add(Step.server(level -> crowd[0].react(CrowdEntity.Mood.WAVE, 1.0f)));
        film(steps, y, "film_welle", 140, t -> new Vec3[] {mix(0.0, 11.5, -17.0, 3.0, 12.5, -16.0, t), new Vec3(0.0, 3.0, 4.0)});
        steps.add(Step.screenshot("welle"));
        steps.add(Step.server(level -> crowd[0].react(CrowdEntity.Mood.BOO, 1.0f)));
        film(steps, y, "film_buh", 70, t -> new Vec3[] {mix(-8.0, 3.4, 5.4, -6.8, 3.6, 6.4, t), new Vec3(-14.0, 5.4, 10.0)});
        steps.add(Step.server(level -> crowd[0].react(CrowdEntity.Mood.STOMP, 1.0f)));
        film(steps, y, "film_stampfen", 120, t -> new Vec3[] {mix(-3.0, 1.7, -3.0, 2.0, 1.8, -4.0, t), new Vec3(1.0, 5.6, 14.0)});
        steps.add(Step.screenshot("stampfen"));
    }
}
