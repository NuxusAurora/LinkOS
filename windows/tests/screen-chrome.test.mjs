import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
import ts from 'typescript';

const source=ts.transpileModule(readFileSync(new URL('../src/screen-chrome.ts',import.meta.url),'utf8'),{
  compilerOptions:{target:ts.ScriptTarget.ES2022,module:ts.ModuleKind.CommonJS}
}).outputText;
test('controls reappear on interaction, expire and release listeners/timer on unload',()=>{
  const events=new Map(),timers=new Map(); let next=0;
  const root={dataset:{},addEventListener:(key,fn)=>events.set(key,fn),removeEventListener:(key,fn)=>{assert.equal(events.get(key),fn);events.delete(key);}};
  const context={exports:{},setTimeout:fn=>{timers.set(++next,fn);return next;},clearTimeout:id=>timers.delete(id)};
  vm.runInNewContext(source,context);
  const dispose=context.exports.createViewerChrome(root);
  assert.equal(root.dataset.controls,'visible');
  const expire=()=>{const [id,fn]=[...timers][0];timers.delete(id);fn();};
  expire();assert.equal(root.dataset.controls,undefined);
  events.get('pointermove')();assert.equal(root.dataset.controls,'visible');
  events.get('pointermove')();assert.equal(timers.size,1);
  events.get('pointerleave')();assert.equal(root.dataset.controls,undefined);
  events.get('focusin')();assert.equal(root.dataset.controls,'visible');
  dispose();assert.equal(timers.size,0);assert.equal(events.size,0);
});
