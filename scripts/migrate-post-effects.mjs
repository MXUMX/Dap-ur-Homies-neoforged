import fs from 'node:fs';

const base = 'src/main/resources/assets/minecraft/shaders';
const output = 'src/main/resources/assets/testcoop';
fs.mkdirSync(`${output}/post_effect`, {recursive: true});
fs.mkdirSync(`${output}/shaders/post`, {recursive: true});
for (const name of ['cooptest_chroma', 'cooptest_radialblur', 'cooptest_bf_chrome', 'cooptest_bf_grade']) {
    const definition = JSON.parse(fs.readFileSync(`${base}/post/${name}.json`, 'utf8'));
    const program = JSON.parse(fs.readFileSync(`${base}/program/${name}.json`, 'utf8'));
    let shader = fs.readFileSync(`${base}/program/${name}.fsh`, 'utf8').replaceAll('\r\n', '\n');
    const variables = [...shader.matchAll(/^uniform float (\w+);$/gm)].map(match => match[1]);
    const parameters = variables.map(variable => {
        const value = definition.passes.flatMap(pass => pass.uniforms ?? []).find(u => u.name === variable)
            ?? program.uniforms.find(u => u.name === variable);
        if (!value) throw new Error(`Missing default for ${name}.${variable}`);
        return {name: variable, type: 'float', value: value.values[0]};
    });
    shader = shader.replace('#version 150', '#version 330')
        .replaceAll('DiffuseSampler', 'InSampler')
        .replace(/^uniform float \w+;\n/gm, '')
        .replace(/^in vec2 oneTexel;\n/gm, '')
        .replace('in vec2 texCoord;', `layout(std140) uniform EffectConfig {\n${variables.map(v => `    float ${v};`).join('\n')}\n};\n\nin vec2 texCoord;`);
    fs.writeFileSync(`${output}/shaders/post/${name}.fsh`, shader + '\n');
    const effect = {
        targets: {swap: {}},
        passes: [
            {vertex_shader: 'minecraft:core/screenquad', fragment_shader: 'minecraft:post/blit',
                inputs: [{sampler_name: 'In', target: 'minecraft:main'}], output: 'swap',
                uniforms: {BlitConfig: [{name: 'ColorModulate', type: 'vec4', value: [1, 1, 1, 1]}]}},
            {vertex_shader: 'minecraft:core/screenquad', fragment_shader: `testcoop:post/${name}`,
                inputs: [{sampler_name: 'In', target: 'swap'}], output: 'minecraft:main',
                uniforms: {EffectConfig: parameters}}
        ]
    };
    fs.writeFileSync(`${output}/post_effect/${name}.json`, JSON.stringify(effect, null, 2) + '\n');
}
