import { readFileSync } from 'node:fs';
import { execFileSync } from 'node:child_process';

export function collectOrdinarySlapEvidence({ matrix, cases, previous, preserve, evidence, digest }) {
    const json = path => JSON.parse(readFileSync(path, 'utf8'));
    function recheck(value) {
        if (!value || typeof value !== 'object') return;
        if (value.storedPath && value.sha256 && digest(readFileSync(value.storedPath)) !== value.sha256)
            throw new Error(`Ordinary-slap retained evidence changed: ${value.storedPath}`);
        for (const child of Object.values(value)) recheck(child);
    }
    const core = cases.filter(id => id.startsWith('coopmoves_tests:ordinary_slap_'));
    const boundary = cases.filter(id => id.startsWith('coopmoves_tests:slap_boundary_'));
    if (core.length !== 26 || boundary.length !== 7) throw new Error('Unexpected ordinary-slap server coverage');
    const baselines = {};
    for (const [name, ids, failures] of [['core', core, 21], ['boundary', boundary, 6]]) {
        const path = `audit/ordinary-slap-${name === 'core' ? '' : 'boundary-'}baseline.json`, report = json(path); recheck(report);
        if (report.installableArtifactSha512 !== previous.matrix['neoforge-26.2'].sha512
            || digest(readFileSync(report.artifact.storedPath), 'sha512') !== report.installableArtifactSha512
            || digest(readFileSync(report.installedArtifact.storedPath), 'sha512') !== report.installableArtifactSha512
            || report.failedCases.length !== failures || report.controls.length !== ids.length - failures
            || !json(report.result.storedPath).fixedFailureOracle || digest(readFileSync(report.fixture.path)) !== report.fixture.sha256)
            throw new Error('Incorrect ordinary-slap installable baseline');
        const query = [`count(//testcase) = ${ids.length}`, `count(//failure) = ${failures}`, 'count(//error | //skipped) = 0',
            ...ids.map(id => `count(//testcase[@name='${id}']) = 1`), ...report.failedCases.map(id => `count(//testcase[@name='${id}']/failure) = 1`)].join(' and ');
        if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${query})`, report.xml.storedPath], { encoding: 'utf8' }).trim() !== 'true')
            throw new Error('Incorrect retained ordinary-slap baseline XML');
        evidence(report.log.storedPath, ['[Packaged Audit] Origins verified']);
        baselines[name] = preserve(path);
    }
    const diagnostics = {};
    for (const name of ['initial-fixture-red', 'mounted-fixture-red', 'front-recovery-red', 'floor-fixture-red', 'rejoin-qte-red', 'spin-delivery-red']) {
        const path = `audit/ordinary-slap-${name}.json`, report = json(path); recheck(report); diagnostics[name] = preserve(path);
    }
    const intermittentQte = json('audit/ordinary-slap-rejoin-qte-red.json');
    if (intermittentQte.causeEstablished !== false || intermittentQte.gameplayDefectEstablished !== false
        || !readFileSync(intermittentQte.host.storedPath, 'utf8').includes('Natural strong QTE rejected bound G'))
        throw new Error('Incorrect unresolved reconnect-QTE diagnostic');
    const spinDelivery = json('audit/ordinary-slap-spin-delivery-red.json');
    if (spinDelivery.gameplayDefectEstablished !== false || spinDelivery.actualDeliveryAtAssertionEstablished !== false
        || !readFileSync(spinDelivery.host.storedPath, 'utf8').includes('Spin Yeet / fusion control messages did not reach their client handlers'))
        throw new Error('Incorrect fixed-tick client-delivery diagnostic');
    const floorRed = json('audit/ordinary-slap-floor-fixture-red.json');
    if (floorRed.gameplayDefectEstablished !== false) throw new Error('Floor fixture failure mislabeled as a gameplay defect');
    const floorRetests = {};
    for (const [loader, profile] of Object.entries(floorRed.profiles)) {
        const key = `${loader}-26.2`, target = matrix[key];
        if (!target || target.sha512 !== profile.artifactSha512
            || digest(readFileSync(profile.artifact.storedPath), 'sha512') !== profile.artifactSha512
            || Object.values(profile.installed).some(item => digest(readFileSync(item.storedPath), 'sha512') !== profile.artifactSha512))
            throw new Error(`Floor fixture retest changed the production JAR: ${key}`);
        const oldLog = readFileSync(profile.host.storedPath, 'utf8');
        if (!oldLog.split(/\r?\n/).some(line => line.includes('AssertionError:') && line.includes('slap_flow_weak_hit;')
            && /rider=.*y=80\.00/.test(line) && line.includes('screen=InventoryScreen')))
            throw new Error(`Missing original off-level weak-slap failure: ${key}`);
        const currentLog = readFileSync(target.evidence.host.path, 'utf8');
        for (const type of ['weak', 'front', 'fish']) {
            const marker = `Restored fixture footing after earlier mining rescue; branch=${type}`;
            if (currentLog.split(/\r?\n/).filter(line => line.includes(marker)).length !== 1)
                throw new Error(`Missing fixture footing repair: ${key}/${type}`);
        }
        floorRetests[key] = { unchangedProductionJarSha512: target.sha512, allThreeBranchesPassed: true };
    }
    const fixture = readFileSync('src/gameTest/java/com/cooptest/gametest/OrdinarySlapNetworkAudit.java', 'utf8');
    if (!fixture.includes('world.setBlock(new BlockPos(x, 80, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3)')
        || !fixture.includes('Ordinary slap fixture lost equal-height footing')) throw new Error('Missing isolated floor-fixture guards');
    const red = json('audit/ordinary-slap-front-recovery-red.json');
    for (const [role, fp] of [['host', true], ['guest', false]]) {
        const log = readFileSync(red.evidence[role].storedPath, 'utf8');
        if (!log.split(/\r?\n/).some(line => line.includes('AssertionError: slap_flow_front_recovered')
            && line.includes(`pal=/, anim=SLAP_FRONT/NONE, fp=${fp}`))) throw new Error('Incorrect native front recovery failure');
    }
    const clientPath = 'src/main/java/com/cooptest/client/CoopAnimationHandler.java';
    const visualPath = 'audit/ordinary-slap-visual-spot-check.json', visual = json(visualPath); recheck(visual);
    if (visual.fullGameplayParityCertified !== false || visual.images.length !== 3
        || visual.images.some(item => !item.visuallyInspected || item.width !== 854 || item.height !== 480)
        || Object.entries(visual.profiles).some(([key, value]) => matrix[key] && matrix[key].sha512 !== value.artifactSha512))
        throw new Error('Incorrect limited visual spot-check scope');
    const client = readFileSync(clientPath, 'utf8'), oldClient = readFileSync(red.evidence.preFixClient.storedPath, 'utf8');
    const enumStart = source => { const match = /public (?:static )?enum AnimState/.exec(source); if (!match) throw new Error('Missing animation enum'); return match.index; };
    if (client.slice(enumStart(client)) !== oldClient.slice(enumStart(oldClient))) throw new Error('Animation protocol enum changed');
    if (json('src/main/resources/assets/testcoop/player_animations/slap_front.json').animations.slap_front.animation_length !== .875
        || !/case SLAP_FRONT:\s*case SLAP:/.test(client) || !client.includes('AnimState.SLAP_FRONT ? 18L : 19L'))
        throw new Error('Front completion no longer matches its original asset');

    const cp = json('build/packaged-audit/NetworkHost/launch-classpath.json').files.join(':');
    const entries = path => JSON.parse(execFileSync('/Library/Java/JavaVirtualMachines/graalvm-25.1.3+9.1/Contents/Home/bin/java',
        ['--class-path', cp, 'scripts/InspectAuditJar.java', path], { encoding: 'utf8', timeout: 30000, maxBuffer: 16 * 1024 * 1024 }));
    const roots = ['SlapHandler', 'StrongSlapHandler', 'ChargedDapHandler', 'PlayerCleanupHandler', 'TestCoop', 'client/CoopAnimationHandler']
        .map(name => `com/cooptest/${name}`);
    const expectedAdded = ['com/cooptest/SlapHandler$Impact.class', 'com/cooptest/SlapHandler$LookRelease.class'].sort();
    const checks = {};
    for (const [key, target] of Object.entries(matrix)) {
        if (key === 'neoforge-26.1.2' && digest(readFileSync(spinDelivery.artifact.storedPath), 'sha512') !== target.sha512)
            throw new Error('Spin Yeet delivery retest changed the production JAR');
        const prior = previous.matrix[key], oldEntries = entries(prior.retainedArtifact.storedPath), currentEntries = entries(target.artifact);
        if (digest(readFileSync(prior.retainedArtifact.storedPath), 'sha512') !== prior.sha512 || target.sha512 === prior.sha512)
            throw new Error(`Missing ordinary-slap production change: ${key}`);
        const added = Object.keys(currentEntries).filter(name => !Object.hasOwn(oldEntries, name)).sort();
        const removed = Object.keys(oldEntries).filter(name => !Object.hasOwn(currentEntries, name));
        const changed = Object.keys(oldEntries).filter(name => oldEntries[name] !== currentEntries[name]);
        if (removed.length || JSON.stringify(added) !== JSON.stringify(expectedAdded)
            || changed.some(name => !roots.some(root => name === `${root}.class` || name.startsWith(`${root}$`) && name.endsWith('.class'))))
            throw new Error(`Unrelated ordinary-slap JAR change: ${key}/${changed}/${added}/${removed}`);
        if (oldEntries['com/cooptest/client/CoopAnimationHandler.class'] === currentEntries['com/cooptest/client/CoopAnimationHandler.class']
            || oldEntries['com/cooptest/client/StrongSlapClientHandler.class'] !== currentEntries['com/cooptest/client/StrongSlapClientHandler.class'])
            throw new Error('Incorrect front fix/disconnect preservation');
        const host = readFileSync(target.evidence.host.path, 'utf8');
        if (key !== 'neoforge-26.2' && key !== 'fabric-26.2') evidence(target.evidence.client.path,
            ['Spin Yeet / fusion native delivery fence observed: true', 'Spin Yeet / fusion native delivery fence observed: false',
                'Spin Yeet / fusion control and cancellation delivery verified']);
        evidence(target.evidence.host.path, ['Bound G weak/front/fish slaps, native inventory closure/camera/flash/entity and PAL/first-person recovery passed',
            'Selected native hotbar fish while G remained held', 'Released bound G with native selected fish']);
        for (let phase = 121; phase <= 132; phase++) for (const role of ['AuditHost', 'AuditGuest']) {
            const type = ['weak', 'front', 'fish'][Math.floor((phase - 121) / 4)], stage = ['idle', 'charge', 'hit', 'recovered'][(phase - 121) % 4];
            const lines = host.split(/\r?\n/).filter(line => line.includes(`[Network Audit] Verified step ${phase} on ${role}: slap_flow_${type}_${stage};`));
            if (lines.length !== 1) throw new Error(`Missing/duplicate natural ordinary-slap step: ${key}/${phase}/${role}`);
            const line = lines[0], attacker = role === 'AuditHost';
            const require = markers => { for (const marker of markers) if (!line.includes(marker)) throw new Error(`Missing ${marker}: ${key}/${phase}/${role}`); };
            if (stage === 'idle' || stage === 'charge') {
                if (!/holder=.*y=81\.00.*rider=.*y=81\.00/.test(line))
                    throw new Error(`Unequal native slap fixture footing: ${key}/${phase}/${role}`);
            }
            if (stage === 'idle') require(['pal=/, anim=NONE/NONE, fp=false', `screen=${attacker ? 'none' : 'InventoryScreen'}`]);
            if (stage === 'charge' && attacker) require(['fp=true, charging=true, key=true']);
            if (stage === 'hit') {
                require([`pal=${type === 'front' ? 'slap_front' : 'slap'}/`, `anim=${type === 'front' ? 'SLAP_FRONT' : 'SLAP'}/NONE`,
                    `fp=${attacker}, charging=false, key=false`, 'screen=none']);
                if (!attacker) require([type === 'front' ? 'yaw=135.0' : 'pitch=70.0']);
                if (type === 'fish' && (attacker ? !line.includes('slot=1') : !/fishFlashMs=[1-9]\d*/.test(line))) throw new Error('Missing native fish selection/flash');
            }
            if (stage === 'recovered') require(['pal=/, anim=NONE/NONE, fp=false, charging=false, key=false']);
        }
        checks[key] = { changedClassEntries: changed, addedClassEntries: added, changedSourceFamilies: roots,
            animationProtocolEnumUnchanged: true, strongDisconnectClientUnchanged: true,
            renderedClientSpinDeliveryFenced: key !== 'neoforge-26.2' && key !== 'fabric-26.2',
            naturalChargeAndImpactClocks: true, nativeInventoryClosureAndCamera: true, nativeHotbarFishSwitchAndFlashEntity: true,
            nativePalAndFirstPersonRecovery: true, ordinaryPhases: Array.from({ length: 12 }, (_, i) => i + 121) };
    }
    return { core, boundary, baselines, diagnostics, floorRetests, checks, visualSpotCheck: preserve(visualPath), client: preserve(clientPath),
        fixture: preserve('src/gameTest/java/com/cooptest/gametest/OrdinarySlapNetworkAudit.java'),
        limitations: ['Programmatic bound G and native hotbar selection; fixture inventory/positions are prepared, earlier effects cleared and mining-rescue ground restored before each ordinary branch.',
            'Fish entry starts empty-handed then selects a prepared cod while charging. Starting with a held fish and other raw-fish item variants remain open.',
            'Native camera, inventory closure, fish flash/state/entity and PAL/first-person recovery are checked, not pixel-level appearance or acoustic output.',
            'The front recovery negative is from development NeoForge 26.2 clients; the ownership negatives use a checksum-pinned installable NeoForge 26.2 JAR.',
            'An earlier separate Fabric 26.2 reconnect probe failed at a natural QTE input. Retained raw evidence does not establish its cause or a fix; subsequent passing runs do not erase this intermittent failure.',
            'NeoForge 26.1.2 initially failed a fixed-tick Spin Yeet/fusion client assertion without a delivery fence. Later 26.1.2/26.3 scenes require native fences before the unchanged state assertions; the earlier passing 26.2 scenes used fixed ticks.',
            'Changed-class scope includes nested classes whose debug line tables move with their owning source, not a claim that every listed nested class has a semantic change.',
            'Actual aerial physics, lifecycle travel, observers, input flooding/loss, cross-loader sessions and unrelated abilities remain outside these ordinary-slap probes.'] };
}
