import { readFileSync, writeFileSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { join, basename } from 'node:path';

const digest = (value, algorithm = 'sha256') => createHash(algorithm).update(value).digest('hex');
const baselinePath = 'audit/modern-variant-verification.json';
const baseline = JSON.parse(readFileSync(baselinePath, 'utf8'));
const pins = JSON.parse(readFileSync('audit/pal-distributions.json', 'utf8')).releases;
const walk = directory => readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory()
    ? walk(join(directory, entry.name)) : [join(directory, entry.name)]);
const source = createHash('sha256');
for (const path of [...walk('src/main'), ...walk('src/versions'), ...walk('src/gameTest'), ...walk('src/verification'),
        ...walk('fabric/src'), ...walk('scripts'), 'build.gradle', 'fabric/build.gradle', 'gradle.properties',
        'settings.gradle', 'fabric/settings.gradle'].sort()) source.update(path + '\0').update(readFileSync(path)).update('\0');
const expectedCases = walk('src/gameTest/resources/data/coopmoves_tests/test_instance').map(path => {
    const test = JSON.parse(readFileSync(path, 'utf8'));
    const id = `coopmoves_tests:${basename(path, '.json')}`;
    if (test.type !== 'minecraft:function' || test.function !== id || !/^[a-z0-9_.:-]+$/.test(id)) throw new Error(`Unexpected test definition: ${path}`);
    return id;
}).sort();
if (new Set(expectedCases).size !== expectedCases.length) throw new Error('Duplicate test IDs');
const requiredTests = expectedCases.length + 1;
const markers = ['Packet codecs verified: 175', 'noGriefMode preserved terrain through six attack paths',
    ...['arm', 'combos', 'inputs', 'clashes', 'watchdog', 'cleanup', 'reentry', 'invalid_input'].map(name => `[Handshake Audit] ${name} passed`),
    ...['ground', 'movement', 'jump', 'mining', 'timeout', 'cleanup', 'targets', 'disabled'].map(name => `[Slap Bury Audit] ${name} passed`)];
function evidence(path, required = []) {
    const text = readFileSync(path, 'utf8');
    for (const marker of required) if (!text.includes(marker)) throw new Error(`Missing ${marker} in ${path}`);
    return { path, sha256: digest(text) };
}
function xmlEvidence(path, ids) {
    const query = [`count(//testcase) = ${ids.length}`, 'count(//failure | //error | //skipped) = 0',
        ...ids.map(id => `count(//testcase[@name='${id}']) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, path], { encoding: 'utf8' }).trim() !== 'true') {
        throw new Error(`Unexpected native XML cases or failures: ${path}`);
    }
    return { path, sha256: digest(readFileSync(path)), exactCaseSetVerified: true, cases: ids.length };
}
const matrix = {};
for (const target of ['26.1.2', '26.2', '26.3']) {
    const compact = target.replaceAll('.', '');
    const rootBuild = target === '26.2' ? 'build' : `build/versions/${target}`;
    const fabricBuild = `build/fabric/${target}`;
    const server = JSON.parse(readFileSync(`${fabricBuild}/packaged-server-audit/result.json`, 'utf8'));
    if (server.enabledRequiredTests !== requiredTests || server.modTests !== expectedCases.length || server.builtInTests !== 1
            || server.codecRoundTrips !== 175 || server.disabledGates !== 15 || server.disabledRequiredTests !== 1
            || !server.dedicatedServer || !server.developmentMainAndPalRemoved || !server.exactXmlCaseSetsVerified
            || server.palSha512 !== pins[target].sha512) throw new Error(`Incomplete packaged server result: ${target}`);
    for (const loader of ['neoforge', 'fabric']) {
        const key = `${loader}-${target}`;
        const previous = baseline.matrix[key];
        const sha512 = digest(readFileSync(previous.artifact), 'sha512');
        if (sha512 !== previous.sha512) throw new Error(`Production artifact changed since the client checkpoint: ${key}`);
        const build = loader === 'fabric' ? fabricBuild : rootBuild;
        const clientName = loader === 'fabric' ? 'client' : 'ClientVerification';
        const hostName = loader === 'fabric' ? 'network-host' : 'NetworkHost';
        const guestName = loader === 'fabric' ? 'network-guest' : 'NetworkGuest';
        const proof = {
            client: evidence(`${build}/packaged-audit/${clientName}.log`, ['[Client Audit] Completed;',
                'Wide/slim inherited clothing transforms verified', 'Native/extracted camera direction invariant verified',
                'PAL handshake animation instance verified', 'Slap-bury packets, movement freeze and native push-out suppression/recovery verified']),
            host: evidence(`${build}/packaged-audit/${hostName}.log`, ['[Network Audit] PASS:', '[Network Audit] COMPLETE on host',
                'Directional handshake input, streak, movement freeze and cancellation reached both clients',
                'Aerial slap burial, bound jump escape and creative mining rescue reached both clients']),
            guest: evidence(`${build}/packaged-audit/${guestName}.log`, ['[Network Audit] COMPLETE on guest'])
        };
        const packaged = JSON.parse(readFileSync(`${build}/packaged-audit/result.json`, 'utf8'));
        if (packaged.artifactSha512 !== sha512 || packaged.palSha512 !== pins[target].sha512
                || !packaged.client || !packaged.network || !packaged.developmentMainAndPalRemoved) throw new Error(`Stale client evidence: ${key}`);
        const serverProof = loader === 'fabric' ? {
            result: evidence(`${fabricBuild}/packaged-server-audit/result.json`),
            enabled: evidence(`${fabricBuild}/packaged-server-audit/enabled.log`, [...markers,
                `[Fabric Server Audit] Shared test functions registered: ${expectedCases.length}`,
                '[Fabric Server Audit] Dedicated-server origins and classpath verified', `All ${requiredTests} required tests passed`]),
            disabled: evidence(`${fabricBuild}/packaged-server-audit/disabled.log`, ['Packet codecs verified: 175',
                'Standalone sit command, receiver and maintenance verified; enableDap=false',
                '[Fabric Server Audit] Dedicated-server origins and classpath verified', 'All 1 required tests passed']),
            enabledXml: xmlEvidence(`${fabricBuild}/packaged-server-audit/enabled/reports/results.xml`, [...expectedCases, 'minecraft:always_pass']),
            disabledXml: xmlEvidence(`${fabricBuild}/packaged-server-audit/disabled/reports/results.xml`, ['coopmoves_tests:packet_codecs'])
        } : {
            packaged: evidence(`${rootBuild}/packaged-audit/GameTestServer.log`, [...markers,
                '[Packaged Audit] Origins verified; main and PAL loaded from installable jars', `All ${requiredTests} required tests passed`]),
            refactoredBootstrapRegression: evidence(`/private/tmp/dap-shared-server-neo${compact}-regression${target === '26.2' ? '2' : '1'}.log`,
                [...markers, `All ${requiredTests} required tests passed`, 'BUILD SUCCESSFUL']),
            disabled: evidence(`/private/tmp/dap-shared-bootstrap-neo${compact}-disabled.log`, ['Packet codecs verified: 175',
                'Standalone sit command, receiver and maintenance verified; enableDap=false', 'All 1 required tests passed', 'BUILD SUCCESSFUL'])
        };
        matrix[key] = { artifact: previous.artifact, sha512, productionIdenticalToPriorClientCheckpoint: true,
            requiredTests, modTests: expectedCases.length, builtInTests: 1, codecRoundTrips: 175,
            nativeHeadlessServer: true, packagedMainAndPalServer: true,
            disabledFeatureProfile: { disabledGates: 15, codecRoundTrips: 175, packaged: loader === 'fabric' },
            clientHarnessRecheckedAfterTestRefactor: target === '26.2', evidence: { ...proof, server: serverProof } };
        if (loader === 'fabric' && server.artifactSha512 !== sha512) throw new Error(`Server/client artifacts differ: ${target}`);
    }
}
writeFileSync('audit/server-suite-verification.json', JSON.stringify({ checked: new Date().toISOString(), sourceSha256: source.digest('hex'),
    priorClientCheckpoint: evidence(baselinePath), expectedModCases: expectedCases, matrix,
    fullGameplayParityCertified: false,
    limitations: ['The same mod/PAL jars were loaded through development loader launchers; a production Prism installer was not tested',
        'Server player fixtures retain native entity behavior but discard outbound transport',
        'Lifecycle tests post native NeoForge events or invoke native Fabric events, not full travel/death/respawn/reconnect playthroughs',
        'NeoForge packaged evidence on 26.1.2/26.3 is retained for production-identical jars; the refactored bootstrap also passed fresh development server runs',
        'Client/network harnesses were rerun on 26.2 after the test-only refactor; the other four profiles retain their artifact-matched checkpoint evidence',
        'Remaining gameplay branches, physical input, full audio, third observers, cross-loader multiplayer and optional add-ons still need verification']
}, null, 2) + '\n');
console.log('Verified shared native server suites and packaged Fabric enabled/disabled XML case sets on all three versions');
