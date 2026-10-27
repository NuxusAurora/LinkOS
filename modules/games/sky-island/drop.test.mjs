import test from 'node:test';
import assert from 'node:assert/strict';
import {Arena, MAP, validateInput} from './engine.mjs';

const input=(seq,extra={})=>({seq,move:0,aim:0,fire:false,firePress:0,jump:0,use:0,reload:0,team:1,...extra});
test('drop capability preserves old snapshots and rejects invalid or regressing counters',()=>{
  assert.equal(validateInput(input(1)),true);
  assert.equal(validateInput(input(1,{drop:1})),true);
  assert.equal(validateInput(input(1,{drop:-1})),false);
  const a=new Arena();a.join('p');a.input('p',input(1));assert.equal(a.phone('p').dropSupported,true);
  assert.equal(a.input('p',input(2,{drop:1})),true);
  assert.equal(a.input('p',input(3,{drop:0})),false);
});
test('drop passes the current platform without bypassing the next platform',()=>{
  const a=new Arena();a.join('p');a.input('p',input(1));assert.equal(a.start(),true);
  const p=a.players[0];p.x=800;p.y=MAP.platforms[7].y;p.vy=0;
  a.input('p',input(2,{drop:1}));a.step(1/60);
  assert.ok(p.y>MAP.platforms[7].y);
  for(let i=0;i<40;i++){a.input('p',input(i+3,{drop:1}));a.step(1/60);}
  assert.equal(p.y,MAP.platforms[3].y);
});
test('a defeat consumes one life, respawns, and the last defeat ends the round',()=>{
  const a=new Arena(()=>.5);a.join('p');a.join('q');a.input('p',input(1));a.input('q',input(1,{team:2}));assert.equal(a.start(),true);
  const p=a.players[0];a.damage(p,1000);a.checkWinner();
  assert.equal(p.lives,4);assert.equal(p.hp,0);assert.equal(a.phase,'playing');
  for(let i=0;i<61;i++){for(const player of a.players)a.input(player.id,input(player.seq+1,{team:player.team}));a.step(1/60);}
  assert.equal(p.hp,100);assert.equal(p.lives,4);
  for(let i=0;i<4;i++){p.hp=100;a.damage(p,1000);}a.checkWinner();
  assert.equal(p.lives,0);assert.equal(a.phase,'ended');assert.equal(a.winner,2);
});
test('a jump can pass through a platform from below and land on it',()=>{
  const a=new Arena();a.join('p');a.input('p',input(1));a.start();
  const p=a.players[0];p.x=800;p.y=MAP.platforms[7].y+65;p.vy=-650;
  let above=false;
  for(let i=0;i<80;i++){a.input('p',input(i+2));a.step(1/60);if(p.y<MAP.platforms[7].y)above=true;}
  assert.equal(above,true);assert.equal(p.y,MAP.platforms[7].y);
});
test('a bullet hit knocks a surviving opponent away from the shot',()=>{
  const a=new Arena(()=>.5);a.join('p');a.join('q');a.input('p',input(1));a.input('q',input(1,{team:2}));a.start();
  const p=a.players[0],q=a.players[1];p.x=600;p.y=760;q.x=700;q.y=760;q.vx=0;q.vy=0;
  a.projectiles.push({kind:'bullet',x:670,y:736,vx:1300,vy:0,owner:'p',team:1,born:a.time,ttl:2,damage:20});
  a.step(1/60);assert.ok(q.hp<100);assert.ok(q.vx>0);assert.ok(q.vy<0);
});
