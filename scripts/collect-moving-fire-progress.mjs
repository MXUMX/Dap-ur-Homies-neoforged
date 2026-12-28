import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname, join } from 'node:path';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error(`Changed retained evidence: ${storedPath}`);
    return { path, storedPath, sha256 };
}
function checkRetained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && value.sha256 && hash(value.storedPath) !== value.sha256) throw new Error('Changed preceding evidence');
    for (const item of Object.values(value)) checkRetained(item);
}
function checkedLog(path, markers) {
    const text = readFileSync(path, 'utf8');
    for (const marker of markers) if (!text.includes(marker)) throw new Error(`Missing ${marker}: ${path}`);
    if (/#@!@# Game crashed!|Encountered an unexpected exception|AssertionError/.test(text)) throw new Error(`Failed native process: ${path}`);
    return retain(path);
}
function xml(path, ids, failures = []) {
    const expression = [`count(//testcase) = ${ids.length}`, `count(//failure) = ${failures.length}`,
        'count(//error | //skipped) = 0', ...ids.map(id => `count(//testcase[@name='${id}']) = 1`),
        ...failures.map(id => `count(//testcase[@name='${id}']/failure) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${expression})`, path], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error(`Wrong native XML case set: ${path}`);
    return retain(path);
}
const output = 'dist/3.1.1-port.2', negativePath = `${output}/fire-moving-charge-red.json`;
const negative = json(negativePath), unitNegativePath = `${output}/dap-motion-regressions-red.json`, unitNegative = json(unitNegativePath);
const precedingPath = `${output}/fire-input-grounded-progress.json`, preceding = json(precedingPath);
for (const value of [negative, unitNegative, preceding]) checkRetained(value);
if (!negative.expectedFailure || !unitNegative.expectedFailure || unitNegative.failures.length !== 4 || !preceding.grounded)
    throw new Error('Missing exact natural-charge, unit-regression or grounded-input checkpoint');
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(path => path.endsWith('.json'))
    .map(path => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${path}`).function).sort();
const all = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
const motion = ['walking', 'stationary', 'known_over_impulse', 'mounted'].map(name => `coopmoves_tests:dap_motion_${name}`);
if (all.length !== 345 || new Set(all).size !== 345 || qte.length !== 8 || motion.some(id => !cases.includes(id)))
    throw new Error('Unexpected current suite');
xml(unitNegative.xml.storedPath, all, motion);
const pins = json('audit/pal-distributions.json').releases['26.2'];
const java = name => process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', name) : name;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path],
    { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const matrix = {};
for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', base = native ? 'build' : 'build/fabric/26.2', network = `${base}/packaged-audit`;
    const artifactPath = `${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.2+mc26.2.jar`;
    const artifact = retain(artifactPath), sha512 = hash(artifact.storedPath, 'sha512');
    const resultPath = `${network}/FireMovingChargeContact-result.json`, result = json(resultPath);
    if (result.minecraft !== '26.2' || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pins.sha512
        || result.clients !== 2 || JSON.stringify(result.phases) !== '[1,2,3]' || result.realFireEntryApi
        || !result.actualMovingCharge || !result.rawKeyPollShim || result.rebind || result.trace || result.clocksSeeded)
        throw new Error(`Wrong natural moving-fire result: ${loader}`);
    const names = native ? ['FireMovingChargeContactHost', 'FireMovingChargeContactGuest']
        : ['FireMovingChargeContact-host', 'FireMovingChargeContact-guest'];
    const hostPath = `${network}/${names[0]}.log`, hostText = readFileSync(hostPath, 'utf8');
    for (const role of ['AuditHost', 'AuditGuest']) {
        const phases = [...hostText.matchAll(new RegExp(`\\[Fire Dap Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
        if (JSON.stringify(phases) !== '[-4,-1,-2,1,2,3]') throw new Error(`Missing ordered native phases: ${loader}/${role}`);
        const ground = hostText.split('\n').find(line => line.includes(`Verified phase -1 on ${role}:`));
        if (!ground.includes('ground=true') || Number(ground.match(/groundedTicks=(\d+)/)?.[1] ?? 0) < 10)
            throw new Error(`Missing actual grounded preflight: ${loader}/${role}`);
        for (const phase of [1, 2, 3]) {
            const line = hostText.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`));
            if (!line.includes('movementChecked=true') || !line.includes('trackingLosses=0') || !line.includes('key=G') || !line.includes('pal=['))
                throw new Error(`Missing animation/control/tracking proof: ${loader}/${role}/${phase}`);
        }
    }
    const charge = hostText.match(/moving charge built fire=([\d.]+)\/([\d.]+); elapsedMs=(\d+); distance=([\d.]+); no clocks\/velocity seeded/);
    if (!charge || Number(charge[1]) < .9 || Number(charge[2]) < .9 || Number(charge[3]) < 4000 || Number(charge[4]) > 2)
        throw new Error(`No actual default-clock moving charge: ${loader}`);
    const clientInstalls = names.map((name, index) => {
        const mod = `${network}/${name}/mods/${basename(artifactPath)}`, pal = `${network}/${name}/mods/${pins.filename}`;
        if (hash(mod, 'sha512') !== sha512 || hash(pal, 'sha512') !== pins.sha512) throw new Error(`Wrong native install: ${loader}/${name}`);
        return { mod: retain(mod), pal: retain(pal), log: checkedLog(`${network}/${name}.log`, [
            '[Packaged Audit] Origins verified', `[Fire Dap Input] COMPLETE on ${index ? 'guest' : 'host'}`]) };
    });
    checkedLog(hostPath, ['Both native clients loaded the actual platform before final landing',
        '[Fire Dap Input] PASS: actual moving charge and natural tier-5 release; no direct fire entry API']);
    const beforePath = native ? negative.artifact.storedPath : preceding.matrix['fabric-26.2'].artifact.storedPath;
    const before = entries(beforePath), after = entries(artifact.storedPath);
    const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    if (!changed.length || changed.some(path => path !== 'com/cooptest/ChargedDapHandler.class'
        && !path.startsWith('com/cooptest/ChargedDapHandler$'))) throw new Error(`Unrelated moving-fire production change: ${loader}: ${changed}`);
    const nested = Object.keys(before).filter(path => path.startsWith('com/cooptest/ChargedDapHandler$') && path.endsWith('.class'))
        .map(path => path.slice(0, -6).replaceAll('/', '.')).sort();
    const inspect = path => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, ...nested],
        { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 });
    if (!nested.length || inspect(beforePath) !== inspect(artifact.storedPath)) throw new Error(`Nested protocol/workflow semantics changed: ${loader}`);
    const serverBase = native ? network : `${base}/packaged-server-audit`;
    const serverResultPath = native ? `${network}/server-result.json` : `${serverBase}/result.json`, server = json(serverResultPath);
    if (server.minecraft !== '26.2' || server.artifactSha512 !== sha512 || server.palSha512 !== pins.sha512
        || (server.requiredTests ?? server.enabledRequiredTests) !== 345 || server.codecRoundTrips !== 176
        || server.disabledGates !== 15 || server.disabledRequiredTests !== 1 || server.qteIndependentRequiredTests !== 8)
        throw new Error(`Installed server suite does not match the moving-fire producer: ${loader}`);
    const profiles = [
        ['enabled', native ? 'GameTestServer' : 'enabled', all],
        ['disabled', native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', native ? 'QteIndependent' : 'qte-independent', qte]
    ].map(([kind, name, ids]) => {
        const directory = `${serverBase}/${name}`, mod = `${directory}/mods/${basename(artifactPath)}`, pal = `${directory}/mods/${pins.filename}`;
        if (hash(mod, 'sha512') !== sha512 || hash(pal, 'sha512') !== pins.sha512) throw new Error(`Wrong server install: ${loader}/${kind}`);
        const logPath = `${serverBase}/${name}.log`;
        const configPath = `${directory}/config/coopmoves.json`, config = json(configPath);
        if (kind === 'disabled' && ['enableGrab', 'enableSpin', 'enableGroundPound', 'enableHighFive', 'enableHighFiveHug',
            'enableDap', 'enableDapHold', 'enablePush', 'enableCatch', 'enableMarioJump', 'enableHeavenDap', 'enableFallDap',
            'enableClap', 'enableKick', 'enableSlap'].some(key => config[key] !== false)) throw new Error('Disabled gates differ');
        if (kind === 'qte' && (config.enableDap !== false || config.enableHighFive !== true || config.enableSlap !== true))
            throw new Error('Independent QTE config differs');
        return { kind, mod: retain(mod), pal: retain(pal), config: retain(configPath),
            xml: xml(native ? `${directory}/results.xml` : `${directory}/reports/results.xml`, ids),
            log: checkedLog(logPath, [`All ${ids.length} required tests passed`, native ? '[Packaged Audit] Origins verified'
                : '[Fabric Server Audit] Dedicated-server origins and classpath verified',
                ...(kind === 'enabled' ? motion.map(id => `[Dap Motion Audit] ${id.slice('coopmoves_tests:dap_motion_'.length)} passed`) : [])]) };
    });
    matrix[`${loader}-26.2`] = { artifact, sha512, result: retain(resultPath), clientInstalls,
        charge: { firstFire: Number(charge[1]), secondFire: Number(charge[2]), elapsedMs: Number(charge[3]), contactDistance: Number(charge[4]) },
        changedEntriesSincePreMotionProducer: changed, unchangedNestedSemanticClassCount: nested.length,
        installedServerResult: retain(serverResultPath), profiles };
}
const sources = ['src/main/java/com/cooptest/ChargedDapHandler.java', 'src/gameTest/java/com/cooptest/gametest/DapMotionTests.java',
    'src/gameTest/java/com/cooptest/gametest/FireDapInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/FireInputObservations.java',
    'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireInputServerMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireInputSendMixin.java',
    'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireTrackingMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditDapInputMixin.java',
    'src/gameTest/resources/coopmoves.tests.storage.mixins.json', 'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle',
    'scripts/verify-fabric-server.gradle', 'scripts/collect-moving-fire-progress.mjs'];
writeFileSync(`${output}/fire-moving-progress.json`, JSON.stringify({ checked: new Date().toISOString(),
    scope: 'Both 26.2 loaders: actual walking/G charge, natural tier-5 entry, timed follow-up, PAL/first-person/movement recovery and installed server suites',
    naturalNegative: retain(negativePath), unitNegative: retain(unitNegativePath), precedingGroundedApiCheckpoint: retain(precedingPath), matrix,
    sourcesAtCollection: sources.map(retain), candidatePublished: false, fullGameplayParityCertified: false,
    limitations: ['Keyboard binds/polls are driven programmatically, not through physical OS keyboard events.',
        'Arena blocks/initial positions/game mode are prepared; no charge, fire, QTE, animation clocks or velocities are seeded.',
        'This is 26.2 on both loaders, not the remaining four target runs or a new complete 132-phase/lifecycle matrix.',
        'Riding locomotion has a direct regression fixture, not a complete mounted fire/Heaven playthrough.',
        'Exact acoustic output, general mid-animation tracking replay, cancellation/timeout/overlap variants and optional add-ons remain separate work.',
        'The contact-overshoot intermediate control is not a successful workflow; only the final actual-contact controls qualify here.',
        'Raw reports/logs stay local; publication has not been approved.'] }, null, 2) + '\n');
console.log('Retained both natural moving-fire controls and exact 345/176 installed server suites; full parity remains open');
