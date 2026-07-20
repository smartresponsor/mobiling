import { spawn } from "node:child_process";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { runDeviceGate } from "./device.mjs";

const root = path.dirname(fileURLToPath(import.meta.url));
const runtime = path.join(root, "runtime");
const lockFile = path.join(runtime, "watchdog.lock.json");
const latestFile = path.join(runtime, "latest.json");
let watcher;
let timer;
let busy = false;
let rerun = false;
let ownsLock = false;
const pending = new Set();

export async function startWatchdog() {
  if (watcher) return getWatchdogStatus();
  const config = json(path.join(root, "config", "android.json"));
  config.device = json(path.join(root, "config", "device.json"));
  const workspace = path.resolve(root, config.workspace);
  const watchRoot = path.resolve(workspace, config.watchRoot);
  fs.mkdirSync(path.join(runtime, "history"), { recursive: true });
  fs.mkdirSync(path.join(runtime, "raw"), { recursive: true });
  if (!lock()) return state("SKIPPED_SINGLETON_LOCKED");
  watcher = fs.watch(watchRoot, { recursive: true }, (_event, filename) => {
    if (typeof filename !== "string") return;
    const relative = filename.replaceAll("\\", "/");
    if (relative.split("/").some((part) => config.ignoredSegments.includes(part))) return;
    if (!config.extensions.includes(path.extname(relative).toLowerCase())) return;
    pending.add(relative);
    schedule(config, workspace);
  });
  watcher.on("error", (error) => report({
    status: "WATCH_ERROR", ok: false, error: String(error),
    repositoryChangesPerformed: false, approvalRequiredBeforeRepair: true
  }));
  report({
    status: "WATCHING", ok: true, watchRoot,
    repositoryChangesPerformed: false, approvalRequiredBeforeRepair: true
  });
  return state("STARTED");
}

export async function stopWatchdog() {
  if (timer) clearTimeout(timer);
  watcher?.close();
  watcher = undefined;
  unlock();
  return state("STOPPED");
}

export function getWatchdogStatus() {
  return state(watcher ? "WATCHING" : "STOPPED");
}

function schedule(config, workspace) {
  if (timer) clearTimeout(timer);
  timer = setTimeout(() => {
    timer = undefined;
    void pipeline(config, workspace);
  }, config.debounceMs);
}

async function pipeline(config, workspace) {
  if (busy) {
    rerun = true;
    return;
  }
  busy = true;
  const changed = [...pending].sort();
  pending.clear();
  try {
    const compile = await gradle(workspace, config.fastGate, "compile");
    if (!compile.ok) return buildReport(compile, changed, config);
    const assemble = await gradle(workspace, config.buildGate, "assemble");
    if (!assemble.ok) return buildReport(assemble, changed, config);
    const device = await runDeviceGate(workspace, runtime, config.device);
    buildReport(assemble, changed, config, device);
  } catch (error) {
    report({
      status: "WATCHDOG_INTERNAL_ERROR", ok: false, changedInput: changed,
      error: String(error), repositoryChangesPerformed: false,
      approvalRequiredBeforeRepair: true
    });
  } finally {
    busy = false;
    if (rerun || pending.size) {
      rerun = false;
      schedule(config, workspace);
    }
  }
}

function gradle(workspace, args, gate) {
  const cwd = path.join(workspace, "client", "android");
  const wrapper = path.join(cwd, "gradlew.bat");
  const started = Date.now();
  return new Promise((resolve) => {
    const child = spawn("cmd.exe", ["/d", "/s", "/c", "call", wrapper, ...args], {
      cwd, windowsHide: true, env: process.env
    });
    const output = [];
    child.stdout.on("data", (value) => output.push(value));
    child.stderr.on("data", (value) => output.push(value));
    child.on("error", (error) => resolve({
      ok: false, gate, command: args, exitCode: null,
      durationMs: Date.now() - started, raw: String(error)
    }));
    child.on("close", (code) => resolve({
      ok: code === 0, gate, command: args, exitCode: code,
      durationMs: Date.now() - started, raw: Buffer.concat(output).toString("utf8")
    }));
  });
}

function buildReport(result, changed, config, device = null) {
  const stamp = new Date().toISOString();
  const rawName = stamp.replaceAll(":", "-") + "-" + result.gate + ".log";
  fs.writeFileSync(path.join(runtime, "raw", rawName), result.raw, "utf8");
  const errors = [...new Set(result.raw.split(/\r?\n/u)
    .map((line) => line.trim())
    .filter((line) => /(?:^e: |\berror:|\bERROR\b|Compilation error)/u.test(line)))];
  report({
    status: result.ok ? "GREEN" : "RED", ok: result.ok, gate: result.gate,
    command: result.command, exitCode: result.exitCode, durationMs: result.durationMs,
    changedInput: changed, errorCount: errors.length,
    errors: errors.slice(0, 20).map((message) => ({ message })),
    rawLog: "raw/" + rawName,
    device,
    suggestedNextAction: result.ok ? "none" : "Review the first compiler error and request an explicit approved repair.",
    approvalMode: config.approvalMode, repositoryChangesPerformed: false,
    approvalRequiredBeforeRepair: !result.ok
  });
}

function report(value) {
  const full = {
    component: "Mobiling", watchdog: "mobiling-build-watchdog",
    generatedAt: new Date().toISOString(), ...value
  };
  const body = JSON.stringify(full, null, 2) + "\n";
  fs.writeFileSync(latestFile, body, "utf8");
  fs.writeFileSync(path.join(runtime, "history", full.generatedAt.replaceAll(":", "-") + ".json"), body, "utf8");
}

function lock() {
  fs.mkdirSync(runtime, { recursive: true });
  try {
    const fd = fs.openSync(lockFile, "wx");
    fs.writeFileSync(fd, JSON.stringify({ pid: process.pid, startedAt: new Date().toISOString() }));
    fs.closeSync(fd);
    ownsLock = true;
    return true;
  } catch (error) {
    if (error?.code !== "EEXIST") throw error;
    const owner = safeJson(lockFile);
    if (owner?.pid && alive(owner.pid)) return false;
    fs.rmSync(lockFile, { force: true });
    return lock();
  }
}

function unlock() {
  if (!ownsLock) return;
  fs.rmSync(lockFile, { force: true });
  ownsLock = false;
}

function alive(pid) {
  try { process.kill(Number(pid), 0); return true; } catch { return false; }
}
function json(file) { return JSON.parse(fs.readFileSync(file, "utf8")); }
function safeJson(file) { try { return json(file); } catch { return null; } }
function state(value) {
  return {
    ok: true, state: value, pid: process.pid, singleton: true,
    busy, pendingChangeCount: pending.size, latestReport: latestFile
  };
}
process.once("exit", unlock);
