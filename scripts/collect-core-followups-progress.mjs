import { readFileSync, writeFileSync, copyFileSync, existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename, extname } from 'node:path';

const output = 'dist/3.1.1-port.2';
const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error('Changed retained evidence');
    return { path, storedPath, sha256 };
}
function checkRetained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && hash(value.storedPath) !== value.sha256) throw new Error('Changed preceding evidence');
    for (const item of Object.values(value)) checkRetained(item);
}
const parentPath = `${output}/spin-survival-core-matrix.json`, parent = json(parentPath);
if (process.argv.includes('--hug-entry-red')) {
    const path = `${output}/core-hug-entry-negative.json`;
    if (existsSync(path)) throw new Error('Hug-entry negative is already frozen');
    const base = 'build/versions/26.1.2/packaged-audit', host = readFileSync(`${base}/CoreReadyHugHost.log`, 'utf8');
    if (!host.includes('serverHugging=false') || !host.includes('AssertionError: state=GRAB_READY_IDLE')
        || ['AuditHost', 'AuditGuest'].some(role => !host.includes(`Verified phase 1 on ${role}:`)) || host.includes('Verified phase 2 on')) throw new Error('Wrong hug-entry negative');
    const artifact = `${base}/CoreReadyHugHost/mods/coopmod-3.1.1-port.2+mc26.1.2.jar`;
    if (hash(artifact, 'sha512') !== parent.matrix['neoforge-26.1.2'].sha512) throw new Error('Wrong hug-entry archive');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact),
        logs: ['Host', 'Guest'].map(role => retain(`${base}/CoreReadyHug${role}.log`)),
        source: retain('src/gameTest/java/com/cooptest/gametest/ReadyHugInputAudit.java'),
        scope: 'Untraced NeoForge 26.1.2 native entry failure: both R readiness acknowledgements succeed, but Shift does not establish a server/client hug before the phase-2 timeout. Source inspection finds a possible audit R-release/Shift overlap; this first log alone does not attribute the cause.' }, null, 2) + '\n');
    console.log('Retained original hug-entry negative'); process.exit(0);
}
if (process.argv.includes('--hug-preflight-red')) {
    const path = `${output}/core-hug-preflight-negative.json`;
    if (existsSync(path)) throw new Error('Hug preflight negative is already frozen');
    const base = 'build/versions/26.1.2/packaged-audit', guest = readFileSync(`${base}/CoreReadyHugGuest.log`, 'utf8');
    if (!guest.includes('Ready hug movement/tracking mismatch at -4; blocked=true, trackingLosses=0, actors=2, onGround=false')
        || guest.includes('"event":"hold-r"')) throw new Error('Wrong premature preflight assertion diagnostic');
    const artifact = `${base}/CoreReadyHugGuest/mods/coopmod-3.1.1-port.2+mc26.1.2.jar`;
    if (hash(artifact, 'sha512') !== parent.matrix['neoforge-26.1.2'].sha512) throw new Error('Wrong preflight diagnostic archive');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact),
        logs: ['Host', 'Guest'].map(role => retain(`${base}/CoreReadyHug${role}.log`)), source: retain('src/gameTest/java/com/cooptest/gametest/ReadyHugInputAudit.java'),
        scope: 'Terrain marker is present, but client is not grounded and native input is still blocked before any R input. The audit incorrectly asserts movement recovery at this terrain-only fence. The assertion now remains required at the existing ten-grounded-tick preflight and every gameplay phase. Exact native reason for the transient input block is not attributed.' }, null, 2) + '\n');
    console.log('Retained premature hug-preflight movement assertion'); process.exit(0);
}
if (process.argv.includes('--fire-preflight-red')) {
    const path = `${output}/core-fire-preflight-negative.json`;
    if (existsSync(path)) throw new Error('Fire preflight negative is already frozen');
    const base = 'build/versions/26.1.2/packaged-audit', host = readFileSync(`${base}/CoreMovingFireHost.log`, 'utf8');
    const guest = readFileSync(`${base}/CoreMovingFireGuest.log`, 'utf8');
    if (!host.includes('Verified phase -4 on AuditHost:') || host.includes('Verified phase -1 on')
        || !guest.includes('AssertionError: Fire-dap movement lock did not recover with the interaction')) throw new Error('Wrong fire terrain-fence diagnostic');
    const artifact = `${base}/CoreMovingFireGuest/mods/coopmod-3.1.1-port.2+mc26.1.2.jar`;
    if (hash(artifact, 'sha512') !== parent.matrix['neoforge-26.1.2'].sha512) throw new Error('Wrong fire-preflight archive');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact),
        logs: ['Host', 'Guest'].map(role => retain(`${base}/CoreMovingFire${role}.log`)), source: retain('src/gameTest/java/com/cooptest/gametest/FireDapInputAudit.java'),
        scope: 'Fire driver has the same movement assertion at terrain-only phase -4, before either client can advance to grounded preflight/charge. It is now deferred to the existing ten-grounded-tick fence and remains required in every interaction phase; skipped terrain-only checks are labeled movementChecked=false. Exact native cause of the transient input block is not attributed.' }, null, 2) + '\n');
    console.log('Retained premature fire-preflight movement assertion'); process.exit(0);
}
if (process.argv.includes('--hug-timing-red')) {
    const path = `${output}/core-hug-timing-negative.json`;
    if (existsSync(path)) throw new Error('Hug timing negative is already frozen');
    const base = 'build/versions/26.1.2/packaged-audit', label = 'CoreHugLongRRed2';
    const host = readFileSync(`${base}/${label}Host.log`, 'utf8');
    if (!host.includes('serverHugging=false') || host.includes('Verified phase 2 on')) throw new Error('Wrong controlled hug failure');
    const artifact = `${base}/${label}Host/mods/coopmod-3.1.1-port.2+mc26.1.2.jar`;
    if (hash(artifact, 'sha512') !== parent.matrix['neoforge-26.1.2'].sha512) throw new Error('Changed controlled-negative production archive');
    const evidence = ['Host', 'Guest'].map(role => {
        const log = `${base}/${label}${role}.log`, body = readFileSync(log, 'utf8');
        const edges = [...body.matchAll(/\[Ready Hug Input\] Input: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
        const r = edges.find(row => row.event === 'hold-r' && row.phase === 1);
        const shift = edges.find(row => row.event === 'hold-shift' && row.phase === 2);
        const release = edges.find(row => row.event === 'release' && row.phase === 2 && row.shiftDown);
        if (!r || r.releaseAt - r.now < 230 || r.releaseAt - r.now > 240 || !shift?.grabDown || shift.releaseAt <= shift.now
            || !release?.grabDown || release.now - shift.now <= 0 || release.now - shift.now >= 1000) throw new Error('Missing actual R-release/Shift overlap');
        return { role, edges, truncatedShiftMs: release.now - shift.now, log: retain(log) };
    });
    const traceResult = `${base}/CoreHugEntryTrace-result.json`;
    if (json(traceResult).artifactSha512 !== parent.matrix['neoforge-26.1.2'].sha512) throw new Error('Wrong unchanged trace control');
    const control = ['Host', 'Guest'].map(role => {
        const log = `${base}/CoreHugEntryTrace${role}.log`, body = readFileSync(log, 'utf8');
        if (!body.includes(`[Ready Hug Input] COMPLETE on ${role === 'Host' ? 'host' : 'guest'}`) || /AssertionError|#@!@# Game crashed!/.test(body)) throw new Error('Failed normal-R trace control');
        return retain(log);
    });
    const preflight = `${base}/CoreHugLongRRedGuest.log`, preflightBody = readFileSync(preflight, 'utf8');
    if (!preflightBody.includes('Ready hug movement/tracking mismatch at -4') || preflightBody.includes('"event":"hold-r"')) throw new Error('Wrong separate preflight diagnostic');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), evidence,
        unchangedNormalRControl: { result: retain(traceResult), logs: control },
        separatePreflightFailure: { logs: ['Host', 'Guest'].map(role => retain(`${base}/CoreHugLongRRed${role}.log`)), scope: 'First 240ms attempt fails at terrain preflight before any R input; not the timing reproduction and not causally attributed.' },
        source: ['src/gameTest/java/com/cooptest/gametest/ReadyHugInputAudit.java', 'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle'].map(retain),
        scope: 'Independent actual-key-driver reproduction on unchanged production JAR: valid 240ms R press overlaps phase-2 Shift; the scheduled R release clears Shift after only 100-148ms, before the required native one-second hold. Audit-only input sequencing defect; no gameplay clocks or sessions seeded. The original untraced 120ms entry miss remains unattributed.' }, null, 2) + '\n');
    console.log('Retained controlled actual-key hug timing negative and unchanged trace control'); process.exit(0);
}
const firePath = `${output}/fire-moving-progress.json`, hugPath = `${output}/readyhug-input-progress.json`;
const entryNegativePath = `${output}/core-hug-entry-negative.json`, timingNegativePath = `${output}/core-hug-timing-negative.json`;
const preflightNegativePath = `${output}/core-hug-preflight-negative.json`;
const firePreflightNegativePath = `${output}/core-fire-preflight-negative.json`;
for (const report of [parent, json(firePath), json(hugPath), json(entryNegativePath), json(timingNegativePath), json(preflightNegativePath), json(firePreflightNegativePath)]) checkRetained(report);
if (Object.keys(parent.matrix).length !== 6) throw new Error('Missing six-target Survival/server checkpoint');
const matrix = {};
for (const target of ['26.1.2', '26.2', '26.3']) for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', key = `${loader}-${target}`, preceding = parent.matrix[key];
    const base = native ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
    const network = `${base}/packaged-audit`, pal = json('audit/pal-distributions.json').releases[target];
    const artifact = retain(`${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), sha512 = hash(artifact.storedPath, 'sha512');
    if (sha512 !== preceding.sha512 || artifact.sha256 !== preceding.artifact.sha256) throw new Error(`Changed production archive: ${key}`);
    const workflows = {};
    for (const kind of ['fire', 'hug', ...(native && target === '26.1.2' ? ['hug-control'] : [])]) {
        const label = kind === 'fire' ? 'CoreMovingFire' : kind === 'hug-control' ? 'CoreHugLongRFixed' : 'CoreReadyHug';
        const prefix = kind === 'fire' ? 'Fire Dap Input' : 'Ready Hug Input';
        const resultPath = `${network}/${label}-result.json`, result = json(resultPath);
        if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
            || result.clients !== 2 || result.clocksSeeded !== false) throw new Error(`Wrong ${kind} producer: ${key}`);
        if (kind === 'fire' ? JSON.stringify(result.phases) !== '[1,2,3]' || result.realFireEntryApi !== false || !result.actualMovingCharge || !result.rawKeyPollShim || result.rebind || result.trace
            : JSON.stringify(result.phases) !== '[1,2,3,4,5]' || !result.boundReadiness || !result.rawCrouchPollShim || result.sessionsSeeded !== false
                || result.readinessRHoldMs !== (kind === 'hug-control' ? 240 : 120)) throw new Error(`Wrong ${kind} scenario: ${key}`);
        const names = native ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
        const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
        for (const role of ['AuditHost', 'AuditGuest']) {
            const phases = [...host.matchAll(new RegExp(`\\[${prefix}\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
            if (JSON.stringify(phases) !== (kind === 'fire' ? '[-4,-1,-2,1,2,3]' : '[-4,-1,1,2,3,4,5]')) throw new Error(`Missing ordered phases: ${key}/${kind}/${role}`);
            const line = phase => host.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`));
            if (kind !== 'fire' && (!line(-1).includes('ground=true') || !line(-1).includes('movementBlocked=false')
                || Number(line(-1).match(/groundedTicks=(\d+)/)?.[1] ?? 0) < 10)) throw new Error('Hug input checked before actual grounded preflight');
            if (kind === 'fire') {
                if (!line(-1).includes('ground=true') || !line(-1).includes('movementChecked=true')
                    || Number(line(-1).match(/groundedTicks=(\d+)/)?.[1] ?? 0) < 10) throw new Error('Missing grounded fire preflight');
                for (const phase of [1, 2, 3]) for (const marker of ['movementChecked=true', 'trackingLosses=0', 'key=G', 'pal=['])
                    if (!line(phase).includes(marker)) throw new Error(`Missing fire ${marker}: ${key}/${role}/${phase}`);
            } else for (const phase of [2, 3, 4, 5]) {
                const loop = phase === 2 || phase === 3, text = line(phase);
                for (const marker of ['trackingLosses=0', `hugging=${loop}`, `movementBlocked=${loop}`, `firstPerson=${phase !== 5}`])
                    if (!text.includes(marker)) throw new Error(`Missing hug ${marker}: ${key}/${role}/${phase}`);
                if (loop && (!/state=HUGGING2?,/.test(text) || !/pal=\[(hugging, hugging2|hugging2, hugging)\]/.test(text))) throw new Error('Missing paired hug PAL');
                if (phase === 3 && (Number(text.match(/sustainedMs=(\d+)/)?.[1] ?? 0) < 6500 || Number(text.match(/clientWatchdogTicks=(\d+)/)?.[1] ?? 100) >= 100)) throw new Error('Hug did not outlive watchdog');
                if (phase === 4 && !text.includes('state=GRAB_READY_IDLE, pose=GRAB_READY, pal=[grab_ready_idle, grab_ready_idle]')) throw new Error('Hug did not return to ready');
                if (phase === 5 && !text.includes('state=NONE, pose=NONE, pal=[, ]')) throw new Error('Hug did not clear readiness');
            }
        }
        let movingCharge;
        if (kind === 'fire') {
            const charge = host.match(/moving charge built fire=([\d.]+)\/([\d.]+); elapsedMs=(\d+); distance=([\d.]+); no clocks\/velocity seeded/);
            if (!charge || Number(charge[1]) < .9 || Number(charge[2]) < .9 || Number(charge[3]) < 4000 || Number(charge[4]) > 2
                || !host.includes('Both native clients loaded the actual platform before final landing')
                || !host.includes('[Fire Dap Input] PASS: actual moving charge and natural tier-5 release; no direct fire entry API')) throw new Error(`Missing moving-fire completion: ${key}`);
            movingCharge = { firstFire: Number(charge[1]), secondFire: Number(charge[2]), elapsedMs: Number(charge[3]), distance: Number(charge[4]) };
        } else if (!host.includes('[Ready Hug Input] PASS: actual R readiness, bound-Shift hold, sustained native hug')) throw new Error(`Missing hug completion: ${key}`);
        const installs = names.map((name, index) => {
            const modPath = `${network}/${name}/mods/${basename(artifact.path)}`, library = `${network}/${name}/mods/${pal.filename}`, logPath = `${network}/${name}.log`, log = readFileSync(logPath, 'utf8');
            if (hash(modPath, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512 || !log.includes('[Packaged Audit] Origins verified')
                || !log.includes(`[${prefix}] COMPLETE on ${index ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!|Encountered an unexpected exception/.test(log)) throw new Error(`Failed ${kind} install: ${key}/${name}`);
            let inputEdges;
            if (kind !== 'fire') {
                inputEdges = [...log.matchAll(/\[Ready Hug Input\] Input: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
                const release = inputEdges.find(row => row.phase === 1 && row.event === 'release');
                const request = inputEdges.find(row => row.phase === 2 && row.event === 'request');
                const hold = inputEdges.find(row => row.phase === 2 && row.event === 'hold-shift');
                if (!release || !request || !hold || request.now < release.now || request.releaseAt !== 0 || request.grabDown
                    || hold.releaseAt !== 0 || hold.grabDown || !hold.shiftDown || inputEdges.some(row => row.phase === 2 && row.event === 'release')) throw new Error('R release still overlaps native Shift entry');
            }
            return { mod: retain(modPath), pal: retain(library), log: retain(logPath), inputEdges };
        });
        workflows[kind] = { result: retain(resultPath), movingCharge, installs };
    }
    matrix[key] = { artifact, sha512, workflows, unchangedSurvivalAnd381CaseServerEvidence: { serverResult: preceding.serverResult, profiles: preceding.profiles } };
}
writeFileSync(`${output}/core-fire-hug-matrix.json`, JSON.stringify({ checkedAt: new Date().toISOString(), matrix,
    parentSurvivalCheckpoint: retain(parentPath), earlierMovingFireCheckpoint: retain(firePath), earlierHugCheckpoint: retain(hugPath),
    originalHugEntryNegative: retain(entryNegativePath), controlledHugTimingNegative: retain(timingNegativePath),
    prematureHugPreflightNegative: retain(preflightNegativePath),
    prematureFirePreflightNegative: retain(firePreflightNegativePath),
    source: ['src/main/java/com/cooptest/ChargedDapHandler.java', 'src/main/java/com/cooptest/highfive/ReadyHugHandler.java',
        'src/gameTest/java/com/cooptest/gametest/FireDapInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/ReadyHugInputAudit.java',
        'src/gameTest/java/com/cooptest/gametest/FireInputObservations.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditDapInputMixin.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireInputSendMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireTrackingMixin.java',
        'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-core-followups-progress.mjs'].map(retain),
    scope: 'All six unchanged Survival-checkpoint artifacts: actual walking/default-clock G charge, natural tier-5 entry and timed follow-up; default 120ms R pulse/release followed by Shift entry, sustained 6500ms hug/regeneration and Shift/R exit. NF 26.1.2 also completes the same 240ms R-hold control that failed before the audit-only release precondition. Both-client PAL, first-person/movement recovery and no actor tracking loss. Prepared creative arena and programmatic bindings/raw-poll shims; not physical keyboard/audio inspection. No new production changes, charge/session/animation clocks or launch velocities seeded. Original untraced entry and separate preflight failures are retained without causal attribution; the controlled overlap independently proves an audit defect. Mounted fire/Heaven, cancellation/timeout/other-ability/lifecycle and optional integration playthroughs remain separate.' }, null, 2) + '\n');
console.log('Retained all six natural moving-fire and sustained-hug workflows on unchanged 381-case Survival-checkpoint artifacts');
