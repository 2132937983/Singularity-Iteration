// PROJECT BASTION II: every film the studio knows. base: the place; at(e, scene, seconds, options): one moment of it.
import { Frame } from './gl.js';
import { V, M } from './math.js';
import { chamber, deep, skybow, wafer } from './bases.js';
import { DIGITAL } from './f_digital.js';
import { SWARM } from './f_swarm.js';
import { SUITS } from './f_suit.js';
import { FLAG } from './f_flag.js';
import { TOURS } from './f_base.js';
const look = (base, st) => ({ base, at(e, s, t, o) { const f = new Frame(); s.live(f, { ...st, ...o.st }); f.thing(e, 'player', M.all(M.move(...(o.you || [0, .02, 0])), M.yaw(o.yaw || 180), M.size(.9375))); f.round(V.add(o.you || [0, 0, 0], [0, .9, 0]), .5); if (o.exp) f.exp = o.exp; return { frame: f, cam: o.cam }; } });
export const FILMS = { chamber: look(chamber, {}), deep: look(deep, {}), skybow: look(skybow, {}), wafer: look(wafer, {}), ...DIGITAL, ...SWARM, ...SUITS, ...FLAG, ...TOURS };
