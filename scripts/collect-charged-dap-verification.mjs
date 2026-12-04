import { readFileSync, writeFileSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { join, basename } from 'node:path';
import { collectCurrentPerfectEvidence } from './collect-current-perfect-evidence.mjs';

const ordinarySlap = process.argv.includes('--ordinary-slap-current');
const strongDisconnect = ordinarySlap || process.argv.includes('--strong-disconnect-current');
const strongWorkflow = strongDisconnect || process.argv.includes('--strong-workflow-current');
const strongSlap = strongWorkflow || process.argv.includes('--strong-slap-current');
const normalFacing = strongSlap || process.argv.includes('--normal-facing-current');
const currentPerfect = normalFacing || process.argv.includes('--perfect-current');
const perfect = currentPerfect || process.argv.includes('--perfect');
const ready = perfect || process.argv.includes('--ready-charge');
const facing = ready || process.argv.includes('--facing');
const clean = facing || process.argv.includes('--clean');
const flair = clean || process.argv.includes('--flair');
const timeline = flair || process.argv.includes('--timeline');
const qte = timeline || process.argv.includes('--qte');
const pose = qte || process.argv.includes('--pose');
const live = pose || process.argv.includes('--live');
const digest = (value, algorithm = 'sha256') => createHash(algorithm).update(value).digest('hex');
const json = path => JSON.parse(readFileSync(path, 'utf8'));
const walk = directory => readdirSync(directory, { withFileTypes: true }).flatMap(entry => entry.isDirectory()
    ? walk(join(directory, entry.name)) : [join(directory, entry.name)]);
function evidence(path, markers = []) {
    const text = readFileSync(path, 'utf8');
    for (const marker of markers) if (!text.includes(marker)) throw new Error(`Missing ${marker} in ${path}`);
    return { path, sha256: digest(text) };
}
function xmlEvidence(path, ids) {
    const query = [`count(//testcase) = ${ids.length}`, 'count(//failure | //error | //skipped) = 0',
        ...ids.map(id => `count(//testcase[@name='${id}']) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, path], { encoding: 'utf8' }).trim() !== 'true') {
        throw new Error(`Unexpected native XML cases or failures: ${path}`);
    }
    return { path, sha256: digest(readFileSync(path)), exactCaseSetVerified: true, cases: ids.length };
}
const cases = walk('src/gameTest/resources/data/coopmoves_tests/test_instance').map(path => {
    const test = json(path), id = `coopmoves_tests:${basename(path, '.json')}`;
    if (test.type !== 'minecraft:function' || test.function !== id || !/^[a-z0-9_.:-]+$/.test(id)) throw new Error(`Unexpected test: ${path}`);
    return id;
}).sort();
if (new Set(cases).size !== cases.length) throw new Error('Duplicate test IDs');
const chargedCases = cases.filter(id => id.startsWith('coopmoves_tests:charged_dap_'));
const chargedNames = chargedCases.map(id => id.substring('coopmoves_tests:charged_dap_'.length));
const poseCases = cases.filter(id => id.startsWith('coopmoves_tests:pose_packet_'));
const qteCases = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
const timelineCases = cases.filter(id => id.startsWith('coopmoves_tests:dap_timeline_'));
const flairCases = cases.filter(id => id.startsWith('coopmoves_tests:flair_window_'));
const cleanCases = cases.filter(id => id.startsWith('coopmoves_tests:clean_dap_'));
const facingCases = cases.filter(id => id.startsWith('coopmoves_tests:facing_dap_'));
const readyCases = cases.filter(id => id.startsWith('coopmoves_tests:ready_charge_'));
const perfectCases = cases.filter(id => id.startsWith('coopmoves_tests:perfect_dap_'));
const perfectBoundaryCases = cases.filter(id => id.startsWith('coopmoves_tests:perfect_boundary_'));
const normalFacingCases = cases.filter(id => id.startsWith('coopmoves_tests:normal_facing_'));
const normalBoundaryCases = cases.filter(id => id.startsWith('coopmoves_tests:normal_boundary_'));
const strongCases = cases.filter(id => id.startsWith('coopmoves_tests:strong_slap_'));
const strongBoundaryCases = cases.filter(id => id.startsWith('coopmoves_tests:strong_boundary_'));
if (perfect) {
    for (const id of qteCases) {
        const path = `src/gameTest/resources/data/coopmoves_tests/test_instance/${id.split(':')[1]}.json`;
        if (json(path).environment !== 'coopmoves_tests:qte_configuration') throw new Error(`QTE fixture is not isolated: ${id}`);
    }
    const environment = json('src/gameTest/resources/data/coopmoves_tests/test_environment/qte_configuration.json');
    if (environment.type !== 'minecraft:all_of' || environment.definitions.length !== 0) throw new Error('Unexpected QTE environment overrides');
}
const timelineMarkers = timelineCases.map(id => `[Dap Timeline Audit] ${id.substring('coopmoves_tests:dap_timeline_'.length)} passed`);
const profilePrefix = perfect ? 'perfect-dap' : ready ? 'ready-charge' : facing ? 'facing' : clean ? 'clean' : flair ? 'flair' : timeline ? 'timeline' : qte ? 'qte' : pose ? 'pose' : live ? 'live-charge' : 'charge';
const qteMarkers = qteCases.map(id => `[QTE Routing Audit] ${id.substring('coopmoves_tests:qte_routing_'.length)} passed; enableDap=false`);
const requiredTests = cases.length + 1;
const commonMarkers = [`All ${requiredTests} required tests passed`, 'Packet codecs verified: 175',
    ...chargedNames.map(name => `[Charged Dap Audit] ${name} passed`),
    ...poseCases.map(id => `[Pose Packet Audit] ${id.substring('coopmoves_tests:pose_packet_'.length)} passed`),
    ...(qte ? qteMarkers : []),
    ...(timeline ? timelineMarkers : []),
    ...(flair ? flairCases.map(id => `[Flair Window Audit] ${id.substring('coopmoves_tests:flair_window_'.length)} passed`) : []),
    ...(clean ? cleanCases.map(id => `[Clean Dap Audit] ${id.substring('coopmoves_tests:clean_dap_'.length)} passed`) : []),
    ...(facing ? facingCases.map(id => `[Facing Dap Audit] ${id.substring('coopmoves_tests:facing_dap_'.length)} passed`) : []),
    ...(ready ? readyCases.map(id => `[Ready Charge Audit] ${id.substring('coopmoves_tests:ready_charge_'.length)} passed`) : []),
    ...(perfect ? perfectCases.map(id => `[Perfect Dap Audit] ${id.substring('coopmoves_tests:perfect_dap_'.length)} passed`) : []),
    ...(perfect ? perfectBoundaryCases.map(id => `[Perfect Boundary Audit] ${id.substring('coopmoves_tests:perfect_boundary_'.length)} passed`) : []),
    ...(normalFacing ? normalFacingCases.map(id => `[Normal Facing Audit] ${id.substring('coopmoves_tests:normal_facing_'.length)} passed`) : []),
    ...(normalFacing ? normalBoundaryCases.map(id => `[Normal Boundary Audit] ${id.substring('coopmoves_tests:normal_boundary_'.length)} passed`) : []),
    ...(strongSlap ? strongCases.map(id => `[Strong Slap Audit] ${id.substring('coopmoves_tests:strong_slap_'.length)} passed`) : []),
    ...(strongSlap ? strongBoundaryCases.map(id => `[Strong Boundary Audit] ${id.substring('coopmoves_tests:strong_boundary_'.length)} passed`) : []),
    ...['arm', 'combos', 'inputs', 'clashes', 'watchdog', 'cleanup', 'reentry', 'invalid_input'].map(name => `[Handshake Audit] ${name} passed`),
    ...['ground', 'movement', 'jump', 'mining', 'timeout', 'cleanup', 'targets', 'disabled'].map(name => `[Slap Bury Audit] ${name} passed`)];
const reproduced = ['expired_release', 'frozen_charge', 'handshake', 'missing_waiter', 'mounted', 'null_cancel',
    'partner_cleanup', 'released_fire', 'repeat_release', 'repeat_start', 'reserved_pair', 'spectator'];
const pins = json('audit/pal-distributions.json').releases;
const previousPath = strongWorkflow ? 'audit/strong-slap-current-matrix.json' : strongSlap ? 'audit/normal-facing-current-matrix.json' : normalFacing ? 'audit/perfect-dap-current-matrix.json' : perfect ? 'audit/ready-charge-verification.json' : ready ? 'audit/facing-dap-verification.json' : facing ? 'audit/clean-dap-verification.json' : clean ? 'audit/flair-window-verification.json' : flair ? 'audit/ordinary-dap-timeline-verification.json' : timeline ? 'audit/qte-routing-verification.json' : qte ? 'audit/pose-packet-verification.json' : pose ? 'audit/live-charge-verification.json' : live ? 'audit/charged-dap-verification.json' : 'audit/server-suite-verification.json';
const effectivePreviousPath = ordinarySlap ? 'audit/strong-disconnect-current-matrix.json' : strongDisconnect ? 'audit/strong-workflow-current-matrix.json' : previousPath;
const previous = json(effectivePreviousPath);
const liveMarker = 'Bound G charge, unrelated result isolation, pending partner cancellation, rejection and completed tier-1 recovery reached both clients';
const livePhases = {21: 'charge_idle', 22: 'charge_active', 23: 'charge_observer_kept', 24: 'charge_waiting',
    25: 'charge_cancelled_held', 26: 'charge_idle', 27: 'charge_rejected_held', 28: 'charge_idle',
    29: 'charge_active', 30: 'charge_waiting', 31: 'charge_result', 32: 'charge_recovered'};
const liveMarkers = live ? [liveMarker, 'Cooperative movement freeze verified: charge_recovered', ...Object.entries(livePhases).flatMap(([step, action]) =>
    ['AuditHost', 'AuditGuest'].map(name => `[Network Audit] Verified step ${step} on ${name}: ${action}`))] : [];
const posePhases = {33: 'pose_clean', 34: 'pose_clean', 35: 'pose_roundtrip', 36: 'pose_cancelled'};
const poseMarkers = pose ? ['Pose sender ownership, malformed input rejection and legitimate visual relay reached both clients',
    ...Object.entries(posePhases).flatMap(([step, action]) => ['AuditHost', 'AuditGuest'].map(name =>
        `[Network Audit] Verified step ${step} on ${name}: ${action}`))] : [];
const qtePhases = {37: 'qte_idle', 38: 'qte_g_window', 39: 'qte_cleared', 40: 'qte_h_window',
    41: 'qte_cleared', 42: 'qte_timeout_window', 43: 'qte_cleared'};
const qteNetworkMarkers = qte ? ['Shared QTE default-clock G/H completion and timeout cleared both clients with daps disabled',
    ...Object.entries(qtePhases).flatMap(([step, action]) => ['AuditHost', 'AuditGuest'].map(name =>
        `[Network Audit] Verified step ${step} on ${name}: ${action}`))] : [];
const timelinePhases = {44: 'timeline_active', 45: 'timeline_replaced', 46: 'timeline_retained', 47: 'timeline_recovered'};
const timelineNetworkMarkers = timeline ? ['Interrupted ordinary dap preserved both clients replacement animation past the old reset deadline and recovered PAL/first-person state',
    ...Object.entries(timelinePhases).flatMap(([step, action]) => ['AuditHost', 'AuditGuest'].map(name =>
        `[Network Audit] Verified step ${step} on ${name}: ${action}`))] : [];
const flairPhases = {48: 'flair_armed', 49: 'flair_cancelled', 50: 'flair_replaced', 51: 'flair_retained', 52: 'flair_prompt', 53: 'flair_reward'};
const flairNetworkMarkers = flair ? ['Flair prompt cancellation, replacement retention past the old deadline and perfect rewards reached both clients',
    ...Object.entries(flairPhases).flatMap(([step, action]) => ['AuditHost', 'AuditGuest'].map(name =>
        `[Network Audit] Verified step ${step} on ${name}: ${action}`))] : [];
const cleanPhases = {54: 'clean_idle', 55: 'clean_charging', 56: 'clean_waiting', 57: 'clean_hit', 58: 'clean_recovered',
    59: 'clean_hit', 60: 'clean_cancelled', 61: 'clean_retained', 62: 'clean_recovered'};
const cleanNetworkMarkers = clean ? ['Bound G clean-tier PAL playback, default impact/freeze recovery and interrupted pair cancellation reached both clients',
    'Cooperative movement freeze verified: clean_hit', 'Cooperative movement freeze verified: clean_recovered',
    'Cooperative movement freeze verified: clean_cancelled', 'Cooperative movement freeze verified: clean_retained',
    ...Object.entries(cleanPhases).flatMap(([step, action]) => ['AuditHost', 'AuditGuest'].map(name =>
        `[Network Audit] Verified step ${step} on ${name}: ${action}`))] : [];
const facingPhases = {63: 'facing_idle', 64: 'facing_charging', 65: 'facing_waiting', 66: 'facing_started',
    67: 'facing_impact', 68: 'facing_recovered', 69: 'facing_started', 70: 'facing_cancelled', 71: 'facing_retained', 72: 'facing_recovered'};
const facingNetworkMarkers = facing ? ['Bound G facing-perfect roles, native impact, rejected charge reentry, default recovery and interrupted pair cancellation reached both clients',
    ...['facing_started', 'facing_impact', 'facing_recovered', 'facing_cancelled', 'facing_retained'].map(action => `Cooperative movement freeze verified: ${action}`),
    ...Object.entries(facingPhases).flatMap(([step, action]) => ['AuditHost', 'AuditGuest'].map(name =>
        `[Network Audit] Verified step ${step} on ${name}: ${action}`))] : [];
const readyPhases = {73: 'ready_push', 74: 'ready_charge', 75: 'ready_guarded', 76: 'ready_waiting', 77: 'ready_hit',
    78: 'ready_recovered', 79: 'ready_grab', 80: 'ready_rejected', 81: 'ready_grab_released', 82: 'ready_recovered'};
const readyNetworkMarkers = ready ? ['Push-ready bound G handoff, late pose rejection, tier-1 recovery and bound R/G grab-ready rejection restored both clients',
    ...['ready_charge', 'ready_guarded', 'ready_recovered', 'ready_rejected', 'ready_grab_released'].map(action => `Cooperative movement freeze verified: ${action}`),
    ...Object.entries(readyPhases).flatMap(([step, action]) => ['AuditHost', 'AuditGuest'].map(name =>
        `[Network Audit] Verified step ${step} on ${name}: ${action}`))] : [];
const qteConfig = {enableDap: false, enableHighFive: true, enableSlap: true};
function verifyQteConfig(path) {
    const config = json(path);
    if (Object.entries(qteConfig).some(([key, value]) => config[key] !== value)) throw new Error(`Incorrect independent QTE configuration: ${path}`);
    return evidence(path);
}
function verifyDisabledConfig(path) {
    const config = json(path);
    const gates = ['enableGrab', 'enableSpin', 'enableGroundPound', 'enableHighFive', 'enableHighFiveHug',
        'enableDap', 'enableDapHold', 'enablePush', 'enableCatch', 'enableMarioJump', 'enableHeavenDap',
        'enableFallDap', 'enableClap', 'enableKick', 'enableSlap'];
    if (gates.some(gate => config[gate] !== false)) throw new Error(`Incorrect disabled startup configuration: ${path}`);
    return {...evidence(path), disabledGates: gates.length};
}
const perfectPhases = {83: 'perfect_idle', 84: 'perfect_charging', 85: 'perfect_waiting', 86: 'perfect_hit',
    87: 'perfect_recovered', 88: 'perfect_away', 89: 'perfect_hit', 90: 'perfect_cancelled', 91: 'perfect_retained', 92: 'perfect_recovered'};
const perfectNetworkMarker = 'Bound G non-facing perfect, native impact, PAL/first-person/movement recovery and interrupted replacement retention reached both clients';
const perfectNetworkMarkers = perfect ? [perfectNetworkMarker,
    ...Object.entries(perfectPhases).flatMap(([step, action]) => ['AuditHost', 'AuditGuest'].map(name =>
        `[Network Audit] Verified step ${step} on ${name}: ${action}`)),
    ...['perfect_hit', 'perfect_recovered', 'perfect_cancelled', 'perfect_retained'].map(action => `Cooperative movement freeze verified: ${action}`)] : [];
const normalPhases = {93: 'normal_idle', 94: 'normal_charging', 95: 'normal_confirmed', 96: 'normal_hit', 97: 'normal_loop',
    98: 'normal_ending', 99: 'normal_recovered', 100: 'normal_hit', 101: 'normal_cancelled', 102: 'normal_retained', 103: 'normal_recovered'};
const normalMarkers = normalFacing ? ['Bound G and vanilla mutual confirmation, normal hold/release PAL and first-person recovery, partner cancellation and replacement retention reached both clients',
    ...Object.entries(normalPhases).flatMap(([step, action]) => ['AuditHost', 'AuditGuest'].map(role => `[Network Audit] Verified step ${step} on ${role}: ${action}`)),
    ...['normal_hit', 'normal_loop', 'normal_ending', 'normal_recovered', 'normal_cancelled', 'normal_retained'].map(action => `Cooperative movement freeze verified: ${action}`)] : [];
const strongPhases = {104: 'strong_input_idle', 105: 'strong_input_window', 106: 'strong_input_pressed', 107: 'strong_input_clear'};
const strongMarkers = strongSlap ? ['Strong-slap bound G reached the real type-1 QTE and cleared both clients',
    '[Strong Input Audit] Bound G pulse at green age=', '[Strong Input Audit] Bound G pulse observed success=true',
    ...Object.entries(strongPhases).flatMap(([step, action]) => ['AuditHost', 'AuditGuest'].map(role => `[Network Audit] Verified step ${step} on ${role}: ${action}`)),
    ...Object.values(strongPhases).map(action => `Strong role movement verified: ${action}`)] : [];
const networkPhases = ordinarySlap ? 132 : strongWorkflow ? 120 : strongSlap ? 107 : normalFacing ? 103 : perfect ? 92 : ready ? 82 : facing ? 72 : clean ? 62 : flair ? 53 : timeline ? 47 : qte ? 43 : 36;
const matrix = {};
for (const target of ['26.1.2', '26.2', '26.3']) {
    for (const loader of ['neoforge', 'fabric']) {
        const key = `${loader}-${target}`;
        const build = loader === 'fabric' ? `build/fabric/${target}` : target === '26.2' ? 'build' : `build/versions/${target}`;
        const resultPath = `${build}/packaged-audit/result.json`;
        const result = json(resultPath);
        const artifact = result.artifact, sha512 = digest(readFileSync(artifact), 'sha512');
        if (ready) {
            const entries = execFileSync('unzip', ['-Z1', artifact], {encoding: 'utf8'}).split('\n');
            if (entries.some(entry => ['com/cooptest/gametest/', 'com/cooptest/verification/',
                    'com/cooptest/fabric/test/', 'data/coopmoves_tests/'].some(prefix => entry.startsWith(prefix))))
                throw new Error(`Test content leaked into installable mod: ${key}`);
        }
        if (result.minecraft !== target || result.artifactSha512 !== sha512 || result.palSha512 !== pins[target].sha512
                || !result.client || !result.network || !result.developmentMainAndPalRemoved) throw new Error(`Stale packaged result: ${key}`);
        if (pose && result.networkPhases !== networkPhases) throw new Error(`Missing expanded network scenario: ${key}`);
        if (strongDisconnect && !result.strongDisconnectRecovery) throw new Error(`Missing native disconnect recovery profile: ${key}`);
        const native = loader === 'neoforge';
        const profiles = native ? ['GameTestServer', 'ClientVerification', 'NetworkHost', 'NetworkGuest',
            ...(ready ? ['ProtocolDisabled', 'QteIndependent'] : [])] : ['client', 'network-host', 'network-guest'];
        for (const profile of profiles) {
            if (digest(readFileSync(`${build}/packaged-audit/${profile}/mods/${basename(artifact)}`), 'sha512') !== sha512
                    || digest(readFileSync(`${build}/packaged-audit/${profile}/mods/${pins[target].filename}`), 'sha512') !== pins[target].sha512) {
                throw new Error(`Stale installed jars: ${key}/${profile}`);
            }
        }
        const origin = native ? '[Packaged Audit] Origins verified; main and PAL loaded from installable jars'
            : '[Packaged Audit] Origins verified; Fabric mod and PAL loaded from installable jars';
        const proof = {
            result: evidence(resultPath),
            client: evidence(`${build}/packaged-audit/${native ? 'ClientVerification' : 'client'}.log`, [origin,
                '[Client Audit] Completed;', 'Creative inventory opened and rendered', 'Wide/slim inherited clothing transforms verified',
                'Native/extracted camera direction invariant verified', 'PAL handshake animation instance verified',
                'Slap-bury packets, movement freeze and native push-out suppression/recovery verified',
                ...(flair ? ['Slap-bury native delivery fence observed: true', 'Slap-bury native delivery fence observed: false'] : []),
                ...(pose ? ['Malformed pose/animation/progress ignored through callbacks and fenced native transport'] : [])]),
            host: evidence(`${build}/packaged-audit/${native ? 'NetworkHost' : 'network-host'}.log`, [origin,
                '[Network Audit] PASS:', '[Network Audit] COMPLETE on host',
                'Directional handshake input, streak, movement freeze and cancellation reached both clients',
                'Aerial slap burial, bound jump escape and creative mining rescue reached both clients', ...liveMarkers, ...poseMarkers, ...qteNetworkMarkers, ...timelineNetworkMarkers, ...flairNetworkMarkers, ...cleanNetworkMarkers, ...facingNetworkMarkers, ...readyNetworkMarkers, ...perfectNetworkMarkers, ...normalMarkers, ...strongMarkers]),
            guest: evidence(`${build}/packaged-audit/${native ? 'NetworkGuest' : 'network-guest'}.log`, [origin, '[Network Audit] COMPLETE on guest',
                ...(live ? ['Cooperative movement freeze verified: charge_recovered'] : []),
                ...(facing ? ['Cooperative movement freeze verified: facing_impact', 'Cooperative movement freeze verified: facing_recovered'] : []),
                ...(ready ? ['Cooperative movement freeze verified: ready_charge', 'Cooperative movement freeze verified: ready_rejected',
                    'Cooperative movement freeze verified: ready_recovered'] : []),
                ...(perfect ? ['perfect_hit', 'perfect_recovered', 'perfect_cancelled', 'perfect_retained'].map(action => `Cooperative movement freeze verified: ${action}`) : [])])
        };
        if (native) {
            if (!result.server || result.requiredTests !== requiredTests || result.modTests !== cases.length || result.codecRoundTrips !== 175) {
                throw new Error(`Incomplete native suite: ${key}`);
            }
            if (ready && (!result.packagedStartupProfiles || result.disabledGates !== 15
                    || result.disabledRequiredTests !== 1 || result.qteIndependentRequiredTests !== qteCases.length))
                throw new Error(`Incomplete packaged native startup profiles: ${key}`);
            if (ready) {
                const serverResultPath = `${build}/packaged-audit/server-result.json`;
                const serverResult = json(serverResultPath);
                if (serverResult.minecraft !== target || serverResult.artifactSha512 !== sha512
                        || serverResult.palSha512 !== pins[target].sha512 || serverResult.requiredTests !== requiredTests
                        || serverResult.modTests !== cases.length || serverResult.codecRoundTrips !== 175
                        || serverResult.disabledGates !== 15 || serverResult.disabledRequiredTests !== 1
                        || serverResult.qteIndependentRequiredTests !== qteCases.length || !serverResult.packagedStartupProfiles
                        || !serverResult.developmentMainAndPalRemoved) throw new Error(`Stale native server result: ${key}`);
                proof.serverResult = evidence(serverResultPath);
            }
            proof.server = evidence(`${build}/packaged-audit/GameTestServer.log`, [...commonMarkers, origin]);
            if (facing) proof.enabledXml = xmlEvidence(`${build}/packaged-audit/GameTestServer/results.xml`, [...cases, 'minecraft:always_pass']);
            proof.disabled = evidence(ready ? `${build}/packaged-audit/ProtocolDisabled.log`
                : `/private/tmp/dap-${profilePrefix}-neo${target.replaceAll('.', '')}-disabled.log`,
                [ready ? origin : 'BUILD SUCCESSFUL', 'Packet codecs verified: 175', 'All 1 required tests passed',
                    'Standalone sit command, receiver and maintenance verified; enableDap=false',
                    ...(live ? ['[Charged Dap Audit] Disabled server acknowledged charge start/release'] : []),
                    ...(qte ? ['[QTE Routing Audit] Shared receiver registered; enableDap=false'] : [])]);
            proof.disabledXml = xmlEvidence(ready ? `${build}/packaged-audit/ProtocolDisabled/results.xml`
                : `${build}/run-${target}/protocol-disabled/protocol-results.xml`, ['coopmoves_tests:packet_codecs']);
            if (ready) proof.disabledConfig = verifyDisabledConfig(`${build}/packaged-audit/ProtocolDisabled/config/coopmoves.json`);
            if (qte) {
                proof.qteIndependent = evidence(ready ? `${build}/packaged-audit/QteIndependent.log`
                    : `/private/tmp/dap-${profilePrefix}-neo${target.replaceAll('.', '')}-independent.log`,
                    [ready ? origin : 'BUILD SUCCESSFUL', `All ${qteCases.length} required tests passed`,
                        '[QTE Routing Audit] Shared receiver registered; enableDap=false', ...qteMarkers]);
                proof.qteIndependentXml = xmlEvidence(ready ? `${build}/packaged-audit/QteIndependent/results.xml`
                    : `${build}/run-${target}/qte-independent/qte-results.xml`, qteCases);
                proof.qteIndependentConfig = verifyQteConfig(ready ? `${build}/packaged-audit/QteIndependent/config/coopmoves.json`
                    : `${build}/run-${target}/qte-independent/config/coopmoves.json`);
            }
        } else {
            const serverBase = `${build}/packaged-server-audit`;
            const server = json(`${serverBase}/result.json`);
            if (server.artifactSha512 !== sha512 || server.palSha512 !== pins[target].sha512 || server.enabledRequiredTests !== requiredTests
                    || server.modTests !== cases.length || server.codecRoundTrips !== 175 || server.disabledGates !== 15
                    || server.disabledRequiredTests !== 1 || !server.dedicatedServer || !server.developmentMainAndPalRemoved
                    || !server.exactXmlCaseSetsVerified) throw new Error(`Incomplete Fabric suite: ${key}`);
            proof.serverResult = evidence(`${serverBase}/result.json`);
            const serverOrigin = '[Fabric Server Audit] Dedicated-server origins and classpath verified';
            proof.server = evidence(`${serverBase}/enabled.log`, [...commonMarkers, serverOrigin,
                `[Fabric Server Audit] Shared test functions registered: ${cases.length}`]);
            proof.disabled = evidence(`${serverBase}/disabled.log`, [serverOrigin, 'Packet codecs verified: 175',
                'All 1 required tests passed', 'Standalone sit command, receiver and maintenance verified; enableDap=false',
                ...(live ? ['[Charged Dap Audit] Disabled server acknowledged charge start/release'] : []),
                ...(qte ? ['[QTE Routing Audit] Shared receiver registered; enableDap=false'] : [])]);
            proof.enabledXml = xmlEvidence(`${serverBase}/enabled/reports/results.xml`, [...cases, 'minecraft:always_pass']);
            proof.disabledXml = xmlEvidence(`${serverBase}/disabled/reports/results.xml`, ['coopmoves_tests:packet_codecs']);
            if (ready) proof.disabledConfig = verifyDisabledConfig(`${serverBase}/disabled/config/coopmoves.json`);
            if (qte) {
                if (server.qteIndependentRequiredTests !== qteCases.length
                    || Object.entries(qteConfig).some(([key, value]) => server.qteIndependentConfig[key] !== value)) throw new Error(`Missing QTE startup profile: ${key}`);
                proof.qteIndependent = evidence(`${serverBase}/qte-independent.log`,
                    [serverOrigin, `All ${qteCases.length} required tests passed`,
                        '[QTE Routing Audit] Shared receiver registered; enableDap=false', ...qteMarkers]);
                proof.qteIndependentXml = xmlEvidence(`${serverBase}/qte-independent/reports/results.xml`, qteCases);
                proof.qteIndependentConfig = verifyQteConfig(`${serverBase}/qte-independent/config/coopmoves.json`);
            }
            for (const profile of qte ? ['enabled', 'disabled', 'qte-independent'] : ['enabled', 'disabled']) {
                if (digest(readFileSync(`${serverBase}/${profile}/mods/${basename(artifact)}`), 'sha512') !== sha512
                    || digest(readFileSync(`${serverBase}/${profile}/mods/${pins[target].filename}`), 'sha512') !== pins[target].sha512) throw new Error(`Stale server jar: ${key}`);
            }
        }
        if (ready && readFileSync(proof.server.path, 'utf8').includes('[Flair Boundary Audit]'))
            throw new Error(`Forced test stall enabled in ordinary packaged profile: ${key}`);
        if (ready) {
            const acknowledgements = readFileSync(proof.host.path, 'utf8').split(/\r?\n/);
            for (const step of [78, 82]) for (const role of ['AuditHost', 'AuditGuest']) {
                const line = acknowledgements.find(value => value.includes(`Verified step ${step} on ${role}: ready_recovered;`));
                if (!line?.endsWith(', pal=/')) throw new Error(`PAL remained active after readiness recovery: ${key}/${role}/${step}`);
            }
        }
        if (perfect) {
            const serverText = readFileSync(proof.server.path, 'utf8');
            if (!serverText.includes("Running test environment 'coopmoves_tests:qte_configuration'"))
                throw new Error(`QTE configuration fixtures did not run separately: ${key}`);
            if (/\[Perfect Reentry Trace\].*enableDap=false/.test(serverText))
                throw new Error(`QTE configuration still interfered with perfect reentry: ${key}`);
            if ([proof.host.path, proof.guest.path].some(path => readFileSync(path, 'utf8').includes('[Flair Clock Audit]')))
                throw new Error(`Forced slow-client probe enabled in ordinary packaged profile: ${key}`);
            const acknowledgements = readFileSync(proof.host.path, 'utf8').split(/\r?\n/);
            for (const step of [87, 92]) for (const role of ['AuditHost', 'AuditGuest']) {
                const line = acknowledgements.find(value => value.includes(`Verified step ${step} on ${role}: perfect_recovered;`));
                if (!line?.includes('frozen=false, pal=/, anim=NONE/NONE, fp=false, charging=false, key=false'))
                    throw new Error(`Incomplete perfect recovery: ${key}/${role}/${step}`);
            }
        }
        if (normalFacing) {
            if (!readFileSync(proof.server.path, 'utf8').includes("Running test environment 'coopmoves_tests:normal_facing_configuration'"))
                throw new Error(`Normal configuration fixtures did not run separately: ${key}`);
            evidence(proof.guest.path, ['normal_hit', 'normal_loop', 'normal_ending', 'normal_recovered', 'normal_cancelled', 'normal_retained']
                .map(action => `Cooperative movement freeze verified: ${action}`));
            const host = readFileSync(proof.host.path, 'utf8').split(/\r?\n/);
            for (const step of [99, 103]) for (const role of ['AuditHost', 'AuditGuest']) {
                const line = host.find(value => value.includes(`Verified step ${step} on ${role}: normal_recovered;`));
                if (!line?.includes('frozen=false, pal=/, anim=NONE/NONE, fp=false, charging=false, key=false, faceSession=false'))
                    throw new Error(`Incomplete normal-facing recovery: ${key}/${role}/${step}`);
            }
        }
        if (strongSlap) {
            const serverText = readFileSync(proof.server.path, 'utf8');
            for (const environment of ['strong_slap_configuration', 'strong_slap_disabled'])
                if (!serverText.includes(`Running test environment 'coopmoves_tests:${environment}'`)) throw new Error(`Missing strong environment: ${key}/${environment}`);
            evidence(proof.guest.path, Object.values(strongPhases).map(action => `Strong role movement verified: ${action}`));
            const host = readFileSync(proof.host.path, 'utf8').split(/\r?\n/);
            for (const role of ['AuditHost', 'AuditGuest']) {
                const line = host.find(line => line.includes(`Verified step 107 on ${role}: strong_input_clear;`));
                if (!line?.includes('pal=/, anim=NONE/NONE, fp=false, charging=false, key=false, strongFrozen=false, strongLook=false, fusionQte=false'))
                    throw new Error(`Strong control/QTE recovery incomplete: ${key}/${role}`);
            }
        }
        matrix[key] = { artifact, sha512, changedSincePriorServerCheckpoint: previous.matrix[key].sha512 !== sha512,
            requiredTests, modTests: cases.length, builtInTests: 1, chargedDapCases: chargedCases.length,
            ...(pose ? {posePacketCases: poseCases.length, networkPhases, clientMalformedProbeWithDeliveryFence: true} : {}),
            ...(qte ? {qteRoutingCases: qteCases.length, independentQteStartup: {tests: qteCases.length, config: qteConfig, packaged: ready || !native}} : {}),
            ...(timeline ? {ordinaryDapTimelineCases: timelineCases.length, lateResetReplacementProbe: true} : {}),
            ...(flair ? {flairWindowCases: flairCases.length, nativeHudCancellationAndReplacementProbe: true} : {}),
            ...(clean ? {cleanDapCases: cleanCases.length, cleanPairMovementRecoveryProbe: true} : {}),
            ...(facing ? {facingDapCases: facingCases.length, nativeFacingImpactAndRecoveryProbe: true} : {}),
            ...(ready ? {readyChargeCases: readyCases.length, nativeReadinessHandoffAndRejectionRecoveryProbe: true} : {}),
            ...(perfect ? {perfectDapCases: perfectCases.length, perfectBoundaryCases: perfectBoundaryCases.length,
                nativeNonFacingPerfectImpactAndRecoveryProbe: true, qteConfigurationEnvironmentIsolationVerified: true} : {}),
            ...(normalFacing ? {normalFacingCases: normalFacingCases.length, normalBoundaryCases: normalBoundaryCases.length,
                vanillaMutualConfirmationAndHoldReleaseProbe: true} : {}),
            ...(strongSlap ? {strongSlapCases: strongCases.length, strongBoundaryCases: strongBoundaryCases.length,
                nativeType1BoundGAndRoleRecoveryProbe: true} : {}),
            ...(ready ? {testContentExcludedFromInstallableJar: true, forcedBoundaryStallDisabledInFullProfile: true} : {}),
            codecRoundTrips: 175, packagedServerClientNetworkRechecked: true,
            disabledProfile: { gates: 15, tests: 1, packaged: ready || !native }, evidence: proof };
    }
}
const source = createHash('sha256');
for (const path of [...walk('src/main'), ...walk('src/versions'), ...walk('src/gameTest'), ...walk('src/verification'),
        ...walk('fabric/src'), ...walk('scripts'), 'build.gradle', 'fabric/build.gradle', 'gradle.properties',
        'settings.gradle', 'fabric/settings.gradle'].sort()) source.update(path + '\0').update(readFileSync(path)).update('\0');
if (currentPerfect) {
    collectCurrentPerfectEvidence({ matrix, cases, perfectCases, perfectBoundaryCases, pins, previous,
        previousPath: effectivePreviousPath, sourceSha256: source.digest('hex'), evidence, digest, xmlEvidence, normalFacing, strongSlap, strongWorkflow, strongDisconnect, ordinarySlap });
    process.exit(0);
}
const red = evidence('/private/tmp/dap-charge-neo262-red4.log', ['12 required tests failed', 'BUILD FAILED',
    ...reproduced.map(name => `coopmoves_tests:charged_dap_${name} failed`)]);
const liveRed = live ? Object.fromEntries([['observer', 'charge_observer_kept'], ['cancel', 'charge_cancelled_held'],
    ['rejection', 'charge_rejected_held'], ['late-animation', 'charge_rejected_held'], ['pal', 'charge_rejected_held']].map(([name, action]) => [name,
    Object.fromEntries(['host', 'guest'].map(role => [role, evidence(`/private/tmp/dap-live-charge-${name}-red-${role}.log`, ['java.lang.AssertionError: ' + action])]))])) : undefined;
const poseRed = pose ? {
    server: evidence('/private/tmp/dap-pose-packets-red2.log', ['9 required tests failed', 'BUILD FAILED',
        ...['actor_pose', 'actor_progress', 'actor_throw', 'actor_animation', 'pose_ordinals', 'animation_ordinals',
            'progress_values', 'disabled', 'stale_sender'].map(name => `coopmoves_tests:pose_packet_${name} failed`)]),
    client: evidence('/private/tmp/dap-pose-client-red1.log', ['java.lang.ArrayIndexOutOfBoundsException', 'PosePacketClientAudit.receive', 'BUILD FAILED'])
} : undefined;
const qteRed = qte ? {
    runtime: evidence('/private/tmp/dap-qte-red2.log', ['6 required tests failed', 'BUILD FAILED',
        ...['paired', 'solo', 'timeout', 'disabled_routes', 'invalid_input', 'stale_sender'].map(name => `coopmoves_tests:qte_routing_${name} failed`)]),
    disabledBoot: evidence('/private/tmp/dap-qte-disabled-red.log', ['Shared QTE input receiver missing', '1 required tests failed', 'BUILD FAILED']),
    independentBoot: evidence('/private/tmp/dap-qte-independent-red.log', ['8 required tests failed', 'BUILD FAILED',
        ...qteCases.map(id => `${id}: Shared QTE input receiver missing`)])
} : undefined;
let timelineBaseline;
const upstreamRecheckPath = perfect ? 'audit/upstream-recheck-20261130-perfect-final.json' : ready ? 'audit/upstream-recheck-20261130-ready-charge.json' : facing ? 'audit/upstream-recheck-20261130-facing.json' : clean ? 'audit/upstream-recheck-20261130-clean.json' : flair ? 'audit/upstream-recheck-20261130-flair.json' : 'audit/upstream-recheck-20261130-late.json';
if (timeline) {
    const releases = json(upstreamRecheckPath);
    if (!releases.pinnedFilesUnchanged || releases.newerThanPinned.length !== 0) throw new Error('Upstream publications require comparison before this checkpoint');
    const baseline = json('build/timeline-baseline/result.json');
    if (baseline.artifactSha512 !== json('audit/qte-routing-verification.json').matrix['neoforge-26.2'].sha512
        || digest(readFileSync(baseline.artifact), 'sha512') !== baseline.artifactSha512
        || digest(readFileSync(`build/timeline-baseline/mods/${basename(baseline.artifact)}`), 'sha512') !== baseline.artifactSha512
        || baseline.palSha512 !== pins['26.2'].sha512
        || digest(readFileSync(`build/timeline-baseline/mods/${pins['26.2'].filename}`), 'sha512') !== pins['26.2'].sha512
        || !baseline.installableBaseline || !baseline.developmentMainAndPalRemoved
        || baseline.requiredFailures !== 16 || baseline.reproducedCases.length !== 16 || baseline.positiveControls !== 3) throw new Error('Invalid timeline baseline');
    timelineBaseline = {result: evidence('build/timeline-baseline/result.json'), artifactSha512: baseline.artifactSha512,
        reproducedCases: baseline.reproducedCases,
        log: evidence(baseline.log, ['[Packaged Audit] Origins verified', '16 required tests failed',
            ...baseline.reproducedCases.map(name => `coopmoves_tests:dap_timeline_${name} failed`),
            ...[0, 1, 2].map(tier => `[Dap Timeline Audit] complete_tier${tier} passed`)]),
        poseEchoFailure: evidence('/private/tmp/dap-timeline-pose-echo-red-host.log', ['java.lang.AssertionError: timeline_active']),
        handoffRefinement: evidence('/private/tmp/dap-timeline-handoff-red.log', ['2 required tests failed',
            'coopmoves_tests:dap_timeline_charge_handoff failed', 'coopmoves_tests:dap_timeline_partner_handoff failed'])};
}
let flairBaseline;
if (flair) {
    const baseline = json('build/flair-baseline/result.json');
    if (baseline.artifactSha512 !== json('audit/ordinary-dap-timeline-verification.json').matrix['neoforge-26.2'].sha512
        || digest(readFileSync(baseline.artifact), 'sha512') !== baseline.artifactSha512
        || digest(readFileSync(`build/flair-baseline/mods/${basename(baseline.artifact)}`), 'sha512') !== baseline.artifactSha512
        || baseline.palSha512 !== pins['26.2'].sha512
        || digest(readFileSync(`build/flair-baseline/mods/${pins['26.2'].filename}`), 'sha512') !== pins['26.2'].sha512
        || baseline.requiredFailures !== 9 || baseline.reproducedCases.length !== 9 || baseline.positiveControls.length !== 14
        || !baseline.installableBaseline || !baseline.developmentMainAndPalRemoved) throw new Error('Invalid flair baseline');
    const xml = 'build/flair-baseline/results.xml';
    const failedIds = baseline.reproducedCases.map(name => `coopmoves_tests:flair_window_${name}`);
    const query = [`count(//testcase) = ${flairCases.length}`, 'count(//failure) = 9', 'count(//error | //skipped) = 0',
        ...flairCases.map(id => `count(//testcase[@name='${id}']) = 1`),
        ...failedIds.map(id => `count(//testcase[@name='${id}']/failure) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, xml], {encoding: 'utf8'}).trim() !== 'true') throw new Error('Incorrect baseline XML case set');
    flairBaseline = {result: evidence('build/flair-baseline/result.json'), artifactSha512: baseline.artifactSha512,
        reproducedCases: baseline.reproducedCases, positiveControls: baseline.positiveControls, exactCaseSetXml: evidence(xml),
        implementationRefinement: {runtime: 'Initial Fabric 26.2 development bootstrap before ordering correction',
            log: evidence('/private/tmp/dap-flair-fabric262-packaged.log', ['Cannot register handler as no payload type has been registered with name "cooptest:dap_flair_press"', 'BUILD FAILED'])},
        clientHarnessRefinement: {runtime: 'Packaged NeoForge 26.1.2 fixed-ten-client-tick assertion before ordered delivery fencing',
            log: evidence('/private/tmp/dap-flair-bury-fence-red-neo2612.log', ['java.lang.AssertionError: Slap-bury state packet did not arrive']),
            boundedNativeDeliveryFenceReplacedFixedTickAssumption: true, originalStateAndControlAssertionsRetained: true},
        log: evidence(baseline.log, ['[Packaged Audit] Origins verified', '9 required tests failed',
            ...baseline.reproducedCases.map(name => `- coopmoves_tests:flair_window_${name}:`),
            ...baseline.positiveControls.map(name => `[Flair Window Audit] ${name} passed`)])};
}
let cleanBaseline;
if (clean) {
    const baseline = json('build/clean-baseline/result.json');
    if (baseline.artifactSha512 !== json('audit/flair-window-verification.json').matrix['neoforge-26.2'].sha512
        || digest(readFileSync(baseline.artifact), 'sha512') !== baseline.artifactSha512
        || digest(readFileSync(`build/clean-baseline/mods/${basename(baseline.artifact)}`), 'sha512') !== baseline.artifactSha512
        || baseline.palSha512 !== pins['26.2'].sha512
        || digest(readFileSync(`build/clean-baseline/mods/${pins['26.2'].filename}`), 'sha512') !== pins['26.2'].sha512
        || baseline.requiredFailures !== 12 || baseline.reproducedCases.length !== 12 || baseline.positiveControls.length !== 5
        || !baseline.installableBaseline || !baseline.developmentMainAndPalRemoved) throw new Error('Invalid clean baseline');
    const xml = 'build/clean-baseline/results.xml';
    const query = [`count(//testcase) = ${cleanCases.length}`, 'count(//failure) = 12', 'count(//error | //skipped) = 0',
        ...cleanCases.map(id => `count(//testcase[@name='${id}']) = 1`),
        ...baseline.reproducedCases.map(name => `count(//testcase[@name='coopmoves_tests:clean_dap_${name}']/failure) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, xml], {encoding: 'utf8'}).trim() !== 'true') throw new Error('Incorrect clean baseline XML');
    cleanBaseline = {result: evidence('build/clean-baseline/result.json'), artifactSha512: baseline.artifactSha512,
        reproducedCases: baseline.reproducedCases, positiveControls: baseline.positiveControls, exactCaseSetXml: evidence(xml),
        naturalEndClientFailure: {runtime: 'Isolated NeoForge 26.2 development clients after server fixes, before MID_DAP_HIT natural-end first-person cleanup',
            evidence: Object.fromEntries(['host', 'guest'].map(role => [role, evidence(`/private/tmp/dap-clean-fp-red-${role}.log`,
                ['java.lang.AssertionError: clean_recovered', 'frozen=false, pal=/, anim=NONE/NONE, fp=true, charging=false, key=false'])]))},
        log: evidence(baseline.log, ['[Packaged Audit] Origins verified', '12 required tests failed',
            ...baseline.reproducedCases.map(name => `- coopmoves_tests:clean_dap_${name}:`),
            ...baseline.positiveControls.map(name => `[Clean Dap Audit] ${name} passed`)])};
}
let facingBaseline, facingOfficialComparison;
if (facing) {
    const releases = json('audit/upstream-releases.json');
    facingOfficialComparison = Object.fromEntries([
        ['neoforge1211', '2lJ9hXUx', '/private/tmp/dap-official-3.1.1.jar', '/private/tmp/dap-official-decompiled'],
        ['fabric12111', 'vkFpeIGm', '/private/tmp/dap-official-fabric-1.21.11-3.1.0.jar', '/private/tmp/dap-official-fabric12111-mojmap']
    ].map(([variant, id, artifact, directory]) => {
        const pinned = releases.find(release => release.id === id);
        const sha512 = digest(readFileSync(artifact), 'sha512');
        if (!pinned?.files.some(file => file.sha512 === sha512)) throw new Error(`Incorrect official facing source archive: ${variant}`);
        return [variant, {versionId: id, artifact, sha512, decompiledSource: evidence(`${directory}/com/cooptest/FacingDapHandler.java`,
            ['getPlayer(s.p1)', 'PerfectDapFreezePayload(true)', 'sessions.remove(s.p1);',
                'IMPACT_MS = 670L', 'IMPACT_FRAME_MS = 750L', 'ANIM_P2_MS = 4083L'])}];
    }));
    const baseline = json('build/facing-baseline/result.json');
    if (baseline.artifactSha512 !== json('audit/clean-dap-verification.json').matrix['neoforge-26.2'].sha512
        || digest(readFileSync(baseline.artifact), 'sha512') !== baseline.artifactSha512
        || digest(readFileSync(`build/facing-baseline/mods/${basename(baseline.artifact)}`), 'sha512') !== baseline.artifactSha512
        || baseline.palSha512 !== pins['26.2'].sha512
        || digest(readFileSync(`build/facing-baseline/mods/${pins['26.2'].filename}`), 'sha512') !== pins['26.2'].sha512
        || baseline.requiredFailures !== 17 || baseline.reproducedCases.length !== 17 || baseline.positiveControls.length !== 4
        || !baseline.installableBaseline || !baseline.developmentMainAndPalRemoved) throw new Error('Invalid facing baseline');
    const xml = 'build/facing-baseline/results.xml';
    const query = [`count(//testcase) = ${facingCases.length}`, 'count(//failure) = 17', 'count(//error | //skipped) = 0',
        ...facingCases.map(id => `count(//testcase[@name='${id}']) = 1`),
        ...baseline.reproducedCases.map(name => `count(//testcase[@name='coopmoves_tests:facing_dap_${name}']/failure) = 1`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, xml], {encoding: 'utf8'}).trim() !== 'true') throw new Error('Incorrect facing baseline XML');
    facingBaseline = {result: evidence('build/facing-baseline/result.json'), artifactSha512: baseline.artifactSha512,
        reproducedCases: baseline.reproducedCases, positiveControls: baseline.positiveControls, exactCaseSetXml: evidence(xml),
        log: evidence(baseline.log, ['[Packaged Audit] Origins verified', '17 required tests failed',
            ...baseline.reproducedCases.map(name => `- coopmoves_tests:facing_dap_${name}:`),
            ...baseline.positiveControls.map(name => `[Facing Dap Audit] ${name} passed`)])};
}
let readyBaseline;
if (ready) {
    const baseline = json('build/ready-charge-baseline/result.json');
    const failedCases = ['active_push', 'arm_cleanup', 'late_pose', 'mid_push', 'pending_pose',
        'push_complete', 'push_handoff', 'stale_release', 'stale_start'];
    const controlCases = ['normal_control', 'rejected_cooldown', 'rejected_item', 'grab_rejected'];
    const exactNames = (actual, expected) => Array.isArray(actual)
        && JSON.stringify([...actual].sort()) === JSON.stringify([...expected].sort());
    if (baseline.artifactSha512 !== json('audit/facing-dap-verification.json').matrix['neoforge-26.2'].sha512
        || digest(readFileSync(baseline.artifact), 'sha512') !== baseline.artifactSha512
        || digest(readFileSync(`build/ready-charge-baseline/mods/${basename(baseline.artifact)}`), 'sha512') !== baseline.artifactSha512
        || baseline.palSha512 !== pins['26.2'].sha512
        || digest(readFileSync(`build/ready-charge-baseline/mods/${pins['26.2'].filename}`), 'sha512') !== pins['26.2'].sha512
        || baseline.requiredFailures !== 9 || !exactNames(baseline.reproducedCases, failedCases)
        || !exactNames(baseline.positiveControls, controlCases)
        || !baseline.installableBaseline || !baseline.developmentMainAndPalRemoved) throw new Error('Invalid ready-charge baseline');
    const xml = 'build/ready-charge-baseline/results.xml';
    const query = [`count(//testcase) = ${readyCases.length}`, 'count(//failure) = 9', 'count(//error | //skipped) = 0',
        ...readyCases.map(id => `count(//testcase[@name='${id}']) = 1`),
        ...failedCases.map(name => `count(//testcase[@name='coopmoves_tests:ready_charge_${name}']/failure) = 1`),
        ...controlCases.map(name => `count(//testcase[@name='coopmoves_tests:ready_charge_${name}']/failure) = 0`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, xml], {encoding: 'utf8'}).trim() !== 'true') throw new Error('Incorrect ready-charge baseline XML');
    const correctionArtifact = '/private/tmp/dap-before-ready-correction.jar';
    const correctionSha512 = digest(readFileSync(correctionArtifact), 'sha512');
    if (correctionSha512 !== '10cc533527b0ffdb879aef7ab38145f4a153d3e21fb0b0e08bfd126eb79418323a100cbcf48f3398795e7c3825e5c62086c4f626543dff9a8e61cc365f901252')
        throw new Error('Incorrect pre-correction intermediate artifact');
    readyBaseline = {result: evidence('build/ready-charge-baseline/result.json'), artifactSha512: baseline.artifactSha512,
        reproducedCases: baseline.reproducedCases, positiveControls: baseline.positiveControls, exactCaseSetXml: evidence(xml),
        log: evidence(baseline.log, ['[Packaged Audit] Origins verified', '9 required tests failed',
            ...baseline.reproducedCases.map(name => `- coopmoves_tests:ready_charge_${name}:`),
            ...baseline.positiveControls.map(name => `[Ready Charge Audit] ${name} passed`)]),
        clientHandoffFailure: {runtime: 'Isolated NeoForge 26.2 development clients after server handoff fixes, before accepted-acknowledgement PAL/first-person restoration',
            host: evidence('/private/tmp/dap-ready-charge-handoff-red-host.log', ['java.lang.AssertionError: ready_charge', 'charge=true', 'anim=NONE/DAP_CHARGE_IDLE', 'fp=false']),
            guest: evidence('/private/tmp/dap-ready-charge-handoff-red-guest.log')},
        clientCorrectionFailure: {runtime: 'Packaged NeoForge 26.2 after initial-acknowledgement scoping, before duplicate NONE readiness-correction guard',
            artifact: correctionArtifact, artifactSha512: correctionSha512,
            build: evidence('/private/tmp/dap-ready-charge-neo262-packaged3.log', [correctionSha512, 'BUILD FAILED']),
            host: evidence('/private/tmp/dap-ready-charge-correction-red-host.log', ['[Packaged Audit] Origins verified',
                'java.lang.AssertionError: ready_guarded', 'charge=true', 'fp=false', 'pose=NONE/NONE']),
            guest: evidence('/private/tmp/dap-ready-charge-correction-red-guest.log')},
        serverHarnessRefinement: {
            observed: evidence('/private/tmp/dap-ready-charge-fabric262-packaged4.log', ['4 required tests failed',
                'Expired flair retained participants: run_sprint', 'Expired flair retained participants: tier1', 'BUILD FAILED']),
            forcedBoundaryBefore: evidence('/private/tmp/dap-ready-charge-flair-boundary-red2.log',
                ['[Flair Boundary Audit] Stalled after gameplay maintenance for 900ms', '1 required tests failed', 'Expired flair retained participants: tier1', 'BUILD FAILED']),
            forcedBoundaryAfter: evidence('/private/tmp/dap-ready-charge-flair-boundary-green.log',
                ['[Flair Boundary Audit] Stalled after gameplay maintenance for 900ms', 'All 1 required tests passed', 'BUILD SUCCESSFUL']),
            expiryAssertionsWaitOneMaintenanceOpportunity: true, gameplayFlairImplementationUnchanged: true,
            preExpiryInputTimingAndOriginalAssertionsRetained: true,
            testOnlyStallExcludedFromProductionJars: true
        },
        unresolvedQteObservation: {
            runtime: 'An earlier packaged Fabric 26.1.2 network run timed out the H stage after its G stage succeeded',
            build: evidence('/private/tmp/dap-ready-charge-fabric2612-packaged.log', ['BUILD FAILED']),
            host: evidence('/private/tmp/dap-ready-charge-qte2612-red-host.log', ['QTE result/cleanup mismatch: 1/1']),
            guest: evidence('/private/tmp/dap-ready-charge-qte2612-red-guest.log'),
            diagnosticRerun: evidence('/private/tmp/dap-ready-charge-fabric2612-packaged2.log', ['BUILD SUCCESSFUL']),
            diagnosticHost: evidence(perfect ? '/private/tmp/dap-ready-charge-qte2612-green-host.log' : 'build/fabric/26.1.2/packaged-audit/network-host.log', [
                '[QTE Timing Audit] G success; pressed=true/true', '[QTE Timing Audit] H success; pressed=true/true',
                '[QTE Timing Audit] G timeout; pressed=false/false']),
            diagnosticGuest: evidence(perfect ? '/private/tmp/dap-ready-charge-qte2612-green-guest.log' : 'build/fabric/26.1.2/packaged-audit/network-guest.log', [
                '[QTE Timing Audit] Bound G pulse', '[QTE Timing Audit] Bound H pulse']),
            testOnlyTimingDiagnosticsAdded: true, gameplayAndTestClocksUnchanged: true,
            causeEstablished: false, claimedFixed: false
        }
    };
}
let perfectBaseline, perfectOfficialComparison;
if (perfect) {
    const baseline = json('build/perfect-dap-baseline/result.json');
    const failures = ['cleanup', 'position_cancel', 'reentry', 'newer_freeze', 'superseded_animation',
        'missing_player', 'dead', 'spectator', 'dimension', 'stale_actor', 'mount_cancel'];
    const controls = ['complete', 'charge_rejected', 'facing_control'];
    const same = (a, b) => JSON.stringify([...a].sort()) === JSON.stringify([...b].sort());
    if (baseline.artifactSha512 !== previous.matrix['neoforge-26.2'].sha512
        || digest(readFileSync(baseline.artifact), 'sha512') !== baseline.artifactSha512
        || digest(readFileSync(`build/perfect-dap-baseline/mods/${basename(baseline.artifact)}`), 'sha512') !== baseline.artifactSha512
        || baseline.palSha512 !== pins['26.2'].sha512
        || digest(readFileSync(`build/perfect-dap-baseline/mods/${pins['26.2'].filename}`), 'sha512') !== pins['26.2'].sha512
        || baseline.requiredFailures !== 11 || !same(baseline.reproducedCases, failures) || !same(baseline.positiveControls, controls)
        || !baseline.exactXmlCaseSetVerified || !baseline.installableBaseline || !baseline.developmentMainAndPalRemoved)
        throw new Error('Incorrect perfect-dap baseline');
    const path = 'build/perfect-dap-baseline/results.xml';
    const query = [`count(//testcase) = ${perfectCases.length}`, 'count(//failure) = 11', 'count(//error | //skipped) = 0',
        ...perfectCases.map(id => `count(//testcase[@name='${id}']) = 1`),
        ...failures.map(name => `count(//testcase[@name='coopmoves_tests:perfect_dap_${name}']/failure) = 1`),
        ...controls.map(name => `count(//testcase[@name='coopmoves_tests:perfect_dap_${name}']/failure) = 0`)].join(' and ');
    if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, path], {encoding: 'utf8'}).trim() !== 'true')
        throw new Error('Incorrect perfect-dap baseline XML');
    perfectBaseline = {result: evidence('build/perfect-dap-baseline/result.json'), artifact: baseline.artifact,
        artifactSha512: baseline.artifactSha512, reproducedCases: failures, positiveControls: controls,
        exactCaseSetXml: evidence(path), optionalSparkChanceForcedToOne: true,
        log: evidence(baseline.log, ['[Packaged Audit] Origins verified', '11 required tests failed',
            ...failures.map(name => `- coopmoves_tests:perfect_dap_${name}:`),
            ...controls.map(name => `[Perfect Dap Audit] ${name} passed`)])};
    const slowGreenHost = '/private/tmp/dap-perfect-dap-flair-slow-green-host.log';
    const slowGreenText = readFileSync(slowGreenHost, 'utf8');
    for (const role of ['AuditHost', 'AuditGuest']) {
        const age = slowGreenText.split(/\r?\n/).find(line => line.includes(`Verified step 51 on ${role}: flair_retained;`))?.match(/replacementAgeMs=(\d+)/);
        if (!age || +age[1] < 2800) throw new Error(`Insufficient wall-clock flair retention: ${role}`);
    }
    perfectBaseline.flairHarnessRefinement = {
        originalPackagedFailure: evidence('/private/tmp/dap-perfect-dap-flair-red-host.log', [
            '[Packaged Audit] Origins verified', 'java.lang.AssertionError: flair_prompt']),
        before: evidence('/private/tmp/dap-perfect-dap-flair-slow-red-host.log', [
            '[Flair Clock Audit] Retained-state client ticks delayed by 80ms', 'java.lang.AssertionError: flair_retained']),
        after: evidence('/private/tmp/dap-perfect-dap-flair-slow-green.log', ['BUILD SUCCESSFUL']),
        host: evidence(slowGreenHost, ['[Flair Clock Audit] Retained-state client ticks delayed by 80ms',
            'Verified step 53 on AuditHost: flair_reward;', 'Verified step 53 on AuditGuest: flair_reward;',
            '[Network Audit] COMPLETE on host']),
        guest: evidence('/private/tmp/dap-perfect-dap-flair-slow-green-guest.log', [
            '[Flair Clock Audit] Retained-state client ticks delayed by 80ms', '[Network Audit] COMPLETE on guest']),
        clientRetentionMs: 2800, originalGameplayClocksAndAssertionsPreserved: true,
        forcedSlowClientProbeUsesDevelopmentClasses: true
    };
    perfectBaseline.reentryHarnessInterference = {
        before: evidence('/private/tmp/dap-perfect-dap-fabric262-packaged.log', [
            'Retired perfect entry delivered impacts into its replacement: 1/1', 'BUILD FAILED']),
        diagnosticRerun: evidence('/private/tmp/dap-perfect-dap-fabric262-packaged2.log', [
            '[Perfect Reentry Timing] Impact after 151ms', '[Perfect Reentry Timing] Impact after 291ms', 'BUILD SUCCESSFUL']),
        nativeRecurrence: evidence('/private/tmp/dap-perfect-dap-neo2612-reentry-red.log', [
            'Retired perfect entry delivered impacts into its replacement: 0/0']),
        tracedReproduction: evidence('/private/tmp/dap-perfect-dap-qte-interference-red.log', [
            '[Perfect Reentry Trace] 70ms freeze=false; enableDap=false', 'com.cooptest.gametest.QteRoutingTests.ticks',
            'Retired perfect entry delivered impacts into its replacement: 0/0', 'BUILD FAILED']),
        isolatedEnvironment: evidence('src/gameTest/resources/data/coopmoves_tests/test_environment/qte_configuration.json'),
        gameplayAndAssertionClocksUnchanged: true, causeEstablishedForTracedReproduction: true,
        originalOneImpactFailureHadNoRetirementTrace: true,
        globalConfigFixtureSeparatedWithoutWeakeningRegisteredCallbacksOrProductionDisableGate: true
    };
    const classpath = 'build/versions/26.1.2/packaged-audit/NetworkHost/launch-classpath.json';
    const classpathData = json(classpath);
    const resolver = classpathData.netty.filter(library => library.hasAddressResolverGroup);
    if (resolver.length !== 1 || digest(readFileSync(resolver[0].path)) !== resolver[0].sha256)
        throw new Error('Required Minecraft Netty resolver is absent or changed');
    perfectBaseline.unresolvedNettyLoadingObservation = {
        before: evidence('/private/tmp/dap-perfect-dap-neo2612-netty-red-host.log', [
            'NoClassDefFoundError: io/netty/resolver/AddressResolverGroup']),
        laterClasspath: evidence(classpath), requiredResolver: resolver[0],
        laterPackagedRunPassed: true, causeEstablished: false, claimedFixed: false,
        extraOrChangedNettyDependencyAddedToMod: false
    };
    perfectOfficialComparison = Object.fromEntries([
        ['neoforge1211', '/private/tmp/dap-official-decompiled'], ['fabric12111', '/private/tmp/dap-official-fabric12111-mojmap']
    ].map(([variant, directory]) => {
        const referenceFiles = walk(`${directory}/com/cooptest`).filter(path => path.endsWith('.java'));
        const extenderReferences = referenceFiles.flatMap(path => {
            const occurrences = [...readFileSync(path, 'utf8').matchAll(/\bstartStage2Extender\s*\(/g)].length;
            return occurrences ? [{path, occurrences}] : [];
        });
        if (extenderReferences.length !== 1 || extenderReferences[0].occurrences !== 1
                || !extenderReferences[0].path.endsWith('/ChargedDapHandler.java')) throw new Error('Recheck upstream extender entry points');
        return [variant, {archive: facingOfficialComparison[variant],
            source: evidence(`${directory}/com/cooptest/ChargedDapHandler.java`, ['startPerfectDapTier3Animation',
                'elapsed >= 290L && elapsed < 310L', 'elapsed >= 812L', 'elapsed >= 1625L', 'now + 1210L', 'now + 150L']),
            positioning: evidence(`${directory}/com/cooptest/DapPositioning.java`, ['1210L', '1200L']),
            extenderReferences, extenderHasNoDirectProductionCallsInInspectedSources: true}];
    }));
}
writeFileSync(perfect ? 'audit/perfect-dap-verification.json' : ready ? 'audit/ready-charge-verification.json' : facing ? 'audit/facing-dap-verification.json' : clean ? 'audit/clean-dap-verification.json' : flair ? 'audit/flair-window-verification.json' : timeline ? 'audit/ordinary-dap-timeline-verification.json' : qte ? 'audit/qte-routing-verification.json' : pose ? 'audit/pose-packet-verification.json' : live ? 'audit/live-charge-verification.json' : 'audit/charged-dap-verification.json', JSON.stringify({ checked: new Date().toISOString(), sourceSha256: source.digest('hex'),
    upstreamMetadataRecheck: timeline ? evidence(upstreamRecheckPath) : undefined,
    priorCheckpoint: evidence(previousPath), expectedModCases: cases, chargedDapCases: chargedCases,
    preFix: { runtime: 'NeoForge 26.2 development classes before the charged-dap fixes', reproduced, evidence: red }, matrix, fullGameplayParityCertified: false,
    liveCharge: live ? {programmaticBoundGKey: true, socketClients: 2, syntheticObserverPair: true,
        pendingCleanupInvoked: true, serverOnlyCooldownRejection: true, completedTier: 1,
        palChargeAndHitPlayback: true, firstPersonAndMovementRecovery: true, phases: livePhases, preFix: liveRed} : undefined,
    poseProtocol: pose ? {serverCases: poseCases, socketPhases: posePhases, preFix: poseRed,
        identityCheckedForFourC2STypes: true, currentPlayerInstanceRequired: true,
        boundedPoseAndAnimationOrdinals: true, progressDomain: '-1 sentinel or finite [0,1]',
        clientCallbacksAndFencedTransportChecked: true, positiveRelayAndCancellationChecked: true} : undefined,
    sharedQte: qte ? {serverCases: qteCases, socketPhases: qtePhases, preFix: qteRed,
        registrationIndependentOfDaps: true, defaultClockPairedAndSoloServerCases: true,
        liveBoundGAndH: true, defaultClockSuccessAndTimeoutHudClear: true,
        inputDomain: ['G', 'H', 'FAIL'], currentPlayerInstanceRequired: true} : undefined,
    ordinaryDapTimeline: timeline ? {serverCases: timelineCases, socketPhases: timelinePhases, preFix: timelineBaseline,
        completedTiers: [0, 1, 2], capturedVanillaImpactSoundAndCustomResetPackets: true,
        realTimeServerThreadQueue: true, impactDelayMs: 710, resetDelayMs: 1667,
        positioningIdentityAndValidityGuards: true, completionReentryAndTimeoutChecked: true,
        serverPoseAppliedWithoutC2SEcho: true, clientInterruptionUsesSeededTier1AndReplacementVisual: true} : undefined,
    flairWindows: flair ? {serverCases: flairCases, socketPhases: flairPhases, preFix: flairBaseline,
        realTimeServerThreadExpiry: true, pairAndPlayerInstanceOwnership: true,
        originalPreImpactMs: 180, originalPostImpactMs: 340, originalMinimumWindowMs: 520,
        originalTierShakeScalingAndDuration: true, cleanPerfectAndRunBuffAmplifiersAndDurationsChecked: true,
        nativePromptClearAndReplacementObserved: true, inputViaRegisteredPayload: true} : undefined,
    cleanDap: clean ? {serverCases: cleanCases, socketPhases: cleanPhases, preFix: cleanBaseline,
        impactDelayMs: 210, shakeAmount: 1.05, shakeDurationMs: 490, freezeDurationMs: 880,
        serverThreadCues: true, generationOwnedFreezeAndBlockingRelease: true, scopedFlairCleanup: true,
        liveBoundGWithControlledChargeAndReleaseClocks: true, palPerfectDapHitAliasObserved: true,
        nativeMovementFreezeAndFirstPersonRecovery: true, interruptionEntrySeeded: true,
        normalExtenderCompletionControl: true} : undefined,
    facingDap: facing ? {serverCases: facingCases, socketPhases: facingPhases, preFix: facingBaseline, officialComparison: facingOfficialComparison,
        particleImpactDelayMs: 670, nativeImpactFrameDelayMs: 750, auraEndMs: 3500, freezeDurationMs: 4083,
        approachDurationMs: 420, startDistance: 2.5, finalDistance: 1.3,
        serverThreadOwnedLifetime: true, generationOwnedFreezeAndBlockingRelease: true,
        capturedOriginalPlayerInstances: true, chargeReentryRejected: true,
        liveBoundGWithControlledChargeReleaseAndBlackFlashChance: true, bothPalRolesObserved: true,
        nativeImpactTimestampAndMovementFreezeObserved: true, firstPersonAndPalRecovery: true,
        interruptionEntrySeeded: true, wallClockRetentionMs: 4300} : undefined,
    readyCharge: ready ? {serverCases: readyCases, socketPhases: readyPhases, preFix: readyBaseline,
        pushReadyTransitionsToCharge: true, originalGrabCatchReadyExclusionPreserved: true,
        activePushAndStaleSenderRejected: true, latePassivePoseRejectedDuringAcceptedOrPendingCharge: true,
        acceptedHandoffClearsOnlyReadiness: true, unrelatedImmunityJumpAndCooldownHistoryPreserved: true,
        nativeBoundGCompletionAndBoundRGrabReadyRejection: true, pushArmingSeeded: true,
        initialAcceptedAckRestoresMissingOptimisticChargePlayback: true, existingGrabReadyRejectionPlaybackVerified: true,
        duplicateNonePoseCorrectionPreservesTrackedChargePlayback: true,
        officialGrabCatchGate: {
            neoforge: evidence('/private/tmp/dap-official-decompiled/com/cooptest/ChargedDapHandler.java', ['FallCatchHandler.isInCatchReadyMode(uuid)']),
            fabric: evidence('/private/tmp/dap-official-fabric12111-mojmap/com/cooptest/ChargedDapHandler.java', ['FallCatchHandler.isInCatchReadyMode(uuid)'])},
        nativeMovementAndPostInteractionRecoveryObserved: true} : undefined,
    perfectDap: perfect ? {serverCases: perfectCases, boundaryCases: perfectBoundaryCases, socketPhases: perfectPhases,
        preFix: perfectBaseline, officialComparison: perfectOfficialComparison,
        effectDelayMs: 150, optionalSparkDelayMs: 260, secondImpactDelayMs: 290,
        movementReleaseMs: 812, blockingReleaseAndEndWindowOpenMs: 1210, animationResetMs: 1625, releaseExpiryMs: 2410,
        cuesOwnedByOriginalPlayerInstancesAndPairGeneration: true, originalTwoImpactCuesPreserved: true,
        turnAndPositioningWorkScopedToPerfectPair: true, nativePalFirstPersonAndMovementRecovery: true,
        secondSocketEntrySeededForInterruption: true, replacementRetentionMs: 2600,
        extenderPrivateEntryNotPromotedToNewGameplayFeature: true} : undefined,
    limitations: ['Most charged-dap cases invoke registered C2S handlers with native server players in fixture lookup/query lists; the null-cancel case calls its helper directly. They do not open sockets or spawn through the entity manager',
        perfect ? 'Outbound packets are captured for watched charged-dap, pose, QTE, ordinary/clean/facing/perfect timelines, flair and release-boundary fixtures; other server tests discard transport'
            : 'Outbound packets are captured for watched charged-dap, generic-pose, shared-QTE, ordinary-timeline, flair-window and clean-dap fixtures; other server tests discard transport',
        'Base charged_dap tier 0-3 cases establish matching, tier/result delivery and paired positioning-session creation, not completed delayed animations/effects; separate timeline/clean suites cover specified completions',
        'Triple-dap coverage establishes three-player entry, charge cleanup and cooldowns, not full visual/audio playback',
        'Pending timeouts invoke the registered common end-tick callbacks; clocks are adjusted explicitly without sleeping',
        live ? 'Live charged-dap coverage uses programmatic bound-key state, controlled server charge clocks and invoked pending-partner cleanup; the unrelated observer pair uses synthetic UUIDs, not two additional socket players'
            : 'Packaged client/network suites are regression checks for previously exercised features, not live charged-dap playthroughs',
        ...(live ? ['Tier-1 coverage checks result, actual PAL charge/hit playback, both clients animation/first-person cancellation and post-animation/movement recovery, not exact impact audio, knockback strength, damage or every viewpoint'] : []),
        ...(pose ? ['Pose tests validate ownership, current player instance and data domains, not complete per-ability authorization of every valid self-reported animation/pose',
            'Stale-session passing regression replaces the lookup entry with a new same-UUID player; it is not a full reconnect/respawn playthrough. The pre-fix reproduction used a replaced lookup entry before that fixture was strengthened',
            'Malformed tests use syntactically valid encoded payloads with invalid semantic values, not arbitrary byte-stream fuzzing, flooding, or a concurrency stress test'] : []),
        ...(qte ? ['Strong-slap routing uses its real back-facing start but seeds QTE windows; huddle routing seeds an existing session/window. These are not full ability sequences',
            'Headless QTE clock tests invoke registered end-tick callbacks synchronously; the separate two-client QTE scenario uses actual server ticks',
            ready ? 'Independent QTE and disabled-feature startup use dedicated native servers with installable mod/PAL jars on both loaders; the earlier NeoForge checkpoints used development classes'
                : 'Independent QTE startup uses dedicated native servers: development classes on NeoForge, installable mod/PAL jars on Fabric',
            'Live generic QTE tests disable daps at runtime on the host and both clients, seed expected G/H buttons, and use default delay/window clocks and programmatic key state, not physical key events'] : []),
        ...(timeline ? ['Ordinary tier 0-2 server fixtures invoke the real tier methods and positioning tick, then wait actual wall time and count native sound/custom reset packets; they do not verify every particle, damage, knockback or auditory balance',
            'The headless GameTest runner is unthrottled by vanilla; the test mod adds a 1ms tick gate only while real-time tests run, never in integrated clients or production jars',
            'Two-client interruption seeds tier-1 server entry and a SHIELD replacement visual, then waits 45 client ticks past the old reset; it is not a real shield-mechanic activation or physical input sequence',
            'The pose-echo failure log is a development run before the network-pose echo fix, separate from the checksum-pinned packaged timeline/session baseline',
            perfect ? 'Legendary/fire/Heaven/extender deferred effects and unowned positioning callers still need broader ownership/interruption coverage; the queue covers ordinary tiers 0-2, clean, facing-perfect and non-facing perfect'
                : facing ? 'Legacy perfect/legendary/fire/Heaven and extender deferred effects and queued positioning slides/yaw still need broader ownership/interruption coverage; the owned queue covers ordinary tiers 0-2, clean mid-tier and the facing-perfect branch'
                : clean ? 'Perfect/legendary/fire/Heaven and extender deferred effects and queued positioning slides/yaw still need broader ownership/interruption coverage; the owned queue now covers ordinary tiers 0-2 and clean mid-tier'
                : 'Mid/perfect/legendary/fire/Heaven deferred effects and queued positioning slides/yaw still need ownership/interruption coverage; this queue covers ordinary tiers 0-2',
            'Internal positioning callers bind native player instances at creation; the retained UUID-only factory binds on its first tick and is not creation-bound for external callers'] : []),
        ...(flair ? ['Flair tests call real open/openDapRun, registered input and native tick expiry, not full charged-dap/dap-run entry or physical keyboard input',
            'Flair stale-actor/dimension cases replace lookup entries with fixture players; they do not perform actual reconnect, respawn or dimension travel with the same live entity',
            'Flair tier 1-5 checks count success packets and shake values; clean/perfect/run checks assert specified buff amplifiers and durations including the upstream run Speed V burst, not absorption-heart caps, hidden speed effects, leg-boost expiry, every particle, audible mix, blast damage or knockback',
            'Flair two-client checks use seeded long impact delays and real C2S payload input, not the bound raw GLFW key or default-duration reaction latency',
            'Native HUD armed/prompt clock state and local buff delivery are observed, not pixel-by-pixel HUD or camera-shake appearance',
            'Flair post-success shockwave particle threads are unchanged and not pair-owned by this window lifetime fix'] : []),
        ...(clean ? ['Clean server fixtures call the real private tier method, tick positioning, then wait actual wall-clock impact/release deadlines; they do not assert every particle, full auditory balance, blast damage or knockback',
            'Clean dimension/stale-actor tests replace fixture lookup entries, not actual respawn/reconnect or same-entity dimension travel',
            'Clean socket entry uses real bound-key/packet handlers but charge and pending-release clocks are seeded; the perfect window is set to zero to select the non-perfect branch, so it is not a default charge/release timing test',
            'Clean cancellation socket entry invokes the private tier method and uses a SHIELD visual replacement, not a real shield ability activation; a 1200ms wall-clock retention gate exceeds the retired 880ms release deadline',
            'Extender coverage is a normal-completion control plus preservation of its newer freeze against an old clean sequence, not its full QTE entry or ownership of its own 4500ms timer',
            perfect ? 'The dormant old extender retains its prior unowned freeze/timer behavior; clean, facing and non-facing perfect leases carry their pair owner'
                : facing ? 'Legacy perfect/extended freezes retain their prior map behavior; clean and facing leases carry the queue owner, and legacy deferred callbacks still need their own ownership work'
                : 'Legacy perfect/extended freezes retain their prior map behavior; only clean leases carry the queue owner, and legacy deferred callbacks still need their own ownership work'] : []),
        ...(facing ? ['Facing server tests call the public start method and wait actual wall time for completion; approach-only tests adjust the session clock and invalid-state tests invoke native handler ticks',
            'Facing stale-player/dimension cases replace fixture lookup entries; they are not actual reconnect, respawn or same-entity dimension travel',
            'Facing socket entry uses programmatic bound G and real packets, seeded charge/release clocks, a widened perfect window and zero Black Flash chances; the impact, approach and completion timings are unchanged',
            'Facing socket interruption uses public start plus invoked partner cleanup and SHIELD replacement visuals, not a full lifecycle event or real shield ability; it waits 4300ms past the old 4083ms completion',
            'Facing impact coverage observes native sound packets and the real client impact timestamp, not pixel-perfect overlay, every aura particle, auditory balance or exact first-person framing',
            'The separate normal-facing looping/confirm handler and legacy non-facing perfect branch remain outside this completed facing-perfect sequence coverage'] : []),
        ...(ready ? ['Ready-charge server fixtures invoke real registered charge/pose receivers with native test players, seed push arming through its private arm method, and wait real ordinary-dap impact/completion deadlines',
            'Ready-charge stale-player cases replace fixture lookup entries, not actual respawn or reconnect playthroughs',
            'Socket push readiness is seeded through the real arm method; bound G/R use programmatic key state and real packets, with controlled charge clocks, not physical key input or the full 1500ms push-arm input sequence',
            'Ready-charge coverage preserves grab/catch-ready exclusion and specified readiness bookkeeping; full push-launch physics, catch execution, high-five readiness overlaps and every other simultaneous ability remain outside this milestone',
            'The early draft incorrectly expected grab/catch-ready to hand off; source inspection corrected that assumption. Only the finalized thirteen-case packaged baseline supports the nine-failure/four-control claim',
            'The missing charge-playback failure is a separate development run after server fixes, not a packaged-server baseline failure; grab-ready rejection recovered after the acknowledgement fix and needed no additional cancellation rewrite',
            'A forced 900ms test-only post-maintenance stall reproduces the flair assertion race; only post-expiry assertions wait one further game tick. It is not a gameplay timer change or a general lag/stress certification',
            'An earlier Fabric 26.1.2 H-key QTE timed out; a diagnostic rerun passed unchanged clocks and key-pulse behavior. Its failed logs are retained, its cause is unconfirmed, and it is not claimed fixed',
            'NeoForge server-only refresh can update the three headless profiles while retaining client/network evidence for the identical installable JAR; the collector checks both results and every installed mod/PAL hash'] : []),
        'Other perfect/legendary/fire/Heaven/combo branches, broader feature branches, full lifecycle playthroughs, physical input, optional add-ons and cross-loader multiplayer remain unverified',
        ...(perfect ? ['The fourteen perfect-dap baseline cases call the private production tier selector; their optional spark chance is forced to one. Five additional timing/release/turn cases were not part of the eleven-failure/three-control baseline',
            'An opt-in 80ms-per-client-tick development probe reproduces the flair fixture clock mismatch; wall-clock retention fixes that helper without changing gameplay delays. The forced probe is disabled in the normal packaged matrix',
            'Re-entry failures were traced on Fabric 26.3 to QTE fixtures disabling daps and ticking unrelated active timelines; QTE fixtures now run in a separate no-op environment, preserving real registered callbacks and production disable behavior. The earlier untraced one-impact failure is consistent with this mechanism but did not capture its retirement stack',
            'Perfect socket entry uses actual bound G with seeded charge/release clocks, disabled Black Flash replacement rolls and hand-overlap geometry outside the facing-perfect angle. The second interruption entry calls the real tier selector directly',
            'The initial charge-handoff test wrongly expected G during the original blocking window; it was corrected to a passing rejection control before the packaged baseline. The first socket draft used non-overlapping hands and was corrected without changing gameplay reach rules',
            'Original perfect impact, spark and release delays now start after positioning completes; far/delayed positioning and all airborne/underwater/shockwave physics still need broader live coverage',
            'Only perfect-owned queued turns/slides/release windows are scoped here. Other DapPositioning callers, the legendary/fire/Heaven paths and general lag/packet-loss stress remain open',
            'No direct extender starter calls were found in the two decompiled official source inventories; that is not proof about reflective third-party calls. Its dormant private implementation remains unchanged'] : []),
        ...(perfect ? ['One earlier NeoForge 26.1.2 packaged host failed loading Minecraft Netty AddressResolverGroup. The later snapshot contains the expected resolver class and the rerun passes; no dependency change was made, and that earlier class-loading cause is not claimed resolved'] : []),
        'Development loader launchers were used with installable mod/PAL jars, not a production Prism installer']
}, null, 2) + '\n');
console.log(`Verified ${perfect ? `${perfectCases.length} perfect-dap and ${perfectBoundaryCases.length} perfect-boundary, ` : ''}${ready ? `${readyCases.length} ready-charge, ` : ''}${facing ? `${facingCases.length} facing-dap, ` : ''}${clean ? `${cleanCases.length} clean-dap, ` : ''}${flair ? `${flairCases.length} flair-window, ` : ''}${timeline ? `${timelineCases.length} ordinary-timeline, ` : ''}${qte ? `${qteCases.length} shared-QTE, ` : ''}${pose ? `${poseCases.length} generic-pose and ` : ''}${chargedCases.length} charged-dap cases within ${requiredTests} tests on all six packaged profiles${live ? ', including live bound-key/recovery phases' : ''}`);
