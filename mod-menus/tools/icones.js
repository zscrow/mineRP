// Ícones steampunk próprios (16x16) para cada modificação e habilidade. Nada de itens do Minecraft.
// Uso: chamado por gerar_texturas.js -> makeIcons(Img, hex, encodePng, outDir, nodes)
const fs = require('fs');
const path = require('path');

function makeIcons(Img, hex, encodePng, outDir, nodes) {
  fs.mkdirSync(outDir, { recursive: true });
  const INK = hex('#0d0905');
  const BG = hex('#1a130c');
  const RIMS = [hex('#8a9099'), hex('#b0763a'), hex('#c8923a'), hex('#e3b567'), hex('#fff2c4')];
  const COL = { p: [hex('#35e6ff'), hex('#bff6ff')], a: [hex('#ff9a3c'), hex('#ffe0a0')], m: [hex('#ffd84a'), hex('#ffffff')] };
  const RED = hex('#ff4b4b');

  const ln = (img, x0, y0, x1, y1, c) => {
    const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0), 1);
    for (let i = 0; i <= n; i++) img.px(Math.round(x0 + ((x1 - x0) * i) / n), Math.round(y0 + ((y1 - y0) * i) / n), c);
  };
  const mask = (img, rows, ox, oy, map) => {
    rows.forEach((row, y) => [...row].forEach((ch, x) => { if (map[ch]) img.px(ox + x, oy + y, map[ch]); }));
  };

  const HEART = ['.##.##.', '#######', '#######', '.#####.', '..###..', '...#...'];

  // glifos de efeitos passivos
  const G = {
    dmg(i, c, a) { i.rect(4, 3, 8, 4, c); i.rect(5, 4, 6, 1, a); ln(i, 8, 7, 8, 13, a); i.rect(7, 12, 3, 1, c); },
    haste(i, c, a) { ln(i, 3, 7, 8, 3, c); ln(i, 4, 8, 8, 4, c); ln(i, 8, 3, 13, 7, c); ln(i, 8, 4, 12, 8, c); ln(i, 8, 5, 8, 13, a); },
    red(i, c, a) { i.rect(4, 3, 8, 6, c); i.rect(5, 9, 6, 2, c); i.rect(6, 11, 4, 1, c); i.px(6, 5, a); i.px(9, 5, a); i.rect(7, 3, 2, 8, a); },
    proj(i, c, a) { i.rect(10, 3, 2, 10, c); ln(i, 2, 8, 9, 8, a); ln(i, 7, 6, 9, 8, a); ln(i, 7, 10, 9, 8, a); i.px(3, 7, a); i.px(3, 9, a); },
    fall(i, c, a) { ln(i, 5, 3, 10, 5, c); ln(i, 10, 5, 5, 7, c); ln(i, 5, 7, 10, 9, c); ln(i, 10, 9, 5, 11, c); i.rect(4, 12, 8, 1, a); },
    hp(i, c, a) { mask(i, HEART, 4, 4, { '#': RED }); i.px(6, 6, a); i.px(5, 5, a); },
    regen(i, c, a) { mask(i, HEART, 4, 3, { '#': RED }); ln(i, 2, 12, 5, 12, c); ln(i, 5, 12, 6, 10, c); ln(i, 6, 10, 8, 14, c); ln(i, 8, 14, 9, 12, c); ln(i, 9, 12, 13, 12, c); },
    xp(i, c, a) { i.disc(8, 8, 3, c); i.disc(8, 8, 1, a); for (const [x, y] of [[8, 2], [8, 14], [2, 8], [14, 8]]) i.px(x, y, a); ln(i, 4, 4, 5, 5, c); ln(i, 12, 4, 11, 5, c); ln(i, 4, 12, 5, 11, c); ln(i, 12, 12, 11, 11, c); },
    speed(i, c, a) { for (let k = 0; k < 3; k++) { ln(i, 3 + k * 3, 4, 7 + k * 3, 8, k === 1 ? a : c); ln(i, 7 + k * 3, 8, 3 + k * 3, 12, k === 1 ? a : c); } },
    jump(i, c, a) { ln(i, 8, 2, 4, 6, c); ln(i, 8, 2, 12, 6, c); ln(i, 8, 3, 8, 9, c); i.rect(5, 10, 6, 1, a); i.rect(5, 12, 6, 1, a); ln(i, 6, 10, 5, 12, a); ln(i, 10, 10, 11, 12, a); },
    nv(i, c, a) { for (let x = 2; x <= 13; x++) { const y = Math.round(2.6 * Math.sqrt(Math.max(0, 1 - Math.pow((x - 7.5) / 5.5, 2)))); i.px(x, 8 - y, c); i.px(x, 8 + y, c); } i.disc(8, 8, 2, a); i.px(8, 8, INK); },
    wb(i, c, a) { i.ring(8, 9, 3, c); i.ring(5, 5, 1, a); i.ring(11, 4, 1, a); i.px(6, 8, a); },
    fire(i, c, a) { mask(i, ['...#...', '..###..', '..###.#', '.#####.', '#######', '#######', '.#####.'], 4, 4, { '#': hex('#ff7a1a') }); i.rect(7, 9, 2, 3, a); },
  };

  // glifos das habilidades ativas
  const A = {
    sonar(i, c, a) { i.disc(8, 8, 1, a); i.ring(8, 8, 3, c); i.ring(8, 8, 5, c); i.ring(8, 8, 6, a); },
    visor(i, c, a) { i.ring(8, 8, 4, c); ln(i, 8, 1, 8, 4, a); ln(i, 8, 12, 8, 15, a); ln(i, 1, 8, 4, 8, a); ln(i, 12, 8, 15, 8, a); i.disc(8, 8, 1, a); },
    olho(i, c, a) { G.nv(i, c, a); for (let k = 0; k < 8; k++) { const t = (k * Math.PI) / 4; i.px(8 + Math.cos(t) * 6.5, 8 + Math.sin(t) * 6.5, a); } },
    foco(i, c, a) { i.ring(8, 8, 5, c); ln(i, 8, 8, 8, 4, a); ln(i, 8, 8, 11, 8, a); i.px(8, 8, a); i.px(8, 2, a); i.px(8, 14, a); },
    conhecimento(i, c, a) { i.rect(3, 5, 10, 7, c); i.rect(4, 6, 8, 5, BG); i.vline(8, 6, 5, c); ln(i, 5, 8, 7, 8, a); ln(i, 9, 8, 11, 8, a); i.px(8, 3, a); i.px(6, 2, a); i.px(10, 2, a); },
    overclock(i, c, a) { ln(i, 9, 2, 5, 8, c); ln(i, 10, 2, 6, 8, c); ln(i, 5, 8, 11, 8, c); ln(i, 11, 8, 6, 14, c); ln(i, 10, 8, 6, 14, a); },
    barreira(i, c, a) { for (let x = 3; x <= 12; x++) { const y = Math.round(6 * Math.sqrt(Math.max(0, 1 - Math.pow((x - 7.5) / 4.8, 2)))); i.px(x, 11 - y, c); } i.rect(3, 11, 10, 1, c); i.px(8, 7, a); i.px(7, 8, a); i.px(9, 8, a); i.px(8, 9, a); },
    propulsor(i, c, a) { i.rect(6, 2, 4, 7, c); i.rect(7, 3, 2, 2, a); ln(i, 5, 9, 4, 11, c); ln(i, 10, 9, 11, 11, c); mask(i, ['.#.', '###', '.#.'], 7, 10, { '#': hex('#ff7a1a') }); i.px(8, 13, a); },
    tesla(i, c, a) { A.overclock(i, c, a); i.ring(8, 8, 6, a); },
    reanimar(i, c, a) { mask(i, HEART, 4, 3, { '#': RED }); ln(i, 9, 6, 6, 10, a); ln(i, 6, 10, 10, 10, a); ln(i, 10, 10, 7, 14, a); },
    pulso(i, c, a) { mask(i, HEART, 4, 2, { '#': RED }); ln(i, 2, 11, 5, 11, c); ln(i, 5, 11, 7, 8, c); ln(i, 7, 8, 9, 14, c); ln(i, 9, 14, 11, 11, c); ln(i, 11, 11, 14, 11, c); },
    folego(i, c, a) { mask(i, HEART, 4, 4, { '#': RED }); i.ring(8, 8, 6, a); i.px(8, 1, a); i.px(8, 15, a); i.px(1, 8, a); i.px(15, 8, a); },
    jato(i, c, a) { mask(i, ['.....##', '..#####', '#######', '..#####', '.....##'], 2, 5, { '#': hex('#ff7a1a') }); mask(i, ['...#', '.###', '####', '.###', '...#'], 5, 5, { '#': a }); },
    lanca(i, c, a) { ln(i, 2, 9, 11, 9, c); ln(i, 2, 8, 11, 8, a); for (let k = 0; k < 6; k++) { const t = (k * Math.PI) / 3; i.px(12 + Math.cos(t) * 2, 8.5 + Math.sin(t) * 2, hex('#ff7a1a')); } i.px(12, 9, a); },
    onda(i, c, a) { i.rect(6, 2, 4, 5, c); i.rect(7, 3, 2, 3, a); i.ring(8, 12, 3, c); i.ring(8, 12, 5, a); i.hline(1, 12, 14, INK); },
    pistao(i, c, a) { i.rect(6, 7, 4, 7, c); i.rect(5, 12, 6, 2, a); i.rect(7, 2, 2, 5, a); i.rect(5, 2, 6, 1, c); },
    arrancada(i, c, a) { for (let k = 0; k < 3; k++) ln(i, 2, 5 + k * 3, 9 - k, 5 + k * 3, k === 1 ? a : c); ln(i, 9, 4, 13, 8, a); ln(i, 13, 8, 9, 12, a); },
    locomotiva(i, c, a) { i.disc(7, 10, 3, c); i.disc(7, 10, 1, a); for (let k = 0; k < 6; k++) { const t = (k * Math.PI) / 3; i.px(7 + Math.cos(t) * 5, 10 + Math.sin(t) * 5, c); } mask(i, ['.##', '###', '.##'], 10, 2, { '#': hex('#c9d4d8') }); },
  };
  const FXCOL = { nv: hex('#7ee0ff'), wb: hex('#5aa7ff'), fire: hex('#ff7a1a'), proj: hex('#c8d0d8'), red: hex('#c8d0d8'), fall: hex('#a8e6a0'), hp: RED, regen: RED, xp: hex('#b6ff5a'), speed: hex('#ffe27a'), jump: hex('#a8e6a0'), dmg: hex('#ff9a3c'), haste: hex('#ffd27a') };

  const bag = new Img(16,16);
  mask(bag, [
    '.....kkkkkk.....','....kggggggk....','...kkgkkkkgkk...','..kbbbbbbbbbbk..',
    '..kggooooooggk..','.kkgbbbbbbbbgkk.','kbggoohhhhooggbk','kbkbbhcttchbbkbk',
    'kgkbbhcttchbbkgk','kgkkbbhhhhbbkkgk','kbkggggggggggkbk','kbkgobboobbogkbk',
    '.kkgobboobbogkk.','..kgbbbbbbbbgk..','..kkggggggggkk..','....kkkkkkkk....'
  ],0,0,{k:INK,g:hex('#eeb867'),b:hex('#99462a'),o:hex('#583125'),h:hex('#ffe2a3'),c:hex('#0d6459'),t:hex('#79ffdb')});
  fs.writeFileSync(path.join(outDir,'mochila.png'),encodePng(bag));
  makeIcons.GLYPHS = { G, A, FXCOL, COL, INK, BG, RIMS };
  const drawn = [];
  for (const n of nodes) {
    const img = new Img(16, 16);
    const kind = n.kind;
    const active = {head:'#77e4ff',brain:'#bc94ff',arms:'#ff985a',torso:'#58e1ce',heart:'#ff7076',legs:'#cbf18c'};
    const [c,a] = kind==='a' ? [hex(active[n.slot]),hex('#fff5d6')] : COL[kind];
    img.disc(8, 8, 7, INK);
    img.disc(8, 8, 6, kind==='a' ? hex('#ba7945') : RIMS[Math.min(4, Math.max(0, n.look - 1))]);
    img.disc(8, 8, 5, BG);
    if (kind === 'm') { for (let k = 0; k < 8; k++) { const t = (k * Math.PI) / 4; img.px(8 + Math.cos(t) * 7.4, 8 + Math.sin(t) * 7.4, hex('#ffd84a')); } }
    const keys = Object.keys(n.fx);
    const glyph = n.act ? A[n.act] : G[keys[0]];
    if (glyph) glyph(img, n.act ? c : FXCOL[keys[0]] || c, a);
    if (!n.act && keys.length > 1) { // efeito secundário: marcador na lateral
      for (let k = 1; k < Math.min(keys.length, 4); k++) { img.rect(12, 2 + (k - 1) * 3, 2, 2, FXCOL[keys[k]] || c); }
    }
    // recorta o que passou do disco
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { if ((x - 7.5) ** 2 + (y - 7.5) ** 2 > 7.9 ** 2) img.px(x, y, [0, 0, 0, 0]); }
    drawn.push(img);
    fs.writeFileSync(path.join(outDir, n.id + '.png'), encodePng(img));
  }

  // folha de contato (para conferir os ícones): 12 colunas
  const cols = 16;
  const rows = Math.ceil(nodes.length / cols);
  const sheet = new Img(cols * 18, rows * 18);
  sheet.rect(0, 0, sheet.w, sheet.h, hex('#2a2218'));
  nodes.forEach((n, i) => {
    const tmp = drawn[i];
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const k = (y * 16 + x) * 4;
      if (tmp.d[k + 3] > 0 && (x - 7.5) ** 2 + (y - 7.5) ** 2 <= 7.9 ** 2) sheet.px((i % cols) * 18 + 1 + x, Math.floor(i / cols) * 18 + 1 + y, [tmp.d[k], tmp.d[k + 1], tmp.d[k + 2], 255]);
    }
  });
  fs.writeFileSync(path.join(outDir, '..', '..', '..', '..', '..', '..', '..', '..', 'tools', '_folha_icones.png'), encodePng(sheet));
  console.log('ícones gerados:', nodes.length);
}

module.exports = { makeIcons };
