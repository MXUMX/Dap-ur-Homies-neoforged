import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename, extname } from 'node:path';
import { execFileSync } from 'node:child_process';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error('Changed retained air evidence');
    return { path, storedPath, sha256 };
}
if (process.argv.includes('--server-negative')) {
    const path = 'dist/3.1.1-port.2/air-fabric263-slap-server-negative.json', base = 'build/fabric/26.3/packaged-server-audit';
    if (existsSync(path)) throw new Error('Server negative is already frozen');
    const xml = `${base}/enabled/reports/results.xml`, log = `${base}/enabled.log`, text = readFileSync(log, 'utf8');
    const valid = execFileSync('xmllint', ['--nonet', '--xpath', "boolean(count(//testcase)=403 and count(//failure)=1 and count(//error | //skipped)=0 and count(//testcase[@name='coopmoves_tests:ordinary_slap_front_complete']/failure)=1)", xml], { encoding: 'utf8' }).trim();
    if (valid !== 'true' || !text.includes('Completed slap did not close its target screen once: front_complete/0')) throw new Error('Wrong server negative');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), log: retain(log), xml: retain(xml),
        artifact: retain(`${base}/enabled/mods/coopmod-fabric-3.1.1-port.2+mc26.3.jar`),
        source: ['src/main/java/com/cooptest/GrabInputHandler.java', 'src/main/java/com/cooptest/SlapHandler.java',
            'src/gameTest/java/com/cooptest/gametest/OrdinarySlapTests.java', 'scripts/verify-fabric-server.gradle'].map(retain),
        scope: 'First fresh Fabric 26.3 server run on the steering-corrected JAR has 402 passing cases and one ordinary_slap_front_complete failure: expected screen-close packet count1 is0 at its completion assertion. Air client code is not exercised by this dedicated-server case. No native impact/entry chronology sufficient to attribute this miss was captured. Preserve before an unchanged retry; do not erase or classify it as a timing/fixture or production failure solely because a retry passes.' }, null, 2) + '\n');
    console.log('Retained unattributed ordinary-slap screen-close failure in fresh server run'); process.exit(0);
}
if (process.argv.includes('--throw-negative')) {
    const path = 'dist/3.1.1-port.2/air-fabric263-throw-observation-negative.json', base = 'build/fabric/26.3/packaged-audit';
    if (existsSync(path)) throw new Error('Throw observation negative is already frozen');
    const logs = ['host', 'guest'].map(role => `${base}/Air-elytra-${role}.log`), host = readFileSync(logs[0], 'utf8'), guest = readFileSync(logs[1], 'utf8');
    if (!host.includes('Verified phase 3 on AuditHost:') || !host.includes('Verified phase 3 on AuditGuest:')
        || host.includes('Verified phase 4 on ') || !host.includes('observedTicks=0, groundedTicks=13')
        || !host.includes('flight=false, ground=true') || guest.includes('[Air Input] Space down') || host.includes('[Air Input] PASS:')) throw new Error('Wrong pre-boost throw miss');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), logs: logs.map(retain),
        artifact: retain(`${base}/Air-elytra-host/mods/coopmod-fabric-3.1.1-port.2+mc26.3.jar`),
        source: ['src/gameTest/java/com/cooptest/gametest/AirInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditAirMixin.java',
            'src/main/java/com/cooptest/GrabMechanic.java', 'scripts/verify-fabric-packaged.gradle'].map(retain),
        scope: 'First Fabric 26.3 elytra workflow reaches native carry and full-charge observations on both clients, then neither acknowledges phase4 airborne/pose/Y>83 for four ticks before the rider lands at x24. No Space input or boost is attempted. Passive numeric motion tracing starts only at phase5, so this trace does not attribute the throw trajectory/pose-observation miss to production, synchronization, input timing, camera/setup or performance. Preserve before unchanged retry; do not relabel a later pass as a fix or retrospectively infer a cause.' }, null, 2) + '\n');
    console.log('Retained unresolved pre-boost throw observation miss'); process.exit(0);
}
if (process.argv.includes('--steering-negative')) {
    const path = 'dist/3.1.1-port.2/air-steering-release-negative.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Steering negative is already frozen');
    const logs = ['Host', 'Guest'].map(role => `${base}/Air-steering${role}.log`), host = readFileSync(logs[0], 'utf8'), guest = readFileSync(logs[1], 'utf8');
    const samples = [...host.matchAll(/\[Air Input\] Motion: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1])).filter(row => row.phase === 6);
    if (!host.includes('Released steering retained server input: [0.0, 1.0], neutralSamples=0') || samples.length < 4
        || samples.some(row => row.forward !== 0 || row.strafe !== 1 || row.y <= 83)
        || !host.split('\n').some(line => line.includes('Verified phase 6 on AuditGuest:') && line.includes('left=false, flight=false, ground=false'))
        || guest.includes('Sent steering: 0.0,0.0') || host.includes('[Air Input] PASS:')) throw new Error('Wrong native steering-release negative');
    const artifact = `${base}/Air-steeringHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact, 'sha512') !== json('dist/3.1.1-port.2/shield-combat-core-matrix.json').matrix['neoforge-26.2'].sha512) throw new Error('Wrong unchanged steering archive');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), logs: logs.map(retain), samples,
        source: ['src/main/java/com/cooptest/GrabInputHandler.java', 'src/main/java/com/cooptest/GrabMechanic.java',
            'src/gameTest/java/com/cooptest/gametest/AirInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditAirMixin.java',
            'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireInputSendMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditDapInputMixin.java',
            'src/gameTest/java/com/cooptest/gametest/NeoForgeGameTestBootstrap.java', 'src/gameTest/resources/coopmoves.tests.storage.mixins.json',
            'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle'].map(retain),
        scope: 'Unchanged preceding NeoForge 26.2 JAR, non-flying Creative actors. Native R/interaction/default full mouse charge/throw and held A input reach real flight. Both clients acknowledge release while airborne; no neutral packet is sent, server input stays [0,1] and measured native steering acceleration remains .025 per tick through at least four Y>83 samples. Native assertion fails before throw tracking ends, so landing cleanup cannot masquerade as neutral input. This proves retained steering acceleration, not a requirement to stop existing momentum. No action clocks/throw states or post-setup actor motion seeded.' }, null, 2) + '\n');
    console.log('Retained live-airborne stale steering input and acceleration'); process.exit(0);
}
if (process.argv.includes('--elytra-negative')) {
    const path = 'dist/3.1.1-port.2/air-elytra-flight-negative.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Elytra negative is already frozen');
    const logs = ['Host', 'Guest'].map(role => `${base}/Air-elytra${role}.log`), host = readFileSync(logs[0], 'utf8');
    if (!host.includes('[Air Input] Boost:') || !host.includes('"flying":true') || !host.includes('observedTicks=0')
        || !host.includes('flight=false, ground=true') || !host.includes('AssertionError') || host.includes('[Air Input] PASS:')) throw new Error('Wrong elytra flight negative');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(),
        artifact: retain(`${base}/Air-elytraHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`), logs: logs.map(retain),
        source: ['src/main/java/com/cooptest/GrabInputHandler.java', 'src/main/java/com/cooptest/GrabMechanic.java',
            'src/gameTest/java/com/cooptest/gametest/AirInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditAirMixin.java'].map(retain),
        scope: 'Steering-corrected NeoForge 26.2 JAR. Registered Space request reaches native boost, exact impulse and immediate server fall-flying flag, then throw ownership retires. Neither client reaches four gliding ticks and both later see a grounded rider. Input is activated at audit END_CLIENT_TICK; no vanilla glide-command chronology is captured yet. This trace alone does not attribute the mismatch to production synchronization, input-fixture timing or another cause. Preserve before passive chronology tracing.' }, null, 2) + '\n');
    console.log('Retained unresolved elytra native-impulse/client-flight mismatch'); process.exit(0);
}
if (process.argv.includes('--elytra-timing-trace')) {
    const path = 'dist/3.1.1-port.2/air-elytra-end-input-trace.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Elytra timing trace is already frozen');
    const logs = ['Host', 'Guest'].map(role => `${base}/Air-elytra-trace${role}.log`), host = readFileSync(logs[0], 'utf8'), guest = readFileSync(logs[1], 'utf8');
    const commands = [...host.matchAll(/\[Air Input\] Vanilla glide command: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
    const views = [...guest.matchAll(/\[Air Input\] Glide view: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
    const artifact = `${base}/Air-elytra-traceHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (commands.length !== 2 || commands[0].edge !== 'before' || !commands[0].flying || commands[0].boosts !== 1
        || commands[1].edge !== 'after' || commands[1].flying || commands[1].boosts !== 1
        || !views.some(row => row.localRawJump && !row.localAcceptedJump)
        || host.indexOf('[Air Input] Boost:') > host.indexOf('[Air Input] Vanilla glide command:')
        || hash(artifact) !== json('dist/3.1.1-port.2/air-elytra-flight-negative.json').artifact.sha256 || host.includes('[Air Input] PASS:'))
        throw new Error('Wrong passive elytra chronology');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), logs: logs.map(retain), commands, views,
        source: ['src/gameTest/java/com/cooptest/gametest/AirInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditAirVanillaMixin.java',
            'src/gameTest/resources/coopmoves.tests.storage.mixins.json', 'src/main/java/com/cooptest/GrabMechanic.java'].map(retain),
        scope: 'Same steering-corrected JAR as the first unresolved trace. Passive server-thread before/after observer shows native mod boost first, then vanilla START_FALL_FLYING while already gliding, which changes server flying true->false. Guest first observes raw Space true while accepted jump is false, then briefly glides before cancellation. Audit activates Space in END_CLIENT_TICK, after vanilla has sampled that tick. This attributes this controlled command-order cancellation; test pre-tick input before considering any elytra gameplay rewrite. It does not retroactively attribute unrelated startup/input misses.' }, null, 2) + '\n');
    console.log('Retained vanilla command canceling earlier boost after future-tick audit input'); process.exit(0);
}
if (process.argv.includes('--elytra-range-sample')) {
    const path = 'dist/3.1.1-port.2/air-elytra-start-range-sample.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Elytra range sample is already frozen');
    const logs = ['Host', 'Guest'].map(role => `${base}/Air-elytra${role}.log`), host = readFileSync(logs[0], 'utf8');
    const artifact = `${base}/Air-elytraHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (!host.includes('Verified phase 5 on AuditHost:') || !host.includes('Verified phase 5 on AuditGuest:')
        || !host.includes('flight=true, ground=false') || !host.includes('Air client timed out') || host.includes('[Air Input] PASS:')
        || hash(artifact) !== json('dist/3.1.1-port.2/air-elytra-flight-negative.json').artifact.sha256) throw new Error('Wrong pre-tick flight sample');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), logs: logs.map(retain),
        source: ['src/gameTest/java/com/cooptest/gametest/AirInputAudit.java', 'scripts/verify-packaged.gradle'].map(retain),
        scope: 'Same unchanged steering-corrected JAR. With pre-tick Space, vanilla starts gliding before the boost, and both clients observe at least four actual gliding ticks. The workflow then times out before phase-six acknowledgements while using the four-chunk scene. No peer-removal diagnostic was active yet, so this first sample alone does not prove tracking-range loss. Preserve before adding passive removal/range observation.' }, null, 2) + '\n');
    console.log('Retained pre-tick paired glide positive and later unexplained wait'); process.exit(0);
}
if (process.argv.includes('--elytra-range-trace')) {
    const path = 'dist/3.1.1-port.2/air-elytra-four-chunk-trace.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Elytra range trace is already frozen');
    const logs = ['Host', 'Guest'].map(role => `${base}/Air-elytra-range-trace${role}.log`), host = readFileSync(logs[0], 'utf8');
    const removals = logs.flatMap(log => [...readFileSync(log, 'utf8').matchAll(/\[Air Input\] Peer removed: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1])));
    const ranges = [...host.matchAll(/\[Air Input\] Server range: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
    if (!removals.some(row => row.viewer === 'host' && row.distance > 64) || !removals.some(row => row.viewer === 'guest' && row.distance > 64)
        || !ranges.some(row => row.viewDistance === 4 && row.distance > 100 && row.gliding)
        || !host.includes('Air tracking trace stopped after native peer removal')) throw new Error('Wrong native range-removal trace');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(),
        artifact: retain(`${base}/Air-elytra-range-traceHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`), logs: logs.map(retain), removals, ranges,
        source: ['src/gameTest/java/com/cooptest/gametest/AirInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireTrackingMixin.java',
            'scripts/verify-packaged.gradle'].map(retain),
        scope: 'Pre-tick input keeps native gliding active. Actual ClientboundRemoveEntities callbacks remove the peer in each four-chunk client, at observed distances above64; server view distance is4 and the still-gliding rider reaches distance115. The audit requires both actors locally present and therefore cannot acknowledge its later stages. Diagnostic stops after the native removal rather than changing gameplay. Increase only the elytra test scene view distance; retain numerical motion/control oracles and normal gameplay.' }, null, 2) + '\n');
    console.log('Retained actual native peer culling and four-chunk fixture range'); process.exit(0);
}
if (process.argv.includes('--elytra-route-negative')) {
    const path = 'dist/3.1.1-port.2/air-elytra-straight-route-negative.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Elytra route negative is already frozen');
    const logs = ['Host', 'Guest'].map(role => `${base}/Air-elytra${role}.log`), host = readFileSync(logs[0], 'utf8');
    if (!host.includes('Verified phase 6 on AuditHost:') || !host.includes('Verified phase 6 on AuditGuest:')
        || !host.includes('Air client timed out') || !host.includes('"phase":7') || !host.includes('"distance":253.')
        || !readFileSync(`${base}/Air-elytraHost/options.txt`, 'utf8').includes('renderDistance:16')) throw new Error('Wrong straight-route negative');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), logs: logs.map(retain),
        artifact: retain(`${base}/Air-elytraHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`),
        source: ['src/gameTest/java/com/cooptest/gametest/AirInputAudit.java', 'scripts/verify-packaged.gradle'].map(retain),
        scope: 'Same production JAR, pre-tick input and sixteen-chunk scene complete paired boost and repeat-Space checks. The pilot then keeps its forward heading while pitching down, flies beyond the prepared x<=256 platform and observer range, and the later stage times out. Actual peer removal is recorded near distance253. Change only the test landing heading to turn back over the platform; no glider physics or boost clocks are rewritten.' }, null, 2) + '\n');
    console.log('Retained successful boost/repeat control and overlong test landing route'); process.exit(0);
}
if (process.argv.includes('--elytra-landing-contract')) {
    const path = 'dist/3.1.1-port.2/air-elytra-landing-contract-negative.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Landing contract sample is already frozen');
    const logs = ['Host', 'Guest'].map(role => `${base}/Air-elytra${role}.log`), host = readFileSync(logs[0], 'utf8'), guest = readFileSync(logs[1], 'utf8');
    const removals = [...guest.matchAll(/\[Air Input\] Peer removed: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
    if (!host.includes('Verified phase 6 on AuditGuest:') || !guest.includes('Landing aim: yaw=90, pitch=60')
        || !removals.some(row => row.phase === 7 && row.viewerPosition.x < -256 && row.distance > 256)
        || !guest.includes('Air native peer missing after removal; phase=7')) throw new Error('Wrong landing contract sample');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), logs: logs.map(retain), removals,
        artifact: retain(`${base}/Air-elytraHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`),
        source: ['src/gameTest/java/com/cooptest/gametest/AirInputAudit.java'].map(retain),
        scope: 'Native boost and repeat-Space pass on both clients. Turning the glider back takes it past x=-256 toward ordinary world terrain, where vanilla removes the distant peer. The audit rejects the missing peer before actual landing; it also assumes a return to the starting platform Y81, which is not an elytra contract. Replace only final recovery with each actor own grounded/supported/glide/pose/PAL/input observations plus authoritative server checks for both actors; allow native far-peer culling only after paired flight/repeat proof. Do not claim an observed landing from this failed run.' }, null, 2) + '\n');
    console.log('Retained extended native flight and invalid paired/start-height recovery requirement'); process.exit(0);
}
if (process.argv.includes('--elytra-start-control')) {
    const path = 'dist/3.1.1-port.2/air-elytra-start-control.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Elytra control is already frozen');
    const logs = ['Host', 'Guest'].map(role => `${base}/Air-elytra${role}.log`), host = readFileSync(logs[0], 'utf8');
    const artifact = `${base}/Air-elytraHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    const commands = [...host.matchAll(/\[Air Input\] Vanilla glide command: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
    if (hash(artifact) !== json('dist/3.1.1-port.2/air-elytra-flight-negative.json').artifact.sha256
        || commands.length !== 2 || commands[0].boosts !== 0 || commands[0].flying || !commands[1].flying
        || host.indexOf('[Air Input] Vanilla glide command:') > host.indexOf('[Air Input] Boost:')
        || !host.includes('[Air Input] PASS: mode=elytra') || !host.includes('boosts=1, requests=1')
        || !host.includes('scope=local-recovery') || !host.includes('supported=true')) throw new Error('Wrong unchanged elytra control');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), logs: logs.map(retain), commands,
        result: retain(`${base}/Air-elytra-result.json`), source: ['src/gameTest/java/com/cooptest/gametest/AirInputAudit.java',
            'src/gameTest/java/com/cooptest/gametest/mixin/AuditAirVanillaMixin.java', 'scripts/verify-packaged.gradle'].map(retain),
        scope: 'Same JAR as the unresolved/end-input/range controls. Pre-tick Space gives vanilla-start then boost ordering, exact native impulse, paired glide/repeat-Space proof, one request/boost, and both actors own supported landing/PAL/first-person/input recovery plus server checks. Rider naturally lands on world terrain Y-60 after leaving observer range; the carrier stays Y81. No production elytra correction. Explicit fixture revisions are input phase, view16, landing camera turn, and validating own recovery after native distant culling instead of requiring return to a platform.' }, null, 2) + '\n');
    console.log('Retained unchanged native boost, one-shot control and supported recovery'); process.exit(0);
}
function retained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && hash(value.storedPath) !== value.sha256) throw new Error('Changed retained air evidence');
    for (const child of Object.values(value)) retained(child);
}
const parentPath = 'dist/3.1.1-port.2/shield-combat-core-matrix.json', parent = json(parentPath);
retained(parent);
const controls = ['air-steering-release-negative', 'air-elytra-flight-negative', 'air-elytra-end-input-trace',
    'air-elytra-start-range-sample', 'air-elytra-four-chunk-trace', 'air-elytra-straight-route-negative',
    'air-elytra-landing-contract-negative', 'air-elytra-start-control', 'air-fabric263-slap-server-negative',
    'air-fabric263-throw-observation-negative'].map(name => `dist/3.1.1-port.2/${name}.json`);
for (const path of controls) retained(json(path));
const java = process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/java` : 'java';
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java, ['--class-path', classpath, 'scripts/InspectAuditJar.java', path], { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
    .map(name => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function).sort();
const ids = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (ids.length !== 403 || qte.length !== 8) throw new Error('Review changed air server case inventory');
function xml(path, expected) {
    const expression = [`count(//testcase)=${expected.length}`, 'count(//failure | //error | //skipped)=0',
        ...expected.map(id => `count(//testcase[@name='${id}'])=1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${expression})`, path], { encoding: 'utf8' }).trim() !== 'true') throw new Error(`Wrong installed air case set: ${path}`);
    return retain(path);
}
const records = (text, name) => [...text.matchAll(new RegExp(`\\[Air Input\\] ${name}: (\\{[^\\n]+\\})`, 'g'))].map(match => JSON.parse(match[1]));
const matrix = {};
for (const target of process.argv.includes('--all') ? ['26.1.2', '26.2', '26.3'] : ['26.2']) for (const loader of ['neoforge', 'fabric']) {
    const nf = loader === 'neoforge', key = `${loader}-${target}`, previous = parent.matrix[key];
    const base = nf ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
    const network = `${base}/packaged-audit`, pal = json('audit/pal-distributions.json').releases[target];
    const artifact = retain(`${base}/libs/coopmod${nf ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), sha512 = hash(artifact.storedPath, 'sha512');
    const before = entries(previous.artifact.storedPath), after = entries(artifact.storedPath);
    const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    if (JSON.stringify(changed) !== '["com/cooptest/GrabInputHandler.class"]') throw new Error(`Unrelated production changes: ${key}: ${changed}`);
    const workflows = {};
    for (const mode of ['steering', 'elytra']) {
        const elytra = mode === 'elytra', label = `Air-${mode}`, resultPath = `${network}/${label}-result.json`, result = json(resultPath);
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
            || result.clients !== 2 || result.mode !== mode || !result.creativeNonFlying || !result.nativeGrabThrowAndKeys
            || result.clocksSeeded !== false || result.motionOrThrowStateSeeded !== false || !result.localStorageProbe || !result.startTickJump
            || result.viewDistance !== (elytra ? 16 : 4) || JSON.stringify(result.phases) !== '[1,2,3,4,5,6,7]') throw new Error('Wrong native air producer');
        const names = nf ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
        const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
        const pass = host.match(/\[Air Input\] PASS: mode=(\w+),[^\n]+heldSamples=(\d+), neutralSamples=(\d+), boosts=(\d+), requests=(\d+), appliedDirections=(\d+)/);
        if (!pass || pass[1] !== mode || !host.includes('[Audit Runtime] World-local usable bytes=')
            || !host.includes('original low-space guard retained') || (elytra ? pass[4] !== '1' || pass[5] !== '1'
                : Number(pass[2]) < 4 || Number(pass[3]) < 4 || pass[4] !== '0' || pass[5] !== '0' || pass[6] !== '15')) throw new Error('Wrong native air completion');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const phases = [...host.matchAll(new RegExp(`\\[Air Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(phases) !== '[-2,-1,1,2,3,4,5,6,7]') throw new Error('Missing ordered native air observations');
            const line = phase => host.split('\n').find(value => value.includes(`Verified phase ${phase} on ${role}:`));
            if (Number(line(-1).match(/groundedTicks=(\d+)/)?.[1] ?? 0) < 10) throw new Error('Missing grounded air preflight');
            for (const phase of [1, 2, 3, 4, 5, 6, 7]) if (Number(line(phase).match(/observedTicks=(\d+)/)?.[1] ?? 0) < 4) throw new Error('Missing repeated native air observations');
            if (!line(1).includes('pal=[grab_ready') || !line(2).includes('maps=true, pal=[grab_holding, ]')
                || !line(4).includes('maps=false') || !line(4).includes('flight=false, ground=false')) throw new Error('No native readiness/carry/throw');
            for (const phase of [5, 6]) if (!line(phase).includes(`flight=${elytra}, ground=false`)) throw new Error('Wrong airborne/gliding view');
            if (!line(7).includes('firstPerson=false, flight=false, ground=true') && elytra) throw new Error('Incomplete local glide recovery');
            if (!line(7).includes('inputChecked=true') || elytra && (!line(7).includes('scope=local-recovery') || !line(7).includes('supported=true'))
                || !elytra && !line(7).includes('pal=[, ], firstPerson=false')) throw new Error('Air retained playback/input state');
        }
        const motions = records(host, 'Motion'), boosts = records(host, 'Boost'), commands = records(host, 'Vanilla glide command');
        const distance = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
        if (elytra) {
            if (boosts.length !== 1 || boosts[0].phase !== 5 || !boosts[0].flying || boosts[0].thrown || distance(boosts[0].delta, boosts[0].expected) > 1e-6
                || commands.length !== 2 || commands[0].edge !== 'before' || commands[0].flying || commands[0].boosts !== 0
                || commands[1].edge !== 'after' || !commands[1].flying || commands[1].boosts !== 0
                || host.indexOf('[Air Input] Vanilla glide command:') > host.indexOf('[Air Input] Boost:')) throw new Error('Wrong native boost impulse/vanilla chronology');
        } else {
            for (const [forward, strafe] of [[0, 1], [1, 0], [-1, 0], [0, -1]]) if (!motions.some(row => row.phase === 5 && row.forward === forward && row.strafe === strafe)) throw new Error('Missing native steering direction');
            const neutral = motions.filter(row => row.phase === 6 && row.forward === 0 && row.strafe === 0);
            if (neutral.length < 4 || motions.some(row => row.y <= 83 || distance(row.delta, row.expected) > 1e-6)
                || neutral.some(row => distance(row.delta, { x: 0, y: 0, z: 0 }) > 1e-6) || boosts.length || commands.length) throw new Error('Missing native neutral acceleration control');
        }
        const installs = names.map((name, index) => {
            const logPath = `${network}/${name}.log`, log = readFileSync(logPath, 'utf8');
            const mod = `${network}/${name}/mods/${basename(artifact.path)}`, library = `${network}/${name}/mods/${pal.filename}`;
            const sends = [...log.matchAll(/\[Air Input\] Sent steering: (-?[\d.]+),(-?[\d.]+)/g)].map(match => [Number(match[1]), Number(match[2])]);
            const spaces = [...log.matchAll(/\[Air Input\] Space down at phase (\d+); startTick=true/g)].map(match => Number(match[1]));
            const requests = [...log.matchAll(/\[Air Input\] Sent boost/g)].length;
            if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512 || !log.includes('[Packaged Audit] Origins verified')
                || !log.includes(`[Air Input] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!/.test(log)
                || JSON.stringify(spaces) !== (index && elytra ? '[5,6]' : '[]') || requests !== (index && elytra ? 1 : 0)) throw new Error('Wrong air installation/input source');
            if (!elytra && index) {
                if (JSON.stringify(sends.at(-1)) !== '[0,0]' || sends.filter(([f, s]) => f === 0 && s === 0).length !== 1
                    || [[0, 1], [1, 0], [-1, 0], [0, -1]].some(([f, s]) => !sends.some(row => row[0] === f && row[1] === s))) throw new Error('No actual four-direction/final-neutral sends');
            } else if (sends.length) throw new Error('Unexpected steering sender');
            return { mod: retain(mod), pal: retain(library), log: retain(logPath), steeringPackets: sends, spacePhases: spaces, boostRequests: requests,
                peerRemovals: records(log, 'Peer removed') };
        });
        workflows[mode] = { result: retain(resultPath), motions, boosts, commands, installs };
    }
    const serverBase = nf ? network : `${base}/packaged-server-audit`, serverPath = `${serverBase}/${nf ? 'server-result' : 'result'}.json`, server = json(serverPath);
    if (server.artifactSha512 !== sha512 || server.palSha512 !== pal.sha512 || (server.requiredTests ?? server.enabledRequiredTests) !== ids.length
        || server.codecRoundTrips !== 176 || server.disabledRequiredTests !== 1 || server.qteIndependentRequiredTests !== qte.length) throw new Error('Wrong fresh air server suite');
    const profiles = [['enabled', nf ? 'GameTestServer' : 'enabled', ids], ['disabled', nf ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', nf ? 'QteIndependent' : 'qte-independent', qte]].map(([profile, name, expected]) => {
            const mod = `${serverBase}/${name}/mods/${basename(artifact.path)}`, library = `${serverBase}/${name}/mods/${pal.filename}`;
            const log = `${serverBase}/${name}.log`, text = readFileSync(log, 'utf8');
            if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512
                || !text.includes(nf ? '[Packaged Audit] Origins verified' : '[Fabric Server Audit] Dedicated-server origins and classpath verified')) throw new Error('Wrong server air installation');
            return { profile, mod: retain(mod), pal: retain(library), xml: xml(`${serverBase}/${name}/${nf ? 'results' : 'reports/results'}.xml`, expected), log: retain(log) };
        });
    matrix[key] = { artifact, sha512, changedProductionEntries: changed, workflows, serverResult: retain(serverPath), profiles };
}
if (matrix['neoforge-26.2'] && matrix['neoforge-26.2'].artifact.sha256 !== json('dist/3.1.1-port.2/air-elytra-start-control.json').artifact.sha256) throw new Error('Elytra fixture control changed production');
for (const name of ['air-fabric263-slap-server-negative', 'air-fabric263-throw-observation-negative']) {
    if (matrix['fabric-26.3'] && matrix['fabric-26.3'].artifact.sha256 !== json(`dist/3.1.1-port.2/${name}.json`).artifact.sha256) throw new Error('Fabric 26.3 retry changed production');
}
writeFileSync('dist/3.1.1-port.2/air-controls-core-matrix.json', JSON.stringify({ checkedAt: new Date().toISOString(), matrix,
    precedingCheckpoint: retain(parentPath), controls: controls.map(retain),
    unresolvedMisses: 'The first Fabric 26.3 server run misses ordinary_slap_front_complete screen-close; its first elytra workflow misses phase4 airborne observation before any boost input. Identical-JAR retries pass. Both original traces are retained and remain unattributed, not fixes or clean first attempts.',
    inputObservation: 'Guest phase-six acknowledgement carries the actual rider key-release state; host acknowledgement observes peer flight, not remote keys. Numerical server samples prove neutral steering separately.',
    source: ['src/main/java/com/cooptest/GrabInputHandler.java', 'src/main/java/com/cooptest/GrabMechanic.java',
        'src/gameTest/java/com/cooptest/gametest/AirInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditAirMixin.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditAirVanillaMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireInputSendMixin.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireTrackingMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditDapInputMixin.java',
        'src/gameTest/java/com/cooptest/gametest/NeoForgeGameTestBootstrap.java', 'fabric/src/gametest/java/com/cooptest/fabric/test/FabricNetworkVerification.java',
        'src/gameTest/resources/coopmoves.tests.storage.mixins.json', 'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle',
        'scripts/collect-air-progress.mjs', ...['neoforge1211', 'fabric12111'].flatMap(variant => ['GrabInputHandler.java', 'GrabMechanic.java']
            .map(file => `.audit-cache/upstream/${variant}-cfr-0.152/com/cooptest/${file}`))].map(retain),
    scope: 'All six: two real packaged client JVMs and integrated logical server, native R/partner-interaction/default full mouse-charge throw; four bound WASD directions produce measured native .025 steering acceleration, final key release sends one neutral packet and yields at least four zero-added-acceleration samples while real throw ownership remains active and rider Y>83. This does not zero coasting momentum. Separate actual elytra/Space flight: vanilla starts gliding before native 1.5-view + .5-up boost, exactly one request/boost, paired observed glide and repeat-Space control, native supported landing and recovered own PAL/first-person/movement with authoritative server cleanup. Elytra itself is unchanged. Non-flying Creative actors, prepared terrain/positions/equipment and camera route, bound-input/mouse-poll shim, not Survival damage/balance, physical OS input, diagonal steering, pixel/audio certification, third observers or lifecycle/overlap stress. Action clocks, throw state and post-setup actor motion are not seeded. Test-only local-space guard avoids known macOS global-mount enumeration wait. Final elytra recovery permits observed native distant culling only after paired flight proof and checks each own actor plus server, not return to the initial platform. Retained failed timing/range/route fixtures and identical-JAR controls explicitly separate audit corrections from gameplay. Fresh exact-artifact 403-case/176-codec/disabled/independent-QTE server suites on all targets; original official 1.21.x runtime not executed.' }, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} air-control targets with fresh server evidence`);
