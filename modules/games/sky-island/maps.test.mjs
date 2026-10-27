import test from 'node:test';
import assert from 'node:assert/strict';
import {Arena,MAPS,RULES} from './engine.mjs';
const input=(seq)=>({seq,move:0,aim:0,fire:false,firePress:0,jump:0,use:0,reload:0,team:1});
test('maps stay within bounds, have reachable platforms and valid pickups',()=>{
  assert.equal(MAPS.length,10);
  const rise=RULES.jumpSpeed**2/RULES.gravity,gapMax=RULES.speed*2*RULES.jumpSpeed/RULES.gravity;
  for(const map of MAPS){
    const seen=new Set([0]);
    for(let pass=0;pass<map.platforms.length;pass++)for(const i of [...seen])for(let j=0;j<map.platforms.length;j++){
      const a=map.platforms[i],b=map.platforms[j];const gap=Math.max(0,a.x-b.x-b.w,b.x-a.x-a.w);
      if(a.y-b.y<=rise&&gap<=gapMax)seen.add(j);
    }
    assert.equal(seen.size,map.platforms.length,map.name);
    for(const p of map.platforms)assert.ok(p.x>=0&&p.x+p.w<=RULES.width&&p.y>0&&p.y<RULES.height,map.name);
    for(const box of map.pickups)assert.ok(map.platforms.some(p=>box.x>=p.x&&box.x<=p.x+p.w&&Math.abs(box.y+30-p.y)<1),map.name);
  }
});
test('map selection is limited to lobby and isolated between arenas',()=>{
  const a=new Arena(),b=new Arena();assert.equal(a.setMap(2),true);assert.equal(a.map,MAPS[2]);assert.equal(b.map,MAPS[0]);
  assert.equal(a.setMap(-1),false);assert.equal(a.setMap(99),false);a.join('p');a.input('p',input(1));a.start();
  assert.equal(a.setMap(3),false);assert.equal(a.map,MAPS[2]);assert.equal(a.pickups.length,MAPS[2].pickups.length);
});
test('returning to lobby cancels a live round before selecting a new map',()=>{
  const a=new Arena();a.join('p');a.input('p',input(1));a.start();a.shoot(a.players[0]);
  assert.ok(a.projectiles.length);assert.equal(a.lobby(),true);assert.equal(a.projectiles.length,0);assert.equal(a.sounds.length,0);assert.equal(a.phase,'waiting');assert.equal(a.setMap(5),true);
});
