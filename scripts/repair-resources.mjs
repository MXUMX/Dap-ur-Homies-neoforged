import fs from 'node:fs';
import path from 'node:path';

const root = path.resolve('src/main/resources/assets/testcoop');
const soundsFile = path.join(root, 'sounds.json');
const sounds = JSON.parse(fs.readFileSync(soundsFile, 'utf8'));
// The older archive omits these recordings. Prefer the modern official recordings when imported.
for (const [event, recording] of Object.entries({
  'dap.hit': 'dap2', clean_dap: 'clean_dap2', dap_follow: 'perfect_dap',
})) {
  const original = event === 'dap.hit' ? 'dap_hit' : event;
  sounds[event].sounds = [{ name: `testcoop:${fs.existsSync(path.join(root, 'sounds', `${original}.ogg`)) ? original : recording}`, stream: false }];
}
const langFile = path.join(root, 'lang/en_us.json');
const lang = JSON.parse(fs.readFileSync(langFile, 'utf8'));
for (const [event, value] of Object.entries(sounds)) {
  if (!value.subtitle) continue;
  const key = `subtitles.testcoop.${event.replaceAll('.', '_')}`;
  lang[key] = lang[key] ?? lang[value.subtitle] ?? value.subtitle;
  value.subtitle = key;
}
fs.writeFileSync(soundsFile, JSON.stringify(sounds, null, 2) + '\n');
fs.writeFileSync(langFile, JSON.stringify(lang, null, 2) + '\n');

const hugFile = path.join(root, 'player_animations/hug_start.json');
const hug = JSON.parse(fs.readFileSync(hugFile, 'utf8'));
if (hug.animations.hug_starts) {
  hug.animations.hug_start = hug.animations.hug_starts;
  delete hug.animations.hug_starts;
  fs.writeFileSync(hugFile, JSON.stringify(hug, null, 2) + '\n');
}

const invalidDap = path.join(root, 'player_animations/dap _hold.json');
if (fs.existsSync(invalidDap)) {
  const animation = JSON.parse(fs.readFileSync(invalidDap, 'utf8'));
  animation.animations.dap_hold_legacy = animation.animations['dap _hold'];
  delete animation.animations['dap _hold'];
  fs.writeFileSync(path.join(root, 'player_animations/dap_hold_legacy.json'), JSON.stringify(animation, null, 2) + '\n');
  fs.unlinkSync(invalidDap);
}

// Keep the dedicated hit asset authoritative instead of depending on reload order.
const highFiveFile = path.join(root, 'player_animations/highfive_start_fp.json');
const highFive = JSON.parse(fs.readFileSync(highFiveFile, 'utf8'));
if (highFive.animations.highfive_hit_fp) {
  highFive.animations.highfive_hit_fp_legacy = highFive.animations.highfive_hit_fp;
  delete highFive.animations.highfive_hit_fp;
  fs.writeFileSync(highFiveFile, JSON.stringify(highFive, null, 2) + '\n');
}
