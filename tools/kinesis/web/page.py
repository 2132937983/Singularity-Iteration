"""Puts the page, the compiled classes and every asset into one file that opens without a server: build/kinesis/lab.html."""
import base64, json, os, re
R = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', '..'))
W, A = os.path.join(R, 'build/kinesis/web'), os.path.join(R, 'build/kinesis/assets')
names = sorted(f[:-5] for f in os.listdir(A) if f.endswith('.arms') and not re.match('ref_mine|(nano|quantum)_[abc]\\.', f))   # swords that were not chosen may lie there still
b = lambda p: base64.b64encode(open(p, 'rb').read()).decode()
data = {n: [b(os.path.join(A, n + '.arms')), b(os.path.join(A, n + '.png'))] for n in names}
# the names of the game itself
text = json.load(open(os.path.join(R, 'src/main/resources/assets/mio_icif/lang/zh_cn.json'), encoding='utf-8'))
source = lambda n: open(os.path.join(R, 'src/main/java/com/miophas/singularity_iteration/common/armament', n), encoding='utf-8').read()
named = {k.rsplit('.', 1)[1]: v for k, v in text.items() if k.startswith('item.mio_icif.') and k.rsplit('.', 1)[1].startswith('item_')}
pairs = re.findall(r'"(item_\w+)", "(\w+)"', source('Issue.java')) + [(i, f) for f, i in re.findall(r'"((?:pack|gear)_\w+)", \w+, "(item_\w+)"', source('Wear.java'))]
titles = {f: named[i] for i, f in pairs}
suit, core = {'nano': '墨脉', 'quantum': '白弧', 'eclipse': '日蚀'}, {'solar_1': '一号太阳能阵列', 'solar_2': '二号太阳能阵列', 'solar_3': '三号太阳能阵列', 'propulsion': '推进核心', 'graviton': '重力子核心'}
titles.update({'bays_' + a: b + '的舱位灯' for a, b in suit.items()})
titles.update({f'core_{a}_{c}': f'{b}的{d}' for a, b in suit.items() for c, d in core.items()})
js = open(os.path.join(W, 'out/classes.js')).read()
js = re.sub(r'//# sourceMappingURL=.*', '', js).replace('</script', '<\\/script')
page = open(os.path.join(R, 'tools/kinesis/web/lab.html')).read()
page = page.replace('/*CLASSES*/', js, 1).replace('/*LAB*/', open(os.path.join(R, 'tools/kinesis/web/lab.js')).read(), 1).replace('/*DATA*/', 'const ASSETS=' + json.dumps(data) + ', NAMES=' + json.dumps(titles, ensure_ascii=False) + ';', 1)
out = os.path.join(R, 'build/kinesis/lab.html')
open(out, 'w').write(page)
print(out, len(page))
