package com.crdtsever.admin.controller.vo;

import java.util.List;

public record MemberPageRespVO(List<MemberRespVO> items, long total, int page, int pageSize) {}
