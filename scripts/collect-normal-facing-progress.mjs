import { readFileSync, writeFileSync, existsSync, mkdirSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname, join } from 'node:path';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const digest = (bytes, algorithm = 'sha256') => createHash(algorithm).update(bytes).digest('hex');
const walk = directory => readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory()
    ? walk(join(directory, entry.name)) : [join(directory, entry.name)]);
const cache = '.audit-cache/objects'; mkdirSync(cache, { recursive: true });
function preserve(path, markers = []) {
    const bytes = readFileSync(path), sha256 = digest(bytes), storedPath = `${cache}/${sha256}${extname(path)}`;
    for (const marker of markers) if (!bytes.toString('utf8').includes(marker)) throw new Error(`Missing ${marker}: ${path}`);
    if (!existsSync(storedPath)) writeFileSync(storedPath, bytes, { flag: 'wx' });
    if (digest(readFileSync(storedPath)) !== sha256) throw new Error(`Corrupt retained evidence: ${storedPath}`);
    return { path, sha256, storedPath };
}
function xml(path, ids, failures = []) {
    const query = [`count(//testcase) = ${ids.length}`, `count(//failure) = ${failures.length}`, 'count(//error | //skipped) = 0',
        ...ids.map(id => `count(//testcase[@name='${id}']) = 1`),
        ...failures.map(id => `count(//testcase[@name='${id}']/failure) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, path], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error(`Incorrect XML case set: ${path}`);
    return { ...preserve(path), cases: ids.length, failures: failures.length, exactCaseSetVerified: true };
}
const cases = walk('src/gameTest/resources/data/coopmoves_tests/test_instance').map(path => json(path).function).sort();
const core = cases.filter(id => id.startsWith('coopmoves_tests:normal_facing_'));
const boundaries = cases.filter(id => id.startsWith('coopmoves_tests:normal_boundary_'));
const qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (cases.length !== 233 || new Set(cases).size !== cases.length || core.length !== 14 || boundaries.length !== 9)
    throw new Error('Normal-facing case inventory changed');
const previousPath = 'audit/perfect-dap-current-matrix.json', previous = json(previousPath);
const pins = json('audit/pal-distributions.json').releases, baseline = json('build/normal-facing-baseline/result.json');
const failures = ['cleanup', 'lifecycle', 'spectator', 'stale_actor', 'dimension', 'superseded_animation',
    'mount_cancel', 'runtime_disable', 'invalid_same_player', 'stale_hold'].map(name => `coopmoves_tests:normal_facing_${name}`);
if (baseline.artifactSha512 !== previous.matrix['neoforge-26.2'].sha512 || !baseline.installableBaseline
    || !baseline.developmentMainAndPalRemoved || baseline.requiredFailures !== 10
    || digest(readFileSync(baseline.artifact), 'sha512') !== baseline.artifactSha512
    || digest(readFileSync(`build/normal-facing-baseline/mods/${basename(baseline.artifact)}`), 'sha512') !== baseline.artifactSha512)
    throw new Error('Incorrect normal-facing packaged baseline');
const baselineEvidence = { result: preserve('build/normal-facing-baseline/result.json'), artifact: preserve(baseline.artifact),
    log: preserve(baseline.log, ['[Packaged Audit] Origins verified', '10 required tests failed']),
    xml: xml('build/normal-facing-baseline/results.xml', core, failures), failures,
    controls: core.filter(id => !failures.includes(id)) };
const serverEvidence = {};
for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', base = native ? 'build/packaged-audit' : 'build/fabric/26.2/packaged-server-audit';
    const resultPath = `${base}/${native ? 'server-result' : 'result'}.json`, result = json(resultPath);
    const artifact = native ? json(`${base}/result.json`).artifact : result.artifact;
    if (result.minecraft !== '26.2' || digest(readFileSync(artifact), 'sha512') !== result.artifactSha512
        || result.palSha512 !== pins['26.2'].sha512 || !result.developmentMainAndPalRemoved
        || (native ? result.requiredTests : result.enabledRequiredTests) !== 234 || result.modTests !== 233
        || result.disabledGates !== 15 || result.disabledRequiredTests !== 1 || result.qteIndependentRequiredTests !== 8)
        throw new Error(`Stale normal-facing server evidence: ${loader}`);
    const profiles = native ? ['GameTestServer', 'ProtocolDisabled', 'QteIndependent'] : ['enabled', 'disabled', 'qte-independent'];
    for (const profile of profiles) {
        if (digest(readFileSync(`${base}/${profile}/mods/${basename(artifact)}`), 'sha512') !== result.artifactSha512
            || digest(readFileSync(`${base}/${profile}/mods/${pins['26.2'].filename}`), 'sha512') !== pins['26.2'].sha512)
            throw new Error(`Stale installed normal-facing mod/PAL: ${loader}/${profile}`);
    }
    const origin = native ? '[Packaged Audit] Origins verified' : '[Fabric Server Audit] Dedicated-server origins and classpath verified';
    serverEvidence[`${loader}-26.2`] = { result: preserve(resultPath), artifact: preserve(artifact), artifactSha512: result.artifactSha512,
        enabled: preserve(`${base}/${profiles[0]}.log`, [origin, 'All 234 required tests passed', 'Packet codecs verified: 175',
            ...core.map(id => `[Normal Facing Audit] ${id.split('normal_facing_')[1]} passed`),
            ...boundaries.map(id => `[Normal Boundary Audit] ${id.split('normal_boundary_')[1]} passed`)]),
        enabledXml: xml(`${base}/${profiles[0]}/${native ? '' : 'reports/'}results.xml`, [...cases, 'minecraft:always_pass']),
        disabledXml: xml(`${base}/${profiles[1]}/${native ? '' : 'reports/'}results.xml`, ['coopmoves_tests:packet_codecs']),
        independentXml: xml(`${base}/${profiles[2]}/${native ? '' : 'reports/'}results.xml`, qte),
        packagedClientNetworkVerifiedForThisArtifact: false };
}
let developmentNetwork;
if (process.argv.includes('--network')) {
    const host = 'build/network-audit/host.log', text = readFileSync(host, 'utf8');
    for (let step = 93; step <= 103; step++) for (const role of ['AuditHost', 'AuditGuest']) {
        if (text.split(/\r?\n/).filter(line => line.includes(`[Network Audit] Verified step ${step} on ${role}:`)).length !== 1)
            throw new Error(`Incomplete normal development socket probe: ${step}/${role}`);
    }
    developmentNetwork = { packaged: false, firstPhase: 93, lastPhase: 103,
        host: preserve(host, ['[Network Audit] PASS:', '[Network Audit] COMPLETE on host']),
        guest: preserve('build/network-audit/guest.log', ['[Network Audit] COMPLETE on guest']) };
}
let packagedRuntime26_2;
if (process.argv.includes('--packaged-26.2')) {
    packagedRuntime26_2 = {};
    for (const loader of ['neoforge', 'fabric']) {
        const native = loader === 'neoforge', base = native ? 'build/packaged-audit' : 'build/fabric/26.2/packaged-audit';
        const resultPath = `${base}/result.json`, result = json(resultPath);
        if (result.minecraft !== '26.2' || result.artifactSha512 !== serverEvidence[`${loader}-26.2`].artifactSha512
            || result.palSha512 !== pins['26.2'].sha512 || result.networkPhases !== 103 || !result.client || !result.network
            || !result.developmentMainAndPalRemoved) throw new Error(`Stale full packaged 26.2 profile: ${loader}`);
        const profiles = native ? ['ClientVerification', 'NetworkHost', 'NetworkGuest'] : ['client', 'network-host', 'network-guest'];
        for (const profile of profiles) {
            if (digest(readFileSync(`${base}/${profile}/mods/${basename(result.artifact)}`), 'sha512') !== result.artifactSha512
                || digest(readFileSync(`${base}/${profile}/mods/${pins['26.2'].filename}`), 'sha512') !== pins['26.2'].sha512)
                throw new Error(`Stale packaged runtime jars: ${loader}/${profile}`);
        }
        const hostPath = `${base}/${profiles[1]}.log`, host = readFileSync(hostPath, 'utf8');
        for (let step = 1; step <= 103; step++) for (const role of ['AuditHost', 'AuditGuest']) {
            if (host.split(/\r?\n/).filter(line => line.includes(`[Network Audit] Verified step ${step} on ${role}:`)).length !== 1)
                throw new Error(`Incomplete full 26.2 socket scenario: ${loader}/${step}/${role}`);
        }
        const origin = native ? '[Packaged Audit] Origins verified; main and PAL loaded from installable jars'
            : '[Packaged Audit] Origins verified; Fabric mod and PAL loaded from installable jars';
        packagedRuntime26_2[loader] = { result: preserve(resultPath),
            client: preserve(`${base}/${profiles[0]}.log`, [origin, '[Client Audit] Completed;', 'Creative inventory opened and rendered']),
            host: preserve(hostPath, [origin, '[Network Audit] PASS:', '[Network Audit] COMPLETE on host',
                'Bound G and vanilla mutual confirmation, normal hold/release PAL and first-person recovery, partner cancellation and replacement retention reached both clients']),
            guest: preserve(`${base}/${profiles[2]}.log`, [origin, '[Network Audit] COMPLETE on guest']) };
        serverEvidence[`${loader}-26.2`].packagedClientNetworkVerifiedForThisArtifact = true;
    }
}
const source = createHash('sha256');
for (const path of [...walk('src/main'), ...walk('src/versions'), ...walk('src/gameTest'), ...walk('src/verification'),
    ...walk('fabric/src'), ...walk('scripts'), 'build.gradle', 'fabric/build.gradle', 'gradle.properties', 'settings.gradle', 'fabric/settings.gradle'].sort())
    source.update(path + '\0').update(readFileSync(path)).update('\0');
writeFileSync('audit/normal-facing-progress.json', JSON.stringify({ checked: new Date().toISOString(), status: 'partial',
    sourceSha256: source.digest('hex'), priorCompletedSixTargetCheckpoint: preserve(previousPath),
    fullNewSixTargetMatrixPassed: false, fullGameplayParityCertified: false, requiredTests: 234, modTests: 233,
    core, boundaries, baseline: baselineEvidence, colocatedBaseline: preserve('audit/normal-facing-colocated-baseline.json'),
    serverEvidence, developmentNetwork, packagedRuntime26_2,
    limitations: [packagedRuntime26_2 ? 'Both 26.2 full packaged runs passed; the new 26.1.2/26.3 profiles are still pending in this partial report.'
        : 'Only the two 26.2 packaged servers are included in this partial checkpoint; full new six-target rendered/socket runs remain pending.',
        'Core cases call actual normal entry and registered hold receivers with native fixture players and captured transport, not full reconnect/travel or physical input.',
        'Boundary tests seed production stage timestamps, not human/default-clock charge or release timing.',
        'Optional integrations, third observers, larger pact playthroughs and broader feature verification remain open.']
}, null, 2) + '\n');
console.log('Retained both 234-test packaged 26.2 server results and normal-facing baselines; full new matrix is still pending.');
