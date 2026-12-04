import { readFileSync, writeFileSync, existsSync, mkdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { extname } from 'node:path';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const digest = value => createHash('sha256').update(value).digest('hex');
mkdirSync('.audit-cache/objects', { recursive: true });
function preserve(path) {
    const bytes = readFileSync(path), sha256 = digest(bytes), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) writeFileSync(storedPath, bytes, { flag: 'wx' });
    if (digest(readFileSync(storedPath)) !== sha256) throw new Error(`Corrupt retained object: ${storedPath}`);
    return { path, storedPath, sha256, bytes: bytes.length };
}
const redPath = 'audit/ordinary-slap-front-recovery-red.json', red = json(redPath);
for (const proof of Object.values(red.evidence)) if (digest(readFileSync(proof.storedPath)) !== proof.sha256) throw new Error('Retained front-slap failure changed');
for (const [role, fp] of [['host', true], ['guest', false]]) {
    const log = readFileSync(red.evidence[role].storedPath, 'utf8');
    if (!log.split(/\r?\n/).some(line => line.includes('AssertionError: slap_flow_front_recovered')
        && line.includes(`pal=/, anim=SLAP_FRONT/NONE, fp=${fp}`))) throw new Error('Incorrect front recovery failure');
}
const animation = 'src/main/resources/assets/testcoop/player_animations/slap_front.json';
if (json(animation).animations.slap_front.animation_length !== .875) throw new Error('Front animation length changed');
const client = 'src/main/java/com/cooptest/client/CoopAnimationHandler.java';
const source = readFileSync(client, 'utf8');
if (!/case SLAP_FRONT:\s*case SLAP:/.test(source) || !source.includes('AnimState.SLAP_FRONT ? 18L : 19L')) throw new Error('Missing scoped front completion');
const matrix = {};
for (const loader of ['neoforge', ...process.argv.includes('--fabric') ? ['fabric'] : []]) {
    const root = loader === 'neoforge' ? 'build' : 'build/fabric/26.2';
    const hostPath = `${root}/network-audit/host.log`, guestPath = `${root}/network-audit/guest.log`;
    const host = readFileSync(hostPath, 'utf8'), guest = readFileSync(guestPath, 'utf8');
    for (const marker of ['PASS: focused bound-G weak/front/fish slap workflow', '[Network Audit] COMPLETE on host',
        'Selected native hotbar fish while G remained held', 'Released bound G with native selected fish',
        'Bound G weak/front/fish slaps, native inventory closure/camera/flash/entity and PAL/first-person recovery passed'])
        if (!host.includes(marker)) throw new Error(`Missing native ordinary slap marker: ${loader}/${marker}`);
    if (!guest.includes('[Network Audit] COMPLETE on guest')) throw new Error(`Incomplete guest: ${loader}`);
    for (let phase = 121; phase <= 132; phase++) for (const role of ['AuditHost', 'AuditGuest']) {
        const type = ['weak', 'front', 'fish'][Math.floor((phase - 121) / 4)], stage = ['idle', 'charge', 'hit', 'recovered'][(phase - 121) % 4];
        const lines = host.split(/\r?\n/).filter(line => line.includes(`[Network Audit] Verified step ${phase} on ${role}: slap_flow_${type}_${stage};`));
        if (lines.length !== 1) throw new Error(`Missing/duplicate ordinary slap acknowledgement: ${loader}/${phase}/${role}`);
        const line = lines[0], attacker = role === 'AuditHost';
        const require = markers => { for (const marker of markers) if (!line.includes(marker)) throw new Error(`Missing ${marker}: ${loader}/${phase}/${role}`); };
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
    matrix[`${loader}-26.2`] = { developmentOnly: true, phases: Array.from({ length: 12 }, (_, i) => i + 121),
        naturalChargeAndImpactClocks: true, boundGProgrammatic: true, nativeHotbarSelectionDuringCharge: true,
        nativeVictimInventoryClosureAndCamera: true, nativeFishFlashAndCodAssertedByFixture: true,
        palAndFirstPersonRecovery: true, host: preserve(hostPath), guest: preserve(guestPath) };
}
writeFileSync('audit/ordinary-slap-client-progress.json', JSON.stringify({ checked: new Date().toISOString(),
    scope: 'Focused development two-client ordinary-slap workflow, not an all-six installable matrix',
    fullNewSixTargetPackagedMatrixPassed: false, fullGameplayParityCertified: false,
    frontRecoveryFailure: preserve(redPath), client: preserve(client), animation: preserve(animation),
    fixture: preserve('src/gameTest/java/com/cooptest/gametest/OrdinarySlapNetworkAudit.java'),
    router: preserve('src/gameTest/java/com/cooptest/gametest/NetworkVerification.java'), matrix,
    limitations: ['Development main/Maven PAL classes, not installed mod/PAL archive-origin verification.',
        'Bound G and hotbar selection are programmatic, not physical key events; inventory slots/initial positions are prepared by the fixture.',
        'Fish entry starts empty-handed then switches to a prepared cod while charging; starting G with fish already held is not certified.',
        'Cod existence and flash state are asserted, not pixel-level appearance or acoustic output; salmon/pufferfish/tropical-fish variants remain open.',
        'Actual aerial flight, lifecycle travel, third observers, interruption overlap, packet loss and remaining abilities are not covered.'] }, null, 2) + '\n');
console.log(`Retained focused ordinary-slap workflow on ${Object.keys(matrix).join(', ')}; full packaged matrix remains open.`);
