import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname, join } from 'node:path';

const push = process.argv.includes('--push'), allTargets = process.argv.includes('--all');
const label = push ? 'GrabPushCore' : 'GrabThrowRecovery', count = push ? 20 : 13;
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
        throw new Error(`Wrong native XML case set: ${path}`);
    return retain(path);
}
const output = 'dist/3.1.1-port.2', negativePaths = ['shield-return-visual-red', 'grab-throw-observation-red'].map(name => `${output}/${name}.json`);
for (const path of negativePaths) { const value = json(path); checkRetained(value); if (!value.expectedFailure) throw new Error('Missing native negative'); }
const beforeCheckpoint = json(`${output}/${allTargets ? 'core-build' : 'readyhug-input'}-progress.json`); checkRetained(beforeCheckpoint);
const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
    .map(name => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function).sort();
const all = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
if (all.length !== 348 || new Set(all).size !== 348 || qte.length !== 8
    || !cases.includes('coopmoves_tests:shield_return_visuals') || !cases.includes('coopmoves_tests:throw_visuals')) throw new Error('Unexpected server suite');
const palReleases = json('audit/pal-distributions.json').releases;
const java = name => process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', name) : name;
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path],
    { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const matrix = {};
for (const target of allTargets ? ['26.1.2', '26.2', '26.3'] : ['26.2']) for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', base = native ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
    const network = `${base}/packaged-audit`, pal = palReleases[target], key = `${loader}-${target}`;
    const artifactPath = `${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`, artifact = retain(artifactPath), sha512 = hash(artifact.storedPath, 'sha512');
    const resultPath = `${network}/${label}-result.json`, result = json(resultPath);
    if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
        || result.clients !== 2 || JSON.stringify(result.phases) !== JSON.stringify(Array.from({ length: count }, (_, index) => index + 1))
        || Boolean(result.pushFollowup) !== push || !result.boundReadiness || !result.nativePartnerInteraction || !result.rawMousePollShim
        || result.clocksSeeded !== false || result.mountsSeeded !== false || result.throwMotionSeeded !== false) throw new Error(`Wrong core input result: ${loader}`);
    const names = native ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
    const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
    for (const role of ['AuditHost', 'AuditGuest']) {
        const phases = [...host.matchAll(new RegExp(`\\[Grab Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
        if (JSON.stringify(phases) !== JSON.stringify([-4, -1, ...result.phases])) throw new Error(`Missing ordered phases: ${loader}/${role}`);
        for (const phase of result.phases) {
            const line = host.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`));
            if (!line.includes('trackingLosses=0')) throw new Error('Native actor tracking was lost');
            if ([2, 5, 8, 10, 11].includes(phase) && !line.includes('mounted=true, detached=false, maps=true')) throw new Error('Missing actual mount');
            if ([3, 6, 13, 20].includes(phase) && (!line.includes('mounted=false, detached=true, maps=false')
                || !line.includes('holderClip=, riderClip=, firstPerson=false') || !line.includes('poses=NONE/NONE'))) throw new Error('Missing full control/visual recovery');
            if (phase === 10 && (!line.includes('riderClip=, firstPerson=') || !line.includes(`firstPerson=${role === 'AuditHost'}`))) throw new Error('Shield visual remained');
            if (phase === 11 && Number(line.match(/charge=([\d.]+)/)?.[1] ?? -1) < (role === 'AuditHost' ? 1 : .9)) throw new Error('No real charged throw');
            if (phase === 12 && (!line.includes('sawThrowClip=true') || !line.includes('poses=NONE/GRABBED')
                || !line.includes('mounted=false, detached=true, maps=false'))) throw new Error('No actual throw playback/flight');
            if (push && [16, 18].includes(phase) && !line.includes('holderClip=push_idle,')) throw new Error('Missing push-ready animation');
            if (push && phase === 17 && !line.includes('holderClip=push,')) throw new Error('Missing actual push playback');
            if (push && phase === 19 && !line.includes('holderClip=grab_ready_idle,')) throw new Error('Push did not disarm to grab readiness');
        }
    }
    if (!host.includes('[Grab Input] PASS: actual R/vanilla interaction') || push && !host.includes('[Grab Push] PASS:')) throw new Error('Missing native completion');
    const installs = names.map((name, index) => {
        const modPath = `${network}/${name}/mods/${basename(artifactPath)}`, palPath = `${network}/${name}/mods/${pal.filename}`;
        if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512) throw new Error('Wrong client installation');
        const path = `${network}/${name}.log`, log = readFileSync(path, 'utf8');
        if (!log.includes('[Packaged Audit] Origins verified') || !log.includes(`[Grab Input] COMPLETE on ${index ? 'guest' : 'host'}`)
            || /AssertionError|#@!@# Game crashed!|Encountered an unexpected exception/.test(log)) throw new Error(`Failed native process: ${path}`);
        return { mod: retain(modPath), pal: retain(palPath), log: retain(path) };
    });
    const beforePath = beforeCheckpoint.matrix[key].artifact.storedPath, before = entries(beforePath), after = entries(artifact.storedPath);
    const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    if (!changed.length || changed.some(path => !['com/cooptest/GrabMechanic', 'com/cooptest/client/CoopAnimationHandler']
        .some(prefix => path === `${prefix}.class` || path.startsWith(`${prefix}$`)))) throw new Error(`Unrelated production change: ${changed}`);
    const stable = ['com.cooptest.client.CoopAnimationHandler$AnimState', ...Object.keys(before)
        .filter(path => path.startsWith('com/cooptest/GrabMechanic$') && path.endsWith('.class')).map(path => path.slice(0, -6).replaceAll('/', '.'))];
    const inspect = path => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, ...stable], { encoding: 'utf8' });
    if (inspect(beforePath) !== inspect(artifact.storedPath)) throw new Error('Animation ordinals or nested grab protocol/state changed');
    const serverBase = native ? network : `${base}/packaged-server-audit`, serverResultPath = `${serverBase}/${native ? 'server-result' : 'result'}.json`, server = json(serverResultPath);
    if (server.artifactSha512 !== sha512 || server.palSha512 !== pal.sha512 || (server.requiredTests ?? server.enabledRequiredTests) !== 348
        || server.codecRoundTrips !== 176 || server.disabledRequiredTests !== 1 || server.qteIndependentRequiredTests !== 8) throw new Error('Wrong installed server suite');
    const profiles = [['enabled', native ? 'GameTestServer' : 'enabled', all],
        ['disabled', native ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
        ['qte', native ? 'QteIndependent' : 'qte-independent', qte]].map(([kind, name, ids]) => {
        const directory = `${serverBase}/${name}`, modPath = `${directory}/mods/${basename(artifactPath)}`, palPath = `${directory}/mods/${pal.filename}`;
        if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512) throw new Error('Wrong server installation');
        const logPath = `${serverBase}/${name}.log`, log = readFileSync(logPath, 'utf8');
        if (!log.includes(`All ${ids.length} required tests passed`) || /AssertionError|Encountered an unexpected exception/.test(log)) throw new Error('Failed server profile');
        return { kind, mod: retain(modPath), pal: retain(palPath), log: retain(logPath), config: retain(`${directory}/config/coopmoves.json`),
            xml: xml(`${directory}/${native ? 'results.xml' : 'reports/results.xml'}`, ids) };
    });
    matrix[key] = { artifact, sha512, result: retain(resultPath), installs, profiles, installedServerResult: retain(serverResultPath),
        changedEntriesSinceHugCheckpoint: changed, unchangedGrabNestedAndAnimationEnumClasses: stable.length };
}
writeFileSync(`${output}/${push ? 'grab-push' : 'grab'}-input-${allTargets ? 'matrix' : 'progress'}.json`, JSON.stringify({ checked: new Date().toISOString(), matrix,
    negatives: negativePaths.map(retain), pushFollowup: push, allTargets,
    scope: `${allTargets ? 'All six loader/version profiles' : 'Both 26.2 loaders'}: actual R/vanilla pickup, Shift escape, R drop, left-click shield/return, fully charged mouse throw, PAL/control recovery and natural landing${push ? ', plus default-clock ready push, medium launch, natural landing and disarming' : ''}`,
    sourcesAtCollection: ['src/main/java/com/cooptest/GrabMechanic.java', 'src/main/java/com/cooptest/client/CoopAnimationHandler.java',
        'src/gameTest/java/com/cooptest/gametest/GrabInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/CoopMovesGameTests.java',
        'scripts/collect-grab-input-progress.mjs'].map(retain), candidatePublished: false, fullGameplayParityCertified: false,
    limitations: ['Programmatic bindings/raw mouse polls and native game-mode interaction calls, not physical OS events or crosshair acquisition.',
        'Creative actors and a prepared grass/bedrock arena; initial positions and between-workflow repositioning are fixture setup, not seeded action clocks or launch motion.',
        'The thin-floor negative alone does not establish why it fell through; the durable floor bounds destructive throws without disabling terrain behavior.',
        `${allTargets ? 'All six focused workflows' : 'Only both 26.2 workflows; other target runs remain separate'}. Survival hunger/damage, shield damage redirection, alternate throw powers and interrupted/overlapping/lifecycle variants remain open.`,
        'Push follow-up covers medium boost only when selected, not low/high/carried/ceiling variants.',
        'Earlier fire/high-five/hug reports certify their own producers, not these changed grab/animation binaries. Raw evidence remains local.'] }, null, 2) + '\n');
console.log(`Retained ${allTargets ? 'all six' : 'both 26.2'} ${count}-phase grab${push ? '/push' : ''} workflows and exact 348/176 installed server suites`);
