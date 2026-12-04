import { readFileSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import { basename } from 'node:path';

export function collectStrongSlapEvidence({ cases, previous, pins, preserve, evidence, digest, strongWorkflow = false, strongDisconnect = false }) {
    const core = cases.filter(id => id.startsWith('coopmoves_tests:strong_slap_'));
    const boundaries = cases.filter(id => id.startsWith('coopmoves_tests:strong_boundary_'));
    if (core.length !== 16 || boundaries.length !== 17) throw new Error('Unexpected strong-slap case inventory');
    for (const name of ['strong_slap_configuration', 'strong_slap_disabled']) {
        const env = JSON.parse(readFileSync(`src/gameTest/resources/data/coopmoves_tests/test_environment/${name}.json`, 'utf8'));
        if (env.type !== 'minecraft:all_of' || env.definitions.length !== 0) throw new Error('Unexpected strong environment overrides');
    }
    for (const id of [...core, ...boundaries]) {
        const test = JSON.parse(readFileSync(`src/gameTest/resources/data/coopmoves_tests/test_instance/${id.split(':')[1]}.json`, 'utf8'));
        const disabled = ['coopmoves_tests:strong_boundary_runtime_disable', 'coopmoves_tests:strong_boundary_disabled_start'].includes(id);
        if (test.environment !== `coopmoves_tests:${disabled ? 'strong_slap_disabled' : 'strong_slap_configuration'}`)
            throw new Error(`Strong configuration fixture not isolated: ${id}`);
    }
    const path = 'build/strong-slap-baseline/result.json', result = JSON.parse(readFileSync(path, 'utf8'));
    const failed = ['attacker_leave', 'victim_leave', 'attacker_lifecycle', 'victim_lifecycle', 'missing_attacker', 'missing_victim',
        'dead_attacker', 'dead_victim', 'spectator', 'stale_actor', 'dimension', 'mount_cancel'];
    const controls = ['short_charge', 'front_gate', 'start', 'wrong_button'];
    const same = (a, b) => JSON.stringify([...a].sort()) === JSON.stringify([...b].sort());
    if (result.artifactSha512 !== previous.matrix['neoforge-26.2'].sha512 || result.palSha512 !== pins['26.2'].sha512
        || !result.installableBaseline || !result.developmentMainAndPalRemoved || !result.exactXmlCaseSetVerified
        || result.requiredFailures !== 12 || !same(result.reproducedCases, failed) || !same(result.positiveControls, controls)
        || digest(readFileSync(result.artifact), 'sha512') !== result.artifactSha512
        || digest(readFileSync(`build/strong-slap-baseline/mods/${basename(result.artifact)}`), 'sha512') !== result.artifactSha512
        || digest(readFileSync(`build/strong-slap-baseline/mods/${pins['26.2'].filename}`), 'sha512') !== pins['26.2'].sha512)
        throw new Error('Incorrect retained strong-slap baseline');
    const xml = 'build/strong-slap-baseline/results.xml';
    const query = ['count(//testcase) = 16', 'count(//failure) = 12', 'count(//error | //skipped) = 0',
        ...core.map(id => `count(//testcase[@name='${id}']) = 1`),
        ...failed.map(name => `count(//testcase[@name='coopmoves_tests:strong_slap_${name}']/failure) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, xml], { encoding: 'utf8' }).trim() !== 'true')
        throw new Error('Incorrect strong-slap baseline XML');
    evidence(result.log, ['[Packaged Audit] Origins verified', '12 required tests failed',
        ...controls.map(name => `[Strong Slap Audit] ${name} passed`)]);
    const redPath = 'audit/strong-slap-input-red.json', red = JSON.parse(readFileSync(redPath, 'utf8'));
    for (const proof of [red.host, red.guest, red.preFixClient, red.officialFabricClient]) {
        if (digest(readFileSync(proof.storedPath)) !== proof.sha256) throw new Error(`Strong input red evidence changed: ${proof.storedPath}`);
    }
    evidence(red.host.storedPath, ['Verified step 105 on AuditHost', '[Strong Input Audit] Bound G pulse at green age=',
        'Bound G pulse observed success=false', 'java.lang.AssertionError: strong_input_pressed']);
    const officialSources = {};
    for (const [name, directory, suffix] of [
        ['neoforge1211', '.audit-cache/upstream/neoforge1211-cfr-0.152', ''],
        ['fabric12111', '.audit-cache/upstream/fabric12111-cfr-0.152', 'slap/']
    ]) {
        const source = `${directory}/com/cooptest/${suffix}StrongSlapHandler.java`;
        evidence(source, ['START_ANIM_MS = 958L', 'CHARGE_LOOP_MS = 5708L', 'STAGE_GAP_MS = 250L',
            'FIRE_BEGIN_MS = 2667L', 'EXPLOSION_MS = 4083L', 'IMPACT_MS = 4200L', 'NECK_BROKEN_MS = 180000L',
            'public static void onPlayerLeave(UUID id)']);
        officialSources[name] = preserve(source);
    }
    const client = '.audit-cache/upstream/fabric12111-cfr-0.152/com/cooptest/client/ChargedDapClientHandler.java';
    evidence(client, ['FusionClientHandler.handleQTEGPress();', 'FusionClientHandler.handleGKeyPress();',
        '!FusionClientHandler.isQTEOpen() && !FusionClientHandler.isGWindowOpen()']);
    if (readFileSync('src/main/java/com/cooptest/StrongSlapHandler.java', 'utf8').includes('new Thread'))
        throw new Error('Strong-slap background cue threads remain');
    const clockPath = 'audit/strong-slap-clock-red.json', clock = JSON.parse(readFileSync(clockPath, 'utf8'));
    for (const [loader, count] of [['neoforge', 4], ['fabric', 7]]) {
        const profile = clock.profiles[loader];
        if (digest(readFileSync(profile.log.storedPath)) !== profile.log.sha256
            || digest(readFileSync(profile.xml.storedPath)) !== profile.xml.sha256) throw new Error('Clock red diagnostic changed');
        const query = `boolean(count(//testcase) = 267 and count(//failure) = ${count} and count(//error | //skipped) = 0)`;
        if (execFileSync('xmllint', ['--nonet', '--xpath', query, profile.xml.storedPath], { encoding: 'utf8' }).trim() !== 'true')
            throw new Error('Incorrect clock red case count');
        evidence(profile.log.storedPath, ['Waiting for native strong-slap cue on tick 20002']);
    }
    evidence('src/gameTest/java/com/cooptest/gametest/StrongSlapBoundaryTests.java', ['DapTimelineTests.useRealTime();']);
    return { core, boundaries, preFix: { result: preserve(path), artifact: preserve(result.artifact),
        xml: { ...preserve(xml), cases: 16, failures: 12, exactCaseSetVerified: true }, log: preserve(result.log), failed, controls },
        inputReproduction: preserve(redPath), clockHarnessCorrection: preserve(clockPath), officialSources, modernFabricGRoute: preserve(client),
        cueOwnership: 'Original server/world/player instances and one current pair reservation, drained on the server tick',
        originalDelaysMs: { start: 958, stageGap: 250, chargeLoop: 5708, fire: 2667, explosion: 4083, effect: 4200, recovery: 800, neck: 180000 },
        limitations: [...(strongWorkflow ? [
            'The first socket regression is a seeded entry/one-stage interruption; the separate natural workflow covers /slap, charge/release, all six green windows, hit/recovery, resistance and native golden-apple use/audio restoration.',
            strongDisconnect ? 'A separate packaged probe checks full three-minute expiry/rejoin and seeded enchanted-apple cure. Full food-consumption completion remains open; upstream cures at item-use.'
                : 'Full three-minute status duration/rejoin, enchanted apple and full food-consumption completion remain open; upstream cures at item-use, which is what the native-use probe asserts.'
        ] : ['The socket entry calls the public back-facing selector with a seeded 500ms charge, not the full /slap arming/charge-release workflow.',
            'The socket probe completes one real default-clock type-1 green input then cancels; six-stage visual/audio/status completion remains to be exercised on actual clients.',
            'Neck cure/expiry/resistance fixtures call the status helpers or seed expiry; actual golden-apple consumption, full-duration rejoin and client sound restoration remain open.']),
            'Server completion seeds QTE windows and charge-cycle age but waits for actual delayed fire/effect/recovery cues.',
            'The resistance fixture explicitly acknowledges client loading; otherwise vanilla makes the fixture player invulnerable. That draft failure was not a gameplay defect.'] };
}
