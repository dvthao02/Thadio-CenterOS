import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { CollectionScreen } from "./collection-screen";
import { noticeMessage } from "./notice-dialog";

const mocks = vi.hoisted(() => ({
  membership: { current: undefined as undefined | { tenantId: string; slug: string; permissions: string[]; roles: string[] } },
  collection: vi.fn(), issueBatch: vi.fn(), draftBatch: vi.fn(), notice: vi.fn(), qr: vi.fn(), guardians: vi.fn(),
}));

vi.mock("@/hooks/use-selected-membership", () => ({ useSelectedMembership: () => ({ membership: mocks.membership.current, isLoading: false }) }));
vi.mock("@/services/class-service", () => ({ listClasses: vi.fn().mockResolvedValue({ items: [] }) }));
vi.mock("@/services/finance-service", () => ({ getCollection: mocks.collection, issueInvoiceBatch: mocks.issueBatch, createInvoiceDraftBatch: mocks.draftBatch, recordInvoiceNotice: mocks.notice }));
vi.mock("@/services/settings-service", () => ({ getInvoicePaymentQr: mocks.qr, invoicePaymentQrImageUrl: () => "/qr.svg" }));
vi.mock("@/services/student-service", () => ({ listStudentGuardians: mocks.guardians }));

function as(...permissions: string[]) {
  mocks.membership.current = { tenantId: "tenant-1", slug: "trung-tam-mau", roles: [], permissions };
}

function item(id: string, studentName: string, status: "DRAFT" | "ISSUED") {
  const isIssued = status === "ISSUED";
  return { id, studentId: `st-${id}`, studentName, status, version: 1, invoiceNumber: isIssued ? `HD-${id}` : null, payableTotal: "300000", outstandingTotal: isIssued ? "300000" : "0", paymentStatus: isIssued ? "UNPAID" as const : null, lastNotifiedAt: null };
}

describe("Thu theo đợt", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.guardians.mockResolvedValue([{ id: "g1", guardianId: "g1", fullName: "Phụ huynh Mẫu", phone: "0900000000", linkStatus: "ACTIVE" }]);
    mocks.qr.mockResolvedValue({ bankName: "Ngân hàng Mẫu", accountNumber: "123456", accountName: "TRUNG TAM MAU", transferNote: "HD1" });
    mocks.notice.mockResolvedValue({ notifiedAt: "2026-12-08T10:00:00+07:00" });
    as("tuition.read", "tuition.manage", "tuition.finalize", "payment.read", "guardian.read");
  });

  it("phát hành mọi nháp kèm version, hiện hóa đơn bị giữ lại và chỉ phát hành tiếp khi người dùng đồng ý", async () => {
    mocks.collection.mockResolvedValue({ period: "2026-11", periodEnded: true, items: [item("1", "An", "DRAFT"), item("2", "Bình", "DRAFT")] });
    mocks.issueBatch.mockResolvedValueOnce({ issued: 1, skipped: [{ invoiceId: "2", studentName: "Bình", reason: "x", needsConfirmation: true }] });
    mocks.issueBatch.mockResolvedValueOnce({ issued: 1, skipped: [] });
    render(<CollectionScreen />);

    await userEvent.click(await screen.findByRole("button", { name: "Phát hành 2 nháp" }));
    await userEvent.click(screen.getByRole("button", { name: "Phát hành 2 hóa đơn" }));
    expect(mocks.issueBatch).toHaveBeenLastCalledWith("tenant-1", [{ id: "1", version: 1 }, { id: "2", version: 1 }], false);

    await userEvent.click(await screen.findByRole("button", { name: "Vẫn phát hành 1 hóa đơn có cảnh báo" }));
    expect(mocks.issueBatch).toHaveBeenLastCalledWith("tenant-1", [{ id: "2", version: 1 }], true);
  });

  it("đi lần lượt từng phụ huynh: bấm đã gửi thì ghi lại và sang người kế", async () => {
    mocks.collection.mockResolvedValue({ period: "2026-11", periodEnded: true, items: [item("1", "An", "ISSUED"), item("2", "Bình", "ISSUED")] });
    render(<CollectionScreen />);

    await userEvent.click(await screen.findByRole("button", { name: "Báo lần lượt (2)" }));
    expect(await screen.findByRole("link", { name: "0900000000" })).toBeInTheDocument();
    expect(await screen.findByDisplayValue(/Nội dung chuyển khoản: HD1/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Đã gửi, người tiếp theo" }));

    expect(mocks.notice).toHaveBeenCalledWith("tenant-1", "1");
    expect(await screen.findByRole("heading", { name: "Báo phí: Bình" })).toBeInTheDocument();
    expect(screen.getByText(/^Đã báo /)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Đã gửi" })).toBeInTheDocument();
  });

  it("chỉ có quyền xem thì không có nút tính, phát hành hay đánh dấu đã gửi", async () => {
    as("tuition.read");
    mocks.collection.mockResolvedValue({ period: "2026-11", periodEnded: true, items: [item("1", "An", "ISSUED"), item("2", "Bình", "DRAFT")] });
    render(<CollectionScreen />);

    await userEvent.click(await screen.findByRole("button", { name: "Soạn tin" }));
    expect(screen.queryByRole("button", { name: "Tính nháp" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /^Phát hành/ })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Đã gửi" })).not.toBeInTheDocument();
    expect(mocks.qr).not.toHaveBeenCalled();
  });

  it("trình duyệt không cho sao chép thì nói cách làm tay", async () => {
    const user = userEvent.setup();
    vi.spyOn(navigator.clipboard, "writeText").mockRejectedValue(new Error("denied"));
    mocks.collection.mockResolvedValue({ period: "2026-11", periodEnded: true, items: [item("1", "An", "ISSUED")] });
    render(<CollectionScreen />);

    await user.click(await screen.findByRole("button", { name: "Soạn tin" }));
    await user.click(await screen.findByRole("button", { name: "Sao chép tin nhắn" }));

    expect(await screen.findByText(/Hãy bôi đen nội dung rồi sao chép tay/)).toBeInTheDocument();
  });

  it("không còn nháp thì không bày nút phát hành", async () => {
    mocks.collection.mockResolvedValue({ period: "2026-11", periodEnded: true, items: [item("1", "An", "ISSUED")] });
    render(<CollectionScreen />);

    await screen.findByRole("button", { name: "Tính nháp" });
    expect(screen.queryByRole("button", { name: /^Phát hành/ })).not.toBeInTheDocument();
  });

  it("tin báo phí lấy đúng số còn phải thu và không bịa thông tin ngân hàng", () => {
    const message = noticeMessage(item("1", "An", "ISSUED"), "2026-11");
    expect(message).toContain("Học phí tháng 11/2026 còn phải đóng: 300.000");
    expect(message).not.toContain("Chuyển khoản");
  });
});
