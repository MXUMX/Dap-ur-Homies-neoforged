import { readFileSync, writeFileSync, readdirSync, existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { join, relative } from 'node:path';

const digest = (data, algorithm = 'sha256') => createHash(algorithm).update(data).digest('hex');
const files = directory => readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory()
    ? files(join(directory, entry.name)) : [join(directory, entry.name)]);
const source = createHash('sha256');
for (const file of [...files('src/main'), ...files('src/versions'), ...files('src/gameTest'),
        ...files('fabric/src'), 'build.gradle', 'fabric/build.gradle', 'gradle.properties',
        'settings.gradle', 'fabric/settings.gradle'].sort()) source.update(file + '\0').update(readFileSync(file)).update('\0');
const matrix = {};
const palDistributions = JSON.parse(readFileSync('audit/pal-distributions.json', 'utf8')).releases;
function evidence(path, markers) {
    const text = readFileSync(path, 'utf8');
    for (const marker of markers) if (!text.includes(marker)) throw new Error(`Missing ${marker} in ${path}`);
    return { path, sha256: digest(text) };
}
for (const target of ['26.1.2', '26.2', '26.3']) {
    const compact = target.replaceAll('.', '');
    for (const loader of ['neoforge', 'fabric']) {
        const build = loader === 'fabric' ? `build/fabric/${target}` : target === '26.2' ? 'build' : `build/versions/${target}`;
        const release = JSON.parse(readFileSync(`${build}/reports/release-audit.json`, 'utf8'));
        if (digest(readFileSync(release.artifact), 'sha512') !== release.sha512) throw new Error(`Stale ${loader} ${target} release report`);
        const runtimePath = loader === 'fabric' ? `/private/tmp/dap-fabric${compact}-client-network.log`
            : `/private/tmp/dap-neo${compact}-shared-fabric.log`;
        const checks = ['[Client Audit] Completed;', 'Client receivers verified: 109',
            'Native player snapshot and runtime Black Flash animation verified', 'Creative inventory opened and rendered',
            'Spin Yeet / fusion control and cancellation delivery verified', 'Concurrent hand-spin observer tracks and expiry verified',
            'BUILD SUCCESSFUL'];
        if (loader === 'fabric') checks.push('[Fabric Audit] Native client command source and feedback verified',
            '[Fabric Audit] Shared visual scene passed', 'Fabric two-client network audit passed');
        else checks.push('All 42 required tests passed', 'Packet codecs verified: 164', 'Geometry extraction/submission checks passed',
            'Checked configured mixin targets: 23; failures: 0', 'Minecraft post-effect codec checks passed: 4',
            'PAL parsed 153 files, 155 animations; 116 references resolved');
        const proof = { runtime: evidence(runtimePath, checks),
            host: evidence(`${build}/network-audit/host.log`, ['[Network Audit] PASS:', '[Network Audit] COMPLETE on host',
                'Vanilla rider dismount reached both independent clients']),
            guest: evidence(`${build}/network-audit/guest.log`, ['[Network Audit] COMPLETE on guest']),
            packaging: evidence(`${build}/reports/release-audit.json`, []) };
        if (loader === 'neoforge') proof.sharedNetwork = evidence(`/private/tmp/dap-neo${compact}-shared-network.log`,
            ['Two-client network audit passed', 'BUILD SUCCESSFUL']);
        const screenshotDirectory = loader === 'fabric' ? `${build}/run/client-gametest/screenshots`
            : `${build}/run-${target}/client-verification/screenshots`;
        const screenshots = Object.fromEntries(readdirSync(screenshotDirectory).filter(name => name.endsWith('.png'))
            .map(name => [name, digest(readFileSync(`${screenshotDirectory}/${name}`))]));
        let packagedRuntime = null;
        const packagedPath = `${build}/packaged-audit/result.json`;
        if (existsSync(packagedPath)) {
            const packaged = JSON.parse(readFileSync(packagedPath, 'utf8'));
            if (packaged.artifactSha512 !== release.sha512 || packaged.palSha512 !== palDistributions[target].sha512
                    || !packaged.developmentMainAndPalRemoved || !packaged.client) throw new Error(`Stale packaged audit for ${loader} ${target}`);
            if (loader === 'fabric') evidence(`${build}/packaged-audit/client.log`,
                ['[Packaged Audit] Origins verified; Fabric mod and PAL loaded from installable jars', '[Fabric Audit] Shared visual scene passed']);
            else {
                for (const [name, marker] of [['GameTestServer', 'All 42 required tests passed'],
                        ['ClientVerification', '[Client Audit] Completed;'], ['NetworkHost', '[Network Audit] PASS:'],
                        ['NetworkGuest', '[Network Audit] COMPLETE on guest']]) evidence(`${build}/packaged-audit/${name}.log`,
                            [marker, '[Packaged Audit] Origins verified; main and PAL loaded from installable jars']);
            }
            packagedRuntime = { evidence: evidence(packagedPath, []), client: true,
                dedicatedServer: packaged.server === true, twoIndependentClients: packaged.network === true,
                looseMainAndMavenPalRemoved: true };
        }
        matrix[`${loader}-${target}`] = { artifact: relative(process.cwd(), release.artifact), sha512: release.sha512,
            nativeStartup: true, creativeInventory: true, declaredClientReceivers: 109, integratedGpuScene: true,
            twoIndependentClients: ['mount', 'vanilla dismount', 'shield round trip', 'drop', 'escape', 'Spin Yeet', 'Bros', 'sustained hand spin'],
            serverSuite: loader === 'neoforge' ? { required: 42, mod: 41, builtIn: 1, codecs: 164 } : 'Not yet ported to Fabric',
            evidence: proof, screenshots, packagedRuntime };
    }
}
writeFileSync('audit/loader-port-verification.json', JSON.stringify({ checked: new Date().toISOString(),
    sourceSha256: source.digest('hex'), java: 25, baseline: 'Official NeoForge 1.21.1 3.1.1',
    upstreamComparison: 'audit/official-loader-comparison.json', matrix, fullGameplayParityCertified: false,
    limitations: ['Remaining feature branches in FEATURE_VERIFICATION.md', 'Fabric dedicated-server suite and disabled-feature profile still pending',
        'Official Fabric 1.21.11 variant adds handshake/slap-bury and different Black Flash effects; these differences are not yet merged',
        'Packaged audit evidence covers only the client/server/network fields explicitly recorded per profile',
        'No cross-loader multiplayer compatibility certification', 'Physical input, complete audio and optional add-on playthroughs incomplete'] }, null, 2) + '\n');
console.log('Collected current development-runtime and packaging evidence for all six loader/version profiles');
