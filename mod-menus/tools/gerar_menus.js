// Gera os JSONs dos menus padrão em src/main/resources/assets/minerpmenus/menus
// Uso: node tools/gerar_menus.js
// Os menus são só JSON: para criar um novo, copie um destes para o resource pack
// (assets/<qualquer namespace>/menus/<id>.json) e abra com /minerpmenu open <jogador> <id> [dados].
const fs = require('fs');
const path = require('path');

const OUT = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'minerpmenus', 'menus');
fs.mkdirSync(OUT, { recursive: true });
for (const f of fs.readdirSync(OUT)) fs.unlinkSync(path.join(OUT, f)); // só os menus gerados vivem aqui
const T = (n) => 'minerpmenus:textures/gui/' + n;

const GOLD = '#F2D9A6';
const LABEL = '#C8923A';
const text = (x, y, t, o = {}) => ({ type: 'text', x, y, text: t, ...o });
const btn = (x, y, w, label, action, extra = {}) => ({
  type: 'button', x, y, w, h: 18, texture: T('btn.png'), hover: T('btn_hover.png'),
  tw: 68, th: 18, text: label, action, ...extra,
});

// ---------------------------------------------------------------- perfil = cartão de identidade
const el = [];
el.push(text(120, 14, 'CARTEIRA DE IDENTIDADE', { align: 'center', scale: 1.05, color: GOLD }));
el.push({ type: 'face', x: 14, y: 42, w: 56, h: 56, text: '{nome}' });

el.push(text(88, 44, 'NOME', { scale: 0.7, color: LABEL }));
el.push(text(88, 50, '{rpnome}', { color: '#FFFFFF' }));
el.push(text(88, 63, 'IDADE', { scale: 0.7, color: LABEL }));
el.push(text(88, 69, '{idade}'));
el.push(text(160, 63, 'CLASSE', { scale: 0.7, color: LABEL }));
el.push(text(160, 69, '{classe}', { color: '#7FD6E6' }));
el.push(text(88, 83, 'JOGADOR', { scale: 0.7, color: LABEL }));
el.push(text(88, 89, '{nome}'));
el.push(text(160, 83, 'NA CIDADE DESDE', { scale: 0.7, color: LABEL }));
el.push(text(160, 89, '{desde}'));
el.push(text(120, 110, 'NÍVEL {nivel}', { scale: 0.9, color: '#FFD27F' }));

el.push(text(16, 110, 'Nº {cid}', { scale: 0.9, color: GOLD }));
el.push(text(224, 110, '{historia}', { scale: 0.7, align: 'right', color: '#BFA77A' }));

// edição só para o dono do cartão
el.push(btn(12, 126, 68, 'NOME', 'command:nome', { close: true, if: 'self>0', tooltip: 'Alterar o nome do personagem' }));
el.push(btn(86, 126, 68, 'IDADE', 'command:idade', { close: true, if: 'self>0', tooltip: 'Alterar a idade' }));
el.push(btn(160, 126, 68, 'FECHAR', 'close'));
el.push(btn(160, 126, 68, 'FECHAR', 'close', { if: 'self<1' }));

const perfil = {
  title: 'Identidade',
  width: 240,
  height: 150,
  maxScale: 2,
  background: { texture: T('id_bg.png'), tw: 240, th: 150 },
  elements: el.filter((e, i, a) => !(e.text === 'FECHAR' && !e.if && a.findIndex((x) => x.text === 'FECHAR' && !x.if) !== i)),
};

fs.writeFileSync(path.join(OUT, 'perfil.json'), JSON.stringify(perfil, null, 2) + '\n');
console.log('menus gerados: perfil');

// ---------------------------------------------------------------- modificações corporais (ver tools/mods_data.js)
// Dois menus: "modificacoes" = ÁRVORE (só serve para DESBLOQUEAR) e "equipamento" = slots tipo inventário (equipar).
{
  const { SLOTS, nodes, byId, edges, ACTS } = require('./mods_data.js');
  const STYLE_NAMES = ['Aço', 'Latão', 'Cromo'];
  const KEYS = { head: 'Z', brain: 'X', torso: 'C', heart: 'V', arms: 'B', legs: 'N' };
  const W = { world: true };
  const gearsHeader = (m) => {
    m.push({ type: 'image', texture: T('gear_l.png'), x: 14, y: 11, w: 20, h: 20, tw: 64, th: 64, spin: 12 });
    m.push({ type: 'image', texture: T('gear_l.png'), x: 286, y: 11, w: 20, h: 20, tw: 64, th: 64, spin: -12 });
    m.push({ type: 'image', texture: T('gear_s.png'), x: 36, y: 20, w: 12, h: 12, tw: 64, th: 64, spin: -24 });
    m.push({ type: 'image', texture: T('gear_s.png'), x: 272, y: 20, w: 12, h: 12, tw: 64, th: 64, spin: 24 });
  };
  const kindLabel = (n) => (n.kind === 'm' ? '&d★ SKILL MASTER (ativa • tecla ' + KEYS[n.slot] + ')' : n.kind === 'a' ? '&6Ativa • tecla ' + KEYS[n.slot] + ' • recarga ' + n.cd + 's' : '&bPassiva');
  const tipOf = (n) => '&e' + n.name + '\\n' + kindLabel(n) + '\\n&8' + n.slotName + '\\n&7' + n.desc;

  // ================= ÁRVORE (só libera) =================
  {
    const m = [];
    const pos = (id) => (id === 'hub' ? [0, 0] : [byId[id].x, byId[id].y]);
    const ln = (p, q, cond, on) => ({ type: 'line', x1: p[0], y1: p[1], x2: q[0], y2: q[1], width: on ? 3 : 1, color: on ? '#35E6FF' : '#5A4524', if: cond, ...W });
    for (const [a, b] of edges) {
      const p = pos(a), q = pos(b);
      const both = a === 'hub' ? 'n_' + b + '>=2' : 'n_' + a + '>=2&&n_' + b + '>=2';
      m.push(ln(p, q, 'n_' + b + '<2', false));
      if (a !== 'hub') m.push(ln(p, q, 'n_' + b + '>=2&&n_' + a + '<2', false));
      m.push(ln(p, q, both, true));
    }
    m.push({ type: 'playermodel', x: -45, y: -78, w: 90, h: 156, scale: 68, ...W });
    SLOTS.forEach(([slot, name, ang]) => {
      const r = (ang * Math.PI) / 180;
      m.push({ type: 'text', x: Math.round(Math.cos(r) * 82), y: Math.round(Math.sin(r) * 82) - 3, text: name, align: 'center', scale: 0.7, color: GOLD, ...W });
    });
    for (const n of nodes) {
      const S = n.kind === 'm' ? 30 : 20;
      const geo = { x: n.x - S / 2, y: n.y - S / 2, w: S, h: S, tw: S, th: S };
      const tip = tipOf(n) + '\\n&bCusto: ' + n.cost + ' Cromo' + (n.cost > 1 ? 's' : '');
      const tx = (st) => T('node_' + n.kind + '_' + st + '.png');
      m.push({ type: 'image', texture: tx('locked'), ...geo, if: 'n_' + n.id + '==0', tooltip: tip + '\\n&cBloqueada: desbloqueie uma vizinha antes', ...W });
      m.push({ type: 'button', texture: tx('avail'), hover: tx('avail'), ...geo, if: 'n_' + n.id + '==1', action: 'command:modno ' + n.id, tooltip: tip + '\\n&eClique para DESBLOQUEAR', ...W });
      m.push({ type: 'image', texture: tx('owned'), ...geo, if: 'n_' + n.id + '>=2', tooltip: tipOf(n) + '\\n&aDesbloqueada • equipe no menu Equipamento', ...W });
      m.push({ type: 'image', texture: T('icons/' + n.id + '.png'), x: n.x - 8, y: n.y - 8, w: 16, h: 16, tw: 16, th: 16, if: 'n_' + n.id + '>=1', ...W });
      if (n.kind === 'm') {
        m.push({ type: 'image', texture: T('node_m_owned.png'), x: n.x - 17, y: n.y - 17, w: 34, h: 34, tw: 30, th: 30, pulse: 0.5, if: 'n_' + n.id + '>=2', ...W });
      }
    }
    gearsHeader(m);
    m.push(text(160, 14, 'ÁRVORE DE MODIFICAÇÕES', { align: 'center', scale: 1.05, color: GOLD }));
    m.push(text(16, 188, '&7Desbloqueie modificações gastando Cromos.', { scale: 0.8, color: '#BFA77A' }));
    m.push(text(16, 200, '&7Arraste para mover • roda do mouse para o zoom.', { scale: 0.7, color: '#8f7a55' }));
    m.push(btn(196, 186, 90, 'AUTO-UPAR', 'command:modauto', { h: 16, tooltip: '&7Desbloqueia sozinho, seguindo o ramo que você começou' }));
    m.push(btn(292, 186, 16, '?', 'menu:ajuda_arvore', { h: 16, tooltip: '&eClique para ver como funciona' }));
    m.push(text(16, 219, '&7Cromos: &b{cromos}', { scale: 0.9 }));
    m.push(btn(150, 212, 80, 'EQUIPAMENTO', 'command:modequip'));
    m.push(btn(236, 212, 72, 'FECHAR', 'close'));
    fs.writeFileSync(path.join(OUT, 'modificacoes.json'), JSON.stringify({
      title: 'Árvore', width: 320, height: 230, maxScale: 2,
      background: { texture: T('tree_bg.png'), tw: 320, th: 230 },
      pan: { x: 14, y: 42, w: 292, h: 136, cx: 0, cy: 0, zoom: 0.5, min: 0.3, max: 2, bx: -560, by: -560, bw: 1120, bh: 1120 },
      elements: m,
    }) + '\n');
  }

  // ================= EQUIPAMENTO (slots tipo inventário) =================
  {
    const m = [];
    // layout: [slot, coluna, linha]
    const LAYOUT = [['head', 'L', 0], ['torso', 'L', 1], ['arms', 'L', 2], ['brain', 'R', 0], ['heart', 'R', 1], ['legs', 'R', 2]];
    const slotXY = {};
    const code = (slot, t) => 1 + SLOTS.findIndex((s) => s[0] === slot) * 2 + (t === 'a' ? 1 : 0);
    const NAME = Object.fromEntries(SLOTS.map((s) => [s[0], s[1]]));
    m.push({ type: 'playermodel', x: 120, y: 44, w: 80, h: 104, scale: 46 });
    m.push(text(160, 148, '&7Sua aparência atual', { align: 'center', scale: 0.55, color: '#BFA77A' }));
    for (const [slot, col, row] of LAYOUT) {
      const y0 = 44 + row * 36;
      const xs = col === 'L' ? { style: 17, p: 46, a: 76 } : { style: 214, p: 246, a: 276 };
      slotXY[slot] = { p: [xs.p, y0 + 10], a: [xs.a, y0 + 10] };
      m.push(text(col === 'L' ? 17 : 214, y0, NAME[slot] + '  &8[' + KEYS[slot] + ']', { scale: 0.65, color: GOLD }));
      // skin de cromo desta parte: liga/desliga só ela
      for (const v of [0, 1]) {
        m.push({ type: 'button', x: col === 'L' ? 66 : 270, y: y0 - 2, w: 30, h: 11, texture: T('btn.png'), hover: T('btn_hover.png'), tw: 68, th: 18,
          text: v ? 'ON' : 'OFF', action: 'command:minerpskin ' + slot, if: 'skin_' + slot + '==' + v,
          tooltip: v ? '&aSkin de cromo LIGADA nesta parte\n&7Clique para desligar.' : '&7Skin de cromo desligada nesta parte\n&eClique para ligar (substitui o pedaço da sua skin).' });
      }
      for (const t of ['p', 'a']) {
        const [sx, sy] = slotXY[slot][t];
        const c = code(slot, t);
        m.push({ type: 'image', texture: T('slot_empty.png'), x: sx, y: sy, w: 24, h: 24, tw: 24, th: 24 });
        m.push({ type: 'image', texture: T('slot_sel.png'), x: sx, y: sy, w: 24, h: 24, tw: 24, th: 24, if: 'sel==' + c, pulse: 1.2 });
        m.push({ type: 'button', x: sx, y: sy, w: 24, h: 24, texture: T('blank.png'), hover: T('slot_hover.png'), tw: 24, th: 24, action: 'command:modslot ' + c,
          if: 'eq_' + slot + t + '==0', tooltip: '&eSlot de habilidade ' + (t === 'a' ? '&6ATIVA' : '&bPASSIVA') + '\\n&7' + NAME[slot] + ' • vazio\\n&7Clique para escolher.' });
        const mine = nodes.filter((n) => n.slot === slot && (t === 'a') === (n.kind !== 'p'));
        for (const n of mine) {
          m.push({ type: 'button', x: sx, y: sy, w: 24, h: 24, texture: T('blank.png'), hover: T('slot_hover.png'), tw: 24, th: 24, action: 'command:modslot ' + c,
            if: 'n_' + n.id + '==3', tooltip: tipOf(n) + '\\n&aEquipada • clique para trocar' });
          m.push({ type: 'image', texture: T('icons/' + n.id + '.png'), x: sx + 4, y: sy + 4, w: 16, h: 16, tw: 16, th: 16, if: 'n_' + n.id + '==3' });
        }
      }
    }

    // painel de escolha
    m.push(text(18, 168, '&7Equipe aqui as modificações que você desbloqueou.', { scale: 0.8, color: '#BFA77A', if: 'sel==0' }));
    m.push(text(18, 182, '&7Clique em um slot para escolher.', { scale: 0.8, color: '#BFA77A', if: 'sel==0' }));
    for (const [slot] of LAYOUT) {
      for (const t of ['p', 'a']) {
        const c = code(slot, t);
        m.push(text(18, 162, NAME[slot] + ' • ' + (t === 'a' ? '&6HABILIDADES ATIVAS' : '&bMODIFICAÇÕES PASSIVAS'), { scale: 0.75, color: GOLD, if: 'sel==' + c }));
        const mine = nodes.filter((n) => n.slot === slot && (t === 'a') === (n.kind !== 'p'));
        mine.forEach((n, i) => {
          const cx = 18 + (i % 7) * 27, cy = 172 + Math.floor(i / 7) * 25;
          const cond = (x) => 'sel==' + c + '&&n_' + n.id + x;
          m.push({ type: 'image', texture: T('slot_locked.png'), x: cx, y: cy, w: 24, h: 24, tw: 24, th: 24, if: cond('<2'), tooltip: '&8' + n.name + '\\n&cBloqueada &7- desbloqueie na Árvore.' });
          m.push({ type: 'button', x: cx, y: cy, w: 24, h: 24, texture: T('slot_empty.png'), hover: T('slot_hover.png'), tw: 24, th: 24, action: 'command:modeq ' + n.id,
            if: cond('==2'), tooltip: tipOf(n) + '\\n&eClique para EQUIPAR' });
          m.push({ type: 'button', x: cx, y: cy, w: 24, h: 24, texture: T('slot_on.png'), hover: T('slot_on.png'), tw: 24, th: 24, action: 'command:modeq ' + n.id,
            if: cond('==3'), tooltip: tipOf(n) + '\\n&aEQUIPADA • clique para remover' });
          m.push({ type: 'image', texture: T('icons/' + n.id + '.png'), x: cx + 4, y: cy + 4, w: 16, h: 16, tw: 16, th: 16, if: cond('>=2') });
        });
      }
    }
    gearsHeader(m);
    m.push(text(160, 14, 'MODIFICAÇÕES CORPORAIS', { align: 'center', scale: 1.05, color: GOLD }));
    m.push(text(236, 163, '&7Cromos: &b{cromos}', { scale: 0.8 }));
    m.push(btn(18, 198, 70, 'SKINS', 'command:modskins', { h: 16, tooltip: '&7Escolha o estilo de cobre de cada parte do corpo' }));
    m.push(btn(284, 158, 16, '?', 'menu:ajuda_equipamento', { h: 16, tooltip: '&eClique para ver como funciona' }));
    m.push(btn(228, 176, 76, 'ÁRVORE', 'command:modtree'));
    m.push(btn(228, 197, 76, 'FECHAR', 'close'));
    fs.writeFileSync(path.join(OUT, 'equipamento.json'), JSON.stringify({
      title: 'Equipamento', width: 320, height: 230, maxScale: 2,
      background: { texture: T('equip_bg.png'), tw: 320, th: 230 },
      elements: m,
    }) + '\n');
  }
  const helpMenu = (id, title, lines, back) => {
    const m = [];
    gearsHeader(m);
    m.push(text(160, 14, title, { align: 'center', scale: 1.05, color: GOLD }));
    let y = 46;
    for (const l of lines) {
      if (l === '') { y += 5; continue; }
      m.push(text(20, y, l, { scale: 0.8, color: l.startsWith('&e') ? GOLD : '#D9C9A3', lineHeight: 9 }));
      y += 11;
    }
    m.push(btn(110, 190, 100, 'VOLTAR', 'menu:' + back));
    fs.writeFileSync(path.join(OUT, id + '.json'), JSON.stringify({ title, width: 320, height: 230, maxScale: 2, background: { texture: T('tree_bg.png'), tw: 320, th: 230 }, elements: m }) + '\n');
  };
  {
    const names = fs.readFileSync(path.join(__dirname, 'skins_nomes.txt'), 'utf8').split('\n');
    const parts = [['head', 'CABEÇA', 'o rosto'], ['brain', 'CÉREBRO', 'capacete e cabelo'], ['torso', 'TORSO', 'o peito'], ['heart', 'CORAÇÃO', 'o casaco'], ['arms', 'BRAÇOS', 'braços e mangas'], ['legs', 'PERNAS', 'pernas e calça']];
    const m = [];
    gearsHeader(m);
    m.push(text(160, 14, 'SKINS DE COBRE', { align: 'center', scale: 1.05, color: GOLD }));
    for (let i = 1; i <= 6; i++) {
      const x = 80 + (i - 1) * 29;
      m.push({ type: 'skinmodel', preset: i, x, y: 30, w: 27, h: 58 });
      m.push(text(x + 13, 90, names[i - 1], { align: 'center', scale: 0.55, color: '#D9C9A3' }));
    }
    const rows = [['all', 'TODAS', 'todas as partes de uma vez'], ...parts];
    rows.forEach(([slot, label, what], r) => {
      const y = 100 + r * 15;
      m.push(text(14, y + 2, label, { scale: 0.7, color: GOLD, tooltip: '&7' + what }));
      for (let i = 1; i <= 6; i++) {
        const x = 80 + (i - 1) * 29;
        const act = slot === 'all' ? 'command:modstyleall ' + i : 'command:modstyle ' + slot + ' ' + i;
        const tip = '&eAplicar ' + names[i - 1] + (slot === 'all' ? ' em tudo' : ' em ' + label.toLowerCase());
        const b = (extra) => ({ type: 'button', x, y, w: 27, h: 13, texture: T('btn.png'), hover: T('btn_hover.png'), tw: 68, th: 18, action: act, tooltip: tip, ...extra });
        if (slot === 'all') {
          m.push(b({ text: String(i) }));
        } else {
          m.push(b({ text: String(i), if: 'st_' + slot + '<' + i }));
          m.push(b({ text: String(i), if: 'st_' + slot + '>' + i }));
          m.push(b({ text: '&a' + i, texture: T('btn_hover.png'), if: 'st_' + slot + '==' + i, tooltip: '&aEm uso: ' + names[i - 1] }));
        }
      }
      if (slot === 'all') {
        m.push(btn(262, y, 44, 'ON/OFF', 'command:minerpskin', { h: 13, tooltip: '&7Liga ou desliga a skin em todas as partes' }));
      } else {
        for (const v of [0, 1]) {
          m.push(btn(262, y, 44, v ? 'ON' : 'OFF', 'command:minerpskin ' + slot, { h: 13, if: 'skin_' + slot + '==' + v,
            tooltip: v ? '&aLigada nesta parte • clique para desligar' : '&7Desligada • clique para ligar' }));
        }
      }
    });
    m.push(btn(110, 210, 100, 'VOLTAR', 'command:modequip', { h: 15 }));
    fs.writeFileSync(path.join(OUT, 'skins.json'), JSON.stringify({ title: 'Skins', width: 320, height: 230, maxScale: 2, background: { texture: T('tree_bg.png'), tw: 320, th: 230 }, elements: m }) + '\n');
  }
  helpMenu('ajuda_equipamento', 'COMO FUNCIONA O EQUIPAMENTO', [
    '&eCada parte do corpo tem 3 coisas:',
    '• SKIN: o estilo de cobre da parte (botão SKINS) e o ON/OFF dela.',
    '• PASSIVA: bônus que vale o tempo todo (vida, dano, velocidade...).',
    '• ATIVA: um poder que você dispara apertando uma tecla.',
    '',
    '&eTeclas das habilidades ativas:',
    'Z cabeça • X cérebro • C torso • V coração • B braços • N pernas.',
    '',
    '&eComo equipar:',
    'Clique num slot e escolha, na lista de baixo, uma modificação que',
    'você já desbloqueou. Clique de novo nela para tirar.',
    'Para desbloquear mais, vá em ÁRVORE (cada uma custa Cromos).',
  ], 'equipamento');
  helpMenu('ajuda_arvore', 'COMO FUNCIONA A ÁRVORE', [
    '&eA árvore serve só para DESBLOQUEAR modificações.',
    'Para usar uma, equipe-a no menu EQUIPAMENTO.',
    '',
    '&eComo desbloquear:',
    '• Comece pelas modificações ao redor do personagem.',
    '• Só dá para desbloquear uma que esteja ligada a outra já sua.',
    '• Cada uma custa Cromos (o preço aparece ao passar o mouse).',
    '',
    '&eTipos:',
    '• Círculo azul = PASSIVA  • Losango laranja = ATIVA (tecla).',
    '• ★ Estrela dourada = SKILL MASTER: a mais forte de cada parte.',
    '',
    'Arraste para mover o mapa e use a roda do mouse para dar zoom.',
  ], 'modificacoes');
  console.log('menus de modificação gerados (' + nodes.length + ' nós)');

  // dados para o Skript
  const L = ['# GERADO por mod-menus/tools/gerar_menus.js a partir de tools/mods_data.js - NÃO EDITE À MÃO.', '', 'on load:'];
  L.push('    delete {modn::*}');
  L.push('    set {modn::ids::*} to ' + nodes.map((n) => '"' + n.id + '"').join(' and '));
  for (const n of nodes) {
    L.push('    set {modn::' + n.id + '::slot} to "' + n.slot + '"');
    L.push('    set {modn::' + n.id + '::name} to "' + n.name + '"');
    L.push('    set {modn::' + n.id + '::cost} to ' + n.cost);
    L.push('    set {modn::' + n.id + '::look} to ' + n.look);
    L.push('    set {modn::' + n.id + '::type} to "' + (n.kind === 'p' ? 'p' : 'a') + '"');
    if (n.act) L.push('    set {modn::' + n.id + '::act} to "' + n.act + '"');
    const nb = new Set(n.parents);
    for (const [a, b] of edges) if (a === n.id) nb.add(b);
    L.push('    set {modn::' + n.id + '::nb::*} to ' + [...nb].map((x) => '"' + x + '"').join(' and '));
    for (const [k, v] of Object.entries(n.fx)) L.push('    set {modn::' + n.id + '::fx::' + k + '} to ' + v);
  }
  fs.writeFileSync(path.join(__dirname, '..', '..', 'plugins', 'Skript', 'scripts', 'modificacoes_dados.sk'), L.join('\n') + '\n');
  const o = {};
  for (const n of nodes) if (n.act) o[n.act] = { slot: n.slot, name: n.name, cd: n.cd, icon: n.id, master: n.kind === 'm' };
  fs.mkdirSync(path.join(__dirname, '..', 'src', 'main', 'resources', 'data', 'minerpmenus'), { recursive: true });
  fs.writeFileSync(path.join(__dirname, '..', 'src', 'main', 'resources', 'data', 'minerpmenus', 'skills.json'), JSON.stringify(o, null, 1));
}

// menu só para testes de aparência (DEV=1 node tools/gerar_menus.js)
if (process.env.DEV) {
  fs.writeFileSync(path.join(OUT, 'teste_skin.json'), JSON.stringify({
    title: 'Teste', width: 320, height: 230, maxScale: 3,
    background: { texture: T('tree_bg.png'), tw: 320, th: 230 },
    elements: [{ type: 'playermodel', x: 30, y: 10, w: 120, h: 210, scale: 95 }, { type: 'playermodel', x: 170, y: 10, w: 120, h: 210, scale: 95 }],
  }) + '\n');
}
