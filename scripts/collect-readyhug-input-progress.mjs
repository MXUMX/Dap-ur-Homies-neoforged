import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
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
    if (value.storedPath && value.sha256 && hash(value.storedPath) !== value.sha256) throw new Error('Changed prior evidence');
    for (const item of Object.values(value)) checkRetained(item);
}
function xml(path, ids) {
    const expression = [`count(//testcase) = ${ids.length}`, 'count(//failure | //error | //skipped) = 0',
        ...ids.map(id => `count(//testcase[@name='${id}']) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${expression})`, path], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error(`Wrong native XML case set: ${path}`);
    return retain(path);
}
const output = 'dist/3.1.1-port.2';
const negative = json(`${output}/readyhug-watchdog-red.json`), diagnostic = json(`${output}/readyhug-return-fixture-red.json`);
const highfive = json(`${output}/highfive-input-progress.json`);
for (const item of [negative, diagnostic, highfive]) checkRetained(item);
if (!negative.expectedFailure || !diagnostic.auditExpectationError) throw new Error('Missing gameplay negative or fixture diagnostic');
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
    .map(name => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function).sort();
const all = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (all.length !== 346 || new Set(all).size !== 346 || qte.length !== 8 || !cases.includes('coopmoves_tests:readyhug_keepalive'))
    throw new Error('Unexpected server suite');
const pal = json('audit/pal-distributions.json').releases['26.2'];
const java = name => process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', name) : name;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path],
    { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const matrix = {};
for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', base = native ? 'build' : 'build/fabric/26.2', network = `${base}/packaged-audit`;
    const artifactPath = `${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.2+mc26.2.jar`, artifact = retain(artifactPath);
    const sha512 = hash(artifact.storedPath, 'sha512'), resultPath = `${network}/ReadyHugRecovery-result.json`, result = json(resultPath);
    if (result.minecraft !== '26.2' || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
        || result.clients !== 2 || JSON.stringify(result.phases) !== '[1,2,3,4,5]' || !result.boundReadiness || !result.rawCrouchPollShim
        || result.clocksSeeded !== false || result.sessionsSeeded !== false) throw new Error(`Wrong hug workflow result: ${loader}`);
    const names = native ? ['ReadyHugRecoveryHost', 'ReadyHugRecoveryGuest'] : ['ReadyHugRecovery-host', 'ReadyHugRecovery-guest'];
    const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
    for (const role of ['AuditHost', 'AuditGuest']) {
        const phases = [...host.matchAll(new RegExp(`\\[Ready Hug Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
        if (JSON.stringify(phases) !== '[-4,-1,1,2,3,4,5]') throw new Error(`Missing ordered hug phases: ${loader}/${role}`);
        for (const phase of [2, 3, 4, 5]) {
            const line = host.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`));
            const loop = phase === 2 || phase === 3;
            for (const marker of ['trackingLosses=0', `hugging=${loop}`, `movementBlocked=${loop}`, `firstPerson=${phase !== 5}`])
                if (!line.includes(marker)) throw new Error(`Missing ${marker}: ${loader}/${role}/${phase}`);
            if (loop && (!/state=HUGGING2?,/.test(line) || !/pal=\[(hugging, hugging2|hugging2, hugging)\]/.test(line)))
                throw new Error('Missing actual paired PAL loop');
            if (phase === 3 && (Number(line.match(/sustainedMs=(\d+)/)?.[1] ?? 0) < 6500
                || Number(line.match(/clientWatchdogTicks=(\d+)/)?.[1] ?? 100) >= 100)) throw new Error('Sustained hug did not outlive the watchdog');
            if (phase === 4 && !line.includes('state=GRAB_READY_IDLE, pose=GRAB_READY, pal=[grab_ready_idle, grab_ready_idle]'))
                throw new Error('Hug did not return to both ready animations');
            if (phase === 5 && !line.includes('state=NONE, pose=NONE, pal=[, ]')) throw new Error('Final R did not clear readiness');
        }
    }
    const installs = names.map((name, index) => {
        const modPath = `${network}/${name}/mods/${basename(artifactPath)}`, palPath = `${network}/${name}/mods/${pal.filename}`;
        if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512) throw new Error('Wrong native client installation');
        const path = `${network}/${name}.log`, log = readFileSync(path, 'utf8');
        if (!log.includes('[Packaged Audit] Origins verified') || !log.includes(`[Ready Hug Input] COMPLETE on ${index ? 'guest' : 'host'}`)
            || /AssertionError|#@!@# Game crashed!|Encountered an unexpected exception/.test(log)) throw new Error(`Failed native client: ${path}`);
        return { mod: retain(modPath), pal: retain(palPath), log: retain(path) };
    });
    if (!host.includes('[Ready Hug Input] PASS: actual R readiness, bound-Shift hold, sustained native hug')) throw new Error('Missing completed hug workflow');
    const beforePath = highfive.matrix[`${loader}-26.2`].artifact.storedPath, before = entries(beforePath), after = entries(artifact.storedPath);
    const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    if (!changed.length || changed.some(path => path !== 'com/cooptest/highfive/ReadyHugHandler.class'
        && !path.startsWith('com/cooptest/highfive/ReadyHugHandler$'))) throw new Error(`Unrelated production change: ${changed}`);
    const nested = Object.keys(before).filter(path => path.startsWith('com/cooptest/highfive/ReadyHugHandler$') && path.endsWith('.class'))
        .map(path => path.slice(0, -6).replaceAll('/', '.')).sort();
    const inspect = path => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, ...nested], { encoding: 'utf8' });
    if (!nested.length || inspect(beforePath) !== inspect(artifact.storedPath)) throw new Error('Hug protocol or nested state semantics changed');
    const serverBase = native ? network : `${base}/packaged-server-audit`, serverResultPath = `${serverBase}/${native ? 'server-result' : 'result'}.json`;
    const server = json(serverResultPath);
    if (server.artifactSha512 !== sha512 || server.palSha512 !== pal.sha512 || (server.requiredTests ?? server.enabledRequiredTests) !== 346
        || server.codecRoundTrips !== 176 || server.disabledRequiredTests !== 1 || server.qteIndependentRequiredTests !== 8)
        throw new Error('Installed server suite does not match the hug producer');
    const profiles = [['enabled', native ? 'GameTestServer' : 'enabled', all],
        ['disabled', native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', native ? 'QteIndependent' : 'qte-independent', qte]].map(([kind, name, ids]) => {
        const directory = `${serverBase}/${name}`, modPath = `${directory}/mods/${basename(artifactPath)}`, palPath = `${directory}/mods/${pal.filename}`;
        if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512) throw new Error('Wrong native server installation');
        const logPath = `${serverBase}/${name}.log`, log = readFileSync(logPath, 'utf8');
        if (!log.includes(`All ${ids.length} required tests passed`) || /AssertionError|Encountered an unexpected exception/.test(log)) throw new Error('Failed server profile');
        return { kind, mod: retain(modPath), pal: retain(palPath), log: retain(logPath), config: retain(`${directory}/config/coopmoves.json`),
            xml: xml(`${directory}/${native ? 'results.xml' : 'reports/results.xml'}`, ids) };
    });
    matrix[`${loader}-26.2`] = { artifact, sha512, result: retain(resultPath), installs, profiles, installedServerResult: retain(serverResultPath),
        changedEntriesSinceHighFiveCheckpoint: changed, unchangedNestedSemanticClassCount: nested.length };
}
writeFileSync(`${output}/readyhug-input-progress.json`, JSON.stringify({ checked: new Date().toISOString(), matrix,
    negative: retain(`${output}/readyhug-watchdog-red.json`), fixtureDiagnostic: retain(`${output}/readyhug-return-fixture-red.json`),
    scope: 'Both 26.2 loaders: natural R/Shift entry, sustained hug beyond watchdog, regeneration, two-stage cancellation and installed server suites',
    sourcesAtCollection: ['src/main/java/com/cooptest/highfive/ReadyHugHandler.java', 'src/gameTest/java/com/cooptest/gametest/ReadyHugInputAudit.java',
        'src/gameTest/java/com/cooptest/gametest/UpstreamFeatureTests.java', 'scripts/collect-readyhug-input-progress.mjs'].map(retain),
    candidatePublished: false, fullGameplayParityCertified: false,
    limitations: ['Bindings/raw crouch polls are driven programmatically, not physical OS events; initial arena and positions are prepared.',
        'The old native sustained-hug negative ran on NeoForge 26.2 only; the unchanged shared client watchdog also exists in the retained official source.',
        'Other four native workflows, early/held-Shift cancellation, repeated entry, damage/death/disconnect and stale packet overlaps remain separate work.',
        'This is not a new six-target full runtime, lifecycle or compatibility matrix; earlier fire/high-five reports apply to their own frozen producers.',
        'Raw evidence remains local; publication has not been approved.'] }, null, 2) + '\n');
console.log('Retained both sustained hug workflows, exact 346/176 installed suites and narrow production change scope');
