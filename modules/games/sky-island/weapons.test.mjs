import test from 'node:test';
import assert from 'node:assert/strict';
import {Arena} from './engine.mjs';
import {WEAPONS} from './weapons.mjs';

const input=(seq,extra={})=>({seq,move:0,aim:0,fire:false,firePress:0,jump:0,use:0,reload:0,team:1,...extra});
function game(random=()=>.5){const a=new Arena(random);a.join('p');a.input('p',input(1));a.start();return a;}
test('weapon crates equip a profile and refill without sharing state',()=>{
  const a=game(()=>0),b=game(),p=a.players[0],box=a.pickups.find(x=>x.kind==='weapon');
  p.x=box.x;p.y=box.y+22;a.step(1/60);
  assert.equal(p.weapon,'rapid');assert.equal(b.players[0].weapon,'rifle');assert.equal(p.ammo,20);assert.ok(box.ready>a.time);
  assert.equal(a.phone('p').weapon,'rapid');
});
test('each profile provides a bounded primary and secondary with cooldown',()=>{
  assert.equal(Object.keys(WEAPONS).length,21);
  for(const name of Object.keys(WEAPONS)){
    const a=game(),p=a.players[0];p.weapon=name;p.x=500;p.y=760;
    assert.equal(a.shoot(p),true);assert.equal(a.projectiles[0].damage,WEAPONS[name].damage);assert.equal(a.projectiles.length,WEAPONS[name].pellets??1);
    const n=a.projectiles.length;assert.equal(a.secondary(p),true);assert.ok(a.projectiles.length>n);
    assert.equal(a.secondary(p),false);
  }
});
test('secondary control works without an item and legacy items still use their action',()=>{
  const a=game(),p=a.players[0];a.input('p',input(2,{use:1}));a.step(1/60);
  assert.ok(a.projectiles.some(b=>b.kind==='grenade'));
  p.item='medical';p.hp=50;a.input('p',input(3,{use:2}));a.step(1/60);
  assert.equal(p.hp,100);assert.equal(p.item,null);
});
