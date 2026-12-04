import { readFileSync, writeFileSync, mkdirSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { extname, basename } from 'node:path';
import { execFileSync } from 'node:child_process';

const initial = process.argv.includes('--initial-fixture');
const boundary = process.argv.includes('--boundary');
if (initial && boundary) throw new Error('Initial damage fixture and later boundary baseline are separate scopes');
const root = boundary ? 'build/ordinary-slap-boundary-baseline' : 'build/ordinary-slap-baseline';
const prefix = boundary ? 'slap_boundary_' : 'ordinary_slap_';
const json = path => JSON.parse(readFileSync(path, 'utf8'));
const digest = (value, algorithm = 'sha256') => createHash(algorithm).update(value).digest('hex');
const previous = json('audit/strong-disconnect-current-matrix.json').matrix['neoforge-26.2'];
if (initial && readFileSync('src/main/java/com/cooptest/SlapHandler.java', 'utf8').includes('queueImpact'))
    throw new Error('The initial fixture/source snapshot is historical; do not recreate it from the fixed tree');
const result = json(`${root}/result.json`);
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.startsWith(prefix))
    .map(name => `coopmoves_tests:${basename(name, '.json')}`).sort();
const controls = (boundary ? ['mounted_victim'] : ['weak_complete', 'front_complete', 'fish_complete', 'missing_victim', ...initial ? [] : ['aerial_complete']])
    .map(name => `coopmoves_tests:${prefix}${name}`).sort();
const failures = cases.filter(id => !controls.includes(id));
const same = (a, b) => JSON.stringify([...a].sort()) === JSON.stringify([...b].sort());
if (cases.length !== (boundary ? 7 : 26) || !same(result.reproducedCases, failures) || !same(result.positiveControls, controls)
    || result.artifactSha512 !== previous.sha512 || digest(readFileSync(result.artifact), 'sha512') !== previous.sha512
    || digest(readFileSync(`${root}/mods/${basename(result.artifact)}`), 'sha512') !== previous.sha512
    || result.exit !== failures.length || !initial && !result.fixedFailureOracle
    || !result.exactXmlCaseSetVerified || !result.installableBaseline || !result.developmentMainAndPalRemoved)
    throw new Error('Incorrect ordinary slap baseline');
const query = [`count(//testcase) = ${cases.length}`, `count(//failure) = ${failures.length}`, 'count(//error | //skipped) = 0',
    ...cases.map(id => `count(//testcase[@name='${id}']) = 1`), ...failures.map(id => `count(//testcase[@name='${id}']/failure) = 1`)].join(' and ');
if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, `${root}/results.xml`], { encoding: 'utf8' }).trim() !== 'true')
    throw new Error('Incorrect ordinary slap baseline XML');
const log = readFileSync(`${root}/baseline.log`, 'utf8');
if (!log.includes('[Packaged Audit] Origins verified') || initial && !log.includes('Aerial slap damage changed: 20.0')) throw new Error('Missing baseline markers');
mkdirSync('.audit-cache/objects', { recursive: true });
function preserve(path, bytes = readFileSync(path), extension = extname(path)) {
    const sha256 = digest(bytes), storedPath = `.audit-cache/objects/${sha256}${extension}`;
    if (!existsSync(storedPath)) writeFileSync(storedPath, bytes, { flag: 'wx' });
    if (digest(readFileSync(storedPath)) !== sha256) throw new Error(`Corrupt retained object ${storedPath}`);
    return { path, storedPath, sha256, bytes: bytes.length };
}
const javaHome = '/Library/Java/JavaVirtualMachines/graalvm-25.1.3+9.1/Contents/Home';
const minecraft = '/Users/mx/.gradle/caches/neoformruntime/artifacts/minecraft_26.2_client.jar';
const nativeBytecode = execFileSync(`${javaHome}/bin/javap`, ['-c', '-p', '-classpath', minecraft,
    'net.minecraft.server.level.ServerPlayer', 'net.minecraft.server.network.ServerGamePacketListenerImpl', 'net.minecraft.server.level.ServerLevel'],
    { maxBuffer: 4 * 1024 * 1024 });
const report = { checked: new Date().toISOString(), scope: initial ? 'Initial test fixture diagnostics, not twenty-two established gameplay defects'
    : boundary ? 'Pinned installable aerial-look/handoff baseline with six failures and a mounted-victim control'
        : 'Pinned installable baseline with fixed failure oracle and five completion/missing-target controls',
    installableArtifactSha512: result.artifactSha512, failedCases: failures, controls,
    gameplayFailures: failures.filter(id => id !== 'coopmoves_tests:ordinary_slap_aerial_complete'),
    initialAerialDamageFixtureFailure: initial, exactXmlCaseSetVerified: true,
    result: preserve(`${root}/result.json`), log: preserve(`${root}/baseline.log`), xml: preserve(`${root}/results.xml`),
    artifact: preserve(result.artifact), installedArtifact: preserve(`${root}/mods/${basename(result.artifact)}`),
    fixture: preserve(`src/gameTest/java/com/cooptest/gametest/${boundary ? 'OrdinarySlapBoundaryTests' : 'OrdinarySlapTests'}.java`),
    preFixSource: initial ? preserve('src/main/java/com/cooptest/SlapHandler.java') : json('audit/ordinary-slap-initial-fixture-red.json').preFixSource,
    nativeGameBytecode: preserve('minecraft-26.2-slap-fixture-bytecode.txt', nativeBytecode, '.txt'),
    officialSources: [preserve('.audit-cache/upstream/neoforge1211-cfr-0.152/com/cooptest/SlapHandler.java'),
        preserve('.audit-cache/upstream/fabric12111-cfr-0.152/com/cooptest/slap/SlapHandler.java')],
    limitations: ['Direct public slap-release entry, not the complete bound-G charge/release or held-fish input workflow.',
        'Logout is the native registered event boundary; identity/dimension tests replace fixture lookup entries, not actual socket reconnect or world travel.',
        initial ? 'Aerial completion reached impact/look release but retained 20 health; fixture loading/PVP conditions require diagnosis before claiming a gameplay defect.'
            : 'The aerial fixture explicitly acknowledges native client loading before damage; it does not change production damage or bypass native PVP checks.',
        'This negative baseline is NeoForge 26.2 only, not a passing six-target runtime certification.'] };
if (digest(readFileSync(report.preFixSource.storedPath)) !== report.preFixSource.sha256) throw new Error('Retained pre-fix source changed');
const output = initial ? 'audit/ordinary-slap-initial-fixture-red.json' : boundary ? 'audit/ordinary-slap-boundary-baseline.json' : 'audit/ordinary-slap-baseline.json';
writeFileSync(output, JSON.stringify(report, null, 2) + '\n');
console.log(`Retained ${failures.length} failing and ${controls.length} passing baseline cases: ${output}`);
