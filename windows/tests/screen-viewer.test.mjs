// UI concurrency regression only: no devices, sockets or rendered-image evidence.
import {test} from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import vm from "node:vm";
import ts from "typescript";

const source=ts.transpileModule(readFileSync(new URL("../src/screen-viewer.ts",import.meta.url),"utf8"),{
  compilerOptions:{target:ts.ScriptTarget.ES2022,module:ts.ModuleKind.ES2022}
}).outputText.replace(/^import .*;\s*$/gm,"").replace(/^export \{\};?\s*$/gm,"");
const flush=async()=>{for(let n=0;n<8;n++)await Promise.resolve();};
function setup(){
  const elements=new Map(),timers=[],events={},requests=[];
  for(const key of ["#screen-image","#screen-empty","#screen-state","#screen-stop","#screen-fullscreen","h1"]){
    elements.set(key,{hidden:false,disabled:false,textContent:"",removeAttribute(name){delete this[name];}});
  }
  const invoke=cmd=>cmd==="screen_frame"?new Promise((resolve,reject)=>requests.push({resolve,reject})):Promise.resolve();
  vm.runInNewContext(source,{
    invoke,isTauri:()=>true,createViewerChrome:()=>()=>{},URLSearchParams,location:{search:"?id="+"a".repeat(32)},
    document:{querySelector:key=>elements.get(key)},
    window:{addEventListener:(name,fn)=>events[name]=fn},
    setTimeout:fn=>{timers.push(fn);return timers.length;},clearTimeout:()=>{}
  });
  return {elements,timers,events,requests};
}
const frame=sequence=>({id:"a".repeat(32),name:"",phase:"streaming",detail:"frame",sequence,preview:"test-payload"});
for(const reject of [false,true])test(`stop discards late polling ${reject?"failure":"frame"}`,async()=>{
  const s=setup(),image=s.elements.get("#screen-image"),status=s.elements.get("#screen-state");
  s.requests.shift().resolve(frame(0));await flush();assert.equal(image.hidden,false);
  s.timers.shift()();assert.equal(s.requests.length,1);
  await s.elements.get("#screen-stop").onclick();assert.equal(image.hidden,true);assert.equal(image.src,undefined);
  const pending=s.requests.shift();reject?pending.reject(Error("delayed failure")):pending.resolve(frame(1));
  await flush();assert.equal(image.hidden,true);assert.equal(image.src,undefined);assert.equal(status.textContent,"电脑已停止投屏");assert.equal(s.timers.length,0);
});
test("unload discards an outstanding frame and stops polling",async()=>{
  const s=setup();s.events.beforeunload();s.requests.shift().resolve(frame(0));await flush();
  assert.equal(s.elements.get("#screen-image").hidden,true);assert.equal(s.timers.length,0);
});
