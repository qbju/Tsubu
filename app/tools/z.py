# Repack an APK: zopfli-deflate everything except resources.arsc (stored, 4-byte aligned).
# usage: python3 z.py in.apk out.apk
import sys, struct, zipfile, zlib, zopfli.zlib as zz
src = zipfile.ZipFile(sys.argv[1]); out = bytearray(); cd = bytearray(); n = 0
for i in src.infolist():
    data = src.read(i); crc = zlib.crc32(data) & 0xffffffff; name = i.filename.encode()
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
