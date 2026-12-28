package t.s;

import static t.c.Util.*;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.QuoteSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.widget.HorizontalScrollView;
import android.widget.ProgressBar;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.ArrayList;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

class K implements javax.net.ssl.X509KeyManager {
    final String al;
    K(String a) { al = a; }
    public String chooseClientAlias(String[] t, java.security.Principal[] i, Socket s) { return al; }
    public X509Certificate[] getCertificateChain(String a) {
        try { java.security.cert.Certificate[] c = B.ks().getCertificateChain(a); X509Certificate[] r = new X509Certificate[c.length]; for (int i = 0; i < c.length; i++) r[i] = (X509Certificate) c[i]; return r; } catch (Exception e) { return null; }
    }
    public java.security.PrivateKey getPrivateKey(String a) { try { return (java.security.PrivateKey) B.ks().getKey(a, null); } catch (Exception e) { return null; } }
    public String[] getClientAliases(String t, java.security.Principal[] i) { return new String[]{al}; }
    public String[] getServerAliases(String t, java.security.Principal[] i) { return null; }
    public String chooseServerAlias(String t, java.security.Principal[] i, Socket s) { return null; }
}
