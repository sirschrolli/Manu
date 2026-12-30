package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.resources.Identifier;

/** Die Bilder auf den Bühnen der Minispiele (2.0) – geschrieben von {@code tools/kueche/buehnen.py}, nicht von Hand ändern. */
final class StageArt {
    private StageArt() {}

    static final Identifier GRILL = KingdomsAtWar.id("textures/gui/kitchen/stage_grill.png");
    static final StageSprite GRILL_STAGE = new StageSprite(GRILL, 1024, 552, 2, 2, 568, 300, 0f, 0f);
    static final StageSprite GRILL_STEAK_RAW = new StageSprite(GRILL, 1024, 552, 2, 418, 128, 68, 58.0f, 37.0f);
    static final StageSprite GRILL_STEAK_DONE = new StageSprite(GRILL, 1024, 552, 134, 418, 128, 68, 58.0f, 37.0f);
    static final StageSprite GRILL_STEAK_BURNT = new StageSprite(GRILL, 1024, 552, 266, 418, 128, 68, 58.0f, 37.0f);
    static final StageSprite GRILL_SAUSAGE_RAW = new StageSprite(GRILL, 1024, 552, 516, 306, 135, 73, 68.0f, 38.0f);
    static final StageSprite GRILL_SAUSAGE_DONE = new StageSprite(GRILL, 1024, 552, 655, 306, 135, 73, 68.0f, 38.0f);
    static final StageSprite GRILL_SAUSAGE_BURNT = new StageSprite(GRILL, 1024, 552, 794, 306, 135, 73, 68.0f, 38.0f);
    static final StageSprite GRILL_FISH_RAW = new StageSprite(GRILL, 1024, 552, 534, 418, 121, 60, 59.0f, 30.0f);
    static final StageSprite GRILL_FISH_DONE = new StageSprite(GRILL, 1024, 552, 659, 418, 121, 60, 59.0f, 30.0f);
    static final StageSprite GRILL_FISH_BURNT = new StageSprite(GRILL, 1024, 552, 784, 418, 121, 60, 59.0f, 30.0f);
    static final StageSprite GRILL_SKEWER_RAW = new StageSprite(GRILL, 1024, 552, 2, 490, 164, 53, 81.0f, 27.0f);
    static final StageSprite GRILL_SKEWER_DONE = new StageSprite(GRILL, 1024, 552, 170, 490, 164, 53, 81.0f, 27.0f);
    static final StageSprite GRILL_SKEWER_BURNT = new StageSprite(GRILL, 1024, 552, 338, 490, 164, 53, 81.0f, 27.0f);
    static final StageSprite GRILL_RIBS_RAW = new StageSprite(GRILL, 1024, 552, 102, 306, 134, 94, 67.0f, 45.0f);
    static final StageSprite GRILL_RIBS_DONE = new StageSprite(GRILL, 1024, 552, 240, 306, 134, 94, 67.0f, 45.0f);
    static final StageSprite GRILL_RIBS_BURNT = new StageSprite(GRILL, 1024, 552, 378, 306, 134, 94, 67.0f, 45.0f);
    static final StageSprite GRILL_FLARE_0 = new StageSprite(GRILL, 1024, 552, 806, 2, 96, 108, 48f, 100f);
    static final StageSprite GRILL_FLARE_1 = new StageSprite(GRILL, 1024, 552, 906, 2, 96, 108, 48f, 100f);
    static final StageSprite GRILL_FLARE_2 = new StageSprite(GRILL, 1024, 552, 2, 306, 96, 108, 48f, 100f);
    static final StageSprite GRILL_SMOKE_0 = new StageSprite(GRILL, 1024, 552, 398, 418, 64, 64, 32.0f, 32.0f);
    static final StageSprite GRILL_SMOKE_1 = new StageSprite(GRILL, 1024, 552, 466, 418, 64, 64, 32.0f, 32.0f);
    static final StageSprite GRILL_TONGS = new StageSprite(GRILL, 1024, 552, 574, 2, 228, 181, 22.0f, 23.0f);

    static final Identifier CAULDRON = KingdomsAtWar.id("textures/gui/kitchen/stage_cauldron.png");
    static final StageSprite CAULDRON_STAGE = new StageSprite(CAULDRON, 1024, 640, 141, 2, 568, 300, 0f, 0f);
    static final StageSprite CAULDRON_SOUP = new StageSprite(CAULDRON, 1024, 640, 2, 318, 332, 230, 166.0f, 109.0f);
    static final StageSprite CAULDRON_RIM = new StageSprite(CAULDRON, 1024, 640, 338, 318, 360, 150, 180.0f, -12.0f);
    static final StageSprite CAULDRON_PADDLE = new StageSprite(CAULDRON, 1024, 640, 2, 2, 135, 312, 26.0f, 280.0f);
    static final StageSprite CAULDRON_BUBBLE_0 = new StageSprite(CAULDRON, 1024, 640, 424, 552, 40, 30, 20.0f, 12.0f);
    static final StageSprite CAULDRON_BUBBLE_1 = new StageSprite(CAULDRON, 1024, 640, 356, 552, 64, 45, 32.0f, 20.0f);
    static final StageSprite CAULDRON_BUBBLE_2 = new StageSprite(CAULDRON, 1024, 640, 262, 552, 90, 66, 45.0f, 32.0f);
    static final StageSprite CAULDRON_POP = new StageSprite(CAULDRON, 1024, 640, 702, 318, 103, 85, 50.0f, 53.0f);
    static final StageSprite CAULDRON_STEAM_0 = new StageSprite(CAULDRON, 1024, 640, 78, 552, 88, 80, 44.0f, 40.0f);
    static final StageSprite CAULDRON_STEAM_1 = new StageSprite(CAULDRON, 1024, 640, 170, 552, 88, 80, 44.0f, 40.0f);
    static final StageSprite CAULDRON_FLAME_0 = new StageSprite(CAULDRON, 1024, 640, 809, 318, 72, 84, 36f, 80f);
    static final StageSprite CAULDRON_FLAME_1 = new StageSprite(CAULDRON, 1024, 640, 885, 318, 72, 84, 36f, 80f);
    static final StageSprite CAULDRON_FLAME_2 = new StageSprite(CAULDRON, 1024, 640, 2, 552, 72, 84, 36f, 80f);

    static final Identifier STONE_OVEN = KingdomsAtWar.id("textures/gui/kitchen/stage_stone_oven.png");
    static final StageSprite STONE_OVEN_STAGE = new StageSprite(STONE_OVEN, 1024, 520, 138, 2, 568, 300, 0f, 0f);
    static final StageSprite STONE_OVEN_ROUND_RAW = new StageSprite(STONE_OVEN, 1024, 520, 514, 359, 98, 79, 49.0f, 50.0f);
    static final StageSprite STONE_OVEN_ROUND_DONE = new StageSprite(STONE_OVEN, 1024, 520, 616, 359, 98, 79, 49.0f, 50.0f);
    static final StageSprite STONE_OVEN_LONG_RAW = new StageSprite(STONE_OVEN, 1024, 520, 2, 465, 144, 49, 72.0f, 35.0f);
    static final StageSprite STONE_OVEN_LONG_DONE = new StageSprite(STONE_OVEN, 1024, 520, 150, 465, 144, 49, 72.0f, 35.0f);
    static final StageSprite STONE_OVEN_FLAT_RAW = new StageSprite(STONE_OVEN, 1024, 520, 718, 359, 122, 68, 61.0f, 37.0f);
    static final StageSprite STONE_OVEN_FLAT_DONE = new StageSprite(STONE_OVEN, 1024, 520, 844, 359, 122, 68, 61.0f, 37.0f);
    static final StageSprite STONE_OVEN_PIE_RAW = new StageSprite(STONE_OVEN, 1024, 520, 2, 359, 108, 102, 54.0f, 66.0f);
    static final StageSprite STONE_OVEN_PIE_DONE = new StageSprite(STONE_OVEN, 1024, 520, 114, 359, 108, 102, 54.0f, 66.0f);
    static final StageSprite STONE_OVEN_PEEL = new StageSprite(STONE_OVEN, 1024, 520, 2, 2, 132, 353, 66.0f, 43.0f);
    static final StageSprite STONE_OVEN_MARK_0 = new StageSprite(STONE_OVEN, 1024, 520, 226, 359, 140, 84, 70.0f, 42.0f);
    static final StageSprite STONE_OVEN_MARK_1 = new StageSprite(STONE_OVEN, 1024, 520, 370, 359, 140, 84, 70.0f, 42.0f);
    static final StageSprite STONE_OVEN_FLAME_0 = new StageSprite(STONE_OVEN, 1024, 520, 710, 2, 84, 104, 42f, 98f);
    static final StageSprite STONE_OVEN_FLAME_1 = new StageSprite(STONE_OVEN, 1024, 520, 798, 2, 84, 104, 42f, 98f);
    static final StageSprite STONE_OVEN_FLAME_2 = new StageSprite(STONE_OVEN, 1024, 520, 886, 2, 84, 104, 42f, 98f);

    static final Identifier SPIT = KingdomsAtWar.id("textures/gui/kitchen/stage_spit.png");
    static final StageSprite SPIT_STAGE = new StageSprite(SPIT, 1024, 464, 2, 2, 568, 300, 0f, 0f);
    static final StageSprite SPIT_FLAME_0 = new StageSprite(SPIT, 1024, 464, 574, 2, 150, 150, 75f, 142f);
    static final StageSprite SPIT_FLAME_1 = new StageSprite(SPIT, 1024, 464, 728, 2, 150, 150, 75f, 142f);
    static final StageSprite SPIT_FLAME_2 = new StageSprite(SPIT, 1024, 464, 2, 306, 150, 150, 75f, 142f);
    static final StageSprite SPIT_FLAME_3 = new StageSprite(SPIT, 1024, 464, 156, 306, 150, 150, 75f, 142f);
    static final StageSprite SPIT_CRANK = new StageSprite(SPIT, 1024, 464, 436, 306, 38, 107, 19.0f, 19.0f);
    static final StageSprite SPIT_WEDGE = new StageSprite(SPIT, 1024, 464, 478, 306, 24, 31, 12.0f, 55.0f);
    static final StageSprite SPIT_DIAL = new StageSprite(SPIT, 1024, 464, 310, 306, 122, 122, 61.0f, 61.0f);

    static final Identifier DOUGH_TABLE = KingdomsAtWar.id("textures/gui/kitchen/stage_dough_table.png");
    static final StageSprite DOUGH_TABLE_STAGE = new StageSprite(DOUGH_TABLE, 1024, 352, 2, 2, 568, 300, 0f, 0f);
    static final StageSprite DOUGH_TABLE_DOUGH = new StageSprite(DOUGH_TABLE, 1024, 352, 574, 2, 300, 220, 150.0f, 110.0f);
    static final StageSprite DOUGH_TABLE_PIN = new StageSprite(DOUGH_TABLE, 1024, 352, 2, 306, 358, 44, 179.0f, 22.0f);
    static final StageSprite DOUGH_TABLE_PUFF = new StageSprite(DOUGH_TABLE, 1024, 352, 878, 2, 72, 72, 36.0f, 36.0f);

    static final Identifier MILL = KingdomsAtWar.id("textures/gui/kitchen/stage_mill.png");
    static final StageSprite MILL_STAGE = new StageSprite(MILL, 1024, 376, 2, 2, 568, 300, 0f, 0f);
    static final StageSprite MILL_RUNNER = new StageSprite(MILL, 1024, 376, 574, 2, 206, 206, 103.0f, 103.0f);
    static final StageSprite MILL_HANDLE = new StageSprite(MILL, 1024, 376, 908, 2, 42, 66, 21.0f, 45.0f);
    static final StageSprite MILL_FLOUR_0 = new StageSprite(MILL, 1024, 376, 168, 306, 39, 32, 19.0f, 13.0f);
    static final StageSprite MILL_FLOUR_1 = new StageSprite(MILL, 1024, 376, 99, 306, 65, 49, 31.0f, 22.0f);
    static final StageSprite MILL_FLOUR_2 = new StageSprite(MILL, 1024, 376, 2, 306, 93, 62, 46.0f, 30.0f);
    static final StageSprite MILL_FLOUR_3 = new StageSprite(MILL, 1024, 376, 784, 2, 120, 80, 60.0f, 39.0f);
    static final StageSprite MILL_GRAIN = new StageSprite(MILL, 1024, 376, 211, 306, 12, 18, 6.0f, 9.0f);

    static final Identifier CHURN = KingdomsAtWar.id("textures/gui/kitchen/stage_churn.png");
    static final StageSprite CHURN_STAGE = new StageSprite(CHURN, 1024, 392, 2, 2, 568, 300, 0f, 0f);
    static final StageSprite CHURN_DASHER = new StageSprite(CHURN, 1024, 392, 574, 2, 34, 279, 17.0f, 10.0f);
    static final StageSprite CHURN_LID = new StageSprite(CHURN, 1024, 392, 815, 306, 92, 25, 46.0f, 8.0f);
    static final StageSprite CHURN_BEAT = new StageSprite(CHURN, 1024, 392, 554, 306, 44, 62, 22.0f, 38.0f);
    static final StageSprite CHURN_BEAT_GOLD = new StageSprite(CHURN, 1024, 392, 602, 306, 44, 62, 22.0f, 38.0f);
    static final StageSprite CHURN_TARGET = new StageSprite(CHURN, 1024, 392, 474, 306, 76, 76, 38.0f, 38.0f);
    static final StageSprite CHURN_TRACK = new StageSprite(CHURN, 1024, 392, 2, 306, 468, 80, 234.0f, 40.0f);
    static final StageSprite CHURN_SPLASH_0 = new StageSprite(CHURN, 1024, 392, 744, 306, 67, 45, 31.0f, 46.0f);
    static final StageSprite CHURN_SPLASH_1 = new StageSprite(CHURN, 1024, 392, 650, 306, 90, 53, 44.0f, 59.0f);

    static final Identifier FISH_TABLE = KingdomsAtWar.id("textures/gui/kitchen/stage_fish_table.png");
    static final StageSprite FISH_TABLE_STAGE = new StageSprite(FISH_TABLE, 1024, 480, 2, 2, 568, 300, 0f, 0f);
    static final StageSprite FISH_TABLE_FISH = new StageSprite(FISH_TABLE, 1024, 480, 574, 2, 428, 184, 174.0f, 93.0f);
    static final StageSprite FISH_TABLE_EYE = new StageSprite(FISH_TABLE, 1024, 480, 227, 306, 29, 30, 152.0f, 33.0f);
    static final StageSprite FISH_TABLE_CUT = new StageSprite(FISH_TABLE, 1024, 480, 260, 306, 16, 16, 8.0f, 8.0f);
    static final StageSprite FISH_TABLE_DOT = new StageSprite(FISH_TABLE, 1024, 480, 280, 306, 12, 12, 6.0f, 6.0f);
    static final StageSprite FISH_TABLE_KNIFE = new StageSprite(FISH_TABLE, 1024, 480, 2, 306, 221, 172, 1.0f, 171.0f);

    static final Identifier CONFECTIONERY = KingdomsAtWar.id("textures/gui/kitchen/stage_confectionery.png");
    static final StageSprite CONFECTIONERY_STAGE = new StageSprite(CONFECTIONERY, 576, 464, 2, 2, 568, 300, 0f, 0f);
    static final StageSprite CONFECTIONERY_CHERRY = new StageSprite(CONFECTIONERY, 576, 464, 407, 306, 44, 43, 22.0f, 22.0f);
    static final StageSprite CONFECTIONERY_PISTACHIO = new StageSprite(CONFECTIONERY, 576, 464, 455, 306, 44, 43, 22.0f, 22.0f);
    static final StageSprite CONFECTIONERY_ALMOND = new StageSprite(CONFECTIONERY, 576, 464, 317, 306, 32, 50, 16.0f, 25.0f);
    static final StageSprite CONFECTIONERY_HONEY = new StageSprite(CONFECTIONERY, 576, 464, 353, 306, 50, 48, 25.0f, 26.0f);
    static final StageSprite CONFECTIONERY_PLUM = new StageSprite(CONFECTIONERY, 576, 464, 503, 306, 44, 43, 22.0f, 22.0f);
    static final StageSprite CONFECTIONERY_SPOT = new StageSprite(CONFECTIONERY, 576, 464, 197, 306, 56, 56, 28.0f, 28.0f);
    static final StageSprite CONFECTIONERY_GLOW = new StageSprite(CONFECTIONERY, 576, 464, 257, 306, 56, 56, 28.0f, 28.0f);
    static final StageSprite CONFECTIONERY_BAG = new StageSprite(CONFECTIONERY, 576, 464, 2, 306, 191, 149, 7.0f, 7.0f);

    static final Identifier COOLING_BARREL = KingdomsAtWar.id("textures/gui/kitchen/stage_cooling_barrel.png");
    static final StageSprite COOLING_BARREL_STAGE = new StageSprite(COOLING_BARREL, 1024, 464, 2, 2, 568, 300, 0f, 0f);
    static final StageSprite COOLING_BARREL_ICE = new StageSprite(COOLING_BARREL, 1024, 464, 574, 2, 164, 226, 82.0f, 113.0f);
    static final StageSprite COOLING_BARREL_SALT = new StageSprite(COOLING_BARREL, 1024, 464, 742, 2, 164, 226, 82.0f, 113.0f);
    static final StageSprite COOLING_BARREL_CAN = new StageSprite(COOLING_BARREL, 1024, 464, 910, 2, 88, 201, 44.0f, 194.0f);
    static final StageSprite COOLING_BARREL_FROST = new StageSprite(COOLING_BARREL, 1024, 464, 2, 306, 78, 155, 39.0f, 154.0f);
    static final StageSprite COOLING_BARREL_SCOOP_ICE = new StageSprite(COOLING_BARREL, 1024, 464, 84, 306, 185, 119, 2.0f, 92.0f);
    static final StageSprite COOLING_BARREL_SCOOP_SALT = new StageSprite(COOLING_BARREL, 1024, 464, 273, 306, 181, 119, -2.0f, 92.0f);
    static final StageSprite COOLING_BARREL_BIT_ICE = new StageSprite(COOLING_BARREL, 1024, 464, 458, 306, 26, 28, 13.0f, 14.0f);
    static final StageSprite COOLING_BARREL_BIT_SALT = new StageSprite(COOLING_BARREL, 1024, 464, 488, 306, 10, 10, 5.0f, 5.0f);

    static final Identifier JUICE_PRESS = KingdomsAtWar.id("textures/gui/kitchen/stage_juice_press.png");
    static final StageSprite JUICE_PRESS_STAGE = new StageSprite(JUICE_PRESS, 1024, 376, 2, 2, 568, 300, 0f, 0f);
    static final StageSprite JUICE_PRESS_APPLE = new StageSprite(JUICE_PRESS, 1024, 376, 856, 2, 70, 74, 35.0f, 41.0f);
    static final StageSprite JUICE_PRESS_PEAR = new StageSprite(JUICE_PRESS, 1024, 376, 786, 2, 66, 90, 33.0f, 56.0f);
    static final StageSprite JUICE_PRESS_GRAPES = new StageSprite(JUICE_PRESS, 1024, 376, 74, 306, 75, 65, 35.0f, 38.0f);
    static final StageSprite JUICE_PRESS_BERRIES = new StageSprite(JUICE_PRESS, 1024, 376, 2, 306, 68, 66, 34.0f, 41.0f);
    static final StageSprite JUICE_PRESS_ROTTEN = new StageSprite(JUICE_PRESS, 1024, 376, 930, 2, 89, 69, 35.0f, 36.0f);
    static final StageSprite JUICE_PRESS_LEAF = new StageSprite(JUICE_PRESS, 1024, 376, 337, 306, 79, 36, 36.0f, 16.0f);
    static final StageSprite JUICE_PRESS_TWIG = new StageSprite(JUICE_PRESS, 1024, 376, 153, 306, 108, 54, 54.0f, 37.0f);
    static final StageSprite JUICE_PRESS_STONE = new StageSprite(JUICE_PRESS, 1024, 376, 265, 306, 68, 49, 34.0f, 26.0f);
    static final StageSprite JUICE_PRESS_SCREW = new StageSprite(JUICE_PRESS, 1024, 376, 574, 2, 208, 227, 104.0f, 185.0f);
    static final StageSprite JUICE_PRESS_DROP = new StageSprite(JUICE_PRESS, 1024, 376, 420, 306, 14, 20, 7.0f, 10.0f);

    static final Identifier HERB_TABLE = KingdomsAtWar.id("textures/gui/kitchen/stage_herb_table.png");
    static final StageSprite HERB_TABLE_STAGE = new StageSprite(HERB_TABLE, 1024, 440, 2, 2, 568, 300, 0f, 0f);
    static final StageSprite HERB_TABLE_MINT = new StageSprite(HERB_TABLE, 1024, 440, 666, 2, 108, 131, 55.0f, 5.0f);
    static final StageSprite HERB_TABLE_MINT_SPRIG = new StageSprite(HERB_TABLE, 1024, 440, 262, 306, 38, 72, 21.0f, 39.0f);
    static final StageSprite HERB_TABLE_LAVENDER = new StageSprite(HERB_TABLE, 1024, 440, 574, 2, 88, 139, 43.0f, 5.0f);
    static final StageSprite HERB_TABLE_LAVENDER_SPRIG = new StageSprite(HERB_TABLE, 1024, 440, 428, 306, 28, 66, 17.0f, 33.0f);
    static final StageSprite HERB_TABLE_SAGE = new StageSprite(HERB_TABLE, 1024, 440, 880, 2, 111, 130, 54.0f, 5.0f);
    static final StageSprite HERB_TABLE_SAGE_SPRIG = new StageSprite(HERB_TABLE, 1024, 440, 304, 306, 38, 72, 21.0f, 39.0f);
    static final StageSprite HERB_TABLE_CHAMOMILE = new StageSprite(HERB_TABLE, 1024, 440, 778, 2, 98, 131, 52.0f, 5.0f);
    static final StageSprite HERB_TABLE_CHAMOMILE_SPRIG = new StageSprite(HERB_TABLE, 1024, 440, 215, 306, 43, 76, 19.0f, 43.0f);
    static final StageSprite HERB_TABLE_ROSEMARY = new StageSprite(HERB_TABLE, 1024, 440, 2, 306, 101, 128, 47.0f, 5.0f);
    static final StageSprite HERB_TABLE_ROSEMARY_SPRIG = new StageSprite(HERB_TABLE, 1024, 440, 388, 306, 36, 70, 19.0f, 37.0f);
    static final StageSprite HERB_TABLE_ROSEHIP = new StageSprite(HERB_TABLE, 1024, 440, 107, 306, 104, 122, 57.0f, 5.0f);
    static final StageSprite HERB_TABLE_ROSEHIP_SPRIG = new StageSprite(HERB_TABLE, 1024, 440, 346, 306, 38, 71, 19.0f, 38.0f);

    static final Identifier STIR = KingdomsAtWar.id("textures/gui/kitchen/stage_stir.png");
    static final StageSprite STIR_STAGE = new StageSprite(STIR, 1024, 536, 2, 2, 568, 300, 0f, 0f);
    static final StageSprite STIR_POT = new StageSprite(STIR, 1024, 536, 2, 306, 300, 228, 150.0f, 114.0f);
    static final StageSprite STIR_SOUP = new StageSprite(STIR, 1024, 536, 306, 306, 200, 200, 100.0f, 100.0f);
    static final StageSprite STIR_SWIRL = new StageSprite(STIR, 1024, 536, 510, 306, 200, 200, 100.0f, 100.0f);
    static final StageSprite STIR_SPOON = new StageSprite(STIR, 1024, 536, 574, 2, 194, 237, 35.0f, 200.0f);
    static final StageSprite STIR_MARK = new StageSprite(STIR, 1024, 536, 714, 306, 44, 44, 22.0f, 22.0f);
    static final StageSprite STIR_MARK_GOLD = new StageSprite(STIR, 1024, 536, 762, 306, 44, 44, 22.0f, 22.0f);

    static final Identifier HEAT = KingdomsAtWar.id("textures/gui/kitchen/stage_heat.png");
    static final StageSprite HEAT_STAGE = new StageSprite(HEAT, 1024, 432, 2, 2, 568, 300, 0f, 0f);
    static final StageSprite HEAT_FLAME_0 = new StageSprite(HEAT, 1024, 432, 636, 2, 100, 124, 50f, 118f);
    static final StageSprite HEAT_FLAME_1 = new StageSprite(HEAT, 1024, 432, 740, 2, 100, 124, 50f, 118f);
    static final StageSprite HEAT_FLAME_2 = new StageSprite(HEAT, 1024, 432, 844, 2, 100, 124, 50f, 118f);
    static final StageSprite HEAT_FLAME_3 = new StageSprite(HEAT, 1024, 432, 2, 306, 100, 124, 50f, 118f);
    static final StageSprite HEAT_THERMO = new StageSprite(HEAT, 1024, 432, 574, 2, 58, 271, 29.0f, 130.0f);
    static final StageSprite HEAT_BELLOWS_OPEN = new StageSprite(HEAT, 1024, 432, 106, 306, 266, 104, 137.0f, 52.0f);
    static final StageSprite HEAT_BELLOWS_SHUT = new StageSprite(HEAT, 1024, 432, 376, 306, 270, 50, 137.0f, 25.0f);

    static final Identifier FLIP = KingdomsAtWar.id("textures/gui/kitchen/stage_flip.png");
    static final StageSprite FLIP_STAGE = new StageSprite(FLIP, 1024, 440, 2, 2, 568, 300, 0f, 0f);
    static final StageSprite FLIP_PAN_BACK = new StageSprite(FLIP, 1024, 440, 574, 2, 446, 93, 118.0f, 69.0f);
    static final StageSprite FLIP_PAN_FRONT = new StageSprite(FLIP, 1024, 440, 434, 306, 216, 54, 108.0f, 14.0f);
    static final StageSprite FLIP_PANCAKE_RAW = new StageSprite(FLIP, 1024, 440, 2, 306, 140, 70, 70.0f, 35.0f);
    static final StageSprite FLIP_PANCAKE_DONE = new StageSprite(FLIP, 1024, 440, 146, 306, 140, 70, 70.0f, 35.0f);
    static final StageSprite FLIP_PANCAKE_BURNT = new StageSprite(FLIP, 1024, 440, 290, 306, 140, 70, 70.0f, 35.0f);
    static final StageSprite FLIP_FILLET_RAW = new StageSprite(FLIP, 1024, 440, 158, 380, 144, 43, 72.0f, 23.0f);
    static final StageSprite FLIP_FILLET_DONE = new StageSprite(FLIP, 1024, 440, 306, 380, 144, 43, 72.0f, 23.0f);
    static final StageSprite FLIP_FILLET_BURNT = new StageSprite(FLIP, 1024, 440, 454, 380, 144, 43, 72.0f, 23.0f);
    static final StageSprite FLIP_CUTLET_RAW = new StageSprite(FLIP, 1024, 440, 654, 306, 152, 53, 77.0f, 27.0f);
    static final StageSprite FLIP_CUTLET_DONE = new StageSprite(FLIP, 1024, 440, 810, 306, 152, 53, 77.0f, 27.0f);
    static final StageSprite FLIP_CUTLET_BURNT = new StageSprite(FLIP, 1024, 440, 2, 380, 152, 53, 77.0f, 27.0f);
    static final StageSprite FLIP_BAR = new StageSprite(FLIP, 1024, 440, 602, 380, 336, 34, 0f, 0f);

    static final Identifier CHOP = KingdomsAtWar.id("textures/gui/kitchen/stage_chop.png");
    static final StageSprite CHOP_STAGE = new StageSprite(CHOP, 1024, 400, 2, 2, 568, 300, 0f, 0f);
    static final StageSprite CHOP_FISH = new StageSprite(CHOP, 1024, 400, 659, 2, 257, 137, 125.0f, 73.0f);
    static final StageSprite CHOP_ROOT = new StageSprite(CHOP, 1024, 400, 272, 306, 274, 67, 160.0f, 34.0f);
    static final StageSprite CHOP_GREEN = new StageSprite(CHOP, 1024, 400, 2, 306, 266, 90, 140.0f, 45.0f);
    static final StageSprite CHOP_KNIFE = new StageSprite(CHOP, 1024, 400, 574, 2, 35, 285, 6.0f, 93.0f);
    static final StageSprite CHOP_SHAKER = new StageSprite(CHOP, 1024, 400, 920, 2, 86, 99, 38.0f, 99.0f);
    static final StageSprite CHOP_GAUGE = new StageSprite(CHOP, 1024, 400, 613, 2, 42, 200, 21.0f, 100.0f);

    static final Identifier UI = KingdomsAtWar.id("textures/gui/kitchen/stage_ui.png");
    static final StageSprite UI_PANEL = new StageSprite(UI, 1024, 864, 2, 2, 632, 444, 0f, 0f);
    static final StageSprite UI_TABLE = new StageSprite(UI, 1024, 864, 2, 450, 568, 300, 0f, 0f);
    static final StageSprite UI_METER = new StageSprite(UI, 1024, 864, 574, 450, 38, 216, 19.0f, 108.0f);
    static final StageSprite UI_TIME = new StageSprite(UI, 1024, 864, 2, 840, 388, 18, 194.0f, 9.0f);
    static final StageSprite UI_STAR_GOLD = new StageSprite(UI, 1024, 864, 534, 754, 46, 44, 23.0f, 24.0f);
    static final StageSprite UI_STAR_SILVER = new StageSprite(UI, 1024, 864, 584, 754, 46, 44, 23.0f, 24.0f);
    static final StageSprite UI_STAR_BRONZE = new StageSprite(UI, 1024, 864, 634, 754, 46, 44, 23.0f, 24.0f);
    static final StageSprite UI_STAR_EMPTY = new StageSprite(UI, 1024, 864, 684, 754, 46, 44, 23.0f, 24.0f);
    static final StageSprite UI_RING = new StageSprite(UI, 1024, 864, 394, 840, 16, 15, 8.0f, 47.0f);
    static final StageSprite UI_POINTER = new StageSprite(UI, 1024, 864, 734, 754, 32, 35, 16.0f, 32.0f);
    static final StageSprite UI_SPARK = new StageSprite(UI, 1024, 864, 770, 754, 24, 24, 12.0f, 12.0f);
    static final StageSprite UI_PUFF = new StageSprite(UI, 1024, 864, 458, 754, 72, 72, 36.0f, 36.0f);
    static final StageSprite UI_RIBBON = new StageSprite(UI, 1024, 864, 2, 754, 452, 82, 226.0f, 36.0f);
}
