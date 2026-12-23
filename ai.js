// Nexora AI : s'ouvre quand on dit « Nexora », commande le téléphone, répond à voix haute.
const SR=window.SpeechRecognition||window.webkitSpeechRecognition;
const AIU={on:false,ab:null,mode:'idle'},box=$('#ai');
app('ai','Nexora AI','star',0,'Dis « Nexora », elle t’écoute',0,0,()=>{});
const findApp=k=>{k=norm(k).replace(/^(l'application|l’application|l'app|l’app|les|le|la|l'|l’|mes|mon|ma)\s*/,'').replace(/[.!?]+$/,'').trim();const al={serpent:'snake',snake:'snake','casse-briques':'brick','casse briques':'brick',2048:'fusion',memory:'pairs',camera:'camera',photos:'viewer',galerie:'viewer',reglages:'settings',musique:'player',minuteur:'clock',chronometre:'clock','liste':'todo',courses:'todo'};return al[k]||Object.keys(APPS).find(i=>norm(APPS[i].n)==k)||(k.length>2&&Object.keys(APPS).find(i=>norm(APPS[i].n).includes(k)))};
const free=f=>{setTimeout(()=>{if(!lock.hidden)unlock();f()},500)};
// actions réelles, utilisées par la voix
const ACT={
 ouvrir(a){const i=findApp(a);if(!i||i=='ai')return null;free(()=>{aiClose();run(i)});return `J’ouvre ${APPS[i].n}.`},
 fermer(a){const i=findApp(a);if(!i||!wins.has(i))return 'Cette app n’est pas ouverte.';closeApp(i);return `${APPS[i].n} est fermée.`},
 tache(t){store.set('todo',[...store.get('todo',[]),{t,d:0}]);closeApp('todo');tick();return `« ${t} » est dans ta liste.`},
 note(t){saveFile({id:uid(),n:t.slice(0,28),t:'note',d:t});return 'C’est noté.'},
 minuteur(s){s=Math.max(1,Math.min(86400,Math.round(+s)));if(!s)return 'Je n’ai pas compris la durée.';setTimeout(()=>{notif('Minuteur','C’est l’heure !','clock',()=>openApp('clock'));toast('Minuteur terminé');for(let i=0;i<8;i++)setTimeout(()=>tone(i%2?880:1175,.2,'triangle',.4),i*260)},s*1000);const m=Math.floor(s/60),r=s%60;return `Minuteur lancé : ${[m&&m+' min',r&&r+' s'].filter(Boolean).join(' ')}. Garde Nexora OS ouvert.`},
 reglage(k,v){const on=!/^(off|non|0|false|desactive)/.test(norm(String(v)));switch(k){case'sombre':sys('light',on?0:1);return on?'Mode sombre activé.':'Mode clair activé.';case'lampe':sys('torch',on);return on?'Lampe allumée.':'Lampe éteinte.';case'confort':sys('warm',on);return on?'Confort des yeux activé.':'Confort des yeux coupé.';case'silence':sys('dnd',on);return on?'Ne pas déranger activé.':'Ne pas déranger coupé.';case'couleurs':sys('color',on);return on?'Icônes en couleurs.':'Icônes en bleu et noir.';case'volume':setVol(+v/100,1);return `Volume à ${Math.round(vol*100)} %.`;case'luminosite':sys('bright',Math.max(.1,Math.min(1,+v/100)));return `Luminosité à ${Math.round(S.bright*100)} %.`;case'theme':{const t=norm(String(v));if(!THEMES[t])return 'Thèmes : '+Object.values(THEMES).map(x=>x[0]).join(', ')+'.';setTheme(t);return `Thème ${THEMES[t][0]} appliqué.`}}return 'Réglage inconnu.'},
 ecran(k){const f={verrouiller:()=>lockUp(),accueil:()=>goHome(),recentes:()=>recents(),volet:()=>panel(),toutes_les_apps:()=>drawer(),eteindre:()=>shut(),redemarrer:()=>shut(1)}[k];if(!f)return 'Action inconnue.';const l=k=='verrouiller'||k=='eteindre'||k=='redemarrer';l?setTimeout(()=>{aiClose();f()},700):free(()=>{aiClose();setTimeout(f,60)});return {verrouiller:'Je verrouille.',eteindre:'À bientôt.',redemarrer:'Je redémarre.'}[k]||'Voilà.'},
 reveil(h,m=0){h=+h;m=+m||0;if(!(h>=0&&h<24&&m>=0&&m<60))return 'Je n’ai pas compris l’heure.';const t=String(h).padStart(2,'0')+':'+String(m).padStart(2,'0');addAlarm(t);return `Réveil réglé à ${h} heures${m?' '+m:''}. Garde Nexora ouvert à l’écran pour qu’il sonne.`},
 net(q){free(()=>{aiClose();closeApp('net');openApp('net',null,q)});return `Touche Chercher pour voir « ${q} » sur Nexora Net.`},
 magasin(q){free(()=>{aiClose();closeApp('store');openApp('store',null,q)});return `Touche ${q} pour l’ouvrir dans le Play Store.`},
 appeler(q){const c=store.get('contacts',[]).find(c=>norm(c.n).includes(norm(q))),n=(c?.t||q).replace(/[^\d+*#]/g,'');if(!n)return `Je ne trouve pas ${q} dans tes contacts.`;free(()=>{aiClose();closeApp('phone');openApp('phone',null,n)});return `Je prépare l’appel vers ${c?.n||n}.`}
};
const NUM={un:1,une:1,deux:2,trois:3,quatre:4,cinq:5,six:6,sept:7,huit:8,neuf:9,dix:10,quinze:15,vingt:20,trente:30,quarante:40,cinquante:50,soixante:60},num=x=>+x||NUM[x]||0;
function local(t){const v=norm(t).replace(/[’]/g,"'").replace(/[.!?]+$/,'').trim();let m;
 if(/^(prends?|fais)\b.*(photo|selfie)/.test(v))return ACT.ouvrir('camera');
 if(!/ dans /.test(v)&&(m=v.match(/(?:reveil|alarme).*?\b(\d{1,2})\s*(?:h|heures?|:)\s*(\d{1,2})?/)))return ACT.reveil(m[1],m[2]);
 if(m=t.match(/^(?:cherche|recherche)\s+(.+?)\s+sur\s+(?:internet|le net|le web|nexora net|duckduckgo)$/i))return ACT.net(m[1]);
 if(m=v.match(/(minuteur|timer|compte a rebours|reveille|previens).*?(\d+|[a-z]+)\s*(seconde|minute|heure|min|s\b|h\b)/)){const n=num(m[2]);if(n)return ACT.minuteur(n*(/^s/.test(m[3])?1:/^h/.test(m[3])?3600:60))}
 if(m=t.match(/^(?:ajoute|rajoute|mets)\s+(.+?)\s+(?:à|a|dans|sur)\s+(?:ma|la|mes)\s+(?:liste|courses|t[âa]ches).*$/i))return ACT.tache(m[1]);
 if(m=t.match(/^(?:note|prends? en note)(?:\s+que|\s*:)?\s+(.{3,})$/i))return ACT.note(m[1]);
 if(m=t.match(/^(?:appelle|téléphone à|telephone a)\s+(.+)$/i))return ACT.appeler(m[1].replace(/[.!?]+$/,''));
 if(m=v.match(/^(?:mets?|regle|monte|baisse|passe)?\s*(?:le |la )?(volume|son|luminosite)\b\D{0,14}(\d+)/))return ACT.reglage(m[1]=='luminosite'?'luminosite':'volume',m[2]);
 if(/(monte|augmente|plus fort).*(son|volume)|^plus fort/.test(v))return ACT.reglage('volume',vol*100+20);if(/(baisse|diminue).*(son|volume)|^moins fort/.test(v))return ACT.reglage('volume',vol*100-20);if(/coupe.*(son|volume)/.test(v))return ACT.reglage('volume',0);
 const off=/(coupe|eteins|desactive|enleve|retire|arrete)/.test(v)?'non':'oui';
 if(/mode clair/.test(v)&&off=='oui')return ACT.reglage('sombre','non');if(/mode sombre/.test(v))return ACT.reglage('sombre',off);if(/^(allume|eteins|active|desactive|coupe|mets)\b.{0,12}(lampe|torche|lumiere)/.test(v))return ACT.reglage('lampe',off);if(/^(active|desactive|coupe|mets|enleve)\b.*confort/.test(v))return ACT.reglage('confort',off);if(/ne pas deranger|mode silence/.test(v))return ACT.reglage('silence',off);if(/icones? .*couleur/.test(v))return ACT.reglage('couleurs',off);
 if((m=v.match(/theme\s+(\w+)/))&&THEMES[m[1]])return ACT.reglage('theme',m[1]);
 if(/^verrouille/.test(v))return ACT.ecran('verrouiller');if(/^(eteins|eteindre)( le telephone| toi)?$/.test(v))return ACT.ecran('eteindre');if(/^redemarre/.test(v))return ACT.ecran('redemarrer');if(/^(accueil|retour a l'accueil|va a l'accueil)/.test(v))return ACT.ecran('accueil');if(/apps? recentes/.test(v))return ACT.ecran('recentes');if(/toutes (les|mes) apps/.test(v))return ACT.ecran('toutes_les_apps');if(/^(ferme|stop|merci|au revoir|annule)$/.test(v)){setTimeout(aiClose,700);return 'À tout de suite.'}
 if(m=v.match(/^ferme\s+(.+)/))return ACT.fermer(m[1]);if(m=v.match(/^(?:ouvre|lance|joue(?: a| au)?|demarre|va dans|affiche|montre)(?:[- ]moi)?\s+(.+)/)){const r=ACT.ouvrir(m[1]);if(r)return r}
 if(/^(dis[- ]moi )?(il est )?quelle heure( est[- ]il| il est)?$|^l?'?heure$/.test(v))return `Il est ${hm()}.`;if(/^(on est |nous sommes )?quel jour( sommes[- ]nous| on est| est[- ]on)?$|^quelle date$|^date$/.test(v))return `Nous sommes ${new Date().toLocaleDateString('fr-FR',{dateStyle:'full'})}.`;if(/(ma|la|niveau de) batterie|^batterie/.test(v))return bat?`La batterie est à ${Math.round(bat.level*100)} %.`:'Ce navigateur ne me donne pas la batterie.';
 const c=v.replace(/^(combien (font|fait)|calcule|ca fait combien)\s*/,'').replace(/\bfois\b|\bx\b/g,'*').replace(/\bplus\b/g,'+').replace(/\bmoins\b/g,'-').replace(/divise par/g,'/').replace(/pour ?cent/g,'%');if(/^[\d\s+*/().,%×÷-]+$/.test(c)&&/\d\s*[-+*/%×÷]/.test(c)){const r=calc(c);if(r!=null)return `Ça fait ${r}.`}
 if(m=v.match(/^(?:installe|telecharge)(?:[- ]moi)?\s+(.+)/))return ACT.magasin(m[1])}
// --- voix : tu parles, elle répond, elle réécoute. Le micro est coupé pendant qu'elle parle, pour ne pas s'entendre.
let rec,wake=store.get('wake',false),voiceNo=false,going=false,idleT,sayT,heard='',base=0;
const DROID=/Android/i.test(navigator.userAgent);
const WAKE=/(^|\s)(nex+[oa]u?r+a|nexaura|next?\s?(h?ora|aura)|ne[ck]s?\s?[oa]u?ra|exora|nexo\s?ra)(?=\s|$|[,.!?])/;
const talking=()=>VOX.n>0||AIU.mode=='think';
const micFree=()=>(AIU.on?AIU.conv:wake)&&!voiceNo&&!talking()&&!document.hidden&&$('#off').hidden;
function listen(){if(!SR||going||!micFree())return;if(!rec){rec=new SR();rec.interimResults=true;rec.continuous=!DROID;
 rec.onstart=()=>{going=true;heard='';base=0;store.set('srOk',1);mark();if(AIU.on)hint('Je t’écoute')};
 rec.onend=()=>{going=false;mark();if(heard)commit();else if(micFree())setTimeout(listen,350)};
 rec.onerror=e=>{if(/not-allowed|service-not-allowed|audio-capture/.test(e.error)){voiceNo=true;heard='';mark();if(AIU.on)hint('Touche le micro et accepte. Si rien ne s’affiche, ouvre Nexora dans Chrome, ou écris-moi.')}};
 rec.onresult=e=>{if(talking())return;const L=e.results,last=L[L.length-1];
  // Android renvoie toute la phrase à chaque fois ; ailleurs, elle arrive en morceaux.
  let raw=(DROID||!AIU.on?last[0].transcript:[...L].slice(base).map(r=>r[0].transcript).join(' ')).replace(/\s+/g,' ').trim();const m=norm(raw).match(WAKE);
  if(!AIU.on){if(!m)return;base=L.length-1;aiOpen()}if(!AIU.conv)return;
  if(m)raw=raw.slice(m.index+m[0].length).replace(/^[\s,.!?]+/,'');heard=raw;hint(raw||'Je t’écoute');idle();clearTimeout(sayT);if(raw)sayT=setTimeout(commit,last.isFinal?700:1700)}}
 if(!store.get('srOk'))store.set('back',{id:'ai',t:Date.now()});rec.lang=LG[lang][1];try{rec.start()}catch{}}
function commit(){clearTimeout(sayT);const q=heard.trim();heard='';if(q&&AIU.on&&AIU.conv){hush();aiAsk(q)}}
const hush=()=>{clearTimeout(sayT);heard='';try{rec?.abort()}catch{}};
// personne ne parle : elle arrête d'écouter
function idle(){clearTimeout(idleT);idleT=setTimeout(()=>{if(!AIU.on||talking()||!AIU.conv)return;if(wake)aiClose();else{AIU.conv=false;hush();hint('Touche la bulle pour continuer')}},25000)}
function mark(){document.body.classList.toggle('hear',going);$('#aiM')?.setAttribute('aria-pressed',going);box.classList.toggle('mic',going)}
function setWake(v){wake=v;voiceNo=false;store.set('wake',v);if(!v){hush();mark();return}if(!SR){voiceNo=true;toast('Ce navigateur ne reconnaît pas la voix. Essaie Chrome.');return}listen()}
function converse(){VOX.stop();AIU.ab?.abort();AIU.mode='idle';box.classList.remove('think');if(!SR){hint('Ce navigateur ne reconnaît pas la voix. Écris-moi, ou essaie Chrome.');return}voiceNo=false;AIU.conv=true;$('#aiQ').blur();hint(going?'Je t’écoute':'');idle();listen()}
addEventListener('pointerup',()=>{if(wake)listen()});document.addEventListener('visibilitychange',()=>document.hidden?hush():listen());
// Voix : les phrases sont dites dès qu'elles arrivent, sans attendre la fin de la réponse.
const VOX={n:0,turn:0,chain:Promise.resolve(),
 stop(){this.turn++;this.n=0;this.chain=Promise.resolve();window.speechSynthesis?.cancel();box.classList.remove('talk')},
 say(t){t=t.replace(/[*_#`]+/g,'').trim();if(!t||!vol||!store.get('talk',true))return;const me=this.turn;this.n++;hush();box.classList.add('talk');
  const limit=p=>Promise.race([p,wait(4000+t.length*130)]),end=()=>{if(me!=this.turn)return;if(--this.n<=0){this.n=0;box.classList.remove('talk');again()}};
  this.chain=this.chain.then(()=>me!=this.turn?0:limit(this.local(t))).then(end,end)},
 local(t){return new Promise(ok=>{const y=window.speechSynthesis;if(!y)return ok();const u=new SpeechSynthesisUtterance(t);u.lang=LG[lang][1];u.volume=vol;const f=y.getVoices().filter(x=>x.lang.toLowerCase().startsWith(lang));u.voice=f.find(x=>/google|natural|premium|enhanced/i.test(x.name))||f[0]||null;u.onend=u.onerror=ok;y.speak(u)})}};
const again=()=>{if(!AIU.on){listen();return}if(talking())return;if(AIU.conv){idle();setTimeout(listen,250)}else hint('')};
const speak=t=>VOX.say(t),shh=()=>VOX.stop();
// --- écran de l'assistant
const hint=t=>{const h=$('#aiH');if(h)h.textContent=t};
function bubble(t,me){const l=$('#aiL'),m=document.createElement('div');m.className='msg'+(me?' me':'');m.style.whiteSpace='pre-wrap';m.textContent=t;l.append(m);an(m,[{transform:'translateY(30px) scale(.7)',opacity:0},{transform:'none',opacity:1}],550,{easing:SPR});l.scrollTop=1e6;return m}
function aiOpen(demo){if(AIU.on)return;AIU.on=true;AIU.conv=!demo&&!!SR;AIU.mode='idle';box.hidden=false;if(!box.firstChild){box.innerHTML=`<div id="aiL" aria-live="polite"></div><div class="chips">${['Raconte-moi une blague','Quel temps fait-il à Paris ?','Qui est Marie Curie ?','Minuteur 5 minutes'].map(c=>`<button>${c}</button>`).join('')}</div><button id="orb" aria-label="Parler à Nexora AI"><i></i><i></i><i></i></button><p id="aiH"></p><form><label class="sr" for="aiQ">Demande</label><input class="f" id="aiQ" autocomplete="off" placeholder="Écris ou parle"><button type="button" id="aiM" aria-label="Micro" aria-pressed="false">${g('audio')}</button></form>`;
 $('form',box).onsubmit=e=>{e.preventDefault();const q=$('#aiQ'),t=q.value.trim();q.value='';t&&aiAsk(t)};$('#aiQ').onfocus=()=>{AIU.conv=false;hush();hint('')};$$('.chips button',box).forEach(b=>b.onclick=()=>aiAsk(b.textContent));
 // toucher la bulle : couper la parole, se mettre à écouter, ou faire une pause
 $('#aiM').onclick=$('#orb').onclick=()=>{if(going&&!talking()){AIU.conv=false;hush();hint('Micro coupé')}else converse()};box.onclick=e=>{if(e.target==box||e.target.id=='aiL')aiClose()}}
 hint(demo||going?'Je t’écoute':SR?'':'Écris-moi. Pour la voix, ouvre Nexora dans Chrome.');if(!demo){tone(523,.14,'sine',.14);setTimeout(()=>tone(784,.2,'sine',.14),110)}mark();
 an(box,[{opacity:0},{opacity:1}],250);an($('#orb'),[{transform:'translateY(200px) scale(.2)'},{transform:'none'}],900,{easing:SPR});if(!demo){voiceNo=false;idle();setTimeout(listen,350)}}
function aiClose(){if(!AIU.on)return;AIU.on=false;AIU.conv=false;clearTimeout(idleT);AIU.ab?.abort();AIU.mode='idle';hush();box.classList.remove('think');an(box,[{opacity:1},{opacity:0}],220).done.then(()=>{if(!AIU.on)box.hidden=true});if(!VOX.n)setTimeout(listen,400)}
async function aiAsk(t){shh();hush();clearTimeout(idleT);AIU.ab?.abort();$('.chips',box).hidden=true;bubble(t,1);const r=lang=='fr'&&local(t);if(r){bubble(r);speak(r);if(!talking())again();return}
 const ab=AIU.ab=new AbortController();AIU.mode='think';box.classList.add('think');hint('Je réfléchis');const m=bubble('…');
 const over=()=>{if(AIU.ab!=ab)return;AIU.mode='idle';box.classList.remove('think');hint('');again()};
 try{const a=await answer(t,ab.signal);if(ab.signal.aborted){m.remove();return}m.textContent=a.text;(a.text.match(/[\s\S]{8,}?(?:[.!?…](?=\s|$)|$)|[\s\S]+$/g)||[]).forEach(speak);
  const S=(a.src||[]).filter(x=>/^https:/.test(x.url));if(S.length){const l=document.createElement('p');l.className='src';S.forEach(x=>{const e=document.createElement('a');e.href=x.url;e.target='_blank';e.rel='noopener';e.textContent=x.title;l.append(e)});m.append(l)}$('#aiL').scrollTop=1e6
 }catch(x){if(ab.signal.aborted){m.remove();return}m.textContent=navigator.onLine?'Je n’ai pas pu trouver la réponse. Réessaie.':'Tu es hors ligne. Mes commandes marchent toujours.';speak(m.textContent)}finally{over()}}
// après une autorisation, la page se recharge : on revient là où tu étais
setTimeout(()=>{const k=store.get('back');store.set('back',null);if(k&&Date.now()-k.t<90000&&$('#skip').hidden&&$('#setup').hidden){if(k.id=='torch')return void torch(1);if(!lock.hidden)unlock();setTimeout(()=>k.id=='ai'?aiOpen():openApp(k.id),700)}},900);
// appui long sur Accueil, comme sur un vrai téléphone
{let h,did;const b=$('#nH');b.addEventListener('pointerdown',()=>{did=0;h=setTimeout(()=>{did=1;aiOpen()},500)});['pointerup','pointerleave','pointercancel'].forEach(e=>b.addEventListener(e,()=>clearTimeout(h)));b.addEventListener('click',e=>{if(did){e.stopImmediatePropagation();did=0}},true);b.oncontextmenu=e=>e.preventDefault()}
