import test from "node:test";
import assert from "node:assert/strict";
import {replyStatus} from "../src/notification-reply.mjs";

test("submitted is distinct from delivery and unknown never suggests resend",()=>{
  assert.equal(replyStatus({used:true,result:"submitted"}),"已提交给手机应用");
  assert.equal(replyStatus({used:true,result:"unknown"}),"结果未知，请在手机核对");
  for(const result of ["pending","submitted","unknown","failed","expired","locked","disabled","dismissed"]){
    const text=replyStatus({used:true,result});assert.ok(text);assert.doesNotMatch(text,/已送达|已收到|发送成功|重新发送/);
  }
});
test("unsupported or older snapshots preserve conservative feedback",()=>{
  assert.equal(replyStatus({used:false,result:"idle"}),"");
  assert.equal(replyStatus({used:true}),"操作已提交或失效");
  assert.equal(replyStatus({used:true,result:"future-unknown"}),"操作已提交或失效");
});
