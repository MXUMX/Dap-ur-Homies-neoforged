import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
function files(dir) {
  return fs.readdirSync(dir, { withFileTypes: true }).flatMap(e =>
    e.isDirectory() ? files(path.join(dir, e.name)) : [path.join(dir, e.name)]);
}
const sources = files('src/main/java').filter(p => p.endsWith('.java'));
const code = sources.map(p => [p, fs.readFileSync(p, 'utf8')]);
const resources = files('src/main/resources');
const invalidJson = [];
const invalidPng = [];
const invalidResourcePaths = [];
for (const p of resources) {
  if (p.endsWith('.json')) {
    try { JSON.parse(fs.readFileSync(p, 'utf8')); }
    catch (e) { invalidJson.push({ path: p, error: e.message }); }
  }
  if (p.endsWith('.png') && !fs.readFileSync(p).subarray(0, 8)
      .equals(Buffer.from([137,80,78,71,13,10,26,10]))) invalidPng.push(p);
  const relative = p.replace('src/main/resources/assets/', '');
  if (p.includes('/assets/') && !/^[a-z0-9_./-]+$/.test(relative)) invalidResourcePaths.push(p);
}
const animations = new Map();
for (const p of resources.filter(p => p.includes('/player_animations/') && p.endsWith('.json'))) {
  const json = JSON.parse(fs.readFileSync(p, 'utf8'));
  for (const name of Object.keys(json.animations ?? {})) animations.set(name, p);
}
const handler = fs.readFileSync('src/main/java/com/cooptest/client/CoopAnimationHandler.java', 'utf8');
const animationIds = [...handler.matchAll(/Identifier.fromNamespaceAndPath\((?:MOD_ID|"testcoop"), "([^"]+)"\)/g)]
  .map(m => m[1]).filter(id => id !== 'coop_animations');
const missingAnimations = animationIds.filter(id => !animations.has(id));
const sounds = JSON.parse(fs.readFileSync('src/main/resources/assets/testcoop/sounds.json', 'utf8'));
const language = JSON.parse(fs.readFileSync('src/main/resources/assets/testcoop/lang/en_us.json', 'utf8'));
const missingSounds = [];
for (const [event, definition] of Object.entries(sounds)) {
  for (const entry of definition.sounds ?? []) {
    const name = typeof entry === 'string' ? entry : entry.name;
    if (typeof entry === 'object' && entry.type === 'event') continue;
    const [ns, sound] = name.includes(':') ? name.split(':') : ['minecraft', name];
    if (ns === 'testcoop' && !fs.existsSync(`src/main/resources/assets/${ns}/sounds/${sound}.ogg`))
      missingSounds.push({ event, name });
  }
}
const config = fs.readFileSync('src/main/java/com/cooptest/CoopMovesConfig.java', 'utf8');
const fields = [...config.matchAll(/public (?:boolean|float|double|int|long) (\w+) =/g)].map(m => m[1]);
const unusedConfig = fields.filter(name => !code.some(([p, text]) =>
  !p.endsWith('/CoopMovesConfig.java') && new RegExp(`\\b${name}\\b`).test(text)));
console.log(JSON.stringify({
  root, sourceFiles: sources.length, resourceFiles: resources.length,
  animationReferences: animationIds.length, animationDefinitions: animations.size,
  missingAnimations, invalidJson, invalidPng, invalidResourcePaths, missingSounds,
  missingSubtitles: Object.entries(sounds).filter(([, v]) => v.subtitle && !language[v.subtitle])
    .map(([event, v]) => ({event, subtitle: v.subtitle})),
  configFields: fields.length, unusedConfig,
  note: 'Static inventories identify candidates; runtime behavior still requires tests.'
}, null, 2));
