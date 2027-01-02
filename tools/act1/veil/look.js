// Looks at the barrier of act 1 without the game: node look.js OUT "x,y,z,yaw,pitch,time,alarm,ring,fall" ... (the middle of the village is 0,0,0; gaps as in the game)
const { chromium } = require('playwright'), fs = require('fs'), path = require('path');
const S = path.join(__dirname, '../../../mod/src/main/resources/assets/fadedworld/shaders/core/');
const es = f => fs.readFileSync(S + f, 'utf8').replace('#version 150', '#version 300 es\nprecision highp float;');
(async () => {
  const [out, ...views] = process.argv.slice(2), b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  const p = await b.newPage({ viewport: { width: 1280, height: 720 } });
  p.on('console', m => console.log(m.text()));
  await p.setContent('<body style="margin:0;background:#000"><canvas id=c width=1280 height=720></canvas>');
  for (let i = 0; i < views.length; i++) {
    await p.evaluate(([v, f, view]) => {
      const [x, y, z, yaw, pitch, time, alarm, ring = 30, fall = 0] = view.split(',').map(Number), g = document.getElementById('c').getContext('webgl2', { preserveDrawingBuffer: true });
      const sh = (t, s) => { const o = g.createShader(t); g.shaderSource(o, s); g.compileShader(o); if (!g.getShaderParameter(o, g.COMPILE_STATUS)) console.log(g.getShaderInfoLog(o)); return o; };
      const link = (a, c) => { const o = g.createProgram(); g.attachShader(o, sh(g.VERTEX_SHADER, a)); g.attachShader(o, sh(g.FRAGMENT_SHADER, c)); g.linkProgram(o); if (!g.getProgramParameter(o, g.LINK_STATUS)) console.log(g.getProgramInfoLog(o)); return o; };
      const pr = link(v, f), rad = Math.PI / 180, cy = Math.cos((yaw + 180) * rad), sy = Math.sin((yaw + 180) * rad), cp = Math.cos(pitch * rad), sp = Math.sin(pitch * rad);
      // as the game: pitch about x, then yaw + 180 about y
      const view3 = [cy, sy * sp, -sy * cp, 0, 0, cp, sp, 0, sy, -cy * sp, cy * cp, 0, 0, 0, 0, 1];
      const q = 1 / Math.tan(35 * rad), n = 0.05, far = 200, proj = [q * 720 / 1280, 0, 0, 0, 0, q, 0, 0, 0, 0, (far + n) / (n - far), -1, 0, 0, 2 * far * n / (n - far), 0];
      g.viewport(0, 0, 1280, 720); g.clearColor(0.035, 0.022, 0.07, 1); g.clear(g.COLOR_BUFFER_BIT | g.DEPTH_BUFFER_BIT); g.enable(g.DEPTH_TEST); g.disable(g.BLEND); g.depthMask(true);
      const ground = link('#version 300 es\nin vec3 P; uniform mat4 V, M; out vec3 w; void main(){ w = P; gl_Position = M * V * vec4(P, 1.0); }', `#version 300 es\nprecision highp float; in vec3 w; uniform vec3 E; out vec4 o; void main(){ vec3 a = w + E; float r = length(a.xz), k = mod(floor(a.x) + floor(a.z), 2.0) * 0.02 + 0.13; o = vec4(mix(vec3(0.05, 0.03, 0.08), vec3(0.20, 0.17, 0.07) * (0.7 + k * 2.0), smoothstep(${ring + 1}.0, ${ring - 1}.0, r)), 1.0); }`);
      const buf = (o, name, size, data) => { const l = g.getAttribLocation(o, name); if (l < 0) return; g.bindBuffer(g.ARRAY_BUFFER, g.createBuffer()); g.bufferData(g.ARRAY_BUFFER, new Float32Array(data), g.STATIC_DRAW); g.enableVertexAttribArray(l); g.vertexAttribPointer(l, size, g.FLOAT, false, 0, 0); };
      g.useProgram(ground); let R = 90; buf(ground, 'P', 3, [-R, -y, -R, R, -y, -R, R, -y, R, -R, -y, -R, R, -y, R, -R, -y, R]);
      g.uniformMatrix4fv(g.getUniformLocation(ground, 'V'), false, view3); g.uniformMatrix4fv(g.getUniformLocation(ground, 'M'), false, proj); g.uniform3f(g.getUniformLocation(ground, 'E'), x, y, z); g.drawArrays(g.TRIANGLES, 0, 6);
      const N = 300, rows = [], P = [], U = [], C = []; let s = 0, pr0 = 30, ph = 0;
      for (let k = 0; k <= 48; k++) { const t = k / 48 * 1.35, h = k < 20 ? k * 0.5 : 10 + (k - 20) / 28 * 11.5, r = 30 * Math.pow(1 - Math.pow(h / 24, 3), 1 / 3); s += Math.hypot(h - ph, r - pr0); rows.push([h, r, s]); ph = h; pr0 = r; }
      const low = i => { const a = (i % N) / N * Math.PI * 2, X = Math.cos(a) * 30, Z = Math.sin(a) * 30, d = (Z > 0 ? Math.abs(X) : Math.min(X < 0 ? Math.abs(Z + 1) : 99, X > 0 && Z < 0 ? Math.abs(X + Z) / 1.4 : 99)); return d < 1.1 ? 3 : d < 1.8 ? 2.1 : 0; };
      const pt = (i, k) => { const a = i / N * Math.PI * 2, [h, r, l] = rows[k]; P.push(Math.cos(a) * r, h, Math.sin(a) * r); U.push(i / N, l); C.push(low(i) / 32, 0, 0, 1); };
      for (let i = 0; i < N; i++) for (let k = 0; k < 48; k++) { pt(i, k); pt(i + 1, k); pt(i + 1, k + 1); pt(i, k); pt(i + 1, k + 1); pt(i, k + 1); }
      g.useProgram(pr); g.disableVertexAttribArray(0); buf(pr, 'Position', 3, P); buf(pr, 'UV0', 2, U); buf(pr, 'Color', 4, C);
      const u = n => g.getUniformLocation(pr, n); g.uniformMatrix4fv(u('ModelViewMat'), false, view3); g.uniformMatrix4fv(u('ProjMat'), false, proj); const scale = ring / 30; g.uniform1f(u('Scale'), scale); g.uniform1f(u('Fall'), fall); g.uniform3f(u('Mid'), -x / scale, -y / scale, -z / scale); g.uniform1f(u('Time'), time); g.uniform1f(u('Alarm'), alarm || 0); g.uniform1f(u('Strength'), 1);
      g.enable(g.BLEND); g.blendFunc(g.ONE, g.ONE); g.depthMask(false); g.drawArrays(g.TRIANGLES, 0, P.length / 3);
    }, [es('veil.vsh'), es('veil.fsh'), views[i]]);
    await p.screenshot({ path: `${out}/veil_${i}.png` });
  }
  await b.close();
})();
