import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename, extname } from 'node:path';
import { execFileSync } from 'node:child_process';

const output = 'dist/3.1.1-port.2';
const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error('Changed retained evidence');
    return { path, storedPath, sha256 };
}
if (process.argv.includes('--baseline')) {
    const path = `${output}/spin-survival-baseline.json`;
    if (existsSync(path)) throw new Error('Survival baseline is already frozen');
    const base = 'build/packaged-audit', artifact = `${base}/SurvivalHelicopterBaselineHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact, 'sha512') !== json(`${output}/spin-pound-core-matrix.json`).matrix['neoforge-26.2'].sha512) throw new Error('Wrong baseline artifact');
    const helicopter = readFileSync(`${base}/SurvivalHelicopterBaselineHost.log`, 'utf8');
    if (!helicopter.includes('Survival participant died during helicopter') || !helicopter.includes('DamageSource (explosion.player)')) throw new Error('Missing native Survival rider death');
    const health = [...helicopter.matchAll(/\[Spin Survival\] Health: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
    if (!health.some(row => row.event === 'after-impact' && row.actor === 'AuditHost' && row.health === 0 && !row.alive)
        || !health.some(row => row.event === 'after-impact' && row.actor === 'AuditGuest' && row.health === 20 && row.alive)) throw new Error('Wrong participant outcome');
    for (const label of ['SurvivalPoundBaseline', 'SurvivalGlideBaseline']) if (!readFileSync(`${base}/${label}Host.log`, 'utf8').includes('[Spin Pound] PASS:')) throw new Error('Missing Survival control');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), health,
        logs: ['SurvivalPoundBaseline', 'SurvivalGlideBaseline', 'SurvivalHelicopterBaseline'].flatMap(label => ['Host', 'Guest'].map(role => retain(`${base}/${label}${role}.log`))),
        source: ['src/main/java/com/cooptest/GroundPoundHandler.java', 'src/gameTest/java/com/cooptest/gametest/SpinPoundInputAudit.java'].map(retain),
        scope: 'Unchanged preceding production JAR, unarmored Survival players starting at 20 health, no immunity or gameplay clocks seeded. Normal pound completes at 20/20; spin release completes with measured fall damage; helicopter rider dies at the shared impact while spinner remains at 20. Damage-request amounts are pre-mitigation requests, not summed applied damage. User approved protecting only the helicopter rider from their partner impact.' }, null, 2) + '\n');
    console.log('Retained Survival controls and rider-death baseline'); process.exit(0);
}
if (process.argv.includes('--server-red')) {
    const path = `${output}/spin-survival-server-negative.json`;
    if (existsSync(path)) throw new Error('Survival server negative is already frozen');
    const base = 'build/packaged-audit', xml = `${base}/GameTestServer/results.xml`, artifact = `${base}/GameTestServer/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    const expression = "boolean(count(//testcase)=378 and count(//failure)=3 and count(//error | //skipped)=0 and count(//testcase[@name='coopmoves_tests:pound_rider_damage_rider_safe']/failure)=1 and count(//testcase[@name='coopmoves_tests:pound_rider_damage_later_damage']/failure)=1 and count(//testcase[@name='coopmoves_tests:pound_rider_damage_next_impact']/failure)=1 and count(//testcase[@name='coopmoves_tests:pound_rider_damage_ordinary_control'])=1 and count(//testcase[@name='coopmoves_tests:pound_rider_damage_ordinary_control']/failure)=0)";
    if (execFileSync('xmllint', ['--nonet', '--xpath', expression, xml], { encoding: 'utf8' }).trim() !== 'true') throw new Error('Wrong rider-damage server baseline');
    if (hash(artifact, 'sha512') !== json(`${output}/spin-pound-core-matrix.json`).matrix['neoforge-26.2'].sha512) throw new Error('Wrong baseline server JAR');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), xml: retain(xml), log: retain(`${base}/GameTestServer.log`),
        scope: 'Three rider-specific damage/impulse fixture cases fail; ordinary nearby damage control passes. World-managed cows, seeded impact/rider identity and real ground-pound tick; not a helicopter playthrough. Prior 374 cases still pass.' }, null, 2) + '\n');
    console.log('Retained rider-damage server negative'); process.exit(0);
}
if (process.argv.includes('--fall-native-red')) {
    const path = `${output}/spin-survival-active-fall-native-negative.json`;
    if (existsSync(path)) throw new Error('Active-dive fall negative is already frozen');
    const base = 'build/versions/26.1.2/packaged-audit', hostPath = `${base}/Survival-helicopterHost.log`, host = readFileSync(hostPath, 'utf8');
    const requests = [...host.matchAll(/\[Spin Survival\] Damage request: (\{[^\n]+\})/g)].map(match => ({ index: match.index, ...JSON.parse(match[1]) }));
    const impact = host.indexOf('[Spin Pound] Impact:');
    if (!host.includes('AssertionError: Helicopter rider still took damage from the shared impact') || !host.includes('Dive started: mode=helicopter, riderKept=true')
        || ['AuditHost', 'AuditGuest'].some(actor => !requests.some(row => row.actor === actor && row.source === 'DamageSource (fall)' && row.index < impact))) throw new Error('Missing pre-impact native fall damage');
    const artifact = `${base}/Survival-helicopterHost/mods/coopmod-3.1.1-port.2+mc26.1.2.jar`;
    if (hash(artifact, 'sha512') !== json(`${base}/server-result.json`).artifactSha512) throw new Error('Wrong active-fall negative artifact');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), requests,
        logs: ['Host', 'Guest'].map(role => retain(`${base}/Survival-helicopter${role}.log`)),
        source: ['src/main/java/com/cooptest/GroundPoundHandler.java', 'src/main/java/com/cooptest/SpinHandler.java'].map(retain),
        scope: 'Native NeoForge 26.1.2 shared dive: fall requests damage both participants before executeImpact despite the per-tick fallDistance reset; immediate after-impact health is 19/19, with no direct/blast requests. This is distinct from the detached rider later falling normally. The first immediate-health assertion diagnoses the outcome, not its source; logged source/timing establishes active-dive fall damage.' }, null, 2) + '\n');
    console.log('Retained native pre-impact fall-damage negative'); process.exit(0);
}
if (process.argv.includes('--fall-server-red')) {
    const path = `${output}/spin-survival-active-fall-server-negative.json`;
    if (existsSync(path)) throw new Error('Active-dive server negative is already frozen');
    const base = 'build/versions/26.1.2/packaged-audit', xml = `${base}/GameTestServer/results.xml`;
    const expected = "boolean(count(//testcase)=381 and count(//failure)=2 and count(//error | //skipped)=0 and count(//testcase[@name='coopmoves_tests:pound_rider_damage_fall_diver']/failure)=1 and count(//testcase[@name='coopmoves_tests:pound_rider_damage_fall_rider']/failure)=1 and count(//testcase[@name='coopmoves_tests:pound_rider_damage_fall_control'])=1 and count(//testcase[@name='coopmoves_tests:pound_rider_damage_fall_control']/failure)=0)";
    if (execFileSync('xmllint', ['--nonet', '--xpath', expected, xml], { encoding: 'utf8' }).trim() !== 'true') throw new Error('Wrong active-dive fall server baseline');
    const artifact = `${base}/GameTestServer/mods/coopmod-3.1.1-port.2+mc26.1.2.jar`;
    if (hash(artifact) !== json(`${output}/spin-survival-active-fall-native-negative.json`).artifact.sha256) throw new Error('Wrong active-fall server negative archive');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), xml: retain(xml), log: retain(`${base}/GameTestServer.log`),
        source: retain('src/gameTest/java/com/cooptest/gametest/PoundRiderDamageTests.java'),
        scope: 'Registered platform allow-damage listeners, seeded active-dive set and actual rider mount/pending identity: diver/rider fall cases fail, ordinary fall control and existing 378 cases pass. Separate from native timing evidence.' }, null, 2) + '\n');
    console.log('Retained active-dive fall server negative'); process.exit(0);
}
if (process.argv.includes('--fixture-red')) {
    const path = `${output}/spin-survival-fixture-negative.json`;
    if (existsSync(path)) throw new Error('Survival fixture negative is already frozen');
    const base = 'build/fabric/26.2/packaged-audit', host = `${base}/Survival-glide-host.log`;
    const player = `${base}/client/saves/New World/players/data/2654e3c3-150d-3857-a426-0b141796a4e0.dat`;
    const cp = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
    const nbt = JSON.parse(execFileSync(process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/java` : 'java', ['--class-path', cp, 'scripts/InspectAuditPlayer.java', player], { encoding: 'utf8' }));
    const artifact = `${base}/Survival-glide-host/mods/coopmod-fabric-3.1.1-port.2+mc26.2.jar`;
    if (!readFileSync(host, 'utf8').includes('AssertionError: Survival fixture retained invulnerability') || nbt.entityInvulnerable !== true
        || hash(artifact, 'sha512') !== json('build/fabric/26.2/packaged-server-audit/result.json').artifactSha512) throw new Error('Wrong invulnerable-fixture diagnostic');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), nbt, initialPlayer: retain(player),
        logs: ['host', 'guest'].map(role => retain(`${base}/Survival-glide-${role}.log`)),
        source: ['src/gameTest/java/com/cooptest/gametest/SpinPoundInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/ClientVerification.java', 'scripts/InspectAuditPlayer.java'].map(retain),
        scope: 'First Fabric Survival attempt stops at setup, before gameplay, because the copied visual-test save retains Entity Invulnerable=true. Visual-test initializer explicitly enables it; switching game mode does not clear this independent flag. Fixture now explicitly disables it before retaining the no-invulnerability assertion; production mod code is not changed for this setup correction.' }, null, 2) + '\n');
    console.log('Retained copied-world invulnerability diagnostic'); process.exit(0);
}
function checkRetained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && hash(value.storedPath) !== value.sha256) throw new Error('Changed retained evidence');
    for (const item of Object.values(value)) checkRetained(item);
}
const previous = json(`${output}/spin-pound-core-matrix.json`);
for (const report of [previous, json(`${output}/spin-survival-baseline.json`), json(`${output}/spin-survival-server-negative.json`), json(`${output}/spin-survival-fixture-negative.json`),
    json(`${output}/spin-survival-active-fall-native-negative.json`), json(`${output}/spin-survival-active-fall-server-negative.json`)]) checkRetained(report);
const traceBase = 'build/versions/26.1.2/packaged-audit', traceLabel = 'SurvivalHelicopterFallTrace';
const traceResultPath = `${traceBase}/${traceLabel}-result.json`, traceResult = json(traceResultPath);
const activeFallNegative = json(`${output}/spin-survival-active-fall-native-negative.json`);
if (traceResult.minecraft !== '26.1.2' || traceResult.mode !== 'helicopter' || !traceResult.survivalFixture
    || traceResult.artifactSha512 !== hash(activeFallNegative.artifact.storedPath, 'sha512')) throw new Error('Wrong unchanged active-fall trace control');
const unchangedTraceControl = { result: retain(traceResultPath), logs: ['Host', 'Guest'].map(role => {
    const path = `${traceBase}/${traceLabel}${role}.log`, log = readFileSync(path, 'utf8');
    if (!log.includes(`[Spin Pound] COMPLETE on ${role === 'Host' ? 'host' : 'guest'}`) || /AssertionError|#@!@# Game crashed!/.test(log)) throw new Error('Failed unchanged trace control');
    return retain(path);
}) };
const java = name => process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/${name}` : name;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path], { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const inspect = (path, classes) => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, ...classes], { encoding: 'utf8', maxBuffer: 10 * 1024 * 1024 });
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
    .map(name => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function).sort();
const ids = [...cases, 'minecraft:always_pass'], qte = cases.filter(name => name.startsWith('coopmoves_tests:qte_routing_'));
if (ids.length !== 381) throw new Error('Review changed server case count');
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
    const calculator = 'com/cooptest/GroundPoundHandler$RiderSafeExplosionCalculator.class';
    if (changed.some(path => !/^com\/cooptest\/GroundPoundHandler(\$[^/]+)?\.class$/.test(path))
        || !changed.includes('com/cooptest/GroundPoundHandler.class') || !changed.includes(calculator) || before[calculator] || !after[calculator]) throw new Error(`Unrelated production change: ${changed}`);
    const debugOnly = changed.filter(path => path.includes('$') && path !== calculator);
    for (const path of debugOnly) {
        const name = path.replaceAll('/', '.').replace(/\.class$/, '');
        if (inspect(beforePath, [name]) !== inspect(artifact.storedPath, [name])) throw new Error(`Nested class behavior changed: ${path}`);
    }
    const protocols = ['com.cooptest.GroundPoundHandler$GroundPoundStartPayload', 'com.cooptest.GroundPoundHandler$GroundPoundSyncPayload',
        'com.cooptest.SpinHandler$SpinStartPayload', 'com.cooptest.SpinHandler$SpinStopPayload', 'com.cooptest.SpinHandler$SpinSyncPayload',
        'com.cooptest.SpinHandler$HelicopterLaunchPayload', 'com.cooptest.client.CoopAnimationHandler$AnimState'];
    if (inspect(beforePath, protocols) !== inspect(artifact.storedPath, protocols)) throw new Error('Spin/pound payloads or animation ordinals changed');
    const workflows = {};
    for (const mode of ['glide', 'pound', 'helicopter']) {
        const label = `Survival-${mode}`, resultPath = `${network}/${label}-result.json`, result = json(resultPath);
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512 || result.mode !== mode
            || result.clients !== 2 || !result.boundRShift || !result.nativeInteraction || !result.rawMousePollShim || !result.fixedThrowAim || !result.noGriefFixture || !result.survivalFixture
            || (result.grabDelayTicks ?? 1) !== 1 || (result.delayedReadyRelay ?? false) !== false
            || result.motionSeeded !== false || result.clocksSeeded !== false || result.mountsSeeded !== false || JSON.stringify(result.phases) !== '[1,2,3,4,5,6,7,8]') throw new Error('Wrong Survival producer');
        const names = native ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`], host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
        const broadcasts = [...host.matchAll(/\[Spin Pound\] Broadcast: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
        const impacts = [...host.matchAll(/\[Spin Pound\] Impact: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
        if (impacts.length !== (mode === 'glide' ? 0 : 1) || impacts.some(hit => hit.mega !== (mode === 'helicopter') || hit.height < 3)) throw new Error('Wrong actual impact branch/height');
        if (mode !== 'helicopter') {
            const glide = host.match(/Glide: samples=(\d+), clamps=(\d+), minAcceptedY=([\d.Ee+-]+)/);
            if (!glide || Number(glide[1]) < 6 || Number(glide[2]) < 6 || Number(glide[3]) < -.31 || Number(glide[3]) >= -.05) throw new Error('Spin did not cap actual falling movement');
        }
        if (mode !== 'glide') {
            const dive = broadcasts.findIndex(event => event.kind === 'animation' && event.ordinal === 65), land = broadcasts.findIndex(event => event.kind === 'animation' && event.ordinal === 66);
            if (dive < 0 || land <= dive || broadcasts.slice(dive).some(event => event.callers.includes('com.cooptest.GrabMechanic.tick'))
                || !broadcasts.slice(dive, land).some(event => event.kind === 'pose' && event.ordinal === 0 && event.callers.includes('com.cooptest.GroundPoundHandler.executeImpact'))) throw new Error('Pound-owned visual was overwritten');
            const damage = host.match(/Damage: before=([\d.]+), after=([\d.]+), motion=\(([^)]+)\)/);
            if (!damage || Number(damage[2]) >= Number(damage[1]) || Math.hypot(...damage[3].split(', ').map(Number)) <= .1) throw new Error('Missing native damage/impulse');
        }
        const keptTicks = Number(host.match(/PASS: mode=helicopter[^\n]+keptDiveTicks=(\d+)/)?.[1]);
        if (mode === 'helicopter' && (!host.includes('Dive started: mode=helicopter, riderKept=true') || !Number.isFinite(keptTicks) || keptTicks < 2)) throw new Error('Rider did not stay aboard the shared dive');
        const healthRecords = [...host.matchAll(/\[Spin Survival\] Health: (\{[^\n]+\})/g)];
        const damageRecords = [...host.matchAll(/\[Spin Survival\] Damage request: (\{[^\n]+\})/g)];
        const health = healthRecords.map(match => JSON.parse(match[1])), requests = damageRecords.map(match => JSON.parse(match[1]));
        if (!health.length || health.some(row => !row.alive || row.invulnerable !== false || row.absorption !== 0) || host.includes('[Spin Survival] Death:')) throw new Error('Invalid Survival actor or participant death');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const initial = health.find(row => row.actor === role && row.event === 'phase-start' && row.phase === 1);
            const complete = health.filter(row => row.actor === role && row.event === 'complete');
            if (initial?.health !== 20 || complete.length !== 1 || complete[0].health <= 0) throw new Error('Missing healthy initial/final Survival participants');
            if ((mode === 'pound' || mode === 'glide' && role === 'AuditHost' || mode === 'helicopter' && role === 'AuditGuest')
                && complete[0].health !== 20) throw new Error(`Unexpected Survival participant damage: ${loader}/${target}/${mode}/${role}`);
            if (mode !== 'glide' && !health.some(row => row.actor === role && row.event === 'after-impact' && row.health === 20)) throw new Error('Impact damaged a participant');
            const phases = [...host.matchAll(new RegExp(`\\[Spin Pound\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(phases) !== '[-2,-1,1,2,3,4,5,6,7,8]') throw new Error('Missing ordered phases');
            const line = phase => host.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`));
            if (!line(5).includes('state=SPIN') || !line(5).includes(', spin]') || !line(5).includes('spin=true')) throw new Error('Missing both-client spin PAL');
            if (mode === 'helicopter' && (!line(6).includes('helicopter=true') || !line(7).includes('helicopter=true'))) throw new Error('Missing shared mount on both clients');
            if (!line(8).includes('state=NONE, pal=[, ], fp=false, spin=false, dive=false') || !line(8).includes('poses=NONE/NONE')) throw new Error('Incomplete state recovery');
            const landTicks = Number(line(8).match(/landTicks=(\d+)/)?.[1]);
            if (mode !== 'glide' && (!line(7).includes('state=GROUND_POUND_DIVE') || !line(7).includes('ground_pound_dive]')
                || !line(8).includes('sawLand=true') || !Number.isFinite(landTicks) || landTicks < 4)) throw new Error('Missing sustained dive/land PAL');
        }
        if (mode === 'glide' && (!requests.some(row => row.actor === 'AuditGuest' && row.source === 'DamageSource (fall)' && row.amount > 0)
            || !health.some(row => row.actor === 'AuditGuest' && row.event === 'complete' && row.health < 20))) throw new Error('Ordinary fall-damage control is missing');
        if (mode === 'pound' && requests.length) throw new Error('Unexpected normal-pound damage request');
        if (mode === 'helicopter') {
            const afterImpact = healthRecords.find(match => { const row = JSON.parse(match[1]); return row.actor === 'AuditHost' && row.event === 'after-impact'; })?.index;
            if (!Number.isInteger(afterImpact) || requests.some(row => row.actor !== 'AuditHost' || row.source !== 'DamageSource (fall)' || row.phase !== 8 || row.amount <= 0)
                || damageRecords.some(match => match.index <= afterImpact)) throw new Error('Shared impact damaged a participant; only subsequent native rider fall damage is allowed');
            if (health.some(row => row.actor === 'AuditHost' && row.event === 'complete' && row.health < 20) && !requests.length) throw new Error('Unexplained post-detachment rider health loss');
        }
        if (!host.includes(`[Spin Pound] PASS: mode=${mode}`)) throw new Error('Missing native completion');
        workflows[mode] = { result: retain(resultPath), impacts, broadcasts, health, damageRequestsBeforeMitigation: requests, installs: names.map((name, index) => {
            const modPath = `${network}/${name}/mods/${basename(artifact.path)}`, palPath = `${network}/${name}/mods/${pal.filename}`, logPath = `${network}/${name}.log`, log = readFileSync(logPath, 'utf8');
            if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512 || !log.includes('[Packaged Audit] Origins verified')
                || !log.includes(`[Spin Pound] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!/.test(log)) throw new Error('Wrong or failed Survival installation');
            return { mod: retain(modPath), pal: retain(palPath), log: retain(logPath) };
        }) };
    }
    const server = native ? network : `${base}/packaged-server-audit`, serverResultPath = `${server}/${native ? 'server-result' : 'result'}.json`, serverResult = json(serverResultPath);
    if (serverResult.artifactSha512 !== sha512 || serverResult.palSha512 !== pal.sha512 || (serverResult.requiredTests ?? serverResult.enabledRequiredTests) !== ids.length
        || serverResult.codecRoundTrips !== 176 || serverResult.disabledRequiredTests !== 1 || serverResult.qteIndependentRequiredTests !== qte.length) throw new Error('Stale server suite');
    const profiles = [['enabled', native ? 'GameTestServer' : 'enabled', ids], ['disabled', native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', native ? 'QteIndependent' : 'qte-independent', qte]].map(([profile, name, expected]) => ({ profile,
            xml: xml(`${server}/${name}/${native ? 'results' : 'reports/results'}.xml`, expected), log: retain(`${server}/${name}.log`) }));
    matrix[`${loader}-${target}`] = { artifact, sha512, changedProductionEntries: changed, nestedDebugOnly: debugOnly, workflows, serverResult: retain(serverResultPath), profiles };
}
writeFileSync(`${output}/spin-survival-core-matrix.json`, JSON.stringify({ checkedAt: new Date().toISOString(), matrix,
    previousCreativeCheckpoint: retain(`${output}/spin-pound-core-matrix.json`), baseline: retain(`${output}/spin-survival-baseline.json`), serverNegative: retain(`${output}/spin-survival-server-negative.json`), fixtureNegative: retain(`${output}/spin-survival-fixture-negative.json`),
    activeFallNativeNegative: retain(`${output}/spin-survival-active-fall-native-negative.json`), activeFallServerNegative: retain(`${output}/spin-survival-active-fall-server-negative.json`),
    unchangedActiveFallTraceControl: unchangedTraceControl,
    source: ['src/main/java/com/cooptest/GroundPoundHandler.java', 'src/main/java/com/cooptest/SpinHandler.java',
        'src/gameTest/java/com/cooptest/gametest/SpinPoundInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/PoundRiderDamageTests.java',
        'src/gameTest/java/com/cooptest/gametest/CoopMovesGameTests.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditGroundPoundMixin.java',
        'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-spin-survival-progress.mjs', 'scripts/InspectAuditPlayer.java',
        ...['rider_safe', 'ordinary_control', 'later_damage', 'next_impact', 'fall_diver', 'fall_rider', 'fall_control'].flatMap(name => ['test_instance', 'test_environment'].map(type => `src/gameTest/resources/data/coopmoves_tests/${type}/pound_rider_damage_${name}.json`)),
        ...['neoforge1211', 'fabric12111'].map(variant => `.audit-cache/upstream/${variant}-cfr-0.152/com/cooptest/GroundPoundHandler.java`)].map(retain),
    scope: 'User-approved rider-only protection from their partner shared mega-pound direct hit, explosion and impulse, plus native fall-damage cancellation only while actively diving or actually mounted as the pending shared-dive rider. Unarmored Survival participants start at 20 without immunity/absorption; normal finishes 20/20 and mega participants retain 20 immediately after impact. Subsequent native fall damage to the detached rider is recorded separately, not suppressed; ordinary spin release also retains measured vanilla fall damage. Real input-handler/mouse-shim flows and native movement/mounts, both-client PAL/recovery, prepared arena/aim and no-grief impact target. No action clocks, launch motion or mounts seeded. Server fixtures separately seed impact/rider identity and prove ordinary neighbor damage, later rider damage, no protection leak into next impact and no detached/finished fall immunity. Not a general fall-immunity or terrain-destructive/lifecycle/other-ability certification.' }, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} Survival spin/pound targets, ${ids.length} installed cases per target`);
