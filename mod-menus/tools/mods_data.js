// Fonte única da árvore de modificações: usada para gerar o menu (JSON) e os dados do Skript.
// Para criar/alterar modificações, edite aqui e rode: node tools/gerar_menus.js
const SLOTS = [
  // id, nome, ângulo (graus, 0 = direita, 90 = baixo)
  ['head', 'CABEÇA', 240],
  ['brain', 'CÉREBRO', 300],
  ['arms', 'BRAÇOS', 0],
  ['legs', 'PERNAS', 60],
  ['torso', 'TORSO', 120],
  ['heart', 'CORAÇÃO', 180],
];

// Posição de cada um dos 15 nós de um ramo: [raio, desvio em graus, pai(s) (índices 1..15; 0 = núcleo), custo em Cromos, nível visual 1..5]
const TEMPLATE = [
  [120, 0, [0], 1, 1],      // 1
  [170, -12, [1], 1, 1],    // 2
  [170, 12, [1], 1, 1],     // 3
  [225, -20, [2], 2, 2],    // 4
  [225, 0, [2, 3], 2, 2],   // 5
  [225, 20, [3], 2, 2],     // 6
  [285, -24, [4], 3, 3],    // 7
  [285, -8, [4, 5], 3, 3],  // 8
  [285, 8, [5, 6], 3, 3],   // 9
  [285, 24, [6], 3, 3],     // 10
  [350, -18, [7, 8], 4, 4], // 11
  [350, 0, [8, 9], 4, 4],   // 12
  [350, 18, [9, 10], 4, 4], // 13
  [420, -9, [11, 12], 6, 5],// 14
  [420, 9, [12, 13], 6, 5], // 15
  [490, 0, [14, 15], 10, 5], // 16 = SKILL MASTER (todas as teias terminam aqui)
];

// Efeitos (valores): nv visão noturna, wb respirar na água, fire resistência a fogo, proj/red/fall redução (0-1),
// hp vida extra (meios corações), regen segundos entre curas de 1 coração, xp/speed/dmg bônus (0-1), haste/jump nível da poção.
const NODES = {
  head: [
    ['Visor noturno', { nv: 1 }],
    ['Lente submarina', { wb: 1 }],
    ['Placa frontal', { proj: 0.08 }],
    ['Visor completo', { nv: 1, wb: 1 }],
    ['Sensor térmico', { fire: 1 }],
    ['Elmo leve', { proj: 0.12 }],
    ['Respirador de latão', { wb: 1, proj: 0.08 }],
    ['Visor de combate', { nv: 1, proj: 0.1 }],
    ['Cúpula térmica', { fire: 1, proj: 0.1 }],
    ['Elmo reforçado', { proj: 0.22 }],
    ['Cabeça de mergulhador', { nv: 1, wb: 1, fire: 1 }],
    ['Cabeça blindada', { proj: 0.3, red: 0.05 }],
    ['Capacete de caldeira', { proj: 0.25, fire: 1, red: 0.05 }],
    ['Crânio de aço fundido', { proj: 0.4, red: 0.1, nv: 1 }],
    ['Cabeça do Autômato', { proj: 0.35, red: 0.1, nv: 1, wb: 1, fire: 1 }],
  ],
  brain: [
    ['Processador básico', { xp: 0.08 }],
    ['Memória expandida', { xp: 0.14 }],
    ['Reflexos', { speed: 0.04 }],
    ['Córtex auxiliar', { xp: 0.2 }],
    ['Cálculo rápido', { xp: 0.12, speed: 0.04 }],
    ['Reflexos aprimorados', { speed: 0.08 }],
    ['Banco de dados', { xp: 0.28 }],
    ['Lógica tática', { xp: 0.16, haste: 1 }],
    ['Sinapses de cobre', { xp: 0.16, speed: 0.06 }],
    ['Instinto de caça', { speed: 0.1, dmg: 0.05 }],
    ['Mente analítica', { xp: 0.38 }],
    ['Processador paralelo', { xp: 0.28, speed: 0.06, haste: 1 }],
    ['Neuro-reflexo', { speed: 0.12, dmg: 0.1 }],
    ['Cérebro mecânico', { xp: 0.5, speed: 0.08 }],
    ['Mente Mestra', { xp: 0.6, speed: 0.1, haste: 1, dmg: 0.08 }],
  ],
  arms: [
    ['Pulso reforçado', { dmg: 0.06 }],
    ['Servo-cotovelo', { dmg: 0.1 }],
    ['Garra de mineração', { haste: 1 }],
    ['Punho hidráulico', { dmg: 0.15 }],
    ['Luvas de ferro', { dmg: 0.08, red: 0.03 }],
    ['Broca portátil', { haste: 1, dmg: 0.06 }],
    ['Pistão de impacto', { dmg: 0.22 }],
    ['Lâmina retrátil', { dmg: 0.18, haste: 1 }],
    ['Engrenagem de força', { dmg: 0.14, red: 0.05 }],
    ['Picareta a vapor', { haste: 2 }],
    ['Braço de guerra', { dmg: 0.3, haste: 1 }],
    ['Manoplas de caldeira', { dmg: 0.24, red: 0.08 }],
    ['Escavadeira', { haste: 2, dmg: 0.15 }],
    ['Braço de pistão', { dmg: 0.42, haste: 2 }],
    ['Punho do Colosso', { dmg: 0.5, haste: 2, red: 0.1 }],
  ],
  legs: [
    ['Molas no tornozelo', { jump: 1 }],
    ['Joelhos de pistão', { speed: 0.06 }],
    ['Amortecedores', { fall: 0.4 }],
    ['Molas reforçadas', { jump: 2 }],
    ['Coxas turbinadas', { speed: 0.1 }],
    ['Botas de borracha', { fall: 0.6 }],
    ['Pernas de salto', { jump: 2, fall: 0.5 }],
    ['Pernas de corrida', { speed: 0.15, fall: 0.3 }],
    ['Trilhos nos pés', { speed: 0.18 }],
    ['Suspensão total', { fall: 1 }],
    ['Pistões duplos', { jump: 3, fall: 0.6 }],
    ['Sprint a vapor', { speed: 0.22, jump: 1 }],
    ['Pernas de aço', { speed: 0.15, fall: 1 }],
    ['Pernas de vapor', { jump: 3, speed: 0.25, fall: 1 }],
    ['Locomotiva', { jump: 3, speed: 0.32, fall: 1, red: 0.05 }],
  ],
  torso: [
    ['Placa peitoral', { red: 0.04 }],
    ['Costelas de aço', { red: 0.07 }],
    ['Reservatório', { hp: 2 }],
    ['Blindagem leve', { red: 0.1, hp: 2 }],
    ['Tanque pequeno', { hp: 4 }],
    ['Gibão de couro e latão', { red: 0.12 }],
    ['Blindagem média', { red: 0.15, hp: 2 }],
    ['Tanque de pressão', { hp: 6 }],
    ['Placas sobrepostas', { red: 0.18 }],
    ['Válvula de alívio', { red: 0.1, hp: 4 }],
    ['Armadura interna', { red: 0.22, hp: 4 }],
    ['Caldeira reserva', { hp: 8 }],
    ['Couraça de ferro', { red: 0.28, hp: 2 }],
    ['Casco de caldeira', { red: 0.3, hp: 8 }],
    ['Torso de Titã', { red: 0.38, hp: 10 }],
  ],
  heart: [
    ['Bomba auxiliar', { regen: 12 }],
    ['Válvula simples', { hp: 2 }],
    ['Fole interno', { regen: 10 }],
    ['Válvula dupla', { regen: 8 }],
    ['Câmara extra', { hp: 4 }],
    ['Pulso estável', { regen: 8, hp: 2 }],
    ['Coração de latão', { regen: 6 }],
    ['Câmara reforçada', { hp: 4, regen: 9 }],
    ['Ritmo acelerado', { regen: 5, hp: 2 }],
    ['Reservatório vital', { hp: 6 }],
    ['Ventrículo de pressão', { hp: 6, regen: 6 }],
    ['Caldeira vital', { hp: 4, regen: 4 }],
    ['Pulso de vapor', { regen: 3, hp: 4 }],
    ['Núcleo de vapor', { hp: 8, regen: 3 }],
    ['Coração Perpétuo', { hp: 10, regen: 2 }],
  ],
};


// Habilidades ATIVAS (tecla da parte do corpo). Posições na teia: 4, 9 e 16 (a 16 é a skill master).
// cd = recarga em segundos; icon = item usado como ícone nos menus.
const ACTS = {
  head: [
    ['sonar', 'Sonar de Vapor', 25, 'echo_shard', 'Pulso que revela todas as criaturas num raio de 24 blocos (8s).'],
    ['visor', 'Visor de Caça', 60, 'spyglass', 'Visão noturna por 30s e destaca monstros próximos.'],
    ['olho', 'Pulso Cegante', 90, 'ender_eye', 'MASTER: onda sônica que cega e atordoa inimigos num raio de 10 blocos.'],
  ],
  brain: [
    ['foco', 'Foco Mecânico', 40, 'clock', 'Velocidade e Pressa por 10s.'],
    ['conhecimento', 'Descarga de Conhecimento', 60, 'experience_bottle', 'Converte sinapses em 40 pontos de XP.'],
    ['overclock', 'Overclock', 120, 'redstone_block', 'MASTER: Força II, Velocidade III e Resistência por 10s.'],
  ],
  torso: [
    ['barreira', 'Barreira de Vapor', 30, 'shield', 'Barreira que absorve 12 de dano por até 12s.'],
    ['propulsor', 'Propulsor a Vapor', 3, 'firework_rocket', 'Gasta 1 carga por segundo de voo. Aperte de novo para pousar.'],
    ['tesla', 'Barreira Tesla', 60, 'lightning_rod', 'MASTER: barreira elétrica que absorve 40 de dano por 20s e eletrocuta quem te ataca.'],
  ],
  heart: [
    ['reanimar', 'Descarga Vital', 45, 'golden_apple', 'Cura 4 corações instantaneamente.'],
    ['pulso', 'Pulso de Vapor', 50, 'glistering_melon_slice', 'Regeneração e absorção por alguns segundos.'],
    ['folego', 'Segundo Fôlego', 300, 'totem_of_undying', 'MASTER (automática): ao receber um golpe fatal, você sobrevive com 60% da vida.'],
  ],
  arms: [
    ['jato', 'Jato de Ar Quente', 8, 'blaze_powder', 'Gasta 1 carga para incendiar e empurrar alvos em um cone.'],
    ['lanca', 'Lança de Vapor', 12, 'crossbow', 'Gasta 1 carga para disparar um raio de vapor em linha reta.'],
    ['onda', 'Onda do Colosso', 30, 'anvil', 'MASTER: esmaga o chão e arremessa todos num raio de 7 blocos.'],
  ],
  legs: [
    ['pistao', 'Salto a Pistão', 6, 'piston', 'Um coice de pistão te lança bem alto (sem dano de queda).'],
    ['arrancada', 'Arrancada', 10, 'feather', 'Disparo para frente com rastro de fumaça.'],
    ['locomotiva', 'Locomotiva', 60, 'minecart', 'MASTER: velocidade absurda por 8s deixando rastro de vapor.'],
  ],
};
const ACT_AT = { 4: 0, 9: 1, 16: 2 };
const ICON_FX = [['dmg', 'iron_sword'], ['haste', 'iron_pickaxe'], ['red', 'iron_chestplate'], ['proj', 'iron_helmet'], ['fall', 'leather_boots'],
  ['hp', 'apple'], ['regen', 'glistering_melon_slice'], ['xp', 'experience_bottle'], ['speed', 'sugar'], ['jump', 'slime_ball'],
  ['nv', 'golden_carrot'], ['wb', 'nautilus_shell'], ['fire', 'magma_cream']];

function describe(fx) {
  const out = [];
  const pct = (v) => Math.round(v * 100) + '%';
  if (fx.dmg) out.push('+' + pct(fx.dmg) + ' de dano');
  if (fx.haste) out.push('Pressa ' + fx.haste);
  if (fx.red) out.push('-' + pct(fx.red) + ' de dano recebido');
  if (fx.proj) out.push('-' + pct(fx.proj) + ' de dano de projéteis');
  if (fx.fall) out.push(fx.fall >= 1 ? 'Sem dano de queda' : '-' + pct(fx.fall) + ' de dano de queda');
  if (fx.hp) out.push('+' + fx.hp / 2 + (fx.hp === 2 ? ' coração' : ' corações'));
  if (fx.regen) out.push('Cura 1 coração a cada ' + fx.regen + 's');
  if (fx.xp) out.push('+' + pct(fx.xp) + ' de XP');
  if (fx.speed) out.push('+' + pct(fx.speed) + ' de velocidade');
  if (fx.jump) out.push('Pulo ' + fx.jump);
  if (fx.nv) out.push('Visão noturna (/visao)');
  if (fx.wb) out.push('Respira debaixo d\'água');
  if (fx.fire) out.push('Resistência a fogo');
  return out.join(', ');
}

const nodes = [];
const byId = {};
for (const [slot, sname, ang] of SLOTS) {
  TEMPLATE.forEach(([r, dev, parents, cost, look], i) => {
    const ai = ACT_AT[i + 1];
    let name, fx = {}, act = null, icon, kind = 'p', desc;
    if (ai !== undefined) {
      const [aid, aname, cd, aicon, adesc] = ACTS[slot][ai];
      name = aname; act = aid; icon = aicon; kind = i + 1 === 16 ? 'm' : 'a'; desc = adesc;
      fx = {};
      var cdv = cd;
    } else {
      [name, fx] = NODES[slot][i];
      icon = (ICON_FX.find(([k]) => fx[k]) || [0, 'iron_nugget'])[1];
      desc = describe(fx);
    }
    const a = ((ang + dev) * Math.PI) / 180;
    const n = {
      id: slot + '_' + (i + 1), slot, slotName: sname, name, fx, cost, look, act, icon, kind, cd: ai !== undefined ? cdv : 0,
      x: Math.round(Math.cos(a) * r), y: Math.round(Math.sin(a) * r),
      parents: parents.map((p) => (p === 0 ? 'hub' : slot + '_' + p)),
      desc,
    };
    nodes.push(n);
    byId[n.id] = n;
  });
}
const edges = [];
for (const n of nodes) for (const p of n.parents) edges.push([p, n.id]);

module.exports = { SLOTS, nodes, byId, edges, ACTS };
