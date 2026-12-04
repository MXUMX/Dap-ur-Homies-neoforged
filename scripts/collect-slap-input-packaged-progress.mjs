import { readFileSync, writeFileSync, readdirSync, existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname, join } from 'node:path';
import { collectStrongWorkflowEvidence } from './collect-strong-workflow-evidence.mjs';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const digest = (bytes, algorithm = 'sha256') => createHash(algorithm).update(bytes).digest('hex');
const walk = directory => readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory()
    ? walk(join(directory, entry.name)) : [join(directory, entry.name)]);
function preserve(path) {
    const bytes = readFileSync(path), sha256 = digest(bytes), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) writeFileSync(storedPath, bytes, { flag: 'wx' });
    if (digest(readFileSync(storedPath)) !== sha256) throw new Error(`Changed retained evidence: ${storedPath}`);
    return { path, storedPath, sha256, bytes: bytes.length };
}
function evidence(path, markers) {
    const text = readFileSync(path, 'utf8');
    for (const marker of markers) if (!text.includes(marker)) throw new Error(`Missing ${marker}: ${path}`);
    return preserve(path);
}
function xml(path, ids) {
    const query = [`count(//testcase) = ${ids.length}`, 'count(//failure | //error | //skipped) = 0',
        ...ids.map(id => `count(//testcase[@name='${id}']) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, path], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error(`Incorrect exact XML case set: ${path}`);
    return preserve(path);
}
if (process.argv.includes('--recheck')) {
    execFileSync(process.execPath, ['scripts/collect-slap-input-verification.mjs', '--recheck'], { stdio: 'inherit' });
    const report = json('audit/slap-input-packaged-progress.json'), visited = new Map();
    function recheck(value) {
        if (!value || typeof value !== 'object') return;
        if (value.storedPath && value.sha256) {
            if (!visited.has(value.storedPath)) {
                const bytes = readFileSync(value.storedPath), sha256 = digest(bytes);
                visited.set(value.storedPath, sha256);
                if (sha256 !== value.sha256) throw new Error(`Changed retained packaged evidence: ${value.storedPath}`);
                if (extname(value.storedPath) === '.json') recheck(JSON.parse(bytes));
            }
            if (visited.get(value.storedPath) !== value.sha256) throw new Error(`Inconsistent retained hash: ${value.storedPath}`);
        }
        for (const child of Object.values(value)) recheck(child);
    }
    recheck(report);
    if (report.sourceSha256 !== json('audit/slap-input-progress.json').sourceSha256 || report.fullGameplayParityCertified !== false
        || report.newSeparateReconnectMatrixRerun !== false || Object.keys(report.matrix).length !== report.requestedVersions.length * 2)
        throw new Error('Incorrect packaged report scope or changed source');
    console.log(`Read-only packaged recheck: ${Object.keys(report.matrix).length} current profiles; ${visited.size} retained objects; no new reconnect certification.`);
    process.exit(0);
}
const args = process.argv.slice(2);
if (args.length > 1 || args.some(arg => !/^--targets=(26\.1\.2|26\.2|26\.3)(,(26\.1\.2|26\.2|26\.3))*$/.test(arg)))
    throw new Error('Use --targets=26.1.2,26.2,26.3, or omit it for all targets');
const versions = args.length ? args[0].slice('--targets='.length).split(',') : ['26.1.2', '26.2', '26.3'];
if (new Set(versions).size !== versions.length) throw new Error('Duplicate target');
const inputPath = 'audit/slap-input-progress.json', input = json(inputPath), pins = json('audit/pal-distributions.json').releases;
const previous = json('audit/ordinary-slap-current-matrix.json');
const source = createHash('sha256');
for (const path of [...walk('src/main'), ...walk('src/versions'), ...walk('src/gameTest'), ...walk('src/verification'), ...walk('fabric/src'), ...walk('scripts'),
    'build.gradle', 'fabric/build.gradle', 'gradle.properties', 'settings.gradle', 'fabric/settings.gradle'].sort()) source.update(path + '\0').update(readFileSync(path)).update('\0');
const sourceSha256 = source.digest('hex');
if (input.sourceSha256 !== sourceSha256) throw new Error('Refresh focused input evidence for the current source before collecting packaged progress');
const cases = walk('src/gameTest/resources/data/coopmoves_tests/test_instance').map(path => `coopmoves_tests:${basename(path, '.json')}`).sort();
const qteCases = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (cases.length !== 320 || qteCases.length !== 8) throw new Error('Unexpected server test inventory');
const gates = ['enableGrab', 'enableSpin', 'enableGroundPound', 'enableHighFive', 'enableHighFiveHug', 'enableDap', 'enableDapHold',
    'enablePush', 'enableCatch', 'enableMarioJump', 'enableHeavenDap', 'enableFallDap', 'enableClap', 'enableKick', 'enableSlap'];
const matrix = {};
for (const version of versions) for (const loader of ['neoforge', 'fabric']) {
    const key = `${loader}-${version}`, native = loader === 'neoforge';
    const base = native ? version === '26.2' ? 'build' : `build/versions/${version}` : `build/fabric/${version}`;
    const directory = `${base}/packaged-audit`, resultPath = `${directory}/result.json`, result = json(resultPath);
    const sha512 = digest(readFileSync(result.artifact), 'sha512');
    if (result.minecraft !== version || sha512 !== input.matrix[key].sha512 || result.artifactSha512 !== sha512
        || result.palSha512 !== pins[version].sha512 || !result.client || !result.network || !result.developmentMainAndPalRemoved
        || !result.strongDisconnectRecovery || result.networkPhases !== 132) throw new Error(`Stale full packaged result: ${key}`);
    const serverDirectory = native ? directory : `${base}/packaged-server-audit`;
    const serverPath = `${serverDirectory}/${native ? 'server-result' : 'result'}.json`, server = json(serverPath);
    if (server.artifactSha512 !== sha512 || server.palSha512 !== pins[version].sha512
        || (native ? server.requiredTests : server.enabledRequiredTests) !== 321 || server.modTests !== 320
        || server.codecRoundTrips !== 175 || server.disabledGates !== 15 || server.disabledRequiredTests !== 1
        || server.qteIndependentRequiredTests !== 8 || !server.developmentMainAndPalRemoved
        || (!native && (!server.dedicatedServer || !server.exactXmlCaseSetsVerified))) throw new Error(`Incomplete installable server profiles: ${key}`);
    const installations = {}, serverEvidence = {};
    const origin = native ? '[Packaged Audit] Origins verified; main and PAL loaded from installable jars'
        : '[Fabric Server Audit] Dedicated-server origins and classpath verified';
    for (const [name, profile, ids] of [['enabled', native ? 'GameTestServer' : 'enabled', [...cases, 'minecraft:always_pass']],
        ['disabled', native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', native ? 'QteIndependent' : 'qte-independent', qteCases]]) {
        const root = `${serverDirectory}/${profile}`;
        serverEvidence[name] = { xml: xml(native ? `${root}/results.xml` : `${root}/reports/results.xml`, ids),
            log: evidence(`${serverDirectory}/${profile}.log`, [origin, `All ${ids.length} required tests passed`,
                ...(name === 'enabled' || name === 'disabled' ? ['Packet codecs verified: 175'] : [])]) };
        const serverLog = readFileSync(`${serverDirectory}/${profile}.log`, 'utf8');
        serverEvidence[name].testOnlyGlobalStorageDiagnosticsSkipped = serverLog.includes('[Audit Runtime] Skipped global storage diagnostics;');
        serverEvidence[name].testOnlyWorldLocalUsableSpaceObserved = serverLog.includes('[Audit Runtime] World-local usable bytes=');
        serverEvidence[name].aerialTimingTraceEnabled = serverLog.includes('[Aerial Timing Audit]');
        serverEvidence[name].measuredAerialStallNs = Number(/Native look-lock stall elapsedNs=(\d+)/.exec(serverLog)?.[1] ?? 0);
        if (name !== 'enabled') {
            const configPath = `${root}/config/coopmoves.json`, cfg = json(configPath);
            if (name === 'disabled' ? gates.some(gate => cfg[gate] !== false)
                : cfg.enableDap !== false || cfg.enableHighFive !== true || cfg.enableSlap !== true) throw new Error(`Incorrect startup configuration: ${key}/${profile}`);
            serverEvidence[name].config = preserve(configPath);
        }
        installations[profile] = { root };
    }
    const hostPath = `${directory}/${native ? 'NetworkHost' : 'network-host'}.log`;
    const guestPath = `${directory}/${native ? 'NetworkGuest' : 'network-guest'}.log`;
    const host = readFileSync(hostPath, 'utf8'), oldHost = readFileSync(previous.matrix[key].evidence.host.storedPath, 'utf8');
    for (const role of ['AuditHost', 'AuditGuest']) {
        const phases = text => [...text.matchAll(new RegExp(`\\[Network Audit\\] Verified step (\\d+) on ${role}: ([a-z0-9_]+);`, 'g'))]
            .map(match => [Number(match[1]), match[2]]);
        const current = phases(host), prior = phases(oldHost);
        if (prior.length !== 132 || current.length !== 132 || current.some((entry, i) => entry[0] !== i + 1)
            || JSON.stringify(current) !== JSON.stringify(prior)) throw new Error(`Incomplete/changed full socket phase set: ${key}/${role}`);
    }
    const clientPath = `${directory}/${native ? 'ClientVerification' : 'client'}.log`;
    const proof = { serverResult: preserve(serverPath), server: serverEvidence,
        result: preserve(resultPath), host: evidence(hostPath, ['[Packaged Audit] Origins verified', '[Network Audit] COMPLETE on host',
            'Bound G weak/front/fish slaps, native inventory closure/camera/flash/entity and PAL/first-person recovery passed',
            'Selected native hotbar fish while G remained held', 'Released bound G with native selected fish']),
        guest: evidence(guestPath, ['[Packaged Audit] Origins verified', '[Network Audit] COMPLETE on guest']),
        client: evidence(clientPath, ['[Packaged Audit] Origins verified', '[Client Audit] Completed;', 'Creative inventory opened and rendered',
            'Wide/slim inherited clothing transforms verified', 'PAL handshake animation instance verified',
            'Native/extracted camera direction invariant verified',
            'Malformed pose/animation/progress ignored through callbacks and fenced native transport',
            'Actual disconnect restored every sound category and cleared movement/look/neck/flash state; player=null; level=null']) };
    proof.runtimeOptions = Object.fromEntries(['client', 'host', 'guest'].map(name => {
        const text = readFileSync(proof[name].path, 'utf8');
        return [name, { testOnlyGlobalStorageDiagnosticsSkipped: text.includes('[Audit Runtime] Skipped global storage diagnostics;'),
            testOnlyWorldLocalUsableSpaceObserved: text.includes('[Audit Runtime] World-local usable bytes=') }];
    }));
    for (const profile of native ? ['ClientVerification', 'NetworkHost', 'NetworkGuest'] : ['client', 'network-host', 'network-guest'])
        installations[profile] = { root: `${directory}/${profile}` };
    for (const installation of Object.values(installations)) {
        const mod = `${installation.root}/mods/${basename(result.artifact)}`, pal = `${installation.root}/mods/${pins[version].filename}`;
        if (digest(readFileSync(mod), 'sha512') !== sha512 || digest(readFileSync(pal), 'sha512') !== pins[version].sha512)
            throw new Error(`Incorrect actual installed release: ${key}/${installation.root}`);
        installation.mod = preserve(mod); installation.pal = preserve(pal);
    }
    matrix[key] = { artifact: result.artifact, sha512, retainedArtifact: preserve(result.artifact),
        requiredTests: 321, modTests: 320, codecRoundTrips: 175, networkPhases: 132,
        disabledGates: 15, independentQteTests: 8, separateReconnectRerun: false, installations, evidence: proof };
}
const workflow = collectStrongWorkflowEvidence({ matrix, preserve, previous, expectUnchanged: false, rejoinCertified: false });
const output = 'audit/slap-input-packaged-progress.json';
const older = existsSync(output) ? json(output) : null;
const precedingSelectedProfileSnapshot = older && Object.keys(older.matrix).length < Object.keys(matrix).length
    ? preserve(output) : older?.precedingSelectedProfileSnapshot;
writeFileSync(output, JSON.stringify({ checked: new Date().toISOString(), sourceSha256,
    scope: 'Changed held-fish input JARs: explicitly selected full packaged server, client and 132-phase network reruns; no fresh separate reconnect certification',
    requestedVersions: versions, focusedEvidence: preserve(inputPath), previousFullCheckpoint: preserve('audit/ordinary-slap-current-matrix.json'),
    retainedFabricStartupWait: preserve('audit/slap-input-fabric-startup-wait.json'),
    aerialEpochVerification: preserve('audit/aerial-slap-epoch-verification.json'),
    precedingSelectedProfileSnapshot, visualSpotCheck: preserve('audit/slap-input-263-visual-spot-check.json'),
    matrix, workflow, newFullSixTarget132PhaseMatrixRerun: versions.length === 3, newSeparateReconnectMatrixRerun: false,
    fullGameplayParityCertified: false, historicalCollectorsReplayed: false,
    limitations: ['Only the explicitly requested profiles are included; a two-target report must not be described as a six-target packaged checkpoint.',
        'The separate earned three-minute status/reconnect scenario has not been rerun against these changed JARs.',
        'The first Fabric dedicated-server startup timed out inside vanilla getfsstat storage enumeration before gameplay. Its complete dump/logs are retained. Per-profile logs record the existing opt-in test-only storage workaround; no release code or system mount was changed.',
        'Held-item preconfirmation with an unready target and legacy non-fish item swaps remain source-review leads for dedicated registered-handler/native-input checks; these full scenarios do not certify those branches.',
        'Programmatic native keys and loopback clients are not physical-input, Prism, acoustic, cross-loader, third-observer, optional-addon or every-ability certification.'] }, null, 2) + '\n');
console.log(`Verified ${Object.keys(matrix).length} current installable profiles: 321 server tests, disabled/independent-QTE startup, client recovery and all 132 socket phases each; no separate reconnect claim.`);
