import fs from 'node:fs';
import path from 'node:path';
import {execFileSync} from 'node:child_process';

const sources = 'build/versions/26.3/moddev/artifacts/minecraft-patched-26.3.0.118-sources.jar';
const entries = execFileSync('unzip', ['-Z1', sources], {maxBuffer: 16 * 1024 * 1024}).toString().split('\n');
const available = new Set(entries);
const replacements = new Map();
for (const entry of entries.filter(entry => entry.startsWith('com/mojang/renderpearl/api/') && entry.endsWith('.java'))) {
  const name = path.basename(entry, '.java');
  const choices = replacements.get(name) ?? [];
  choices.push(entry.slice(0, -5).replaceAll('/', '.'));
  replacements.set(name, choices);
}
function files(directory) {
  return fs.readdirSync(directory, {withFileTypes: true}).flatMap(entry => entry.isDirectory()
    ? files(path.join(directory, entry.name)) : [path.join(directory, entry.name)]);
}
let count = 0;
for (const file of files('src/main/java').filter(file => file.endsWith('.java'))) {
  const before = fs.readFileSync(file, 'utf8');
  let after = before.replace(/com\.mojang\.blaze3d\.(?:pipeline|platform|textures)\.([A-Z]\w*)/g, (full, name) => {
    if (available.has(full.replaceAll('.', '/') + '.java')) return full;
    const choices = replacements.get(name) ?? [];
    return choices.length === 1 ? choices[0] : full;
  });
  after = after.replaceAll('.mulPose(', '.rotate(')
    .replaceAll('ItemInHandRenderer', 'FirstPersonHandsAndItemsRenderer');
  if (after === before) continue;
  const target = file.replace('src/main/java/', 'src/versions/26.3/java/');
  if (fs.existsSync(target)) throw new Error(`Refusing to overwrite reviewed overlay: ${target}`);
  fs.mkdirSync(path.dirname(target), {recursive: true});
  fs.writeFileSync(target, after);
  count++;
}
console.log(`Generated ${count} version-specific RenderPearl/pose overlays for review`);
