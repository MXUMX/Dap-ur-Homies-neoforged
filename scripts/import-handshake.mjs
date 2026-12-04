import { readFileSync, writeFileSync, mkdirSync, existsSync } from 'node:fs';
import { dirname } from 'node:path';

for (const name of ['highfive/HighFiveShakeHandler', 'highfive/client/HighFiveShakeClientHandler']) {
    const target = `src/main/java/com/cooptest/${name}.java`;
    if (existsSync(target)) throw new Error(`Refusing to overwrite active source: ${target}`);
    const source = readFileSync(`/private/tmp/dap-official-fabric12111-mojmap/com/cooptest/${name}.java`, 'utf8')
        .replaceAll(/net\.fabricmc\.fabric\.api\.(?:event\.lifecycle\.v1|networking\.v1|client\.event\.lifecycle\.v1|client\.networking\.v1|client\.rendering\.v1)\./g, 'com.cooptest.platform.')
        .replaceAll('net.fabricmc.api.', 'com.cooptest.platform.')
        .replaceAll('GuiGraphics', 'GuiGraphicsExtractor')
        .replaceAll('ctx.drawString(', 'ctx.text(')
        .replaceAll('p1.hurtMarked = true;', 'com.cooptest.platform.EntityActions.motionSync(p1, true);')
        .replaceAll('p2.hurtMarked = true;', 'com.cooptest.platform.EntityActions.motionSync(p2, true);');
    mkdirSync(dirname(target), { recursive: true });
    writeFileSync(target, source);
}
