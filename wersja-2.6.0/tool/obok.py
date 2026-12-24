import re
p='outdex/AndroidManifest.xml'; d=bytearray(open(p,'rb').read())
def sub(a,b,n):
    global d
    assert len(a)==len(b); x,y=a.encode('utf-16le'),b.encode('utf-16le'); assert d.count(x)==n,(a,d.count(x)); d=d.replace(x,y)
sub('com.locospanish.ai.DYNAMIC','com.locospanish.v2.DYNAMIC',1)
sub('com.locospanish.ai.androidx-startup','com.locospanish.v2.androidx-startup',1)
sub('com.locospanish.ai\0','com.locospanish.v2\0',1)
sub('LOCO Spanish AI','LOCO 2.6 Ultron',1)
open(p,'wb').write(d)
