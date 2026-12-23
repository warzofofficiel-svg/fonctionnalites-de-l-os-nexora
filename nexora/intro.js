// L'intro en motion design : ancien menu brisé, puis visite de Nexora par la caméra.
{
const dev=$('#device'),fx=$('#fx'),sky=$('#sky'),capt=$('#cap'),outro=$('#outro'),skip=$('#skip');let run=0;
const STOP={};const A=(e,k,ms,o={})=>an(e,k,ms,{film:1,...o});
const offs=el=>{let x=el.offsetWidth/2,y=el.offsetHeight/2;for(let e=el;e&&e!=dev;e=e.offsetParent){x+=e.offsetLeft;y+=e.offsetTop}return [x,y]};
let pose;const tf=p=>`translate(${p.x}px,${p.y}px) rotateX(${p.rx}deg) rotateY(${p.ry}deg) rotateZ(${p.rz}deg) scale(${p.s}) translate(${p.ox}px,${p.oy}px)`;
const P=(o={})=>({x:0,y:0,rx:0,ry:0,rz:0,s:1,ox:0,oy:0,...o});
const look=(el,o)=>{const [x,y]=offs(el);return P({ox:innerWidth/2-x,oy:innerHeight/2-y,...o})};
const blurOK=matchMedia('(hover:hover)').matches;
function cam(p,ms=900,o={}){const f=tf(pose),t=tf(p);pose=p;dev.style.transform=t;if(blurOK&&!o.sharp)A(dev,[{filter:'blur(0)'},{filter:'blur(5px)',offset:.3},{filter:'blur(0)'}],ms*.75);noise(.4,500,.12,2600);return A(dev,[{transform:f},{transform:t}],ms,{easing:IO,...o}).done}
function clean(){fx.innerHTML=capt.innerHTML='';$$('.hot').forEach(e=>e.classList.remove('hot'));[dev,sky].forEach(e=>e.getAnimations().forEach(a=>a.cancel()));dev.style.cssText='';dev.classList.remove('framed');dev.inert=false;sky.className='';skip.hidden=true;$('#page').hidden=true}
// sous-titres : la pastille bleue saute de mot en mot
async function cap(W,txt,each=260,hold=0){const d=document.createElement('div'),ws=txt.split(' ');d.innerHTML='<p><i></i>'+ws.map(w=>`<span>${w}</span>`).join('')+'</p>';capt.replaceChildren(d);const i=$('i',d),s=$$('span',d);A(d,[{transform:'translateY(40px) scale(.85)',opacity:0},{transform:'none',opacity:1}],420,{easing:SPR});let prev;for(const e of s){const pad=e.offsetHeight*.22,x=e.offsetLeft-pad,w=e.offsetWidth+2*pad;i.style.width=w+'px';i.style.transform=`translateX(${x}px)`;A(i,[{transform:prev?`translateX(${prev[0]}px) scaleX(${prev[1]/w})`:`translateX(${x}px) scale(.6)`},{transform:`translateX(${x}px)`}],300,{easing:SOFT});A(e,[{transform:'scale(1.16)'},{transform:'none'}],300);prev=[x,w];await W(each)}await W(hold)}
// découpe de Voronoï pour les éclats
function shards(w,h){const S=[];for(let r=0;r<5;r++)for(let c=0;c<4;c++)S.push([(c+.15+Math.random()*.7)*w/4,(r+.15+Math.random()*.7)*h/5]);return S.map(a=>{let p=[[0,0],[w,0],[w,h],[0,h]];for(const b of S)if(b!=a){const nx=b[0]-a[0],ny=b[1]-a[1],k=(b[0]**2+b[1]**2-a[0]**2-a[1]**2)/2,f=q=>q[0]*nx+q[1]*ny-k,o=[];p.forEach((q,i)=>{const n=p[(i+1)%p.length],u=f(q),v=f(n);if(u<=0)o.push(q);if(u*v<0){const t=u/(u-v);o.push([q[0]+(n[0]-q[0])*t,q[1]+(n[1]-q[1])*t])}});p=o}return {a,p}})}
async function film(W){
 const vw=innerWidth,vh=innerHeight,small=vw<700;
 dev.classList.add('framed');dev.inert=true;dev.style.visibility='hidden';sky.className='day';skip.hidden=false;pose=P({s:.3,y:vh,rx:40});dev.style.transform=tf(pose);
 // 1. l'ancien menu
 const ids=['notes','paint','web','player','calc','clock','calendar','todo','files','term','contacts','settings','viewer','colors','beats','json','nova','convert'];
 const menu=`<div class="om"><div>Rechercher une application</div><b>Épinglé</b><div class="gr">${ids.map(icon).join('')}</div><b>Récents</b><div>Notes, hier</div><div>Sans titre, lundi</div><div class="us"><span>Utilisateur</span><span>${g('power')}</span></div></div>`;
 fx.innerHTML=`<div class="ttl">Avant</div><div id="old">${menu}</div>`;const old=$('#old'),ttl=$('.ttl');fx.append(ttl);
 A(ttl,[{transform:'translateY(-240px) scale(1.4)',opacity:0},{transform:'none',opacity:1}],700,{easing:SPR});
 old.style.transform='rotateX(4deg) rotateY(-9deg)';A(old,[{transform:'translateY(90vh) rotateX(-50deg) rotateY(30deg)'},{transform:'rotateX(4deg) rotateY(-9deg)'}],1000,{easing:SOFT,delay:150});await W(1000);
 A(ttl,[{transform:'none',opacity:1},{transform:'translateY(-200px)',opacity:0}],350,{easing:'ease-in',fill:'both'});
 old.style.transform='rotateY(4deg) scale(1.03)';A(old,[{transform:'rotateX(4deg) rotateY(-9deg)'},{transform:'rotateY(4deg) scale(1.03)'}],1100,{easing:IO});
 await cap(W,'Le menu Démarrer',290,120);
 const w=old.offsetWidth,h=old.offsetHeight,sh=shards(w,h);old.innerHTML='<div class="om" style="background:#0c357f;inset:3px"></div>';old.style.transformStyle='preserve-3d';
 const els=sh.map(({a,p})=>{const e=document.createElement('div');e.style.cssText=`position:absolute;inset:0;clip-path:polygon(${p.map(q=>q[0].toFixed(1)+'px '+q[1].toFixed(1)+'px').join()});transform-origin:${a[0]}px ${a[1]}px`;e.innerHTML=menu;old.append(e);const dx=(a[0]-w/2)*.045,dy=(a[1]-h*.42)*.045;e.q=`translate3d(${dx}px,${dy}px,0) rotate(${(Math.random()-.5)*3}deg)`;e.style.transform=e.q;A(e,[{transform:'none'},{transform:e.q}],420,{easing:OUT});return [e,a]});
 noise(.25,3000,.5);A(fx,[{transform:'translate(14px,-9px)'},{transform:'translate(-11px,7px)'},{transform:'translate(6px,3px)'},{transform:'none'}],300);
 await cap(W,'d’avant,',420,260);
 // 2. explosion, puis Nexora
 old.firstChild.remove();noise(.6,1200,.6,200);tone(120,.6,'sine',.4,35);
 els.forEach(([e,a])=>{const r=()=>(Math.random()-.5)*2,x=(a[0]-w/2)/w*vw*1.9+r()*160,y=(a[1]-h/2)/h*vh*1.7+r()*140;A(e,[{transform:e.q,opacity:1},{opacity:1,offset:.65},{transform:`translate3d(${x}px,${y}px,${r()*300}px) rotate3d(${r()},${r()},${r()},${320+Math.random()*300}deg) scale(.7)`,opacity:0}],1500,{easing:'cubic-bezier(.1,.7,.4,1)',fill:'both'})});
 sky.className='';A(sky,[{filter:'brightness(3.5)'},{filter:'none'}],700);
 dev.style.visibility='';enter(350,1);const base=small?.7:.66,up=-vh*.07;cam(P({s:base,y:up,rx:7,ry:-17,rz:-3}),1300,{easing:SOFT});
 await cap(W,'on l’a refait',270,60);await cap(W,'de zéro.',330,420);old.remove();
 // 3. les apps tournent puis rejoignent leur catégorie
 cam(P({s:base,y:up,rx:5,ry:13,rz:2}),2600,{sharp:1,easing:'ease-in-out'});
 const all=CATS.flatMap((c,i)=>c.a.slice(0,2).map(a=>[a,i])),R=[vw*(small?.4:.36),vh*.36];
 const fl=all.map(([a,c],i)=>{const d=document.createElement('div');d.innerHTML=icon(a);const e=d.firstChild;fx.append(e);const at=t=>`translate(${Math.cos(t)*R[0]}px,${up+Math.sin(t)*R[1]}px)`,t0=i/all.length*6.283;e.pos=[0,1,2,3,4,5,6].map(k=>({transform:at(t0+k*.24)+' scale(1)'}));e.style.transform=e.pos[6].transform;A(e,[{transform:`translate(0,${up}px) scale(0)`},e.pos[0]],560,{easing:SPR,delay:i*18}).done.then(()=>A(e,e.pos,900,{easing:'linear',fill:'none'}));return [e,c]});
 await cap(W,'Toutes tes apps',330,330);
 fl.forEach(([e,c],i)=>{const r=$$('.cat')[c].getBoundingClientRect(),from=getComputedStyle(e).transform;A(e,[{transform:from,opacity:1},{opacity:1,offset:.8},{transform:`translate(${r.x+r.width/2-vw/2}px,${r.y+r.height/2-vh/2}px) scale(.35)`,opacity:0}],620,{easing:IO,delay:i*22,fill:'both'})});
 await cap(W,'au même endroit,',270,200);
 // 4. travelling sur les catégories
 fl.forEach(([e])=>e.remove());const cats=$$('.cat'),z=Math.min(small?1.6:2.2,vw*.55/cats[0].offsetWidth),hot=e=>{$$('.hot').forEach(x=>x.classList.remove('hot'));e?.classList.add('hot')};
 const last=cats[small?3:6];cam(look(last,{s:z,y:up,ry:-14,rx:4}),800);hot(last);const c1=cap(W,'rangées par catégorie,',300,0);await W(750);cam(look(cats[small?1:3],{s:z,y:up,ry:4,rx:3}),650);hot(cats[small?1:3]);await W(420);await c1;
 cam(look(cats[0],{s:z,y:up,ry:11,rx:5}),800);hot(cats[0]);
 const cu=document.createElement('div');cu.innerHTML='<svg id="cur" viewBox="0 0 24 24"><path d="M4 2v18l5-5 3.500 7.500 3-1.500L12 14h7z" fill="#fff" stroke="#04113a" stroke-width="1.300"/></svg>';const cs=cu.firstChild;fx.append(cs);const cx=vw/2+30,cy=vh/2+up+14;cs.style.transform=`translate(${cx}px,${cy}px)`;A(cs,[{transform:`translate(${vw*.9}px,${vh}px)`},{transform:`translate(${cx}px,${cy}px)`}],900,{easing:IO});
 const c2=cap(W,'en un clic.',300,500);await W(900);A(cs,[{transform:`translate(${cx}px,${cy}px) scale(1)`},{transform:`translate(${cx}px,${cy}px) scale(.75)`},{transform:`translate(${cx}px,${cy}px) scale(1)`}],260);ripple(cx,cy);tone(720,.07,'sine',.12,1100);
 const [ox,oy]=offs(cats[0]);openPage(CATS[0],ox,oy,null,1);hot();cam(look($('.app'),{s:small?1:1.35,x:small?0:-vw*.12,y:up,ry:-10,rx:5}),900);await c2;await W(450);cs.remove();
 // 5. verrouiller, éteindre, tâches
 const lk=$('#bLock'),pw=$('#bPower'),tk=$('#pills [data-app=tasks]'),z2=small?2.6:3.6;$('#page').hidden=true;
 cam(look(lk,{s:z2,y:up,ry:-9,rx:6}),700);hot(lk);await cap(W,'Verrouiller,',620,120);
 cam(look(pw,{s:z2,y:up,ry:10,rx:6}),480);hot(pw);await cap(W,'éteindre,',580,60);
 cam(look(tk,{s:z2*.9,y:up,ry:-5,rx:4}),620);hot(tk);await cap(W,'tes tâches,',330,120);hot();
 cam(P({s:base,y:up,rx:6,ry:-13,rz:-2}),900,{easing:SOFT});await cap(W,'tout est là.',300,520);
 // 6. logo final
 skip.hidden=true;capt.innerHTML='';outro.innerHTML=`${N()}<h2>Nexora OS</h2><button class="cta">Entrer</button>`;outro.hidden=false;noise(.5,600,.3,4000);
 A(outro,[{clipPath:'circle(0 at 50% 45%)'},{clipPath:'circle(150vmax at 50% 45%)'}],800,{easing:IO});
 A($('.p1',outro),[{transform:'translate(-60px,-160px) rotate(-30deg)',opacity:0},{transform:'none',opacity:1}],950,{easing:SPR,delay:300});A($('.p2',outro),[{transform:'translate(80px,160px) rotate(30deg)',opacity:0},{transform:'none',opacity:1}],950,{easing:SPR,delay:400});
 A($('h2',outro),[{transform:'translateY(90px) scale(.7)',opacity:0},{transform:'none',opacity:1}],800,{easing:SPR,delay:650});const bt=$('button',outro);A(bt,[{transform:'scale(0)'},{transform:'none'}],700,{easing:SPR,delay:900});bt.focus({preventScroll:true});
 bt.onclick=()=>{tone(392,.5,'sine',.2);setTimeout(()=>tone(587,.7,'sine',.2),130);clean();enter(150);A(outro,[{clipPath:'circle(150vmax at 50% 60%)'},{clipPath:'circle(0 at 50% 60%)'}],750,{easing:IO}).done.then(()=>outro.hidden=true)};
}
window.intro=async()=>{const id=++run;$('#pop').hidden=true;[...wins.keys()].forEach(closeApp);clean();if(RM){toast('Intro coupée : ton appareil demande moins d’animations');return}try{await film(async ms=>{await wait(ms);if(id!=run)throw STOP})}catch(e){if(e!==STOP){console.error(e);clean()}}};
skip.onclick=()=>{run++;clean();outro.hidden=true;enter()};
// démarrage : l'intro à la première visite, sinon l'accueil ; les fenêtres survivent à une mise à jour
const start=d=>{if(d?.open){d.open.forEach(i=>openApp(i));return}if(RM||store.get('seen')){enter();return}store.set('seen',1);(document.fonts?.ready||Promise.resolve()).then(()=>intro())};
const hot=window.claude?.hot;hot?.snapshot?.(()=>({open:[...wins.keys()]}));hot?.ready?hot.ready(start):start(hot?.data);
}
