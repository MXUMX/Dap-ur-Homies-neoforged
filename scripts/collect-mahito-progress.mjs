import { readFileSync, writeFileSync, copyFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { basename, extname } from 'node:path';
import { execFileSync } from 'node:child_process';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const hash = (path, algorithm = 'sha256') => createHash(algorithm).update(readFileSync(path)).digest('hex');
function retain(path) {
    const sha256 = hash(path), storedPath = `.audit-cache/objects/${sha256}${extname(path)}`;
    if (!existsSync(storedPath)) copyFileSync(path, storedPath);
    if (hash(storedPath) !== sha256) throw new Error('Changed retained Mahito evidence');
    return { path, storedPath, sha256 };
}
if (process.argv.includes('--basic-control')) {
    const path = 'dist/3.1.1-port.2/mahito-basic-native-control.json', base = 'build/packaged-audit';
    if (existsSync(path)) throw new Error('Mahito basic control already retained');
    const logs = ['Host', 'Guest'].map(role => `${base}/Mahito-normal${role}.log`);
    if (!readFileSync(logs[0], 'utf8').includes('[Mahito Input] PASS:')
        || logs.some(path => !readFileSync(path, 'utf8').includes('"loaded":true'))) throw new Error('Missing basic native/audio control');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(),
        artifact: retain(`${base}/Mahito-normalHost/mods/coopmod-3.1.1-port.2+mc26.2.jar`), logs: logs.map(retain),
        result: retain(`${base}/Mahito-normal-result.json`),
        source: ['src/main/java/com/cooptest/MahitoTrollHandler.java', 'src/gameTest/java/com/cooptest/gametest/MahitoInputAudit.java',
            'src/gameTest/java/com/cooptest/gametest/mixin/AuditMahitoAudioMixin.java', 'scripts/verify-packaged.gradle'].map(retain),
        scope: 'Basic native potion/G/transfer/brief-animation/audio/death/respawn passes before continuous curse-visual monitoring. Native respawn replaces the player instance while preserving entity ID. The host visual clears before the later kill trace, so this is not full-duration curse-animation proof.'
    }, null, 2) + '\n');
    console.log('Retained basic Mahito control before full-duration observation');
} else if (process.argv.includes('--convert-audio')) {
    const target = 'src/main/resources/assets/testcoop/sounds/mahito.ogg';
    const path = 'dist/3.1.1-port.2/mahito-audio-conversion.json';
    if (existsSync(path)) throw new Error('Mahito conversion already retained');
    const negative = json('dist/3.1.1-port.2/mahito-mp3-disguised-as-ogg-negative.json');
    const original = negative.source.find(value => value.path === target);
    if (!original || hash(target) !== original.sha256 || hash(original.storedPath) !== original.sha256) throw new Error('Wrong original Mahito asset');
    const ffmpeg = process.argv.includes('--ffmpeg') ? process.argv[process.argv.indexOf('--ffmpeg') + 1] : 'ffmpeg';
    const probe = input => JSON.parse(execFileSync('ffprobe', ['-v', 'error', '-show_entries',
        'stream=codec_name,sample_rate,channels,duration:format=format_name,duration', '-of', 'json', input], { encoding: 'utf8' }));
    const before = probe(original.storedPath);
    const args = ['-nostdin', '-hide_banner', '-y', '-i', original.storedPath, '-map', '0:a:0', '-vn', '-map_metadata', '0',
        '-c:a', 'libvorbis', '-q:a', '8', target];
    execFileSync(ffmpeg, args, { stdio: 'inherit' });
    const after = probe(target), a = before.streams[0], b = after.streams[0];
    if (a.codec_name !== 'mp3' || b.codec_name !== 'vorbis' || a.sample_rate !== b.sample_rate || a.channels !== b.channels
        || Math.abs(Number(before.format.duration) - Number(after.format.duration)) > .05) throw new Error('Audio conversion changed format unexpectedly');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), original, converted: retain(target), before, after,
        encoder: ffmpeg, encoderSha256: hash(ffmpeg), args,
        scope: 'Format-only conversion of the existing local asset from mislabeled MP3 to Ogg Vorbis, quality8. Same stream, sample rate and channels; no trimming, gain, timing or content replacement. Native decoder failure is retained separately; later native success must be verified against the resulting installed JAR.'
    }, null, 2) + '\n');
    console.log('Retained same-content Mahito Vorbis conversion');
} else if (process.argv.includes('--negative')) {
    const label = process.argv[process.argv.indexOf('--negative') + 1];
    if (!/^[a-z0-9-]{1,60}$/.test(label ?? '')) throw new Error('Invalid negative label');
    const key = process.argv.includes('--key') ? process.argv[process.argv.indexOf('--key') + 1] : 'neoforge-26.2';
    const match = /^(neoforge|fabric)-(26\.1\.2|26\.2|26\.3)$/.exec(key ?? '');
    if (!match) throw new Error('Invalid Mahito negative target');
    const [, loader, target] = match, nf = loader === 'neoforge';
    const base = `${nf ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`}/packaged-audit`;
    const path = `dist/3.1.1-port.2/mahito-${label}-negative.json`;
    if (existsSync(path)) throw new Error('Mahito negative already retained');
    const mode = process.argv.includes('--milk') ? 'milk' : 'normal';
    const names = nf ? [`Mahito-${mode}Host`, `Mahito-${mode}Guest`] : [`Mahito-${mode}-host`, `Mahito-${mode}-guest`];
    const logs = names.map(name => `${base}/${name}.log`).filter(existsSync);
    if (!logs.some(path => /AssertionError|ConcurrentModificationException|#@!@# Game crashed!/.test(readFileSync(path, 'utf8')))
        || logs.some(path => readFileSync(path, 'utf8').includes('[Mahito Input] PASS:'))) throw new Error('Not a failing Mahito workflow');
    writeFileSync(path, JSON.stringify({ checkedAt: new Date().toISOString(), key, mode,
        artifact: retain(`${base}/${names[0]}/mods/coopmod${nf ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), logs: logs.map(retain),
        source: ['src/main/java/com/cooptest/MahitoTrollHandler.java', 'src/main/java/com/cooptest/PlayerCleanupHandler.java',
            'src/gameTest/java/com/cooptest/gametest/MahitoInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/mixin/AuditMahitoUseMixin.java',
            'src/gameTest/java/com/cooptest/gametest/mixin/AuditMahitoServerMixin.java', 'scripts/verify-packaged.gradle',
            'src/main/resources/assets/testcoop/sounds/mahito.ogg', 'src/main/resources/assets/testcoop/sounds.json',
            ...(existsSync('src/gameTest/java/com/cooptest/gametest/mixin/AuditMahitoAudioMixin.java') ? ['src/gameTest/java/com/cooptest/gametest/mixin/AuditMahitoAudioMixin.java'] : [])].map(retain),
        packetObserver: existsSync('src/gameTest/java/com/cooptest/gametest/mixin/AuditMahitoPacketMixin.java')
            ? retain('src/gameTest/java/com/cooptest/gametest/mixin/AuditMahitoPacketMixin.java') : null,
        scope: 'Retained native Mahito workflow failure before the next change. Logs establish this attempt only; gameplay versus fixture attribution and later controls are recorded separately.'
    }, null, 2) + '\n');
    console.log(`Retained Mahito ${label} failure`);
} else {
    function retained(value) {
        if (!value || typeof value !== 'object') return;
        if (value.storedPath && hash(value.storedPath) !== value.sha256) throw new Error('Changed retained Mahito evidence');
        for (const child of Object.values(value)) retained(child);
    }
    const parentPath = 'dist/3.1.1-port.2/sike-core-matrix.json', parent = json(parentPath); retained(parent);
    const controls = readdirSync('dist/3.1.1-port.2').filter(name => /^mahito-.+-negative\.json$/.test(name)).sort()
        .map(name => `dist/3.1.1-port.2/${name}`);
    controls.push('dist/3.1.1-port.2/mahito-basic-native-control.json', 'dist/3.1.1-port.2/mahito-audio-conversion.json');
    for (const path of controls) retained(json(path));
    const negative = label => json(`dist/3.1.1-port.2/mahito-${label}-negative.json`);
    for (const label of ['spawn-command-fixture', 'curse-death-iterator', 'respawn-id-fixture', 'mp3-disguised-as-ogg',
        'facing-reset-erases-curse', 'milk-equipment-order-fixture', 'random-black-flash-branch']) if (!controls.includes(`dist/3.1.1-port.2/mahito-${label}-negative.json`)) throw new Error('Missing Mahito control');
    const records = (text, label) => [...text.matchAll(new RegExp(`\\[Mahito Input\\] ${label}: (\\{[^\\n]+\\})`, 'g'))].map(match => JSON.parse(match[1]));
    const java = name => process.env.JAVA_HOME ? `${process.env.JAVA_HOME}/bin/${name}` : name;
    const classpath = json('build/packaged-audit/WorldSwitchHost/launch-classpath.json').files.join(':');
    const entries = path => JSON.parse(execFileSync(java('java'), ['--class-path', classpath, 'scripts/InspectAuditJar.java', path], { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 }));
    const inspect = (path, name) => execFileSync(java('javap'), ['-p', '-c', '-s', '-constants', '-classpath', path, name], { encoding: 'utf8', maxBuffer: 5 * 1024 * 1024 });
    const changedEntries = (before, after) => [...new Set([...Object.keys(before), ...Object.keys(after)])].filter(path => before[path] !== after[path]);
    const basic = json('dist/3.1.1-port.2/mahito-basic-native-control.json'), audio = json('dist/3.1.1-port.2/mahito-audio-conversion.json');
    const deadNegative = negative('curse-death-iterator'), respawnNegative = negative('respawn-id-fixture'), soundNegative = negative('mp3-disguised-as-ogg');
    if (deadNegative.artifact.sha256 !== parent.matrix['neoforge-26.2'].artifact.sha256
        || !readFileSync(deadNegative.logs[0].storedPath, 'utf8').includes('java.util.ConcurrentModificationException')
        || soundNegative.artifact.sha256 !== respawnNegative.artifact.sha256
        || negative('facing-reset-erases-curse').artifact.sha256 !== basic.artifact.sha256) throw new Error('Wrong Mahito regression lineage');
    const timerChanged = changedEntries(entries(deadNegative.artifact.storedPath), entries(respawnNegative.artifact.storedPath));
    if (!timerChanged.includes('com/cooptest/MahitoTrollHandler.class') || timerChanged.some(path => !/^com\/cooptest\/MahitoTrollHandler(?:\$[^/]+)?\.class$/.test(path))) throw new Error('Death-timer correction changed unrelated entries');
    const soundChanged = changedEntries(entries(soundNegative.artifact.storedPath), entries(basic.artifact.storedPath));
    if (JSON.stringify(soundChanged) !== '["assets/testcoop/sounds/mahito.ogg"]') throw new Error('Native decoder correction was not asset-only');
    if (audio.before.streams[0].codec_name !== 'mp3' || audio.after.streams[0].codec_name !== 'vorbis'
        || audio.before.streams[0].sample_rate !== audio.after.streams[0].sample_rate
        || audio.before.streams[0].channels !== audio.after.streams[0].channels
        || hash('src/main/resources/assets/testcoop/sounds/mahito.ogg') !== audio.converted.sha256) throw new Error('Changed Mahito conversion');
    for (const log of soundNegative.logs) if (!records(readFileSync(log.storedPath, 'utf8'), 'Audio').some(row => row.resource === 'testcoop:sounds/mahito.ogg'
            && !row.loaded && row.failure.includes('Corrupt or missing data'))) throw new Error('Missing named native decoder failure');
    const visualNegative = readFileSync(negative('facing-reset-erases-curse').logs[0].storedPath, 'utf8');
    if (!records(visualNegative, 'Animation send').some(row => row.ordinal === 0 && row.mapped && row.elapsed < 6000
        && row.callers.includes('com.cooptest.DapImpactTimeline$Sequence.reset'))) throw new Error('Missing old facing-reset source');
    const randomNegative = readFileSync(negative('random-black-flash-branch').logs[0].storedPath, 'utf8');
    if (!randomNegative.includes('pal=[black_flash_dap, black_flash_dap]')
        || !records(randomNegative, 'Use after').some(row => row.item === 'minecraft:bucket' && !row.hasMahito)
        || records(randomNegative, 'Dap before').length) throw new Error('Missing natural random-branch control');
    const upstream = ['.audit-cache/upstream/neo-1.21.1-3.1.1.jar', '.audit-cache/upstream/fabric-1.21.11-3.1.0.jar'].map(path => {
        const bytes = execFileSync('unzip', ['-p', path, 'assets/testcoop/sounds/mahito.ogg']);
        const sha256 = createHash('sha256').update(bytes).digest('hex');
        if (sha256 !== audio.original.sha256 || bytes.subarray(0,3).toString() !== 'ID3') throw new Error('Upstream Mahito asset differs');
        return { archive: retain(path), mahitoSha256: sha256, header: 'ID3', bytes: bytes.length };
    });
    const cases = readdirSync('src/gameTest/resources/data/coopmoves_tests/test_instance').filter(name => name.endsWith('.json'))
        .map(name => json(`src/gameTest/resources/data/coopmoves_tests/test_instance/${name}`).function).sort();
    const ids = [...cases, 'minecraft:always_pass'], qte = cases.filter(id => id.startsWith('coopmoves_tests:qte_routing_'));
    if (ids.length !== 425 || qte.length !== 8 || cases.filter(id => id.startsWith('coopmoves_tests:mahito_core_')).length !== 6) throw new Error('Review changed Mahito inventory');
    function xml(path, expected) {
        const expression = [`count(//testcase)=${expected.length}`, 'count(//failure | //error | //skipped)=0',
            ...expected.map(id => `count(//testcase[@name='${id}'])=1`)].join(' and ');
        if (execFileSync('xmllint', ['--nonet', '--xpath', `boolean(${expression})`, path], { encoding: 'utf8' }).trim() !== 'true') throw new Error(`Wrong Mahito case set: ${path}`);
        return retain(path);
    }
    const matrix = {};
    for (const target of process.argv.includes('--all') ? ['26.1.2', '26.2', '26.3'] : ['26.2']) for (const loader of process.argv.includes('--all') ? ['neoforge', 'fabric'] : ['neoforge']) {
        const nf = loader === 'neoforge', key = `${loader}-${target}`, previous = parent.matrix[key];
        const base = nf ? target === '26.2' ? 'build' : `build/versions/${target}` : `build/fabric/${target}`;
        const network = `${base}/packaged-audit`, pal = json('audit/pal-distributions.json').releases[target];
        const artifact = retain(`${base}/libs/coopmod${nf ? '' : '-fabric'}-3.1.1-port.2+mc${target}.jar`), sha512 = hash(artifact.storedPath, 'sha512');
        const before = entries(previous.artifact.storedPath), after = entries(artifact.storedPath), changed = changedEntries(before, after);
        if (changed.some(path => path !== 'assets/testcoop/sounds/mahito.ogg' && !/^com\/cooptest\/(?:MahitoTrollHandler|client\/MahitoClientHandler)(?:\$[^/]+)?\.class$/.test(path))
            || Object.keys(before).some(path => !after[path]) || Object.keys(after).some(path => !before[path])) throw new Error(`Unrelated Mahito changes: ${key}: ${changed}`);
        for (const path of ['com/cooptest/MahitoTrollHandler.class', 'com/cooptest/client/MahitoClientHandler.class', 'assets/testcoop/sounds/mahito.ogg'])
            if (!changed.includes(path)) throw new Error(`Missing Mahito correction: ${key}: ${path}`);
        if (after['assets/testcoop/sounds/mahito.ogg'] !== audio.converted.sha256) throw new Error('Wrong packaged Mahito sound');
        for (const path of changed.filter(path => path.includes('$'))) {
            const name = path.replaceAll('/', '.').replace(/\.class$/, '');
            if (inspect(previous.artifact.storedPath, name) !== inspect(artifact.storedPath, name)) throw new Error('Mahito nested semantics changed');
        }
        const workflows = {};
        for (const mode of ['normal', 'milk']) {
            const milk = mode === 'milk', label = `Mahito-${mode}`, resultPath = `${network}/${label}-result.json`, result = json(resultPath);
            const expected = milk ? [1, 2, 20, 21, 22, 3, 4, 6] : [1, 2, 3, 4, 5, 6];
            if (result.minecraft !== target || result.loader !== loader || result.artifactSha512 !== sha512 || result.palSha512 !== pal.sha512
                || result.clients !== 2 || result.milk !== milk || !result.survival || !result.nativeConsumables || !result.nativeG
                || result.clocksSeeded !== false || result.curseStateSeeded !== false || result.nativeRespawn !== !milk
                || result.continuousCurse !== !milk || JSON.stringify(result.phases) !== JSON.stringify(expected)) throw new Error(`Wrong native Mahito producer: ${key}/${mode}`);
            const names = nf ? [`${label}Host`, `${label}Guest`] : [`${label}-host`, `${label}-guest`];
            const host = readFileSync(`${network}/${names[0]}.log`, 'utf8'), pass = records(host, 'PASS'), uses = records(host, 'Use after');
            const useStarts = records(host, 'Use before'), starts = records(host, 'Start'), kills = records(host, 'Kill'), deaths = records(host, 'Death');
            const beforeDap = records(host, 'Dap before'), afterDap = records(host, 'Dap after'), animations = records(host, 'Animation send');
            if (pass.length !== 1 || pass[0].milk !== milk || pass[0].potionUses !== 1 || pass[0].milkUses !== (milk ? 1 : 0) || pass[0].daps !== 1
                || ['starts', 'kills', 'deaths'].some(name => pass[0][name] !== (milk ? 0 : 1)) || pass[0].guestInstanceChanged !== !milk
                || uses.length !== (milk ? 2 : 1) || useStarts.length !== uses.length || useStarts.some(row => row.remaining !== 0)
                || uses[0].item !== 'minecraft:glass_bottle' || !uses[0].hasMahito || uses[0].duration !== 1200
                || useStarts[0].item !== 'minecraft:potion' || useStarts[0].hasMahito
                || milk && (uses[1].item !== 'minecraft:bucket' || uses[1].hasMahito || uses[1].duration !== 0 || useStarts[1].item !== 'minecraft:milk_bucket' || !useStarts[1].hasMahito)
                || beforeDap.length !== 1 || afterDap.length !== 1) throw new Error(`Missing vanilla use/dap evidence: ${key}/${mode}`);
            const owns = (row, actor, suffix) => row[row.a === actor ? `a${suffix}` : `b${suffix}`];
            if (owns(beforeDap[0], 'AuditHost', 'Effect') !== !milk || owns(beforeDap[0], 'AuditGuest', 'Effect')
                || owns(afterDap[0], 'AuditHost', 'Effect') || owns(afterDap[0], 'AuditGuest', 'Effect')
                || owns(afterDap[0], 'AuditGuest', 'Curse') !== !milk || owns(afterDap[0], 'AuditHost', 'Curse')) throw new Error('Mahito transfer roles differ');
            if (milk ? starts.length || kills.length || deaths.length || animations.length
                : starts.length !== 1 || kills.length !== 1 || deaths.length !== 1 || starts[0].elapsed < 2000 || kills[0].elapsed < 6000
                    || !starts[0].mapped || kills[0].mapped || deaths[0].source !== 'magic'
                    || animations.some(row => row.ordinal === 0 && row.mapped)) throw new Error(`Wrong Mahito lifetime: ${key}/${mode}`);
            const installs = names.map((name, index) => {
                const role = index ? 'AuditGuest' : 'AuditHost', logPath = `${network}/${name}.log`, text = readFileSync(logPath, 'utf8');
                const mod = `${network}/${name}/mods/${basename(artifact.path)}`, library = `${network}/${name}/mods/${pal.filename}`;
                const configPath = `${network}/${name}/config/coopmoves.json`, config = json(configPath);
                const defaults = { enableMahito: true, enableDap: true, enableDapCombo: true,
                    dapChargeWindowMs: 250, dapReleaseWindowMs: 500, dapPerfectWindowMs: 85,
                    dapCooldownMs: 1500, dapWhiffCooldownMs: 800, dapFireDelayMs: 2000, dapFireBuildTimeMs: 2000 };
                if (Object.entries(defaults).some(([name, value]) => config[name] !== value)) throw new Error('Mahito native flow changed default dap configuration');
                const flashConfigPath = `${network}/${name}/config/coopmoves_blackflash_config.json`, flashConfig = json(flashConfigPath);
                if (![0, .05].includes(flashConfig.blackFlashChance)) throw new Error('Unexpected Mahito random-branch fixture');
                const phases = [...host.matchAll(new RegExp(`\\[Mahito Input\\] Verified phase (-?\\d+) on ${role}:`, 'g'))].map(match => Number(match[1]));
                const line = phase => host.split('\n').find(value => value.includes(`Verified phase ${phase} on ${role}:`));
                if (JSON.stringify(phases) !== JSON.stringify([-2, -1, ...expected]) || expected.some(phase => Number(line(phase).match(/observedTicks=(\d+)/)?.[1] ?? 0) < 4)
                    || !line(6).includes('pal=[, ], cursed=false, effect=false, health=20.0, alive=true') || !line(6).includes('ground=true') || !line(6).includes('inputChecked=true')) throw new Error('Missing Mahito paired observations/recovery');
                const decoded = records(text, 'Audio');
                if (!milk && (!line(5).includes(`health=${index ? '0.0, alive=false' : '20.0, alive=true'}`)
                        || Number(line(5).match(/curseSamples=(\d+)/)?.[1] ?? 0) < 50 || !line(5).includes('audioReady=true')
                        || !decoded.length || decoded.some(row => !row.loaded || row.failure || row.resource !== 'testcoop:sounds/mahito.ogg')
                        || !animations.some(row => row.recipient === role && row.ordinal === 17 && row.mapped && row.callers.includes('com.cooptest.MahitoTrollHandler.startTroll'))
                        || !animations.some(row => row.recipient === role && row.ordinal === 0 && !row.mapped && row.elapsed >= kills[0].elapsed))) throw new Error('Missing continuous curse/audio/death proof');
                const g = records(text, 'G');
                const nativeUses = records(text, 'Native use'), selected = records(text, 'Select');
                if (JSON.stringify(g.map(row => row.edge)) !== '["press","release"]'
                    || nativeUses.length !== (index ? 0 : milk ? 2 : 1)
                    || JSON.stringify(selected.map(row => row.slot)) !== JSON.stringify(index ? [] : milk ? [1,2,1] : [1])
                    || milk && decoded.length) throw new Error('Wrong native Mahito input/selection');
                if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512 || !text.includes('[Packaged Audit] Origins verified')
                    || !text.includes(`[Mahito Input] COMPLETE on ${index ? 'guest' : 'host'}`)
                    || /AssertionError|ConcurrentModificationException|Corrupt or missing data in bitstream|#@!@# Game crashed!/.test(text)) throw new Error(`Wrong Mahito installation/runtime: ${key}/${mode}/${role}`);
                return { mod: retain(mod), pal: retain(library), config: retain(configPath), defaults,
                    flashConfig: retain(flashConfigPath), blackFlashChance: flashConfig.blackFlashChance,
                    log: retain(logPath), g, nativeUses, selected, decoded };
            });
            workflows[mode] = { result: retain(resultPath), pass: pass[0], uses, useStarts, beforeDap, afterDap, starts, kills, deaths, animations, installs };
        }
        const serverBase = nf ? network : `${base}/packaged-server-audit`, serverPath = `${serverBase}/${nf ? 'server-result' : 'result'}.json`, server = json(serverPath);
        if (server.artifactSha512 !== sha512 || server.palSha512 !== pal.sha512 || (server.requiredTests ?? server.enabledRequiredTests) !== ids.length
            || server.codecRoundTrips !== 178 || server.disabledRequiredTests !== 1 || server.qteIndependentRequiredTests !== qte.length) throw new Error('Wrong Mahito server suite');
        const profiles = [['enabled', nf ? 'GameTestServer' : 'enabled', ids], ['disabled', nf ? 'ProtocolDisabled' : 'disabled', ['coopmoves_tests:packet_codecs']],
            ['qte', nf ? 'QteIndependent' : 'qte-independent', qte]].map(([profile, name, expected]) => {
                const mod = `${serverBase}/${name}/mods/${basename(artifact.path)}`, library = `${serverBase}/${name}/mods/${pal.filename}`;
                const log = `${serverBase}/${name}.log`, text = readFileSync(log, 'utf8');
                if (hash(mod, 'sha512') !== sha512 || hash(library, 'sha512') !== pal.sha512
                    || !text.includes(nf ? '[Packaged Audit] Origins verified' : '[Fabric Server Audit] Dedicated-server origins and classpath verified')) throw new Error('Wrong Mahito server installation');
                return { profile, mod: retain(mod), pal: retain(library), xml: xml(`${serverBase}/${name}/${nf ? 'results' : 'reports/results'}.xml`, expected), log: retain(log) };
            });
        matrix[key] = { artifact, sha512, changedProductionEntries: changed, workflows, serverResult: retain(serverPath), profiles };
    }
    writeFileSync('dist/3.1.1-port.2/mahito-core-matrix.json', JSON.stringify({ checkedAt: new Date().toISOString(), matrix,
        precedingCheckpoint: retain(parentPath), controls: controls.map(retain), upstream,
        source: ['src/main/java/com/cooptest/MahitoTrollHandler.java', 'src/main/java/com/cooptest/client/MahitoClientHandler.java',
            'src/main/java/com/cooptest/PlayerCleanupHandler.java', 'src/main/java/com/cooptest/DapImpactTimeline.java',
            'src/main/java/com/cooptest/PoseNetworking.java', 'src/main/resources/assets/testcoop/sounds/mahito.ogg',
            'src/gameTest/java/com/cooptest/gametest/MahitoInputAudit.java', 'src/gameTest/java/com/cooptest/gametest/MahitoTests.java',
            ...['Use','Server','Audio','Packet'].map(name => `src/gameTest/java/com/cooptest/gametest/mixin/AuditMahito${name}Mixin.java`),
            'scripts/verify-packaged.gradle', 'scripts/verify-fabric-packaged.gradle', 'scripts/collect-mahito-progress.mjs',
            '.audit-cache/upstream/fabric12111-cfr-0.152/com/cooptest/MahitoTrollHandler.java'].map(retain),
        remainingSoundScope: 'A separate registered true_friendship.ogg asset still has MP3 encoding; friendship sealing/audio remains core work outside this Mahito correction.',
        randomBranchFixture: 'A retained Fabric26.1.2 milk attempt naturally entered black_flash_dap after successful potion/milk consumption, bypassing the ordinary Mahito hook. Later focused runs disable only the random Black Flash chance in test configuration; earlier positives use default0.05. Each client configuration/chance is retained. No production chance or dap timing changes; Black Flash completion remains separate core work.',
        scope: 'Native potion consumption to effect1200/bottle, carried-slot selection, real paired G input and curse transfer, original two/six-second start/death clocks, continuous victim PAL/marker sampling until actual death, levitation, both native Vorbis decoders, magic death and instance-replacing vanilla respawn with paired health/input recovery. Milk is equipped and observed before vanilla drinking, removes the effect, then the actual dap stays harmless beyond6500ms with both actors healthy. Six seeded server boundaries cover potion/milk, two carriers, facing handoff, pre-death boundary, reentrant lethal cleanup and cancellation within425 installed cases/178 codecs/disabled/eight-QTE profiles per target. Only Mahito server/client modules and its existing audio container change. Retained native death crash, decoder failure and premature facing-reset negatives isolate fixes; invalid spawn command, respawn-ID assumption and milk equipment-observation ordering are explicit fixture corrections. Unarmored Survival/food16, prepared terrain/respawn point, native use-item API plus held-use/bound-G shims and existing test-only local-storage guard are fixtures, not physical OS/crosshair dispatch, acoustic/pixel certification, every dap-tier overlap, lifecycle stress, shift crafting or the whole-mod goal. Original official 1.21.x runtimes were not run; both retained official JARs contain the identical mislabeled Mahito sound.'
    }, null, 2) + '\n');
    console.log(`Collected ${Object.keys(matrix).length} Mahito targets`);
}
