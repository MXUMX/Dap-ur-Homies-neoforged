import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename, extname } from 'node:path';
import { execFileSync } from 'node:child_process';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error('Changed retained evidence');
    return { path, storedPath, sha256 };
}
function retained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && hash(value.storedPath) !== value.sha256) throw new Error('Changed retained evidence');
    for (const child of Object.values(value)) retained(child);
}
if (process.argv.includes('--startup-negative')) {
    const path = 'dist/3.1.1-port.2/sit-neoforge262-startup-negative.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Startup control is already frozen');
    const log = `${base}/Sit-normalHost.log`, text = readFileSync(log, 'utf8');
    if (!text.includes('Built game content classloader') || text.includes('[Sit Input]') || text.includes('[Packaged Audit] Origins verified')) throw new Error('Wrong pre-audit startup trace');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), log: retain(log),
        artifact: retain(`${base}/Sit-normalHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`),
        source: ['src/gameTest/java/com/cooptest/gametest/SitInputAudit.java', 'scripts/verify-packaged.gradle'].map(retain),
        scope: 'Packaged NeoForge 26.2 host stops emitting startup output after classloader/MixinExtras/datafixer initialization and never reaches origins audit, integrated world or sit phases before host-start deadline. Gradle terminates the child. No current guest was launched; the older canonical guest log is not evidence for this run. No live thread dump was captured, so the stall cause is unclassified and not attributed to a gameplay or observer change. Retry must use the unchanged JAR.' }, null, 2) + '\n');
    console.log('Retained pre-audit loader startup timeout'); process.exit(0);
}
if (process.argv.includes('--height-sample-negative')) {
    const path = 'dist/3.1.1-port.2/sit-neoforge2612-height-sample-negative.json', base = 'build/versions/26.1.2/packaged-audit';
    if (existsSync(path)) throw new Error('Height sample is already frozen');
    const logs = ['Host', 'Guest'].map(role => `${base}/Sit-range${role}.log`), host = readFileSync(logs[0], 'utf8');
    if (!host.includes('Verified phase 1 on AuditHost:') || !host.includes('Verified phase 1 on AuditGuest:')
        || !host.includes('Native sit did not establish its original half-block offset') || host.includes('[Sit Input] PASS:')) throw new Error('Wrong height sample');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), logs: logs.map(retain),
        artifact: retain(`${base}/Sit-rangeHost/mods/coopmod-3.1.1-port.2+mc26.1.2.jar`),
        source: ['src/gameTest/java/com/cooptest/gametest/SitInputAudit.java', 'src/main/java/com/cooptest/SitHandler.java',
            'src/gameTest/java/com/cooptest/gametest/NeoForgeGameTestBootstrap.java'].map(retain),
        scope: 'Native range fixture stops before F entry: both clients acknowledge sitting/role freezes and full health, but the server sampler rejects its instantaneous half-block height. The audit registered its END_SERVER_TICK callback during mod construction, so ordering relative to production maintenance was not guaranteed. This trace has no listener-order diagnostic and alone does not prove which listener ran first. Preserve the numerical height oracle and register the observer after server startup/gameplay initialization, logging actual maintenance-before-observer order.' }, null, 2) + '\n');
    console.log('Retained pre-F instantaneous-height rejection'); process.exit(0);
}
if (process.argv.includes('--damage-trace')) {
    const path = 'dist/3.1.1-port.2/sit-fabric262-fall-trace.json', base = 'build/fabric/26.2/packaged-audit';
    if (existsSync(path)) throw new Error('Sit fall trace is already frozen');
    const logs = ['host', 'guest'].map(role => `${base}/SitDamageTrace-${role}.log`), host = readFileSync(logs[0], 'utf8');
    const damage = [...host.matchAll(/\[Sit Input\] Damage: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
    if (!damage.some(row => row.player === 'AuditHost' && row.fall && !row.inWall && row.amount === 5 && row.fallDistance > 8
        && row.inPickup && !row.sitting && row.elapsedPickupMs > 5170) || host.includes('[Sit Input] PASS:')) throw new Error('Wrong native fall trace');
    const artifact = `${base}/SitDamageTrace-host/mods/coopmod-fabric-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact, 'sha512') !== json('dist/3.1.1-port.2/heaven-core-matrix.json').matrix['fabric-26.2'].sha512) throw new Error('Wrong unchanged artifact');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), logs: logs.map(retain), damage,
        source: ['src/main/java/com/cooptest/SitHandler.java', 'src/gameTest/java/com/cooptest/gametest/SitInputAudit.java'].map(retain),
        scope: 'Unchanged Fabric 26.2 JAR. Passive ALLOW_DAMAGE listener returns true without mutation. Native scripted pickup reaches a real fall damage request (5 damage, accumulated fallDistance >8 at Y81 after the final lift), confirming scripted fall debt. Separate from the first uninstrumented seven-HP-loss trace; damage amounts are not conflated.' }, null, 2) + '\n');
    console.log('Retained passive scripted-lift fall trace'); process.exit(0);
}
if (process.argv.includes('--damage-baseline')) {
    const path = 'dist/3.1.1-port.2/sit-fabric262-damage-baseline.json', base = 'build/fabric/26.2/packaged-audit';
    if (existsSync(path)) throw new Error('Sit damage baseline is already frozen');
    const logs = ['host', 'guest'].map(role => `${base}/Sit-normal-${role}.log`), host = readFileSync(logs[0], 'utf8');
    if (!host.includes('Verified phase 3 on AuditHost:') || !host.includes('Verified phase 3 on AuditGuest:')
        || !host.includes('health=13.0/20.0') || !host.includes('AssertionError') || host.includes('[Sit Input] PASS:')) throw new Error('Wrong native sit damage baseline');
    const artifact = `${base}/Sit-normal-host/mods/coopmod-fabric-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact, 'sha512') !== json('dist/3.1.1-port.2/heaven-core-matrix.json').matrix['fabric-26.2'].sha512) throw new Error('Wrong unchanged sit artifact');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), logs: logs.map(retain),
        source: ['src/main/java/com/cooptest/SitHandler.java', 'src/main/java/com/cooptest/client/SitClientHandler.java',
            'src/gameTest/java/com/cooptest/gametest/SitInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditSitMixin.java',
            'scripts/verify-fabric-packaged.gradle'].map(retain),
        scope: 'Unchanged preceding Fabric 26.2 JAR. Native /sit and registered F entry reach paired STAND_UP/REACH_PICKUP with role freezes, then both return to Y81/NONE/cleared first-person and freeze. Sitter health is 13, helper 20, so the Survival control fails. No damage-source listener was installed yet; this first trace alone does not attribute the seven health loss to fall, suffocation or another source. NeoForge 26.2 normal/range controls passed before this attempt.' }, null, 2) + '\n');
    console.log('Retained native sitter health-loss baseline before source tracing'); process.exit(0);
}
const parentPath = 'dist/3.1.1-port.2/heaven-core-matrix.json', parent = json(parentPath); retained(parent);
const negatives = ['sit-fabric262-damage-baseline', 'sit-fabric262-fall-trace', 'sit-neoforge2612-height-sample-negative', 'sit-neoforge262-startup-negative'].map(name => `dist/3.1.1-port.2/${name}.json`);
negatives.forEach(path => retained(json(path)));
const java = name => process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/${name}` : name;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path], { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const inspect = (path, name) => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, name], { encoding: 'utf8', maxBuffer: 5 * 1024 * 1024 });
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
    .map(name => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function).sort();
const ids = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (ids.length !== 403 || qte.length !== 8) throw new Error('Review changed sit server case inventory');
function xml(path, expected) {
    const expression = [`count(//testcase)=${expected.length}`, 'count(//failure | //error | //skipped)=0',
        ...expected.map(id => `count(//testcase[@name='${id}'])=1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${expression})`, path], { encoding: 'utf8' }).trim() !== 'true') throw new Error(`Wrong installed sit case set: ${path}`);
    return retain(path);
}
const matrix = {};
for (const target of process.argv.includes('--all') ? ['26.1.2', '26.2', '26.3'] : ['26.2']) for (const loader of ['neoforge', 'fabric']) {
    const nf = loader === 'neoforge', key = `${loader}-${target}`, previous = parent.matrix[key];
    const base = nf ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
    const network = `${base}/packaged-audit`, pal = json('audit/pal-distributions.json').releases[target];
    const artifact = retain(`${base}/libs/coopmod${nf ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), sha512 = hash(artifact.storedPath, 'sha512');
    const beforePath = previous.artifact.storedPath, before = entries(beforePath), after = entries(artifact.storedPath);
    const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    if (!changed.includes('com/cooptest/SitHandler.class') || changed.some(path => !/^com\/cooptest\/SitHandler(\$[^/]+)?\.class$/.test(path))
        || Object.keys(before).some(path => !after[path]) || Object.keys(after).some(path => !before[path])) throw new Error(`Unrelated production change: ${key}: ${changed}`);
    const nestedDebugOnly = changed.filter(path => path.includes('$'));
    for (const path of nestedDebugOnly) if (inspect(beforePath, path.replaceAll('/', '.').replace(/\.class$/, ''))
        !== inspect(artifact.storedPath, path.replaceAll('/', '.').replace(/\.class$/, ''))) throw new Error('Changed nested sit semantics');
    const workflows = {};
    for (const mode of ['normal', 'range']) {
        const miss = mode === 'range', label = `Sit-${mode}`, resultPath = `${network}/${label}-result.json`, result = json(resultPath);
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
            || result.clients !== 2 || result.outOfRange !== miss || !result.survival || !result.nativeSitCommands || !result.registeredFPoll
            || result.clocksSeeded !== false || result.sitOrPickupStateSeeded !== false || JSON.stringify(result.phases) !== '[1,2,3,4,5,6,7]')
            throw new Error('Wrong native sit producer');
        const names = nf ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
        const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
        const order = host.match(/\[Sit Input\] Observer order: maintenance=(\d+), audit=(\d+)/);
        if (!order || Number(order[1]) >= Number(order[2])) throw new Error('Audit did not sample after native sitting maintenance');
        const events = [...host.matchAll(/\[Sit Input\] Server event: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
        if (JSON.stringify(events.map(row => row.kind)) !== (miss ? '["sit","stand"]' : '["sit","pickup","sit","stand"]')
            || events.some(row => row.player !== 'AuditHost' || (row.kind === 'sit' ? row.y !== 81 || row.sitting : row.y !== 80.5 || !row.sitting)))
            throw new Error('Wrong real command/pickup sequence or original height');
        if (!host.includes('[Sit Input] PASS:') || host.includes('[Sit Input] Damage:')) throw new Error('Sit did not finish without damage');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const phases = [...host.matchAll(new RegExp(`\\[Sit Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(phases) !== '[-2,-1,1,2,3,4,5,6,7]') throw new Error('Missing ordered sit acknowledgements');
            const line = phase => host.split('\n').find(value => value.includes(`Verified phase ${phase} on ${role}:`));
            if (Number(line(-1).match(/groundedTicks=(\d+)/)?.[1] ?? 0) < 10) throw new Error('Missing native grounded preflight');
            for (const phase of [1, 2, 3, 4, 5, 6, 7]) {
                const value = line(phase);
                if (!value.includes('inputChecked=true') || !value.includes('health=20.0/20.0') || Number(value.match(/observedTicks=(\d+)/)?.[1] ?? 0) < 4)
                    throw new Error('Missing native input/PAL/health evidence');
                const shouldFreeze = phase === 3 && !miss || [1, 2, 5].includes(phase) && role === 'AuditHost' || phase === 3 && miss && role === 'AuditHost'
                    || phase === 4 && miss && role === 'AuditHost';
                if (!value.includes(`frozen=${shouldFreeze}`) || !value.includes(`movementBlocked=${shouldFreeze}`)) throw new Error('Wrong native role-specific freeze');
            }
            for (const phase of [1, 5]) if (!line(phase).includes('pal=[sitting, ], states=[SITTING, NONE]')
                || !line(phase).includes(`firstPerson=${role === 'AuditHost'}`)) throw new Error('Missing sit/re-entry role playback');
            if (!line(2).includes('pal=[sitting, reach_down], states=[SITTING, REACH_DOWN]') || !line(2).includes('firstPerson=true')
                || !line(2).includes(`rawF=${role === 'AuditGuest'}`)) throw new Error('Registered F hold did not reach both clients');
            if (!miss && (!line(3).includes('pal=[stand_up, reach_pickup], states=[STAND_UP, REACH_PICKUP]')
                || !line(3).includes('firstPerson=true') || Number(line(4).match(/elapsedPickupMs=(\d+)/)?.[1] ?? 0) < 7500)) throw new Error('Missing paired default-clock pickup/recovery');
            if (miss && (!line(3).includes('pal=[sitting, ], states=[SITTING, NONE]') || !line(4).includes('pal=[sitting, ], states=[SITTING, NONE]')
                || !line(3).includes('elapsedPickupMs=-1') || !line(4).includes(`firstPerson=${role === 'AuditHost'}`))) throw new Error('Out-of-range F release did not leave ordinary sitting intact');
            for (const phase of miss ? [6, 7] : [4, 6, 7]) if (!line(phase).includes('pal=[, ], states=[NONE, NONE], frozen=false, firstPerson=false'))
                throw new Error('Sit retained PAL/first-person state after recovery');
        }
        const installs = names.map((name, index) => {
            const logPath = `${network}/${name}.log`, log = readFileSync(logPath, 'utf8');
            const mod = `${network}/${name}/mods/${basename(artifact.path)}`, library = `${network}/${name}/mods/${pal.filename}`;
            const f = [...log.matchAll(/\[Sit Input\] F packet: holding=(true|false)/g)].map(match => match[1] === 'true');
            const commands = [...log.matchAll(/\[Sit Input\] Sent native \/sit at phase (\d+)/g)].map(match => Number(match[1]));
            if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512 || !log.includes('[Packaged Audit] Origins verified')
                || !log.includes(`[Sit Input] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!|fell from a high place/.test(log)
                || JSON.stringify(f) !== (index ? '[true,false]' : '[]') || JSON.stringify(commands) !== (index ? '[]' : miss ? '[1,6]' : '[1,5,6]'))
                throw new Error('Wrong native command/F sends or installed sit producer');
            return { mod: retain(mod), pal: retain(library), log: retain(logPath), commands, fPackets: f };
        });
        workflows[mode] = { result: retain(resultPath), events, installs };
    }
    const serverBase = nf ? network : `${base}/packaged-server-audit`, serverPath = `${serverBase}/${nf ? 'server-result' : 'result'}.json`, server = json(serverPath);
    if (server.artifactSha512 !== sha512 || server.palSha512 !== pal.sha512 || (server.requiredTests ?? server.enabledRequiredTests) !== ids.length
        || server.codecRoundTrips !== 176 || server.disabledRequiredTests !== 1 || server.qteIndependentRequiredTests !== qte.length) throw new Error('Wrong installed sit server suite');
    const profiles = [['enabled', nf ? 'GameTestServer' : 'enabled', ids], ['disabled', nf ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', nf ? 'QteIndependent' : 'qte-independent', qte]].map(([profile, name, expected]) => {
            const mod = `${serverBase}/${name}/mods/${basename(artifact.path)}`, library = `${serverBase}/${name}/mods/${pal.filename}`;
            const log = `${serverBase}/${name}.log`, text = readFileSync(log, 'utf8');
            if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512
                || !text.includes(nf ? '[Packaged Audit] Origins verified' : '[Fabric Server Audit] Dedicated-server origins and classpath verified'))
                throw new Error('Wrong installed server artifact or origin');
            return { profile, mod: retain(mod), pal: retain(library),
                xml: xml(`${serverBase}/${name}/${nf ? 'results' : 'reports/results'}.xml`, expected), log: retain(log) };
        });
    matrix[key] = { artifact, sha512, changedProductionEntries: changed, nestedDebugOnly, workflows, serverResult: retain(serverPath), profiles };
}
if (process.argv.includes('--all')) {
    for (const [name, key] of [['sit-neoforge2612-height-sample-negative', 'neoforge-26.1.2'], ['sit-neoforge262-startup-negative', 'neoforge-26.2']])
        if (json(`dist/3.1.1-port.2/${name}.json`).artifact.sha256 !== matrix[key].artifact.sha256) throw new Error('Audit retry changed its production JAR');
}
writeFileSync('dist/3.1.1-port.2/sit-core-matrix.json', JSON.stringify({ checkedAt: new Date().toISOString(), matrix, precedingCoreCheckpoint: retain(parentPath), negatives: negatives.map(retain),
    source: ['src/main/java/com/cooptest/SitHandler.java', 'src/main/java/com/cooptest/client/SitClientHandler.java',
        'src/gameTest/java/com/cooptest/gametest/SitInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/SitFallDistanceTests.java',
        'src/gameTest/java/com/cooptest/gametest/CoopMovesGameTests.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditSitMixin.java',
        'src/gameTest/java/com/cooptest/gametest/NeoForgeGameTestBootstrap.java', 'fabric/src/gametest/java/com/cooptest/fabric/test/FabricNetworkVerification.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditDapInputMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireInputSendMixin.java',
        'src/gameTest/resources/coopmoves.tests.storage.mixins.json', 'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-sit-progress.mjs',
        ...['entry', 'maintenance', 'toggle', 'ordinary_control'].flatMap(name => ['test_instance', 'test_environment']
            .map(kind => `src/gameTest/resources/data/coopmoves_tests/${kind}/sit_fall_${name}.json`)),
        ...['neoforge1211', 'fabric12111'].flatMap(variant => ['SitHandler.java', 'client/SitClientHandler.java'].map(file => `.audit-cache/upstream/${variant}-cfr-0.152/com/cooptest/${file}`))].map(retain),
    scope: 'All six: native /sit commands, original half-block sitting offset, registered F raw-input hold/release poll, both-client sitting/reach/pickup/stand-up PAL with four observed ticks, role-specific first-person/movement freezes and full recovery, natural lift/reset completion, command re-entry/toggle and final original-height/health-20 recovery without damage requests. Out-of-range F release does not enter pickup and preserves sitting until native command exit. Prepared unarmored Survival actors/terrain, programmatic native command packets and F input shim, not physical key dispatch/offhand conflict, acoustic/pixel inspection, earned survival balance or real interruption/lifecycle/third observers. No sitting/pickup state, motion or action clocks seeded after initial setup. Production changes restricted to SitHandler fall-distance resets at sitting entry/maintenance, each owned lift teleport and command stand-up. Fresh installed 403-case server/176-codec/disabled/independent-QTE results cover seeded-debt command/tick boundaries and ordinary fall-damage control; timed lift is native two-client evidence, not one of the four new server cases. Existing detached pickup cues and timer lifecycle remain separate source-review follow-ups. Native original 1.21.x runtimes not executed.' }, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} sit targets with fresh 403-case server evidence`);
