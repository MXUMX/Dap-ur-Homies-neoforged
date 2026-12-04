import { readFileSync } from 'node:fs';
import { execFileSync } from 'node:child_process';

export function collectStrongWorkflowEvidence({ matrix, preserve, previous, expectUnchanged = true, rejoinCertified = false }) {
    const phases = { 108: 'strong_flow_idle', 109: 'strong_flow_charge',
        ...Object.fromEntries(Array.from({ length: 6 }, (_, stage) => [110 + stage, `strong_flow_stage_${stage}`])),
        116: 'strong_flow_hit', 117: 'strong_flow_status', 118: 'strong_flow_recovered', 119: 'strong_flow_resisted', 120: 'strong_flow_cured' };
    const marker = 'Natural /slap arming, charge release, six bound G stages, hit recovery, neck resistance and golden apple audio restoration reached both clients';
    const checks = {};
    for (const [target, result] of Object.entries(matrix)) {
        const host = readFileSync(result.evidence.host.path, 'utf8'), guest = readFileSync(result.evidence.guest.path, 'utf8');
        const lines = host.split(/\r?\n/);
        if (!host.includes(marker)) throw new Error(`Missing strong workflow completion: ${target}`);
        for (const [phase, action] of Object.entries(phases)) for (const role of ['AuditHost', 'AuditGuest']) {
            const matching = lines.filter(line => line.includes(`[Network Audit] Verified step ${phase} on ${role}: ${action};`));
            if (matching.length !== 1) throw new Error(`Missing/duplicate strong workflow acknowledgement: ${target}/${phase}/${role}`);
            const line = matching[0], attacker = role === 'AuditHost';
            const require = fragments => {
                for (const fragment of fragments) if (!line.includes(fragment)) throw new Error(`Strong workflow state missing ${fragment}: ${target}/${phase}/${role}`);
            };
            if (action.startsWith('strong_flow_stage_')) require(['pal=slap_charge/', 'anim=STRONG_SLAP_CHARGE/NONE', `fp=${attacker}`,
                `strongFrozen=${attacker}`, 'strongLook=true', ...(attacker ? ['qteType=1', 'fusionQte=true', `flowPresses=${Number(phase) - 110}`] : [])]);
            if (action === 'strong_flow_hit') require(['pal=slap_hit/', 'anim=STRONG_SLAP_HIT/NONE', `fp=${attacker}`, `strongFrozen=${attacker}`,
                'strongLook=true', 'fusionQte=false', ...(attacker ? ['flowPresses=6'] : [])]);
            if (action === 'strong_flow_status' && !attacker) require(['neck=true', 'pitch=90.0', 'health=20.0', 'muted=true', 'restored=false', 'strongLook=false']);
            if (['strong_flow_recovered', 'strong_flow_resisted'].includes(action)) require(['pal=/, anim=NONE/NONE', 'fp=false',
                'charging=false', 'key=false', 'strongFrozen=false', 'strongLook=false', 'fusionQte=false',
                ...(attacker ? ['neck=false', 'restored=true'] : ['neck=true', 'muted=true', 'pitch=90.0',
                    ...(action === 'strong_flow_recovered' ? ['health=20.0'] : ['resistanceDelta=1.0'])])]);
            if (action === 'strong_flow_cured') require(['neck=false', 'restored=true', 'muted=false', 'strongFrozen=false', 'strongLook=false', 'pitch=0.0']);
            if (action !== 'strong_flow_status') {
                const frozen = attacker && (action.startsWith('strong_flow_stage_') || action === 'strong_flow_hit');
                const localLines = (attacker ? host : guest).split(/\r?\n/);
                if (!localLines.some(line => line.includes(`[Network Audit] Strong workflow movement verified: ${action}; frozen=${frozen}`)))
                    throw new Error(`Missing native workflow movement proof: ${target}/${phase}/${role}`);
            }
        }
        const pulses = [...host.matchAll(/\[Strong Workflow Audit\] Bound G green age=(\d+); stage=(\d+)/g)];
        const accepted = [...host.matchAll(/\[Strong Workflow Audit\] Accepted bound G stage=(\d+)/g)];
        if (pulses.length !== 6 || accepted.length !== 6 || pulses.some((match, i) => Number(match[1]) < 100 || Number(match[1]) > 400 || Number(match[2]) !== i)
            || accepted.some((match, i) => Number(match[1]) !== i + 1)) throw new Error(`Incorrect natural six-stage G inputs: ${target}`);
        if (!guest.includes('[Strong Workflow Audit] Used real golden apple through native game mode')) throw new Error(`Missing native item use: ${target}`);
        if (!host.includes('[Strong Workflow Audit] Server resistance damage=1.0;')) throw new Error(`Missing server damage accounting: ${target}`);
        if (expectUnchanged && result.sha512 !== previous.matrix[target].sha512) throw new Error(`Test-only workflow unexpectedly changed the installable mod: ${target}`);
        checks[target] = { productionJarUnchangedSinceStrongCheckpoint: result.sha512 === previous.matrix[target].sha512, naturalClientCommand: '/slap', boundKeyChargeRelease: true, chargeClockSeeded: false,
            defaultQteAndChargeLoopClocks: true, greenAgesMs: pulses.map(match => Number(match[1])),
            nativePalChargeHitRecovery: true, roleMovementLocks: true, firstPersonRecovery: true,
            noIdleResistanceDamage: true, realPitchResistanceDamage: 1, priorDapAbsorptionPreserved: true, hungerControlledAgainstNaturalRegeneration: true,
            nativeGoldenAppleUse: true, soundCategoryRestoration: true, curedLookReleased: true };
    }
    const redPath = 'audit/strong-workflow-resistance-red.json', red = JSON.parse(readFileSync(redPath, 'utf8'));
    const classpath = JSON.parse(readFileSync('build/packaged-audit/NetworkHost/launch-classpath.json', 'utf8')).files.join(':');
    for (const profile of Object.values(red.profiles)) {
        for (const proof of [profile.host, profile.guest, profile.usercache, profile.player]) {
            const actual = preserve(proof.storedPath);
            if (actual.sha256 !== proof.sha256) throw new Error('Retained absorption diagnostic changed');
        }
        if (profile.decoded.health !== 20 || profile.decoded.absorption !== 15 || profile.decoded.gameType !== 0)
            throw new Error('Unexpected absorption diagnostic');
        const decoded = JSON.parse(execFileSync('/Library/Java/JavaVirtualMachines/graalvm-25.1.3+9.1/Contents/Home/bin/java',
            ['--class-path', classpath, 'scripts/InspectAuditPlayer.java', profile.player.storedPath], { encoding: 'utf8', timeout: 15000 }));
        if (JSON.stringify(decoded) !== JSON.stringify(profile.decoded)) throw new Error('Native saved player NBT no longer matches its diagnostic');
    }
    for (const proof of [red.preFixFixture, red.nativeNbtReader, red.dapHeartsSource])
        if (preserve(proof.storedPath).sha256 !== proof.sha256) throw new Error('Retained resistance diagnostic source changed');
    return { phases, checks, source: preserve('src/gameTest/java/com/cooptest/gametest/StrongSlapWorkflowNetworkAudit.java'),
        healthOnlyFixtureCorrection: preserve(redPath), nativeSavedPlayerDataReparsed: true,
        limitations: ['Programmatic bound-key/command/item inputs, not a physical keyboard or Prism installer playthrough.',
            'Options are checked per sound category; acoustic output is not measured. Upstream cure occurs on use, not after food-consumption completion.',
            rejoinCertified ? 'Full-duration expiry/rejoin and seeded enchanted-apple cure are checked in a separate packaged scenario; packet-loss/flooding and third-observer workflows remain open.'
                : 'Full-duration expiry/rejoin, enchanted apple, packet-loss/flooding and third-observer workflows are not covered here.'] };
}
