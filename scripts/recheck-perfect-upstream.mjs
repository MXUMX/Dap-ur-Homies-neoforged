import { readFileSync, writeFileSync, readdirSync, mkdirSync, openSync, closeSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { join } from 'node:path';

const digest = (bytes, algorithm = 'sha256') => createHash(algorithm).update(bytes).digest('hex');
const json = path => JSON.parse(readFileSync(path, 'utf8'));
const releases = json('audit/upstream-releases.json');
const responsePath = '.audit-cache/upstream/modrinth-20261201.json';
const current = json(responsePath);
const latestPinned = Math.max(...releases.map(release => Date.parse(release.published)));
const newerThanPinned = current.filter(release => Date.parse(release.date_published) > latestPinned).map(release => release.id);
const pinnedFilesUnchanged = releases.every(release => {
    const published = current.find(value => value.id === release.id);
    return published && release.files.every(file => published.files.some(value => value.hashes.sha512 === file.sha512));
});
if (!pinnedFilesUnchanged || newerThanPinned.length) throw new Error('New or changed official releases need comparison');
writeFileSync('audit/upstream-recheck-20261201.json', JSON.stringify({ checked: new Date().toISOString(),
    response: { path: responsePath, sha256: digest(readFileSync(responsePath)) }, pinnedFilesUnchanged,
    newerThanPinned, versions: current.map(release => ({ id: release.id, version: release.version_number,
        published: release.date_published, loaders: release.loaders, minecraft: release.game_versions })),
    curseForge: { url: 'https://www.curseforge.com/minecraft/mc-mods/dap-ur-homies',
        observedMainFile: '9480989', observedLastUpdate: '2026-11-06',
        scope: 'Main/recent-file page reread using web tool; not a fresh independent full catalog API response' }
}, null, 2) + '\n');

const cfr = '.audit-cache/tools/cfr-0.152.jar';
const cfrBytes = readFileSync(cfr);
if (digest(cfrBytes, 'sha1') !== '48ef4892cfe8feffddbbd0ff077735140557db74') throw new Error('Unverified CFR binary');
const java = process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin/java') : 'java';
const walk = directory => readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory()
    ? walk(join(directory, entry.name)) : [join(directory, entry.name)]);
const variants = {};
for (const [name, id, original, input] of [
    ['neoforge1211', '2lJ9hXUx', '.audit-cache/upstream/neo-1.21.1-3.1.1.jar', '.audit-cache/upstream/neo-1.21.1-3.1.1.jar'],
    ['fabric12111', 'vkFpeIGm', '.audit-cache/upstream/fabric-1.21.11-3.1.0.jar', '.audit-cache/upstream/fabric12111-mojmap.jar']
]) {
    const release = releases.find(value => value.id === id), sha512 = digest(readFileSync(original), 'sha512');
    if (sha512 !== release.files[0].sha512) throw new Error(`Wrong official archive: ${original}`);
    const directory = `.audit-cache/upstream/${name}-cfr-0.152`;
    mkdirSync(directory, { recursive: true });
    const log = `${directory}.log`, fd = openSync(log, 'w');
    try {
        execFileSync(java, ['-Xmx2G', '-jar', cfr, input, '--outputdir', directory, '--silent', 'true'],
            { stdio: ['ignore', fd, fd] });
    } finally { closeSync(fd); }
    const source = `${directory}/com/cooptest/ChargedDapHandler.java`;
    const text = readFileSync(source, 'utf8');
    for (const marker of ['startPerfectDapTier3Animation', 'elapsed >= 290L && elapsed < 310L',
        'elapsed >= 812L', 'elapsed < 1625L', 'now + 1210L', 'now + 150L', 'FallCatchHandler.isInCatchReadyMode(uuid)'])
        if (!text.includes(marker)) throw new Error(`Upstream timing/selection changed: ${name}/${marker}`);
    const positioning = `${directory}/com/cooptest/DapPositioning.java`;
    for (const marker of ['1210L', '1200L']) if (!readFileSync(positioning, 'utf8').includes(marker))
        throw new Error(`Upstream positioning changed: ${name}/${marker}`);
    const sources = walk(directory).filter(path => path.endsWith('.java')).sort();
    const references = sources.flatMap(path => readFileSync(path, 'utf8').split(/\r?\n/).flatMap((line, index) =>
        line.includes('startStage2Extender(') ? [{ path, line: index + 1, text: line.trim() }] : []));
    if (references.length !== 1 || !references[0].text.includes('private static void startStage2Extender('))
        throw new Error(`Upstream extender entry points need inspection: ${name}`);
    const tree = createHash('sha256');
    for (const path of sources) tree.update(path.slice(directory.length + 1) + '\0').update(readFileSync(path)).update('\0');
    variants[name] = { releaseId: id, archive: original, sha512, remappedInput: input,
        remappedSha512: digest(readFileSync(input), 'sha512'), directory, sources: sources.length,
        sourceTreeSha256: tree.digest('hex'), chargedDap: { path: source, sha256: digest(readFileSync(source)) },
        positioning: { path: positioning, sha256: digest(readFileSync(positioning)) },
        originalPerfectTimingMarkersVerified: true, extenderReferences: references,
        extenderHasNoDirectProductionCallsInInspectedSources: true, decompilerLog: log };
}
writeFileSync('audit/upstream-perfect-source-recheck.json', JSON.stringify({ checked: new Date().toISOString(),
    decompiler: { path: cfr, version: '0.152', sha1: digest(cfrBytes, 'sha1'), sha256: digest(cfrBytes) },
    variants, scope: 'Checksum-pinned official source timing/entry-point recheck; not full method equivalence or gameplay certification',
    limitations: ['CFR may not reconstruct every method; no reflective external calls are ruled out',
        'The modern Fabric archive was remapped from intermediary using the cached official mapping toolchain before decompilation',
        'Recreated sources have new provenance; they are not asserted byte-identical to the deleted temporary decompilation directories']
}, null, 2) + '\n');
console.log('Official pins unchanged; both recreated official source inventories retain the inspected perfect timings and dormant extender.');
