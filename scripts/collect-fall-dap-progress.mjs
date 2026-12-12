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
    const path = `${output}/fall-dap-native-baseline.json`;
    if (existsSync(path)) throw new Error('Fall-dap baseline is already frozen');
    const base = 'build/packaged-audit';
    const body = label => readFileSync(`${base}/${label}Host.log`, 'utf8');
    const armor = [...body('FallDapDamageTrace').matchAll(/\[Fall Dap\] Outcome: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
    if (armor.length !== 1 || armor[0].armor !== 2 || Math.abs(armor[0].afterHealth - 10.16) > .0001
        || ['main', 'offhand', 'head'].some(slot => armor[0][slot] !== '0 minecraft:air')) throw new Error('Wrong helmet-mitigation diagnostic');
    if (!body('FallDapRecoveryBaseline').includes('falling=true, squashed=false') || body('FallDapRecoveryBaseline').includes('[Fall Dap] Impact:')) throw new Error('Missing native missed-contact baseline');
    const collision = body('FallDapCollisionTrace'), guest = readFileSync(`${base}/FallDapCollisionTraceGuest.log`, 'utf8');
    if (!collision.includes('"damageRequest":10.0') || !collision.includes('Verified phase 3 on AuditHost:')
        || !guest.includes('victimState=SQUASHED') || !guest.includes('squashTicks=283')) throw new Error('Wrong owner-effect audit diagnostic');
    const artifact = `${base}/FallDapCollisionTraceHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact, 'sha512') !== json(`${output}/core-fire-hug-matrix.json`).matrix['neoforge-26.2'].sha512) throw new Error('Wrong unchanged fall-dap archive');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), armor,
        logs: ['FallDapBaseline', 'FallDapDamageTrace', 'FallDapRecoveryBaseline', 'FallDapCollisionTrace'].flatMap(label => ['Host', 'Guest'].map(role => retain(`${base}/${label}${role}.log`))),
        collisionTraceHarness: retain('src/gameTest/java/com/cooptest/gametest/FallDapInputAudit.java'),
        source: ['src/main/java/com/cooptest/FallDapHandler.java', 'src/main/java/com/cooptest/client/FallDapClientHandler.java',
            ...['neoforge1211', 'fabric12111'].map(variant => `.audit-cache/upstream/${variant}-cfr-0.152/com/cooptest/FallDapHandler.java`)].map(retain),
        scope: 'Unchanged production JAR. Both native clients reach actual G charge/fall start/readiness, disproving a required movement-getter rewrite for this setup. Two initial audits wrongly demand exactly 10 remaining health despite the dropped helmet same-tick armor; passive outcome is 10.16 with armor 2, and the corrected native CombatRules oracle plus damage request 10 agrees. A later natural fall misses contact; original sparse logging does not identify its exact skipped tick. Another native hit applies all three drops and correct damage, but the audit wrongly requires owner-only status effects on the remote client; host/victim observes them, guest sees squash PAL/health but never satisfies that condition. Earlier prototype harness sources were not individually frozen; the captured harness matches the last collision trace only. Creative non-flying attacker and ordinary Survival victim, prepared terrain/items; no action clocks, falling motion or squash state seeded.' }, null, 2) + '\n');
    console.log('Retained native fall-dap controls, missed contact and fixture diagnostics'); process.exit(0);
}
if (process.argv.includes('--controls')) {
    const path = `${output}/fall-dap-unchanged-controls.json`;
    if (existsSync(path)) throw new Error('Unchanged fall-dap controls are already frozen');
    const base = 'build/packaged-audit', rows = ['FallDapHitControl', 'FallDapMissControl'].map(label => {
        const host = readFileSync(`${base}/${label}Host.log`, 'utf8'), resultPath = `${base}/${label}-result.json`, result = json(resultPath);
        const expectedMiss = label.includes('Miss');
        if (result.minecraft !== '26.2' || result.loader !== 'neoforge' || result.miss !== expectedMiss || !result.nativeGAndForward
            || !result.creativeAttacker || !result.survivalVictim || result.clocksSeeded || result.fallMotionSeeded || result.squashStateSeeded
            || result.artifactSha512 !== json(`${output}/core-fire-hug-matrix.json`).matrix['neoforge-26.2'].sha512
            || !host.includes('[Fall Dap] PASS:') || !host.includes('Verified phase 5 on AuditGuest:') || !host.includes('Verified phase 5 on AuditHost:')) throw new Error('Wrong unchanged native control');
        if (expectedMiss ? host.includes('[Fall Dap] Impact:') : !host.includes('"damageRequest":10.0')) throw new Error('Wrong hit/miss outcome');
        return { result: retain(resultPath), logs: ['Host', 'Guest'].map(role => retain(`${base}/${label}${role}.log`)) };
    });
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), controls: rows,
        source: retain('src/gameTest/java/com/cooptest/gametest/FallDapInputAudit.java'),
        scope: 'Unchanged current production JAR completes real G charge/walk/fall, hit with native damage/drop/status observations and full 25-second expiry/recovery, plus out-of-range no-hit landing/reset. Both-client PAL and state/first-person/input recovery. Owner-only effects checked on victim and server, remote client checks animation/health. No cleanup or movement rewrite warranted for these passing paths. Creative non-flying attacker and Survival victim with a dropped helmet; natural action clocks/motion.' }, null, 2) + '\n');
    console.log('Retained unchanged complete native hit/expiry and miss controls'); process.exit(0);
}
if (process.argv.includes('--server-red')) {
    const path = `${output}/fall-dap-sweep-server-negative.json`;
    if (existsSync(path)) throw new Error('Fall sweep server negative is already frozen');
    const base = 'build/packaged-audit', xml = `${base}/GameTestServer/results.xml`;
    const expression = "boolean(count(//testcase)=389 and count(//failure)=2 and count(//error | //skipped)=0 and count(//testcase[@name='coopmoves_tests:fall_dap_sweep_vertical']/failure)=1 and count(//testcase[@name='coopmoves_tests:fall_dap_sweep_diagonal']/failure)=1)";
    if (execFileSync('xmllint', ['--nonet', '--xpath', expression, xml], { encoding: 'utf8' }).trim() !== 'true') throw new Error('Wrong crossing negative case set');
    const artifact = `${base}/GameTestServer/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact, 'sha512') !== json(`${output}/core-fire-hug-matrix.json`).matrix['neoforge-26.2'].sha512) throw new Error('Wrong crossing-negative artifact');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), xml: retain(xml), log: retain(`${base}/GameTestServer.log`),
        source: ['src/main/java/com/cooptest/FallDapHandler.java', 'src/gameTest/java/com/cooptest/gametest/FallDapSweepTests.java'].map(retain),
        scope: 'Two actual handler ticks with established FALLING state and explicit positions: vertical and diagonal segments cross the original target band but old endpoint queries miss. Six endpoint/range/ascent/retired-history controls and the preceding 381 cases pass. Seeded tick fixtures, not a native playthrough or direct attribution of the first sparse native miss.' }, null, 2) + '\n');
    console.log('Retained two failing crossing cases and six passing controls within 389 cases'); process.exit(0);
}
function checkRetained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && hash(value.storedPath) !== value.sha256) throw new Error('Changed retained evidence');
    for (const item of Object.values(value)) checkRetained(item);
}
const previousPath = `${output}/core-fire-hug-matrix.json`, previous = json(previousPath);
const baselinePath = `${output}/fall-dap-native-baseline.json`, controlsPath = `${output}/fall-dap-unchanged-controls.json`, negativePath = `${output}/fall-dap-sweep-server-negative.json`;
for (const report of [previous, json(baselinePath), json(controlsPath), json(negativePath)]) checkRetained(report);
const java = name => process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/${name}` : name;
const cp = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', cp, 'scripts/InspectAuditJar.java', path], { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const inspect = (path, name) => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, name], { encoding: 'utf8', maxBuffer: 5 * 1024 * 1024 });
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
    .map(name => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function).sort();
const ids = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (ids.length !== 389 || qte.length !== 8) throw new Error('Review changed case count');
function xml(path, expected) {
    const expression = [`count(//testcase)=${expected.length}`, 'count(//failure | //error | //skipped)=0',
        ...expected.map(id => `count(//testcase[@name='${id}'])=1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${expression})`, path], { encoding: 'utf8' }).trim() !== 'true') throw new Error(`Wrong installed XML cases: ${path}`);
    return retain(path);
}
const matrix = {};
for (const target of process.argv.includes('--all') ? ['26.1.2', '26.2', '26.3'] : ['26.2']) for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', key = `${loader}-${target}`;
    const base = native ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
    const network = `${base}/packaged-audit`, pal = json('audit/pal-distributions.json').releases[target];
    const artifact = retain(`${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), sha512 = hash(artifact.storedPath, 'sha512');
    const beforePath = previous.matrix[key].artifact.storedPath, before = entries(beforePath), after = entries(artifact.storedPath);
    const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    if (!changed.includes('com/cooptest/FallDapHandler.class') || changed.some(path => !/^com\/cooptest\/FallDapHandler(\$[^/]+)?\.class$/.test(path))
        || Object.keys(before).some(path => !after[path]) || Object.keys(after).some(path => !before[path])) throw new Error(`Unrelated production change: ${key}: ${changed}`);
    const nestedDebugOnly = changed.filter(path => path.includes('$'));
    for (const path of nestedDebugOnly) {
        const name = path.replaceAll('/', '.').replace(/\.class$/, '');
        if (inspect(beforePath, name) !== inspect(artifact.storedPath, name)) throw new Error('Changed payload/state semantics');
    }
    const workflows = {};
    for (const mode of ['hit', 'miss']) {
        const miss = mode === 'miss', label = `FallDap-${mode}`, resultPath = `${network}/${label}-result.json`, result = json(resultPath);
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
            || result.clients !== 2 || result.miss !== miss || JSON.stringify(result.phases) !== '[1,2,3,4,5]' || !result.nativeGAndForward
            || !result.creativeAttacker || !result.survivalVictim || result.clocksSeeded !== false || result.fallMotionSeeded !== false || result.squashStateSeeded !== false) throw new Error('Wrong native fall-dap producer');
        const names = native ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
        const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
        const impacts = [...host.matchAll(/\[Fall Dap\] Impact: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
        const motion = [...host.matchAll(/\[Fall Dap\] Motion: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
        const requests = [...host.matchAll(/\[Fall Dap\] Damage request: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
        const ends = [...host.matchAll(/\[Fall Dap\] Expiry: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
        if (impacts.length !== (miss ? 0 : 1) || requests.length !== (miss ? 0 : 1) || ends.length !== 1 || ends[0].miss !== miss
            || ends[0].impacts !== (miss ? 0 : 1) || ends[0].squashed || ends[0].slowness || ends[0].jumpBoost || ends[0].attackerCharging
            || !miss && ends[0].elapsedMs < 25000) throw new Error('Wrong native damage/expiry outcome');
        if (!motion.some(row => row.acceptedY < -.1) || !motion.some(row => row.state === 'CHARGING' && Number(row.startY) - row.position.y >= 20)
            || !motion.some(row => row.state === 'FALLING') || motion.some(row => row.state === 'FALLING' && row.chargeAgeMs < 750)) throw new Error('Missing native default-clock fall charge');
        if (!miss && (impacts[0].damageRequest !== 10 || impacts[0].drops !== 3 || impacts[0].beforeHealth !== 20 || impacts[0].afterHealth <= 0
            || impacts[0].afterHealth >= 20 || Math.abs(impacts[0].afterHealth - impacts[0].expectedHealth) > .0001 || impacts[0].durationMs < 24900
            || impacts[0].durationMs > 25000 || requests[0].amount !== 10)) throw new Error('Native squash damage/drops/duration changed');
        if (miss && ends[0].victimHealth !== 20) throw new Error('Out-of-range victim took damage');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const phases = [...host.matchAll(new RegExp(`\\[Fall Dap\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(phases) !== '[-2,-1,1,2,3,4,5]') throw new Error('Missing ordered native fall-dap phases');
            const line = phase => host.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`));
            if (!line(-1).includes('ground=true') || Number(line(-1).match(/groundedTicks=(\d+)/)?.[1] ?? 0) < 10
                || !line(2).includes('start=true, falling=true') || !line(4).includes('fallState=0, state=NONE, pal=[,')
                || !line(4).includes('firstPerson=false') || !line(5).includes('victimState=NONE, firstPerson=false')
                || !line(5).includes('pal=[, ]') || !line(5).includes('movementChecked=true')) throw new Error('Missing native PAL/first-person/control recovery');
            if (role === 'AuditGuest' && (!line(2).includes('walkedOff=true') || !line(4).includes('movementChecked=true'))) throw new Error('Missing actual walk-off or attacker control recovery');
            if (!miss && (!line(3).includes('victimState=SQUASHED') || !line(3).includes('squashed=true')
                || Number(line(3).match(/squashTicks=(\d+)/)?.[1] ?? 0) < 4 || role === 'AuditHost' && !line(3).includes('victimEffects=true'))) throw new Error('Missing paired squash PAL/victim effects');
            if (miss && (!line(3).includes('squashed=false') || !line(3).includes('fallState=0, state=DAP_CHARGE_IDLE'))) throw new Error('Miss did not restore normal charge');
        }
        if (!host.includes('[Fall Dap] PASS:')) throw new Error('Missing completed native workflow');
        const installs = names.map((name, index) => {
            const mod = `${network}/${name}/mods/${basename(artifact.path)}`, library = `${network}/${name}/mods/${pal.filename}`, logPath = `${network}/${name}.log`, log = readFileSync(logPath, 'utf8');
            if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512 || !log.includes('[Packaged Audit] Origins verified')
                || !log.includes(`[Fall Dap] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!/.test(log)) throw new Error('Wrong or failed native installation');
            return { mod: retain(mod), pal: retain(library), log: retain(logPath) };
        });
        workflows[mode] = { result: retain(resultPath), impacts, damageRequests: requests, expiry: ends[0], motion, installs,
            sweptContact: !miss && (impacts[0].attackerY - impacts[0].victimY < .5 || impacts[0].attackerY - impacts[0].victimY > 3) };
    }
    const server = native ? network : `${base}/packaged-server-audit`, serverPath = `${server}/${native ? 'server-result' : 'result'}.json`, result = json(serverPath);
    if (result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512 || (result.requiredTests ?? result.enabledRequiredTests) !== ids.length
        || result.codecRoundTrips !== 176 || result.disabledRequiredTests !== 1 || result.qteIndependentRequiredTests !== qte.length) throw new Error('Wrong installed-server checkpoint');
    const profiles = [['enabled', native ? 'GameTestServer' : 'enabled', ids], ['disabled', native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', native ? 'QteIndependent' : 'qte-independent', qte]].map(([profile, name, expected]) => ({ profile,
            xml: xml(`${server}/${name}/${native ? 'results' : 'reports/results'}.xml`, expected), log: retain(`${server}/${name}.log`) }));
    matrix[key] = { artifact, sha512, changedProductionEntries: changed, nestedDebugOnly, workflows, serverResult: retain(serverPath), profiles };
}
writeFileSync(`${output}/fall-dap-core-matrix.json`, JSON.stringify({ checkedAt: new Date().toISOString(), matrix,
    precedingCoreCheckpoint: retain(previousPath), nativeBaseline: retain(baselinePath), unchangedControls: retain(controlsPath), crossingNegative: retain(negativePath),
    source: ['src/main/java/com/cooptest/FallDapHandler.java', 'src/main/java/com/cooptest/client/FallDapClientHandler.java',
        'src/gameTest/java/com/cooptest/gametest/FallDapInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/FallDapSweepTests.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditFallDapMixin.java', 'src/gameTest/java/com/cooptest/gametest/NeoForgeGameTestBootstrap.java',
        'fabric/src/gametest/java/com/cooptest/fabric/test/FabricNetworkVerification.java', 'src/gameTest/resources/coopmoves.tests.storage.mixins.json',
        'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-fall-dap-progress.mjs',
        ...['vertical', 'diagonal', 'endpoint', 'side', 'corner', 'rising', 'cleanup_history', 'land_history'].flatMap(name => ['test_instance', 'test_environment'].map(kind => `src/gameTest/resources/data/coopmoves_tests/${kind}/fall_dap_sweep_${name}.json`)),
        ...['neoforge1211', 'fabric12111'].map(variant => `.audit-cache/upstream/${variant}-cfr-0.152/com/cooptest/FallDapHandler.java`)].map(retain),
    scope: 'All six: native default G charge and W walk off a prepared 100-block ledge, natural falling/20-block and 750ms readiness, paired PAL, real Survival victim damage/drop/status outcomes, actual full 25-second expiry and state/first-person/input recovery; out-of-range no-hit landing/reset control. Non-flying Creative attacker, victim food 6 to avoid natural healing, prepared inventory/terrain and programmatic input, not physical keyboard or acoustic/pixel certification. Native CombatRules and passive damage request validate 10 base damage including same-tick dropped helmet mitigation. Only FallDapHandler contact detection changes: circular reach/height band preserved, descent swept between sampled positions; tracking retires on landing/cleanup or squash. Separate seeded two-tick regressions prove crossing correction and controls; earlier sparse native miss is not directly attributed to an exact skipped tick. No movement-getter, damage/charge/expiry clocks, animation asset or packet changes. Survival attacker fall damage, jump/movement balance, repeated/lifecycle/overlap and optional integrations remain separate.' }, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} fall-dap targets with ${ids.length} installed cases each`);
