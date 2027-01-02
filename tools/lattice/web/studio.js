// PROJECT BASTION II: the page for the offline studio (studio.swift) : window.shoot({film, t, cam, w, h}) gives one picture.
import { Engine, draw } from './gl.js';
import { overlay } from './ink.js';
import { FILMS } from './films.js';
const gl = document.createElement('canvas'), flat = document.createElement('canvas'), x = flat.getContext('2d'); let e; const made = {};
window.ready = (async () => { e = await new Engine(gl).load(); return 1; })();
window.stat = () => e.stat;
window.shoot = async o => {
  await window.ready; const f = FILMS[o.film]; if (!f) throw new Error('no film ' + o.film);
  e.debug = o.debug; const s = made[f.base.name] ??= f.base(e).bake(t => console.log(t)), q = f.at(e, s, o.t || 0, o), cam = o.cam || q.cam, w = o.w || 1280, h = o.h || 720;
  draw(e, s, q.frame, cam, w, h, o.ss || 2); flat.width = w; flat.height = h; x.imageSmoothingQuality = 'high'; x.drawImage(gl, 0, 0, w, h); overlay(x, e, s, q, w, h, o);
  return flat.toDataURL('image/png');
};
