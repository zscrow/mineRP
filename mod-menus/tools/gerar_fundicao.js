// Arte original do Lost Foundry. Três pixels de textura por unidade da interface.
// Paletas curtas, planos de luz discretos e contornos sem antialiasing.
const {encode} = require('./png');
const fs = require('fs'), path = require('path');
const out = path.join(__dirname,'../src/main/resources/assets/minerpmenus/textures/gui/foundry');
fs.mkdirSync(out,{recursive:true});
let img, seed=101;
const rnd = n => ((seed=Math.imul(seed,1664525)+1013904223>>>0) / 4294967296*n)|0;
function canvas(w,h){img={w,h,d:new Uint8Array(w*h*4)};}
const save = name => fs.writeFileSync(path.join(out,name+'.png'),encode(img));
const palette = s=>s.split(' ').map(c=>parseInt(c,16));
const brass=palette('100f13 3e211b 783d22 a86531 d89344 f5be63 ffe195 fff5c5');
const bronze=palette('110f14 311c1c 563026 86412a b5572d e78449 ffa364 ffdb99');
const steel=palette('0a0d14 11171e 1b242b 273237 3d494a 586266 86928a cad1b6');
const glass=palette('07151d 0e3337 155453 17817b 23aa90 48e6be a6ffe3 f4fff2');
const ink=steel[0], tau=2*Math.PI, clamp=(v,n=255)=>Math.min(n,Math.max(0,v));
const shade=(c,k)=>clamp((c>>16)+k)<<16|clamp((c>>8&255)+k)<<8|clamp((c&255)+k);
function px(x,y,c){
  x=Math.round(x); y=Math.round(y);
  if(x<0||y<0||x>=img.w||y>=img.h)return;
  let i=(y*img.w+x)*4;
  img.d[i]=c>>16; img.d[i+1]=c>>8; img.d[i+2]=c; img.d[i+3]=255;
}
function rect(x,y,w,h,c){for(let j=0;j<h;j++)for(let i=0;i<w;i++)px(x+i,y+j,c);}
function line(x,y,u,v,c){
  const n=Math.max(1,Math.ceil(Math.max(Math.abs(x-u),Math.abs(y-v))));
  for(let i=0;i<=n;i++)px(x+(u-x)*i/n,y+(v-y)*i/n,c);
}
function disk(x,y,r,c,inner=0){
  for(let j=-r;j<=r;j++)for(let i=-r;i<=r;i++){
    let d=i*i+j*j;
    if(d<=r*r&&d>=inner*inner)px(x+i,y+j,c);
  }
}
// Aros torneados com luz na metade superior.
function rim(x,y,r,p=brass){
  for(let j=-r;j<=r;j++)for(let i=-r;i<=r;i++){
    const d=r-Math.hypot(i,j);
    if(d<0||d>=5) continue;
    const l=Math.round(-(i+j*2)/r);
    px(x+i,y+j,p[clamp([0,4+l,5+l,3+l,1][d|0],7)]);
  }
}
function lamp(x,y,r=6,p=glass){
  disk(x,y,r+2,ink); disk(x,y,r+1,brass[3]);disk(x,y,r,p[1]);
  disk(x,y,r-1,p[4]); disk(x,y-1,r-2,p[5]);disk(x-1,y-2,1,p[7]);
}
function bolt(x,y,r=4,p=brass){
  disk(x,y+1,r+1,ink);disk(x,y,r,p[1]);disk(x,y-1,r-1,p[5]);disk(x,y,r-1,p[3]);
  line(x-r+2,y+1,x+r-2,y-1,p[0]);px(x-1,y-r+1,p[7]);
}
// Plaques chanfreinées. Éviter de déformer les coins lors du redimensionnement.
function plate(x,y,w,h,cut,base,p=brass,depth=5){
  const li=[0,5,4,2,0,3,2],lo=[0,2,3,1,0,1,1];
  for(let j=0;j<h;j++){
    const gr=rnd(4)-2;
    for(let i=0;i<w;i++){
      const dx=Math.min(i,w-1-i),dy=Math.min(j,h-1-j);
      const d=Math.floor(Math.min(dx,dy,(dx+dy-cut)*.71));
      if(d<0)continue;
      let bright=(dx<dy?i<w/2:j<h/2);
      const k=(bright?li:lo)[d];
      const streak=(i+j*2)%169;
      const lux=gr+rnd(5)-2+Math.floor(6-12*j/h)+(j<h*.45?3:0);
      px(x+i,y+j,d<depth?p[clamp(k+(d>0&&k>1&&streak<12?1:0),7)]:shade(base,lux));
    }
  }
}
function pipe(x,y,w,h,p,vertical=true){
  const n=vertical?w:h;
  const shape=[0,1,3,4,6,7,5,5,4,4,3,3,2,1,2,0];
  for(let i=0;i<n;i++){
    const c=p[shape[Math.floor(i*16/n)]];
    if(vertical)rect(x+i,y,1,h,c);else rect(x,y+i,w,1,c);
  }
}
function cog(x,y,r,n,p){
  // Ombre portée sous les dents, puis face taillée avec six rayons.
  for(const pass of [3,1,0]){
    for(let j=-r;j<=r;j++)for(let i=-r;i<=r;i++){
      const d=Math.hypot(i,j),a=Math.atan2(j,i);
      const edge=Math.cos(n*a)>.14?r:r*.83;
      if(d>edge || d>r*.32&&d<r*.63&&Math.abs(d*Math.sin(3*a))>r*.092)continue;
      const l=Math.round((-i-1.7*j)/r);
      const k=edge-d<1.5?5+l:d<r*.68?3+l:4+l;
      px(x+i,y+j+pass,pass===3?ink:pass===1?p[1]:p[clamp(k,7)]);
    }
  }
  rim(x,y,Math.round(r*.79),p);
  for(let i=0;i<6;i++)bolt(x+.71*r*Math.cos(i*tau/6),y+.71*r*Math.sin(i*tau/6),2,p);
  const hub=Math.round(r*.36);
  disk(x,y,hub,ink);rim(x,y,hub,p);lamp(x,y,Math.max(3,hub-6));
}
function dial(x,y){
  disk(x,y+2,45,ink); rim(x,y,45,bronze); rim(x,y,40);disk(x,y,35,brass[2]);
  disk(x,y,33,0xc48d55);disk(x,y+1,31,0xf5ce82);disk(x,y+3,28,0xffdf94);
  for(let i=0;i<=32;i++){
    const a=(.395+i*.71/32)*tau;
    const tick=(r,s,c)=>line(x+r*Math.cos(a),y+r*Math.sin(a),x+s*Math.cos(a),y+s*Math.sin(a),c);
    tick(30,i%4===0?21:26,0x42201a);
    if(i%4===0)tick(28,20,0x652615);
  }
  for(let i=0;i<300;i++){
    const a=(.395+i*.71/300)*tau;
    for(let r=16;r<=18;r++)px(x+r*Math.cos(a),y+r*Math.sin(a),i<56?0xca4020:i<232?0x935627:0x218278);
  }
  for(let i=-1;i<=1;i++)bolt(x+17*i,y+16,3,bronze);
  for(let i=0;i<8;i++)bolt(x+42*Math.cos(i*tau/8),y+42*Math.sin(i*tau/8),2);
}
function skyline(x){
  const sky=palette('1c2130 332737 49293a 692f33 9d4230 cf5a2e e27535 ffa442 e37832');
  for(let i=0;i<220;i++)for(let j=0;j<86;j++)px(x+i,14+j,sky[clamp(Math.floor((j+rnd(4))/10),8)]);
  for(let i=0;i<42;i++)rect(x+rnd(176),17+rnd(43),rnd(38)+4,1+rnd(3),0x623039);
  disk(x+117,54,17,0xffc358);disk(x+117,54,14,0xffde78);
  for(const c of [0x883b30,0x522a29,0x271e25]){
    for(let i=0;i<211;){
      const w=6+rnd(14),h=6+rnd(21)+(c===0x883b30?18:c===0x522a29?8:0);
      rect(x+i,99-h,w,h,c);
      for(let dx=2;dx<w-2;dx+=4)for(let j=3;j<h-2;j+=6)
        if(rnd(4)===0)rect(x+i+dx,99-h+j,2,3,brass[4+rnd(3)]);
      i+=w+1;
    }
  }
  for (const [i,h] of [[126,42],[137,35],[165,58],[182,50],[194,38]]){
    const u=x+i,v=99-h;
    for(let j=0;j<11;j++)disk(u+j*3,v-4-j*2,2+rnd(3),0x47303a);
    rect(u-3,v,7,h,0x271a20);rect(u-4,v,9,3,ink);rect(u-3,v+4,1,h-5,bronze[4]);
    for(let k=9;k<h;k+=10)rect(u-3,v+k,7,2,0x52262a);
  }
  for(let i=0;i<8;i++){
    const u=x+88+i*14;
    line(u,75,u+14,85,ink);line(u+14,75,u,85,ink);rect(u,75,2,11,ink);
  }
  rect(x+88,74,114,2,ink);rect(x+88,85,114,2,ink);
}

// Boîtier, verrières latérales et double frise de la fonderie.
canvas(960,690);
plate(0,0,960,690,17,0x24252a,brass,7);
plate(21,24,918,647,10,0x181c22,bronze,6);
plate(30,113,900,491,7,0x11161c,steel,4);
skyline(14);
for (let j=0;j<86;j++)for(let i=0;i<220;i++){
  const a=((14+j)*960+14+i)*4;
  px(945-i,14+j,(img.d[a]<<16)|(img.d[a+1]<<8)|img.d[a+2]);
}
for(const y of [5,99,670]){
  pipe(14,y,932,13,bronze,false);
  for(const x of [55,194,310,630,750,890])pipe(x,y-2,12,17,brass,false);
}
for(const x of [4,930]){
  pipe(x+3,18,20,650,bronze);
  for(const y of [148,440]){
    pipe(x+3,y,20,109,glass);
    for(let i=0;i<13;i++)rect(x+16,y+7+i*8,i%4?5:9,2,0x135259);
    for(let i=0;i<7;i++)disk(x+9+rnd(7),y+3+rnd(95),1+rnd(2),glass[6]);
    pipe(x,y-10,26,14,brass);pipe(x,y+105,26,14,brass);
  }
  for(const y of [91,307,359,596]){
    pipe(x,y,26,21,brass);rect(x,y+3,26,2,brass[2]);rect(x,y+16,26,2,brass[2]);bolt(x+13,y+10);
  }
  plate(x,330,26,25,6,0x38231e,bronze,4);lamp(x+13,342,7,brass);
  for(const y of [4,647]){
    const u=x===4?4:917;
    plate(u,y,39,39,9,0x6e3927,brass);rim(u+19,y+19,13,bronze);bolt(u+19,y+19,8);
  }
}
disk(899,58,44,ink);
dial(73,58);

for(const y of [14,91]){
  for(const x of [207,709])pipe(x,y,44,9,brass,false);
}
plate(209,8,542,102,24,0x533124,bronze,6);
plate(216,14,528,90,20,0x19272c,brass,5);
for(const side of [1,-1]){
  const X=v=>side===1?v:959-v;
  for(const v of [28,88])bolt(X(237),v);
  for(let i=-2;i<=2;i++){
    const u=238+Math.abs(i)*4,v=58+i*6,w=27-Math.abs(i)*7;
    line(X(u),v,X(u+w),v,brass[5]);line(X(u),v+1,X(u+w),v+1,brass[3]);
  }
  disk(X(232),58,14,ink);rim(X(232),58,14);lamp(X(232),58,7);
}
for(const y of [10,104]){
  for(let i=0;i<11;i++){
    const x=480+i*10-50;
    disk(x,y,Math.floor(6-Math.abs(5-i)*.75),brass[1]);
    disk(x,y,Math.floor(4-Math.abs(5-i)*.75),brass[5]);
  }
  lamp(480,y,6);
}
save('console');
canvas(90,90);cog(45,45,41,16,brass);save('wheel');
canvas(66,66);cog(33,33,29,12,bronze);save('pinion');
canvas(42,42);cog(21,21,17,8,brass);save('axle');
canvas(66,66);
for(let i=-3;i<=3;i++)line(33+i,42,33,5,Math.abs(i)===3?0x51201b:0xda3920);
disk(33,33,8,ink);bolt(33,33,6,bronze);save('needle');

// Bancada e painéis internos.
canvas(348,396);
plate(0,0,348,396,10,0x102329,brass);
for(let i=14;i<337;i+=16)rect(i,8,1,380,0x1b3539);
for(let i=6;i<390;i+=16)rect(7,i,333,1,0x1b3539);
for(const r of [100,122,124,143,157])disk(174,198,r,0x25494b,r-1);
for(let i=0;i<120;i++){
  const a=tau*i/120;
  for(let r=i%5===0?130:137;r<143;r++)px(174+r*Math.cos(a),198+r*Math.sin(a),i%5===0?0x468070:0x335958);
}
for(const u of [16,331])for(const v of [16,379]){
  const dx=u<100?1:-1,dy=v<100?1:-1;
  line(u,v,u+dx*28,v,brass[4]);line(u,v,u,v+dy*28,brass[4]);bolt(u,v);
}
save('blueprint');
for(const [name,w,h,c,p] of [
  ['panel',294,132,0x151a20,steel],['card',333,126,0x252328,bronze],
  ['socket',54,54,0x10141b,steel],['accept',54,54,0x12403e,brass],['target',54,54,0x236463,glass],
  ['normal',288,54,0x343033,brass],['active',288,54,0x174844,glass],
  ['action',288,54,0x70371e,brass],['muted',288,54,0x1a191c,steel],
  ['hover',288,54,0x84522a,brass],['rail',90,66,0x18191e,brass]
]){
  canvas(w,h);
  const slot=w===54,row=h===54&&!slot;
  plate(0,0,w,h,slot?4:7,c,p,slot?4:5);
  if(row){
    for(const x of [7,w-11]){
      rect(x,10,4,34,p[1]);rect(x+1,11,2,32,p[name==='active'||name==='hover'?6:3]);
      rect(x,23,4,8,p[1]);rect(x+1,25,2,4,p[5]);
    }
    if(name==='hover'||name==='active'||name==='action')rect(12,5,w-24,2,p[5]);
  }
  if(name==='rail'||name==='panel'||name==='card'){
    for(const x of [8,w-9])for(const y of [8,h-9])bolt(x,y,3,p);
  }
  save(name);
}
canvas(42,42);
rim(21,16,12);rect(15,15,13,10,0x1c191b);
plate(5,15,33,24,4,0xa9723d,brass,4);disk(21,24,4,ink);rect(19,24,5,9,ink);
save('lock');

// Pictogramas da bancada. Cada letra corresponde a uma liga ou lente.
const swatch={k:ink,b:bronze[2],c:bronze[4],o:bronze[5],g:brass[5],w:brass[7],
  s:steel[4],t:steel[6],h:steel[7],d:glass[2],m:glass[5],a:glass[7],r:0xe44b36,p:0xff9370};
const symbols={
  head:[
    '.....kkkkkk.....','...kkwggggckk...','..kwggooooccbk..','..kgoossssocbk..',
    '.kkccckkkkccckk.','kggkkggooggkkgok','kckamdkookamdkck','kckmmgkcckmmgkck',
    '.kgkkksggskkkck.','.kcksksttskskbk.','..kkgkksskkgkk..','...kckgkgkgck...',
    '....kkgkgkgk....','.....kccccck....','......kkkkk.....'],
  brain:[
    '......kkkk......','...kkkgkkgkkk...','..kwgogkkgoogk..','.kgockckkckcogk.',
    '.kckggskksggkck.','kggcockggkocoggk','kogkkkammdkkkgck','kckgskmmmdksgkck',
    '.kggokkddkkoggk.','.kcksgckkcgsckk.','..kocckkkkccok..','...kkkthhskkk...',
    '.....ksttsk.....','......kssk......','.......kk.......'],
  torso:[
    '.kkkk......kkkk.','kwgggkkkkkkgggok','kgoocktssskccock','kcccgokhhkogccck',
    '.kkkggohhogckkk.','...kockkkkcok...','...kgkammdkgk...','...kgkmmmdkgk...',
    '...kockddkcok...','...kgtkkkkgtk...','...kckggggkck...','...kgtssssgtk...',
    '....ksggggsk....','....kggccggk....','.....kkkkkk.....'],
  heart:[
    '....kk..kk......','...kgtkkgtk.kk..','...kgtkkctkktgk.','..kkocgggocgtkk.',
    '.kpppkoookppprk.','kppwprkkkrprrrbk','kppprrbgcbrrrrbk','kprrrkammdbrrrbk',
    '.krrrkmmdkrrrbk.','.krrrbkgcbrrrbk.','..krrrkkkrrrbk..','...krrkrkrrbk...',
    '....kbkrkrbk....','.....kkbkkk.....','.......kk.......'],
  arms:[
    '..........kkkk..','.........kwggck.','........kwgoock.','.......ktgoccbk.',
    '......kssgocck..','.....kgcskkkk...','....kgggdk......','...kwokmdk......',
    '..kwgockk.......','.kggoock........','kgookck.........','kcktkk..........',
    'kckkkgk.........','.kkgck..........','...kk...........'],
  legs:[
    '...kkkk..kkkk...','..kwggckkwgock..','..kgoockkgocck..','..kcccbkkcccbk..',
    '...ktgk..ktgk...','...ksgk..ksgk...','..kkggk..kggkk..','..kmmck..kcmmk..',
    '..kccck..kccck..','..ktgsk..ksgtk..','..ktgsk..ksgtk..','.kkggck..kcggkk.',
    'kwggoockkcooggok','kcccccskksccccck','kkkkkkkkkkkkkkkk']
};
for (const [name,rows] of Object.entries(symbols)){
  canvas(16,16);
  rows.forEach((r,y)=>[...r].forEach((ch,x)=>{if(ch!=='.')px(x,y,swatch[ch]);}));
  save(name);
}

// Mapa de pesquisa. A grade fica fixa na mesa enquanto os encaixes se movem.
canvas(888,420);
plate(0,0,888,420,10,0x101d24,brass);
for(let i=12;i<885;i+=24)rect(i,8,1,404,0x1e3036);
for(let i=18;i<415;i+=24)rect(8,i,872,1,0x1e3036);
for(let i=12;i<885;i+=96)for(let v=18;v<415;v+=96){
  rect(i-2,v,5,1,0x3b4c46);rect(i,v-2,1,5,0x3b4c46);
}
for(const x of [14,873])for(const y of [14,405])bolt(x,y,5);
save('map');
canvas(126,126);
for(let i=0;i<360;i++){
  const a=tau*i/360;
  const r=i%90<9||i%90>81?21:0;
  if(i%90>33&&i%90<57)continue;
  for(let j=0;j<6;j++)px(63+Math.cos(a)*(49+j),63+Math.sin(a)*(49+j),brass[[0,4,6,6,4,0][j]]);
  if(r)for(let j=0;j<9-Math.min(i%90,90-i%90);j++)px(63+Math.cos(a)*(60-j),63+Math.sin(a)*(60-j),glass[6]);
}
save('focus');
for(const [name,p] of [['locked',steel],['avail',brass],['owned',glass],['bright',brass]]){
  canvas(60,60);
  disk(30,30,29,ink);rim(30,30,28,p);rim(30,30,23,p);
  if(name==='locked'){
    rim(30,26,10,steel);plate(17,25,27,19,3,0x6a6860,steel,3);disk(30,32,3,ink);rect(29,33,3,6,ink);
  }
  for(let k=0;k<8;k++){
    const a=k*tau/8;
    const x=30+24*Math.cos(a),y=30+24*Math.sin(a);
    if(name==='bright')lamp(x,y,3);else disk(x,y,2,p[6]);
  }
  save('node_'+name);
  // O losango distingue as ativas mesmo sem cor.
  canvas(78,78);
  for(let y=0;y<78;y++)for(let x=0;x<78;x++){
    const d=38-Math.abs(x-39)-Math.abs(y-39);
    if(d>=0)px(x,y,d<9?p[[0,1,5,6,5,4,3,2,1][d]]:ink);
  }
  for(let i=0;i<4;i++){
    const a=i*tau/4,x=39+Math.cos(a)*29,y=39+Math.sin(a)*29;
    if(name==='bright')lamp(x,y,4);else bolt(x,y,4,p);
  }
  if(name==='locked'){
    rim(39,35,10,steel);plate(26,34,27,19,3,0x6a6860,steel,3);disk(39,41,3,ink);rect(38,42,3,6,ink);
  }
  save('diamond_'+name);
}
canvas(42,42);
for(let y=0;y<42;y++)for(let x=0;x<42;x++){
  const a=Math.atan2(x-21,21-y);
  const d=14+6*Math.cos(a*5)-Math.hypot(x-21,y-21);
  if(d>=0)px(x,y,d<2?ink:d<4?brass[3]:y<20?brass[7]:brass[5]);
}
save('master');
canvas(48,36);plate(0,0,48,36,5,0x1e1a1b,bronze,4);save('key');

// Disco seletor com anel graduado e seis encaixes de porcelana.
canvas(480,480);
disk(240,240,237,ink);
disk(240,240,227,0x202127);
for(const r of [235,230,219,212,112,104,83,77])rim(240,240,r,r===219||r===104?bronze:brass);
for(let i=0;i<180;i++){
  const a=tau*i/180;
  const stroke=(r,s,c)=>line(240+r*Math.cos(a),240+r*Math.sin(a),240+s*Math.cos(a),240+s*Math.sin(a),c);
  stroke(206,i%5?202:197,brass[i%5?3:5]);
  if(i%30===0){
    stroke(113,207,brass[4]);bolt(240+160*Math.cos(a),240+160*Math.sin(a),7);
    lamp(240+222*Math.cos(a),240+222*Math.sin(a),8);
  }
  if(i%30===15){
    const x=Math.round(240+150*Math.cos(a)),y=Math.round(240+150*Math.sin(a));
    disk(x,y,40,ink);rim(x,y,40,bronze);rim(x,y,35,brass);
  }
}
disk(240,240,71,0x0e2124);
save('selector');

canvas(144,144);
disk(72,72,48,ink);
rim(72,72,48,glass);rim(72,72,43,brass);
for(let i=0;i<8;i++){
  const a=i*tau/8;
  lamp(72+44*Math.cos(a),72+44*Math.sin(a),4);
}
save('lit');

// Placa dos personagens, com dois mancais para os pinhões animados.
canvas(420,96);
pipe(24,15,372,12,bronze,false);pipe(24,69,372,12,bronze,false);
plate(25,0,370,96,19,0x502921,bronze,6);
plate(34,5,352,86,15,0x142328,brass,6);
for(const x of [32,387]){
  disk(x,48,32,ink);rim(x,48,31);rim(x,48,26,bronze);
  for(const y of [15,80])bolt(x<100?55:364,y,4);
  const u=x<100?65:346;
  pipe(u,22,9,52,glass);
  for(const y of [18,69])pipe(u-2,y,13,9,brass);
  lamp(u+4,48,5);
}
for(const y of [5,90]) {
  for(let i=-5;i<=5;i++)disk(210+i*8,y,5-Math.floor(Math.abs(i)/2),brass[4]);
  lamp(210,y,4);
}
save('sign');

// Pacote embutido para sobrepor somente as telas do jogador.
const packRoot=path.join(__dirname,'../src/main/resources/resourcepacks/foundry');
fs.mkdirSync(packRoot,{recursive:true});
fs.writeFileSync(path.join(packRoot,'pack.mcmeta'),JSON.stringify({pack:{pack_format:34,description:'Lost Foundry • Inventário e equipamento'}}));
function asset(file,meta){
  const dest=path.join(packRoot,'assets/minecraft/textures',file+'.png');
  fs.mkdirSync(path.dirname(dest),{recursive:true});
  fs.writeFileSync(dest,encode(img));
  if(meta)fs.writeFileSync(dest+'.mcmeta',JSON.stringify(meta));
}
const sprite=(id,meta)=>asset('gui/sprites/'+id,meta);
const creative='container/creative_inventory/';
function socket(u,v,p=steel){
  const x=3*(u-1),y=3*(v-1);
  plate(x,y,54,54,4,p===steel?0x121b21:0x221d1c,p,4);
  rect(x+4,y+4,46,2,ink);rect(x+4,y+6,2,44,ink);
}
function casing(w,h){
  canvas(768,768);
  plate(0,0,w,h,12,0x20252b,brass,6);
  for(const x of [5,w-16]){
    pipe(x,9,11,h-18,bronze);
    pipe(x,Math.round(h*.45),11,75,glass);
    for(const y of [Math.round(h*.45)-4,Math.round(h*.45)+73])
      pipe(x-2,y,15,8,brass);
    for(const y of [10,h-11])bolt(x+5,y,7);
  }
}
function grid(y,n,bar){
  for(let i=0;i<9;i++){
    for(let j=0;j<n;j++)socket(9+i*18,y+18*j);
    socket(9+i*18,bar,brass);
  }
}
function booth(x,y,w,h){
  plate(x,y,w,h,8,0x102329,bronze,5);
  for(let i=10;i<w-6;i+=14)rect(x+i,y+6,1,h-12,0x1e383a);
  for(let i=10;i<h-6;i+=14)rect(x+6,y+i,w-12,1,0x1e383a);
  const u=x+Math.floor(w/2),v=y+Math.floor(h/2),r=Math.floor(Math.min(w,h)/2)-9;
  for(const d of [r,r-4,r-19])disk(u,v,d,0x325956,d-1);
  for(let i=0;i<60;i++)for(let j=r-5;j>r-(i%5===0?16:10);j--)
    px(u+j*Math.cos(tau*i/60),v+j*Math.sin(tau*i/60),0x427671);
  for(const a of [x+8,x+w-9])for(const b of [y+8,y+h-9])bolt(a,b,3);
}
function meter(x,y){
  dial(x,y);
  for(let i=-2;i<=2;i++)line(x+i,y+2,x+18,y-16,0xac3220);
  bolt(x,y,5,bronze);
}
function valve(x,y){
  disk(x,y,28,ink);rim(x,y,27,bronze);cog(x,y,22,10,brass);
}
// Sobrevivência. O Minecraft lê a região 176 x 166 de uma folha lógica de 256.
casing(528,498);
booth(76,17,149,221);
for(let i=0;i<4;i++)socket(8,8+i*18,brass);
socket(77,62,brass);
pipe(244,20,17,159,bronze);pipe(246,39,13,91,glass);
for(const y of [32,126,166])pipe(241,y,23,9,brass);
plate(285,11,219,36,6,0x243337,brass,4);
for(const x of [98,116])for(const y of [18,36])socket(x,y);
socket(154,28,brass);
for(let i=-2;i<=2;i++){
  line(405,105+i,447,105+i,brass[5]);
  line(435,93+i,447,105+i,brass[5]);line(435,117+i,447,105+i,brass[5]);
}
pipe(288,165,209,10,bronze,false);
pipe(288,224,209,10,bronze,false);
valve(459,198);cog(411,204,19,9,bronze);
pipe(22,411,484,11,bronze,false);
for(let i=0;i<9;i++){
  for(let j=0;j<3;j++)socket(8+i*18,84+j*18);
  socket(8+i*18,142,brass);
}
asset('gui/container/inventory');
// Inventário do criativo. Lixeira no último encaixe, livre de decorações.
casing(585,408);
pipe(22,150,541,9,bronze,false);
booth(218,12,101,139);
for(const x of [54,108])for(const y of [6,33])socket(x,y,brass);
socket(35,20,brass);
pipe(19,79,78,13,bronze,false);valve(57,84);
for(const x of [164,326])pipe(x,76,43,11,glass,false);
pipe(378,60,181,18,bronze,false);pipe(378,102,181,13,glass,false);
meter(443,83);valve(527,96);cog(500,56,20,10,bronze);
grid(54,3,112);socket(173,112,bronze);
for(let i=-2;i<=2;i++){
  line(529,347+i,556,374+i,0xe57549);line(529,374+i,556,347+i,0xe57549);
}
pipe(535,168,14,154,glass);
for(const y of [162,310])pipe(532,y,20,14,brass);
asset('gui/'+creative+'tab_inventory');
for(const search of [false,true]){
  casing(585,408);
  plate(19,10,search?220:488,38,7,0x263337,bronze,4);
  if(search)plate(239,10,258,38,6,0x0b191d,brass,4);
  pipe(529,55,30,308,bronze);pipe(536,60,16,262,glass);valve(542,360);
  grid(18,5,112);
  asset('gui/'+creative+(search?'tab_item_search':'tab_items'));
}
for(const side of ['top','bottom'])for(const on of [true,false]){
  canvas(78,96);
  const y=side==='top'?0:4;
  plate(0,y,78,92,10,on?0x184340:0x27282c,on?glass:brass,6);
  const b=side==='top'?11:84;
  for(const x of [10,67])bolt(x,b,4);
  pipe(20,b-3,38,7,on?glass:bronze,false);
  for(let i=1;i<=7;i++)sprite(creative+'tab_'+side+'_'+(on?'selected_':'unselected_')+i,{});
}
for(const on of [true,false]){
  canvas(36,45);plate(0,0,36,45,6,0x16191d,on?brass:steel);
  for(let i=0;i<3;i++)pipe(7,10+9*i,22,7,on?brass:steel,false);
  sprite(creative+(on?'scroller':'scroller_disabled'));
  canvas(60,54);plate(0,0,60,54,6,0x282427,on?glass:brass);
  for(const x of [9,30]){
    plate(x,9,21,36,3,0xeab96e,bronze,3);
    for(let v=17;v<39;v+=6)rect(x+5,v,11,2,brass[2]);
  }
  sprite('recipe_book/button'+(on?'_highlighted':''));
}
for(const width of [32,120]){
  canvas(width*3,96);plate(0,0,img.w,96,9,0x18252b,brass);
  plate(9,9,width===32?78:67,78,7,0x10181e,bronze);
  if(width>32){
    for(const y of [10,85])bolt(349,y);
    pipe(342,24,10,48,glass);
  }
  sprite('container/inventory/effect_background_'+(width===32?'small':'large'),{gui:{scaling:{type:'nine_slice',width,height:32,border:6}}});
}

// Silhuetas só nos encaixes vazios. O jogo as remove quando a peça é equipada.
const armor={
  helmet:['..########..','.##########.','############','############','############','###......###','##........##','##........##'],
  chestplate:['###......###','####....####','#####..#####','############','############','..########..','..########..','..########..','..########..','..########..'],
  leggings:['.##########.','.##########.','.##########.','.##########.','.####..####.','.####..####.','.####..####.','.####..####.','.####..####.','.####..####.','.####..####.'],
  boots:['..###..###..','..###..###..','..###..###..','..###..###..','.####..####.','#####..#####','#####..#####'],
  shield:['.....##.....','..########..','.##########.','.##########.','.##########.','.##########.','.##########.','..########..','...######...','....####....','.....##.....']
};
for(const [id,rows] of Object.entries(armor)){
  canvas(16,16);
  rows.forEach((row,j)=>[...row].forEach((ch,i)=>{
    if(ch!=='#')return;
    const c=rows[j-1]?.[i]!=='#'?0xc29959:row[i-1]!=='#'?0x997347:rows[j+1]?.[i]!=='#'?0x644127:0x795535;
    px(2+i,Math.floor((16-rows.length)/2)+j,c);
  }));
  asset('item/empty_armor_slot_'+id);
}
