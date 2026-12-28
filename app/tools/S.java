// Minimal APK Signature Scheme v2 signer (ECDSA P-256 / SHA-256), no 4 KB padding.
// usage: java S.java in.apk out.apk keystore.jks passfile alias
import java.io.*; import java.nio.*; import java.nio.file.*; import java.security.*; import java.security.cert.*;
public class S {
    static byte[] lp(byte[]... a) { int n = 0; for (byte[] b : a) n += b.length; ByteBuffer o = ByteBuffer.allocate(4 + n).order(ByteOrder.LITTLE_ENDIAN); o.putInt(n); for (byte[] b : a) o.put(b); return o.array(); }
    static byte[] u32(int v) { return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array(); }
    static byte[] cat(byte[]... a) { ByteArrayOutputStream o = new ByteArrayOutputStream(); for (byte[] b : a) o.write(b, 0, b.length); return o.toByteArray(); }
    public static void main(String[] x) throws Exception {
        byte[] d = Files.readAllBytes(Paths.get(x[0]));
        int e = d.length - 22; while (!(d[e] == 0x50 && d[e+1] == 0x4b && d[e+2] == 5 && d[e+3] == 6)) e--;
        ByteBuffer bb = ByteBuffer.wrap(d).order(ByteOrder.LITTLE_ENDIAN);
        int cdo = bb.getInt(e + 16);
        byte[][] sec = { java.util.Arrays.copyOfRange(d, 0, cdo), java.util.Arrays.copyOfRange(d, cdo, e), java.util.Arrays.copyOfRange(d, e, d.length) };
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        ByteArrayOutputStream cds = new ByteArrayOutputStream(); int cnt = 0;
        for (byte[] s : sec) for (int p = 0; p < s.length; p += 1 << 20) {
            int l = Math.min(1 << 20, s.length - p);
            md.update((byte) 0xa5); md.update(u32(l)); md.update(s, p, l); cds.write(md.digest()); cnt++;
        }
        md.update((byte) 0x5a); md.update(u32(cnt)); md.update(cds.toByteArray()); byte[] dig = md.digest();
        KeyStore ks = KeyStore.getInstance("JKS".equals(System.getenv("KST")) ? "JKS" : "PKCS12");
        char[] pw = new String(Files.readAllBytes(Paths.get(x[3]))).trim().toCharArray();
        try { ks.load(new FileInputStream(x[2]), pw); } catch (Exception ex) { ks = KeyStore.getInstance("JKS"); ks.load(new FileInputStream(x[2]), pw); }
        PrivateKey k = (PrivateKey) ks.getKey(x[4], pw); X509Certificate c = (X509Certificate) ks.getCertificate(x[4]);
        int alg = 0x0201;
        byte[] sd = cat(lp(lp(cat(u32(alg), lp(dig)))), lp(lp(c.getEncoded())), lp());
        Signature sg = Signature.getInstance("SHA256withECDSA"); sg.initSign(k); sg.update(sd); byte[] sig = sg.sign();
        byte[] signer = cat(lp(sd), lp(lp(cat(u32(alg), lp(sig)))), lp(c.getPublicKey().getEncoded()));
        byte[] val = lp(lp(signer));
        int pl = 4 + val.length; long bs = 8 + pl + 8 + 16;
        ByteBuffer b = ByteBuffer.allocate((int) bs + 8).order(ByteOrder.LITTLE_ENDIAN);
        b.putLong(bs); b.putLong(pl); b.putInt(0x7109871a); b.put(val); b.putLong(bs); b.put("APK Sig Block 42".getBytes("ASCII"));
        byte[] blk = b.array();
        ByteBuffer eo = ByteBuffer.wrap(sec[2].clone()).order(ByteOrder.LITTLE_ENDIAN); eo.putInt(16, cdo + blk.length);
        Files.write(Paths.get(x[1]), cat(sec[0], blk, sec[1], eo.array()));
    }
}
