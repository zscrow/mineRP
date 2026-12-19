// Gera as 6 skins de cobre (textura 64x64 completa) a partir das duas skins base em tools/base.
// Pixels "de brilho" (olhos, núcleo) saem com alpha 254: o mod os faz pulsar. Uso: node tools/gerar_skins.js
const fs = require('fs');
const path = require('path');
const P = require('./png.js');
const OUT = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'minerpmenus', 'textures', 'gui', 'skins');
fs.mkdirSync(OUT, { recursive: true });
const load = (n) => P.decode(fs.readFileSync(path.join(__dirname, 'base', n)));

function rgb2hsv(r, g, b) {
  r /= 255; g /= 255; b /= 255;
  const mx = Math.max(r, g, b), mn = Math.min(r, g, b), d = mx - mn;
  let h = 0;
  if (d) h = mx === r ? ((g - b) / d + 6) % 6 : mx === g ? (b - r) / d + 2 : (r - g) / d + 4;
  return [h * 60, mx ? d / mx : 0, mx];
}
function hsv2rgb(h, s, v) {
  const c = v * s, x = c * (1 - Math.abs(((h / 60) % 2) - 1)), m = v - c;
  const [r, g, b] = h < 60 ? [c, x, 0] : h < 120 ? [x, c, 0] : h < 180 ? [0, c, x] : h < 240 ? [0, x, c] : h < 300 ? [x, 0, c] : [c, 0, x];
  return [Math.round((r + m) * 255), Math.round((g + m) * 255), Math.round((b + m) * 255)];
}
const isAccent = (h, s, v) => h >= 70 && h <= 185 && s >= 0.4 && v >= 0.75;

// regra: recebe [h,s,v,accent] e devolve o novo [h,s,v]
function recolor(img, rule) {
  const o = { w: img.w, h: img.h, d: new Uint8Array(img.d) };
  for (let i = 0; i < o.d.length; i += 4) {
    if (!o.d[i + 3]) continue;
    const [h, s, v] = rgb2hsv(o.d[i], o.d[i + 1], o.d[i + 2]);
    const acc = isAccent(h, s, v);
    const [nh, ns, nv] = rule(h, s, v, acc);
    const [r, g, b] = hsv2rgb(((nh % 360) + 360) % 360, Math.max(0, Math.min(1, ns)), Math.max(0, Math.min(1, nv)));
    o.d[i] = r; o.d[i + 1] = g; o.d[i + 2] = b;
    o.d[i + 3] = acc ? 254 : 255;
  }
  return o;
}

const A = load('cobre_a.png'), B = load('cobre_b.png');
const cobre = recolor(A, (h, s, v) => [h, s, v]);
const latao = recolor(A, (h, s, v, a) => a ? [190, s, v] : [h < 50 ? 40 + (h - 20) * 0.3 : h, s * 0.95, v * 1.1]);
const aco = recolor(A, (h, s, v, a) => a ? [175, s, v] : [215, s * 0.22, v * 1.12]);
const brasa = recolor(A, (h, s, v, a) => a ? [32, s, v] : [h < 50 ? 4 + h * 0.2 : h, Math.min(1, s * 1.2), v * 0.95]);

// camada 2 vazia das skins completas vira alpha 1: o mod entende como "apagar o que havia ali" (cabelo, casaco...)
const OUTER = [[32, 0, 32, 16], [16, 32, 24, 16], [40, 32, 16, 16], [48, 48, 16, 16], [0, 32, 16, 16], [0, 48, 16, 16]];
for (const img of [cobre, latao, aco, brasa]) {
  for (const [x, y, w, h] of OUTER) for (let j = y; j < y + h; j++) for (let i = x; i < x + w; i++) { const k = (j * 64 + i) * 4; if (!img.d[k + 3]) img.d[k + 3] = 1; }
}

// peças (retângulos [x,y,w,h]) para as skins mistas
const PIECES = {
  ombros: [[40, 16, 16, 8], [32, 48, 16, 8], [40, 32, 16, 8], [48, 48, 16, 8]],
  antebracos: [[40, 24, 16, 8], [32, 56, 16, 8], [40, 40, 16, 8], [48, 56, 16, 8]],
  botas: [[0, 28, 16, 4], [4, 16, 4, 4], [16, 60, 16, 4], [20, 48, 4, 4], [0, 44, 16, 4], [4, 32, 4, 4], [0, 60, 16, 4], [4, 48, 4, 4]],
  peito: [[20, 20, 8, 12], [32, 20, 8, 12], [20, 36, 8, 12], [32, 36, 8, 12]],
  elmo: [[8, 0, 8, 8], [40, 0, 8, 8], [40, 8, 8, 4], [8, 10, 8, 3]],
};
function mix(parts) {
  const o = { w: 64, h: 64, d: new Uint8Array(64 * 64 * 4) };
  for (const [src, names] of parts) for (const n of names) for (const [x, y, w, h] of PIECES[n]) for (let j = y; j < y + h; j++) for (let i = x; i < x + w; i++) {
    const k = (j * 64 + i) * 4; if (src.d[k + 3] > 1) o.d.set(src.d.subarray(k, k + 4), k);
  }
  return o;
}
// Insígnia de latão no punho e juntas da luva. As duas mãos usam as mesmas faces UV.
function gauntlets(img, metal, glow) {
  for (const [x,y] of [[40,16],[32,48]]) {
    const pixel = (u,v,rgb,a=255) => img.d.set([...rgb,a], ((y+v)*64+x+u)*4);
    for (let u=0; u<16; u++) {
      pixel(u,12, u%4===0 ? [51,32,25] : metal);
      pixel(u,15, u%2 ? [38,28,28] : metal);
    }
    for (const u of [1,5,9,13]) pixel(u,13,glow,254);
    for (let u=8;u<12;u++) for(let v=0;v<4;v++) pixel(u,v, v%2 ? [48,34,30] : metal);
  }
  return img;
}

const presets = [
  ['Cobre', cobre],
  ['Latão', latao],
  ['Aço', aco],
  ['Brasa', brasa],
  ['Mecânico', mix([[cobre, ['ombros', 'antebracos', 'botas', 'peito']], [latao, ['elmo']]])],
  ['Blindado', mix([[aco, ['peito', 'botas']], [brasa, ['antebracos', 'elmo']], [latao, ['ombros']]])],
];
const alloys = [[208,119,72],[246,192,92],[170,199,218],[209,67,35],[160,97,58],[110,132,159]];
const lights = [[100,251,182],[104,224,255],[200,255,255],[255,177,59],[255,230,114],[255,92,46]];
presets.forEach(([, img], i) => gauntlets(img,alloys[i],lights[i]));
presets.forEach(([, img], i) => fs.writeFileSync(path.join(OUT, 'preset_' + (i + 1) + '.png'), P.encode(img)));
fs.writeFileSync(path.join(__dirname, 'skins_nomes.txt'), presets.map((p) => p[0]).join('\n'));

// folha de prévia
const k = 6, sheet = { w: 64 * k * 3, h: 64 * k * 2, d: new Uint8Array(64 * k * 3 * 64 * k * 2 * 4) };
for (let i = 0; i < 6; i++) {
  const up = P.upscale(presets[i][1], k);
  for (let y = 0; y < up.h; y++) for (let x = 0; x < up.w; x++) {
    const s = (y * up.w + x) * 4, t = ((Math.floor(i / 3) * up.h + y) * sheet.w + (i % 3) * up.w + x) * 4;
    const a = up.d[s + 3] > 0;
    sheet.d.set(a ? up.d.subarray(s, s + 3) : [50, 50, 80], t); sheet.d[t + 3] = 255;
  }
}
fs.writeFileSync(path.join(__dirname, '..', 'tools', '_previa_skins.png'), P.encode(sheet));
console.log('skins geradas:', presets.map((p) => p[0]).join(', '));
