// Dans l'app Android : les vraies apps installées rejoignent le tiroir, la recherche et la voix.
if(window.NX){DL={save:async({filename,data})=>{const s=await new Promise((ok,no)=>{const r=new FileReader();r.onload=()=>ok(r.result.split(',')[1]);r.onerror=no;r.readAsDataURL(data)});if(NX.save(filename,s))toast('Image ajoutée à la galerie');else throw 0}};
 window.__apps=()=>{const l=JSON.parse(NX.apps()),ids=new Set(l.map(a=>'x:'+a.p));Object.keys(APPS).forEach(k=>APPS[k].real&&!ids.has(k)&&delete APPS[k]);l.forEach(a=>APPS['x:'+a.p]={n:a.n,d:'App installée',i:'star',k:0,real:1,pkg:a.p,get img(){return 'https://nexora.local/icon/'+a.p}});home()};
 window.__apps();window.__home=()=>{aiClose();if(lock.hidden)goHome()};window.__back=()=>{if(lock.hidden)back()}}
