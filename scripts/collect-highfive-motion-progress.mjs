import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname, join } from 'node:path';

const allTargets = process.argv.includes('--all');
const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error(`Changed evidence: ${storedPath}`);
    return { path, storedPath, sha256 };
}
function checkRetained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && value.sha256 && hash(value.storedPath) !== value.sha256) throw new Error('Changed prior evidence');
    for (const item of Object.values(value)) checkRetained(item);
}
function xml(path, ids) {
    const expression = [`count(//testcase) = ${ids.length}`, 'count(//failure | //error | //skipped) = 0',
        ...ids.map(id => `count(//testcase[@name='${id}']) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${expression})`, path], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error(`Wrong installed-server XML case set: ${path}`);
    return retain(path);
}
const output = 'dist/3.1.1-port.2';
const negatives = ['highfive-motion-red', 'highfive-sprint-animation-red', 'highfive-echo-observed-red', 'highfive-combo-input-observation-red', 'highfive-terrain-preflight-red'].map(name => `${output}/${name}.json`);
for (const path of negatives) {
    const value = json(path); checkRetained(value);
    if (!value.expectedFailure) throw new Error('Missing negative evidence');
}
const baseline = json(`${output}/grab-push-input-matrix.json`); checkRetained(baseline);
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
    .map(name => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function).sort();
const all = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (all.length !== 351 || new Set(all).size !== 351 || qte.length !== 8
    || !['walking', 'stationary', 'mounted'].every(name => cases.includes(`coopmoves_tests:highfive_motion_${name}`))) throw new Error('Unexpected server suite');
const java = name => process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', name) : name;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path],
    { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const matrix = {}, variants = [['normal', 'HighFiveNormal', 0], ['mixed', 'HighFiveMixed', 1], ['sprint', 'HighFiveSprint', 2], ['explosive', 'HighFiveExplosive', 3]];
for (const target of allTargets ? ['26.1.2', '26.2', '26.3'] : ['26.2']) for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', base = native ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
    const network = `${base}/packaged-audit`, pal = json('audit/pal-distributions.json').releases[target], key = `${loader}-${target}`;
    const artifactPath = `${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`, artifact = retain(artifactPath), sha512 = hash(artifact.storedPath, 'sha512');
    const workflows = {};
    for (const [variant, label, tier] of variants) {
        const resultPath = `${network}/${label}-result.json`, result = json(resultPath);
        const phases = variant === 'normal' ? [1, 2, 3, 4, 5] : [1, 2];
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
            || result.clients !== 2 || result.variant !== variant || JSON.stringify(result.phases) !== JSON.stringify(phases)
            || !result.boundHighFiveKey || result.clocksSeeded !== false || result.sessionsSeeded !== false) throw new Error(`Wrong high-five result: ${key}/${variant}`);
        const names = native ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
        const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const observed = [...host.matchAll(new RegExp(`\\[High Five Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(observed) !== JSON.stringify([-4, -1, ...phases])) throw new Error(`Missing ordered phases: ${key}/${variant}/${role}`);
            for (const phase of phases) {
                const line = host.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`));
                const active = [1, 3, 4].includes(phase), fast = variant !== 'normal' && (variant !== 'mixed' || role === 'AuditHost');
                const state = phase === 4 ? 'HIGHFIVE_HIT_COMBO' : active ? fast ? 'HIGHFIVE_HIT_FAST' : 'HIGHFIVE_HIT' : 'NONE';
                for (const value of [`state=${state},`, `firstPerson=${active}`, 'trackingLosses=0', 'dedicatedEchoes=0',
                    `frozen=${phase === 4}`, `movementBlocked=${phase === 4}`, `tier=${tier}, expectedTier=${tier}`])
                    if (!line.includes(value)) throw new Error(`Missing ${value}: ${key}/${variant}/${role}/${phase}`);
                if (Number(line.match(/dedicatedCallbacks=(\d+)/)?.[1] ?? 0) < 2) throw new Error('Dedicated receiver did not execute');
                if (!active && !line.includes('pal=[, ]')) throw new Error('PAL did not recover');
                const clips = line.match(/pal=\[([^\]]*)\]/)?.[1].split(', ').sort();
                const expectedClips = phase === 4 ? ['highfive_hitcombo', 'highfive_hitcombo'] : !active ? ['', '']
                    : variant === 'mixed' ? ['highfive_hit', 'highfive_hit_fast'] : Array(2).fill(fast ? 'highfive_hit_fast' : 'highfive_hit');
                if (JSON.stringify(clips) !== JSON.stringify(expectedClips)) throw new Error('Wrong paired PAL clips');
            }
        }
        if (!host.includes('[High Five Input] PASS:')) throw new Error('Missing workflow completion');
        if (variant === 'explosive' && Number(host.match(/maxKnownSpeed=([\d.]+)/)?.[1] ?? 0) < 12) throw new Error('Actual movement never reached explosive threshold');
        const installs = names.map((name, index) => {
            const modPath = `${network}/${name}/mods/${basename(artifactPath)}`, palPath = `${network}/${name}/mods/${pal.filename}`;
            if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512) throw new Error('Wrong native installation');
            const path = `${network}/${name}.log`, log = readFileSync(path, 'utf8');
            if (!log.includes('[Packaged Audit] Origins verified') || !log.includes(`[High Five Input] COMPLETE on ${index ? 'guest' : 'host'}`)
                || /AssertionError|#@!@# Game crashed!|Encountered an unexpected exception/.test(log)) throw new Error(`Failed client: ${path}`);
            return { mod: retain(modPath), pal: retain(palPath), log: retain(path) };
        });
        workflows[variant] = { result: retain(resultPath), installs };
    }
    const beforePath = baseline.matrix[key].artifact.storedPath, before = entries(beforePath), after = entries(artifact.storedPath);
    const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    if (!changed.length || changed.some(path => !['com/cooptest/HighFiveHandler', 'com/cooptest/client/CoopAnimationHandler']
        .some(prefix => path === `${prefix}.class` || path.startsWith(`${prefix}$`)))) throw new Error(`Unrelated production change: ${changed}`);
    const inspect = path => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, 'com.cooptest.client.CoopAnimationHandler$AnimState'], { encoding: 'utf8' });
    if (inspect(beforePath) !== inspect(artifact.storedPath)) throw new Error('Animation ordinals changed');
    const serverBase = native ? network : `${base}/packaged-server-audit`, resultPath = `${serverBase}/${native ? 'server-result' : 'result'}.json`, result = json(resultPath);
    if (result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512 || (result.requiredTests ?? result.enabledRequiredTests) !== 351
        || result.codecRoundTrips !== 176 || result.disabledRequiredTests !== 1 || result.qteIndependentRequiredTests !== 8) throw new Error('Wrong installed-server producer');
    const profiles = [['enabled', native ? 'GameTestServer' : 'enabled', all], ['disabled', native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', native ? 'QteIndependent' : 'qte-independent', qte]].map(([kind, name, ids]) => {
        const directory = `${serverBase}/${name}`, modPath = `${directory}/mods/${basename(artifactPath)}`, palPath = `${directory}/mods/${pal.filename}`;
        if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512) throw new Error('Wrong installed-server files');
        const logPath = `${serverBase}/${name}.log`, log = readFileSync(logPath, 'utf8');
        if (!log.includes(`All ${ids.length} required tests passed`) || /AssertionError|Encountered an unexpected exception/.test(log)) throw new Error('Failed server profile');
        return { kind, mod: retain(modPath), pal: retain(palPath), log: retain(logPath), config: retain(`${directory}/config/coopmoves.json`),
            xml: xml(`${directory}/${native ? 'results.xml' : 'reports/results.xml'}`, ids) };
    });
    matrix[key] = { artifact, sha512, workflows, profiles, installedServerResult: retain(resultPath), changedEntriesSinceGrabCheckpoint: changed };
}
writeFileSync(`${output}/highfive-motion-${allTargets ? 'matrix' : 'progress'}.json`, JSON.stringify({ checked: new Date().toISOString(), matrix,
    negatives: negatives.map(retain), candidatePublished: false, fullGameplayParityCertified: false,
    unchangedPulseControl: retain(`${output}/highfive-combo-observed-control.json`),
    sourcesAtCollection: ['src/main/java/com/cooptest/HighFiveHandler.java', 'src/main/java/com/cooptest/client/CoopAnimationHandler.java',
        'src/gameTest/java/com/cooptest/gametest/HighFiveMotionTests.java', 'src/gameTest/java/com/cooptest/gametest/HighFiveInputAudit.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditHighFiveAnimationMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireInputSendMixin.java',
        'scripts/collect-highfive-motion-progress.mjs'].map(retain),
    retainedOfficialSources: ['fabric12111', 'neoforge1211'].flatMap(version => ['CoopAnimationHandler', 'HighFiveClientHandler']
        .map(name => retain(`.audit-cache/upstream/${version}-cfr-0.152/com/cooptest/client/${name}.java`))),
    scope: `${allTargets ? 'All six targets' : 'Both 26.2 loaders'}: natural H contact at ordinary/mixed/sprint/explosive tiers, repeat ordinary/timed combo, dedicated S2C callbacks without animation echoes, both PAL clips and full control recovery; 351 installed-server cases and 176 codecs`,
    limitations: ['Programmatic vanilla movement/sprint and bound H, not physical OS input. Creative actors, prepared arena and initial positions.',
        'Explosive threshold fixture uses a vanilla Speed effect with amplifier 8; action clocks, contact sessions and launch velocities are not seeded.',
        'Three direct native-tick fixtures independently seed accepted locomotion versus impulse, including mounted delegation; they are not native mounted playthroughs.',
        'Passing, ready-five, fake-outs, one-sided/missed combos, acoustic output, lifecycle and optional add-ons remain separate work.',
        'The original uninstrumented sprint miss remains unclassified; the later passive trace independently demonstrates the ordinary-animation echo race.',
        'An earlier timed-combo miss also remains unclassified. The unchanged pulse passes with passive input tracing; the final fixture waits for sampled press/release edges without extending gameplay windows.',
        'Terrain-only preflight does not assert input readiness before the separate ten-grounded-tick gate; active and recovered gameplay movement assertions remain unchanged.',
        'Older feature reports certify their own retained producers. Raw evidence remains local.'] }, null, 2) + '\n');
console.log(`Retained ${allTargets ? 'six' : 'both 26.2'} focused high-five profiles with exact installs and server suites`);
