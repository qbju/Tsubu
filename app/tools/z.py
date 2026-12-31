# Repack an APK: zopfli-deflate everything except resources.arsc (stored, 4-byte aligned).
# usage: python3 z.py in.apk out.apk
import sys, struct, zipfile, zlib, hashlib, zopfli.zlib as zz

def uleb(d, i):
    v = s = 0
    while True:
        b = d[i]; i += 1; v |= (b & 0x7f) << s; s += 7
        if b < 0x80: return v, i

def unmark(d):
    d = bytearray(d)
    # R8 writes its build marker ("~~R8{...}") into classes.dex; nothing reads it at run time.
    # Fill it with "~" (same length, still sorts last).
    i = d.find(b'~~R8{')
    if i >= 0:
        e = d.index(b'\0', i); d[i:e] = b'~' * (e - i)
    # Debug info (parameter names, line 0 entries) is never used by tsubu: unlink it from every method and zero
    # its bytes. A zeroed run still reads as valid empty debug_info_items, so the map list stays right.
    seen = set()
    n, off = struct.unpack_from('<II', d, 0x60)
    for c in range(n):
        cd = struct.unpack_from('<I', d, off + 32 * c + 24)[0]
        if not cd: continue
        sf, cd = uleb(d, cd); inf, cd = uleb(d, cd); dm, cd = uleb(d, cd); vm, cd = uleb(d, cd)
        for _ in range(2 * (sf + inf)): _, cd = uleb(d, cd)
        for _ in range(dm + vm):
            _, cd = uleb(d, cd); _, cd = uleb(d, cd); co, cd = uleb(d, cd)
            if co:
                dbg = struct.unpack_from('<I', d, co + 8)[0]
                if dbg: seen.add(dbg); struct.pack_into('<I', d, co + 8, 0)
    for o in seen:
        j = o
        _, j = uleb(d, j); p, j = uleb(d, j)
        for _ in range(p): _, j = uleb(d, j)
        while True:
            op = d[j]; j += 1
            if op == 0: break
            k = {1: 1, 2: 1, 3: 3, 4: 4, 5: 1, 6: 1, 9: 1}.get(op, 0)
            for _ in range(k): _, j = uleb(d, j)
        d[o:j] = bytes(j - o)
    d[12:32] = hashlib.sha1(d[32:]).digest(); d[8:12] = struct.pack('<I', zlib.adler32(bytes(d[12:])) & 0xffffffff)
    return bytes(d)
src = zipfile.ZipFile(sys.argv[1]); out = bytearray(); cd = bytearray(); n = 0
for i in src.infolist():
    data = src.read(i)
    if i.filename == 'classes.dex': data = unmark(data)
    crc = zlib.crc32(data) & 0xffffffff; name = i.filename.encode()
    if i.filename == 'resources.arsc' or i.compress_type == 0:
        meth, comp = 0, data
    else:
        meth, comp = 8, zz.compress(data, numiterations=500)[2:-4]  # raw deflate
    off = len(out); extra = b''
    if meth == 0:
        pad = (-(off + 30 + len(name))) % 4; extra = b'\0' * pad
    out += struct.pack('<IHHHHHIIIHH', 0x04034b50, 20, 0, meth, 0, 0x21, crc, len(comp), len(data), len(name), len(extra)) + name + extra + comp
    cd += struct.pack('<IHHHHHHIIIHHHHHII', 0x02014b50, 20, 20, 0, meth, 0, 0x21, crc, len(comp), len(data), len(name), 0, 0, 0, 0, 0, off) + name
    n += 1
co = len(out); out += cd + struct.pack('<IHHHHIIH', 0x06054b50, 0, 0, n, n, len(cd), co, 0)
open(sys.argv[2], 'wb').write(out)
