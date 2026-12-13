import { resolveUpstreamBaseUrl } from "../../runtime/applicationRuntimeResolver.js";
import { request as httpRequest } from "http";
import { request as httpsRequest } from "https";
import { ENV } from "../../env.js";
const PAGING_API_UNAVAILABLE_PAYLOAD = {
    code: "paging_api_unavailable",
    message: "Paging API is unavailable from mobile-edge.",
};
export class PagingApiClient {
    baseUrl;
    timeoutMs;
    constructor(baseUrl = ENV.PAGING_API_BASE_URL, timeoutMs = ENV.PAGING_API_TIMEOUT_MS) {
        this.baseUrl = baseUrl;
        this.timeoutMs = timeoutMs;
    }
    get(path, forwardedHeaders = {}) {
        return this.request("GET", path, undefined, forwardedHeaders);
    }
    post(path, body, forwardedHeaders = {}) {
        return this.request("POST", path, body, forwardedHeaders);
    }
    async request(method, path, body, forwardedHeaders) {
        const baseUrl = await resolveUpstreamBaseUrl(forwardedHeaders, this.baseUrl);
        if ("" === baseUrl) {
            return this.unavailable();
        }
        let url;
        try {
            url = new URL(baseUrl.replace(/\/$/, "") + path);
        }
        catch {
            return this.unavailable();
        }
        const transport = "https:" === url.protocol ? httpsRequest : httpRequest;
        return await new Promise((resolve) => {
            const request = transport({
                method,
                hostname: url.hostname,
                port: url.port,
                path: `${url.pathname}${url.search}`,
                headers: {
                    accept: "application/json",
                    ...(undefined === body ? {} : { "content-type": "application/json" }),
                    ...forwardedHeaders,
                },
                timeout: this.timeoutMs,
            }, (response) => {
                const chunks = [];
                response.on("data", (chunk) => chunks.push(chunk));
                response.on("end", () => {
                    const status = response.statusCode || 502;
                    if (status >= 300 && status < 400) {
                        resolve(this.unavailable());
                        return;
                    }
                    const text = Buffer.concat(chunks).toString("utf8");
                    resolve({ status, body: this.parseResponseBody(text) });
                });
            });
            request.on("timeout", () => {
                try {
                    request.destroy();
                }
                catch {
                }
                resolve(this.unavailable());
            });
            request.on("error", () => resolve(this.unavailable()));
            if (undefined !== body)
                request.write(JSON.stringify(body));
            request.end();
        });
    }
    unavailable() {
        return { status: 503, body: PAGING_API_UNAVAILABLE_PAYLOAD };
    }
    parseResponseBody(text) {
        if ("" === text.trim())
            return {};
        try {
            return JSON.parse(text);
        }
        catch {
            return text;
        }
    }
}
