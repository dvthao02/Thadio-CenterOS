import type { Metadata } from "next";
import { Inter } from "next/font/google";

import { ClientErrorReporter } from "@/components/client-error-reporter";
import { PlatformMfaRedirect } from "@/components/platform-mfa-redirect";

import "./globals.css";

// Cùng phông với iOrder CMS; next/font tải sẵn lúc build và phục vụ từ chính ứng dụng.
const inter = Inter({ display: "swap", subsets: ["latin", "vietnamese"], variable: "--font-inter" });

export const metadata: Metadata = {
  title: {
    default: "ClassOS",
    template: "%s | ClassOS",
  },
  description: "Nền tảng quản lý lớp học và học phí",
};

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="vi" className={inter.variable}>
      <body>
        <ClientErrorReporter />
        <PlatformMfaRedirect />
        {children}
      </body>
    </html>
  );
}
