import { readFileSync, writeFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';

const releases = JSON.parse(readFileSync('audit/upstream-releases.json', 'utf8'));
function inventory(file, releaseId) {
    const release = releases.find(entry => entry.id === releaseId);
    const sha512 = createHash('sha512').update(readFileSync(file)).digest('hex');
    if (!release?.files.some(entry => entry.sha512 === sha512)) throw new Error(`Unverified release: ${file}`);
    const entries = new Map();
    for (const line of execFileSync('unzip', ['-v', file], { encoding: 'utf8' }).split('\n')) {
        const match = line.match(/^\s*(\d+)\s+\S+\s+\d+\s+\S+\s+\S+\s+\S+\s+([0-9a-f]{8})\s+(.+)$/);
        if (match && !match[3].endsWith('/')) entries.set(match[3], { size: Number(match[1]), crc32: match[2] });
    }
    if (!entries.size) throw new Error(`Empty archive: ${file}`);
    return { release, sha512, entries };
}
const fabric = inventory('/private/tmp/dap-official-fabric-3.1.0.jar', 'N8lsvTdi');
const neo = inventory('/private/tmp/dap-official-3.1.1.jar', '2lJ9hXUx');
const modern = inventory('/private/tmp/dap-official-fabric-1.21.11-3.1.0.jar', 'vkFpeIGm');
const classes = archive => [...archive.entries.keys()].filter(name => name.startsWith('com/cooptest/') && name.endsWith('.class') && !name.includes('$'));
const assets = archive => [...archive.entries.keys()].filter(name => name.startsWith('assets/'));
const fabricClasses = classes(fabric), neoClasses = classes(neo);
const changedAssets = assets(fabric).filter(name => neo.entries.has(name) &&
    JSON.stringify(fabric.entries.get(name)) !== JSON.stringify(neo.entries.get(name)));
const canonical = value => Array.isArray(value) ? value.map(canonical) : value !== null && typeof value === 'object'
    ? Object.fromEntries(Object.keys(value).sort().map(key => [key, canonical(value[key])])) : value;
const normalized = (file, name) => {
    const text = execFileSync('unzip', ['-p', file, name], { encoding: 'utf8' }).replaceAll('\r\n', '\n');
    return name.endsWith('.json') ? JSON.stringify(canonical(JSON.parse(text))) : text;
};
const changedNormalizedText = changedAssets.filter(name => /\.(json|fsh|vsh)$/.test(name) &&
    normalized('/private/tmp/dap-official-fabric-3.1.0.jar', name) !== normalized('/private/tmp/dap-official-3.1.1.jar', name));
const modernChangedText = assets(modern).filter(name => neo.entries.has(name) && /\.(json|fsh|vsh)$/.test(name) &&
    normalized('/private/tmp/dap-official-fabric-1.21.11-3.1.0.jar', name) !== normalized('/private/tmp/dap-official-3.1.1.jar', name));
const report = {
    checked: new Date().toISOString(),
    fabric: { id: fabric.release.id, version: fabric.release.version, sha512: fabric.sha512, classes: fabricClasses.length },
    neoforge: { id: neo.release.id, version: neo.release.version, sha512: neo.sha512, classes: neoClasses.length },
    fabricOnlyClasses: fabricClasses.filter(name => !neo.entries.has(name)),
    neoOnlyClasses: neoClasses.filter(name => !fabric.entries.has(name)),
    fabricOnlyAssets: assets(fabric).filter(name => !neo.entries.has(name)),
    neoOnlyAssets: assets(neo).filter(name => !fabric.entries.has(name)),
    changedAssets,
    changedNormalizedText,
    fabric12111: { id: modern.release.id, version: modern.release.version, sha512: modern.sha512,
        classes: classes(modern).length,
        newClasses: classes(modern).filter(name => !neo.entries.has(name)),
        removedClasses: neoClasses.filter(name => !modern.entries.has(name)),
        newAssets: assets(modern).filter(name => !neo.entries.has(name)),
        removedAssets: assets(neo).filter(name => !modern.entries.has(name)),
        changedNormalizedCommonText: modernChangedText,
        status: 'Directional handshake and slap-bury integrated in shared 26.x sources; runtime evidence is recorded separately. Active chrome/grade shader math already matches migrated resources; other API differences remain under review.',
        comparisonEvidence: ['audit/modern-variant-verification.json', 'audit/modern-blackflash-comparison.json', 'audit/modern-dap-sounds.json'] },
    normalization: 'JSON parsed with sorted object keys; shader source CRLF normalized. Binary entries remain byte-level inventory only.',
    caveat: 'Archive inventory only. Different Minecraft mappings prevent a useful raw class-byte comparison; shared class names do not prove equivalent method bodies or working parity.'
};
writeFileSync('audit/official-loader-comparison.json', JSON.stringify(report, null, 2) + '\n');
console.log(`Official 1.21.1 comparison: ${report.fabricOnlyClasses.length} Fabric-only classes; ${changedNormalizedText.length} normalized text differences`);
console.log(`Official Fabric 1.21.11: ${report.fabric12111.newClasses.length} additional class names, ${report.fabric12111.newAssets.length} additional assets; further port work required`);
