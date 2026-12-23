const $ = id => document.getElementById(id);
const SIDE = 256, TILE = 48, ROWS = 3, COLUMNS = 8;
let socket, view = {left: 0, top: 0, size: 1}, newest = null, history = [];
const send = text => { if (socket?.readyState === WebSocket.OPEN) socket.send(text); };

// the picture, cut to a square of 256 x 256
const original = new OffscreenCanvas(SIDE, SIDE), brush = original.getContext('2d', {willReadFrequently: true});
const draw = (source, width, height, mirror) => {
  const side = Math.min(width, height);
  brush.save(); if (mirror) { brush.translate(SIDE, 0); brush.scale(-1, 1); }
  brush.imageSmoothingQuality = 'high'; brush.drawImage(source, (width - side) / 2, (height - side) / 2, side, side, 0, 0, SIDE, SIDE); brush.restore();
};
async function teach(keep) {
  const from = brush.getImageData(0, 0, SIDE, SIDE).data, to = new Uint8Array(3 * SIDE * SIDE);
  for (let i = 0, k = 0; i < from.length; i += 4) { to[k++] = from[i]; to[k++] = from[i + 1]; to[k++] = from[i + 2]; }
  await fetch(`/api/picture?keep=${keep}`, {method: 'POST', headers: {'Content-Type': 'application/octet-stream'}, body: to});
  if (!keep) look(0, 0, 1);
}
const learn = async url => { stopCamera(); const image = new Image(); image.src = url; try { await image.decode(); } catch { return; } draw(image, image.naturalWidth, image.naturalHeight); teach(false); };
for (const [name, title] of [['wave', 'Hokusai, The Great Wave'], ['night', 'Van Gogh, The Starry Night'], ['earth', 'The Earth from Apollo 17']]) {
  const b = document.createElement('button'), image = new Image(); image.src = `pictures/${name}.jpg`; image.alt = b.title = title; b.append(image); b.onclick = () => learn(image.src); $('pictures').append(b);
}
$('open').onclick = () => $('file').click();
$('file').onchange = () => { if ($('file').files[0]) learn(URL.createObjectURL($('file').files[0])); $('file').value = ''; };
document.ondragover = e => { e.preventDefault(); $('main').classList.add('drop'); };
document.ondragleave = () => $('main').classList.remove('drop');
document.ondrop = e => { e.preventDefault(); $('main').classList.remove('drop'); const file = [...e.dataTransfer.files].find(f => f.type.startsWith('image/')); if (file) learn(URL.createObjectURL(file)); };

let film = null, timer;
const stopCamera = () => { film?.getTracks().forEach(t => t.stop()); film = null; clearInterval(timer); $('camera').ariaPressed = 'false'; };
$('camera').onclick = async () => {
  if (film) { stopCamera(); return; }
  try { film = await navigator.mediaDevices.getUserMedia({video: {width: 640, height: 480}}); } catch (e) { $('speed').textContent = `No camera: ${e.message}`; return; }
  $('camera').ariaPressed = 'true';
  const video = document.createElement('video'); video.muted = true; video.srcObject = film; await video.play();
  let first = true, busy = false;
  timer = setInterval(async () => { if (busy) return; busy = true; draw(video, video.videoWidth, video.videoHeight, true); try { await teach(!first); first = false; } finally { busy = false; } }, 100);
};

// zoom and move all three together
function look(left, top, size) {
  size = Math.min(1, Math.max(.02, size)); view = {left: Math.min(1 - size, Math.max(0, left)), top: Math.min(1 - size, Math.max(0, top)), size};
  $('zoomed').textContent = size < 1 ? `${(1 / size).toFixed(1)} x` : 'scroll to zoom'; send(`view ${view.left} ${view.top} ${view.size}`);
}
for (const canvas of document.querySelectorAll('figure canvas')) {
  let from = null; const at = e => { const r = canvas.getBoundingClientRect(); return [(e.clientX - r.left) / r.width, (e.clientY - r.top) / r.height]; };
  canvas.addEventListener('wheel', e => { e.preventDefault(); const [x, y] = at(e), size = Math.min(1, Math.max(.02, view.size * Math.exp(e.deltaY * .0015))); look(view.left + x * (view.size - size), view.top + y * (view.size - size), size); }, {passive: false});
  canvas.onpointerdown = e => { canvas.setPointerCapture(e.pointerId); from = at(e); };
  canvas.onpointermove = e => { if (!from) return; const to = at(e); look(view.left - (to[0] - from[0]) * view.size, view.top - (to[1] - from[1]) * view.size, view.size); from = to; };
  canvas.onpointerup = canvas.onpointercancel = () => { from = null; };
  canvas.ondblclick = () => look(0, 0, 1);
}

const pens = Object.fromEntries(['picture', 'waves', 'plain', 'neurons'].map(id => [id, $(id).getContext('2d')]));
const image = new ImageData(SIDE, SIDE), tiles = new ImageData(COLUMNS * TILE, ROWS * TILE);
image.data.fill(255); tiles.data.fill(255);
const colour = (pen, bytes, at) => { for (let i = 0, k = at; i < image.data.length; i += 4) { image.data[i] = bytes[k++]; image.data[i + 1] = bytes[k++]; image.data[i + 2] = bytes[k++]; } pen.putImageData(image, 0, 0); };
function show(data) {
  const head = new DataView(data), bytes = new Uint8Array(data), size = 3 * SIDE * SIDE;
  const steps = head.getInt32(0, true), waves = head.getFloat32(4, true), plain = head.getFloat32(8, true);
  colour(pens.waves, bytes, 12); colour(pens.plain, bytes, 12 + size);
  if (bytes.length > 12 + 2 * size) {
    for (let t = 0; t < ROWS * COLUMNS; t++) for (let i = 0; i < TILE * TILE; i++) {
      const x = t % COLUMNS * TILE + i % TILE, y = (t / COLUMNS | 0) * TILE + (i / TILE | 0), v = bytes[12 + 2 * size + t * TILE * TILE + i] / 255, k = 4 * (y * COLUMNS * TILE + x);
      const gap = i % TILE === TILE - 1 || i >= TILE * (TILE - 1); // from blue over black to amber
      tiles.data[k] = gap ? 10 : 12 + 243 * Math.max(0, 2 * v - 1); tiles.data[k + 1] = gap ? 13 : 14 + 175 * Math.max(0, 2 * v - 1) + 110 * Math.max(0, 1 - 2 * v); tiles.data[k + 2] = gap ? 20 : 22 + 70 * Math.max(0, 2 * v - 1) + 215 * Math.max(0, 1 - 2 * v);
    }
    pens.neurons.putImageData(tiles, 0, 0);
  }
  pens.picture.imageSmoothingEnabled = false;
  pens.picture.drawImage(original, view.left * SIDE, view.top * SIDE, view.size * SIDE, view.size * SIDE, 0, 0, SIDE, SIDE);
  $('waves-quality').textContent = `${waves.toFixed(1)} dB`; $('plain-quality').textContent = `${plain.toFixed(1)} dB`;
  if (history.length && steps < history.at(-1)[0]) history = [];
  if (steps && steps !== history.at(-1)?.[0]) history.push([steps, waves, plain]);
  if (history.length > 1500) history = history.filter((_, i) => i % 2 || i > 1400);
  curve(steps);
}
function curve(steps) {
  const c = $('curve'), d = devicePixelRatio, w = c.clientWidth, h = c.clientHeight, pen = c.getContext('2d');
  if (c.width !== w * d || c.height !== h * d) { c.width = w * d; c.height = h * d; }
  pen.setTransform(d, 0, 0, d, 0, 0); pen.clearRect(0, 0, w, h); pen.font = '13px system-ui'; pen.lineWidth = 1;
  const X = s => 30 + (w - 34) * s / Math.max(200, steps), Y = q => h - 20 - (h - 30) * Math.min(45, Math.max(0, q)) / 45;
  for (const q of [0, 10, 20, 30, 40]) { pen.strokeStyle = '#222b37'; pen.beginPath(); pen.moveTo(30, Y(q)); pen.lineTo(w, Y(q)); pen.stroke(); pen.fillStyle = '#9aa7b5'; pen.fillText(q, 4, Y(q) + 4); }
  pen.textAlign = 'right'; pen.fillText(`${steps.toLocaleString('en')} steps`, w, h - 4); pen.textAlign = 'left';
  [['#ffc56b', 1], ['#9fb4ff', 2]].forEach(([color, k]) => { pen.strokeStyle = color; pen.lineWidth = 2.5; pen.beginPath(); history.forEach((p, i) => pen[i ? 'lineTo' : 'moveTo'](X(p[0]), Y(p[k]))); pen.stroke(); });
}
const frame = () => { if (newest) { show(newest); newest = null; } requestAnimationFrame(frame); };
requestAnimationFrame(frame);

const toggle = (id, act) => { $(id).onclick = () => { const on = $(id).ariaPressed !== 'true'; $(id).ariaPressed = String(on); act(on); }; };
toggle('pause', on => send(`pause ${on ? 1 : 0}`));
$('restart').onclick = () => send('restart');

let begun = false;
// how this start went; the GPU's part comes a little later
let started = false;
async function facts() {
  const server = await (await fetch('/api/server')).json(), s = ms => (ms / 1000).toFixed(2);
  started = server.gpuMillis > 0;
  $('server-facts').textContent = `Java ${server.java}, page after ${s(server.startMillis)} s, ${started ? `GPU after ${s(server.gpuMillis)} s` : 'GPU starting'}, ${server.aotCache ? 'with' : 'without'} Leyden AOT cache`;
  return server;
}

function connect() {
  socket = new WebSocket(`${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}/lesson`);
  socket.binaryType = 'arraybuffer';
  socket.onopen = async () => {
    const {version} = await facts();
    $('server').className = 'server'; $('server-name').textContent = `Quarkus ${version} is running`;
    if (!begun) { begun = true; learn('pictures/wave.jpg'); } else teach(false);
  };
  socket.onmessage = ({data}) => { newest = data; };
  socket.onclose = () => { $('server').className = 'server down'; $('server-name').textContent = 'Quarkus has stopped'; $('server-facts').textContent = 'waiting for it to come back'; $('speed').textContent = ''; setTimeout(connect, 1500); };
}
connect();
setInterval(async () => {
  if (socket.readyState !== WebSocket.OPEN) return;
  try {
    if (!started) await facts();
    const s = await (await fetch('/api/status')).json();
    $('speed').textContent = s.problem ? `It cannot run here: ${s.problem}` : !s.ready ? 'Loading the networks' : `2 x ${s.parameters.toLocaleString('en')} weights, ${s.millis.toFixed(1)} ms a step on the ${s.device}`;
  } catch { /* the socket tells when the server is gone */ }
}, 500);

const escape = s => s.replace(/[&<>]/g, c => ({'&': '&amp;', '<': '&lt;', '>': '&gt;'})[c]);
const highlight = text => escape(text).replace(
  /(\/\*[\s\S]*?\*\/|\/\/.*)|("[^"\n]*")|(@\w+)|\b(static|final|void|float|int|long|for|while|if|else|return|new|var|private|char|boolean|class|extends)\b|\b(\d[\w.]*)/g,
  (all, comment, string, annotation, keyword) => `<span class="${comment ? 'c' : string || annotation ? 'a' : keyword ? 'k' : 'n'}">${all}</span>`);
let code;
const select = tab => { document.querySelectorAll('[data-tab]').forEach(b => { b.ariaSelected = String(b.dataset.tab === tab); }); $('code').innerHTML = highlight(code[tab]); $('code').scrollTop = 0; };
document.querySelectorAll('[data-tab]').forEach(b => { b.onclick = () => select(b.dataset.tab); });
toggle('show', async on => { if (on) { code = await (await fetch('/api/code')).json(); select('network'); } $('panel').hidden = !on; });
