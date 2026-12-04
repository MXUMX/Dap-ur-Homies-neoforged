import { readFileSync, readdirSync, existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { homedir } from 'node:os';
import { join } from 'node:path';
import { execFileSync } from 'node:child_process';

const input = process.argv[2] ?? '.audit-cache/upstream/fabric-1.21.11-3.1.0.jar';
const output = process.argv[3] ?? '.audit-cache/upstream/fabric12111-mojmap.jar';
const release = JSON.parse(readFileSync('audit/upstream-releases.json', 'utf8')).find(entry => entry.id === 'vkFpeIGm');
if (createHash('sha512').update(readFileSync(input)).digest('hex') !== release.files[0].sha512) throw new Error('Official release checksum mismatch');
const cache = join(homedir(), '.gradle/caches');
function jar(group, name, version) {
    const directory = join(cache, 'modules-2/files-2.1', group, name, version);
    const candidates = readdirSync(directory).map(hash => join(directory, hash, `${name}-${version}.jar`)).filter(existsSync);
    if (candidates.length !== 1) throw new Error(`Ambiguous cached tool: ${group}:${name}:${version}`);
    return candidates[0];
}
const tools = [jar('net.fabricmc', 'tiny-remapper', '0.14.0'), jar('net.fabricmc', 'mapping-io', '0.8.0'),
    ...['asm', 'asm-commons', 'asm-tree', 'asm-util', 'asm-analysis'].map(name => jar('org.ow2.asm', name, '9.10.1'))];
const mappings = join(cache, 'fabric-loom/1.21.11/loom.mappings.1_21_11.layered+hash.2198-v2/mappings.tiny');
const minecraft = join(cache, 'fabric-loom/minecraftMaven/net/minecraft/minecraft-merged-intermediary/1.21.11-loom.mappings.1_21_11.layered+hash.2198-v2/minecraft-merged-intermediary-1.21.11-loom.mappings.1_21_11.layered+hash.2198-v2.jar');
const java = process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin/java') : 'java';
execFileSync(java, ['-Xmx2G', '-cp', tools.join(':'), 'net.fabricmc.tinyremapper.Main', input,
    output, mappings, 'intermediary', 'named', minecraft, '--ignoreConflicts'], { stdio: 'inherit' });
