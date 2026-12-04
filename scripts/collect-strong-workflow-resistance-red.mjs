import { readFileSync, writeFileSync, existsSync, mkdirSync } from 'node:fs';
import { extname } from 'node:path';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';

const digest = bytes => createHash('sha256').update(bytes).digest('hex');
mkdirSync('.audit-cache/objects', { recursive: true });
function preserve(path) {
    const bytes = readFileSync(path), sha256 = digest(bytes), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) writeFileSync(storedPath, bytes, { flag: 'wx' });
    if (digest(readFileSync(storedPath)) !== sha256) throw new Error(`Corrupt retained proof ${path}`);
    return { path, sha256, storedPath };
}
const java = '/Library/Java/JavaVirtualMachines/graalvm-25.1.3+9.1/Contents/Home/bin/java';
const classpath = JSON.parse(readFileSync('build/packaged-audit/NetworkHost/launch-classpath.json')).files.join(':');
const profiles = {};
for (const [loader, base, host, guest, world] of [
    ['neoforge', 'build/packaged-audit', 'NetworkHost', 'NetworkGuest', 'port-verification'],
    ['fabric', 'build/fabric/26.2/packaged-audit', 'network-host', 'network-guest', 'AuditWorld']
]) {
    const log = `${base}/${host}.log`, text = readFileSync(log, 'utf8');
    if (!text.includes('java.lang.AssertionError:') || !text.includes('strong_flow_resisted;')
        || !text.includes('[Strong Workflow Audit] Accepted bound G stage=6')
        || text.includes('Natural /slap arming, charge release, six bound G stages, hit recovery, neck resistance and golden apple audio restoration reached both clients'))
        throw new Error(`Not the expected resistance failure: ${loader}`);
    const cache = `${base}/${host}/usercache.json`;
    const id = JSON.parse(readFileSync(cache)).find(p => p.name === 'AuditGuest').uuid;
    const nbt = `${base}/${host}/saves/${world}/players/data/${id}.dat`;
    const decoded = JSON.parse(execFileSync(java, ['--class-path', classpath, 'scripts/InspectAuditPlayer.java', nbt], { encoding: 'utf8', timeout: 15000 }));
    if (decoded.health !== 20 || decoded.absorption !== 15 || decoded.gameType !== 0 || !decoded.active_effects.includes('minecraft:absorption'))
        throw new Error(`Unexpected native player evidence: ${loader}`);
    profiles[loader] = { host: preserve(log), guest: preserve(`${base}/${guest}.log`), usercache: preserve(cache), player: preserve(nbt), decoded };
}
const source = 'src/gameTest/java/com/cooptest/gametest/StrongSlapWorkflowNetworkAudit.java';
if (!readFileSync(source, 'utf8').includes('if (victim.getHealth() != 19')) throw new Error('Original faulty health-only assertion already changed');
writeFileSync('audit/strong-workflow-resistance-red.json', JSON.stringify({ checked: new Date().toISOString(),
    scope: 'Both packaged 26.2 client workflows reached six QTE successes, then the health-only resistance assertion failed',
    profiles, preFixFixture: preserve(source), nativeNbtReader: preserve('scripts/InspectAuditPlayer.java'),
    dapHeartsSource: preserve('src/main/java/com/cooptest/DapHearts.java'),
    finding: 'Saved survival player data retains 20 health and 15 absorption after resistance. Prior dap rewards grant absorption up to 16; checking normal health alone cannot establish damage failure.',
    gameplayDefectEstablished: false, fullMatrixPassed: false
}, null, 2) + '\n');
console.log('Retained both resistance failures and native saved player data: health=20, absorption=15.');
