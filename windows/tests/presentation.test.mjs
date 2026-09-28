import { test } from "node:test";
import assert from "node:assert/strict";
import { nameError, phaseLabel, isActive } from "../src/presentation.mjs";

test("BLE names use byte limits and reject blank/control input", () => {
  assert.equal(nameError("我的电脑"), "");
  assert.equal(nameError("My PC"), "");
  for (const invalid of ["", "   ", "我的电脑呀", "PC\n", "x\u0085", "1234567890123"]) assert.notEqual(nameError(invalid), "");
});
test("only confirmed advertising is labelled as broadcasting", () => {
  assert.equal(phaseLabel("advertising"), "正在广播");
  assert.notEqual(phaseLabel("starting"), "正在广播");
  assert.notEqual(phaseLabel("waiting"), "正在广播");
  assert.equal(isActive("waiting"), true);
  assert.equal(isActive("error"), false);
});
