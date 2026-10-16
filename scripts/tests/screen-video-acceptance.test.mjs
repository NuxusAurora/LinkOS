import {test} from 'node:test';
import assert from 'node:assert/strict';
import {longRun} from '../lib/screen-video-acceptance.mjs';
function samples(){return Array.from({length:21},(_,i)=>({pc:{phase:'streaming',recovering:false,received:i*900,inflight:2,buffered:50000},metrics:{at:i*30000,decoded:i*900,drawn:i*810,different:i*780,latencyMs:[10,20,25],errors:[],disposed:false,pending:2,maxQueue:1,maxPending:3},resources:{pcPrivateBytes:200000000,androidPssKiB:100000,handles:600,threads:60}}));}
test('local time and different pixels establish the full ten-minute gate',()=>{const s=samples();assert.equal(longRun(s).overall.differentFps,26);assert.throws(()=>longRun(s.slice(0,-1)),/shorter/);s[10].metrics.different=s[9].metrics.different;assert.throws(()=>longRun(s),/FPS/);});
test('reject growing resources, latency, and unbounded/terminal queues',()=>{for(const mode of ['memory','latency','queue','missing']){const s=samples();s.slice(-8).forEach(x=>{if(mode==='memory')x.resources.pcPrivateBytes+=100000000;if(mode==='latency')x.metrics.latencyMs=[250];if(mode==='queue')x.pc.inflight=5;if(mode==='missing')delete x.resources.androidPssKiB;});assert.throws(()=>longRun(s));}});
