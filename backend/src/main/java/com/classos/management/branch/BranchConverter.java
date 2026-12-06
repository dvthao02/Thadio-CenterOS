package com.classos.management.branch;

import org.mapstruct.Mapper;

/** Chỉ có chiều entity → response (AGENTS.md §7). */
@Mapper
public interface BranchConverter {

	BranchResponse toResponse(Branch branch);

}
