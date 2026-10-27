import test from 'node:test';
import assert from 'node:assert/strict';
import {Arena} from './engine.mjs';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {GameSound,SOUND_KINDS,SOUND_FILES} from './sound.mjs';

const input=(seq,extra={})=>({seq,move:0,aim:0,fire:false,firePress:0,jump:0,use:0,reload:0,team:1,...extra});
function arena(){const a=new Arena(()=>.5);a.join('p');a.input('p',input(1));a.start();a.drainSounds();return a;}
test('downloaded originals match the recorded provenance and are embedded by the static allowlist',()=>{
  const provenance=readFileSync(new URL('./audio/SOURCES.md',import.meta.url),'utf8');
  const routes=readFileSync(new URL('./src/main.rs',import.meta.url),'utf8');
  for(const file of Object.values(SOUND_FILES)){
    const bytes=readFileSync(new URL('./audio/'+file,import.meta.url));
    assert.ok(provenance.includes(createHash('sha256').update(bytes).digest('hex')),file);
    assert.ok(routes.includes('"/audio/'+file+'"'),file);assert.ok(bytes.length>1000&&bytes.length<1048576);
    assert.ok(['OggS','RIFF'].includes(bytes.toString('ascii',0,4)),file);
  }
});
test('successful shots make one sound; rate limit, empty magazine and overlap stay silent',()=>{
  const a=arena(),p=a.players[0];
  assert.equal(a.shoot(p),true);assert.deepEqual(a.drainSounds(),[{kind:'rifle',x:p.x}]);
  a.shoot(p);assert.equal(a.drainSounds().length,0);
  p.shotAt=0;p.ammo=0;a.shoot(p);assert.equal(a.drainSounds().length,0);
  p.ammo=20;p.input={...p.input,aimX:0,aimY:0};a.shoot(p);assert.equal(a.drainSounds().length,0);assert.equal(p.ammo,20);
});
test('jump and reload sound once per accepted action, not each held input frame',()=>{
  const a=arena();a.input('p',input(2,{jump:1,reload:1}));a.step(1/60);
  assert.deepEqual(a.drainSounds().map(s=>s.kind),['jump','reload']);
  a.step(1/60);assert.equal(a.drainSounds().length,0);
  a.input('p',input(3,{jump:2,reload:1}));a.step(1/60);assert.deepEqual(a.drainSounds().map(s=>s.kind),['jump']);
  a.input('p',input(4,{jump:3,reload:1}));a.step(1/60);assert.equal(a.drainSounds().length,0);
});
test('item, damage, explosion and round transitions emit their actual outcomes',()=>{
  const a=arena(),p=a.players[0];p.item='medical';a.use(p);assert.equal(a.drainSounds().length,0);
  a.damage(p,30);a.use(p);assert.deepEqual(a.drainSounds().map(s=>s.kind),['hit','heal']);
  a.explode({x:1500,y:100,owner:'p',team:1,radius:100,damage:100});assert.equal(a.drainSounds()[0].kind,'explode');
  p.item='machinegun';a.use(p);a.use(p);assert.deepEqual(a.drainSounds().map(s=>s.kind),['equip']);
  p.lives=1;a.damage(p,1000);a.checkWinner();assert.deepEqual(a.drainSounds().map(s=>s.kind),['eliminate','end']);
  a.checkWinner();assert.equal(a.drainSounds().length,0);a.lobby();a.start();assert.deepEqual(a.drainSounds().map(s=>s.kind),['start']);
});
test('engine queue is bounded and draining never replays old events',()=>{
  const a=arena();for(let n=0;n<1000;n++)a.sound('jump');assert.equal(a.drainSounds().length,64);assert.deepEqual(a.drainSounds(),[]);
});
function context(){
  const c={state:'suspended',destination:{},sources:[],resume:async()=>{c.state='running';},suspend:async()=>{c.state='suspended';},close:async()=>{c.state='closed';}};
  const node=()=>({connect(){},disconnect(){this.disconnected=true;}});
  c.createDynamicsCompressor=()=>({...node(),...Object.fromEntries(['threshold','knee','ratio','attack','release'].map(k=>[k,{value:0}]))});
  c.createGain=()=>({...node(),gain:{value:0}});c.createStereoPanner=()=>({...node(),pan:{value:0}});
  c.decodeAudioData=async()=>({duration:1});c.createBufferSource=()=>{const s={...node(),start(){this.started=true;},stop(){this.stopped=true;}};c.sources.push(s);return s;};return c;
}
const asset=async()=>({ok:true,arrayBuffer:async()=>new ArrayBuffer(100)});
test('autoplay, mute, background and close discard effects and release active sources',async()=>{
  const c=context(),s=new GameSound(()=>c,asset),events=[{kind:'rifle',x:800}];
  s.play(events);assert.equal(c.sources.length,0);assert.equal(await s.unlock(),true);s.play(events);assert.equal(c.sources.length,1);
  s.setEnabled(false);assert.equal(c.sources[0].stopped,true);assert.equal(s.active.size,0);s.play(events);assert.equal(c.sources.length,1);
  s.setEnabled(true);await s.unlock();s.play(events);s.setVisible(false);assert.equal(s.active.size,0);s.play(events);assert.equal(c.sources.length,2);
  s.setVisible(true);await s.unlock();s.play(events);s.close();assert.equal(c.state,'closed');assert.equal(s.active.size,0);assert.equal(await s.unlock(),false);
});
test('polyphony is bounded, ended sources detach, audio failure leaves engine playable',async()=>{
  const c=context(),s=new GameSound(()=>c,asset);await s.unlock();s.play(Array.from({length:100},()=>({kind:'explode',x:0})));assert.equal(s.active.size,24);
  c.sources[0].onended();assert.equal(s.active.size,23);assert.ok(c.sources[0].disconnected);s.close();
  const broken=new GameSound(()=>{throw Error('unavailable');});assert.equal(await broken.unlock(),false);broken.play([{kind:'jump',x:1}]);
  const a=arena();a.step(1/60);assert.equal(a.phase,'playing');
});
test('failed downloads do not enable audio; closing during decode cannot restore cached buffers',async()=>{
  const failed=new GameSound(context,async()=>({ok:false}));assert.equal(await failed.unlock(),false);assert.equal(failed.problem,true);failed.close();
  const c=context();let finish;const pending=new Promise(ok=>{finish=ok;});c.decodeAudioData=()=>pending;
  const s=new GameSound(()=>c,asset),unlock=s.unlock();await new Promise(ok=>setImmediate(ok));s.close();finish({duration:1});
  assert.equal(await unlock,false);assert.equal(s.buffers.size,0);assert.equal(s.abort.signal.aborted,true);
});
