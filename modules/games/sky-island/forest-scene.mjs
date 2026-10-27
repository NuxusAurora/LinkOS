// Procedural backdrop; geometry comes from the arena and is never mutated here.
export function drawForest(ctx, map) {
  const palettes={forest:['#e9f6ab','#dce79a','#91a17a','#6d914e'],moss:['#d1e6b2','#bfdaa0','#789977','#578356'],dusk:['#e0cbb7','#c9b99f','#817c70','#687e58'],stone:['#d8e4d7','#c1d3c5','#8b9c94','#758b70'],dawn:['#f0e6b5','#e4d6a4','#aaa88a','#799453']};
  const palette=palettes[map.theme]??palettes.forest;
  ctx.fillStyle = palette[0];
  ctx.fillRect(0, 0, 1600, 900);
  for (const [x,y,r] of [[130,170,220],[470,110,190],[830,180,230],[1200,100,210],[1530,220,240]]) {
    ctx.fillStyle = palette[1];
    ctx.beginPath();
    for (let i=0;i<9;i++) {
      const a=i*Math.PI*2/9;
      ctx.ellipse(x+Math.cos(a)*r*.48,y+Math.sin(a)*r*.18,r*.48,r*.22,0,0,Math.PI*2);
    }
    ctx.fill();
  }
  for (const [x,y,s] of [[90,300,1.1],[520,250,1.5],[1310,260,1.3],[1550,390,1]]) {
    ctx.strokeStyle='#746853';ctx.lineWidth=27*s;ctx.lineCap='round';
    ctx.beginPath();ctx.moveTo(x,y+550*s);ctx.lineTo(x+30*s,y+100*s);ctx.lineTo(x-40*s,y);ctx.moveTo(x+26*s,y+140*s);ctx.lineTo(x+100*s,y+30*s);ctx.stroke();
    ctx.fillStyle=palette[2];ctx.strokeStyle='#637153';ctx.lineWidth=3;
    ctx.beginPath();
    for (let i=0;i<=96;i++) {
      const a=i*Math.PI*2/96,edge=1+.075*Math.cos(a*12);
      const px=x+Math.cos(a)*190*s*edge,py=y+Math.sin(a)*100*s*edge;
      if(i===0)ctx.moveTo(px,py);else ctx.lineTo(px,py);
    }
    ctx.closePath();ctx.fill();ctx.stroke();
  }
  for (const r of map.platforms) {
    const bottom=Math.min(900,r.y+r.h+115);
    ctx.fillStyle='#aa946d';ctx.strokeStyle='#554e3c';ctx.lineWidth=4;
    ctx.beginPath();ctx.moveTo(r.x,r.y);ctx.lineTo(r.x+r.w,r.y);ctx.lineTo(r.x+r.w-18,bottom);ctx.lineTo(r.x+18,bottom);ctx.closePath();ctx.fill();ctx.stroke();
    ctx.strokeStyle='#7d7054';ctx.lineWidth=3;
    for(let x=r.x+40;x<r.x+r.w-20;x+=105){ctx.beginPath();ctx.moveTo(x,r.y+20);ctx.lineTo(x+24,r.y+52);ctx.lineTo(x+8,Math.min(bottom,r.y+97));ctx.stroke();}
    ctx.fillStyle=palette[3];ctx.strokeStyle='#405c34';ctx.lineWidth=4;
    ctx.beginPath();ctx.moveTo(r.x,r.y+5);
    for(let x=r.x;x<r.x+r.w;x+=32){ctx.lineTo(x+12,r.y-8);ctx.lineTo(Math.min(x+32,r.x+r.w),r.y+2);}
    ctx.lineTo(r.x+r.w,r.y+15);ctx.lineTo(r.x,r.y+15);ctx.closePath();ctx.fill();ctx.stroke();
  }
}
