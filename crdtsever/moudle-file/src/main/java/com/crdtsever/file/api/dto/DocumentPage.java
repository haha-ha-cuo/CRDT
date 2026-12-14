package com.crdtsever.file.api.dto;

import java.util.List;

public record DocumentPage(List<DocumentInfo> items, long total, int page, int pageSize) {}
