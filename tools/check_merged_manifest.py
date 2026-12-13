#!/usr/bin/env python3
"""Inspect actual packaged manifest (not a substitute for dependency vulnerability scanning)."""
import sys, xml.etree.ElementTree as ET
m=ET.parse(sys.argv[1]).getroot(); n='{http://schemas.android.com/apk/res/android}'; pkg=m.get('package')
allowed={pkg+'.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION','android.permission.CAMERA','android.permission.RECORD_AUDIO','android.permission.VIBRATE','android.permission.USE_BIOMETRIC','android.permission.USE_FINGERPRINT'}
for p in m:
    if p.tag.startswith('uses-permission'):
        name=p.get(n+'name'); assert name in allowed, f'Unexpected permission {name}'
app=m.find('application'); assert app.get(n+'allowBackup')=='false'; assert app.get(n+'usesCleartextTraffic')=='false'
for component in app:
    if component.tag not in {'activity','activity-alias','receiver','service','provider'}: continue
    name=component.get(n+'name'); exported=component.get(n+'exported')
    if exported=='true':
        assert (component.tag=='activity' and name=='com.fixora.app.MainActivity') or (component.tag=='receiver' and name=='androidx.profileinstaller.ProfileInstallReceiver' and component.get(n+'permission')=='android.permission.DUMP'), f'Unexpected exported component: {name}'
    elif exported is None:
        assert not component.findall('intent-filter'), f'Unspecified exported status: {name}'
print('PASS packaged manifest permission and exported-component allowlist')
