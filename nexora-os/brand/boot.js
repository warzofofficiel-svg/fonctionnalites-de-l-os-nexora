// Dessine les images de démarrage. Usage : node brand/boot.js <dossier>
const { chromium } = require('playwright'), fs = require('fs'), path = require('path')
;(async () => {
  const out = process.argv[2], b = await chromium.launch(), p = await b.newPage({ viewport: { width: 720, height: 720 } })
  await p.setContent(`<style>body{margin:0;background:#000;display:grid;place-items:center;height:100vh;overflow:hidden}#g{position:absolute;inset:0}svg{width:300px;position:relative;overflow:visible}</style><div id=g></div>${fs.readFileSync(path.join(__dirname, 'nexora.svg'), 'utf8')}`)
  const shot = async (part, i, t, pulse) => {
    await p.evaluate(([t, pulse]) => {
      const e = x => 1 - Math.pow(1 - Math.min(1, Math.max(0, x)), 4), [l, r] = document.querySelectorAll('svg>path')
      l.style.transform = `translateY(${(1 - e(t / .6)) * 120}px)`; l.style.opacity = e(t / .35)
      r.style.transform = `translateY(${-(1 - e((t - .15) / .6)) * 120}px)`; r.style.opacity = e((t - .15) / .35)
      document.querySelector('#g').style.background = `radial-gradient(circle at 50% 54%,rgba(20,80,255,${(e((t - .4) / .6) * (.34 + .16 * pulse)).toFixed(3)}),transparent ${46 + pulse * 6}%)`
    }, [t, pulse])
    const d = path.join(out, part); fs.mkdirSync(d, { recursive: true }); await p.screenshot({ path: path.join(d, String(i).padStart(3, '0') + '.png') })
  }
  for (let i = 0; i < 36; i++) await shot('part0', i, i / 35, 0)
  for (let i = 0; i < 48; i++) await shot('part1', i, 1, (1 - Math.cos(i / 48 * 2 * Math.PI)) / 2)
  fs.writeFileSync(path.join(out, 'desc.txt'), '720 720 30\nc 1 0 part0\nc 0 0 part1\n'); await b.close()
})()
