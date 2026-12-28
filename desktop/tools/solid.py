# Pack a class directory into one solid raw-deflate stream "z" plus the Z loader.
# usage: python3 solid.py <classes dir> <Z.class> <out.jar>   (zopfli when installed, zlib -9 otherwise)
import os, struct, sys, zipfile, zlib
d, boot, out = sys.argv[1:4]
blob = bytearray()
for root, _, fs in sorted(os.walk(d)):
    for f in sorted(fs):
        p = os.path.join(root, f); n = os.path.relpath(p, d).replace(os.sep, '/').encode()
        b = open(p, 'rb').read()
        blob += struct.pack('>H', len(n)) + n + struct.pack('>I', len(b)) + b
blob += b'\0\0'  # empty name ends the list
try:
    import zopfli.zlib as zz; raw = zz.compress(bytes(blob), numiterations=60)[2:-4]
except ImportError:
    c = zlib.compressobj(9, zlib.DEFLATED, -15); raw = c.compress(bytes(blob)) + c.flush()
raw += b'\0'  # the dummy byte a nowrap Inflater may ask for
with zipfile.ZipFile(out, 'w') as z:
    z.writestr('META-INF/MANIFEST.MF', 'Manifest-Version: 1.0\r\nMain-Class: Z\r\n\r\n', zipfile.ZIP_DEFLATED)
    z.write(boot, 'Z.class', zipfile.ZIP_DEFLATED)
    z.writestr('z', raw, zipfile.ZIP_STORED)
print(len(blob), '->', len(raw))
