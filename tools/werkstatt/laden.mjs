// lädt die Scripts eines gebauten Pakets in Node mit einer Attrappe des Spiels: findet Fehler beim Auswerten (Kreise in den Importen, fehlende Namen) in Sekunden
import fs from "node:fs"; import path from "node:path"; import { pathToFileURL } from "node:url"; import { register } from "node:module";
const root = path.resolve(process.argv[2]); const names = {};
(function walk(d) { for (const e of fs.readdirSync(d, { withFileTypes: true })) { const p = path.join(d, e.name); if (e.isDirectory()) walk(p); else if (p.endsWith(".js")) {
  for (const m of fs.readFileSync(p, "utf8").matchAll(/import\s*\{([^}]*)\}\s*from\s*"(@minecraft\/[\w-]+)"/g)) for (const n of m[1].split(",")) { const w = n.trim().split(/\s+as\s+/)[0]; if (w) (names[m[2]] ??= new Set()).add(w); } } } })(root);
const stub = `const f=(name)=>{const t=function(){};return new Proxy(t,{get(_,k){if(k===Symbol.toPrimitive)return()=>name;if(k===Symbol.iterator)return function*(){};if(k==="then")return undefined;if(k==="prototype")return t.prototype;if(k==="toString")return()=>name;if(k==="length")return 0;return f(name+"."+String(k))},apply(){return f(name+"()")},construct(){return f("new "+name)},has(){return true},ownKeys(){return["prototype"]}})};`;
fs.writeFileSync("/tmp/vs/laden/names.json", JSON.stringify(Object.fromEntries(Object.entries(names).map(([k, v]) => [k, [...v]]))));
const hook = `import fs from "node:fs";const N=JSON.parse(fs.readFileSync("/tmp/vs/laden/names.json"));
export async function resolve(s,c,n){return s.startsWith("@minecraft/")?{url:"mc:"+s,shortCircuit:true}:n(s,c)}
export async function load(u,c,n){if(u.startsWith("mc:")){const k=u.slice(3);return{format:"module",shortCircuit:true,source:${JSON.stringify(stub)}+(N[k]??[]).map(x=>"export const "+x+"=f("+JSON.stringify(x)+");").join("\\n")+"export default f('m');"}}
 if(u.endsWith(".js"))return{format:"module",shortCircuit:true,source:fs.readFileSync(new URL(u),"utf8")};return n(u,c)}`;
register("data:text/javascript," + encodeURIComponent(hook));
process.on("unhandledRejection", e => { console.log("FEHLER", String(e?.stack ?? e).split("\n").slice(0, 6).join("\n")); process.exit(1); });
try { await import(pathToFileURL(path.join(root, process.argv[3] ?? "main.js")).href); console.log("GELADEN"); } catch (e) { console.log("FEHLER", String(e?.stack ?? e).split("\n").slice(0, 8).join("\n")); process.exit(1); }
process.exit(0);
