import { readFileSync, writeFileSync, existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';

const releases = {};
for (const target of ['26.1.2', '26.2', '26.3']) {
    const versions = JSON.parse(readFileSync(`/private/tmp/dap-pal-${target}-versions.json`, 'utf8'));
    const version = versions.find(version => version.version_number === '1.2.8');
    if (!version) throw new Error(`Missing pinned PAL release for ${target}`);
    const file = version.files.find(file => file.primary) ?? version.files[0];
    const artifact = `/private/tmp/dap-pal-distribution-${target}.jar`;
    const hash = createHash('sha512').update(readFileSync(artifact)).digest('hex');
    if (hash !== file.hashes.sha512) throw new Error(`PAL checksum mismatch for ${target}`);
    const entries = new Set(execFileSync('unzip', ['-Z1', artifact], { encoding: 'utf8' }).split('\n'));
    for (const name of ['META-INF/neoforge.mods.toml', 'META-INF/jarjar/metadata.json',
            'com/zigythebird/playeranimcore/animation/AnimationController.class',
            'com/zigythebird/playeranim/animation/PlayerAnimationController.class']) {
        if (!entries.has(name)) throw new Error(`Missing ${name} in PAL distribution for ${target}`);
    }
    const nested = JSON.parse(execFileSync('unzip', ['-p', artifact, 'META-INF/jarjar/metadata.json'], { encoding: 'utf8' }));
    for (const dependency of nested.jars) {
        if (!entries.has(dependency.path)) throw new Error(`Missing bundled dependency ${dependency.path}`);
    }
    const runtimePath = target === '26.2' ? 'build/packaged-audit/result.json' : `build/versions/${target}/packaged-audit/result.json`;
    const runtime = existsSync(runtimePath) ? JSON.parse(readFileSync(runtimePath, 'utf8')) : null;
    const runtimeVerified = runtime?.minecraft === target && runtime.palSha512 === hash
        && runtime.server === true && runtime.client === true && runtime.network === true
        && runtime.developmentMainAndPalRemoved === true && existsSync(runtime.artifact)
        && createHash('sha512').update(readFileSync(runtime.artifact)).digest('hex') === runtime.artifactSha512;
    releases[target] = { id: version.id, filename: file.filename, url: file.url, sha512: hash,
        page: `https://modrinth.com/mod/player-animation-library/version/${version.id}`,
        coreBundled: true, nestedDependencies: nested.jars.map(dependency => dependency.identifier),
        runtimeTestedAsDistribution: runtimeVerified,
        ...(runtimeVerified ? { runtimeAudit: { loader: 'neoforge', evidence: runtimePath, artifactSha512: runtime.artifactSha512 } } : {}) };
}
writeFileSync('audit/pal-distributions.json', JSON.stringify({ checked: new Date().toISOString(), releases,
    note: 'Install the merged release, not the thin Maven development JAR. Runtime evidence is included only when a separate packaged audit passes and its artifact/PAL hashes still match; archive inspection alone is not a runtime test.' }, null, 2) + '\n');
console.log('Verified official merged PAL release archives for all three targets');
