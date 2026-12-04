import {readFileSync, writeFileSync, readdirSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {execFileSync} from 'node:child_process';
import {basename, join} from 'node:path';

// A deliberately partial checkpoint. The full six-target collector remains a separate gate.
const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
const requireTrue = (value, reason) => { if (!value) throw new Error(reason); };
const proof = (path, markers = []) => {
    const text = readFileSync(path, 'utf8');
    for (const marker of markers) requireTrue(text.includes(marker), `Missing ${marker}: ${path}`);
    return {path, sha256: hash(path)};
};
const walk = directory => readdirSync(directory, {withFileTypes: true}).flatMap(entry => entry.isDirectory()
    ? walk(join(directory, entry.name)) : [join(directory, entry.name)]);
const cases = walk('src/gameTest/resources/data/coopmoves_tests/test_instance').map(path => {
    const id = `coopmoves_tests:${basename(path, '.json')}`, test = json(path);
    requireTrue(test.type === 'minecraft:function' && test.function === id, `Invalid fixture: ${path}`);
    return id;
}).sort();
const requiredTests = cases.length + 1, qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
requireTrue(requiredTests === 211 && new Set(cases).size === cases.length, 'Checkpoint requires the exact 211-test suite');
const xml = (path, ids, failures = []) => {
    const query = [`count(//testcase) = ${ids.length}`, 'count(//error | //skipped) = 0', `count(//failure) = ${failures.length}`,
        ...ids.map(id => `count(//testcase[@name='${id}']) = 1`),
        ...ids.map(id => `count(//testcase[@name='${id}']/failure) = ${failures.includes(id) ? 1 : 0}`)].join(' and ');
    requireTrue(execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, path], {encoding: 'utf8'}).trim() === 'true', `Wrong XML cases: ${path}`);
    return {...proof(path), cases: ids.length, exactCaseSetVerified: true};
};
const network = (path, first, last) => {
    const text = readFileSync(path, 'utf8');
    const replies = [...text.matchAll(/Verified step (\d+) on (AuditHost|AuditGuest):/g)];
    for (let step = first; step <= last; step++) for (const role of ['AuditHost', 'AuditGuest'])
        requireTrue(replies.filter(match => +match[1] === step && match[2] === role).length === 1, `Missing/duplicate phase ${step}/${role}: ${path}`);
    for (const step of [87, 92]) for (const role of ['AuditHost', 'AuditGuest']) {
        const line = text.split(/\r?\n/).find(line => line.includes(`Verified step ${step} on ${role}: perfect_recovered;`));
        requireTrue(line?.includes('frozen=false, pal=/, anim=NONE/NONE, fp=false, charging=false, key=false'), `Incomplete perfect recovery: ${path}`);
    }
    return {...proof(path, ['[Network Audit] PASS:', '[Network Audit] COMPLETE on host',
        'Bound G non-facing perfect, native impact, PAL/first-person/movement recovery and interrupted replacement retention reached both clients']), firstPhase: first, lastPhase: last};
};
const pins = json('audit/pal-distributions.json').releases['26.2'];
const previous = json('audit/ready-charge-verification.json');
const installed = (directory, artifact) => {
    requireTrue(hash(`${directory}/mods/${basename(artifact)}`, 'sha512') === hash(artifact, 'sha512'), `Stale mod: ${directory}`);
    requireTrue(hash(`${directory}/mods/${pins.filename}`, 'sha512') === pins.sha512, `Stale PAL: ${directory}`);
};
const baseline = json('build/perfect-dap-baseline/result.json');
const baselineIds = cases.filter(id => id.startsWith('coopmoves_tests:perfect_dap_'));
requireTrue(baseline.requiredFailures === 11 && baseline.positiveControls.length === 3 && baseline.reproducedCases.length === 11
    && baseline.artifactSha512 === previous.matrix['neoforge-26.2'].sha512 && hash(baseline.artifact, 'sha512') === baseline.artifactSha512
    && baseline.installableBaseline && baseline.developmentMainAndPalRemoved && baseline.exactXmlCaseSetVerified, 'Invalid packaged baseline');
installed('build/perfect-dap-baseline', baseline.artifact);
const baselineXml = xml('build/perfect-dap-baseline/results.xml', baselineIds, baseline.reproducedCases.map(name => `coopmoves_tests:perfect_dap_${name}`));
const origin = '[Packaged Audit] Origins verified; main and PAL loaded from installable jars';
const nativeArtifact = 'build/libs/coopmod-3.1.1-port.1+mc26.2.jar', nativeBase = 'build/packaged-audit';
const nativeServer = json(`${nativeBase}/server-result.json`);
requireTrue(nativeServer.artifactSha512 === hash(nativeArtifact, 'sha512') && nativeServer.palSha512 === pins.sha512
    && nativeServer.minecraft === '26.2' && nativeServer.requiredTests === requiredTests && nativeServer.modTests === cases.length
    && nativeServer.codecRoundTrips === 175 && nativeServer.disabledGates === 15 && nativeServer.qteIndependentRequiredTests === 8
    && nativeServer.packagedStartupProfiles && nativeServer.developmentMainAndPalRemoved, 'Stale native server result');
for (const profile of ['GameTestServer', 'ProtocolDisabled', 'QteIndependent', 'ClientVerification']) installed(`${nativeBase}/${profile}`, nativeArtifact);
const native = {artifact: nativeArtifact, artifactSha512: hash(nativeArtifact, 'sha512'), packagedServer: true, packagedClient: true,
    packagedNetworkPassed: false, enabledXml: xml(`${nativeBase}/GameTestServer/results.xml`, [...cases, 'minecraft:always_pass']),
    disabledXml: xml(`${nativeBase}/ProtocolDisabled/results.xml`, ['coopmoves_tests:packet_codecs']),
    independentQteXml: xml(`${nativeBase}/QteIndependent/results.xml`, qte),
    server: proof(`${nativeBase}/GameTestServer.log`, [origin, 'All 211 required tests passed', 'Packet codecs verified: 175']),
    disabled: proof(`${nativeBase}/ProtocolDisabled.log`, [origin, 'All 1 required tests passed']),
    independentQte: proof(`${nativeBase}/QteIndependent.log`, [origin, 'All 8 required tests passed']),
    client: proof(`${nativeBase}/ClientVerification.log`, [origin, '[Client Audit] Completed;', 'Creative inventory opened and rendered']),
    failedPackagedNetwork: proof('/private/tmp/dap-perfect-dap-flair-red-host.log', [origin, 'java.lang.AssertionError: flair_prompt'])};
const fabricBase = 'build/fabric/26.2', fabricResult = json(`${fabricBase}/packaged-audit/result.json`);
const fabricServer = json(`${fabricBase}/packaged-server-audit/result.json`);
requireTrue(fabricResult.minecraft === '26.2' && fabricResult.artifactSha512 === hash(fabricResult.artifact, 'sha512') && fabricResult.networkPhases === 92
    && fabricResult.developmentMainAndPalRemoved && fabricResult.client && fabricResult.network
    && fabricServer.artifactSha512 === fabricResult.artifactSha512 && fabricServer.enabledRequiredTests === requiredTests
    && fabricServer.palSha512 === pins.sha512 && fabricServer.exactXmlCaseSetsVerified && fabricServer.qteIndependentRequiredTests === 8,
    'Invalid Fabric 26.2 packaged checkpoint');
for (const profile of ['client', 'network-host', 'network-guest']) installed(`${fabricBase}/packaged-audit/${profile}`, fabricResult.artifact);
for (const profile of ['enabled', 'disabled', 'qte-independent']) installed(`${fabricBase}/packaged-server-audit/${profile}`, fabricResult.artifact);
const fabric = {artifact: fabricResult.artifact, artifactSha512: fabricResult.artifactSha512, packagedServerClientNetworkPassed: true,
    requiredTests, networkPhases: 92,
    enabledXml: xml(`${fabricBase}/packaged-server-audit/enabled/reports/results.xml`, [...cases, 'minecraft:always_pass']),
    disabledXml: xml(`${fabricBase}/packaged-server-audit/disabled/reports/results.xml`, ['coopmoves_tests:packet_codecs']),
    independentQteXml: xml(`${fabricBase}/packaged-server-audit/qte-independent/reports/results.xml`, qte),
    server: proof(`${fabricBase}/packaged-server-audit/enabled.log`, ['[Fabric Server Audit] Dedicated-server origins and classpath verified', 'All 211 required tests passed']),
    disabled: proof(`${fabricBase}/packaged-server-audit/disabled.log`, ['[Fabric Server Audit] Dedicated-server origins and classpath verified', 'All 1 required tests passed']),
    independentQte: proof(`${fabricBase}/packaged-server-audit/qte-independent.log`, ['[Fabric Server Audit] Dedicated-server origins and classpath verified', 'All 8 required tests passed']),
    client: proof(`${fabricBase}/packaged-audit/client.log`, ['[Packaged Audit] Origins verified; Fabric mod and PAL loaded from installable jars', '[Client Audit] Completed;']),
    host: network(`${fabricBase}/packaged-audit/network-host.log`, 1, 92),
    guest: proof(`${fabricBase}/packaged-audit/network-guest.log`, ['[Network Audit] COMPLETE on guest']),
    build: proof('/private/tmp/dap-perfect-dap-fabric262-packaged2.log', ['BUILD SUCCESSFUL'])};
const greenHost = '/private/tmp/dap-perfect-dap-flair-slow-green-host.log';
const green = readFileSync(greenHost, 'utf8');
for (const role of ['AuditHost', 'AuditGuest']) {
    const match = green.split(/\r?\n/).find(line => line.includes(`Verified step 51 on ${role}: flair_retained;`))?.match(/replacementAgeMs=(\d+)/);
    requireTrue(match && +match[1] >= 2800, `Insufficient real retention: ${role}`);
}
const upstreamPath = 'audit/upstream-recheck-20261130-perfect.json', upstream = json(upstreamPath);
requireTrue(upstream.pinnedFilesUnchanged && upstream.newerThanPinned.length === 0, 'Upstream needs renewed comparison');
const source = createHash('sha256');
for (const path of [...walk('src/main'), ...walk('src/versions'), ...walk('src/gameTest'), ...walk('src/verification'), ...walk('fabric/src'), ...walk('scripts'),
    'build.gradle', 'fabric/build.gradle', 'gradle.properties', 'settings.gradle', 'fabric/settings.gradle'].sort()) source.update(path + '\0').update(readFileSync(path)).update('\0');
writeFileSync('audit/perfect-dap-progress.json', JSON.stringify({checked: new Date().toISOString(), status: 'partial', sourceSha256: source.digest('hex'),
    priorCompletedSixTargetCheckpoint: proof('audit/ready-charge-verification.json'), upstream: proof(upstreamPath),
    fullGameplayParityCertified: false, fullNewSixTargetMatrixPassed: false, requiredTests, modTests: cases.length,
    perfectCases: baselineIds, boundaryCases: cases.filter(id => id.startsWith('coopmoves_tests:perfect_boundary_')),
    baseline: {artifact: baseline.artifact, artifactSha512: baseline.artifactSha512, failures: baseline.reproducedCases,
        controls: baseline.positiveControls, xml: baselineXml, result: proof('build/perfect-dap-baseline/result.json')},
    currentEvidence: {'neoforge-26.2': native, 'fabric-26.2': fabric},
    developmentNetworkAfterFlairClockCorrection: network(greenHost, 48, 92),
    flairHarnessRefinement: {gameplayClocksChanged: false, retentionMs: 2800, testOnlySlowClientTickMs: 80,
        before: proof('/private/tmp/dap-perfect-dap-flair-slow-red-host.log', ['[Flair Clock Audit]', 'java.lang.AssertionError: flair_retained']),
        after: proof('/private/tmp/dap-perfect-dap-flair-slow-green.log', ['BUILD SUCCESSFUL']),
        guest: proof('/private/tmp/dap-perfect-dap-flair-slow-green-guest.log', ['[Flair Clock Audit]', '[Network Audit] COMPLETE on guest'])},
    unresolvedReentryObservation: {causeEstablished: false, claimedFixed: false,
        before: proof('/private/tmp/dap-perfect-dap-fabric262-packaged.log', ['Retired perfect entry delivered impacts into its replacement: 1/1', 'BUILD FAILED']),
        diagnosticRerun: proof('/private/tmp/dap-perfect-dap-fabric262-packaged2.log', ['[Perfect Reentry Timing] Impact after 151ms', '[Perfect Reentry Timing] Impact after 291ms', 'BUILD SUCCESSFUL'])},
    pending: ['NeoForge 26.2 packaged network rerun after the proven flair fixture correction',
        'Fresh NeoForge/Fabric 26.1.2 and 26.3 packaged server/client/92-phase runs',
        'Full --perfect collector, exact source comparisons and final matrix documentation'],
    limitations: ['The 14-case baseline and five boundary cases are server fixtures, not physical-key or actual reconnect/travel playthroughs',
        'The Native slow-client probe uses development classes; it is not a replacement for the failed full packaged network run',
        'Fabric 26.2 completed its full packaged run before the test-only flair wall-clock refinement; gameplay JARs are unchanged by that refinement',
        'Broader perfect/legendary/fire/Heaven/normal-facing/other feature paths and add-on compatibility remain unverified']
}, null, 2) + '\n');
console.log('Recorded partial perfect-dap progress: 211 server tests, Fabric 26.2 packaged 92 phases, and Native development recovery; full six-target gate remains open');
