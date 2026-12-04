import { readFileSync, writeFileSync, existsSync, mkdirSync, renameSync } from 'node:fs';
import { createHash } from 'node:crypto';

const json = path => JSON.parse(readFileSync(path, 'utf8'));
const pins = json('audit/pal-distributions.json').releases;
const matrix = existsSync('audit/perfect-dap-current-matrix.json')
    ? json('audit/perfect-dap-current-matrix.json').matrix : {};
const digest = bytes => createHash('sha512').update(bytes).digest('hex');
mkdirSync('.audit-cache/dependencies', { recursive: true });
for (const [target, release] of Object.entries(pins)) {
    const output = `.audit-cache/dependencies/${release.filename}`;
    const build = target === '26.2' ? 'build' : `build/versions/${target}`;
    const retained = matrix[`neoforge-${target}`]?.retainedPal?.storedPath;
    const source = [output, retained, `${build}/packaged-audit/ClientVerification/mods/${release.filename}`]
        .find(path => path && existsSync(path));
    let bytes;
    if (source) bytes = readFileSync(source);
    else {
        const response = await fetch(release.url);
        if (!response.ok) throw new Error(`PAL download failed: ${response.status} ${release.url}`);
        bytes = Buffer.from(await response.arrayBuffer());
    }
    if (digest(bytes) !== release.sha512) throw new Error(`PAL checksum mismatch: ${source ?? release.url}`);
    if (source !== output) {
        writeFileSync(`${output}.pending`, bytes);
        renameSync(`${output}.pending`, output);
    }
    console.log(`${target}: verified ${output}`);
}
