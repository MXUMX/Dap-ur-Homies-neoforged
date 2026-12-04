import { readFileSync, writeFileSync, existsSync, readdirSync, mkdirSync, copyFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname, join } from 'node:path';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const digest = (bytes, algorithm = 'sha256') => createHash(algorithm).update(bytes).digest('hex');
const walk = directory => readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory()
    ? walk(join(directory, entry.name)) : [join(directory, entry.name)]);
function preserve(path) {
    const bytes = readFileSync(path), sha256 = digest(bytes), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) writeFileSync(storedPath, bytes, { flag: 'wx' });
    if (digest(readFileSync(storedPath)) !== sha256) throw new Error(`Changed cache: ${storedPath}`);
    return { path, storedPath, sha256, bytes: bytes.length };
}
function xml(path, ids) {
    const query = [`count(//testcase) = ${ids.length}`, 'count(//failure | //error | //skipped) = 0',
        ...ids.map(id => `count(//testcase[@name='${id}']) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, path], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error(`Incorrect exact XML: ${path}`);
    return preserve(path);
}
function log(path, markers) {
    const value = readFileSync(path, 'utf8');
    for (const marker of markers) if (!value.includes(marker)) throw new Error(`Missing ${marker}: ${path}`);
    return preserve(path);
}
const previous = json('audit/slap-input-current-matrix.json'), pins = json('audit/pal-distributions.json').releases;
const cases = walk('src/gameTest/resources/data/coopmoves_tests/test_instance').map(path => `coopmoves_tests:${basename(path, '.json')}`).sort();
const qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (cases.length !== 327 || qte.length !== 8) throw new Error('Unexpected final server suite');
const all = [...cases, 'minecraft:always_pass'], matrix = {}, files = [];
const java = '/Library/Java/JavaVirtualMachines/graalvm-25.1.3+9.1/Contents/Home/bin/java';
const cp = json('build/packaged-audit/NetworkHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java, ['--class-path', cp, 'scripts/InspectAuditJar.java', path],
    { encoding: 'utf8', timeout: 30000, maxBuffer: 16 * 1024 * 1024 }));
const output = 'dist/3.1.1-port.1'; mkdirSync(output, { recursive: true });
for (const version of ['26.1.2', '26.2', '26.3']) for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', key = `${loader}-${version}`;
    const base = native ? version === '26.2' ? 'build' : `build/versions/${version}` : `build/fabric/${version}`;
    const artifact = `${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.1+mc${version}.jar`;
    const bytes = readFileSync(artifact), sha512 = digest(bytes, 'sha512'), before = previous.matrix[key];
    if (sha512 === before.sha512) throw new Error(`Final correction was not built: ${key}`);
    const oldEntries = entries(before.retainedArtifact.storedPath), current = entries(artifact);
    const changed = Object.keys(oldEntries).filter(name => oldEntries[name] !== current[name]);
    if (JSON.stringify(Object.keys(oldEntries)) !== JSON.stringify(Object.keys(current))
        || !changed.length || changed.some(name => name !== 'com/cooptest/ChargedDapHandler.class' && !name.startsWith('com/cooptest/ChargedDapHandler$')))
        throw new Error(`Unrelated production changes since the frozen 321/132 checkpoint: ${key}`);
    if (Object.keys(current).some(name => ['com/cooptest/gametest/', 'com/cooptest/verification/', 'com/cooptest/fabric/test/',
        'data/coopmoves_tests/', 'coopmoves.tests.storage.mixins.json'].some(prefix => name.startsWith(prefix)))) throw new Error(`Audit code leaked: ${key}`);
    const dev = native ? `${base}/reports` : `${base}/run/server-gametest`;
    const development = { xml: xml(native ? `${dev}/ordinary-slap-server.xml` : `${dev}/reports/server-results.xml`, all),
        log: log(native ? `${dev}/ordinary-slap-server.log` : `${dev}/logs/latest.log`, ['All 328 required tests passed',
            ...cases.filter(id => id.startsWith('coopmoves_tests:dap_item_')).map(id => `[Dap Item Audit] ${id.split('dap_item_')[1]} passed`)]) };
    const server = native ? `${base}/packaged-audit` : `${base}/packaged-server-audit`;
    const serverResultPath = `${server}/${native ? 'server-result' : 'result'}.json`, serverResult = json(serverResultPath);
    if (serverResult.artifactSha512 !== sha512 || serverResult.palSha512 !== pins[version].sha512
        || (native ? serverResult.requiredTests : serverResult.enabledRequiredTests) !== 328 || serverResult.modTests !== 327
        || serverResult.disabledRequiredTests !== 1 || serverResult.disabledGates !== 15 || serverResult.qteIndependentRequiredTests !== 8)
        throw new Error(`Current installed server profiles not verified: ${key}`);
    const profiles = {};
    for (const [name, ids] of [[native ? 'GameTestServer' : 'enabled', all],
        [native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']], [native ? 'QteIndependent' : 'qte-independent', qte]]) {
        const mod = `${server}/${name}/mods/${basename(artifact)}`, pal = `${server}/${name}/mods/${pins[version].filename}`;
        if (digest(readFileSync(mod), 'sha512') !== sha512 || digest(readFileSync(pal), 'sha512') !== pins[version].sha512) throw new Error(`Incorrect actual installation: ${key}/${name}`);
        profiles[name] = { xml: xml(native ? `${server}/${name}/results.xml` : `${server}/${name}/reports/results.xml`, ids),
            log: log(`${server}/${name}.log`, [`All ${ids.length} required tests passed`, native ? '[Packaged Audit] Origins verified' : '[Fabric Server Audit] Dedicated-server origins and classpath verified']),
            installedMod: preserve(mod), installedPal: preserve(pal) };
    }
    let clientNetwork;
    if (version === '26.2') {
        const directory = `${base}/packaged-audit`, resultPath = `${directory}/result.json`, result = json(resultPath);
        if (result.artifactSha512 !== sha512 || result.networkPhases !== 132 || !result.client || !result.network || !result.strongDisconnectRecovery)
            throw new Error(`Final 26.2 client/network scenario missing: ${key}`);
        const hostPath = `${directory}/${native ? 'NetworkHost' : 'network-host'}.log`;
        const host = readFileSync(hostPath, 'utf8');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const phases = [...host.matchAll(new RegExp(`\\[Network Audit\\] Verified step (\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (phases.length !== 132 || phases.some((phase, index) => phase !== index + 1)) throw new Error(`Incomplete final phase set: ${key}/${role}`);
        }
        clientNetwork = { phases: 132, result: preserve(resultPath), host: log(hostPath, ['[Network Audit] COMPLETE on host']),
            guest: log(`${directory}/${native ? 'NetworkGuest' : 'network-guest'}.log`, ['[Network Audit] COMPLETE on guest']),
            client: log(`${directory}/${native ? 'ClientVerification' : 'client'}.log`, ['[Client Audit] Completed;', 'Creative inventory opened and rendered',
                'Actual disconnect restored every sound category and cleared movement/look/neck/flash state; player=null; level=null']) };
    }
    const filename = `coopmod-${loader}-3.1.1-port.1+mc${version}.jar`, destination = `${output}/${filename}`;
    copyFileSync(artifact, destination);
    if (digest(readFileSync(destination), 'sha512') !== sha512) throw new Error('Changed upload copy');
    files.push({ minecraft: version, loader, filename, bytes: bytes.length, sha256: digest(bytes), sha512,
        sourceBranch: `codex/minecraft-${version}`, sourceUrl: `https://github.com/MXUMX/Dap-ur-Homies-neoforged/tree/codex/minecraft-${version}`,
        java: 25, pal: pins[version].filename, palDownload: pins[version].page, exactPalVersionRequired: true,
        fabricApiRequired: !native, serverTests: 328, packagedStartupProfiles: true, finalClientNetworkRerun: version === '26.2' });
    matrix[key] = { artifact: preserve(artifact), sha512, changedProductionEntries: changed, development,
        serverResult: preserve(serverResultPath), profiles, clientNetwork };
}
const source = createHash('sha256');
for (const path of [...walk('src/main'), ...walk('src/versions'), ...walk('src/gameTest'), ...walk('src/verification'), ...walk('fabric/src'), ...walk('scripts'),
    'build.gradle', 'fabric/build.gradle', 'gradle.properties', 'settings.gradle', 'fabric/settings.gradle'].sort()) source.update(path + '\0').update(readFileSync(path)).update('\0');
const manifest = { prepared: new Date().toISOString(), version: '3.1.1-port.1', releaseType: 'beta', files,
    verification: { requiredServerTestsPerProfile: 328, currentPackagedServerProfiles: 6, finalFull132PhaseClientNetworkProfiles: 2,
        priorSixTarget321Test132PhaseCheckpoint: 'audit/slap-input-current-matrix.json', separateReconnectRerun: false, fullGameplayParityCertified: false },
    installationNote: 'Install only one matching loader JAR, on client and server, with Java 25 and the exact PAL 1.2.8 merged release; Fabric also needs Fabric API.' };
writeFileSync(`${output}/manifest.json`, JSON.stringify(manifest, null, 2) + '\n');
writeFileSync('release-manifest.json', JSON.stringify(manifest, null, 2) + '\n');
writeFileSync(`${output}/SHA256SUMS.txt`, files.map(file => `${file.sha256}  ${file.filename}`).join('\n') + '\n');
for (const path of ['CURSEFORGE_UPLOAD.md', 'RELEASE_NOTES_26X.md']) copyFileSync(path, `${output}/${path}`);
writeFileSync('audit/dap-item-handoff.json', JSON.stringify({ checked: new Date().toISOString(), sourceSha256: source.digest('hex'),
    scope: 'Final held-item boundary correction and six prepared beta JARs: six current 328-test development/installable server matrices and two full 26.2 client/network reruns',
    priorCheckpoint: preserve('audit/slap-input-current-matrix.json'), baseline: preserve('audit/dap-item-baselines.json'), matrix,
    releaseManifest: preserve('release-manifest.json'), fullGameplayParityCertified: false,
    limitations: ['The final binaries have a fresh complete client/network scenario on both 26.2 loaders only; other versions retain the prior full-scenario evidence for the immediately preceding binaries.',
        'All six final binaries pass current installable enabled/disabled/independent-QTE server profiles. Seven new callback cases seed charge age, not native preconfirmation keys.',
        'Optional add-ons, all lifecycle/observer/overlap paths, physical input and acoustic output are not fully certified. This is a beta handoff, not proof that every possible bug is fixed.',
        'PAL 1.2.8 is an exact runtime requirement. Later PAL releases require separate compatibility testing.'] }, null, 2) + '\n');
console.log(`Prepared ${files.length} verified beta JARs in ${output}; hashes and exact verification scope recorded.`);
