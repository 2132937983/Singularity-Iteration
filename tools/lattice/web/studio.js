// PROJECT BASTION II: the page for the offline studio (studio.swift) : window.shoot({film, t, cam, w, h}) gives one picture.
import { Engine, draw } from './gl.js';
import { overlay } from './ink.js';
import { FILMS } from './films.js';
import { check } from './check.js';
const gl = document.createElement('canvas'), flat = document.createElement('canvas'), x = flat.getContext('2d'); let e; const made = {};
window.ready = (async () => { e = await new Engine(gl).load(); return 1; })();
window.stat = () => e.stat;
window.check = async (name, o = {}) => { await window.ready; const f = FILMS[name]; return JSON.stringify(check(e, made[f.base.name] ??= f.base(e), f, { film: name, ...o }), null, 1); };
/** grid: names of views: the same moment from several places, side by side. */
window.shoot = async o => {
  if (o.grid) { const n = o.grid.length, c = Math.ceil(Math.sqrt(n)), r = Math.ceil(n / c), w = o.w || 1280, h = o.h || 720, W = w / c - 2 | 0, H = h / r - 2 | 0, a = document.createElement('canvas'), y = a.getContext('2d'); a.width = w; a.height = h; y.fillStyle = '#000'; y.fillRect(0, 0, w, h);
    for (let i = 0; i < n; i++) { const [view, word] = o.grid[i]; await window.shoot({ ...o, grid: null, view, w: W, h: H }); const X = (i % c) * (w / c) + 1 | 0, Y = (i / c | 0) * (h / r) + 1 | 0; y.drawImage(flat, X, Y); y.font = `600 ${h / 54 | 0}px -apple-system, 'PingFang SC'`; y.fillStyle = '#0009'; const l = y.measureText(word).width; y.fillRect(X + 10, Y + 10, l + 16, h / 34); y.fillStyle = '#fff'; y.textBaseline = 'middle'; y.fillText(word, X + 18, Y + 10 + h / 68); }
    return a.toDataURL('image/png'); }
  await window.ready; const f = FILMS[o.film]; if (!f) throw new Error('no film ' + o.film);
  e.debug = o.debug; const s = made[f.base.name] ??= f.base(e).bake(t => console.log(t)); s.full ??= [...s.level]; s.full.forEach((v, i) => s.level[i] = v); const q = f.at(e, s, o.t || 0, o), cam = o.cam || q.cam, w = o.w || 1280, h = o.h || 720;
  draw(e, s, q.frame, cam, w, h, o.ss || 2); flat.width = w; flat.height = h; x.imageSmoothingQuality = 'high'; x.drawImage(gl, 0, 0, w, h); overlay(x, e, s, q, w, h, o);
  return flat.toDataURL('image/png');
};
