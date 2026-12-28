import { readFileSync, writeFileSync, copyFileSync, existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename, extname } from 'node:path';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error('Changed retained shield evidence');
    return { path, storedPath, sha256 };
}
function retained(value) {
    if (!value || typeof value !== 'object') return;
    if (value.storedPath && hash(value.storedPath) !== value.sha256) throw new Error('Changed retained evidence');
    for (const child of Object.values(value)) retained(child);
}
const parentPath = 'dist/3.1.1-port.2/sit-core-matrix.json', parent = json(parentPath); retained(parent);
if (process.argv.includes('--storage-negative')) {
    const path = 'dist/3.1.1-port.2/shield-storage-stall.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Storage stall is already frozen');
    const dump = '/private/tmp/coopmoves-shield-storage-stall.json', log = `${base}/Shield-combatHost.log`, text = readFileSync(dump, 'utf8');
    if (!text.includes('BsdNativeDispatcher.getfsstat') || !text.includes('LevelStorageSource$LevelStorageAccess.estimateDiskSpace')
        || readFileSync(log, 'utf8').includes('[Shield Input] Listening')) throw new Error('Wrong live storage stall');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), dump: retain(dump), log: retain(log),
        artifact: retain(`${base}/Shield-combatHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`),
        source: ['src/gameTest/java/com/cooptest/gametest/mixin/AuditWorldStorageMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditSystemStorageMixin.java'].map(retain),
        scope: 'Read-only jcmd dump captures live Render thread in vanilla estimateDiskSpace -> Files.getFileStore -> macOS BsdNativeDispatcher.getfsstat before opening the fixture world. No gameplay started. Opt-in pre-existing test-only local-space query preserves the usable-space guard, avoids global mount enumeration and is absent from shipped JARs. Not an attribution of other earlier untraced loader stalls.' }, null, 2) + '\n');
    console.log('Retained live vanilla/macOS mount-enumeration wait'); process.exit(0);
}
if (process.argv.includes('--fixture-negative')) {
    const path = 'dist/3.1.1-port.2/shield-arrow-fixture-negative.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Arrow fixture negative is already frozen');
    const logs = ['Host', 'Guest'].map(role => `${base}/Shield-combat${role}.log`), host = readFileSync(logs[0], 'utf8');
    const artifact = `${base}/Shield-combatHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`;
    if (hash(artifact, 'sha512') !== parent.matrix['neoforge-26.2'].sha512 || !host.includes('Invalid weapon firing an arrow')
        || !host.includes('Verified phase 4 on AuditGuest:') || !host.includes('health=16.0, expectedHealth=16.0') || host.includes('[Shield Input] PASS:'))
        throw new Error('Wrong shield fixture negative');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), artifact: retain(artifact), logs: logs.map(retain),
        source: ['src/gameTest/java/com/cooptest/gametest/ShieldInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditShieldDamageMixin.java'].map(retain),
        scope: 'Unchanged NeoForge 26.2 JAR already completes native shield entry, paired PAL/first-person and real four-damage zombie-attack redirection (carrier20, shield16). The test arrow constructor receives ItemStack.EMPTY as firing weapon, which vanilla rejects before any arrow is spawned. This is a fixture construction error, not a gameplay failure; retry uses a normal bow stack without changing the production JAR.' }, null, 2) + '\n');
    console.log('Retained invalid firing-weapon fixture and native melee positive'); process.exit(0);
}
const controlPath = 'dist/3.1.1-port.2/shield-arrow-fixture-negative.json'; retained(json(controlPath));
const storagePath = 'dist/3.1.1-port.2/shield-storage-stall.json'; retained(json(storagePath));
const matrix = {};
for (const target of process.argv.includes('--all') ? ['26.1.2', '26.2', '26.3'] : ['26.2']) for (const loader of ['neoforge', 'fabric']) {
    const nf = loader === 'neoforge', key = `${loader}-${target}`, previous = parent.matrix[key];
    const base = nf ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
    const network = `${base}/packaged-audit`, pal = json('audit/pal-distributions.json').releases[target];
    const artifact = retain(`${base}/libs/coopmod${nf ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), sha512 = hash(artifact.storedPath, 'sha512');
    if (sha512 !== previous.sha512 || artifact.sha256 !== previous.artifact.sha256) throw new Error('Shield validation changed production');
    const resultPath = `${network}/Shield-combat-result.json`, result = json(resultPath);
    if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
        || result.clients !== 2 || !result.survival || !result.nativeGrabAndLmb || !result.nativeMobAttack || !result.worldTickedArrow
        || result.clocksSeeded !== false || result.grabOrShieldStateSeeded !== false || result.localStorageProbe !== true
        || JSON.stringify(result.phases) !== '[1,2,3,4,5,6,7,8]') throw new Error('Wrong native shield producer');
    const names = nf ? ['Shield-combatHost', 'Shield-combatGuest'] : ['Shield-combat-host', 'Shield-combat-guest'];
    const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
    if (!host.includes('[Audit Runtime] World-local usable bytes=') || !host.includes('original low-space guard retained')) throw new Error('Local-space fixture guard missing');
    const damage = [...host.matchAll(/\[Shield Input\] Damage: (\{[^\n]+\})/g)].map(match => JSON.parse(match[1]));
    const expected = [[3, 'AuditHost', true, false, 20, true], [3, 'AuditGuest', true, false, 20, false],
        [5, 'AuditHost', false, true, 20, true], [5, 'AuditGuest', false, true, 16, false], [6, 'AuditHost', true, false, 20, false]];
    if (damage.length !== expected.length || damage.some((row, i) => row.amount !== 4 || row.worldProjectile !== row.projectile
        || JSON.stringify([row.phase, row.target, row.melee, row.projectile, row.beforeHealth, row.shieldMode]) !== JSON.stringify(expected[i]))) throw new Error(`Wrong native shield damage: ${key}`);
    if (!host.includes('[Shield Input] PASS:') || !host.includes('Native zombie attack at phase 3: false') || !host.includes('Native zombie attack at phase 6: true')
        || [...host.matchAll(/\[Shield Input\] Spawned native arrow:/g)].length !== 1) throw new Error('Missing native combat/ordinary control');
    for (const role of ['AuditHost', 'AuditGuest']) {
        const phases = [...host.matchAll(new RegExp(`\\[Shield Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
        if (JSON.stringify(phases) !== '[-2,-1,1,2,3,4,5,6,7,8]') throw new Error('Missing ordered native shield phases');
        const line = phase => host.split('\n').find(value => value.includes(`Verified phase ${phase} on ${role}:`));
        if (Number(line(-1).match(/groundedTicks=(\d+)/)?.[1] ?? 0) < 10) throw new Error('Missing grounded preflight');
        for (const phase of [1, 2, 3, 4, 5, 6, 7, 8]) {
            const value = line(phase), isHost = role === 'AuditHost', expectedHealth = isHost ? phase >= 7 ? 16 : 20 : phase >= 5 ? 12 : phase >= 4 ? 16 : 20;
            if (!value.includes(`health=${expectedHealth}.0, expectedHealth=${expectedHealth}.0`) || !value.includes('frozen=false')
                || Number(value.match(/observedTicks=(\d+)/)?.[1] ?? 0) < 4) throw new Error('Wrong local health/PAL observations');
            if ([3, 4, 5].includes(phase) && (!value.includes('shield=true, carried=false, pal=[hold_shield, shield], firstPerson=true')
                || !value.includes('states=[HOLD_SHIELD, SHIELD]'))) throw new Error('Missing paired shield playback through damage');
            if ([2, 6, 7].includes(phase) && !value.includes(`shield=false, carried=true, pal=[grab_holding, ], firstPerson=${isHost}`)) throw new Error('Missing carry/exit role recovery');
            if (phase === 8 && (!value.includes('shield=false, carried=false, pal=[, ], firstPerson=false, frozen=false')
                || !value.includes('inputChecked=true'))) throw new Error('Shield/drop retained visual/input state');
        }
    }
    const installs = names.map((name, i) => {
        const logPath = `${network}/${name}.log`, text = readFileSync(logPath, 'utf8');
        const mod = `${network}/${name}/mods/${basename(artifact.path)}`, library = `${network}/${name}/mods/${pal.filename}`;
        if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512 || !text.includes('[Packaged Audit] Origins verified')
            || !text.includes(`[Shield Input] COMPLETE on ${i ? 'guest' : 'host'}`) || /AssertionError|#@!@# Game crashed!/.test(text)) throw new Error('Wrong native shield install or completion');
        return { mod: retain(mod), pal: retain(library), log: retain(logPath) };
    });
    const server = json(previous.serverResult.storedPath);
    if (server.artifactSha512 !== sha512 || server.palSha512 !== pal.sha512 || (server.requiredTests ?? server.enabledRequiredTests) !== 403
        || server.codecRoundTrips !== 176 || server.disabledRequiredTests !== 1 || server.qteIndependentRequiredTests !== 8) throw new Error('Wrong inherited server provenance');
    matrix[key] = { artifact, sha512, productionUnchanged: true, result: retain(resultPath), damage, installs,
        inheritedServerResult: previous.serverResult, inheritedServerProfiles: previous.profiles };
}
writeFileSync('dist/3.1.1-port.2/shield-combat-core-matrix.json', JSON.stringify({ checkedAt: new Date().toISOString(), matrix,
    precedingCheckpoint: retain(parentPath), fixtureNegative: retain(controlPath), storageStall: retain(storagePath),
    fixtureSetupAdaptation: '26.1.2/26.2 runs use the direct setInvulnerable(false) setup call. The 26.3 compile requires the existing EntityActions.invulnerable adapter, which calls setPermanentlyInvulnerable there and the original setter on older targets. Only initial fixture setup changes, not gameplay or the observed protocol/health oracles. Those four earlier runs are not relabelled as recompilations of this final fixture source.',
    source: ['src/gameTest/java/com/cooptest/gametest/ShieldInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditShieldDamageMixin.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditDapInputMixin.java', 'src/gameTest/java/com/cooptest/gametest/NeoForgeGameTestBootstrap.java',
        'fabric/src/gametest/java/com/cooptest/fabric/test/FabricNetworkVerification.java', 'src/gameTest/resources/coopmoves.tests.storage.mixins.json',
        'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-shield-progress.mjs',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditWorldStorageMixin.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditSystemStorageMixin.java',
        'src/main/java/com/cooptest/GrabMechanic.java',
        'src/main/java/com/cooptest/platform/EntityActions.java', 'src/versions/26.3/java/com/cooptest/platform/EntityActions.java',
        ...['neoforge1211', 'fabric12111'].map(variant => `.audit-cache/upstream/${variant}-cfr-0.152/com/cooptest/GrabMechanic.java`)].map(retain),
    scope: 'All six exact preceding sit-checkpoint JARs unchanged. Two unarmored Survival socket actors enter native R readiness/partner interaction/LMB shield, observe paired hold_shield/shield PAL and first-person state through a manually-triggered native no-AI helmeted-zombie attack and a world-ticked directed arrow. Real ServerPlayer hurtServer requests show four-damage carrier->shield forwarding; local health transport is checked on each client, carrier20/shield16 then20/12. Native LMB exit honors default cooldown, ordinary zombie hit reduces only carrier to16, R drop retires maps/mount/stand/PAL/first-person and restores input. Native action clocks, grab/shield state and post-setup actor motion not seeded. Prepared terrain/positions, selected difficulty, four-damage NPC attribute and directed arrow/weapon stacks are explicit fixtures, not automatic combat AI, physical input, all damage types/armor/source direction, shield chains/death/lifecycle or acoustic/pixel certification. Existing opt-in test-only world-local usable-space query retains low-space guard after a live vanilla/macOS getfsstat wait; no shipped runtime change. No new production correction. Identical-artifact 403-case/176-codec/disabled/independent-QTE server evidence is inherited, not rerun. Original 1.21.x runtimes not executed.' }, null, 2) + '\n');
console.log(`Collected ${Object.keys(matrix).length} unchanged shield-combat targets`);
