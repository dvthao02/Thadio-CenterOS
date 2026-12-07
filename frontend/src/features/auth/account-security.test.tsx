import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { ApiError } from "@/lib/api-error";

import { AccountSecurity, formatMfaSecret, recoveryCodesText } from "./account-security";

const mocks = vi.hoisted(() => ({
  getMfaStatus: vi.fn(),
  enrollMfa: vi.fn(),
  confirmMfa: vi.fn(),
  disableMfa: vi.fn(),
  back: vi.fn(),
}));

vi.mock("next/navigation", () => ({ useRouter: () => ({ back: mocks.back }) }));
vi.mock("@/services/auth-service", () => ({
  getMfaStatus: mocks.getMfaStatus,
  enrollMfa: mocks.enrollMfa,
  confirmMfa: mocks.confirmMfa,
  disableMfa: mocks.disableMfa,
}));

const recoveryCodes = ["AAAAA-BBBBB", "CCCCC-DDDDD", "EEEEE-FFFFF", "GGGGG-HHHHH", "IIIII-JJJJJ", "KKKKK-LLLLL", "MMMMM-NNNNN", "OOOOO-PPPPP"];

describe("AccountSecurity", () => {
  beforeEach(() => {
    Object.values(mocks).forEach((mock) => mock.mockReset());
  });

  it("hiển thị trạng thái, enroll bằng QR an toàn và chỉ đóng mã khôi phục sau xác nhận đã lưu", async () => {
    const user = userEvent.setup();
    mocks.getMfaStatus.mockResolvedValue({ enabled: false, recoveryCodesLeft: 0 });
    mocks.enrollMfa.mockResolvedValue({ secret: "ABCDEFGHIJKLMNOP", otpauthUri: "otpauth://totp/ClassOS", qrSvg: "<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>" });
    mocks.confirmMfa.mockResolvedValue({ recoveryCodes });
    render(<AccountSecurity />);

    expect(await screen.findByText("Chưa bật")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Bật xác thực hai lớp" }));

    const qrImage = await screen.findByRole("img", { name: "Mã QR thiết lập xác thực hai lớp" });
    expect(qrImage.getAttribute("src")).toMatch(/^data:image\/svg\+xml/);
    expect(screen.getByText("ABCD EFGH IJKL MNOP")).toBeInTheDocument();
    await user.type(screen.getByLabelText("Mã xác thực 6 số"), "123456");
    await user.click(screen.getByRole("button", { name: "Xác nhận và bật" }));

    expect(await screen.findByText("Lưu ngay, sẽ không xem lại được")).toBeInTheDocument();
    expect(screen.getAllByLabelText("Danh sách mã khôi phục")).toHaveLength(1);
    expect(screen.getByRole("button", { name: "Đóng" })).toBeDisabled();
    await user.click(screen.getByRole("checkbox", { name: "Tôi đã lưu các mã này" }));
    await user.click(screen.getByRole("button", { name: "Đóng" }));
    expect(await screen.findByText("Đã bật (còn 8 mã khôi phục)")).toBeInTheDocument();
    expect(screen.queryByText(recoveryCodes[0])).not.toBeInTheDocument();
  });

  it("không nhúng nội dung QR không bắt đầu bằng svg và báo mã xác nhận sai tại ô", async () => {
    const user = userEvent.setup();
    mocks.getMfaStatus.mockResolvedValue({ enabled: false, recoveryCodesLeft: 0 });
    mocks.enrollMfa.mockResolvedValue({ secret: "ABCDEFGHIJKLMNOP", otpauthUri: "otpauth://totp/ClassOS", qrSvg: " <svg></svg>" });
    mocks.confirmMfa.mockRejectedValue(new ApiError({ message: "invalid", status: 401, code: "INVALID_MFA_CODE" }));
    render(<AccountSecurity />);

    await user.click(await screen.findByRole("button", { name: "Bật xác thực hai lớp" }));
    expect(await screen.findByText(/không trả về mã QR SVG hợp lệ/i)).toBeInTheDocument();
    expect(screen.queryByRole("img", { name: "Mã QR thiết lập xác thực hai lớp" })).not.toBeInTheDocument();
    await user.type(screen.getByLabelText("Mã xác thực 6 số"), "000000");
    await user.click(screen.getByRole("button", { name: "Xác nhận và bật" }));
    expect(await screen.findByText(/Mã xác thực không đúng/)).toHaveAttribute("role", "alert");
  });

  it("tách riêng lỗi mật khẩu và lỗi mã khi tắt MFA, rồi xóa trường nhạy cảm khi thành công", async () => {
    const user = userEvent.setup();
    mocks.getMfaStatus.mockResolvedValue({ enabled: true, recoveryCodesLeft: 3 });
    mocks.disableMfa
      .mockRejectedValueOnce(new ApiError({ message: "rejected", status: 400, code: "REQUEST_REJECTED" }))
      .mockRejectedValueOnce(new ApiError({ message: "invalid", status: 401, code: "INVALID_MFA_CODE" }))
      .mockResolvedValueOnce(undefined);
    render(<AccountSecurity platformMfaRequired />);

    expect(await screen.findByText("Đã bật (còn 3 mã khôi phục)")).toBeInTheDocument();
    expect(screen.getByText(/Tài khoản quản trị cần bật/)).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Tắt xác thực hai lớp" }));
    const password = screen.getByLabelText("Mật khẩu hiện tại");
    const code = screen.getByLabelText("Mã xác thực hoặc mã khôi phục");
    expect(password).toHaveAttribute("type", "password");
    await user.type(password, "mat-khau-mau");
    await user.type(code, "ABCDE-FGHIJ");
    await user.click(screen.getByRole("checkbox", { name: /Tôi xác nhận muốn tắt/ }));
    await user.click(screen.getByRole("button", { name: "Xác nhận tắt" }));
    expect(await screen.findByText("Mật khẩu hiện tại không đúng.")).toHaveAttribute("role", "alert");

    await user.click(screen.getByRole("button", { name: "Xác nhận tắt" }));
    expect(await screen.findByText("Mã xác thực hoặc mã khôi phục không đúng.")).toHaveAttribute("role", "alert");

    await user.click(screen.getByRole("button", { name: "Xác nhận tắt" }));
    expect(await screen.findByText("Chưa bật")).toBeInTheDocument();
    expect(screen.queryByDisplayValue("mat-khau-mau")).not.toBeInTheDocument();
    expect(screen.queryByDisplayValue("ABCDE-FGHIJ")).not.toBeInTheDocument();
  });

  it("có loading, lỗi tải trạng thái và thao tác thử lại", async () => {
    const user = userEvent.setup();
    mocks.getMfaStatus
      .mockRejectedValueOnce(new ApiError({ message: "offline", code: "NETWORK_ERROR" }))
      .mockResolvedValueOnce({ enabled: false, recoveryCodesLeft: 0 });
    render(<AccountSecurity />);

    expect(screen.getByText("Đang tải trạng thái bảo mật")).toBeInTheDocument();
    expect(await screen.findByText(/Không thể kết nối/)).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Thử lại" }));
    expect(await screen.findByText("Chưa bật")).toBeInTheDocument();
  });
});

describe("trình bày dữ liệu MFA", () => {
  it("nhóm bí mật theo bốn ký tự và tạo nội dung tệp không gửi đi đâu", () => {
    expect(formatMfaSecret("ABCDEFGHIJKLMNOP")).toBe("ABCD EFGH IJKL MNOP");
    expect(recoveryCodesText(["AAAAA-BBBBB"])).toContain("AAAAA-BBBBB");
  });
});
