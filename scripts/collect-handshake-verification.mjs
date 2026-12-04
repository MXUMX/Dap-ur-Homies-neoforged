import { readFileSync, writeFileSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { join, relative } from 'node:path';

const digest = (data, algorithm = 'sha256') => createHash(algorithm).update(data).digest('hex');
const files = directory => readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory()
    ? files(join(directory, entry.name)) : [join(directory, entry.name)]);
const source = createHash('sha256');
for (const path of [...files('src/main'), ...files('src/versions'), ...files('src/gameTest'),
        ...files('fabric/src'), 'build.gradle', 'fabric/build.gradle', 'gradle.properties',
        'settings.gradle', 'fabric/settings.gradle'].sort()) source.update(path + '\0').update(readFileSync(path)).update('\0');
const pal = JSON.parse(readFileSync('audit/pal-distributions.json', 'utf8')).releases;
function evidence(path, markers) {
    const text = readFileSync(path, 'utf8');
    for (const marker of markers) if (!text.includes(marker)) throw new Error(`Missing ${marker} in ${path}`);
    return { path, sha256: digest(text) };
}
const matrix = {};
for (const target of ['26.1.2', '26.2', '26.3']) {
    for (const loader of ['neoforge', 'fabric']) {
        const build = loader === 'fabric' ? `build/fabric/${target}` : target === '26.2' ? 'build' : `build/versions/${target}`;
        const release = JSON.parse(readFileSync(`${build}/reports/release-audit.json`, 'utf8'));
        const packagedPath = `${build}/packaged-audit/result.json`;
        const packaged = JSON.parse(readFileSync(packagedPath, 'utf8'));
        if (digest(readFileSync(release.artifact), 'sha512') !== release.sha512
                || packaged.artifactSha512 !== release.sha512 || packaged.palSha512 !== pal[target].sha512
                || !packaged.developmentMainAndPalRemoved || !packaged.client || !packaged.network) {
            throw new Error(`Stale or incomplete packaged evidence: ${loader} ${target}`);
        }
        const base = `${build}/packaged-audit`;
        const origin = loader === 'fabric'
            ? '[Packaged Audit] Origins verified; Fabric mod and PAL loaded from installable jars'
            : '[Packaged Audit] Origins verified; main and PAL loaded from installable jars';
        const client = loader === 'fabric' ? 'client' : 'ClientVerification';
        const host = loader === 'fabric' ? 'network-host' : 'NetworkHost';
        const guest = loader === 'fabric' ? 'network-guest' : 'NetworkGuest';
        const proof = {
            client: evidence(`${base}/${client}.log`, [origin, 'Client receivers verified: 115',
                '[Client Audit] Completed;', 'Creative inventory opened and rendered',
                'PAL handshake animation instance verified: shake_up_down',
                'Native/extracted camera direction invariant verified',
                'Handshake HUD, animation and cancellation packets verified']),
            host: evidence(`${base}/${host}.log`, [origin, '[Network Audit] PASS:', '[Network Audit] COMPLETE on host',
                'Vanilla rider dismount reached both independent clients',
                'Directional handshake input, streak, movement freeze and cancellation reached both clients']),
            guest: evidence(`${base}/${guest}.log`, [origin, '[Network Audit] COMPLETE on guest']),
            packaged: evidence(packagedPath, []), release: evidence(`${build}/reports/release-audit.json`, [])
        };
        if (loader === 'neoforge') {
            if (!packaged.server) throw new Error(`No packaged server proof: ${target}`);
            proof.server = evidence(`${base}/GameTestServer.log`, [origin, 'All 50 required tests passed',
                'Packet codecs verified: 173', ...['arm', 'combos', 'inputs', 'clashes', 'watchdog', 'cleanup', 'reentry', 'invalid_input']
                    .map(name => `[Handshake Audit] ${name} passed`)]);
        }
        const screenshot = `${base}/${client}/screenshots/handshake_hud.png`;
        matrix[`${loader}-${target}`] = {
            artifact: relative(process.cwd(), release.artifact), sha512: release.sha512,
            dedicatedServer: loader === 'neoforge' ? { requiredTests: 50, modTests: 49, codecRoundTrips: 173 } : false,
            clientReceivers: 115, packagedPalAnimation: 'shake_up_down', cameraDirectionInvariant: true,
            handshake: ['armed state', 'paired start', 'bound movement-key input', 'streak', 'animation', 'movement freeze', 'cancellation'],
            developmentMainAndMavenPalRemoved: true, twoIndependentClients: true,
            screenshot: { path: screenshot, sha256: digest(readFileSync(screenshot)) }, evidence: proof
        };
    }
}
writeFileSync('audit/handshake-verification.json', JSON.stringify({ checked: new Date().toISOString(),
    milestone: 'Directional handshake from official Fabric 1.21.11 3.1.0', sourceSha256: source.digest('hex'), java: 25,
    upstream: 'audit/official-loader-comparison.json', matrix, fullGameplayParityCertified: false,
    limitations: ['This is a source-and-artifact-pinned checkpoint, not a promise about later working-tree changes',
        'Slap-bury, modern Black Flash VFX and remaining API differences are not yet merged at this checkpoint',
        'Banked follow-up/perfect handshake branches require additional tests',
        'Fabric dedicated-server suite and disabled-feature profile still pending',
        'No physical keyboard, third-observer, cross-loader multiplayer or optional add-on certification',
        'Packaged runs use loader development launchers with installable mod/PAL jars, not a Prism production installer']
}, null, 2) + '\n');
console.log('Collected six packaged handshake checkpoints with release/PAL hashes and runtime evidence');
