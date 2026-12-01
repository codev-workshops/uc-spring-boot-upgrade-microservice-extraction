import http from "http";
import https from "https";
import { NextApiRequest, NextApiResponse } from "next";

export const config = { api: { bodyParser: false } };

const BACKEND_URL = process.env.BACKEND_INTERNAL_URL || "http://localhost:8080";

export default function proxy(req: NextApiRequest, res: NextApiResponse) {
  return new Promise<void>((resolve) => {
    const target = new URL(
      req.url.replace(/^\/api(?=\/|\?|$)/, "") || "/",
      BACKEND_URL
    );
    const client = target.protocol === "https:" ? https : http;
    const headers = { ...req.headers, host: target.host };

    const upstream = client.request(
      target,
      { method: req.method, headers },
      (upstreamRes) => {
        res.writeHead(upstreamRes.statusCode || 502, upstreamRes.headers);
        upstreamRes.pipe(res);
        upstreamRes.on("end", resolve);
      }
    );
    upstream.on("error", () => {
      if (!res.headersSent) {
        res.status(502).json({ errors: { body: ["Backend unavailable"] } });
      } else {
        res.end();
      }
      resolve();
    });
    req.pipe(upstream);
  });
}
