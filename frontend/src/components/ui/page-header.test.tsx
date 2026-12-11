import { render } from "@testing-library/react";
import { describe, expect, it } from "vitest";

import { PageHeader } from "./page-header";

describe("PageHeader", () => {
  it("mặc định là tiêu đề gọn và chỉ sticky khi được yêu cầu", () => {
    const view = render(<PageHeader title="Học viên" />);
    expect(view.container.firstChild).toHaveClass("ui-pagebar");
    expect(view.container.firstChild).not.toHaveClass("ui-pagebar--sticky");
    view.rerender(<PageHeader title="Điểm danh" sticky />);
    expect(view.container.firstChild).toHaveClass("ui-pagebar--sticky");
  });
});
