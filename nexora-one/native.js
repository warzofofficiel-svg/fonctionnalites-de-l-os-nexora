// Pont vers Android : actif seulement dans l'app installée, où Java fournit window.NX.
if(window.NX){document.body.classList.add('native');
 class NativeSR{constructor(){NativeSR.cur=this}start(){NativeSR.cur=this;NX.listen()}stop(){NX.unlisten()}abort(){NX.unlisten()}}
 window.SpeechRecognition=NativeSR;
 window.__sr=(k,t)=>{const r=NativeSR.cur;if(!r)return;if(k=='start')r.onstart?.();else if(k=='end')r.onend?.();else if(k=='error')r.onerror?.({error:t});else{const a=[{transcript:t}];a.isFinal=k=='final';r.onresult?.({results:[a]})}};
 let u;window.SpeechSynthesisUtterance=class{constructor(t){this.text=t}};
 Object.defineProperty(window,'speechSynthesis',{value:{getVoices:()=>[],cancel(){u=null;NX.hush()},speak(x){u=x;NX.speak(x.text)}}});window.__said=()=>{const x=u;u=null;x?.onend?.()}}
