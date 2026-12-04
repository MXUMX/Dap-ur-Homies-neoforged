import { readFileSync, writeFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';

const archive = '/private/tmp/dap-official-fabric-1.21.11-3.1.0.jar';
const sha512 = createHash('sha512').update(readFileSync(archive)).digest('hex');
const release = JSON.parse(readFileSync('audit/upstream-releases.json', 'utf8')).find(item => item.id === 'vkFpeIGm');
if (!release?.files.some(file => file.sha512 === sha512)) throw new Error('Unverified official archive');
const soundsFile = 'src/main/resources/assets/testcoop/sounds.json';
const sounds = JSON.parse(readFileSync(soundsFile, 'utf8'));
const langFile = 'src/main/resources/assets/testcoop/lang/en_us.json';
const lang = JSON.parse(readFileSync(langFile, 'utf8'));
const imported = {};
for (const name of ['clean_dap', 'dap_follow']) {
    const entry = `assets/testcoop/sounds/${name}.ogg`;
    const data = execFileSync('unzip', ['-p', archive, entry]);
    if (data.subarray(0, 4).toString('ascii') !== 'OggS') throw new Error(`Not Ogg audio: ${entry}`);
    writeFileSync(`src/main/resources/${entry}`, data);
    sounds[name].sounds = [{ name: `testcoop:${name}`, stream: false }];
    sounds[name].subtitle = `subtitles.testcoop.${name}`;
    lang[sounds[name].subtitle] = name === 'clean_dap' ? 'Clean dap' : 'Dap shockwave';
    imported[entry] = { bytes: data.length, sha256: createHash('sha256').update(data).digest('hex') };
}
writeFileSync(soundsFile, JSON.stringify(sounds, null, 2) + '\n');
writeFileSync(langFile, JSON.stringify(lang, null, 2) + '\n');
writeFileSync('audit/modern-dap-sounds.json', JSON.stringify({ release: release.id, sha512, imported,
    remainingAlias: { 'dap.hit': 'testcoop:dap2' },
    limitation: 'Archive identity and Ogg container checked; no complete auditory playthrough.' }, null, 2) + '\n');
console.log('Imported the two checksum-pinned official dap recordings and restored their sound-event paths');
