// Input: curl -fL https://api.modrinth.com/v2/project/dap-ur-homies/version -o /private/tmp/dap-upstream-versions.json
import { readFileSync, writeFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { isDeepStrictEqual } from 'node:util';

const input = process.argv[2];
const output = process.argv[3] || 'audit/upstream-recheck.json';
const baselinePath = process.argv[4];
if (!input) throw new Error('Provide a freshly fetched Modrinth version-list JSON file');
const raw = readFileSync(input);
const versions = JSON.parse(raw);
const pins = JSON.parse(readFileSync('audit/upstream-releases.json', 'utf8'));
if (!Array.isArray(versions) || !versions.length || versions.some(v => v.project_id !== 'V3QHTHDA'
        || !Number.isFinite(Date.parse(v.date_published)) || !Array.isArray(v.loaders)
        || !Array.isArray(v.game_versions) || !Array.isArray(v.files))) {
    throw new Error('Unexpected official project/version response');
}
if (!pins.length || pins.some(v => !Number.isFinite(Date.parse(v.published)))) throw new Error('Invalid pinned release dates');
for (const pin of pins) {
    const version = versions.find(v => v.id === pin.id);
    if (!version || pin.files.some(file => !version.files.some(current => current.filename === file.name && current.hashes.sha512 === file.sha512))) {
        throw new Error(`Pinned release files changed or disappeared: ${pin.id}`);
    }
}
const sorted = versions.toSorted((a, b) => Date.parse(b.date_published) - Date.parse(a.date_published));
const summarize = v => ({ id: v.id, version: v.version_number, published: v.date_published,
    minecraft: v.game_versions, loaders: v.loaders, releaseType: v.version_type,
    url: `https://modrinth.com/mod/dap-ur-homies/version/${v.id}` });
const latest = {};
for (const version of sorted) for (const loader of version.loaders) for (const game of version.game_versions) {
    latest[`${loader}-${game}`] ||= summarize(version);
}
const baselineDate = Math.max(...pins.map(v => Date.parse(v.published)));
const newer = sorted.filter(v => Date.parse(v.date_published) > baselineDate).map(summarize);
let catalogComparison;
if (baselinePath) {
    const baselineRaw = readFileSync(baselinePath), baseline = JSON.parse(baselineRaw);
    if (!Array.isArray(baseline) || baseline.some(v => v.project_id !== 'V3QHTHDA')) throw new Error('Invalid baseline catalog');
    const identity = v => ({ id: v.id, version: v.version_number, published: v.date_published,
        loaders: [...v.loaders].sort(), minecraft: [...v.game_versions].sort(), releaseType: v.version_type,
        files: v.files.map(f => ({ name: f.filename, url: f.url, hashes: f.hashes })).sort((a, b) => a.name.localeCompare(b.name)) });
    const before = new Map(baseline.map(v => [v.id, identity(v)])), after = new Map(versions.map(v => [v.id, identity(v)]));
    catalogComparison = { baselinePath, baselineSha256: createHash('sha256').update(baselineRaw).digest('hex'),
        beforeCount: before.size, afterCount: after.size,
        added: [...after.keys()].filter(id => !before.has(id)), removed: [...before.keys()].filter(id => !after.has(id)),
        changed: [...after.keys()].filter(id => before.has(id) && !isDeepStrictEqual(before.get(id), after.get(id))) };
}
writeFileSync(output, JSON.stringify({ checked: new Date().toISOString(),
    source: 'https://api.modrinth.com/v2/project/dap-ur-homies/version',
    responseSha256: createHash('sha256').update(raw).digest('hex'),
    pinnedFilesUnchanged: true, newerThanPinned: newer, latestByLoaderAndMinecraft: latest,
    versions: sorted.map(summarize),
    catalogComparison,
    limitations: ['This report validates the supplied Modrinth metadata, not freshly downloaded binaries or an independent live CurseForge full catalog']
}, null, 2) + '\n');
console.log(`Pinned release hashes unchanged; ${newer.length} versions newer than the pinned comparison`);
if (catalogComparison) console.log(`Catalog comparison: ${catalogComparison.added.length} added, ${catalogComparison.changed.length} changed, ${catalogComparison.removed.length} removed`);
