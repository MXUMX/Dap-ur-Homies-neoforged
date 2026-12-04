import com.google.gson.Gson;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.TreeMap;
import java.util.zip.ZipFile;

/** Uncompressed entry hashes let the audit distinguish a targeted class fix from unrelated changes. */
class InspectAuditJar {
    public static void main(String[] args) throws Exception {
        var result = new TreeMap<String, String>();
        try (var zip = new ZipFile(args[0])) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                if (entry.isDirectory()) continue;
                try (var in = zip.getInputStream(entry)) {
                    var hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(in.readAllBytes()));
                    if (result.put(entry.getName(), hash) != null) throw new IllegalStateException("Duplicate JAR entry: " + entry.getName());
                }
            }
        }
        System.out.println(new Gson().toJson(result));
    }
}
