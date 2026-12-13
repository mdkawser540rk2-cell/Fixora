#!/usr/bin/env python3
import pathlib, xml.etree.ElementTree as ET, re, json, hashlib, tomllib
r=pathlib.Path(__file__).resolve().parent.parent
main=r/'app/src/main'; ns='{http://schemas.android.com/apk/res/android}'
def check(label,condition):
    if not condition: raise AssertionError(label)
    print('PASS',label)
xml=list((main/'res').rglob('*.xml'))+[main/'AndroidManifest.xml']; trees=[ET.parse(x) for x in xml]; check('all resource XML well-formed',len(trees)==len(xml))
manifest=trees[-1].getroot(); app=manifest.find('application'); check('source hardware permission allowlist',{x.get(ns+'name') for x in manifest if x.tag.startswith('uses-permission')}=={'android.permission.CAMERA','android.permission.RECORD_AUDIO','android.permission.VIBRATE'}); check('backup and cleartext disabled',app.get(ns+'allowBackup')=='false' and app.get(ns+'usesCleartextTraffic')=='false'); check('one launcher component exported',[(x.tag,x.get(ns+'name')) for x in app if x.get(ns+'exported')=='true']==[('activity','.MainActivity')]); check('no service or provider in source manifest',all(x.tag=='activity' for x in app))
strings=lambda l: {e.get('name'):e.text for e in ET.parse(main/'res'/l/'strings.xml').getroot()}
a,b=strings('values'),strings('values-bn'); check('BN/EN key parity',a.keys()==b.keys()); check('translation format parity',all(re.findall(r'%\d+\$[ds]',a[k])==re.findall(r'%\d+\$[ds]',b[k]) for k in a)); sources='\n'.join(p.read_text() for p in (main/'java').rglob('*.kt')); check('all referenced string IDs exist',set(re.findall(r'R\.string\.(\w+)',sources))<=a.keys()); check('no direct network calls or dangerous APIs',not re.search(r'HttpURLConnection|OkHttpClient|WebView\(|Runtime\.getRuntime\(|getImei\(|getSerial\(',sources.replace('java.lang.Runtime.getRuntime().availableProcessors()', ''))); check('no destructive migration fallback','fallbackToDestructiveMigration' not in sources)
tokens=json.loads((r/'docs/blueprint/design_tokens.json').read_text()); brand=(main/'java/com/fixora/app/core/ui/Brand.kt').read_text().upper(); check('core brand colors match blueprint',all(v[1:].upper() in brand for mode in ['light','dark'] for k,v in tokens[mode].items() if k!='warning'))
def luminance(h):
    rgb=[int(h[i:i+2],16)/255 for i in (1,3,5)]; lin=[v/12.92 if v<=0.04045 else ((v+.055)/1.055)**2.4 for v in rgb]; return sum(x*y for x,y in zip(lin,[.2126,.7152,.0722]))
for mode in ['light','dark']:
    t=tokens[mode]
    for a1,b1 in [('ink','background'),('muted','background'),('muted','surface'),('onPrimary','primary')]:
        x,y=sorted([luminance(t[a1]),luminance(t[b1])]); ratio=(y+.05)/(x+.05); check(f'{mode} {a1}/{b1} contrast {ratio:.2f}:1',ratio>=4.5)
v=tomllib.loads((r/'gradle/libs.versions.toml').read_text())['versions'];check('dependency versions exact',all(not any(c in x for c in ['+','[',']','(',')']) and 'SNAPSHOT' not in x for x in v.values()));check('no keys or APK bundled',not any(p.suffix in ['.jks','.keystore','.apk','.p12'] for p in r.rglob('*')))
print('Static source checks passed; merged manifest, dependencies and Android runtime NOT verified.')
