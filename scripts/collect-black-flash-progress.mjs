import { readFileSync, writeFileSync, copyFileSync, existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename, extname } from 'node:path';
import { execFileSync } from 'node:child_process';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
const records = (text, label) => [...text.matchAll(new RegExp(`\\[Black Flash Input\\] ${label}: (\\{[^\\n]+\\})`, 'g'))].map(match => JSON.parse(match[1]));
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error('Changed retained Black Flash evidence');
    return { path, storedPath, sha256 };
}
const sources = ['src/main/java/com/cooptest/client/CoopAnimationHandler.java', 'src/main/java/com/cooptest/client/FirstPersonAnimationTest.java',
    'src/main/java/com/cooptest/blackflash/BlackFlashDap.java', 'src/main/java/com/cooptest/blackflash/BlackFlashRedap.java',
    'src/main/java/com/cooptest/blackflash/BlackFlashRewards.java', 'src/main/java/com/cooptest/blackflash/BlackFlashStats.java',
    'src/main/java/com/cooptest/blackflash/BlackFlashClient.java',
    ...['fabric12111','neoforge1211'].flatMap(variant=>['client/CoopAnimationHandler.java','blackflash/BlackFlashHandler.java',
        'blackflash/BlackFlashDap.java','blackflash/BlackFlashClient.java'].map(path=>`.audit-cache/upstream/${variant}-cfr-0.152/com/cooptest/${path}`)),
    'src/gameTest/java/com/cooptest/gametest/BlackFlashInputAudit.java',
    ...['Entry','Receiver','Reward'].map(name => `src/gameTest/java/com/cooptest/gametest/mixin/AuditBlackFlash${name}Mixin.java`),
    'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-black-flash-progress.mjs'];
if (process.argv.includes('--negative')) {
    const label = process.argv[process.argv.indexOf('--negative') + 1];
    if (!/^[a-z0-9-]{1,60}$/.test(label ?? '')) throw new Error('Invalid Black Flash negative label');
    const path = `dist/3.1.1-port.2/black-flash-${label}-negative.json`;
    if (existsSync(path)) throw new Error('Black Flash negative already retained');
    const key = process.argv.includes('--key') ? process.argv[process.argv.indexOf('--key') + 1] : 'neoforge-26.2';
    const match = /^(neoforge|fabric)-(26\.1\.2|26\.2|26\.3)$/.exec(key ?? '');
    if (!match) throw new Error('Invalid Black Flash target');
    const [, loader, target] = match, nf = loader === 'neoforge', mode = process.argv.includes('--timeout') ? 'timeout' : 'chain';
    const base = `${nf ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`}/packaged-audit`;
    const names = nf ? [`BlackFlash-${mode}Host`,`BlackFlash-${mode}Guest`] : [`BlackFlash-${mode}-host`,`BlackFlash-${mode}-guest`];
    const logs = names.map(name=>`${base}/${name}.log`);
    if (!logs.some(path => readFileSync(path, 'utf8').includes('AssertionError'))
        || logs.some(path => readFileSync(path, 'utf8').includes('[Black Flash Input] PASS:'))) throw new Error('Not a failing native Black Flash workflow');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), key, mode,
        artifact: retain(`${base}/${names[0]}/mods/coopmod${nf ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), logs: logs.map(retain),
        configs: ['coopmoves.json','coopmoves_blackflash_config.json','coopmoves_blackflash.json'].map(name => `${base}/${names[0]}/config/${name}`).filter(existsSync).map(retain),
        source: sources.map(retain),
        scope: 'Retained two-client earned perfect-dap/Black Flash chain failure before the next change. Exact attribution and later controls are recorded separately.'
    }, null, 2) + '\n');
    console.log('Retained native Black Flash failure');
} else {
    function retained(value) {
        if (!value || typeof value !== 'object') return;
        if (value.storedPath && hash(value.storedPath) !== value.sha256) throw new Error('Changed retained Black Flash evidence');
        for (const child of Object.values(value)) retained(child);
    }
    const parentPath = 'dist/3.1.1-port.2/mahito-core-matrix.json', parent = json(parentPath); retained(parent);
    const negativePath = 'dist/3.1.1-port.2/black-flash-first-person-retirement-negative.json', negative = json(negativePath); retained(negative);
    if (negative.artifact.sha256 !== parent.matrix['neoforge-26.2'].artifact.sha256) throw new Error('Wrong Black Flash failure lineage');
    for (const log of negative.logs) {
        const text = readFileSync(log.storedPath, 'utf8');
        if (!text.includes('kinds=[0, 3, 4, 5]') || !text.includes('frozen=false, pal=[, ], firstPerson=true')
            || !text.includes('health=20.0, absorption=8.0, rewarded=true')) throw new Error('Missing native first-person retirement failure');
    }
    const java = name => process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/${name}` : name;
    const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
    const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path], { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
    const inspect = (path,name) => execFileSync(java('javap'), ['-p','-c','-s','-constants','-classpath',path,name], {encoding:'utf8',maxBuffer:5*1024*1024});
    const matrix = {};
    for (const target of process.argv.includes('--all') ? ['26.1.2','26.2','26.3'] : ['26.2']) for (const loader of process.argv.includes('--all') ? ['neoforge','fabric'] : ['neoforge']) {
        const nf = loader === 'neoforge', key = `${loader}-${target}`, previous = parent.matrix[key];
        const base = nf ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`, network = `${base}/packaged-audit`;
        const pal = json('audit/pal-distributions.json').releases[target];
        const artifact = retain(`${base}/libs/coopmod${nf ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), sha512 = hash(artifact.storedPath, 'sha512');
        const before = entries(previous.artifact.storedPath), after = entries(artifact.storedPath);
        const changed = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
        if (!changed.includes('com/cooptest/client/CoopAnimationHandler.class') || changed.some(path=>!/^com\/cooptest\/client\/CoopAnimationHandler(?:\$[^/]+)?\.class$/.test(path))
            || Object.keys(before).some(path=>!after[path]) || Object.keys(after).some(path=>!before[path])) throw new Error(`Unexpected Black Flash production changes: ${key}: ${changed}`);
        for (const path of changed.filter(path=>path.includes('$'))) {
            const name = path.replaceAll('/','.').replace(/\.class$/,'');
            if (inspect(previous.artifact.storedPath,name) !== inspect(artifact.storedPath,name)) throw new Error('Black Flash nested semantics changed');
        }
        const workflows = {};
        for (const mode of ['chain','timeout']) {
            const timeout = mode === 'timeout', expectedKinds = timeout ? [0] : [0,3,4,5], count = expectedKinds.length;
            const label = `BlackFlash-${mode}`, resultPath = `${network}/${label}-result.json`, result = json(resultPath);
            if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
                || result.clients !== 2 || result.timeout !== timeout || !result.survival || !result.nativeG || result.blackFlashChance !== 1
                || result.clocksSeeded !== false || result.rewardsSeeded !== false || result.statsSeeded !== false || JSON.stringify(result.phases) !== '[1,2]') throw new Error('Wrong Black Flash producer');
            const names = nf ? [`${label}Host`,`${label}Guest`] : [`${label}-host`,`${label}-guest`];
            const host = readFileSync(`${network}/${names[0]}.log`, 'utf8'), pass = records(host,'PASS'), entry = records(host,'Entry'), rewards = records(host,'Reward');
            if (pass.length !== 1 || pass[0].timeout !== timeout || pass[0].entries !== 1 || entry.length !== 1 || !entry[0].counted || entry[0].alwaysOn
                || entry[0].chance !== 1 || ['hostGrants','guestGrants','hostStatsDelta','guestStatsDelta'].some(name => pass[0][name] !== count)
                || rewards.length !== 2 * count) throw new Error('Missing earned Black Flash server progression');
            for (const role of ['AuditHost','AuditGuest']) {
                const own = rewards.filter(row => row.player === role);
                if (JSON.stringify(own.map(row => row.count)) !== JSON.stringify(Array.from({length:count},(_,i)=>i+1))
                    || own.some(row => row.health !== 20 || row.absorption !== 8 || row.todo < row.count * 1200 - 100 || row.todo > row.count * 1200
                        || row.strength !== row.todo || row.regen !== row.todo || row.elapsed < 250)) throw new Error('Wrong earned reward values/timing');
            }
            const installs = names.map((name,index) => {
                const role = index ? 'AuditGuest' : 'AuditHost', path = `${network}/${name}.log`, text = readFileSync(path,'utf8');
                const mod = `${network}/${name}/mods/${basename(artifact.path)}`, library = `${network}/${name}/mods/${pal.filename}`;
                const configPath = `${network}/${name}/config/coopmoves.json`, config = json(configPath);
                const flashConfigPath = `${network}/${name}/config/coopmoves_blackflash_config.json`, flashConfig = json(flashConfigPath);
                if (config.dapChargeWindowMs !== 250 || config.dapReleaseWindowMs !== 500 || config.dapPerfectWindowMs !== 85 || !config.enableDapCombo
                    || flashConfig.blackFlashChance !== 1 || flashConfig.blackFlashZoneChance !== .5) throw new Error('Unexpected Black Flash timing/selection configuration');
                const phases = [...host.matchAll(new RegExp(`\\[Black Flash Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match=>Number(match[1]));
                const line = phase => host.split('\n').find(value => value.includes(`Verified phase ${phase} on ${role}:`));
                if (JSON.stringify(phases) !== '[-2,-1,1,2]' || phases.some(phase => Number(line(phase).match(/observedTicks=(\d+)/)?.[1] ?? 0) < 4)
                    || !line(1).includes('firstPerson=true')
                    || !line(2).includes('frozen=false, pal=[, ], firstPerson=false') || !line(2).includes('health=20.0, absorption=8.0, rewarded=true')
                    || !line(2).includes('inputChecked=true') || !line(2).includes('ground=true') || !line(2).includes('silenced=false, redapCloseAt=-1')) throw new Error('Missing paired Black Flash recovery');
                const bursts = records(text,'Burst'), windows = records(text,'Window'), sends = records(text,'Input send'), presses = records(text,'Bound redap');
                if (JSON.stringify(bursts.map(row=>row.kind)) !== JSON.stringify(expectedKinds) || windows.length !== (timeout ? 1 : 3)
                    || JSON.stringify(windows.map(row=>row.windowMs)) !== JSON.stringify(timeout ? [600] : [600,500,400]) || windows.some(row=>row.opensInMs !== 130)
                    || presses.length !== (timeout ? 0 : 3) || sends.filter(row=>row.type === 'testcoop:black_flash_redap_press').length !== presses.length
                    || sends.filter(row=>row.type === 'cooptest:charged_dap_start').length !== 1 || sends.filter(row=>row.type === 'cooptest:charged_dap_release').length !== 1)
                    throw new Error('Missing actual Black Flash input/bursts/windows');
                if (hash(mod,'sha512') !== sha512 || hash(library,'sha512') !== pal.sha512 || !text.includes('[Packaged Audit] Origins verified')
                    || !text.includes(`[Black Flash Input] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!/.test(text)) throw new Error('Wrong Black Flash install/runtime');
                return { mod: retain(mod), pal: retain(library), config: retain(configPath), flashConfig: retain(flashConfigPath), log: retain(path), bursts, windows, sends, presses };
            });
            const statsPath = `${network}/${names[0]}/config/coopmoves_blackflash.json`, stats = json(statsPath);
            if (Object.keys(pass[0].stats ?? {}).length !== 2 || !['AuditHost','AuditGuest'].every(name=>Object.values(pass[0].stats).some(row=>row.name === name))
                || Object.entries(pass[0].stats).some(([id,row])=>stats[id]?.name !== row.name || stats[id]?.daps !== row.daps || row.daps < count)) throw new Error('Earned Black Flash stats were not written exactly');
            workflows[mode] = { result: retain(resultPath), pass:pass[0], entry, rewards, installs, stats:retain(statsPath) };
        }
        matrix[key] = { artifact, sha512, changedProductionEntries:changed, workflows,
            serverEvidence: { inheritedFrom:previous.serverResult, profiles:previous.profiles, scope:'425-case/178-codec/disabled/eight-QTE profiles from the preceding Mahito checkpoint; server logic and all other production entries are unchanged. Not relabelled as a fresh headless run.' } };
    }
    writeFileSync('dist/3.1.1-port.2/black-flash-core-matrix.json', JSON.stringify({ checkedAt:new Date().toISOString(), matrix,
        precedingCheckpoint:retain(parentPath), negative:retain(negativePath), source:sources.map(retain),
        inactiveSoloScope:'Both retained official variants and this port contain unused testSolo/testPair/testRoll/executeSolo helpers, but no registered /testblackflash or caller from active gameplay. They are not promised as a separate active solo feature. The operator /blackflashdap always-on route is registered but is not exercised by this earned-chain fixture.',
        scope:'Native paired G charge/release with unchanged default dap timing; test configuration selects the normal random perfect-dap Black Flash roll at chance1, never alwaysOn/debug execution. Three actual client re-dap presses complete all four links; unanswered first window separately times out. Both clients observe ordered bursts/windows, paired PAL and frozen input samples per link, then natural animation/first-person/freeze/silence/landing/input recovery. Real grants heal prepared12-health Survival actors to20, add8 absorption, and stack Todo/Strength/Regeneration; exact native stat deltas and written files are retained. Only the local Black Flash expiry branch adds first-person cleanup. No action clocks/reward/stats seeds, no production chance/timing changes. Prepared terrain/loadout/food and bound-key raw-poll shims are fixtures, not physical keyboard, acoustic/pixel certification, earned Todo slide/kick, full leaderboard UI/reload/reconnect, solo debug flows, lifecycle/overlap or the whole-mod goal.'
    },null,2)+'\n');
    console.log(`Collected ${Object.keys(matrix).length} Black Flash targets`);
}
