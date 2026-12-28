import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename, extname } from 'node:path';
import { execFileSync } from 'node:child_process';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error('Changed retained Sike evidence');
    return { path, storedPath, sha256 };
}
if (process.argv.includes('--negative')) {
    const label = process.argv[process.argv.indexOf('--negative') + 1];
    if (!/^[a-z0-9-]{1,60}$/.test(label ?? '')) throw new Error('Invalid negative label');
    const key = process.argv.includes('--key') ? process.argv[process.argv.indexOf('--key') + 1] : 'neoforge-26.2';
    const match = /^(neoforge|fabric)-(26\.1\.2|26\.2|26\.3)$/.exec(key ?? '');
    const mode = process.argv.includes('--mode') ? process.argv[process.argv.indexOf('--mode') + 1] : 'followup';
    if (!match || !['followup', 'timeout', 'mutual', 'handshake-control'].includes(mode)) throw new Error('Invalid negative target/mode');
    const [, loader, target] = match, nf = loader === 'neoforge';
    const base = `${nf ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`}/packaged-audit`;
    const path = `dist/3.1.1-port.2/sike-${label}-negative.json`, workflow = `Sike-${mode}`;
    if (existsSync(path)) throw new Error('Sike negative already retained');
    const names = nf ? [`${workflow}Host`, `${workflow}Guest`] : [`${workflow}-host`, `${workflow}-guest`];
    const logs = names.map(name => `${base}/${name}.log`);
    if (!logs.some(path => readFileSync(path, 'utf8').includes('AssertionError'))
        || logs.some(path => readFileSync(path, 'utf8').includes('[Sike Input] PASS:'))) throw new Error('Not a failing Sike workflow');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), key, mode,
        artifact: retain(`${base}/${names[0]}/mods/coopmod${nf ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), logs: logs.map(retain),
        source: ['src/main/java/com/cooptest/client/HighFiveClientHandler.java', 'src/main/java/com/cooptest/HighFiveHandler.java',
            'src/main/java/com/cooptest/SikeFollowUpHandler.java', 'src/gameTest/java/com/cooptest/gametest/SikeInputAudit.java',
            'scripts/verify-packaged.gradle'].map(retain),
        scope: 'Retained native Sike workflow failure before the next correction. Logs establish this attempt only; root cause and later controls are documented separately.'
    }, null, 2) + '\n');
    console.log(`Retained Sike ${label} failure`);
    process.exit(0);
}
function retained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && hash(value.storedPath) !== value.sha256) throw new Error('Changed retained Sike evidence');
    for (const child of Object.values(value)) retained(child);
}
const parentPath = 'dist/3.1.1-port.2/spear-core-matrix.json', parent = json(parentPath); retained(parent);
const controls = readdirSync('dist/3.1.1-port.2').filter(name => /^sike-.+-negative\.json$/.test(name)).sort()
    .map(name => `dist/3.1.1-port.2/${name}`);
for (const path of controls) retained(json(path));
for (const label of ['held-rmb-handshake-arm', 'followup-stun-thaw', 'anim-reset-clears-followup-freeze']) {
    if (!controls.includes(`dist/3.1.1-port.2/sike-${label}-negative.json`)) throw new Error('Missing Sike regression control');
}
const java = name => process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/${name}` : name;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path], { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const inspect = (path, name) => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, name], { encoding: 'utf8', maxBuffer: 5 * 1024 * 1024 });
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
    .map(name => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function).sort();
const ids = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (ids.length !== 419 || qte.length !== 8 || cases.filter(id => id.startsWith('coopmoves_tests:sike_followup_')).length !== 4) throw new Error('Review changed Sike case inventory');
function xml(path, expected) {
    const expression = [`count(//testcase)=${expected.length}`, 'count(//failure | //error | //skipped)=0',
        ...expected.map(id => `count(//testcase[@name='${id}'])=1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${expression})`, path], { encoding: 'utf8' }).trim() !== 'true') throw new Error(`Wrong Sike case set: ${path}`);
    return retain(path);
}
const matrix = {}, modes = ['followup', 'timeout', 'mutual', 'handshake-control'];
for (const target of process.argv.includes('--all') ? ['26.1.2', '26.2', '26.3'] : ['26.2']) for (const loader of process.argv.includes('--all') ? ['neoforge', 'fabric'] : ['neoforge']) {
    const nf = loader === 'neoforge', key = `${loader}-${target}`, previous = parent.matrix[key];
    const base = nf ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
    const network = `${base}/packaged-audit`, pal = json('audit/pal-distributions.json').releases[target];
    const artifact = retain(`${base}/libs/coopmod${nf ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), sha512 = hash(artifact.storedPath, 'sha512');
    const before = entries(previous.artifact.storedPath), after = entries(artifact.storedPath);
    const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    if (changed.some(path => !/^com\/cooptest\/(?:client\/HighFiveClientHandler|HighFiveHandler|SikeFollowUpHandler)(?:\$[^/]+)?\.class$/.test(path))
        || Object.keys(before).some(path => !after[path]) || Object.keys(after).some(path => !before[path])) throw new Error(`Unrelated Sike production changes: ${key}: ${changed}`);
    for (const path of ['com/cooptest/client/HighFiveClientHandler.class', 'com/cooptest/HighFiveHandler.class', 'com/cooptest/SikeFollowUpHandler.class'])
        if (!changed.includes(path)) throw new Error(`Missing Sike implementation change: ${key}: ${path}`);
    for (const path of changed.filter(path => path.includes('$'))) {
        const name = path.replaceAll('/', '.').replace(/\.class$/, '');
        if (inspect(previous.artifact.storedPath, name) !== inspect(artifact.storedPath, name)) throw new Error('Sike nested-class semantics changed');
    }
    const workflows = {};
    for (const mode of modes) {
        const label = `Sike-${mode}`, resultPath = `${network}/${label}-result.json`, result = json(resultPath);
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
            || result.clients !== 2 || result.mode !== mode || !result.survival || !result.nativeHRmbG || result.clocksSeeded !== false
            || result.actionStateSeeded !== false || JSON.stringify(result.phases) !== '[1,2,3,4]') throw new Error(`Wrong Sike producer: ${key}/${mode}`);
        const names = nf ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
        const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
        const damage = [...host.matchAll(/\[Sike Input\] Damage: (AuditHost|AuditGuest) amount=([\d.]+) healthBefore=([\d.]+) source=(\S+)/g)]
            .map(match => ({ victim: match[1], amount: Number(match[2]), healthBefore: Number(match[3]), source: match[4] }));
        const pass = host.match(new RegExp(`\\[Sike Input\\] PASS: mode=${mode},[^\\n]+health=([\\d.]+)/([\\d.]+), victimPeak=([\\d.]+), damageRequests=(\\d+)`));
        if (!pass || Number(pass[4]) !== damage.length) throw new Error(`Missing Sike native result: ${key}/${mode}`);
        const health = [Number(pass[1]), Number(pass[2])], peak = Number(pass[3]);
        if (mode === 'followup' && (health[0] !== 20 || health[1] <= 0 || health[1] >= 20 || peak <= 81.25
                || !damage.length || damage.some((row, index) => row.victim !== 'AuditGuest' || row.source !== 'generic' || row.amount !== (index === damage.length - 1 ? 4 : 2)))
            || mode === 'mutual' && (health.some(value => value !== 14) || peak <= 81.25 || damage.length !== 2 || new Set(damage.map(row => row.victim)).size !== 2
                || damage.some(row => row.amount !== 6 || row.source !== 'magic'))
            || ['timeout', 'handshake-control'].includes(mode) && (health.some(value => value !== 20) || damage.length)) throw new Error(`Wrong Sike health/damage control: ${key}/${mode}`);
        const installs = names.map((name, index) => {
            const role = index ? 'AuditGuest' : 'AuditHost', logPath = `${network}/${name}.log`, text = readFileSync(logPath, 'utf8');
            const mod = `${network}/${name}/mods/${basename(artifact.path)}`, library = `${network}/${name}/mods/${pal.filename}`;
            const phases = [...host.matchAll(new RegExp(`\\[Sike Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            const line = phase => host.split('\n').find(value => value.includes(`Verified phase ${phase} on ${role}:`));
            if (JSON.stringify(phases) !== '[-2,-1,1,2,3,4]' || [1, 2, 3, 4].some(phase => Number(line(phase).match(/observedTicks=(\d+)/)?.[1] ?? 0) < 4)) throw new Error('Missing ordered Sike observations');
            if (!line(4).includes('frozen=false, armed=false, flicker=false') || !line(4).includes('clips=[, ]') || !line(4).includes('ground=true')
                || !line(4).includes('firstPerson=false') || !line(4).includes('handshakeArmed=false, inputChecked=true')
                || Number(line(4).match(/health=([\d.]+)/)?.[1]) !== health[index]) throw new Error('Missing Sike paired recovery/health');
            if (mode === 'followup' && (!line(3).includes('frozen=true') || !line(3).includes('inputChecked=true')
                    || Number(line(3).match(/freezeMs=(\d+)/)?.[1] ?? 0) < 1700 || index && !line(3).includes('flickerSeen=true'))) throw new Error('Missing sustained follow-up freeze/flicker');
            if (mode === 'handshake-control' && !index && (!line(2).includes('handshakeArmed=true') || !line(3).includes('handshakeArmed=false'))) throw new Error('Fresh-use handshake control failed');
            const sends = [...text.matchAll(/\[Sike Input\] Sent: (\S+)/g)].map(match => match[1]);
            const expected = mode === 'handshake-control' ? index ? [] : ['cooptest:high_five_request', 'cooptest:shake_arm_toggle', 'cooptest:shake_arm_toggle', 'cooptest:high_five_request']
                : index ? [mode === 'mutual' ? 'testcoop:highfive_sike_request' : 'cooptest:high_five_request']
                    : ['testcoop:highfive_sike_request', ...(mode === 'followup' ? ['testcoop:sike_press'] : [])];
            if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512 || !text.includes('[Packaged Audit] Origins verified')
                || !text.includes(`[Sike Input] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!/.test(text)
                || JSON.stringify(sends) !== JSON.stringify(expected)) throw new Error(`Wrong Sike installation/input: ${key}/${mode}/${role}`);
            return { mod: retain(mod), pal: retain(library), log: retain(logPath), sends };
        });
        workflows[mode] = { result: retain(resultPath), health, peak, damage, installs };
    }
    const serverBase = nf ? network : `${base}/packaged-server-audit`, serverPath = `${serverBase}/${nf ? 'server-result' : 'result'}.json`, server = json(serverPath);
    if (server.artifactSha512 !== sha512 || server.palSha512 !== pal.sha512 || (server.requiredTests ?? server.enabledRequiredTests) !== ids.length
        || server.codecRoundTrips !== 178 || server.disabledRequiredTests !== 1 || server.qteIndependentRequiredTests !== qte.length) throw new Error('Wrong Sike server suite');
    const profiles = [['enabled', nf ? 'GameTestServer' : 'enabled', ids], ['disabled', nf ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', nf ? 'QteIndependent' : 'qte-independent', qte]].map(([profile, name, expected]) => {
            const mod = `${serverBase}/${name}/mods/${basename(artifact.path)}`, library = `${serverBase}/${name}/mods/${pal.filename}`;
            const log = `${serverBase}/${name}.log`, text = readFileSync(log, 'utf8');
            if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512
                || !text.includes(nf ? '[Packaged Audit] Origins verified' : '[Fabric Server Audit] Dedicated-server origins and classpath verified')) throw new Error('Wrong Sike server installation');
            return { profile, mod: retain(mod), pal: retain(library), xml: xml(`${serverBase}/${name}/${nf ? 'results' : 'reports/results'}.xml`, expected), log: retain(log) };
        });
    matrix[key] = { artifact, sha512, changedProductionEntries: changed, workflows, serverResult: retain(serverPath), profiles };
}
writeFileSync('dist/3.1.1-port.2/sike-core-matrix.json', JSON.stringify({ checkedAt: new Date().toISOString(), matrix,
    precedingCheckpoint: retain(parentPath), controls: controls.map(retain),
    source: ['src/main/java/com/cooptest/client/HighFiveClientHandler.java', 'src/main/java/com/cooptest/HighFiveHandler.java',
        'src/main/java/com/cooptest/SikeFollowUpHandler.java', 'src/main/java/com/cooptest/PoseNetworking.java',
        'src/gameTest/java/com/cooptest/gametest/SikeInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/SikeFollowUpTests.java',
        'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-sike-progress.mjs',
        ...['HighFiveHandler.java', 'SikeFollowUpHandler.java', 'client/HighFiveClientHandler.java']
            .map(file => `.audit-cache/upstream/fabric12111-cfr-0.152/com/cooptest/${file}`)].map(retain),
    scope: 'Native H with pre-held use enters Sike instead of accidentally arming handshake. Normal fake-out timeout, G follow-up, active mutual magic-damage/launch branch, and fresh-use-after-H handshake arm/disarm controls accompany paired PAL/freeze/prompt/flicker/input/health/landing recovery. Follow-up freeze/input is sampled across at least1700ms, crossing the old stun expiration; no action clocks or post-setup motion are seeded. Old freeze and animation-reset retirement cannot clear an active follow-up; normal completion/cancellation explicitly retires the victim animation. Exact419-case/178-codec/disabled/eight-QTE server profiles accompany each target. Unarmored Survival, food16/no saturation to avoid regeneration, prepared terrain/positions and programmatic bound H/use/G poll are explicit fixtures. Payload attempts are not equated with every request causing health loss through vanilla hurt cooldown. This does not certify physical OS input, acoustic/pixel effects, every follow-up frame, lifecycle/overlap, late-prompt boundaries, paired handshake playthrough or the remaining core features. The full goal remains open.'
}, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} Sike targets`);
