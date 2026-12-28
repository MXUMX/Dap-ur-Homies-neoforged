import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname } from 'node:path';

const output = 'dist/3.1.1-port.2', base262 = 'build/packaged-audit';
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
const frozenFlags = {
    '--native-baseline': 'spin-pound-native-baseline.json', '--server-red': 'spin-pound-server-red.json',
    '--fixture-red': 'spin-pound-fixture-age-red.json', '--grab-red': 'spin-pound-grab-animation-negative.json',
    '--late-ready-native-red': 'spin-pound-late-ready-native-negative.json', '--late-ready-server-red': 'spin-pound-late-ready-server-negative.json'
};
for (const [flag, name] of Object.entries(frozenFlags)) if (process.argv.includes(flag) && existsSync(`${output}/${name}`)) {
    checkRetained(json(`${output}/${name}`)); console.log(`Verified existing frozen evidence: ${name}`); process.exit(0);
}
if (process.argv.includes('--native-baseline')) {
    const log = label => readFileSync(`${base262}/${label}Host.log`, 'utf8');
    if (!log('SpinGlideMotionRed').includes('PASS: mode=glide') || !log('PoundBaseline').includes('sawLand=false, landTicks=0')
        || !log('PoundOrderTrace').includes('com.cooptest.GrabMechanic.tick') || !log('PoundOrderTrace').includes('"ordinal":66')
        || !log('HelicopterBaseline').includes('Helicopter rider detached before the shared dive')
        || !log('HelicopterBaseline').includes('Verified phase 6 on AuditHost:') || !log('HelicopterBaseline').includes('Verified phase 6 on AuditGuest:')) throw new Error('Missing native spin/pound baseline');
    const artifact = `${base262}/PoundOrderTraceHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact) !== json(`${output}/clap-core-matrix.json`).matrix['neoforge-26.2'].artifact.sha256) throw new Error('Wrong preceding native archive');
    writeFileSync(`${output}/spin-pound-native-baseline.json`, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact),
        evidence: ['SpinGlideRed', 'SpinGlideMotionRed', 'PoundBaseline', 'PoundOrderTrace', 'HelicopterBaseline'].flatMap(label => ['Host', 'Guest'].map(role => retain(`${base262}/${label}${role}.log`))),
        source: ['src/main/java/com/cooptest/SpinHandler.java', 'src/main/java/com/cooptest/GrabMechanic.java', 'src/main/java/com/cooptest/GroundPoundHandler.java',
            'src/main/java/com/cooptest/GrabInputHandler.java', 'src/gameTest/java/com/cooptest/gametest/SpinPoundInputAudit.java'].map(retain),
        scope: 'Unchanged preceding mod: natural throw/Shift glide/release/landing passes with accepted falling speed capped; no impulse-getter fix warranted. Normal pound does damage but both clients miss landing PAL; trace proves landing 66 followed by GrabMechanic pose/animation NONE in the same tick. Helicopter naturally picks up/launches both players, but Shift release detaches the rider before the dive; trace also observes throw-timeout resets during that dive. The first setup run only fails its no-grief prerequisite; later runs configure it. Earlier glide control predates explicit release-frame aim/final interpolated-height assertions.' }, null, 2) + '\n');
    console.log('Retained native spin/pound controls and transition negatives'); process.exit(0);
}
if (process.argv.includes('--server-red')) {
    const xml = `${base262}/GameTestServer/results.xml`, artifact = `${base262}/GameTestServer/mods/${basename(json(`${output}/clap-core-matrix.json`).matrix['neoforge-26.2'].artifact.storedPath)}`;
    const expected = "boolean(count(//testcase)=371 and count(//failure)=2 and count(//error | //skipped)=0 and count(//testcase[@name='coopmoves_tests:pound_landing_landing']/failure)=1 and count(//testcase[@name='coopmoves_tests:pound_landing_dive_timeout']/failure)=1 and count(//testcase[@name='coopmoves_tests:pound_landing_ordinary_control']/failure | //testcase[@name='coopmoves_tests:pound_landing_expired_control']/failure)=0)";
    if (execFileSync('xmllint', ['--nonet', '--xpath', expected, xml], { encoding: 'utf8' }).trim() !== 'true') throw new Error('Wrong server landing baseline');
    if (hash(artifact) !== json(`${output}/clap-core-matrix.json`).matrix['neoforge-26.2'].artifact.sha256) throw new Error('Wrong preceding server archive');
    writeFileSync(`${output}/spin-pound-server-red.json`, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), xml: retain(xml), log: retain(`${base262}/GameTestServer.log`),
        scope: 'Actual queued throw tracking/native ticks. Landing and live-dive timeout regressions fail; ordinary and expired landing controls pass. Collision/height/timeout are fixtures, not native playthrough evidence.' }, null, 2) + '\n');
    console.log('Retained landing/timeout server negative'); process.exit(0);
}
if (process.argv.includes('--fixture-red')) {
    const xml = `${base262}/GameTestServer/results.xml`;
    if (execFileSync('xmllint', ['--nonet', '--xpath', 'boolean(count(//testcase)=371 and count(//failure)=4 and count(//error | //skipped)=0)', xml], { encoding: 'utf8' }).trim() !== 'true') throw new Error('Missing short-flight fixture diagnostic');
    writeFileSync(`${output}/spin-pound-fixture-age-red.json`, JSON.stringify({ checkedAt: new Date().toISOString(), xml: retain(xml), log: retain(`${base262}/GameTestServer.log`),
        source: retain('src/gameTest/java/com/cooptest/gametest/PoundLandingTests.java'),
        scope: 'First direct fixture reaches collision before the existing ten-flight-tick landing threshold; ordinary/expired controls therefore never run landing cleanup. Later fixture waits fourteen ticks instead of four. Not a gameplay threshold change.' }, null, 2) + '\n');
    console.log('Retained direct-fixture age diagnostic'); process.exit(0);
}
if (process.argv.includes('--grab-red')) {
    const base = 'build/fabric/26.1.2/packaged-audit', log = readFileSync(`${base}/SpinPound-glide-host.log`, 'utf8');
    if (!log.includes('Verified phase 2 on AuditHost:') || !log.includes('Spin/pound client AuditGuest: mode=glide, state=NONE, pal=[grab_ready_idle, ]')
        || !log.includes('poses=GRAB_HOLDING/GRABBED')) throw new Error('Missing native mounted/ready-animation mismatch');
    writeFileSync(`${output}/spin-pound-grab-animation-negative.json`, JSON.stringify({ checkedAt: new Date().toISOString(),
        artifact: retain(`${base}/SpinPound-glide-host/mods/coopmod-fabric-3.1.1-port.2+mc26.1.2.jar`),
        logs: ['host', 'guest'].map(role => retain(`${base}/SpinPound-glide-${role}.log`)),
        scope: 'Fabric 26.1.2 candidate: actual grab succeeds, both poses say holding/grabbed, but the passenger client keeps carrier ready-idle PAL. No causal attribution from this first run.' }, null, 2) + '\n');
    console.log('Retained native grab-animation mismatch'); process.exit(0);
}
if (process.argv.includes('--late-ready-native-red')) {
    const base = 'build/fabric/26.1.2/packaged-audit';
    const host = readFileSync(`${base}/SpinGrabLateReadyRed-host.log`, 'utf8'), guest = readFileSync(`${base}/SpinGrabLateReadyRed-guest.log`, 'utf8');
    const sends = [...host.matchAll(/\[Spin Pound\] Server send: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
    if (!host.includes('Deferred actual ready-idle relay until native mount') || !host.includes('Forwarded actual ready-idle relay after native mount')
        || !sends.some(event => event.ordinal === 2 && event.kind === 'animation' && event.recipient === 'AuditGuest' && event.pose === 'GRAB_HOLDING')
        || !guest.includes('Delayed real ready-idle relay overwrote the mounted carrier animation')) throw new Error('Missing controlled real ready-relay negative');
    const artifact = `${base}/SpinGrabLateReadyRed-host/mods/coopmod-fabric-3.1.1-port.2+mc26.1.2.jar`;
    if (hash(artifact) !== json(`${output}/spin-pound-grab-animation-negative.json`).artifact.sha256) throw new Error('Wrong late-ready archive');
    writeFileSync(`${output}/spin-pound-late-ready-native-negative.json`, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact),
        logs: ['SpinGrabTrace', 'SpinGrabDelay4', 'SpinGrabLateReadyRed'].flatMap(label => ['host', 'guest'].map(role => retain(`${base}/${label}-${role}.log`))),
        source: ['src/main/java/com/cooptest/PoseNetworking.java', 'src/gameTest/java/com/cooptest/gametest/SpinPoundInputAudit.java'].map(retain),
        scope: 'Two unchanged-binary trace controls pass. Holding an actually emitted ready-idle client update until after the native mount reproduces server relay in GRAB_HOLDING and actual wrong remote animation. Only delivery is delayed; no fabricated action or seeded gameplay clock. Independent reproduction, not attribution of the first untraced failure.' }, null, 2) + '\n');
    console.log('Retained controlled real ready-relay negative'); process.exit(0);
}
if (process.argv.includes('--late-ready-server-red')) {
    const base = 'build/fabric/26.1.2/packaged-server-audit', xml = `${base}/enabled/reports/results.xml`;
    const expected = "boolean(count(//testcase)=374 and count(//failure)=2 and count(//error | //skipped)=0 and count(//testcase[@name='coopmoves_tests:pose_packet_ready_visual_mounted']/failure)=1 and count(//testcase[@name='coopmoves_tests:pose_packet_ready_visual_dropped']/failure)=1 and count(//testcase[@name='coopmoves_tests:pose_packet_ready_visual_allowed'])=1 and count(//testcase[@name='coopmoves_tests:pose_packet_ready_visual_allowed']/failure)=0)";
    if (execFileSync('xmllint', ['--nonet', '--xpath', expected, xml], { encoding: 'utf8' }).trim() !== 'true') throw new Error('Wrong late-ready server negative');
    const artifact = `${base}/enabled/mods/coopmod-fabric-3.1.1-port.2+mc26.1.2.jar`;
    if (hash(artifact) !== json(`${output}/spin-pound-grab-animation-negative.json`).artifact.sha256) throw new Error('Wrong relay-negative archive');
    writeFileSync(`${output}/spin-pound-late-ready-server-negative.json`, JSON.stringify({ checkedAt: new Date().toISOString(),
        artifact: retain(artifact), xml: retain(xml), log: retain(`${base}/enabled.log`),
        scope: 'Registered real receiver after actual fixture grab/drop: two stale-ready cases fail, valid-ready control passes; ordinary unrelated visual relay remains a control.' }, null, 2) + '\n');
    console.log('Retained late-ready server negative'); process.exit(0);
}
const previous = json(`${output}/clap-core-matrix.json`), baseline = json(`${output}/spin-pound-native-baseline.json`), serverRed = json(`${output}/spin-pound-server-red.json`);
checkRetained(previous); checkRetained(baseline); checkRetained(serverRed);
checkRetained(json(`${output}/spin-pound-late-ready-native-negative.json`));
checkRetained(json(`${output}/spin-pound-late-ready-server-negative.json`));
const java = name => process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/${name}` : name;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path], { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const inspect = (path, classes) => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, ...classes], { encoding: 'utf8', maxBuffer: 10 * 1024 * 1024 });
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
    if (changed.some(path => !/^com\/cooptest\/(GrabMechanic|GroundPoundHandler|GrabInputHandler|PoseNetworking)(\$[^/]+)?\.class$/.test(path))
        || ['GrabMechanic', 'GroundPoundHandler', 'GrabInputHandler', 'PoseNetworking'].some(name => !changed.includes(`com/cooptest/${name}.class`))) throw new Error(`Unrelated production change: ${changed}`);
    const debugOnly = changed.filter(path => path.includes('$'));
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
        const label = `SpinPound-${mode}`, resultPath = `${network}/${label}-result.json`, result = json(resultPath);
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512 || result.mode !== mode
            || result.clients !== 2 || !result.boundRShift || !result.nativeInteraction || !result.rawMousePollShim || !result.fixedThrowAim || !result.noGriefFixture
            || (result.grabDelayTicks ?? 1) !== 1 || (result.delayedReadyRelay ?? false) !== false
            || result.motionSeeded !== false || result.clocksSeeded !== false || result.mountsSeeded !== false || JSON.stringify(result.phases) !== '[1,2,3,4,5,6,7,8]') throw new Error('Wrong native spin/pound producer');
        const names = native ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`], host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
        const broadcasts = [...host.matchAll(/\[Spin Pound\] Broadcast: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
        const impacts = [...host.matchAll(/\[Spin Pound\] Impact: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
        if (impacts.length !== (mode === 'glide' ? 0 : 1) || impacts.some(hit => hit.mega !== (mode === 'helicopter') || hit.height < 3)) throw new Error('Wrong actual impact branch/height');
        if (mode === 'glide' || mode === 'pound') {
            const glide = host.match(/Glide: samples=(\d+), clamps=(\d+), minAcceptedY=([\d.Ee+-]+)/);
            if (!glide || Number(glide[1]) < 6 || Number(glide[2]) < 6 || Number(glide[3]) < -.31 || Number(glide[3]) >= -.05) throw new Error('Spin did not cap actual falling movement');
        }
        if (mode !== 'glide') {
            const dive = broadcasts.findIndex(event => event.kind === 'animation' && event.ordinal === 65), land = broadcasts.findIndex(event => event.kind === 'animation' && event.ordinal === 66);
            if (dive < 0 || land <= dive || broadcasts.slice(dive).some(event => event.callers.includes('com.cooptest.GrabMechanic.tick'))
                || !broadcasts.slice(dive, land).some(event => event.kind === 'pose' && event.ordinal === 0 && event.callers.includes('com.cooptest.GroundPoundHandler.executeImpact')))
                throw new Error('Throw cleanup still overwrites a pound-owned visual');
            const damage = host.match(/Damage: before=([\d.]+), after=([\d.]+), motion=\(([^)]+)\)/);
            if (!damage || Number(damage[2]) >= Number(damage[1]) || Math.hypot(...damage[3].split(', ').map(Number)) <= .1) throw new Error('Missing native impact damage/impulse');
        }
        const keptTicks = Number(host.match(/PASS: mode=helicopter[^\n]+keptDiveTicks=(\d+)/)?.[1]);
        if (mode === 'helicopter' && (!host.includes('Dive started: mode=helicopter, riderKept=true') || !Number.isFinite(keptTicks) || keptTicks < 2)) throw new Error('Rider did not stay aboard the actual shared dive');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const phases = [...host.matchAll(new RegExp(`\\[Spin Pound\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(phases) !== '[-2,-1,1,2,3,4,5,6,7,8]') throw new Error('Missing ordered spin/pound phases');
            const line = phase => host.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`));
            if (!line(5).includes('state=SPIN') || !line(5).includes(', spin]') || !line(5).includes('spin=true')) throw new Error('Missing both-client spin PAL');
            if (mode === 'helicopter' && (!line(6).includes('helicopter=true') || !line(7).includes('helicopter=true'))) throw new Error('Both clients did not observe the shared helicopter mount');
            if (!line(8).includes('state=NONE, pal=[, ], fp=false, spin=false, dive=false') || !line(8).includes('poses=NONE/NONE')) throw new Error('Spin/pound did not fully recover');
            const landTicks = Number(line(8).match(/landTicks=(\d+)/)?.[1]);
            if (mode !== 'glide' && (!line(7).includes('state=GROUND_POUND_DIVE') || !line(7).includes('ground_pound_dive]')
                || !line(8).includes('sawLand=true') || !Number.isFinite(landTicks) || landTicks < 4)) throw new Error('Missing sustained dive/land PAL on both clients');
        }
        if (!host.includes(`[Spin Pound] PASS: mode=${mode}`)) throw new Error('Missing native spin/pound completion');
        workflows[mode] = { result: retain(resultPath), impacts, broadcasts, installs: names.map((name, index) => {
            const modPath = `${network}/${name}/mods/${basename(artifact.path)}`, palPath = `${network}/${name}/mods/${pal.filename}`, logPath = `${network}/${name}.log`, log = readFileSync(logPath, 'utf8');
            if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512 || !log.includes('[Packaged Audit] Origins verified')
                || !log.includes(`[Spin Pound] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!/.test(log)) throw new Error('Wrong or failed native spin/pound installation');
            return { mod: retain(modPath), pal: retain(palPath), log: retain(logPath) };
        }) };
    }
    const server = native ? network : `${base}/packaged-server-audit`, serverResultPath = `${server}/${native ? 'server-result' : 'result'}.json`, serverResult = json(serverResultPath);
    if (serverResult.artifactSha512 !== sha512 || serverResult.palSha512 !== pal.sha512 || (serverResult.requiredTests ?? serverResult.enabledRequiredTests) !== ids.length
        || serverResult.codecRoundTrips !== 176 || serverResult.disabledRequiredTests !== 1 || serverResult.qteIndependentRequiredTests !== qte.length) throw new Error('Stale installed-server suite');
    const profiles = [['enabled', native ? 'GameTestServer' : 'enabled', ids], ['disabled', native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', native ? 'QteIndependent' : 'qte-independent', qte]].map(([profile, name, expected]) => ({ profile,
            xml: xml(`${server}/${name}/${native ? 'results' : 'reports/results'}.xml`, expected), log: retain(`${server}/${name}.log`) }));
    let lateReady;
    if (loader === 'fabric' && target === '26.1.2') {
        const label = 'SpinGrabLateReadyFixed', path = `${network}/${label}-result.json`, result = json(path);
        const host = readFileSync(`${network}/${label}-host.log`, 'utf8');
        const sends = [...host.matchAll(/\[Spin Pound\] Server send: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
        if (result.minecraft !== target || result.loader !== loader || result.mode !== 'glide' || result.clients !== 2
            || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512 || result.grabDelayTicks !== 4 || result.delayedReadyRelay !== true
            || !host.includes('Deferred actual ready-idle relay until native mount') || !host.includes('Forwarded actual ready-idle relay after native mount')
            || !host.includes('[Spin Pound] PASS: mode=glide') || sends.some(event => event.kind === 'animation' && [1, 2].includes(event.ordinal) && event.pose !== 'GRAB_READY'))
            throw new Error('Controlled late-ready delivery did not preserve the actual mount playback');
        lateReady = { result: retain(path), installs: ['host', 'guest'].map(role => {
            const log = `${network}/${label}-${role}.log`, body = readFileSync(log, 'utf8');
            const mod = `${network}/${label}-${role}/mods/${basename(artifact.path)}`, library = `${network}/${label}-${role}/mods/${pal.filename}`;
            if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512 || !body.includes('[Packaged Audit] Origins verified')
                || !body.includes(`[Spin Pound] COMPLETE on ${role}`) || /AssertionError|#@!@# Game crashed!/.test(body)) throw new Error('Late-ready control failed');
            return { log: retain(log), mod: retain(mod), pal: retain(library) };
        }) };
    }
    matrix[`${loader}-${target}`] = { artifact, sha512, changedProductionEntries: changed, nestedDebugOnly: debugOnly, workflows, lateReady, serverResult: retain(serverResultPath), profiles };
}
writeFileSync(`${output}/spin-pound-core-matrix.json`, JSON.stringify({ checkedAt: new Date().toISOString(), matrix,
    baseline: retain(`${output}/spin-pound-native-baseline.json`), serverNegative: retain(`${output}/spin-pound-server-red.json`), fixtureAgeDiagnostic: retain(`${output}/spin-pound-fixture-age-red.json`),
    grabAnimationNegative: retain(`${output}/spin-pound-grab-animation-negative.json`), lateReadyNativeNegative: retain(`${output}/spin-pound-late-ready-native-negative.json`),
    lateReadyServerNegative: retain(`${output}/spin-pound-late-ready-server-negative.json`),
    source: ['src/main/java/com/cooptest/GrabMechanic.java', 'src/main/java/com/cooptest/GrabInputHandler.java', 'src/main/java/com/cooptest/GroundPoundHandler.java', 'src/main/java/com/cooptest/SpinHandler.java', 'src/main/java/com/cooptest/PoseNetworking.java',
        'src/gameTest/java/com/cooptest/gametest/SpinPoundInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/PoundLandingTests.java', 'src/gameTest/java/com/cooptest/gametest/PosePacketTests.java',
        ...['AuditSpinPoundMixin', 'AuditGroundPoundMixin', 'AuditSpinPoseMixin', 'AuditSpinAnimationMixin', 'AuditSpinPacketMixin', 'AuditFireInputSendMixin'].map(name => `src/gameTest/java/com/cooptest/gametest/mixin/${name}.java`),
        'src/gameTest/resources/coopmoves.tests.storage.mixins.json', 'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-spin-pound-progress.mjs',
        ...['neoforge1211', 'fabric12111'].flatMap(variant => ['GrabInputHandler', 'GrabMechanic', 'GroundPoundHandler', 'SpinHandler', 'PoseNetworking'].map(name => `.audit-cache/upstream/${variant}-cfr-0.152/com/cooptest/${name}.java`)),
        ...['landing', 'ordinary_control', 'expired_control', 'dive_timeout'].flatMap(name => ['test_instance', 'test_environment'].map(type => `src/gameTest/resources/data/coopmoves_tests/${type}/pound_landing_${name}.json`)),
        ...['allowed', 'mounted', 'dropped'].map(name => `src/gameTest/resources/data/coopmoves_tests/test_instance/pose_packet_ready_visual_${name}.json`)].map(retain),
    scope: 'Natural R/native interaction/default mouse charge/throw, Shift glide and release/landing, quick re-press normal pound, native helicopter pickup/launch and held-rider mega dive, damage/impulse and no-grief floor check, both-client PAL/control recovery. Separate Fabric 26.1.2 controlled delivery of an actually emitted late ready-idle update remains rejected after a native mount. Prepared creative arena/aim and ordinary impact animal; programmatic bindings/raw mouse shim, not physical input. No action clocks, launch motion or mounts seeded. Survival participant outcomes/damage balance, water, fire/elytra combinations, interruptions/lifecycle, extra observers and acoustic/pixel output remain separate checks.' }, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} spin/pound targets, ${ids.length} installed cases per target`);
