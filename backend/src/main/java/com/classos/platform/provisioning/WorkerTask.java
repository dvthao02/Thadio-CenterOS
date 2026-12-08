package com.classos.platform.provisioning;

/** Việc phụ chạy trong tiến trình worker, sau các job tạo schema (ví dụ sao lưu). */
public interface WorkerTask {

	/**
	 * Làm nhiều nhất một việc đang chờ.
	 *
	 * @param keepAlive gọi định kỳ khi việc chạy lâu, để worker không bị coi là đã dừng
	 * @return true nếu đã làm một việc
	 */
	boolean runNext(Runnable keepAlive);

}
