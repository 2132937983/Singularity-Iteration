"""Puts the page, the compiled classes and every asset into one file that opens without a server: build/kinesis/lab.html."""
import base64, json, os, re
R = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', '..'))
W, A = os.path.join(R, 'build/kinesis/web'), os.path.join(R, 'build/kinesis/assets')
HIDE = ('floor_', 'ref_')
names = sorted(f[:-5] for f in os.listdir(A) if f.endswith('.arms') and not f.startswith('ref_mine'))
b = lambda p: base64.b64encode(open(p, 'rb').read()).decode()
data = {n: [b(os.path.join(A, n + '.arms')), b(os.path.join(A, n + '.png'))] for n in names}
titles = {}
for n in names:
    raw = open(os.path.join(A, n + '.arms'), 'rb').read()
    titles[n] = n
js = open(os.path.join(W, 'out/classes.js')).read()
js = re.sub(r'//# sourceMappingURL=.*', '', js).replace('</script', '<\\/script')
page = open(os.path.join(R, 'tools/kinesis/web/lab.html')).read()
page = page.replace('/*CLASSES*/', js, 1).replace('/*LAB*/', open(os.path.join(R, 'tools/kinesis/web/lab.js')).read(), 1).replace('/*DATA*/', 'const ASSETS=' + json.dumps(data) + ';', 1)
out = os.path.join(R, 'build/kinesis/lab.html')
open(out, 'w').write(page)
print(out, len(page))
