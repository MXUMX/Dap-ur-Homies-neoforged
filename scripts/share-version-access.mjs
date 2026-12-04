import fs from 'node:fs';
import path from 'node:path';

function files(directory) {
  return fs.readdirSync(directory, {withFileTypes: true}).flatMap(entry => entry.isDirectory()
    ? files(path.join(directory, entry.name)) : [path.join(directory, entry.name)]);
}
for (const file of [...files('src/main/java'), ...files('src/gameTest/java')].filter(file => file.endsWith('.java'))) {
  if (file.endsWith('/platform/ClientAccess.java') || file.endsWith('/platform/MinecraftTypes.java')) continue;
  const before = fs.readFileSync(file, 'utf8');
  let code = before.replaceAll('net.minecraft.world.entity.EntityTypes.', 'com.cooptest.platform.MinecraftTypes.')
    .replaceAll('import net.minecraft.world.entity.EntityTypes;', 'import com.cooptest.platform.MinecraftTypes;')
    .replaceAll('EntityTypes.HUSK', 'MinecraftTypes.HUSK');
  for (const owner of ['this.minecraft', 'client', 'mc']) {
    code = code.replaceAll(`${owner}.gui.screen()`, `com.cooptest.platform.ClientAccess.screen(${owner})`)
      .replaceAll(`${owner}.gui.hud.isHidden()`, `com.cooptest.platform.ClientAccess.hudHidden(${owner})`)
      .replaceAll(`${owner}.gameRenderer.mainCamera()`, `com.cooptest.platform.ClientAccess.camera(${owner})`)
      .replaceAll(`${owner}.gameRenderer.mainRenderTarget()`, `com.cooptest.platform.ClientAccess.target(${owner})`)
      .replaceAll(`${owner}.gui.setScreen(`, `com.cooptest.platform.ClientAccess.setScreen(${owner}, `);
  }
  if (code !== before) fs.writeFileSync(file, code);
}
