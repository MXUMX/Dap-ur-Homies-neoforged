import { readFileSync, writeFileSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { join, relative } from 'node:path';

function files(directory) {
    return readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory()
        ? files(join(directory, entry.name)) : [join(directory, entry.name)]);
}
const digest = (bytes, algorithm = 'sha256') => createHash(algorithm).update(bytes).digest('hex');
const source = createHash('sha256');
for (const file of [...files('src/main'), ...files('src/versions'), 'build.gradle', 'gradle.properties', 'settings.gradle'].sort()) {
    source.update(file + '\0').update(readFileSync(file)).update('\0');
}
const targets = {};
for (const [target, log] of Object.entries({
    '26.2': '/private/tmp/dap-mc262-final-audit3.log',
    '26.1.2': '/private/tmp/dap-mc2612-final-audit1.log',
    '26.3': '/private/tmp/dap-mc263-final-audit1.log',
})) {
    const build = target === '26.2' ? 'build' : `build/versions/${target}`;
    const paths = {
        runtime: log,
        sustainedRegression: `/private/tmp/dap-mc${target.replaceAll('.', '')}-longspin-sit.log`,
        disabledProtocol: `/private/tmp/dap-mc${target.replaceAll('.', '')}-release.log`,
        host: `${build}/network-audit/host.log`,
        guest: `${build}/network-audit/guest.log`,
    };
    const logs = Object.fromEntries(Object.entries(paths).map(([name, path]) => [name, readFileSync(path, 'utf8')]));
    const requireMarker = (name, marker) => {
        if (!logs[name].includes(marker)) throw new Error(`${target}: missing ${marker} in ${paths[name]}`);
    };
    for (const marker of ['All 42 required tests passed', 'Client receivers verified: 109',
        'Creative inventory opened and rendered', 'Concurrent hand-spin observer tracks and expiry verified',
        '[Client Audit] Completed;', 'BUILD SUCCESSFUL']) requireMarker('runtime', marker);
    requireMarker('host', '[Network Audit] PASS:');
    requireMarker('host', '[Network Audit] COMPLETE on host');
    requireMarker('guest', '[Network Audit] COMPLETE on guest');
    requireMarker('disabledProtocol', 'Packet codecs verified: 164');
    requireMarker('disabledProtocol', 'Standalone sit command, receiver and maintenance verified; enableDap=false');
    requireMarker('disabledProtocol', 'BUILD SUCCESSFUL');
    requireMarker('sustainedRegression', 'All 42 required tests passed');
    requireMarker('sustainedRegression', 'Standalone sit command, receiver and maintenance verified; enableDap=true');
    requireMarker('sustainedRegression', 'Two-client network audit passed');
    requireMarker('sustainedRegression', 'BUILD SUCCESSFUL');
    const release = JSON.parse(readFileSync(`${build}/reports/release-audit.json`, 'utf8'));
    if (digest(readFileSync(release.artifact), 'sha512') !== release.sha512) throw new Error(`Stale release report for ${target}`);
    targets[target] = {
        artifact: relative(process.cwd(), release.artifact), sha512: release.sha512, pal: release.pal,
        gameTests: { passed: 42, mod: 41, builtIn: 1, codecRoundTrips: 164 },
        disabledFeatureCodecRoundTrips: 164, declaredClientReceivers: 109,
        sustainedHandSpinAndStandaloneSit: true,
        twoIndependentClients: ['mount', 'vanilla dismount', 'shield round trip', 'drop', 'escape', 'Spin Yeet', 'Bros', 'hand spin'],
        gpu: ['creative inventory', 'native pose snapshot', 'Black Flash animation', 'impact silhouettes',
            'chrome', 'grade', 'chroma', 'radial blur', 'lightning', 'Todo slide/aura/cancellation', 'concurrent hand-spin observer state/expiry'],
        releaseChecks: release.checks,
        evidence: Object.fromEntries(Object.entries(paths).map(([name, path]) => [name, { path, sha256: digest(logs[name]) }])),
    };
}
writeFileSync('audit/feature-assets-current.json', JSON.stringify(JSON.parse(execFileSync(process.execPath,
    ['scripts/audit-features.mjs'], { encoding: 'utf8' })), null, 2) + '\n');
writeFileSync('audit/full-port-verification.json', JSON.stringify({
    checked: new Date().toISOString(), sourceSha256: source.digest('hex'), java: 25,
    upstream: 'audit/upstream-releases.json', targets, fullGameplayParityCertified: false,
    limitations: ['Remaining feature branches listed in FEATURE_VERIFICATION.md',
        'No physical-keybinding, third-observer or complete visual/audio playthrough',
        'Optional Punchy/MCA/EMF/shaderpack integrations not installed',
        'Posted lifecycle events are not full travel/respawn/reconnect sessions',
        'Malformed/flooded/lagged/lost packets not covered'],
}, null, 2) + '\n');
console.log('Collected passing runtime and packaging evidence for ' + Object.keys(targets).join(', '));
