import { describe, expect, it } from "vitest";

import { portalForHost, portalForPath } from "./portal";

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
