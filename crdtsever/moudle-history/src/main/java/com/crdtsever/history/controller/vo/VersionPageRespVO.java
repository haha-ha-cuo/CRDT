package com.crdtsever.history.controller.vo;

import java.util.List;

public record VersionPageRespVO(List<VersionRespVO> items, long total, int page, int pageSize) {}
