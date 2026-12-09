"use client";

import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { Pager } from "@/components/ui/pager";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDateTime } from "@/lib/utils";
import { listErrors } from "@/services/diagnostics-service";
import type { PageResponse } from "@/types/api";
import { PLATFORM_DIAGNOSTICS_READ } from "@/types/auth";
import type { ErrorItem, ErrorSource, ErrorStatus } from "@/types/diagnostics";

import { ErrorDetail } from "./error-detail";
import { ERROR_SOURCE, ERROR_STATUS } from "./error-presenter";
import { usePlatformPermission } from "./platform-access";

export function ErrorList() {
  const canView = usePlatformPermission(PLATFORM_DIAGNOSTICS_READ);
  const [status, setStatus] = useState<ErrorStatus | "">("OPEN");
  const [source, setSource] = useState<ErrorSource | "">("");
  const [term, setTerm] = useState("");
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(0);
  const [viewing, setViewing] = useState<ErrorItem>();
  const [result, setResult] = useState<PageResponse<ErrorItem>>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);

  const load = useCallback(async () => {
    setIsLoading(true);
    setError(undefined);
    try {
      setResult(await listErrors({ status, source, query, page }));
    } catch (failure) {
      setError(failure);
    } finally {
      setIsLoading(false);
    }
  }, [status, source, query, page]);

  useEffect(() => {
    if (!canView) return;
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canView, load]);

  function search(event: FormEvent) {
    event.preventDefault();
    setPage(0);
    // Mã hỗ trợ có thể thuộc một lỗi đã đánh dấu sửa: tìm theo mã thì xem mọi trạng thái.
    if (/^[0-9a-f]{32}$/i.test(term.trim())) setStatus("");
    setQuery(term.trim());
  }

  if (!canView) return <Alert>Tài khoản không có quyền xem lỗi kỹ thuật.</Alert>;

  return (
    <div>
      <PageHeader
        title="Developer Console"
        meta={result ? `${result.totalItems} loại lỗi` : undefined}
        actions={<IconButton icon="refresh" label="Tải lại" variant="secondary" disabled={isLoading} onClick={() => void load()} />}
      />

      <Card className="p-3">
        <form onSubmit={search} className="grid gap-3 md:grid-cols-[1fr_12rem_12rem_auto] md:items-end">
          <div>
            <label htmlFor="error-query" className="block text-sm font-semibold">Tìm (mã hỗ trợ, thông điệp, file, đường dẫn)</label>
            <Input id="error-query" maxLength={100} value={term} onChange={(event) => setTerm(event.target.value)} />
          </div>
          <div>
            <label htmlFor="error-status" className="block text-sm font-semibold">Trạng thái</label>
            <select id="error-status" className="w-full" value={status} onChange={(event) => { setStatus(event.target.value as ErrorStatus | ""); setPage(0); }}>
              <option value="">Tất cả</option>
              {Object.entries(ERROR_STATUS).map(([value, item]) => <option key={value} value={value}>{item.label}</option>)}
            </select>
          </div>
          <div>
            <label htmlFor="error-source" className="block text-sm font-semibold">Nguồn</label>
            <select id="error-source" className="w-full" value={source} onChange={(event) => { setSource(event.target.value as ErrorSource | ""); setPage(0); }}>
              <option value="">Tất cả</option>
              {Object.entries(ERROR_SOURCE).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </select>
          </div>
          <IconButton type="submit" icon="search" label="Tìm" variant="primary" size="md" />
        </form>
      </Card>

      {viewing ? (
        <Dialog size="wide" title={viewing.errorType.split(".").pop()} fullHref={`/platform/errors/${viewing.id}`} onClose={() => { setViewing(undefined); void load(); }}>
          <ErrorDetail id={viewing.id} />
        </Dialog>
      ) : null}

      <div className="mt-3" aria-live="polite">
        {isLoading && !result ? <Spinner label="Đang tải danh sách lỗi" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {!isLoading && !error && result?.items.length === 0 ? <Alert>Không có lỗi nào khớp bộ lọc.</Alert> : null}
      </div>

      {!error && result?.items.length ? (
        <>
          <div className="ui-table-wrap mt-3">
            <table className="ui-table">
              <thead><tr><th>Lỗi</th><th>Nguồn</th><th>Số lần</th><th>Gần nhất</th><th>Trạng thái</th></tr></thead>
              <tbody>
                {result.items.map((item) => (
                  <tr key={item.id} className="ui-row-open" onClick={rowOpen(() => setViewing(item))}>
                    <td className="max-w-xl">
                      <DrawerLink className="ui-link font-semibold break-all" href={`/platform/errors/${item.id}`} onOpen={() => setViewing(item)}>{item.errorType.split(".").pop()}</DrawerLink>
                      <span className="block truncate text-muted">{item.message}</span>
                      <span className="block truncate font-mono text-xs text-muted">{item.location}</span>
                    </td>
                    <td>{ERROR_SOURCE[item.source]}{item.severity === "FATAL" ? <Badge tone="danger">FATAL</Badge> : null}</td>
                    <td>{item.occurrences}</td>
                    <td>{formatDateTime(item.lastSeenAt)}</td>
                    <td><Badge tone={ERROR_STATUS[item.status].tone}>{ERROR_STATUS[item.status].label}</Badge></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pager page={page} size={result.size} total={result.totalItems} unit="loại lỗi" onPage={setPage} />
        </>
      ) : null}
    </div>
  );
}
