import type { Metadata } from "next";

import { AccountList } from "@/features/platform/account-list";

export const metadata: Metadata = { title: "Tài khoản" };

export default function AccountsPage() { return <AccountList />; }
