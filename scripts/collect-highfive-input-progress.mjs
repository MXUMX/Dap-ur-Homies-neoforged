import { readFileSync, writeFileSync, copyFileSync, existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename, extname } from 'node:path';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error(`Changed evidence: ${storedPath}`);
    return { path, storedPath, sha256 };
}
const pal = json('audit/pal-distributions.json').releases['26.2'];
const matrix = {};
for (const loader of ['neoforge', 'fabric']) {
    const native = loader === 'neoforge', base = native ? 'build' : 'build/fabric/26.2';
    const network = `${base}/packaged-audit`, resultPath = `${network}/HighFiveInput-result.json`, result = json(resultPath);
    const artifactPath = `${base}/libs/coopmod${native ? '' : '-fabric'}-3.1.1-port.2+mc26.2.jar`, sha512 = hash(artifactPath, 'sha512');
    if (result.minecraft !== '26.2' || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
        || result.clients !== 2 || JSON.stringify(result.phases) !== '[1,2,3,4,5]' || !result.boundHighFiveKey
        || result.clocksSeeded !== false || result.sessionsSeeded !== false) throw new Error(`Wrong high-five result: ${loader}`);
    const names = native ? ['HighFiveInputHost', 'HighFiveInputGuest'] : ['HighFiveInput-host', 'HighFiveInput-guest'];
    const host = readFileSync(`${network}/${names[0]}.log`, 'utf8');
    for (const role of ['AuditHost', 'AuditGuest']) {
        const phases = [...host.matchAll(new RegExp(`\\[High Five Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
        if (JSON.stringify(phases) !== '[-4,-1,1,2,3,4,5]') throw new Error(`Missing ordered phases: ${loader}/${role}`);
        for (const phase of [1, 2, 3, 4, 5]) {
            const line = host.split('\n').find(line => line.includes(`Verified phase ${phase} on ${role}:`));
            const state = phase === 4 ? 'HIGHFIVE_HIT_COMBO' : phase === 1 || phase === 3 ? 'HIGHFIVE_HIT' : 'NONE';
            const active = phase === 1 || phase === 3 || phase === 4;
            const clips = phase === 4 ? '[highfive_hitcombo, highfive_hitcombo]' : active ? '[highfive_hit, highfive_hit]' : '[, ]';
            for (const value of [`state=${state},`, `pal=${clips}`, `firstPerson=${active}`, 'trackingLosses=0',
                `frozen=${phase === 4}`, `movementBlocked=${phase === 4}`]) {
                if (!line.includes(value)) throw new Error(`Missing ${value}: ${loader}/${role}/${phase}`);
            }
        }
    }
    if (!host.includes('[High Five Input] PASS: ordinary contact/recovery, repeat H entry, actual timed combo')) throw new Error('Missing native completion');
    const installs = names.map((name, index) => {
        const modPath = `${network}/${name}/mods/${basename(artifactPath)}`, palPath = `${network}/${name}/mods/${pal.filename}`;
        if (hash(modPath, 'sha512') !== sha512 || hash(palPath, 'sha512') !== pal.sha512) throw new Error(`Wrong native install: ${loader}/${name}`);
        const path = `${network}/${name}.log`, log = readFileSync(path, 'utf8');
        if (!log.includes('[Packaged Audit] Origins verified') || !log.includes(`[High Five Input] COMPLETE on ${index ? 'guest' : 'host'}`)
            || /AssertionError|#@!@# Game crashed!|Encountered an unexpected exception/.test(log)) throw new Error(`Failed client: ${path}`);
        return { mod: retain(modPath), pal: retain(palPath), log: retain(path) };
    });
    matrix[`${loader}-26.2`] = { artifact: retain(artifactPath), sha512, result: retain(resultPath), installs };
}
writeFileSync('dist/3.1.1-port.2/highfive-input-progress.json', JSON.stringify({ checked: new Date().toISOString(), matrix,
    scope: 'Both 26.2 loaders: actual H ordinary contact, natural recovery, repeat entry, timed H combo and both-client PAL/first-person/movement recovery',
    testSourcesAtCollection: ['src/gameTest/java/com/cooptest/gametest/HighFiveInputAudit.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditFireTrackingMixin.java',
        'src/gameTest/java/com/cooptest/gametest/mixin/AuditRemovedEntitiesAccessor.java'].map(retain),
    candidatePublished: false, fullGameplayParityCertified: false,
    limitations: ['Programmatic bound H, not physical keyboard events; arena and initial positions are prepared.',
        'No production high-five code changed for this checkpoint. The runners require successful exits from both native processes.',
        'Only both 26.2 targets; not a new full six-target runtime/server/lifecycle matrix.',
        'Passing, sprint/mixed/explosive tiers, ready-five, fake-out, one-sided/missed combo, interruptions and acoustic output remain separate work.',
        'Raw evidence remains local; publication has not been approved.'] }, null, 2) + '\n');
console.log('Retained both native core high-five workflows; other variants remain open');
