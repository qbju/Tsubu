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

    /** JVM flags that cut tsubu's memory by about a third (Swing needs little heap or JIT) */
    static final String[] LEAN = {"-XX:+UseSerialGC", "-Xms8m", "-Xmx48m", "-XX:MinHeapFreeRatio=10", "-XX:MaxHeapFreeRatio=20", "-Xss512k", "-XX:TieredStopAtLevel=1", "-XX:CICompilerCount=1", "-XX:ReservedCodeCacheSize=16m", "-XX:MaxMetaspaceSize=48m"};

    public static void main(String[] a) throws Exception {
        // started with plain "java -jar": start again with the lean flags, then step aside (java -Dtsubu.lean=0 -jar ... skips this)
        if (System.getProperty("tsubu.lean") == null) {
            try {
                String jv = ProcessHandle.current().info().command().orElse(null);
                File jar = new File(Z.class.getProtectionDomain().getCodeSource().getLocation().toURI());
                if (jv != null && jar.isFile()) {
                    java.util.ArrayList<String> c = new java.util.ArrayList<>();
                    c.add(jv);
                    java.util.Collections.addAll(c, LEAN);
                    c.add("-Dtsubu.lean=1");
                    c.add("-jar"); c.add(jar.getPath());
                    java.util.Collections.addAll(c, a);
                    new ProcessBuilder(c).inheritIO().start();
                    return;
                }
            } catch (Exception e) { }
        }
        new Z().loadClass("t.d.Main").getMethod("main", String[].class).invoke(null, (Object) a);
    }
}
