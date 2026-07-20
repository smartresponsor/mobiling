import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import test from "node:test";
import { fileURLToPath } from "node:url";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");

test("manifest and Android gates preserve the approval boundary", () => {
  const manifest = JSON.parse(fs.readFileSync(path.join(root, "manifest.json"), "utf8"));
  const config = JSON.parse(fs.readFileSync(path.join(root, "config", "android.json"), "utf8"));
  assert.equal(manifest.enabled, true);
  assert.equal(config.approvalMode, "required");
  assert.ok(config.ignoredSegments.includes("build"));
  assert.ok(config.ignoredSegments.includes(".gradle"));
  assert.equal(config.fastGate[0], ":app:compileDebugKotlin");
  assert.equal(config.buildGate[0], ":app:assembleDebug");
  const device = JSON.parse(fs.readFileSync(path.join(root, "config", "device.json"), "utf8"));
  assert.equal(device.enabled, true);
  assert.equal(device.applicationId, "app.mobiling.client");
  assert.equal(device.allowDataClear, false);
  assert.equal(device.allowUninstall, false);
  assert.equal(device.allowPermissionGrant, false);
  assert.equal(device.allowUiInput, false);
  assert.equal(device.serial, "14a7d7fc");
});
