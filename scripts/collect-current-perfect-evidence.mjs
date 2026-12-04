import { readFileSync, writeFileSync, mkdirSync, existsSync, readdirSync } from 'node:fs';
import { basename, extname, join } from 'node:path';
import { gunzipSync } from 'node:zlib';
import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { collectStrongSlapEvidence } from './collect-strong-slap-evidence.mjs';
import { collectStrongWorkflowEvidence } from './collect-strong-workflow-evidence.mjs';
import { collectStrongDisconnectEvidence } from './collect-strong-disconnect-evidence.mjs';
import { collectOrdinarySlapEvidence } from './collect-ordinary-slap-evidence.mjs';

// Current runtime certification is separate from the historical, raw-red-log collector.
export function collectCurrentPerfectEvidence({ matrix, cases, perfectCases, perfectBoundaryCases, pins,
    previous, previousPath, sourceSha256, evidence, digest, xmlEvidence, normalFacing = false, strongSlap = false, strongWorkflow = false, strongDisconnect = false, ordinarySlap = false }) {
    if (cases.length !== (ordinarySlap ? 299 : strongSlap ? 266 : normalFacing ? 233 : 210) || perfectCases.length !== 14 || perfectBoundaryCases.length !== 5
        || Object.keys(matrix).length !== 6) throw new Error('Unexpected perfect matrix coverage');
    const cache = '.audit-cache/objects';
    mkdirSync(cache, { recursive: true });
    function preserve(path, bytes = readFileSync(path), extension = extname(path)) {
        const sha256 = digest(bytes), storedPath = `${cache}/${sha256}${extension}`;
        if (!existsSync(storedPath)) writeFileSync(storedPath, bytes, { flag: 'wx' });
        if (digest(readFileSync(storedPath)) !== sha256) throw new Error(`Corrupt evidence cache: ${storedPath}`);
        return { path, sha256, storedPath, bytes: bytes.length };
    }
    const priorCheckpoint = preserve(previousPath);
    const baselinePath = 'build/perfect-dap-baseline/result.json';
    const baseline = JSON.parse(readFileSync(baselinePath, 'utf8'));
    const failures = ['cleanup', 'position_cancel', 'reentry', 'newer_freeze', 'superseded_animation',
        'missing_player', 'dead', 'spectator', 'dimension', 'stale_actor', 'mount_cancel'];
    const controls = ['complete', 'charge_rejected', 'facing_control'];
    const same = (a, b) => JSON.stringify([...a].sort()) === JSON.stringify([...b].sort());
    const baselineJar = `build/perfect-dap-baseline/mods/${basename(baseline.artifact)}`;
    const baselinePal = `build/perfect-dap-baseline/mods/${pins['26.2'].filename}`;
    const perfectPrior = normalFacing ? JSON.parse(readFileSync('audit/ready-charge-verification.json', 'utf8')) : previous;
    if (baseline.artifactSha512 !== perfectPrior.matrix['neoforge-26.2'].sha512
        || digest(readFileSync(baselineJar), 'sha512') !== baseline.artifactSha512
        || baseline.palSha512 !== pins['26.2'].sha512
        || digest(readFileSync(baselinePal), 'sha512') !== pins['26.2'].sha512
        || baseline.requiredFailures !== 11 || !same(baseline.reproducedCases, failures)
        || !same(baseline.positiveControls, controls) || !baseline.exactXmlCaseSetVerified
        || !baseline.installableBaseline || !baseline.developmentMainAndPalRemoved)
        throw new Error('Incorrect surviving perfect-dap baseline');
    const baselineXml = 'build/perfect-dap-baseline/results.xml';
    const query = [`count(//testcase) = ${perfectCases.length}`, 'count(//failure) = 11',
        'count(//error | //skipped) = 0', ...perfectCases.map(id => `count(//testcase[@name='${id}']) = 1`),
        ...failures.map(name => `count(//testcase[@name='coopmoves_tests:perfect_dap_${name}']/failure) = 1`),
        ...controls.map(name => `count(//testcase[@name='coopmoves_tests:perfect_dap_${name}']/failure) = 0`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, baselineXml], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error('Incorrect perfect baseline XML case set');
    evidence(baseline.log, ['[Packaged Audit] Origins verified', '11 required tests failed',
        ...failures.map(name => `- coopmoves_tests:perfect_dap_${name}:`),
        ...controls.map(name => `[Perfect Dap Audit] ${name} passed`)]);
    const perfectBaseline = { result: preserve(baselinePath), artifact: preserve(baselineJar),
        artifactSha512: baseline.artifactSha512, pal: preserve(baselinePal),
        xml: { ...preserve(baselineXml), cases: 14, exactCaseSetVerified: true }, log: preserve(baseline.log),
        failures, controls, originalTemporaryArtifactAvailable: existsSync(baseline.artifact) };

    let normalBaseline;
    if (normalFacing) {
        const core = cases.filter(id => id.startsWith('coopmoves_tests:normal_facing_'));
        const boundaries = cases.filter(id => id.startsWith('coopmoves_tests:normal_boundary_'));
        if (core.length !== 14 || boundaries.length !== 9) throw new Error('Unexpected normal-facing cases');
        const environment = JSON.parse(readFileSync('src/gameTest/resources/data/coopmoves_tests/test_environment/normal_facing_configuration.json', 'utf8'));
        if (environment.type !== 'minecraft:all_of' || environment.definitions.length !== 0) throw new Error('Unexpected normal fixture overrides');
        for (const id of [...core, ...boundaries]) {
            const test = JSON.parse(readFileSync(`src/gameTest/resources/data/coopmoves_tests/test_instance/${id.split(':')[1]}.json`, 'utf8'));
            if (test.environment !== 'coopmoves_tests:normal_facing_configuration') throw new Error('Normal configuration fixture is not isolated');
        }
        const resultPath = 'build/normal-facing-baseline/result.json', result = JSON.parse(readFileSync(resultPath, 'utf8'));
        const failed = ['cleanup', 'lifecycle', 'spectator', 'stale_actor', 'dimension', 'superseded_animation',
            'mount_cancel', 'runtime_disable', 'invalid_same_player', 'stale_hold'];
        const controls = ['start', 'duplicate_start', 'missing_player', 'death'];
        const normalPrior = strongSlap ? JSON.parse(readFileSync('audit/perfect-dap-current-matrix.json', 'utf8')) : previous;
        if (result.artifactSha512 !== normalPrior.matrix['neoforge-26.2'].sha512
            || digest(readFileSync(result.artifact), 'sha512') !== result.artifactSha512
            || digest(readFileSync(`build/normal-facing-baseline/mods/${basename(result.artifact)}`), 'sha512') !== result.artifactSha512
            || result.palSha512 !== pins['26.2'].sha512
            || digest(readFileSync(`build/normal-facing-baseline/mods/${pins['26.2'].filename}`), 'sha512') !== pins['26.2'].sha512
            || !result.installableBaseline || !result.developmentMainAndPalRemoved
            || !same(result.reproducedCases, failed) || !same(result.positiveControls, controls)) throw new Error('Incorrect normal-facing baseline');
        const path = 'build/normal-facing-baseline/results.xml';
        const query = ['count(//testcase) = 14', 'count(//failure) = 10', 'count(//error | //skipped) = 0',
            ...core.map(id => `count(//testcase[@name='${id}']) = 1`),
            ...failed.map(name => `count(//testcase[@name='coopmoves_tests:normal_facing_${name}']/failure) = 1`)].join(' and ');
        if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, path], { encoding: 'utf8' }).trim() !== 'true')
            throw new Error('Incorrect normal baseline XML');
        evidence(result.log, ['[Packaged Audit] Origins verified', '10 required tests failed',
            ...controls.map(name => `[Normal Facing Audit] ${name} passed`)]);
        const colocatedPath = 'audit/normal-facing-colocated-baseline.json';
        const colocated = JSON.parse(readFileSync(colocatedPath, 'utf8'));
        const colocatedCases = strongSlap ? JSON.parse(readFileSync('audit/normal-facing-current-matrix.json', 'utf8')).expectedModCases : cases;
        const redQuery = [`count(//testcase) = ${colocatedCases.length + 1}`, 'count(//failure) = 1', 'count(//error | //skipped) = 0',
            ...[...colocatedCases, 'minecraft:always_pass'].map(id => `count(//testcase[@name='${id}']) = 1`),
            "count(//testcase[@name='coopmoves_tests:normal_boundary_colocated']/failure) = 1"].join(' and ');
        if (digest(readFileSync(colocated.artifact.storedPath), 'sha512') !== colocated.artifactSha512
            || digest(readFileSync(colocated.xml.storedPath)) !== colocated.xml.sha256
            || digest(readFileSync(colocated.log.storedPath)) !== colocated.log.sha256
            || execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${redQuery})`, colocated.xml.storedPath], { encoding: 'utf8' }).trim() !== 'true')
            throw new Error('Incorrect retained coincident-player baseline');
        evidence(colocated.log.storedPath, ['[Packaged Audit] Origins verified', '1 required tests failed',
            'coopmoves_tests:normal_boundary_colocated: Coincident normal-facing actors did not separate']);
        normalBaseline = { core, boundaries, failures: failed, controls, result: preserve(resultPath), artifact: preserve(result.artifact),
            xml: { ...preserve(path), exactCaseSetVerified: true, cases: 14, failures: 10 }, log: preserve(result.log),
            coincidentPlayerFailure: preserve(colocatedPath) };
    }

    const strongEvidence = strongSlap ? collectStrongSlapEvidence({ cases,
        previous: strongWorkflow ? JSON.parse(readFileSync('audit/normal-facing-current-matrix.json', 'utf8')) : previous,
        pins, preserve, evidence, digest, strongWorkflow, strongDisconnect }) : undefined;
    const workflowEvidence = strongWorkflow ? collectStrongWorkflowEvidence({ matrix, preserve, previous, expectUnchanged: !strongDisconnect, rejoinCertified: strongDisconnect }) : undefined;
    const disconnectEvidence = strongDisconnect ? collectStrongDisconnectEvidence({ matrix,
        previous: ordinarySlap ? JSON.parse(readFileSync('audit/strong-workflow-current-matrix.json', 'utf8')) : previous,
        pins, preserve, evidence, digest, allowAdditionalChanges: ordinarySlap }) : undefined;
    const ordinarySlapEvidence = ordinarySlap ? collectOrdinarySlapEvidence({ matrix, cases, previous, preserve, evidence, digest }) : undefined;
    for (const [key, target] of Object.entries(matrix)) {
        const host = readFileSync(target.evidence.host.path, 'utf8');
        for (let step = 1; step <= (ordinarySlap ? 132 : strongWorkflow ? 120 : strongSlap ? 107 : normalFacing ? 103 : 92); step++) for (const role of ['AuditHost', 'AuditGuest']) {
            const marker = `[Network Audit] Verified step ${step} on ${role}:`;
            if (host.split(/\r?\n/).filter(line => line.includes(marker)).length !== 1)
                throw new Error(`Missing or duplicate socket acknowledgement: ${key}/${role}/${step}`);
        }
        target.retainedArtifact = preserve(target.artifact);
        const build = key.startsWith('fabric-') ? `build/fabric/${key.slice(7)}`
            : key === 'neoforge-26.2' ? 'build' : `build/versions/${key.slice(9)}`;
        const profile = key.startsWith('fabric-') ? 'client' : 'ClientVerification';
        target.retainedPal = preserve(`${build}/packaged-audit/${profile}/mods/${pins[key.split('-')[1]].filename}`);
        for (const proof of Object.values(target.evidence)) {
            Object.assign(proof, preserve(proof.path));
        }
        // Recheck retained XML too, so the durable copy has the same strict case-set guarantee.
        xmlEvidence(target.evidence.enabledXml.storedPath, [...cases, 'minecraft:always_pass']);
    }

    const diagnostics = [
        { path: 'build/fabric/26.3/run/server-gametest/logs/2026-11-30-7.log.gz',
            description: 'Recovered Minecraft log, not the original Gradle stdout',
            markers: ['[Perfect Reentry Trace]', 'enableDap=false', 'QteRoutingTests.ticks',
                'Retired perfect entry delivered impacts into its replacement: 0/0'],
            finding: 'Configuration-mutating QTE fixtures ticked unrelated perfect fixtures; separate native environment batches now isolate them' },
        { path: 'build/versions/26.1.2/packaged-audit/NetworkHost/logs/2026-11-30-1.log.gz',
            description: 'Recovered Minecraft log, not the original packaged host stdout',
            markers: ['NoClassDefFoundError: io/netty/resolver/AddressResolverGroup'],
            finding: 'Earlier host class-loading failure; cause not established and no dependency fix claimed' }
    ].map(({ path, markers, ...detail }) => {
        const prior = JSON.parse(readFileSync('audit/perfect-dap-current-matrix.json', 'utf8'))
            .recoveredDiagnostics.find(item => item.source.path === path);
        const readPath = existsSync(path) ? path : prior?.source.storedPath;
        if (!readPath) throw new Error(`Historical diagnostic has no retained copy: ${path}`);
        const compressed = readFileSync(readPath), bytes = gunzipSync(compressed);
        if (readPath !== path && (digest(compressed) !== prior.source.sha256 || digest(bytes) !== prior.decoded.sha256))
            throw new Error(`Retained diagnostic checksum mismatch: ${path}`);
        for (const marker of markers) if (!bytes.toString('utf8').includes(marker))
            throw new Error(`Recovered diagnostic missing ${marker}: ${path}`);
        return { ...detail, actualReadPath: readPath, source: preserve(path, compressed), decoded: preserve(`${path}.decoded.log`, bytes, '.log') };
    });
    const classpathPath = 'build/versions/26.1.2/packaged-audit/NetworkHost/launch-classpath.json';
    const classpath = JSON.parse(readFileSync(classpathPath, 'utf8'));
    const resolver = classpath.netty.find(entry => entry.hasAddressResolverGroup);
    if (!resolver || resolver.sha256 !== '7e4d569867e6c08437fb21a220ea01c294b0e38f01149b683c895a1bcd928438'
        || digest(readFileSync(resolver.path)) !== resolver.sha256
        || !execFileSync('unzip', ['-Z1', resolver.path], { encoding: 'utf8' })
            .split('\n').includes('io/netty/resolver/AddressResolverGroup.class')) throw new Error('Resolver classpath changed');

    const historicalReferences = [];
    function findTemporaryReferences(value, report) {
        if (!value || typeof value !== 'object') return;
        if (typeof value.path === 'string' && value.path.startsWith('/private/tmp/')) {
            historicalReferences.push({ report, originalPath: value.path, recordedSha256: value.sha256,
                rawAvailable: existsSync(value.path), rereadForThisReport: false });
        }
        for (const child of Object.values(value)) findTemporaryReferences(child, report);
    }
    const historicalReports = readdirSync('audit').filter(name => /verification\.json$/.test(name)
        || name.endsWith('-progress.json')).sort().map(name => {
        const path = join('audit', name);
        findTemporaryReferences(JSON.parse(readFileSync(path, 'utf8')), path);
        return preserve(path);
    });
    const upstreamPath = ordinarySlap ? 'audit/upstream-recheck-20261203-ordinary.json' : strongDisconnect ? 'audit/upstream-recheck-20261201-disconnect.json' : strongSlap ? 'audit/upstream-recheck-20261201-strong.json' : 'audit/upstream-recheck-20261201.json';
    const upstream = JSON.parse(readFileSync(upstreamPath, 'utf8'));
    if (!upstream.pinnedFilesUnchanged || upstream.newerThanPinned.length) throw new Error('Upstream comparison stale');
    let curseForgeObservation;
    if (ordinarySlap) {
        const path = 'audit/upstream-curseforge-observation-20261203.json', observation = JSON.parse(readFileSync(path, 'utf8'));
        if (observation.projectId !== 1423094 || observation.independentFreshFullCatalog !== false || observation.rawWebResponseRetained !== false)
            throw new Error('Incorrect limited CurseForge observation scope');
        curseForgeObservation = preserve(path);
    }
    let upstreamResponse;
    if (strongSlap) {
        const path = ordinarySlap ? '.audit-cache/upstream/modrinth-20261203-ordinary.json' : strongDisconnect ? '.audit-cache/upstream/modrinth-20261201-disconnect.json' : '.audit-cache/upstream/modrinth-20261201-strong.json';
        if (digest(readFileSync(path)) !== upstream.responseSha256) throw new Error('Refreshed upstream response changed');
        upstreamResponse = preserve(path);
    }
    const sourceComparisonPath = 'audit/upstream-perfect-source-recheck.json';
    const sourceComparison = JSON.parse(readFileSync(sourceComparisonPath, 'utf8'));
    function javaSources(directory) {
        return readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory()
            ? javaSources(join(directory, entry.name)) : entry.name.endsWith('.java') ? [join(directory, entry.name)] : []);
    }
    for (const variant of Object.values(sourceComparison.variants)) {
        if (digest(readFileSync(variant.archive), 'sha512') !== variant.sha512
            || digest(readFileSync(variant.remappedInput), 'sha512') !== variant.remappedSha512
            || digest(readFileSync(variant.chargedDap.path)) !== variant.chargedDap.sha256
            || digest(readFileSync(variant.positioning.path)) !== variant.positioning.sha256)
            throw new Error(`Recreated official source changed: ${variant.releaseId}`);
        const files = javaSources(variant.directory).sort(), tree = createHash('sha256');
        for (const path of files) tree.update(path.slice(variant.directory.length + 1) + '\0').update(readFileSync(path)).update('\0');
        if (files.length !== variant.sources || tree.digest('hex') !== variant.sourceTreeSha256)
            throw new Error(`Recreated official source inventory changed: ${variant.releaseId}`);
        if (normalFacing) {
            const path = `${variant.directory}/com/cooptest/NormalFacingDapHandler.java`;
            evidence(path, ['IMPACT_AT_MS = 420L', 'HOLD_SWAP_AT_MS = 2130L', 'HOLD_END_MS = 850L',
                'HOLD_GRACE_MS = 300L', 'flat.scale(0.65)', 'public static void cleanup(UUID id)']);
            normalBaseline.officialSources ??= {};
            normalBaseline.officialSources[variant.releaseId] = preserve(path);
        }
    }
    const report = { checked: new Date().toISOString(), scope: ordinarySlap ? 'Current six-target 300-test/132-phase packaged matrix with ordinary-slap ownership, natural weak/front/fish client workflows, front recovery and separate full-expiry probes' : strongDisconnect ? 'Current six-target packaged matrix with actual disconnect recovery, separate earned-status reconnect/full-expiry probes and surviving baselines' : strongWorkflow ? 'Current packaged runtime matrix including natural six-stage strong-slap client workflow and surviving baselines' : strongSlap ? 'Current packaged runtime matrix and surviving strong-slap/normal-facing/perfect baselines' : normalFacing ? 'Current packaged runtime matrix and surviving perfect/normal-facing baselines' : 'Current packaged runtime matrix and surviving perfect baseline only',
        sourceSha256, priorCheckpoint, requiredTests: cases.length + 1, modTests: cases.length, codecRoundTrips: 175, networkPhases: ordinarySlap ? 132 : strongWorkflow ? 120 : strongSlap ? 107 : normalFacing ? 103 : 92,
        fullNewSixTargetMatrixPassed: true, fullGameplayParityCertified: false,
        fullHistoricalCollectorReplayed: false, expectedModCases: cases, perfectCases, perfectBoundaryCases,
        perfectBaseline, normalBaseline, strongEvidence, workflowEvidence, disconnectEvidence, ordinarySlapEvidence, matrix, recoveredDiagnostics: diagnostics,
        laterPassingHostClasspath: preserve(classpathPath), retainedResolver: preserve(resolver.path),
        upstreamMetadataRecheck: preserve(upstreamPath), upstreamResponse, curseForgeObservation, officialSourceRecheck: preserve(sourceComparisonPath),
        historicalReports, historicalReferences,
        limitations: [
            'This report does not replace --perfect historical source/red-log validation. Missing temporary raw evidence is explicitly listed, not reconstructed or counted as reread.',
            'Native Gradle packaged launch profiles are not production Prism installer playthroughs.',
            'Bound-key probes are programmatic; charge/release clocks and selected tier/interrupt entries are seeded, optional Black Flash replacement rolls disabled.',
            'Perfect core fixtures force optional sparks; five boundary cases are separate from the eleven-failure/three-control baseline.',
            'The first untraced reentry 1/1 failure is consistent with but not directly proven to share the later traced QTE configuration interference.',
            'The earlier NeoForge 26.1.2 Netty loading cause remains unknown despite the later valid classpath and successful full run.',
            'Broader normal-facing/legendary/fire/Heaven/combo/lifecycle/optional add-on and cross-loader gameplay coverage remains open.',
            ...(strongEvidence?.limitations ?? []), ...(workflowEvidence?.limitations ?? []), ...(disconnectEvidence?.limitations ?? []), ...(ordinarySlapEvidence?.limitations ?? [])
        ] };
    writeFileSync(ordinarySlap ? 'audit/ordinary-slap-current-matrix.json' : strongDisconnect ? 'audit/strong-disconnect-current-matrix.json' : strongWorkflow ? 'audit/strong-workflow-current-matrix.json' : strongSlap ? 'audit/strong-slap-current-matrix.json' : normalFacing ? 'audit/normal-facing-current-matrix.json' : 'audit/perfect-dap-current-matrix.json', JSON.stringify(report, null, 2) + '\n');
    console.log(`Strictly rechecked all six packaged targets: ${cases.length + 1} enabled tests, disabled/independent-QTE profiles, 175 codecs, ${ordinarySlap ? 132 : strongWorkflow ? 120 : strongSlap ? 107 : normalFacing ? 103 : 92} two-client phases. Historical raw-evidence gaps remain explicit.`);
}
