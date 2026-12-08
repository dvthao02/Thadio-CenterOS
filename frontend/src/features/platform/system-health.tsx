"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge, type BadgeTone } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDateTime } from "@/lib/utils";
import { getSystemHealth, listProvisionJobs } from "@/services/system-service";
import { retryProvision } from "@/services/tenant-service";
import type { PageResponse } from "@/types/api";
import { PLATFORM_SYSTEM_READ, PLATFORM_TENANT_MANAGE } from "@/types/auth";
import type { ProvisionJobItem, ProvisionJobStatus, SystemHealth as Health } from "@/types/system";

import { usePlatformPermission } from "./platform-access";
import { PROVISION_ERROR_LABELS } from "./tenant-presenter";

const JOB_LABELS: Record<ProvisionJobStatus, string> = {
  PENDING: "Đang chờ",
  RUNNING: "Đang làm",
  SUCCEEDED: "Xong",
  FAILED: "Lỗi",
};

const JOB_TONES: Record<ProvisionJobStatus, BadgeTone> = {
  PENDING: "info",
  RUNNING: "info",
  SUCCEEDED: "success",
  FAILED: "danger",
};

function WorkerStatus({ worker }: { worker: Health["worker"] }) {
  if (!worker) return <><Badge tone="danger">Chưa từng chạy</Badge><p className="mt-2 text-sm text-muted">Trung tâm mới sẽ không được tạo database cho đến khi worker chạy.</p></>;
  return (
    <>
      <Badge tone={worker.isAlive ? "success" : "danger"}>{worker.isAlive ? "Đang chạy" : "Không phản hồi"}</Badge>
      <p className="mt-2 text-sm text-muted">Lần gần nhất: {formatDateTime(worker.lastSeenAt)}</p>
      <p className="text-sm text-muted">Khởi động: {formatDateTime(worker.startedAt)}</p>
    </>
  );
}

const gigabytes = (bytes: number) => `${(bytes / 1024 ** 3).toFixed(1)} GB`;

function ServerStatus({ health }: { health: Health }) {
  const { server, requests, pools } = health;
  const waiting = pools.reduce((sum, pool) => sum + pool.waiting, 0);
  const isDiskLow = server.diskTotalBytes > 0 && server.diskFreeBytes / server.diskTotalBytes < 0.1;
  return (
    <>
      <h2 className="mt-5">Máy chủ API</h2>
      <div className="mt-3 grid gap-3 md:grid-cols-4">
        <Card className="p-4">
          <h3 className="text-sm text-muted">Phiên bản</h3>
          <p className="mt-2 font-semibold break-all">{server.appVersion}</p>
          <p className="text-sm text-muted">Chạy từ {formatDateTime(server.startedAt)}</p>
        </Card>
        <Card className="p-4">
          <h3 className="text-sm text-muted">Request từ lúc chạy</h3>
          <p className="mt-2 text-2xl font-semibold">{requests.total}</p>
          <p className="text-sm text-muted">{requests.serverErrors} lỗi máy chủ · {requests.clientErrors} bị từ chối</p>
          <p className="text-sm text-muted">95% trả lời trong {requests.p95Millis ?? 0} ms · {requests.slow} chậm quá 1 giây</p>
        </Card>
        <Card className="p-4">
          <h3 className="text-sm text-muted">Bộ nhớ và đĩa</h3>
          <p className="mt-2 text-sm">RAM của ứng dụng {gigabytes(server.memoryUsedBytes)} / {gigabytes(server.memoryMaxBytes)}</p>
          <p className={`text-sm ${isDiskLow ? "text-danger font-semibold" : ""}`}>Đĩa còn {gigabytes(server.diskFreeBytes)} / {gigabytes(server.diskTotalBytes)}</p>
        </Card>
        <Card className="p-4">
          <h3 className="text-sm text-muted">Kết nối database</h3>
          {pools.map((pool) => <p key={pool.name} className="mt-1 text-sm">{pool.name}: {pool.active} đang dùng / {pool.max}</p>)}
          {waiting ? <p className="text-sm font-semibold text-danger">{waiting} yêu cầu đang chờ kết nối</p> : null}
        </Card>
      </div>
      <div className="mt-3 flex flex-wrap gap-4 text-sm">
        <Link className={`ui-link ${health.openErrors ? "font-semibold text-danger" : ""}`} href="/platform/errors">{health.openErrors} loại lỗi đang mở</Link>
        <Link className="ui-link" href="/platform/backup">{health.lastBackupAt ? `Sao lưu thành công gần nhất ${formatDateTime(health.lastBackupAt)}` : "Chưa có bản sao lưu thành công nào"}</Link>
      </div>
    </>
  );
}

export function SystemHealth() {
  const canView = usePlatformPermission(PLATFORM_SYSTEM_READ);
  const canManage = usePlatformPermission(PLATFORM_TENANT_MANAGE);
  const [health, setHealth] = useState<Health>();
  const [jobs, setJobs] = useState<PageResponse<ProvisionJobItem>>();
  const [page, setPage] = useState(0);
  const [error, setError] = useState<unknown>();
  const [retrying, setRetrying] = useState<string>();
  const [isLoading, setIsLoading] = useState(true);

  const load = useCallback(async () => {
    setIsLoading(true);
    setError(undefined);
    try {
      const [nextHealth, nextJobs] = await Promise.all([getSystemHealth(), listProvisionJobs(page)]);
      setHealth(nextHealth);
      setJobs(nextJobs);
    } catch (reason) {
      setError(reason);
    } finally {
      setIsLoading(false);
    }
  }, [page]);

  useEffect(() => {
    if (!canView) return;
    // Hoãn một tick: load() đặt state ngay đầu hàm nên không gọi đồng bộ trong effect.
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canView, load]);

  async function retry(tenantId: string) {
    setRetrying(tenantId);
    setError(undefined);
    try {
      await retryProvision(tenantId);
      await load();
    } catch (reason) {
      setError(reason);
    } finally {
      setRetrying(undefined);
    }
  }

  if (!canView) return <Alert>Tài khoản không có quyền xem tình trạng hệ thống.</Alert>;

  return (
    <div>
      <PageHeader title="System Health" actions={<Button variant="secondary" disabled={isLoading} onClick={() => void load()}>Tải lại</Button>} />
      <div aria-live="polite">
        {isLoading ? <Spinner label="Đang tải tình trạng hệ thống" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
      </div>

      {health ? (
        <div className="grid gap-3 md:grid-cols-4">
          <Card className="p-4"><h2 className="mb-2 text-sm text-muted">Worker tạo database</h2><WorkerStatus worker={health.worker} /></Card>
          <Card className="p-4"><h2 className="text-sm text-muted">Đang chờ</h2><p className="mt-2 text-2xl font-semibold">{health.jobs.pending}</p></Card>
          <Card className="p-4"><h2 className="text-sm text-muted">Đang làm</h2><p className="mt-2 text-2xl font-semibold">{health.jobs.running}</p></Card>
          <Card className="p-4"><h2 className="text-sm text-muted">Trung tâm tạo lỗi</h2><p className={`mt-2 text-2xl font-semibold ${health.jobs.failed ? "text-danger" : ""}`}>{health.jobs.failed}</p></Card>
        </div>
      ) : null}

      {health ? <ServerStatus health={health} /> : null}

      {jobs ? (
        <>
          <h2 className="mt-5">Việc tạo database</h2>
          {jobs.items.length === 0 ? <Alert className="mt-3">Chưa có việc nào.</Alert> : (
            <div className="ui-table-wrap mt-3">
              <table className="ui-table">
                <thead>
                  <tr><th>Trung tâm</th><th>Trạng thái</th><th>Số lần thử</th><th>Lỗi</th><th>Tạo lúc</th><th>Xong lúc</th><th></th></tr>
                </thead>
                <tbody>
                  {jobs.items.map((job) => (
                    <tr key={job.tenantId}>
                      <td>
                        <Link className="ui-link font-semibold" href={`/platform/tenants/${job.tenantId}`}>{job.tenantName}</Link>
                        <span className="block text-muted">{job.slug}</span>
                      </td>
                      <td><Badge tone={JOB_TONES[job.status]}>{JOB_LABELS[job.status]}</Badge></td>
                      <td>{job.attempts}</td>
                      <td>{job.errorCode ? PROVISION_ERROR_LABELS[job.errorCode] : ""}</td>
                      <td>{formatDateTime(job.createdAt)}</td>
                      <td>{job.finishedAt ? formatDateTime(job.finishedAt) : ""}</td>
                      <td>
                        {canManage && job.tenantStatus === "FAILED" ? (
                          <Button variant="secondary" disabled={retrying !== undefined} onClick={() => void retry(job.tenantId)}>Thử lại</Button>
                        ) : null}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          {jobs.totalItems > jobs.size ? (
            <div className="mt-5 flex items-center justify-between">
              <Button variant="secondary" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Trang trước</Button>
              <span className="text-sm text-muted">Trang {jobs.page + 1} · {jobs.totalItems} trung tâm</span>
              <Button variant="secondary" disabled={(page + 1) * jobs.size >= jobs.totalItems} onClick={() => setPage((value) => value + 1)}>Trang sau</Button>
            </div>
          ) : null}
        </>
      ) : null}
    </div>
  );
}
