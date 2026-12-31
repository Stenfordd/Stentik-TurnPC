// Bannery „Další hry“ do nastavení. Nová hra = nový řádek a obrázek hry/<složka>.webp (860×330).
const OG_LIST = [ // složka, [česky, anglicky], [popis česky, anglicky], barva
  ['elity', ['CtC: Elity', 'CtC: Elites'], ['Elity s čipy bojují za tebe', 'Chipped elites fight for you'], '#c99aff'],
  ['dno', ['Až na dno', 'Rock Bottom'], ['Kulička kope pořád hloub', 'A ball digs ever deeper'], '#ff7a4a'],
  ['cogs-to-cosmos', ['Cogs to Cosmos: Idle', 'Cogs to Cosmos: Idle'], ['Od ruční kliky až na Měsíc', 'From a hand crank to the Moon'], '#ecc458'],
  ['bohobijec', ['Bohobijec', 'Godslayer'], ['Hromaď itemy a poraz bohy', 'Stack items, beat the gods'], '#8fe07a'],
  ['automat', ['Prokletý automat', 'Cursed Reels'], ['Splať démona, nebo prohraj', 'Pay off the demon or lose'], '#ff6b62'],
  ['odraz', ['Odraz', 'Odraz'], ['Vystřel se a odrážej od zdí', 'Launch yourself off the walls (in Czech)'], '#7fd0ff'],
];
function otherGames(me, en) {
  if (!document.getElementById('ogs')) { const s = document.createElement('style'); s.id = 'ogs'; s.textContent = '.og{display:grid;gap:9px;text-align:left;width:100%}.og b.ogh{font-weight:600;font-size:1.15em;margin-top:8px}.og a{position:relative;display:block;aspect-ratio:2.75;border-radius:8px;overflow:hidden;background:#15101a;color:#fff;text-decoration:none;border:2px solid #0008;touch-action:manipulation;-webkit-tap-highlight-color:transparent;flex:none}.og a:active{filter:brightness(1.2)}.og a:focus-visible{outline:3px solid #fff}.og img{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;display:block}.og a::after{content:"";position:absolute;inset:0;background:linear-gradient(90deg,#000d 0,#0009 45%,#0000 85%)}.og span{position:absolute;z-index:1;left:14px;right:14px;top:50%;transform:translateY(-50%);line-height:1.15;text-shadow:0 1px 3px #000}.og span b{display:block;font-weight:600;font-size:23px}.og span i{display:block;font-style:normal;font-size:16px;color:#e9e6f0;margin-top:3px;max-width:62%}'; document.head.appendChild(s) }
  const k = en ? 1 : 0;
  return `<div class="og"><b class="ogh">${en ? 'Other games' : 'Další hry'}</b>${OG_LIST.filter(g => g[0] !== me).map(g => `<a href="../${g[0]}/"><img src="../hry/${g[0]}.webp" alt="" loading="lazy" draggable="false"><span><b style="color:${g[3]}">${g[1][k]}</b><i>${g[2][k]}</i></span></a>`).join('')}</div>`;
}
