// Looks at the shadow arts of act 1 without the game: node look.js OUT.png "kind,k,time" ... , eight to a picture
const { chromium } = require('playwright'), fs = require('fs'), path = require('path');
const S = path.join(__dirname, '../../../mod/src/main/resources/assets/fadedworld/shaders/core/');
const es = f => fs.readFileSync(S + f, 'utf8').replace('#version 150', '#version 300 es\nprecision highp float;');
(async () => {
  const [out, ...views] = process.argv.slice(2), b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  const H = 270 * Math.ceil(views.length / 4), p = await b.newPage({ viewport: { width: 1920, height: H } });
  p.on('console', m => console.log(m.text()));
  await p.setContent(`<body style="margin:0;background:#000"><canvas id=c width=1920 height=${H}></canvas>`);
  await p.evaluate(([v, f, views, H]) => {
    const g = document.getElementById('c').getContext('webgl2', { preserveDrawingBuffer: true, alpha: false });
    const sh = (t, s) => { const o = g.createShader(t); g.shaderSource(o, s); g.compileShader(o); if (!g.getShaderParameter(o, g.COMPILE_STATUS)) console.log(g.getShaderInfoLog(o)); return o; };
    const o = g.createProgram(); g.attachShader(o, sh(g.VERTEX_SHADER, v)); g.attachShader(o, sh(g.FRAGMENT_SHADER, f)); g.linkProgram(o); if (!g.getProgramParameter(o, g.LINK_STATUS)) console.log(g.getProgramInfoLog(o));
    g.useProgram(o); g.clearColor(0.20, 0.21, 0.27, 1); g.clear(g.COLOR_BUFFER_BIT); g.enable(g.BLEND); g.blendFunc(g.SRC_ALPHA, g.ONE_MINUS_SRC_ALPHA);
    const id = [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1], u = n => g.getUniformLocation(o, n);
    g.uniformMatrix4fv(u('ModelViewMat'), false, id); g.uniformMatrix4fv(u('ProjMat'), false, id);
    const buf = (name, size, data) => { const l = g.getAttribLocation(o, name); g.bindBuffer(g.ARRAY_BUFFER, g.createBuffer()); g.bufferData(g.ARRAY_BUFFER, new Float32Array(data), g.STATIC_DRAW); g.enableVertexAttribArray(l); g.vertexAttribPointer(l, size, g.FLOAT, false, 0, 0); };
    views.forEach((s, i) => { const [kind, k, time] = s.split(',').map(Number), screen = kind == 1 || kind == 3 || kind == 4, w = screen ? 480 : 270;
      g.viewport(i % 4 * 480 + (480 - w) / 2, H - 270 * (Math.floor(i / 4) + 1), w, 270); const a = screen ? 16 / 9 : 1; g.uniform1f(u('Time'), time);
      buf('Position', 3, [-1, -1, 0, 1, -1, 0, 1, 1, 0, -1, -1, 0, 1, 1, 0, -1, 1, 0]); buf('UV0', 2, [-a, -1, a, -1, a, 1, -a, -1, a, 1, -a, 1]); const c = [kind / 255, k, 0.37, screen ? a / 4 : 1]; buf('Color', 4, [c, c, c, c, c, c].flat()); g.drawArrays(g.TRIANGLES, 0, 6); });
  }, [es('shade.vsh'), es('shade.fsh'), views, H]);
  await p.screenshot({ path: out }); await b.close();
})();
