"use client";

import { useRouter } from "next/navigation";
import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { ApiError, getFriendlyErrorMessage } from "@/lib/api-error";
import { portalForHost } from "@/lib/portal";
import { getMe, listMemberships, login, logout, resolveLandingPath } from "@/services/auth-service";

export function LoginForm() {
  const router = useRouter();
  const [identifier, setIdentifier] = useState("");
  const [password, setPassword] = useState("");
  const [mfaCode, setMfaCode] = useState("");
  const [isMfaStep, setIsMfaStep] = useState(false);
  const [mfaError, setMfaError] = useState<unknown>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!identifier.trim() || !password || (isMfaStep && !mfaCode.trim())) return;
    setError(undefined);
    setMfaError(undefined);
    setIsLoading(true);
    try {
      await login({ identifier: identifier.trim(), password, ...(isMfaStep ? { mfaCode: mfaCode.trim() } : {}) });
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
      if (reason instanceof ApiError && reason.code === "MFA_REQUIRED") {
        setIsMfaStep(true);
        setMfaCode("");
        setError(undefined);
        setIsLoading(false);
        return;
      }
      if (isMfaStep && reason instanceof ApiError && reason.code === "INVALID_MFA_CODE") {
        setMfaError(reason);
        setIsLoading(false);
        return;
      }
      setError(reason);
      setIsLoading(false);
    }
  }

  function returnToCredentials() {
    setIsMfaStep(false);
    setMfaCode("");
    setMfaError(undefined);
    setError(undefined);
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
          disabled={isLoading || isMfaStep}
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
          disabled={isLoading || isMfaStep}
        />
      </div>
      {isMfaStep ? (
        <div>
          <label htmlFor="mfa-code" className="mb-2 block text-sm font-semibold text-slate-800">
            Mã xác thực
          </label>
          <Input
            id="mfa-code"
            name="mfaCode"
            type="text"
            inputMode="numeric"
            autoComplete="one-time-code"
            autoFocus
            maxLength={32}
            required
            value={mfaCode}
            onChange={(event) => {
              setMfaCode(event.target.value);
              setMfaError(undefined);
            }}
            disabled={isLoading}
            aria-invalid={mfaError ? true : undefined}
            aria-describedby={mfaError ? "mfa-code-error mfa-code-hint" : "mfa-code-hint"}
          />
          <p id="mfa-code-hint" className="mt-2 text-xs leading-5 text-slate-600">
            Nhập mã 6 số từ ứng dụng xác thực, hoặc một mã khôi phục
          </p>
          {mfaError ? <p id="mfa-code-error" role="alert" className="mt-2 text-sm font-semibold text-red-700">{getFriendlyErrorMessage(mfaError)}</p> : null}
        </div>
      ) : null}
      {error ? <ErrorNotice error={error} /> : null}
      <Button type="submit" className="w-full" disabled={isLoading || !identifier.trim() || !password || (isMfaStep && !mfaCode.trim())}>
        {isLoading ? "Đang đăng nhập…" : isMfaStep ? "Xác minh và đăng nhập" : "Đăng nhập"}
      </Button>
      {isMfaStep ? <Button type="button" variant="ghost" className="w-full" onClick={returnToCredentials} disabled={isLoading}>Quay lại</Button> : null}
      <p className="text-center text-xs leading-5 text-slate-500">
        ClassOS không lưu mật khẩu hoặc token phiên trong trình duyệt. Phiên đăng nhập được backend quản lý bằng cookie HttpOnly.
      </p>
    </form>
  );
}
