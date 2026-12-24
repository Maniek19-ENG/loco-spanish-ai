import struct,sys
d=bytearray(open('apk/AndroidManifest.xml','rb').read())
def rep(a,b):
    global d
    assert len(a)==len(b)
    for e in('utf-16le','utf-8'):
        n=d.count(a.encode(e))
        if n: assert n==1; i=d.index(a.encode(e)); d[i:i+len(a.encode(e))]=b.encode(e); return e
    raise SystemExit('no string')
print(rep('2.3.0-spoken-roast','2.6.0-kula-ultronu'))
# versionCode: typed int (size 8, type 0x10) = 24
pat=struct.pack('<HBBI',8,0,0x10,24); assert d.count(pat)==1,d.count(pat)
i=d.index(pat); d[i:i+8]=struct.pack('<HBBI',8,0,0x10,42)
open('outdex/AndroidManifest.xml','wb').write(d)
