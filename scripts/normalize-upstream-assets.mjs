import fs from 'node:fs';
import { execFileSync } from 'node:child_process';

// Avoid line-ending-only churn when importing unchanged resources from the release ZIP.
const files = execFileSync('git', ['ls-files', '-z', 'src/main/resources']).toString().split('\0').filter(Boolean);
let unchanged = 0;
for (const file of files) {
  if (!fs.existsSync(file) || !/\.(json|fsh|vsh|toml|mcmeta|txt)$/.test(file)) continue;
  const original = execFileSync('git', ['show', `HEAD:${file}`]);
  const current = fs.readFileSync(file);
  if (original.equals(current)) continue;
  if (original.toString().replaceAll('\r\n', '\n') === current.toString().replaceAll('\r\n', '\n')) {
    fs.writeFileSync(file, original);
    unchanged++;
  } else {
    fs.writeFileSync(file, current.toString().replaceAll('\r\n', '\n'));
  }
}
console.log(`Preserved original line endings for ${unchanged} unchanged resources`);
