import type { NextConfig } from "next";

const backendUrl = process.env.CLASSOS_BACKEND_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  // Cho phép mở dev server qua admin.localhost / center.localhost / parent.localhost (mỗi cổng một tên miền con).
  allowedDevOrigins: ["*.localhost"],
  async rewrites() {
    return [
      {
        source: "/api/:path*",
        destination: `${backendUrl.replace(/\/$/, "")}/api/:path*`,
      },
    ];
  },
};

export default nextConfig;
