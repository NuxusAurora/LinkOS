
// Bots produce the exact same input as a phone. No teleporting, extra ammunition or damage.
export function botInput(arena, player, {map:MAP,rules:RULES,hitTime}) {
  const old=player.input;
  const input={seq:player.seq+1,team:player.team,move:0,aim:old.aim,fire:false,firePress:old.firePress,jump:old.jump,use:old.use,reload:old.reload};
  if(arena.phase!=='playing'||player.hp<=0)return input;
  const targets=arena.players.filter(p=>p.connected&&p.hp>0&&p.team!==player.team);
  targets.sort((a,b)=>Math.hypot(a.x-player.x,a.y-player.y)-Math.hypot(b.x-player.x,b.y-player.y));
  const target=targets[0];if(!target)return input;
  const dx=target.x-player.x,dy=target.y-player.y;
  input.aim=Math.atan2(dy,dx);
  const blocked=MAP.platforms.some(r=>hitTime(player.x,player.y-24,dx,dy,r)!==null);
  input.fire=!blocked&&Math.abs(dx)<1000;
  // Move toward a useful reachable ledge when the enemy is above us.
  let goal=target.x;
  if(dy < -70) {
    const ledges=MAP.platforms.filter(r=>r.y<player.y-20&&r.y>=player.y-390);
    ledges.sort((a,b)=>Math.abs(a.x+a.w/2-target.x)+Math.abs(a.x+a.w/2-player.x)*.65-(Math.abs(b.x+b.w/2-target.x)+Math.abs(b.x+b.w/2-player.x)*.65));
    if(ledges[0])goal=Math.max(ledges[0].x+25,Math.min(ledges[0].x+ledges[0].w-25,player.x));
  }
  const gap=goal-player.x;input.move=Math.abs(gap)>50?Math.sign(gap):0;
  if(player.x<50)input.move=1;if(player.x>RULES.width-50)input.move=-1;
  const obstacle=MAP.platforms.some(r=>player.y>r.y+2&&player.y-44<r.y+r.h&&Math.abs((input.move>0?r.x:r.x+r.w)-player.x)<70);
  const edge=!MAP.platforms.some(r=>Math.abs(r.y-player.y)<4&&player.x+input.move*75>r.x&&player.x+input.move*75<r.x+r.w);
  if(arena.time>=(player.botJumpAt??0)&&player.jumps>0&&(dy< -65||obstacle||edge)) {
    if(player.jumps===2||player.vy> -100){input.jump++;player.botJumpAt=arena.time+.3;}
  }
  if(player.ammo<1&&player.spare>0&&player.reloadUntil===0)input.reload++;
  if(player.item==='medical'?player.hp<=60:player.item==='machinegun'?player.machineUntil===0:player.item&&Math.abs(dx)<650&&!blocked)input.use++;
  if(player.ammo===0&&player.spare===0){const crates=arena.pickups.filter(p=>p.kind==='ammo'&&p.ready<=arena.time).sort((a,b)=>Math.hypot(a.x-player.x,a.y-player.y)-Math.hypot(b.x-player.x,b.y-player.y));if(crates[0])input.move=Math.sign(crates[0].x-player.x);}
  return input;
}
