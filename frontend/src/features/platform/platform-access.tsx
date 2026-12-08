"use client";

import Link from "next/link";
import { createContext, useContext, useEffect, useState, type ReactNode } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { LogoutButton } from "@/components/logout-button";
import { Alert } from "@/components/ui/alert";
import { Spinner } from "@/components/ui/spinner";
import { getPlatformPermissions } from "@/services/auth-service";
import { PLATFORM_TENANT_READ } from "@/types/auth";

const PlatformPermissionsContext = createContext<string[]>([]);

/** Chỉ để ẩn/hiện chức năng; backend vẫn kiểm quyền ở mọi request. */
export function usePlatformPermission(permission: string): boolean {
  return useContext(PlatformPermissionsContext).includes(permission);
}

export function usePlatformPermissions(): string[] {
  return useContext(PlatformPermissionsContext);
}

export function PlatformAccessGate({ children }: { children: ReactNode }) {
  const [permissions, setPermissions] = useState<string[]>();
  const [error, setError] = useState<unknown>();

  useEffect(() => {
    let isMounted = true;
    getPlatformPermissions()
      .then((value) => {
        if (isMounted) setPermissions(value);
      })
      .catch((reason: unknown) => {
        if (isMounted) setError(reason);
      });
    return () => {
      isMounted = false;
    };
  }, []);

  if (error) {
    return (
      <main className="mx-auto max-w-lg p-6 pt-24">
        <ErrorNotice error={error} />
      </main>
    );
  }
  if (!permissions) {
    return (
      <main className="grid min-h-screen place-items-center p-6">
        <Spinner label="Đang kiểm tra quyền quản trị" />
      </main>
    );
  }
  if (!permissions.includes(PLATFORM_TENANT_READ)) {
    return (
      <main className="mx-auto max-w-lg p-6 pt-24">
        <Alert tone="danger">Tài khoản này không có quyền vào Admin Portal.</Alert>
        <div className="mt-4 flex flex-wrap items-center gap-3">
          <Link className="ui-link" href="/select-organization">Vào trang quản lý trung tâm</Link>
          <LogoutButton />
        </div>
      </main>
    );
  }
  return <PlatformPermissionsContext.Provider value={permissions}>{children}</PlatformPermissionsContext.Provider>;
}
