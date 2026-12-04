import { readFileSync } from 'node:fs';
import { basename } from 'node:path';
import { execFileSync } from 'node:child_process';

export function collectStrongDisconnectEvidence({ matrix, previous, pins, preserve, evidence, digest, allowAdditionalChanges = false }) {
    const redPath = 'audit/strong-disconnect-red.json', red = JSON.parse(readFileSync(redPath, 'utf8'));
    function recheck(proof) {
        if (digest(readFileSync(proof.storedPath)) !== proof.sha256) throw new Error(`Retained disconnect evidence changed: ${proof.storedPath}`);
        return preserve(proof.storedPath);
    }
    for (const proof of [red.log, red.crash, red.preFixClient, red.fixture, ...Object.values(red.packaged)]) recheck(proof);
    const oldResult = JSON.parse(readFileSync(red.packaged.result.storedPath, 'utf8'));
    if (oldResult.artifactSha512 !== previous.matrix['neoforge-26.2'].sha512
        || digest(readFileSync(red.packaged.artifact.storedPath), 'sha512') !== oldResult.artifactSha512
        || digest(readFileSync(red.packaged.installedArtifact.storedPath), 'sha512') !== oldResult.artifactSha512
        || !oldResult.installableBaseline || !oldResult.developmentMainAndPalRemoved || !oldResult.nativeDisconnect || oldResult.exit === 0)
        throw new Error('Incorrect pre-fix installable disconnect baseline');
    evidence(red.packaged.log.storedPath, ['[Packaged Audit] Origins verified',
        '[Strong Disconnect Audit] Native effects and movement fence verified',
        'Strong disconnect retained local state; restored=false; neck=true, frozen=true, look=true, deafened=true, saved=10']);
    const harnessPath = 'audit/strong-disconnect-fabric-harness-red.json', harness = JSON.parse(readFileSync(harnessPath, 'utf8'));
    for (const proof of [harness.log, harness.fixture, harness.driver, harness.nativeApiJar, harness.nativeCloseDisassembly]) recheck(proof);
    if (harness.gameplayDefectEstablished || harness.rawThreadDumpRetained) throw new Error('Incorrect Fabric scheduler diagnostic scope');
    const quitPath = 'audit/strong-rejoin-fabric-quit-draft-red.json', quit = JSON.parse(readFileSync(quitPath, 'utf8'));
    for (const proof of [quit.host, quit.guest, quit.fixture, quit.normalQuitRetest, quit.networkingApi, quit.connectionCallbacks, quit.disconnectDispatch]) recheck(proof);
    if (quit.gameplayDefectEstablished || !quit.normalQuitRetestPassed) throw new Error('Incorrect Fabric quit-path draft scope');

    const cp = JSON.parse(readFileSync('build/packaged-audit/NetworkHost/launch-classpath.json', 'utf8')).files.join(':');
    const java = '/Library/Java/JavaVirtualMachines/graalvm-25.1.3+9.1/Contents/Home/bin/java';
    const entries = path => JSON.parse(execFileSync(java, ['--class-path', cp, 'scripts/InspectAuditJar.java', path],
        { encoding: 'utf8', timeout: 30000, maxBuffer: 16 * 1024 * 1024 }));
    const changedClass = 'com/cooptest/client/StrongSlapClientHandler.class';
    const phases = [...Array.from({ length: 11 }, (_, i) => 108 + i), 121, 122, 123, 124];
    const checks = {};
    for (const [key, target] of Object.entries(matrix)) {
        const native = key.startsWith('neoforge-'), version = key.split('-')[1];
        const base = native ? version === '26.2' ? 'build' : `build/versions/${version}` : `build/fabric/${version}`;
        const before = previous.matrix[key], oldJar = before.retainedArtifact.storedPath;
        if (digest(readFileSync(oldJar), 'sha512') !== before.sha512 || target.sha512 === before.sha512) throw new Error(`Missing targeted production change: ${key}`);
        const oldEntries = entries(oldJar), newEntries = entries(target.artifact);
        if (!allowAdditionalChanges && JSON.stringify(Object.keys(oldEntries)) !== JSON.stringify(Object.keys(newEntries))) throw new Error(`Unrelated JAR entry inventory changed: ${key}`);
        const changed = Object.keys(oldEntries).filter(name => oldEntries[name] !== newEntries[name]);
        if (!allowAdditionalChanges && JSON.stringify(changed) !== JSON.stringify([changedClass])) throw new Error(`Unexpected production changes: ${key}/${changed}`);
        if (oldEntries[changedClass] === newEntries[changedClass]) throw new Error(`Missing retained disconnect fix: ${key}`);
        evidence(target.evidence.client.path, ['[Strong Disconnect Audit] Native effects and movement fence verified; neck=true, frozen=true, look=true, deafened=true, saved=10',
            'Actual disconnect restored every sound category and cleared movement/look/neck/flash state; player=null; level=null']);
        const resultPath = `${base}/packaged-audit/strong-rejoin-result.json`, result = JSON.parse(readFileSync(resultPath, 'utf8'));
        if (result.minecraft !== version || result.loader !== (native ? 'neoforge' : 'fabric') || result.artifactSha512 !== target.sha512
            || result.palSha512 !== pins[version].sha512 || !result.developmentMainAndPalRemoved || !result.nativeReconnect
            || result.naturalStatusDurationMs !== 180000 || !result.enchantedCureStatusSeeded || JSON.stringify(result.phases) !== JSON.stringify(phases))
            throw new Error(`Incorrect separate packaged rejoin result: ${key}`);
        const hostName = native ? 'StrongRejoinHost' : 'strong-rejoin-host', guestName = native ? 'StrongRejoinGuest' : 'strong-rejoin-guest';
        const hostPath = `${base}/packaged-audit/${hostName}.log`, guestPath = `${base}/packaged-audit/${guestName}.log`;
        const host = readFileSync(hostPath, 'utf8'), guest = readFileSync(guestPath, 'utf8');
        const origin = native ? 'Origins verified; main and PAL loaded from installable jars' : 'Origins verified; Fabric mod and PAL loaded from installable jars';
        evidence(hostPath, [origin, '[Network Audit] COMPLETE on host',
            'PASS: focused earned strong-slap reconnect and full expiry',
            'Original 180000ms status expired without reseeding clocks',
            'Actual strong-slap guest reconnect, unchanged server deadline, full three-minute expiry and native enchanted cure passed']);
        evidence(guestPath, [origin, '[Network Audit] COMPLETE on guest', 'Guest actually disconnected; native world absent; sound and controls restored',
            'Reconnecting through native ConnectScreen to loopback', 'Native enchanted golden apple used',
            'Synthetic stale old-connection callback preserved the actual rejoined status']);
        const remaining = [...host.matchAll(/New native ServerPlayer retained original neck expiry; remainingMs=(\d+)/g)];
        if (remaining.length !== 1 || Number(remaining[0][1]) < 170000 || Number(remaining[0][1]) >= 180000)
            throw new Error(`Rejoin did not retain the earned status clock: ${key}`);
        for (const phase of phases) for (const role of ['AuditHost', 'AuditGuest']) {
            const lines = host.split(/\r?\n/).filter(line => line.includes(`[Network Audit] Verified step ${phase} on ${role}:`));
            if (lines.length !== 1) throw new Error(`Missing/duplicate rejoin acknowledgement: ${key}/${phase}/${role}`);
            if (role === 'AuditGuest' && phase >= 121) {
                const active = phase === 121 || phase === 123;
                for (const marker of [`neck=${active}`, 'strongFrozen=false', 'strongLook=false', `deafened=${active}`,
                    `restored=${!active}`, 'reconnected=true']) if (!lines[0].includes(marker)) throw new Error(`Incorrect rejoin state ${marker}: ${key}/${phase}`);
            }
        }
        for (const forbidden of [119, 120]) if (host.includes(`[Network Audit] Verified step ${forbidden} on `)) throw new Error('Separate rejoin run incorrectly counted normal apple/resistance phases');
        if ([...host.matchAll(/\[Strong Workflow Audit\] Accepted bound G stage=\d/g)].length !== 6)
            throw new Error(`Separate rejoin status was not earned through six bound G stages: ${key}`);
        const installations = {};
        for (const profile of [hostName, guestName]) {
            const mod = `${base}/packaged-audit/${profile}/mods/${basename(target.artifact)}`;
            const pal = `${base}/packaged-audit/${profile}/mods/${pins[version].filename}`;
            if (digest(readFileSync(mod), 'sha512') !== target.sha512 || digest(readFileSync(pal), 'sha512') !== pins[version].sha512)
                throw new Error(`Incorrect installed rejoin JARs: ${key}/${profile}`);
            installations[profile] = { mod: preserve(mod), pal: preserve(pal) };
        }
        checks[key] = { ...(allowAdditionalChanges ? { disconnectClientEntry: changedClass, additionalProductionChangeScopeCheckedSeparately: true }
                : { soleChangedProductionEntry: changedClass }), priorEntrySha256: oldEntries[changedClass], entrySha256: newEntries[changedClass],
            actualMenuDisconnectRecovery: true, originalStatusDurationMs: 180000, reconnectRemainingMs: Number(remaining[0][1]),
            syntheticStaleDisconnectPreservedNewStatus: true,
            originalEarnedExpiryClockSeeded: false, nativeEnchantedAppleUse: true, enchantedCureStatusSeeded: true,
            separateRejoinPhases: phases, result: preserve(resultPath), host: preserve(hostPath), guest: preserve(guestPath), installations };
    }
    const official = {};
    for (const [name, path] of [
        ['neoforge1211', '.audit-cache/upstream/neoforge1211-cfr-0.152/com/cooptest/client/StrongSlapClientHandler.java'],
        ['fabric12111', '.audit-cache/upstream/fabric12111-cfr-0.152/com/cooptest/slap/client/StrongSlapClientHandler.java']
    ]) {
        const source = readFileSync(path, 'utf8');
        if (source.includes('DISCONNECT') || !source.includes('restoreSoundVolumes')) throw new Error('Official disconnect comparison changed');
        official[name] = preserve(path);
    }
    return { checks, preFix: preserve(redPath), fabricHarnessCorrection: preserve(harnessPath), fabricQuitDraftCorrection: preserve(quitPath), officialSources: official,
        jarEntryInspector: preserve('scripts/InspectAuditJar.java'), clientFixture: preserve('src/gameTest/java/com/cooptest/gametest/StrongSlapDisconnectClientAudit.java'),
        rejoinFixture: preserve('src/gameTest/java/com/cooptest/gametest/StrongSlapRejoinNetworkAudit.java'),
        limitations: [allowAdditionalChanges ? 'Two separate packaged socket scenarios per target: 132 main phases and 15 long-probe phases, not one 147-phase playthrough.'
                : 'Two separate packaged socket scenarios per target: 120 ordinary phases and 15 long-probe phases, not one 135-phase playthrough.',
            'Menu-disconnect controls/status are activated through fenced native payloads; the separate reconnect probe earns its first status through the natural six-stage slap.',
            'The enchanted-apple cure uses a separately seeded second status, while the first earned status expires on its unmodified three-minute clock.',
            'The old-connection disconnect callback is deliberately injected after a real reconnect; it is not a captured naturally delayed callback.',
            'The Fabric scheduler-stall raw thread dump was observed in tool output but not retained before the process exited; only explicitly labeled excerpts and native API disassembly survive.',
            'Production Prism installation, physical input, acoustic output, third observers, cross-loader connections, packet loss and unrelated abilities remain outside these probes.'] };
}
