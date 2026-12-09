"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";

import { logout } from "@/services/auth-service";

import { Button, IconButton } from "./ui/button";

/** `iconOnly` cho đầu trang hẹp trên điện thoại. */
export function LogoutButton({ iconOnly = false }: { iconOnly?: boolean } = {}) {
  const router = useRouter();
  const [isLoading, setIsLoading] = useState(false);

  async function signOut() {
    setIsLoading(true);
    try {
      await logout();
    } finally {
      router.replace("/login");
      router.refresh();
    }
  }

  const label = isLoading ? "Đang đăng xuất…" : "Đăng xuất";
  return iconOnly
    ? <IconButton icon="logout" label={label} disabled={isLoading} onClick={() => void signOut()} />
    : <Button variant="ghost" icon="logout" disabled={isLoading} onClick={() => void signOut()}>{label}</Button>;
}
