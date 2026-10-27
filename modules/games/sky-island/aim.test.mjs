import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {Arena,validateInput,aimTarget,aimAngle} from './engine.mjs';
import {PLAYER_COLORS,drawAim} from './aim.mjs';
const input=(more={})=>({seq:1,move:0,aim:0,fire:false,firePress:0,jump:0,use:0,reload:0,team:1,...more});
test('shared protocol vectors and all quadrants determine gun/shot direction',()=>{
 const v=JSON.parse(fs.readFileSync(new URL('../../../protocol/game-v1.json',import.meta.url))).aim_vectors;
 for(const row of v){const a=new Arena(()=>.5);a.join('one');const p=a.players[0];p.x=800;p.y=450;a.input('one',input({aimX:row.x,aimY:row.y}));assert.ok(Math.abs(aimAngle(p)-row.angle)<1e-7);a.shoot(p);const b=a.projectiles[0];assert.ok(Math.abs(Math.atan2(b.vy,b.vx)-row.angle)<1e-7);const t=aimTarget(p);assert.equal(t.x,Math.max(16,Math.min(1584,p.x+800*row.x)));assert.equal(t.y,Math.max(16,Math.min(884,p.y-24+450*row.y)));}
});
test('new coordinates reject missing partner, nonfinite, range and extra fields; legacy accepted',()=>{
 assert.ok(validateInput(input()));assert.ok(validateInput(input({aimX:0,aimY:1})));
 for(const row of [{aimX:0},{aimY:0},{aimX:NaN,aimY:0},{aimX:0,aimY:Infinity},{aimX:1.01,aimY:0},{aimX:0,aimY:-1.01},{aimX:0,aimY:0,extra:1}])assert.ok(!validateInput(input(row)));
});
test('target overlapping character never consumes ammo or creates a projectile',()=>{const a=new Arena();a.join('one');a.input('one',input({aimX:0,aimY:0}));const p=a.players[0];a.shoot(p);assert.equal(p.ammo,20);assert.equal(a.projectiles.length,0);assert.ok(Number.isFinite(aimAngle(p)));});
test('legacy controller and bot angles still fire normally',()=>{const a=new Arena(()=>.5);a.join('one');a.input('one',input({aim:Math.PI/2}));a.shoot(a.players[0]);assert.ok(Math.abs(a.projectiles[0].vx)<1e-6);assert.equal(a.projectiles[0].vy,1300);});
test('arena edge clips the target and keeps legacy gun direction unchanged',()=>{
 const p={x:1500,y:80,input:{aim:Math.PI/4}};let t=aimTarget(p);assert.ok(t.x<=1584&&t.y<=884);assert.ok(Math.abs(Math.atan2(t.dy,t.dx)-p.input.aim)<1e-9);assert.equal(aimAngle(p),p.input.aim);
 p.input={aim:0,aimX:1,aimY:-1};t=aimTarget(p);assert.equal(t.x,1584);assert.equal(t.y,16);assert.equal(aimAngle(p),Math.atan2(16-56,84));
});
test('P1-P4 are red blue green yellow and line/crosshair share player color and origin',()=>{
 assert.deepEqual(PLAYER_COLORS,['#e65353','#368be6','#43a755','#e9bf32']);
 for(let slot=0;slot<4;slot++){const calls=[];const c=new Proxy({},{set:(o,k,v)=>(calls.push([k,v]),o[k]=v,true),get:(o,k)=>o[k]??((...args)=>calls.push([k,...args]))});const p={slot,x:200,y:400,input:{aimX:.2,aimY:-.4,aim:0}};drawAim(c,p);assert.ok(calls.some(v=>v[0]==='strokeStyle'&&v[1]===PLAYER_COLORS[slot]));assert.ok(calls.some(v=>v[0]==='fillStyle'&&v[1]===PLAYER_COLORS[slot]));assert.ok(calls.some(v=>v[0]==='moveTo'&&v[1]===200&&v[2]===376));assert.ok(calls.some(v=>v[0]==='lineTo'&&v[1]===360&&v[2]===196));}
});

test('overlapping point preserves thrown items until a valid trajectory exists',()=>{for(const item of ['grenade','rpg']){const a=new Arena();a.join('one');const p=a.players[0];a.input('one',input({aimX:0,aimY:0}));p.item=item;a.use(p);assert.equal(p.item,item);assert.equal(a.projectiles.length,0);a.input('one',input({seq:2,aimX:.3,aimY:-.2}));a.use(p);assert.equal(p.item,null);assert.equal(a.projectiles.length,1);}});
