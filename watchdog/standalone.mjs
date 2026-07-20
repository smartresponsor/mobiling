import { startWatchdog, stopWatchdog } from "./index.mjs";

const result = await startWatchdog();
console.log(JSON.stringify(result, null, 2));
for (const signal of ["SIGINT", "SIGTERM"]) {
  process.on(signal, async () => {
    await stopWatchdog();
    process.exit(0);
  });
}
