"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";

import { logout } from "@/services/auth-service";

import { Button } from "./ui/button";

export function LogoutButton() {
  const router = useRouter();
  const [isLoading, setIsLoading] = useState(false);

  return (
    <Button
      variant="ghost"
      disabled={isLoading}
      onClick={async () => {
        setIsLoading(true);
        try {
          await logout();
        } finally {
          router.replace("/login");
          router.refresh();
        }
      }}
    >
      {isLoading ? "Đang đăng xuất…" : "Đăng xuất"}
    </Button>
  );
}
