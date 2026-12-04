import { readFileSync, writeFileSync, readdirSync, existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname } from 'node:path';

const digest = (bytes, algorithm = 'sha256') => createHash(algorithm).update(bytes).digest('hex');
const json = path => JSON.parse(readFileSync(path, 'utf8'));
function preserve(path) {
    const bytes = readFileSync(path), sha256 = digest(bytes), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) writeFileSync(storedPath, bytes, { flag: 'wx' });
    if (digest(readFileSync(storedPath)) !== sha256) throw new Error(`Changed retained evidence: ${storedPath}`);
    return { path, storedPath, sha256, bytes: bytes.length };
}
function recheck(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && value.sha256 && digest(readFileSync(value.storedPath)) !== value.sha256) throw new Error('Changed timing diagnostic');
    for (const child of Object.values(value)) recheck(child);
}
function requireText(path, markers) {
    const text = readFileSync(path, 'utf8');
    for (const marker of markers) if (!text.includes(marker)) throw new Error(`Missing ${marker}: ${path}`);
    return text;
}
function xml(path, ids, failures = []) {
    const query = [`count(//testcase) = ${ids.length}`, `count(//failure) = ${failures.length}`, 'count(//error | //skipped) = 0',
        ...ids.map(id => `count(//testcase[@name='${id}']) = 1`), ...failures.map(id => `count(//testcase[@name='${id}']/failure) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, path], { encoding: 'utf8' }).trim() !== 'true') throw new Error(`Incorrect exact XML: ${path}`);
    return preserve(path);
}
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
    .map(name => `coopmoves_tests:${basename(name, '.json')}`).sort();
if (cases.length !== 320) throw new Error('Unexpected current test inventory');
const enabled = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
const inputPath = 'audit/slap-input-progress.json', input = json(inputPath);
const diagnostics = {};
for (const path of ['audit/aerial-slap-epoch-baseline.json', 'audit/aerial-slap-no-stall-control.json',
    'audit/aerial-slap-early-release-control.json', 'audit/aerial-slap-first-fixed-probe.json',
    'audit/slap-input-aerial-timer-red.json', 'audit/slap-input-fabric-startup-wait.json']) {
    recheck(json(path)); diagnostics[path] = preserve(path);
}
const red = json('audit/aerial-slap-epoch-baseline.json'), control = json('audit/aerial-slap-early-release-control.json');
const redText = requireText(red.log.storedPath, ['Before original completion assertion;', 'locked=1; released=0;', 'remainingNs=']);
if (!red.testHarnessFalseEarlyAssertionEstablished || red.deadlineRemainingNs <= 0 || red.gameplayDefectEstablished
    || red.artifactSha512 !== input.matrix['fabric-26.2'].sha512) throw new Error('Invalid old-epoch false assertion');
xml(red.xml.storedPath, enabled, ['coopmoves_tests:ordinary_slap_aerial_complete']);
const earlyText = requireText(control.log.storedPath, ['Deliberate early post-impact cleanup control',
    'Aerial look release arrived before its three-second native hold:']);
const earlyHold = Number(/observedHoldNs=(\d+)/.exec(earlyText)?.[1]);
if (!(earlyHold > 0 && earlyHold < 3_000_000_000) || !control.expectedEarlyReleaseFailure || control.unrelatedFailureCauseEstablished)
    throw new Error('Corrected oracle did not reject premature release');
xml(control.xml.storedPath, enabled, ['coopmoves_tests:ordinary_slap_aerial_complete', 'coopmoves_tests:flair_window_partner_handoff']);

const neoBase = 'build/packaged-audit', neoLogPath = `${neoBase}/GameTestServer.log`;
const neoLog = requireText(neoLogPath, ['All 321 required tests passed', 'Origins verified; main and PAL loaded from installable jars',
    'Native look-lock stall elapsedNs=', 'Before impact-aligned completion assertion;']);
const actualStallNs = Number(/Native look-lock stall elapsedNs=(\d+)/.exec(neoLog)?.[1]);
const holdNs = Number(/observedHoldNs=(\d+)/.exec(neoLog)?.[1]);
if (!(actualStallNs >= 500_000_000 && holdNs >= actualStallNs + 3_000_000_000)) throw new Error('Missing measured full-duration stall/hold');
const neo = input.matrix['neoforge-26.2'], installedNeo = `${neoBase}/GameTestServer/mods/${basename(neo.artifact)}`;
if (digest(readFileSync(installedNeo), 'sha512') !== neo.sha512) throw new Error('Changed forced-probe installable mod');
const measuredNeo = { productionModSha512: neo.sha512, installedArtifact: preserve(installedNeo), log: preserve(neoLogPath),
    xml: xml(`${neoBase}/GameTestServer/results.xml`, enabled), requestedStallMs: 500, actualStallNs, observedHoldNs: holdNs,
    productionTimerChanged: false };
const quietDevelopment = {};
for (const [key, entry] of Object.entries(input.matrix)) {
    const native = key.startsWith('neoforge-'), version = key.split('-')[1];
    const base = native ? version === '26.2' ? 'build' : `build/versions/${version}` : `build/fabric/${version}`;
    const log = native ? `${base}/reports/ordinary-slap-server.log` : `${base}/run/server-gametest/logs/latest.log`;
    const report = native ? `${base}/reports/ordinary-slap-server.xml` : `${base}/run/server-gametest/reports/server-results.xml`;
    const text = requireText(log, ['All 321 required tests passed', '[Ordinary Slap Audit] aerial_complete passed']);
    if (text.includes('[Aerial Timing Audit]') || digest(readFileSync(report)) !== entry.development.xml.sha256)
        throw new Error(`Quiet development evidence is traced/stale: ${key}`);
    quietDevelopment[key] = { log: preserve(log), xml: xml(report, enabled), deliberateStall: false };
}
const fabricBase = 'build/fabric/26.2/packaged-server-audit', quietFabric = {};
for (const [name, ids] of [['enabled', enabled], ['disabled', ['coopmoves_tests:packet_codecs']], ['qte-independent', qte]]) {
    const log = `${fabricBase}/${name}.log`, text = requireText(log, [`All ${ids.length} required tests passed`,
        '[Fabric Server Audit] Dedicated-server origins and classpath verified']);
    if (text.includes('[Aerial Timing Audit]')) throw new Error('Quiet Fabric profile still traced');
    const mod = `${fabricBase}/${name}/mods/${basename(input.matrix['fabric-26.2'].artifact)}`;
    if (digest(readFileSync(mod), 'sha512') !== input.matrix['fabric-26.2'].sha512) throw new Error('Changed quiet Fabric mod');
    quietFabric[name] = { log: preserve(log), xml: xml(`${fabricBase}/${name}/reports/results.xml`, ids), installedMod: preserve(mod) };
}
writeFileSync('audit/aerial-slap-epoch-verification.json', JSON.stringify({ checked: new Date().toISOString(),
    scope: 'Test-only aerial completion epoch correction; measured installable NeoForge stall, quiet installable Fabric server profiles and six refreshed quiet development suites',
    sourceSha256: input.sourceSha256, focusedInputEvidence: preserve(inputPath), diagnostics, measuredNeo, quietFabric, quietDevelopment,
    fixture: preserve('src/gameTest/java/com/cooptest/gametest/OrdinarySlapTests.java'), timingDriver: preserve('scripts/verify-aerial-slap-timing.gradle'),
    prematureHoldNsRejected: earlyHold, oldEpochAssertionDeadlineRemainingNs: red.deadlineRemainingNs,
    originalUninstrumentedFailureDirectlyAttributed: false, unrelatedFlairFailureCauseEstablished: false,
    productionModChangedByThisFollowUp: false, fullGameplayParityCertified: false,
    limitations: ['The controlled early assertion proves a test-oracle path. The original untraced aerial failure is consistent with, not directly traced to, that path.',
        'The intentional early-cleanup run also failed a separate flair-handoff case. That raw failure remains retained and unclassified; passing reruns do not establish its cause or a gameplay fix.',
        'The first fixed Fabric probe requested 500ms but did not measure actual stall duration; the later NeoForge probe measures and verifies the full stall.',
        'No production impact/hold timer, payload, animation or gameplay source was changed by this test-only follow-up. These are not new six-target full packaged/reconnect scenarios.'] }, null, 2) + '\n');
console.log('Verified impact-aligned completion, measured 500ms stall, genuine premature-release rejection, two-loader installable server evidence and six quiet development suites.');
