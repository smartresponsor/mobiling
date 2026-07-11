import { readFile, stat } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

const edgeRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const repoRoot = path.resolve(edgeRoot, "..");
const failures = [];

function fail(message) {
  failures.push(message);
}

async function readText(relativePath) {
  return readFile(path.join(repoRoot, relativePath), "utf8");
}

async function readJson(relativePath) {
  return JSON.parse(await readText(relativePath));
}

async function exists(relativePath) {
  try {
    await stat(path.join(repoRoot, relativePath));
    return true;
  } catch {
    return false;
  }
}

function routeKey(methodAndPath) {
  return methodAndPath.trim().replace(/\s+/g, " ");
}

function routePath(methodAndPath) {
  const [, pathValue] = routeKey(methodAndPath).split(" ");
  return pathValue ?? methodAndPath;
}

function countByStatus(capabilities) {
  return capabilities.reduce((counts, capability) => {
    counts[capability.status] = (counts[capability.status] ?? 0) + 1;
    return counts;
  }, {});
}

function requireString(capability, field) {
  if (typeof capability[field] !== "string" || capability[field].trim() === "") {
    fail(`${capability.key} is missing ${field}.`);
    return false;
  }

  return true;
}

async function requireFile(capability, field) {
  if (!capability[field]) {
    fail(`${capability.key} is marked covered but has no ${field}.`);
    return;
  }

  if (!await exists(capability[field])) {
    fail(`${capability.key} ${field} does not exist: ${capability[field]}.`);
  }
}

async function requireRouteSource(capability, field) {
  if (!capability[field]) {
    return;
  }

  const routeFile = capability.mobileEdgeRouteFile;
  if (!routeFile || !await exists(routeFile)) {
    fail(`${capability.key} cannot verify ${field}; missing mobileEdgeRouteFile.`);
    return;
  }

  const source = await readText(routeFile);
  const expectedPath = routePath(capability[field]);

  if (!source.includes(`"${expectedPath}"`) && !source.includes(`'${expectedPath}'`)) {
    fail(`${capability.key} ${field} ${expectedPath} is not implemented in ${routeFile}.`);
  }
}

function requireNavigationRenderable(capability, androidResolver, iosResolver) {
  const route = capability.navigationRoute;
  if (!route) {
    fail(`${capability.key} is marked covered but has no navigationRoute.`);
    return;
  }

  if (!androidResolver.includes(`route == "${route}"`) && !androidResolver.includes(`"${route}" ->`)) {
    fail(`${capability.key} navigation route ${route} is not known to Android MobileRouteResolver.`);
  }

  if (!iosResolver.includes(`case "${route}"`)) {
    fail(`${capability.key} navigation route ${route} is not known to iOS MobileRouteResolver.`);
  }

  if (!androidResolver.includes(`MobileRoute.Vendor`) && route.startsWith("vendor/")) {
    fail(`${capability.key} Android resolver no longer exposes Vendor routes.`);
  }

  if (!iosResolver.includes(".vendor") && route.startsWith("vendor")) {
    fail(`${capability.key} iOS resolver no longer exposes Vendor routes.`);
  }
}

function requireExplicitGap(capability) {
  if (["missing", "partial"].includes(capability.status)) {
    if (!capability.nextIteration) {
      fail(`${capability.key} is ${capability.status} but has no nextIteration.`);
    }

    if (!Array.isArray(capability.missingEvidence) || capability.missingEvidence.length === 0) {
      fail(`${capability.key} is ${capability.status} but has no missingEvidence.`);
    }
  }

  if (["operator_only", "external_owner"].includes(capability.status) && !capability.exclusionReason) {
    fail(`${capability.key} is ${capability.status} but has no exclusionReason.`);
  }
}

const coverage = await readJson("mobile-edge/contract/vendoring-business-coverage.json");
const mobileRoutes = await readJson("mobile-edge/contract/mobile-route-contract.json");
const upstreamRoutes = await readJson("mobile-edge/contract/mobile-upstream-contract.json");
const androidResolver = await readText("client/android/app/src/main/java/app/mobiling/client/navigation/MobileRouteResolver.kt");
const iosResolver = await readText("client/ios/App/Navigation/MobileRouteResolver.swift");

const allowedStatuses = new Set(coverage.policy?.statusValues ?? []);
const declaredMobileRoutes = new Set((mobileRoutes.routes ?? []).map((route) => routeKey(`${route.method} ${route.path}`)));
const declaredUpstreamRoutes = new Set((upstreamRoutes.routes ?? []).map((route) => route.mobileRoute ? routeKey(route.mobileRoute) : null).filter(Boolean));

if (coverage.owner !== "Mobiling") {
  fail("Vendoring business coverage owner must be Mobiling.");
}

if (coverage.upstreamOwner !== "Vendoring") {
  fail("Vendoring business coverage upstreamOwner must be Vendoring.");
}

if (!Array.isArray(coverage.capabilities) || coverage.capabilities.length < 20) {
  fail("Vendoring business coverage must enumerate all major mobile business capabilities, not only current screens.");
}

const keys = new Set();
for (const capability of coverage.capabilities ?? []) {
  if (!capability.key) {
    fail("Every Vendoring coverage capability must have a key.");
    continue;
  }

  if (keys.has(capability.key)) {
    fail(`Duplicate Vendoring coverage capability key: ${capability.key}.`);
  }
  keys.add(capability.key);

  if (!allowedStatuses.has(capability.status)) {
    fail(`${capability.key} has unsupported status: ${capability.status}.`);
  }

  requireExplicitGap(capability);

  if (capability.status !== "covered") {
    continue;
  }

  requireString(capability, "mobileRole");

  if (capability.mobileEdgeRoute) {
    const route = routeKey(capability.mobileEdgeRoute);
    if (!declaredMobileRoutes.has(route)) {
      fail(`${capability.key} mobileEdgeRoute is not declared in mobile-route-contract: ${route}.`);
    }
    if (!declaredUpstreamRoutes.has(route) && capability.key !== "vendor.attachment.generic_handoff") {
      fail(`${capability.key} mobileEdgeRoute is not declared in mobile-upstream-contract: ${route}.`);
    }
    await requireRouteSource(capability, "mobileEdgeRoute");
  }

  for (const field of ["androidGateway", "androidUseCase", "androidScreen", "iosGateway", "iosUseCase", "iosScreen"]) {
    if (capability[field]) {
      await requireFile(capability, field);
    }
  }

  if (capability.navigationRoute) {
    requireNavigationRenderable(capability, androidResolver, iosResolver);
  }
}

const counted = countByStatus(coverage.capabilities ?? []);
const summary = coverage.summary ?? {};
const expected = {
  covered: summary.covered,
  partial: summary.partial,
  missing: summary.missing,
  operator_only: summary.operatorOnly,
  external_owner: summary.externalOwner,
};

for (const [status, expectedCount] of Object.entries(expected)) {
  if (typeof expectedCount === "number" && (counted[status] ?? 0) !== expectedCount) {
    fail(`Vendoring business coverage summary mismatch for ${status}: expected ${expectedCount}, got ${counted[status] ?? 0}.`);
  }
}

if (failures.length > 0) {
  console.error("Vendoring business coverage guard failed:");
  for (const failure of failures) {
    console.error(` - ${failure}`);
  }
  process.exit(1);
}

console.log(`Vendoring business coverage guard passed: ${coverage.capabilities.length} capabilities; ${counted.covered ?? 0} covered, ${counted.partial ?? 0} partial, ${counted.missing ?? 0} missing.`);
