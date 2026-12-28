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
const label = process.argv.find(value => value.startsWith('--label='))?.slice(8) ?? 'DapComboBaseline';
if (!/^[a-zA-Z0-9_-]{1,48}$/.test(label)) throw new Error('Invalid label');
if (process.argv.includes('--late-release')) {
    const path = 'dist/3.1.1-port.2/dap-combo-fabric262-late-release.json', base = 'build/fabric/26.2/packaged-audit';
    if (existsSync(path)) throw new Error('Late release is already frozen');
    const hostPath = `${base}/DapCombo-h-host.log`, guestPath = `${base}/DapCombo-h-guest.log`;
    const host = readFileSync(hostPath, 'utf8'), guest = readFileSync(guestPath, 'utf8');
    const sample = guest.match(/Release sampled: due=(\d+), actual=(\d+)/);
    const first = host.match(/Release return: player=AuditHost, now=\d+, charge=1.0, waiting=.+releaseTimes=\{[^=]+=(\d+)\}/);
    const second = host.match(/Release head: player=AuditGuest, now=(\d+), charge=0.0, waiting=\{\}, releaseTimes=\{\}/);
    if (!sample || !first || !second || Number(sample[2]) - Number(sample[1]) < 500 || Number(second[1]) - Number(first[1]) <= 500
        || host.includes('[Dap Combo] Native release:') || !host.includes('AssertionError')) throw new Error('Missing traced late release');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), logs: [hostPath, guestPath].map(retain),
        artifact: retain(`${base}/DapCombo-h-host/mods/coopmod-fabric-3.1.1-port.2+mc26.2.jar`),
        sampledLateMs: Number(sample[2]) - Number(sample[1]), acceptedGapMs: Number(second[1]) - Number(first[1]),
        source: ['src/gameTest/java/com/cooptest/gametest/DapComboInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditDapComboMixin.java'].map(retain),
        scope: 'Passive native trace proves the guest key-release sampling is more than 500ms late and its server release arrives after the unchanged 500ms matching window, with pending pair and charge already cleared. This particular entry miss is late simulated input, not a failed combo prompt or evidence to widen gameplay windows. The earlier untraced miss remains separately unclassified.' }, null, 2) + '\n');
    console.log('Retained traced late native-input release'); process.exit(0);
}
if (process.argv.includes('--startup-miss')) {
    const path = 'dist/3.1.1-port.2/dap-combo-neoforge262-startup-miss.json', base = 'build/packaged-audit', log = `${base}/DapCombo-timeoutHost.log`;
    if (existsSync(path)) throw new Error('Startup miss is already frozen');
    const body = readFileSync(log, 'utf8');
    if (!body.includes('Datafixer Bootstrap') || body.includes('[Dap Combo]') || body.includes('[Packaged Audit] Origins verified')) throw new Error('Wrong startup miss');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), log: retain(log),
        artifact: retain(`${base}/DapCombo-timeoutHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`),
        scope: 'Final NeoForge 26.2 timeout-control host reaches early loader/datafixer bootstrap but not mod-origin verification or audit listener. Gradle exits with host startup timeout and terminates its child; no guest or interaction starts. No thread dump was collected before termination, so no cause or gameplay fix is claimed.' }, null, 2) + '\n');
    console.log('Retained early native startup timeout before combo audit'); process.exit(0);
}
if (process.argv.includes('--entry-miss')) {
    const path = 'dist/3.1.1-port.2/dap-combo-fabric262-entry-miss.json', base = 'build/fabric/26.2/packaged-audit';
    if (existsSync(path)) throw new Error('Entry miss is already frozen');
    const logs = ['host', 'guest'].map(role => `${base}/DapCombo-h-${role}.log`);
    const host = readFileSync(logs[0], 'utf8');
    if (!host.includes('Verified phase 1 on AuditGuest:') || !host.includes('AssertionError')
        || host.includes('[Dap Combo] Native release:') || host.includes('[Dap Combo] Server stage:')) throw new Error('Wrong combo entry miss');
    const artifact = `${base}/DapCombo-h-host/mods/coopmod-fabric-3.1.1-port.2+mc26.2.jar`;
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), sha512: hash(artifact, 'sha512'),
        logs: logs.map(retain), source: ['src/gameTest/java/com/cooptest/gametest/DapComboInputAudit.java',
            'src/gameTest/java/com/cooptest/gametest/mixin/AuditDapComboMixin.java', 'scripts/verify-fabric-packaged.gradle'].map(retain),
        scope: 'Initial fixed Fabric 26.2 H-first attempt reaches paired full charge, but no executeDap or combo stage is observed. Neither C2S charge-release timing nor each key deadline was logged, so exact cause is unclassified. G-first and all three NeoForge controls pass on the same gameplay revision. Retained before audit-only input-activity notification and passive release tracing; a later passing rerun alone cannot attribute this miss.' }, null, 2) + '\n');
    console.log('Retained unclassified Fabric native combo entry miss'); process.exit(0);
}
if (process.argv.includes('--server-red')) {
    const path = 'dist/3.1.1-port.2/dap-combo-routing-negative.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Routing negative is already frozen');
    const xml = `${base}/GameTestServer/results.xml`;
    const expression = "boolean(count(//testcase)=394 and count(//failure)=2 and count(//error | //skipped)=0 and count(//testcase[@name='coopmoves_tests:dap_combo_routing_first_g']/failure)=1 and count(//testcase[@name='coopmoves_tests:dap_combo_routing_rapid_g']/failure)=1)";
    if (execFileSync('xmllint', ['--nonet', '--xpath', expression, xml], { encoding: 'utf8' }).trim() !== 'true') throw new Error('Wrong combo routing negative case set');
    const parent = json('dist/3.1.1-port.2/fall-dap-core-matrix.json').matrix['neoforge-26.2'];
    const artifact = `${base}/GameTestServer/mods/${basename(parent.artifact.storedPath)}`;
    if (hash(artifact, 'sha512') !== parent.sha512) throw new Error('Wrong routing baseline archive');
    const original = json('dist/3.1.1-port.2/DapComboGFixed-negative.json').source.find(item => item.path === 'src/main/java/com/cooptest/QTEManager.java');
    if (!original || hash(original.storedPath) !== original.sha256) throw new Error('Missing archived original router source');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact),
        xml: retain(xml), log: retain(`${base}/GameTestServer.log`), originalRouter: original,
        fixture: retain('src/gameTest/java/com/cooptest/gametest/DapComboRoutingTests.java'),
        scope: 'Five registered-input fixtures with combo enabled at runtime, selected expected buttons and a concurrent native flair window. First-G and rapid-G case entry fail because flair consumes the shared packet; first-H, flair-without-combo and disabled-combo controls pass, alongside the preceding 389 cases. Direct handler ticks, not a native client or default-config test.' }, null, 2) + '\n');
    console.log('Retained two combo-router failures and three controls within 394 installed cases'); process.exit(0);
}
if (process.argv.includes('--baseline')) {
    const path = `dist/3.1.1-port.2/${label}-negative.json`, base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Negative is already frozen');
    const logs = ['Host', 'Guest'].map(role => `${base}/${label}${role}.log`);
    const host = readFileSync(logs[0], 'utf8');
    const rawTraced = label === 'DapComboRawG';
    const clientOnly = label === 'DapComboGFixed';
    if (!host.includes('[Dap Combo] Native release: charge=1.0/1.0, fire=0.0/0.0')
        || !host.includes('[Dap Combo] Server stage: 0,') || !host.includes('[Dap Combo] Server stage: -1,')
        || !host.includes('[Dap Combo] Bound input: stage=1, button=G, flairArmed=true')
        || !host.includes('AssertionError') || host.includes('[Dap Combo] PASS:')) throw new Error('Wrong combo negative');
    if (rawTraced && logs.some(path => {
        const log = readFileSync(path, 'utf8');
        return !log.includes('[Dap Combo] Sent: FlairPressPayload[], qte=true, stage=1, flairArmed=true')
            || log.includes('[Dap Combo] Sent: QTEButtonPressPayload');
    })) throw new Error('Raw G did not demonstrate flair-only input');
    if (clientOnly && logs.some(path => {
        const log = readFileSync(path, 'utf8');
        return !log.includes('[Dap Combo] Sent: QTEButtonPressPayload[button=G], qte=true, stage=1, flairArmed=true')
            || log.includes('[Dap Combo] Sent: FlairPressPayload');
    })) throw new Error('Client-only fix did not send QTE input');
    const artifact = `${base}/${label}Host/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact, 'sha512') !== (clientOnly ? 'a3ab3077ba574b30bfff240ca5aa6720042aa1d899f750fe6d6ea0087d14bedac06ea4e6b3271861692b04efd0fb333088aa11eeeaef02191e66d90528364085'
        : json('dist/3.1.1-port.2/fall-dap-core-matrix.json').matrix['neoforge-26.2'].sha512))
        throw new Error('Wrong unchanged combo artifact');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), label, artifact: retain(artifact),
        logs: logs.map(retain), config: retain(`${base}/${label}Host/config/coopmoves.json`),
        source: ['src/gameTest/java/com/cooptest/gametest/DapComboInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditDapComboMixin.java',
            'src/gameTest/java/com/cooptest/gametest/mixin/AuditDapInputMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireInputSendMixin.java',
            'src/main/java/com/cooptest/DapComboChain.java', 'src/main/java/com/cooptest/client/ChargedDapClientHandler.java',
            'src/main/java/com/cooptest/client/QTEClientHandler.java', 'src/main/java/com/cooptest/client/DapFlairClientHandler.java',
            'src/main/java/com/cooptest/QTEManager.java', 'src/main/java/com/cooptest/CoopMovesConfig.java', 'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle'].map(retain),
        scope: 'Native bound-G charge and 325ms staggered release, unchanged charge/QTE clocks, combo enabled in startup config, prepared Creative arena. First G prompt overlaps armed flair; one sampled bound-G pulse per client does not advance stage 0, which times out. '
            + (clientOnly ? 'Intermediate client-priority fix: each client now sends QTEButtonPress only, not FlairPress, but the unchanged server router consumes G in DapFlair before DapComboChain. Raw-poll input shim and deterministic button seed; clocks/session state untouched.'
                : rawTraced ? 'Unchanged production JAR. Raw input-poll shim follows actual bound-key state; button RNG seed 4096 chooses G first without seeding session/clocks. Passive per-packet observation proves each client sends FlairPress only, not QTEButtonPress, while its combo prompt is active.'
                : 'Initial prototype uses KeyMapping state only, not raw-poll input shim or passive per-packet tracing; controlled follow-up must distinguish that limitation.')
            + ' No session or animation state seeded.' }, null, 2) + '\n');
    console.log(`Retained ${label} native combo negative`);
    process.exit(0);
}
function retained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && hash(value.storedPath) !== value.sha256) throw new Error('Changed retained evidence');
    for (const child of Object.values(value)) retained(child);
}
const parentPath = 'dist/3.1.1-port.2/fall-dap-core-matrix.json', parent = json(parentPath);
const negatives = ['DapComboBaseline-negative', 'DapComboRawG-negative', 'DapComboGFixed-negative', 'dap-combo-routing-negative']
    .map(name => `dist/3.1.1-port.2/${name}.json`);
for (const report of [parent, ...negatives.map(json)]) retained(report);
const entryMissPath = 'dist/3.1.1-port.2/dap-combo-fabric262-entry-miss.json'; retained(json(entryMissPath));
const startupMissPath = 'dist/3.1.1-port.2/dap-combo-neoforge262-startup-miss.json'; retained(json(startupMissPath));
const lateReleasePath = 'dist/3.1.1-port.2/dap-combo-fabric262-late-release.json'; retained(json(lateReleasePath));
const java = name => process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/${name}` : name;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path], { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const inspect = (path, name) => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, name], { encoding: 'utf8', maxBuffer: 5 * 1024 * 1024 });
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
    .map(name => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function).sort();
const ids = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (ids.length !== 395 || qte.length !== 8) throw new Error('Review changed combo case inventory');
function xml(path, expected) {
    const expression = [`count(//testcase)=${expected.length}`, 'count(//failure | //error | //skipped)=0',
        ...expected.map(id => `count(//testcase[@name='${id}'])=1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${expression})`, path], { encoding: 'utf8' }).trim() !== 'true') throw new Error(`Wrong enabled XML case set: ${path}`);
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
    const expected = ['com/cooptest/CoopMovesConfig.class', 'com/cooptest/QTEManager.class',
        'com/cooptest/client/ChargedDapClientHandler.class', 'com/cooptest/client/DapFlairClientHandler.class'];
    if (expected.some(path => !changed.includes(path)) || changed.some(path => !/^com\/cooptest\/(CoopMovesConfig|QTEManager|client\/(ChargedDapClientHandler|DapFlairClientHandler))(\$[^/]+)?\.class$/.test(path))
        || Object.keys(before).some(path => !after[path]) || Object.keys(after).some(path => !before[path])) throw new Error(`Unrelated production changes: ${key}: ${changed}`);
    const nestedDebugOnly = changed.filter(path => path.includes('$'));
    for (const path of nestedDebugOnly) {
        const name = path.replaceAll('/', '.').replace(/\.class$/, '');
        if (inspect(beforePath, name) !== inspect(artifact.storedPath, name)) throw new Error('Changed nested payload semantics');
    }
    const workflows = {};
    for (const mode of ['g', 'h', 'timeout']) {
        const timeout = mode === 'timeout', seed = mode === 'h' ? '0' : '4096', label = `DapCombo-${mode}`;
        const resultPath = `${network}/${label}-result.json`, result = json(resultPath);
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
            || result.clients !== 2 || result.timeout !== timeout || !result.startupComboDefault || !result.noGriefMode || !result.nativeGAndH
            || String(result.buttonSeed) !== seed || result.clocksSeeded !== false || result.comboStateSeeded !== false
            || JSON.stringify(result.phases) !== '[1,2,3]') throw new Error('Wrong native combo producer');
        const names = nf ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
        const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
        const release = host.match(/\[Dap Combo\] Native release: charge=1.0\/1.0, fire=0.0\/0.0, releaseDifferenceMs=(\d+)/);
        if (!release || Number(release[1]) <= 200 || Number(release[1]) > 500) throw new Error('Missing natural tier-3-normal release');
        const stages = [...host.matchAll(/\[Dap Combo\] Server stage: (-?\d+),/g)].map(match => Number(match[1]));
        if (JSON.stringify(stages) !== (timeout ? '[0,-1]' : '[0,1,2,3]') || !host.includes('[Dap Combo] PASS:')) throw new Error('Combo did not reach ordered native outcome');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const phases = [...host.matchAll(new RegExp(`\\[Dap Combo\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(phases) !== '[-2,-1,1,2,3]') throw new Error('Missing paired combo acknowledgements');
            const line = phase => host.split('\n').find(value => value.includes(`Verified phase ${phase} on ${role}:`));
            if (!line(-1).includes('ground=true') || Number(line(-1).match(/groundedTicks=(\d+)/)?.[1] ?? 0) < 10
                || !line(1).includes('pal=[dap_charge_idle, dap_charge_idle]') || !line(1).includes('firstPerson=true')
                || Number(line(1).match(/steadyChargeTicks=(\d+)/)?.[1] ?? 0) < 20
                || !line(3).includes('qte=false') || !line(3).includes('frozen=false, firstPerson=false, pal=[, ], states=[NONE, NONE]')
                || !line(3).includes('movementChecked=true')) throw new Error('Missing native charge or animation/control recovery');
            if (!timeout && (!line(2).includes('windows=[1, 2, -3, -2, -1], pulses=5, extend1=true, extend2=true, final=true')
                || Number(line(2).match(/finalTicks=(\d+)/)?.[1] ?? 0) < 4)) throw new Error('Missing actual extend/rapid/finale playback');
            if (timeout && (!line(2).includes('qte=false') || !line(2).includes('windows=[], pulses=0'))) throw new Error('Unanswered control took combo input');
        }
        const installs = names.map((name, index) => {
            const logPath = `${network}/${name}.log`, log = readFileSync(logPath, 'utf8');
            const mod = `${network}/${name}/mods/${basename(artifact.path)}`, library = `${network}/${name}/mods/${pal.filename}`;
            const inputs = [...log.matchAll(/\[Dap Combo\] Bound input: stage=(-?\d+), button=([GH]), flairArmed=(true|false), frozen=true, movementBlocked=true/g)]
                .map(match => ({ stage: Number(match[1]), button: match[2], flairArmed: match[3] === 'true' }));
            const packets = [...log.matchAll(/\[Dap Combo\] Sent: QTEButtonPressPayload\[button=([GH])\], qte=true, stage=(-?\d+),/g)]
                .map(match => ({ button: match[1], stage: Number(match[2]) }));
            if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512 || !log.includes('[Packaged Audit] Origins verified')
                || !log.includes(`[Dap Combo] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!/.test(log)
                || log.includes('[Dap Combo] Sent: FlairPressPayload') || inputs.length !== (timeout ? 0 : 5) || packets.length !== inputs.length
                || !timeout && (JSON.stringify(inputs.map(row => row.stage)) !== '[1,2,-3,-2,-1]' || inputs[0].button !== mode.toUpperCase()
                    || mode === 'g' && !inputs[0].flairArmed || inputs.some((row, i) => row.stage !== packets[i].stage || row.button !== packets[i].button)))
                throw new Error('Wrong native QTE inputs, locks, flair priority or install');
            return { mod: retain(mod), pal: retain(library), log: retain(logPath), config: retain(`${network}/${name}/config/coopmoves.json`), inputs, packets };
        });
        workflows[mode] = { result: retain(resultPath), stages, releaseDifferenceMs: Number(release[1]), installs };
    }
    const server = nf ? network : `${base}/packaged-server-audit`, serverPath = `${server}/${nf ? 'server-result' : 'result'}.json`, result = json(serverPath);
    if (result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512 || (result.requiredTests ?? result.enabledRequiredTests) !== ids.length
        || result.codecRoundTrips !== 176 || result.disabledRequiredTests !== 1 || result.qteIndependentRequiredTests !== qte.length) throw new Error('Wrong installed combo server producer');
    const profiles = [['enabled', nf ? 'GameTestServer' : 'enabled', ids], ['disabled', nf ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', nf ? 'QteIndependent' : 'qte-independent', qte]].map(([profile, name, expected]) => ({ profile,
            xml: xml(`${server}/${name}/${nf ? 'results' : 'reports/results'}.xml`, expected), log: retain(`${server}/${name}.log`) }));
    matrix[key] = { artifact, sha512, changedProductionEntries: changed, nestedDebugOnly, workflows, serverResult: retain(serverPath), profiles };
}
writeFileSync('dist/3.1.1-port.2/dap-combo-core-matrix.json', JSON.stringify({ checkedAt: new Date().toISOString(), matrix,
    precedingCoreCheckpoint: retain(parentPath), negatives: negatives.map(retain), entryMiss: retain(entryMissPath), startupMiss: retain(startupMissPath), lateRelease: retain(lateReleasePath),
    source: ['src/main/java/com/cooptest/CoopMovesConfig.java', 'src/main/java/com/cooptest/QTEManager.java', 'src/main/java/com/cooptest/DapComboChain.java',
        'src/main/java/com/cooptest/client/ChargedDapClientHandler.java', 'src/main/java/com/cooptest/client/DapFlairClientHandler.java',
        'src/gameTest/java/com/cooptest/gametest/DapComboInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/DapComboRoutingTests.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditDapComboMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditDapInputMixin.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireInputSendMixin.java', 'src/gameTest/resources/coopmoves.tests.storage.mixins.json',
        'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-dap-combo-progress.mjs',
        ...['neoforge1211', 'fabric12111'].flatMap(variant => ['CoopMovesConfig.java', 'ChargedDapHandler.java', 'DapComboChain.java',
            'client/ChargedDapClientHandler.java', 'client/DapFlairClientHandler.java'].map(file => `.audit-cache/upstream/${variant}-cfr-0.152/com/cooptest/${file}`)),
        ...['first_g', 'first_h', 'rapid_g', 'flair_only', 'disabled_combo', 'configuration'].flatMap(name => ['test_instance', 'test_environment']
            .map(kind => `src/gameTest/resources/data/coopmoves_tests/${kind}/dap_combo_routing_${name}.json`))].map(retain),
    scope: 'All six: natural held-G charge and staggered release inside default 500ms matching window but outside 200ms clean window; three-stage combo with G-first and H-first selected button-RNG seeds, three actual rapid G or H edges, both-client extend/finale PAL, native movement/first-person locks and recovery; unanswered timeout control. Startup config sets noGriefMode only: new combo default enabled without overriding the flag. Existing explicit false is preserved by config regression. Prepared Creative actors/terrain and programmatic bound-key/raw-poll input shim with native input-activity notification; not physical keyboard, Survival balance, sound/pixels, repeated/lifecycle/overlap or every other combo system. Charge, release, QTE, positioning and animation clocks/session states are not seeded. Old native G prompt sends flair only; client-only fix sends QTE but old server router still consumes it as flair. Two isolated registered-router failures plus three controls, then default preservation case. Initial fixed Fabric H-first entry miss remains unclassified; later input-activity notification/passive release tracing and passing controls alone do not attribute it. Gameplay change scope: active QTE takes client priority over flair and avoids duplicate flair send; active chain takes server priority over flair; user-approved new-config combo default. No assets, packets, stage timing, rapid counts or damage balance changes. Retained original sources are not runtime testing of official 1.21.x.' }, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} dap-combo targets with ${ids.length} installed cases each`);
