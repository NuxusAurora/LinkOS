import {test} from "node:test";
import assert from "node:assert/strict";
import {createPeerContext} from "../src/peer-context.mjs";
const phone=(id,connected=false)=>({device_id:id,device_name:id,connected});
test("selection stays explicit across reconnects and only falls back when removed",()=>{
  const context=createPeerContext();
  context.update([phone("offline"),phone("online",true)]);assert.equal(context.snapshot().selected,"online");
  context.select("offline");context.update([phone("offline"),phone("online",true)]);assert.equal(context.snapshot().selected,"offline");
  const recipient=context.snapshot().selected;
  context.select("online");assert.equal(recipient,"offline");
  context.update([phone("online",true)]);assert.equal(context.snapshot().selected,"online");
  context.select("untrusted");assert.equal(context.snapshot().selected,"online");
});
test("subscribers share one immutable selection and dispose without leaking updates",()=>{
  const context=createPeerContext();const chat=[],tools=[];
  const unsubscribe=context.subscribe(state=>chat.push(state.selected));context.subscribe(state=>tools.push(state.selected));
  const input=[phone("a",true),phone("b",true)];context.update(input);context.select("b");
  assert.deepEqual(chat,tools);assert.equal(context.snapshot().selected,"b");
  input[1].device_name="changed externally";assert.equal(context.snapshot().devices[1].device_name,"b");
  assert.throws(()=>{context.snapshot().devices[0].connected=false;},TypeError);
  unsubscribe();context.select("a");assert.equal(chat.at(-1),"b");assert.equal(tools.at(-1),"a");
});
