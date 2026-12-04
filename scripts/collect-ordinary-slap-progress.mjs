import { readFileSync, writeFileSync, readdirSync, mkdirSync, existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { extname, basename, join } from 'node:path';
import { execFileSync } from 'node:child_process';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const digest = value => createHash('sha256').update(value).digest('hex');
const cache = '.audit-cache/objects';
mkdirSync(cache, { recursive: true });
function preserve(path) {
    const bytes = readFileSync(path), sha256 = digest(bytes), storedPath = `${cache}/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) writeFileSync(storedPath, bytes, { flag: 'wx' });
    if (digest(readFileSync(storedPath)) !== sha256) throw new Error(`Corrupt retained evidence: ${storedPath}`);
    return { path, storedPath, sha256, bytes: bytes.length };
}
function recheck(value) {
    if (!value || typeof value !== 'object') return;
    if (typeof value.storedPath === 'string' && typeof value.sha256 === 'string'
        && digest(readFileSync(value.storedPath)) !== value.sha256) throw new Error(`Retained evidence changed: ${value.storedPath}`);
    for (const child of Object.values(value)) recheck(child);
}
function xml(path, ids, failures = []) {
    const query = [`count(//testcase) = ${ids.length}`, `count(//failure) = ${failures.length}`, 'count(//error | //skipped) = 0',
        ...ids.map(id => `count(//testcase[@name='${id}']) = 1`), ...failures.map(id => `count(//testcase[@name='${id}']/failure) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, path], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error(`Unexpected native XML cases: ${path}`);
    return { ...preserve(path), cases: ids.length, failures: failures.length, exactCaseSetVerified: true };
}
const tests = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json')).map(name => {
    const id = `coopmoves_tests:${basename(name, '.json')}`;
    if (json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function !== id) throw new Error('Incorrect test ID');
    return id;
}).sort();
const core = tests.filter(id => id.startsWith('coopmoves_tests:ordinary_slap_'));
const boundary = tests.filter(id => id.startsWith('coopmoves_tests:slap_boundary_'));
if (tests.length !== 299 || core.length !== 26 || boundary.length !== 7) throw new Error('Unexpected expanded server case inventory');
const baselines = {};
for (const [name, ids, expectedFailures] of [['core', core, 21], ['boundary', boundary, 6]]) {
    const path = `audit/ordinary-slap-${name === 'core' ? '' : 'boundary-'}baseline.json`, report = json(path);
    recheck(report);
    if (report.failedCases.length !== expectedFailures || report.initialAerialDamageFixtureFailure
        || !json(report.result.storedPath).fixedFailureOracle) throw new Error('Incorrect fixed baseline oracle');
    const parsed = xml(report.xml.storedPath, ids, report.failedCases);
    const expectedMessages = name === 'core' ? Object.fromEntries(report.failedCases.map(id => [id,
        /_(disabled_start|spectator_target|dead_target)$/.test(id) ? 'Ordinary slap accepted forbidden entry' : 'Retired ordinary slap delivered a stale impact'])) : {
        'coopmoves_tests:slap_boundary_charge_handoff': 'Retired slap hit during a new accepted charge',
        'coopmoves_tests:slap_boundary_pair_reentry': 'Old pending slap hit the abandoned partner after replacement',
        'coopmoves_tests:slap_boundary_look_cleanup': 'Cleanup stranded a landed aerial look lock',
        'coopmoves_tests:slap_boundary_look_dead_player': 'Dead victim retained the landed aerial look lock',
        'coopmoves_tests:slap_boundary_look_replaced': 'Retired aerial look release affected a replacement or fired twice',
        'coopmoves_tests:slap_boundary_look_stale_player': 'Retired aerial look release affected a replacement or fired twice'
    };
    const query = Object.entries(expectedMessages).map(([id, text]) => `count(//testcase[@name='${id}']/failure[contains(@message,'${text}')]) = 1`).join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, report.xml.storedPath], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error('Baseline failed for an unexpected reason');
    baselines[name] = { report: preserve(path), parsedXml: parsed, failures: report.failedCases, controls: report.controls };
}
const corrections = {};
for (const name of ['initial-fixture-red', 'mounted-fixture-red']) {
    const path = `audit/ordinary-slap-${name}.json`, report = json(path); recheck(report); corrections[name] = preserve(path);
}
const matrix = {};
for (const version of ['26.1.2', '26.2', '26.3']) for (const loader of ['neoforge', 'fabric']) {
    const neo = loader === 'neoforge';
    const root = neo ? version === '26.2' ? 'build' : `build/versions/${version}` : `build/fabric/${version}`;
    const logPath = neo ? `${root}/reports/ordinary-slap-server.log` : `${root}/run/server-gametest/logs/latest.log`;
    const xmlPath = neo ? `${root}/reports/ordinary-slap-server.xml` : `${root}/run/server-gametest/reports/server-results.xml`;
    const log = readFileSync(logPath, 'utf8');
    for (const marker of [`Minecraft ${version}`, 'All 300 required tests passed', 'Packet codecs verified: 175',
        'Native loaded acknowledgement; loadedBefore=false; loadedAfter=true; pvp=true', 'Native mount raised target;'])
        if (!log.includes(marker)) throw new Error(`Missing ${marker}: ${logPath}`);
    for (const [ids, label] of [[core, 'Ordinary Slap Audit'], [boundary, 'Ordinary Slap Boundary Audit']]) for (const id of ids) {
        const name = id.slice(id.lastIndexOf(':') + 1).replace(/^(ordinary_slap_|slap_boundary_)/, '');
        if (log.split(/\r?\n/).filter(line => line.includes(`[${label}] ${name} passed`)).length !== 1)
            throw new Error(`Missing/duplicate ordinary slap completion: ${loader}-${version}/${name}`);
    }
    matrix[`${loader}-${version}`] = { developmentServerOnly: true, requiredTests: 300, modTests: 299, codecRoundTrips: 175,
        coreCases: 26, boundaryCases: 7, log: preserve(logPath), xml: xml(xmlPath, [...tests, 'minecraft:always_pass']),
        compiledClassesAvailableAtCollection: existsSync(`${root}/classes/java/main/com/cooptest/SlapHandler.class`),
        compiledClasses: existsSync(`${root}/classes/java/main/com/cooptest/SlapHandler.class`) ? Object.fromEntries(['SlapHandler', 'SlapHandler$Impact', 'SlapHandler$LookRelease', 'StrongSlapHandler',
            'ChargedDapHandler', 'TestCoop', 'PlayerCleanupHandler'].map(name => [name, preserve(`${root}/classes/java/main/com/cooptest/${name}.class`)]))
            : undefined,
        compiledFixtures: existsSync(`${root}/classes/java/${neo ? 'gameTest' : 'gametest'}/com/cooptest/gametest/OrdinarySlapTests.class`)
            ? Object.fromEntries(['OrdinarySlapTests', 'OrdinarySlapBoundaryTests', 'CoopMovesGameTests'].map(name =>
                [name, preserve(`${root}/classes/java/${neo ? 'gameTest' : 'gametest'}/com/cooptest/gametest/${name}.class`)])) : undefined };
}
const walk = path => readdirSync(path, { withFileTypes: true }).flatMap(entry => entry.isDirectory() ? walk(join(path, entry.name)) : [join(path, entry.name)]);
const source = createHash('sha256');
for (const path of [...walk('src/main'), ...walk('src/versions'), ...walk('src/gameTest'), ...walk('src/verification'), ...walk('fabric/src'),
    ...walk('scripts'), 'build.gradle', 'fabric/build.gradle', 'gradle.properties', 'settings.gradle', 'fabric/settings.gradle'].sort())
    source.update(path + '\0').update(readFileSync(path)).update('\0');
const report = { checked: new Date().toISOString(), scope: 'Six-target development-server ordinary-slap follow-up, not a refreshed packaged client matrix',
    sourceSha256: source.digest('hex'), requiredTests: 300, codecRoundTrips: 175, expectedModCases: tests, core, boundary,
    fullNewSixTargetPackagedMatrixPassed: false, fullGameplayParityCertified: false,
    precedingPackagedCheckpoint: preserve('audit/strong-disconnect-current-matrix.json'), baselines, fixtureCorrections: corrections, matrix,
    currentSources: Object.fromEntries(['SlapHandler', 'StrongSlapHandler', 'ChargedDapHandler', 'TestCoop', 'PlayerCleanupHandler']
        .map(name => [name, preserve(`src/main/java/com/cooptest/${name}.java`)])),
    limitations: ['Development classes and Maven PAL, not installable mod/PAL origin verification for these new passing cases.',
        'The earlier six-target 267-test/120-phase plus separate 15-phase reconnect report is a preceding production checkpoint, not proof for the changed ordinary-slap code.',
        'Earlier target compiled-output directories were no longer present at collection; only available last-target bytecode is retained, never substituted for missing target snapshots. All six native XML/stdout results survive.',
        'Direct public slap-release entry; complete bound-G charge/release, held-fish input and socket-client reactions remain open.',
        'Native logout callback and lookup replacement fixtures are not actual reconnect/respawn/dimension-travel workflows.',
        'Mounted-victim control preserves the detach branch with matched eye height; it is not a complete airborne physics playthrough.',
        'Replacement look state uses an actual look-lock command, not another complete ability. Acoustic output, particles, third observers, lag and unrelated abilities remain open.'] };
writeFileSync('audit/ordinary-slap-progress.json', JSON.stringify(report, null, 2) + '\n');
console.log('Strictly retained all six development-server runs: 300 exact XML cases, 33 ordinary slap cases and 175 codecs per target; packaged/client follow-up remains open.');
