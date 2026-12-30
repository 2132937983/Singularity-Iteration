// The page of the suit laboratory: it asks SuitLab for one suit at a time and draws the answer.
const $ = id => document.getElementById(id), DISC = await (await fetch('/names')).json();
const SLOT = {H: '头盔', C: '胸甲', L: '护腿', F: '靴子'};
const FIELDS = [
  ['suit', '战甲', [['nano', '墨脉（纳米）'], ['quantum', '白弧（量子）'], ['eclipse', '日蚀（量子 + 核心）']]],
  ['lined', '活体纳米内衬', [['0', '没有'], ['1', '四件都有']]],
  ['extra', '扩容', [['0', '0'], ['1', '1'], ['2', '2']]],
  ['tier', '单元等级', [['1', 'Mk.I'], ['2', 'Mk.II']]],
  ['scheme', '方案', [['combat', '战斗'], ['mobility', '机动'], ['works', '工程'], ['stealth', '潜行']]],
  ['focus', '主频', [['', '随方案'], ...Object.entries(DISC)]],
  ['second', '第二主频', [['', '随方案'], ...Object.entries(DISC)]],
  ['core', '机体核心', [['propulsion', '推进'], ['graviton', '引力']]],
  ['totality', '食甚', [['0', '否'], ['1', '进行中']]]];
const state = {suit: 'nano', lined: '0', extra: '2', tier: '2', scheme: 'combat', focus: '', second: '', core: 'propulsion', totality: '0', out: new Set()};
for (const [k, v] of new URLSearchParams(location.hash.slice(1))) k === 'out' ? v.split(',').filter(Boolean).forEach(x => state.out.add(x)) : state[k] = v;

const el = (tag, text, cls) => { const e = document.createElement(tag); if (text != null) e.textContent = text; if (cls) e.className = cls; return e; };
function row(tag, cells, cls = []) { const r = el('tr'); cells.forEach((c, i) => r.append(el(tag, c, cls[i]))); return r; }

for (const [key, name, options] of FIELDS) {
  const label = el('label', name), select = el('select');
  for (const [v, t] of options) { const o = el('option', t); o.value = v; select.append(o); }
  select.value = state[key];
  select.id = key;
  select.onchange = () => { state[key] = select.value; load(); };
  label.append(select);
  $('bar').append(label);
}

for (const [text, act] of [['每台只装一处', d => d.best], ['全部装上', () => []]]) {
  const b = el('button', text);
  b.onclick = () => { state.out = new Set(act(last)); load(); };
  $('bar').append(b);
}
let last = null;

async function load() {
  const q = new URLSearchParams({...state, out: [...state.out].join(',')});
  history.replaceState(null, '', '#' + q);
  for (const [key, on] of [['lined', state.suit !== 'nano'], ['second', state.suit !== 'nano'], ['core', state.suit === 'eclipse'], ['totality', state.suit === 'eclipse']]) $(key).disabled = !on;
  if (state.suit === 'nano') q.set('lined', '0');
  draw(await (await fetch('/suit?' + decodeURIComponent(q))).json());
}

function draw(d) {
  last = d;
  $('pieces').replaceChildren(...d.pieces.map(p => {
    const c = el('section', null, 'card'), bay = el('div', null, 'bay');
    c.append(el('h2', `${SLOT[p.slot]}　舱容 ${p.used} / ${p.bay}${p.inner ? `（内衬 ${p.inner}）` : ''}`));
    for (let i = 0; i < p.bay; i++) bay.append(el('i', null, i < p.used ? 'on' : ''));
    c.append(bay);
    for (const u of p.units) {
      const b = el('button', null, 'unit' + (u.in ? u.runs ? '' : ' rest' : ' rest gone')), key = p.slot + ':' + u.id;
      b.append(el('span', u.runs ? '●' : '○'), el('span', u.name), el('small', `${DISC[u.discipline]} · 占 ${u.size} · ${u.in ? u.runs ? u.fixed ? '常驻' : `${u.level} 级` : '收起' : '未装'}`));
      b.title = u.in ? '点一下拆下' : '点一下装上';
      b.onclick = () => { state.out.has(key) ? state.out.delete(key) : state.out.add(key); load(); };
      c.append(b);
    }
    return c;
  }));
  const [patient, greedy] = d.runs, heat = state.suit === 'nano', hours = d.drain ? (d.capacity / d.drain / 72000).toFixed(1) + ' 小时' : '不耗电';
  $('runhead').textContent = `一分钟连按：${heat ? '热量' : '相干度'}`;
  const tile = (v, t) => { const s = el('span'); s.append(el('b', v), t); return s; };
  $('tiles').replaceChildren(tile(`${d.drain} EU/t`, '全部单元都有活干时的耗电'), tile(hours, '满电能撑'), tile(`${patient.total} / ${greedy.total}`, '行动次数：耐心 / 透支'),
    tile(`${greedy.locked.toFixed(0)} 秒`, '透支后的锁定'), ...(greedy.totality ? [tile(`${greedy.totality.toFixed(0)} 秒`, '食甚')] : []));
  const key = (c, t) => { const s = el('span'), i = el('i'); i.style.background = c; s.append(i, t); return s; };
  $('legend').replaceChildren(key('var(--one)', '耐心：付得起才按'), key('var(--two)', '透支：不够也按两下'));
  plot(patient, greedy, heat);
  const names = [...new Set([...patient.fired, ...greedy.fired].map(f => f.name))], n = (r, k) => r.fired.find(f => f.name === k)?.n ?? 0;
  const t = el('table');
  t.append(row('th', ['行动', '耐心', '透支']), ...names.map(k => row('td', [k, n(patient, k), n(greedy, k)], ['', 'n', 'n'])));
  $('fired').replaceChildren(t);
  $('couplings').replaceChildren(row('th', ['', '耦合', '两台单元', '作用']), ...[...d.couplings].sort((a, b) => b.on - a.on).map(c => { const r = row('td', [c.on ? '●' : '○', c.name, `${c.from} → ${c.to}`, c.does]); if (!c.on) r.className = 'rest'; return r; }));
  $('figures').replaceChildren(row('th', ['单元', '数值', '等级', '现在', '一级时']), ...d.figures.map(f => row('td', [f.unit, f.name, f.level, f.value, f.base], ['', '', 'n', 'n', 'n'])));
}

function plot(a, b, heat) {
  const W = 640, H = 220, L = 40, R = 12, T = 12, B = 26, top = a.cap, x = i => L + (W - L - R) * i / (a.level.length - 1), y = v => H - B - (H - T - B) * v / top;
  const line = (d, c) => `<polyline fill="none" stroke="${c}" stroke-width="2" stroke-linejoin="round" points="${d.map((v, i) => x(i).toFixed(1) + ',' + y(v).toFixed(1)).join(' ')}"/>`;
  let s = `<svg viewBox="0 0 ${W} ${H}" role="img" aria-label="${heat ? '热量' : '相干度'}随时间变化">`;
  for (let k = 0; k <= 4; k++) { const v = top * k / 4; s += `<line x1="${L}" x2="${W - R}" y1="${y(v)}" y2="${y(v)}" stroke="var(--${k ? 'line' : 'axis'})"/><text x="${L - 6}" y="${y(v) + 4}" text-anchor="end">${Math.round(v)}</text>`; }
  for (let k = 0; k <= 6; k++) s += `<text x="${x((a.level.length - 1) * k / 6)}" y="${H - 8}" text-anchor="middle">${k * 10} 秒</text>`;
  if (heat) s += `<line x1="${L}" x2="${W - R}" y1="${y(top * .6)}" y2="${y(top * .6)}" stroke="var(--soft)" stroke-dasharray="3 3"/><text x="${W - R}" y="${y(top * .6) - 5}" text-anchor="end">临界热量从这里起</text>`;
  $('plot').innerHTML = s + line(b.level, 'var(--two)') + line(a.level, 'var(--one)') + `<line id="hair" y1="${T}" y2="${H - B}" stroke="var(--axis)" visibility="hidden"/></svg>`;
  const svg = $('plot').firstChild, tip = $('tip'), hair = $('hair');
  svg.onmousemove = e => {
    const r = svg.getBoundingClientRect(), i = Math.max(0, Math.min(a.level.length - 1, Math.round(((e.clientX - r.left) / r.width * W - L) / (W - L - R) * (a.level.length - 1))));
    hair.setAttribute('x1', x(i)); hair.setAttribute('x2', x(i)); hair.setAttribute('visibility', 'visible');
    tip.textContent = `${(i / 2).toFixed(1)} 秒　耐心 ${a.level[i]}　透支 ${b.level[i]}`;
    tip.style.display = 'block'; tip.style.left = Math.min(innerWidth - 220, e.clientX + 14) + 'px'; tip.style.top = e.clientY + 14 + 'px';
  };
  svg.onmouseleave = () => { tip.style.display = 'none'; hair.setAttribute('visibility', 'hidden'); };
}
load();
