"""Check the built APK without extracting any assets."""
from pathlib import Path
from zipfile import ZipFile
import sys

allowed = {
    'app.js', 'catalog.js', 'icons.js', 'index.html', 'style.css', 'reader.js',
    'lucide-LICENSE.txt', 'plus-jakarta-sans-LICENSE.txt',
    'space-grotesk-LICENSE.txt', 'plus-jakarta-sans.woff2', 'space-grotesk.woff2'
}
with ZipFile(Path(sys.argv[1])) as apk:
    names = apk.namelist()
    assets = {n[7:] for n in names if n.startswith('assets/')}
    if assets != allowed:
        sys.exit(f'Unexpected asset changes: {assets ^ allowed}')
    if any(n.lower().endswith(('.pdf', '.epub')) for n in names):
        sys.exit('Book file found')
    if not apk.read('assets/catalog.js').startswith(b'const books=[];const groups='):
        sys.exit('Expected empty initial library')
    if 'android.permission.INTERNET'.encode('utf-16le') in apk.read('AndroidManifest.xml'):
        sys.exit('Unexpected network permission')
print('Empty library APK OK')
