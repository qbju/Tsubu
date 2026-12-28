package t.d;

import java.io.*;
import java.math.BigInteger;
import java.net.Socket;
import java.security.*;
import java.security.cert.*;
import java.security.spec.PKCS8EncodedKeySpec;
import java.text.SimpleDateFormat;
import java.util.*;
import javax.net.ssl.X509KeyManager;

/** Client certificates (Gemini identities, Misfin sender) kept in ~/.tsubu/ids.p12. Aliases are "id:<host>" or "id:misfin". */
public final class Ids {
    static final File DIR = new File(System.getProperty("user.home"), ".tsubu"), F = new File(DIR, "ids.p12");
    static final char[] PW = "tsubu".toCharArray();
    static KeyStore ks;

    private Ids() { }

    static synchronized KeyStore ks() {
        if (ks != null) return ks;
        try {
            ks = KeyStore.getInstance("PKCS12");
            if (F.exists()) try (InputStream in = new FileInputStream(F)) { ks.load(in, PW); } else ks.load(null, PW);
        } catch (Exception e) { throw new RuntimeException(e); }
        return ks;
    }

    static synchronized void save() throws Exception {
        DIR.mkdirs();
        try (OutputStream o = new FileOutputStream(F)) { ks().store(o, PW); }
        F.setReadable(false, false); F.setReadable(true, true);
    }

    static List<String> list() {
        ArrayList<String> r = new ArrayList<>();
        try { for (Enumeration<String> e = ks().aliases(); e.hasMoreElements(); ) r.add(e.nextElement()); } catch (Exception e) { }
        Collections.sort(r);
        return r;
    }

    static String who(String al) {
        try { return ((X509Certificate) ks().getCertificate(al)).getSubjectX500Principal().getName(); } catch (Exception e) { return "?"; }
    }

    static void delete(String al) throws Exception { ks().deleteEntry(al); save(); }

    /** a KeyManager that always offers alias al, or null when there is no such identity */
    public static X509KeyManager km(final String al) {
        try { if (!ks().isKeyEntry(al)) return null; } catch (Exception e) { return null; }
        return new X509KeyManager() {
            public String[] getClientAliases(String t, Principal[] i) { return new String[]{al}; }
            public String chooseClientAlias(String[] t, Principal[] i, Socket s) { return al; }
            public String[] getServerAliases(String t, Principal[] i) { return null; }
            public String chooseServerAlias(String t, Principal[] i, Socket s) { return null; }
            public X509Certificate[] getCertificateChain(String a) {
                try { return new X509Certificate[]{(X509Certificate) ks().getCertificate(al)}; } catch (Exception e) { return null; }
            }
            public PrivateKey getPrivateKey(String a) {
                try { return (PrivateKey) ks().getKey(al, PW); } catch (Exception e) { return null; }
            }
        };
    }

    // ---- making a self-signed certificate with plain JDK APIs (EC P-256, ECDSA-SHA256) ----
    static byte[] der(int tag, byte[]... parts) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        int n = 0;
        for (byte[] p : parts) n += p.length;
        o.write(tag);
        if (n < 128) o.write(n);
        else if (n < 256) { o.write(0x81); o.write(n); }
        else if (n < 65536) { o.write(0x82); o.write(n >> 8); o.write(n); }
        else { o.write(0x83); o.write(n >> 16); o.write(n >> 8); o.write(n); }
        for (byte[] p : parts) o.write(p, 0, p.length);
        return o.toByteArray();
    }

    static byte[] hx(String h) { byte[] b = new byte[h.length() / 2]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(h.substring(i * 2, i * 2 + 2), 16); return b; }

    static byte[] name(String cn) throws Exception {
        // Name ::= SEQUENCE { SET { SEQUENCE { OID 2.5.4.3, UTF8String } } }
        return der(0x30, der(0x31, der(0x30, hx("0603550403"), der(0x0c, cn.getBytes("UTF-8")))));
    }

    static byte[] time(Date d) {
        SimpleDateFormat f = new SimpleDateFormat("yyyyMMddHHmmss'Z'");
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return der(0x18, f.format(d).getBytes());
    }

    public static void create(String al, String cn) throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(256);
        KeyPair kp = g.generateKeyPair();
        byte[] alg = der(0x30, hx("06082a8648ce3d040302"));
        Date now = new Date(System.currentTimeMillis() - 86400000L);
        Calendar c = Calendar.getInstance();
        c.add(Calendar.YEAR, 20);
        byte[] nm = name(cn.length() > 0 ? cn : "tsubu");
        byte[] tbs = der(0x30,
            der(0xa0, der(0x02, new byte[]{2})),
            der(0x02, new BigInteger(63, new SecureRandom()).add(BigInteger.ONE).toByteArray()),
            alg, nm, der(0x30, time(now), time(c.getTime())), nm,
            kp.getPublic().getEncoded());
        Signature s = Signature.getInstance("SHA256withECDSA");
        s.initSign(kp.getPrivate());
        s.update(tbs);
        byte[] sig = s.sign();
        byte[] bits = new byte[sig.length + 1];
        System.arraycopy(sig, 0, bits, 1, sig.length);
        byte[] cert = der(0x30, tbs, alg, der(0x03, bits));
        X509Certificate x = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(cert));
        ks().setKeyEntry(al, kp.getPrivate(), PW, new java.security.cert.Certificate[]{x});
        save();
    }

    static byte[] pem(String pem, String type) {
        int a = pem.indexOf("-----BEGIN " + type + "-----");
        if (a < 0) return null;
        a = pem.indexOf('\n', a);
        int b = pem.indexOf("-----END", a);
        return Base64.getMimeDecoder().decode(pem.substring(a, b).trim());
    }

    /** import a PEM holding a certificate and its private key (PKCS#8, PKCS#1 RSA or SEC1 EC P-256) */
    public static String importPem(String pemText, String al) throws Exception {
        X509Certificate c = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(pem(pemText, "CERTIFICATE")));
        byte[] k = pem(pemText, "PRIVATE KEY"), r = pem(pemText, "RSA PRIVATE KEY"), ec = pem(pemText, "EC PRIVATE KEY");
        if (k == null && r != null) k = der(0x30, hx("020100300d06092a864886f70d0101010500"), der(4, r));
        if (k == null && ec != null) k = der(0x30, hx("020100301306072a8648ce3d020106082a8648ce3d030107"), der(4, ec));
        PrivateKey pk = KeyFactory.getInstance(c.getPublicKey().getAlgorithm()).generatePrivate(new PKCS8EncodedKeySpec(k));
        ks().setKeyEntry(al, pk, PW, new java.security.cert.Certificate[]{c});
        save();
        return c.getSubjectX500Principal().getName();
    }
}
