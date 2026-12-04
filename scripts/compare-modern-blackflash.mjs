import { readFileSync, writeFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';

const archive = '/private/tmp/dap-official-fabric-1.21.11-3.1.0.jar';
const sha512 = createHash('sha512').update(readFileSync(archive)).digest('hex');
const release = JSON.parse(readFileSync('audit/upstream-releases.json', 'utf8')).find(item => item.id === 'vkFpeIGm');
if (!release?.files.some(file => file.sha512 === sha512)) throw new Error('Unverified official archive');
const upstream = path => execFileSync('unzip', ['-p', archive, path], { encoding: 'utf8' });
const uncomment = text => text.replaceAll(/\/\*[\s\S]*?\*\//g, '').replaceAll(/\/\/[^\n]*/g, '');
const tokens = text => text.match(/[A-Za-z_]\w*|\d+(?:\.\d+)?|[^\s]/g).join(' ');
function shader(text) {
    const code = uncomment(text);
    const block = code.match(/layout\(std140\) uniform \w+\s*\{([^}]+)\};/);
    if (!block) throw new Error('Missing std140 parameter layout');
    const start = code.search(/(?:const int SAMPLES|void main\()/);
    if (start < 0) throw new Error('Missing shader equations');
    return { parameters: tokens(block[1]), equations: tokens(code.slice(start)) };
}
const canonical = object => Array.isArray(object) ? object.map(canonical) : object && typeof object === 'object'
    ? Object.fromEntries(Object.keys(object).sort().map(key => [key, canonical(object[key])])) : object;
const effects = {};
for (const [name, fragment] of [['chrome_frame', 'chrome_frame'], ['grade', 'black_flash']]) {
    const local = name === 'grade' ? 'cooptest_bf_grade' : 'cooptest_bf_chrome';
    const expected = shader(upstream(`assets/cooptest/shaders/post/blackflash/${fragment}.fsh`));
    const paths = [`src/main/resources/assets/testcoop/shaders/post/${local}.fsh`,
        `src/versions/26.3/resources/assets/testcoop/shaders/post/${local}.fsh`];
    for (const path of paths) if (JSON.stringify(shader(readFileSync(path, 'utf8'))) !== JSON.stringify(expected)) {
        throw new Error(`Shader equations/layout differ from upstream: ${path}`);
    }
    const definition = JSON.parse(upstream(`assets/cooptest/post_effect/blackflash/${name}.json`));
    for (const pass of definition.passes) {
        if (pass.fragment_shader.startsWith('cooptest:')) pass.fragment_shader = `testcoop:post/${local}`;
        if (pass.uniforms) pass.uniforms = Object.fromEntries(Object.entries(pass.uniforms)
            .map(([block, value]) => [block === 'BlitConfig' ? block : 'EffectConfig', value]));
    }
    const actual = JSON.parse(readFileSync(`src/main/resources/assets/testcoop/post_effect/${local}.json`, 'utf8'));
    if (JSON.stringify(canonical(definition)) !== JSON.stringify(canonical(actual))) throw new Error(`Post-effect configuration differs: ${name}`);
    effects[name] = { shaderCalculationsAndParameterLayoutMatch: true, configurationMatchesAfterNamespaceAndBlockRename: true,
        shaders: paths, equationSha256: createHash('sha256').update(expected.equations).digest('hex') };
}
writeFileSync('audit/modern-blackflash-comparison.json', JSON.stringify({ checked: new Date().toISOString(),
    release: release.id, sha512, effects,
    finding: 'The active chrome/grade shaders and parameter values are already represented by the migrated port resources.',
    limits: ['Compares shader equations and post-effect definitions, not the full rendered frame or capture pipeline',
        'The port uses native PIP compositing on 26.x; GPU evidence is recorded separately',
        'Extra staged/duotone assets were not found referenced in the inspected decompiled Java; this is not a claim about third-party resource packs']
}, null, 2) + '\n');
console.log('Modern Black Flash chrome/grade shader calculations and configurations match the existing migrated resources');
