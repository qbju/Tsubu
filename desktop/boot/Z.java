import java.io.*;
import java.util.HashMap;
import java.util.zip.*;

/** Starts tsubu from one solid deflate stream ("z"): every class shares one dictionary, so the jar is ~10 KB smaller. */
public class Z extends ClassLoader {
    final HashMap<String, byte[]> m = new HashMap<>();

    Z() throws IOException {
        super(Z.class.getClassLoader());
        try (DataInputStream in = new DataInputStream(new InflaterInputStream(Z.class.getResourceAsStream("/z"), new Inflater(true)))) {
            for (String n; (n = in.readUTF()).length() > 0; ) { byte[] b = new byte[in.readInt()]; in.readFully(b); m.put(n, b); }
        }
    }

    protected Class<?> findClass(String n) throws ClassNotFoundException {
        byte[] b = m.get(n.replace('.', '/') + ".class");
        if (b == null) throw new ClassNotFoundException(n);
        return defineClass(n, b, 0, b.length);
    }

    public InputStream getResourceAsStream(String n) {
        byte[] b = m.get(n.startsWith("/") ? n.substring(1) : n);
        return b != null ? new ByteArrayInputStream(b) : super.getResourceAsStream(n);
    }

    public static void main(String[] a) throws Exception {
        new Z().loadClass("t.d.Main").getMethod("main", String[].class).invoke(null, (Object) a);
    }
}
