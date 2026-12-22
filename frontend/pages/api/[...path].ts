import http from "http";
import https from "https";
import { NextApiRequest, NextApiResponse } from "next";
import { pipeline } from "stream";

export const config = { api: { bodyParser: false } };

const BACKEND_URL = (
  process.env.BACKEND_INTERNAL_URL || "http://localhost:8080"
).replace(/\/+$/, "");

const toBackendUrl = (requestUrl: string): URL => {
  const path = requestUrl.replace(/^\/api(?=\/|\?|$)/, "");
  // Concatenate instead of resolving so paths like `//other-host` stay on the backend.
  return new URL(BACKEND_URL + (path.startsWith("/") ? path : `/${path}`));
};

const proxy = (req: NextApiRequest, res: NextApiResponse): Promise<void> =>
  new Promise((resolve) => {
    const target = toBackendUrl(req.url);
    const client = target.protocol === "https:" ? https : http;
    const headers = { ...req.headers, host: target.host };

    const upstream = client.request(
      target,
      { method: req.method, headers },
      (upstreamRes) => {
        res.writeHead(upstreamRes.statusCode || 502, upstreamRes.headers);
        pipeline(upstreamRes, res, () => resolve());
      }
    );
    upstream.on("error", () => {
      if (!res.headersSent) {
        res.status(502).json({ errors: { body: ["Backend unavailable"] } });
      } else {
        res.destroy();
      }
      resolve();
    });
    req.pipe(upstream);
  });

export default proxy;
