// game-v1: character-relative point, normalized by half the 1600x900 arena.
export const PLAYER_COLORS=Object.freeze(['#e65353','#368be6','#43a755','#e9bf32']);
export function aimTarget(p){
 const point=Number.isFinite(p.input.aimX);
 let dx=point?p.input.aimX*800:Math.cos(p.input.aim)*280;
 let dy=point?p.input.aimY*450:Math.sin(p.input.aim)*280;
 if(!point){const scale=Math.max(0,Math.min(1,dx>0?(1584-p.x)/dx:dx<0?(16-p.x)/dx:1,dy>0?(884-(p.y-24))/dy:dy<0?(16-(p.y-24))/dy:1));dx*=scale;dy*=scale;return {x:p.x+dx,y:p.y-24+dy,distance:Math.hypot(dx,dy),dx,dy};}
 const x=Math.max(16,Math.min(1584,p.x+dx)),y=Math.max(16,Math.min(884,p.y-24+dy));
 const ax=x-p.x,ay=y-(p.y-24);return {x,y,distance:Math.hypot(ax,ay),dx:ax,dy:ay};
}
export function aimAngle(p){if(!Number.isFinite(p.input.aimX))return p.input.aim;const t=aimTarget(p);return t.distance>=8?Math.atan2(t.dy,t.dx):p.input.aim;}
export function drawAim(ctx,p){
 const t=aimTarget(p);ctx.save();ctx.strokeStyle=PLAYER_COLORS[p.slot];ctx.fillStyle=PLAYER_COLORS[p.slot];
 ctx.lineWidth=2;ctx.globalAlpha=.65;ctx.setLineDash([7,5]);ctx.beginPath();ctx.moveTo(p.x,p.y-24);ctx.lineTo(t.x,t.y);ctx.stroke();
 ctx.globalAlpha=1;ctx.setLineDash([]);ctx.beginPath();ctx.arc(t.x,t.y,9,0,Math.PI*2);ctx.stroke();
 ctx.beginPath();ctx.moveTo(t.x-15,t.y);ctx.lineTo(t.x+15,t.y);ctx.moveTo(t.x,t.y-15);ctx.lineTo(t.x,t.y+15);ctx.stroke();
 ctx.beginPath();ctx.arc(t.x,t.y,3,0,Math.PI*2);ctx.fill();ctx.font='bold 13px system-ui';ctx.textAlign='left';ctx.fillText(`P${p.slot+1}`,t.x+13,t.y-12);ctx.restore();
}
