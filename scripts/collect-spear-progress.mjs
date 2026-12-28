import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename, extname } from 'node:path';
import { execFileSync } from 'node:child_process';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error('Changed retained spear evidence');
    return { path, storedPath, sha256 };
}
if (process.argv.includes('--server-fixture-negative')) {
    const path = 'dist/3.1.1-port.2/spear-server-query-fixture-negative.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Spear fixture negative already retained');
    const log = `${base}/GameTestServer.log`, text = readFileSync(log, 'utf8');
    if (!text.includes('7 required tests failed') || !text.includes('Native spear impact did not damage target')
        || !text.includes("TranslatableContents' arguments must be either")) throw new Error('Wrong query-fixture negative');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(),
        artifact: retain(`${base}/GameTestServer/mods/coopmod-3.1.1-port.2+mc26.2.jar`),
        log: retain(log), xml: retain(`${base}/GameTestServer/results.xml`),
        source: ['src/gameTest/java/com/cooptest/gametest/SpearTests.java', 'src/gameTest/java/com/cooptest/gametest/TestPlayers.java',
            'src/main/java/com/cooptest/SpearStrikeHandler.java'].map(retain),
        scope: 'Initial new server spear fixtures use lookup/query-list-only players as targets, not entity-manager spawns. Seven new cases fail targeting/impact or empty-list assumptions; vanilla also throws while formatting a null-message UnknownGameTestException at reporting time. Item/default tests pass. Preserve before changing only target fixtures to native world-managed mobs. This initial record alone is not proof of a production targeting failure or a completed fixture attribution.' }, null, 2) + '\n');
    console.log('Retained initial lookup-only targeting-fixture failure'); process.exit(0);
}
if (process.argv.includes('--native-target-negative')) {
    const path = 'dist/3.1.1-port.2/spear-server-native-target-negative.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Native-target negative already retained');
    const artifact = `${base}/GameTestServer/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact) !== json('dist/3.1.1-port.2/spear-server-query-fixture-negative.json').artifact.sha256) throw new Error('Target fixture retry changed production');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact),
        log: retain(`${base}/GameTestServer.log`), xml: retain(`${base}/GameTestServer/results.xml`),
        source: retain('src/gameTest/java/com/cooptest/gametest/SpearTests.java'),
        scope: 'Same production JAR, replacing lookup-only target players with world-managed zombies leaves two failing cases: missile_hit damage and ride_window target acquisition. Other new targeting/steering/hit cases now pass. Preserve before aiming the close-range missile fixture at its target center and adding ride-window geometry diagnostics. This record does not yet attribute the remaining misses.' }, null, 2) + '\n');
    console.log('Retained two remaining native-target fixture misses'); process.exit(0);
}
if (process.argv.includes('--flight-negative')) {
    const path = 'dist/3.1.1-port.2/spear-native-impact-wait-negative.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Flight negative already retained');
    const logs = ['Host', 'Guest'].map(role => `${base}/Spear-normal${role}.log`), text = readFileSync(logs[0], 'utf8');
    if (!text.includes('Verified phase 5 on AuditHost: flying=true, snapshot=true') || !text.includes('Verified phase 5 on AuditGuest: flying=true, snapshot=true')
        || !text.includes('Spear client timed out') || text.includes('[Spear Input] Damage:') || text.includes('[Spear Input] PASS:')) throw new Error('Wrong flight negative');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(),
        artifact: retain(`${base}/Spear-normalHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`), logs: logs.map(retain),
        source: ['src/gameTest/java/com/cooptest/gametest/SpearInputAudit.java', 'src/main/java/com/cooptest/SpearStrikeHandler.java',
            'src/main/java/com/cooptest/client/SpearStrikeClientHandler.java'].map(retain),
        scope: 'First native ordinary-spear flow reaches actual grab/throw, held-trident poll, both-client flying/render snapshot observations and client steering/ack sends. Server then waits for its ALLOW_DAMAGE observer and clients eventually time out. No passive impact-state/target-health trace was active, so this does not yet distinguish absent collision/damage from an insufficient observer.' }, null, 2) + '\n');
    console.log('Retained native steering positive and unresolved damage-observer wait'); process.exit(0);
}
if (process.argv.includes('--impact-state-negative')) {
    const path = 'dist/3.1.1-port.2/spear-native-impact-state-negative.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Impact-state negative already retained');
    const logs = ['Host', 'Guest'].map(role => `${base}/Spear-normal${role}.log`), text = readFileSync(logs[0], 'utf8');
    const artifact = `${base}/Spear-normalHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact) !== json('dist/3.1.1-port.2/spear-native-impact-wait-negative.json').artifact.sha256
        || !text.includes('"chain":1') || !text.includes('"targetHealth":100.0') || !text.includes('No damage observation before landing')) throw new Error('Wrong impact-state trace');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), logs: logs.map(retain),
        source: retain('src/gameTest/java/com/cooptest/gametest/SpearInputAudit.java'),
        scope: 'Same gameplay JAR as the first native wait. Passive post-tick state records native chain1 and target ID in hitThisThrow at close range, but target health remains100 and the ALLOW_DAMAGE observer is not reached. This rules out absent collision bookkeeping, not immunity or an earlier damage-boundary rejection. Preserve before tracing LivingEntity hurtServer entry/return.' }, null, 2) + '\n');
    console.log('Retained native collision bookkeeping without target damage'); process.exit(0);
}
if (process.argv.includes('--boundary-negative')) {
    const path = 'dist/3.1.1-port.2/spear-native-filtered-boundary-negative.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Filtered boundary negative already retained');
    const logs = ['Host', 'Guest'].map(role => `${base}/Spear-normal${role}.log`), text = readFileSync(logs[0], 'utf8');
    if (!text.includes('"chain":1') || text.includes('[Spear Input] Hurt boundary:')) throw new Error('Wrong filtered boundary trace');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(),
        artifact: retain(`${base}/Spear-normalHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`), logs: logs.map(retain),
        source: ['src/gameTest/java/com/cooptest/gametest/SpearInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditSpearDamageMixin.java',
            'src/gameTest/java/com/cooptest/gametest/mixin/AuditSpearServerMixin.java',
            'src/gameTest/resources/coopmoves.tests.storage.mixins.json'].map(retain),
        scope: 'Native collision bookkeeping repeats but the LivingEntity boundary observer filtered by fixture target identity sees no calls. Target health stays100. Actual hit ID versus fixture ID and other victim boundaries were not captured, so preserve before broadening passive observation; no gameplay correction or immunity attribution is established.' }, null, 2) + '\n');
    console.log('Retained filtered-boundary miss before observing actual victim identity'); process.exit(0);
}
if (process.argv.includes('--matrix-negative')) {
    const index = process.argv.indexOf('--matrix-negative'), key = process.argv[index + 1], mode = process.argv[index + 2], label = process.argv[index + 3];
    const match = /^(neoforge|fabric)-(26\.1\.2|26\.2|26\.3)$/.exec(key ?? '');
    if (!match || !['normal', 'missile'].includes(mode) || !/^[a-z0-9-]{1,40}$/.test(label ?? '')) throw new Error('Invalid matrix-negative arguments');
    const [, loader, target] = match, nf = loader === 'neoforge', base = nf ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
    const network = `${base}/packaged-audit`, workflow = `Spear-${mode}`, path = `dist/3.1.1-port.2/spear-${key}-${mode}-${label}-negative.json`;
    if (existsSync(path)) throw new Error('Matrix negative already retained');
    const names = nf ? [`${workflow}Host`, `${workflow}Guest`] : [`${workflow}-host`, `${workflow}-guest`], logs = names.map(name => `${network}/${name}.log`);
    if (readFileSync(logs[0], 'utf8').includes('[Spear Input] PASS:')) throw new Error('Cannot retain positive as negative');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), key, mode, label,
        artifact: retain(`${network}/${names[0]}/mods/coopmod${nf ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), logs: logs.map(retain),
        source: retain('src/gameTest/java/com/cooptest/gametest/SpearInputAudit.java'),
        scope: 'Preserved matrix miss before changing the indicated fixture/implementation. Recorded events establish this attempt only; no root cause or fix is inferred by this generic capture.' }, null, 2) + '\n');
    console.log(`Retained ${key}/${mode}/${label} miss`); process.exit(0);
}
if (process.argv.includes('--trace-negative')) {
    const label = process.argv[process.argv.indexOf('--trace-negative') + 1];
    if (!/^[a-z0-9-]{1,40}$/.test(label ?? '')) throw new Error('Invalid trace label');
    const path = `dist/3.1.1-port.2/spear-native-${label}-negative.json`, base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Trace negative already retained');
    const workflow = process.argv.includes('--missile') ? 'Spear-missile' : 'Spear-normal';
    const logs = ['Host', 'Guest'].map(role => `${base}/${workflow}${role}.log`);
    if (readFileSync(logs[0], 'utf8').includes('[Spear Input] PASS:')) throw new Error('Cannot retain positive as negative');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), label,
        artifact: retain(`${base}/${workflow}Host/mods/coopmod-3.1.1-port.2+mc26.2.jar`), logs: logs.map(retain),
        source: ['src/gameTest/java/com/cooptest/gametest/SpearInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditSpearDamageMixin.java',
            'src/gameTest/resources/coopmoves.tests.storage.mixins.json'].map(retain),
        scope: 'Retained diagnostic miss before the next observation change. Read recorded events for this run; no root cause or production correction is inferred from this generic capture.' }, null, 2) + '\n');
    console.log(`Retained native ${label} diagnostic miss`); process.exit(0);
}
if (process.argv.includes('--uuid-control')) {
    const path = 'dist/3.1.1-port.2/spear-native-uuid-control.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('UUID control already retained');
    const logs = ['Host', 'Guest'].map(role => `${base}/Spear-normal${role}.log`), text = readFileSync(logs[0], 'utf8');
    const artifact = `${base}/Spear-normalHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact) !== json('dist/3.1.1-port.2/spear-native-impact-wait-negative.json').artifact.sha256
        || !text.includes('oldRemoval=UNLOADED_TO_CHUNK') || !text.includes('[Spear Input] Damage:')
        || !text.includes('[Spear Input] PASS: mode=normal') || !text.includes('damageRequests=1')) throw new Error('Wrong same-JAR UUID control');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), logs: logs.map(retain),
        result: retain(`${base}/Spear-normal-result.json`),
        source: ['src/gameTest/java/com/cooptest/gametest/SpearInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditSpearDamageMixin.java',
            'src/gameTest/java/com/cooptest/gametest/mixin/AuditSpearServerMixin.java'].map(retain),
        scope: 'Unchanged gameplay JAR completes native ordinary spear flow. Passive replacement trace records the same UUID changing from unloaded-to-chunk original entity to a live instance. Following that UUID corrects the stale object observer: actual selected victim is the live fixture, its native hurtServer returns true, incoming amount matches native speed scaling, health drops with helmet mitigation, and both clients recover pose/steering/PAL/first-person/input through landing. Earlier identity-filtered waits are not damage failures. The separate wide-boundary run with no collision bookkeeping remains an unclassified trajectory/observation miss; do not attribute that miss to stale identity.' }, null, 2) + '\n');
    console.log('Retained unchanged native strike and UUID-bound observer control'); process.exit(0);
}
if (process.argv.includes('--missile-negative')) {
    const path = 'dist/3.1.1-port.2/spear-native-missile-fallthrough-negative.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Missile negative already retained');
    const logs = ['Host', 'Guest'].map(role => `${base}/Spear-missile${role}.log`), text = readFileSync(logs[0], 'utf8');
    if (!text.includes('"amount":60.0') || !text.includes('Wrong native spear damage 24.0/60.0')
        || !text.includes('[Spear] tick failed:')) throw new Error('Wrong missile fall-through trace');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(),
        artifact: retain(`${base}/Spear-missileHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`), logs: logs.map(retain),
        source: ['src/main/java/com/cooptest/SpearStrikeHandler.java', 'src/gameTest/java/com/cooptest/gametest/SpearInputAudit.java'].map(retain),
        scope: 'Native missile flow records primary player-attack damage60, separately identified blast request, then an ordinary player-attack attempt24 while the missile remains spent and right-click held. The audit throws on that wrong second primary request; production catches it and clears spear states, so later behavior is not an unmodified recovery control. The extra ordinary-strike attempt is the demonstrated bug; no second health reduction is claimed through vanilla hurt cooldown.' }, null, 2) + '\n');
    console.log('Retained native spent-missile fall-through into ordinary strike'); process.exit(0);
}
if (process.argv.includes('--spent-regression-negative')) {
    const path = 'dist/3.1.1-port.2/spear-spent-development-negative.json', xml = 'build/spear-focused/results.xml';
    if (existsSync(path)) throw new Error('Spent regression already retained');
    const expression = "boolean(count(//testcase)=12 and count(//failure)=1 and count(//testcase[@name='coopmoves_tests:spear_missile_hit']/failure)=1 and count(//error | //skipped)=0)";
    if (execFileSync('xmllint', ['--nonet', '--xpath', expression, xml], { encoding: 'utf8' }).trim() !== 'true') throw new Error('Wrong focused negative');
    const artifact = json('dist/3.1.1-port.2/spear-native-missile-fallthrough-negative.json').artifact;
    const classPath = 'build/classes/java/main/com/cooptest/SpearStrikeHandler.class';
    const classHash = createHash('sha256').update(execFileSync('unzip', ['-p', artifact.storedPath, 'com/cooptest/SpearStrikeHandler.class'])).digest('hex');
    if (hash(classPath) !== classHash) throw new Error('Focused negative used a different spear implementation');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact, classHash, developmentClass: retain(classPath), xml: retain(xml),
        source: ['src/main/java/com/cooptest/SpearStrikeHandler.java', 'src/gameTest/java/com/cooptest/gametest/SpearTests.java', 'scripts/verify-spear-focused.gradle'].map(retain),
        scope: 'Development-only twelve-case run fails only spent missile_hit and passes eleven controls. The loaded development SpearStrikeHandler class is byte-identical to the retained native-failure JAR class. Native target health100 permits checking extra ordinary-chain bookkeeping after the primary missile hit. This is not a full packaged-server baseline; the independent native two-client trace proves the extra attempt on the actual installed JAR.' }, null, 2) + '\n');
    console.log('Retained one spent-missile regression and eleven focused controls'); process.exit(0);
}
if (process.argv.includes('--upward-controls')) {
    const path = 'dist/3.1.1-port.2/spear-upward-positive-controls.json';
    if (existsSync(path)) throw new Error('Upward controls already retained');
    const workflows = {};
    for (const [key, base, nf] of [['neoforge-26.2', 'build', true], ['fabric-26.2', 'build/fabric/26.2', false], ['neoforge-26.1.2', 'build/versions/26.1.2', true]]) {
        for (const mode of ['normal', 'missile']) {
            const label = `Spear-${mode}`, network = `${base}/packaged-audit`, names = nf ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
            const result = `${network}/${label}-result.json`, metadata = json(result);
            if (metadata.launchPitch !== undefined || !readFileSync(`${network}/${names[0]}.log`, 'utf8').includes(`[Spear Input] PASS: mode=${mode}`)) throw new Error('Wrong pre-level positive control');
            workflows[`${key}-${mode}`] = { result: retain(result), logs: names.map(name => retain(`${network}/${name}.log`)) };
        }
    }
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), workflows,
        source: json('dist/3.1.1-port.2/spear-fabric-26.1.2-normal-upward-launch-negative.json').source,
        scope: 'Six successful native workflows before revising the shared launch fixture from pitch -35 to level0. Source is the retained pre-level audit, not the final later observer version. Preserve these positives before rerunning canonical workflows on the uniform level-launch fixture. No new production changes are implied.' }, null, 2) + '\n');
    console.log('Retained six pre-level native positive controls'); process.exit(0);
}
function retained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && hash(value.storedPath) !== value.sha256) throw new Error('Changed retained spear evidence');
    for (const child of Object.values(value)) retained(child);
}
const parentPath = 'dist/3.1.1-port.2/air-controls-core-matrix.json', parent = json(parentPath); retained(parent);
const controls = ['spear-server-query-fixture-negative', 'spear-server-native-target-negative', 'spear-native-impact-wait-negative',
    'spear-native-impact-state-negative', 'spear-native-filtered-boundary-negative', 'spear-native-wide-boundary-negative',
    'spear-native-selected-victim-negative', 'spear-native-uuid-control', 'spear-native-missile-fallthrough-negative',
    'spear-spent-development-negative', 'spear-native-missile-aim-stop-negative', 'spear-upward-positive-controls'].map(name => `dist/3.1.1-port.2/${name}.json`);
controls.push(...readdirSync('dist/3.1.1-port.2').filter(name => /^spear-(?:neoforge|fabric)-.+-negative\.json$/.test(name)).sort().map(name => `dist/3.1.1-port.2/${name}`));
for (const path of controls) retained(json(path));
const java = name => process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/${name}` : name;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path], { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const inspect = (path, name) => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, name], { encoding: 'utf8', maxBuffer: 5 * 1024 * 1024 });
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
    .map(name => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function).sort();
const ids = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (ids.length !== 415 || qte.length !== 8 || cases.filter(id => id.startsWith('coopmoves_tests:spear_')).length !== 12) throw new Error('Review changed spear case inventory');
function xml(path, expected) {
    const expression = [`count(//testcase)=${expected.length}`, 'count(//failure | //error | //skipped)=0',
        ...expected.map(id => `count(//testcase[@name='${id}'])=1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${expression})`, path], { encoding: 'utf8' }).trim() !== 'true') throw new Error(`Wrong spear case set: ${path}`);
    return retain(path);
}
const records = (text, name) => [...text.matchAll(new RegExp(`\\[Spear Input\\] ${name}: (\\{[^\\n]+\\})`, 'g'))].map(match => JSON.parse(match[1]));
const allowed = new Set(['com/cooptest/CoopMovesConfig.class', 'com/cooptest/GrabInputHandler.class',
    'com/cooptest/client/SpearStrikeClientHandler.class', 'com/cooptest/client/PlayerPoseSnapshot.class',
    'com/cooptest/mixin/client/PlayerEntityRendererMixin.class', 'com/cooptest/platform/PlatformNeoForge.class']);
const matrix = {};
for (const target of process.argv.includes('--all') ? ['26.1.2', '26.2', '26.3'] : ['26.2']) for (const loader of process.argv.includes('--neoforge-only') ? ['neoforge'] : ['neoforge', 'fabric']) {
    const nf = loader === 'neoforge', key = `${loader}-${target}`, previous = parent.matrix[key];
    const base = nf ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
    const network = `${base}/packaged-audit`, pal = json('audit/pal-distributions.json').releases[target];
    const artifact = retain(`${base}/libs/coopmod${nf ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), sha512 = hash(artifact.storedPath, 'sha512');
    const before = entries(previous.artifact.storedPath), after = entries(artifact.storedPath);
    const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    if (changed.some(path => !allowed.has(path) && !/^com\/cooptest\/SpearStrikeHandler(\$[^/]+)?\.class$/.test(path))
        || Object.keys(before).some(path => !after[path]) || ['SpearAckPayload', 'SpearPosePayload'].some(name => !after[`com/cooptest/SpearStrikeHandler$${name}.class`])) throw new Error(`Unrelated or incomplete spear changes: ${key}: ${changed}`);
    for (const name of [...allowed].filter(path => !path.includes('PlatformNeoForge') || nf)) if (!changed.includes(name)) throw new Error(`Missing expected spear implementation change: ${key}: ${name}`);
    const workflows = {};
    for (const mode of ['normal', 'missile']) {
        const missile = mode === 'missile', label = `Spear-${mode}`, resultPath = `${network}/${label}-result.json`, result = json(resultPath);
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
            || result.clients !== 2 || result.missile !== missile || !result.creativeNonFlying || !result.nativeGrabThrowAndItemInput || !result.worldManagedTarget || result.launchPitch !== 0
            || result.clocksSeeded !== false || result.spearStateSeeded !== false || JSON.stringify(result.phases) !== '[1,2,3,4,5,6,7]') throw new Error(`Wrong native spear producer: ${key}/${mode}`);
        const names = nf ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
        const host = readFileSync(`${network}/${names[0]}.log`, 'utf8'), damage = records(host, 'Damage'), impact = records(host, 'Impact verified');
        const boundaries = records(host, 'Hurt boundary'), selected = records(host, 'Selected');
        if (!host.includes(`[Spear Input] PASS: mode=${mode}`) || !host.includes('damageRequests=1') || damage.length !== 1 || damage[0].phase !== 5
            || Math.abs(damage[0].amount - damage[0].expected) > 1e-4 || missile && damage[0].amount !== 60
            || impact.length !== 1 || !impact[0].acknowledged || impact[0].chain !== (missile ? 0 : 1) || impact[0].spent !== missile || impact[0].targetHealth >= 100
            || !boundaries.some(row => row.edge === 'after' && row.result === 'true' && row.amount === damage[0].amount && row.health < 100)
            || !missile && !selected.some(row => row.fixture && row.uuid === row.fixtureUuid && !row.client)) throw new Error(`Missing native spear impact/ack proof: ${key}/${mode}`);
        for (const role of ['AuditHost', 'AuditGuest']) {
            const phases = [...host.matchAll(new RegExp(`\\[Spear Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(phases) !== '[-2,-1,1,2,3,4,5,6,7]') throw new Error('Missing ordered spear observations');
            const line = phase => host.split('\n').find(value => value.includes(`Verified phase ${phase} on ${role}:`));
            if (Number(line(-1).match(/groundedTicks=(\d+)/)?.[1] ?? 0) < 10) throw new Error('Missing grounded spear preflight');
            for (const phase of [1, 2, 3, 4, 5, 6, 7]) if (Number(line(phase).match(/observedTicks=(\d+)/)?.[1] ?? 0) < 4) throw new Error('Missing repeated spear observations');
            if (!line(5).includes('flying=true, snapshot=true') || !line(5).includes('maps=false') || !line(5).includes('ground=false')) throw new Error('Missing paired spear pose/snapshot view');
            if (role === 'AuditGuest' && (Number(line(5).match(/acks=(\d+)/)?.[1] ?? 0) < 1 || Number(line(5).match(/samples=(\d+)/)?.[1] ?? 0) < 1)) throw new Error('Missing native client steering');
            for (const phase of [6, 7]) if (!line(phase).includes('flying=false, snapshot=false, steering=false, maps=false, pal=[, ], firstPerson=false') || !line(phase).includes('inputChecked=true')) throw new Error('Spear playback/input state was not recovered');
        }
        const installs = names.map((name, index) => {
            const logPath = `${network}/${name}.log`, text = readFileSync(logPath, 'utf8');
            const mod = `${network}/${name}/mods/${basename(artifact.path)}`, library = `${network}/${name}/mods/${pal.filename}`;
            const holds = [...text.matchAll(/\[Spear Input\] Hold: (true|false)/g)].map(match => match[1] === 'true');
            const acks = [...text.matchAll(/\[Spear Input\] Ack: (true|false)/g)].map(match => match[1] === 'true');
            const steering = records(text, 'Client steering');
            if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512 || !text.includes('[Packaged Audit] Origins verified')
                || !text.includes(`[Spear Input] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!|\[Spear\] (tick|nuke) failed/.test(text)
                || JSON.stringify(holds) !== (index ? '[true,false]' : '[]') || index && (!acks.length || acks.some(value => !value) || !steering.length)
                || !index && (acks.length || steering.length)) throw new Error(`Wrong installed spear/input source: ${key}/${mode}/${index}`);
            return { mod: retain(mod), pal: retain(library), log: retain(logPath), holds, acks, steering };
        });
        workflows[mode] = { result: retain(resultPath), damage, blasts: records(host, 'Blast damage'), impact, boundaries, selected, installs };
    }
    const serverBase = nf ? network : `${base}/packaged-server-audit`, serverPath = `${serverBase}/${nf ? 'server-result' : 'result'}.json`, server = json(serverPath);
    if (server.artifactSha512 !== sha512 || server.palSha512 !== pal.sha512 || (server.requiredTests ?? server.enabledRequiredTests) !== ids.length
        || server.codecRoundTrips !== 178 || server.disabledRequiredTests !== 1 || server.qteIndependentRequiredTests !== qte.length) throw new Error('Wrong new spear server suite');
    const profiles = [['enabled', nf ? 'GameTestServer' : 'enabled', ids], ['disabled', nf ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', nf ? 'QteIndependent' : 'qte-independent', qte]].map(([profile, name, expected]) => {
            const mod = `${serverBase}/${name}/mods/${basename(artifact.path)}`, library = `${serverBase}/${name}/mods/${pal.filename}`;
            const log = `${serverBase}/${name}.log`, text = readFileSync(log, 'utf8');
            if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512
                || !text.includes(nf ? '[Packaged Audit] Origins verified' : '[Fabric Server Audit] Dedicated-server origins and classpath verified')) throw new Error('Wrong spear server installation');
            return { profile, mod: retain(mod), pal: retain(library), xml: xml(`${serverBase}/${name}/${nf ? 'results' : 'reports/results'}.xml`, expected), log: retain(log) };
        });
    matrix[key] = { artifact, sha512, changedProductionEntries: changed, workflows, serverResult: retain(serverPath), profiles };
}
if (matrix['neoforge-26.2']) {
    const old = json('dist/3.1.1-port.2/spear-native-uuid-control.json').artifact.storedPath, current = matrix['neoforge-26.2'].artifact.storedPath;
    const before = entries(old), after = entries(current), changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    if (!changed.includes('com/cooptest/SpearStrikeHandler.class') || changed.some(path => !/^com\/cooptest\/SpearStrikeHandler(\$[^/]+)?\.class$/.test(path))) throw new Error('Missile guard changed unrelated production');
    for (const path of changed.filter(path => path.includes('$'))) if (inspect(old, path.replaceAll('/', '.').replace(/\.class$/, '')) !== inspect(current, path.replaceAll('/', '.').replace(/\.class$/, ''))) throw new Error('Missile guard changed nested payload/state semantics');
}
writeFileSync('dist/3.1.1-port.2/spear-core-matrix.json', JSON.stringify({ checkedAt: new Date().toISOString(), matrix,
    precedingCheckpoint: retain(parentPath), controls: controls.map(retain),
    remainingSpearScope: [
        'Passive no-input ride-history retention is a source-review concern; the direct ride helper holds before mounting and does not certify that path.',
        'Creative/guided-camera throw workflows do not certify Survival balance, physical vanilla item use, every weapon, chains, jump-only missile entry, fire/nuke, third observers or lifecycle.'
    ],
    source: ['src/main/java/com/cooptest/SpearStrikeHandler.java', 'src/main/java/com/cooptest/client/SpearStrikeClientHandler.java',
        'src/main/java/com/cooptest/GrabInputHandler.java', 'src/main/java/com/cooptest/CoopMovesConfig.java', 'src/main/java/com/cooptest/client/PlayerPoseSnapshot.java',
        'src/main/java/com/cooptest/mixin/client/PlayerEntityRendererMixin.java', 'src/versions/26.3/java/com/cooptest/mixin/client/PlayerEntityRendererMixin.java',
        'src/main/java/com/cooptest/platform/PlatformNeoForge.java', 'src/gameTest/java/com/cooptest/gametest/SpearTests.java',
        'src/gameTest/java/com/cooptest/gametest/SpearInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditSpearClientMixin.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditSpearDamageMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditSpearServerMixin.java',
        'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/verify-fabric-server.gradle', 'scripts/collect-spear-progress.mjs',
        ...['SpearStrikeHandler.java', 'client/SpearStrikeClientHandler.java', 'CoopMovesConfig.java', 'mixin/client/PlayerEntityRendererMixin.java']
            .map(file => `.audit-cache/upstream/fabric12111-cfr-0.152/com/cooptest/${file}`)].map(retain),
    scope: 'Modern item/token/any-item rules, recent player-ride eligibility, pose packets, steering acknowledgements and server fallback ported from retained modern Fabric source; newer defaults apply to fresh config while explicit saved values survive. NeoForge network protocol6 adds two payloads, codecs178. Native two-client normal/missile flows use actual R/interaction/full mouse charge/throw, held trident/right-button poll, guided camera aim at a world-managed helmeted 100-health no-AI zombie, paired flight/render snapshots, actual client steering and server ack receipt, native primary damage and release/landing/PAL/first-person/input/state cleanup. Speed-scaled ordinary damage and missile60 are checked before mitigation; blast requests are separate and not assumed to reduce health through hurt cooldown. Spent missiles cannot fall through into ordinary strikes, proven by retained native and byte-identical-class development negatives, then current server/native controls. Terrain/camera/equipment, non-flying Creative actors, no-grief and bound/mouse-poll input are explicit fixtures, not Survival balance, physical OS/vanilla use-item dispatch, exact render/audio, all weapons, chains, nuke/fire branch, third observers or lifecycle/overlap certification. A same-UUID chunk unload/reload invalidated the first target object; UUID-bound live observation fixes that audit only. The separate no-bookkeeping trajectory miss remains unattributed. Fresh exact-artifact 415-case/178-codec/disabled/eight-QTE server profiles accompany each collected target. Original official 1.21.x runtimes were not executed; the whole-mod goal remains open.' }, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} modern spear targets`);
