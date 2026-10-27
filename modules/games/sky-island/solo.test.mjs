import test from 'node:test';
import assert from 'node:assert/strict';
import {Arena} from './engine.mjs';
const input=(seq=1,more={})=>({seq,move:0,aim:0,fire:false,firePress:0,jump:0,use:0,reload:0,team:1,...more});
test('one fresh phone starts without a bot and stays in play',()=>{
 const a=new Arena(()=>.5);assert.equal(a.canStart(),false);a.join('solo');assert.equal(a.start(),false);
 a.input('solo',input());assert.equal(a.canStart(),true);assert.equal(a.start(),true);assert.equal(a.solo,true);assert.equal(a.players.length,1);assert.equal(a.players.some(p=>p.bot),false);
 for(let n=2;n<182;n++){a.input('solo',input(n,{fire:true,jump:n===2?1:1}));a.step(1/60);assert.equal(a.phase,'playing');assert.equal(a.winner,null);}
 assert.ok(a.players[0].ammo<20);assert.equal(a.canStart(),false);
});
test('solo death ends the round and can restart without bots',()=>{
 const a=new Arena();a.join('solo');a.input('solo',input());a.start();a.players[0].lives=1;a.damage(a.players[0],100);a.step(1/60);
 assert.equal(a.phase,'ended');assert.equal(a.winner,0);a.input('solo',input(2));assert.equal(a.start(),true);assert.equal(a.players[0].hp,100);assert.equal(a.phase,'playing');
});
test('solo disconnect ends the round, lobby clears mode, stale input never starts',()=>{
 const a=new Arena();a.join('solo');a.input('solo',input());a.time=1;assert.equal(a.canStart(),false);a.input('solo',input(2));assert.equal(a.start(),true);
 a.leave('solo');assert.equal(a.phase,'ended');assert.equal(a.winner,0);a.lobby();assert.equal(a.solo,false);assert.equal(a.players.length,0);assert.equal(a.start(),false);
});
test('two phones still need distinct teams and retain multiplayer victory',()=>{
 const a=new Arena();a.join('a');a.join('b');a.input('a',input());a.input('b',input());assert.equal(a.canStart(),false);
 a.input('b',input(2,{team:2}));assert.equal(a.start(),true);assert.equal(a.solo,false);a.players[1].lives=1;a.damage(a.players[1],100);a.step(1/60);assert.equal(a.phase,'ended');assert.equal(a.winner,1);
});
