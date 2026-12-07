package com.classos.management.shared;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

/** Vẽ mã QR thành SVG (vector, in sắc nét ở mọi cỡ, không cần ảnh nhị phân). Nội dung chỉ là chuỗi ASCII ngắn do server tạo. */
public final class QrSvg {

	private static final int QUIET_ZONE = 4;

	private QrSvg() {
	}

	public static byte[] render(String content) {
		BitMatrix matrix;
		try {
			matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0,
					Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 0, EncodeHintType.CHARACTER_SET, "UTF-8"));
		}
		catch (WriterException e) {
			throw new ApiException(ErrorCode.INTERNAL_ERROR, "Không tạo được mã QR.");
		}
		int size = matrix.getWidth();
		int total = size + 2 * QUIET_ZONE;
		StringBuilder path = new StringBuilder();
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				if (matrix.get(x, y)) {
					path.append('M').append(x + QUIET_ZONE).append(' ').append(y + QUIET_ZONE).append("h1v1h-1z");
				}
			}
		}
		String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 " + total + ' ' + total + "\" shape-rendering=\"crispEdges\">"
				+ "<rect width=\"" + total + "\" height=\"" + total + "\" fill=\"#fff\"/><path d=\"" + path + "\" fill=\"#000\"/></svg>";
		return svg.getBytes(StandardCharsets.UTF_8);
	}

}
