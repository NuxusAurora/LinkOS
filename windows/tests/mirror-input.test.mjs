import test from 'node:test';import assert from 'node:assert/strict';
import {mirrorPoint,textChunks} from '../src/mirror-input.mjs';
test('maps the image only, with portrait/landscape letterboxing and resize',()=>{
  const box={left:10,top:20,width:600,height:600};
  assert.equal(mirrorPoint(box,100,200,100,300),null);
  assert.deepEqual(mirrorPoint(box,100,200,310,320),{x:500000,y:500000});
  assert.equal(mirrorPoint(box,200,100,300,30),null);
  assert.deepEqual(mirrorPoint(box,200,100,10,170),{x:0,y:0});
  assert.equal(mirrorPoint({...box,width:0},100,200,0,0),null);
});
test('UTF8 chunks round trip Chinese, ZWJ emoji and large pastes without splitting scalars',()=>{
  const value='中文🧑‍💻'.repeat(400);const chunks=textChunks(value);assert.equal(chunks.join(''),value);
  for(const chunk of chunks){assert.ok(new TextEncoder().encode(chunk).length<=2048);assert.equal(new TextDecoder('utf8',{fatal:true}).decode(new TextEncoder().encode(chunk)),chunk);}
});
