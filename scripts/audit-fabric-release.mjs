import { readFileSync, readdirSync, mkdirSync, writeFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';

const target = process.argv[2] ?? '26.2';
const expectedVersion = process.argv[3];
const targets = {
    '26.1.2': { api: '0.155.2+26.1.2', pal: '1.2.8+mc.26.1' },
    '26.2': { api: '0.161.0+26.2', pal: '1.2.8+mc.26.2' },
    '26.3': { api: '0.167.0+26.3', pal: '1.2.8+mc.26.3' }
};
if (!targets[target]) throw new Error(`Unsupported target: ${target}`);
const build = `build/fabric/${target}`;
let artifact = process.argv[4];
if (expectedVersion && !expectedVersion.endsWith(`+mc${target}`)) throw new Error('Expected Fabric version must include the matching Minecraft suffix');
if (!artifact) {
    const jars = readdirSync(`${build}/libs`).filter(name => expectedVersion ? name === `coopmod-fabric-${expectedVersion}.jar`
        : name.endsWith(`+mc${target}.jar`) && name.startsWith('coopmod-fabric-'));
    if (jars.length !== 1) throw new Error(`Expected exactly one selected Fabric release for ${target}: ${jars}`);
    artifact = `${build}/libs/${jars[0]}`;
}
const entries = new Set(execFileSync('unzip', ['-Z1', artifact], { encoding: 'utf8' }).trim().split('\n'));
const json = name => JSON.parse(execFileSync('unzip', ['-p', artifact, name], { encoding: 'utf8' }));
const requireEntry = name => { if (!entries.has(name)) throw new Error(`Missing packaged entry: ${name}`); };
const metadata = json('fabric.mod.json');
if (expectedVersion && metadata.version !== expectedVersion)
    throw new Error(`Wrong Fabric release version: ${metadata.version}; expected ${expectedVersion}`);
if (metadata.id !== 'coopmoves' || metadata.depends.minecraft !== target || metadata.depends.java !== '>=25'
        || metadata.depends.fabricloader !== '>=0.20.1' || metadata.depends['fabric-api'] !== `>=${targets[target].api}`
        || metadata.depends.player_animation_library !== targets[target].pal) throw new Error('Incorrect Fabric release dependencies');
for (const entry of entries) {
    if (entry.endsWith('/')) continue;
    if (entry === 'META-INF/neoforge.mods.toml' || entry.startsWith('com/cooptest/gametest/')
            || entry.startsWith('com/cooptest/fabric/test/') || entry === 'com/cooptest/neoforge/CoopMovesNeoForge.class'
            || entry.startsWith('com/cooptest/platform/PlatformNeoForge') || entry.includes('fabric-tests.mixins')
            || entry === 'coopmoves.tests.storage.mixins.json' || entry.startsWith('data/coopmoves_tests/')) {
        throw new Error(`Wrong-loader or test content packaged: ${entry}`);
    }
}
for (const name of ['com/cooptest/fabric/CoopMovesFabric', 'com/cooptest/fabric/CoopMovesFabricClient',
        'com/cooptest/blackflash/BlackFlashHandler', 'com/cooptest/blackflash/BlackFlashTodo',
        'com/cooptest/blackflash/BlackFlashRedap', 'com/cooptest/bros/BrosHandler',
        'com/cooptest/spin/HandSpinHandler', 'com/cooptest/meme/SpinYeetHandler',
        'com/cooptest/BlackHoodHandler', 'com/cooptest/CuffHandler', 'com/cooptest/PactHandler',
        'com/cooptest/highfive/HighFiveShakeHandler',
        'com/cooptest/highfive/client/HighFiveShakeClientHandler', 'com/cooptest/slap/SlapBuryHandler',
        'com/cooptest/slap/client/SlapBuryClient']) requireEntry(`${name}.class`);
let mixinCount = 0;
for (const config of metadata.mixins) {
    const mixins = json(config);
    for (const name of [...(mixins.mixins ?? []), ...(mixins.client ?? []), ...(mixins.server ?? [])]) {
        requireEntry(`${mixins.package.replaceAll('.', '/')}/${name.replaceAll('.', '/')}.class`);
        mixinCount++;
    }
}
for (const name of ['bf_chrome', 'bf_grade', 'chroma', 'radialblur']) requireEntry(`assets/testcoop/post_effect/cooptest_${name}.json`);
requireEntry('assets/testcoop/items/black_hood.json');
for (const name of ['clean_dap', 'dap_follow']) requireEntry(`assets/testcoop/sounds/${name}.ogg`);
requireEntry(metadata.accessWidener);
const bytecode = execFileSync('unzip', ['-p', artifact, '*.class'], { maxBuffer: 64 * 1024 * 1024 });
if (bytecode.includes(Buffer.from('net/neoforged/'))) throw new Error('NeoForge binary reference in Fabric release');
const report = { target, artifact, version: metadata.version, expectedVersion, sha512: createHash('sha512').update(readFileSync(artifact)).digest('hex'),
    dependencies: metadata.depends, mixinCount, neoForgeReferences: 0, testContent: false,
    limitation: 'Packaging inspection only; runtime tests are separate evidence.' };
mkdirSync(`${build}/reports`, { recursive: true });
writeFileSync(`${build}/reports/release-audit.json`, JSON.stringify(report, null, 2) + '\n');
console.log(`Fabric ${target} release packaging passed; ${mixinCount} packaged mixins; SHA-512 ${report.sha512}`);
