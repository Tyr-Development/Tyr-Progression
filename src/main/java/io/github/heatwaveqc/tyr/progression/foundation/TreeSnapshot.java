package io.github.heatwaveqc.tyr.progression.foundation;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** A complete read-only tree can exceed the old UTF-8 field size. Keep the
 * network packet below a MiB and bound decompression independently. */
public final class TreeSnapshot {
    private TreeSnapshot() {}
    public static final int WIRE_LIMIT=1000*1024;
    static final int JSON_LIMIT=4*1024*1024;

    public static byte[] encode(String json) {
        byte[] raw=json.getBytes(StandardCharsets.UTF_8);
        if (raw.length>JSON_LIMIT) throw new IllegalArgumentException("Tree exceeds decoded limit");
        try {
            var bytes=new ByteArrayOutputStream();
            try (var output=new GZIPOutputStream(bytes)) { output.write(raw); }
            if (bytes.size()>WIRE_LIMIT) throw new IllegalArgumentException("Tree exceeds network limit");
            return bytes.toByteArray();
        } catch (IOException error) { throw new UncheckedIOException(error); }
    }

    public static String decode(byte[] bytes) {
        if (bytes.length>WIRE_LIMIT) throw new IllegalArgumentException("Oversized tree packet");
        try (var input=new GZIPInputStream(new ByteArrayInputStream(bytes))) {
            byte[] raw=input.readNBytes(JSON_LIMIT+1);
            if (raw.length>JSON_LIMIT) throw new IllegalArgumentException("Tree exceeds decoded limit");
            return new String(raw,StandardCharsets.UTF_8);
        } catch (IOException error) { throw new UncheckedIOException(error); }
    }
}
