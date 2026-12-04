import { readFileSync, writeFileSync, existsSync, readdirSync, mkdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname, join } from 'node:path';
import { collectStrongSlapEvidence } from './collect-strong-slap-evidence.mjs';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const digest = (bytes, algorithm = 'sha256') => createHash(algorithm).update(bytes).digest('hex');
const walk = directory => readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory()
    ? walk(join(directory, entry.name)) : [join(directory, entry.name)]);
mkdirSync('.audit-cache/objects', { recursive: true });
function preserve(path) {
    const bytes = readFileSync(path), sha256 = digest(bytes), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) writeFileSync(storedPath, bytes, { flag: 'wx' });
    if (digest(readFileSync(storedPath)) !== sha256) throw new Error(`Corrupt retained evidence: ${storedPath}`);
    return { path, sha256, storedPath };
}
function evidence(path, markers = []) {
    const text = readFileSync(path, 'utf8');
    for (const marker of markers) if (!text.includes(marker)) throw new Error(`Missing ${marker}: ${path}`);
    return preserve(path);
}
function xml(path, ids) {
    const query = [`count(//testcase) = ${ids.length}`, 'count(//failure | //error | //skipped) = 0',
        ...ids.map(id => `count(//testcase[@name='${id}']) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, path], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error(`Incorrect XML case set: ${path}`);
    return { ...preserve(path), cases: ids.length, exactCaseSetVerified: true };
}
const cases = walk('src/gameTest/resources/data/coopmoves_tests/test_instance').map(path => json(path).function).sort();
if (cases.length !== 266 || new Set(cases).size !== cases.length) throw new Error('Unexpected strong test inventory');
const previousPath = 'audit/normal-facing-current-matrix.json', previous = json(previousPath);
const pins = json('audit/pal-distributions.json').releases;
const strong = collectStrongSlapEvidence({ cases, previous, pins, preserve, evidence, digest });
const servers = {};
for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', base = native ? 'build/packaged-audit' : 'build/fabric/26.2/packaged-server-audit';
    const resultPath = `${base}/${native ? 'server-result' : 'result'}.json`, result = json(resultPath);
    const artifact = native ? json(`${base}/result.json`).artifact : result.artifact;
    if (result.minecraft !== '26.2' || digest(readFileSync(artifact), 'sha512') !== result.artifactSha512
        || result.palSha512 !== pins['26.2'].sha512 || !result.developmentMainAndPalRemoved || result.codecRoundTrips !== 175
        || (native ? result.requiredTests : result.enabledRequiredTests) !== 267 || result.modTests !== 266
        || result.disabledGates !== 15 || result.disabledRequiredTests !== 1 || result.qteIndependentRequiredTests !== 8)
        throw new Error(`Stale strong packaged server evidence: ${loader}`);
    const profiles = native ? ['GameTestServer', 'ProtocolDisabled', 'QteIndependent'] : ['enabled', 'disabled', 'qte-independent'];
    for (const profile of profiles) {
        if (digest(readFileSync(`${base}/${profile}/mods/${basename(artifact)}`), 'sha512') !== result.artifactSha512
            || digest(readFileSync(`${base}/${profile}/mods/${pins['26.2'].filename}`), 'sha512') !== pins['26.2'].sha512)
            throw new Error(`Stale installed strong mod/PAL: ${loader}/${profile}`);
    }
    servers[loader] = { result: preserve(resultPath), artifact: preserve(artifact), artifactSha512: result.artifactSha512,
        log: evidence(`${base}/${profiles[0]}.log`, ['All 267 required tests passed', 'Packet codecs verified: 175',
            ...strong.core.map(id => `[Strong Slap Audit] ${id.split('strong_slap_')[1]} passed`),
            ...strong.boundaries.map(id => `[Strong Boundary Audit] ${id.split('strong_boundary_')[1]} passed`)]),
        enabledXml: xml(`${base}/${profiles[0]}/${native ? '' : 'reports/'}results.xml`, [...cases, 'minecraft:always_pass']),
        disabledXml: xml(`${base}/${profiles[1]}/${native ? '' : 'reports/'}results.xml`, ['coopmoves_tests:packet_codecs']),
        independentXml: xml(`${base}/${profiles[2]}/${native ? '' : 'reports/'}results.xml`, cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'))) };
}
const green = 'build/network-audit/host.log', greenText = readFileSync(green, 'utf8');
for (let step = 104; step <= 107; step++) for (const role of ['AuditHost', 'AuditGuest'])
    if (greenText.split(/\r?\n/).filter(line => line.includes(`Verified step ${step} on ${role}:`)).length !== 1)
        throw new Error(`Incomplete development G-routing probe: ${step}/${role}`);
const source = createHash('sha256');
for (const path of [...walk('src/main'), ...walk('src/versions'), ...walk('src/gameTest'), ...walk('src/verification'),
    ...walk('fabric/src'), ...walk('scripts'), 'build.gradle', 'fabric/build.gradle', 'gradle.properties', 'settings.gradle', 'fabric/settings.gradle'].sort())
    source.update(path + '\0').update(readFileSync(path)).update('\0');
writeFileSync('audit/strong-slap-progress.json', JSON.stringify({ checked: new Date().toISOString(), status: 'partial',
    sourceSha256: source.digest('hex'), priorCompletedSixTargetCheckpoint: preserve(previousPath),
    fullNewSixTargetMatrixPassed: false, fullGameplayParityCertified: false, requiredTests: 267, modTests: 266,
    strong, servers, developmentInputProbe: { packaged: false,
        host: evidence(green, ['Bound G pulse observed success=true', '[Network Audit] PASS:', '[Network Audit] COMPLETE on host']),
        guest: evidence('build/network-audit/guest.log', ['[Network Audit] COMPLETE on guest']) },
    clockHarnessCorrection: preserve('audit/strong-slap-clock-red.json'),
    upstreamMetadata: preserve('audit/upstream-recheck-20261201-strong.json'),
    pending: ['Full new six-target packaged server/client/107-phase runs and final strict collector',
        ...strong.limitations, 'Broader feature, actual lifecycle, optional add-on and cross-loader gameplay verification']
}, null, 2) + '\n');
console.log('Retained both 267-test packaged 26.2 servers and the observed G-routing red/green probes; the full new matrix is pending.');
