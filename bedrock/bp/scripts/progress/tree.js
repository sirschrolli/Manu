// Wo die Fortschritte im Fenster stehen (window.js): die Spalte ist die Tiefe im Baum, die Reihen laufen von oben nach unten, dazu die Linien dazwischen. Die großen Reiter
// stellt die Java-Mod selbst auf (AdvancementLayout): links die Wurzel, daneben untereinander die Köpfe der Gruppen, rechts davon ihre Einträge zu sechst. Die älteren ordnet dort
// Minecraft: Jeder steht vor der Mitte dessen, was an ihm hängt, und die Zweige rücken so dicht zusammen, wie es geht.
const WEST = 1, EAST = 2, UP = 4, DOWN = 8, WIDE = 6;

/** Ein leerer Plan. `spots`: { entry, x, y }, `lines`: „x,y“ -> welche Linien dort links im Fach verlaufen (tools/kaw/feats_ui.py), `captions`: Reihe -> Gruppe */
const plan = () => ({ spots: [], lines: new Map(), captions: new Map(), rows: 0 });

/** Die Linie von einem Fortschritt zu dem, der an ihm hängt: in die Rinne vor der nächsten Spalte, dort hinauf oder hinab bis zu seiner Reihe, dann hinein. */
function link({ lines }, from, to) {
  const put = (x, y, bits) => lines.set(`${x},${y}`, (lines.get(`${x},${y}`) ?? 0) | bits), x = from.x + 1, top = Math.min(from.y, to.y), low = Math.max(from.y, to.y);
  put(x, from.y, WEST);
  if (low > top) for (let y = top; y <= low; y++) put(x, y, (y > top ? UP : 0) | (y < low ? DOWN : 0));
  put(x, to.y, EAST);
  for (let k = x + 1; k <= to.x; k++) put(k, to.y, WEST | EAST);
}

/** Einer der großen Reiter. `high`: so viele Reihen zeigt das Fenster auf einmal – der Name einer Gruppe steht nie als letztes auf einer Seite. */
export function shelves(tab, high) {
  const out = plan(), root = { entry: tab.root, x: 0, y: 1 };
  const hang = (entry, x, y, from) => {
    const spot = { entry, x, y };
    out.spots.push(spot);
    link(out, from, spot);
    return spot;
  };
  out.spots.push(root);
  for (const group of tab.groups) {
    if (out.rows % high === high - 1) out.rows++;
    out.captions.set(out.rows++, group);
    const head = hang(group.head, 1, out.rows, root);
    group.entries.forEach((entry, i) => hang(entry, 2 + i % WIDE, out.rows + Math.floor(i / WIDE), head));
    out.rows += Math.max(1, Math.ceil(group.entries.length / WIDE));
  }
  if (tab.complete) hang(tab.complete, 1, out.rows++, root);
  return out;
}

/** Was man in einem der älteren Reiter sieht (wie in Minecraft): was man hat und woran es hängt, dazu alles, was höchstens zwei Schritte dahinter liegt – Geheimes erst, wenn man es hat. */
export function seen(tab, has) {
  const out = new Set([tab.root]), own = entry => entry === tab.root || has(entry), near = [];
  for (const entry of tab.entries) if (own(entry)) for (let up = entry; up && !out.has(up); up = up.parent) out.add(up);
  for (const entry of tab.entries) {
    if (out.has(entry) || entry.hidden) continue;
    for (let up = entry.parent, i = 0; up && i < 2; up = up.parent, i++) {
      if (own(up)) near.push(entry);
      if (own(up) || up.hidden) break;
    }
  }
  near.forEach(entry => out.add(entry));
  return out;
}

/** Ordnet einen Zweig; `y` zählt in (halben) Reihen, `shift`: so weit rückt er im Zweig darüber hinab. Gibt je Tiefe zurück, von wo bis wo er reicht. */
function settle(node) {
  const reach = [];
  for (const kid of node.kids) {
    const own = settle(kid);
    kid.shift = Math.max(...own.map(([top], k) => (reach[k] ? reach[k][1] + 1 - top : -Infinity)));
    if (kid.shift === -Infinity) kid.shift = 0;
    own.forEach(([top, low], k) => void (reach[k] = [Math.min(reach[k]?.[0] ?? Infinity, top + kid.shift), Math.max(reach[k]?.[1] ?? -Infinity, low + kid.shift)]));
  }
  const [first, last] = [node.kids[0], node.kids.at(-1)];
  node.y = first ? (first.shift + first.y + last.shift + last.y) / 2 : 0;
  return [[node.y, node.y], ...reach];
}
/** Einer der älteren Reiter, soweit man ihn schon sieht. */
export function branches(tab, has) {
  const out = plan(), nodes = new Map([...seen(tab, has)].map(entry => [entry, { entry, kids: [], shift: 0, y: 0 }]));
  for (const entry of tab.entries) if (nodes.has(entry)) nodes.get(entry.parent)?.kids.push(nodes.get(entry));
  const root = nodes.get(tab.root), top = Math.min(...settle(root).map(([from]) => from));
  const walk = (node, x, down, from) => {
    const spot = { entry: node.entry, x, y: Math.round(down + node.y) };
    out.spots.push(spot);
    out.rows = Math.max(out.rows, spot.y + 1);
    if (from) link(out, from, spot);
    for (const kid of node.kids) walk(kid, x + 1, down + kid.shift, spot);
  };
  walk(root, 0, -top);
  return out;
}

/** Eine bloße Sammlung ohne Zusammenhang, `wide` nebeneinander. */
export function heap(entries, wide) {
  const out = plan();
  entries.forEach((entry, i) => out.spots.push({ entry, x: i % wide, y: Math.floor(i / wide) }));
  out.rows = Math.ceil(entries.length / wide);
  return out;
}
