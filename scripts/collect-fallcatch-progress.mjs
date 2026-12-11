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
const nativeBase = 'build/packaged-audit';
if (process.argv.includes('--baseline')) {
    const control = readFileSync(`${nativeBase}/FallCatchMissBaselineHost.log`, 'utf8');
    const negative = readFileSync(`${nativeBase}/FallCatchHitBaselineHost.log`, 'utf8');
    if (!control.includes('PASS: unready natural-damage control; minHealth=11.0') || !negative.includes('[Fall Catch Animation] catch-play player=AuditHost state=CATCHING')
        || !negative.includes('[Fall Catch Animation] pose-NONE player=AuditHost state=NONE')
        || !negative.includes('AssertionError: miss=false, pose=NONE, state=NONE, pal=, firstPerson=false')) throw new Error('Missing native catch baseline');
    const artifactPath = `${nativeBase}/FallCatchHitBaselineHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    const preceding = json(`${output}/kick-core-matrix.json`).matrix['neoforge-26.2'].artifact;
    if (hash(artifactPath) !== preceding.sha256) throw new Error('Wrong preceding catch archive');
    writeFileSync(`${output}/fallcatch-core-baseline.json`, JSON.stringify({ checkedAt: new Date().toISOString(), expectedFailure: true,
        artifact: retain(artifactPath), evidence: ['FallCatchMissBaselineHost', 'FallCatchMissBaselineGuest', 'FallCatchHitBaselineHost', 'FallCatchHitBaselineGuest']
            .map(name => retain(`${nativeBase}/${name}.log`)),
        scope: 'Native unready fall causes nine damage; R-ready fall preserves health but catch playback is immediately cleared by later pose NONE. Not a damage-prevention failure.' }, null, 2) + '\n');
    console.log('Retained natural fall-catch baseline'); process.exit(0);
}
if (process.argv.includes('--order-red')) {
    const log = readFileSync(`${nativeBase}/FallCatchOrderControlHost.log`, 'utf8');
    if (!log.includes('Verified phase 2 on AuditHost:') || !log.includes('Verified phase 2 on AuditGuest:')
        || !log.includes('AssertionError: miss=false, pose=NONE, state=CATCHING')) throw new Error('Missing catch expiry negative');
    writeFileSync(`${output}/fallcatch-expiry-red.json`, JSON.stringify({ checkedAt: new Date().toISOString(), expectedFailure: true,
        artifact: retain(`${nativeBase}/FallCatchOrderControlHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`),
        evidence: ['Host', 'Guest'].map(role => retain(`${nativeBase}/FallCatchOrderControl${role}.log`)),
        scope: 'Packet-order-only correction restores real catch playback on both clients, then CATCHING/first-person state fails to expire.' }, null, 2) + '\n');
    console.log('Retained catch expiry negative'); process.exit(0);
}
for (const name of ['fallcatch-core-baseline', 'fallcatch-expiry-red']) checkRetained(json(`${output}/${name}.json`));
const previous = json(`${output}/kick-core-matrix.json`); checkRetained(previous);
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
    const required = ['com/cooptest/FallCatchHandler.class', 'com/cooptest/client/CoopAnimationHandler.class'];
    if (!required.every(path => changed.includes(path)) || changed.some(path => ![...required, 'com/cooptest/client/CoopAnimationHandler$AnimState.class',
        'com/cooptest/client/CoopAnimationHandler$1.class'].includes(path)))
        throw new Error(`Unrelated production change: ${changed}`);
    const inspect = path => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path,
        'com.cooptest.FallCatchHandler$CatchAnimPayload', 'com.cooptest.client.CoopAnimationHandler$AnimState'], { encoding: 'utf8' });
    if (inspect(beforePath) !== inspect(artifact.storedPath)) throw new Error('Catch payload or animation ordinals changed');
    const workflows = {};
    for (const miss of [false, true]) {
        const label = miss ? 'FallCatchMiss' : 'FallCatchHit', resultPath = `${network}/${label}-result.json`, result = json(resultPath);
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
            || result.clients !== 2 || result.miss !== miss || !result.boundReadiness || !result.vanillaForward
            || result.fallMotionSeeded !== false || result.damageInjected !== false || result.clocksSeeded !== false
            || JSON.stringify(result.phases) !== '[1,2,3]') throw new Error('Wrong native catch producer');
        const names = native ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`], host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const phases = [...host.matchAll(new RegExp(`\\[Fall Catch Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(phases) !== '[-2,-1,1,2,3]') throw new Error('Missing ordered native catch phases');
            const line = phase => host.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`));
            if (!miss && (!line(1).includes('state=GRAB_READY_IDLE, pal=grab_ready_idle') || !line(2).includes('pose=NONE, state=CATCHING, pal=catch')
                || !line(2).includes('health=20.0') || !(Number(line(2).match(/catchTicks=(\d+)/)?.[1]) >= 4)
                || role === 'AuditHost' && !line(2).includes('firstPerson=true'))) throw new Error('Missing ready/catch playback');
            if (!line(3).includes('pose=NONE, state=NONE, pal=, firstPerson=false, catchProgress=-1.0')) throw new Error('Catch failed to recover');
            if (!miss && !line(3).includes('health=20.0')) throw new Error('Catch allowed fall damage');
        }
        const success = host.split('\n').find(line => line.includes('[Fall Catch Input] PASS:'));
        if (!success || !(Number(success.match(/fallDistance=([\d.]+)/)?.[1]) > 3) || Number(success.match(/minHealth=([\d.]+)/)?.[1]) !== (miss ? 11 : 20)) throw new Error('Wrong native fall-damage outcome');
        workflows[miss ? 'unready' : 'ready'] = { result: retain(resultPath), installs: names.map((name, index) => {
            const modPath = `${network}/${name}/mods/${basename(artifact.path)}`, palPath = `${network}/${name}/mods/${pal.filename}`, logPath = `${network}/${name}.log`, log = readFileSync(logPath, 'utf8');
            if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512 || !log.includes('[Packaged Audit] Origins verified')
                || !log.includes(`[Fall Catch Input] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!/.test(log)) throw new Error('Wrong or failed native catch installation');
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
writeFileSync(`${output}/fallcatch-core-matrix.json`, JSON.stringify({ checkedAt: new Date().toISOString(), matrix,
    negatives: ['fallcatch-core-baseline', 'fallcatch-expiry-red'].map(name => retain(`${output}/${name}.json`)),
    source: ['src/main/java/com/cooptest/FallCatchHandler.java', 'src/main/java/com/cooptest/client/CoopAnimationHandler.java', 'src/gameTest/java/com/cooptest/gametest/FallCatchInputAudit.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditFallCatchAnimationMixin.java', 'src/gameTest/resources/coopmoves.tests.storage.mixins.json',
        'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-fallcatch-progress.mjs',
        'src/main/resources/assets/testcoop/player_animations/catch.json',
        '.audit-cache/upstream/neoforge1211-cfr-0.152/com/cooptest/client/CoopAnimationHandler.java',
        '.audit-cache/upstream/fabric12111-cfr-0.152/com/cooptest/client/CoopAnimationHandler.java',
        '.audit-cache/upstream/neoforge1211-cfr-0.152/com/cooptest/FallCatchHandler.java', '.audit-cache/upstream/fabric12111-cfr-0.152/com/cooptest/FallCatchHandler.java'].map(retain),
    scope: 'Prepared ledge, creative catcher/survival falling player, bound R readiness, vanilla W mapping walks off, natural fall/no injected damage, unready control, both-client catch PAL and first-person recovery. No physical OS input, acoustic/pixel proof, all height/dimension/overlap/cooldown variants or complete feature certification.' }, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} fall-catch targets, ${ids.length} installed cases per target`);
