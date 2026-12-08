package com.classos.management.overview;

import java.util.UUID;

/** Dòng phụ "chủ sở hữu → tên liên quan": giáo viên của lớp, hoặc lớp của học viên. */
public class NamedLink {

	private UUID ownerId;
	private UUID id;
	private String name;

	public UUID getOwnerId() { return ownerId; }
	public void setOwnerId(UUID ownerId) { this.ownerId = ownerId; }
	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }

}
