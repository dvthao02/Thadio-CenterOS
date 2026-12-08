import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { Backups } from "./backups";

const mocks = vi.hoisted(() => ({ listBackups: vi.fn(), requestBackup: vi.fn() }));

vi.mock("@/services/backup-service", () => mocks);
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

describe("Backups", () => {
  it("cảnh báo khi quá hạn và worker dừng; đã có yêu cầu thì không bấm thêm được", async () => {
    const user = userEvent.setup();
    const run = { id: "b-1", source: "WEB", status: "REQUESTED", requestedByName: "Quản trị", requestedAt: "2030-01-10T03:00:00Z", startedAt: null, finishedAt: null, fileName: null, sizeBytes: null, errorCode: null, restoreCheckedAt: null };
    mocks.listBackups
      .mockResolvedValueOnce({ items: [], page: 0, size: 20, totalItems: 0, lastSuccessAt: null, stale: true, workerAlive: false })
      .mockResolvedValue({ items: [run], page: 0, size: 20, totalItems: 1, lastSuccessAt: null, stale: true, workerAlive: false });
    mocks.requestBackup.mockResolvedValue(run);
    render(<Backups />);

    expect(await screen.findByText(/24 giờ qua/)).toBeInTheDocument();
    expect(screen.getByText(/Worker đang không chạy/)).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Sao lưu ngay" }));

    await waitFor(() => expect(mocks.requestBackup).toHaveBeenCalledTimes(1));
    expect(await screen.findByText("Đang chờ")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Sao lưu ngay" })).toBeDisabled();
  });
});
