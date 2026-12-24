import zipfile,sys
src=zipfile.ZipFile("/mnt/user-data/uploads/LOCO.app/LOCO-Spanish-Gemini-2.3.0-KONTROLA-DOCINEK.apk")
o=zipfile.ZipFile('unsigned.apk','w')
new={n:open('outdex/'+n,'rb').read() for n in('classes2.dex','classes4.dex','AndroidManifest.xml')}
for i in src.infolist():
    if i.filename.startswith('assets/dexopt/'): continue
    z=zipfile.ZipInfo(i.filename,(1981,1,1,1,1,2)); z.compress_type=i.compress_type
    o.writestr(z,new.pop(i.filename,None) or src.read(i))
for n,b in new.items():
    z=zipfile.ZipInfo(n,(1981,1,1,1,1,2)); z.compress_type=8; o.writestr(z,b)
o.close()
