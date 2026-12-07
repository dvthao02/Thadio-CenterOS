import type { Metadata } from "next";

import { PlatformMfaRedirect } from "@/components/platform-mfa-redirect";

import "./globals.css";

export const metadata: Metadata = {
  title: {
    default: "ClassOS",
    template: "%s | ClassOS",
  },
  description: "Nền tảng quản lý lớp học và học phí",
};

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="vi">
      <body>
        <PlatformMfaRedirect />
        {children}
      </body>
    </html>
  );
}
