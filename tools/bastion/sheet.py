"""All modules on one floor, by daylight: python3 tools/bastion/sheet.py [name ...]"""
import sys
from scene import *

NAMES = {'mast': '整备架', 'dock': '重型整备位', 'arm': '机械臂', 'pylon': '承力柱', 'haunch': '斜撑', 'rafter3': '主梁', 'gate': '分段舱门', 'table': '全息指挥台', 'trolley': '吊车', 'shelf': '格架', 'case': '周转箱',
         'stacker': '堆垛机', 'slab': '相干壁', 'arch': '着装门', 'sled': '抽屉架', 'drawer': '工具抽屉', 'rack': '工具架', 'dais': '部署平台', 'gantry': '桥式吊车', 'busbar': '母线', 'rail4': '吊轨', 'lampbar': '照明条', 'panel3x3': '装甲板'}
if __name__ == '__main__':
    import json as j
    ask = sys.argv[1:] or list(NAMES)
    s = Scene([-30, -1, -30], [30, 14, 30], 420, 420, ss=3)
    s.fill(-30, -1, -30, 30, 0, 30, 'smooth_stone')
    size = {'gate': 9, 'gantry': 12, 'stacker': 8.5, 'pylon': 6.6, 'dock': 5.2, 'arch': 5.4, 'slab': 5.8, 'rail4': 4.5, 'dais': 5, 'busbar': 4.5, 'table': 3.4, 'rafter3': 3.4, 'panel3x3': 3.6, 'mast': 3.6, 'sled': 3.9, 'arm': 4.2, 'haunch': 3.4}
    for n in ask:
        h = size.get(n, 2.6)
        y = 5 if n in ('gantry', 'trolley') else 0
        s.shot(n, [h * .9, y + h * .75, h * 1.15], [0, y + h * (.40 if y == 0 else -.05), 0], 46, NAMES.get(n, n), things=[dict(m=n, at=[0, y, 0], yaw=0, **({'pose': REST} if n == 'arm' else {}))])
    o = s.draw('sheet', os.path.join(OUT, 'sheet'))
    from PIL import Image
    c = 6
    im = Image.new('RGB', (420 * c, 420 * ((len(ask) + c - 1) // c)))
    for i, n in enumerate(ask): im.paste(Image.open(os.path.join(o, n + '.png')), (i % c * 420, i // c * 420))
    im.save(os.path.join(OUT, 'sheet.png'))
