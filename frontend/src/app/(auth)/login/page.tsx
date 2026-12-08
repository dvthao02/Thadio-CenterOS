import type { Metadata } from "next";

import { LoginForm } from "@/features/auth/login-form";

export const metadata: Metadata = { title: "Đăng nhập" };

export default function LoginPage() {
  return (
    <>
      <h1 className="text-2xl">Chào mừng trở lại</h1>
      <p className="mt-2 text-muted">Đăng nhập bằng email hoặc số điện thoại đã được cấp.</p>
      <div className="mt-8">
        <LoginForm />
      </div>
    </>
  );
}
