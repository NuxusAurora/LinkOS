import {test} from "node:test";
import assert from "node:assert/strict";
import {connectionLabel} from "../src/connection-presentation.mjs";
test("an optional Bluetooth startup failure does not replace an authenticated Wi-Fi status",()=>{
  const state={devices:[{connected:true,transport:"Wi-Fi"}],detail:"请先开启电脑蓝牙"};
  assert.equal(connectionLabel(state),"1 台设备已连接 · Wi-Fi");
  assert.equal(state.detail,"请先开启电脑蓝牙");
  assert.equal(connectionLabel({devices:[],detail:"信任存储不可用"}),"信任存储不可用");
});
