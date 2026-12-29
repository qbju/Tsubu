package t.s;

/** every dialog button, list tap and UI hop in one class: k says what, a carries what it needs */
final class D implements android.content.DialogInterface.OnClickListener, Runnable, android.view.View.OnClickListener, android.widget.TextView.OnEditorActionListener {
    final B b;
    final int k;
    final Object[] a;

    D(B b, int k, Object... a) { this.b = b; this.k = k; this.a = a; }

    public void onClick(android.content.DialogInterface d, int w) { b.dlg(k, a, w); }

    public void onClick(android.view.View v) { b.dlg(k, a, -1); }

    public void run() { b.dlg(k, a, -2); }

    public boolean onEditorAction(android.widget.TextView v, int i, android.view.KeyEvent e) { b.dlg(k, a, -3); return true; }
}
