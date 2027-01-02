// Was die Knoten des Talentbaums an Werten geben – als Blatt „talente“ in core/stats.js. Alles, was erst im Kampf zählt (Lagen, Kronen, Kleinode),
// steht in strikes.js, crowns.js und jewels.js; was beim Abbauen und Ernten geschieht, in craft.js.
//
// Diese Werte rechnet nicht der Held ein, sondern das Thema, dem die Sache gehört – mit `stat(player, "…")`, auch ohne den Helden gefahrlos (0):
//   Angeln        fishing_haste (so viel schneller beißt es), fishing_zone (Fangzone größer), fishing_luck (Glück beim Angeln)
//   Magie         magic (Zauber treffen härter), mana_cost (so viel billiger), mana_free (Aussicht, dass ein Zauber nichts kostet),
//                 echo (Aussicht, dass er einen Atemzug später noch einmal wirkt), rune_lore (so viele Stufen billiger wird eine Rune)
//   Handwerk      smith_zone (Trefferzone am Amboss größer), master_smith (Aussicht auf eine Güte mehr), cooking_leeway (mehr Zeit am Herd),
//                 potion_time (Tränke wirken so viel länger, 0.5 = anderthalbmal so lang)
//   Handel        haggle (so viel billiger, 0.15 = 15 %)
//   Dungeons      blessing (öfter Segen statt Fluch)      Wahrsagerin  redraw (Aussicht, einen Fluch zurückzulegen)
//   Tiere         herder (Aussicht auf Zwillinge), herd_fast (Junge wachsen doppelt so schnell)
//   Glück         luck (Truhen, Beute; nachts mehr)      xp  Heldenerfahrung
import { world } from "@minecraft/server";
import { answer, ask, on } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { onJoin, setStats, share, stat } from "../core/stats.js";
import { isNight } from "../core/sky.js";
import { every } from "../core/time.js";
import { LEVEL, NODES, PER, SITUATIONS, STATS, TALENTS } from "../data/hero.js";
import { WEAPONS } from "../data/weapons.js";
import { enchantment } from "./level.js";
import { counted, hero, mastered, talentPoints } from "./state.js";

/** Wert -> seine kleinen Knoten; Lage -> ihre Knoten */
const SMALL = {}, WHERE = {};
for (const [name, node] of Object.entries(NODES)) {
  if (node.stat) (SMALL[node.stat] ??= []).push(name);
  if (node.when) (WHERE[node.when] ??= []).push(name);
}

/** Was ein altes Talent bringt: die ersten zwanzig Punkte ganz, die der Meisterschaft nach ihrem Satz. */
export const talentValue = (data, talent) => {
  const points = talentPoints(data, talent), { per, mastery } = TALENTS[talent];
  return per * Math.min(points, LEVEL.MASTERY) + mastery * mastered(points);
};
const small = (data, name) => (SMALL[name] ?? []).reduce((sum, node) => sum + (data.skills[node] ?? 0), 0) * STATS[name].per;

/** Alle Werte eines Helden: { attack: 3.2, health: 14 … }, ohne Nullen. */
export function sheetOf(data) {
  const r = node => data.skills[node] ?? 0;
  const fishing = talentPoints(data, "fishing"), arcana = talentPoints(data, "arcana");
  const all = {
    // Kampf
    attack: talentValue(data, "strength") + PER.HERO_MIGHT_DAMAGE * r("hero_might") + small(data, "damage"),
    damage: PER.LEGEND_BONUS * r("legend"),
    melee: PER.FRENZY_SPEED * r("frenzy") + small(data, "attack_speed"),          // Bedrock kennt kein Angriffstempo: Wer schneller schlüge, trifft härter
    bow: talentValue(data, "archery") / 100 + small(data, "arrow"),
    bow_save: LEVEL.ARCHERY_SAVE * mastered(talentPoints(data, "archery")),
    magic: PER.SPELL_POWER_BONUS * r("spell_power") + small(data, "spell"),
    sweep: PER.SWEEP_RATIO * r("sweep"),
    reach: PER.REACH_RANGE * r("reach"),
    // Schutz
    health: talentValue(data, "vitality") + PER.HERO_HEART_HEALTH * r("hero_heart") + small(data, "health"),
    health_share: PER.LEGEND_BONUS * r("legend"),
    armor: talentValue(data, "toughness") + small(data, "armor"),
    armor_share: PER.ARMORSMITH_BONUS * r("armorsmith"),
    toughness: LEVEL.MASTERY_TOUGHNESS * mastered(talentPoints(data, "toughness")) + PER.HERO_HIDE_TOUGHNESS * r("hero_hide") + small(data, "toughness"),
    knockback: PER.STEADFAST_RESIST * r("steadfast") + small(data, "knockback"),
    blast: PER.BULWARK_RESIST * r("bulwark"),
    burn: PER.FIREPROOF_BURN * r("fireproof"),
    protection_fall: PER.FEATHERFALL_SAVE * r("featherfall") + small(data, "fall"),
    heal: PER.HEALING_POWER_BONUS * r("healing_power") + small(data, "heal"),
    // Bewegung
    speed: talentValue(data, "agility") / 100 + small(data, "speed"),
    // Bedrock springt nur in ganzen Stufen: ab fünf Punkten eine; dafür macht jeder Punkt auch das Landen leichter
    jump: r("leap") >= 5 ? 1 : 0,
    safe_fall: 0.2 * r("leap"),
    sneak: (PER.STALKER_SNEAK / 0.3) * r("stalker"),
    // eine halbe Stufe höher gibt es hier nicht: Der erste Punkt steigt auf ganze Blöcke, jeder lässt ihn auf Seelensand und Honig leichter laufen
    step: r("sure_foot") ? 0.5 : 0,
    surefoot: 0.1 * r("sure_foot"),
    swim: PER.SWIMMER_SPEED * r("swimmer"),
    oxygen: PER.SEAFARER_OXYGEN * r("seafarer"),
    // Abbauen
    mining: PER.STONEBREAKER_SPEED * r("stonebreaker") + small(data, "mining"),
    efficiency: PER.TOOLCRAFT_EFFICIENCY * r("toolcraft"),
    submerged: PER.DIVER_SPEED * r("diver"),
    build: 0.3 * r("builder"),                                                    // die Hand baut nicht weiter, aber sie hebt von weiter her auf
    // Mana, Glück, Erfahrung
    mana: talentValue(data, "arcana") + PER.HERO_SPIRIT_MANA * r("hero_spirit") + small(data, "mana"),
    mana_regen: LEVEL.REGEN_PER_ARCANA * counted(arcana) + PER.CLARITY_REGEN * r("clarity") + PER.HERO_SPIRIT_REGEN * r("hero_spirit") + small(data, "mana_regen"),
    mana_cost: PER.MANA_SAVE * r("mana_flow"),
    mana_free: PER.WELLSPRING_CHANCE * r("wellspring"),
    luck: talentValue(data, "fortune") + small(data, "luck"),
    xp: PER.LEARNER_XP * r("learner") + small(data, "xp"),
    // was andere Themen einrechnen
    fishing_haste: Math.min(LEVEL.FISHING_HASTE_CAP, talentValue(data, "fishing") / 100),
    fishing_zone: LEVEL.FISHING_ZONE * counted(fishing),
    fishing_luck: LEVEL.FISHING_LUCK * mastered(fishing) + PER.TREASURE_LUCK * r("treasure_angler"),
    rune_lore: PER.RUNE_LEVELS * r("rune_lore"),
    blessing: PER.BLESSED_DUNGEON * r("blessed"),
    redraw: PER.BLESSED_TAROT * r("blessed"),
    haggle: (PER.HAGGLE_TENTHS / 1000) * r("haggler"),
    smith_zone: PER.SMITH_ZONE * r("smithing"),
    master_smith: r("masterwork") ? 1 : PER.MASTER_SMITH_CHANCE * r("master_smith"),
    cooking_leeway: PER.COOKING_LEEWAY * r("cooking"),
    potion_time: PER.POTION_TIME_BONUS * r("potion_time") + r("eternal_draught"),
    herder: r("herd_blessing") ? 1 : PER.HERDER_TWINS * r("herder"),
    herd_fast: r("herd_blessing"),
    echo: r("spell_echo") ? 0.2 : 0,
  };
  return Object.fromEntries(Object.entries(all).filter(([, value]) => value).map(([name, value]) => [name, Math.round(value * 1e4) / 1e4]));
}

/** Spieler -> Lage -> Zuschlag (nur, was er gelernt hat) */
const situations = new Map();
/** Spieler -> { pick, axe }: so viel schneller mit der Spitzhacke und der Axt */
const tools = new Map();
export const situationsOf = player => situations.get(player.id) ?? {};

/** Rechnet alles neu: nach jedem Punkt, nach dem Zurücksetzen, beim Betreten der Welt. */
export function refresh(player) {
  const data = hero(player);
  setStats(player, "talente", sheetOf(data));
  const own = {};
  for (const [name, nodes] of Object.entries(WHERE)) {
    const points = nodes.reduce((sum, node) => sum + (data.skills[node] ?? 0), 0);
    if (points) own[name] = points * SITUATIONS[name].per;
  }
  situations.set(player.id, own);
  tools.set(player.id, { pick: talentValue(data, "mining") / 100, axe: talentValue(data, "woodcutting") / 100 });
}
onJoin(refresh);
on("talent_learned", ({ player }) => refresh(player));
world.afterEvents.playerLeave.subscribe(event => [situations, tools].forEach(map => map.delete(event.playerId)));

// Sternenglück: nur, solange es Nacht ist
every(100, () => {
  for (const player of everyone()) {
    const points = hero(player).skills.star_luck ?? 0;
    setStats(player, "sterne", points && isNight(player) ? { luck: PER.STAR_LUCK_LUCK * points } : undefined);
  }
}, "Sternenglück");

// ------------------------------------------------------------------------------------------------ Werkzeug und Waffe
answer("tool_speed", asked => {
  const own = tools.get(asked.player.id);
  if (!own?.pick && !own?.axe) return undefined;
  const { stack } = asked;
  return stack?.hasTag("minecraft:is_pickaxe") ? own.pick : stack?.hasTag("minecraft:is_axe") ? own.axe : undefined;
});

/** Schaden eines Hiebs mit dieser Waffe samt Schärfe – die Zuschläge des Helden kommen beim Treffen dazu (core/stats.js). */
export const weaponDamage = stack => (WEAPONS[stack?.typeId] ?? 1) + 1.25 * enchantment(stack, "sharpness");
answer("weapon_damage", ({ stack }) => weaponDamage(stack));
/** Der wahre Schaden (Java: CharacterScreen.damage): was ein Hieb mit dem ausrichtet, was er in der Hand hält, ohne Glück und Lage. Beim Vampir wirken Tag und Nacht nur
 *  auf Faust und Waffe. */
export function strikeDamage(player) {
  const own = weaponDamage(player.getComponent("minecraft:equippable")?.getEquipment("Mainhand")) * (1 + ask("phase_damage", { player }, 0));
  return Math.max(0, own + stat(player, "attack")) * (1 + stat(player, "melee")) * share(player, "blow_share") * share(player, "pace_share") * (1 + stat(player, "damage"));
}
