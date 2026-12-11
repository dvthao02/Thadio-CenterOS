import { describe, expect, it } from "vitest";

import { passwordLinkUrl, portalForHost, portalForPath } from "./portal";

describe("portalForHost", () => {
  it("nhận ra cổng theo tên miền con, bỏ qua cổng và chữ hoa", () => {
    expect(portalForHost("admin.classos.vn")).toBe("platform");
    expect(portalForHost("center.localhost:3000")).toBe("management");
    expect(portalForHost("PARENT.classos.vn")).toBe("learning");
  });

  it("host không thuộc cổng nào thì trả null", () => {
    expect(portalForHost("localhost:3000")).toBeNull();
    expect(portalForHost("classos.vn")).toBeNull();
    expect(portalForHost("thaynam.classos.vn")).toBeNull();
    expect(portalForHost(null)).toBeNull();
  });
});

describe("portalForPath", () => {
  it("khớp đúng tiền tố đường dẫn, không khớp nửa chừng", () => {
    expect(portalForPath("/platform/tenants")).toBe("platform");
    expect(portalForPath("/manage")).toBe("management");
    expect(portalForPath("/learning/children")).toBe("learning");
    expect(portalForPath("/managerial")).toBeNull();
    expect(portalForPath("/login")).toBeNull();
  });
});

describe("passwordLinkUrl", () => {
  it("đổi tên miền quản trị sang tên miền quản lý và đặt token sau dấu #", () => {
    expect(passwordLinkUrl("https://admin.classos.vn", "abc")).toBe("https://center.classos.vn/activate#token=abc");
    expect(passwordLinkUrl("http://admin.localhost:3000", "abc")).toBe("http://center.localhost:3000/activate#token=abc");
  });

  it("link cho phụ huynh trỏ về tên miền phụ huynh", () => {
    expect(passwordLinkUrl("https://center.classos.vn", "abc", "learning")).toBe("https://parent.classos.vn/activate#token=abc");
    expect(passwordLinkUrl("http://localhost:3000", "abc", "learning")).toBe("http://localhost:3000/activate#token=abc");
  });

  it("giữ nguyên tên miền khi không ở cổng quản trị", () => {
    expect(passwordLinkUrl("http://localhost:3000", "abc")).toBe("http://localhost:3000/activate#token=abc");
  });
});
