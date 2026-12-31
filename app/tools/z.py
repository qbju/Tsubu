# Repack an APK: zopfli-deflate everything except resources.arsc (stored, 4-byte aligned).
# usage: python3 z.py in.apk out.apk
import sys, struct, zipfile, zlib, hashlib, zopfli.zlib as zz

def unmark(d):
    # R8 writes its build marker ("~~R8{...}") into classes.dex; nothing reads it at run time.
    # Fill it with "~" (same length, still sorts last) and fix the dex checksum and signature.
    i = d.find(b'~~R8{')
    if i < 0: return d
    e = d.index(b'\0', i)
    d = bytearray(d); d[i:e] = b'~' * (e - i)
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
