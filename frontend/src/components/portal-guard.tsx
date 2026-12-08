"use client";

import { usePathname, useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";

import { ApiError } from "@/lib/api-error";
import { useCurrentUser } from "@/hooks/use-current-user";

import { CurrentUserContext } from "./current-user-context";
import { ErrorNotice } from "./error-notice";
import { Spinner } from "./ui/spinner";

/**
 * Guard này chỉ cải thiện UX. Cookie/redirect/ẩn nút ở frontend không phải ranh giới bảo mật;
 * Spring Boot vẫn phải xác thực phiên, membership và permission cho mọi endpoint.
 */
export function PortalGuard({ children }: { children: ReactNode }) {
  const router = useRouter();
  const pathname = usePathname();
  const { user, error, isLoading } = useCurrentUser();

  useEffect(() => {
    if (error instanceof ApiError && error.status === 401) {
      router.replace(`/login?returnTo=${encodeURIComponent(pathname)}`);
    }
  }, [error, pathname, router]);

  if (isLoading || (error instanceof ApiError && error.status === 401)) {
    return (
      <main className="grid min-h-screen place-items-center p-6">
        <Spinner label="Đang kiểm tra phiên đăng nhập" />
      </main>
    );
  }
  if (error) {
    return (
      <main className="mx-auto max-w-lg p-6 pt-24">
        <ErrorNotice error={error} />
      </main>
    );
  }
  return user ? <CurrentUserContext.Provider value={user}>{children}</CurrentUserContext.Provider> : null;
}
