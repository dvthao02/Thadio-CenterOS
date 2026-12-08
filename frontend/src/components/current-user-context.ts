"use client";

import { createContext, useContext } from "react";

import type { UserProfile } from "@/types/auth";

/** PortalGuard đã tải hồ sơ để kiểm phiên; khung giao diện đọc lại từ đây thay vì gọi API lần nữa. */
export const CurrentUserContext = createContext<UserProfile | null>(null);

export function useGuardedUser(): UserProfile | null {
  return useContext(CurrentUserContext);
}
