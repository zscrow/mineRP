// Gera as texturas padrão (estilo steampunk) em src/main/resources/assets/minerpmenus/textures/gui
// Uso: node tools/gerar_texturas.js
// Para usar arte própria, basta trocar os PNGs (mesmos nomes) no resource pack do servidor.
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const OUT = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'minerpmenus', 'textures', 'gui');
fs.mkdirSync(OUT, { recursive: true });

// ---------------------------------------------------------------- PNG
const crcTable = (() => {
  const t = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    t[n] = c >>> 0;
  }
  return t;
})();
function crc32(buf) {
  let c = 0xffffffff;
  for (const b of buf) c = crcTable[(c ^ b) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}
function chunk(type, data) {
  const len = Buffer.alloc(4);
  len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type), data]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(td));
  return Buffer.concat([len, td, crc]);
}
function encodePng(img) {
  const raw = Buffer.alloc((img.w * 4 + 1) * img.h);
  for (let y = 0; y < img.h; y++) {
    raw[y * (img.w * 4 + 1)] = 0;
    Buffer.from(img.d.buffer, y * img.w * 4, img.w * 4).copy(raw, y * (img.w * 4 + 1) + 1);
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(img.w, 0);
  ihdr.writeUInt32BE(img.h, 4);
  ihdr[8] = 8;
  ihdr[9] = 6;
  return Buffer.concat([
    Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
    chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw, { level: 9 })),
    chunk('IEND', Buffer.alloc(0)),
  ]);
}

// ---------------------------------------------------------------- desenho
class Img {
  constructor(w, h) {
    this.w = w;
    this.h = h;
    this.d = new Uint8Array(w * h * 4);
  }
  px(x, y, c) {
    x = Math.round(x);
    y = Math.round(y);
    if (x < 0 || y < 0 || x >= this.w || y >= this.h) return;
    const i = (y * this.w + x) * 4;
    const a = (c[3] === undefined ? 255 : c[3]) / 255;
    if (a >= 1) {
      this.d[i] = c[0]; this.d[i + 1] = c[1]; this.d[i + 2] = c[2]; this.d[i + 3] = 255;
    } else {
      const da = this.d[i + 3] / 255;
      const oa = a + da * (1 - a);
      for (let k = 0; k < 3; k++) this.d[i + k] = Math.round((c[k] * a + this.d[i + k] * da * (1 - a)) / (oa || 1));
      this.d[i + 3] = Math.round(oa * 255);
    }
  }
  rect(x, y, w, h, c) {
    for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) this.px(x + i, y + j, c);
  }
  hline(x, y, w, c) { this.rect(x, y, w, 1, c); }
  vline(x, y, h, c) { this.rect(x, y, 1, h, c); }
  disc(cx, cy, r, c) {
    for (let y = -r; y <= r; y++) for (let x = -r; x <= r; x++) if (x * x + y * y <= r * r + 0.5) this.px(cx + x, cy + y, c);
  }
  ring(cx, cy, r, c) {
    for (let y = -r - 1; y <= r + 1; y++) for (let x = -r - 1; x <= r + 1; x++) {
      const d = Math.sqrt(x * x + y * y);
      if (d <= r + 0.5 && d > r - 0.9) this.px(cx + x, cy + y, c);
    }
  }
  save(name) {
    fs.writeFileSync(path.join(OUT, name), encodePng(this));
    console.log('gerado', name, this.w + 'x' + this.h);
  }
}

const hex = (s, a) => {
  const v = parseInt(s.slice(1), 16);
  return [(v >> 16) & 255, (v >> 8) & 255, v & 255, a === undefined ? 255 : a];
};
if (process.argv.includes('--icons')) {
  require('./icones.js').makeIcons(Img, hex, encodePng, path.join(OUT,'icons'), require('./mods_data.js').nodes);
  return;
}
const C = {
  ink: hex('#0d0905'), dark1: hex('#17110b'), dark2: hex('#221a12'), dark3: hex('#1a130c'),
  hi: hex('#e3b567'), brass: hex('#c8923a'), mid: hex('#a8742a'), lo: hex('#6e4a1c'), dk: hex('#3a2a14'),
  copper: hex('#b4643a'), verd: hex('#4aa38a'),
};
let seed = 1337;
const rnd = () => ((seed = (seed * 1664525 + 1013904223) >>> 0) / 4294967296);
const mix = (a, b, t) => [0, 1, 2].map((k) => Math.round(a[k] + (b[k] - a[k]) * t)).concat([255]);

// parafuso/rebite
function rivet(img, cx, cy) {
  img.disc(cx, cy, 3, C.dk);
  img.disc(cx, cy, 2, C.brass);
  img.px(cx - 1, cy - 1, C.hi);
  img.px(cx + 1, cy + 1, C.lo);
}
// engrenagem
function gear(img, cx, cy, r, teeth, c1, c2) {
  for (let t = 0; t < teeth; t++) {
    const a = (t / teeth) * Math.PI * 2;
    for (let k = 0; k < 2; k++) {
      const rr = r + 1 + k;
      for (let w = -1; w <= 1; w++) {
        img.px(cx + Math.cos(a) * rr + Math.sin(a) * w, cy + Math.sin(a) * rr - Math.cos(a) * w, c1);
      }
    }
  }
  img.disc(cx, cy, r, c1);
  img.disc(cx, cy, Math.max(1, Math.round(r * 0.4)), c2);
  img.ring(cx, cy, r, mix(c1, C.hi, 0.4));
}
// moldura de latão em relevo
function frame(img, x, y, w, h) {
  img.rect(x, y, w, h, C.ink);
  img.rect(x + 1, y + 1, w - 2, h - 2, C.brass);
  img.rect(x + 2, y + 2, w - 4, h - 4, C.mid);
  img.hline(x + 1, y + 1, w - 2, C.hi);
  img.vline(x + 1, y + 1, h - 2, C.hi);
  img.hline(x + 1, y + h - 2, w - 2, C.lo);
  img.vline(x + w - 2, y + 1, h - 2, C.lo);
  img.rect(x + 3, y + 3, w - 6, h - 6, C.dk);
}
// painel côncavo
function panel(img, x, y, w, h) {
  img.rect(x - 1, y - 1, w + 2, h + 2, C.lo);
  img.rect(x, y, w, h, C.ink);
  img.rect(x + 1, y + 1, w - 2, h - 2, C.dark3);
  img.hline(x + 1, y + h - 2, w - 2, mix(C.dark3, C.dk, 0.8));
  img.vline(x + w - 2, y + 1, h - 2, mix(C.dark3, C.dk, 0.8));
}
function noiseBg(img, x0, y0, w, h) {
  for (let y = 0; y < h; y++) {
    const base = mix(C.dark2, C.dark1, y / h);
    for (let x = 0; x < w; x++) {
      const n = (rnd() - 0.5) * 7;
      img.px(x0 + x, y0 + y, [base[0] + n, base[1] + n, base[2] + n, 255]);
    }
  }
}
function header(img, w, gears = true) {
  img.rect(8, 8, w - 16, 26, C.ink);
  img.rect(9, 9, w - 18, 24, mix(C.dark1, C.dk, 0.35));
  img.hline(8, 34, w - 16, C.brass);
  img.hline(8, 35, w - 16, C.lo);
  if (!gears) return;
  gear(img, 24, 21, 7, 8, C.mid, C.dark1);
  gear(img, w - 24, 21, 7, 8, C.mid, C.dark1);
  gear(img, 40, 27, 4, 6, C.lo, C.dark1);
  gear(img, w - 40, 27, 4, 6, C.lo, C.dark1);
}

// ---------------------------------------------------------------- fundos
function backgroundBase(w, h, gears = true) {
  const img = new Img(w, h);
  noiseBg(img, 0, 0, w, h);
  frame(img, 0, 0, w, h);
  // interior escuro dentro da moldura
  header(img, w, gears);
  rivet(img, 10, 10); rivet(img, w - 11, 10); rivet(img, 10, h - 11); rivet(img, w - 11, h - 11);
  return img;
}

// perfil 320x240
{
  const img = backgroundBase(320, 240);
  panel(img, 12, 42, 146, 66);
  panel(img, 162, 42, 146, 66);
  panel(img, 12, 112, 296, 30);
  panel(img, 12, 146, 296, 64);
  // divisórias dos 5 atributos
  for (let i = 1; i < 5; i++) {
    const x = 12 + Math.round((296 / 5) * i);
    img.vline(x, 160, 46, C.dk);
  }
  img.hline(16, 158, 288, C.dk);
  img.hline(16, 59, 138, C.dk);
  img.hline(166, 59, 138, C.dk);
  img.save('perfil_bg.png');
}

// estatísticas 320x240
{
  const img = backgroundBase(320, 240);
  panel(img, 12, 42, 296, 168);
  img.hline(16, 59, 288, C.dk);
  img.vline(160, 64, 140, C.dk);
  img.save('estatisticas_bg.png');
}

// ---------------------------------------------------------------- botões
function button(w, h, hover) {
  const img = new Img(w, h);
  const base = hover ? C.brass : C.mid;
  img.rect(0, 0, w, h, C.ink);
  img.rect(1, 1, w - 2, h - 2, base);
  img.hline(1, 1, w - 2, hover ? hex('#f6d58f') : C.hi);
  img.vline(1, 1, h - 2, hover ? hex('#f6d58f') : C.hi);
  img.hline(1, h - 2, w - 2, C.lo);
  img.vline(w - 2, 1, h - 2, C.lo);
  img.rect(3, 3, w - 6, h - 6, mix(base, C.dk, hover ? 0.55 : 0.7));
  img.rect(3, 3, w - 6, 1, mix(base, C.dk, 0.35));
  return img;
}
button(68, 18, false).save('btn.png');
button(68, 18, true).save('btn_hover.png');

function plus(hover) {
  const img = button(12, 12, hover);
  const c = hover ? [255, 255, 255, 255] : hex('#f2d9a6');
  img.hline(3, 5, 6, c); img.hline(3, 6, 6, c);
  img.vline(5, 3, 6, c); img.vline(6, 3, 6, c);
  return img;
}
plus(false).save('plus.png');
plus(true).save('plus_hover.png');

// ---------------------------------------------------------------- ícones 16x16
{
  const img = new Img(16, 16);
  img.disc(8, 8, 7, C.ink);
  img.disc(8, 8, 6, C.brass);
  img.ring(8, 8, 4, C.lo);
  img.disc(8, 8, 3, C.mid);
  img.px(5, 5, C.hi); img.px(6, 4, C.hi); img.px(4, 6, C.hi);
  img.vline(8, 5, 6, hex('#f6d58f'));
  img.save('coin.png');
}
{
  const img = new Img(16, 16);
  img.rect(1, 2, 14, 12, C.ink);
  img.rect(2, 3, 12, 10, C.mid);
  img.hline(2, 3, 12, C.hi); img.vline(2, 3, 10, C.hi);
  img.hline(2, 12, 12, C.lo); img.vline(13, 3, 10, C.lo);
  img.disc(8, 8, 3, C.ink);
  img.disc(8, 8, 2, C.brass);
  img.px(8, 7, C.ink); img.px(8, 8, C.ink); img.px(8, 9, C.ink);
  img.save('banco.png');
}
{
  const img = new Img(16, 16);
  gear(img, 8, 8, 5, 8, C.brass, C.dark1);
  img.save('engrenagem.png');
}

// ---------------------------------------------------------------- cartão de identidade 240x150
{
  const w = 240, h = 150;
  const img = new Img(w, h);
  noiseBg(img, 0, 0, w, h);
  frame(img, 0, 0, w, h);
  header(img, w);
  rivet(img, 10, 10); rivet(img, w - 11, 10); rivet(img, 10, h - 11); rivet(img, w - 11, h - 11);
  // moldura da foto (face desenhada em 14,42 com 56px)
  img.rect(11, 39, 62, 62, C.ink);
  img.rect(12, 40, 60, 60, C.brass);
  img.rect(13, 41, 58, 58, C.lo);
  img.rect(14, 42, 56, 56, C.ink);
  // painel dos dados
  panel(img, 82, 40, 146, 62);
  img.hline(86, 57, 138, C.dk);
  // faixa inferior (nº do documento)
  panel(img, 12, 106, 216, 14);
  img.save('id_bg.png');
}

// ---------------------------------------------------------------- árvore de modificações 320x230
{
  const img = backgroundBase(320, 230, false);
  panel(img, 12, 40, 296, 140);
  img.save('tree_bg.png');

  // nós: kind p = passiva (círculo), a = ativa (losango laranja), m = MASTER (estrela dourada grande)
  function node(kind, state) {
    const S = kind === 'm' ? 30 : 20;
    const c = S / 2;
    const n = new Img(S, S);
    const col = {
      locked: [hex('#2a2218'), C.dk],
      avail: [C.mid, C.hi],
      owned: kind === 'a' ? [hex('#a8501c'), hex('#ffb35a')] : kind === 'm' ? [hex('#b8860b'), hex('#fff2a0')] : [hex('#1b6f7a'), hex('#35e6ff')],
    }[state];
    const [base, edge] = col;
    if (kind === 'p') {
      n.disc(c, c, 10, C.ink); n.disc(c, c, 9, edge); n.disc(c, c, 7, base);
    } else if (kind === 'a') {
      for (let y = -10; y <= 10; y++) for (let x = -10; x <= 10; x++) {
        const d = Math.abs(x) + Math.abs(y);
        if (d <= 11) n.px(c + x, c + y, C.ink);
        if (d <= 10) n.px(c + x, c + y, edge);
        if (d <= 8) n.px(c + x, c + y, base);
      }
    } else {
      // estrela de 8 pontas
      for (let y = -15; y <= 15; y++) for (let x = -15; x <= 15; x++) {
        const ang = Math.atan2(y, x);
        const r = Math.sqrt(x * x + y * y);
        const lim = 11 + 4 * Math.pow(Math.abs(Math.cos(ang * 4)), 3);
        if (r <= lim + 1) n.px(c + x, c + y, C.ink);
        if (r <= lim) n.px(c + x, c + y, edge);
        if (r <= lim - 2) n.px(c + x, c + y, base);
        if (r <= 8) n.px(c + x, c + y, mix(base, [0, 0, 0, 255], 0.35));
      }
    }
    if (state === 'avail') { n.px(c - 4, c - 5, [255, 255, 255, 200]); n.px(c - 3, c - 6, [255, 255, 255, 160]); }
    return n;
  }
  for (const k of ['p', 'a', 'm']) for (const s of ['locked', 'avail', 'owned']) node(k, s).save('node_' + k + '_' + s + '.png');

  // fundo do menu de equipamento (320x230)
  const e = backgroundBase(320, 230, false);
  panel(e, 112, 40, 96, 114);        // personagem
  panel(e, 12, 40, 96, 114);         // coluna esquerda
  panel(e, 212, 40, 96, 114);        // coluna direita
  panel(e, 12, 158, 296, 66);        // escolha de habilidade
  e.save('equip_bg.png');

  // slot de inventário 24x24
  function slot(kind) {
    const s = new Img(24, 24);
    const edge = kind === 'on' ? hex('#35e6ff') : kind === 'sel' ? hex('#fff2c4') : kind === 'hover' ? C.hi : kind === 'locked' ? C.dk : C.lo;
    s.rect(0, 0, 24, 24, C.ink);
    s.rect(1, 1, 22, 22, edge);
    s.rect(2, 2, 20, 20, kind === 'locked' ? hex('#120e09') : hex('#1c150d'));
    s.hline(2, 2, 20, hex('#0a0704')); s.vline(2, 2, 20, hex('#0a0704'));
    s.hline(2, 21, 20, mix(edge, C.dk, 0.5)); s.vline(21, 2, 20, mix(edge, C.dk, 0.5));
    if (kind === 'locked') { s.rect(10, 11, 4, 4, C.dk); s.hline(10, 9, 4, C.dk); s.px(10, 10, C.dk); s.px(13, 10, C.dk); }
    return s;
  }
  for (const k of ['empty', 'hover', 'sel', 'on', 'locked']) slot(k).save('slot_' + k + '.png');
  new Img(24, 24).save('blank.png');

  // engrenagens que giram no cabeçalho: 64x64 suavizadas
  function bigGear(teeth, base, rim) {
    const N = 64, g = new Img(N, N), SS = 4;
    for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
      let hit = 0, shade = 0;
      for (let sy = 0; sy < SS; sy++) for (let sx = 0; sx < SS; sx++) {
        const px = x + (sx + 0.5) / SS - N / 2, py = y + (sy + 0.5) / SS - N / 2;
        const r = Math.hypot(px, py), ang = Math.atan2(py, px);
        const tooth = (Math.sin(ang * teeth) > -0.15) ? 1 : 0;
        const R = 21 + tooth * 8;
        if (r <= R && r >= 9) { hit++; shade += r > 19 ? 1 : r < 13 ? 2 : 0; }
      }
      if (!hit) continue;
      const cov = hit / (SS * SS);
      const tone = shade / hit > 1 ? mix(base, [0, 0, 0, 255], 0.45) : shade / hit > 0.5 ? rim : base;
      g.px(x, y, [tone[0], tone[1], tone[2], Math.round(255 * cov)]);
    }
    // raios
    for (let k = 0; k < 4; k++) { const a = k * Math.PI / 2 + Math.PI / 4; for (let r = 10; r < 20; r++) for (let w = -1; w <= 1; w++) g.px(32 + Math.cos(a) * r - Math.sin(a) * w, 32 + Math.sin(a) * r + Math.cos(a) * w, mix(base, [0, 0, 0, 255], 0.3)); }
    return g;
  }
  bigGear(10, C.mid, C.hi).save('gear_l.png');
  bigGear(8, C.lo, C.mid).save('gear_s.png');
  for (const n of ['gear_l.png', 'gear_s.png']) fs.writeFileSync(path.join(OUT, n + '.mcmeta'), '{"texture":{"blur":true}}');
}

// ---------------------------------------------------------------- NPC: banner, engrenagem e skin do Cirurgião
{
  const ENT = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'minerpmenus', 'textures', 'entity');
  fs.mkdirSync(path.join(ENT, 'npc'), { recursive: true });
  const put = (name, img) => { fs.writeFileSync(path.join(ENT, name), encodePng(img)); console.log('gerado entity/' + name); };

  // banner steampunk 96x28 (placa de latão com rebites)
  const b = new Img(96, 28);
  b.rect(0, 0, 96, 28, [0, 0, 0, 0]);
  b.rect(4, 3, 88, 22, C.ink);
  b.rect(5, 4, 86, 20, C.brass);
  b.rect(6, 5, 84, 18, C.mid);
  b.hline(5, 4, 86, C.hi); b.vline(5, 4, 20, C.hi);
  b.hline(5, 23, 86, C.lo); b.vline(90, 4, 20, C.lo);
  b.rect(7, 6, 82, 16, hex('#1a130c'));
  b.hline(7, 6, 82, C.dk);
  for (const x of [8, 87]) for (const y of [7, 20]) { b.disc(x, y, 1, C.brass); b.px(x, y, C.hi); }
  // pontas (como uma faixa)
  b.rect(0, 8, 5, 12, C.ink); b.rect(1, 9, 4, 10, C.lo);
  b.rect(91, 8, 5, 12, C.ink); b.rect(91, 9, 4, 10, C.lo);
  put('npc_banner.png', b);

  // engrenagem 16x16
  const g = new Img(16, 16);
  gear(g, 8, 8, 5, 8, C.brass, C.dark1);
  put('npc_gear.png', g);

  // skin do Cirurgião (layout 64x64, braços largos): médico steampunk com óculos de latão, casaco longo e braço mecânico
  const s = new Img(64, 64);
  const skin = hex('#e0ac8a'), skinDk = hex('#c08a6c'), hair = hex('#3b2414'), hairHi = hex('#5a3a22'), coat = hex('#4a2f1a'), coatDk = hex('#35210f'), coatHi = hex('#62402a');
  const vest = hex('#8a5a28'), pants = hex('#2b2118'), boot = hex('#15110d'), brassC = hex('#c8923a'), brassHi = hex('#e3b567'), brassLo = hex('#6e4a1c');
  const lens = hex('#35e6ff'), white = hex('#f2ece0'), steel = hex('#8a9099'), steelHi = hex('#c4cad2'), steelLo = hex('#555b64'), dark = hex('#0d0905');
  const F = (x, y, w, h, c) => s.rect(x, y, w, h, c);
  const P = (x, y, c) => s.px(x, y, c);
  const E = (x, y, w, h) => { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) { const k = ((y + j) * 64 + x + i) * 4; s.d[k] = s.d[k + 1] = s.d[k + 2] = s.d[k + 3] = 0; } };
  // ruído suave em um retângulo (sombreado de pano/pele)
  const shade = (x, y, w, h, amt) => {
    for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
      const k = (((x + i) * 73856093) ^ ((y + j) * 19349663)) & 7;
      const d = (k - 3) * amt;
      const idx = ((y + j) * 64 + (x + i)) * 4;
      if (s.d[idx + 3] === 0) continue;
      for (let q = 0; q < 3; q++) s.d[idx + q] = Math.max(0, Math.min(255, s.d[idx + q] + d));
    }
  };

  // ---------- cabeça (base)
  F(0, 8, 32, 8, hair); F(8, 0, 16, 8, hair);
  F(8, 10, 8, 6, skin);                       // rosto
  F(8, 8, 8, 2, hair); P(8, 10, hair); P(15, 10, hair);
  F(9, 11, 2, 1, hair); F(13, 11, 2, 1, hair);   // sobrancelhas grossas
  F(9, 12, 2, 1, white); F(13, 12, 2, 1, white);
  P(10, 12, hex('#2b3a6b')); P(13, 12, hex('#2b3a6b'));
  F(11, 13, 2, 1, skinDk); P(12, 12, skinDk);    // nariz
  F(10, 14, 4, 1, hex('#a5604a'));               // boca
  F(8, 15, 8, 1, hex('#6a4a30')); F(9, 14, 1, 1, hex('#6a4a30')); F(14, 14, 1, 1, hex('#6a4a30')); // barba por fazer
  P(9, 13, hex('#b07a60')); P(9, 14, hex('#b07a60'));  // cicatriz
  F(0, 10, 8, 6, hair); F(16, 10, 8, 6, hair);    // laterais: cabelo
  F(3, 12, 2, 2, skinDk); F(19, 12, 2, 2, skinDk);  // orelhas
  F(24, 8, 8, 8, hair); for (let i = 0; i < 8; i += 2) F(24 + i, 9 + (i % 3), 1, 3, hairHi);
  for (let i = 0; i < 16; i += 3) P(8 + i % 8, 1 + (i % 4), hairHi);

  // ---------- cabeça (camada externa: boné de couro + óculos de latão)
  F(40, 0, 8, 8, coat); F(40, 0, 8, 1, coatHi);        // topo do boné
  F(32, 8, 32, 3, coatDk);                              // aba em volta
  F(32, 8, 32, 1, coat);
  F(32, 10, 32, 1, brassC);                             // tira de latão
  // óculos na testa (frente = 40..47)
  F(41, 9, 2, 2, brassC); F(45, 9, 2, 2, brassC);
  P(41, 9, lens); P(42, 9, lens); P(45, 9, lens); P(46, 9, lens);
  P(41, 10, hex('#7ee0ff')); P(46, 10, hex('#7ee0ff'));
  F(43, 10, 2, 1, brassLo);
  P(40, 10, brassHi); P(47, 10, brassHi);

  // ---------- torso (base): camisa branca + colete
  F(16, 16, 24, 16, coat);
  F(20, 20, 8, 12, vest); F(23, 20, 2, 12, coatDk); F(20, 20, 8, 1, white); F(22, 21, 4, 1, white);
  for (const y of [22, 25, 28]) P(24, y, brassC), P(23, y, brassLo);
  F(28, 29, 4, 3, coatDk); F(16, 29, 4, 3, coatDk); F(20, 31, 8, 1, coatDk);
  // corrente de relógio
  P(21, 25, brassHi); P(21, 26, brassC); P(22, 26, brassC); P(22, 27, brassC);
  // torso (camada externa): casaco longo aberto, cinto e fivela
  F(16, 36, 24, 12, coat);
  E(20, 36, 8, 12);            // abertura da frente
  F(20, 36, 3, 12, coat); F(25, 36, 3, 12, coat);
  E(23, 36, 2, 12);
  F(20, 44, 8, 2, dark); F(23, 44, 2, 2, brassC); P(23, 44, brassHi);  // cinto
  F(16, 46, 24, 2, coatDk); F(16, 47, 24, 1, brassLo);                    // barra do casaco
  F(32, 36, 8, 12, coat); F(32, 44, 8, 2, dark);                          // costas

  // ---------- braço direito: manga de casaco com punho e luva
  F(40, 16, 16, 16, coat); F(40, 26, 16, 2, brassC); F(40, 28, 16, 4, skin); F(40, 26, 16, 1, brassHi);
  E(40, 32, 16, 16);
  F(40, 32, 16, 8, coat); F(40, 38, 16, 2, coatDk); // manga (camada externa)
  // ---------- braço esquerdo: PRÓTESE MECÂNICA (aço, juntas de latão, luz ciano)
  F(32, 48, 16, 16, steel);
  F(32, 48, 16, 2, brassC); F(32, 48, 16, 1, brassHi);       // ombro de latão
  F(32, 53, 16, 2, steelLo); F(32, 53, 16, 1, steelHi);       // junta
  F(32, 57, 16, 2, brassC); F(32, 57, 16, 1, brassHi); F(32, 58, 16, 1, brassLo); // cotovelo/pulso
  F(32, 60, 16, 4, steelLo);                                   // mão
  for (const x of [34, 38, 42, 46]) { P(x, 55, dark); P(x, 50, dark); }
  F(36, 51, 1, 5, lens); F(44, 51, 1, 5, lens); P(36, 61, lens);
  E(48, 48, 16, 16);

  // ---------- pernas + botas
  F(0, 16, 16, 16, pants); F(16, 48, 16, 16, pants);
  F(0, 28, 16, 4, boot); F(16, 60, 16, 4, boot);
  F(0, 27, 16, 1, brassC); F(16, 59, 16, 1, brassC);
  F(0, 20, 16, 1, coatDk); F(16, 52, 16, 1, coatDk);   // dobra da calça
  for (const [bx, by] of [[0, 16], [16, 48]]) { F(bx + 4, by + 9, 4, 2, coatDk); P(bx + 5, by + 9, brassC); }  // joelheira
  E(0, 32, 16, 16); E(0, 48, 16, 16);
  F(16, 48, 16, 16, pants); F(16, 60, 16, 4, boot); F(16, 59, 16, 1, brassC);

  shade(0, 0, 64, 64, 2);
  put('npc/cirurgiao.png', s);
}

// ---------------------------------------------------------------- item Cromo (16x16) e ícone da aba criativa
{
  const ITEM = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'minerpmenus', 'textures', 'item');
  fs.mkdirSync(ITEM, { recursive: true });
  const c = new Img(16, 16);
  // engrenagem grande de latão
  gear(c, 6, 9, 4, 8, C.brass, C.dark1);
  // engrenagem média de aço
  gear(c, 11, 5, 3, 6, hex('#8a9099'), C.dark1);
  // engrenagem pequena de cobre
  gear(c, 12, 12, 2, 5, C.copper, C.dark1);
  // brilho ciano no eixo
  c.px(11, 5, hex('#35e6ff'));
  c.px(6, 9, hex('#35e6ff'));
  c.px(4, 7, [255, 255, 255, 200]);
  c.px(10, 3, [255, 255, 255, 200]);
  fs.writeFileSync(path.join(ITEM, 'cromo.png'), encodePng(c));
  console.log('gerado item/cromo.png');
}

// ---------------------------------------------------------------- ícones das modificações (um por nó)
{
  const { makeIcons } = require('./icones.js');
  const { nodes } = require('./mods_data.js');
  makeIcons(Img, hex, encodePng, path.join(OUT, 'icons'), nodes);
}

// ---------------------------------------------------------------- roda de habilidades (160x160, suavizada) e brilho
{
  const N = 160, SS = 3;
  const w = new Img(N, N);
  const BRASS = C.brass, HI = C.hi, LO = C.lo;
  for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
    let r = 0, g = 0, b = 0, a = 0;
    for (let sy = 0; sy < SS; sy++) for (let sx = 0; sx < SS; sx++) {
      const px = x + (sx + 0.5) / SS - N / 2, py = y + (sy + 0.5) / SS - N / 2;
      const d = Math.hypot(px, py);
      let c = null;
      if (d <= 78 && d >= 74) c = d > 76.5 ? C.ink : HI;                 // aro externo
      else if (d < 74 && d >= 70) c = d > 72 ? BRASS : LO;                // aro de latão
      else if (d < 70 && d >= 28) {                                         // corpo escuro
        c = [20, 14, 9, 235];
        const ang = (Math.atan2(py, px) * 180 / Math.PI + 360 + 30) % 60;  // divisórias a cada 60° (entre os setores)
        if (ang < 1.1 && d > 32) c = [BRASS[0], BRASS[1], BRASS[2], 255];
        if (d > 66) c = [34, 24, 14, 240];
        if (d < 31) c = [BRASS[0], BRASS[1], BRASS[2], 255];
      } else if (d < 28 && d >= 24) c = d > 26 ? BRASS : LO;               // aro central
      else if (d < 24) c = [14, 10, 6, 245];                                 // miolo
      if (c) { const al = c[3] === undefined ? 255 : c[3]; r += c[0] * al; g += c[1] * al; b += c[2] * al; a += al; }
    }
    if (a > 0) w.px(x, y, [Math.round(r / a), Math.round(g / a), Math.round(b / a), Math.round(a / (SS * SS))]);
  }
  w.save('wheel_bg.png');
  const G = new Img(48, 48);
  for (let y = 0; y < 48; y++) for (let x = 0; x < 48; x++) {
    const d = Math.hypot(x - 23.5, y - 23.5) / 24;
    if (d < 1) G.px(x, y, [53, 230, 255, Math.round(170 * Math.pow(1 - d, 1.6))]);
  }
  G.save('wheel_glow.png');
  for (const n of ['wheel_bg.png', 'wheel_glow.png']) fs.writeFileSync(path.join(OUT, n + '.mcmeta'), '{"texture":{"blur":true}}');
}

// ---------------------------------------------------------------- efeitos de poção (ícones e fundos), corações do mod
{
  const { makeIcons } = require('./icones.js');
  const { G, A, COL } = makeIcons.GLYPHS;
  const MOD = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'minecraft', 'textures');
  const EFF = path.join(MOD, 'mob_effect');
  fs.mkdirSync(EFF, { recursive: true });
  const map = {
    speed: [G.speed, 'a'], haste: [G.haste, 'a'], strength: [G.dmg, 'a'], resistance: [G.red, 'p'], regeneration: [G.regen, 'p'],
    absorption: [A.barreira, 'p'], glowing: [A.sonar, 'p'], blindness: [A.olho, 'a'], slowness: [G.fall, 'a'],
    night_vision: [G.nv, 'p'], jump_boost: [G.jump, 'p'], fire_resistance: [G.fire, 'p'], water_breathing: [G.wb, 'p'],
  };
  for (const [name, [glyph, kind]] of Object.entries(map)) {
    const tmp = new Img(16, 16);
    if (glyph) glyph(tmp, COL[kind][0], COL[kind][1]);
    const e = new Img(18, 18);
    e.rect(1, 0, 16, 18, hex('#0d0905')); e.rect(0, 1, 18, 16, hex('#0d0905'));
    e.rect(1, 1, 16, 16, C.mid); e.rect(2, 2, 14, 14, hex('#1a130c'));
    e.hline(1, 1, 16, C.hi); e.vline(1, 1, 16, C.hi);
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const k = (y * 16 + x) * 4;
      if (tmp.d[k + 3] > 0) e.px(1 + x, 1 + y, [tmp.d[k], tmp.d[k + 1], tmp.d[k + 2], tmp.d[k + 3]]);
    }
    fs.writeFileSync(path.join(EFF, name + '.png'), encodePng(e));
  }
  // fundos das caixas de efeito (inventário e HUD)
  const bgBox = (w, h) => {
    const b = new Img(w, h);
    b.rect(0, 0, w, h, hex('#0d0905'));
    b.rect(1, 1, w - 2, h - 2, C.brass);
    b.rect(2, 2, w - 4, h - 4, hex('#241a10'));
    b.hline(1, 1, w - 2, C.hi); b.hline(1, h - 2, w - 2, C.lo);
    for (const [x, y] of [[3, 3], [w - 5, 3], [3, h - 5], [w - 5, h - 5]]) b.rect(x, y, 2, 2, C.mid);
    return b;
  };
  const SPR = path.join(MOD, 'gui', 'sprites');
  const put = (rel, img, nine) => {
    const p = path.join(SPR, rel + '.png');
    fs.mkdirSync(path.dirname(p), { recursive: true });
    fs.writeFileSync(p, encodePng(img));
    if (nine) fs.writeFileSync(p + '.mcmeta', JSON.stringify({ gui: { scaling: { type: 'nine_slice', width: img.w, height: img.h, border: 6 } } }));
  };
  put('container/inventory/effect_background_large', bgBox(120, 32), true);
  put('container/inventory/effect_background_small', bgBox(32, 32), true);
  put('hud/effect_background', bgBox(24, 24), false);
  put('hud/effect_background_ambient', bgBox(24, 24), false);
  console.log('efeitos de poção gerados');

  // corações do mod: 9x9 (contêiner, cheio, meio)
  const H = [
    '.#######.'.slice(0, 9), '#########', '#########', '#########', '.#######.', '..#####..', '...###...', '....#....', '.........',
  ];
  const HEARTMASK = ['..##.##..', '.#######.', '#########', '#########', '#########', '.#######.', '..#####..', '...###...', '....#....'];
  const heart = (kind) => {
    const h = new Img(9, 9);
    HEARTMASK.forEach((row, y) => [...row].forEach((ch, x) => {
      if (ch !== '#') return;
      const edge = (y === 0 || HEARTMASK[y - 1] && HEARTMASK[y - 1][x] !== '#' || HEARTMASK[y + 1] === undefined || HEARTMASK[y + 1][x] !== '#' || row[x - 1] !== '#' || row[x + 1] !== '#');
      let c;
      if (kind === 'container') c = edge ? hex('#0d0905') : hex('#2a1d10');
      else {
        const left = kind === 'half' ? x <= 4 : true;
        if (!left) c = edge ? hex('#0d0905') : hex('#2a1d10');
        else c = edge ? hex('#7a3412') : (y <= 2 && x < 4 ? hex('#ffd27a') : (x + y) % 5 === 0 ? hex('#ff7a3a') : hex('#e0481c'));
      }
      h.px(x, y, c);
    }));
    if (kind !== 'container') { h.px(4, 4, hex('#ffe9b0')); h.px(3, 3, hex('#c8923a')); }
    return h;
  };
  for (const k of ['container', 'full', 'half']) heart(k).save('heart_' + k + '.png');
}

// ---------------------------------------------------------------- partículas do mod (8x8) e definições JSON
{
  const PDIR = path.join(OUT, '..', 'particle');
  const DEF = path.join(OUT, '..', '..', 'particles');
  fs.mkdirSync(PDIR, { recursive: true });
  fs.mkdirSync(DEF, { recursive: true });
  const rng = (() => { let s = 7; return () => (s = (s * 16807) % 2147483647) / 2147483647; })();
  const puff = (name, light, dark, seed) => {
    const p = new Img(8, 8);
    const blobs = [[3.5, 3.5, 3.1], [2.6 + seed * 0.3, 3, 2.2], [4.6, 4.2 - seed * 0.3, 2.2]];
    for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) {
      let v = 0;
      for (const [bx, by, br] of blobs) v = Math.max(v, 1 - Math.hypot(x - bx, y - by) / br);
      if (v <= 0.02) continue;
      const lit = (x + y) / 14;
      const col = v > 0.45 ? light : dark;
      const a = Math.round(255 * Math.min(1, v * 2.2) * (0.82 + 0.18 * (1 - lit)));
      p.px(x, y, [col[0], col[1], col[2], a]);
    }
    p.save('../particle/' + name + '.png');
  };
  puff('steam_0', [250, 250, 252], [205, 210, 216], 0);
  puff('steam_1', [255, 255, 255], [215, 220, 224], 1);
  puff('soot_0', [58, 54, 50], [28, 25, 22], 0);
  puff('soot_1', [70, 64, 58], [34, 30, 26], 1);
  const gear = (name, teeth) => {
    const p = new Img(8, 8);
    for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) {
      const dx = x - 3.5, dy = y - 3.5, r = Math.hypot(dx, dy), ang = Math.atan2(dy, dx);
      const R = 2.6 + (Math.sin(ang * teeth) > 0.1 ? 1.0 : 0);
      if (r <= R && r >= 1.1) p.px(x, y, r > 2.8 ? [255, 214, 120, 255] : [200, 140, 50, 255]);
    }
    p.save('../particle/' + name + '.png');
  };
  gear('gear_0', 4);
  gear('gear_1', 5);
  const volt = (name, pts) => {
    const p = new Img(8, 8);
    pts.forEach(([x, y], i) => { p.px(x, y, [200, 250, 255, 255]); if (i % 2 === 0) { p.px(x + 1, y, [53, 230, 255, 160]); p.px(x - 1, y, [53, 230, 255, 120]); } });
    p.save('../particle/' + name + '.png');
  };
  volt('volt_0', [[5, 0], [4, 1], [3, 2], [4, 3], [3, 4], [2, 5], [3, 6], [2, 7]]);
  volt('volt_1', [[2, 0], [3, 1], [4, 2], [3, 3], [4, 4], [5, 5], [4, 6], [5, 7]]);
  const ember = (name, big) => {
    const p = new Img(8, 8);
    for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) {
      const d = Math.hypot(x - 3.5, y - 3.5);
      const R = big ? 3.2 : 2.4;
      if (d > R) continue;
      const k = 1 - d / R;
      p.px(x, y, k > 0.6 ? [255, 244, 190, 255] : k > 0.25 ? [255, 168, 60, 255] : [220, 90, 25, 200]);
    }
    p.save('../particle/' + name + '.png');
  };
  ember('ember_0', true);
  ember('ember_1', false);
  for (const n of ['steam', 'soot', 'gear', 'volt', 'ember']) {
    fs.writeFileSync(path.join(DEF, n + '.json'), JSON.stringify({ textures: ['minerpmenus:' + n + '_0', 'minerpmenus:' + n + '_1'] }));
  }
  console.log('partículas do mod geradas');
}

// ---------------------------------------------------------------- Cromo polido (item) e corações em camadas
{
  const ITEM = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'minerpmenus', 'textures', 'item');
  const c = new Img(16, 16);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const dx = x - 7.5, dy = y - 7.5, r = Math.hypot(dx, dy), ang = Math.atan2(dy, dx);
    const R = 5.6 + (Math.sin(ang * 8) > 0 ? 1.6 : 0);
    if (r > R || r < 2) continue;
    if (r > 5.4) c.px(x, y, hex('#c8923a'));                         // dentes de latão
    else {
      const shine = 1 - (dx + dy + 8) / 16;                          // gradiente cromado
      const col = r > 4.2 ? hex('#3a3f48') : shine > 0.6 ? hex('#f2f6fa') : shine > 0.35 ? hex('#b8c2cd') : shine > 0.15 ? hex('#808b98') : hex('#505966');
      c.px(x, y, col);
    }
  }
  for (const [x, y] of [[7, 7], [8, 7], [7, 8], [8, 8]]) c.px(x, y, hex('#35e6ff'));
  c.px(7, 7, hex('#d8fbff'));
  c.px(4, 4, [255, 255, 255, 255]); c.px(5, 3, [255, 255, 255, 200]);
  fs.writeFileSync(path.join(ITEM, 'cromo.png'), encodePng(c));

  const MASK = ['.##.##.', '#######'.padEnd(7), '#######', '.#####.', '..###..', '...#...'];
  const M9 = ['..##.##..', '.#######.', '#########', '#########', '#########', '.#######.', '..#####..', '...###...', '....#....'];
  const PAL = {
    1: { edge: '#2b3038', dark: '#5f6a78', base: '#a3adb9', light: '#e8f0f7', spark: '#35e6ff' },
    2: { edge: '#3a2410', dark: '#8a5c22', base: '#d09a3e', light: '#ffe39a', spark: '#ffffff' },
    3: { edge: '#2a0d2a', dark: '#701a80', base: '#c040d0', light: '#ff9df0', spark: '#ffffff' },
  };
  for (const tier of [1, 2, 3]) {
    const P = PAL[tier];
    for (const half of [false, true]) {
      const h = new Img(9, 9);
      M9.forEach((row, y) => [...row].forEach((ch, x) => {
        if (ch !== '#') return;
        if (half && x > 4) return;
        const edge = y === 0 || !M9[y - 1] || M9[y - 1][x] !== '#' || !M9[y + 1] || M9[y + 1][x] !== '#' || row[x - 1] !== '#' || row[x + 1] !== '#';
        let col = edge ? P.edge : (y <= 2 && x < 4) ? P.light : (x + y >= 9 ? P.dark : P.base);
        h.px(x, y, hex(col));
      }));
      h.px(3, 3, hex(P.spark));
      h.save('heart_' + (half ? 'half' : 'full') + '_' + tier + '.png');
    }
  }
  console.log('cromo e corações em camadas gerados');
}

// ---------------------------------------------------------------- tooltip steampunk (fundo e moldura, nine-slice 24x24, borda 9)
{
  const SPR = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'minecraft', 'textures', 'gui', 'sprites', 'tooltip');
  fs.mkdirSync(SPR, { recursive: true });
  const N = 24;
  const bg = new Img(N, N), fr = new Img(N, N);
  for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
    const d = Math.min(x, y, N - 1 - x, N - 1 - y);
    if (d === 5) bg.px(x, y, [13, 9, 5, 250]);
    else if (d >= 6) bg.px(x, y, [24, 17, 10, 246]);
    if (d === 6) fr.px(x, y, [110, 74, 28, 255]);
    else if (d === 7) fr.px(x, y, [200, 146, 58, 255]);
    else if (d === 8) fr.px(x, y, [227, 181, 103, 255]);
  }
  for (const [x, y] of [[7, 7], [N - 8, 7], [7, N - 8], [N - 8, N - 8]]) fr.px(x, y, [255, 227, 154, 255]);
  fs.writeFileSync(path.join(SPR, 'background.png'), encodePng(bg));
  fs.writeFileSync(path.join(SPR, 'frame.png'), encodePng(fr));
  const meta = JSON.stringify({ gui: { scaling: { type: 'nine_slice', width: N, height: N, border: 9 } } });
  fs.writeFileSync(path.join(SPR, 'background.png.mcmeta'), meta);
  fs.writeFileSync(path.join(SPR, 'frame.png.mcmeta'), meta);
  console.log('tooltip steampunk gerado');
}
