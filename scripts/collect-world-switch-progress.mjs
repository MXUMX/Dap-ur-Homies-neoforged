import { readFileSync, writeFileSync, existsSync, readdirSync, copyFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname, join } from 'node:path';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error(`Changed retained evidence: ${storedPath}`);
    return { path, storedPath, sha256 };
}
function retained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && value.sha256 && hash(value.storedPath) !== value.sha256)
        throw new Error(`Baseline evidence changed: ${value.storedPath}`);
    for (const item of Object.values(value)) retained(item);
}
function log(path, markers) {
    const text = readFileSync(path, 'utf8');
    for (const marker of markers) if (!text.includes(marker)) throw new Error(`Missing ${marker}: ${path}`);
    return retain(path);
}
function phases(path, expected) {
    const text = readFileSync(path, 'utf8');
    for (const role of ['AuditHost', 'AuditGuest']) {
        const actual = [...text.matchAll(new RegExp(`\\[Network Audit\\] Verified step (\\d+) on ${role}:`, 'g'))].map(m => Number(m[1]));
        if (JSON.stringify(actual) !== JSON.stringify(expected)) throw new Error(`Wrong focused phase set: ${path}/${role}`);
    }
}
function xml(path, ids) {
    const query = [`count(//testcase) = ${ids.length}`, 'count(//failure | //error | //skipped) = 0',
        ...ids.map(id => `count(//testcase[@name='${id}']) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, path], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error(`Incorrect exact XML: ${path}`);
    return retain(path);
}

const output = 'dist/3.1.1-port.1';
const requireComplete = process.argv.includes('--require-complete');
const requestedVersions = process.argv.slice(2).filter(arg => arg !== '--require-complete');
const versions = requestedVersions.length ? requestedVersions : ['26.2'];
if (new Set(versions).size !== versions.length || versions.some(v => !['26.1.2', '26.2', '26.3'].includes(v)))
    throw new Error('Pass distinct Minecraft versions: 26.1.2, 26.2, 26.3');
const baselinePaths = ['world-switch-baseline.json', 'world-switch-fabric-baseline.json'].map(p => `${output}/${p}`);
const handoff = json('audit/dap-item-handoff.json'), manifest = json('release-manifest.json');
const palPins = json('audit/pal-distributions.json').releases;
for (const [index, path] of baselinePaths.entries()) {
    const report = json(path);
    if (!report.expectedFailure || report.statusClockSeeded !== false) throw new Error(`Incorrect baseline: ${path}`);
    retained(report);
    const pin = manifest.files.find(f => f.minecraft === '26.2' && f.loader === (index === 0 ? 'neoforge' : 'fabric'));
    if (report.artifactSha512 !== pin.sha512 || hash(report.artifact.storedPath, 'sha512') !== pin.sha512
        || report.installed.some(file => hash(file.storedPath, 'sha512') !== pin.sha512)) throw new Error(`Wrong published baseline binary: ${path}`);
}
const cases = [...new Set(readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance')
    .filter(p => p.endsWith('.json')).map(p => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${p}`).function))].sort();
const all = [...cases, 'minecraft:always_pass'], qte = cases.filter(p => p.startsWith('coopmoves_tests:qte_routing_'));
if (all.length !== 328 || qte.length !== 8) throw new Error('Unexpected current server suite');
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const executable = name => process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', name) : name;
const entries = path => JSON.parse(execFileSync(executable('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path],
    { maxBuffer: 20 * 1024 * 1024, encoding: 'utf8' }));
const matrix = {};
for (const version of versions) for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', key = `${loader}-${version}`;
    const base = native ? version === '26.2' ? 'build' : `build/versions/${version}` : `build/fabric/${version}`;
    const artifact = `${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.1+mc${version}.jar`;
    const artifactEvidence = retain(artifact), sha512 = hash(artifactEvidence.storedPath, 'sha512');
    const old = handoff.matrix[key], pin = manifest.files.find(f => f.loader === loader && f.minecraft === version);
    if (old.sha512 !== pin.sha512 || old.sha512 === sha512) throw new Error(`Incorrect published/candidate boundary: ${key}`);
    const before = entries(old.artifact.storedPath), after = entries(artifactEvidence.storedPath);
    const changed = Object.keys(before).filter(p => before[p] !== after[p]);
    if (JSON.stringify(Object.keys(before)) !== JSON.stringify(Object.keys(after)) || !changed.length
        || changed.some(p => p !== 'com/cooptest/StrongSlapHandler.class' && !p.startsWith('com/cooptest/StrongSlapHandler$')))
        throw new Error(`Unrelated production changes: ${key}`);
    const nestedInstructionsUnchanged = [];
    for (const path of changed.filter(p => p.includes('$'))) {
        const name = path.slice(0, -6).replaceAll('/', '.');
        const inspect = file => execFileSync(executable('javap'), ['-p', '-c', '-s', '-constants', '-classpath', file, name], { encoding: 'utf8' });
        if (inspect(old.artifact.storedPath) !== inspect(artifactEvidence.storedPath)) throw new Error(`Nested behavior changed: ${key}/${name}`);
        nestedInstructionsUnchanged.push(path);
    }
    const server = `${base}/${native ? 'packaged-audit' : 'packaged-server-audit'}`;
    const resultPath = `${server}/${native ? 'server-result' : 'result'}.json`, result = json(resultPath);
    if (result.artifactSha512 !== sha512 || result.palSha512 !== palPins[version].sha512 || !result.developmentMainAndPalRemoved
        || result.codecRoundTrips !== 175 || (native ? result.requiredTests : result.enabledRequiredTests) !== 328
        || result.modTests !== 327 || result.disabledGates !== 15 || result.disabledRequiredTests !== 1 || result.qteIndependentRequiredTests !== 8)
        throw new Error(`Missing current installed server profiles: ${key}`);
    const profiles = {};
    for (const [name, ids] of [[native ? 'GameTestServer' : 'enabled', all], [native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        [native ? 'QteIndependent' : 'qte-independent', qte]]) {
        const installed = `${server}/${name}/mods/${basename(artifact)}`, pal = `${server}/${name}/mods/${pin.pal}`;
        if (hash(installed, 'sha512') !== sha512 || hash(pal, 'sha512') !== result.palSha512) throw new Error(`Wrong installation: ${key}/${name}`);
        profiles[name] = { xml: xml(native ? `${server}/${name}/results.xml` : `${server}/${name}/reports/results.xml`, ids),
            log: log(`${server}/${name}.log`, [`All ${ids.length} required tests passed`,
                ...(ids.includes('coopmoves_tests:packet_codecs') ? ['Packet codecs verified: 175'] : []),
                native ? '[Packaged Audit] Origins verified' : '[Fabric Server Audit] Dedicated-server origins and classpath verified']),
            installed: retain(installed), pal: retain(pal) };
    }
    const network = `${base}/packaged-audit`, focused = {};
    let fullRuntime = { currentArtifactRerun: false };
    const runtimePath = `${network}/result.json`;
    if (existsSync(runtimePath) && json(runtimePath).artifactSha512 === sha512 && !json(runtimePath).handSpinTrace) {
        const runtime = json(runtimePath);
        if (!runtime.client || !runtime.network || !runtime.strongDisconnectRecovery || runtime.networkPhases !== 132
            || !runtime.developmentMainAndPalRemoved || runtime.palSha512 !== palPins[version].sha512)
            throw new Error(`Incorrect current full runtime result: ${key}`);
        const hostName = native ? 'NetworkHost' : 'network-host', guestName = native ? 'NetworkGuest' : 'network-guest';
        const clientName = native ? 'ClientVerification' : 'client';
        const host = `${network}/${hostName}.log`, guest = `${network}/${guestName}.log`, client = `${network}/${clientName}.log`;
        phases(host, Array.from({ length: 132 }, (_, i) => i + 1));
        const installations = {};
        for (const name of [hostName, guestName, clientName]) {
            const mod = `${network}/${name}/mods/${basename(artifact)}`, pal = `${network}/${name}/mods/${pin.pal}`;
            if (hash(mod, 'sha512') !== sha512 || hash(pal, 'sha512') !== palPins[version].sha512)
                throw new Error(`Incorrect full runtime installation: ${key}/${name}`);
            installations[name] = { mod: retain(mod), pal: retain(pal) };
        }
        fullRuntime = { currentArtifactRerun: true, phasesPerClient: 132, result: retain(runtimePath), installations,
            host: log(host, ['[Network Audit] COMPLETE on host', '[Packaged Audit] Origins verified',
                'Natural /slap arming, charge release, six bound G stages, hit recovery, neck resistance and golden apple audio restoration reached both clients',
                'Bound G weak/front/fish slaps, native inventory closure/camera/flash/entity and PAL/first-person recovery passed']),
            guest: log(guest, ['[Network Audit] COMPLETE on guest', '[Packaged Audit] Origins verified']),
            client: log(client, ['[Packaged Audit] Origins verified', '[Client Audit] Completed;', 'Creative inventory opened and rendered',
                'Wide/slim inherited clothing transforms verified', 'PAL handshake animation instance verified',
                'Slap-bury packets, movement freeze and native push-out suppression/recovery verified',
                'Actual disconnect restored every sound category and cleared movement/look/neck/flash state; player=null; level=null']) };
    }
    for (const kind of ['world-switch', 'strong-rejoin']) {
        const path = `${network}/${kind}-result.json`;
        if (!existsSync(path) || json(path).artifactSha512 !== sha512) { focused[kind] = { currentArtifactRerun: false }; continue; }
        const probe = json(path);
        if (probe.palSha512 !== palPins[version].sha512 || !probe.developmentMainAndPalRemoved) throw new Error(`Incorrect focused classpath/PAL: ${key}/${kind}`);
        const stem = native ? kind === 'world-switch' ? 'WorldSwitch' : 'StrongRejoin' : kind;
        const hostName = native ? `${stem}Host` : `${stem}-host`, guestName = native ? `${stem}Guest` : `${stem}-guest`;
        const host = `${network}/${hostName}.log`, guest = `${network}/${guestName}.log`;
        const initial = Array.from({ length: 11 }, (_, i) => i + 108);
        phases(host, [...initial, ...(kind === 'world-switch' ? [134, 133] : [121, 122, 123, 124])]);
        if (kind === 'world-switch' ? !probe.actualIntegratedServerStop || !probe.differentSave || !probe.earnedStatus || !probe.nativeGuestReconnect
            : probe.naturalStatusDurationMs !== 180000 || !probe.nativeReconnect || probe.enchantedCureStatusSeeded !== true)
            throw new Error(`Wrong lifecycle proof: ${key}/${kind}`);
        const markers = kind === 'world-switch' ? ['Actual former integrated server stopped', 'Host actually left first save; client state/audio restored',
            'Replacement native player joined; old unexpired status present=false',
            'PASS: naturally earned status did not cross actual server stop, different save and native guest reconnect']
            : ['New native ServerPlayer retained original neck expiry', 'Original 180000ms status expired without reseeding clocks',
                'Actual strong-slap guest reconnect, unchanged server deadline, full three-minute expiry and native enchanted cure passed'];
        const installed = [hostName, guestName].map(name => `${network}/${name}/mods/${basename(artifact)}`);
        const installedPal = [hostName, guestName].map(name => `${network}/${name}/mods/${pin.pal}`);
        for (const path of installed) if (hash(path, 'sha512') !== sha512) throw new Error(`Wrong focused installation: ${path}`);
        for (const path of installedPal) if (hash(path, 'sha512') !== palPins[version].sha512) throw new Error(`Wrong focused PAL installation: ${path}`);
        focused[kind] = { currentArtifactRerun: true, result: retain(path),
            host: log(host, ['[Network Audit] COMPLETE on host', '[Packaged Audit] Origins verified', ...markers]),
            guest: log(guest, ['[Network Audit] COMPLETE on guest', '[Packaged Audit] Origins verified', kind === 'world-switch'
                ? 'Guest actually disconnected with first server; state/audio restored' : 'Guest actually disconnected; native world absent; sound and controls restored']),
            installed: installed.map(retain), pal: installedPal.map(retain) };
    }
    if (version === '26.2' && Object.values(focused).some(p => !p.currentArtifactRerun)) throw new Error(`Missing 26.2 lifecycle controls: ${key}`);
    if (hash(artifact, 'sha512') !== sha512) throw new Error(`Artifact changed during evidence collection: ${key}; wait for packaging to finish`);
    matrix[key] = { artifact: artifactEvidence, sha512, changedProductionEntries: changed, nestedInstructionsUnchanged,
        installedServerResult: retain(resultPath), profiles, focused, fullRuntime };
}
const completeFullMatrix = Object.keys(matrix).length === 6 && Object.values(matrix).every(p => p.fullRuntime.currentArtifactRerun);
const completeLifecycleMatrix = Object.keys(matrix).length === 6
    && Object.values(matrix).every(p => Object.values(p.focused).every(f => f.currentArtifactRerun));
if (requireComplete && (!completeFullMatrix || !completeLifecycleMatrix))
    throw new Error('Complete collection requires all six current full-runtime, world-switch and long-reconnect profiles');
const sources = ['src/main/java/com/cooptest/StrongSlapHandler.java', 'src/gameTest/java/com/cooptest/gametest/StrongSlapWorldSwitchAudit.java',
    'src/gameTest/java/com/cooptest/gametest/StrongSlapRejoinNetworkAudit.java', 'src/gameTest/java/com/cooptest/gametest/StrongSlapWorkflowNetworkAudit.java',
    'src/gameTest/java/com/cooptest/gametest/NetworkVerification.java', 'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle',
    'src/gameTest/java/com/cooptest/gametest/HandSpinAudit.java',
    'src/gameTest/java/com/cooptest/gametest/HuddleCancelAudit.java', 'src/gameTest/java/com/cooptest/gametest/NeoForgeGameTestBootstrap.java',
    'fabric/src/gametest/java/com/cooptest/fabric/test/FabricNetworkVerification.java',
    'scripts/collect-world-switch-progress.mjs'];
const report = { checked: new Date().toISOString(), scope: 'Server-owned strong-slap neck status and actual different-world/same-server lifecycle controls',
    baselines: baselinePaths.map(retain), matrix, sources: sources.map(retain), candidatePublished: false,
    handSpinDiagnostics: ['world-switch-handspin-red.json', 'world-switch-handspin-trace-control.json']
        .map(p => `${output}/${p}`).filter(existsSync).map(retain),
    newSixTargetFull132PhaseCandidateRerun: completeFullMatrix, newSixTargetLifecycleMatrix: completeLifecycleMatrix,
    fullGameplayParityCertified: false,
    limitations: ['These are local candidate reports, not a new uploaded release or permission to upload machine paths.',
        'A focused result is current only where currentArtifactRerun is true. Older full client matrices remain tied to their published beta hashes.',
        'The untraced NeoForge 26.1.2 hand-spin failure remains unclassified; a later passing trace or full run is not proof of its cause or a gameplay fix.',
        'Sources record current collection/test code; retained diagnostic reports separately identify their earlier observed sources.',
        'The different save is a copy of an isolated fixture; arbitrary saves/seeds, third observers, overlaps and add-ons remain unverified.',
        'The earned first status uses native six-stage input and its complete 180000ms deadline. Only the second enchanted-apple cure status is seeded.'] };
writeFileSync(`${output}/world-switch-candidate-progress.json`, JSON.stringify(report, null, 2) + '\n');
console.log(`Retained current ${Object.keys(matrix).length}-profile installed-server evidence and exact available lifecycle controls; report stays local.`);
