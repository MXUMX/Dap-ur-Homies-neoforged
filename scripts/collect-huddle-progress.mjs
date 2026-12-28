import { readFileSync, writeFileSync, existsSync, copyFileSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname, join } from 'node:path';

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
        throw new Error(`Changed retained evidence: ${value.storedPath}`);
    for (const item of Object.values(value)) checkRetained(item);
}
function log(path, markers) {
    const text = readFileSync(path, 'utf8');
    for (const marker of markers) if (!text.includes(marker)) throw new Error(`Missing ${marker}: ${path}`);
    if (['#@!@# Game crashed!', 'Encountered an unexpected exception', 'Description: Client shutdown'].some(marker => text.includes(marker)))
        throw new Error(`Failed process log: ${path}`);
    return retain(path);
}
const directory = 'dist/3.1.1-port.1';
const baselinePath = `${directory}/huddle-cancellation-baseline.json`, baseline = json(baselinePath);
const shutdownPath = `${directory}/huddle-timer-shutdown-red.json`, shutdown = json(shutdownPath);
const precedingPath = `${directory}/world-switch-complete-matrix.json`, preceding = json(precedingPath);
for (const report of [baseline, shutdown, preceding]) checkRetained(report);
if (!baseline.expectedFailure || !baseline.controlAndFailureSameArtifact || baseline.clocksSeeded !== false
    || !shutdown.expectedFailure || !preceding.newSixTargetFull132PhaseCandidateRerun || !preceding.newSixTargetLifecycleMatrix)
    throw new Error('Missing retained negative/control/lifecycle evidence');
const control = json(baseline.control.storedPath);
checkRetained(control);
if (control.artifactSha512 !== baseline.artifactSha512 || hash(baseline.artifact.storedPath, 'sha512') !== baseline.artifactSha512
    || hash(shutdown.artifact.storedPath, 'sha512') !== shutdown.artifactSha512)
    throw new Error('Incorrect negative/control producer identity');
if (!baseline.crashes.some(value => {
    const text = readFileSync(value.storedPath, 'utf8');
    return text.includes('Index 1 out of bounds for length 1') && text.includes('HuddleHandler.successHuddle');
}) || shutdown.crashes.length !== 2 || !shutdown.crashes.every(value => {
    const text = readFileSync(value.storedPath, 'utf8');
    return text.includes('Client shutdown from post-main') && text.includes('java.util.TimerThread');
})) throw new Error('Missing actual singleton/shutdown crash evidence');
const upstream = baseline.upstreamGuards.fabric12111;
if (!readFileSync(upstream.storedPath, 'utf8').includes('s.players.size() < 2')) throw new Error('Missing modern upstream guard');
const versions = process.argv.slice(2).filter(arg => !['--require-complete', '--require-servers'].includes(arg));
if (!versions.length) versions.push('26.3');
if (new Set(versions).size !== versions.length || versions.some(v => !['26.1.2', '26.2', '26.3'].includes(v)))
    throw new Error('Pass distinct versions: 26.1.2, 26.2, 26.3');
const pins = json('audit/pal-distributions.json').releases;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const executable = name => process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', name) : name;
const entries = path => JSON.parse(execFileSync(executable('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path],
    { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const cases = [...new Set(readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance')
    .filter(path => path.endsWith('.json')).map(path => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${path}`).function))].sort();
const all = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (all.length !== 328 || qte.length !== 8) throw new Error('Unexpected server suite');
function xml(path, ids) {
    const expression = [`count(//testcase) = ${ids.length}`, 'count(//failure | //error | //skipped) = 0',
        ...ids.map(id => `count(//testcase[@name='${id}']) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${expression})`, path], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error(`Incorrect exact XML: ${path}`);
    return retain(path);
}
const matrix = {};
for (const version of versions) for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', key = `${loader}-${version}`;
    const base = native ? version === '26.2' ? 'build' : `build/versions/${version}` : `build/fabric/${version}`;
    const artifactPath = `${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.1+mc${version}.jar`;
    const artifact = retain(artifactPath), sha512 = hash(artifact.storedPath, 'sha512');
    const previous = preceding.matrix[key], before = entries(previous.artifact.storedPath), after = entries(artifact.storedPath);
    const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    if (sha512 === previous.sha512 || !changed.length || changed.some(path => path !== 'com/cooptest/HuddleHandler.class'
        && !path.startsWith('com/cooptest/HuddleHandler$'))) throw new Error(`Unrelated production change: ${key}`);
    const unchangedProtocolClasses = Object.keys(before).filter(path => path.startsWith('com/cooptest/HuddleHandler$')
        && /(?:Payload|HuddleStage)\.class$/.test(path));
    const names = unchangedProtocolClasses.map(path => path.slice(0, -6).replaceAll('/', '.'));
    const inspectProtocol = file => execFileSync(executable('javap'), ['-p', '-c', '-s', '-constants', '-classpath', file, ...names],
        { encoding: 'utf8', maxBuffer: 4 * 1024 * 1024 });
    if (!names.length || unchangedProtocolClasses.some(path => !after[path])
        || inspectProtocol(previous.artifact.storedPath) !== inspectProtocol(artifact.storedPath))
        throw new Error(`Changed protocol behavior: ${key}`);
    const probes = {};
    for (const [label, cancellation] of [['HuddleCancellationTimersFixed', true], ['HuddleCompletionTimersFixed', false]]) {
        const network = `${base}/packaged-audit`, path = `${network}/${label}-result.json`, result = json(path);
        if (result.minecraft !== version || result.loader !== loader || result.artifactSha512 !== sha512
            || result.palSha512 !== pins[version].sha512 || result.cancellation !== cancellation
            || result.clocksSeeded !== false || result.nativeBoundGCharge !== true || result.domainShiftTapBreakInput !== true
            || JSON.stringify(result.phases) !== '[1,2,3]') throw new Error(`Incorrect current probe: ${key}/${label}`);
        const names = native ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
        const hostPath = `${network}/${names[0]}.log`, host = readFileSync(hostPath, 'utf8');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const actual = [...host.matchAll(new RegExp(`\\[Huddle Probe\\] Verified phase (\\d+) on ${role}:`, 'g'))].map(m => Number(m[1]));
            if (JSON.stringify(actual) !== '[1,2,3]') throw new Error(`Incorrect ordered phases: ${key}/${label}/${role}`);
        }
        const installations = names.map(name => {
            const mod = `${network}/${name}/mods/${basename(artifactPath)}`, pal = `${network}/${name}/mods/${pins[version].filename}`;
            if (hash(mod, 'sha512') !== sha512 || hash(pal, 'sha512') !== pins[version].sha512) throw new Error(`Wrong installation: ${key}/${name}`);
            return { mod: retain(mod), pal: retain(pal) };
        });
        probes[cancellation ? 'cancel' : 'complete'] = { result: retain(path), installations,
            host: log(hostPath, ['[Packaged Audit] Origins verified', '[Huddle Probe] COMPLETE on host',
                '[Huddle Probe] Native bound-G/default-age charge and registered Shift entry created the actual huddle',
                `[Huddle Probe] PASS: native huddle ${cancellation ? 'cancellation' : 'fill/break/reward control'}; clocks not seeded`,
                '[Huddle Probe] Delayed effects settled; live huddle effect timer threads=0']),
            guest: log(`${network}/${names[1]}.log`, ['[Packaged Audit] Origins verified', '[Huddle Probe] COMPLETE on guest']) };
    }
    let installedServer = { currentArtifactRerun: false };
    const serverBase = `${base}/${native ? 'packaged-audit' : 'packaged-server-audit'}`;
    const serverPath = `${serverBase}/${native ? 'server-result' : 'result'}.json`;
    if (existsSync(serverPath) && json(serverPath).artifactSha512 === sha512) {
        const result = json(serverPath), profiles = {};
        if (result.palSha512 !== pins[version].sha512 || !result.developmentMainAndPalRemoved || result.codecRoundTrips !== 175
            || (native ? result.requiredTests : result.enabledRequiredTests) !== 328 || result.modTests !== 327
            || result.disabledGates !== 15 || result.disabledRequiredTests !== 1 || result.qteIndependentRequiredTests !== 8)
            throw new Error(`Incorrect installed server summary: ${key}`);
        for (const [name, ids] of [[native ? 'GameTestServer' : 'enabled', all],
            [native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']], [native ? 'QteIndependent' : 'qte-independent', qte]]) {
            const mod = `${serverBase}/${name}/mods/${basename(artifactPath)}`, pal = `${serverBase}/${name}/mods/${pins[version].filename}`;
            if (hash(mod, 'sha512') !== sha512 || hash(pal, 'sha512') !== pins[version].sha512) throw new Error(`Wrong server installation: ${key}/${name}`);
            profiles[name] = { mod: retain(mod), pal: retain(pal),
                xml: xml(native ? `${serverBase}/${name}/results.xml` : `${serverBase}/${name}/reports/results.xml`, ids),
                log: log(`${serverBase}/${name}.log`, [`All ${ids.length} required tests passed`,
                    native ? '[Packaged Audit] Origins verified' : '[Fabric Server Audit] Dedicated-server origins and classpath verified',
                    ...(ids.includes('coopmoves_tests:packet_codecs') ? ['Packet codecs verified: 175'] : [])]) };
        }
        installedServer = { currentArtifactRerun: true, result: retain(serverPath), profiles };
    }
    if (hash(artifactPath, 'sha512') !== sha512) throw new Error(`Artifact changed during collection: ${key}`);
    matrix[key] = { artifact, sha512, precedingSha512: previous.sha512, changedProductionEntries: changed, unchangedProtocolClasses, probes, installedServer };
}
const complete = Object.keys(matrix).length === 6;
if (process.argv.includes('--require-complete') && !complete) throw new Error('Complete collection requires all six targets');
const completeServers = complete && Object.values(matrix).every(value => value.installedServer.currentArtifactRerun);
if (process.argv.includes('--require-servers') && !completeServers) throw new Error('Server collection requires all six current installed-server profiles');
const sources = ['src/main/java/com/cooptest/HuddleHandler.java', 'src/gameTest/java/com/cooptest/gametest/HuddleCancelAudit.java',
    'src/gameTest/java/com/cooptest/gametest/HandSpinAudit.java', 'src/gameTest/java/com/cooptest/gametest/NetworkVerification.java',
    'src/gameTest/java/com/cooptest/gametest/NeoForgeGameTestBootstrap.java',
    'fabric/src/gametest/java/com/cooptest/fabric/test/FabricNetworkVerification.java',
    'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-huddle-progress.mjs'];
const report = { checked: new Date().toISOString(), scope: 'Two-player huddle cancellation, completion, reward and delayed-effect shutdown',
    baseline: retain(baselinePath), shutdownNegative: retain(shutdownPath), precedingStrongOnlyMatrix: retain(precedingPath),
    upstreamGuard: upstream, sources: sources.map(retain), matrix, sixTargetFocusedMatrix: complete,
    freshSixTargetInstalledServerMatrix: completeServers, candidatePublished: false,
    fullGameplayParityCertified: false,
    limitations: ['Bound G charge uses the native mod callback; Shift, taps and break use registered domain payloads, not physical keyboard events.',
        'The original integrated-server singleton crash and later client shutdown watchdog are separate retained failures.',
        'Preceding full-runtime/lifecycle evidence applies to its frozen strong-only artifacts, not these changed huddle binaries. Current installed-server reruns are separately identified.',
        'Sources snapshot collection-time code. Retained negative reports capture earlier observed sources; early successful probes precede result-file deletion hardening.',
        'This two-player probe does not certify three-to-ten players, observers, full lifecycle travel, audio output or optional integrations.',
        'Raw paths and reports remain local; their publication has not been approved.'] };
writeFileSync(`${directory}/huddle-candidate-progress.json`, JSON.stringify(report, null, 2) + '\n');
console.log(`Retained ${Object.keys(matrix).length} huddle cancellation/completion profiles; full parity remains open`);
