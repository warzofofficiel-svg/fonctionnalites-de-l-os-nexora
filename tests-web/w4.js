const {go}=require('./w1.js');(async()=>{const x=await go({seen:['seen','ready'],vid:process.argv[2]||'fa/v1.mjpeg'});x.p.on('console',m=>console.log('>',m.text().slice(0,300)));
x.ev(()=>{faceAdd()}).catch(()=>{});for(let i=0;i<8;i++){await x.w(3000);const r=await x.ev(()=>[$('.er')?.textContent,store.get('face')?.length]);console.log(r);if(r[1])break;if(i==1)await x.s('G')}process.exit()})()
