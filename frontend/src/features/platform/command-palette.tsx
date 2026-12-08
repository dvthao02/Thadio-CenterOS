"use client";

import { useRouter } from "next/navigation";
import { type KeyboardEvent, useEffect, useRef, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Dialog } from "@/components/ui/dialog";
import { listAccounts } from "@/services/account-service";
import { listTenants } from "@/services/tenant-service";
import { PLATFORM_TENANT_READ, PLATFORM_USER_MANAGE } from "@/types/auth";

import { usePlatformPermission } from "./platform-access";

type Result = { href: string; label: string; hint: string };

/** So khớp không phân biệt hoa thường và dấu tiếng Việt: gõ "goi" ra "Gói dịch vụ". */
export function foldVietnamese(value: string): string {
  return value.normalize("NFD").replace(/[̀-ͯ]/g, "").replace(/đ/gi, "d").toLowerCase();
}

/** Ctrl+K: nhảy đến một trang, một trung tâm hoặc một tài khoản. */
export function CommandPalette({ pages }: { pages: { href: string; label: string }[] }) {
  const [isOpen, setIsOpen] = useState(false);

  useEffect(() => {
    const open = (event: globalThis.KeyboardEvent) => {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === "k") {
        event.preventDefault();
        setIsOpen(true);
      }
    };
    window.addEventListener("keydown", open);
    return () => window.removeEventListener("keydown", open);
  }, []);

  return (
    <>
      <button type="button" className="ui-topbar__chip" onClick={() => setIsOpen(true)} aria-keyshortcuts="Control+K">
        <span>Tìm nhanh</span>
        <small className="hidden sm:inline">Ctrl K</small>
      </button>
      {isOpen ? <Search pages={pages} onClose={() => setIsOpen(false)} /> : null}
    </>
  );
}

function Search({ pages, onClose }: { pages: { href: string; label: string }[]; onClose: () => void }) {
  const router = useRouter();
  const canSeeCenters = usePlatformPermission(PLATFORM_TENANT_READ);
  const canSeeAccounts = usePlatformPermission(PLATFORM_USER_MANAGE);
  const [query, setQuery] = useState("");
  const [remote, setRemote] = useState<{ query: string; results: Result[] }>();
  const [error, setError] = useState<unknown>();
  const [selected, setSelected] = useState(0);
  const term = query.trim();
  const inputRef = useRef<HTMLInputElement>(null);

  // Hộp thoại tự đưa focus vào nút Đóng khi mở; effect này chạy sau đó nên trả focus về ô tìm.
  useEffect(() => inputRef.current?.focus(), []);

  useEffect(() => {
    if (term.length < 2) return;
    let active = true;
    // Chờ gõ xong rồi mới hỏi máy chủ.
    const timer = setTimeout(() => {
      Promise.all([
        canSeeCenters ? listTenants({ q: term, size: 5 }) : undefined,
        canSeeAccounts ? listAccounts({ q: term, size: 5 }) : undefined,
      ])
        .then(([centers, accounts]) => {
          if (!active) return;
          setError(undefined);
          setRemote({
            query: term,
            results: [
              ...(centers?.items ?? []).map((item) => ({ href: `/platform/tenants/${item.id}`, label: item.name, hint: `Trung tâm · ${item.slug}` })),
              ...(accounts?.items ?? []).map((item) => ({ href: `/platform/accounts/${item.id}`, label: item.displayName, hint: `Tài khoản · ${item.email ?? item.phone ?? ""}` })),
            ],
          });
        })
        .catch((failure) => { if (active) setError(failure); });
    }, 250);
    return () => { active = false; clearTimeout(timer); };
  }, [term, canSeeCenters, canSeeAccounts]);

  const needle = foldVietnamese(term);
  const results: Result[] = [
    ...pages.filter((page) => foldVietnamese(page.label).includes(needle)).map((page) => ({ ...page, hint: "Trang" })),
    ...(remote && remote.query === term ? remote.results : []),
  ];
  const active = Math.min(selected, Math.max(results.length - 1, 0));

  function go(result: Result) {
    onClose();
    router.push(result.href);
  }

  function onKeyDown(event: KeyboardEvent) {
    if (event.key === "ArrowDown" || event.key === "ArrowUp") {
      event.preventDefault();
      const step = event.key === "ArrowDown" ? 1 : -1;
      setSelected(results.length ? (active + step + results.length) % results.length : 0);
    } else if (event.key === "Enter" && results[active]) {
      event.preventDefault();
      go(results[active]);
    }
  }

  return (
    <Dialog variant="center" title="Tìm nhanh" onClose={onClose}>
      <input
        ref={inputRef}
        className="w-full"
        aria-label="Tìm trang, trung tâm, tài khoản"
        placeholder="Tên trang, trung tâm, người, số điện thoại"
        maxLength={100}
        value={query}
        onChange={(event) => { setQuery(event.target.value); setSelected(0); }}
        onKeyDown={onKeyDown}
      />
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      <ul className="mt-3 max-h-[50vh] overflow-y-auto" aria-label="Kết quả">
        {results.map((result, index) => (
          <li key={result.href}>
            <button
              type="button"
              aria-current={index === active ? "true" : undefined}
              className={`flex w-full flex-wrap items-baseline justify-between gap-2 rounded-md px-3 py-2 text-left ${index === active ? "bg-primary text-white" : ""}`}
              onMouseEnter={() => setSelected(index)}
              onClick={() => go(result)}
            >
              <span className="font-semibold">{result.label}</span>
              <span className="text-xs">{result.hint}</span>
            </button>
          </li>
        ))}
      </ul>
      {results.length === 0 ? <p className="text-sm text-muted">{term.length >= 2 && remote?.query !== term ? "Đang tìm…" : "Không thấy kết quả."}</p> : null}
    </Dialog>
  );
}
