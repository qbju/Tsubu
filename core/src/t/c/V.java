package t.c;

/** Build variant. app/build.sh writes its own copy (PLUS=1 for tsubu+); this one, with everything, is for desktop and the tests. */
public final class V {
    private V() { }
    /** Usenet (news, nntp, nntps); left out of the plain Android app to keep it under 50 KB */
    public static final boolean NEWS = true;
    /** Template-based HTTP translator; left out of the plain Android app to keep it under 50 KB */
    public static final boolean TR = true;
}
