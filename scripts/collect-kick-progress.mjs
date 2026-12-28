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
function checkRetained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && hash(value.storedPath) !== value.sha256) throw new Error('Changed prior evidence');
    for (const item of Object.values(value)) checkRetained(item);
}
if (process.argv.includes('--receiver-fixture')) {
    const base = 'build/fabric/26.2/packaged-audit';
    const log = readFileSync(`${base}/KickNormal-host.log`, 'utf8');
    if (!log.includes('AssertionError: variant=normal') || !log.includes('sawResult=false')) throw new Error('Missing receiver fixture failure');
    writeFileSync(`${output}/kick-receiver-fixture-red.json`, JSON.stringify({ checkedAt: new Date().toISOString(), expectedFailure: true,
        scope: 'Invalid test observer attempted to replace an already registered Fabric receiver. Native kick/damage/animation ran, but the observer never saw its result. Not a production packet-loss finding.',
        evidence: ['host', 'guest'].map(role => retain(`${base}/KickNormal-${role}.log`)),
        artifact: retain(`${base}/KickNormal-host/mods/coopmod-fabric-3.1.1-port.2+mc26.2.jar`) }, null, 2) + '\n');
    console.log('Retained test receiver fixture failure'); process.exit(0);
}
if (process.argv.includes('--keyboard-fixture')) {
    const base = 'build/versions/26.3/packaged-audit';
    const log = readFileSync(`${base}/KickShortHost.log`, 'utf8');
    if (!log.includes('AssertionError: variant=short') || !log.includes('pressed=false, released=false')) throw new Error('Missing keyboard fixture failure');
    writeFileSync(`${output}/kick-keyboard-fixture-red.json`, JSON.stringify({ checkedAt: new Date().toISOString(), expectedFailure: true,
        scope: 'Test injected GLFW numeric W/Control codes into SDL-based 26.3. No sprint or charge started. The earlier normal check used a non-K numeric binding. Corrected to version-native InputConstants and event keycodes; not a production movement or kick finding.',
        evidence: ['KickNormalHost', 'KickNormalGuest', 'KickShortHost', 'KickShortGuest'].map(name => retain(`${base}/${name}.log`)),
        artifact: retain(`${base}/KickShortHost/mods/coopmod-3.1.1-port.2+mc26.3.jar`) }, null, 2) + '\n');
    console.log('Retained test keyboard fixture failure'); process.exit(0);
}
if (process.argv.includes('--baseline')) {
    const base = 'build/packaged-audit';
    const chat = readFileSync(`${base}/KickChatBaselineHost.log`, 'utf8');
    const normal = readFileSync(`${base}/KickNormalBaselineHost.log`, 'utf8');
    const drop = readFileSync(`${base}/KickDropBaselineHost.log`, 'utf8');
    if (!chat.includes('PASS: full vanilla T dispatch opens chat') || !chat.includes('screen=ChatScreen, pressed=true')) throw new Error('Missing actual keyboard/chat baseline');
    if (!normal.includes('AssertionError: variant=normal, probe=false, state=NONE, pal=, firstPerson=true')) throw new Error('Missing normal-kick recovery negative');
    if (!drop.includes('AssertionError: variant=drop, probe=false, state=NONE, pal=, firstPerson=true')
        || !drop.includes('sawResult=true, hit=false, drop=true')) throw new Error('Missing drop-kick recovery/acknowledgement negative');
    const producer = json(`${output}/readyfive-matrix.json`).matrix['neoforge-26.2'].artifact;
    const artifact = `${base}/KickDropBaselineHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact) !== producer.sha256) throw new Error('Wrong kick baseline archive');
    const evidence = {};
    for (const label of ['KickChatBaseline', 'KickNormalBaseline', 'KickDropBaseline']) evidence[label] = ['Host', 'Guest'].map(role => retain(`${base}/${label}${role}.log`));
    writeFileSync(`${output}/kick-core-baseline.json`, JSON.stringify({ checkedAt: new Date().toISOString(), expectedFailure: true,
        artifact: retain(artifact), evidence, scope: 'Actual vanilla KeyboardHandler.keyPress on paired NeoForge 26.2 clients. Normal/drop recovery fails; single-player dropkick reports hit=false. T also opens chat.' }, null, 2) + '\n');
    console.log('Retained kick core baseline'); process.exit(0);
}
const baseline = json(`${output}/kick-core-baseline.json`); checkRetained(baseline);
const receiverFixture = json(`${output}/kick-receiver-fixture-red.json`); checkRetained(receiverFixture);
const keyboardFixture = json(`${output}/kick-keyboard-fixture-red.json`); checkRetained(keyboardFixture);
const previous = json(`${output}/readyfive-matrix.json`); checkRetained(previous);
const java = name => process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/${name}` : name;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path],
    { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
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
    const beforePath = previous.matrix[`${loader}-${target}`].artifact.storedPath;
    const before = entries(beforePath), after = entries(artifact.storedPath);
    const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    const requiredChanges = ['com/cooptest/KickHandler.class', 'com/cooptest/client/CoopAnimationHandler.class'];
    const allowedChanges = [...requiredChanges, 'com/cooptest/client/CoopAnimationHandler$AnimState.class'];
    if (!requiredChanges.every(path => changed.includes(path)) || changed.some(path => !allowedChanges.includes(path)))
        throw new Error(`Unrelated production change: ${changed}`);
    const stable = ['com.cooptest.KickHandler$KickStartPayload', 'com.cooptest.KickHandler$KickReleasePayload', 'com.cooptest.KickHandler$KickResultPayload',
        'com.cooptest.KickHandler$KickCooldownPayload', 'com.cooptest.KickHandler$KickChargeSyncPayload', 'com.cooptest.client.CoopAnimationHandler$AnimState'];
    const inspect = path => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, ...stable], { encoding: 'utf8' });
    if (inspect(beforePath) !== inspect(artifact.storedPath)) throw new Error('Kick payload or animation ordinal changed');
    const workflows = {};
    for (const variant of ['normal', 'short', 'drop']) {
        const label = `Kick${variant[0].toUpperCase()}${variant.slice(1)}`, resultPath = `${network}/${label}-result.json`, result = json(resultPath);
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
            || result.clients !== 2 || result.variant !== variant || result.chatProbe !== false || result.fullKeyboardDispatch !== true
            || result.testRebindK !== true || result.clocksSeeded !== false || result.sprintSeeded !== false || result.attackMotionSeeded !== false)
            throw new Error('Wrong kick native producer');
        const names = native ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
        const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const phases = [...host.matchAll(new RegExp(`\\[Kick Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(phases) !== JSON.stringify([-2, -1, 1, 2, 3])) throw new Error('Missing ordered kick phases');
            const active = host.split('\n').find(line => line.includes(`Verified phase 1 on ${role}:`));
            const recovered = host.split('\n').find(line => line.includes(`Verified phase 2 on ${role}:`));
            const final = host.split('\n').find(line => line.includes(`Verified phase 3 on ${role}:`));
            for (const text of [`state=${variant === 'drop' ? 'DROP_KICK' : 'KICK'},`, `pal=${variant === 'drop' ? 'drop_kick' : 'kick'},`, 'screen=none'])
                if (!active.includes(text)) throw new Error(`Missing active kick ${text}`);
            if (!recovered.includes('state=NONE, pal=, firstPerson=false, charging=false, cooldown=false, screen=none')) throw new Error('Incomplete kick recovery');
            if (role === 'AuditHost') {
                for (const text of ['sawResult=true, hit=true', `drop=${variant === 'drop'},`, `sawCharge=${variant !== 'normal'}`]) if (!final.includes(text)) throw new Error('Missing hit/charge acknowledgement');
                const duration = Number(active.match(/chargeMs=(\d+)/)?.[1]);
                if (!Number.isFinite(duration) || duration <= 0 || variant === 'drop' && duration < 3000 || variant === 'short' && duration >= 3000)
                    throw new Error('Wrong naturally measured charge duration');
            }
        }
        if (!host.includes(`[Kick Input] PASS: full keyboard ${variant}, damage, knockback=`)) throw new Error('Missing native server damage/knockback checks');
        workflows[variant] = { result: retain(resultPath), installs: names.map((name, index) => {
            const modPath = `${network}/${name}/mods/${basename(artifact.path)}`, palPath = `${network}/${name}/mods/${pal.filename}`, logPath = `${network}/${name}.log`;
            const log = readFileSync(logPath, 'utf8');
            if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512 || !log.includes('[Packaged Audit] Origins verified')
                || !log.includes(`[Kick Input] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!/.test(log)) throw new Error('Wrong or failed native installation');
            return { mod: retain(modPath), pal: retain(palPath), log: retain(logPath) };
        }) };
    }
    const server = native ? network : `${base}/packaged-server-audit`, serverResultPath = `${server}/${native ? 'server-result' : 'result'}.json`, serverResult = json(serverResultPath);
    if (serverResult.artifactSha512 !== sha512 || serverResult.palSha512 !== pal.sha512 || (serverResult.requiredTests ?? serverResult.enabledRequiredTests) !== ids.length
        || serverResult.codecRoundTrips !== 176 || serverResult.disabledRequiredTests !== 1 || serverResult.qteIndependentRequiredTests !== qte.length) throw new Error('Stale installed server suite');
    const profiles = [['enabled', native ? 'GameTestServer' : 'enabled', ids], ['disabled', native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', native ? 'QteIndependent' : 'qte-independent', qte]].map(([profile, name, ids]) => ({ profile, xml: xml(`${server}/${name}/${native ? 'results' : 'reports/results'}.xml`, ids) }));
    matrix[`${loader}-${target}`] = { artifact, sha512, changedProductionEntries: changed, workflows, serverResult: retain(serverResultPath), profiles };
}
writeFileSync(`${output}/kick-core-matrix.json`, JSON.stringify({ checkedAt: new Date().toISOString(), baseline: retain(`${output}/kick-core-baseline.json`),
    receiverFixture: retain(`${output}/kick-receiver-fixture-red.json`), keyboardFixture: retain(`${output}/kick-keyboard-fixture-red.json`), matrix,
    source: ['src/main/java/com/cooptest/KickHandler.java', 'src/main/java/com/cooptest/client/CoopAnimationHandler.java', 'src/gameTest/java/com/cooptest/gametest/KickInputAudit.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditKickReceiverMixin.java', 'src/gameTest/resources/coopmoves.tests.storage.mixins.json',
        '.audit-cache/upstream/fabric12111-cfr-0.152/com/cooptest/KickHandler.java', '.audit-cache/upstream/neoforge1211-cfr-0.152/com/cooptest/KickHandler.java',
        '.audit-cache/upstream/fabric12111-cfr-0.152/com/cooptest/client/CoopAnimationHandler.java',
        '.audit-cache/upstream/neoforge1211-cfr-0.152/com/cooptest/client/CoopAnimationHandler.java',
        'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-kick-progress.mjs'].map(retain),
    scope: 'Prepared creative-attacker/survival-target runway; one actual normal/short/full keyboard kick per installation, natural sprint and charge clocks, native damage/knockback, both-client PAL, first-person and cooldown recovery. K is explicitly rebound by the test; this does not resolve the inherited default T/chat conflict or certify physical OS input, misses, geometry/armor or every cancellation.' }, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} kick core targets, ${ids.length} installed cases per target`);
