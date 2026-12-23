// Fausse voix et faux micro pour les tests
module.exports=()=>{window.__said=[];
const synth={getVoices:()=>[],cancel(){this.k=(this.k||0)+1},speak(u){__said.push(u.text.trim());setTimeout(()=>u.onend?.(),300)}};
Object.defineProperty(window,'speechSynthesis',{value:synth,configurable:true});window.SpeechSynthesisUtterance=class{constructor(t){this.text=t}};
window.__recs=0;window.SpeechRecognition=class{start(){window.__rec=this;window.__recs++;setTimeout(()=>this.onstart?.(),10)}abort(){setTimeout(()=>this.onend?.(),5)}stop(){this.abort()}};
window.say=(t,f=true)=>{const r=[{transcript:t}];r.isFinal=f;__rec.onresult({results:[r],resultIndex:0})}};
