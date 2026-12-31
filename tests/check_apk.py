"""Check the built APK without extracting any assets."""
from pathlib import Path
import hashlib
from zipfile import ZipFile
import sys

allowed = {
    'app.js', 'catalog.js', 'icons.js', 'index.html', 'style.css', 'reader.js', 'library.js',
    'lucide-LICENSE.txt', 'plus-jakarta-sans-LICENSE.txt',
    'space-grotesk-LICENSE.txt', 'plus-jakarta-sans.woff2', 'space-grotesk.woff2'
}
with ZipFile(Path(sys.argv[1])) as apk:
    names = apk.namelist()
    # Pin the inventory of PDFBox 2.0.27.0 font maps and resources, not a directory wildcard.
    resources = sorted(n for n in names if n.startswith('assets/com/tom_roush/'))
    if hashlib.sha256('\n'.join(resources).encode()).hexdigest() != '85b04a730b6dbb776182319ccc198c343b2dce83130fd311793d0d809c04a432':
        sys.exit('Unexpected change to PDFBox assets')
    assets = {n[7:] for n in names if n.startswith('assets/') and n not in resources}
    if assets != allowed:
        sys.exit(f'Unexpected asset changes: {assets ^ allowed}')
    if any(n.lower().endswith(('.pdf', '.epub', '.book', '.jpg', '.jpeg')) for n in names):
        sys.exit('Book file found')
    if not apk.read('assets/catalog.js').startswith(b'const books=[];const groups='):
        sys.exit('Expected empty initial library')
    if 'android.permission.INTERNET'.encode('utf-16le') in apk.read('AndroidManifest.xml'):
        sys.exit('Unexpected network permission')
print('Empty library APK OK')
