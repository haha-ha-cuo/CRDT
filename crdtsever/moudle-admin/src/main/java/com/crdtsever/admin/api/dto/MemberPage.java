package com.crdtsever.admin.api.dto;

import java.util.List;

public record MemberPage(List<Member> items, long total, int page, int pageSize) {}
