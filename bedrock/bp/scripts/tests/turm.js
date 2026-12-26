// Ein echter Magierturm: Der Erzmagier meditiert im Saal, zieht den Eindringling in die Arkane Sphäre, siegt und sitzt wieder da – und fällt beim zweiten Mal.
// Braucht die Kacheln (bp/structures/kaw/tower und arena).
import { ItemStack, world } from "@minecraft/server";
import { allBosses, arenaWorld, bossIn, fightOf, fights, spots, withArea } from "../boss/core/index.js";
import { raise } from "../world/build.js";
import { SITES } from "../world/generated/sites.js";
import { steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const ELEMENT = "earth", ID = `kingdomsatwar:${ELEMENT}_mage`, X = 1500, Y = 90, Z = 900;

probe("turm", async ({ ok, equal, player, dimension, wait }) => {
  if (!world.structureManager.get(`kaw:arena/arcane_sphere_${ELEMENT}_0`)) return console.warn("[KAW] PROBE turm übersprungen: Die Bühnen fehlen im Paket");
  const { me, act } = await player({ at: { x: 0.5, y: 120, z: 0.5 } }), body = steel(me);
  await withArea(dimension, { x: X, y: Y, z: Z }, 40, async () => {
    await raise(`${ELEMENT}_mage_tower`, { dimension, x: X, y: Y, z: Z, level: false });
    const [[id, a, b, c, occasion, details]] = SITES[`${ELEMENT}_mage_tower`].variants[0].people, home = { x: X + a, y: Y + b + 0.05, z: Z + c };
    equal([id, occasion], [ID, "boss"], "Bewohner des Turms");
    // (so wie `populate` ihn hineinsetzt: Ohne den Ort am Wesen gälte er als gerufen und erwachte sofort)
    dimension.spawnEntity(id, home, { initialPersistence: true, initialRotation: details.yaw ?? 0 }).setDynamicProperty("kaw:place", "probe");
    await wait(10);
    const own = () => allBosses().find(boss => boss.id === ID && boss.dimension.id === dimension.id), mage = own();
    if (!ok(mage?.state === "sleep", `er meditiert nicht (${mage?.state})`)) return;
    equal(Math.round(mage.entity.getProperty("kingdomsatwar:poses")) % 2, 1, "Haltung der Meditation");

    // ein Geschoss tiefer lässt er einen in Ruhe
    const below = spots(dimension, { x: X, y: Y + Math.floor(b) - 8, z: Z }, [2, 6], 1)[0];
    me.teleport(below);
    await wait(40);
    ok(mage.valid && mage.state === "sleep" && !fightOf(me), `er erwacht, obwohl der Spieler noch unten steht (${JSON.stringify(below)})`);

    // von draußen angegriffen (niemand im Saal): Er kämpft in seinem Turm und versiegelt ihn, bis niemand mehr da ist
    const floor = Math.floor(home.y) - 1, seals = () => {
      let n = 0;
      for (let a = -6; a <= 6; a++) for (let b = -6; b <= 6; b++) n += dimension.getBlock({ x: Math.floor(home.x) + a, y: floor, z: Math.floor(home.z) + b })?.typeId === "kingdomsatwar:arcane_barrier";
      return n;
    };
    const perch = { x: Math.floor(X) + 17, y: floor, z: Math.floor(Z) };
    dimension.setBlockType(perch, "minecraft:stone");
    me.teleport({ x: perch.x + 0.5, y: floor + 1, z: perch.z + 0.5 });
    await wait(5);
    mage.entity.applyDamage(4, { cause: "entityAttack", damagingEntity: me });
    for (let i = 0; i < 40 && !mage.fighting; i++) await wait(5);
    ok(mage.fighting && !arenaWorld(mage.dimension) && seals() >= 3, `kein Kampf im versiegelten Turm (${mage.state}, ${seals()} Siegel)`);
    const wall = () => {
      let n = 0;
      for (let a = -9; a <= 9; a++) for (let b = -9; b <= 9; b++) n += !dimension.getBlock({ x: Math.floor(home.x) + a, y: floor + 2, z: Math.floor(home.z) + b })?.isAir;
      return n;
    };
    const walls = wall();
    dimension.createExplosion({ x: home.x + 5, y: home.y + 1, z: home.z }, 4, { breaksBlocks: true });
    await wait(5);
    equal(wall(), walls, "Mauern nach einer Explosion im versiegelten Saal");
    dimension.setBlockType(perch, "minecraft:air");
    const away = { x: perch.x + 20, y: floor, z: perch.z };
    dimension.setBlockType(away, "minecraft:stone");
    me.teleport({ x: away.x + 0.5, y: floor + 1, z: away.z + 0.5 });
    for (let i = 0; i < 90 && mage.state !== "sleep"; i++) await wait(5);
    await wait(45);
    ok(mage.state === "sleep" && !seals(), `das Siegel bleibt nach dem Rückzug (${mage.state}, ${seals()})`);
    me.teleport(below);
    dimension.setBlockType(away, "minecraft:air");
    await wait(10);
    body.heal();

    const enter = async () => {
      const hall = spots(dimension, { x: X, y: Y + Math.floor(b), z: Z }, [3, 6], 1)[0];
      me.teleport(hall, { facingLocation: home });
      for (let i = 0; i < 60 && !(fightOf(me) && bossIn(fightOf(me))); i++) await wait(5);
      return bossIn(fightOf(me) ?? {});
    };
    // --- er siegt
    me.getComponent("minecraft:inventory").container.addItem(new ItemStack("minecraft:cobblestone", 5));
    const first = await enter();
    if (!ok(first && arenaWorld(me.dimension) === "arcane_sphere", `nicht in der Sphäre (${me.dimension.id} ${JSON.stringify(me.location)})`)) return;
    ok(!own(), "der Magier sitzt noch immer im Turm");
    for (let i = 0; i < 40 && !(first.fighting && first.target); i++) await wait(5);
    ok(first.fighting && first.target?.id === me.id, `er kämpft nicht (${first.state}, Ziel ${first.target?.typeId} ${first.target?.id === me.id})`);
    // ein freier Kampf: Er wählt selbst, schwebt umher und bleibt in seinem Saal
    const used = new Set(), middle = first.home;
    let far = 0, low = 99;
    for (let i = 0; i < 100 && first.valid; i++) {
      await wait(2);
      if (first.attack) used.add(first.attack.name);
      far = Math.max(far, Math.hypot(first.pos.x - middle.x, first.pos.z - middle.z));
      low = Math.min(low, first.pos.y - middle.y);
      if (i % 20 === 19) body.heal();
    }
    ok(used.size >= 2 && (first.data.hits ?? 0) + body.take().length > 0, `er greift nicht an (${[...used]})`);
    ok(far > 1 && far < 14 && low > -0.6, `er schwebt nicht durch seinen Saal (${far.toFixed(1)}, ${low.toFixed(1)})`);
    me.kill();
    await wait(5);
    await act("respawn");
    for (let i = 0; i < 60 && (fights().length || !own()); i++) await wait(5);
    equal(me.dimension.id, "minecraft:overworld", "nach dem Tod daheim");
    ok(!me.getComponent("minecraft:inventory").container.getItem(0) || me.getComponent("minecraft:inventory").container.getItem(0).typeId !== "minecraft:cobblestone", "was er bei sich trug, ist verloren");
    const back = own();
    if (!ok(back?.state === "sleep" && Math.hypot(back.pos.x - home.x, back.pos.z - home.z) < 1 && back.share > 0.99, `er sitzt nicht geheilt in seinem Turm (${back?.state} ${JSON.stringify(back?.pos)})`)) return;

    // --- er fällt
    steel(me).heal();
    await wait(20);
    const second = await enter();
    if (!ok(second, "beim zweiten Mal kein Kampf")) return;
    for (let i = 0; i < 30 && !second.fighting; i++) await wait(5);
    second.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
    for (let i = 0; i < 80 && fightOf(me); i++) await wait(5);
    await wait(10);
    ok(me.dimension.id === "minecraft:overworld" && Math.hypot(me.location.x - home.x, me.location.z - home.z) < 8 && Math.abs(me.location.y - home.y) < 4, `nach dem Sieg nicht im Saal (${me.dimension.id} ${JSON.stringify(me.location)})`);
    const loot = dimension.getEntities({ type: "minecraft:item", location: home, maxDistance: 8 }).map(e => e.getComponent("minecraft:item").itemStack.typeId);
    const bag = [];
    for (let i = 0; i < 36; i++) bag.push(me.getComponent("minecraft:inventory").container.getItem(i)?.typeId);
    ok([...loot, ...bag].filter(x => /aetherit|gold_coin/.test(x ?? "")).length >= 2, `die Beute kam nicht mit (${loot}; ${bag.filter(x => x)})`);
    ok(!own(), "der Turm ist leer");
    me.teleport({ x: 0.5, y: 120, z: 0.5 });
    await wait(5);
    for (const e of dimension.getEntities({ location: home, maxDistance: 40 })) if (e.typeId !== "minecraft:player") e.remove();
    const [x0, y0, z0, x1, y1, z1] = SITES[`${ELEMENT}_mage_tower`].variants[0].box;
    for (let h = y0; h <= y1; h += 20) dimension.runCommand(`fill ${X + x0} ${Y + h} ${Z + z0} ${X + x1} ${Y + Math.min(y1, h + 19)} ${Z + z1} air`);
  });
}, { seconds: 100 });
