import { type Express } from "express";
import http from "node:http";
import https from "node:https";

// Express의 body parser보다 먼저 등록하여 PDF multipart 본문을 그대로 전달합니다.
export function registerBackendProxy(app: Express, backendUrl = process.env.BACKEND_URL || "http://127.0.0.1:8080") {
  const backend = new URL(backendUrl);
  if (!["http:", "https:"].includes(backend.protocol)) throw new Error("BACKEND_URL must use http or https");
  app.use("/api/backend", (req, res) => {
    const target = new URL(backend);
    const separator = req.url.indexOf("?");
    target.pathname = backend.pathname.replace(/\/$/, "") + "/api" + (separator < 0 ? req.url : req.url.slice(0, separator));
    target.search = separator < 0 ? "" : req.url.slice(separator);
    const headers = { ...req.headers, host: target.host };
    delete headers.cookie;
    const upstream = (target.protocol === "https:" ? https : http).request(target, {
      method: req.method, headers,
    }, response => {
      res.status(response.statusCode || 502);
      for (const [name, value] of Object.entries(response.headers)) {
        if (value !== undefined && !["connection", "transfer-encoding", "set-cookie"].includes(name))
          res.setHeader(name, value);
      }
      response.on("error", () => res.destroy());
      response.pipe(res);
    });
    upstream.setTimeout(300_000, () => upstream.destroy(new Error("Backend timeout")));
    upstream.on("error", () => {
      if (res.headersSent) res.destroy();
      else res.status(502).json({ code: "BACKEND_UNAVAILABLE", message: "백엔드 서버에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요." });
    });
    req.on("aborted", () => upstream.destroy());
    res.on("close", () => { if (!res.writableEnded) upstream.destroy(); });
    req.pipe(upstream);
  });
}
