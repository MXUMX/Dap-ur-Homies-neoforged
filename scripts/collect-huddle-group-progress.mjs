import { readFileSync, writeFileSync, copyFileSync, existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename, extname } from 'node:path';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error(`Changed evidence: ${storedPath}`);
    return { path, storedPath, sha256 };
}
function checkRetained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && value.sha256 && hash(value.storedPath) !== value.sha256)
        throw new Error(`Changed preceding evidence: ${value.storedPath}`);
    for (const item of Object.values(value)) checkRetained(item);
}
function log(path, markers) {
    const text = readFileSync(path, 'utf8');
    for (const marker of markers) if (!text.includes(marker)) throw new Error(`Missing ${marker}: ${path}`);
    if (['#@!@# Game crashed!', 'Encountered an unexpected exception', 'Description: Client shutdown'].some(marker => text.includes(marker)))
        throw new Error(`Failed process: ${path}`);
    return retain(path);
}
const output = 'dist/3.1.1-port.1';
const precedingPath = `${output}/huddle-two-player-matrix.json`, preceding = json(precedingPath);
checkRetained(preceding);
if (!preceding.sixTargetFocusedMatrix || !preceding.freshSixTargetInstalledServerMatrix || preceding.fullGameplayParityCertified)
    throw new Error('Missing exact preceding two-player/server checkpoint');
const versions = process.argv.slice(2).filter(arg => arg !== '--require-complete');
if (!versions.length) versions.push('26.3');
if (new Set(versions).size !== versions.length || versions.some(version => !['26.1.2', '26.2', '26.3'].includes(version)))
    throw new Error('Pass distinct versions: 26.1.2, 26.2, 26.3');
const pins = json('audit/pal-distributions.json').releases, matrix = {};
for (const version of versions) for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', key = `${loader}-${version}`;
    const base = native ? version === '26.2' ? 'build' : `build/versions/${version}` : `build/fabric/${version}`;
    const artifactPath = `${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.1+mc${version}.jar`;
    const artifact = retain(artifactPath), sha512 = hash(artifact.storedPath, 'sha512');
    if (sha512 !== preceding.matrix[key].sha512) throw new Error(`Production artifact changed since the two-player/server checkpoint: ${key}`);
    const scenarios = {};
    for (const [mode, label] of [['none', 'HuddleGroupControl'], ['founder', 'HuddleGroupFounder'], ['joiner', 'HuddleGroupJoiner']]) {
        const network = `${base}/packaged-audit`, path = `${network}/${label}-result.json`, result = json(path);
        if (result.minecraft !== version || result.loader !== loader || result.artifactSha512 !== sha512
            || result.palSha512 !== pins[version].sha512 || result.cancellation !== mode || result.clients !== 3
            || JSON.stringify(result.phases) !== '[1,2,3,4,5,6,7]' || result.nativeBoundGCharge !== true
            || result.domainShiftHoldTapBreakInput !== true || result.clocksSeeded !== false || result.membershipsSeeded !== false || result.trace)
            throw new Error(`Incorrect current group result: ${key}/${mode}`);
        const names = native ? [`${label}Host`, `${label}Guest`, `${label}Third`] : [`${label}-host`, `${label}-guest`, `${label}-third`];
        const hostPath = `${network}/${names[0]}.log`, hostText = readFileSync(hostPath, 'utf8');
        const cancellation = [...hostText.matchAll(/\[Huddle Group\] Cancelling actual (founder|joiner): (AuditHost|AuditGuest|AuditThird)/g)];
        if (mode === 'none' ? cancellation.length !== 0 : cancellation.length !== 1 || cancellation[0][1] !== mode
            || (mode === 'joiner' ? cancellation[0][2] !== 'AuditThird' : cancellation[0][2] === 'AuditThird'))
            throw new Error(`Wrong actual cancellation role: ${key}/${mode}`);
        for (const role of ['AuditHost', 'AuditGuest', 'AuditThird']) {
            const phases = [...hostText.matchAll(new RegExp(`\\[Huddle Group\\] Verified phase (\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(phases) !== '[1,2,3,4,5,6,7]') throw new Error(`Wrong ordered group phases: ${key}/${mode}/${role}`);
        }
        const installations = names.map(name => {
            const mod = `${network}/${name}/mods/${basename(artifactPath)}`, pal = `${network}/${name}/mods/${pins[version].filename}`;
            if (hash(mod, 'sha512') !== sha512 || hash(pal, 'sha512') !== pins[version].sha512)
                throw new Error(`Wrong actual group installation: ${key}/${name}`);
            const options = `${network}/${name}/options.txt`;
            if (result.renderFpsCap === 60 && !readFileSync(options, 'utf8').split('\n').includes('maxFps:60'))
                throw new Error(`Actual render cap differs from summary: ${key}/${name}`);
            const capturePath = `${network}/${name}/screenshots/huddle_group_qte.png`;
            if (result.capture) log(`${network}/${name}.log`, ['[Huddle Group] Captured three-player HUD']);
            return { mod: retain(mod), pal: retain(pal), options: retain(options),
                ...(result.capture ? { hud: retain(capturePath) } : {}) };
        });
        scenarios[mode] = { result: retain(path), installations,
            host: log(hostPath, ['[Packaged Audit] Origins verified', '[Huddle Group] COMPLETE on AuditHost',
                '[Huddle Group] Two native founders entered; third client observed them; registered hold-open admits a joiner',
                '[Huddle Group] Third socket player joined the existing actual session without seeding clocks/membership',
                `[Huddle Group] Membership and native HUD now reflect ${mode === 'none' ? 3 : 2} survivors; no clocks seeded`,
                '[Huddle Group] Only final participants received two XP levels; no huddle effect timers remain',
                '[Huddle Group] Actual group break accepted; regeneration III, speed III, strength II and resistance I granted only to final participants',
                `[Huddle Group] PASS: three native clients; cancel=${mode}; seven phases; clocks/memberships not seeded`]),
            guest: log(`${network}/${names[1]}.log`, ['[Packaged Audit] Origins verified', '[Huddle Group] COMPLETE on AuditGuest']),
            third: log(`${network}/${names[2]}.log`, ['[Packaged Audit] Origins verified', '[Huddle Group] COMPLETE on AuditThird']) };
    }
    if (hash(artifactPath, 'sha512') !== sha512) throw new Error(`Artifact changed during collection: ${key}`);
    matrix[key] = { artifact, sha512, productionByteIdenticalToTwoPlayerCheckpoint: true, scenarios };
}
const complete = Object.keys(matrix).length === 6;
if (process.argv.includes('--require-complete') && !complete) throw new Error('Complete group collection requires all six targets');
const sources = ['build.gradle', 'src/gameTest/java/com/cooptest/gametest/HuddleGroupAudit.java',
    'src/gameTest/java/com/cooptest/gametest/NeoForgeGameTestBootstrap.java',
    'fabric/src/gametest/java/com/cooptest/fabric/test/FabricNetworkVerification.java',
    'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-huddle-group-progress.mjs'];
const report = { checked: new Date().toISOString(), scope: 'Three actual clients: native huddle entry/join, founder and joiner cancellation, accepted breaks, XP/buffs and settled recovery',
    precedingTwoPlayerMatrix: retain(precedingPath), initialWeakerControls: retain(`${output}/huddle-group-initial-controls.json`),
    matrix, sourcesAtCollection: sources.map(retain), completeSixTargetThreePlayerMatrix: complete, candidatePublished: false,
    breakDiagnostics: ['huddle-group-break-red.json', 'huddle-group-break-fabric-red.json', 'huddle-group-break-trace-control.json',
        'huddle-group-break-fabric-trace-control.json']
        .map(path => `${output}/${path}`).filter(existsSync).map(retain),
    fullGameplayParityCertified: false,
    limitations: ['G charge uses the bound mod callback; Shift/hold-open/tap/break use registered domain packets, not physical keyboard events.',
        'This is three real clients, not four-to-ten players, both founder ordinals, all free-look/observer cases or audio certification.',
        'The third client observes founders before joining; this is not a separate uninvolved observer throughout the final interaction.',
        'Production bytes are identical to the exact preceding two-player/server checkpoint. Its full 132-phase/lifecycle rerun is still separately required.',
        'Initial controls precede direct breakDone/buff assertions; only scenarios with the stronger markers are accepted here.',
        'NeoForge 26.1.2 founder and Fabric 26.2 joiner break failures remain unclassified; later passing controls do not prove their cause or a gameplay fix.',
        'Source snapshots describe collection-time code. Earlier observations and their source snapshots are separately retained in diagnostic reports.',
        'Raw paths/logs remain local; publication has not been approved.'] };
writeFileSync(`${output}/huddle-group-progress.json`, JSON.stringify(report, null, 2) + '\n');
console.log(`Retained ${Object.keys(matrix).length} three-client profiles with all three group scenarios; full parity remains open`);
