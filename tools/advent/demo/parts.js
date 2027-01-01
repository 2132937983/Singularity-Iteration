// One suit, its components pushed out along their own axes: the lining stays, the shell goes farthest.
scene.background = new THREE.Color(0x23262b); shared.amb.value.setRGB(1, 1, 1.02); shared.fogD.value.set(99, 199, 0); gl.setPixelRatio(Math.min(2, devicePixelRatio));
const figure = new Figure(), suits = {}; figure.solve(); scene.add(figure.g); for (const k in figure.parts) figure.parts[k].matrix.copy(figure.at[k]);
let now = null, far = .9, wide = .9, yaw = .5, pitch = .1, drag = null;
const OUT = { right_arm: [-3, 0], left_arm: [3, 0], head: [0, -5], right_leg: [-1.6, 1.5], left_leg: [1.6, 1.5] };
function draw() {
  requestAnimationFrame(draw); if (!canvas.seen || !now) return;
  const w = canvas.clientWidth, h = canvas.clientHeight, r = gl.getPixelRatio(); if (canvas.width !== Math.round(w * r) || canvas.height !== Math.round(h * r)) gl.setSize(w, h, false);
  far += (wide - far) * .2; if (!drag) yaw += .0016; cam.aspect = w / h; cam.updateProjectionMatrix(); const d = (4.4 + far * 2) * Math.max(1, .95 / cam.aspect);
  cam.position.set(Math.sin(yaw) * d * Math.cos(pitch), 1 + far * .12 + Math.sin(pitch) * d, Math.cos(yaw) * d * Math.cos(pitch)); cam.lookAt(0, .92 + far * .12, 0);
  for (const c of now.comps) {
    const a = c.axis || [0, 0, 0], k = far * (c.kind === 'lining' ? 0 : 1.6 + c.layer * 2.6) / 16, limb = jointOf(c.part), o = OUT[limb] || [0, 0], low = c.piece === 'boots' ? 5 : o[1];
    c.m.matrix.copy(figure.at[limb]).multiply(new THREE.Matrix4().makeTranslation(a[0] * k + o[0] / 16 * far, a[1] * k + low / 16 * far, a[2] * k));
  }
  gl.render(scene, cam);
}
draw();
canvas.addEventListener('pointerdown', e => { drag = [e.clientX, e.clientY]; canvas.setPointerCapture(e.pointerId); });
canvas.addEventListener('pointermove', e => { if (!drag) return; yaw -= (e.clientX - drag[0]) * .008; pitch = clamp(pitch + (e.clientY - drag[1]) * .006, -1, 1.2); drag = [e.clientX, e.clientY]; });
for (const k of ['pointerup', 'pointercancel']) canvas.addEventListener(k, () => { drag = null; });
return { spread(v) { wide = v; }, show(name) { if (now) now.g.visible = false; now = suits[name] ||= (s => { scene.add(s.g); return s; })(new Suit(name)); now.g.visible = true; return now.comps.length; } };
