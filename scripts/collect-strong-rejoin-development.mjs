import { readFileSync, writeFileSync, existsSync } from 'node:fs';
import { extname } from 'node:path';
import { createHash } from 'node:crypto';

const sha = bytes => createHash('sha256').update(bytes).digest('hex');
function preserve(path) {
    const bytes = readFileSync(path), sha256 = sha(bytes), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) writeFileSync(storedPath, bytes, { flag: 'wx' });
    if (sha(readFileSync(storedPath)) !== sha256) throw new Error('Corrupt retained rejoin evidence');
    return { path, sha256, storedPath };
}
const hostPath = 'build/network-audit/host.log', guestPath = 'build/network-audit/guest.log';
const host = readFileSync(hostPath, 'utf8'), guest = readFileSync(guestPath, 'utf8');
for (const marker of ['New native ServerPlayer retained original neck expiry;',
    'Original 180000ms status expired without reseeding clocks',
    'Actual strong-slap guest reconnect, unchanged server deadline, full three-minute expiry and native enchanted cure passed',
    '[Network Audit] COMPLETE on host']) if (!host.includes(marker)) throw new Error(`Missing ${marker}`);
for (const marker of ['Guest actually disconnected; native world absent; sound and controls restored',
    'Reconnecting through native ConnectScreen to loopback', 'Native enchanted golden apple used', '[Network Audit] COMPLETE on guest'])
    if (!guest.includes(marker)) throw new Error(`Missing ${marker}`);
const phases = [...Array.from({ length: 11 }, (_, i) => 108 + i), 121, 122, 123, 124];
const counts = Object.fromEntries(phases.map(phase => [phase, Object.fromEntries(['AuditHost', 'AuditGuest'].map(role => {
    const count = host.split(/\r?\n/).filter(line => line.includes(`[Network Audit] Verified step ${phase} on ${role}:`)).length;
    if (count !== 1 && !(phase === 121 && role === 'AuditHost' && count === 2)) throw new Error('Unexpected development phase acknowledgements');
    return [role, count];
}))]));
writeFileSync('audit/strong-rejoin-development.json', JSON.stringify({ checked: new Date().toISOString(), loader: 'neoforge', minecraft: '26.2',
    scope: 'Development classes/Maven PAL, not the six-target packaged matrix', phases, counts,
    host: preserve(hostPath), guest: preserve(guestPath),
    fixture: preserve('src/gameTest/java/com/cooptest/gametest/StrongSlapRejoinNetworkAudit.java'),
    controller: preserve('src/gameTest/java/com/cooptest/gametest/NetworkVerification.java'),
    client: preserve('src/main/java/com/cooptest/client/StrongSlapClientHandler.java'),
    actualReconnect: true, originalEarnedStatusDurationMs: 180000, firstExpiryClockSeeded: false,
    enchantedCureStatusSeeded: true, fullGameplayParityCertified: false,
    limitation: 'The initial development controller issued a host acknowledgement before disconnect and reissued phase 121 after rejoin; packaged follow-up waits to issue the phase until the new ServerPlayer exists.'
}, null, 2) + '\n');
console.log('Retained the actual NeoForge 26.2 development reconnect and full three-minute expiry probe.');
