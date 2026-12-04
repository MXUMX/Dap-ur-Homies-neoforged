import { readFileSync, writeFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname, join } from 'node:path';

const digest = (bytes, algorithm = 'sha256') => createHash(algorithm).update(bytes).digest('hex');
const json = path => JSON.parse(readFileSync(path, 'utf8'));
const walk = directory => readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory()
    ? walk(join(directory, entry.name)) : [join(directory, entry.name)]);
function sourceFingerprint() {
    const source = createHash('sha256');
    for (const path of [...walk('src/main'), ...walk('src/versions'), ...walk('src/gameTest'), ...walk('src/verification'), ...walk('fabric/src'), ...walk('scripts'),
        'build.gradle', 'fabric/build.gradle', 'gradle.properties', 'settings.gradle', 'fabric/settings.gradle'].sort()) source.update(path + '\0').update(readFileSync(path)).update('\0');
    return source.digest('hex');
}
function preserve(path) {
    const bytes = readFileSync(path), sha256 = digest(bytes), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) writeFileSync(storedPath, bytes, { flag: 'wx' });
    if (digest(readFileSync(storedPath)) !== sha256) throw new Error(`Changed cache: ${storedPath}`);
    return { path, storedPath, sha256, bytes: bytes.length };
}
function requireText(path, markers) {
    const text = readFileSync(path, 'utf8');
    for (const marker of markers) if (!text.includes(marker)) throw new Error(`Missing ${marker}: ${path}`);
    return text;
}
const checkedObjects = new Map();
let checkedBytes = 0;
function recheck(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && value.sha256) {
        if (!checkedObjects.has(value.storedPath)) {
            const bytes = readFileSync(value.storedPath), sha256 = digest(bytes);
            checkedObjects.set(value.storedPath, sha256); checkedBytes += bytes.length;
            if (sha256 !== value.sha256) throw new Error(`Changed retained evidence: ${value.storedPath}`);
            if (extname(value.storedPath) === '.json') recheck(JSON.parse(bytes));
        }
        if (checkedObjects.get(value.storedPath) !== value.sha256) throw new Error(`Inconsistent retained hash: ${value.storedPath}`);
    }
    for (const child of Object.values(value)) recheck(child);
}
function verifyXml(path, cases, failed = []) {
    const query = [`count(//testcase) = ${cases.length}`, `count(//failure) = ${failed.length}`, 'count(//error | //skipped) = 0',
        ...cases.map(id => `count(//testcase[@name='${id}']) = 1`),
        ...failed.map(id => `count(//testcase[@name='${id}']/failure) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, path], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error(`Incorrect exact native XML cases: ${path}`);
    return preserve(path);
}
const previousPath = 'audit/ordinary-slap-current-matrix.json', previous = json(previousPath);
const pins = json('audit/pal-distributions.json').releases;
if (process.argv.includes('--recheck')) {
    const report = json('audit/slap-input-progress.json'); recheck(report);
    if (report.sourceSha256 !== sourceFingerprint() || report.fullGameplayParityCertified !== false
        || report.newFull132PhaseMatrixRerun !== false || Object.keys(report.matrix).length !== 6
        || Object.values(report.probes).reduce((sum, value) => sum + Object.keys(value).length, 0) !== 14)
        throw new Error('Changed source or incorrect focused-report scope');
    console.log(`Read-only recheck: ${checkedObjects.size} retained objects / ${checkedBytes} bytes; source fingerprint matches; no historical collector replay claimed.`);
} else if (process.argv.includes('--capture-native-baseline')) {
    const directory = 'build/packaged-audit', label = 'SlapHeldCodOld', old = previous.matrix['neoforge-26.2'];
    const hostPath = `${directory}/${label}Host.log`, guestPath = `${directory}/${label}Guest.log`;
    const host = requireText(hostPath, ['[Packaged Audit] Origins verified', 'Verified step 129 on AuditHost: slap_flow_fish_idle;',
        'AssertionError: slap_flow_fish_charge;', 'anim=NONE/NONE, fp=false, charging=false, key=true']);
    requireText(guestPath, ['[Packaged Audit] Origins verified', 'AssertionError: slap_flow_fish_charge;']);
    if (host.includes('[Network Audit] COMPLETE on host') || host.includes('Verified step 130 on AuditHost:'))
        throw new Error('Native old-JAR baseline unexpectedly succeeded');
    const installations = {};
    for (const role of ['Host', 'Guest']) {
        const mods = `${directory}/${label}${role}/mods`, artifact = `${mods}/${basename(old.retainedArtifact.storedPath)}`;
        const pal = `${mods}/${pins['26.2'].filename}`, config = `${directory}/${label}${role}/config/coopmoves.json`;
        if (digest(readFileSync(artifact), 'sha512') !== old.sha512 || digest(readFileSync(pal), 'sha512') !== pins['26.2'].sha512
            || !json(config).enableDap || !json(config).enableSlap) throw new Error('Incorrect old-JAR native installation');
        installations[role] = { artifact: preserve(artifact), pal: preserve(pal), config: preserve(config),
            classpath: preserve(`${directory}/${label}${role}/launch-classpath.json`) };
    }
    const crashes = readdirSync(`${directory}/${label}Host/crash-reports`).filter(name => name.endsWith('.txt'));
    if (crashes.length !== 1) throw new Error('Ambiguous native baseline crash');
    const output = 'audit/slap-input-native-baseline.json';
    if (existsSync(output)) throw new Error('Refusing to replace retained baseline');
    writeFileSync(output, JSON.stringify({ checked: new Date().toISOString(),
        scope: 'Pre-fix installable NeoForge 26.2, actual bound-G held-COD input, two native loopback clients',
        artifactSha512: old.sha512, artifact: preserve(old.retainedArtifact.storedPath), installations,
        host: preserve(hostPath), guest: preserve(guestPath), crash: preserve(`${directory}/${label}Host/crash-reports/${crashes[0]}`),
        fixture: preserve('src/gameTest/java/com/cooptest/gametest/OrdinarySlapNetworkAudit.java'),
        driver: preserve('scripts/verify-packaged.gradle'), idlePhasePassed: 129, failedPhase: 130,
        nativeClientChargeEntryRejected: true, chargeClockSeeded: false, complete: false,
        limitations: ['This is a focused old-JAR regression reproduction, not a new full gameplay matrix.'] }, null, 2) + '\n');
    console.log(`Preserved ${output}`);
} else {
    const cases = walk('src/gameTest/resources/data/coopmoves_tests/test_instance').map(path => {
        const id = `coopmoves_tests:${basename(path, '.json')}`, test = json(path);
        if (test.type !== 'minecraft:function' || test.function !== id) throw new Error(`Incorrect test registration: ${path}`);
        return id;
    }).sort();
    if (cases.length !== 320 || new Set(cases).size !== 320) throw new Error('Unexpected expanded suite');
    const inputCases = cases.filter(id => id.startsWith('coopmoves_tests:slap_input_'));
    const baselinePath = 'audit/slap-input-baseline.json', baseline = json(baselinePath); recheck(baseline);
    const nativeRedPath = 'audit/slap-input-native-baseline.json', nativeRed = json(nativeRedPath); recheck(nativeRed);
    if (inputCases.length !== 21 || baseline.failures.length !== 15 || baseline.controls.length !== 6
        || baseline.artifactSha512 !== previous.matrix['neoforge-26.2'].sha512
        || nativeRed.artifactSha512 !== baseline.artifactSha512 || !nativeRed.nativeClientChargeEntryRejected
        || digest(readFileSync(baseline.fixture.path)) !== baseline.fixture.sha256)
        throw new Error('Incorrect slap input baselines');
    verifyXml(baseline.xml.storedPath, inputCases, baseline.failures);
    const failureQuery = baseline.failures.map(id => `count(//testcase[@name='${id}']/failure[contains(@message,'Slap input charge start was rejected:')]) = 1`).join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${failureQuery})`, baseline.xml.storedPath], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error('Baseline failed outside the charge-start gate');
    const environments = new Set();
    for (const id of inputCases) {
        const test = json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${id.split(':')[1]}.json`);
        const env = json(`src/gameTest/resources/data/coopmoves_tests/test_environment/${test.environment.split(':')[1]}.json`);
        if (env.type !== 'minecraft:all_of' || env.definitions.length !== 0) throw new Error('Non-isolated input case');
        environments.add(test.environment);
    }
    if (environments.size !== 21) throw new Error('Configuration-sensitive cases share an environment');
    const matrix = {}, probes = {};
    const java = '/Library/Java/JavaVirtualMachines/graalvm-25.1.3+9.1/Contents/Home/bin/java';
    const cp = json('build/packaged-audit/SlapHeldCodDapOffHost/launch-classpath.json').files.join(':');
    const entries = path => JSON.parse(execFileSync(java, ['--class-path', cp, 'scripts/InspectAuditJar.java', path],
        { encoding: 'utf8', timeout: 30000, maxBuffer: 16 * 1024 * 1024 }));
    const roots = ['ChargedDapHandler', 'SlapHandler', 'client/ChargedDapClientHandler'].map(name => `com/cooptest/${name}`);
    function collectProbe(key, directory, label, fish, enableDap, expectedSha512) {
        const [loader, version] = key.split('-'), resultPath = `${directory}/${label}-result.json`, result = json(resultPath);
        if (result.minecraft !== version || result.loader !== loader || result.fish !== fish || result.enableDap !== enableDap
            || result.artifactSha512 !== expectedSha512 || result.palSha512 !== pins[version].sha512
            || !result.developmentMainAndPalRemoved || JSON.stringify(result.phases) !== '[129,130,131,132]')
            throw new Error(`Incorrect held-fish native result: ${key}/${label}`);
        const installations = {};
        for (const role of ['Host', 'Guest']) {
            const base = `${directory}/${label}${role}`, mod = `${base}/mods/${basename(result.artifact)}`;
            const pal = `${base}/mods/${pins[version].filename}`, config = `${base}/config/coopmoves.json`;
            if (digest(readFileSync(mod), 'sha512') !== expectedSha512 || digest(readFileSync(pal), 'sha512') !== pins[version].sha512
                || json(config).enableDap !== enableDap || json(config).enableSlap !== true) throw new Error(`Incorrect installed probe: ${key}/${label}/${role}`);
            installations[role] = { mod: preserve(mod), pal: preserve(pal), config: preserve(config),
                classpath: loader === 'neoforge' ? preserve(`${base}/launch-classpath.json`)
                    : { retained: false, reason: 'The Fabric launcher filters loose main/Maven PAL and the runtime checks actual code origins; these runs did not emit a classpath JSON.' } };
        }
        const hostPath = `${directory}/${label}Host.log`, guestPath = `${directory}/${label}Guest.log`;
        const host = requireText(hostPath, ['[Packaged Audit] Origins verified', '[Network Audit] COMPLETE on host',
            'PASS: focused initially held-fish slap input',
            `Initially held-fish bound G charge/release, native reaction and PAL recovery passed; fish=${fish}; enableDap=${enableDap}`]);
        requireText(guestPath, ['[Packaged Audit] Origins verified', '[Network Audit] COMPLETE on guest']);
        for (const role of ['AuditHost', 'AuditGuest']) {
            const phases = [...host.matchAll(new RegExp(`\\[Network Audit\\] Verified step (\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(phases) !== '[129,130,131,132]') throw new Error(`Incorrect exact native phases: ${key}/${label}/${role}`);
            const line = phase => host.split(/\r?\n/).find(value => value.includes(`Verified step ${phase} on ${role}:`));
            for (const marker of ['pal=slap/', 'anim=SLAP/NONE', `fp=${role === 'AuditHost'}`, 'charging=false', 'key=false', 'screen=none'])
                if (!line(131).includes(marker)) throw new Error(`Missing native hit state ${marker}: ${key}/${role}`);
            for (const marker of ['pal=/, anim=NONE/NONE, fp=false', 'charging=false', 'key=false', 'screen=none'])
                if (!line(132).includes(marker)) throw new Error(`Missing native recovery ${marker}: ${key}/${role}`);
        }
        return { fish, enableDapAtStartup: enableDap, phases: [129, 130, 131, 132], chargeClockSeeded: false,
            localStorageProbe: result.localStorageProbe, result: preserve(resultPath), installations,
            host: preserve(hostPath), guest: preserve(guestPath) };
    }
    for (const version of ['26.1.2', '26.2', '26.3']) for (const loader of ['neoforge', 'fabric']) {
        const key = `${loader}-${version}`, native = loader === 'neoforge';
        const base = native ? version === '26.2' ? 'build' : `build/versions/${version}` : `build/fabric/${version}`;
        const directory = `${base}/packaged-audit`, result = json(`${directory}/SlapHeldCodDapOff-result.json`);
        const sha512 = digest(readFileSync(result.artifact), 'sha512');
        if (sha512 === previous.matrix[key].sha512 || sha512 !== result.artifactSha512) throw new Error(`Stale release: ${key}`);
        const oldJar = previous.matrix[key].retainedArtifact.storedPath;
        if (digest(readFileSync(oldJar), 'sha512') !== previous.matrix[key].sha512) throw new Error(`Changed preceding artifact: ${key}`);
        const oldEntries = entries(oldJar), currentEntries = entries(result.artifact);
        if (Object.keys(currentEntries).some(name => ['com/cooptest/gametest/', 'com/cooptest/verification/', 'com/cooptest/fabric/test/',
            'data/coopmoves_tests/', 'coopmoves.tests.storage.mixins.json'].some(prefix => name.startsWith(prefix)))) throw new Error(`Audit content leaked: ${key}`);
        const added = Object.keys(currentEntries).filter(name => !Object.hasOwn(oldEntries, name)).sort();
        const removed = Object.keys(oldEntries).filter(name => !Object.hasOwn(currentEntries, name));
        const changed = Object.keys(oldEntries).filter(name => oldEntries[name] !== currentEntries[name]);
        const scoped = name => roots.some(root => name === `${root}.class` || name.startsWith(`${root}$`));
        if (JSON.stringify(added) !== '["com/cooptest/ChargedDapHandler$SlapCharge.class"]' || removed.length || changed.some(name => !scoped(name)))
            throw new Error(`Unexpected release entry changes: ${key}/${changed}`);
        const serverBase = native ? `${base}/reports` : `${base}/run/server-gametest`;
        const xml = native ? `${serverBase}/ordinary-slap-server.xml` : `${serverBase}/reports/server-results.xml`;
        const log = native ? `${serverBase}/ordinary-slap-server.log` : `${serverBase}/logs/latest.log`;
        requireText(log, [`Minecraft ${version}`, 'All 321 required tests passed', 'Packet codecs verified: 175',
            ...inputCases.map(id => `[Slap Input Audit] ${id.split('slap_input_')[1]} passed`)]);
        matrix[key] = { artifact: result.artifact, sha512, retainedArtifact: preserve(result.artifact),
            developmentServerTests: 321, modTests: 320, codecRoundTrips: 175, installableServerSuiteRerun: false,
            development: { xml: verifyXml(xml, [...cases, 'minecraft:always_pass']), log: preserve(log) },
            changedEntries: changed, addedEntries: added, removedEntries: removed };
        probes[key] = { codDapOff: collectProbe(key, directory, 'SlapHeldCodDapOff', 'cod', false, sha512) };
        if (version === '26.2') for (const [label, fish] of [['Cod', 'cod'], ['Salmon', 'salmon'], ['Pufferfish', 'pufferfish'], ['TropicalFish', 'tropical_fish']])
            probes[key][`${fish}DapOn`] = collectProbe(key, directory, `SlapHeld${label}DapOn`, fish, true, sha512);
    }
    const official = {};
    for (const [name, root, slap] of [
        ['neoforge1211', '.audit-cache/upstream/neoforge1211-cfr-0.152/com/cooptest', 'SlapHandler.java'],
        ['fabric12111', '.audit-cache/upstream/fabric12111-cfr-0.152/com/cooptest', 'slap/SlapHandler.java']
    ]) {
        const client = `${root}/client/ChargedDapClientHandler.java`, server = `${root}/ChargedDapHandler.java`, release = `${root}/${slap}`;
        requireText(client, ['!client.player.getMainHandItem().isEmpty()']);
        requireText(server, ['!player.getMainHandItem().isEmpty()', '!CoopMovesConfig.get().enableDap']);
        requireText(release, ['Items.COD', 'Items.SALMON', 'Items.PUFFERFISH', 'Items.TROPICAL_FISH']);
        official[name] = { client: preserve(client), server: preserve(server), slap: preserve(release) };
    }
    const currentSources = Object.fromEntries(['ChargedDapHandler', 'SlapHandler', 'client/ChargedDapClientHandler'].map(name =>
        [name, preserve(`src/main/java/com/cooptest/${name}.java`)]));
    const fixtures = Object.fromEntries(['SlapInputTests', 'ChargedDapTests', 'OrdinarySlapNetworkAudit', 'NetworkVerification'].map(name =>
        [name, preserve(`src/gameTest/java/com/cooptest/gametest/${name}.java`)]));
    writeFileSync('audit/slap-input-progress.json', JSON.stringify({ checked: new Date().toISOString(),
        scope: 'Held-fish / dap-independent slap input: six 321-case development server suites; six focused installable COD two-client probes with daps disabled at startup; all four raw fish with daps enabled on both 26.2 loaders',
        sourceSha256: sourceFingerprint(), previousPackagedCheckpoint: preserve(previousPath),
        baseline: preserve(baselinePath), nativeBaseline: preserve(nativeRedPath), inputCases, matrix, probes,
        currentSources, fixtures, official,
        drivers: { neoforge: preserve('scripts/verify-packaged.gradle'), fabric: preserve('scripts/verify-fabric-packaged.gradle') },
        officialSourceProvenance: preserve('audit/upstream-perfect-source-recheck.json'),
        precedingCatalogRecheck: preserve('audit/upstream-recheck-20261203-ordinary.json'),
        newCatalogRefreshClaimed: false,
        fullGameplayParityCertified: false, newFull132PhaseMatrixRerun: false, newFullReconnectMatrixRerun: false,
        historicalCollectorsReplayed: false,
        limitations: ['The 321-case full suites use development server classes; actual installable JARs are separately tested through focused four-phase two-client probes, not a fresh full 132-phase/reconnect matrix.',
            'Server receiver cases seed charge age; the focused socket probes use actual bound-G input and unchanged charge, impact and animation clocks.',
            'All four raw fish are checked on all six server targets; native two-client probes cover all four only on 26.2 and COD only on 26.1.2/26.3.',
            'Programmatic bound keys and loopback sockets are not physical keyboard, Prism, acoustic, third-observer, cross-loader, optional-add-on or complete lifecycle certification.',
            'Test-only storage diagnostics are opted in per recorded probe; release JARs contain no audit mixins.'] }, null, 2) + '\n');
    console.log('Verified six 321-case development suites and fourteen focused installable held-fish probes; full gameplay parity remains open.');
}
