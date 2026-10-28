package de.example.friends.common;

import java.io.*;
import java.nio.charset.StandardCharsets;

/** Tiny length-prefixed UTF-8 protocol over Velocity's plugin messaging channel. */
public final class Protocol {
    private Protocol() {}
    public static final String CHANNEL = "friends:main";
    public static byte[] encode(String... parts) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(parts.length);
        for (String p : parts) {
            byte[] b = p.getBytes(StandardCharsets.UTF_8);
            out.writeInt(b.length); out.write(b);
        }
        return bytes.toByteArray();
    }
    public static String[] decode(byte[] bytes) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
        int n = in.readInt();
        if (n < 1 || n > 32) throw new IOException("Invalid field count");
        String[] parts = new String[n];
        for (int i=0;i<n;i++) {
            int len = in.readInt();
            if (len < 0 || len > 32768 || len > in.available()) throw new IOException("Invalid field length");
            parts[i] = new String(in.readNBytes(len), StandardCharsets.UTF_8);
        }
        if (in.available() != 0) throw new IOException("Trailing protocol data");
        return parts;
    }
}
