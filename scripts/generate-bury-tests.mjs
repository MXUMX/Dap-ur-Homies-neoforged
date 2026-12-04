import { writeFileSync } from 'node:fs';
for (const name of ['ground', 'movement', 'jump', 'mining', 'timeout', 'cleanup', 'targets', 'disabled']) {
    const id = `slap_bury_${name}`;
    writeFileSync(`src/gameTest/resources/data/coopmoves_tests/test_instance/${id}.json`, JSON.stringify({
        type: 'minecraft:function', function: `coopmoves_tests:${id}`, environment: 'minecraft:default',
        structure: 'coopmoves_tests:empty', max_ticks: 100
    }, null, 2) + '\n');
}
