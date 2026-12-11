import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname } from 'node:path';

const output = 'dist/3.1.1-port.2';
const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error('Changed retained evidence');
    return { path, storedPath, sha256 };
}
if (process.argv.includes('--guard-red')) {
    const base = 'build/packaged-audit', xml = `${base}/GameTestServer/results.xml`, artifact = `${base}/GameTestServer/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    const expression = "boolean(count(//testcase)=367 and count(//failure)=1 and count(//error | //skipped)=0 and count(//testcase[@name='coopmoves_tests:clap_busy_ready']/failure)=1 and count(//testcase[@name='coopmoves_tests:clap_idle'])=1 and count(//testcase[@name='coopmoves_tests:clap_idle']/failure)=0)";
    if (execFileSync('xmllint', ['--nonet', '--xpath', expression, xml], { encoding: 'utf8' }).trim() !== 'true') throw new Error('Wrong clap guard baseline case set');
    if (hash(artifact) !== json(`${output}/mario-core-matrix.json`).matrix['neoforge-26.2'].artifact.sha256) throw new Error('Wrong guard baseline archive');
    writeFileSync(`${output}/clap-guard-red.json`, JSON.stringify({ checkedAt: new Date().toISOString(), expectedFailure: true,
        artifact: retain(artifact), xml: retain(xml), log: retain(`${base}/GameTestServer.log`),
        scope: 'Registered C2S receiver fixtures on the actual preceding packaged server: idle clap passes, busy-ready clap incorrectly broadcasts CLAP. 366 pass/one fail. Seeded players/pose, not a native key-input playthrough.' }, null, 2) + '\n');
    console.log('Retained clap busy-guard negative'); process.exit(0);
}
if (process.argv.includes('--animal-red')) {
    const base = 'build/packaged-audit', log = `${base}/ClapCoreHost.log`;
    if (!readFileSync(log, 'utf8').includes('Strong clap did not frighten/move the native animal')) throw new Error('Missing animal diagnostic baseline');
    writeFileSync(`${output}/clap-animal-diagnostic.json`, JSON.stringify({ checkedAt: new Date().toISOString(),
        artifact: retain(`${base}/ClapCoreHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`),
        evidence: ['Host', 'Guest'].map(role => retain(`${base}/ClapCore${role}.log`)),
        scope: 'First native animal fixture failed after all three clap tiers. Cause not established by this run.' }, null, 2) + '\n');
    console.log('Retained initial animal diagnostic'); process.exit(0);
}
function checkRetained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && hash(value.storedPath) !== value.sha256) throw new Error('Changed prior evidence');
    for (const item of Object.values(value)) checkRetained(item);
}
if (process.argv.includes('--animal-trace')) {
    const base = 'build/packaged-audit', log = `${base}/ClapRemovalTraceHost.log`;
    const trace = readFileSync(log, 'utf8');
    if (!trace.includes('Animal removal: UNLOADED_TO_CHUNK') || !trace.includes('PersistentEntitySectionManager.unloadEntity')) throw new Error('Missing authoritative fixture-unload trace');
    writeFileSync(`${output}/clap-animal-fixture-trace.json`, JSON.stringify({ checkedAt: new Date().toISOString(),
        evidence: ['Host', 'Guest'].map(role => retain(`${base}/ClapRemovalTrace${role}.log`)),
        scope: 'Passive setRemoved trace proves initial cow fixture unloaded to chunk before strong clap; move creation after terrain/grounded preflight, not a gameplay fear change.' }, null, 2) + '\n');
    console.log('Retained animal fixture-unload trace'); process.exit(0);
}
if (process.argv.includes('--animal-noai')) {
    const base = 'build/packaged-audit', log = readFileSync(`${base}/ClapCoreHost.log`, 'utf8');
    if (!log.includes('Animal impulse: (0.0, 0.35, 0.55)') || !log.includes('tracked=true, inFearQuery=true')
        || !log.includes('Strong clap did not frighten/move the native animal')) throw new Error('Missing NoAI movement diagnostic');
    writeFileSync(`${output}/clap-animal-noai-diagnostic.json`, JSON.stringify({ checkedAt: new Date().toISOString(),
        evidence: ['Host', 'Guest'].map(role => retain(`${base}/ClapCore${role}.log`)),
        scope: 'Tracked NoAI cow receives correct native fear impulse, but displacement assertion fails. Subsequent fixture uses ordinary AI, with gameplay unchanged.' }, null, 2) + '\n');
    console.log('Retained NoAI animal diagnostic'); process.exit(0);
}
if (process.argv.includes('--aim-red')) {
    const base = 'build/fabric/26.3/packaged-audit', log = readFileSync(`${base}/ClapCore-host.log`, 'utf8');
    if (!log.includes('Native Todo ray did not select the prepared target') || !log.includes('Verified phase 7 on AuditHost:')
        || !log.includes('yaw=-24.345455') || !log.includes('"targetId":-1')) throw new Error('Missing rotated-aim fixture diagnostic');
    writeFileSync(`${output}/clap-aim-fixture-diagnostic.json`, JSON.stringify({ checkedAt: new Date().toISOString(),
        artifact: retain(`${base}/ClapCore-host/mods/coopmod-fabric-3.1.1-port.2+mc26.3.jar`),
        evidence: ['host', 'guest'].map(role => retain(`${base}/ClapCore-${role}.log`)),
        scope: 'Fabric 26.3 claps pass, but actual local yaw drifts to -24.345455 rather than the prepared -90; native ray misses. Subsequent fixture maintains explicit local aim and waits before requesting the swap. The source of the drift is not independently attributed.' }, null, 2) + '\n');
    console.log('Retained rotated-aim fixture diagnostic'); process.exit(0);
}
const previous = json(`${output}/mario-core-matrix.json`), guard = json(`${output}/clap-guard-red.json`);
checkRetained(previous); checkRetained(guard);
const java = name => process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/${name}` : name;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path], { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
    .map(name => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function).sort();
const ids = [...cases, 'minecraft:always_pass'], qte = cases.filter(name => name.startsWith('coopmoves_tests:qte_routing_'));
function xml(path, expected) {
    const expression = [`count(//testcase) = ${expected.length}`, 'count(//failure | //error | //skipped) = 0',
        ...expected.map(id => `count(//testcase[@name='${id}']) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${expression})`, path], { encoding: 'utf8' }).trim() !== 'true') throw new Error(`Wrong installed cases: ${path}`);
    return retain(path);
}
const matrix = {};
for (const target of process.argv.includes('--all') ? ['26.1.2', '26.2', '26.3'] : ['26.2']) for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', base = native ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
    const network = `${base}/packaged-audit`, pal = json('audit/pal-distributions.json').releases[target];
    const artifact = retain(`${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), sha512 = hash(artifact.storedPath, 'sha512');
    const beforePath = previous.matrix[`${loader}-${target}`].artifact.storedPath, before = entries(beforePath), after = entries(artifact.storedPath);
    const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    if (!changed.includes('com/cooptest/ClapHandler.class') || changed.some(path => path !== 'com/cooptest/ClapHandler.class')) throw new Error(`Unrelated production change: ${changed}`);
    const inspect = path => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path,
        'com.cooptest.ClapHandler$ClapRequestPayload', 'com.cooptest.ClapHandler$TodoRightClickPayload', 'com.cooptest.client.CoopAnimationHandler$AnimState'], { encoding: 'utf8' });
    if (inspect(beforePath) !== inspect(artifact.storedPath)) throw new Error('Clap payloads or animation ordinals changed');
    const resultPath = `${network}/ClapCore-result.json`, result = json(resultPath);
    if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
        || result.clients !== 2 || !result.boundV || !result.startTickInput || !result.todoEffectFixture || !result.rawMousePollShim || !result.fixedAimFixture
        || result.clocksSeeded !== false || result.targetsSeeded !== false || result.swapPositionsSeeded !== false
        || JSON.stringify(result.phases) !== JSON.stringify(Array.from({ length: 17 }, (_, i) => i + 1))) throw new Error('Wrong native clap producer');
    const names = native ? ['ClapCoreHost', 'ClapCoreGuest'] : ['ClapCore-host', 'ClapCore-guest'];
    const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
    const effects = [...host.matchAll(/\[Clap Input\] Effect: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
    if (effects.length !== 9 || effects.some(e => e.delay !== [5, 3, 2][e.tier] || e.ticks < e.delay - 1 || e.ticks > e.delay
        || (e.gapMs < 0 || e.gapMs > 600 ? 0 : e.gapMs > 200 ? 1 : 2) !== e.tier)) throw new Error('Wrong actual clap tier/effect timing');
    for (const [phase, tiers] of [[1, [0]], [3, [0, 1, 2]], [5, [0, 0]], [8, [0]], [11, [0]], [14, [0]]]) {
        if (JSON.stringify(effects.filter(e => e.phase === phase).map(e => e.tier).sort()) !== JSON.stringify(tiers)) throw new Error('Wrong native clap requests');
    }
    if (effects.filter(e => e.actor === 'AuditHost').length !== 8 || effects.filter(e => e.actor === 'AuditGuest').length !== 1
        || !effects.some(e => e.phase === 5 && e.sync)) throw new Error('Missing native synchronized clap');
    const aim = [...host.matchAll(/\[Clap Input\] Aim: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
    if (JSON.stringify(aim.map(e => e.phase)) !== '[8,11,14]' || aim.some(e => e.targetId < 0 || e.targetId !== e.expectedId)) throw new Error('Missing actual Todo ray targeting');
    for (const role of ['AuditHost', 'AuditGuest']) {
        const phases = [...host.matchAll(new RegExp(`\\[Clap Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
        if (JSON.stringify(phases) !== JSON.stringify([-2, -1, ...result.phases])) throw new Error('Missing ordered clap client phases');
        const line = phase => host.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`));
        if (!line(3).includes('pal=[clap_strong, ],') || !line(3).includes('seenBits=7') || !line(5).includes('pal=[clap, clap], firstPerson=true')) throw new Error('Missing native clap PAL/tier observations');
        for (const phase of [2, 4, 6, 9, 12, 15, 17]) if (!line(phase).includes('state=NONE, pal=[, ], firstPerson=false')) throw new Error('Clap did not recover');
        for (const phase of [1, 3, 5, 8, 11, 14]) if (role === 'AuditHost' && !line(phase).includes('pulsed=true')) throw new Error('Missing actual bound V');
        if (!line(17).includes('host=(4.5, 81.0, 0.5), guest=(8.5, 81.0, 0.5), stand=(0.5, 81.0, 0.5)')) throw new Error('Todo swap positions changed');
    }
    if (!host.includes('[Clap Input] PASS: native V normal/medium/fast tiers, synchronized effects, animal fear, grounded Todo swap, RMB two-target swap and recovery; effects=9')) throw new Error('Missing native clap completion');
    const displacement = Number(host.match(/Animal displacement: ([\d.Ee+-]+), feared=true, alive=true/)?.[1]);
    if (!Number.isFinite(displacement) || displacement < .5 || !host.includes('tracked=true, inFearQuery=true')) throw new Error('Missing native animal movement');
    const installs = names.map((name, index) => {
        const modPath = `${network}/${name}/mods/${basename(artifact.path)}`, palPath = `${network}/${name}/mods/${pal.filename}`, logPath = `${network}/${name}.log`, log = readFileSync(logPath, 'utf8');
        if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512 || !log.includes('[Packaged Audit] Origins verified')
            || !log.includes(`[Clap Input] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!/.test(log)) throw new Error('Wrong or failed native clap installation');
        return { mod: retain(modPath), pal: retain(palPath), log: retain(logPath) };
    });
    const server = native ? network : `${base}/packaged-server-audit`, serverResultPath = `${server}/${native ? 'server-result' : 'result'}.json`, serverResult = json(serverResultPath);
    if (serverResult.artifactSha512 !== sha512 || serverResult.palSha512 !== pal.sha512 || (serverResult.requiredTests ?? serverResult.enabledRequiredTests) !== ids.length
        || serverResult.codecRoundTrips !== 176 || serverResult.disabledRequiredTests !== 1 || serverResult.qteIndependentRequiredTests !== qte.length) throw new Error('Stale installed-server suite');
    const profiles = [['enabled', native ? 'GameTestServer' : 'enabled', ids], ['disabled', native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', native ? 'QteIndependent' : 'qte-independent', qte]].map(([profile, name, expected]) => ({ profile,
            xml: xml(`${server}/${name}/${native ? 'results' : 'reports/results'}.xml`, expected),
            log: retain(`${server}/${name}.log`) }));
    matrix[`${loader}-${target}`] = { artifact, sha512, changedProductionEntries: changed, result: retain(resultPath), effects, aim, animalDisplacement: displacement, installs, serverResult: retain(serverResultPath), profiles };
}
writeFileSync(`${output}/clap-core-matrix.json`, JSON.stringify({ checkedAt: new Date().toISOString(), matrix,
    guardBaseline: retain(`${output}/clap-guard-red.json`), animalDiagnostic: retain(`${output}/clap-animal-diagnostic.json`),
    animalFixtureTrace: retain(`${output}/clap-animal-fixture-trace.json`),
    animalNoAiDiagnostic: retain(`${output}/clap-animal-noai-diagnostic.json`),
    aimFixtureDiagnostic: retain(`${output}/clap-aim-fixture-diagnostic.json`),
    source: ['src/main/java/com/cooptest/ClapHandler.java', 'src/gameTest/java/com/cooptest/gametest/ClapInputAudit.java',
        'src/gameTest/java/com/cooptest/gametest/ClapTests.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditClapEffectMixin.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditClapServerMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditClapAnimalMixin.java', 'scripts/verify-packaged.gradle',
        'src/gameTest/resources/coopmoves.tests.storage.mixins.json', 'src/main/java/com/cooptest/GrabInputHandler.java',
        'src/main/java/com/cooptest/TestCoopClient.java', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-clap-progress.mjs',
        '.audit-cache/upstream/neoforge1211-cfr-0.152/com/cooptest/ClapHandler.java',
        '.audit-cache/upstream/fabric12111-cfr-0.152/com/cooptest/ClapHandler.java',
        ...['clap_idle', 'clap_busy_ready'].flatMap(name => ['test_instance', 'test_environment'].map(type => `src/gameTest/resources/data/coopmoves_tests/${type}/${name}.json`))].map(retain),
    scope: 'Bound V normal/medium/fast claps and recovery, two-player synchronization, native animal reaction, real ray-selected grounded self/target and RMB two-target Todo swaps. Prepared arena/entities/aim and granted Todo prerequisite; no seeded action clocks, targets or swapped positions. Programmatic key mappings and raw-RMB poll shim, not physical OS input. Earned effect, airborne slide/kick, acoustic/pixel output and lifecycle combinations remain separate checks.' }, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} clap targets, ${ids.length} installed cases per target`);
