// The observer of the Wingman laboratory: plays back one run. Everything shown comes from the trace; nothing is computed here but the picture.
const $ = id => document.getElementById(id), gl = $('c').getContext('webgl2', {antialias: true});
const ACT = {follow: '伴随', guard: '护卫', 'close in': '接近', 'peel off': '脱离', extend: '掠过后拉开', shoot: '射击', dodge: '闪避', intercept: '拦截来弹', search: '搜索', withdraw: '撤下', 'way to it': '绕路接近', 'give up': '放弃', down: '被击落', wait: '等位', /* the words of the game (WingmanIntent) */ protect: '护你', called: '打你点名的', fight: '清场', assist: '解围', close: '回你身边', move: '赶往地点', hold: '驻守', sweep: '清剿区域', focus: '集火', ward: '保护友方', leaving: '打完返航', homeward: '返航', piloted: '被驾驶', swap: '换装', rescue: '救援', finisher: '小队合击', clean_slate: '清白协议', vigil: '守在死亡地点', station: '射击站位', 'flee fuse': '躲爆炸', catch: '去接坠落的同伴', tow: '牵引同伴', feed: '输送电力', picket: '外圈放哨', home: '自己返航'};
const WHY = {NOTHING: '', CALLED: '主人点名', FUSE: '要爆炸', AT_OWNER: '冲着主人', STRUCK_OWNER: '刚打了主人', AT_MATE: '冲着队友', AT_ME: '冲着自己', ARCHER: '在远处射主人', WEAK: '快倒了', NEAR: '离得近', BOSS: '头目', LOST_SIGHT: '跟丢了', OUTNUMBERED: '寡不敌众', OWNER_HURT: '主人受伤', CROWD: '人多', OWNER_BARE: '主人的战甲失去防护', MATE_FALLS: '同伴在坠落', RUNS_DRY: '电量见底', QUIET: '四下无事'};
const PART = ['左推进', '右推进', '核心', '传感', '臂', '数据链'], STAGE = {STEADY: '正常', STRAINED: '吃紧', SURGE: '食甚', WANES: '食甚将尽', DARK: '失相', WAKES: '刚恢复'};
const worn = v => PART.map((p, i) => [p, (v >>> i*5 & 31)/31]).filter(x => x[1] > .04);
const WAY = {DIRECT: '直取', FLANK: '绕后', RUN: '高速掠过', DIVE: '俯冲', STAND: '据位', CIRCLE: '环绕'};
const JOB = {ESCORT: '伴随', GUARD: '护卫', STRIKE: '攻击', RELIEVE: '解围', SEARCH: '搜索', CATCH: '接应坠落', TOW: '牵引', FEED: '供能', PICKET: '放哨'};
const SCENE = {walk: '一架伴随：主人走走停停、东张西望', fast6: '六架高速编队：主人每 tick 2.4 格，大弯', turns: '六架：主人每 tick 3 格，直角转弯，骤停', tunnel: '六架过一宽两高的隧道，有拐角和门', shut: '隧道在主人身后塌了，要另找路', zigzag: '三架：主人每半秒换一次方向',
  horde: '四架对八僵尸、三弓箭手、两苦力怕、一蜘蛛', caged: '一个够不着的（玻璃笼）和两个打得到的', fallen: '五架里有两架中途被击落', one6: '六架，一次只来一个僵尸', brutes: '六种核心混编，对三个重击手和四个飞行单位', boss: '六架对一个会飞、会射、打得重的首领，不时来僵尸', archers: '六个弓箭手射主人：漏过来多少',
  hurt: '开战时小队已经重伤', calls: '主人每 15 tick 换一个点名目标', walls: '树和墙之间，许多敌人看不见', room: '低矮有柱的大厅', lag: '主人的位置每三 tick 才到一次', run: '主人边跑边被六只快的追',
  story: '全程：从基地出发穿过峡谷，途中一架被击落；尽头遇袭，主人食甚、随后失相，补位机赶到', canyon: '六架穿过有石柱与天然拱的弯曲峡谷，每 tick 1.1 格', shaft: '三架跟着主人下两格宽三十格深的竖井再上来', falls: '和平中，六架里一架在 24 格高处被击落', low: '同样的坠落，只有 9 格高', two: '高速飞行中两架同时被击落', alone: '只有两架，剩下的一架自己也带伤', eclipse: '主人食甚 8 秒，随后失相 12 秒，敌人不断', dark: '战斗中战甲毫无预兆地失相', rest: '三分钟平静，第三分钟有人从林子里出来', dry: '四架里一架快没电', worn: '敌群，对一支带伤的小队'};
const POSTURE = {PRESS: '压制', FIGHT: '交战', COVER: '掩护', EXTRACT: '脱离'};
const KIT = {NANO: '墨脉', QUANTUM: '白弧', APEX: '日蚀', PLAIN: '普通甲', SOLAR: '日光核心', PROPULSION: '推进核心', GRAVITY: '引力核心', NONE: '无核心', BLADE: '刀剑', HEAVY: '重武器', SHOT: '射击', BLAST: '爆炸武器', FIST: '徒手'};
const ARC = {SURGE: [1, .82, .5], WANES: [1, .55, .35], DARK: [.45, .5, .6], STRAINED: [1, .75, .4], WAKES: [.6, .8, 1]};
const HUE = [[.62, .83, 1], [.78, .72, 1], [.55, .95, .85], [1, .85, .6], [.95, .7, .85], [.8, .95, .6], [.7, .8, .9], [1, 1, 1]];

// ---- one box, drawn many times: centre, half size, colour
const vs = `#version 300 es
layout(location=0) in vec3 p; layout(location=1) in vec3 n; layout(location=2) in vec3 at; layout(location=3) in vec3 half_; layout(location=4) in vec4 col; layout(location=5) in float yaw;
uniform mat4 m; uniform float cut; out vec4 c; out vec3 w;
void main(){ float s=sin(yaw),k=cos(yaw); vec3 q=p*half_; q=vec3(q.x*k-q.z*s,q.y,q.x*s+q.z*k); w=at+q; vec3 r=vec3(n.x*k-n.z*s,n.y,n.x*s+n.z*k); float l=.62+.25*r.y+.13*r.x; c=vec4(col.rgb*l,col.a); gl_Position=at.y>cut?vec4(9.,9.,9.,1.):m*vec4(w,1.); }`;
const fs = `#version 300 es
precision highp float; in vec4 c; in vec3 w; uniform vec3 eye; out vec4 o;
void main(){ float f=exp(-distance(w,eye)*.006); o=vec4(mix(vec3(.043,.055,.075),c.rgb,f),c.a); }`;
const lvs = `#version 300 es
layout(location=0) in vec3 p; layout(location=1) in vec4 col; uniform mat4 m; out vec4 c; void main(){ c=col; gl_Position=m*vec4(p,1.); }`;
const lfs = `#version 300 es
precision mediump float; in vec4 c; out vec4 o; void main(){ o=c; }`;
function prog(v, f) { const p = gl.createProgram(); for (const [t, s] of [[gl.VERTEX_SHADER, v], [gl.FRAGMENT_SHADER, f]]) { const x = gl.createShader(t); gl.shaderSource(x, s); gl.compileShader(x); if (!gl.getShaderParameter(x, gl.COMPILE_STATUS)) throw gl.getShaderInfoLog(x); gl.attachShader(p, x); } gl.linkProgram(p); return p; }
const box = prog(vs, fs), line = prog(lvs, lfs);
const cube = []; for (const [n, u, v] of [[[1,0,0],[0,1,0],[0,0,1]], [[-1,0,0],[0,0,1],[0,1,0]], [[0,1,0],[0,0,1],[1,0,0]], [[0,-1,0],[1,0,0],[0,0,1]], [[0,0,1],[1,0,0],[0,1,0]], [[0,0,-1],[0,1,0],[1,0,0]]]) for (const [a, b] of [[-1,-1],[1,-1],[1,1],[-1,-1],[1,1],[-1,1]]) cube.push(...[0,1,2].map(i => n[i] + a*u[i] + b*v[i]), ...n);
const cb = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, cb); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(cube), gl.STATIC_DRAW);
function batch() { const vao = gl.createVertexArray(), b = gl.createBuffer(); gl.bindVertexArray(vao); gl.bindBuffer(gl.ARRAY_BUFFER, cb); gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 3, gl.FLOAT, false, 24, 0); gl.enableVertexAttribArray(1); gl.vertexAttribPointer(1, 3, gl.FLOAT, false, 24, 12);
  gl.bindBuffer(gl.ARRAY_BUFFER, b); for (const [i, n, o] of [[2,3,0],[3,3,12],[4,4,24],[5,1,40]]) { gl.enableVertexAttribArray(i); gl.vertexAttribPointer(i, n, gl.FLOAT, false, 44, o); gl.vertexAttribDivisor(i, 1); } return {vao, b, n: 0}; }
const still = batch(), moving = batch(), lv = gl.createVertexArray(), lb = gl.createBuffer();
gl.bindVertexArray(lv); gl.bindBuffer(gl.ARRAY_BUFFER, lb); gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 3, gl.FLOAT, false, 28, 0); gl.enableVertexAttribArray(1); gl.vertexAttribPointer(1, 4, gl.FLOAT, false, 28, 12);
const fill = (b, a) => { gl.bindBuffer(gl.ARRAY_BUFFER, b.b); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(a), gl.DYNAMIC_DRAW); b.n = a.length / 11; };

// ---- camera
let yaw = .8, pitch = .75, far = 34, look = [48, 1, 48], run = null, at = 0, playing = false, picked = 0;
const mul = (a, b) => { const o = new Float32Array(16); for (let i = 0; i < 4; i++) for (let j = 0; j < 4; j++) for (let k = 0; k < 4; k++) o[i*4+j] += b[i*4+k] * a[k*4+j]; return o; };
function camera() {
  const e = [look[0] + Math.cos(yaw)*Math.cos(pitch)*far, look[1] + Math.sin(pitch)*far, look[2] + Math.sin(yaw)*Math.cos(pitch)*far];
  const f = [0,1,2].map(i => (look[i]-e[i])/far), r0 = [-f[2], 0, f[0]], rl = Math.hypot(...r0), r = r0.map(x => x/rl), u = [r[1]*f[2]-r[2]*f[1], r[2]*f[0]-r[0]*f[2], r[0]*f[1]-r[1]*f[0]];
  const d = (a, b) => a[0]*b[0]+a[1]*b[1]+a[2]*b[2], view = new Float32Array([r[0],u[0],-f[0],0, r[1],u[1],-f[1],0, r[2],u[2],-f[2],0, -d(r,e),-d(u,e),d(f,e),1]);
  const s = 1/Math.tan(.45), asp = gl.canvas.width/gl.canvas.height, n = .2, z = 600;
  return {e, r, u, m: mul(new Float32Array([s/asp,0,0,0, 0,s,0,0, 0,0,(z+n)/(n-z),-1, 0,0,2*z*n/(n-z),0]), view)};
}
let drag = null;
$('c').onpointerdown = e => { drag = [e.clientX, e.clientY, e.button || e.shiftKey]; $('c').setPointerCapture(e.pointerId); };
$('c').onpointermove = e => { if (!drag) return; const dx = e.clientX-drag[0], dy = e.clientY-drag[1]; if (drag[2]) { const c = camera(), k = far*.0016; look = look.map((v, i) => v - c.r[i]*dx*k + c.u[i]*dy*k); } else { yaw += dx*.006; pitch = Math.max(-.2, Math.min(1.55, pitch + dy*.006)); } drag[0] = e.clientX; drag[1] = e.clientY; };
$('c').onpointerup = () => drag = null; $('c').oncontextmenu = e => e.preventDefault();
$('c').onwheel = e => { e.preventDefault(); far = Math.max(3, Math.min(200, far*Math.exp(e.deltaY*.001))); };

// ---- a run
let shown = -1;
async function load() {
  $('run').textContent = '计算中…';
  const what = [$('scene').value, $('policy').value, $('seed').value];
  const got = window.RUNS ? await packed(what) : await (await fetch(`/run?${what.join('&')}`)).json();
  $('run').textContent = '运行';
  show(got);
}
/** The page of `run.sh export` has its runs in it; another choice of scene or policy takes the run there is. */
async function packed(what) {
  const names = Object.keys(RUNS), near = names.find(n => n === what.join()) || names.find(n => n.startsWith(what[0] + ',' + what[1])) || names.find(n => n.startsWith(what[0] + ',')) || names[0], a = near.split(',');
  $('scene').value = a[0]; $('policy').value = a[1]; $('seed').value = a[2];
  const bytes = Uint8Array.from(atob(RUNS[near]), c => c.charCodeAt(0));
  return JSON.parse(await new Response(new Blob([bytes]).stream().pipeThrough(new DecompressionStream('gzip'))).text());
}
/** A recording of the game (/mio_icif wingman record) or a trace of the lab. */
async function open_(file) {
  try { const got = JSON.parse(await file.text()); if (!got.ticks?.length || !got.blocks || !got.kits) throw '不是僚机记录'; show(got); $('what').textContent = `游戏录制：${file.name}（${got.what}）`; }
  catch (e) { $('what').textContent = `打不开 ${file.name}：${e.message || e}`; }
}
function show(got) {
  run = got;
  shown = -1;
  $('what').textContent = SCENE[run.scene] || run.what;
  const a = [];
  for (let i = 0; i < run.blocks.length; i += 5) { const [x, y, z, n, k] = run.blocks.slice(i, i+5), g = k === 2 ? [.35, .55, .65, .35] : [.23 + y*.018, .26 + y*.018, .31 + y*.02, 1]; a.push(x+n/2, y+.5, z+.5, n/2, .5, .5, ...g, 0); }
  const big = Math.max(run.size[0], run.size[2], 40); a.push(run.size[0]/2, -.05, run.size[2]/2, big, .05, big, .10, .12, .15, 1, 0);
  for (let i = -big/2; i <= big*1.5; i += 8) for (const [x, z, p, q] of [[i, run.size[2]/2, .015, big], [run.size[0]/2, i, big, .015]]) a.push(x, .005, z, p, .006, q, .2, .24, .3, 1, 0);
  // a closed hall: its roof would hide everything
  if (run.size[1] <= 8) for (let i = 0; i < a.length; i += 11) if (a[i+1] > 2.6) { a[i+4] = 0; a[i+9] = 0; }
  fill(still, a);
  $('cut').checked = run.scene === 'shaft' || run.scene === 'tunnel' || run.scene === 'shut' || run.scene === 'room' || run.scene === 'story';
  at = 0; look = run.ticks[0].o.slice(0, 3); $('at').max = run.ticks.length - 1; picked = window.RUNS ? -1 : 0;
}
const lerp = (a, b, t) => a + (b-a)*t;
function draw() {
  const c = gl.canvas, w = c.clientWidth*devicePixelRatio|0, h = c.clientHeight*devicePixelRatio|0; if (c.width !== w || c.height !== h) { c.width = w; c.height = h; }
  gl.viewport(0, 0, w, h); gl.clearColor(.043, .055, .075, 1); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT); gl.enable(gl.DEPTH_TEST); gl.enable(gl.BLEND); gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
  if (!run) return;
  const i = Math.min(run.ticks.length-1, at|0), f = at - i, k = run.ticks[i], q = run.ticks[Math.min(run.ticks.length-1, i+1)], b = [], l = [];
  const seg = (a, z, col) => l.push(...a, ...col, ...z, ...col);
  const o = [0,1,2].map(j => lerp(k.o[j], q.o[j], f)), oy = Math.atan2(k.o[5], k.o[3]);
  b.push(o[0], o[1]+.75, o[2], .22, .75, .3, .95, .95, .95, 1, oy, o[0], o[1]+1.66, o[2], .24, .22, .24, 1, .9, .75, 1, oy); seg([o[0], o[1]+1.6, o[2]], [o[0]+k.o[3]*2, o[1]+1.6, o[2]+k.o[5]*2], [1,1,1,.6]);
  if (k.w && ARC[k.w[0]]) { const c = ARC[k.w[0]], r = k.w[0] === 'WANES' ? .6 + k.w[1]/60 : 1.1; for (let t = 0; t < 32; t++) { const u = t*Math.PI/16, v = u+Math.PI/16; seg([o[0]+Math.cos(u)*r, o[1]+1, o[2]+Math.sin(u)*r], [o[0]+Math.cos(v)*r, o[1]+1, o[2]+Math.sin(v)*r], [...c, .9]); } }
  const mobs = {}; for (const m of k.m) mobs[m[0]] = m;
  k.d.forEach((d, n) => {
    const e = q.d[n], p = [1,2,3].map(j => lerp(d[j], e[j], f)), v = d.slice(4, 7), sp = Math.hypot(...v), col = HUE[n%8], on = n === picked, face = mobs[d[8]] ? Math.atan2(mobs[d[8]][4]-p[2], mobs[d[8]][2]-p[0]) : sp > .05 ? Math.atan2(v[2], v[0]) : 0, a = d[7] > 0 ? 1 : .25;
    b.push(p[0], p[1]+.95, p[2], .2, .5, .3, ...col, a, face, p[0], p[1]+1.62, p[2], .16, .18, .16, ...col.map(x => x*.8), a, face, p[0]-Math.cos(face)*.28, p[1]+1.15, p[2]-Math.sin(face)*.28, .1, .28, .24, ...col.map(x => x*.5), a, face);
    seg([p[0], p[1]+.9, p[2]], [p[0]+v[0]*3, p[1]+.9+v[1]*3, p[2]+v[2]*3], [...col, .9]);
    if (d[14] > 0) { const j = k.d.findIndex(x => x[0] === d[14]); if (j >= 0) { const y = [1,2,3].map(c => lerp(k.d[j][c], q.d[j][c], f)); seg([p[0], p[1]+.8, p[2]], [y[0], y[1]+1.6, y[2]], [.7, .95, 1, 1]); } }
    if ($('trail').checked) for (let t = Math.max(1, i-(on ? 60 : 24)); t <= i; t++) { const x = run.ticks[t-1].d[n], y = run.ticks[t].d[n]; if (x && Math.hypot(x[1]-y[1], x[2]-y[2], x[3]-y[3]) < 9) seg([x[1], x[2]+.9, x[3]], [y[1], y[2]+.9, y[3]], [...col, (t-i+(on ? 60 : 24))/(on ? 60 : 24)*.8]); }
    if ($('goal').checked) { if (d[12]) seg([p[0], p[1]+.2, p[2]], d[12], [...col, .28]); let was = p; for (let t = 0; t < d[13].length; t += 3) { const x = d[13].slice(t, t+3); seg(was, x, [1,1,1,.35]); was = x; } if (mobs[d[8]]) { const m = mobs[d[8]]; seg([p[0], p[1]+1.2, p[2]], [m[2], m[3]+1, m[4]], [1,.55,.4,on ? .8 : .3]); } }
  });
  for (const m of k.m) { const n = q.m.find(x => x[0] === m[0]) || m, kd = run.kinds[m[1]], p = [2,3,4].map(j => lerp(m[j], n[j], f)), hot = m[7] && i%6 < 3; b.push(p[0], p[1]+kd[2]/2, p[2], kd[1]/2, kd[2]/2, kd[1]/2*.7, ...(hot ? [1,1,1] : m[6] === -10 ? [.85,.32,.25] : [.6,.35,.42]), 1, 0, p[0], p[1]+kd[2]+.35, p[2], .5*m[5], .04, .04, 1, .5, .4, 1, 0); }
  for (const s of k.s) { const p = [s[1]+s[4]*f, s[2]+s[5]*f, s[3]+s[6]*f]; seg([p[0]-s[4]*.6, p[1]-s[5]*.6, p[2]-s[6]*.6], p, s[0] ? [.7,.9,1,1] : [1,.5,.3,1]); }
  if ($('mem').checked) for (const x of k.k || []) { const r = Math.max(.35, x[5]), a = x[4]*(x[4] < 1 ? .9 : .35); for (let t = 0; t < 20; t++) { const u = t*Math.PI/10, v = u+Math.PI/10; seg([x[1]+Math.cos(u)*r, x[2]+.06, x[3]+Math.sin(u)*r], [x[1]+Math.cos(v)*r, x[2]+.06, x[3]+Math.sin(v)*r], x[4] < 1 ? [1,.8,.3,a] : [.6,.8,1,a]); } }
  if ($('lock').checked) { const d = k.d[picked]; look = look.map((v, j) => lerp(v, (d ? lerp(d[1+j], q.d[picked][1+j], f) : o[j]) + (j === 1 ? 1 : 0), .2)); }
  const cam = camera(); fill(moving, b);
  gl.useProgram(box); gl.uniformMatrix4fv(gl.getUniformLocation(box, 'm'), false, cam.m); gl.uniform3fv(gl.getUniformLocation(box, 'eye'), cam.e);
  // cut open: the blocks over the owner's head are left out
  for (const x of [moving, still]) { gl.uniform1f(gl.getUniformLocation(box, 'cut'), x === still && $('cut').checked ? Math.floor(o[1]+.5)+2 : 1e4); gl.bindVertexArray(x.vao); gl.drawArraysInstanced(gl.TRIANGLES, 0, 36, x.n); }
  gl.useProgram(line); gl.uniformMatrix4fv(gl.getUniformLocation(line, 'm'), false, cam.m); gl.bindVertexArray(lv); gl.bindBuffer(gl.ARRAY_BUFFER, lb); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(l), gl.DYNAMIC_DRAW); gl.depthMask(false); gl.drawArrays(gl.LINES, 0, l.length/7); gl.depthMask(true);
}
function panel() {
  const i = Math.min(run.ticks.length-1, at|0); if (i === shown) return; shown = i;
  const k = run.ticks[i], was = run.ticks[Math.max(0, i-1)], post = (k.p || '').split(' ');
  $('t').textContent = `${i} tick · ${(i/20).toFixed(2)} s`; $('at').value = i;
  $('squad').innerHTML = `<h3>主人 ${k.o[6]} / 20 血${k.w ? ` · 战甲${STAGE[k.w[0]]}${k.w[1] ? ` ${(k.w[1]/20).toFixed(1)} s` : ''}` : ''}${k.p ? ` · 小队姿态 ${POSTURE[post[0]]}（己方占比 ${(post[1]*100).toFixed(0)}%）` : ''}</h3>` + k.d.map((d, n) => { const v = Math.hypot(d[4], d[5], d[6]), a = Math.hypot(d[4]-was.d[n][4], d[5]-was.d[n][5], d[6]-was.d[n][6]); return `<div class="w${n === picked ? ' on' : ''}" data-n="${n}"><b style="color:rgb(${HUE[n%8].map(x => x*255|0)})">僚机 ${n+1}</b> <i>${run.kits[d[0]].split(' ').map(x => KIT[x] || x).join(' · ')}</i><br>${ACT[d[9]] || d[9]}${d[8] > 0 ? ' #' + d[8] : ''}${WAY[d[11]] ? ' · ' + WAY[d[11]] : ''}${WHY[d[10]] ? ' <i>因为' + WHY[d[10]] + '</i>' : ''}<div class="bar"><span style="width:${d[7]*100}%"></span></div><i>速度 ${v.toFixed(2)} 格/tick · 加速度 ${a.toFixed(2)}</i>${worn(d[15] || 0).map(x => `<br><i style="color:${x[1] >= .75 ? 'var(--red)' : 'var(--dim)'}">${x[0]}磨损 ${(x[1]*100).toFixed(0)}%</i>`).join('')}</div>`; }).join('');
  let s = ''; for (let t = i, n = 0; t >= 0 && n < 40; t--) for (const x of run.ticks[t].n || []) { s += `<div class="${i-t < 20 ? 'now' : ''}">${String(t).padStart(4)}  ${x.replace(/\((\w+)\)$/, (_, w) => WHY[w] ? '（' + WHY[w] + '）' : '').replace(/^W/, '僚机 ').replace('->', '→').replace(/[A-Z]{3,}/g, w => JOB[w] || w)}</div>`; n++; }
  $('log').innerHTML = s || (run.policy === 'old' ? '旧规则没有可读的理由。' : '');
}
$('squad').onclick = e => { const w = e.target.closest('.w'); if (w) { picked = +w.dataset.n; shown = -1; } };
$('play').onclick = () => { playing = !playing; $('play').textContent = playing ? '暂停' : '播放'; };
$('back').onclick = () => { at = Math.max(0, (at|0)-1); }; $('next').onclick = () => { at = Math.min(run.ticks.length-1, (at|0)+1); };
$('at').oninput = () => at = +$('at').value;
$('file').onchange = e => { if (e.target.files[0]) open_(e.target.files[0]); e.target.value = ''; };
ondragover = e => e.preventDefault(); ondrop = e => { e.preventDefault(); if (e.dataTransfer.files[0]) open_(e.dataTransfer.files[0]); };
$('run').onclick = load; $('scene').onchange = load; $('policy').onchange = load;
onkeydown = e => { if (e.target.tagName === 'INPUT') return; if (e.key === ' ') { e.preventDefault(); $('play').click(); } if (e.key === 'ArrowLeft') $('back').click(); if (e.key === 'ArrowRight') $('next').click(); if (e.key >= '1' && e.key <= '8') { picked = Math.min(run.ticks[0].d.length-1, e.key-1); shown = -1; } };
let last = 0;
function loop(t) { if (playing && run) { at += Math.min(.1, (t-last)/1000)*20*$('speed').value; if (at >= run.ticks.length-1) at = 0; } last = t; draw(); if (run) panel(); requestAnimationFrame(loop); }
// for pictures: #scene,policy,seed,tick,yaw,pitch,distance
(async () => { for (const [n, w] of window.RUNS ? [...new Set(Object.keys(RUNS).map(n => n.split(',')[0]))].map(n => [n, n]) : await (await fetch('/scenes')).json()) $('scene').add(new Option(SCENE[n] || w, n)); if (window.RUNS) { $('seed').disabled = true; $('run').hidden = true; $('lock').checked = true; far = 26; pitch = .4; } const a = location.hash.slice(1).split(','); if (a[0]) { $('scene').value = a[0]; $('policy').value = a[1]; $('seed').value = a[2]; } await load(); if (a[3]) { at = +a[3]; look = run.ticks[at].o.slice(0, 3); } else if (window.RUNS) $('play').click(); if (a[4]) { yaw = +a[4]; pitch = +a[5]; far = +a[6]; } requestAnimationFrame(loop); })();
