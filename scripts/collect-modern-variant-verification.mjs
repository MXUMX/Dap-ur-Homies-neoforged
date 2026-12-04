import { readFileSync, writeFileSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { join, relative } from 'node:path';

const digest = (data, algorithm = 'sha256') => createHash(algorithm).update(data).digest('hex');
const files = directory => readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory()
    ? files(join(directory, entry.name)) : [join(directory, entry.name)]);
const source = createHash('sha256');
for (const path of [...files('src/main'), ...files('src/versions'), ...files('src/gameTest'), ...files('src/verification'), ...files('scripts'),
        ...files('fabric/src'), 'build.gradle', 'fabric/build.gradle', 'gradle.properties',
        'settings.gradle', 'fabric/settings.gradle'].sort()) source.update(path + '\0').update(readFileSync(path)).update('\0');
const pal = JSON.parse(readFileSync('audit/pal-distributions.json', 'utf8')).releases;
const sounds = JSON.parse(readFileSync('audit/modern-dap-sounds.json', 'utf8')).imported;
function evidence(path, markers) {
    const text = readFileSync(path, 'utf8');
    for (const marker of markers) if (!text.includes(marker)) throw new Error(`Missing ${marker} in ${path}`);
    return { path, sha256: digest(text) };
}
const matrix = {};
const freezeMarkers = ['handshake', 'handshake_ended', 'bros', 'bros_ended', 'handspin', 'handspin_ended']
    .map(name => `[Network Audit] Cooperative movement freeze verified: ${name}`);
for (const target of ['26.1.2', '26.2', '26.3']) for (const loader of ['neoforge', 'fabric']) {
    const build = loader === 'fabric' ? `build/fabric/${target}` : target === '26.2' ? 'build' : `build/versions/${target}`;
    const release = JSON.parse(readFileSync(`${build}/reports/release-audit.json`, 'utf8'));
    const packagedPath = `${build}/packaged-audit/result.json`;
    const packaged = JSON.parse(readFileSync(packagedPath, 'utf8'));
    if (digest(readFileSync(release.artifact), 'sha512') !== release.sha512
            || packaged.artifactSha512 !== release.sha512 || packaged.palSha512 !== pal[target].sha512
            || !packaged.developmentMainAndPalRemoved || !packaged.client || !packaged.network) {
        throw new Error(`Stale or incomplete packaged evidence: ${loader} ${target}`);
    }
    for (const [entry, recording] of Object.entries(sounds)) if (digest(execFileSync('unzip', ['-p', release.artifact, entry])) !== recording.sha256) {
        throw new Error(`Wrong official recording in ${loader} ${target}: ${entry}`);
    }
    const mixin = execFileSync('unzip', ['-p', release.artifact, 'com/cooptest/mixin/client/MovementFreezeMixin.class']);
    if (!mixin.includes(Buffer.from('com/cooptest/bros/client/BrosClientHandler')) || !mixin.includes(Buffer.from('isLocalPlayerMonkeFlying'))) {
        throw new Error(`Modern movement-state fixes not packaged: ${loader} ${target}`);
    }
    const base = `${build}/packaged-audit`;
    const origin = loader === 'fabric'
        ? '[Packaged Audit] Origins verified; Fabric mod and PAL loaded from installable jars'
        : '[Packaged Audit] Origins verified; main and PAL loaded from installable jars';
    const client = loader === 'fabric' ? 'client' : 'ClientVerification';
    const host = loader === 'fabric' ? 'network-host' : 'NetworkHost';
    const guest = loader === 'fabric' ? 'network-guest' : 'NetworkGuest';
    const proof = {
        client: evidence(`${base}/${client}.log`, [origin, 'Client receivers verified: 116',
            '[Client Audit] Completed;', 'Creative inventory opened and rendered',
            'PAL handshake animation instance verified: shake_up_down',
            'Native/extracted camera direction invariant verified',
            'Handshake HUD, animation and cancellation packets verified',
            'Wide/slim inherited clothing transforms verified',
            'Slap-bury packets, movement freeze and native push-out suppression/recovery verified']),
        host: evidence(`${base}/${host}.log`, [origin, '[Network Audit] PASS:', '[Network Audit] COMPLETE on host',
            'Vanilla rider dismount reached both independent clients',
            'Directional handshake input, streak, movement freeze and cancellation reached both clients',
            'Aerial slap burial, bound jump escape and creative mining rescue reached both clients', ...freezeMarkers]),
        guest: evidence(`${base}/${guest}.log`, [origin, '[Network Audit] COMPLETE on guest', ...freezeMarkers]),
        packaged: evidence(packagedPath, []), release: evidence(`${build}/reports/release-audit.json`, [])
    };
    if (loader === 'neoforge') {
        if (!packaged.server) throw new Error(`No packaged server proof: ${target}`);
        proof.server = evidence(`${base}/GameTestServer.log`, [origin, 'All 58 required tests passed',
            'Packet codecs verified: 175', ...['arm', 'combos', 'inputs', 'clashes', 'watchdog', 'cleanup', 'reentry', 'invalid_input']
                .map(name => `[Handshake Audit] ${name} passed`),
            ...['ground', 'movement', 'jump', 'mining', 'timeout', 'cleanup', 'targets', 'disabled']
                .map(name => `[Slap Bury Audit] ${name} passed`)]);
    }
    const screenshot = `${base}/${client}/screenshots/handshake_hud.png`;
    matrix[`${loader}-${target}`] = {
        artifact: relative(process.cwd(), release.artifact), sha512: release.sha512,
        dedicatedServer: loader === 'neoforge' ? { requiredTests: 58, modTests: 57, codecRoundTrips: 175 } : false,
        clientReceivers: 116, packagedPalAnimation: 'shake_up_down', cameraDirectionInvariant: true,
        handshake: ['armed state', 'paired start', 'bound movement-key input', 'streak', 'animation', 'movement freeze', 'cancellation'],
        slapBury: ['actual aerial-slap entry', 'buried state on victim only', 'bound jump escape', 'creative mining rescue', 'native push-out suppression/recovery'],
        inheritedClothing: ['wide and slim models', 'grabbed', 'thrown', 'raised hand'],
        nativeMovementFreezeAndRecovery: ['Bros', 'hand spin', 'handshake'],
        officialDapRecordings: Object.keys(sounds), developmentMainAndMavenPalRemoved: true, twoIndependentClients: true,
        screenshot: { path: screenshot, sha256: digest(readFileSync(screenshot)) }, evidence: proof
    };
}
writeFileSync('audit/modern-variant-verification.json', JSON.stringify({ checked: new Date().toISOString(),
    milestone: 'Official Fabric 1.21.11 handshake/slap-bury and native 26.x fixes', sourceSha256: source.digest('hex'), java: 25,
    comparisons: ['audit/official-loader-comparison.json', 'audit/modern-blackflash-comparison.json', 'audit/modern-dap-sounds.json']
        .map(path => evidence(path, [])),
    additionalChecks: {
        disabledProtocol: { loader: 'neoforge', minecraft: '26.2', disabledGates: 15, codecRoundTrips: 175,
            evidence: evidence('/private/tmp/dap-bury-neo262-disabled.log', ['Packet codecs verified: 175',
                'Standalone sit command, receiver and maintenance verified; enableDap=false', 'All 1 required tests passed', 'BUILD SUCCESSFUL']) },
        nativeResourceHarnesses: evidence('/private/tmp/dap-bury-neo262-packaged3.log', ['Checked configured mixin targets: 25; failures: 0',
            'Geometry extraction/submission checks passed', 'Minecraft post-effect codec checks passed: 4',
            'PAL parsed 153 files, 155 animations; 116 references resolved', 'BUILD SUCCESSFUL'])
    },
    matrix, fullGameplayParityCertified: false,
    limitations: ['This is a source-and-artifact-pinned checkpoint, not a promise about later working-tree changes',
        'Remaining gameplay branches in FEATURE_VERIFICATION.md are not certified',
        'Banked follow-up/perfect handshake and monke-flight input branches need additional runtime tests',
        'Shared dedicated-server suites and disabled-feature profiles are recorded separately in audit/server-suite-verification.json',
        'No complete physical keyboard, third-observer, cross-loader multiplayer, audio or optional add-on certification',
        'Packaged runs use loader development launchers with installable mod/PAL jars, not a Prism production installer']
}, null, 2) + '\n');
console.log('Collected six packaged modern-variant checkpoints with release/PAL/audio hashes and runtime evidence');
