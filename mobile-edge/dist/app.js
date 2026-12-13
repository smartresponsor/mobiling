import Fastify from "fastify";
import cors from "@fastify/cors";
import helmet from "@fastify/helmet";
import rateLimit from "@fastify/rate-limit";
import rawBody from "fastify-raw-body";
import { assertRuntimeEnv, ENV } from "./env.js";
import { traceMw } from "./middleware/trace.js";
import { M } from "./metrics.js";
import routeAdmin from "./routes/admin.js";
import routeApiKey from "./routes/apikey.js";
import routeAnalytic from "./routes/analytic.js";
import routeBackup from "./routes/backup.js";
import routeConfig from "./routes/config.js";
import routeCore from "./routes/core.js";
import routeEntitlement from "./routes/entitlement.js";
import routeFlag from "./routes/flag.js";
import routeHealth from "./routes/health.js";
import routeMobileAccess from "./routes/access/mobile.js";
import routeMobileAttachment from "./routes/attachment/mobile.js";
import routeMobileCart from "./routes/cart/mobile.js";
import routeMobileCatalog from "./routes/catalog/mobile.js";
import routeMobileCruding from "./routes/cruding/mobile.js";
import routeMobileCurrency from "./routes/currency/mobile.js";
import routeMobileLocale from "./routes/locale/mobile.js";
import routeMobileNavigationShell from "./routes/navigation/mobile.js";
import routeMobileMessageThread from "./routes/message/thread.js";
import routeMobileNotification from "./routes/notification/mobile.js";
import routeApplicationRuntime from "./routes/runtime/application.js";
import routeMobileSupport from "./routes/support/mobile.js";
import routeMobilePage from "./routes/page/mobile.js";
import routeMobileVendorPayout from "./routes/vendor/payout.js";
import routeMobileVendorProfile from "./routes/vendor/profile.js";
import routeMobileVendorRuntime from "./routes/vendor/runtime.js";
import routeMobileVendorStatement from "./routes/vendor/statement.js";
import routeMobileVendorSummary from "./routes/vendor/summary.js";
import routeMobileVendorTransaction from "./routes/vendor/transaction.js";
import routeMobileWallet from "./routes/wallet/mobile.js";
import routeMetrics from "./routes/metrics.js";
import routePush from "./routes/push.js";
import routeReceipt from "./routes/receipt.js";
import routeSecret from "./routes/secret.js";
import routeSession from "./routes/session.js";
import routeSync from "./routes/sync.js";
import routeWebhook from "./routes/webhook.js";
import { startRequeue } from "./worker/requeue.js";
assertRuntimeEnv();
const app = Fastify({ logger: true });
await app.register(helmet, { contentSecurityPolicy: false });
await app.register(cors, {
    origin(origin, callback) {
        const allowed = ENV.ALLOW_ORIGINS.includes("*") || !origin || ENV.ALLOW_ORIGINS.includes(origin);
        callback(null, allowed);
    },
});
await app.register(rateLimit, {
    global: false,
    max: ENV.RATE_MOBILE_RPM,
    timeWindow: "1 minute",
    keyGenerator: (request) => String(request.headers["x-api-key"] || request.ip),
});
await app.register(rawBody, { field: "rawBody", global: false, encoding: false, runFirst: true });
app.addHook("onRequest", async (request, reply) => {
    request.startedAt = Date.now();
    await traceMw(request, reply);
});
app.addHook("onSend", async (request, reply, payload) => {
    const duration = Date.now() - Number(request.startedAt || Date.now());
    await M.observe(String(request.routerPath || request.routeOptions?.url || request.url), reply.statusCode || 200, duration);
    return payload;
});
app.setErrorHandler((error, _request, reply) => {
    const status = Number(error.statusCode || 500);
    reply.status(status).send({ error: status >= 500 ? "internal_error" : error.message });
});
await routeHealth(app);
await routeMobileAccess(app);
await routeMobileAttachment(app);
await routeMobileCart(app);
await routeMobileCatalog(app);
await routeMobileCruding(app);
await routeMobileCurrency(app);
await routeMobileLocale(app);
await routeMobileNavigationShell(app);
await routeMobileMessageThread(app);
await routeMobileNotification(app);
await routeApplicationRuntime(app);
await routeMobileSupport(app);
await routeMobilePage(app);
await routeMobileVendorPayout(app);
await routeMobileVendorProfile(app);
await routeMobileVendorRuntime(app);
await routeMobileVendorSummary(app);
await routeMobileVendorStatement(app);
await routeMobileVendorTransaction(app);
await routeMobileWallet(app);
await routeSession(app);
await routeFlag(app);
await routeConfig(app);
await routeEntitlement(app);
await routePush(app);
await routeReceipt(app);
await routeAnalytic(app);
await routeSync(app);
await routeCore(app);
await routeApiKey(app);
await routeAdmin(app);
await routeBackup(app);
await routeWebhook(app);
await routeSecret(app);
await routeMetrics(app);
startRequeue();
try {
    await app.listen({ port: ENV.PORT, host: "0.0.0.0" });
    app.log.info({ port: ENV.PORT }, "mobile-edge listening");
}
catch (error) {
    app.log.error(error);
    process.exit(1);
}
