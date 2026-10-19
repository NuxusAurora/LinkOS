import test from "node:test";
import assert from "node:assert/strict";
import {createNotificationCenter} from "../src/notification-center.mjs";
const item = (id="a",revision="1") => ({id,revision,app:"测试",title:"消息",text:"内容"});
const snapshot = (items,device="phone-a",ready=true) => ({device,ready,items});
test("a received revision alerts once; polling and action changes do not re-alert",()=>{
  const center=createNotificationCenter(),row=item();
  assert.deepEqual(center.sync(snapshot([row])),{unread:1,latest:row});
  assert.deepEqual(center.sync(snapshot([{...row,used:true}])),{unread:1,latest:null});
});
test("new revisions become unread and newest snapshot item is the preview",()=>{
  const center=createNotificationCenter();center.sync(snapshot([item()]));center.read();
  const updated=item("a","2"),newer=item("b");
  assert.deepEqual(center.sync(snapshot([newer,updated])),{unread:2,latest:newer});
});
test("viewing the notification pane marks current and arriving notifications read",()=>{
  const center=createNotificationCenter();center.sync(snapshot([item()]));center.read();
  assert.equal(center.sync(snapshot([item()])).unread,0);
  assert.equal(center.sync(snapshot([item("b"),item()]),true).unread,0);
});
test("removed notifications leave the unread count",()=>{
  const center=createNotificationCenter();center.sync(snapshot([item(),item("b")]));
  assert.deepEqual(center.sync(snapshot([item("b")])),{unread:1,latest:null});
  assert.deepEqual(center.sync(snapshot([])),{unread:0,latest:null});
});
test("switching phones cannot leak unread markers",()=>{
  const center=createNotificationCenter();center.sync(snapshot([item(),item("b")]));
  assert.deepEqual(center.sync(snapshot([],"phone-b")),{unread:0,latest:null});
  assert.equal(center.sync(snapshot([item()],"phone-b")).unread,1);
});
test("disconnect clears content even if a stale snapshot includes items",()=>{
  const center=createNotificationCenter();center.sync(snapshot([item()]));
  assert.deepEqual(center.sync(snapshot([item()],"phone-a",false)),{unread:0,latest:null});
  assert.equal(center.sync(snapshot([item()])).unread,1);
});
