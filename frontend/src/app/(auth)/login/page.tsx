import type { Metadata } from "next";
import { headers } from "next/headers";
import Link from "next/link";

import { LoginForm } from "@/features/auth/login-form";
import { portalForHost } from "@/lib/portal";

export const metadata: Metadata = { title: "Đăng nhập" };

export default async function LoginPage() {
  // Trang quản trị ClassOS và trang phụ huynh không mời đăng ký trung tâm.
  const host = await headers();
  const portal = portalForHost(host.get("x-forwarded-host") ?? host.get("host"));
  return (
    <>
      <h1 className="text-2xl">Chào mừng trở lại</h1>
      <p className="mt-2 text-muted">Đăng nhập bằng email hoặc số điện thoại đã được cấp.</p>
      <div className="mt-8">
        <LoginForm />
      </div>
      {portal === null || portal === "management" ? (
        <p className="mt-6 text-sm">Trung tâm chưa dùng ClassOS? <Link className="ui-link" href="/register">Đăng ký dùng thử</Link></p>
      ) : null}
    </>
  );
}
