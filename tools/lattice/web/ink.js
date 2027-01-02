// PROJECT BASTION II: what is written over the picture (in the game: the layer of the HUD). Black and white; a word settles, then it stands still.
import { spot } from './gl.js';
import { clamp, hash, E as Ease, part } from './math.js';
const HAN = '"PingFang SC","Microsoft YaHei","Noto Sans CJK SC",sans-serif', NUM = '"SF Mono",Menlo,Consolas,monospace';
/** A line that settles from left to right; what has not settled shows figures of the same thing, not noise. */
export function settle(t, k, seed = 0) { if (k >= 1) return t; const n = [...t], at = k * (n.length + 3), tick = Math.floor(k * 14); return n.map((c, i) => i < at - 3 ? c : i < at ? c == ' ' ? ' ' : '0123456789'[hash(i, tick, seed) * 10 | 0] : '').join(''); }
/** o: title, sub, rows [[name, value]], a 0..1 (it opens and closes), side 1/-1, up, tone 'white'|'black', bar 0..1, warn */
export function tag(x, w, h, p, o) {
  const a = clamp(o.a ?? 1); if (!p || a <= 0) return; const u = h / 720 * (o.scale || 1), s = o.side || 1, k = Ease.out(part(a, 0, .45)), b = part(a, .3, 1), X = p[0], Y = p[1], ex = X + s * 26 * u * k, ey = Y - (o.up ?? 34) * u * k, big = 15 * u, small = 11 * u;
  x.lineWidth = Math.max(1, 1.2 * u); x.strokeStyle = '#fff'; x.fillStyle = '#fff'; x.beginPath(); x.moveTo(X, Y); x.lineTo(ex, ey); x.stroke(); x.fillRect(X - 2.5 * u, Y - 2.5 * u, 5 * u, 5 * u); if (b <= 0) return;
  x.font = `600 ${big}px ${HAN}`; const rows = o.rows || []; let W = Math.max(x.measureText(o.title || '').width, 60 * u); x.font = `${small}px ${NUM}`; W = Math.max(W, x.measureText(o.sub || '').width); x.font = `${small}px ${HAN}`; for (const r of rows) W = Math.max(W, x.measureText(r[0]).width + x.measureText(r[1]).width + 22 * u);
  W += 18 * u; const H = (o.title ? 24 : 6) * u + (o.sub ? 15 * u : 0) + rows.length * 16 * u + (o.bar != null ? 9 * u : 0) + 5 * u, k2 = Ease.out(b), x0 = s > 0 ? ex : ex - W * k2; let y0 = ey - 12 * u;
  const used = x.used ??= [], X0 = s > 0 ? ex : ex - W; for (let i = 0; i < 6; i++) { const q = used.find(r => X0 < r[2] + 6 * u && X0 + W > r[0] - 6 * u && y0 < r[3] + 6 * u && y0 + H > r[1] - 6 * u); if (!q) break; y0 = q[1] - H - 8 * u; } used.push([X0, y0, X0 + W, y0 + H]); if (Math.abs(y0 + 12 * u - ey) > 1) { x.beginPath(); x.moveTo(ex, ey); x.lineTo(ex, y0 + H); x.stroke(); }
  x.save(); x.beginPath(); x.rect(x0, y0, W * k2, H); x.clip(); x.fillStyle = o.tone == 'white' ? 'rgba(244,247,250,.96)' : 'rgba(6,8,10,.80)'; x.fillRect(x0, y0, W, H); const L = s > 0 ? ex : ex - W, ink = o.tone == 'white' ? '#07090b' : '#fff'; x.fillStyle = o.warn ? '#ff4a3d' : ink; x.fillRect(s > 0 ? L : L + W - 3 * u, y0, 3 * u, H);
  let y = y0 + 17 * u; x.textBaseline = 'alphabetic'; x.fillStyle = ink; if (o.title) { x.font = `600 ${big}px ${HAN}`; x.fillText(settle(o.title, b * 1.4), L + 10 * u, y); y += (o.sub ? 15 : 17) * u; } else y -= 3 * u;
  if (o.sub) { x.globalAlpha = .62; x.font = `${small}px ${NUM}`; x.fillText(settle(o.sub, b * 1.2, 3), L + 10 * u, y); x.globalAlpha = 1; y += 16 * u; }
  for (const r of rows) { x.font = `${small}px ${HAN}`; x.globalAlpha = .62; x.fillText(r[0], L + 10 * u, y); x.globalAlpha = 1; x.fillStyle = r[2] || ink; x.fillText(settle(r[1], b * 1.2, 5), L + W - 8 * u - x.measureText(r[1]).width, y); x.fillStyle = ink; y += 16 * u; }
  if (o.bar != null) { x.globalAlpha = .25; x.fillRect(L + 10 * u, y - 8 * u, W - 18 * u, 3 * u); x.globalAlpha = 1; x.fillRect(L + 10 * u, y - 8 * u, (W - 18 * u) * o.bar * b, 3 * u); } x.restore();
}
/** Words at a place, without a box. */
export function word(x, w, h, p, t, a = 1, o = {}) { if (!p || a <= 0) return; const u = h / 720; x.globalAlpha = clamp(a); x.font = `${o.bold ? 600 : 400} ${(o.size || 12) * u}px ${o.num ? NUM : HAN}`; x.textAlign = o.align || 'center'; x.textBaseline = 'middle'; x.lineWidth = 3 * u; x.strokeStyle = 'rgba(0,0,0,.6)'; x.strokeText(t, p[0], p[1]); x.fillStyle = o.ink || '#fff'; x.fillText(t, p[0], p[1]); x.globalAlpha = 1; x.textAlign = 'left'; }
/** The point of sight: eight short corners that close on what is looked at. box: [x0 y0 x1 y1] */
export function sight(x, h, b, a = 1) { const u = h / 720, [x0, y0, x1, y1] = b, l = Math.min(18 * u, (x1 - x0) * .3); x.globalAlpha = a; x.strokeStyle = '#fff'; x.lineWidth = 2 * u; x.beginPath(); for (const [X, Y, s, t] of [[x0, y0, 1, 1], [x1, y0, -1, 1], [x1, y1, -1, -1], [x0, y1, 1, -1]]) { x.moveTo(X + s * l, Y); x.lineTo(X, Y); x.lineTo(X, Y + t * l); } x.stroke(); x.globalAlpha = 1; }
export function caption(x, w, h, t, sub, a = 1) { if (!t || a <= 0) return; const u = h / 720; x.globalAlpha = a; const g = x.createLinearGradient(0, h - 90 * u, 0, h); g.addColorStop(0, 'rgba(0,0,0,0)'); g.addColorStop(1, 'rgba(0,0,0,.66)'); x.fillStyle = g; x.fillRect(0, h - 90 * u, w, 90 * u); x.fillStyle = '#fff'; x.textBaseline = 'alphabetic'; x.font = `600 ${19 * u}px ${HAN}`; x.fillText(t, 26 * u, h - 24 * u); if (sub) { const m = x.measureText(t).width; x.globalAlpha = a * .72; x.font = `${14 * u}px ${HAN}`; x.fillText(sub, 26 * u + m + 16 * u, h - 24 * u); } x.globalAlpha = 1; }
export function overlay(x, e, s, q, w, h, o) {
  x.used = [];
  for (const f of q.ink || []) { x.save(); f(x, w, h, p => { const c = spot(e, p); return c; }); x.restore(); }
  const t = o.title ?? q.title; if (t && !o.bare) { x.save(); caption(x, w, h, ...[].concat(t)); x.restore(); }
}
