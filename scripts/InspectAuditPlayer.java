import java.nio.file.Path;
import java.util.LinkedHashMap;
import com.google.gson.Gson;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

/** Read saved native player evidence without decoding NBT by hand. */
class InspectAuditPlayer {
    public static void main(String[] args) throws Exception {
        var tag = NbtIo.readCompressed(Path.of(args[0]), NbtAccounter.unlimitedHeap());
        var result = new LinkedHashMap<String, Object>();
        result.put("health", tag.getFloatOr("Health", Float.NaN));
        result.put("absorption", tag.getFloatOr("AbsorptionAmount", Float.NaN));
        result.put("entityInvulnerable", tag.getBooleanOr("Invulnerable", false));
        result.put("gameType", tag.getIntOr("playerGameType", -1));
        result.put("foodLevel", tag.getIntOr("foodLevel", -1));
        for (var key : new String[]{"active_effects", "abilities"}) result.put(key, String.valueOf(tag.get(key)));
        System.out.println(new Gson().toJson(result));
    }
}
