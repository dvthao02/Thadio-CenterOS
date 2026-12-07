package com.classos.management.settings;

import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/tenant/BankAccountMapper.xml}; tên bảng không qualify schema (ADR-019). */
@Mapper
public interface BankAccountMapper {

	Optional<BankAccount> find();

	/** Tạo hoặc thay tài khoản duy nhất của tổ chức; trả dòng sau khi lưu. */
	BankAccount upsert(@Param("bankBin") String bankBin, @Param("bankName") String bankName, @Param("accountNumber") String accountNumber,
			@Param("accountName") String accountName, @Param("updatedBy") UUID updatedBy);

}
