import { readFileSync, writeFileSync, copyFileSync, existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { basename, extname, join } from 'node:path';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error(`Changed retained file: ${storedPath}`);
    return { path, storedPath, sha256 };
}
function checkRetained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && value.sha256 && hash(value.storedPath) !== value.sha256) throw new Error('Changed preceding evidence');
    for (const item of Object.values(value)) checkRetained(item);
}
const output = 'dist/3.1.1-port.2', negativePath = `${output}/fire-input-red.json`, negative = json(negativePath);
const diagnostic = process.argv.includes('--diagnostic');
const grounded = process.argv.includes('--grounded');
if (diagnostic && grounded) throw new Error('Choose either a diagnostic or a grounded quiet checkpoint');
checkRetained(negative);
if (!negative.expectedFailure) throw new Error('Missing two-client input negative');
const matrix = {}, pins = json('audit/pal-distributions.json').releases;
for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', base = native ? 'build' : 'build/fabric/26.2';
    const artifactPath = `${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.2+mc26.2.jar`;
    const sha512 = hash(artifactPath, 'sha512'), network = `${base}/packaged-audit`;
    const label = grounded ? 'FireGroundedQuiet' : native && diagnostic ? 'FireKeyTrace' : 'FireInputRebound';
    const resultPath = `${network}/${label}-result.json`, result = json(resultPath);
    if (result.minecraft !== '26.2' || result.loader !== loader || result.artifactSha512 !== sha512
        || result.palSha512 !== pins['26.2'].sha512 || result.clients !== 2 || !result.rebind
        || !result.rawKeyPollShim || !result.realFireEntryApi || result.clocksSeeded || Boolean(result.trace) !== (native && diagnostic)
        || JSON.stringify(result.phases) !== '[1,2,3]') throw new Error(`Incorrect native fire input result: ${loader}`);
    const names = native ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
    const hostText = readFileSync(`${network}/${names[0]}.log`, 'utf8');
    for (const role of ['AuditHost', 'AuditGuest']) {
        const phases = [...hostText.matchAll(new RegExp(`\\[Fire Dap Input\\] Verified phase (\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
        if (JSON.stringify(phases) !== '[1,2,3]') throw new Error(`Missing ordered phases: ${loader}/${role}`);
        if (grounded) {
            const ready = hostText.split('\n').find(line => line.includes(`Verified phase -1 on ${role}:`));
            const stable = Number(ready?.match(/groundedTicks=(\d+)/)?.[1] ?? 0);
            if (!hostText.includes(`Verified phase -4 on ${role}:`) || !ready?.includes('ground=true') || stable < 10)
                throw new Error(`Missing native terrain/landing preflight: ${loader}/${role}`);
        }
        for (let phase = 1; phase <= 3; phase++) {
            const line = hostText.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`));
            if (!line?.includes('movementChecked=true') || !line.includes('key=K') || !line.includes('pal=['))
                throw new Error(`Missing bound-key/animation/movement proof: ${loader}/${role}/${phase}`);
            if (grounded && !line.includes('trackingLosses=0')) throw new Error(`Actor tracking lost: ${loader}/${role}/${phase}`);
        }
    }
    if (!hostText.includes('[Fire Dap Input] PASS: real fire-dap entry, default-clock bound follow-up, combo transition and both-client recovery'))
        throw new Error(`Missing server transition/recovery: ${loader}`);
    if (grounded && !hostText.includes('Both native clients loaded the actual platform before final landing'))
        throw new Error(`Terrain preflight did not precede entry: ${loader}`);
    const installations = names.map((name, index) => {
        const directory = `${network}/${name}`, path = `${network}/${name}.log`, text = readFileSync(path, 'utf8');
        if (!text.includes('[Packaged Audit] Origins verified') || !text.includes(`[Fire Dap Input] COMPLETE on ${index ? 'guest' : 'host'}`)
            || !text.includes('Pulsed current bound dap input') || /#@!@# Game crashed!|Encountered an unexpected exception/.test(text))
            throw new Error(`Client failed: ${loader}/${name}`);
        const mod = `${directory}/mods/${basename(artifactPath)}`, pal = `${directory}/mods/${pins['26.2'].filename}`;
        if (hash(mod, 'sha512') !== sha512 || hash(pal, 'sha512') !== pins['26.2'].sha512) throw new Error(`Wrong installation: ${directory}`);
        return { mod: retain(mod), pal: retain(pal), log: retain(path) };
    });
    matrix[`${loader}-26.2`] = { artifact: retain(artifactPath), sha512, result: retain(resultPath), installations };
}
const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
const java = process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin/java') : 'java';
const entries = path => JSON.parse(execFileSync(java, ['--class-path', classpath, 'scripts/InspectAuditJar.java', path],
    { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
const before = entries(negative.artifact.storedPath), after = entries(matrix['neoforge-26.2'].artifact.storedPath);
const changedEntries = [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
if (JSON.stringify(changedEntries) !== '["com/cooptest/TestCoopClient.class"]') throw new Error(`Unrelated fire fix: ${changedEntries}`);
const sources = ['src/main/java/com/cooptest/TestCoopClient.java', 'src/main/java/com/cooptest/client/FireComboClientHandler.java',
    'src/gameTest/java/com/cooptest/gametest/FireDapInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditDapInputMixin.java',
    'src/gameTest/java/com/cooptest/gametest/FireInputObservations.java',
    'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireInputSendMixin.java',
    'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireInputServerMixin.java',
    'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireTrackingMixin.java',
    'src/gameTest/resources/coopmoves.tests.storage.mixins.json', 'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle',
    'scripts/collect-fire-input-progress.mjs'];
writeFileSync(`${output}/fire-input${diagnostic ? '-diagnostic' : grounded ? '-grounded' : ''}-progress.json`, JSON.stringify({ checked: new Date().toISOString(),
    scope: 'Both 26.2 loaders: real fire-dap API entry, rebound follow-up key, actual PAL role tracks, first-person/movement recovery',
    negative: retain(negativePath), changedNeoForgeEntriesSinceNegative: changedEntries, matrix, sourcesAtCollection: sources.map(retain),
    diagnostic, grounded, candidatePublished: false, fullGameplayParityCertified: false,
    additionalDiagnostics: ['fire-animation-initial-red.json', 'fire-animation-trace-red.json', 'fire-input-rebound-red.json',
        'fire-input-quiet-records-red.json', 'fire-tracking-control.json', 'fire-ground-preflight-audit-error.json']
        .map(path => `${output}/${path}`).filter(existsSync).map(retain),
    limitations: ['Fire-dap entry uses the production API, not the complete moving-charge/tier-selection workflow.',
        'Follow-up polls use an opt-in test-only raw keyboard shim. No physical keyboard events or acoustic output are certified.',
        'Default follow-up and animation clocks are unchanged; only the dap binding is changed to K for this control.',
        'A native preflight now waits for both players to be visible nearby. Earlier initial-PAL negatives lacked this precondition.',
        'Silent records in a retained quiet failure show both presses accepted and local combo clips playing, but remote actors untracked/readded without replay.',
        'The tracking control observes a client falling below the platform while the server stays at Y=81. Grounded controls require terrain readiness and a fresh stable landing.',
        'This corrects the fixture preconditions; it does not certify arbitrary mid-animation untracking/retracking or add a general animation replay protocol.',
        ...(diagnostic ? ['NeoForge evidence here is a passing trace control, not a quiet current control.'] : []),
        'This is two 26.2 targets, not the remaining four target runs, a new full 132-phase matrix or every fire interruption path.',
        'Raw logs and reports remain local; publication has not been approved.'] }, null, 2) + '\n');
console.log('Retained both 26.2 fire-input controls; only the client initializer changed against the negative producer');
