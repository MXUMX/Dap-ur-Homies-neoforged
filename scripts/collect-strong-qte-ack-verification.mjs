import { readFileSync, writeFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { extname, join, basename } from 'node:path';
import { collectStrongWorkflowEvidence } from './collect-strong-workflow-evidence.mjs';

const digest = (bytes, algorithm = 'sha256') => createHash(algorithm).update(bytes).digest('hex');
const json = path => JSON.parse(readFileSync(path, 'utf8'));
function preserve(path) {
    const bytes = readFileSync(path), sha256 = digest(bytes), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) writeFileSync(storedPath, bytes, { flag: 'wx' });
    if (digest(readFileSync(storedPath)) !== sha256) throw new Error(`Changed cache: ${storedPath}`);
    return { path, sha256, storedPath, bytes: bytes.length };
}
function recheck(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && value.sha256 && digest(readFileSync(value.storedPath)) !== value.sha256) throw new Error('Changed retained evidence');
    for (const child of Object.values(value)) recheck(child);
}
function evidence(path, markers) {
    const text = readFileSync(path, 'utf8');
    for (const marker of markers) if (!text.includes(marker)) throw new Error(`Missing ${marker}: ${path}`);
    return text;
}
function state(text) {
    const result = Object.fromEntries([...text.matchAll(/(\w+)=([^,\]]+)/g)].map(([, name, value]) => [name,
        value === 'true' ? true : value === 'false' ? false : /^-?\d+$/.test(value) ? Number(value) : value]));
    if (!Number.isSafeInteger(result.now) || !Number.isSafeInteger(result.stage)) throw new Error('Invalid native state record');
    return result;
}
function callbacks(text) {
    return text.split(/\r?\n/).filter(line => line.includes('[Strong QTE Trace] Input callback=')).map(line => {
        const match = /before=State\[(.*?)\]; after=State\[(.*?)\]/.exec(line);
        if (!match) throw new Error('Missing callback states');
        return { index: Number(/Input callback=(\d+)/.exec(line)[1]), before: state(match[1]), after: state(match[2]) };
    });
}
const previousPath = 'audit/ordinary-slap-current-matrix.json', previous = json(previousPath);
const pins = json('audit/pal-distributions.json').releases;
const redPath = 'audit/strong-qte-ack-baseline.json', red = json(redPath); recheck(red);
const redText = evidence(red.host.storedPath, ['Native input consumed stage=2',
    'Stalling AFTER native accepted stage=2; ms=350', 'Native server session [stage=3; open=true]',
    'Natural strong QTE rejected bound G; expectedStage=2; currentStage=3; open=true; age=-']);
const oldAccepted = callbacks(redText).find(({ before, after }) => before.stage === 2 && !before.pressed && after.pressed);
if (!oldAccepted || oldAccepted.after.now < oldAccepted.before.greenStart || oldAccepted.after.now > oldAccepted.before.greenEnd
    || digest(readFileSync(red.artifact.storedPath), 'sha512') !== previous.matrix['neoforge-26.2'].sha512
    || !red.testHarnessFalseRejectionEstablished || red.gameplayDefectEstablished)
    throw new Error('Incorrect false-rejection baseline');
const resetLine = redText.split(/\r?\n/).find(line => line.includes('Before audit acknowledgement; lastConsumedStage=2;')
    && line.includes('pressed=false, type=1, stage=3'));
if (!resetLine || redText.indexOf('Native input consumed stage=2') >= redText.indexOf('Native server session [stage=3; open=true]')
    || redText.indexOf('Native server session [stage=3; open=true]') >= redText.indexOf(resetLine)) throw new Error('Incorrect native acceptance/reset order');

const missPath = 'audit/strong-qte-miss-control.json', miss = json(missPath); recheck(miss);
const missedText = evidence(miss.host.storedPath, ['Stalling BEFORE native stage=2 input; ms=500',
    'Natural strong QTE rejected bound G; expectedStage=2; currentStage=2; open=false;']);
const late = callbacks(missedText).find(({ before, after }) => before.stage === 2 && before.open && !after.pressed && !after.open);
if (!late || late.after.now <= late.before.greenEnd || missedText.includes('Native input consumed stage=2')
    || digest(readFileSync(miss.artifact.storedPath), 'sha512') !== previous.matrix['neoforge-26.2'].sha512)
    throw new Error('Corrected audit did not reject genuine late input');

const phases = Array.from({ length: 13 }, (_, i) => i + 108);
const matrix = {}, quiet = {}, checks = {};
function collect(key, label, tracing) {
    const [loader, version] = key.split('-'), native = loader === 'neoforge';
    const base = native ? version === '26.2' ? 'build' : `build/versions/${version}` : `build/fabric/${version}`;
    const directory = `${base}/packaged-audit`, resultPath = `${directory}/${label}-result.json`, result = json(resultPath);
    if (result.minecraft !== version || result.loader !== loader || result.artifactSha512 !== previous.matrix[key].sha512
        || result.palSha512 !== pins[version].sha512 || result.trace !== tracing || !result.localStorageProbe
        || !result.developmentMainAndPalRemoved || Number(result.acceptedStallMs) !== (tracing ? 350 : 0)
        || Number(result.beforeStallMs) !== 0 || JSON.stringify(result.phases) !== JSON.stringify(phases))
        throw new Error(`Incorrect focused result: ${key}/${label}`);
    if (digest(readFileSync(result.artifact), 'sha512') !== result.artifactSha512) throw new Error(`Changed release: ${key}`);
    const installations = {};
    for (const role of ['Host', 'Guest']) {
        const mod = `${directory}/${label}${role}/mods/${basename(result.artifact)}`, pal = `${directory}/${label}${role}/mods/${pins[version].filename}`;
        if (digest(readFileSync(mod), 'sha512') !== result.artifactSha512 || digest(readFileSync(pal), 'sha512') !== pins[version].sha512)
            throw new Error(`Changed actual installation: ${key}/${role}`);
        installations[role] = { mod: preserve(mod), pal: preserve(pal) };
    }
    const entryNames = execFileSync('unzip', ['-Z1', result.artifact], { encoding: 'utf8' }).split('\n');
    if (entryNames.some(name => name.startsWith('com/cooptest/gametest/') || name === 'coopmoves.tests.storage.mixins.json'))
        throw new Error(`Audit code leaked into release: ${key}`);
    const hostPath = `${directory}/${label}Host.log`, guestPath = `${directory}/${label}Guest.log`;
    const host = evidence(hostPath, ['[Packaged Audit] Origins verified', '[Network Audit] COMPLETE on host',
        'PASS: focused natural six-stage strong-slap workflow', '[Audit Runtime] Skipped global storage diagnostics;', '[Audit Runtime] World-local usable bytes=']);
    evidence(guestPath, ['[Packaged Audit] Origins verified', '[Network Audit] COMPLETE on guest']);
    const actualPhases = [...host.matchAll(/\[Network Audit\] Verified step (\d+) on AuditHost:/g)].map(match => Number(match[1]));
    if (JSON.stringify(actualPhases) !== JSON.stringify(phases)) throw new Error(`Not the exact focused phase set: ${key}`);
    let callbackOrder;
    if (tracing) {
        const consumed = callbacks(host).filter(({ before, after }) => !before.pressed && after.pressed);
        if (consumed.length !== 6 || consumed.some(({ before, after }, i) => before.stage !== i || after.stage !== i
            || !before.open || before.wasKey || !after.wasKey || after.open || after.now < before.greenStart || after.now > before.greenEnd
            || after.greenStart !== before.greenStart || after.greenEnd !== before.greenEnd)
            || new Set(consumed.map(({ before }) => before.greenStart)).size !== 6) throw new Error(`Missing six actual native consumptions: ${key}`);
        evidence(hostPath, ['Stalling AFTER native accepted stage=2; ms=350', 'Native server session [stage=3; open=true]',
            'Accepted bound G stage=3']);
        const order = /Network audit index=(\d+); wrapped=2/.exec(host);
        const indices = new Set(consumed.map(item => item.index));
        const ack = host.split(/\r?\n/).find(line => line.includes('Before audit acknowledgement; lastConsumedStage=2;'));
        if (!order || indices.size !== 1 || !ack) throw new Error(`Missing callback-order evidence: ${key}`);
        const auditIndex = Number(order[1]), inputIndex = consumed[0].index, beforeInput = auditIndex < inputIndex;
        const ackState = state(ack.slice(ack.indexOf('state=State[') + 'state=State['.length));
        // A later audit callback sees the same tick's acceptance; an earlier one can see the next window instead.
        if (auditIndex === inputIndex || (beforeInput ? ackState.stage !== 3 || ackState.pressed : ackState.stage !== 2 || !ackState.pressed))
            throw new Error(`Unexpected post-stall acknowledgement for callback order: ${key}`);
        callbackOrder = { auditIndex, inputIndex, auditBeforeInput: beforeInput,
            nextWindowResetBeforeAcknowledgement: beforeInput, acknowledgementState: ackState };
    } else if (host.includes('[Strong QTE Trace]')) throw new Error('Quiet control still enabled timing diagnostics');
    checks[`${key}/${label}`] = { productionJarUnchanged: true, phases, nativeConsumptionTracing: tracing,
        postAcceptedStallMs: tracing ? 350 : 0, beforeInputStallMs: 0, localStorageProbeOptIn: true,
        releaseContainsAuditCode: false, callbackOrder, result: preserve(resultPath), installations };
    return { artifact: result.artifact, sha512: result.artifactSha512, evidence: { host: preserve(hostPath), guest: preserve(guestPath) } };
}
for (const key of Object.keys(previous.matrix)) matrix[key] = collect(key, 'StrongTimingStallFixed', true);
for (const loader of ['neoforge', 'fabric']) quiet[`${loader}-26.2`] = collect(`${loader}-26.2`, 'StrongTimingQuiet', false);
const orders = new Set(Object.values(checks).filter(check => check.callbackOrder).map(check => check.callbackOrder.auditBeforeInput));
if (orders.size !== 2) throw new Error('Both natural callback-order cases were not exercised');
const workflow = collectStrongWorkflowEvidence({ matrix, preserve, previous, expectUnchanged: true, rejoinCertified: false });
const quietWorkflow = collectStrongWorkflowEvidence({ matrix: quiet, preserve, previous, expectUnchanged: true, rejoinCertified: false });
const walk = directory => readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory()
    ? walk(join(directory, entry.name)) : [join(directory, entry.name)]);
const cases = walk('src/gameTest/resources/data/coopmoves_tests/test_instance').map(path => `coopmoves_tests:${basename(path, '.json')}`);
const fabricDevelopment = {};
for (const version of ['26.1.2', '26.2', '26.3']) {
    const base = `build/fabric/${version}/run/server-gametest`, xml = `${base}/reports/server-results.xml`, log = `${base}/logs/latest.log`;
    const query = ['count(//testcase) = 300', 'count(//failure | //error | //skipped) = 0',
        ...[...cases, 'minecraft:always_pass'].map(id => `count(//testcase[@name='${id}']) = 1`)].join(' and ');
    if (cases.length !== 299 || execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, xml], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error(`Incorrect fresh Fabric development suite: ${version}`);
    evidence(log, ['All 300 required tests passed', '[Audit Runtime] World-local usable bytes=']);
    fabricDevelopment[version] = { tests: 300, exactXmlCasesVerified: true, xml: preserve(xml), log: preserve(log), installableServer: false };
}
const diagnostics = {};
for (const path of ['audit/strong-qte-startup-wait.json', 'audit/strong-qte-storage-suite-red.json', 'audit/ordinary-slap-rejoin-qte-red.json']) {
    recheck(json(path)); diagnostics[path] = preserve(path);
}
const source = createHash('sha256');
for (const path of [...walk('src/main'), ...walk('src/versions'), ...walk('src/gameTest'), ...walk('src/verification'), ...walk('fabric/src'), ...walk('scripts'),
    'build.gradle', 'fabric/build.gradle', 'gradle.properties', 'settings.gradle', 'fabric/settings.gradle'].sort()) source.update(path + '\0').update(readFileSync(path)).update('\0');
writeFileSync('audit/strong-qte-ack-verification.json', JSON.stringify({ checked: new Date().toISOString(),
    scope: 'Test-only window-specific input acknowledgement: six unchanged installable mods, focused 13-phase natural strong workflows with a 350ms post-acceptance stall; two quiet controls and fresh Fabric development server suites',
    sourceSha256: source.digest('hex'), priorPackagedCheckpoint: preserve(previousPath),
    baseline: preserve(redPath), missedInputControl: preserve(missPath), diagnostics, matrix, quiet, checks, workflow, quietWorkflow, fabricDevelopment,
    observer: preserve('src/gameTest/java/com/cooptest/gametest/StrongQteTimingAudit.java'),
    fixture: preserve('src/gameTest/java/com/cooptest/gametest/StrongSlapWorkflowNetworkAudit.java'),
    fullGameplayParityCertified: false, newFull132PhaseMatrixRerun: false,
    limitations: ['This fixes a reproduced false-rejection path in the audit, not a production QTE mechanic. The earlier uninstrumented Fabric failure is consistent with, not directly traced to, that path.',
        'All six production mod JAR hashes are unchanged from the preceding complete packaged checkpoint. These focused probes are not a new full 132-phase/reconnect matrix.',
        'The test runtime bypasses global storage diagnostics and queries real world-local usable bytes to avoid a host OS getfsstat wait. No mounts or release code are changed; ordinary Prism startup is not certified by these probes.',
        'The storage-stalled Fabric suite failure remains a retained diagnostic. A subsequent passing suite is not a demonstrated PerfectDap gameplay fix.',
        'No physical keyboard, acoustic, optional add-on, cross-loader or broader feature/lifecycle coverage is established by this test-only follow-up.'] }, null, 2) + '\n');
console.log('Rechecked six unchanged packaged mods: 13 focused phases each with post-acceptance stall; two quiet controls; genuine missed input still rejected.');
