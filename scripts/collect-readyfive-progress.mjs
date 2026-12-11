import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname, join } from 'node:path';

const allTargets = process.argv.includes('--all');
const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error(`Changed evidence: ${storedPath}`);
    return { path, storedPath, sha256 };
}
function checkRetained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && value.sha256 && hash(value.storedPath) !== value.sha256) throw new Error('Changed prior evidence');
    for (const item of Object.values(value)) checkRetained(item);
}
function xml(path, ids) {
    const expression = [`count(//testcase) = ${ids.length}`, 'count(//failure | //error | //skipped) = 0',
        ...ids.map(id => `count(//testcase[@name='${id}']) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${expression})`, path], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error(`Wrong installed-server XML case set: ${path}`);
    return retain(path);
}
const output = 'dist/3.1.1-port.2';
const negatives = ['readyfive-ownership-red', 'readyfive-native-cancel-red', 'readyfive-parallel-fixture-red', 'readyfive-repeat-input-red', 'readyfive-repeat-delivery-red', 'readyfive-air-dispatch-red', 'readyfive-hand-ack-red', 'readyfive-observer-side-red'].map(name => `${output}/${name}.json`);
for (const path of negatives) { const value = json(path); checkRetained(value); if (!value.expectedFailure) throw new Error('Missing negative evidence'); }
const baseline = json(`${output}/highfive-motion-matrix.json`); checkRetained(baseline);
const controlPath = `${output}/readyfive-core-baseline.json`; checkRetained(json(controlPath));
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
    .map(name => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function).sort();
const all = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (all.length !== 365 || new Set(all).size !== 365 || qte.length !== 8 || !cases.includes('coopmoves_tests:readyfive_runtime_disable')
    || !cases.includes('coopmoves_tests:readyfive_hand_ack')) throw new Error('Unexpected server suite');
const java = name => process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', name) : name;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path],
    { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const matrix = {};
for (const target of allTargets ? ['26.1.2', '26.2', '26.3'] : ['26.2']) for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', base = native ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
    const network = `${base}/packaged-audit`, pal = json('audit/pal-distributions.json').releases[target], key = `${loader}-${target}`;
    const artifactPath = `${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`, artifact = retain(artifactPath), sha512 = hash(artifact.storedPath, 'sha512');
    const workflows = {};
    for (const [variant, label, air, cancel] of [['ground', 'ReadyFiveGround', false, false], ['air', 'ReadyFiveAir', true, false], ['cancel', 'ReadyFiveCancel', false, true]]) {
        const resultPath = `${network}/${label}-result.json`, result = json(resultPath), phases = cancel ? [1, 2, 3, 4] : [1, 2, 3, 4, 5, 6];
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
            || result.clients !== 2 || result.air !== air || result.cancel !== cancel || JSON.stringify(result.phases) !== JSON.stringify(phases)
            || !result.boundReadiness || !result.boundHighFiveKey || !result.measuredWindowRetries || result.maxWindowAttempts !== 3
            || result.clocksSeeded !== false || result.sessionsSeeded !== false || result.jumpMotionSeeded !== false)
            throw new Error(`Wrong ready-five result: ${key}/${variant}`);
        const names = native ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
        const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
        const rejected = [...host.matchAll(/Correctly rejected input window; phase=(\d+), gapMs=(\d+), nextAttempt=(\d+)/g)];
        for (const match of rejected) if (![2, 4].includes(Number(match[1])) || Number(match[2]) <= 400 || ![2, 3].includes(Number(match[3])))
            throw new Error('Unjustified native input retry');
        for (const phase of [2, 4]) {
            const retries = rejected.filter(match => Number(match[1]) === phase).map(match => Number(match[3]));
            if (JSON.stringify(retries) !== JSON.stringify([2, 3].slice(0, retries.length))) throw new Error('Wrong native window retry sequence');
        }
        if (Number(host.match(/windowMisses=(\d+)/)?.[1] ?? -1) !== rejected.length) throw new Error('Unaccounted native input retry');
        const cancelCount = cancel ? Number(host.match(/baselineImpacts=(\d+)/)?.[1] ?? -1) : null;
        if (cancel && ![0, 1].includes(cancelCount)) throw new Error('Wrong server cancellation impact baseline');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const observed = [...host.matchAll(new RegExp(`\\[Ready Five Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(observed) !== JSON.stringify([-4, -1, ...phases])) throw new Error(`Missing ordered phases: ${key}/${variant}/${role}`);
            const lines = phases.map(phase => host.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`)));
            for (const [index, line] of lines.entries()) {
                const phase = phases[index], hit = phase === 2 || !cancel && phase === 4;
                const idle = cancel ? phase >= 3 : phase === 6;
                const state = hit ? 'JUMP_HIGH' : idle ? 'NONE' : 'GRAB_READY_IDLE';
                const clips = hit ? '[jumphigh, jumphigh]' : idle ? '[, ]' : '[grab_ready_idle, grab_ready_idle]';
                const count = Number(line.match(/impacts=(\d+)/)?.[1] ?? -1);
                const expected = cancel ? phase === 1 ? [0] : phase === 4 ? [cancelCount] : [0, 1]
                    : phase === 1 ? [0] : phase === 2 ? [0, 1] : phase === 3 ? [1] : phase === 4 ? [1, 2] : [2];
                if (!expected.includes(count)) throw new Error('Wrong native impact count');
                for (const value of [`state=${state},`, `pose=${idle ? 'NONE' : 'GRAB_READY'},`, `pal=${clips}`, `firstPerson=${!idle}`,
                    'trackingLosses=0', 'movementBlocked=false', `impacts=${count},`, `air=${air}, cancel=${cancel}`])
                    if (!line.includes(value)) throw new Error(`Missing ${value}: ${key}/${variant}/${role}/${phase}`);
                if (!hit && (!line.includes('raised=false, highFiveOccupied=false'))) throw new Error('High-five input ownership survived recovery');
                if (hit && !line.includes('raised=false,')) throw new Error('Ready-five did not acknowledge the consumed ordinary hand');
                if (air && hit && Number(line.match(/peakY=([\d.]+)/)?.[1] ?? 0) <= 81.1) throw new Error('No actual vanilla jump observed');
            }
            if (cancel) {
                const positions = lines.slice(2).map(line => line.match(/position=\(([^)]+)\)/)?.[1].split(', ').map(Number));
                if (positions.some(position => position?.length !== 3 || position.some(value => !Number.isFinite(value)))
                    || Math.hypot(positions[0][0] - positions[1][0], positions[0][2] - positions[1][2]) > .001) throw new Error('Native R cancellation retained delayed horizontal movement');
            }
        }
        if (!host.includes('[Ready Five Input] PASS:')) throw new Error('Missing workflow completion');
        const installs = names.map((name, index) => {
            const modPath = `${network}/${name}/mods/${basename(artifactPath)}`, palPath = `${network}/${name}/mods/${pal.filename}`;
            if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512) throw new Error('Wrong native installation');
            const path = `${network}/${name}.log`, log = readFileSync(path, 'utf8');
            if (!log.includes('[Packaged Audit] Origins verified') || !log.includes(`[Ready Five Input] COMPLETE on ${index ? 'guest' : 'host'}`)
                || /AssertionError|#@!@# Game crashed!|Encountered an unexpected exception/.test(log)) throw new Error(`Failed native client: ${path}`);
            const optionsPath = `${network}/${name}/options.txt`, options = readFileSync(optionsPath, 'utf8');
            if (!/^maxFps:60$/m.test(options) || !/^enableVsync:false$/m.test(options)) throw new Error('Wrong concurrent-client graphics controls');
            return { mod: retain(modPath), pal: retain(palPath), log: retain(path), options: retain(optionsPath) };
        });
        workflows[variant] = { result: retain(resultPath), installs, measuredWindowMisses: rejected.length, cancelBaselineImpacts: cancelCount,
            cancelElapsedMs: cancel ? Number(host.match(/cancelElapsedMs=(\d+)/)?.[1] ?? -1) : null };
    }
    const beforePath = baseline.matrix[key].artifact.storedPath, before = entries(beforePath), after = entries(artifact.storedPath);
    const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    if (!changed.length || changed.some(path => path !== 'com/cooptest/PoseNetworking.class'
        && !['com/cooptest/highfive/ReadyFiveHandler', 'com/cooptest/HighFiveHandler'].some(prefix => path === `${prefix}.class` || path.startsWith(`${prefix}$`))))
        throw new Error(`Unrelated production change: ${changed}`);
    const inspect = (path, classes) => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, ...classes], { encoding: 'utf8' });
    const stable = ['com.cooptest.PoseState', 'com.cooptest.client.CoopAnimationHandler$AnimState', 'com.cooptest.highfive.ReadyFiveHandler$ReadyFiveImpactPayload',
        'com.cooptest.HighFiveHandler$HandRaisedSyncPayload'];
    if (inspect(beforePath, stable) !== inspect(artifact.storedPath, stable)) throw new Error('Ready-five payload or animation ordinals changed');
    if (inspect(beforePath, ['com.cooptest.PoseNetworking']) !== inspect(artifact.storedPath, ['com.cooptest.PoseNetworking'])
        .replace('public static int serverAnimation(', 'static int serverAnimation(')) throw new Error('Pose networking changed beyond accessor visibility');
    const serverBase = native ? network : `${base}/packaged-server-audit`, resultPath = `${serverBase}/${native ? 'server-result' : 'result'}.json`, result = json(resultPath);
    if (result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512 || (result.requiredTests ?? result.enabledRequiredTests) !== 365
        || result.codecRoundTrips !== 176 || result.disabledRequiredTests !== 1 || result.qteIndependentRequiredTests !== 8) throw new Error('Wrong installed-server producer');
    const profiles = [['enabled', native ? 'GameTestServer' : 'enabled', all], ['disabled', native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', native ? 'QteIndependent' : 'qte-independent', qte]].map(([kind, name, ids]) => {
        const directory = `${serverBase}/${name}`, modPath = `${directory}/mods/${basename(artifactPath)}`, palPath = `${directory}/mods/${pal.filename}`;
        if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512) throw new Error('Wrong installed-server files');
        const logPath = `${serverBase}/${name}.log`, log = readFileSync(logPath, 'utf8');
        if (!log.includes(`All ${ids.length} required tests passed`) || /AssertionError|Encountered an unexpected exception/.test(log)) throw new Error('Failed server profile');
        return { kind, mod: retain(modPath), pal: retain(palPath), log: retain(logPath), config: retain(`${directory}/config/coopmoves.json`),
            xml: xml(`${directory}/${native ? 'results.xml' : 'reports/results.xml'}`, ids) };
    });
    matrix[key] = { artifact, sha512, workflows, profiles, installedServerResult: retain(resultPath), changedEntriesSinceHighFiveCheckpoint: changed };
}
writeFileSync(`${output}/readyfive-${allTargets ? 'matrix' : 'progress'}.json`, JSON.stringify({ checked: new Date().toISOString(), matrix,
    negatives: negatives.map(retain), precedingCoreControl: retain(controlPath), candidatePublished: false, fullGameplayParityCertified: false,
    unchangedRepeatTimingControl: retain(`${output}/readyfive-repeat-observed-control.json`),
    sourcesAtCollection: ['src/main/java/com/cooptest/highfive/ReadyFiveHandler.java', 'src/main/java/com/cooptest/PoseNetworking.java', 'src/main/java/com/cooptest/HighFiveHandler.java',
        'src/gameTest/java/com/cooptest/gametest/ReadyFiveTests.java', 'src/gameTest/java/com/cooptest/gametest/ReadyFiveInputAudit.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditReadyFiveShakeMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditReadyFiveServerMixin.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireInputSendMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireTrackingMixin.java',
        'src/gameTest/resources/coopmoves.tests.storage.mixins.json', 'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle',
        'scripts/collect-readyfive-progress.mjs'].map(retain),
    retainedOfficialSources: ['fabric12111', 'neoforge1211'].flatMap(version => ['highfive/ReadyFiveHandler', 'HighFiveHandler']
        .map(name => retain(`.audit-cache/upstream/${version}-cfr-0.152/com/cooptest/${name}.java`))),
    scope: `${allTargets ? 'All six targets' : 'Both 26.2 loaders'}: real R/H grounded and vanilla-jump airborne ready-five, impact callback, repeat entry, ready/final recovery and R exit settled beyond old cue deadlines without new server impacts; 365 installed-server cases and 176 codecs`,
    limitations: ['Programmatic bound keys, creative actors, prepared terrain/initial positions; no physical OS keyboard events or pixel/audio-level effect certification.',
        'Fourteen direct ownership/configuration/handoff cases use native synthetic players and production pairing/receivers, not real death/reconnect/world-travel playthroughs. Twelve cases were run on the old JAR: eleven failed and completion passed; runtime-disable and ordinary-hand acknowledgement are additional regressions. Native ready-five also exposes the missing ordinary-hand acknowledgement.',
        'Initial concurrent direct cases shared nearby impact broadcasts and invalidated their own completion control. Final cases use distinct serialized environment batches and real wall-clock waits; action clocks are not seeded.',
        'An earlier uninstrumented Fabric repeat miss remains unclassified. A later passive trace directly shows 601ms of guest native-handler input delay and arm arrivals 600ms apart, exceeding the unchanged 400ms rule; it does not directly observe AFK as that delay cause. Final fixture input includes vanilla activity notification and waits for natural server cooldown retirement rather than independent client tick delays.',
        'A separate airborne miss has arm arrivals 499ms apart with throttle NONE at input. Concurrent native windows are capped at 60 FPS with VSync off to bound graphics load; this is fixture configuration, not a production performance fix or proof of every earlier stall cause.',
        'A contact may retry up to three genuine key attempts only after measured native arm arrivals exceed 400ms, no pair/impact has occurred, the old arm naturally expires and both actors are grounded. No cleanup, repositioning or gameplay clock reset occurs between attempts; within-window failures cannot retry.',
        'R cancellation records the server impact count when readiness first ends. Legitimate pre-cancel impacts are retained, and both clients must settle to that exact count with no new server impact. Per-profile elapsed time distinguishes early interruption from later readiness exit; early invalidation is also covered by the direct real-clock regressions.',
        'Native delivery observers are client-process-only, including their integrated-server hooks. The first dedicated-server observer placement incorrectly resolved LocalPlayer; final dedicated-server suites exclude those client observers.',
        'This is not a new full runtime/lifecycle matrix for other abilities or optional integrations. Raw evidence remains local.'] }, null, 2) + '\n');
console.log(`Retained ${allTargets ? 'six' : 'both 26.2'} ready-five profiles with exact installs and server suites`);
