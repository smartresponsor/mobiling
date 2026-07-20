import { spawn } from "node:child_process";
import fs from "node:fs";
import path from "node:path";

export async function runDeviceGate(workspace, runtime, config) {
  const serial = String(process.env[config.serialEnvironment] || config.serial || "").trim();
  if (!config.enabled) return { status: "DEVICE_DISABLED", ok: true, executed: false };
  if (!serial) return blocked("DEVICE_SERIAL_REQUIRED", "Set an explicit approved device serial.");
  const devices = await adb(config, [], ["devices"]);
  if (!devices.ok) return blocked("ADB_UNAVAILABLE", devices.text);
  const deviceState = parseDeviceState(devices.text, serial);
  if (deviceState !== "device") {
    return blocked(deviceState === "unauthorized" ? "DEVICE_UNAUTHORIZED" : "DEVICE_NOT_READY", deviceState);
  }

  const apk = path.resolve(workspace, config.apk);
  if (!fs.existsSync(apk)) return blocked("APK_NOT_FOUND", apk);
  const stages = [];
  if (config.installAfterGreenBuild) {
    const install = await adb(config, serialArgs(serial), ["install", "-r", apk]);
    stages.push(stage("install", install));
    if (!install.ok) return failed("DEVICE_INSTALL_FAILED", serial, stages);
  }

  if (config.launchAfterInstall) {
    await adb(config, serialArgs(serial), ["logcat", "-c"]);
    const component = config.applicationId + "/" + config.activity;
    const launch = await adb(config, serialArgs(serial), ["shell", "am", "start", "-W", "-n", component]);
    stages.push(stage("launch", launch));
    if (!launch.ok) return failed("DEVICE_LAUNCH_FAILED", serial, stages);
    await delay(config.launchWaitMs);
  }

  const pid = await adb(config, serialArgs(serial), ["shell", "pidof", config.applicationId]);
  stages.push(stage("process", pid));
  const logcat = config.collectLogcat
    ? await adb(config, serialArgs(serial), ["logcat", "-d", "-v", "brief"])
    : { ok: true, code: 0, text: "" };
  const fatalLines = logcat.text.split(/\r?\n/u)
    .filter((line) => /FATAL EXCEPTION|AndroidRuntime|ANR in /u.test(line))
    .slice(0, 30);

  let screenshot = null;
  if (config.captureScreenshot) {
    screenshot = path.join(runtime, "device", "latest.png");
    fs.mkdirSync(path.dirname(screenshot), { recursive: true });
    const capture = await adb(config, serialArgs(serial), ["exec-out", "screencap", "-p"], true);
    stages.push({ name: "screenshot", ok: capture.ok, exitCode: capture.code });
    if (capture.ok) fs.writeFileSync(screenshot, capture.buffer);
  }

  const ok = pid.ok && pid.text.trim().length > 0 && fatalLines.length === 0;
  return {
    status: ok ? "DEVICE_GREEN" : "DEVICE_RED",
    ok,
    executed: true,
    serial,
    processId: pid.text.trim() || null,
    fatalCount: fatalLines.length,
    fatalLines,
    screenshot,
    stages,
    repositoryChangesPerformed: false,
    approvalRequiredBeforeRepair: !ok
  };
}

function adb(config, prefix, args, binary = false) {
  return new Promise((resolve) => {
    const child = spawn(config.adb, [...prefix, ...args], { windowsHide: true, env: process.env });
    const stdout = [];
    const stderr = [];
    let settled = false;
    child.stdout.on("data", (value) => stdout.push(value));
    child.stderr.on("data", (value) => stderr.push(value));
    child.on("error", (error) => {
      if (settled) return;
      settled = true;
      resolve({ ok: false, code: null, text: String(error), buffer: Buffer.alloc(0) });
    });
    child.on("close", (code) => {
      if (settled) return;
      settled = true;
      const out = Buffer.concat(stdout);
      const error = Buffer.concat(stderr).toString("utf8");
      resolve({
        ok: code === 0,
        code,
        text: binary ? error : out.toString("utf8") + error,
        buffer: out
      });
    });
  });
}

function parseDeviceState(output, serial) {
  for (const line of output.split(/\r?\n/u)) {
    const [candidate, state] = line.trim().split(/\s+/u);
    if (candidate === serial) return state || "unknown";
  }
  return "missing";
}
function serialArgs(serial) { return ["-s", serial]; }
function stage(name, result) {
  return { name, ok: result.ok, exitCode: result.code, output: result.text.trim().slice(0, 2000) };
}
function blocked(status, detail) {
  return {
    status, ok: false, executed: false, detail,
    repositoryChangesPerformed: false, approvalRequiredBeforeRepair: false
  };
}
function failed(status, serial, stages) {
  return {
    status, ok: false, executed: true, serial, stages,
    repositoryChangesPerformed: false, approvalRequiredBeforeRepair: true
  };
}
function delay(ms) { return new Promise((resolve) => setTimeout(resolve, ms)); }
