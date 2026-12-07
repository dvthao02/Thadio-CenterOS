import type { Metadata } from "next";

import { LoginForm } from "@/features/auth/login-form";

export const metadata: Metadata = { title: "Đăng nhập" };

export default function LoginPage() {
  return (
    <>
      <h1 className="text-3xl font-black tracking-tight">Chào mừng trở lại</h1>
      <p className="mt-2 text-slate-600">Đăng nhập bằng email hoặc số điện thoại đã được cấp.</p>
      <div className="mt-8">
        <LoginForm />
      </div>
    </>
  );
}
