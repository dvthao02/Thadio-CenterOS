import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { rowOpen } from "./layers";

function Rows({ onOpen }: { onOpen: () => void }) {
  return (
    <table><tbody>
      <tr onClick={rowOpen(onOpen)}>
        <td>Dòng</td>
        <td><button type="button">Sửa</button><dialog open><p>Nội dung hộp</p></dialog></td>
      </tr>
    </tbody></table>
  );
}

describe("rowOpen", () => {
  it("bấm chỗ trống thì mở; bấm nút hay bấm trong hộp nổi mở từ dòng thì không", async () => {
    const user = userEvent.setup();
    const onOpen = vi.fn();
    render(<Rows onOpen={onOpen} />);

    await user.click(screen.getByRole("button", { name: "Sửa" }));
    await user.click(screen.getByText("Nội dung hộp"));
    expect(onOpen).not.toHaveBeenCalled();

    await user.click(screen.getByText("Dòng"));
    expect(onOpen).toHaveBeenCalledTimes(1);
  });

  it("dòng nằm trong một ngăn vẫn mở được", async () => {
    const onOpen = vi.fn();
    render(<dialog open><Rows onOpen={onOpen} /></dialog>);

    await userEvent.click(screen.getByText("Dòng"));
    expect(onOpen).toHaveBeenCalledTimes(1);
  });
});
