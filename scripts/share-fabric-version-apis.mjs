import { readFileSync, mkdirSync, writeFileSync } from 'node:fs';
import { dirname } from 'node:path';

const source = readFileSync('fabric/src/main/java/com/cooptest/platform/PlatformFabricClient.java', 'utf8');
const target = 'fabric/src/versions/26.1.2/java/com/cooptest/platform/PlatformFabricClient.java';
mkdirSync(dirname(target), { recursive: true });
writeFileSync(target, source.replace('import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;\n', '')
    .replace('LevelExtractionEvents.END_EXTRACTION', 'LevelRenderEvents.END_EXTRACTION'));
const camera = 'fabric/src/versions/26.3/java/com/cooptest/fabric/mixin/FabricCameraMixin.java';
mkdirSync(dirname(camera), { recursive: true });
writeFileSync(camera, readFileSync('fabric/src/main/java/com/cooptest/fabric/mixin/FabricCameraMixin.java', 'utf8')
    .replace('CameraRenderState state, float delta,', 'CameraRenderState state, DeltaTracker delta,'));
