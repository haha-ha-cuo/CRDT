package com.crdtsever.history.api.dto;

import java.util.List;

public record VersionPage(List<VersionInfo> items, long total, int page, int pageSize) {}
