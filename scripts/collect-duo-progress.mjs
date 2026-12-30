import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename, extname } from 'node:path';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw Error('Changed Duo evidence');
    return { path, storedPath, sha256 };
}
function retained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && hash(value.storedPath) !== value.sha256) throw Error('Changed preceding evidence');
    for (const child of Object.values(value)) retained(child);
}
const records = (text, label) => [...text.matchAll(new RegExp(`\\[Duo Input\\] ${label}: (\\{[^\\n]+\\})`, 'g'))].map(m => JSON.parse(m[1]));
const parentPath = 'dist/3.1.1-port.2/legendary-core-matrix.json', parent = json(parentPath);
retained(parent);
const prefencePath = 'dist/3.1.1-port.2/duo-prefence-pass-matrix.json';
if (process.argv.includes('--prefence') && existsSync(prefencePath)) throw Error('Initial passing fixture is already frozen');
const prefence = process.argv.includes('--prefence') ? null : json(prefencePath);
if (prefence) retained(prefence);
const sourcePaths = [
    'src/gameTest/java/com/cooptest/gametest/DuoPoseInputAudit.java',
    'src/gameTest/java/com/cooptest/gametest/mixin/AuditDuoPoseMixin.java',
    'src/gameTest/java/com/cooptest/gametest/mixin/AuditDuoDapReleaseMixin.java',
    'src/gameTest/java/com/cooptest/gametest/mixin/AuditDapInputMixin.java',
    'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireInputSendMixin.java',
    'src/gameTest/resources/coopmoves.tests.storage.mixins.json',
    'src/gameTest/java/com/cooptest/gametest/NeoForgeGameTestBootstrap.java',
    'fabric/src/gametest/java/com/cooptest/fabric/test/FabricNetworkVerification.java',
    'src/main/java/com/cooptest/DuoPoseHandler.java',
    'src/main/java/com/cooptest/client/HuddleClientHandler.java',
    'src/main/java/com/cooptest/bully/BullyDapHandler.java',
    ...['fabric12111', 'neoforge1211'].map(v => `.audit-cache/upstream/${v}-cfr-0.152/com/cooptest/bully/BullyDapHandler.java`),
    ...['fabric12111', 'neoforge1211'].map(v => `.audit-cache/upstream/${v}-cfr-0.152/com/cooptest/DuoPoseHandler.java`),
    'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-duo-progress.mjs'
];
const matrix = {};
if (process.argv.includes('--negative')) {
    const label = process.argv[process.argv.indexOf('--negative') + 1];
    const key = process.argv.includes('--key') ? process.argv[process.argv.indexOf('--key') + 1] : 'neoforge-26.3';
    const match = /^(neoforge|fabric)-(26\.1\.2|26\.2|26\.3)$/.exec(key ?? '');
    if (!match || !/^[a-z0-9-]{1,60}$/.test(label ?? '')) throw Error('Invalid Duo negative');
    const [,loader,target] = match, nf = loader === 'neoforge';
    const mode = process.argv.includes('--mode') ? process.argv[process.argv.indexOf('--mode') + 1] : 'simultaneous';
    if (!['simultaneous', 'one-sided'].includes(mode)) throw Error('Invalid Duo negative mode');
    const build = nf ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
    const base = `${build}/packaged-audit`, scene = mode === 'simultaneous' ? 'Duo-core' : 'Duo-one-sided';
    const names = nf ? [`${scene}Host`, `${scene}Guest`] : [`${scene}-host`, `${scene}-guest`];
    const path = `dist/3.1.1-port.2/duo-${label}-negative.json`, logs = names.map(name => `${base}/${name}.log`), host = readFileSync(logs[0], 'utf8');
    if (existsSync(path) || existsSync(`${base}/${scene}-result.json`) || host.includes('[Duo Input] PASS:')
        || host.includes('[Duo Input] Earned window:') || !host.includes('[Duo Input] Verified phase 2 on')) throw Error('Not a native pre-Duo entry miss');
    const artifact = retain(`${base}/${names[0]}/mods/coopmod${nf ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`);
    if (artifact.sha256 !== parent.matrix[key].artifact.sha256) throw Error('Wrong Duo negative artifact');
    const receipt = records(host, 'Release observations')[0]?.events;
    const releaseDelayMs = receipt?.length === 4 ? receipt[2].at - receipt[1].releaseTimes[receipt[0].uuid] : null;
    const releaseWindowMs = json(`${base}/${names[0]}/config/coopmoves.json`).dapReleaseWindowMs;
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), key, mode, artifact,
        logs: logs.map(retain), config: retain(`${base}/${names[0]}/config/coopmoves.json`), source: sourcePaths.map(retain),
        releaseDelayMs, releaseWindowMs,
        scope: releaseDelayMs !== null && releaseDelayMs > releaseWindowMs
            ? 'Native receipt trace proves the second release arrives beyond the original pairing deadline; native charge/pending maps correctly clear without entering Duo. This is a late-input fixture failure, not a Duo defect or reason to widen gameplay timing. It does not directly explain earlier untraced misses.'
            : /pal=\[perfect_dap_hitp[12], perfect_dap_hitp[12]\]/.test(host)
            ? 'Native run never earns a Duo window: phase2 PAL selects facing-perfect rather than the intended clean tier. No server release receipt trace was retained; cause remains unclassified, not a claimed production fix.'
            : 'Both clients send their native G releases but the run never forms a dap pair or earns a Duo window. Only the first release fence is observed; no complete native receipt trace was retained. Cause remains unclassified; no Duo session/release defect or production fix is established.'
    }, null, 2) + '\n');
    console.log('Retained native Duo entry miss');
    process.exit(0);
}
for (const target of process.argv.includes('--prefence') ? ['26.1.2', '26.2'] : process.argv.includes('--all') ? ['26.1.2', '26.2', '26.3'] : ['26.2']) {
    for (const loader of !process.argv.includes('--prefence') && process.argv.includes('--all') ? ['neoforge', 'fabric'] : ['neoforge']) {
        const nf = loader === 'neoforge', key = `${loader}-${target}`;
        const build = nf ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
        const base = `${build}/packaged-audit`, pal = json('audit/pal-distributions.json').releases[target];
        const artifact = retain(`${build}/libs/coopmod${nf ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`);
        if (artifact.sha256 !== parent.matrix[key].artifact.sha256) throw Error(`Duo unexpectedly changes production JAR: ${key}`);
        const sha512 = hash(artifact.storedPath, 'sha512'), workflows = {};
        for (const mode of ['simultaneous', 'one-sided']) {
            const label = mode === 'simultaneous' ? 'Duo-core' : 'Duo-one-sided';
            const names = nf ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
            const resultPath = `${base}/${label}-result.json`, result = json(resultPath);
            if (result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512 || result.minecraft !== target || result.loader !== loader
                || result.clients !== 2 || result.releaseMode !== mode || !result.survival || !result.nativeG || !result.nativeF || !result.earnedWindow
                || result.clocksSeeded !== false || result.poseStateSeeded !== false || result.motionSeeded !== false
                || JSON.stringify(result.phases) !== '[1,2,3,4,5,6,7]') throw Error(`Wrong Duo producer: ${key}/${mode}`);
            const host = readFileSync(`${base}/${names[0]}.log`, 'utf8');
            const one = label => { const found = records(host, label); if (found.length !== 1) throw Error(`Wrong Duo ${label} count`); return found[0]; };
            const start = one('Start'), end = one('End'), pass = one('PASS');
            if (result.serverReleaseFence) {
                const pair = one('Native pair'), fence = one('Release fence');
                if (pair.chargeA < .99 || pair.chargeB < .99 || pair.fireA >= .9 || pair.fireB >= .9 || pair.deltaMs <= pair.perfectMs || pair.deltaMs > 200 || fence.nativeHostReleaseAgeMs < 0) throw Error('Wrong native fenced input');
            } else if (prefence && prefence.matrix[key]?.workflows[mode]?.result.sha256 !== hash(resultPath)) {
                throw Error('Initial passing workflow changed after fixture adjustment');
            }
            if (result.serverReceiptTrace) {
                const events = one('Release observations').events;
                if (events.length !== 4 || JSON.stringify(events.map(e => e.stage)) !== '["before","after","before","after"]'
                    || JSON.stringify(events.map(e => e.player)) !== '["AuditHost","AuditHost","AuditGuest","AuditGuest"]'
                    || events[0].charge < .99 || events[2].charge < .99 || events[1].waiting[events[0].uuid] !== events[2].uuid
                    || !events[1].releaseTimes[events[0].uuid] || Object.keys(events[3].waiting).length || Object.keys(events[3].releaseTimes).length) throw Error('Wrong native release receipt trace');
            }
            if (records(host, 'Earned window').length !== 1 || start.holdA < 200 || start.holdB < 200 || start.windowAge > 3000
                || end.simultaneous !== (mode === 'simultaneous') || end.releaseMs < 0 || mode === 'one-sided' && end.releaseMs <= 500
                || JSON.stringify(records(host, 'Stage').map(s => s.name)) !== '["ENTRY","IDLE","ENDING"]'
                || records(host, 'Stage')[1].elapsed < 1125 || pass.windows !== 1 || pass.starts !== 1 || pass.ends !== 1
                || pass.endMs < 1625 || pass.hostHealth !== 20 || pass.guestHealth !== 20) throw Error(`Duo normal clocks/release/recovery failed: ${key}/${mode}`);
            const installs = names.map((name, index) => {
                const logPath = `${base}/${name}.log`, text = readFileSync(logPath, 'utf8'), role = index ? 'AuditGuest' : 'AuditHost';
                const observed = [...host.matchAll(new RegExp(`\\[Duo Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(m => Number(m[1]));
                if (JSON.stringify(observed) !== '[-2,-1,1,2,3,4,5,6,7]') throw Error('Missing paired Duo observations');
                const line = phase => host.split('\n').find(l => l.includes(`[Duo Input] Verified phase ${phase} on ${role}:`));
                if (result.stableClientPreflight && (Number(line(1).match(/stableMs=(\d+)/)?.[1] ?? 0) < 1500 || Number(line(1).match(/steadyTicks=(\d+)/)?.[1] ?? 0) < 20)) throw Error('Missing stable-client native input preflight');
                if (observed.some(p => Number(line(p).match(/observedTicks=(\d+)/)?.[1] ?? 0) < 4)
                    || [3,4,5,6].some(p => !line(p).includes('firstPerson=true, duoFrozen=true') || !line(p).includes('inputChecked=true'))
                    || !line(7).includes('pal=[, ], firstPerson=false, duoFrozen=false, health=20.0') || !line(7).includes('inputChecked=true')
                    || observed.some(p => p > 1 && !line(p).includes('starts=1, releases=1'))) throw Error('Missing Duo animation/input recovery');
                const sends = records(text, 'F send');
                if (sends.length !== 2 || sends[0].phase !== 3 || !sends[0].holding || sends[1].holding
                    || sends[1].phase !== (mode === 'one-sided' && index ? 7 : 6)
                    || !text.includes('[Packaged Audit] Origins verified') || !text.includes(`[Duo Input] COMPLETE on ${index ? 'guest' : 'host'}`)
                    || /AssertionError|#@!@# Game crashed!/.test(text)) throw Error('Wrong native Duo runtime');
                const mod = `${base}/${name}/mods/${basename(artifact.path)}`, library = `${base}/${name}/mods/${pal.filename}`, config = `${base}/${name}/config/coopmoves.json`;
                if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512 || !json(config).noGriefMode) throw Error('Wrong Duo install');
                return { mod: retain(mod), pal: retain(library), config: retain(config), log: retain(logPath) };
            });
            workflows[mode] = { result: retain(resultPath), inputFixture: result.serverReleaseFence ? 'server-observed native release fence' : 'initial independent-client release schedule', start, end, pass, installs };
        }
        matrix[key] = { artifact, sha512, productionUnchanged: true, implementation: 'ported', status: 'passed within defined workflow scope',
            upstream: ['DuoPoseHandler.onDapEnded', 'DuoPoseHandler.onFHold', 'DuoPoseHandler.startDuoPose', 'DuoPoseHandler.tickSession', 'DuoPoseHandler.endDuoPose'],
            workflows, serverEvidence: parent.matrix[key].serverEvidence };
    }
}
const controlPaths = readdirSync('dist/3.1.1-port.2').filter(n => /^duo-.*-negative\.json$/.test(n)).map(n => `dist/3.1.1-port.2/${n}`);
for (const path of controlPaths) {
    const control = json(path); retained(control);
    if (control.artifact.sha256 !== parent.matrix[control.key]?.artifact.sha256) throw Error('Wrong Duo negative lineage');
}
writeFileSync(`dist/3.1.1-port.2/${process.argv.includes('--prefence') ? 'duo-prefence-pass' : 'duo-core'}-matrix.json`, JSON.stringify({
    checkedAt: new Date().toISOString(), matrix, precedingCheckpoint: retain(parentPath), controls: controlPaths.map(retain),
    precedingInputFixture: process.argv.includes('--prefence') ? null : retain(prefencePath), source: sourcePaths.map(retain),
    scope: 'Earned default-clock clean-dap window through native G; native F polling/payloads enter Duo Pose after the original 200ms hold. Both clients observe entry, sustained idle, simultaneous or one-sided release, original 1625ms ending, movement lock and healthy supported PAL/first-person/input recovery. Prepared unarmored Survival actors/food/terrain and no-grief are fixtures; raw key polling is programmatic, not OS keyboard or vanilla offhand dispatch. No post-setup position, motion, health, window, pose or action clock is seeded. Production JARs are byte-identical to the preceding legendary checkpoint; headless server evidence is inherited, not rerun. No acoustic/pixel, third-observer, lifecycle or cross-feature certification. Bully starter/tick helpers have no callers and an empty registered tick in both retained official variants; not a missing active port mode. Whole-mod goal remains open.'
}, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} Duo targets with both ordinary release branches`);
