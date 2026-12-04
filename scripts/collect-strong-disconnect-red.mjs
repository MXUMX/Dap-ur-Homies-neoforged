import { readFileSync, writeFileSync, existsSync, mkdirSync } from 'node:fs';
import { extname, basename } from 'node:path';
import { createHash } from 'node:crypto';

const sha = (bytes, algorithm = 'sha256') => createHash(algorithm).update(bytes).digest('hex');
mkdirSync('.audit-cache/objects', { recursive: true });
function preserve(path) {
    const bytes = readFileSync(path), sha256 = sha(bytes), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) writeFileSync(storedPath, bytes, { flag: 'wx' });
    if (sha(readFileSync(storedPath)) !== sha256) throw new Error(`Corrupt cached evidence: ${path}`);
    return { path, sha256, storedPath };
}
const path = 'audit/strong-disconnect-red.json';
const marker = 'Strong disconnect retained local state; restored=false; neck=true, frozen=true, look=true, deafened=true, saved=10';
if (process.argv.includes('--packaged')) {
    const report = JSON.parse(readFileSync(path));
    if (sha(readFileSync(report.preFixClient.storedPath)) !== report.preFixClient.sha256) throw new Error('Pre-fix client changed');
    const resultPath = 'build/strong-disconnect-baseline/result.json', result = JSON.parse(readFileSync(resultPath));
    const prior = JSON.parse(readFileSync('audit/strong-workflow-current-matrix.json')).matrix['neoforge-26.2'];
    if (result.artifactSha512 !== prior.sha512 || sha(readFileSync(result.artifact), 'sha512') !== result.artifactSha512
        || !result.installableBaseline || !result.developmentMainAndPalRemoved || !result.nativeDisconnect || result.exit === 0
        || !readFileSync(result.log, 'utf8').includes(marker)) throw new Error('Incorrect packaged disconnect baseline');
    report.packaged = { result: preserve(resultPath), artifact: preserve(result.artifact), log: preserve(result.log),
        installedArtifact: preserve(`build/strong-disconnect-baseline/mods/${basename(result.artifact)}`) };
    report.packagedChecked = new Date().toISOString();
    writeFileSync(path, JSON.stringify(report, null, 2) + '\n');
} else {
    const client = 'src/main/java/com/cooptest/client/StrongSlapClientHandler.java';
    if (readFileSync(client, 'utf8').includes('DISCONNECT.register')) throw new Error('Initial red must be captured before the fix');
    const log = 'build/run-26.2/client-verification/logs/latest.log';
    const crash = 'build/run-26.2/client-verification/crash-reports/crash-2026-12-01_10.52.50-client.txt';
    if (!readFileSync(log, 'utf8').includes(marker) || !readFileSync(crash, 'utf8').includes(marker)) throw new Error('Expected disconnect failure missing');
    writeFileSync(path, JSON.stringify({ checked: new Date().toISOString(), scope: 'NeoForge 26.2 actual integrated-world disconnect after fenced strong-slap payloads',
        log: preserve(log), crash: preserve(crash), preFixClient: preserve(client),
        fixture: preserve('src/gameTest/java/com/cooptest/gametest/StrongSlapDisconnectClientAudit.java'),
        flagsSurvivedWorldTeardown: ['neck', 'movement', 'look', 'deafened', 'savedVolumes'],
        gameplayDefectEstablished: true, naturalSlapEntry: false, actualDisconnect: true, fullGameplayParityCertified: false }, null, 2) + '\n');
}
console.log('Retained strong-slap actual-disconnect regression evidence.');
