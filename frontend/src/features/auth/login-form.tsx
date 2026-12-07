"use client";

import { useRouter } from "next/navigation";
import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { portalForHost } from "@/lib/portal";
import { getMe, listMemberships, login, logout, resolveLandingPath } from "@/services/auth-service";

export function LoginForm() {
  const router = useRouter();
  const [identifier, setIdentifier] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!identifier.trim() || !password) return;
    setError(undefined);
    setIsLoading(true);
    try {
      await login({ identifier: identifier.trim(), password });
      const [user, memberships] = await Promise.all([getMe(), listMemberships()]);
      const portal = portalForHost(window.location.host);
      let landing: string;
      try {
        landing = await resolveLandingPath(user, memberships, portal);
      } catch (reason) {
        // Đăng nhập đúng nhưng không thuộc cổng này: thu hồi phiên vừa tạo để không để lại phiên thừa.
        await logout().catch(() => undefined);
        throw reason;
      }
      router.replace(landing);
      router.refresh();
    } catch (reason) {
      setError(reason);
      setIsLoading(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-5" noValidate>
      <div>
        <label htmlFor="identifier" className="mb-2 block text-sm font-semibold text-slate-800">
          Email hoặc số điện thoại
        </label>
        <Input
          id="identifier"
          name="identifier"
          type="text"
          autoComplete="username"
          inputMode="email"
          maxLength={254}
          required
          value={identifier}
          onChange={(event) => setIdentifier(event.target.value)}
          disabled={isLoading}
          placeholder="ban@example.com hoặc 090…"
        />
      </div>
      <div>
        <label htmlFor="password" className="mb-2 block text-sm font-semibold text-slate-800">
          Mật khẩu
        </label>
        <Input
          id="password"
          name="password"
          type="password"
          autoComplete="current-password"
          maxLength={1024}
          required
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          disabled={isLoading}
        />
      </div>
      {error ? <ErrorNotice error={error} /> : null}
      <Button type="submit" className="w-full" disabled={isLoading || !identifier.trim() || !password}>
        {isLoading ? "Đang đăng nhập…" : "Đăng nhập"}
      </Button>
      <p className="text-center text-xs leading-5 text-slate-500">
        ClassOS không lưu mật khẩu hoặc token phiên trong trình duyệt. Phiên đăng nhập được backend quản lý bằng cookie HttpOnly.
      </p>
    </form>
  );
}
