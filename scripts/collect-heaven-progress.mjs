import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename, extname } from 'node:path';
import { execFileSync } from 'node:child_process';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error('Changed retained Heaven evidence');
    return { path, storedPath, sha256 };
}
const label = process.argv.find(arg => arg.startsWith('--label='))?.slice(8) ?? 'HeavenBaseline';
if (!/^[a-zA-Z0-9_-]{1,48}$/.test(label)) throw new Error('Invalid Heaven label');
if (process.argv.includes('--contact-control')) {
    const path = 'dist/3.1.1-port.2/heaven-fabric262-contact-control.json', base = 'build/fabric/26.2/packaged-audit';
    if (existsSync(path)) throw new Error('Contact control is already frozen');
    const logs = ['host', 'guest'].map(role => `${base}/Heaven-normal-${role}.log`), host = readFileSync(logs[0], 'utf8');
    const releases = [...host.matchAll(/Native release: player=([^,]+), now=(\d+), position=\(([^,]+), 81.0, 0.5\), yaw=([^,]+), charge=1.0, fire=1.0, partner=\(([^,]+), 81.0, 0.5\)/g)]
        .map(match => ({ player: match[1], time: Number(match[2]), x: Number(match[3]), yaw: Number(match[4]), partnerX: Number(match[5]), distance: Math.abs(Number(match[3]) - Number(match[5])) }));
    if (releases.length !== 2 || releases[0].distance < .7 || releases[0].distance > 2.1 || releases[1].distance >= .7
        || host.includes('[Heaven Input] Native entry:') || !host.includes('AssertionError')) throw new Error('Wrong coasting contact control');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), logs: logs.map(retain), releases,
        artifact: retain(`${base}/Heaven-normal-host/mods/coopmod-fabric-3.1.1-port.2+mc26.2.jar`),
        source: ['src/gameTest/java/com/cooptest/gametest/HeavenInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditHeavenMixin.java',
            'src/main/java/com/cooptest/ChargedDapHandler.java'].map(retain),
        scope: 'Fixed production JAR, natural readiness. At first G release native feet distance .70465 is just inside the existing facing-hand overlap band .7..2.1; continued ordinary walking inertia reduces it to .64028 by the second release 48ms later. Both charge/fire values remain one. Pair does not enter Heaven after leaving contact reach. Retained to adjust only fixture stop/settling, not gameplay reach or matching windows.' }, null, 2) + '\n');
    console.log('Retained native coasting-out-of-contact fixture control'); process.exit(0);
}
if (process.argv.includes('--audit-side-red')) {
    const path = 'dist/3.1.1-port.2/heaven-audit-side-negative.json', base = 'build/fabric/26.2/packaged-server-audit';
    if (existsSync(path)) throw new Error('Audit-side negative is already frozen');
    const xml = `${base}/enabled/reports/results.xml`, log = `${base}/enabled.log`;
    const expression = 'boolean(count(//testcase)=399 and count(//failure)=27 and count(//error | //skipped)=0)';
    if (execFileSync('xmllint', ['--nonet', '--xpath', expression, xml], { encoding: 'utf8' }).trim() !== 'true'
        || !readFileSync(log, 'utf8').includes('Cannot load class net.minecraft.client.player.AbstractClientPlayer in environment type SERVER')
        || !json('src/gameTest/resources/coopmoves.tests.storage.mixins.json').mixins.includes('AuditHeavenMixin')) throw new Error('Wrong audit-side reproduction');
    const artifact = `${base}/enabled/mods/coopmod-fabric-3.1.1-port.2+mc26.2.jar`;
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), sha512: hash(artifact, 'sha512'),
        xml: retain(xml), log: retain(log), source: ['src/gameTest/resources/coopmoves.tests.storage.mixins.json',
            'src/gameTest/java/com/cooptest/gametest/mixin/AuditHeavenMixin.java', 'src/gameTest/java/com/cooptest/gametest/HeavenInputAudit.java'].map(retain),
        scope: 'Test-only Heaven input observer was incorrectly listed as a common mixin. Its onChargeRelease injection links the client-oriented audit class on a Fabric dedicated server, where AbstractClientPlayer is unavailable, aborting charge-release callbacks and causing 27 failures within 399 cases. Return-helper cases themselves pass. The observer/harness are excluded from the production JAR; this is audit registration, not evidence of a shipped client-class dependency.' }, null, 2) + '\n');
    console.log('Retained dedicated-server audit-side registration failure'); process.exit(0);
}
if (process.argv.includes('--server-red')) {
    const path = 'dist/3.1.1-port.2/heaven-return-server-negative.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Return negative is already frozen');
    const xml = `${base}/GameTestServer/results.xml`;
    const expression = "boolean(count(//testcase)=399 and count(//failure)=2 and count(//error | //skipped)=0 and count(//testcase[@name='coopmoves_tests:heaven_return_normal_impact']/failure)=1 and count(//testcase[@name='coopmoves_tests:heaven_return_carved_floor']/failure)=1)";
    if (execFileSync('xmllint', ['--nonet', '--xpath', expression, xml], { encoding: 'utf8' }).trim() !== 'true') throw new Error('Wrong Heaven return negative case set');
    const parent = json('dist/3.1.1-port.2/dap-combo-core-matrix.json').matrix['neoforge-26.2'];
    const artifact = `${base}/GameTestServer/mods/${basename(parent.artifact.storedPath)}`;
    if (hash(artifact, 'sha512') !== parent.sha512) throw new Error('Wrong return negative archive');
    const original = json('dist/3.1.1-port.2/HeavenApproachControl-negative.json').source.find(item => item.path === 'src/main/java/com/cooptest/HeavenCrater.java');
    if (!original || hash(original.storedPath) !== original.sha256) throw new Error('Missing original crater source');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), xml: retain(xml), log: retain(`${base}/GameTestServer.log`),
        originalCrater: original, fixture: retain('src/gameTest/java/com/cooptest/gametest/HeavenReturnTests.java'),
        scope: 'Native helper queries with real prepared block heightmap and fixture participant positions. Normal impact and carved-floor return-height cases fail against the preceding installable JAR; command-hand height and airborne surface controls pass, as do the preceding 395 cases. Jobs are removed before native asynchronous crater processing, so carved case validates anchor arithmetic, not completed destructive terrain.' }, null, 2) + '\n');
    console.log('Retained two Heaven-return failures and two controls within 399 installed cases'); process.exit(0);
}
if (process.argv.includes('--baseline')) {
    const base = 'build/packaged-audit', path = `dist/3.1.1-port.2/${label}-negative.json`;
    if (existsSync(path)) throw new Error('Heaven negative is already frozen');
    const logs = ['Host', 'Guest'].map(role => `${base}/${label}${role}.log`), host = readFileSync(logs[0], 'utf8');
    if (!host.includes('[Heaven Input] Native entry:') || !host.includes('Verified phase 3 on AuditHost:') || !host.includes('Verified phase 3 on AuditGuest:')
        || !host.includes('position=(0.5, 80.0, 0.5)/(0.5, 80.0, 0.5), feetBlock=Block{minecraft:grass_block}')
        || !host.includes('AuditHost fell from a high place') || !host.includes('AuditGuest fell from a high place')
        || logs.some(path => !readFileSync(path, 'utf8').includes('overlay=true, overlayPhase=DONE, master=1.0')))
        throw new Error('Wrong natural Heaven return/overlay/volume negative');
    const artifact = `${base}/${label}Host/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact, 'sha512') !== json('dist/3.1.1-port.2/dap-combo-core-matrix.json').matrix['neoforge-26.2'].sha512) throw new Error('Wrong unchanged Heaven archive');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), logs: logs.map(retain),
        source: ['src/gameTest/java/com/cooptest/gametest/HeavenInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditHeavenMixin.java',
            'src/main/java/com/cooptest/ChargedDapHandler.java', 'src/main/java/com/cooptest/HeavenCrater.java',
            'src/main/java/com/cooptest/client/HeavenDapClientHandler.java', 'src/main/java/com/cooptest/client/HeavenWhiteOverlay.java',
            'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle',
            ...['neoforge1211', 'fabric12111'].flatMap(variant => ['ChargedDapHandler.java', 'client/HeavenDapClientHandler.java', 'client/HeavenWhiteOverlay.java']
                .map(file => `.audit-cache/upstream/${variant}-cfr-0.152/com/cooptest/${file}`)),
            '.audit-cache/upstream/neoforge1211-cfr-0.152/com/cooptest/HeavenCrater.java'].map(retain),
        scope: 'Unchanged production JAR reaches actual G/W fire and five-second max-fire Heaven readiness, normal speed gate and natural entry. Granted Speed-8 fixture ends at native distance ten, allowing ordinary walking contact without clock/motion seeding. Both unarmored Survival actors reach Y500, actual Heaven PAL/first-person, temporary native flight and white/muted overlay. At normal 11.5-second return both feet are placed in the intact Y80 grass floor rather than its Y81 top; both later fall to native ground Y-60 and die from high falls. This no-grief fixture does not certify destructive crater terrain. Separately, each client finishes with zero-opacity DONE overlay still active and master volume forced from .375 to 1, not its original preference. Captured before production corrections, not official-runtime testing.' }, null, 2) + '\n');
    console.log('Retained natural Heaven return deaths and overlay/volume negatives'); process.exit(0);
}
if (process.argv.includes('--entry-control')) {
    const base = 'build/packaged-audit', path = `dist/3.1.1-port.2/${label}-entry-control.json`;
    if (existsSync(path)) throw new Error('Entry control is already frozen');
    const host = readFileSync(`${base}/${label}Host.log`, 'utf8');
    if (!host.includes('Verified phase 2 on AuditHost:') || !host.includes('Verified phase 2 on AuditGuest:')
        || !host.includes('Approach: distance=0.089896485') || !host.includes('AssertionError') || host.includes('[Heaven Input] Native entry:'))
        throw new Error('Wrong high-speed approach control');
    const artifact = `${base}/${label}Host/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact, 'sha512') !== json('dist/3.1.1-port.2/dap-combo-core-matrix.json').matrix['neoforge-26.2'].sha512) throw new Error('Wrong unchanged Heaven archive');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact),
        logs: ['Host', 'Guest'].map(role => retain(`${base}/${label}${role}.log`)),
        source: ['src/gameTest/java/com/cooptest/gametest/HeavenInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditHeavenMixin.java',
            'src/main/java/com/cooptest/ChargedDapHandler.java', 'src/main/java/com/cooptest/client/HeavenDapClientHandler.java',
            'src/main/java/com/cooptest/client/HeavenWhiteOverlay.java', 'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle'].map(retain),
        scope: 'Unchanged production JAR, two unarmored Survival clients with granted Speed amplifier 8 and prepared no-grief runway. Real G/W builds fire and Heaven readiness at accepted speed 12.088 each, but the client-distance stop plus paired-ack release occurs after actors cross: host x+0.0449 and guest x-0.0449 at request, later x+0.8109/-0.8370. No Heaven entry. This is a retained high-speed fixture approach miss, not evidence to widen dap reach or rewrite gameplay movement. No exact onChargeRelease pose trace was captured in this first prototype.' }, null, 2) + '\n');
    console.log('Retained natural Heaven-readiness/high-speed approach control'); process.exit(0);
}
function retained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && hash(value.storedPath) !== value.sha256) throw new Error('Changed retained evidence');
    for (const child of Object.values(value)) retained(child);
}
const parentPath = 'dist/3.1.1-port.2/dap-combo-core-matrix.json', parent = json(parentPath);
const controls = ['HeavenBaseline-entry-control', 'HeavenApproachControl-negative', 'heaven-return-server-negative']
    .map(name => `dist/3.1.1-port.2/${name}.json`);
for (const report of [parent, ...controls.map(json)]) retained(report);
const auditSidePath = 'dist/3.1.1-port.2/heaven-audit-side-negative.json'; retained(json(auditSidePath));
const contactPath = 'dist/3.1.1-port.2/heaven-fabric262-contact-control.json'; retained(json(contactPath));
const java = name => process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/${name}` : name;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path], { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const inspect = (path, name) => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, name], { encoding: 'utf8', maxBuffer: 5 * 1024 * 1024 });
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
    .map(name => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function).sort();
const ids = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (ids.length !== 399 || qte.length !== 8) throw new Error('Review changed Heaven case inventory');
function xml(path, expected) {
    const expression = [`count(//testcase)=${expected.length}`, 'count(//failure | //error | //skipped)=0',
        ...expected.map(id => `count(//testcase[@name='${id}'])=1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${expression})`, path], { encoding: 'utf8' }).trim() !== 'true') throw new Error(`Wrong installed XML case set: ${path}`);
    return retain(path);
}
const matrix = {};
for (const target of process.argv.includes('--all') ? ['26.1.2', '26.2', '26.3'] : ['26.2']) for (const loader of ['neoforge', 'fabric']) {
    const nf = loader === 'neoforge', key = `${loader}-${target}`;
    const base = nf ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
    const network = `${base}/packaged-audit`, pal = json('audit/pal-distributions.json').releases[target];
    const artifact = retain(`${base}/libs/coopmod${nf ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), sha512 = hash(artifact.storedPath, 'sha512');
    const beforePath = parent.matrix[key].artifact.storedPath, before = entries(beforePath), after = entries(artifact.storedPath);
    const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    const expected = ['com/cooptest/HeavenCrater.class', 'com/cooptest/client/HeavenDapClientHandler.class', 'com/cooptest/client/HeavenWhiteOverlay.class'];
    if (expected.some(path => !changed.includes(path)) || changed.some(path => !/^com\/cooptest\/(HeavenCrater|client\/(HeavenDapClientHandler|HeavenWhiteOverlay))(\$[^/]+)?\.class$/.test(path))
        || Object.keys(before).some(path => !after[path]) || Object.keys(after).some(path => !before[path])) throw new Error(`Unrelated production change: ${key}: ${changed}`);
    const nestedDebugOnly = changed.filter(path => path.includes('$'));
    for (const path of nestedDebugOnly) {
        const name = path.replaceAll('/', '.').replace(/\.class$/, '');
        if (inspect(beforePath, name) !== inspect(artifact.storedPath, name)) throw new Error('Changed nested class semantics');
    }
    const workflows = {};
    for (const mode of ['normal', 'muted']) {
        const label = `Heaven-${mode}`, master = mode === 'muted' ? 0 : .375, resultPath = `${network}/${label}-result.json`, result = json(resultPath);
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
            || result.clients !== 2 || result.initialMasterVolume !== master || !result.survival || result.speedAmplifier !== 8 || result.speedEndsAtDistance !== 10
            || !result.noGriefMode || !result.nativeGAndForward || result.clocksSeeded !== false || result.flightOrHeavenStateSeeded !== false
            || result.contactStopDistance !== 2.7 || result.contactSpeedLimit !== .03
            || JSON.stringify(result.phases) !== '[1,2,3,4]') throw new Error('Wrong native Heaven producer');
        const names = nf ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
        const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
        const entry = [...host.matchAll(/\[Heaven Input\] Entry data: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
        const returns = [...host.matchAll(/\[Heaven Input\] Return data: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
        if (entry.length !== 1 || returns.length !== 1 || !host.includes('[Heaven Input] Speed fixture ended:') || !host.includes('[Heaven Input] PASS:'))
            throw new Error('Missing single natural Heaven entry/return');
        if (entry[0].fireAgeA < 5000 || entry[0].fireAgeB < 5000 || Math.min(entry[0].maxSpeedA, entry[0].maxSpeedB) < 10
            || entry[0].healthA !== 20 || entry[0].healthB !== 20) throw new Error('Native charge/readiness/speed gate bypassed');
        const end = returns[0];
        if (end.elapsedMs < 11500 || end.firstPosition.y !== 81 || end.secondPosition.y !== 81 || !end.firstFeetAir || !end.secondFeetAir
            || !end.firstSupported || !end.secondSupported || end.firstMayfly || end.secondMayfly || end.firstFlying || end.secondFlying
            || end.firstHealth !== 20 || end.secondHealth !== 20) throw new Error('Unsafe return or retained Survival flight');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const phases = [...host.matchAll(new RegExp(`\\[Heaven Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(phases) !== '[-2,-1,1,2,3,4]') throw new Error('Missing ordered Heaven acknowledgements');
            const line = phase => host.split('\n').find(value => value.includes(`Verified phase ${phase} on ${role}:`));
            if (Number(line(-1).match(/groundedTicks=(\d+)/)?.[1] ?? 0) < 10 || Number(line(1).match(/steadyTicks=(\d+)/)?.[1] ?? 0) < 20
                || !line(2).includes('ready=true, sawReady=true, stopped=true')
                || Number(line(2).match(/horizontalMotion=([^,]+)/)?.[1] ?? Infinity) > .03
                || !line(3).includes('pal=[heaven_dap, heaven_dap], states=[HEAVEN_DAP, HEAVEN_DAP]')
                || Number(line(3).match(/heavenTicks=(\d+)/)?.[1] ?? 0) < 4 || !line(3).includes('overlay=true') || !line(3).includes('master=0.0')
                || !line(3).includes('mayfly=true, flying=true, firstPerson=true') || !line(3).includes('500.0')
                || !line(4).includes('pal=[, ], states=[NONE, NONE]') || !line(4).includes('overlay=false, overlayPhase=DONE')
                || !line(4).includes(`master=${master === 0 ? '0.0' : master}, music=0.25`) || !line(4).includes('mayfly=false, flying=false, firstPerson=false')
                || !line(4).includes('health=20.0') || !line(4).includes('movementChecked=true')
                || Number(line(4).match(/elapsedHeavenMs=(\d+)/)?.[1] ?? 0) < 20000) throw new Error('Missing paired PAL/overlay/volume/flight/control recovery');
        }
        const installs = names.map((name, index) => {
            const mod = `${network}/${name}/mods/${basename(artifact.path)}`, library = `${network}/${name}/mods/${pal.filename}`, logPath = `${network}/${name}.log`, log = readFileSync(logPath, 'utf8');
            const phases = [...log.matchAll(/\[Heaven Input\] Client: phase=4, ready=false, overlay=(?:true|false), overlayPhase=([A-Z_]+)/g)]
                .map(match => match[1]).filter((phase, i, array) => phase !== array[i - 1]);
            if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512 || !log.includes('[Packaged Audit] Origins verified')
                || !log.includes(`[Heaven Input] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!|fell from a high place/.test(log)
                || JSON.stringify(phases) !== '["FULL_WHITE","FADE_TO_THIRTY","HEAVEN","FADE_OUT","FADE_TO_NORMAL","DONE"]')
                throw new Error(`Failed native Heaven install or overlay cadence: ${name}: ${phases}`);
            return { mod: retain(mod), pal: retain(library), log: retain(logPath), overlayPhases: phases };
        });
        workflows[mode] = { result: retain(resultPath), entry: entry[0], return: end, installs };
    }
    const server = nf ? network : `${base}/packaged-server-audit`, serverPath = `${server}/${nf ? 'server-result' : 'result'}.json`, result = json(serverPath);
    if (result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512 || (result.requiredTests ?? result.enabledRequiredTests) !== ids.length
        || result.codecRoundTrips !== 176 || result.disabledRequiredTests !== 1 || result.qteIndependentRequiredTests !== qte.length) throw new Error('Wrong installed Heaven server producer');
    const profiles = [['enabled', nf ? 'GameTestServer' : 'enabled', ids], ['disabled', nf ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', nf ? 'QteIndependent' : 'qte-independent', qte]].map(([profile, name, expected]) => ({ profile,
            xml: xml(`${server}/${name}/${nf ? 'results' : 'reports/results'}.xml`, expected), log: retain(`${server}/${name}.log`) }));
    matrix[key] = { artifact, sha512, changedProductionEntries: changed, nestedDebugOnly, workflows, serverResult: retain(serverPath), profiles };
}
writeFileSync('dist/3.1.1-port.2/heaven-core-matrix.json', JSON.stringify({ checkedAt: new Date().toISOString(), matrix,
    precedingCoreCheckpoint: retain(parentPath), negativesAndControl: controls.map(retain), auditSideNegative: retain(auditSidePath), contactControl: retain(contactPath),
    source: ['src/main/java/com/cooptest/HeavenCrater.java', 'src/main/java/com/cooptest/client/HeavenDapClientHandler.java', 'src/main/java/com/cooptest/client/HeavenWhiteOverlay.java',
        'src/gameTest/java/com/cooptest/gametest/HeavenInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/HeavenReturnTests.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditHeavenMixin.java', 'src/gameTest/java/com/cooptest/gametest/NeoForgeGameTestBootstrap.java',
        'fabric/src/gametest/java/com/cooptest/fabric/test/FabricNetworkVerification.java', 'src/gameTest/resources/coopmoves.tests.storage.mixins.json',
        'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-heaven-progress.mjs',
        ...['normal_impact', 'command_hand', 'airborne', 'carved_floor'].flatMap(name => ['test_instance', 'test_environment']
            .map(kind => `src/gameTest/resources/data/coopmoves_tests/${kind}/heaven_return_${name}.json`))].map(retain),
    scope: 'All six: actual G/W moving charge, normal five-second max-fire readiness and speed gates, natural Heaven entry, paired Y500 PAL/first-person/temporary flight, unchanged 11.5-second return and complete white-overlay cadence, original nonzero/muted master and music settings, Survival health 20/20 and input recovery after twenty seconds. Both actors unarmored with no seeded immunity/absorption; native cutscene effects remain real. Prepared runway, granted vanilla Speed amplifier 8 ending at distance ten for walking contact, programmatic binds and no-grief mode are fixtures; not physical input, acoustic/pixel output, earned speed, default destructive terrain, full legendary failure, repeat/lifecycle/cancellation or optional integration certification. No charge, readiness, cutscene or overlay clocks, flight or Heaven session states seeded. Only return height uses actual participant feet instead of assuming impact-frame height; DONE retires the overlay and restores owned sound state; existing restore payload restores saved preferences instead of forcing master to one. All assets/payload formats/gates/timings unchanged. Four direct helper cases validate return arithmetic and two old-JAR failures, not full destructive terrain. Initial high-speed overshoot retained as an input fixture control, not a gameplay reach defect. Original sources retained with native baseline are comparison, not official-runtime testing.' }, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} Heaven targets with ${ids.length} installed cases each`);
