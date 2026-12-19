// Gera os JSONs dos menus padrão em src/main/resources/assets/minerpmenus/menus
// Uso: node tools/gerar_menus.js
// Os menus são só JSON: para criar um novo, copie um destes para o resource pack
// (assets/<qualquer namespace>/menus/<id>.json) e abra com /minerpmenu open <jogador> <id> [dados].
const fs = require('fs');
const path = require('path');
require('./gerar_fundicao');

const OUT = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'minerpmenus', 'menus');
fs.mkdirSync(OUT, { recursive: true });
const T = (n) => 'minerpmenus:textures/gui/' + n;

const GOLD = '#F2D9A6';
const LABEL = '#F3B963';
const text = (x, y, t, o = {}) => ({ type: 'text', x, y, text: t, ...o });
const btn = (x, y, w, label, action, extra = {}) => ({
  type: 'button', x, y, w, h: 18, row:'normal', text: label, action, ...extra,
});

// ---------------------------------------------------------------- perfil = cartão de identidade
const panel = (x, y, w, h, o = {}) => ({type:'panel', metal:'panel', x, y, w, h, ...o});
const row = (x,y,w,h,label,action,kind='normal',extra={}) => ({
  type:'button', x,y,w,h,text:label,row:kind, ...(action ? {action} : {}), ...extra
});
const teal = '#86E6CE';
const center = (x, y, label, scale = 0.8, color = GOLD, attrs = {}) => text(x, y, label, {align:'center',scale,color,...attrs});
const saveMenu = (id,title,elements) => fs.writeFileSync(path.join(OUT,id+'.json'), JSON.stringify({
  title, width:320, height:230, maxScale:2, background:{texture:T('foundry/console.png'),instruments:true,tw:320,th:230},elements
})+'\n');

{
  const m = [center(160, 10, 'LOST FOUNDRY', 1.12), center(160, 23, 'REGISTRO DE CIDADANIA', .65, LABEL),
    panel(12,39,92,140), panel(108,39,200,140), panel(24,48,68,68,{metal:'card'}),
    { type:'face', x:28,y:52,w:60,h:60,text:'{nome}' },
    center(58,123,'{nome}',.8,GOLD,{maxWidth:84}),center(58,140,'NÍVEL {nivel}',.85,teal),
    center(58,157,'Nº {cid}',.75,LABEL),
    text(119,49,'PERSONAGEM',{scale:.72,color:LABEL}),text(119,60,'{rpnome}',{color:'#FFF2D5',maxWidth:179})];
  for(const [x,y,label,key] of [[119,79,'IDADE','idade'],[198,79,'CLASSE','classe'],[119,105,'NA CIDADE DESDE','desde']]) {
    m.push(text(x,y,label,{scale:.7,color:LABEL}),text(x,y+10,'{'+key+'}',{scale:.85,color:teal,maxWidth:x===119?76:105}));
  }
  m.push(text(119,133,'HISTÓRIA',{scale:.7,color:LABEL}),text(119,144,'{historia}',{scale:.75,maxWidth:180,color:GOLD}),
    {type:'image',texture:T('blank.png'),x:116,y:130,w:185,h:33,tooltip:'&6História de {rpnome}\n&f{historia}'});
  const own = {if:'self==1'};
  ['nome','idade','historia'].forEach((key,i)=>m.push(row(13+55*i,185,52,16,['Nome','Idade','História'][i],'command:'+key,'normal',{...own,close:true,tooltip:'&6Editar no chat'})));
  m.push(row(181,185,125,16,'Abrir mochila','command:mochila','selected',{...own,icon:T('icons/mochila.png'),center:true,tooltip:'&6Caldeira compartilhada\n&7Guarde combustível e consulte as próteses.'}),
    text(16,209,'Caldeira  &b{secs} cargas   &8|   &6{cromos} Cromos',{scale:.8,...own}),
    row(239,205,67,15,'Fechar','close'));
  saveMenu('perfil','Lost Foundry • Perfil',m);
}
// ---------------------------------------------------------------- modificações corporais (ver tools/mods_data.js)
// Dois menus: "modificacoes" = ÁRVORE (só serve para DESBLOQUEAR) e "equipamento" = slots tipo inventário (equipar).
{
  const { SLOTS, nodes, byId, edges, ACTS } = require('./mods_data.js');
  const KEYS = Object.fromEntries(SLOTS.map(([k]) => [k, '{key_' + k + '}']));
  const W = { world: true };

  const kindLabel = (n) => (n.kind === 'm' ? '&d★ OBRA-PRIMA (ativa • tecla ' + KEYS[n.slot] + ' • ' + n.cd + 's)' : n.kind === 'a' ? '&6Ativa • tecla ' + KEYS[n.slot] + ' • recarga ' + n.cd + 's' : '&bPassiva');
  const tipOf = (n) => '&e' + n.name + '\\n' + kindLabel(n) + '\\n&7' + n.desc.replace(/^MASTER.*?: /,'');

  // ================= ÁRVORE (só libera) =================
  {
    const m = [];
    const pos = (id) => (id === 'hub' ? [0, 0] : [byId[id].x, byId[id].y]);
    const ln = (p, q, cond, on) => ({ type: 'line', x1: p[0], y1: p[1], x2: q[0], y2: q[1], width: on ? 3 : 1, color: on ? '#45DABA' : '#937248', if: cond, ...W });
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
      const S = n.kind === 'm' ? 30 : n.kind === 'a' ? 26 : 20;
      const geo = { x: n.x - S / 2, y: n.y - S / 2, w: S, h: S, tw: S, th: S };
      const tip = tipOf(n) + '\\n&bCusto: ' + n.cost + ' Cromo' + (n.cost > 1 ? 's' : '');
      const tx = (st) => T('foundry/' + (n.kind==='p'?'node_':'diamond_') + st + '.png');
      m.push({ type: 'image', texture: tx('locked'), ...geo, if: 'n_' + n.id + '==0', tooltip: tip + '\\n&cBloqueada: desbloqueie uma vizinha antes', ...W });
      m.push({ type: 'button', texture: tx('avail'), hover: tx('bright'), ...geo, if: 'n_' + n.id + '==1', action: 'command:modno ' + n.id, tooltip: tip + '\\n&eClique para DESBLOQUEAR', ...W });
      m.push({ type: 'image', texture: tx('owned'), ...geo, if: 'n_' + n.id + '>=2', tooltip: tipOf(n) + '\\n&aDesbloqueada • equipe no Cirurgião', ...W });
      m.push({ type: 'image', texture: T('icons/' + n.id + '.png'), x: n.x - 8, y: n.y - 8, w: 16, h: 16, tw: 16, th: 16, if: 'n_' + n.id + '>=1', ...W });
      if (n.kind === 'm') {
        m.push({ type:'image',texture:T('foundry/master.png'),x:n.x+5,y:n.y-16,w:12,h:12,...W });
      }
    }
    m.push(text(160, 14, 'ÁRVORE DE MODIFICAÇÕES', { align: 'center', scale: 1.05, color: GOLD }));
    m.push(text(16, 186, 'Clique em uma peça para desbloquear.', { scale: 0.8, color: '#BFA77A',if:'confirm==0' }));
    m.push(text(16,186,'Pode gastar todos os Cromos. Continuar?',{scale:.77,color:'#FFB85B',if:'confirm==1'}));
    m.push(text(16, 197, 'Arraste o mapa e use a roda para ampliar.', { scale: 0.7, color: '#DFC298' }));
    m.push(row(191,185,95,17,'Compra automática','set:confirm=1','normal',{
      if:'confirm==0',tooltip:'&6Desbloqueia peças em sequência.\n&7Você confirma antes de gastar.'}));
    m.push(row(191,185,63,17,'Confirmar','command:modauto','action',{
      if:'confirm==1',tooltip:'&6Compra automática\n&fPode gastar todos os seus Cromos.'}));
    m.push(row(257,185,29,17,'Não','set:confirm=0','normal',{if:'confirm==1'}));
    m.push(btn(292, 186, 16, '?', 'menu:ajuda_arvore', { h: 16, tooltip: '&eClique para ver como funciona' }));
    m.push(text(16, 211, '&7Cromos: &b{cromos}', { scale: 0.9 }));
    m.push(row(150, 205, 80, 17, '‹ Cirurgião', 'command:modequip'));
    m.push(row(236, 205, 72, 17, 'Fechar', 'close'));
    fs.writeFileSync(path.join(OUT, 'modificacoes.json'), JSON.stringify({
      title: 'Árvore', width: 320, height: 230, maxScale: 2,
      background: { texture: T('foundry/console.png'),instruments:true, tw: 320, th: 230 },
      pan: { blueprint:true, x: 14, y: 42, w: 292, h: 136, cx: 0, cy: 0, zoom: 0.5, min: 0.3, max: 2, bx: -560, by: -560, bw: 1120, bh: 1120 },
      elements: m,
    }) + '\n');
  }

  // A mochila consulta os mesmos encaixes que o cirurgião edita.
  const code = (slot, active) => 1 + 2 * SLOTS.findIndex(([key]) => key === slot) + Number(active);
  const group = (slot, active) => nodes.filter(n => n.slot === slot && (n.kind !== 'p') === active);
  const order = ['head', 'brain', 'torso', 'heart', 'arms', 'legs'];
  const icon = n => T('icons/' + n.id + '.png');
  const nameOf = slot => SLOTS.find(([key]) => key === slot)[1];
  function implants(m, editing) {
    const state = editing ? 'sel==0' : 'sel==1';
    const show = {if:state};
    const top = editing ? 44 : 63;
    m.push(center(37, top, 'REGIÃO', .71, LABEL, show),
      center(121, top, 'PASSIVA', .8, teal, show),
      center(245, top, 'ATIVA', .8, '#FFBF70', show));
    order.forEach((slot, index) => {
      const y = top + 11 + index * (editing ? 21 : 19);
      const h = editing ? 19 : 18;
      m.push({type:'image',texture:T('foundry/'+slot+'.png'),x:14,y:y+1,w:16,h:16,...show},
        text(31, y+6, nameOf(slot), {scale:.66,color:GOLD,...show}));
      for (const active of [false,true]) {
        const x = active ? 185 : 61, w = 121;
        const action = 'command:modslot ' + code(slot, active);
        const target = editing ? action : null;
        const mine = group(slot,active);
        const empty = editing ? 'eq_'+slot+(active?'a':'p')+'==0' : mine.map(n=>'n_'+n.id+'!=3').join('&&');
        const badge = active ? {keycap:true,badge:'{short_'+slot+'}'} : {};
        m.push(row(x,y,w,h,editing?'+  Instalar':'Vazio',target,'empty',{
          if: state+'&&'+empty, ...badge,
          tooltip:editing?'&6Escolher uma '+(active?'ativa':'passiva')+'\n&7'+nameOf(slot):'&7Encaixe vazio\n&6Visite o Cirurgião para instalar uma peça.'}));
        for (const n of mine) {
          m.push(row(x,y,w,h,n.name,target,'normal',{
            if:state+'&&n_'+n.id+'==3',icon:icon(n), ...badge,
            tooltip:tipOf(n)+(editing?'\n&eClique para trocar ou remover.':'\n&aInstalada')}));
        }
      }
    });
  }

  // ================= CIRURGIÃO =================
  {
    const m = [];
    m.push(center(160,9,'CIRURGIÃO',1.05),center(160,22,'Dr. Engrenagem    •    {cromos} Cromos',.78,teal),
      panel(11,39,298,160,{metal:'panel'}));
    implants(m,true);
    m.push(center(160,186,'Clique no encaixe que deseja alterar.',.82,GOLD,{if:'sel==0'}));
    for (const slot of order) for (const active of [false,true]) {
      const sel = code(slot,active), show = {if:'sel=='+sel};
      m.push(row(15,43,54,17,'‹ Corpo','command:modslot 0','normal',show),
        center(109,48,nameOf(slot),.86,GOLD,show));
      for (const tab of [false,true]) {
        m.push(row(tab?229:152,43,75,17,tab?'Ativa':'Passiva','command:modslot '+code(slot,tab),
          tab===active?'selected':'normal',show));
      }
      group(slot,active).forEach((n,i)=>{
        const x = active ? 16 : 16 + (i%2)*146;
        const y = active ? 68+i*36 : 62+Math.floor(i/2)*18;
        const w = active ? 288 : 142;
        const h = active ? 21 : 17;
        const cond = show.if+'&&n_'+n.id;
        const equip = 'command:modeq '+n.id;
        const common = {icon:icon(n),center:false};
        m.push(row(x,y,w,h,n.name,equip,'normal',{...common,if:cond+'==2',badge:'+',tooltip:tipOf(n)+'\n&eClique para instalar.'}),
          row(x,y,w,h,n.name,equip,'equipped',{...common,if:cond+'==3',badge:'✓',tooltip:tipOf(n)+'\n&aInstalada. Clique para remover.'}),
          row(x,y,w,h,n.name,'command:modtree','locked',{
            center:false,if:cond+'<2',badge:n.cost+' C',focusX:n.x,focusY:n.y,
            tooltip:tipOf(n)+'\n&6Bloqueada • '+n.cost+' Cromo'+(n.cost===1?'':'s')+'\n&eLocalizar na árvore sem gastar Cromos.'}));
        if (active) m.push(text(20,y+24,n.desc.replace(/^MASTER.*?: /,'').replace('coração(ões)','corações'),{scale:.78,maxWidth:278,color:'#CCBBA1',...show}));
      });
    }
    m.push(center(160,189,'&b✓ &fRemover    &6+ &fInstalar    &7Cadeado abre a árvore',.76,GOLD,{if:'sel>0'}),
      row(12,201,57,18,'Skins','command:modskins'),
      row(72,201,81,18,'Mãos e braços','command:modskins oficina'),
      row(156,201,52,18,'Mochila','command:mochila'),
      row(211,201,48,18,'Árvore','command:modtree','action'),
      row(262,201,18,18,'?','menu:ajuda_equipamento'),
      row(283,201,24,18,'×','close','normal',{tooltip:'Fechar'}));
    saveMenu('equipamento','Cirurgião',m);
  }
  const helpMenu = (id, title, lines, back) => {
    const m = [];
    m.push(text(160, 14, title, { align: 'center', scale: 1, color: GOLD }));
    let y = 46;
    for (const l of lines) {
      if (l === '') { y += 5; continue; }
      m.push(text(20, y, l, { scale: 0.8, color: l.startsWith('&e') ? GOLD : '#D9C9A3', lineHeight: 9 }));
      y += 11;
    }
    m.push(btn(110, 190, 100, 'VOLTAR', 'menu:' + back));
    fs.writeFileSync(path.join(OUT, id + '.json'), JSON.stringify({ title, width: 320, height: 230, maxScale: 2, background: { texture: T('foundry/console.png'),instruments:true, tw: 320, th: 230 }, elements: m }) + '\n');
  };
  const styles = ['Original', ...fs.readFileSync(path.join(__dirname,'skins_nomes.txt'),'utf8').trim().split(/\r?\n/)];
  for(const workshop of [false,true]){
    const m = [];
    const title = workshop ? 'OFICINA DE MANOPLAS' : 'ACABAMENTOS';
    m.push(center(160,14,title,1.05),panel(12,39,296,141),panel(99,43,116,132,{metal:'blueprint'}));
    const parts = workshop ? [['arms','BRAÇOS'],['hands','MÃOS']] :
      [['all','CONJUNTO'],['head','ROSTO'],['brain','ELMO'],['torso','TORSO'],['heart','PEITORAL'],['legs','PERNAS']];
    m.push(center(55,48,'REGIÃO',.72,LABEL),center(260,48,'ACABAMENTO',.72,LABEL));
    parts.forEach(([slot,label],r)=>{
      const y = 60 + r * (workshop ? 26 : 19);
      const cond = 'sel=='+r;
      for(const on of [false,true]) m.push(row(18,y,75,workshop?22:16,label,'set:sel='+r,on?'selected':'normal',{
        if:'sel'+(on?'==':'!=')+r}));
      m.push({type:'skinmodel',part:slot,x:102,y:48,w:110,h:121,if:cond});
      styles.forEach((name,i)=>{
        const act = 'command:'+(slot==='all'?'modstyleall ':'modstyle '+slot+' ')+i;
        const tip = i===0 ? 'Restaura a aparência original.' : i>4 ? 'Acabamento misto sobre sua skin.' : 'Revestimento de metal.';
        const b = (selected,condition) => m.push(row(221,59+i*16,81,15,name,act,selected?'equipped':'normal',{
          trial:i,if:condition,swatch:['#EEE2CC','#CA784A','#EABA56','#ACC6DA','#DD4F32','#A98252','#6D8997'][i],badge:selected?'✓':'',
          tooltip:'&6'+name+'  &7•  '+label+'\n&f'+tip+'\n&eClique para salvar.'}));
        if(slot==='all') b(false,cond);
        else {
          b(true,cond+'&&st_'+slot+'=='+i);
          b(false,cond+'&&st_'+slot+'!='+i);
        }
      });
      if(slot==='all') m.push(center(160,185,'Um clique aplica o acabamento a todas as regiões, inclusive mãos e braços.',.7,GOLD,{if:cond}));
      else {
        m.push(center(160,185,'Prévia • equipe a prótese no Cirurgião para exibir o acabamento.',.74,'#FFC37F',{if:cond+'&&lk_'+slot+'==0'}));
        m.push(center(160,185,'Prótese instalada • passe o cursor para testar e clique para salvar.',.74,teal,{if:cond+'&&lk_'+slot+'>0'}));
      }
    });
    if(workshop) m.push(center(55,121,'Encaixe comum',.78,teal),center(55,138,'As mãos usam',.76),center(55,148,'a prótese dos',.76),center(55,158,'braços.',.76));
    m.push(row(15,201,115,18,workshop?'Corpo':'Mãos e braços',workshop?'command:modskins':'command:modskins oficina','action'),
      row(135,201,100,18,'‹ Cirurgião','command:modequip'),row(240,201,65,18,'Fechar','close'));
    saveMenu(workshop?'oficina':'skins',title,m);
  }
  {
    const m = [];
    m.push(center(160,9,'MOCHILA DE MELHORIAS',1.04),center(160,22,'Caldeira    •    {secs} cargas',.82,teal),
      panel(11,39,298,158,{metal:'panel'}));
    for (const tab of [0,1]) {
      const show = {if:'sel=='+tab};
      m.push(row(15,42,143,17,'Combustível','set:sel=0',tab?'normal':'selected',show),
        row(162,42,143,17,'Próteses instaladas','set:sel=1',tab?'selected':'normal',show));
    }
    implants(m,false);
    m.push(center(160,188,'Passe o cursor para ver os efeitos. Troque as peças no Cirurgião.',.72,GOLD,{if:'sel==1'}));
    const shown = {if:'sel==0'};
    const fuels = [
      ['coal','coal','Carvão',1,'Carvão mineral e vegetal.','512'],
      ['lava','lava_bucket','Lava',120,'Devolve o balde ao guardar. Use um balde vazio para retirar.','8'],
      ['blaze','blaze_rod','Bastão de blaze',20,'A caldeira aceita bastões de blaze.','64']
    ];
    fuels.forEach(([k,item,name,rate,note,cap],i)=>{
      const y = 63+i*44;
      const one = k==='lava';
      const tip = '&6'+name+'  &7•  &b'+rate+(rate===1?' carga':' cargas')+' por unidade\n&7'+note;
      m.push(panel(15,y,111,42,{...shown,metal:"card"}),
        {type:'item',item:'minecraft:'+item,x:18,y:y+3,...shown},
        text(37,y+4,name,{scale:.78,color:GOLD,...shown}),
        text(37,y+13,'{'+k+'} / {cap_'+k+'}',{scale:.76,color:teal,...shown}),
        {type:'bar',ticks:true,x:19,y:y+21,w:103,h:4,value:'{'+k+'}',max:'{cap_'+k+'}',color:teal,back:'#414347',...shown},
        {type:'image',texture:T('blank.png'),x:17,y:y+1,w:85,h:20,tooltip:tip,...shown});
      for (const on of [false,true]) {
        m.push(row(105,y+3,17,16,on?'★':'☆',on?null:'command:minerpfuel pref '+k,on?'selected':'normal',{
          if:'sel==0&&pref'+(on?'==':'!=')+i,scale:1,
          tooltip:tip+'\n'+(on?'&aQueima primeiro.':'&eClique para usar este combustível primeiro.')}));
      }
      const dep = 'command:minerpfuel dep '+k+' ';
      const ret = 'command:minerpfuel ret '+k+' ';
      const enough = 'inv_'+k+'>0&&'+k+'<'+cap;
      m.push(row(18,y+27,52,13,'Guardar',dep+(one?1:64),'action',{
        if:'sel==0&&'+enough,right:dep+'1',scale:.78,tooltip:tip+'\n&eGuardar '+(one?'um balde.':'até 64. Botão direito guarda 1.')}),
        row(18,y+27,52,13,'Guardar',null,'disabled',{if:'sel==0&&inv_'+k+'==0&&'+k+'<'+cap,scale:.78,tooltip:tip+'\n&7Sem unidades no inventário.'}),
        row(18,y+27,52,13,'Cheio',null,'disabled',{if:'sel==0&&'+k+'>='+cap,scale:.78,tooltip:tip+'\n&7Compartimento cheio.'}),
        row(72,y+27,51,13,'Retirar',ret+'64','normal',{if:'sel==0&&'+k+'>0',right:ret+'1',scale:.78,tooltip:tip+'\n&eRetirar '+(one?'um balde.':'até 64. Botão direito retira 1.')}),
        row(72,y+27,51,13,'Retirar',null,'disabled',{if:'sel==0&&'+k+'==0',scale:.78,tooltip:tip+'\n&7Compartimento vazio.'}));
    });
    m.push(text(134,68,'SEU INVENTÁRIO',{scale:.8,color:LABEL,...shown}),
      text(302,68,'&6★ &7Queima primeiro',{scale:.7,align:'right',...shown}));
    for (let n=0;n<36;n++) {
      const index=(n+9)%36;
      m.push({type:'fuelitem',index,x:134+(n%9)*19,y:80+Math.floor(n/9)*19+(index<9?3:0),w:18,h:18,
        action:'command:minerpfuel slot '+index+' 64',right:'command:minerpfuel slot '+index+' 1',...shown});
    }
    m.push(center(219,166,'Clique na pilha para guardar.',.82,teal,{if:'sel==0&&inv_total>0'}),
      center(219,166,'Sem combustível no inventário.',.78,GOLD,{if:'sel==0&&inv_total==0'}),
      center(219,180,'Botão direito move uma unidade.',.77,GOLD,shown),
      text(14,206,'1 carga por disparo ou segundo de voo.',{scale:.75,color:GOLD}),
      row(181,201,72,18,'‹ Perfil','command:perfil','normal',{if:'clinic==0&&inventory==0'}),
      row(181,201,72,18,'‹ Inventário','inventory','normal',{if:'inventory==1'}),
      row(181,201,72,18,'‹ Cirurgião','command:modequip','normal',{if:'clinic==1'}),
      row(256,201,51,18,'Fechar','close'));
    saveMenu('tanque','Mochila de melhorias',m);
  }
  helpMenu('ajuda_equipamento', 'NO CIRURGIÃO', [
    '&6Escolha uma região e um encaixe',
    'A passiva funciona sozinha. A ativa usa a tecla indicada.',
    'Clique no nome de uma peça instalada ou em + Instalar.',
    '',
    '&6Escolha uma peça',
    'Clique em uma peça livre para instalar ou substituir a atual.',
    'A peça com ✓ está instalada. Clique nela para remover.',
    'Clique no cadeado para localizar a peça na árvore.',
    'O preço em Cromos só é cobrado ao desbloquear na árvore.',
    '',
    '&6Personalize o acabamento',
    'Use Skins para o corpo e Mãos e braços para as manoplas.',
  ], 'equipamento');
  helpMenu('ajuda_arvore', 'COMO FUNCIONA A ÁRVORE', [
    '&6Pesquisa de próteses',
    'Desbloqueie as peças aqui e instale-as no Cirurgião.',
    '',
    '&6Como desbloquear',
    '• Comece pelas modificações ao redor do personagem.',
    '• Siga as linhas a partir das peças que você já tem.',
    '• Passe o cursor sobre uma peça para ver o preço em Cromos.',
    '',
    '&6Como ler o mapa',
    '• Círculos são passivas. Losangos são habilidades ativas.',
    '• A estrela dourada indica a obra-prima de cada região.',
    '• Ouro indica peças à venda. Verde indica as suas.',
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
    background: { texture: T('foundry/console.png'),instruments:true, tw: 320, th: 230 },
    elements: [{ type: 'playermodel', x: 30, y: 10, w: 120, h: 210, scale: 95 }, { type: 'playermodel', x: 170, y: 10, w: 120, h: 210, scale: 95 }],
  }) + '\n');
}
