// Uso: node tools/testar_menus.js, após gerar menus e texturas.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const base = path.join(__dirname, '../src/main/resources/assets/minerpmenus');
const load = id => JSON.parse(fs.readFileSync(path.join(base, 'menus', id + '.json'), 'utf8'));
const {nodes} = require('./mods_data');
for (const f of fs.readdirSync(path.join(base, 'menus'))) {
  const menu = load(f.slice(0, -5));
  for (const e of [menu.background, ...menu.elements]) {
    for (const key of ['texture','hover','icon']) {
      if (e[key]) assert.ok(fs.existsSync(path.join(base,e[key].split(':')[1])), e[key]);
    }
    if (!e.world && ['button','fuelitem','panel'].includes(e.type)) {
      assert.ok(e.x >= 0 && e.y >= 0 && e.x+e.w <= menu.width && e.y+e.h <= menu.height, f + ' ' + JSON.stringify(e));
    }
    if (e.action?.startsWith('menu:')) load(e.action.slice(5));
  }
}
// As dimensões lógicas e o corte em nove partes dependem da proporção dos PNGs.
const art = path.join(base,'textures/gui/foundry');
for (const [w,h,list] of [
  [140,32,'sign'], [320,230,'console'], [98,44,'panel'], [111,42,'card'], [116,132,'blueprint'],
  [96,18,'normal active action hover muted'], [30,22,'rail'], [14,14,'lock axle'],
  [18,18,'socket accept target'], [22,22,'needle pinion'], [30,30,'wheel'],
  [296,140,'map'], [42,42,'focus'], [16,12,'key'], [160,160,'selector'], [48,48,'lit']
]) {
  for(const id of list.split(' ')){
    const bytes = fs.readFileSync(path.join(art,id+'.png'));
    assert.deepEqual([bytes.readUInt32BE(16),bytes.readUInt32BE(20)],[w*3,h*3],id);
  }
}
const pack = path.join(base, '../../resourcepacks/foundry');
assert.equal(JSON.parse(fs.readFileSync(path.join(pack,'pack.mcmeta'))).pack.pack_format,34);
function texture(id,w,h){
  const bytes = fs.readFileSync(path.join(pack,'assets/minecraft/textures',id+'.png'));
  assert.deepEqual([bytes.readUInt32BE(16),bytes.readUInt32BE(20)],[w,h],id);
}
texture('gui/container/inventory',768,768);
for(const tab of ['inventory','items','item_search']) texture('gui/container/creative_inventory/tab_'+tab,768,768);
for(const row of ['top','bottom']) for(const state of ['selected','unselected']) for(let i=1;i<=7;i++)
  texture('gui/sprites/container/creative_inventory/tab_'+row+'_'+state+'_'+i,78,96);
for(const slot of ['helmet','chestplate','leggings','boots','shield']) texture('item/empty_armor_slot_'+slot,16,16);
const tree = load('modificacoes').elements;
const bag = load('tanque').elements;
assert.deepEqual(bag.filter(e=>e.type==='fuelitem').map(e=>e.index).sort((a,b)=>a-b), Array.from({length:36},(_,i)=>i));
for (const k of ['coal','lava','blaze']) {
  assert.ok(bag.some(e=>e.action==='command:minerpfuel ret '+k+' 64' && e.right.endsWith(' 1')));
}
for (const n of nodes) {
  const node = tree.find(e=>e.action==='command:modno '+n.id);
  assert.ok(node && node.texture.endsWith((n.kind==='p'?'node':'diamond')+'_avail.png'),n.id);
  const jump = load('equipamento').elements.find(e=>e.if?.endsWith('&&n_'+n.id+'<2'));
  assert.ok(jump && jump.action==='command:modtree' && jump.focusX===n.x && jump.focusY===n.y,n.id);
  assert.ok(bag.some(e=>e.if?.endsWith('&&n_'+n.id+'==3') && e.tooltip.includes(n.name)),n.id);
}
for (const slot of ['arms','hands','head','brain','torso','heart','legs']) {
  const menu = load(['hands','arms'].includes(slot)?'oficina':'skins');
  for (let i=0;i<=6;i++) assert.ok(menu.elements.some(e=>e.action==='command:modstyle '+slot+' '+i && e.trial===i));
}
assert.ok(load('perfil').elements.some(e=>e.action==='command:mochila' && e.if==='self==1'));
// Confere os botões realmente visíveis, inclusive estados sem estoque.
function buttons(menu, values) {
  const visible = e => !e.if || e.if.split('&&').every(part => {
    const match = /^(\w+)(==|!=|<=|>=|<|>)(-?\d+)$/.exec(part);
    assert.ok(match,part);
    const [,key,op,raw] = match;
    const a = values[key] ?? 0, b = Number(raw);
    return {'==':a===b,'!=':a!==b,'>=':a>=b,'<=':a<=b,'<':a<b,'>':a>b}[op];
  });
  const active = menu.filter(e=>['button','fuelitem'].includes(e.type) && visible(e));
  for(const [i,a] of active.entries()) for (const b of active.slice(i+1)) {
    assert.ok(a.x+a.w<=b.x || b.x+b.w<=a.x || a.y+a.h<=b.y || b.y+b.h<=a.y,
      'Sobreposição de '+a.text+' e '+b.text);
  }
  return active;
}
const clinic = load('equipamento').elements;
const full = {};
for (const n of nodes) {
  const equipped = n.id.endsWith('_2') || n.id.endsWith('_9');
  full['n_'+n.id] = equipped ? 3 : 2;
  if (equipped) full['eq_'+n.slot+(n.kind==='p'?'p':'a')] = 1;
}
for (const state of [{},full]) {
  for(let sel=0;sel<=12;sel++) {
    const visible = buttons(clinic,{...state,sel});
    if(sel===0) assert.equal(visible.filter(e=>e.action?.startsWith('command:modslot ')).length,12);
    else assert.equal(visible.filter(e=>e.focusX!==undefined || e.action?.startsWith('command:modeq ')).length,sel%2?13:3);
  }
  buttons(bag,{...state,sel:1});
}
for(const amount of [0,1,512]) {
  const visible=buttons(bag,{coal:amount,inv_coal:amount,inv_total:amount});
  assert.equal(visible.some(e=>e.action==='command:minerpfuel dep coal 64'),amount===1);
  assert.equal(visible.some(e=>e.action==='command:minerpfuel ret coal 64'),amount>0);
}
console.log('Menus, atalhos, encaixes, estilos e ' + nodes.length + ' melhorias verificados.');
