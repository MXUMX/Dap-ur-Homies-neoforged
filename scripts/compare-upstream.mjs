import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import {execFileSync} from 'node:child_process';

const [jar, previousJar, baseline = 'f30a18e'] = process.argv.slice(2);
if (!jar || !previousJar) {
  throw new Error('Usage: node scripts/compare-upstream.mjs latest.jar previous.jar [baseline-commit]');
}
const releases = JSON.parse(fs.readFileSync('audit/upstream-releases.json', 'utf8'));
const digest = file => crypto.createHash('sha512').update(fs.readFileSync(file)).digest('hex');
function inventory(file) {
  const hash = digest(file);
  const release = releases.find(r => r.files.some(f => f.sha512 === hash));
  if (!release) throw new Error(`Unrecognized release hash: ${path.basename(file)}`);
  const entries = new Map();
  for (const line of execFileSync('unzip', ['-v', file], {encoding: 'utf8'}).split('\n')) {
    const match = line.match(/^\s*(\d+)\s+\S+\s+\d+\s+\S+\s+\S+\s+\S+\s+([0-9a-f]{8})\s+(.+)$/);
    if (match && !match[3].endsWith('/')) entries.set(match[3], {size: Number(match[1]), crc32: match[2]});
  }
  if (!entries.size) throw new Error('No ZIP entries parsed');
  return {release, entries, sha512: hash};
}
const latest = inventory(jar);
const previous = inventory(previousJar);
const files = execFileSync('git', ['ls-tree', '-r', '--name-only', baseline, 'src/main'],
  {encoding: 'utf8'}).trim().split('\n');
const javaFiles = files.filter(f => f.startsWith('src/main/java/com/cooptest/') && f.endsWith('.java'));
const localClasses = new Set(javaFiles.map(f => f.replace('src/main/java/', '').replace(/\.java$/, '')));
const releasedClasses = [...latest.entries.keys()]
  .filter(f => f.startsWith('com/cooptest/') && f.endsWith('.class') && !f.includes('$'))
  .map(f => f.replace(/\.class$/, ''));
const newClasses = releasedClasses.filter(f => !localClasses.has(f));
const localAssets = files.filter(f => f.startsWith('src/main/resources/assets/'))
  .map(f => f.replace('src/main/resources/', ''));
const releasedAssets = [...latest.entries.keys()].filter(f => f.startsWith('assets/'));
const changedSincePrevious = [...latest.entries].filter(([name, entry]) => {
  const old = previous.entries.get(name);
  return !old || old.crc32 !== entry.crc32 || old.size !== entry.size;
}).map(([name]) => name);
const report = {
  baseline: execFileSync('git', ['rev-parse', baseline], {encoding: 'utf8'}).trim(),
  latest: {version: latest.release.version, sha512: latest.sha512},
  previous: {version: previous.release.version, sha512: previous.sha512},
  changedSincePrevious,
  removedSincePrevious: [...previous.entries.keys()].filter(f => !latest.entries.has(f)),
  baselineJavaFiles: javaFiles.length,
  releasedTopLevelClasses: releasedClasses.length,
  newClasses,
  newGameplayClasses: newClasses.filter(f => !f.startsWith('com/cooptest/platform/')),
  newAssets: releasedAssets.filter(f => !localAssets.includes(f)),
  removedAssets: localAssets.filter(f => !latest.entries.has(f)),
  caveat: 'Class/resource inventories establish structural differences, not working feature parity. CRC comparison is only a ZIP-entry diff; SHA-512 authenticates the complete downloaded release against the recorded Modrinth hash.'
};
process.stdout.write(JSON.stringify(report, null, 2) + '\n');
