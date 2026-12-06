import { readFileSync, writeFileSync, copyFileSync, existsSync, mkdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename, extname } from 'node:path';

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
    if (value.storedPath && value.sha256 && hash(value.storedPath) !== value.sha256) throw new Error('Changed retained evidence');
    for (const item of Object.values(value)) checkRetained(item);
}
const negativePath = 'dist/3.1.1-port.1/huddle-yaw-red.json', negative = json(negativePath);
checkRetained(negative);
if (!negative.expectedFailure || !negative.serverGlidesFinished) throw new Error('Missing native yaw negative');
const pins = json('audit/pal-distributions.json').releases, matrix = {};
for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', base = native ? 'build' : 'build/fabric/26.2';
    const network = `${base}/packaged-audit`, resultPath = `${network}/HuddleYawFixed-result.json`, result = json(resultPath);
    const artifactPath = `${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.2+mc26.2.jar`;
    const sha512 = hash(artifactPath, 'sha512');
    if (result.minecraft !== '26.2' || result.loader !== loader || result.artifactSha512 !== sha512
        || result.palSha512 !== pins['26.2'].sha512 || result.cancellation !== 'none' || result.clients !== 3
        || JSON.stringify(result.phases) !== '[1,2,3,4,5,6,7]' || !result.nativeBoundGCharge
        || !result.domainShiftHoldTapBreakInput || result.clocksSeeded || result.membershipsSeeded
        || result.trace || !result.capture || !result.yawAligned) throw new Error(`Wrong native yaw result: ${loader}`);
    const names = native ? ['HuddleYawFixedHost', 'HuddleYawFixedGuest', 'HuddleYawFixedThird']
        : ['HuddleYawFixed-host', 'HuddleYawFixed-guest', 'HuddleYawFixed-third'];
    const hostText = readFileSync(`${network}/${names[0]}.log`, 'utf8');
    for (const role of ['AuditHost', 'AuditGuest', 'AuditThird']) {
        const phases = [...hostText.matchAll(new RegExp(`\\[Huddle Group\\] Verified phase (\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
        if (JSON.stringify(phases) !== '[1,2,3,4,5,6,7]') throw new Error(`Missing ordered acknowledgements: ${loader}/${role}`);
        for (const phase of [3, 4]) {
            const line = hostText.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`));
            if (!line?.includes('yawError=0.0, yawFailure=false')) throw new Error(`Camera did not align: ${loader}/${role}`);
        }
    }
    for (const marker of ['All three cameras aligned after native glides; active nonfinite and post-end stale yaw packets rejected',
        'Actual group break accepted', 'Only final participants received two XP levels; no huddle effect timers remain'])
        if (!hostText.includes(marker)) throw new Error(`Missing ${marker}: ${loader}`);
    const installations = names.map(name => {
        const directory = `${network}/${name}`, log = `${network}/${name}.log`, text = readFileSync(log, 'utf8');
        if (!text.includes('[Packaged Audit] Origins verified') || !text.includes('[Huddle Group] COMPLETE on ')
            || !text.includes('[Huddle Group] Captured three-player HUD') || /#@!@# Game crashed!|Encountered an unexpected exception/.test(text))
            throw new Error(`Native client failed: ${loader}/${name}`);
        const mod = `${directory}/mods/${basename(artifactPath)}`, pal = `${directory}/mods/${pins['26.2'].filename}`;
        if (hash(mod, 'sha512') !== sha512 || hash(pal, 'sha512') !== pins['26.2'].sha512) throw new Error('Wrong installation');
        return { log: retain(log), mod: retain(mod), pal: retain(pal), hud: retain(`${directory}/screenshots/huddle_group_qte.png`) };
    });
    const serverPath = native ? `${network}/server-result.json` : `${base}/packaged-server-audit/result.json`, server = json(serverPath);
    if (server.artifactSha512 !== sha512 || server.codecRoundTrips !== 176 || (server.requiredTests ?? server.enabledRequiredTests) !== 328
        || server.disabledGates !== 15 || server.disabledRequiredTests !== 1 || server.qteIndependentRequiredTests !== 8)
        throw new Error(`Server profile does not match yaw artifact: ${loader}`);
    matrix[`${loader}-26.2`] = { artifact: retain(artifactPath), sha512, result: retain(resultPath), installations,
        installedServerRunnerResult: retain(serverPath) };
}
mkdirSync('dist/3.1.1-port.2', { recursive: true });
const sources = ['src/main/java/com/cooptest/HuddleHandler.java', 'src/main/java/com/cooptest/client/HuddleClientHandler.java',
    'src/main/java/com/cooptest/platform/PlatformNeoForge.java', 'src/gameTest/java/com/cooptest/gametest/HuddleGroupAudit.java',
    'src/verification/java/com/cooptest/verification/ReleaseHarness.java', 'scripts/verify-packaged.gradle',
    'scripts/verify-fabric-packaged.gradle', 'scripts/collect-huddle-yaw-progress.mjs', 'gradle.properties'];
writeFileSync('dist/3.1.1-port.2/huddle-yaw-progress.json', JSON.stringify({ checked: new Date().toISOString(),
    scope: 'Both 26.2 loaders: three native cameras, actual group break/rewards and settled recovery; not six-target parity',
    negative: retain(negativePath), versionBoundaryNegative: retain('dist/3.1.1-port.2/release-version-boundary.json'),
    matrix, sourcesAtCollection: sources.map(retain), candidatePublished: false, fullGameplayParityCertified: false,
    limitations: ['Shift, hold-open, taps and break use domain packets, not physical keyboard events.',
        'Server counts are retained runner results; this collector does not independently parse server XML.',
        'Only 26.2 is checked here. No new full 132-phase or lifecycle run is claimed.',
        'Founder death/disconnect and intragroup damage parity remain separate outstanding work.',
        'Local evidence only; raw logs and reports are not approved for publication.'] }, null, 2) + '\n');
console.log('Retained both 26.2 native yaw controls, exact installations and server runner results; full parity remains open');
