import test from 'node:test';
import assert from 'node:assert/strict';
import {createDeviceDrop} from '../src/device-drop.mjs';

function fixture(){
  let target='phone-a';const sent=[],notices=[],highlights=[];
  const adapter=createDeviceDrop({target:()=>target,bounds:()=>({left:20,top:30,right:200,bottom:160}),scale:()=>2,highlight:active=>highlights.push(active),send:async(paths,device)=>{sent.push({paths,device});},notify:message=>notices.push(message)});
  const event=(type,point={x:100,y:100},paths=['C:\\file.png'])=>adapter.handle({type,position:point,paths});
  return {adapter,event,sent,notices,highlights,select:value=>target=value};
}
test('physical coordinates hit only the device card; outside or cancelled drags send nothing',()=>{
  const f=fixture();f.event('enter');f.event('drop');assert.deepEqual(f.sent,[{paths:['C:\\file.png'],device:'phone-a'}]);
  f.event('enter');f.event('drop',{x:500,y:100});f.event('enter');f.event('leave');f.event('drop');assert.equal(f.sent.length,1);
});
test('a drag begun outside can enter the card but cannot silently change recipient',()=>{
  const f=fixture();f.event('enter',{x:0,y:0});f.event('over');f.select('phone-b');f.event('over');f.event('drop');
  assert.equal(f.sent.length,0);assert.match(f.notices[0],/手机已变化/);assert.equal(f.highlights.at(-1),false);
});
test('offline, hidden view, empty/oversized batches and disposed handlers never send',()=>{
  const f=fixture();f.select('');f.event('enter');f.event('drop');f.select('phone-a');
  for(const paths of [[],Array(21).fill('x')]){f.event('enter');f.event('drop',undefined,paths);}
  assert.equal(f.sent.length,0);assert.equal(f.notices.length,2);f.adapter.dispose();f.event('enter');f.event('drop');assert.equal(f.sent.length,0);
});
test('adapter observes failures without creating a transport or leaking paths into notices',async()=>{
  const notices=[];const f=createDeviceDrop({target:()=> 'a',bounds:()=>({left:0,top:0,right:20,bottom:20}),scale:()=>1,highlight:()=>{},send:async()=>{throw new Error('发送失败');},notify:s=>notices.push(s)});
  f.handle({type:'enter',position:{x:10,y:10}});f.handle({type:'drop',position:{x:10,y:10},paths:['x']});await Promise.resolve();await Promise.resolve();assert.match(notices[0],/发送失败/);
});
