import {test} from "node:test";
import assert from "node:assert/strict";
import {connectionLabel,visibleTransport} from "../src/connection-presentation.mjs";
test("an optional Bluetooth startup failure does not replace an authenticated Wi-Fi status",()=>{
  const state={devices:[{connected:true,transport:"Wi-Fi"}],detail:"请先开启电脑蓝牙"};
  assert.equal(connectionLabel(state),"1 台设备已连接 · Wi-Fi");
  assert.equal(state.detail,"请先开启电脑蓝牙");
  assert.equal(connectionLabel({devices:[],detail:"信任存储不可用"}),"信任存储不可用");
});

test("authenticated network route is visible independently of the private business channel",()=>{
  const peer={connected:false,transport:null,network_transport:"中继"};
  assert.equal(visibleTransport(peer),"中继");
  assert.equal(connectionLabel({devices:[peer],detail:"等待连接"}),"1 台设备已连接 · 中继");
  assert.equal(peer.connected,false);
  assert.equal(visibleTransport({...peer,network_transport:"Wi-Fi"}),"Wi-Fi");
  assert.equal(visibleTransport({...peer,connected:true,transport:"蓝牙"}),"蓝牙");
  assert.equal(visibleTransport({...peer,network_transport:null}),null);
});
