package com.classos.common.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.web.TraceIdFilter;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/** Kiểm thử định dạng lỗi chuẩn bằng MockMvc standalone, không cần database hay Docker. */
class GlobalExceptionHandlerTest {

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(new ProbeController())
				.setControllerAdvice(new GlobalExceptionHandler())
				.addFilters(new TraceIdFilter())
				.build();
	}

	@Test
	@DisplayName("Dữ liệu không hợp lệ trả 400 VALIDATION_FAILED kèm danh sách trường lỗi và traceId")
	void shouldReturnValidationFailedWhenPayloadInvalid() throws Exception {
		MvcResult result = mockMvc.perform(post("/probe/validate")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"\",\"amount\":0}"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith("application/problem+json"))
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[?(@.field=='name')]").isNotEmpty())
				.andExpect(jsonPath("$.errors[?(@.field=='amount')]").isNotEmpty())
				.andExpect(jsonPath("$.traceId").value(org.hamcrest.Matchers.matchesPattern("[0-9a-f]{32}")))
				.andReturn();

		assertThat(result.getResponse().getHeader(TraceIdFilter.HEADER)).isNotBlank();
	}

	@Test
	@DisplayName("traceId trong body trùng header X-Trace-Id")
	void shouldUseSameTraceIdInBodyAndHeader() throws Exception {
		MvcResult result = mockMvc.perform(get("/probe/api-error")).andReturn();

		String header = result.getResponse().getHeader(TraceIdFilter.HEADER);
		assertThat(result.getResponse().getContentAsString()).contains("\"traceId\":\"" + header + "\"");
	}

	@Test
	@DisplayName("ApiException trả đúng status và mã lỗi")
	void shouldReturnErrorCodeWhenApiExceptionThrown() throws Exception {
		mockMvc.perform(get("/probe/api-error"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("TENANT_NOT_FOUND"))
				.andExpect(jsonPath("$.detail").value("Không tìm thấy tổ chức."));
	}

	@Test
	@DisplayName("JSON hỏng trả 400 MALFORMED_REQUEST")
	void shouldReturnMalformedRequestWhenJsonBroken() throws Exception {
		mockMvc.perform(post("/probe/validate").contentType(MediaType.APPLICATION_JSON).content("{not-json"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
				.andExpect(jsonPath("$.traceId").exists());
	}

	@Test
	@DisplayName("Sai phương thức trả 405 METHOD_NOT_ALLOWED")
	void shouldReturnMethodNotAllowedWhenWrongMethod() throws Exception {
		mockMvc.perform(get("/probe/validate"))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
	}

	@Test
	@DisplayName("Đường dẫn không có trả 404 RESOURCE_NOT_FOUND")
	void shouldReturnNotFoundWhenPathUnknown() throws Exception {
		mockMvc.perform(get("/probe/khong-co"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
	}

	@Test
	@DisplayName("Vi phạm ràng buộc duy nhất trả 409 và không lộ tên ràng buộc")
	void shouldReturnConflictWithoutConstraintNameWhenDuplicateKey() throws Exception {
		MvcResult result = mockMvc.perform(get("/probe/duplicate"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("RESOURCE_CONFLICT"))
				.andReturn();

		assertThat(result.getResponse().getContentAsString()).doesNotContain("uq_tenants_schema_name");
	}

	@Test
	@DisplayName("Lỗi bất ngờ trả 500 INTERNAL_ERROR, không lộ SQL, mật khẩu hay stacktrace")
	void shouldHideInternalDetailsWhenUnexpectedErrorThrown() throws Exception {
		MvcResult result = mockMvc.perform(get("/probe/boom"))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
				.andExpect(jsonPath("$.traceId").exists())
				.andExpect(header().exists(TraceIdFilter.HEADER))
				.andReturn();

		String body = result.getResponse().getContentAsString();
		assertThat(body).doesNotContain("SELECT").doesNotContain("password").doesNotContain("IllegalStateException")
				.doesNotContain("at com.classos");
	}

	@RestController
	@RequestMapping("/probe")
	static class ProbeController {

		record Payload(@NotBlank String name, @Min(1) int amount) {
		}

		@PostMapping("/validate")
		void validate(@Valid @RequestBody Payload payload) {
		}

		@GetMapping("/api-error")
		void apiError() {
			throw new ApiException(ErrorCode.TENANT_NOT_FOUND, "Không tìm thấy tổ chức.");
		}

		@GetMapping("/duplicate")
		void duplicate() {
			throw new DuplicateKeyException("ERROR: duplicate key value violates unique constraint \"uq_tenants_schema_name\"");
		}

		@GetMapping("/boom")
		void boom() {
			throw new IllegalStateException("SELECT * FROM platform.tenants WHERE password = 'hunter2'");
		}

	}

}
