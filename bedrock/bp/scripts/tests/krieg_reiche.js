// Die Reiche mit einem echten Spieler: Regeln der Diplomatie, Gesandter und Verträge, eine Burg wird gebaut, verteidigt und erobert, Tribut, Heerhaufen, Karte.
import { ItemStack, world } from "@minecraft/server";
import { dye } from "../craft/tailor.js";
import { equip, placesOf, unequip } from "../hero/worn.js";
import { fools, suspected } from "../war/realm/disguise.js";
import { announceVillage, hoist, villagePrice } from "../war/realm/villages.js";
import { alert, eyesOn, intruder } from "../war/realm/watch.js";
import { gameTime } from "../core/clock.js";
import { watchTexts } from "../core/text.js";
import { windowOpen } from "../core/menu.js";
import { standNear } from "../core/walk.js";
import { count, give, total as purse } from "../core/coins.js";
import { alive } from "../core/combat.js";
import { slay, topple } from "./lib/herrscher.js";
import { answers, probe } from "./lib/probe.js";
import { endTown, newTown } from "./lib/siedlung.js";
import { settleCell } from "../world/plan.js";
import { share } from "../war/fighter.js";
import { raise } from "../war/army/men.js";
import { area, hullOf, inHull } from "../war/realm/hull.js";
import { act, answer, bonds, offer, standing as lordStanding } from "../war/realm/lords.js";
import { fullName, greatRealms, realmAt, realmOf, realmsAround, ruler, seatOf, size, tributeScale } from "../war/realm/realms.js";
import { DAY, agree, declareWar, garrisonOf, options, peacePrice, standing, treachery, welcome } from "../war/realm/diplomacy.js";
import { entry, isConquered, isLordless, losses, makePeace, prisonersIf, reset } from "../war/realm/state.js";
import { castlePlace, defenders, payTribute, relieve, seize, treasury } from "../war/realm/castle.js";
import { wayOf } from "../war/realm/banners.js";
import { envoysOf } from "../war/realm/envoy.js";
import { muster, vanish, warriorsOf, yieldTo } from "../war/realm/warriors.js";
import { band, march, raids } from "../war/realm/raids.js";
import { drawing, openMap } from "../war/realm/map.js";
import { look as lookForFlag } from "../war/realm/flag.js";
import { parolesOf } from "../war/realm/parole.js";

const say = (...x) => console.warn(`[KAW] Reiche: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v))).join(" ")}`);
const far = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const small = (passed = new Set()) => realmsAround(0, 0, 3000).filter(r => !r.great && !passed.has(r.id)).sort((a, b) => size(a) - size(b) || Math.hypot(a.x, a.z) - Math.hypot(b.x, b.z))[0];

probe("Reiche: Regeln", async ({ ok, equal }) => {
  const great = greatRealms(), all = realmsAround(0, 0, 3000), me = "probe", realm = small();
  equal(great.length, 4, "vier große Reiche");
  ok(all.length >= 12, `nur ${all.length} Reiche im Umkreis`);
  ok(all.every(r => garrisonOf(r).length >= 5 && r.shield && r.icon && r.sign), "Besatzung, Wappen und Schild fehlen irgendwo");
  ok(all.every(r => realmOf(r.id) === r && realmAt(r.x, r.z)?.id === r.id), "ein Sitz liegt nicht im eigenen Land");
  say("Reiche", all.slice(0, 6).map(r => `${r.id} ${r.names?.place ?? r.id} ${r.kind} ${r.seat} ${r.strength}/${r.weakness} Wachen ${garrisonOf(r).length}`));
  say("Sitze der großen", great.map(r => [r.id, r.x, r.z, seatOf(r).x, seatOf(r).z]));
  ok(JSON.stringify(fullName(realm)).includes("kind."), "Name eines kleinen Reichs");
  ok(!!ruler(realm).translate, "Herrscher");
  // Diplomatie
  reset(realm.id);
  equal(standing(realm, me), "peace", "am Anfang Frieden");
  equal(options(realm, me).map(o => o.offer), ["trade", "alliance"], "Angebote im Frieden");
  equal(declareWar(realm, me), "war", "Krieg");
  equal(declareWar(realm, me), undefined, "nicht zweimal");
  equal([standing(realm, me), options(realm, me).map(o => o.offer)], ["war", ["peace"]], "Angebote im Krieg");
  const full = peacePrice(realm, me);
  losses(realm.id, Math.ceil(garrisonOf(realm).length / 2));
  ok(full === 36 * size(realm) && peacePrice(realm, me) === 0, `Sühnegeld ${full} -> ${peacePrice(realm, me)}`);
  equal(options(realm, me)[0].offer, "submit", "geschlagen: Es unterwirft sich");
  agree(realm, me, "submit");
  equal([standing(realm, me), welcome(realm, me)], ["peace", true], "unterworfen");
  equal(options(realm, me, { now: gameTime() + 3 * DAY })[0].price < 0, true, "zahlt Tribut");
  equal(declareWar(realm, me), "oathbreaker", "Waffenruhe gebrochen");
  ok(options(realm, me).every(o => !o.ok), "nach dem Wortbruch verhandelt es nicht");
  makePeace(realm.id, me);
  equal(options(realm, me, { now: gameTime() + 4 * DAY })[0].offer, "trade", "nach drei Tagen wieder");
  agree(realm, me, "trade", gameTime() + 4 * DAY);
  equal(options(realm, me, { now: gameTime() + 8 * DAY }).find(o => o.offer === "alliance").ok, true, "nach drei Tagen Handel ein Bündnis");
  agree(realm, me, "alliance", gameTime() + 8 * DAY);
  equal(options(realm, me, { now: gameTime() + 8 * DAY }).find(o => o.offer === "aid").ok, true, "Waffenhilfe");
  equal([treachery(realm, me), welcome(realm, me, true)], [true, false], "Verrat unter der weißen Fahne");
  reset(realm.id);
  // Land
  const hull = hullOf([[0, 64, 0], [100, 64, 0], [100, 70, 100], [0, 64, 100], [50, 64, 50]]);
  equal([hull.length, area(hull), inHull(hull, 50, 50), inHull(hull, 120, 50)], [4, 10000, true, false], "Land aus fünf Steinen");
  // Reiche der Spieler
  equal(offer("a", "b", "alliance"), "offered", "Bündnis angeboten");
  equal([answer("b", "a", true), lordStanding("a", "b")], ["concluded", "alliance"], "Bündnis geschlossen");
  act("a", "b", "dissolve");
  act("a", "b", "war");
  offer("a", "b", "peace");
  equal([answer("b", "a", true), lordStanding("a", "b"), act("a", "b", "war").no], ["concluded", "truce", "truce"], "Frieden und Waffenruhe");
  offer("a", "c", "fealty");
  equal([answer("c", "a", true), lordStanding("a", "c"), lordStanding("c", "a")], ["concluded", "liege", "vassal"], "Lehnseid");
  act("a", "c", "renounce");
  bonds().bonds.length = bonds().truces.length = 0;
  const list = band(realm, 3, 1, () => 50);
  ok(list[0] === "captain" && list.length >= 5, `Heerhaufen ${list}`);
});

let castle;
probe("Reiche: Burg", async ({ ok, equal, player, dimension, wait }) => {
  const { me, act: doIt } = await player(), over = Date.now();
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  me.addEffect("slow_falling", 20000, { amplifier: 1, showParticles: false });
  // gleich mit der weißen Fahne: Über dem Hof schössen die Wachen sonst auf ihn wie auf jeden, der ungebeten kommt
  me.runCommand("replaceitem entity @s slot.weapon.mainhand 0 banner 1 15");
  lookForFlag(me);
  // (schon vor dem Weg dorthin: Steht die Burg schnell, liest er den Hinweis, bevor die Suche nach ihr zu Ende ist)
  const read = [];
  watchTexts((who, kind, text) => who.id === me.id && read.push(JSON.stringify(text)));
  // das nächste kleine Reich, dessen Sitz nicht im Meer liegt
  let realm, place;
  const passed = new Set();
  for (let i = 0; i < 6 && !place; i++) {
    realm = small(passed);
    passed.add(realm.id);
    reset(realm.id);
    me.teleport({ x: realm.x, y: 220, z: realm.z });
    await settleCell("overworld", Math.floor(realm.x / 256), Math.floor(realm.z / 256));
    place = castlePlace(realm);
    // (gibt es das Reich noch, hat eine frühere Probe sein Feld schon anders vergeben: das nächste)
    if (!place) say(`${realm.id} hat keine Burg`, realmOf(realm.id) ? "aber gibt es noch" : "und ist gestrichen");
  }
  if (!ok(!!place, `${realm.id}: Die Burg steht nicht`)) return;
  castle = { realm, place };
  // ein simulierter Spieler hält keine Gegend geladen: Das macht eine Tickfläche – auch noch für die nächste Probe
  await world.tickingAreaManager.createTickingArea("kaw_burg", { dimension: place.dimension, from: { x: place.x - 40, y: 0, z: place.z - 40 }, to: { x: place.x + 40, y: 0, z: place.z + 40 } });
  say("Burg", realm.id, realm.design, [place.x, place.y, place.z], `nach ${Math.round((Date.now() - over) / 1000)} s`);
  // über dem Hof warten, bis alle da sind
  for (let i = 0; i < 40 && place.entry.s < 3; i++) {
    me.teleport({ x: place.x, y: place.y + 60, z: place.z });
    await wait(20);
  }
  await wait(20);
  const men = warriorsOf(realm.id), roles = men.map(f => f.role.id);
  equal(men.length, garrisonOf(realm).length, "Besatzung");
  ok(roles.includes("lord"), `Rollen ${roles}`);
  ok(men.every(f => f.w.c === place.id && f.w.p), "ohne Posten");
  equal(envoysOf(realm.id).length, 1, "der Gesandte");
  await wait(100);
  equal(["hint", "envoy"].map(id => read.filter(line => line.includes(`realm.kingdomsatwar.discover.${id}`)).length), [1, 1], "wer auf eine Burg zugeht, liest einmal, was man über sie wissen muss");
  watchTexts(undefined);
  // wer im Hof umhergeht, entfernt sich ein Stück von seinem Platz; die anderen stehen
  ok(men.every(f => f.entity.isValid && far(f.entity.location, { x: f.w.p[0] + 0.5, z: f.w.p[2] + 0.5 }) < (f.role.walks ? 16 : 2.5)), `nicht am Posten: ${men.map(f => (f.entity.isValid ? far(f.entity.location, { x: f.w.p[0] + 0.5, z: f.w.p[2] + 0.5 }).toFixed(1) : "fort"))}`);
  // mit der weißen Fahne an den Hof
  const envoy = envoysOf(realm.id)[0], at = envoy.location;
  me.runCommand("replaceitem entity @s slot.weapon.mainhand 0 banner 1 15");
  equal(lookForFlag(me), true, "weiße Fahne nicht erkannt");
  const beside = standNear(dimension, at, { from: 1, to: 2 }) ?? { x: at.x + 1.2, y: at.y, z: at.z + 1.2 };
  me.teleport(beside);
  await wait(40);
  ok(!men.some(f => f.target?.id === me.id), `Wachen greifen den Boten an: ${men.filter(f => f.target).map(f => f.role.id)}`);
  give(me, 400);
  const before = purse(me);
  answers(me, ["gui.kingdomsatwar.envoy.offer.trade", "gui.kingdomsatwar.envoy.do.trade"]);
  for (let i = 0; i < 3 && standing(realm, me.id) !== "trade"; i++) {
    if (i) say("noch einmal", { lebt: alive(me), weit: far(me.location, envoy.location), hoch: me.location.y - envoy.location.y, Modus: me.getGameMode(), geladen: dimension.isChunkLoaded(envoy.location), Fenster: windowOpen(me) });
    me.teleport(beside);
    await doIt("lookAtEntity", envoy.id);
    await doIt("interactEntity", envoy.id);
    await wait(30);
  }
  equal(standing(realm, me.id), "trade", "Handelsvertrag");
  equal(before - purse(me), 27 * size(realm), "Preis des Vertrags");
  // Fahne weg, mit Vertrag weiter willkommen; ein Schlag macht Krieg
  me.runCommand("replaceitem entity @s slot.weapon.mainhand 0 air");
  await wait(30);
  ok(!men.some(f => f.target?.id === me.id), "trotz Vertrag angegriffen");
  const lordly = men.find(f => f.role.id === "lord"), yaw = (lordly.w.y ?? 0) * Math.PI / 180, facing = lordly.entity.location;
  me.teleport({ x: facing.x - Math.sin(yaw) * 3, y: facing.y, z: facing.z + Math.cos(yaw) * 3 });
  equal(declareWar(realm, me.id), "void", "Verträge nichtig");
  for (let i = 0; i < 12 && !men.some(f => f.entity.isValid && f.target?.id === me.id); i++) await wait(10);
  await wait(20);
  const angry = men.filter(f => f.entity.isValid && f.target?.id === me.id);
  ok(angry.length > 0, "niemand greift den Feind im Thronsaal an");
  say("Feinde im Thronsaal", angry.map(f => f.role.id), `Leben ${share(men.find(f => f.role.id === "lord")).toFixed(2)}`);
}, { seconds: 240 });

probe("Reiche: Eroberung", async ({ ok, equal, player, wait }) => {
  if (!castle) return void ok(false, "keine Burg");
  const { me } = await player(), { realm, place } = castle, s = place.anchor("standard"), t = place.anchor("throne");
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  me.teleport({ x: t.x + 0.5, y: t.y + 1, z: t.z + 0.5 });
  for (let i = 0; i < 30 && !warriorsOf(realm.id, f => f.role.id === "lord").length; i++) await wait(10);
  await wait(20);
  const lord = warriorsOf(realm.id, f => f.role.id === "lord")[0];
  if (!ok(!!lord, `kein Herrscher: ${warriorsOf(realm.id).map(f => f.role.id)}, in der Welt ${me.dimension.getEntities({ families: ["kaw_realm"], location: place, maxDistance: 80 }).map(e => `${e.typeId.slice(20)} ${JSON.stringify(e.getDynamicProperty("kaw:warrior") ?? null)}`)}, ich ${JSON.stringify(me.location)}, Thron ${JSON.stringify(t)}, Stand ${place.entry.s}`)) return;
  equal(seize(me, place, realm), false, "die Burg fällt nicht, solange er lebt");
  equal(isConquered(realm.id), false, "zu früh erobert");
  // ein Ritter ergibt sich und gibt sein Ehrenwort
  const knight = warriorsOf(realm.id, f => f.role.id === "knight")[0] ?? warriorsOf(realm.id, f => f.role.id === "captain")[0];
  if (knight) {
    yieldTo(knight, me);
    await wait(5);
    equal(parolesOf(me, realm).length, 1, "Ehrenwort im Gepäck");
  }
  // sechs Soldaten kämpfen mit
  const men = ["knight", "swordsman", "swordsman", "man_at_arms", "archer", "crossbowman"].map((type, i) => raise(me, type, place.dimension, { x: t.x + 0.5 + (i % 3) - 1, y: t.y, z: t.z + 0.5 + Math.floor(i / 3) }, { rank: 3 }));
  await wait(200);
  say("im Thronsaal", { eigene: men.filter(f => f && f.entity.isValid && alive(f.entity)).length, wachen: defenders(place, realm).map(f => `${f.role.id} ${share(f).toFixed(2)}`), herr: lord.entity.isValid ? share(lord).toFixed(2) : "tot" });
  // Rest abkürzen
  const mine = lord.entity.isValid && alive(lord.entity);
  if (mine) equal(await topple(lord, me, wait), 3, "er kniet und wird abgesetzt");
  await wait(10);
  equal(isLordless(realm.id), true, "das Reich ist ohne Kopf");
  const blades = me.dimension.getEntities({ type: "minecraft:item", location: t, maxDistance: 40 }).filter(e => e.getComponent("minecraft:item").itemStack.typeId === "kingdomsatwar:steel_sword").length;
  ok(!mine || !realm.great || blades > 0, `der Herrscher eines großen Reichs lässt sein Schwert fallen (${blades})`);
  await slay(defenders(place, realm), me, wait);
  for (const f of defenders(place, realm)) vanish(f);
  // eine Wache, die der Herrscher noch gerufen hat: Sie steht auf einem Posten, gehört aber zu keiner Besatzung (draußen vor der Mauer, damit sie die Eroberung nicht aufhält)
  const { x0, z0 } = place.box, late = muster(place.dimension, "footman", realm, { x: x0 - 12.5, y: s.y, z: z0 - 12.5 }, { p: [x0 - 13, s.y, z0 - 13] }, 0);
  equal(seize(me, place, realm), true, "Eroberung");
  await wait(2);
  ok(!!late && !late.entity.isValid, "auch die gerufene Wache zieht ab");
  await wait(60);
  if (lord.entity.isValid) lord.entity.remove();                              // (der Abgesetzte geht noch zum Tor)
  equal([isConquered(realm.id), warriorsOf(realm.id).length, envoysOf(realm.id).length], [true, 0, 0], `die Besatzung ist fort (${warriorsOf(realm.id).map(f => `${f.role.id} ${JSON.stringify(f.w)} ${f.yields ? "ergibt sich" : ""}`).join("; ").slice(0, 300)})`);
  ok(count(me, `kingdomsatwar:${realm.design}_banner`) === 1, "das alte Reichsbanner als Trophäe");
  const e = entry(realm.id);
  e.tribute = gameTime() - 3 * DAY - 5;
  if (!treasury(place)) place.dimension.getBlock(place.anchor("treasury")).setType("minecraft:chest"), say("Die Schatztruhe fehlt im Bauteil");
  equal(payTribute(place, realm), 3, "drei Tage Tribut");
  const chest = treasury(place), coins = Array.from({ length: chest.size }, (_, i) => chest.getItem(i)).filter(i => i?.typeId === "kingdomsatwar:bronze_coin").reduce((n, i) => n + i.amount, 0);
  // (ein kleines Reich zahlt weniger: tributeScale)
  const least = 3 * Math.max(1, Math.round(8 * tributeScale(realm)));
  ok(coins >= least, `nur ${coins} Bronze in der Truhe, mindestens ${least}`);
  say("Tribut", coins, "Banner", place.dimension.getBlock(s)?.typeId);
  // Nachschub käme nur, solange die Burg nicht erobert ist
  equal(relieve(place, realm, gameTime(), true), 0, "kein Nachschub nach der Eroberung");
  reset(realm.id);
  losses(realm.id, 4);
  entry(realm.id).lordless = true;
  equal(relieve(place, realm, gameTime(), true) > 0, true, "Nachschub");
  for (const f of warriorsOf(realm.id)) vanish(f);
  for (const f of men) if (f?.entity.isValid) f.entity.remove();
  reset(realm.id);
  world.tickingAreaManager.removeTickingArea("kaw_burg");
}, { seconds: 120 });

probe("Reiche: Farben, Gefangene, Dörfer", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), realm = small();
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  say("isSolid", String(dimension.getBlock({ x: at.x, y: at.y - 1, z: at.z }).isSolid));
  reset(realm.id);
  // in fremden Farben: Der Ritter schöpft Verdacht, dann ist er enttarnt
  const [rack] = placesOf("tabard"), dress = banner => {
    me.getComponent("minecraft:inventory").container.setItem(0, dye(new ItemStack("kingdomsatwar:tabard"), realm.dye, banner));
    equip(me, 0);
    me.getComponent("minecraft:inventory").container.setItem(0, undefined);
    return fools(me, realm);
  };
  equal([dress(false), dress(true)], [false, true], `Waffenrock in ${realm.dye}: bloß gefärbt, nach dem Banner`);
  const knight = muster(dimension, "knight", realm, { x: at.x + 3.5, y: at.y, z: at.z + 0.5 }, {}, 90);
  await wait(30);
  ok(!knight.target, "greift einen der Seinen an");
  equal(eyesOn(me).eye, 2, "der Ritter sieht genau hin");
  // geht er ihm aus den Augen, verfliegt der Verdacht nach und nach, bis nichts davon bleibt
  const doubted = suspected(me), spot = me.location;
  me.teleport({ x: at.x - 11.5, y: at.y, z: at.z + 0.5 });
  await wait(140);
  equal([doubted, suspected(me)], [true, false], "Verdacht: aus der Nähe, sieben Sekunden später in der Ferne");
  me.teleport(spot);
  const course = [];
  for (let i = 0, last; i < 170; i++) {
    const p = knight.entity.location, q = me.location, now = `${knight.target ? "hinterher" : "ruhig"}${fools(me, realm) ? " getäuscht" : ""}${alive(me) ? "" : " tot"}`;
    if (now !== last) course.push(`${i} ${(last = now)} ${Math.hypot(p.x - q.x, p.z - q.z).toFixed(1)}/${(p.y - q.y).toFixed(1)}`);
    await wait(1);
  }
  say("Ritter und Verkleideter", course);
  equal(fools(me, realm), false, "nach sieben Sekunden nicht enttarnt");
  equal(knight.target?.id, me.id, "der Ritter greift den Enttarnten nicht an");
  unequip(me, rack);
  // zwölf Soldaten fallen durch seine Hand: Einige geraten in Gefangenschaft
  me.setGameMode("Creative");
  for (let i = 0; i < 12; i++) {
    const man = raise(me, "swordsman", dimension, { x: at.x - 6 + i, y: at.y, z: at.z + 9 });
    await wait(3);
    man.entity.applyDamage(2000, { cause: "entityAttack", damagingEntity: knight.entity });
    await wait(1);
  }
  const jailed = prisonersIf(realm.id, me.id);
  ok(jailed.length >= 1 && jailed.length <= 6 && jailed.every(m => m.name && m.t === "swordsman"), `Gefangene: ${jailed.length}`);
  ok(options(realm, me.id, {}).some(o => o.offer === "buyback" && o.price === 27), "nicht auszulösen");
  knight.entity.remove();
  reset(realm.id);
  // ein Dorf in seinem Land: Fahnenmast, Preise, Meldung
  const place = { id: "probe", dimension, x: 0, y: at.y - 1, z: 0, data: {}, info: { style: "nordic" }, kind: "village_nordic", save() {} };
  hoist(me, place);
  const [x, y, z] = place.data.mast || [0, 0, 0];
  const flag = dimension.getBlock({ x, y: y + 3, z }), way = wayOf(flag) ?? {}, look = { south: [0, 1], west: [-1, 0], north: [0, -1], east: [1, 0] }[way.front] ?? [0, 0], arms = realmAt(0, 0).design;
  equal([place.data.mast && dimension.getBlock({ x, y, z })?.typeId, flag.typeId, way.wall], ["minecraft:spruce_fence", `kingdomsatwar:${arms}_banner`, false], "Fahnenmast");
  ok(look[0] * -x + look[1] * -z > 0, `Fahne ${way.front} schaut nicht zum Platz (${x}, ${z})`);
  const owner = realmAt(0, 0), before = villagePrice(me, place);
  declareWar(owner, me.id);
  equal(villagePrice(me, place), -25, "im Krieg wird es teurer");
  agree(owner, me.id, "peace");
  agree(owner, me.id, "trade");
  equal(villagePrice(me, place), before + 10, "mit Vertrag billiger");
  announceVillage(me, place);
  reset(owner.id);
  // die Wache meldet, und nicht zweimal in einer Minute
  const town = { id: "probe2", owner: me.id, rulers: [], name: "Probstadt", dim: "minecraft:overworld", banner: [0, 120, 0], up: true }, bandit = dimension.spawnEntity("kingdomsatwar:bandit", { x: 8, y: at.y, z: 8 });
  equal([intruder(town, bandit), alert(town, dimension, bandit), alert(town, dimension, bandit)], [true, true, false], "Meldung der Wache");
}, { seconds: 90 });

probe("Reiche: Karte und Heerhaufen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), realm = small();
  const rows = drawing(me);
  ok(rows.length === 11 && rows.every(row => row.length > 17), `Karte ${rows.map(r => r.length)}`);
  answers(me, [1, "kaw.war.back"]);
  await openMap(me);
  // ein Heerhaufen zieht zum Banner (eine Siedlung auf der Platte: Ohne sie zöge er gleich wieder ab)
  declareWar(realm, me.id);
  me.teleport({ x: 2.5, y: 120, z: 2.5 });
  const town = newTown(me, dimension, { x: 0, y: 120, z: 0 }, "Probstadt");
  // Ein ebenes Feld bis zum Sammelplatz (die Welt der Proben ist hier Meer) – und genau dort, wo sie sich am liebsten sammeln, stehen zwei Türme: Von oben führt
  // kein Weg fort, und früher stand dann der ganze Haufen still. (Ohne das Feld war es eine Spitze bei 33, 78, -8, fünfzehn Blöcke über dem Meer.)
  const field = block => {
    for (const [x, z] of [[-48, -48], [1, -48], [-48, 1], [1, 1]]) dimension.runCommand(`fill ${x} 119 ${z} ${x + 48} 119 ${z + 48} ${block}`);
  };
  const seat = seatOf(realm), side = Math.atan2(seat.z, seat.x), towers = [44, 33].map(far => [Math.round(Math.cos(side) * far), Math.round(Math.sin(side) * far)]);
  const build = block => towers.forEach(([x, z]) => dimension.runCommand(`fill ${x - 1} 120 ${z - 1} ${x + 1} 132 ${z + 1} ${block}`));
  field("stone");
  build("stone_bricks");
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });      // (auf ebenem Feld sind sie schnell bei ihm)
  for (let i = 0; i < 6; i++) await wait(10);
  const raid = march(realm, me, town, { roles: ["captain", "footman", "footman", "archer", "crossbowman"] });
  if (!ok(!!raid, "kein Sammelplatz")) return endTown(town);
  equal(raid.muster[1], 120, "gesammelt wird auf dem Feld, nicht auf dem Turm");
  // Wer doch einmal oben steht, kommt herunter
  const lone = muster(dimension, "footman", realm, { x: towers[1][0] + 0.5, y: 133, z: towers[1][1] + 0.5 }, { raid: "probe", goal: town.banner });
  await wait(20);
  const men = warriorsOf(realm.id, f => f.w.raid === raid.id);
  equal(men.length, 5, "fünf Krieger");
  const start = Math.min(...men.map(f => far(f.entity.location, { x: 0, z: 0 })));
  await wait(200);
  const now = Math.min(...men.filter(f => f.entity.isValid).map(f => far(f.entity.location, { x: 0, z: 0 })));
  ok(now < start - 12, `Heerhaufen rückt nicht vor: ${start.toFixed(1)} -> ${now.toFixed(1)}`);
  for (let i = 0; i < 12 && lone.entity.isValid && lone.entity.location.y > 123; i++) await wait(20);
  ok(lone.entity.isValid && lone.entity.location.y < 123, `vom Turm kommt er nicht herunter: ${lone.entity.isValid ? lone.entity.location.y.toFixed(1) : "fort"}`);
  vanish(lone);
  // (ein Hauptmann ergibt sich vielleicht, wer gerade einen Hieb bekam, spürt den nächsten nicht, und ein erhobener Schild fängt ihn ab)
  for (let i = 0; i < 6 && raids().some(r => r.id === raid.id); i++) {
    for (const f of men) if (f.entity.isValid && !f.yields) f.entity.applyDamage(2000, { cause: "entityAttack", damagingEntity: me });
    await wait(20);
  }
  equal(raids().some(r => r.id === raid.id), false, `der Heerhaufen ist geschlagen (${raid.dead} von ${raid.total}, ${men.filter(f => f.entity.isValid).map(f => `${f.role.id} ${f.yields ? "ergibt sich" : share(f).toFixed(2)}`)})`);
  const loot = dimension.getEntities({ type: "minecraft:item", location: { x: 0.5, y: 121, z: 0.5 }, maxDistance: 4 }).map(e => e.getComponent("minecraft:item").itemStack.typeId);
  ok(loot.includes("kingdomsatwar:silver_coin") || count(me, "kingdomsatwar:silver_coin") >= 4, `Kriegskasse ${loot}`);
  // gibt es die Siedlung nicht mehr, zieht der nächste gleich wieder ab
  makePeace(realm.id, me.id);
  const next = march(realm, me, town, { roles: ["captain", "footman"] });
  endTown(town);
  await wait(50);
  ok(next && (next.home !== undefined || !raids().includes(next)), "der Heerhaufen belagert eine Siedlung, die es nicht mehr gibt");
  reset(realm.id);
  dimension.runCommand("setblock 0 120 0 air");
  build("air");
  field("air");
}, { seconds: 120 });
