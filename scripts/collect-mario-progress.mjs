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
const base262 = 'build/packaged-audit';
const launches = log => [...log.matchAll(/\[Mario Input\] Launch (\d+): accepted=\(([^)]+)\), impulse=\(([^)]+)\), applied=\(([^)]+)\)/g)]
    .map(match => ({ number: Number(match[1]), accepted: match[2].split(', ').map(Number), impulse: match[3].split(', ').map(Number), applied: match[4].split(', ').map(Number) }));
if (process.argv.includes('--baseline')) {
    const control = readFileSync(`${base262}/MarioMissBaselineHost.log`, 'utf8');
    const negative = readFileSync(`${base262}/MarioMotionBaselineHost.log`, 'utf8');
    const timing = readFileSync(`${base262}/MarioInputTimingRedGuest.log`, 'utf8');
    const samples = launches(negative);
    if (!control.includes('PASS: out-of-range Space control; requests=0, launches=0') || samples.length !== 2
        || samples.some(sample => sample.accepted[0] <= .05 || sample.applied[0] !== 0 || sample.applied[1] !== .68)
        || !negative.includes('Mario horizontal movement was not preserved') || !negative.includes('Verified phase 5 on AuditGuest:')) throw new Error('Missing native Mario momentum negative');
    if (!timing.includes('startTick=false') || !timing.includes('Native head check: matched=false, position=(1.8186135413342395, 83.53584062504456, 0.5)')) throw new Error('Missing input-timing fixture finding');
    const artifactPath = `${base262}/MarioMotionBaselineHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifactPath) !== json(`${output}/fallcatch-core-matrix.json`).matrix['neoforge-26.2'].artifact.sha256) throw new Error('Wrong preceding Mario archive');
    writeFileSync(`${output}/mario-core-baseline.json`, JSON.stringify({ checkedAt: new Date().toISOString(), expectedFailure: true,
        artifact: retain(artifactPath), samples,
        evidence: ['MarioMissBaseline', 'MarioHitBaseline', 'MarioInputTimingRed', 'MarioMotionBaseline'].flatMap(label => ['Host', 'Guest'].map(role => retain(`${base262}/${label}${role}.log`))),
        scope: 'Original JAR completes two natural W/Space bounces, both PAL roles and recovery, but sets accepted horizontal movement to zero. Out-of-range control sends nothing. Separate END-input fixture checks head too early; first uninstrumented timeout is not independently attributed.' }, null, 2) + '\n');
    console.log('Retained native Mario baseline and timing fixture finding'); process.exit(0);
}
const baseline = json(`${output}/mario-core-baseline.json`); checkRetained(baseline);
const previous = json(`${output}/fallcatch-core-matrix.json`); checkRetained(previous);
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
    if (!changed.includes('com/cooptest/MarioJumpHandler.class') || changed.some(path => !['com/cooptest/MarioJumpHandler.class', 'com/cooptest/MarioJumpHandler$MarioJumpRequestPayload.class'].includes(path)))
        throw new Error(`Unrelated production change: ${changed}`);
    const inspect = path => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path,
        'com.cooptest.MarioJumpHandler$MarioJumpRequestPayload', 'com.cooptest.client.CoopAnimationHandler$AnimState'], { encoding: 'utf8' });
    if (inspect(beforePath) !== inspect(artifact.storedPath)) throw new Error('Mario payload or animation ordinals changed');
    const workflows = {};
    for (const miss of [false, true]) {
        const label = miss ? 'MarioMiss' : 'MarioHit', resultPath = `${network}/${label}-result.json`, result = json(resultPath);
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
            || result.clients !== 2 || result.miss !== miss || !result.vanillaForwardAndJump || !result.startTickInput
            || result.bounceMotionSeeded !== false || result.clocksSeeded !== false || result.repeatCooldownReset !== false
            || JSON.stringify(result.phases) !== '[1,2,3,4,5]') throw new Error('Wrong native Mario producer');
        const names = native ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`], host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
        const samples = launches(host);
        if (samples.length !== (miss ? 0 : 2)) throw new Error('Wrong Mario launch count');
        for (const sample of samples) if (sample.accepted.some(value => !Number.isFinite(value)) || sample.applied.some(value => !Number.isFinite(value))
            || Math.hypot(sample.accepted[0], sample.accepted[2]) < .05 || Math.abs(sample.applied[1] - .68) > .000001
            || Math.hypot(sample.accepted[0] - sample.applied[0], sample.accepted[2] - sample.applied[2]) > .000001) throw new Error('Mario momentum changed');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const phases = [...host.matchAll(new RegExp(`\\[Mario Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(phases) !== '[-2,-1,1,2,3,4,5]') throw new Error('Missing ordered Mario phases');
            const line = phase => host.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`));
            for (const phase of [1, 4]) if (!miss && !line(phase).includes('jumperState=MARIO_JUMP, targetState=POP, pal=[jumpmario, pop]')) throw new Error('Missing both Mario PAL roles');
            for (const phase of [2, 5]) {
                if (!line(phase).includes('jumperState=NONE, targetState=NONE, pal=[, ], firstPerson=false')) throw new Error('Mario failed to recover');
                const peak = Number(line(phase).match(/peakY=([\d.]+)/)?.[1]);
                if (!Number.isFinite(peak) || (miss ? peak > 84.1 : peak <= 84.5)) throw new Error('Wrong actual bounce trajectory');
            }
            if (role === 'AuditGuest') for (const phase of [1, 4]) if (!line(phase).includes(`pressed=true, released=true, sends=${miss ? 0 : phase === 1 ? 1 : 2}`)) throw new Error('Mario did not use actual jump input');
        }
        if (!host.includes(`[Mario Input] PASS: ${miss ? 'out-of-range Space control; requests=0, launches=0' : 'native W/Space head bounce, repeat, both PAL roles, landing/recovery and horizontal momentum; requests=2, launches=2'}`)) throw new Error('Missing native Mario completion');
        workflows[miss ? 'outOfRange' : 'bounce'] = { result: retain(resultPath), samples, installs: names.map((name, index) => {
            const modPath = `${network}/${name}/mods/${basename(artifact.path)}`, palPath = `${network}/${name}/mods/${pal.filename}`, logPath = `${network}/${name}.log`, log = readFileSync(logPath, 'utf8');
            if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512 || !log.includes('[Packaged Audit] Origins verified')
                || !log.includes(`[Mario Input] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!/.test(log)) throw new Error('Wrong or failed native Mario installation');
            const checks = [...log.matchAll(/Native head check: matched=(true|false)/g)].map(match => match[1]);
            if (index === 1 && JSON.stringify(checks) !== JSON.stringify([!miss, !miss].map(String))) throw new Error('Wrong native client geometry checks');
            return { mod: retain(modPath), pal: retain(palPath), log: retain(logPath) };
        }) };
    }
    const server = native ? network : `${base}/packaged-server-audit`, serverResultPath = `${server}/${native ? 'server-result' : 'result'}.json`, serverResult = json(serverResultPath);
    if (serverResult.artifactSha512 !== sha512 || serverResult.palSha512 !== pal.sha512 || (serverResult.requiredTests ?? serverResult.enabledRequiredTests) !== ids.length
        || serverResult.codecRoundTrips !== 176 || serverResult.disabledRequiredTests !== 1 || serverResult.qteIndependentRequiredTests !== qte.length) throw new Error('Stale installed-server suite');
    const profiles = [['enabled', native ? 'GameTestServer' : 'enabled', ids], ['disabled', native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', native ? 'QteIndependent' : 'qte-independent', qte]].map(([profile, name, ids]) => ({ profile, xml: xml(`${server}/${name}/${native ? 'results' : 'reports/results'}.xml`, ids) }));
    matrix[`${loader}-${target}`] = { artifact, sha512, changedProductionEntries: changed, workflows, serverResult: retain(serverResultPath), profiles };
}
writeFileSync(`${output}/mario-core-matrix.json`, JSON.stringify({ checkedAt: new Date().toISOString(), matrix, baseline: retain(`${output}/mario-core-baseline.json`),
    source: ['src/main/java/com/cooptest/MarioJumpHandler.java', 'src/main/java/com/cooptest/client/MarioJumpClientHandler.java',
        'src/gameTest/java/com/cooptest/gametest/MarioInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditMarioServerMixin.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditMarioClientMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireInputSendMixin.java',
        'src/gameTest/resources/coopmoves.tests.storage.mixins.json', 'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-mario-progress.mjs',
        '.audit-cache/upstream/neoforge1211-cfr-0.152/com/cooptest/MarioJumpHandler.java', '.audit-cache/upstream/fabric12111-cfr-0.152/com/cooptest/MarioJumpHandler.java'].map(retain),
    scope: 'Prepared ledge, two natural walking W/Space head bounces and two out-of-range controls per installation; no seeded bounce motion/action clocks or reset repeat cooldown. Both PAL roles, actual rise/landing, control recovery and accepted horizontal movement preserved. Programmatic vanilla key mappings, not physical OS input. Other directions, sprint/throws/mounts/overlaps, damage balance, lifecycle, acoustic/pixel feedback remain broader checks.' }, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} Mario targets, ${ids.length} installed cases per target`);
