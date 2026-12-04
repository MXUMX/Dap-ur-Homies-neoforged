import { readFileSync, writeFileSync, mkdirSync, readdirSync } from 'node:fs';
import { dirname, join } from 'node:path';

// Match the explicit interfaces of Minecraft 26.3's entity, GUI and screenquad vertices.
const root = 'assets/testcoop/shaders';
for (const group of ['core', 'post']) {
    for (const file of readdirSync(`src/main/resources/${root}/${group}`)) {
        if (!file.endsWith('.fsh')) continue;
        const relative = `${root}/${group}/${file}`;
        let source = readFileSync(`src/main/resources/${relative}`, 'utf8');
        source = source.replace('#version 330', '#version 330\n#extension GL_ARB_separate_shader_objects : require');
        const locations = file === 'impact_entity.fsh' ? { texCoord0: 6 } : { texCoord0: 0, vertexColor: 1, texCoord: 0 };
        source = source.replace(/^in (\w+) (\w+);$/gm, (line, type, name) => {
            if (!(name in locations)) throw new Error(`Unmapped input ${name} in ${file}`);
            return `layout(location = ${locations[name]}) in ${type} ${name};`;
        }).replace(/^out vec4 fragColor;$/gm, 'layout(location = 0) out vec4 fragColor;');
        const output = join('src/versions/26.3/resources', relative);
        mkdirSync(dirname(output), { recursive: true });
        writeFileSync(output, source);
        console.log(output);
    }
}
