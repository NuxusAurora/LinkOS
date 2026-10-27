// Presentation only: all movement, aim and health values come from the arena.
export function drawFighter(ctx,p,color,angle,time){
  if(p.hp<=0)return;
  const stride=Math.sin(time*16)*Math.min(5,Math.abs(p.vx)/60);
  ctx.save();ctx.translate(p.x,p.y);ctx.globalAlpha=p.connected?1:.35;
  ctx.lineWidth=3;ctx.strokeStyle='#202723';ctx.lineJoin='round';
  ctx.fillStyle='#253238';
  for(const [x,y] of [[-10,stride],[3,-stride]]){ctx.beginPath();ctx.roundRect(x,-12,9,12+Math.max(0,y),3);ctx.fill();ctx.stroke();}
  ctx.fillStyle=color;ctx.beginPath();ctx.roundRect(-12,-27,24,18,6);ctx.fill();ctx.stroke();
  ctx.fillStyle='#f2d5a9';ctx.beginPath();ctx.arc(0,-35,11,0,Math.PI*2);ctx.fill();ctx.stroke();
  ctx.fillStyle=color;ctx.beginPath();ctx.ellipse(0,-40,12,6,0,Math.PI,Math.PI*2);ctx.lineTo(15,-38);ctx.lineTo(-12,-38);ctx.closePath();ctx.fill();ctx.stroke();
  const facing=Math.cos(angle)>=0?1:-1;
  ctx.fillStyle='#202723';ctx.beginPath();ctx.arc(facing*5,-35,2,0,Math.PI*2);ctx.fill();
  ctx.save();ctx.translate(0,-24);ctx.rotate(angle);
  const heavy=['heavy','sniper','longshot','cannon','marksman'].includes(p.weapon);
  const length=heavy?42:31;
  ctx.fillStyle='#606d6b';ctx.beginPath();ctx.roundRect(8,-5,length,10,3);ctx.fill();ctx.stroke();
  ctx.fillStyle='#a99166';ctx.fillRect(10,4,9,8);ctx.strokeRect(10,4,9,8);
  ctx.fillStyle='#f2d5a9';ctx.beginPath();ctx.arc(12,1,5,0,Math.PI*2);ctx.fill();ctx.stroke();ctx.restore();
  ctx.fillStyle='#203226';ctx.fillRect(-22,-57,44,6);ctx.fillStyle=color;ctx.fillRect(-21,-56,42*p.hp/100,4);
  ctx.font='bold 17px system-ui';ctx.textAlign='center';ctx.fillStyle='#fff9df';ctx.strokeStyle='#26372b';ctx.lineWidth=4;ctx.strokeText(`P${p.slot+1}`,0,-65);ctx.fillText(`P${p.slot+1}`,0,-65);
  ctx.restore();
}
